package org.rhythmeta.maimaid.ui.util

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/**
 * でらっくすRATING 段位牌配色。区间与游戏内奖牌一致，色值取自牌面：
 * [light] 是牌面高光，[mid] 是主体色，用于渐变底部。
 */
private data class RatingPlate(val light: Color, val mid: Color)

private fun ratingPlate(rating: Int): RatingPlate = when {
    rating >= 14_500 -> RatingPlate(Color(0xFFF7EBB4), Color(0xFFDCC25F)) // 白金
    rating >= 14_000 -> RatingPlate(Color(0xFFFFE79B), Color(0xFFE9A81A)) // 金
    rating >= 13_000 -> RatingPlate(Color(0xFFBFE6F7), Color(0xFF6FA8C9)) // 银
    rating >= 12_000 -> RatingPlate(Color(0xFFF5B67F), Color(0xFFC9612C)) // 铜
    rating >= 10_000 -> RatingPlate(Color(0xFFD79BF7), Color(0xFF9A34E0)) // 紫
    rating >= 7_000 -> RatingPlate(Color(0xFFF98F8E), Color(0xFFD93B41)) // 赤
    rating >= 4_000 -> RatingPlate(Color(0xFFFBCB4A), Color(0xFFE07C08)) // 橙
    rating >= 2_000 -> RatingPlate(Color(0xFFA8F27C), Color(0xFF52B92C)) // 绿
    rating >= 1_000 -> RatingPlate(Color(0xFF8FE8F7), Color(0xFF2FA6D8)) // 青
    else -> RatingPlate(Color(0xFFE6FAFF), Color(0xFF6FC0DC)) // 白
}

/** 16000+ 的虹彩牌：洋红、金、绿、青交替。 */
private val HoloColors = listOf(
    Color(0xFFFF4FD8),
    Color(0xFFFFD84F),
    Color(0xFF6BFF8F),
    Color(0xFF4FD8FF),
    Color(0xFFB44FFF),
    Color(0xFFFF6FB5),
)

/** 15000～15999 的虹牌：牌面偏柔和，避免数字被高饱和色切碎。 */
private val RainbowColors = listOf(
    Color(0xFFFF8A96),
    Color(0xFFFFC470),
    Color(0xFFFFF27E),
    Color(0xFF8FF09B),
    Color(0xFF8FCFFF),
    Color(0xFFBE97FF),
    Color(0xFFFF97D8),
)

/**
 * 段位牌渐变里的一组色标，供 Compose 画刷和小组件的位图文字共用。
 *
 * @param dimOnLightSurface 深色文字/浅色卡片上要压暗一档才够对比；画在主题强调色上时传 false，
 *   让牌面原色直接显示。
 */
internal fun ratingGradientColors(rating: Int, dimOnLightSurface: Boolean): List<Color> {
    fun Color.forTheme(): Color = if (!dimOnLightSurface) {
        this
    } else {
        Color(red * 0.72f, green * 0.72f, blue * 0.72f, alpha)
    }

    return when {
        rating >= 16_000 -> HoloColors
        rating >= 15_000 -> RainbowColors
        else -> ratingPlate(rating).let { listOf(it.light, it.mid) }
    }.map { it.forTheme() }
}

internal fun ratingBrush(rating: Int, dimOnLightSurface: Boolean): Brush {
    val colors = ratingGradientColors(rating, dimOnLightSurface)
    // 虹牌用对角渐变，其余档位沿牌面做竖向渐变。
    return if (rating >= 15_000) {
        Brush.linearGradient(colors, start = Offset.Zero, end = Offset.Infinite)
    } else {
        Brush.verticalGradient(colors)
    }
}
