package org.rhythmeta.maimaid.ui.components

import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue

internal val LocalPageContentScrollState = compositionLocalOf<PageContentScrollState?> { null }

@Stable
internal class PageContentScrollState {
    private var readCanScrollBackward by mutableStateOf<(() -> Boolean)?>(null)

    val canScrollBackward: Boolean
        get() = readCanScrollBackward?.invoke() ?: false

    fun attach(source: () -> Boolean) {
        readCanScrollBackward = source
    }

    fun detach(source: () -> Boolean) {
        if (readCanScrollBackward === source) readCanScrollBackward = null
    }
}

/** Registers the active scrollable displayed behind the page's top bar. */
@Composable
internal fun TrackTopBarContentScroll(canScrollBackward: () -> Boolean) {
    val pageScroll = LocalPageContentScrollState.current ?: return
    val latestSource by rememberUpdatedState(canScrollBackward)
    DisposableEffect(pageScroll) {
        val source = { latestSource() }
        pageScroll.attach(source)
        onDispose { pageScroll.detach(source) }
    }
}

@Composable
internal fun TrackTopBarContentScroll(state: ScrollableState) {
    TrackTopBarContentScroll { state.canScrollBackward }
}

@Composable
internal fun rememberTopBarLazyListState(): LazyListState {
    val state = rememberLazyListState()
    TrackTopBarContentScroll(state)
    return state
}
