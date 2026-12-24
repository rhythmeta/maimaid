package org.rhythmeta.maimaid.ui.collectibles

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import java.text.Normalizer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import org.rhythmeta.maimaid.core.data.AppPreferencesRepository
import org.rhythmeta.maimaid.core.data.CollectibleRepository
import org.rhythmeta.maimaid.core.database.Collectible

internal enum class CollectibleSort { Id, Name }

// Display placeholders for blank-named collectibles (collectible_blank /
// collectible_unnamed in every locale), so what the UI shows is searchable.
private val blankNameLabels = listOf(
    "空白称号", "空白稱號", "空白の称号", "Blank title", "未命名", "名称未登録", "Unnamed",
)

@Serializable
internal data class CollectibleQuery(
    val kind: String = "title",
    val text: String = "",
    val rarity: String? = null,
    val sort: CollectibleSort = CollectibleSort.Id,
    val ascending: Boolean = false,
) {
    fun filter(items: List<Collectible>): List<Collectible> {
        val term = normalize(text.trim())
        // A whitespace-only query (half- or full-width space) searches for
        // collectibles whose name is itself only whitespace; trimming it to
        // an empty term would match everything instead.
        val blankQuery = text.isNotEmpty() && text.isBlank()
        val exact = term.toIntOrNull()
        val matches = items.filter { item ->
            item.kind == kind &&
                (kind != "title" || rarity == null || item.rare == rarity) &&
                ((term.isEmpty() && !blankQuery) || item.id == exact ||
                    (term.isNotEmpty() && term in item.id.toString()) ||
                    (blankQuery && item.name.isNotEmpty() && item.name.isBlank()) ||
                    (term.isNotEmpty() && matchesText(item, term)))
        }
        val ordered = when (sort) {
            CollectibleSort.Id -> {
                val byId = compareBy<Collectible> { it.id }
                matches.sortedWith(if (ascending) byId else byId.reversed())
            }
            CollectibleSort.Name -> {
                val names = matches.associate { it.id to normalize(it.name.trim()) }
                val byName = compareBy<Collectible> { names.getValue(it.id) }.thenBy { it.id }
                matches.sortedWith(
                    compareBy<Collectible> { names.getValue(it.id).isEmpty() }
                        .then(if (ascending) byName else byName.reversed()),
                )
            }
        }
        if (exact == null) return ordered
        return ordered.sortedByDescending { it.id == exact }
    }

    private fun matchesText(item: Collectible, term: String): Boolean {
        fun matches(value: String?) = value != null && term in normalize(value)

        val placeholder = item.name.isBlank() && blankNameLabels.any { term in normalize(it) }
        return placeholder || matches(item.name) || matches(item.condition) || matches(item.descriptionText()) ||
            item.translations.values.any { translation ->
                matches(translation.name) || matches(translation.condition) ||
                    matches(translation.description) || matches(translation.genre)
            }
    }

    private fun normalize(value: String) = Normalizer.normalize(value, Normalizer.Form.NFKC).lowercase()
}

internal class CollectibleViewModel(
    private val repository: CollectibleRepository,
    private val preferences: AppPreferencesRepository,
) : ViewModel() {
    val query = MutableStateFlow(CollectibleQuery())
    val results = combine(repository.items, query) { items, filter ->
        filter.filter(items)
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val status = MutableStateFlow(Status.Loading)

    enum class Status { Loading, Ready, Failed }

    init {
        viewModelScope.launch {
            preferences.collectibleQuery.collect { query.value = it.normalized() }
        }
        refresh()
    }

    fun setSearch(text: String) {
        update { copy(text = text) }
    }

    fun update(transform: CollectibleQuery.() -> CollectibleQuery) {
        query.value = query.value.transform()
        viewModelScope.launch {
            preferences.setCollectibleQuery(query.value)
        }
    }

    private fun CollectibleQuery.normalized(): CollectibleQuery {
        val normalizedKind = kind.takeIf { it in supportedKinds } ?: "title"
        return copy(kind = normalizedKind, rarity = rarity?.takeIf { normalizedKind == "title" })
    }

    private companion object {
        val supportedKinds = setOf("title", "icon", "plate", "frame", "chara", "partner")
    }

    fun refresh() {
        viewModelScope.launch {
            status.value = Status.Loading
            status.value = try {
                repository.refresh()
                Status.Ready
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                Status.Failed
            }
        }
    }
}
