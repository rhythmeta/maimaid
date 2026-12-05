package org.rhythmeta.maimaid.ui.scorequery

import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items as listItems
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.request.ImageRequest
import java.util.Locale
import org.rhythmeta.maimaid.R
import org.rhythmeta.maimaid.core.data.StaticAssetUrls
import org.rhythmeta.maimaid.core.AppContainer
import org.rhythmeta.maimaid.core.data.ScoreQueryDisplayMode
import org.rhythmeta.maimaid.core.data.ScoreQueryEntry
import org.rhythmeta.maimaid.core.data.ScoreQueryStats
import org.rhythmeta.maimaid.core.data.ScoreRules
import org.rhythmeta.maimaid.ui.catalog.SongJacket
import org.rhythmeta.maimaid.ui.catalog.SongCardTransitionContent
import org.rhythmeta.maimaid.ui.catalog.CoverGridPage
import org.rhythmeta.maimaid.ui.catalog.CatalogPhotoGridState
import org.rhythmeta.maimaid.ui.catalog.rememberCatalogPhotoGridState
import org.rhythmeta.maimaid.ui.catalog.rememberSongCoverNavigation
import org.rhythmeta.maimaid.ui.components.SquircleExtension
import org.rhythmeta.maimaid.ui.components.SongListScrollBar
import org.rhythmeta.maimaid.ui.components.TrackTopBarContentScroll
import org.rhythmeta.maimaid.ui.components.ZoomableCoverGrid
import org.rhythmeta.maimaid.ui.components.ZoomableCoverImage
import org.rhythmeta.maimaid.ui.components.fadingMarquee
import org.rhythmeta.maimaid.ui.components.squircleShape
import org.rhythmeta.maimaid.ui.song.ScoreTintBadge
import org.rhythmeta.maimaid.ui.util.ScoreStatusColors
import org.rhythmeta.maimaid.ui.util.SongVisualUtils
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.VerticalDivider
import top.yukonga.miuix.kmp.squircle.squircleBorder
import top.yukonga.miuix.kmp.squircle.squircleSurface
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun ScoreQueryScreen(
    container: AppContainer,
    viewModel: ScoreQueryViewModel,
    searchExpanded: Boolean,
    contentTopPadding: Dp,
    showFilterDialog: Boolean,
    onDismissFilter: () -> Unit,
    onOpenSong: (String) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val query by viewModel.query.collectAsStateWithLifecycle()
    val browsingGridState = rememberCatalogPhotoGridState(CoverGridPage.ScoreQuery)
    val searchGridState = rememberSaveable(saver = CatalogPhotoGridState.Saver) { CatalogPhotoGridState() }
    val browsingListState = rememberLazyListState()
    val searchListState = rememberLazyListState()
    val gridState = if (searchExpanded) searchGridState else browsingGridState
    val listState = if (searchExpanded) searchListState else browsingListState
    val entries = if (searchExpanded) state.entries else state.browsingEntries
    LaunchedEffect(searchExpanded) {
        if (searchExpanded) searchGridState.zoom = browsingGridState.zoom
    }
    LaunchedEffect(searchExpanded, state.searchText) {
        if (searchExpanded) {
            searchListState.requestScrollToItem(0)
            searchGridState.requestScrollToItem(0)
        }
    }

    // Only display the current query's results, never the unfiltered or previous result.
    if (searchExpanded && (query.isBlank() || state.searchText != query)) return

    when {
        state.isLoading -> ScoreQueryLoading(contentTopPadding)
        state.displayMode == ScoreQueryDisplayMode.Grid -> ScoreQueryGrid(
            entries = entries,
            stats = state.stats,
            container = container,
            gridState = gridState,
            listState = listState,
            showStats = !searchExpanded,
            contentTopPadding = contentTopPadding,
            onOpenSong = onOpenSong,
        )
        else -> ScoreQueryList(
            entries = entries,
            stats = state.stats,
            container = container,
            listState = listState,
            showStats = !searchExpanded,
            contentTopPadding = contentTopPadding,
            onOpenSong = onOpenSong,
        )
    }

    ScoreQueryFilterDialog(
        show = showFilterDialog,
        settings = state.filterSettings,
        onSettingsChange = viewModel::setFilterSettings,
        onReset = viewModel::resetFilters,
        onDismiss = onDismissFilter,
    )
}
@Composable
private fun ScoreQueryGrid(
    entries: List<ScoreQueryEntry>,
    stats: ScoreQueryStats,
    container: AppContainer,
    gridState: CatalogPhotoGridState,
    listState: LazyListState,
    showStats: Boolean,
    contentTopPadding: Dp,
    onOpenSong: (String) -> Unit,
) {
    if (entries.isEmpty()) {
        ScoreQueryList(entries, stats, container, listState, showStats, contentTopPadding, onOpenSong)
        return
    }
    val badgeScale = remember(gridState) {
        {
            gridState.zoom
            gridState.geometry?.let { it.maxCellSize / it.cellSize } ?: 1f
        }
    }
    ZoomableCoverGrid(
        modifier = Modifier.fillMaxSize(),
        contentTopPadding = contentTopPadding,
        contentBottomPadding = 28.dp,
        items = entries,
        state = gridState,
        itemKey = ScoreQueryEntry::sheetKey,
        header = if (showStats) ({
            Box(
                Modifier
                    .fillMaxWidth()
                    .background(MiuixTheme.colorScheme.background)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                ScoreQueryStatsHeader(stats = stats)
            }
        }) else null,
    ) { entry, columns, imageSize, filler ->
        ScoreQueryGridCell(
            entry = entry,
            container = container,
            columns = columns,
            imageSize = imageSize,
            filler = filler,
            animateCoverChanges = gridState.transforming,
            badgeScale = badgeScale,
            enabled = !gridState.transforming && !filler,
            onClick = { onOpenSong(entry.songIdentifier) },
        )
    }
}
@Composable
private fun ScoreQueryList(
    entries: List<ScoreQueryEntry>,
    stats: ScoreQueryStats,
    container: AppContainer,
    listState: LazyListState,
    showStats: Boolean,
    contentTopPadding: Dp,
    onOpenSong: (String) -> Unit,
) {
    TrackTopBarContentScroll(listState)
    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                top = contentTopPadding + 8.dp,
                end = 16.dp,
                bottom = 28.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (showStats) {
                item(key = "stats") {
                    ScoreQueryStatsHeader(stats = stats)
                }
            }
            if (entries.isEmpty()) {
                item(key = "empty") { ScoreQueryEmpty() }
            } else {
                listItems(entries, key = ScoreQueryEntry::sheetKey) { entry ->
                    ScoreQueryListRow(
                        entry = entry,
                        container = container,
                        onClick = { onOpenSong(entry.songIdentifier) },
                    )
                }
            }
        }
        SongListScrollBar(
            state = listState,
            trackPadding = PaddingValues(top = contentTopPadding + 8.dp, bottom = 28.dp),
        )
    }
}

@Composable
private fun ScoreQueryStatsHeader(stats: ScoreQueryStats) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 4.dp),
        cornerRadius = 16.dp,
        insideMargin = PaddingValues(vertical = 14.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ScoreQueryStat(stats.totalPlayed.toString(), stringResource(R.string.score_query_stats_played))
                ScoreQueryStatDivider()
                ScoreQueryStat(stats.sssPlus.toString(), "SSS+")
                ScoreQueryStatDivider()
                ScoreQueryStat(stats.sss.toString(), "SSS")
            }
            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ScoreQueryStat(stats.fcCount.toString(), stringResource(R.string.score_query_stats_fc))
                ScoreQueryStatDivider()
                ScoreQueryStat(stats.apCount.toString(), stringResource(R.string.score_query_stats_ap))
                ScoreQueryStatDivider()
                ScoreQueryStat(stats.fsCount.toString(), stringResource(R.string.score_query_stats_fs))
                ScoreQueryStatDivider()
                ScoreQueryStat(stats.fsdCount.toString(), stringResource(R.string.score_query_stats_fsd))
            }
        }
    }
}

@Composable
private fun ScoreQueryStatDivider() {
    VerticalDivider(modifier = Modifier.height(30.dp))
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.ScoreQueryStat(value: String, label: String) {
    Column(
        modifier = Modifier.weight(1f),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(text = value, style = MiuixTheme.textStyles.title3, fontWeight = FontWeight.Bold)
        Text(
            text = label,
            style = MiuixTheme.textStyles.footnote2,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            maxLines = 1,
        )
    }
}

@Composable
private fun ScoreQueryGridCell(
    entry: ScoreQueryEntry,
    container: AppContainer,
    columns: Int,
    imageSize: Int,
    filler: Boolean,
    animateCoverChanges: Boolean,
    badgeScale: () -> Float,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val context = LocalContext.current
    val darkTheme = SongVisualUtils.isDarkTheme(MiuixTheme.colorScheme.background)
    val difficultyColor = SongVisualUtils.difficultyColor(
        difficulty = entry.difficulty,
        type = entry.type,
        darkTheme = darkTheme,
        brightenDark = true,
    )
    val interactionSource = remember { MutableInteractionSource() }
    val cachedCover = remember(entry.imageName) { container.coverImageStore.fileFor(entry.imageName) }
    val model = remember(context, cachedCover, entry.imageName) {
        ImageRequest.Builder(context)
            .data(cachedCover ?: StaticAssetUrls.coverUrl(entry.imageName))
            .build()
    }
    val cornerRadius = if (columns == 3) 10.dp else 6.dp
    val cardColor = MiuixTheme.colorScheme.onSurface.copy(alpha = 0.05f)
    val coverNavigation = rememberSongCoverNavigation(
        songId = entry.songIdentifier,
        onClick = onClick,
        cornerRadius = cornerRadius,
        key = entry.sheetKey,
        enabled = enabled && !filler,
        cardColor = cardColor,
        cardBorderColor = difficultyColor,
        cardBorderWidth = if (columns == 3) 2.dp else 1.dp,
        cardCornerRadius = cornerRadius,
    )

    SongCardTransitionContent(coverNavigation) { showCover ->
        Box(
            modifier = Modifier
                .aspectRatio(1f)
                .then(if (showCover) coverNavigation.modifier else Modifier)
                .squircleSurface(
                    color = if (showCover) cardColor else Color.Transparent,
                    cornerRadius = cornerRadius,
                    extension = SquircleExtension,
                )
                .then(if (filler) Modifier else Modifier.semantics(mergeDescendants = true) {
                    contentDescription = "${entry.songTitle}, ${entry.rank}"
                })
                .then(
                    if (showCover && !filler) {
                        Modifier.clickable(
                            enabled = enabled,
                            interactionSource = interactionSource,
                            indication = null,
                            role = Role.Button,
                            onClick = coverNavigation::open,
                        )
                    } else {
                        Modifier
                    },
                ),
        ) {
            if (showCover) {
                ZoomableCoverImage(
                    model = cachedCover ?: StaticAssetUrls.coverUrl(entry.imageName),
                    imageSize = imageSize,
                    animateCoverChanges = animateCoverChanges,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(squircleShape(cornerRadius)),
                    onPainterChanged = coverNavigation::onPainter,
                    fallbackPainter = coverNavigation.source.painter,
                )
            }
            if (showCover) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .squircleBorder(
                            width = if (columns == 3) 2.dp else 1.dp,
                            color = difficultyColor,
                            cornerRadius = cornerRadius,
                            extension = SquircleExtension,
                        ),
                )
            }
            Column(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(3.dp)
                    .graphicsLayer {
                        val scale = badgeScale()
                        scaleX = scale
                        scaleY = scale
                        transformOrigin = TransformOrigin(1f, 1f)
                    },
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                ScoreQueryBadge(entry.rank, ScoreStatusColors.rank(entry.rank) ?: MiuixTheme.colorScheme.primary, columns)
                ScoreRules.displayFc(entry.fc)?.let {
                    ScoreQueryBadge(it, ScoreStatusColors.combo(entry.fc) ?: MiuixTheme.colorScheme.primary, columns)
                }
                ScoreRules.displayFs(entry.fs)?.let {
                    ScoreQueryBadge(
                        displaySyncStatus(it),
                        ScoreStatusColors.sync(entry.fs) ?: MiuixTheme.colorScheme.primary,
                        columns,
                    )
                }
            }
        }
    }
}

@Composable
private fun ScoreQueryBadge(text: String, color: Color, columns: Int) {
    Text(
        text = text,
        fontSize = if (columns > 5) 7.sp else 9.sp,
        fontWeight = FontWeight.Black,
        color = Color.White,
        modifier = Modifier
            .squircleSurface(color = color, cornerRadius = 3.dp, extension = SquircleExtension)
            .padding(horizontal = 3.dp, vertical = 1.dp),
        maxLines = 1,
    )
}

@Composable
private fun ScoreQueryListRow(
    entry: ScoreQueryEntry,
    container: AppContainer,
    onClick: () -> Unit,
) {
    val darkTheme = SongVisualUtils.isDarkTheme(MiuixTheme.colorScheme.background)
    val difficultyColor = SongVisualUtils.difficultyColor(
        difficulty = entry.difficulty,
        type = entry.type,
        darkTheme = darkTheme,
        brightenDark = true,
    )
    val interactionSource = remember { MutableInteractionSource() }
    val coverNavigation = rememberSongCoverNavigation(
        songId = entry.songIdentifier,
        onClick = onClick,
        cornerRadius = 9.dp,
        key = entry.sheetKey,
        cardColor = MiuixTheme.colorScheme.surfaceContainer,
        cardCornerRadius = 12.dp,
    )
    SongCardTransitionContent(coverNavigation) { showCover ->
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 76.dp)
                .then(if (showCover) coverNavigation.cardModifier else Modifier)
                .squircleSurface(
                    color = if (showCover) MiuixTheme.colorScheme.surfaceContainer else Color.Transparent,
                    cornerRadius = 12.dp,
                    extension = SquircleExtension,
                )
                .then(
                    if (showCover) {
                        Modifier.clickable(
                            interactionSource = interactionSource,
                            indication = null,
                            role = Role.Button,
                            onClick = coverNavigation::open,
                        )
                    } else {
                        Modifier
                    },
                )
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
        Box(
            Modifier
                .height(44.dp)
                .width(4.dp)
                .squircleSurface(difficultyColor, 2.dp, extension = SquircleExtension),
        )
        Spacer(Modifier.width(10.dp))
        if (showCover) {
            SongJacket(
                entry.imageName,
                container.coverImageStore,
                size = 52.dp,
                cornerRadius = 9.dp,
                navigation = coverNavigation,
            )
        } else {
            Spacer(Modifier.size(52.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = entry.songTitle,
                style = MiuixTheme.textStyles.body1,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Clip,
                modifier = Modifier
                    .fillMaxWidth()
                    .fadingMarquee(),
            )
            Text(
                text = String.format(Locale.ROOT, "%.4f%%", entry.achievement),
                style = MiuixTheme.textStyles.footnote2.copy(fontFamily = FontFamily.Monospace),
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            ScoreQueryStatusBadges(entry)
        }
        Column(
            modifier = Modifier.padding(end = 12.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = entry.rank,
                style = MiuixTheme.textStyles.body1,
                fontWeight = FontWeight.Black,
                color = ScoreStatusColors.rank(entry.rank) ?: MiuixTheme.colorScheme.onSurface,
            )
            Text(
                text = entry.rating.toString(),
                style = MiuixTheme.textStyles.footnote2.copy(fontFamily = FontFamily.Monospace),
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
        }
    }
}

/**
 * DX star / FC / FS tint badges for the list-mode score card, rendered on their own row below the
 * achievement. Badge metrics follow the chunithmd score query list.
 */
@Composable
private fun ScoreQueryStatusBadges(entry: ScoreQueryEntry) {
    val stars = ScoreRules.dxStars(entry.dxScore, entry.maxDxScore)
    val combo = ScoreRules.displayFc(entry.fc)
    val sync = ScoreRules.displayFs(entry.fs)?.let(::displaySyncStatus)
    if (stars == 0 && combo == null && sync == null) return
    Row(
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (stars > 0) {
            ScoreTintBadge(
                text = "$stars ★",
                color = ScoreStatusColors.DxStar,
                fontSize = 9.sp,
            )
        }
        combo?.let {
            ScoreTintBadge(
                text = it,
                color = ScoreStatusColors.combo(entry.fc) ?: MiuixTheme.colorScheme.onSurfaceVariantSummary,
                fontSize = 9.sp,
            )
        }
        sync?.let {
            ScoreTintBadge(
                text = it,
                color = ScoreStatusColors.sync(entry.fs) ?: MiuixTheme.colorScheme.onSurfaceVariantSummary,
                fontSize = 9.sp,
            )
        }
    }
}

private fun displaySyncStatus(status: String): String = if (status == "S") "SYNC" else status

@Composable
private fun ScoreQueryLoading(contentTopPadding: Dp) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = contentTopPadding),
        contentAlignment = Alignment.Center,
    ) {
        CircularProgressIndicator(size = 28.dp, strokeWidth = 3.dp)
    }
}

@Composable
private fun ScoreQueryEmpty() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(240.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = stringResource(R.string.score_query_empty),
            style = MiuixTheme.textStyles.body1,
            color = MiuixTheme.colorScheme.onBackgroundVariant,
        )
    }
}
