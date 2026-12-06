package org.rhythmeta.maimaid.ui.scorequery

import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.request.ImageRequest
import kotlin.math.roundToInt
import org.rhythmeta.maimaid.R
import org.rhythmeta.maimaid.core.data.StaticAssetUrls
import org.rhythmeta.maimaid.core.AppContainer
import org.rhythmeta.maimaid.core.data.ScoreQueryDisplayMode
import org.rhythmeta.maimaid.core.data.ScoreQueryEntry
import org.rhythmeta.maimaid.core.data.ScoreRules
import org.rhythmeta.maimaid.core.database.GameVersionEntity
import org.rhythmeta.maimaid.core.database.SongCategoryEntity
import org.rhythmeta.maimaid.ui.catalog.SongCardTransitionContent
import org.rhythmeta.maimaid.ui.catalog.CoverGridPage
import org.rhythmeta.maimaid.ui.catalog.CatalogPhotoGridState
import org.rhythmeta.maimaid.ui.catalog.rememberCatalogPhotoGridState
import org.rhythmeta.maimaid.ui.catalog.rememberSongCoverNavigation
import org.rhythmeta.maimaid.ui.components.ScoreEntryCard
import org.rhythmeta.maimaid.ui.components.ScoreEntryCardData
import org.rhythmeta.maimaid.ui.components.SquircleExtension
import org.rhythmeta.maimaid.ui.components.SongListScrollBar
import org.rhythmeta.maimaid.ui.components.TrackTopBarContentScroll
import org.rhythmeta.maimaid.ui.components.ZoomableCoverGrid
import org.rhythmeta.maimaid.ui.components.ZoomableCoverImage
import org.rhythmeta.maimaid.ui.components.squircleShape
import org.rhythmeta.maimaid.ui.util.ScoreStatusColors
import org.rhythmeta.maimaid.ui.util.SongVisualUtils
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.squircle.squircleBackground
import top.yukonga.miuix.kmp.squircle.squircleBorder
import top.yukonga.miuix.kmp.squircle.squircleSurface
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun ScoreQueryScreen(
    container: AppContainer,
    viewModel: ScoreQueryViewModel,
    categories: List<SongCategoryEntity>,
    versions: List<GameVersionEntity>,
    searchExpanded: Boolean,
    contentTopPadding: Dp,
    showFilterDialog: Boolean,
    onDismissFilter: () -> Unit,
    onOpenSong: (String) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val query by viewModel.query.collectAsStateWithLifecycle()
    val summaryTab by viewModel.summaryTab.collectAsStateWithLifecycle()
    // 分类按 sortOrder 升序、版本按 sortOrder 降序（最新在前），和曲库筛选顺序一致。
    val categoryOptions = remember(categories) {
        categories.sortedBy(SongCategoryEntity::sortOrder).map(SongCategoryEntity::name)
    }
    val versionOptions = remember(versions) {
        versions.sortedByDescending(GameVersionEntity::sortOrder).map(GameVersionEntity::name)
    }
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
            container = container,
            gridState = gridState,
            listState = listState,
            showStats = !searchExpanded,
            contentTopPadding = contentTopPadding,
            summaryTab = summaryTab,
            onSummaryTabSelected = viewModel::setSummaryTab,
            onOpenSong = onOpenSong,
        )
        else -> ScoreQueryList(
            entries = entries,
            container = container,
            listState = listState,
            showStats = !searchExpanded,
            contentTopPadding = contentTopPadding,
            summaryTab = summaryTab,
            onSummaryTabSelected = viewModel::setSummaryTab,
            onOpenSong = onOpenSong,
        )
    }

    ScoreQueryFilterDialog(
        show = showFilterDialog,
        settings = state.filterSettings,
        categories = categoryOptions,
        versions = versionOptions,
        onSettingsChange = viewModel::setFilterSettings,
        onReset = viewModel::resetFilters,
        onDismiss = onDismissFilter,
    )
}
@Composable
private fun ScoreQueryGrid(
    entries: List<ScoreQueryEntry>,
    container: AppContainer,
    gridState: CatalogPhotoGridState,
    listState: LazyListState,
    showStats: Boolean,
    contentTopPadding: Dp,
    summaryTab: Int,
    onSummaryTabSelected: (Int) -> Unit,
    onOpenSong: (String) -> Unit,
) {
    if (entries.isEmpty()) {
        ScoreQueryList(
            entries,
            container,
            listState,
            showStats,
            contentTopPadding,
            summaryTab,
            onSummaryTabSelected,
            onOpenSong,
        )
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
                ScoreQuerySummaryCard(
                    entries = entries,
                    selectedTab = summaryTab,
                    onTabSelected = onSummaryTabSelected,
                )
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
    container: AppContainer,
    listState: LazyListState,
    showStats: Boolean,
    contentTopPadding: Dp,
    summaryTab: Int,
    onSummaryTabSelected: (Int) -> Unit,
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
                    ScoreQuerySummaryCard(
                        entries = entries,
                        selectedTab = summaryTab,
                        onTabSelected = onSummaryTabSelected,
                    )
                }
            }
            if (entries.isEmpty()) {
                item(key = "empty") { ScoreQueryEmpty() }
            } else {
                listItems(entries, key = ScoreQueryEntry::sheetKey) { entry ->
                    ScoreEntryCard(
                        entry = ScoreEntryCardData(
                            sheetKey = entry.sheetKey,
                            songIdentifier = entry.songIdentifier,
                            title = entry.songTitle,
                            imageName = entry.imageName,
                            achievement = entry.achievement,
                            rating = entry.rating,
                            level = entry.level,
                            difficulty = entry.difficulty,
                            type = entry.type,
                            dxScore = entry.dxScore,
                            maxDxScore = entry.maxDxScore,
                            fc = entry.fc,
                            fs = entry.fs,
                            playCount = entry.playCount,
                        ),
                        coverImageStore = container.coverImageStore,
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
            ScoreQueryGridBadge(
                entry = entry,
                darkTheme = darkTheme,
                compact = columns == 5,
                cornerRadius = cornerRadius,
                badgeScale = badgeScale,
                modifier = Modifier.align(Alignment.BottomEnd),
            )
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
        }
    }
}

@Composable
private fun ScoreQueryGridBadge(
    entry: ScoreQueryEntry,
    darkTheme: Boolean,
    compact: Boolean,
    cornerRadius: Dp,
    badgeScale: () -> Float,
    modifier: Modifier = Modifier,
) {
    val colors = MiuixTheme.colorScheme
    val rankTint = ScoreStatusColors.rank(entry.rank) ?: colors.onSurfaceVariantSummary
    val rankText = ScoreStatusColors.rank(entry.rank, highContrastOnLight = !darkTheme) ?: rankTint
    val labels = buildList {
        add(entry.rank to rankText)
        ScoreRules.displayFc(entry.fc)?.let {
            add(it to (ScoreStatusColors.combo(entry.fc) ?: colors.onSurfaceVariantActions))
        }
        ScoreRules.displayFs(entry.fs)?.let {
            add(displaySyncStatus(it) to (ScoreStatusColors.sync(entry.fs) ?: colors.onSurfaceVariantActions))
        }
        entry.playCount?.let { add("PC: $it" to ScoreStatusColors.PlayCount) }
    }
    val background = rankTint.copy(alpha = 0.13f).compositeOver(colors.surfaceContainer.copy(alpha = 1f))

    FlowRow(
        modifier = modifier
            .layout { measurable, constraints ->
                val scale = badgeScale()
                // Wrap against the visible cell width after compensating for grid zoom.
                val badge = measurable.measure(
                    constraints.copy(
                        maxWidth = (constraints.maxWidth / scale).toInt(),
                        maxHeight = (constraints.maxHeight / scale).toInt(),
                    ),
                )
                layout((badge.width * scale).roundToInt(), (badge.height * scale).roundToInt()) {
                    badge.placeWithLayer(0, 0) {
                        scaleX = scale
                        scaleY = scale
                        transformOrigin = TransformOrigin(0f, 0f)
                    }
                }
            }
            .squircleBackground(
                color = background,
                topStart = 5.dp,
                topEnd = 0.dp,
                bottomEnd = 0.dp,
                bottomStart = 0.dp,
                extension = SquircleExtension,
            )
            .padding(start = 5.dp, top = 2.dp, end = cornerRadius, bottom = 3.dp),
        horizontalArrangement = Arrangement.spacedBy(if (compact) 3.dp else 5.dp, Alignment.End),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        val badgeStyle = MiuixTheme.textStyles.footnote2
        val textStyle = if (compact) {
            badgeStyle.copy(fontSize = 7.sp, lineHeight = 9.sp)
        } else {
            badgeStyle.copy(fontSize = 9.sp)
        }
        for ((label, color) in labels) {
            Text(
                text = label,
                style = textStyle,
                fontWeight = FontWeight.Bold,
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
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
