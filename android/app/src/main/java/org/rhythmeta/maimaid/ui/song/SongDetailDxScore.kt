package org.rhythmeta.maimaid.ui.song

import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontSynthesis
import androidx.compose.ui.text.font.FontWeight
import org.rhythmeta.maimaid.core.data.ScoreRules
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun RowScope.SongDetailDxScore(dxScore: Int, maxDxScore: Int) {
    val progress = ScoreRules.dxStarProgress(dxScore, maxDxScore)
    val score = if (maxDxScore > 0) "$dxScore / $maxDxScore" else dxScore.toString()
    val scoreStyle = MiuixTheme.textStyles.body2
    Column(
        modifier = alignScoreDigitsTop(score, scoreStyle),
        horizontalAlignment = Alignment.End,
    ) {
        Text(text = score, style = scoreStyle)
        if (progress != null) {
            val current = "${progress.stars}★ +${progress.pointsAboveMinimum}"
            val nextStar = progress.pointsToNextStar?.let { " · ${progress.stars + 1}★ -$it" }.orEmpty()
            val pointsToMaximum = (maxDxScore - dxScore).coerceAtLeast(0)
            Text(
                text = "$current$nextStar",
                style = MiuixTheme.textStyles.footnote2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                maxLines = 1,
            )
            Text(
                text = "MAX -$pointsToMaximum",
                style = MiuixTheme.textStyles.footnote2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                maxLines = 1,
            )
        }
    }
}

@Composable
internal fun RowScope.alignScoreDigitsTop(text: String, style: TextStyle): Modifier {
    val digits = text.filter(Char::isDigit)
    val textSize = with(LocalDensity.current) { style.fontSize.toPx() }
    val resolvedTypeface = LocalFontFamilyResolver.current.resolve(
        fontFamily = style.fontFamily,
        fontWeight = style.fontWeight ?: FontWeight.Normal,
        fontStyle = style.fontStyle ?: FontStyle.Normal,
        fontSynthesis = style.fontSynthesis ?: FontSynthesis.All,
    ).value as Typeface
    val inkTop = remember(digits, textSize, resolvedTypeface) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            setTextSize(textSize)
            typeface = resolvedTypeface
        }
        val bounds = Rect()
        paint.getTextBounds(digits, 0, digits.length, bounds)
        bounds.top
    }

    // The first baseline locates the text line, while the bounds locate the visible digits.
    return Modifier.alignBy { measured ->
        val baseline = measured[FirstBaseline]
        if (baseline == AlignmentLine.Unspecified) baseline else baseline + inkTop
    }
}
