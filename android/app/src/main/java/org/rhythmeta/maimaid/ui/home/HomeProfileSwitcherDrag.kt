package org.rhythmeta.maimaid.ui.home

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.layout.LayoutCoordinates

internal class HomeProfileSwitcherDrag {
    var position by mutableStateOf<Offset?>(null)
        private set
    var onRelease: ((Offset) -> Unit)? = null
    private var lastPosition: Offset? = null

    fun move(position: Offset) {
        lastPosition = position
        if (this.position != null) this.position = position
    }

    fun start() {
        position = lastPosition
    }

    fun release(position: Offset) {
        val select = this.position != null
        cancel()
        if (select) onRelease?.invoke(position)
    }

    fun cancel() {
        lastPosition = null
        position = null
    }
}

/** Continue listening at the source card, which owns the hit path for the entire press. */
internal suspend fun PointerInputScope.trackHomeProfileSwitcherDrag(
    drag: HomeProfileSwitcherDrag,
    coordinates: () -> LayoutCoordinates?,
) {
    fun positionInRoot(position: Offset): Offset? = coordinates()
        ?.takeIf { it.isAttached }
        ?.localToRoot(position)

    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        val start = positionInRoot(down.position) ?: return@awaitEachGesture
        drag.move(start)
        try {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                val position = positionInRoot(change.position) ?: break
                if (change.isConsumed || event.changes.any { it.id != down.id && it.pressed }) break
                if (drag.position != null) change.consume()
                if (!change.pressed) {
                    drag.release(position)
                    break
                }
                drag.move(position)
            }
        } finally {
            drag.cancel()
        }
    }
}
