package org.rhythmeta.maimaid.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastCoerceIn
import androidx.compose.ui.util.fastRoundToInt
import androidx.compose.ui.util.lerp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.InnerShadow
import com.kyant.backdrop.shadow.Shadow
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.abs
import kotlin.math.sign

data class LiquidGlassTab(
    val icon: ImageVector,
    val label: String,
)

@Composable
fun LiquidGlassTabBar(
    modifier: Modifier = Modifier,
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
    backdrop: Backdrop,
    tabs: List<LiquidGlassTab>,
    isBlurEnabled: Boolean = true,
) {
    require(tabs.isNotEmpty())

    val isLight = MiuixTheme.colorScheme.background.luminance() > 0.5f
    val accentColor = MiuixTheme.colorScheme.primary
    val tabContentColor = MiuixTheme.colorScheme.onSurfaceVariantSummary
    val containerColor = MiuixTheme.colorScheme.surfaceContainer.copy(alpha = 0.4f)
    val opaqueSurfaceColor = MiuixTheme.colorScheme.surfaceContainer
    val tabsBackdrop = rememberLayerBackdrop()
    val combinedBackdrop = rememberCombinedBackdrop(backdrop, tabsBackdrop)
    val density = LocalDensity.current
    val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
    val animationScope = rememberCoroutineScope()

    BoxWithConstraints(
        modifier = modifier
            .width(312.dp)
            .height(64.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        val horizontalPadding = 4.dp
        val horizontalPaddingPx = with(density) { horizontalPadding.toPx() }
        val tabWidthPx = (constraints.maxWidth - horizontalPaddingPx * 2f) / tabs.size
        val totalWidthPx = constraints.maxWidth.toFloat()
        val tabWidth = with(density) { tabWidthPx.toDp() }

        val offsetAnimation = remember { Animatable(0f) }
        val rubberBandPx = with(density) { 4.dp.toPx() }
        val panelOffset by remember(rubberBandPx, totalWidthPx) {
            derivedStateOf {
                val fraction = (offsetAnimation.value / totalWidthPx).fastCoerceIn(-1f, 1f)
                rubberBandPx * fraction.sign * EaseOut.transform(abs(fraction))
            }
        }

        var currentIndex by remember { mutableIntStateOf(selectedIndex.coerceIn(tabs.indices)) }
        val onSelectedUpdated by rememberUpdatedState(onSelected)

        fun indexAt(positionX: Float): Int {
            if (tabWidthPx <= 0f) return currentIndex
            val logicalX = if (isLtr) positionX else totalWidthPx - positionX
            return ((logicalX - horizontalPaddingPx) / tabWidthPx).toInt().coerceIn(tabs.indices)
        }

        // The floating bar follows KernelSU's Miuix bottom bar: the whole bar takes the gesture.
        // Pressing moves the pill and its ripple at once (a tap or drag does not switch the page
        // yet); only letting go selects the tab, which starts the page's own switch animation.
        val dragAnimation = remember(animationScope, tabs.size, density, isLtr) {
            DampedDragAnimation(
                animationScope = animationScope,
                initialValue = selectedIndex.coerceIn(tabs.indices).toFloat(),
                valueRange = 0f..tabs.lastIndex.toFloat(),
                visibilityThreshold = 0.001f,
                initialScale = 1f,
                pressedScale = 78f / 56f,
                canDrag = { offset -> offset.x in 0f..totalWidthPx },
                onDragStarted = { position ->
                    updateValue(indexAt(position.x).toFloat())
                },
                onDragStopped = {
                    val targetIndex = targetValue.fastRoundToInt().fastCoerceIn(0, tabs.lastIndex)
                    if (currentIndex != targetIndex) {
                        currentIndex = targetIndex
                        onSelectedUpdated(targetIndex)
                    }
                    updateValue(targetIndex.toFloat())
                    animationScope.launch {
                        offsetAnimation.animateTo(0f, spring(1f, 300f, 0.5f))
                    }
                },
                onDragCancelled = {
                    updateValue(currentIndex.toFloat())
                    animationScope.launch {
                        offsetAnimation.animateTo(0f, spring(1f, 300f, 0.5f))
                    }
                },
                onDrag = { _, dragAmount ->
                    if (tabWidthPx > 0f && dragAmount.x != 0f) {
                        updateValue(
                            (targetValue + dragAmount.x / tabWidthPx * if (isLtr) 1f else -1f)
                                .fastCoerceIn(0f, tabs.lastIndex.toFloat()),
                        )
                        animationScope.launch {
                            offsetAnimation.snapTo(offsetAnimation.value + dragAmount.x)
                        }
                    }
                },
            )
        }

        fun activateTab(index: Int) {
            if (index !in tabs.indices) return
            if (currentIndex != index) {
                currentIndex = index
                onSelectedUpdated(index)
            }
            dragAnimation.animateToValue(index.toFloat())
        }

        LaunchedEffect(selectedIndex) {
            val index = selectedIndex.coerceIn(tabs.indices)
            if (currentIndex != index) {
                currentIndex = index
                dragAnimation.animateToValue(index.toFloat())
            }
        }

        // The ripple of the press: a soft white wash over the bar and a radial highlight centred
        // on the pill. It floats with the pill (whose position moves to the pressed tab at once).
        val rippleProgress = remember { Animatable(0f) }
        val rippleSpec = remember { spring(0.5f, 300f, 0.001f) }
        val rippleDrawModifier = Modifier.drawWithContent {
            val progress = rippleProgress.value
            if (progress > 0f) {
                drawRect(Color.White.copy(alpha = 0.06f * progress))
                val center = androidx.compose.ui.geometry.Offset(
                    x = if (isLtr) {
                        horizontalPaddingPx + (dragAnimation.value + 0.5f) * tabWidthPx + panelOffset
                    } else {
                        totalWidthPx - horizontalPaddingPx - (dragAnimation.value + 0.5f) * tabWidthPx + panelOffset
                    },
                    y = size.height / 2f,
                )
                val radius = size.minDimension * 1.2f
                drawCircle(
                    brush = Brush.radialGradient(
                        colorStops = arrayOf(
                            0f to Color.White.copy(alpha = 0.12f * progress),
                            0.5f to Color.White.copy(alpha = 0.12f * progress),
                            1f to Color.White.copy(alpha = 0f),
                        ),
                        center = center,
                        radius = radius,
                    ),
                    radius = radius,
                    center = center,
                )
            }
            drawContent()
        }
        val rippleGestureModifier = Modifier.pointerInput(animationScope) {
            inspectDragGestures(
                onDragStart = {
                    animationScope.launch { rippleProgress.animateTo(1f, rippleSpec) }
                },
                onDragEnd = {
                    animationScope.launch { rippleProgress.animateTo(0f, rippleSpec) }
                },
                onDragCancel = {
                    animationScope.launch { rippleProgress.animateTo(0f, rippleSpec) }
                },
            ) { _, _ -> }
        }

        Row(
            modifier = Modifier
                .graphicsLayer { translationX = panelOffset }
                .then(
                    if (isBlurEnabled) {
                        Modifier.drawBackdrop(
                            backdrop = backdrop,
                            shape = { SquircleCapsule },
                            effects = {
                                vibrancy()
                                blur(4.dp.toPx())
                                lens(
                                    refractionHeight = 24.dp.toPx(),
                                    refractionAmount = 24.dp.toPx(),
                                )
                            },
                            layerBlock = {
                                val width = size.width.coerceAtLeast(1f)
                                val scale = lerp(
                                    1f,
                                    1f + 16.dp.toPx() / width,
                                    dragAnimation.pressProgress,
                                )
                                scaleX = scale
                                scaleY = scale
                            },
                            onDrawSurface = { drawRect(containerColor) },
                        )
                    } else {
                        Modifier.background(opaqueSurfaceColor, SquircleCapsule)
                    },
                )
                .fillMaxWidth()
                .height(64.dp)
                .then(rippleDrawModifier)
                .then(rippleGestureModifier)
                .then(dragAnimation.modifier)
                .padding(horizontal = horizontalPadding),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabs.forEachIndexed { index, tab ->
                LiquidGlassTabItem(
                    tab = tab,
                    color = if (!isBlurEnabled && index == currentIndex) accentColor else tabContentColor,
                    selected = index == currentIndex,
                    scale = { 1f },
                    onClick = { activateTab(index) },
                )
            }
        }

        if (isBlurEnabled) {
            Row(
                modifier = Modifier
                    .clearAndSetSemantics { }
                    .alpha(0f)
                    .layerBackdrop(tabsBackdrop)
                    .graphicsLayer { translationX = panelOffset }
                    .drawBackdrop(
                        backdrop = backdrop,
                        shape = { SquircleCapsule },
                        effects = {
                            vibrancy()
                            blur(4.dp.toPx())
                            lens(
                                refractionHeight = 24.dp.toPx(),
                                refractionAmount = 24.dp.toPx(),
                            )
                        },
                        highlight = null,
                        shadow = null,
                        onDrawSurface = { drawRect(containerColor) },
                    )
                    .fillMaxWidth()
                    .height(56.dp)
                    .padding(horizontal = horizontalPadding),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                tabs.forEachIndexed { index, tab ->
                    LiquidGlassTabItem(
                        tab = tab,
                        color = accentColor,
                        selected = index == currentIndex,
                        scale = { lerp(1f, 1.2f, dragAnimation.pressProgress) },
                        onClick = { activateTab(index) },
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .graphicsLayer {
                    val progressOffset = dragAnimation.value * tabWidthPx
                    translationX = if (isLtr) {
                        horizontalPaddingPx + progressOffset + panelOffset
                    } else {
                        totalWidthPx - horizontalPaddingPx - tabWidthPx - progressOffset + panelOffset
                    }
                }
                .then(
                    if (isBlurEnabled) {
                        Modifier.drawBackdrop(
                            backdrop = combinedBackdrop,
                            shape = { SquircleCapsule },
                            effects = {
                                val progress = dragAnimation.pressProgress
                                lens(
                                    refractionHeight = 10.dp.toPx() * progress,
                                    refractionAmount = 14.dp.toPx() * progress,
                                    depthEffect = true,
                                    chromaticAberration = true,
                                )
                            },
                            highlight = {
                                Highlight.Default.copy(alpha = dragAnimation.pressProgress)
                            },
                            shadow = {
                                Shadow(alpha = dragAnimation.pressProgress)
                            },
                            innerShadow = {
                                InnerShadow(
                                    radius = 8.dp * dragAnimation.pressProgress,
                                    alpha = dragAnimation.pressProgress,
                                )
                            },
                            layerBlock = {
                                scaleX = dragAnimation.scaleX
                                scaleY = dragAnimation.scaleY
                                val velocity = dragAnimation.velocity / 10f
                                scaleX /= 1f - (velocity * 0.75f).fastCoerceIn(-0.2f, 0.2f)
                                scaleY *= 1f - (velocity * 0.25f).fastCoerceIn(-0.2f, 0.2f)
                            },
                            onDrawSurface = {
                                val progress = dragAnimation.pressProgress
                                drawRect(
                                    color = if (isLight) {
                                        Color.Black.copy(alpha = 0.1f)
                                    } else {
                                        Color.White.copy(alpha = 0.1f)
                                    },
                                    alpha = 1f - progress,
                                )
                                drawRect(Color.Black.copy(alpha = 0.03f * progress))
                            },
                        )
                    } else {
                        Modifier
                            .background(accentColor.copy(alpha = 0.15f), SquircleCapsule)
                    },
                )
                .width(tabWidth)
                .height(56.dp),
        )
    }
}


@Composable
private fun RowScope.LiquidGlassTabItem(
    tab: LiquidGlassTab,
    color: Color,
    selected: Boolean,
    scale: () -> Float,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .semantics(mergeDescendants = true) {
                this.selected = selected
                role = Role.Tab
                onClick {
                    onClick()
                    true
                }
            }
            .onKeyEvent { event ->
                val activationKey = event.key == Key.Enter ||
                    event.key == Key.NumPadEnter || event.key == Key.Spacebar
                if (activationKey) {
                    if (event.type == KeyEventType.KeyUp) onClick()
                    true
                } else {
                    false
                }
            }
            .focusable()
            .fillMaxHeight()
            .weight(1f)
            .graphicsLayer {
                scaleX = scale()
                scaleY = scale()
            },
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(
            1.dp,
            Alignment.CenterVertically,
        ),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = tab.icon,
            contentDescription = tab.label,
            tint = color,
        )
        Text(
            text = tab.label,
            style = MiuixTheme.textStyles.footnote2,
            color = color,
            maxLines = 1,
        )
    }
}
