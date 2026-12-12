package org.rhythmeta.maimaid.ui.home

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.FactCheck
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.CollectionsBookmark
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.lerp as lerpTextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.toSize
import coil.compose.AsyncImage
import kotlin.math.roundToInt
import kotlinx.coroutines.awaitCancellation
import org.rhythmeta.maimaid.R
import org.rhythmeta.maimaid.core.data.PresetAvatarRepository
import org.rhythmeta.maimaid.core.database.UserProfileEntity
import org.rhythmeta.maimaid.ui.MainUiState
import org.rhythmeta.maimaid.ui.components.SquircleExtension
import org.rhythmeta.maimaid.ui.components.TrackTopBarContentScroll
import org.rhythmeta.maimaid.ui.components.rememberProfileAvatarModel
import org.rhythmeta.maimaid.ui.navigation.AppDetail
import org.rhythmeta.maimaid.ui.song.ScoreTintBadge
import org.rhythmeta.maimaid.ui.util.SongVisualUtils
import org.rhythmeta.maimaid.ui.util.ratingBrush
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.squircle.squircleBorder
import top.yukonga.miuix.kmp.squircle.squircleSurface
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun HomeScreen(
    state: MainUiState,
    profiles: List<UserProfileEntity>,
    presetAvatarRepository: PresetAvatarRepository,
    contentTopPadding: Dp,
    gridState: LazyGridState,
    onOpenDetail: (AppDetail) -> Unit,
    onEditProfile: () -> Unit,
    onActivateProfile: suspend (String) -> Boolean,
) {
    val profile = state.activeProfile
    val b35Count = profile?.b35Count ?: 35
    val b15Count = profile?.b15Count ?: 15
    val playerRating = profile?.playerRating ?: 0
    val displayRating = state.best50Rating?.let { maxOf(it, playerRating) }
        ?: playerRating.takeIf { it > 0 }
    val tools = remember { homeTools() }
    val switcherVisible = remember { mutableStateOf(false) }
    val switcherDrag = remember { HomeProfileSwitcherDrag() }
    var cardCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var switcherAnchor by remember { mutableStateOf<HomeProfileSwitcherAnchor?>(null) }
    val onOpenSwitcher: (() -> Unit)? = if (profile != null && profiles.any { it.id != profile.id }) {
        {
            val coordinates = cardCoordinates
            if (!switcherVisible.value && coordinates != null && coordinates.isAttached) {
                val bounds = Rect(coordinates.positionInRoot(), coordinates.size.toSize())
                if (!bounds.isEmpty) {
                    switcherAnchor = HomeProfileSwitcherAnchor(bounds, profile, displayRating)
                    switcherVisible.value = true
                }
            }
        }
    } else {
        null
    }

    TrackTopBarContentScroll(gridState)
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        state = gridState,
        modifier = Modifier.fillMaxSize().then(
            if (switcherVisible.value) Modifier.clearAndSetSemantics { hideFromAccessibility() } else Modifier,
        ),
        userScrollEnabled = !switcherVisible.value,
        contentPadding = PaddingValues(
            start = 16.dp,
            top = contentTopPadding + 10.dp,
            end = 16.dp,
            bottom = 104.dp,
        ),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            HomeProfileCard(
                profile = profile,
                isLoading = !state.isActiveProfileReady,
                displayRating = displayRating,
                presetAvatarRepository = presetAvatarRepository,
                onClick = onEditProfile,
                modifier = Modifier
                    .onGloballyPositioned { cardCoordinates = it }
                    .pointerInput(switcherDrag) { trackHomeProfileSwitcherDrag(switcherDrag) { cardCoordinates } },
                onOpenSwitcher = onOpenSwitcher,
                onLongPressSwitcher = onOpenSwitcher?.let { open ->
                    {
                        if (!switcherVisible.value) {
                            open()
                            if (switcherVisible.value) switcherDrag.start()
                        }
                    }
                },
            )
        }

        item(span = { GridItemSpan(maxLineSpan) }) {
            BestTableCard(
                totalCount = b35Count + b15Count,
                b35Count = b35Count,
                b15Count = b15Count,
                onClick = { onOpenDetail(AppDetail.BestTable) },
            )
        }

        items(
            items = tools,
            key = HomeTool::detail,
            span = { GridItemSpan(if (it.detail == AppDetail.Collectibles) maxLineSpan else 1) },
        ) { tool ->
            FunctionCard(
                tool = tool,
                onClick = { onOpenDetail(tool.detail) },
            )
        }
    }
    switcherAnchor?.let { anchor ->
        HomeProfileSwitcher(
            visible = switcherVisible,
            anchor = anchor,
            activeProfileId = profile?.id,
            activeRating = displayRating,
            profiles = profiles,
            presetAvatarRepository = presetAvatarRepository,
            drag = switcherDrag,
            onActivateProfile = onActivateProfile,
        )
    }
}

private val ProfileSwitcherActionSize = 48.dp
private val RatingBadgeDotSize = 7.dp
internal const val ProfileRatingBadgeTag = "profile_rating_badge"

@Composable
fun HomeProfileCard(
    profile: UserProfileEntity?,
    isLoading: Boolean,
    displayRating: Int?,
    presetAvatarRepository: PresetAvatarRepository,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    onOpenSwitcher: (() -> Unit)? = null,
    compact: Boolean = false,
    isCurrent: Boolean = false,
    showSwitchButton: Boolean = onOpenSwitcher != null,
    expansionFraction: Float = if (compact) 0f else 1f,
    showRatingDot: Boolean = false,
    ratingExpansion: Float = 1f,
    onLongPressSwitcher: (() -> Unit)? = onOpenSwitcher,
    isHeldByDrag: Boolean = false,
) {
    val colors = MiuixTheme.colorScheme
    val padding = lerp(12.dp, 16.dp, expansionFraction)
    val avatarSize = lerp(40.dp, 64.dp, expansionFraction)
    val titleStyle = lerpTextStyle(MiuixTheme.textStyles.body1, MiuixTheme.textStyles.title3, expansionFraction)
    val dragInteractions = if (compact) remember { MutableInteractionSource() } else null
    if (dragInteractions != null && isHeldByDrag) {
        LaunchedEffect(dragInteractions) {
            val press = PressInteraction.Press(Offset.Zero)
            dragInteractions.emit(press)
            try {
                awaitCancellation()
            } finally {
                dragInteractions.tryEmit(PressInteraction.Cancel(press))
            }
        }
    }
    val dragIndication = if (dragInteractions != null) {
        Modifier.indication(dragInteractions, LocalIndication.current)
    } else {
        Modifier
    }
    Card(
        modifier = modifier
            .fillMaxWidth()
            .squircleBorder(
                width = 1.dp,
                color = colors.onSurface.copy(alpha = 0.05f),
                cornerRadius = 20.dp,
                extension = SquircleExtension,
            ),
        cornerRadius = 20.dp,
        colors = CardDefaults.defaultColors(color = colors.surfaceContainer),
        onClick = if (isLoading) null else onClick,
        onLongPress = if (isLoading) null else onLongPressSwitcher,
        showIndication = true,
    ) {
        Row(
            modifier = dragIndication.padding(padding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(padding),
        ) {
            if (isLoading) {
                ProfileCardPlaceholder(modifier = Modifier.weight(1f))
            } else {
                ProfileAvatar(
                    profile = profile,
                    displayRating = displayRating,
                    presetAvatarRepository = presetAvatarRepository,
                    size = avatarSize,
                    showRatingDot = showRatingDot,
                    ratingExpansion = ratingExpansion,
                )

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = profile?.name
                                ?.takeIf(String::isNotBlank)
                                ?: stringResource(if (profile == null) R.string.home_profile_unbound else R.string.profile_unnamed),
                            style = titleStyle,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        profile?.let {
                            ServerBadge(server = it.server)
                        }
                    }
                    val plate = profile?.plate?.takeIf(String::isNotBlank)
                    val subtitle = plate ?: if (compact) null else stringResource(R.string.home_profile_edit_hint)
                    val subtitleFraction = if (plate != null) 1f else expansionFraction
                    if (subtitle != null && subtitleFraction > 0f) {
                        Spacer(Modifier.height(4.dp * subtitleFraction))
                        Text(
                            text = subtitle,
                            style = MiuixTheme.textStyles.footnote1,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = if (subtitleFraction < 1f) {
                                Modifier.layout { measurable, constraints ->
                                    val line = measurable.measure(constraints)
                                    layout(line.width, (line.height * subtitleFraction).roundToInt()) {
                                        line.placeRelative(0, 0)
                                    }
                                }.alpha(subtitleFraction)
                            } else {
                                Modifier
                            },
                        )
                    }
                }

                when {
                    isCurrent -> Box(
                        modifier = Modifier.size(ProfileSwitcherActionSize),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = stringResource(R.string.profile_active),
                            modifier = Modifier.size(20.dp),
                            tint = MiuixTheme.colorScheme.primary,
                        )
                    }
                    showSwitchButton -> IconButton(
                        onClick = { onOpenSwitcher?.invoke() },
                        enabled = onOpenSwitcher != null,
                        minWidth = minOf(avatarSize, ProfileSwitcherActionSize),
                        minHeight = minOf(avatarSize, ProfileSwitcherActionSize),
                        backgroundColor = MiuixTheme.colorScheme.surface,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SwapVert,
                            contentDescription = stringResource(R.string.home_profile_switch),
                            modifier = Modifier.size(20.dp),
                            tint = MiuixTheme.colorScheme.onSurfaceVariantActions,
                        )
                    }
                    !compact -> Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                        tint = MiuixTheme.colorScheme.onSurfaceVariantActions.copy(alpha = 0.5f),
                    )
                }
            }
        }
    }
}

@Composable
private fun ProfileCardPlaceholder(modifier: Modifier = Modifier) {
    val placeholderColor = MiuixTheme.colorScheme.onSurface.copy(alpha = 0.07f)
    Box(
        modifier = Modifier
            .size(64.dp)
            .squircleSurface(
                color = placeholderColor,
                cornerRadius = 32.dp,
                extension = SquircleExtension,
            ),
    )
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .width(112.dp)
                .height(20.dp)
                .squircleSurface(
                    color = placeholderColor,
                    cornerRadius = 6.dp,
                    extension = SquircleExtension,
                ),
        )
        Box(
            modifier = Modifier
                .width(72.dp)
                .height(14.dp)
                .squircleSurface(
                    color = placeholderColor,
                    cornerRadius = 5.dp,
                    extension = SquircleExtension,
                ),
        )
    }
}

@Composable
private fun ProfileAvatar(
    profile: UserProfileEntity?,
    displayRating: Int?,
    presetAvatarRepository: PresetAvatarRepository,
    size: Dp,
    showRatingDot: Boolean,
    ratingExpansion: Float,
) {
    val avatarModel = rememberProfileAvatarModel(
        avatarPath = profile?.avatarPath,
        avatarUrl = profile?.avatarUrl,
        presetAvatarRepository = presetAvatarRepository,
    )
    Box(modifier = Modifier.size(size)) {
        Box(
            modifier = Modifier
                .size(size - 4.dp)
                .clip(CircleShape)
                .squircleSurface(
                    color = MiuixTheme.colorScheme.secondaryContainer,
                    cornerRadius = size / 2,
                    extension = SquircleExtension,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Person,
                contentDescription = null,
                modifier = Modifier.size(size / 2),
                tint = MiuixTheme.colorScheme.onSurfaceVariantActions,
            )
            avatarModel?.let { model ->
                AsyncImage(
                    model = model,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape),
                )
            }
        }
        if (displayRating != null || showRatingDot) {
            RatingBadge(
                rating = displayRating,
                expansion = ratingExpansion,
                modifier = Modifier.align(Alignment.BottomEnd).wrapContentSize(Alignment.BottomEnd, unbounded = true),
            )
        }
    }
}

@Composable
private fun RatingBadge(
    rating: Int?,
    expansion: Float,
    modifier: Modifier = Modifier,
) {
    // 页面底色是 MaimaidApp 的 AppPageScaffold 用 colorScheme.surface 画的，
    // 角标跟着同一个角色走才能在卡片上看起来像"挖"出来的。
    val pageBackground = MiuixTheme.colorScheme.surface
    val darkTheme = SongVisualUtils.isDarkTheme(pageBackground)
    Box(
        modifier = modifier
            .testTag(ProfileRatingBadgeTag)
            .squircleSurface(
                color = pageBackground,
                cornerRadius = 50.dp,
                extension = SquircleExtension,
            )
            .squircleBorder(
                width = 1.dp,
                color = if (darkTheme) Color.White.copy(alpha = 0.24f) else Color.Black.copy(alpha = 0.10f),
                cornerRadius = 50.dp,
                extension = SquircleExtension,
            ),
    ) {
        if (rating == null) {
            Spacer(Modifier.size(RatingBadgeDotSize))
        } else {
            val revealLabel = if (expansion < 1f) {
                Modifier.layout { measurable, constraints ->
                    val label = measurable.measure(constraints)
                    val dot = RatingBadgeDotSize.roundToPx()
                    val heightFraction = (expansion * 2.5f).coerceAtMost(1f)
                    val width = (dot + (label.width - dot) * expansion).roundToInt()
                    val height = (dot + (label.height - dot) * heightFraction).roundToInt()
                    layout(width, height) {
                        label.placeRelative((width - label.width) / 2, (height - label.height) / 2)
                    }
                }.alpha(((expansion - 0.4f) / 0.6f).coerceIn(0f, 1f))
            } else {
                Modifier
            }
            Text(
                text = rating.toString(),
                style = MiuixTheme.textStyles.footnote2.copy(
                    fontWeight = FontWeight.Bold,
                    brush = ratingBrush(rating, dimOnLightSurface = !darkTheme),
                ),
                color = Color.Unspecified,
                maxLines = 1,
                modifier = revealLabel.padding(horizontal = 6.dp, vertical = 2.dp),
            )
        }
    }
}

@Composable
private fun ServerBadge(server: String) {
    val normalized = server.lowercase()
    val color = when (normalized) {
        "cn" -> Color(0xFFE98535)
        "intl", "us", "usa" -> Color(0xFF4B84D9)
        else -> Color(0xFFD9535B)
    }
    val label = when (normalized) {
        "cn" -> stringResource(R.string.server_cn)
        "intl", "us", "usa" -> stringResource(R.string.server_intl)
        else -> stringResource(R.string.server_jp)
    }
    ScoreTintBadge(text = label, color = color)
}

@Composable
private fun BestTableCard(
    totalCount: Int,
    b35Count: Int,
    b15Count: Int,
    onClick: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .squircleBorder(
                width = 1.dp,
                color = BestTableAccent.copy(alpha = 0.2f),
                cornerRadius = 16.dp,
                extension = SquircleExtension,
            ),
        cornerRadius = 16.dp,
        insideMargin = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
        colors = CardDefaults.defaultColors(color = BestTableAccent.copy(alpha = 0.1f)),
        onClick = onClick,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Rounded.EmojiEvents,
                contentDescription = null,
                modifier = Modifier.size(24.dp),
                tint = MiuixTheme.colorScheme.onSurfaceVariantActions,
            )
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.home_best_table_title, totalCount),
                    style = MiuixTheme.textStyles.body1,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(R.string.home_best_table_subtitle, b35Count, b15Count),
                    style = MiuixTheme.textStyles.footnote2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = MiuixTheme.colorScheme.onSurfaceVariantActions.copy(alpha = 0.5f),
            )
        }
    }
}

@Composable
private fun FunctionCard(
    tool: HomeTool,
    onClick: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(140.dp)
            .squircleBorder(
                width = 1.dp,
                color = MiuixTheme.colorScheme.onSurface.copy(alpha = 0.05f),
                cornerRadius = 16.dp,
                extension = SquircleExtension,
            ),
        cornerRadius = 16.dp,
        insideMargin = PaddingValues(16.dp),
        colors = CardDefaults.defaultColors(color = MiuixTheme.colorScheme.surfaceContainer),
        onClick = onClick,
    ) {
        Icon(
            imageVector = tool.icon,
            contentDescription = null,
            modifier = Modifier.size(30.dp),
            tint = MiuixTheme.colorScheme.onSurfaceVariantActions,
        )
        Spacer(Modifier.height(12.dp))
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = stringResource(tool.title),
                style = MiuixTheme.textStyles.body1,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = stringResource(tool.subtitle),
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private fun homeTools(): List<HomeTool> = listOf(
    HomeTool(
        title = R.string.home_random,
        subtitle = R.string.home_random_subtitle,
        icon = Icons.Rounded.Casino,
        detail = AppDetail.RandomSong,
    ),
    HomeTool(
        title = R.string.home_recommendations,
        subtitle = R.string.home_recommendations_subtitle,
        icon = Icons.AutoMirrored.Rounded.TrendingUp,
        detail = AppDetail.Recommendations,
    ),
    HomeTool(
        title = R.string.home_score_query,
        subtitle = R.string.home_score_query_subtitle,
        icon = Icons.AutoMirrored.Rounded.ViewList,
        detail = AppDetail.ScoreQuery,
    ),
    HomeTool(
        title = R.string.home_constant_table,
        subtitle = R.string.home_constant_table_subtitle,
        icon = Icons.Rounded.IosShare,
        detail = AppDetail.ConstantTable,
    ),
    HomeTool(
        title = R.string.home_plate,
        subtitle = R.string.home_plate_subtitle,
        icon = Icons.AutoMirrored.Rounded.FactCheck,
        detail = AppDetail.PlateProgress,
    ),
    HomeTool(
        title = R.string.home_dan,
        subtitle = R.string.home_dan_subtitle,
        icon = Icons.Rounded.EmojiEvents,
        detail = AppDetail.Dan,
    ),
    HomeTool(
        title = R.string.home_aliases,
        subtitle = R.string.home_aliases_subtitle,
        icon = Icons.Rounded.Groups,
        detail = AppDetail.CommunityAliases,
    ),
    HomeTool(
        title = R.string.home_collections,
        subtitle = R.string.home_collections_subtitle,
        icon = Icons.AutoMirrored.Rounded.PlaylistAdd,
        detail = AppDetail.Collections,
    ),
    HomeTool(
        title = R.string.home_collectibles,
        subtitle = R.string.home_collectibles_subtitle,
        icon = Icons.Rounded.CollectionsBookmark,
        detail = AppDetail.Collectibles,
    ),
)

private data class HomeTool(
    val title: Int,
    val subtitle: Int,
    val icon: ImageVector,
    val detail: AppDetail,
)

private val BestTableAccent = Color(0xFFFF9500)
