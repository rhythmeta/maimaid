package org.rhythmeta.maimaid.ui.constanttable

import android.content.Context
import android.util.Log
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import coil.request.ImageRequest
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.rhythmeta.maimaid.R
import org.rhythmeta.maimaid.core.data.StaticAssetUrls
import org.rhythmeta.maimaid.core.AppContainer
import org.rhythmeta.maimaid.core.data.ConstantTableEntry
import org.rhythmeta.maimaid.core.data.ConstantTableSection
import org.rhythmeta.maimaid.core.data.ScoreRules
import org.rhythmeta.maimaid.ui.components.GridScoreBadge
import org.rhythmeta.maimaid.ui.components.GridScoreBadgeCorner
import org.rhythmeta.maimaid.ui.components.GridScoreBadgeLabel
import org.rhythmeta.maimaid.ui.components.SongListScrollBar
import org.rhythmeta.maimaid.ui.components.SquircleExtension
import org.rhythmeta.maimaid.ui.components.TrackTopBarContentScroll
import org.rhythmeta.maimaid.ui.components.squircleShape
import org.rhythmeta.maimaid.ui.catalog.CatalogFilterDialog
import org.rhythmeta.maimaid.ui.catalog.SongCardTransitionContent
import org.rhythmeta.maimaid.ui.catalog.rememberSongCoverNavigation
import org.rhythmeta.maimaid.ui.util.ScoreStatusColors
import org.rhythmeta.maimaid.ui.util.SongVisualUtils
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Slider
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.SnackbarDuration
import top.yukonga.miuix.kmp.basic.SnackbarHost
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.squircle.squircleBorder
import top.yukonga.miuix.kmp.squircle.squircleSurface
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun ConstantTableScreen(
    container: AppContainer,
    contentTopPadding: Dp,
    listState: LazyListState,
    categories: List<String>,
    versions: List<String>,
    showFilterDialog: Boolean,
    onDismissFilter: () -> Unit,
    onOpenSong: (String) -> Unit,
) {
    val viewModel = viewModel<ConstantTableViewModel>(factory = ConstantTableViewModel.Factory(container))
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    TrackTopBarContentScroll(listState)
    val snackbarHostState = remember { SnackbarHostState() }
    val darkTheme = SongVisualUtils.isDarkTheme(MiuixTheme.colorScheme.background)
    var exportAction by remember { mutableStateOf<ConstantTableExportAction?>(null) }
    val exportImage: (ConstantTableExportAction) -> Unit = { action ->
        if (exportAction == null && !state.isRangePending && state.sections.isNotEmpty()) {
            val snapshot = state
            exportAction = action
            scope.launch {
                val message = try {
                    exportConstantTable(context, action, snapshot, container, darkTheme)
                    if (action == ConstantTableExportAction.SaveToGallery) R.string.best50_saved_to_gallery else null
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    Log.w("ConstantTableExport", "Unable to export constant table image", error)
                    R.string.constant_table_export_failed
                } finally {
                    exportAction = null
                }
                if (message != null) {
                    snackbarHostState.showSnackbar(context.getString(message), duration = SnackbarDuration.Short)
                }
            }
        }
    }
    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                top = contentTopPadding + 12.dp,
                end = 16.dp,
                bottom = 32.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (state.isLoading) {
                item(key = "loading") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 64.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator()
                    }
                }
            } else {
                item(key = "settings") {
                    ConstantTableSettings(
                        minLevel = state.selectedMinLevel,
                        maxLevel = state.selectedMaxLevel,
                        includeScores = state.includeScores,
                        utageOnly = state.utageOnly,
                        onMinimumLevelChange = viewModel::setMinimumLevel,
                        onMaximumLevelChange = viewModel::setMaximumLevel,
                        onConstantRangeChangeFinished = viewModel::finishConstantRangeChange,
                        onIncludeScoresChange = viewModel::setIncludeScores,
                        onUtageOnlyChange = viewModel::setUtageOnly,
                    )
                }
                item(key = "export") {
                    Row(
                        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        ConstantTableExportAction.entries.forEach { action ->
                            Button(
                                onClick = { exportImage(action) },
                                enabled = state.sections.isNotEmpty() && !state.isRangePending && exportAction == null,
                                modifier = Modifier.weight(1f).fillMaxHeight(),
                                colors = if (action == ConstantTableExportAction.SaveToGallery) {
                                    ButtonDefaults.buttonColors(
                                        color = MiuixTheme.colorScheme.secondaryContainer,
                                        contentColor = MiuixTheme.colorScheme.onSecondaryContainer,
                                    )
                                } else ButtonDefaults.buttonColorsPrimary(),
                                insideMargin = PaddingValues(horizontal = 8.dp, vertical = 14.dp),
                            ) {
                                if (exportAction == action) {
                                    CircularProgressIndicator(size = 20.dp, strokeWidth = 2.dp)
                                } else {
                                    Icon(
                                        if (action == ConstantTableExportAction.SaveToGallery) Icons.Rounded.SaveAlt else Icons.Rounded.Share,
                                        contentDescription = null,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                Text(
                                    text = stringResource(
                                        if (action == ConstantTableExportAction.SaveToGallery) R.string.best50_save_to_gallery
                                        else R.string.constant_table_export,
                                    ),
                                    modifier = Modifier.padding(start = 8.dp),
                                )
                            }
                        }
                    }
                }
                if (state.sections.isEmpty()) {
                    item(key = "empty") { ConstantTableEmpty(utageOnly = state.utageOnly) }
                }
                state.sections.forEachIndexed { index, section ->
                    item(key = "section-${section.levelLabel}") {
                        ConstantTableSectionView(
                            section = section,
                            index = index,
                            includeScores = state.includeScores,
                            container = container,
                            onOpenSong = onOpenSong,
                        )
                    }
                }
            }
        }
        SongListScrollBar(
            state = listState,
            trackPadding = PaddingValues(top = contentTopPadding + 12.dp, bottom = 32.dp),
        )
        SnackbarHost(
            state = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 12.dp),
        )
    }
    CatalogFilterDialog(
        show = showFilterDialog,
        settings = state.filterSettings,
        categories = categories,
        versions = versions,
        includeDifficultyAndType = false,
        onSettingsChange = viewModel::setFilterSettings,
        onDismiss = onDismissFilter,
    )
}

@Composable
private fun ConstantTableSettings(
    minLevel: Double,
    maxLevel: Double,
    includeScores: Boolean,
    utageOnly: Boolean,
    onMinimumLevelChange: (Double) -> Unit,
    onMaximumLevelChange: (Double) -> Unit,
    onConstantRangeChangeFinished: () -> Unit,
    onIncludeScoresChange: (Boolean) -> Unit,
    onUtageOnlyChange: (Boolean) -> Unit,
) {
    SmallTitle(
        text = stringResource(R.string.constant_table_settings),
        insideMargin = PaddingValues(horizontal = 4.dp, vertical = 6.dp),
    )
    Card(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 16.dp,
        insideMargin = PaddingValues(0.dp),
        colors = CardDefaults.defaultColors(color = MiuixTheme.colorScheme.surfaceContainer),
    ) {
        Column {
            Column(
                modifier = Modifier.padding(start = 16.dp, top = 14.dp, end = 16.dp, bottom = 2.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ConstantTableLevelSlider(
                    label = stringResource(R.string.constant_table_minimum_level),
                    value = minLevel,
                    enabled = !utageOnly,
                    onValueChange = onMinimumLevelChange,
                    onValueChangeFinished = onConstantRangeChangeFinished,
                )
                ConstantTableLevelSlider(
                    label = stringResource(R.string.constant_table_maximum_level),
                    value = maxLevel,
                    enabled = !utageOnly,
                    onValueChange = onMaximumLevelChange,
                    onValueChangeFinished = onConstantRangeChangeFinished,
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Switch) { onIncludeScoresChange(!includeScores) }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.constant_table_include_scores),
                        style = MiuixTheme.textStyles.body1,
                    )
                    Text(
                        text = stringResource(R.string.constant_table_include_scores_summary),
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
                Switch(checked = includeScores, onCheckedChange = onIncludeScoresChange)
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Switch) { onUtageOnlyChange(!utageOnly) }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(
                        if (utageOnly) R.string.constant_table_utage_only else R.string.constant_table_regular_only,
                    ),
                    style = MiuixTheme.textStyles.body1,
                    modifier = Modifier.weight(1f),
                )
                Switch(checked = utageOnly, onCheckedChange = onUtageOnlyChange)
            }
        }
    }
}

@Composable
private fun ConstantTableLevelSlider(
    label: String,
    value: Double,
    enabled: Boolean,
    onValueChange: (Double) -> Unit,
    onValueChangeFinished: () -> Unit,
) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = label,
                style = MiuixTheme.textStyles.body1,
                color = if (enabled) MiuixTheme.colorScheme.onSurface else MiuixTheme.colorScheme.disabledOnSecondaryVariant,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = String.format(Locale.getDefault(), "%.1f", value),
                style = MiuixTheme.textStyles.body1,
                color = if (enabled) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.disabledOnSecondaryVariant,
            )
        }
        Slider(
            enabled = enabled,
            value = value.toFloat(),
            onValueChange = { onValueChange(it.toDouble()) },
            onValueChangeFinished = onValueChangeFinished,
            valueRange = 1f..15f,
            steps = 139,
            modifier = Modifier.fillMaxWidth().padding(top = 10.dp).semantics { contentDescription = label },
        )
    }
}

@Composable
private fun ConstantTableSectionView(
    section: ConstantTableSection,
    index: Int,
    includeScores: Boolean,
    container: AppContainer,
    onOpenSong: (String) -> Unit,
) {
    val levelColor = constantLevelColor(section.levelLabel, index)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = section.levelLabel,
                style = MiuixTheme.textStyles.title3,
                fontWeight = FontWeight.Bold,
                color = levelColor,
            )
            Text(
                text = stringResource(R.string.constant_table_section_count, section.entries.size),
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                modifier = Modifier.padding(start = 8.dp),
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .squircleSurface(
                    color = MiuixTheme.colorScheme.surfaceContainer.copy(alpha = if (index % 2 == 0) 0.82f else 0.62f),
                    cornerRadius = 14.dp,
                    extension = SquircleExtension,
                )
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            section.entries.chunked(PreviewColumns).forEach { rowEntries ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    rowEntries.forEach { entry ->
                        Box(modifier = Modifier.weight(1f)) {
                            ConstantTableJacket(
                                entry = entry,
                                includeScores = includeScores,
                                container = container,
                                onClick = { onOpenSong(entry.songIdentifier) },
                            )
                        }
                    }
                    repeat(PreviewColumns - rowEntries.size) { Box(modifier = Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun ConstantTableJacket(
    entry: ConstantTableEntry,
    includeScores: Boolean,
    container: AppContainer,
    onClick: () -> Unit,
) {
    val context = LocalContext.current
    val darkTheme = SongVisualUtils.isDarkTheme(MiuixTheme.colorScheme.background)
    val difficultyColor = if (entry.isUtage) SongVisualUtils.utageColor(darkTheme)
    else SongVisualUtils.difficultyColor(entry.difficulty, entry.type, darkTheme)
    val cachedCover = remember(entry.imageName) { container.coverImageStore.fileFor(entry.imageName) }
    val coverModel = remember(context, cachedCover, entry.imageName) {
        ImageRequest.Builder(context)
            .data(cachedCover ?: StaticAssetUrls.coverUrl(entry.imageName))
            .build()
    }
    val coverNavigation = rememberSongCoverNavigation(
        songId = entry.songIdentifier,
        onClick = onClick,
        cornerRadius = 9.dp,
        key = entry.songIdentifier,
        cardBorderColor = difficultyColor,
        cardBorderWidth = 1.5.dp,
        cardCornerRadius = 9.dp,
    )
    SongCardTransitionContent(coverNavigation) { showCover ->
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .then(if (showCover) coverNavigation.modifier else Modifier)
                .then(
                    if (showCover) {
                        Modifier
                            .semantics { contentDescription = entry.songTitle }
                            .clickable(onClick = coverNavigation::open)
                    } else {
                        Modifier
                    },
                )
                .clip(squircleShape(9.dp)),
        ) {
            if (showCover) {
                AsyncImage(
                    model = coverModel,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                    onSuccess = { result -> coverNavigation.onPainter(result.painter) },
                )
            }
            if (entry.isUtage) {
                Box(modifier = Modifier.align(Alignment.TopStart).padding(4.dp)) {
                    ConstantTableBadge(entry.utageKind ?: stringResource(R.string.constant_table_utage_badge), difficultyColor)
                }
            }
            if (includeScores) {
                val fallback = MiuixTheme.colorScheme.onSurfaceVariantActions
                entry.rank?.let { rank ->
                    val tint = ScoreStatusColors.rank(rank) ?: fallback
                    GridScoreBadge(
                        labels = listOf(GridScoreBadgeLabel(rank, tint)),
                        panelTint = tint,
                        compact = true,
                        cornerRadius = 9.dp,
                        modifier = Modifier.align(Alignment.BottomEnd),
                    )
                }
                entry.fc?.let { fc ->
                    val tint = ScoreStatusColors.combo(fc) ?: fallback
                    GridScoreBadge(
                        labels = listOf(GridScoreBadgeLabel(ScoreRules.displayFc(fc) ?: fc.uppercase(), tint)),
                        panelTint = tint,
                        compact = true,
                        cornerRadius = 9.dp,
                        corner = GridScoreBadgeCorner.BottomStart,
                        modifier = Modifier.align(Alignment.BottomStart),
                    )
                }
                entry.fs?.let { fs ->
                    val tint = ScoreStatusColors.sync(fs) ?: fallback
                    val normalized = ScoreRules.displayFs(fs) ?: fs.uppercase()
                    GridScoreBadge(
                        labels = listOf(GridScoreBadgeLabel(if (normalized == "S") "SYNC" else normalized, tint)),
                        panelTint = tint,
                        compact = true,
                        cornerRadius = 9.dp,
                        corner = GridScoreBadgeCorner.TopEnd,
                        modifier = Modifier.align(Alignment.TopEnd),
                    )
                }
            }
            if (showCover) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .squircleBorder(
                            width = 1.5.dp,
                            color = difficultyColor,
                            cornerRadius = 9.dp,
                            extension = SquircleExtension,
                        ),
                )
            }
        }
    }
}

@Composable
private fun ConstantTableBadge(text: String, color: Color?) {
    val resolved = color ?: MiuixTheme.colorScheme.onSurfaceVariantActions
    Text(
        text = text,
        color = Color.White,
        style = MiuixTheme.textStyles.footnote2.copy(fontSize = 7.sp),
        fontWeight = FontWeight.Bold,
        modifier = Modifier
            .squircleSurface(color = resolved.copy(alpha = 0.96f), cornerRadius = 3.dp)
            .padding(horizontal = 3.dp, vertical = 1.dp),
    )
}

@Composable
private fun ConstantTableEmpty(utageOnly: Boolean) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 64.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            stringResource(if (utageOnly) R.string.constant_table_utage_empty else R.string.constant_table_range_empty),
            style = MiuixTheme.textStyles.title3,
        )
        Text(
            stringResource(
                if (utageOnly) R.string.constant_table_utage_empty_description else R.string.constant_table_range_empty_description,
            ),
            style = MiuixTheme.textStyles.body2,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
    }
}

private enum class ConstantTableExportAction { SaveToGallery, Share }

private suspend fun exportConstantTable(
    context: Context,
    action: ConstantTableExportAction,
    state: ConstantTableUiState,
    container: AppContainer,
    darkTheme: Boolean,
) {
    val file = checkNotNull(ConstantTableImageExporter.renderToCache(
        context = context,
        minLevel = state.selectedMinLevel,
        maxLevel = state.selectedMaxLevel,
        sections = state.sections,
        includeScores = state.includeScores,
        coverImageStore = container.coverImageStore,
        darkTheme = darkTheme,
        filterSettings = state.filterSettings,
        server = state.response.server,
        version = state.response.version,
    )) { "Unable to render constant table image" }
    when (action) {
        ConstantTableExportAction.SaveToGallery -> try {
            ConstantTableImageActions.saveToGallery(context, file)
        } finally {
            file.delete()
        }
        ConstantTableExportAction.Share -> context.startActivity(ConstantTableImageActions.chooserIntent(context, file))
    }
}

private fun constantLevelColor(label: String, index: Int): Color = when (((label.toDoubleOrNull() ?: 0.0) * 10).toInt() % 10) {
    0, 5 -> Color(0xFFD34A63)
    1, 6 -> Color(0xFF4D78FF)
    2, 7 -> Color(0xFF3F9B74)
    3, 8 -> Color(0xFFB45BFF)
    else -> if (index % 2 == 0) Color(0xFFC84A7B) else Color(0xFF5489FF)
}

private const val PreviewColumns = 5
