package dev.hextane.app.ui.nav

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.FloatingActionButtonMenu
import androidx.compose.material3.FloatingActionButtonMenuScope
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import dev.hextane.app.ui.components.Symbols
import kotlin.math.roundToInt

enum class Tab(val label: String, private val iconOf: () -> Int, private val selectedOf: () -> Int) {
    Apps("Apps", { Symbols.GridView }, { Symbols.GridViewFill }),
    Updates("Updates", { Symbols.Update }, { Symbols.UpdateFill }),
    // Settings is "Hextane itself": an outline of the app mark, filled when selected.
    Settings("Settings", { Symbols.HextaneOutline }, { Symbols.Hextane });

    @get:DrawableRes val icon: Int get() = iconOf()
    @get:DrawableRes val selectedIcon: Int get() = selectedOf()
}

private val BarHeight = 64.dp
private val IndHeight = 40.dp
private val Fab = 64.dp          // matches the bar
private val FabCorner = 20.dp
private val FabBig = 80.dp       // alone while the bar is tucked away (M3 medium FAB)
private val FabBigCorner = 24.dp
private val FabMenu = 56.dp      // round × while the menu is open

/**
 * The floating nav: a pill sized to its tabs and the + beside it, centred together, 8dp
 * apart. Icons only; the selected tab is a solid primary pill (its name is read by TalkBack).
 * Scrolling down tucks the pill away and grows the +; opening the menu turns + into ×.
 */
@Composable
fun FloatingNavBar(
    selected: Tab,
    onSelect: (Tab) -> Unit,
    badges: Map<Tab, Int>,
    menuOpen: Boolean,
    onMenu: (Boolean) -> Unit,
    collapsed: Boolean,
    showFab: Boolean,
    modifier: Modifier = Modifier,
    menu: @Composable FloatingActionButtonMenuScope.() -> Unit,
) {
    val motion = MaterialTheme.motionScheme
    val hide by animateFloatAsState(if ((collapsed && showFab) || menuOpen) 1f else 0f, motion.fastSpatialSpec(), label = "barHide")
    Row(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(bottom = 16.dp)
            .wrapContentWidth(Alignment.CenterHorizontally, unbounded = true),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val barShape = RoundedCornerShape(BarHeight / 2)
        Row(
            Modifier
                .graphicsLayer { translationY = hide * 120.dp.toPx(); alpha = (1f - hide * 1.4f).coerceIn(0f, 1f) }
                .height(BarHeight)
                .floatShadow(barShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest, barShape)
                // 18dp each side: the selected pill keeps clear of the bar's rounded ends.
                .padding(horizontal = 18.dp)
                .selectableGroup(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Tab.entries.forEach { tab -> NavItem(tab, tab == selected, badges[tab] ?: 0, enabled = hide < 0.5f) { onSelect(tab) } }
        }
        if (showFab) CreateButton(open = menuOpen, big = collapsed && !menuOpen, onClick = { onMenu(!menuOpen) }, menu = menu)
    }
}

@Composable
private fun NavItem(tab: Tab, selected: Boolean, badge: Int, enabled: Boolean, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val bg by animateColorAsState(if (selected) c.primary else Color.Transparent, motion.defaultEffectsSpec(), label = "navBg")
    val fg by animateColorAsState(if (selected) c.onPrimary else c.onSurfaceVariant, motion.defaultEffectsSpec(), label = "navFg")
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    // Pressed: 20dp -> 8dp corners, on the fast spatial spring.
    val corner by animateDpAsState(if (pressed) 8.dp else IndHeight / 2, motion.fastSpatialSpec(), label = "navCorner")
    // The icon pops when it becomes selected.
    val pop = remember { Animatable(1f) }
    LaunchedEffect(selected) { if (selected) { pop.snapTo(0.8f); pop.animateTo(1f, motion.fastSpatialSpec()) } }
    Box(
        Modifier
            .height(BarHeight)
            .selectable(
                selected = selected, enabled = enabled, role = Role.Tab, onClick = onClick,
                interactionSource = interaction, indication = null, // no ripple: the pill's color and press squeeze show the tap
            )
            .semantics { contentDescription = if (badge > 0) "${tab.label}, $badge" else tab.label },
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier
                .heightIn(min = IndHeight)
                .widthIn(min = 56.dp)
                .clip(RoundedCornerShape(corner))
                .background(bg)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            val icon = @Composable {
                Icon(
                    painterResource(if (selected) tab.selectedIcon else tab.icon), null, tint = fg,
                    modifier = Modifier.size(24.dp).graphicsLayer { scaleX = pop.value; scaleY = pop.value },
                )
            }
            if (badge > 0) BadgedBox(badge = { Badge { Text("$badge") } }) { icon() } else icon()
        }
    }
}

/**
 * Solid primary, bold plus: the button of the real M3 Expressive FAB menu, so the menu items rise
 * from it. Its size, corners and icon spin on the motion scheme's springs. The menu only reports
 * the button's size to the row, so opening it doesn't shift the centred group.
 */
@Composable
private fun CreateButton(open: Boolean, big: Boolean, onClick: () -> Unit, menu: @Composable FloatingActionButtonMenuScope.() -> Unit) {
    val c = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val side by animateDpAsState(when { open -> FabMenu; big -> FabBig; else -> Fab }, motion.fastSpatialSpec(), label = "fabSide")
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val corner by animateDpAsState(
        when { open -> FabMenu / 2; pressed -> 12.dp; big -> FabBigCorner; else -> FabCorner },
        motion.fastSpatialSpec(), label = "fabCorner",
    )
    val turn by animateFloatAsState(if (open) 90f else 0f, motion.defaultSpatialSpec(), label = "fabTurn")
    // Open, the menu moves out to the screen edge (16dp margin) instead of hanging off the centred group.
    val winW = LocalWindowInfo.current.containerSize.width
    val margin = with(LocalDensity.current) { 12.dp.roundToPx() }
    var toEdge by remember { mutableIntStateOf(0) }
    val shift by animateFloatAsState(if (open) toEdge.toFloat() else 0f, motion.defaultSpatialSpec(), label = "fabEdge")
    Box(
        Modifier
            .onGloballyPositioned { toEdge = (winW - it.boundsInRoot().right.roundToInt() - margin).coerceAtLeast(0) }
            .layout { m, _ ->
                val p = m.measure(Constraints())
                val s = Fab.roundToPx()
                // FloatingActionButtonMenu pads its button by 16dp at the end and bottom; cancel that.
                val extra = (side.roundToPx() - s) / 2 + 16.dp.roundToPx()
                layout(s, s) { p.place(s - p.width + extra + shift.roundToInt(), s - p.height + extra) }
            },
    ) {
        FloatingActionButtonMenu(
            expanded = open,
            button = {
                val shape = RoundedCornerShape(corner)
                FloatingActionButton(
                    onClick = onClick,
                    shape = shape,
                    containerColor = c.primary,
                    contentColor = c.onPrimary,
                    elevation = FloatingActionButtonDefaults.elevation(0.dp, 0.dp, 0.dp, 0.dp),
                    interactionSource = interaction,
                    modifier = Modifier.size(side).floatShadow(shape),
                ) {
                    Icon(
                        painterResource(if (open) Symbols.Close else Symbols.Add),
                        contentDescription = if (open) "Close add menu" else "Add app",
                        modifier = Modifier
                            .size(if (open) 22.dp else if (big) 32.dp else 28.dp)
                            .graphicsLayer { rotationZ = if (open) turn - 90f else turn },
                    )
                }
            },
            content = menu,
        )
    }
}

/** Soft shadow under floating things. */
internal fun Modifier.floatShadow(shape: Shape): Modifier =
    dropShadow(shape, Shadow(radius = 8.dp, color = Color.Black.copy(alpha = 0.22f), offset = DpOffset(0.dp, 3.dp)))
