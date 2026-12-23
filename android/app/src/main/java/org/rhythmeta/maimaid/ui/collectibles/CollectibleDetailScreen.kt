package org.rhythmeta.maimaid.ui.collectibles

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import org.rhythmeta.maimaid.R
import org.rhythmeta.maimaid.core.AppContainer
import org.rhythmeta.maimaid.core.data.CachedCollectibleImage
import org.rhythmeta.maimaid.core.data.PresetAvatarUrl
import org.rhythmeta.maimaid.core.database.Collectible
import org.rhythmeta.maimaid.core.database.GameVersionEntity
import org.rhythmeta.maimaid.core.database.ScoreEntity
import org.rhythmeta.maimaid.core.database.SheetEntity
import org.rhythmeta.maimaid.core.database.SongEntity
import org.rhythmeta.maimaid.ui.catalog.SongCard
import org.rhythmeta.maimaid.ui.components.TrackTopBarContentScroll
import org.rhythmeta.maimaid.ui.components.copyToClipboard
import org.rhythmeta.maimaid.ui.components.fadingMarquee
import org.rhythmeta.maimaid.ui.navigation.AppRoute
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.SnackbarDuration
import top.yukonga.miuix.kmp.basic.SnackbarHost
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun CollectibleDetailScreen(
    container: AppContainer,
    route: AppRoute.CollectibleDetail,
    songs: List<SongEntity>,
    sheets: List<SheetEntity>,
    scores: List<ScoreEntity>,
    versions: List<GameVersionEntity>,
    topPadding: Dp,
    onOpenSong: (String, String?) -> Unit,
    onOpenUnlisted: (AppRoute.UnlistedSong) -> Unit,
    onOpenCollectible: (Collectible) -> Unit,
) {
    val record by remember(route) {
        container.collectibleRepository.observe(route.kind, route.id)
    }.collectAsStateWithLifecycle(null)
    val allCollectibles by container.collectibleRepository.items.collectAsStateWithLifecycle(emptyList())
    val related = remember(record) { record?.relatedSongs().orEmpty() }
    val relatedPartners = remember(record, allCollectibles) {
        val condition = record?.condition?.takeIf { record?.kind == "title" }.orEmpty()
        allCollectibles.filter { it.kind == "partner" && condition.contains(it.name) }
    }
    val relatedCompanions = remember(record, allCollectibles) {
        val condition = record?.condition?.takeIf { record?.kind == "title" }.orEmpty()
        if (!condition.contains("覚醒")) return@remember emptyList()
        allCollectibles.filter { item ->
            item.kind == "chara" && item.name.isNotEmpty() &&
                Regex(Regex.escape(item.name) + "(?:のキャラクター)?を\\d+回覚醒").containsMatchIn(condition)
        }
    }
    val lookup = remember(songs, sheets) { SongLookup(songs, sheets) }
    val scoresBySheetKey = remember(scores) { scores.associateBy(ScoreEntity::sheetKey) }
    val locale = LocalConfiguration.current.locales[0]
    val scroll = rememberLazyListState()
    TrackTopBarContentScroll(scroll)
    val context = LocalContext.current
    val label = stringResource(R.string.collectible_detail)
    val confirmation = stringResource(R.string.common_copied_to_clipboard)
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var feedback by remember { mutableStateOf<Job?>(null) }
    val activeProfile by container.profileRepository.activeProfile.collectAsStateWithLifecycle(null)
    var imageMenuExpanded by remember { mutableStateOf(false) }
    val onCopy: (String) -> Unit = { value ->
        if (copyToClipboard(context, label, value)) {
            feedback?.cancel()
            feedback = scope.launch {
                snackbar.showSnackbar(confirmation, duration = SnackbarDuration.Short)
            }
        }
    }
    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            state = scroll,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = topPadding + 8.dp, bottom = 100.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            val entry = record
            if (entry == null) {
                item { Text(stringResource(R.string.collectible_loading)) }
                return@LazyColumn
            }
            item {
                Card(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(16.dp)) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        val name = entry.displayName()
                        val nameModifier = Modifier.copyOnTap(entry.name.ifEmpty { name }, onCopy)
                        if (entry.kind == "title") TitleRibbon(name, entry.rare, nameModifier)
                        else {
                            Box {
                                Artwork(entry, container, large = true, onLongPress = { imageMenuExpanded = true })
                                CollectibleImageActionMenu(
                                    expanded = imageMenuExpanded,
                                    source = entry.image?.let { container.collectibleImageStore.fileFor(CachedCollectibleImage(it)) },
                                    item = entry,
                                    title = name,
                                    onDismiss = { imageMenuExpanded = false },
                                    onMessage = { message ->
                                        feedback?.cancel()
                                        feedback = scope.launch { snackbar.showSnackbar(message, duration = SnackbarDuration.Short) }
                                    },
                                    scope = scope,
                                )
                            }
                            Text(name, modifier = nameModifier, style = MiuixTheme.textStyles.title4)
                        }
                        Text(
                            "ID ${entry.id}",
                            modifier = Modifier.copyOnTap(entry.id.toString(), onCopy),
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            style = MiuixTheme.textStyles.body2,
                        )
                    }
                }
            }
            val translation = entry.translationFor(locale)
            if (entry.kind == "title") {
                item {
                    val selected = activeProfile?.plate == entry.name
                    Button(
                        onClick = {
                            scope.launch {
                                val profile = container.profileRepository.ensureActiveProfile()
                                container.profileRepository.save(profile.copy(plate = entry.name))
                                snackbar.showSnackbar(context.getString(R.string.collectible_set_title_done), duration = SnackbarDuration.Short)
                            }
                        },
                        enabled = !selected,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColorsPrimary(),
                    ) {
                        Text(stringResource(if (selected) R.string.collectible_current_title else R.string.collectible_set_title))
                    }
                }
                item {
                    // Show the actual original name; bracket a whitespace-only
                    // name so it stays visible instead of the blank placeholder.
                    val originalName = if (entry.name.isNotEmpty() && entry.name.isBlank()) {
                        "「${entry.name}」"
                    } else {
                        entry.displayName()
                    }
                    InfoCard(R.string.collectible_original, originalName, translation?.name, onCopy, entry.name)
                }
            }
            if (entry.kind == "icon") item {
                val avatarUrl = PresetAvatarUrl.forIcon(entry.id)
                val selected = activeProfile?.avatarPath == null && activeProfile?.avatarUrl == avatarUrl
                Button(
                    onClick = {
                        scope.launch {
                            val profile = container.profileRepository.ensureActiveProfile()
                            container.profileRepository.save(profile.copy(avatarPath = null, avatarUrl = avatarUrl))
                            snackbar.showSnackbar(context.getString(R.string.collectible_set_avatar_done), duration = SnackbarDuration.Short)
                        }
                    },
                    enabled = !selected,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColorsPrimary(),
                ) {
                    Text(stringResource(if (selected) R.string.collectible_current_avatar else R.string.collectible_set_avatar))
                }
            }
            val description = entry.descriptionText()
            if (description.isNotEmpty()) item {
                InfoCard(R.string.collectible_description, description, entry.descriptionText(translation), onCopy)
            }
            entry.condition?.takeIf { it.isNotBlank() }?.let { condition ->
                item { InfoCard(R.string.collectible_condition, condition, translation?.condition, onCopy) }
            }
            if (relatedPartners.isNotEmpty()) {
                item { SectionTitle(R.string.collectible_partners) }
                items(relatedPartners, key = { "partner/${it.id}" }) { partner ->
                    RelatedCollectibleCard(partner, container, onOpenCollectible)
                }
            }
            if (relatedCompanions.isNotEmpty()) {
                item { SectionTitle(R.string.collectible_companions) }
                items(relatedCompanions, key = { "chara/${it.id}" }) { companion ->
                    RelatedCollectibleCard(companion, container, onOpenCollectible)
                }
            }
            if (related.isNotEmpty()) {
                item { SectionTitle(R.string.collectible_songs) }
                items(related) { ref ->
                    val match = lookup.resolve(ref)
                    if (match == null) {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            BasicComponent(
                                onClick = { onOpenUnlisted(AppRoute.UnlistedSong(ref.title, ref.id)) },
                                endActions = { Icon(Icons.Rounded.ChevronRight, contentDescription = null) },
                            ) {
                                UnlistedSongTitle(
                                    ref.title.ifBlank { "ID ${ref.id}" },
                                    MiuixTheme.textStyles.headline1.copy(fontWeight = FontWeight.Medium),
                                )
                                Text(
                                    text = listOfNotNull(ref.id?.let { "ID $it" }, stringResource(R.string.collectible_unlisted))
                                        .joinToString("  ·  "),
                                    style = MiuixTheme.textStyles.body2,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }
                        }
                    } else {
                        val (song, chartType) = match
                        SongCard(
                            song = song,
                            sheets = lookup.bySong[song.songIdentifier].orEmpty(),
                            scoresBySheetKey = scoresBySheetKey,
                            versions = versions,
                            coverImageStore = container.coverImageStore,
                            chartType = chartType,
                            onClick = { onOpenSong(song.songIdentifier, chartType) },
                        )
                    }
                }
            }
        }
        SnackbarHost(
            state = snackbar,
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 12.dp),
        )
    }
}

@Composable
private fun RelatedCollectibleCard(
    item: Collectible,
    container: AppContainer,
    onOpen: (Collectible) -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        BasicComponent(
            onClick = { onOpen(item) },
            endActions = { Icon(Icons.Rounded.ChevronRight, contentDescription = null) },
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(56.dp)) { Artwork(item, container) }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(item.displayName(), style = MiuixTheme.textStyles.body1)
                    Metadata(item)
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(label: Int) {
    SmallTitle(
        text = stringResource(label),
        insideMargin = PaddingValues(start = 4.dp, top = 10.dp),
    )
}

@Composable
private fun Modifier.copyOnTap(value: String, onCopy: ((String) -> Unit)?): Modifier =
    if (onCopy == null) this else clickable(onClickLabel = stringResource(R.string.song_jacket_copy)) {
        onCopy(value)
    }

@Composable
private fun BilingualText(
    value: String,
    translation: String?,
    onCopy: ((String) -> Unit)? = null,
    original: String = value,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            value,
            modifier = Modifier.fillMaxWidth().copyOnTap(original, onCopy),
            style = MiuixTheme.textStyles.body1,
        )
        if (!translation.isNullOrBlank() && translation != value) {
            HorizontalDivider()
            Text(
                translation,
                modifier = Modifier.fillMaxWidth().copyOnTap(translation, onCopy),
                style = MiuixTheme.textStyles.body1,
            )
        }
    }
}

@Composable
private fun InfoCard(
    title: Int,
    value: String,
    translation: String?,
    onCopy: (String) -> Unit,
    original: String = value,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionTitle(title)
        Card(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(16.dp)) {
            SelectionContainer { BilingualText(value, translation, onCopy, original) }
        }
    }
}

@Composable
internal fun UnlistedSongScreen(
    container: AppContainer,
    route: AppRoute.UnlistedSong,
    topPadding: Dp,
    onOpen: (Collectible) -> Unit,
) {
    val records by container.collectibleRepository.items.collectAsStateWithLifecycle(emptyList())
    val linked = remember(records, route) {
        val key = songTitleKey(route.title)
        records.filter { item ->
            item.relatedSongs().any { song ->
                if (route.id != null && song.id != null) route.id == song.id
                else key.isNotEmpty() && songTitleKey(song.title) == key
            }
        }
    }
    val locale = LocalConfiguration.current.locales[0]
    val scroll = rememberLazyListState()
    TrackTopBarContentScroll(scroll)
    LazyColumn(
        state = scroll,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = topPadding + 8.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Card(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(16.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    UnlistedSongTitle(route.title, MiuixTheme.textStyles.title4)
                    route.id?.let { Text("ID $it", style = MiuixTheme.textStyles.footnote1) }
                    Text(stringResource(R.string.collectible_unlisted), color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                }
            }
        }
        if (linked.isNotEmpty()) item { SectionTitle(R.string.collectible_related) }
        items(linked, key = { "${it.kind}/${it.id}" }) { entry ->
            Card(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(14.dp), onClick = { onOpen(entry) }) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (entry.kind == "title") TitleRibbon(entry.displayName(), entry.rare)
                    else Text(entry.displayName())
                    Metadata(entry)
                    entry.condition?.takeIf { it.isNotBlank() }?.let {
                        BilingualText(it, entry.translationFor(locale)?.condition)
                    }
                }
            }
        }
    }
}

@Composable
private fun UnlistedSongTitle(title: String, style: TextStyle) {
    Text(
        text = title,
        style = style,
        modifier = Modifier.fillMaxWidth().fadingMarquee(),
        maxLines = 1,
        softWrap = false,
    )
}
