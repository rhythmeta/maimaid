package org.rhythmeta.maimaid.ui.song

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import org.rhythmeta.maimaid.ui.components.SquircleExtension
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.squircle.squircleSurface
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun ScoreTintBadge(
    text: String,
    color: Color,
    compact: Boolean = false,
    fontSize: TextUnit? = null,
    modifier: Modifier = Modifier,
    textColor: Color = color,
) {
    Text(
        text = text,
        style = fontSize?.let { MiuixTheme.textStyles.footnote2.copy(fontSize = it) }
            ?: MiuixTheme.textStyles.footnote2,
        fontWeight = FontWeight.Bold,
        color = textColor,
        maxLines = 1,
        modifier = modifier
            .squircleSurface(
                color.copy(alpha = 0.14f),
                if (compact) 4.dp else 5.dp,
                SquircleExtension,
            )
            .wrapContentHeight()
            .padding(
                horizontal = if (compact) 4.dp else 5.dp,
                vertical = if (compact) 1.dp else 2.dp,
            ),
    )
}
