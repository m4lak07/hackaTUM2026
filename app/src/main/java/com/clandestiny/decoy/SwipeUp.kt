package com.clandestiny.decoy

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlin.math.abs

/**
 * Calls [onSwipeUp] after a long upward swipe anywhere on this element.
 * Observes pointer events without consuming them, so the decoy's own buttons still work.
 */
fun Modifier.onSwipeUp(onSwipeUp: () -> Unit): Modifier = composed {
    val action by rememberUpdatedState(onSwipeUp)
    val threshold = with(LocalDensity.current) { 160.dp.toPx() }
    pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            var dx = 0f
            var dy = 0f
            while (true) {
                val change = awaitPointerEvent(PointerEventPass.Initial)
                    .changes.firstOrNull { it.id == down.id } ?: break
                dx = change.position.x - down.position.x
                dy = change.position.y - down.position.y
                if (!change.pressed) break
            }
            if (dy < -threshold && abs(dx) < abs(dy) / 2) action()
        }
    }
}
