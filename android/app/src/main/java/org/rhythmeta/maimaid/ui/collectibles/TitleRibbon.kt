package org.rhythmeta.maimaid.ui.collectibles

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalDensity
import org.rhythmeta.maimaid.ui.components.fadingMarquee
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer

private data class RibbonColors(val shadow: Brush, val rim: Brush, val face: Brush)

private fun metallic(shadow: Long, rim: Long, top: Long, bottom: Long) = RibbonColors(
    SolidColor(Color(shadow)),
    SolidColor(Color(rim)),
    Brush.verticalGradient(0.51f to Color(top), 0.52f to Color(bottom)),
)

private val normal = metallic(0xFF5C5D66, 0xFFB8B8B8, 0xFFF9F9F9, 0xFFDADADA)
private val bronze = metallic(0xFF81350F, 0xFFDD723E, 0xFFFB9A6A, 0xFFDD723E)
private val silver = metallic(0xFF2336AC, 0xFFB7D2F7, 0xFFE0E3F8, 0xFF94B5E2)
private val gold = metallic(0xFFBB3E07, 0xFFFFE468, 0xFFFFDF4B, 0xFFFABF05)

private fun rainbow(size: Size): RibbonColors {
    fun stripes(vararg colors: Long): Brush {
        val stops = (0..10).flatMap { i ->
            val color = Color(colors[i % colors.size])
            listOf(i / 11f to color, (i + 1) / 11f to color)
        }
        return Brush.linearGradient(
            *stops.toTypedArray(),
            end = Offset(size.width * 0.55f, size.width * 0.54f),
        )
    }
    return RibbonColors(
        shadow = stripes(0xFFB93528, 0xFFB9782E, 0xFFB99F35, 0xFF5BA81F, 0xFF3B88B0),
        rim = stripes(0xFFFF6D51, 0xFFFFD360, 0xFFFFED6E, 0xFFBDF341, 0xFF7ADEF9),
        face = Brush.horizontalGradient(
            0.05f to Color(0xFFFAAA8B), 0.19f to Color(0xFFFAFA73),
            0.39f to Color(0xFFFAFA73), 0.53f to Color(0xFFBEFAFA),
            0.65f to Color(0xFFBEFAFA), 0.8f to Color(0xFFFAC5FA), 1f to Color(0xFFB9DBFF),
        ),
    )
}

// The 268:25 DX NET strip includes a three-unit shadow below the raised face.
@Composable
internal fun TitleRibbon(label: String, rarity: String?, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(
        contentAlignment = Alignment.Center,
        modifier = modifier.fillMaxWidth().aspectRatio(268f / 25f)
            .semantics { text = AnnotatedString(label) }
            .drawWithCache {
                val unit = size.height / 25f
                val colors = when (rarity) {
                    "Bronze" -> bronze
                    "Silver" -> silver
                    "Gold" -> gold
                    "Rainbow" -> rainbow(size)
                    else -> normal
                }
                val faceSize = Size(size.width - 4 * unit, 18 * unit)
                val faceOrigin = Offset(2 * unit, 2 * unit)
                val shine = Brush.verticalGradient(
                    0.5f to Color.White.copy(alpha = 0.46f), 0.51f to Color.Transparent,
                )
                onDrawBehind {
                    drawRoundRect(colors.shadow, cornerRadius = CornerRadius(11 * unit))
                    drawRoundRect(colors.rim, size = Size(size.width, 22 * unit), cornerRadius = CornerRadius(11 * unit))
                    drawRoundRect(colors.face, faceOrigin, faceSize, CornerRadius(9 * unit))
                    if (rarity == "Rainbow") drawRoundRect(shine, faceOrigin, faceSize, CornerRadius(9 * unit))
                }
            },
    ) {
        val unit = maxHeight / 25f
        val density = LocalDensity.current
        val fontSize = with(density) { (unit * 14).toSp() }
        val layout = measurer.measure(
            text = label,
            style = TextStyle(fontSize = fontSize, fontWeight = FontWeight.Bold),
            softWrap = false,
            maxLines = 1,
        )
        val textWidth = with(density) { layout.size.width.toDp() }
        Spacer(
            Modifier.padding(start = unit * 9, end = unit * 9, bottom = unit * 3)
                .fadingMarquee(edgeWidth = unit * 5)
                .size(textWidth + unit * 4, unit * 22)
                .drawWithCache {
                    val origin = Offset(unit.toPx() * 2, (size.height - layout.size.height) / 2)
                    val outline = Stroke(width = 2.1f * unit.toPx(), join = StrokeJoin.Round)
                    onDrawBehind {
                        drawText(layout, Color.Black, origin, drawStyle = outline)
                        drawText(layout, Color.White, origin, drawStyle = Fill)
                    }
                },
        )
    }
}
