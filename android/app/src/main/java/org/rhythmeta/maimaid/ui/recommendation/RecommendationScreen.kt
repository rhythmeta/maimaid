package org.rhythmeta.maimaid.ui.recommendation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import org.rhythmeta.maimaid.R
import org.rhythmeta.maimaid.core.AppContainer
import org.rhythmeta.maimaid.core.data.RecommendationResult
import org.rhythmeta.maimaid.ui.components.ScoreEntryCard
import org.rhythmeta.maimaid.ui.components.ScoreEntryCardData
import org.rhythmeta.maimaid.ui.components.ScoreEntryCardTarget
import org.rhythmeta.maimaid.ui.components.SongListScrollBar
import org.rhythmeta.maimaid.ui.components.rememberTopBarLazyListState
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.TabRowWithContour
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import androidx.compose.ui.res.stringResource

@Composable
internal fun RecommendationScreen(
    container: AppContainer,
    contentTopPadding: Dp,
    selectedPage: Int,
    onOpenSong: (String) -> Unit,
) {
    val viewModel: RecommendationViewModel = viewModel(
        factory = RecommendationViewModel.Factory(container),
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    var visibleNewCount by remember { mutableIntStateOf(PageSize) }
    var visibleOldCount by remember { mutableIntStateOf(PageSize) }
    val results = if (selectedPage == RecommendationNewPage) state.response.b15 else state.response.b35
    val visibleCount = if (selectedPage == RecommendationNewPage) visibleNewCount else visibleOldCount
    val visibleResults = remember(results, visibleCount) { results.take(visibleCount) }
    val listState = rememberTopBarLazyListState()
    val shouldLoadMore by remember(results, visibleCount, listState) {
        derivedStateOf {
            visibleCount < results.size &&
                (listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0) >= visibleResults.lastIndex
        }
    }

    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore) {
            if (selectedPage == RecommendationNewPage) {
                visibleNewCount = (visibleNewCount + PageSize).coerceAtMost(results.size)
            } else {
                visibleOldCount = (visibleOldCount + PageSize).coerceAtMost(results.size)
            }
        }
    }
    LaunchedEffect(selectedPage) {
        listState.scrollToItem(0)
    }
    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = contentTopPadding + 12.dp,
                bottom = 96.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when {
                state.isLoading -> item(key = "loading", contentType = "state") {
                    RecommendationLoading()
                }
                results.isEmpty() -> item(key = "empty", contentType = "state") {
                    RecommendationEmpty()
                }
                else -> {
                    items(
                        items = visibleResults,
                        key = { it.sheet.sheetKey },
                        contentType = { "recommendation" },
                    ) { result ->
                        RecommendationRow(
                            result = result,
                            container = container,
                            onClick = { onOpenSong(result.song.songIdentifier) },
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                    }
                }
            }
        }
        SongListScrollBar(
            state = listState,
            trackPadding = PaddingValues(top = contentTopPadding + 12.dp, bottom = 96.dp),
        )
    }
}

@Composable
internal fun RecommendationPageSwitcher(
    selectedPage: Int,
    visible: Boolean,
    onSelectedPageChange: (Int) -> Unit,
) {
    AnimatedVisibility(
        visible = visible,
        enter = expandVertically(expandFrom = Alignment.Top) + fadeIn(),
        exit = shrinkVertically(shrinkTowards = Alignment.Top) + fadeOut(),
    ) {
        TabRowWithContour(
            tabs = listOf(
                stringResource(R.string.recommendation_section_new),
                stringResource(R.string.recommendation_section_old),
            ),
            selectedTabIndex = selectedPage,
            onTabSelected = onSelectedPageChange,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            minWidth = 112.dp,
            maxWidth = 180.dp,
        )
    }
}

@Composable
private fun RecommendationLoading() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(360.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        CircularProgressIndicator(size = 28.dp, strokeWidth = 3.dp)
        Spacer(Modifier.height(12.dp))
        Text(
            text = stringResource(R.string.recommendation_loading),
            style = MiuixTheme.textStyles.body2,
            color = MiuixTheme.colorScheme.onBackgroundVariant,
        )
    }
}

@Composable
private fun RecommendationEmpty() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(360.dp)
            .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = stringResource(R.string.recommendation_empty_title),
            style = MiuixTheme.textStyles.title2,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.recommendation_empty_description),
            style = MiuixTheme.textStyles.body2,
            color = MiuixTheme.colorScheme.onBackgroundVariant,
        )
    }
}

@Composable
private fun RecommendationRow(
    result: RecommendationResult,
    container: AppContainer,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ScoreEntryCard(
        entry = ScoreEntryCardData(
            sheetKey = result.sheet.sheetKey,
            songIdentifier = result.song.songIdentifier,
            title = result.song.title,
            imageName = result.song.imageName,
            achievement = result.currentAchievement,
            rating = result.potentialRating,
            level = result.constant,
            difficulty = result.sheet.difficulty,
            type = result.sheet.type,
            dxScore = 0,
            maxDxScore = 0,
            fc = null,
            fs = null,
        ),
        coverImageStore = container.coverImageStore,
        modifier = modifier,
        target = ScoreEntryCardTarget(rank = result.targetRank, ratingGain = result.potentialGain),
        onClick = onClick,
    )
}

internal const val RecommendationNewPage = 0
private const val PageSize = 10
