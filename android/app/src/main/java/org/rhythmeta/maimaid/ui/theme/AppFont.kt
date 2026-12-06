package org.rhythmeta.maimaid.ui.theme

import androidx.compose.ui.text.font.FontFamily
import top.yukonga.miuix.kmp.theme.TextStyles

/** 拉丁字体选项（字母/数字）。字体按需下载，不随包体分发。 */
enum class WesternFont(val value: String) {
    Default("default"),
    Sora("sora"),
    Nunito("nunito"),
    ;

    companion object {
        fun fromValue(value: String?): WesternFont = entries.firstOrNull { it.value == value } ?: Default
    }
}

/** CJK 字体选项。Noto 按当前语言选择 SC / TC / JP。 */
enum class CjkFont(val value: String) {
    Default("default"),
    Noto("noto"),
    ;

    companion object {
        fun fromValue(value: String?): CjkFont = entries.firstOrNull { it.value == value } ?: Default
    }
}

/** 把同一套字号样式整体换成指定字体族，其余度量保持不变。 */
fun TextStyles.withFontFamily(family: FontFamily): TextStyles = copy(
    main = main.copy(fontFamily = family),
    paragraph = paragraph.copy(fontFamily = family),
    body1 = body1.copy(fontFamily = family),
    body2 = body2.copy(fontFamily = family),
    button = button.copy(fontFamily = family),
    footnote1 = footnote1.copy(fontFamily = family),
    footnote2 = footnote2.copy(fontFamily = family),
    headline1 = headline1.copy(fontFamily = family),
    headline2 = headline2.copy(fontFamily = family),
    subtitle = subtitle.copy(fontFamily = family),
    title1 = title1.copy(fontFamily = family),
    title2 = title2.copy(fontFamily = family),
    title3 = title3.copy(fontFamily = family),
    title4 = title4.copy(fontFamily = family),
)
