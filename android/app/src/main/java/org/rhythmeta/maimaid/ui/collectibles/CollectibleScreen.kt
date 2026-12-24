package org.rhythmeta.maimaid.ui.collectibles

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Category
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import org.rhythmeta.maimaid.R
import org.rhythmeta.maimaid.core.AppContainer
import org.rhythmeta.maimaid.core.data.CachedCollectibleImage
import org.rhythmeta.maimaid.core.database.Collectible
import org.rhythmeta.maimaid.ui.components.SortMenuAction
import org.rhythmeta.maimaid.ui.components.TrackTopBarContentScroll
import org.rhythmeta.maimaid.ui.components.squircleShape
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.DropdownImpl
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.ListPopupColumn
import top.yukonga.miuix.kmp.basic.PopupPositionProvider
import top.yukonga.miuix.kmp.basic.TabRow
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.window.WindowListPopup

private val categories = linkedMapOf(
    "title" to R.string.collectible_title,
    "icon" to R.string.collectible_icon,
    "plate" to R.string.collectible_plate,
    "frame" to R.string.collectible_frame,
    "chara" to R.string.collectible_chara,
    "partner" to R.string.collectible_partner,
)
private val tiers = linkedMapOf(
    null to R.string.collectible_all,
    "Normal" to R.string.collectible_normal,
    "Bronze" to R.string.collectible_bronze,
    "Silver" to R.string.collectible_silver,
    "Gold" to R.string.collectible_gold,
    "Rainbow" to R.string.collectible_rainbow,
)

@Composable
internal fun CollectibleSortAction(model: CollectibleViewModel) {
    val query by model.query.collectAsStateWithLifecycle()
    var expanded by remember { mutableStateOf(false) }
    SortMenuAction(
        title = stringResource(R.string.catalog_sort_title),
        options = CollectibleSort.entries,
        selected = query.sort,
        label = { option ->
            stringResource(
                when (option) {
                    CollectibleSort.Id -> R.string.collectible_sort_id
                    CollectibleSort.Name -> R.string.collectible_sort_name
                },
            )
        },
        ascending = query.ascending,
        directionLabel = stringResource(
            if (query.ascending) R.string.catalog_sort_ascending else R.string.catalog_sort_descending,
        ),
        onSelect = { model.update { copy(sort = it) } },
        onAscendingChange = { model.update { copy(ascending = it) } },
        expanded = expanded,
        onExpandedChange = { expanded = it },
    )
}

@Composable
internal fun CollectibleCategoryAction(model: CollectibleViewModel) {
    val query by model.query.collectAsStateWithLifecycle()
    var expanded by remember { mutableStateOf(false) }
    val options = categories.entries.toList()
    Box {
        IconButton(onClick = { expanded = !expanded }) {
            Icon(Icons.Rounded.Category, contentDescription = stringResource(R.string.collectible_category))
        }
        WindowListPopup(
            show = expanded,
            alignment = PopupPositionProvider.Align.End,
            onDismissRequest = { expanded = false },
        ) {
            ListPopupColumn {
                options.forEachIndexed { index, (kind, label) ->
                    DropdownImpl(
                        text = stringResource(label),
                        optionSize = options.size,
                        isSelected = query.kind == kind,
                        index = index,
                        onSelectedIndexChange = {
                            model.update { copy(kind = kind, rarity = rarity?.takeIf { kind == "title" }) }
                            expanded = false
                        },
                    )
                }
            }
        }
    }
}

@Composable
internal fun CollectibleScreen(container: AppContainer, model: CollectibleViewModel, contentTopPadding: Dp, onOpen: (Collectible) -> Unit) {
    val query by model.query.collectAsStateWithLifecycle()
    val matches by model.results.collectAsStateWithLifecycle()
    val status by model.status.collectAsStateWithLifecycle()
    val grid = rememberLazyGridState()
    val items = matches.orEmpty()
    LaunchedEffect(query) { grid.scrollToItem(0) }
    TrackTopBarContentScroll(grid)
    val width = when (query.kind) {
        "title", "plate", "frame" -> 310.dp
        else -> 100.dp
    }
    LazyVerticalGrid(
        state = grid,
        columns = GridCells.Adaptive(width),
        modifier = Modifier.fillMaxSize().imePadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = contentTopPadding + 8.dp, bottom = 100.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (query.kind == "title") {
                    ChoiceRow(tiers, query.rarity) { model.update { copy(rarity = it) } }
                }
                if (status == CollectibleViewModel.Status.Failed) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.collectible_error), modifier = Modifier.weight(1f))
                        Button(onClick = model::refresh) { Text(stringResource(R.string.action_retry)) }
                    }
                }
                val summary = when {
                    items.isNotEmpty() -> stringResource(R.string.collectible_count, items.size)
                    status == CollectibleViewModel.Status.Failed -> ""
                    matches == null || status == CollectibleViewModel.Status.Loading -> stringResource(R.string.collectible_loading)
                    else -> stringResource(R.string.collectible_empty)
                }
                if (summary.isNotEmpty()) Text(
                    text = summary,
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }
        items(items, key = { "${it.kind}/${it.id}" }) { item ->
            Card(
                onClick = { onOpen(item) },
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 16.dp,
                insideMargin = PaddingValues(10.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    if (item.kind == "title") {
                        TitleRibbon(item.displayName(), item.rare)
                    } else {
                        Artwork(item, container)
                        Text(
                            text = item.displayName(),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MiuixTheme.textStyles.body2,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                    Metadata(item)
                }
            }
        }
    }
}

@Composable
private fun <T> ChoiceRow(options: Map<T, Int>, selected: T, change: (T) -> Unit) {
    val tabs = options.values.map { stringResource(it) }
    val measurer = rememberTextMeasurer()
    val style = MiuixTheme.textStyles.body1.copy(fontWeight = FontWeight.Bold)
    val labelWidth = remember(tabs, style, measurer) {
        tabs.maxOf { measurer.measure(it, style).size.width }
    }
    // TabRow reserves 12 dp on each side of the label.
    val minWidth = with(LocalDensity.current) { labelWidth.toDp() } + 26.dp
    TabRow(
        tabs = tabs,
        selectedTabIndex = options.keys.indexOf(selected),
        onTabSelected = { change(options.keys.elementAt(it)) },
        modifier = Modifier.fillMaxWidth(),
        minWidth = minWidth,
        maxWidth = maxOf(minWidth, 100.dp),
        itemSpacing = 6.dp,
    )
}

@Composable
internal fun Collectible.displayName(): String = displayName(stringResource(R.string.collectible_unnamed))

// A title's catalog name is shown verbatim, including a name made only of
// a full-width space. Other blank-named kinds keep a label.
internal fun Collectible.displayName(unnamed: String): String = when {
    kind == "title" || name.isNotBlank() -> name
    else -> unnamed
}

@Composable
internal fun Metadata(item: Collectible) {
    Text(
        text = "ID ${item.id}",
        style = MiuixTheme.textStyles.footnote2,
        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
    )
}

@Composable
internal fun Artwork(item: Collectible, container: AppContainer, large: Boolean = false, onLongPress: (() -> Unit)? = null) {
    val missing = stringResource(R.string.collectible_missing)
    if (item.image == null) {
        Text(missing)
        return
    }
    val ratio = when (item.kind) {
        "plate" -> 720f / 116f
        "frame" -> 1080f / 452f
        else -> 1f
    }
    val model = remember(item) {
        container.collectibleImageStore.fileFor(CachedCollectibleImage(item.image)) ?: CachedCollectibleImage(item.image)
    }
    val actionsLabel = stringResource(R.string.song_jacket_actions)
    val artworkModifier = Modifier.then(
        if (large && ratio == 1f) Modifier.size(210.dp) else Modifier.fillMaxWidth().aspectRatio(ratio),
    ).then(
        if (onLongPress == null) Modifier else Modifier
            .semantics {
                onLongClick(actionsLabel) {
                    onLongPress()
                    true
                }
            }
            .pointerInput(item, onLongPress) {
                detectTapGestures(onLongPress = { onLongPress() })
            },
    )
    var failed by remember(model) { mutableStateOf(false) }
    Box(modifier = artworkModifier, contentAlignment = Alignment.Center) {
        AsyncImage(
            model = model,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize().clip(squircleShape(10.dp)),
            onError = { failed = true },
            onSuccess = { failed = false },
        )
        if (failed) Text(missing, style = MiuixTheme.textStyles.footnote2)
    }
}
