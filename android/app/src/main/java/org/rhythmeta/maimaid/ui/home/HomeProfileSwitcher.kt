package org.rhythmeta.maimaid.ui.home

import android.util.Log
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.rhythmeta.maimaid.R
import org.rhythmeta.maimaid.core.data.PresetAvatarRepository
import org.rhythmeta.maimaid.core.database.UserProfileEntity
import org.rhythmeta.maimaid.ui.components.SquircleExtension
import org.rhythmeta.maimaid.ui.components.squircleShape
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.squircle.squircleSurface
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.MiuixPopupUtils.Companion.PopupLayout

internal data class HomeProfileSwitcherAnchor(
    val bounds: Rect,
    val profile: UserProfileEntity,
    val rating: Int?,
)

private data class ProfileSelection(val profile: UserProfileEntity, val bounds: Rect)

private val SwitcherArrivalSpring = spring<Float>(dampingRatio = 0.67f, stiffness = 560f, visibilityThreshold = 0.003f)
private val SwitcherGlide = tween<Float>(300, easing = FastOutSlowInEasing)
private val SwitcherFlight = tween<Float>(200, easing = FastOutSlowInEasing)
private val SwitcherRatingReveal = tween<Float>(140, easing = FastOutSlowInEasing)
private val SwitcherOvershoot = 12.dp
private val SwitcherShadowGutter = 16.dp
private val ProfileSwitcherCardShape = squircleShape(20.dp)

@Composable
internal fun HomeProfileSwitcher(
    visible: MutableState<Boolean>,
    anchor: HomeProfileSwitcherAnchor,
    activeProfileId: String?,
    activeRating: Int?,
    profiles: List<UserProfileEntity>,
    presetAvatarRepository: PresetAvatarRepository,
    drag: HomeProfileSwitcherDrag,
    onActivateProfile: suspend (String) -> Boolean,
) {
    PopupLayout(
        visible = visible,
        enterTransition = EnterTransition.None,
        exitTransition = ExitTransition.None,
        enableWindowDim = false,
        enableBackHandler = false,
    ) {
        val options = remember(profiles, anchor.profile.id) { profiles.filter { it.id != anchor.profile.id } }
        val optionsById = remember(options) { options.associateBy(UserProfileEntity::id) }
        val currentProfileId by rememberUpdatedState(activeProfileId)
        val scope = rememberCoroutineScope()
        val reveal = remember { Animatable(0f) }
        val selectionMotion = remember { Animatable(0f) }
        val listState = rememberLazyListState()
        val optionCoordinates = remember { mutableStateMapOf<String, LayoutCoordinates>() }
        var listCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
        var dismissRequested by remember { mutableStateOf(false) }
        var pendingProfileId by remember { mutableStateOf<String?>(null) }
        var selection by remember { mutableStateOf<ProfileSelection?>(null) }
        var showError by remember { mutableStateOf(false) }
        val ratingReveal = remember(pendingProfileId) { Animatable(0f) }
        val tappedProfile = options.firstOrNull { it.id == pendingProfileId }
        val tappedRating = tappedProfile?.let { profile ->
            activeRating.takeIf { activeProfileId == profile.id } ?: profile.playerRating.takeIf { it > 0 }
        }
        val ratingAvailable by rememberUpdatedState(tappedRating != null)
        val dismiss = {
            drag.cancel()
            dismissRequested = true
        }

        fun select(target: ProfileSelection) {
            if (pendingProfileId != null || dismissRequested) return
            val profileId = target.profile.id
            pendingProfileId = profileId
            showError = false
            scope.launch {
                val activated = try {
                    onActivateProfile(profileId)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    Log.e("HomeProfileSwitcher", "Could not activate profile", error)
                    false
                }
                val confirmed = activated && withTimeoutOrNull(3_000) {
                    snapshotFlow { currentProfileId }.first { it == profileId }
                } != null
                if (dismissRequested) return@launch
                if (confirmed) {
                    selection = target
                    dismiss()
                } else {
                    pendingProfileId = null
                    showError = true
                }
            }
        }

        fun optionBounds(profile: UserProfileEntity): Rect? = optionCoordinates[profile.id]
            ?.takeIf { it.isAttached }
            ?.boundsInRoot()
            ?.takeUnless { it.isEmpty }

        NavigationBackHandler(
            state = rememberNavigationEventState(currentInfo = NavigationEventInfo.None),
            isBackEnabled = visible.value,
            onBackCompleted = dismiss,
        )
        LaunchedEffect(activeProfileId, options.isEmpty(), pendingProfileId) {
            if (pendingProfileId == null && (activeProfileId != anchor.profile.id || options.isEmpty())) dismiss()
        }
        LaunchedEffect(ratingReveal, ratingAvailable) {
            if (ratingAvailable) ratingReveal.animateTo(1f, SwitcherRatingReveal)
        }

        val title = stringResource(R.string.home_profile_switch)
        val scrim = MiuixTheme.colorScheme.windowDimming
        BoxWithConstraints(Modifier.fillMaxSize().semantics { paneTitle = title }) {
            Box(
                Modifier
                    .matchParentSize()
                    .drawBehind { drawRect(scrim, alpha = reveal.value.coerceIn(0f, 1f)) }
                    .clickable(interactionSource = null, indication = null, onClick = dismiss)
                    .clearAndSetSemantics {},
            )

            val density = LocalDensity.current
            val safeDrawing = WindowInsets.safeDrawing
            val sourceTop = with(density) { anchor.bounds.top.toDp() }
            val headerHeight = with(density) { anchor.bounds.height.toDp() }
            val width = minOf(maxWidth, with(density) { anchor.bounds.width.toDp() })
            val left = with(density) { anchor.bounds.left.toDp() }.coerceIn(0.dp, maxWidth - width)
            val safeTop = with(density) { safeDrawing.getTop(density).toDp() }
            val safeBottom = maxHeight - with(density) { safeDrawing.getBottom(density).toDp() } - 12.dp
            val optionsBelow = maxOf(safeTop, sourceTop + headerHeight + 8.dp)
            val optionsAbove = minOf(safeBottom, sourceTop - 8.dp)
            val spaceBelow = (safeBottom - optionsBelow).coerceAtLeast(0.dp)
            val spaceAbove = (optionsAbove - safeTop).coerceAtLeast(0.dp)
            val opensAbove = spaceBelow < 64.dp && spaceAbove > spaceBelow
            val optionsHeight = minOf(384.dp, if (opensAbove) spaceAbove else spaceBelow)
            val optionsTop = if (opensAbove) optionsAbove - optionsHeight else optionsBelow
            val optionsBottom = optionsTop + optionsHeight
            val leftGutter = minOf(left, SwitcherShadowGutter)
            val rightGutter = minOf(maxWidth - left - width, SwitcherShadowGutter)
            // Include the source card in the viewport so rows can travel through its bounds.
            val listTop = (if (opensAbove) optionsTop else sourceTop) - SwitcherShadowGutter
            val listBottom = (if (opensAbove) sourceTop + headerHeight else optionsBottom) + SwitcherShadowGutter
            val topPadding = optionsTop - listTop
            val bottomPadding = listBottom - optionsBottom + if (opensAbove) 0.dp else SwitcherOvershoot
            val sourceCenter = sourceTop + headerHeight / 2
            val topClipPx = with(density) { if (opensAbove) 0f else (topPadding - SwitcherShadowGutter).toPx() }
            val bottomClipPx = with(density) { if (opensAbove) (bottomPadding - SwitcherShadowGutter).toPx() else 0f }

            fun targetAt(position: Offset): ProfileSelection? {
                if (dismissRequested || pendingProfileId != null || anchor.bounds.contains(position)) return null
                val coordinates = listCoordinates?.takeIf { it.isAttached } ?: return null
                val viewport = coordinates.boundsInRoot()
                val progress = reveal.value.coerceIn(0f, 1f)
                if (!viewport.contains(position) || position.y < viewport.top + topClipPx * progress ||
                    position.y >= viewport.bottom - bottomClipPx * progress
                ) return null

                // Match the draw order when rows overlap during the reveal.
                val placed = listState.layoutInfo.visibleItemsInfo
                val frontToBack = if (opensAbove) placed.asReversed() else placed
                return frontToBack.firstNotNullOfOrNull { item ->
                    val profile = (item.key as? String)?.let(optionsById::get) ?: return@firstNotNullOfOrNull null
                    optionBounds(profile)?.takeIf { it.contains(position) }?.let { ProfileSelection(profile, it) }
                }
            }

            val resolveTarget by rememberUpdatedState<(Offset) -> ProfileSelection?>(::targetAt)
            val releaseDrag by rememberUpdatedState<(Offset) -> Unit> { position ->
                if (!anchor.bounds.contains(position)) {
                    val target = resolveTarget(position)
                    if (target == null) dismiss() else select(target)
                }
            }
            val highlightedProfileId by remember(drag) {
                derivedStateOf { drag.position?.let { resolveTarget(it)?.profile?.id } }
            }
            DisposableEffect(drag) {
                drag.onRelease = { releaseDrag(it) }
                onDispose {
                    drag.onRelease = null
                    drag.cancel()
                }
            }

            LaunchedEffect(dismissRequested, opensAbove) {
                if (dismissRequested) {
                    coroutineScope {
                        if (selection != null) launch { selectionMotion.animateTo(1f, SwitcherFlight) }
                        reveal.animateTo(0f, SwitcherGlide)
                    }
                    if (selection != null && ratingAvailable) {
                        snapshotFlow { ratingReveal.value == 1f || !ratingAvailable }.first { it }
                    }
                    visible.value = false
                } else {
                    reveal.animateTo(1f, if (opensAbove) SwitcherGlide else SwitcherArrivalSpring)
                }
            }

            Column(
                Modifier
                    .absoluteOffset(x = left - leftGutter, y = listTop)
                    .width(width + leftGutter + rightGutter)
                    .height((listBottom - listTop).coerceAtLeast(0.dp)),
                verticalArrangement = if (opensAbove) Arrangement.Bottom else Arrangement.Top,
            ) {
                LazyColumn(
                    modifier = Modifier
                        .onPlaced { listCoordinates = it }
                        .drawWithContent {
                            val progress = reveal.value.coerceIn(0f, 1f)
                            clipRect(top = topClipPx * progress, bottom = size.height - bottomClipPx * progress) {
                                this@drawWithContent.drawContent()
                            }
                        },
                    state = listState,
                    userScrollEnabled = !dismissRequested,
                    contentPadding = PaddingValues.Absolute(
                        left = leftGutter,
                        top = topPadding,
                        right = rightGutter,
                        bottom = bottomPadding,
                    ),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (showError) {
                        item(key = "profile-switch-error") {
                            Text(
                                text = stringResource(R.string.home_profile_switch_failed),
                                color = MiuixTheme.colorScheme.onErrorContainer,
                                modifier = Modifier
                                    .squircleSurface(
                                        MiuixTheme.colorScheme.errorContainer,
                                        12.dp,
                                        extension = SquircleExtension,
                                    )
                                    .padding(8.dp)
                                    .semantics { liveRegion = LiveRegionMode.Polite },
                            )
                        }
                    }
                    itemsIndexed(options, key = { _, profile -> profile.id }) { index, profile ->
                        DisposableEffect(profile.id) {
                            onDispose { optionCoordinates.remove(profile.id) }
                        }
                        val isTapped = profile.id == pendingProfileId && selection == null
                        HomeProfileCard(
                            profile = profile,
                            isLoading = false,
                            displayRating = if (isTapped) tappedRating else null,
                            presetAvatarRepository = presetAvatarRepository,
                            compact = true,
                            showRatingDot = isTapped,
                            ratingExpansion = if (isTapped) ratingReveal.value else 1f,
                            isHeldByDrag = highlightedProfileId == profile.id,
                            modifier = Modifier
                                .zIndex(if (opensAbove) index.toFloat() else -index.toFloat())
                                .graphicsLayer {
                                    val layout = listState.layoutInfo
                                    val item = layout.visibleItemsInfo.firstOrNull { it.key == profile.id }
                                    val progress = reveal.value
                                    if (item != null) {
                                        val listSourceCenter = if (opensAbove) {
                                            layout.viewportSize.height - (listBottom - sourceCenter).toPx()
                                        } else {
                                            (sourceCenter - listTop).toPx()
                                        }
                                        val itemCenter = item.offset - layout.viewportStartOffset + item.size / 2f
                                        translationY = springTranslation(listSourceCenter - itemCenter, progress, SwitcherOvershoot.toPx())
                                    }
                                    val scale = 0.96f + 0.04f * progress.coerceIn(0f, 1f)
                                    scaleX = scale
                                    scaleY = scale
                                    shape = ProfileSwitcherCardShape
                                    shadowElevation = 6.dp.toPx()
                                    alpha = if (item == null || profile.id == selection?.profile?.id) 0f else 1f
                                }
                                .onPlaced { optionCoordinates[profile.id] = it },
                            onClick = {
                                optionBounds(profile)?.let { select(ProfileSelection(profile, it)) }
                            },
                        )
                    }
                }
            }

            // Keep the original card above the overlapping rows.
            val closingWithoutSwitch = dismissRequested && selection == null
            HomeProfileCard(
                profile = anchor.profile,
                isLoading = false,
                displayRating = anchor.rating,
                presetAvatarRepository = presetAvatarRepository,
                isCurrent = !closingWithoutSwitch,
                showSwitchButton = closingWithoutSwitch,
                onClick = dismiss,
                modifier = Modifier.absoluteOffset(x = left, y = sourceTop).width(width).graphicsLayer {
                    shadowElevation = 8.dp.toPx() * reveal.value.coerceIn(0f, 1f)
                    shape = ProfileSwitcherCardShape
                },
            )
            selection?.let { target ->
                val progress = selectionMotion.value
                HomeProfileCard(
                    profile = target.profile,
                    isLoading = false,
                    displayRating = tappedRating,
                    presetAvatarRepository = presetAvatarRepository,
                    showSwitchButton = true,
                    expansionFraction = progress,
                    showRatingDot = true,
                    ratingExpansion = ratingReveal.value,
                    modifier = Modifier
                        .absoluteOffset(x = left, y = sourceTop)
                        .width(width)
                        .graphicsLayer {
                            translationY = (target.bounds.top - anchor.bounds.top) * (1f - progress)
                            shape = ProfileSwitcherCardShape
                            shadowElevation = (1f - progress) * 8.dp.toPx()
                        }
                        .semantics(mergeDescendants = true) {},
                )
            }
        }
    }
}

private fun springTranslation(distance: Float, progress: Float, overshootLimit: Float): Float {
    val offset = distance * (1f - progress)
    return if (progress > 1f) offset.coerceIn(-overshootLimit, overshootLimit) else offset
}
