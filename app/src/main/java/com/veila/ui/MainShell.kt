package com.veila.ui

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.veila.R
import com.veila.ui.theme.LocalDarkTheme

/** The app's main sections. The first four sit in the bottom bar; settings is top right. */
enum class ShellTab { EXPERT, EMERGENCY, EVIDENCE, MAP, SETTINGS }

/** True inside [MainShell]: [AppScaffold] then draws a slim in-page header instead of an app bar. */
val LocalInShell = staticCompositionLocalOf { false }

private data class NavItem(
    @DrawableRes val icon: Int,
    val label: String,
    val tab: ShellTab?, // null = the exit button
)

private val StrokeWidth = 1.5.dp

// Floating bottom bar: the selected icon sits in a bubble that pokes out of a dip in the bar.
private val BarHeight = 64.dp
private val BarCorner = 24.dp
private val BubbleSize = 54.dp
private val BubbleRise = 10.dp                       // how far the bubble pokes above the bar
private val BubbleCenterY = BubbleSize / 2 - BubbleRise // from the bar's top edge
private val DipHalfWidth = 58.dp
private val DipDepth = BubbleCenterY + BubbleSize / 2 + 7.dp

/**
 * Frame around every main screen: logo and settings on top, the section's screen in the
 * middle, and five round buttons at the bottom. The selected button "melts" into the page
 * above it - the bar's top line dips around it in a U, filled with the page colour.
 */
@Composable
fun MainShell(
    selected: ShellTab,
    onSelect: (ShellTab) -> Unit,
    onQuickExit: () -> Unit,
    content: @Composable () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val items = listOf(
        NavItem(R.drawable.ic_nav_expert, stringResource(R.string.nav_expert), ShellTab.EXPERT),
        NavItem(R.drawable.ic_nav_emergency, stringResource(R.string.nav_emergency), ShellTab.EMERGENCY),
        NavItem(R.drawable.ic_nav_evidence, stringResource(R.string.nav_evidence), ShellTab.EVIDENCE),
        NavItem(R.drawable.ic_nav_map, stringResource(R.string.nav_map), ShellTab.MAP),
        NavItem(R.drawable.ic_nav_exit, stringResource(R.string.nav_exit), null),
    )
    Column(Modifier.fillMaxSize().background(colors.surface)) {
        ShellHeader(settingsSelected = selected == ShellTab.SETTINGS, onSettings = { onSelect(ShellTab.SETTINGS) })
        Box(
            Modifier.weight(1f).fillMaxWidth().background(colors.surfaceContainerLow),
        ) {
            // The page draws its own background (no Surface), so set the text colour here too;
            // otherwise plain text stays black in dark mode.
            CompositionLocalProvider(LocalInShell provides true, LocalContentColor provides colors.onSurface) { content() }
        }
        ShellNavBar(
            items = items,
            selectedIndex = items.indexOfFirst { it.tab == selected }.takeIf { it >= 0 },
            onClick = { item -> if (item.tab == null) onQuickExit() else onSelect(item.tab) },
        )
    }
}

@Composable
private fun ShellHeader(settingsSelected: Boolean, onSettings: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(start = 12.dp, end = 16.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(
            // Follows the app's own theme choice (Settings), which can differ from the phone's.
            painterResource(if (LocalDarkTheme.current) R.drawable.veila_logo_dark else R.drawable.veila_logo),
            contentDescription = stringResource(R.string.app_name),
            modifier = Modifier.height(52.dp),
        )
        Spacer(Modifier.weight(1f))
        val fill by animateColorAsState(
            if (settingsSelected) colors.secondaryContainer else Color.Transparent, label = "settingsFill",
        )
        Box(
            Modifier
                .size(46.dp)
                .clip(CircleShape)
                .background(fill)
                .border(StrokeWidth, colors.secondary, CircleShape)
                .selectable(selected = settingsSelected, role = Role.Tab, onClick = onSettings),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painterResource(R.drawable.ic_nav_settings),
                contentDescription = stringResource(R.string.settings),
                tint = colors.secondary,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

@Composable
private fun ShellNavBar(items: List<NavItem>, selectedIndex: Int?, onClick: (NavItem) -> Unit) {
    val colors = MaterialTheme.colorScheme
    // Remember the last real tab so the bubble sinks back in place while settings is open.
    var lastIndex by remember { mutableIntStateOf(selectedIndex ?: 2) }
    if (selectedIndex != null) lastIndex = selectedIndex
    val slot by animateFloatAsState(
        lastIndex.toFloat(),
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
        label = "bubbleX",
    )
    val shown by animateFloatAsState(
        if (selectedIndex != null) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMedium),
        label = "bubbleShown",
    )
    val bubbleColor by animateColorAsState(
        if (items[lastIndex].tab == ShellTab.EMERGENCY) colors.error else colors.primary,
        label = "bubbleColor",
    )
    val barColor = colors.surface

    // The floating bar sits on the page colour, so the dip reads as a bite out of the bar.
    Box(
        Modifier
            .fillMaxWidth()
            .background(colors.surfaceContainerLow)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(start = 16.dp, end = 16.dp, top = BubbleRise + 6.dp, bottom = 12.dp),
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth().height(BarHeight)) {
            val slotWidth = maxWidth / items.size
            Canvas(Modifier.matchParentSize()) {
                val cx = slotWidth.toPx() * (slot + 0.5f)
                val w = DipHalfWidth.toPx()
                val depth = DipDepth.toPx() * shown
                val bar = Path().apply {
                    addRoundRect(RoundRect(Rect(Offset.Zero, size), CornerRadius(BarCorner.toPx())))
                }
                // A smooth bowl: flat at the bar's edge, easing down to [depth] under the bubble.
                val dip = Path().apply {
                    moveTo(cx - w, -1f)
                    cubicTo(cx - w * 0.62f, -1f, cx - w * 0.64f, depth, cx, depth)
                    cubicTo(cx + w * 0.64f, depth, cx + w * 0.62f, -1f, cx + w, -1f)
                    close()
                }
                drawPath(Path().apply { op(bar, dip, PathOperation.Difference) }, barColor)

                val r = BubbleSize.toPx() / 2 * shown
                drawCircle(bubbleColor, r, Offset(cx, BubbleCenterY.toPx()))
            }
            Row(Modifier.fillMaxSize()) {
                items.forEachIndexed { i, item ->
                    NavButton(item, selected = i == selectedIndex, width = slotWidth, onClick = { onClick(item) })
                }
            }
        }
    }
}

@Composable
private fun NavButton(item: NavItem, selected: Boolean, width: Dp, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val idleTint = when (item.tab) {
        ShellTab.EMERGENCY -> colors.error
        null -> colors.tertiary // exit to calculator
        else -> colors.secondary
    }
    val tint by animateColorAsState(if (selected) Color.White else idleTint, label = "navTint")
    // The selected icon rises from the bar into the bubble.
    val lift by animateDpAsState(
        if (selected) BubbleCenterY - BarHeight / 2 else 0.dp,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow),
        label = "navLift",
    )
    Box(
        Modifier
            .width(width)
            .fillMaxHeight()
            .selectable(
                selected = selected,
                role = if (item.tab == null) Role.Button else Role.Tab,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painterResource(item.icon),
            contentDescription = item.label,
            tint = tint,
            modifier = Modifier.offset(y = lift).size(if (selected) 26.dp else 24.dp),
        )
    }
}
