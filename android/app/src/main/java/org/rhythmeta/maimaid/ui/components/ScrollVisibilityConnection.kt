package org.rhythmeta.maimaid.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource

@Composable
internal fun rememberScrollVisibilityConnection(
    visibility: MutableState<Boolean>,
    showDistancePx: Float,
    hideDistancePx: Float,
    searchFocused: Boolean = false,
    restoringSearchFocus: Boolean = false,
): NestedScrollConnection = remember(
    visibility,
    showDistancePx,
    hideDistancePx,
    searchFocused,
    restoringSearchFocus,
) {
    object : NestedScrollConnection {
        private var downwardDistance = 0f
        private var upwardDistance = 0f

        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            if (source != NestedScrollSource.UserInput) return Offset.Zero

            when {
                available.y > 0f -> {
                    upwardDistance = 0f
                    if (visibility.value) {
                        downwardDistance = 0f
                    } else {
                        downwardDistance += available.y
                        if (downwardDistance >= showDistancePx) {
                            visibility.value = true
                            downwardDistance = 0f
                        }
                    }
                }
                available.y < 0f -> {
                    downwardDistance = 0f
                    if (searchFocused || restoringSearchFocus || !visibility.value) {
                        upwardDistance = 0f
                    } else {
                        upwardDistance -= available.y
                        if (upwardDistance >= hideDistancePx) {
                            visibility.value = false
                            upwardDistance = 0f
                        }
                    }
                }
            }
            return Offset.Zero
        }
    }
}
