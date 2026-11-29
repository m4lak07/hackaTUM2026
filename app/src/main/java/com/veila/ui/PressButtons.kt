package com.veila.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.contentColorFor
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.hypot
import kotlin.math.max

/*
 * Drop-in replacements for the Material buttons with a press animation that is easy to see,
 * e.g. on a projector in a live demo. Screens import these instead of the androidx.compose.material3
 * versions; the parameters are the same.
 *
 * - Strong buttons (primary magenta, emergency red, the green exit colour): a lighter circle
 *   grows from the finger over the button.
 * - Pale, outlined and text buttons: a primary-coloured circle grows from the finger and the
 *   button turns primary, its text and border following.
 *
 * The click fires once the circle has covered the button, which is at most ~0.2 s after the
 * finger lifts, so the animation is still seen before the next screen appears.
 *
 * The decoy calculator keeps the plain Material buttons: it has to look and type like an
 * ordinary calculator.
 */

private const val GROW_MS = 380   // while the finger is down
private const val FINISH_MS = 180 // after it lifts, before the click fires
private const val FADE_MS = 260

private class PressFill {
    val reach = Animatable(0f) // circle radius, 0..1 of what it takes to cover the button
    val alpha = Animatable(0f)
    var origin by mutableStateOf(Offset.Unspecified)
    var busy = false // a click is playing out; ignore new presses until it is done
}

@Composable
private fun PressBox(
    onClick: () -> Unit,
    modifier: Modifier,
    enabled: Boolean,
    shape: Shape,
    container: Color,
    content: Color,
    border: BorderStroke?,
    role: Role?,
    inner: @Composable () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val strong = container == scheme.primary || container == scheme.error || container == scheme.tertiary
    val fill = if (strong) Color.White.copy(alpha = 0.32f) else scheme.primary

    val state = remember { PressFill() }
    val scope = rememberCoroutineScope()
    val source = remember { MutableInteractionSource() }
    val currentOnClick by rememberUpdatedState(onClick)

    LaunchedEffect(source) {
        source.interactions.collect { i ->
            if (state.busy) return@collect
            when (i) {
                is PressInteraction.Press -> {
                    state.origin = i.pressPosition
                    launch {
                        state.alpha.snapTo(1f)
                        state.reach.snapTo(0f)
                        state.reach.animateTo(1f, tween(GROW_MS, easing = FastOutSlowInEasing))
                    }
                }
                is PressInteraction.Cancel -> launch { state.alpha.animateTo(0f, tween(FADE_MS)) }
                else -> Unit
            }
        }
    }

    val click: () -> Unit = click@{
        if (state.busy) return@click
        state.busy = true
        scope.launch {
            try {
                try {
                    if (state.alpha.value < 1f) state.alpha.snapTo(1f) // keyboard / TalkBack click
                    val left = 1f - state.reach.value
                    if (left > 0f) state.reach.animateTo(1f, tween((left * FINISH_MS).toInt().coerceAtLeast(60)))
                } catch (e: CancellationException) {
                    if (!isActive) throw e // the screen went away; otherwise an animation clash, carry on
                }
                currentOnClick()
                state.alpha.animateTo(0f, tween(FADE_MS))
                state.reach.snapTo(0f)
            } finally {
                state.busy = false
            }
        }
    }

    // How far the button has turned into the fill colour, for the text and border.
    val t = if (strong) 0f else state.reach.value * state.alpha.value
    val contentColor = lerp(content, scheme.onPrimary, t)
    val borderNow = border?.let { b ->
        val c = (b.brush as? SolidColor)?.value
        if (c == null || t == 0f) b else BorderStroke(b.width, lerp(c, scheme.primary, t))
    }

    Box(
        modifier
            .minimumInteractiveComponentSize()
            .clip(shape)
            .background(container, shape)
            .drawBehind {
                val a = state.alpha.value
                val r = state.reach.value
                if (a <= 0f || r <= 0f) return@drawBehind
                val o = if (state.origin.isSpecified) state.origin else center
                val cover = max(
                    max(hypot(o.x, o.y), hypot(size.width - o.x, o.y)),
                    max(hypot(o.x, size.height - o.y), hypot(size.width - o.x, size.height - o.y)),
                )
                drawCircle(fill, radius = cover * r, center = o, alpha = a)
            }
            .then(if (borderNow != null) Modifier.border(borderNow, shape) else Modifier)
            .clickable(interactionSource = source, indication = null, enabled = enabled, role = role, onClick = click),
        propagateMinConstraints = true,
    ) {
        CompositionLocalProvider(LocalContentColor provides contentColor) { inner() }
    }
}

@Composable
private fun PressButton(
    onClick: () -> Unit,
    modifier: Modifier,
    enabled: Boolean,
    shape: Shape,
    colors: ButtonColors,
    border: BorderStroke?,
    contentPadding: PaddingValues,
    content: @Composable RowScope.() -> Unit,
) {
    PressBox(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        shape = shape,
        container = if (enabled) colors.containerColor else colors.disabledContainerColor,
        content = if (enabled) colors.contentColor else colors.disabledContentColor,
        border = border,
        role = Role.Button,
    ) {
        ProvideTextStyle(MaterialTheme.typography.labelLarge) {
            Row(
                Modifier
                    .defaultMinSize(minWidth = ButtonDefaults.MinWidth, minHeight = ButtonDefaults.MinHeight)
                    .padding(contentPadding),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
                content = content,
            )
        }
    }
}

@Composable
fun Button(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = ButtonDefaults.shape,
    colors: ButtonColors = ButtonDefaults.buttonColors(),
    border: BorderStroke? = null,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    content: @Composable RowScope.() -> Unit,
) = PressButton(onClick, modifier, enabled, shape, colors, border, contentPadding, content)

@Composable
fun FilledTonalButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = ButtonDefaults.filledTonalShape,
    colors: ButtonColors = ButtonDefaults.filledTonalButtonColors(),
    border: BorderStroke? = null,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    content: @Composable RowScope.() -> Unit,
) = PressButton(onClick, modifier, enabled, shape, colors, border, contentPadding, content)

@Composable
fun OutlinedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = ButtonDefaults.outlinedShape,
    colors: ButtonColors = ButtonDefaults.outlinedButtonColors(),
    border: BorderStroke? = ButtonDefaults.outlinedButtonBorder(enabled),
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    content: @Composable RowScope.() -> Unit,
) = PressButton(onClick, modifier, enabled, shape, colors, border, contentPadding, content)

@Composable
fun TextButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = ButtonDefaults.textShape,
    colors: ButtonColors = ButtonDefaults.textButtonColors(),
    border: BorderStroke? = null,
    contentPadding: PaddingValues = ButtonDefaults.TextButtonContentPadding,
    content: @Composable RowScope.() -> Unit,
) = PressButton(onClick, modifier, enabled, shape, colors, border, contentPadding, content)

/** A tappable Material card (default card colours and shape) with the press animation. */
@Composable
fun PressCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = CardDefaults.cardColors()
    PressBox(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        shape = CardDefaults.shape,
        container = colors.containerColor,
        content = colors.contentColor,
        border = null,
        role = null,
    ) { Column(content = content) }
}

/** A tappable surface (custom colour, shape and border) with the press animation. */
@Composable
fun PressSurface(
    onClick: () -> Unit,
    shape: Shape,
    color: Color,
    modifier: Modifier = Modifier,
    border: BorderStroke? = null,
    content: @Composable () -> Unit,
) {
    PressBox(
        onClick = onClick,
        modifier = modifier,
        enabled = true,
        shape = shape,
        container = color,
        content = contentColorFor(color),
        border = border,
        role = Role.Button,
        inner = content,
    )
}
