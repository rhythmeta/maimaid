package org.rhythmeta.maimaid.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.squircle.squircleBackground
import top.yukonga.miuix.kmp.theme.MiuixTheme

data class GridScoreBadgeLabel(val text: String, val color: Color)

/**
 * 徽标贴住的格子角落；格子负责裁掉外侧圆角，这里只圆朝向封面中心的内侧角。
 * 调用方用 `Modifier.align(...)` 放到同一角落。
 */
enum class GridScoreBadgeCorner(val alignsEnd: Boolean) {
    TopStart(false),
    TopEnd(true),
    BottomStart(false),
    BottomEnd(true),
}

/**
 * 网格封面角落的状态徽标：评级 / FC / FS / PC，或牌子进度的达成标记。
 * 面板贴着格子角落，格子边框由调用方绘制在它上面；[badgeScale] 用于在缩放网格中按未缩放的尺寸排版。
 */
private data class GridScoreBadgeRadii(val topStart: Dp, val topEnd: Dp, val bottomEnd: Dp, val bottomStart: Dp)

/** 朝向封面中心的内侧角圆 5dp，贴住格子的一侧跟随格子圆角。 */
private fun badgeCornerRadii(corner: GridScoreBadgeCorner, cornerRadius: Dp): GridScoreBadgeRadii = when (corner) {
    GridScoreBadgeCorner.TopStart -> GridScoreBadgeRadii(cornerRadius, 0.dp, 5.dp, 0.dp)
    GridScoreBadgeCorner.TopEnd -> GridScoreBadgeRadii(0.dp, cornerRadius, 0.dp, 5.dp)
    GridScoreBadgeCorner.BottomStart -> GridScoreBadgeRadii(0.dp, 5.dp, 0.dp, cornerRadius)
    GridScoreBadgeCorner.BottomEnd -> GridScoreBadgeRadii(5.dp, 0.dp, cornerRadius, 0.dp)
}

@Composable
fun GridScoreBadge(
    labels: List<GridScoreBadgeLabel>,
    panelTint: Color,
    compact: Boolean,
    cornerRadius: Dp,
    modifier: Modifier = Modifier,
    corner: GridScoreBadgeCorner = GridScoreBadgeCorner.BottomEnd,
    badgeScale: () -> Float = { 1f },
) {
    val background = panelTint.copy(alpha = 0.13f).compositeOver(MiuixTheme.colorScheme.surfaceContainer.copy(alpha = 1f))
    val radii = badgeCornerRadii(corner, cornerRadius)
    val badgeStyle = MiuixTheme.textStyles.footnote2
    val textStyle = if (compact) {
        badgeStyle.copy(fontSize = 7.sp, lineHeight = 9.sp)
    } else {
        badgeStyle.copy(fontSize = 9.sp)
    }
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
                topStart = radii.topStart,
                topEnd = radii.topEnd,
                bottomEnd = radii.bottomEnd,
                bottomStart = radii.bottomStart,
                extension = SquircleExtension,
            )
            .padding(
                start = if (corner.alignsEnd) 4.dp else 5.dp,
                top = 2.dp,
                end = if (corner.alignsEnd) 5.dp else 4.dp,
                bottom = 2.dp,
            ),
        horizontalArrangement = Arrangement.spacedBy(
            if (compact) 3.dp else 5.dp,
            if (corner.alignsEnd) Alignment.End else Alignment.Start,
        ),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        for (label in labels) {
            Text(
                text = label.text,
                style = textStyle,
                fontWeight = FontWeight.Bold,
                color = label.color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
