package com.veila.decoy

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.abs

/**
 * Calls [onSwipeUp] after an upward swipe of at least [distance] on this element.
 * With [fromBottom], only swipes that start within that distance of the element's bottom count.
 * Observes pointer events without consuming them, so buttons underneath still work.
 */
fun Modifier.onSwipeUp(
    fromBottom: Dp? = null,
    distance: Dp = 160.dp,
    onSwipeUp: () -> Unit,
): Modifier = composed {
    val action by rememberUpdatedState(onSwipeUp)
    val density = LocalDensity.current
    val threshold = with(density) { distance.toPx() }
    val zone = fromBottom?.let { with(density) { it.toPx() } }
    pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            if (zone != null && down.position.y < size.height - zone) return@awaitEachGesture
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
