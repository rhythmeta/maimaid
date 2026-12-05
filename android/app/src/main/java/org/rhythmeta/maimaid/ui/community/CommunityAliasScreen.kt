package org.rhythmeta.maimaid.ui.community

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.ThumbDown
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import org.rhythmeta.maimaid.R
import org.rhythmeta.maimaid.core.AppContainer
import org.rhythmeta.maimaid.core.data.CommunityAliasModeration
import org.rhythmeta.maimaid.core.data.CommunityAliasApprovedItem
import org.rhythmeta.maimaid.core.data.CommunityAliasVotingBoardItem
import org.rhythmeta.maimaid.core.database.SongEntity
import org.rhythmeta.maimaid.ui.catalog.SongJacket
import org.rhythmeta.maimaid.ui.catalog.SongCardTransitionContent
import org.rhythmeta.maimaid.ui.catalog.rememberSongCoverNavigation
import org.rhythmeta.maimaid.ui.components.SongListScrollBar
import org.rhythmeta.maimaid.ui.components.SquircleExtension
import org.rhythmeta.maimaid.ui.components.TrackTopBarContentScroll
import org.rhythmeta.maimaid.ui.components.fadingMarquee
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.PullToRefresh
import top.yukonga.miuix.kmp.basic.SnackbarDuration
import top.yukonga.miuix.kmp.basic.SnackbarHost
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.basic.TabRowWithContour
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.squircle.squircleSurface
import top.yukonga.miuix.kmp.window.WindowDialog
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun CommunityAliasScreen(
    container: AppContainer,
    songs: List<SongEntity>,
    contentTopPadding: Dp,
    listState: LazyListState,
    selectedPage: Int = CommunityAliasCandidatesPage,
    onOpenSong: (String) -> Unit,
) {
    val viewModel = viewModel<CommunityAliasBoardViewModel>(
        factory = CommunityAliasBoardViewModel.Factory(container),
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    val session by container.backendSessionManager.state.collectAsStateWithLifecycle()
    val songsById = remember(songs) { songs.associateBy(SongEntity::songIdentifier) }
    val candidateGroups = remember(state.items, songsById) {
        state.items
            .groupBy(CommunityAliasVotingBoardItem::songIdentifier)
            .entries
            .sortedBy { (songIdentifier, _) ->
                songsById[songIdentifier]?.title?.lowercase() ?: songIdentifier.lowercase()
            }
    }
    // The approved board reads newest first: aliases inside a song are ordered by approval time,
    // and songs by their most recent approval. Entries without a timestamp fall back to the end.
    val approvedGroups = remember(state.approvedItems, songsById) {
        state.approvedItems
            .groupBy(CommunityAliasApprovedItem::songIdentifier)
            .mapValues { (_, aliases) ->
                aliases.sortedWith(
                    compareByDescending<CommunityAliasApprovedItem> { it.approvedAt ?: Instant.MIN }
                        .thenBy(CommunityAliasApprovedItem::aliasText),
                )
            }
            .entries
            .sortedWith(
                compareByDescending<Map.Entry<String, List<CommunityAliasApprovedItem>>> { entry ->
                    entry.value.maxOfOrNull { it.approvedAt ?: Instant.MIN } ?: Instant.MIN
                }.thenBy { entry ->
                    songsById[entry.key]?.title?.lowercase() ?: entry.key.lowercase()
                },
            )
    }
    // The tabs hold different boards; switching starts at the top of the selected one instead of
    // keeping the scroll offset of the board that was visible before. Entering the page keeps its
    // restored position.
    var lastPage by remember { mutableIntStateOf(selectedPage) }
    LaunchedEffect(selectedPage) {
        if (selectedPage != lastPage) {
            lastPage = selectedPage
            listState.scrollToItem(0)
        }
    }
    TrackTopBarContentScroll(listState)
    val voteUpdated = stringResource(R.string.community_alias_vote_updated)
    val voteFailed = stringResource(R.string.community_alias_vote_failed)
    val moderationFailed = stringResource(R.string.community_alias_moderation_failed)
    val snackbar = state.moderationError?.let { detail ->
        if (detail.isBlank()) moderationFailed else "$moderationFailed: $detail"
    } ?: state.message?.let { if (it.isBlank()) voteUpdated else "$voteFailed: $it" }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(snackbar) {
        if (snackbar != null) {
            snackbarHostState.showSnackbar(
                message = snackbar,
                duration = SnackbarDuration.Short,
            )
            viewModel.consumeMessage()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        PullToRefresh(
            isRefreshing = if (selectedPage == CommunityAliasApprovedPage) {
                state.isApprovedLoading
            } else {
                state.isLoading
            },
            onRefresh = { viewModel.refresh(force = true) },
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = contentTopPadding),
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        top = contentTopPadding + 12.dp,
                        end = 16.dp,
                        bottom = 36.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (selectedPage == CommunityAliasApprovedPage) {
                        approvedBoard(
                            state = state,
                            groups = approvedGroups,
                            songsById = songsById,
                            myCandidateIds = state.myCandidateIds,
                            container = container,
                            onOpenSong = onOpenSong,
                        )
                    } else {
                        candidateBoard(
                            state = state,
                            groups = candidateGroups,
                            songsById = songsById,
                            container = container,
                            onOpenSong = onOpenSong,
                            onCheckSession = viewModel::checkSession,
                            onVote = viewModel::vote,
                            isAdmin = session.user?.isAdmin == true,
                            onModerate = viewModel::moderate,
                        )
                    }
                }
                SongListScrollBar(
                    state = listState,
                    trackPadding = PaddingValues(top = contentTopPadding + 12.dp, bottom = 36.dp),
                )
            }
        }
        SnackbarHost(
            state = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 16.dp, vertical = 16.dp),
        )
    }
}

internal const val CommunityAliasCandidatesPage = 0
internal const val CommunityAliasApprovedPage = 1

/** Top-bar switcher between the candidate and approved boards; hidden while scrolling up. */
@Composable
internal fun CommunityAliasPageSwitcher(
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
                stringResource(R.string.community_alias_tab_candidates),
                stringResource(R.string.community_alias_tab_approved),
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

/** Candidates waiting for votes; requires a session because the board endpoint is private. */
private fun LazyListScope.candidateBoard(
    state: CommunityAliasBoardUiState,
    groups: List<Map.Entry<String, List<CommunityAliasVotingBoardItem>>>,
    songsById: Map<String, SongEntity>,
    container: AppContainer,
    onOpenSong: (String) -> Unit,
    onCheckSession: () -> Unit,
    onVote: (String, Boolean) -> Unit,
    isAdmin: Boolean,
    onModerate: (String, CommunityAliasModeration) -> Unit,
) {
    when {
        !state.isConfigured -> item("unconfigured") {
            CommunityAliasMessageCard(
                title = stringResource(R.string.community_alias_unconfigured_title),
                message = stringResource(R.string.community_alias_unconfigured_message),
            )
        }
        !state.isAuthenticated -> item("login") {
            CommunityAliasMessageCard(
                title = stringResource(R.string.community_alias_login_title),
                message = stringResource(R.string.community_alias_login_message),
                action = stringResource(R.string.community_alias_refresh_session),
                onAction = onCheckSession,
            )
        }
        state.isLoading && state.items.isEmpty() -> Unit
        state.items.isEmpty() -> item("empty") {
            CommunityAliasMessageCard(
                title = stringResource(R.string.community_alias_empty_title),
                message = stringResource(R.string.community_alias_empty_message),
            )
        }
        else -> groups.forEach { (songIdentifier, candidates) ->
            item(key = "header-$songIdentifier") {
                CommunityAliasSongHeader(
                    song = songsById[songIdentifier],
                    fallbackTitle = songIdentifier,
                    countLabel = stringResource(
                        R.string.community_alias_candidate_count,
                        candidates.size,
                    ),
                    container = container,
                    onOpenSong = onOpenSong,
                )
            }
            items(
                items = candidates,
                key = CommunityAliasVotingBoardItem::candidateId,
            ) { item ->
                CommunityAliasCandidateCard(
                    item = item,
                    isUpdating = state.inFlightCandidateId == item.candidateId,
                    enabled = state.inFlightCandidateId == null,
                    isAdmin = isAdmin,
                    onModerate = { decision -> onModerate(item.candidateId, decision) },
                    onVote = { support -> onVote(item.candidateId, support) },
                )
            }
        }
    }
}

/** Published aliases, grouped by song. Public, so this list does not need a session. */
private fun LazyListScope.approvedBoard(
    state: CommunityAliasBoardUiState,
    groups: List<Map.Entry<String, List<CommunityAliasApprovedItem>>>,
    songsById: Map<String, SongEntity>,
    myCandidateIds: Set<String>,
    container: AppContainer,
    onOpenSong: (String) -> Unit,
) {
    when {
        !state.isConfigured -> item("approved-unconfigured") {
            CommunityAliasMessageCard(
                title = stringResource(R.string.community_alias_unconfigured_title),
                message = stringResource(R.string.community_alias_unconfigured_message),
            )
        }
        state.isApprovedLoading && state.approvedItems.isEmpty() -> Unit
        state.approvedItems.isEmpty() -> item("approved-empty") {
            CommunityAliasMessageCard(
                title = stringResource(R.string.community_alias_approved_empty_title),
                message = stringResource(R.string.community_alias_approved_empty_message),
            )
        }
        else -> groups.forEach { (songIdentifier, aliases) ->
            item(key = "approved-header-$songIdentifier") {
                CommunityAliasSongHeader(
                    song = songsById[songIdentifier],
                    fallbackTitle = songIdentifier,
                    countLabel = stringResource(
                        R.string.community_alias_approved_count,
                        aliases.size,
                    ),
                    container = container,
                    onOpenSong = onOpenSong,
                )
            }
            items(
                items = aliases,
                key = CommunityAliasApprovedItem::candidateId,
            ) { item ->
                CommunityAliasApprovedCard(
                    item = item,
                    isMine = item.candidateId in myCandidateIds,
                )
            }
        }
    }
}

@Composable
private fun CommunityAliasApprovedCard(
    item: CommunityAliasApprovedItem,
    isMine: Boolean,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 14.dp,
        insideMargin = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        colors = CardDefaults.defaultColors(color = MiuixTheme.colorScheme.surfaceContainer),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = item.aliasText,
                    style = MiuixTheme.textStyles.body1,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                if (isMine) CommunityAliasOwnedBadge()
            }
            item.approvedAt?.let { approvedAt ->
                Text(
                    text = formatApprovedAt(approvedAt),
                    style = MiuixTheme.textStyles.footnote2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }
    }
}

/** Marks an approved alias the signed-in user submitted themselves. */
@Composable
private fun CommunityAliasOwnedBadge() {
    Text(
        text = stringResource(R.string.community_alias_approved_by_me),
        style = MiuixTheme.textStyles.footnote2,
        color = MiuixTheme.colorScheme.primary,
        modifier = Modifier
            .squircleSurface(
                color = MiuixTheme.colorScheme.primary.copy(alpha = 0.12f),
                cornerRadius = 4.dp,
                extension = SquircleExtension,
            )
            .padding(horizontal = 6.dp, vertical = 2.dp),
    )
}

@Composable
private fun CommunityAliasSongHeader(
    song: SongEntity?,
    fallbackTitle: String,
    countLabel: String,
    container: AppContainer,
    onOpenSong: (String) -> Unit,
) {
    val coverNavigation = song?.let { currentSong ->
        rememberSongCoverNavigation(
            songId = currentSong.songIdentifier,
            onClick = { onOpenSong(currentSong.songIdentifier) },
            cornerRadius = 9.dp,
            key = currentSong.imageName,
            cardColor = Color.Transparent,
            cardCornerRadius = 12.dp,
        )
    }
    val headerContent: @Composable (Boolean) -> Unit = { showCover ->
        val navigationModifier = song?.takeIf { showCover }?.let { currentSong ->
            Modifier
                .then(coverNavigation?.cardModifier ?: Modifier)
                .clickable(role = Role.Button) {
                    coverNavigation?.open() ?: onOpenSong(currentSong.songIdentifier)
                }
        } ?: Modifier
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(navigationModifier)
                .padding(top = 8.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
        if (song != null && showCover) {
            SongJacket(
                imageName = song.imageName,
                coverImageStore = container.coverImageStore,
                size = 46.dp,
                cornerRadius = 9.dp,
                navigation = coverNavigation,
            )
        } else if (song != null) {
            Spacer(Modifier.size(46.dp))
        } else {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .squircleSurface(
                        color = MiuixTheme.colorScheme.surfaceContainer,
                        cornerRadius = 9.dp,
                        extension = SquircleExtension,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.MusicNote, contentDescription = null)
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song?.title ?: fallbackTitle,
                style = MiuixTheme.textStyles.body1,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Clip,
                modifier = Modifier
                    .fillMaxWidth()
                    .fadingMarquee(),
            )
            Text(
                text = countLabel,
                style = MiuixTheme.textStyles.footnote2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
        }
    }
    if (coverNavigation != null) {
        SongCardTransitionContent(coverNavigation, headerContent)
    } else {
        headerContent(true)
    }
}

@Composable
internal fun CommunityAliasCandidateCard(
    item: CommunityAliasVotingBoardItem,
    isUpdating: Boolean,
    enabled: Boolean,
    isAdmin: Boolean,
    onModerate: (CommunityAliasModeration) -> Unit,
    onVote: (Boolean) -> Unit,
) {
    var pending by remember(item.candidateId, isAdmin, enabled) {
        mutableStateOf<CommunityAliasModeration?>(null)
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 14.dp,
        insideMargin = PaddingValues(14.dp),
        colors = CardDefaults.defaultColors(color = MiuixTheme.colorScheme.surfaceContainer),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Text(
                    text = item.aliasText,
                    style = MiuixTheme.textStyles.body1,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = formatDeadline(item.voteCloseAt),
                    style = MiuixTheme.textStyles.footnote2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CommunityVoteButton(
                    support = true,
                    count = item.supportCount,
                    selected = item.myVote == 1,
                    enabled = enabled,
                    onClick = { onVote(true) },
                    onLongPress = if (isAdmin) ({ pending = CommunityAliasModeration.Approved }) else null,
                )
                CommunityVoteButton(
                    support = false,
                    count = item.opposeCount,
                    selected = item.myVote == -1,
                    enabled = enabled,
                    onClick = { onVote(false) },
                    onLongPress = if (isAdmin) ({ pending = CommunityAliasModeration.Rejected }) else null,
                )
                if (isUpdating) CircularProgressIndicator(size = 24.dp, strokeWidth = 2.dp)
            }
        }
    }

    pending?.let { decision ->
        val approve = decision == CommunityAliasModeration.Approved
        WindowDialog(
            show = true,
            title = stringResource(
                if (approve) R.string.community_alias_confirm_approval else R.string.community_alias_confirm_rejection,
            ),
            summary = item.aliasText,
            onDismissRequest = { pending = null },
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = { pending = null }, modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.action_cancel))
                }
                Button(
                    onClick = {
                        pending = null
                        onModerate(decision)
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColorsPrimary(),
                ) {
                    Text(stringResource(if (approve) R.string.community_alias_set_approved else R.string.community_alias_set_rejected))
                }
            }
        }
    }
}

@Composable
private fun CommunityVoteButton(
    support: Boolean,
    count: Int,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    onLongPress: (() -> Unit)?,
) {
    val accent = if (support) Color(0xFF36A65C) else Color(0xFFD65C5C)
    val colors = ButtonDefaults.buttonColors(
        color = if (selected) accent else accent.copy(alpha = 0.12f),
        contentColor = if (selected) Color.White else accent,
    )
    Card(
        onClick = onClick.takeIf { enabled },
        onLongPress = onLongPress.takeIf { enabled },
        cornerRadius = ButtonDefaults.CornerRadius,
        colors = CardDefaults.defaultColors(
            color = if (enabled) colors.color else colors.disabledColor,
            contentColor = if (enabled) colors.contentColor else colors.disabledContentColor,
        ),
        showIndication = true,
        insideMargin = PaddingValues(0.dp),
    ) {
        Row(
            modifier = Modifier
                .defaultMinSize(minWidth = ButtonDefaults.MinWidth, minHeight = ButtonDefaults.MinHeight)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = if (support) Icons.Rounded.ThumbUp else Icons.Rounded.ThumbDown,
                contentDescription = null,
                modifier = Modifier.size(17.dp),
            )
            Spacer(Modifier.width(5.dp))
            Text(
                stringResource(
                    if (selected) {
                        if (support) R.string.community_alias_cancel_support else R.string.community_alias_cancel_oppose
                    } else {
                        if (support) R.string.community_alias_support else R.string.community_alias_oppose
                    },
                    count,
                ),
            )
        }
    }
}

@Composable
private fun CommunityAliasMessageCard(
    title: String,
    message: String,
    action: String? = null,
    onAction: () -> Unit = {},
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 14.dp,
        insideMargin = PaddingValues(16.dp),
        colors = CardDefaults.defaultColors(color = MiuixTheme.colorScheme.surfaceContainer),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MiuixTheme.textStyles.body1, fontWeight = FontWeight.Bold)
            Text(
                message,
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            action?.let {
                Button(onClick = onAction, modifier = Modifier.fillMaxWidth()) { Text(it) }
            }
        }
    }
}

@Composable
private fun formatApprovedAt(value: Instant): String {
    val prefix = stringResource(R.string.community_alias_approved_at_prefix)
    val formatted = value
        .atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofLocalizedDateTime(FormatStyle.SHORT))
    return "$prefix $formatted"
}

@Composable
private fun formatDeadline(value: String?): String {
    val prefix = stringResource(R.string.community_alias_deadline)
    val formatted = value?.let {
        runCatching {
            Instant.parse(it)
                .atZone(ZoneId.systemDefault())
                .format(DateTimeFormatter.ofLocalizedDateTime(FormatStyle.SHORT))
        }.getOrNull()
    } ?: "--"
    return "$prefix $formatted"
}
