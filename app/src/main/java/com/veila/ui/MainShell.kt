package com.veila.ui

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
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
import com.veila.ui.theme.VeilaColors

/** The app's main sections. The first four sit in the bottom bar; settings is top right. */
enum class ShellTab { EXPERT, EMERGENCY, EVIDENCE, MAP, SETTINGS }

/** True inside [MainShell]: [AppScaffold] then draws a slim in-page header instead of an app bar. */
val LocalInShell = staticCompositionLocalOf { false }

private data class NavItem(
    @DrawableRes val icon: Int,
    val label: String,
    val tab: ShellTab?, // null = the exit button
)

private val BarLineY = 1.dp
private val CircleTop = 8.dp
private val CircleSize = 54.dp
private val Fillet = 10.dp
private val StrokeWidth = 1.5.dp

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
            CompositionLocalProvider(LocalInShell provides true) { content() }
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
            painterResource(R.drawable.veila_logo),
            contentDescription = stringResource(R.string.app_name),
            modifier = Modifier.height(52.dp),
        )
        Spacer(Modifier.weight(1f))
        val fill by animateColorAsState(
            if (settingsSelected) colors.primaryContainer else Color.Transparent, label = "settingsFill",
        )
        Box(
            Modifier
                .size(46.dp)
                .clip(CircleShape)
                .background(fill)
                .border(StrokeWidth, colors.primary, CircleShape)
                .selectable(selected = settingsSelected, role = Role.Tab, onClick = onSettings),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painterResource(R.drawable.ic_nav_settings),
                contentDescription = stringResource(R.string.settings),
                tint = colors.primary,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

@Composable
private fun ShellNavBar(items: List<NavItem>, selectedIndex: Int?, onClick: (NavItem) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val pageColor = colors.surfaceContainerLow
    // Remember the last real tab so the notch fades out in place when settings is open.
    var lastIndex by remember { mutableIntStateOf(selectedIndex ?: 2) }
    if (selectedIndex != null) lastIndex = selectedIndex
    val slot by animateFloatAsState(
        lastIndex.toFloat(),
        animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow),
        label = "notchX",
    )
    val notchAlpha by animateFloatAsState(if (selectedIndex != null) 1f else 0f, tween(220), label = "notchAlpha")
    val lineColor by animateColorAsState(
        if (items[lastIndex].tab == ShellTab.EMERGENCY) VeilaColors.Emergency else colors.primary, label = "lineColor",
    )

    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .background(colors.surface)
            .windowInsetsPadding(WindowInsets.navigationBars),
    ) {
        val slotWidth = maxWidth / items.size
        Canvas(Modifier.matchParentSize()) {
            val stroke = StrokeWidth.toPx()
            val lineY = BarLineY.toPx()
            val r = CircleSize.toPx() / 2
            val f = Fillet.toPx()
            val cy = CircleTop.toPx() + r
            val cx = slotWidth.toPx() * (slot + 0.5f)
            val left = cx - r - f
            val right = cx + r + f

            // Straight line either side of the notch; under the notch while it fades.
            drawLine(lineColor, Offset(0f, lineY), Offset(left, lineY), stroke)
            drawLine(lineColor, Offset(right, lineY), Offset(size.width, lineY), stroke)
            drawLine(lineColor.copy(alpha = 1f - notchAlpha), Offset(left, lineY), Offset(right, lineY), stroke)

            // The U: fillet down from the line, down the left side, round the circle, back up.
            fun Path.notch() {
                arcTo(Rect(left - f, lineY, left + f, lineY + 2 * f), 270f, 90f, false)
                lineTo(cx - r, cy)
                arcTo(Rect(cx - r, cy - r, cx + r, cy + r), 180f, -180f, false)
                lineTo(cx + r, lineY + f)
                arcTo(Rect(right - f, lineY, right + f, lineY + 2 * f), 180f, 90f, false)
            }
            val u = Path().apply { moveTo(left, lineY); notch() }
            val fill = Path().apply {
                moveTo(left, 0f)
                lineTo(left, lineY)
                notch()
                lineTo(right, 0f)
                close()
            }
            drawPath(fill, pageColor.copy(alpha = notchAlpha))
            drawPath(u, lineColor.copy(alpha = notchAlpha), style = Stroke(stroke))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            items.forEachIndexed { i, item ->
                NavButton(item, selected = i == selectedIndex, width = slotWidth, onClick = { onClick(item) })
            }
        }
    }
}

@Composable
private fun NavButton(item: NavItem, selected: Boolean, width: Dp, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val isEmergency = item.tab == ShellTab.EMERGENCY
    val isExit = item.tab == null
    val accent = when {
        isEmergency -> VeilaColors.Emergency
        isExit -> colors.tertiary
        else -> colors.primary
    }
    // The emergency button is solid red so it is always easy to find; it hollows out when open.
    val fill by animateColorAsState(
        when {
            selected -> Color.Transparent
            isEmergency -> VeilaColors.Emergency
            else -> Color.Transparent
        },
        label = "navFill",
    )
    val tint by animateColorAsState(if (isEmergency && !selected) Color.White else accent, label = "navTint")
    val borderAlpha by animateFloatAsState(if (selected) 0f else 1f, label = "navBorder")

    Column(
        Modifier.width(width).padding(top = CircleTop, bottom = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(CircleSize)
                .clip(CircleShape)
                .background(fill)
                .border(StrokeWidth, accent.copy(alpha = borderAlpha), CircleShape)
                .selectable(selected = selected, role = if (isExit) Role.Button else Role.Tab, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painterResource(item.icon),
                contentDescription = item.label,
                tint = tint,
                modifier = Modifier.size(if (selected) 28.dp else 25.dp),
            )
        }
        Text(
            item.label,
            color = if (selected) accent else colors.onSurfaceVariant,
            fontSize = 11.sp,
            lineHeight = 13.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 4.dp, start = 2.dp, end = 2.dp),
        )
    }
}
