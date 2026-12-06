package org.rhythmeta.maimaid.ui.util

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

private fun ratingColor(rating: Int): Color = when {
    rating >= 15_000 -> Color(0xFFFF6100)
    rating >= 14_500 -> Color(0xFFE5E4E2)
    rating >= 14_000 -> Color(0xFFFFD700)
    rating >= 13_000 -> Color(0xFFC0C0C0)
    rating >= 12_000 -> Color(0xFFCD7F32)
    rating >= 10_000 -> Color(0xFFD084FF)
    rating >= 7_000 -> Color(0xFFFF5E5E)
    rating >= 4_000 -> Color(0xFFFFD400)
    rating >= 2_000 -> Color(0xFF46D246)
    rating >= 1_000 -> Color(0xFF56A6FF)
    else -> Color(0xFF8E8E93)
}

internal fun ratingBrush(rating: Int, darkTheme: Boolean): Brush {
    fun Color.forTheme(): Color = if (darkTheme) {
        this
    } else {
        Color(red * 0.72f, green * 0.72f, blue * 0.72f, alpha)
    }

    return when {
        rating >= 15_000 -> Brush.linearGradient(
            colors = listOf(
                Color(0xFFFF5E5E),
                Color(0xFFFFBA5E),
                Color(0xFFFFF75E),
                Color(0xFF5EFF5E),
                Color(0xFF5EBAFF),
                Color(0xFFBA5EFF),
                Color(0xFFFF5EBA),
            ).map { it.forTheme() },
            start = Offset.Zero,
            end = Offset.Infinite,
        )
        rating >= 14_500 -> Brush.linearGradient(
            colors = listOf(
                Color(0xFFD3D3D3),
                Color.White,
                Color(0xFFD3D3D3),
            ).map { it.forTheme() },
            start = Offset.Zero,
            end = Offset.Infinite,
        )
        rating >= 14_000 -> Brush.verticalGradient(
            colors = listOf(Color(0xFFFFD700), Color(0xFFFFA500)).map { it.forTheme() },
        )
        else -> Brush.linearGradient(
            listOf(ratingColor(rating).forTheme(), ratingColor(rating).forTheme()),
        )
    }
}
