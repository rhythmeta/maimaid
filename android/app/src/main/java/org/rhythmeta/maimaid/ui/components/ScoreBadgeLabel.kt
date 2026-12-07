package org.rhythmeta.maimaid.ui.components

import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontSynthesis
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import kotlin.math.roundToInt
import top.yukonga.miuix.kmp.basic.Text

@Composable
internal fun ScoreBadgeLabel(
    text: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    overflow: TextOverflow = TextOverflow.Clip,
) {
    val size = with(LocalDensity.current) { style.fontSize.toPx() }
    val resolvedTypeface = LocalFontFamilyResolver.current.resolve(
        fontFamily = style.fontFamily,
        fontWeight = FontWeight.Bold,
        fontStyle = style.fontStyle ?: FontStyle.Normal,
        fontSynthesis = style.fontSynthesis ?: FontSynthesis.All,
    ).value as Typeface
    val (bounds, advance) = remember(text, size, resolvedTypeface) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size
            typeface = resolvedTypeface
        }
        val ink = Rect()
        paint.getTextBounds(text, 0, text.length, ink)
        ink to paint.measureText(text)
    }

    Text(
        text = text,
        modifier = modifier.layout { measurable, constraints ->
            val label = measurable.measure(constraints)
            val baseline = label[FirstBaseline]
            // Keep the line box for layout and center the visible glyphs inside it.
            val centerInk = !bounds.isEmpty && baseline != AlignmentLine.Unspecified &&
                label.width >= advance.roundToInt()
            val x = if (centerInk) (advance / 2 - bounds.exactCenterX()).roundToInt() else 0
            val y = if (centerInk) (label.height / 2f - baseline - bounds.exactCenterY()).roundToInt() else 0
            layout(label.width, label.height) { label.place(x, y) }
        },
        style = style,
        fontWeight = FontWeight.Bold,
        color = color,
        maxLines = 1,
        overflow = overflow,
    )
}
