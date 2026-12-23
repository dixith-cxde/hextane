package dev.hextane.app.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.getValue
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/*
 * Page chrome in one place: round tonal icon buttons, a pill that groups a few of them, and the
 * centred page bar (round back button, title in the middle). All stock M3 Expressive buttons, so
 * their shapes still morph when pressed.
 */

/** A round tonal icon button on a soft neutral fill, with an optional count badge. */
@Composable
fun CircleButton(
    @DrawableRes icon: Int,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    badge: Int = 0,
    enabled: Boolean = true,
) {
    FilledTonalIconButton(
        onClick = onClick,
        enabled = enabled,
        shapes = IconButtonDefaults.shapes(),
        colors = IconButtonDefaults.filledTonalIconButtonColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
        modifier = modifier.size(size),
    ) { BadgedIcon(icon, description, badge) }
}

@Composable
private fun BadgedIcon(@DrawableRes icon: Int, description: String, badge: Int) {
    val i = @Composable { Icon(painterResource(icon), description, Modifier.size(20.dp)) }
    if (badge > 0) BadgedBox(badge = { Badge { Text("$badge") } }) { i() } else i()
}

/** A few icon buttons sharing one soft pill (the group at the top right of a page). */
@Composable
fun ButtonPill(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Row(
        modifier
            .height(40.dp)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh, CircleShape)
            .padding(horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

/** One button inside a [ButtonPill]. */
@Composable
fun PillIconButton(@DrawableRes icon: Int, description: String, onClick: () -> Unit, badge: Int = 0) {
    IconButton(
        onClick = onClick,
        shapes = IconButtonDefaults.shapes(),
        colors = IconButtonDefaults.iconButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
        modifier = Modifier.size(36.dp),
    ) { BadgedIcon(icon, description, badge) }
}

/**
 * The bar on top of every page but home: a round back (or close) button, the title centred,
 * optional actions on the right.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PageBar(
    title: String,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    close: Boolean = false,
    scrollBehavior: TopAppBarScrollBehavior? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    CenterAlignedTopAppBar(
        title = { Text(title, style = MaterialTheme.typography.titleMediumEmphasized, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        navigationIcon = {
            // A tab page (Updates, Settings) has no back button: the floating nav takes you away.
            if (onBack != null) Box(Modifier.padding(start = 12.dp)) {
                CircleButton(if (close) Symbols.Close else Symbols.ArrowBack, if (close) "Close" else "Back", onBack, size = 36.dp)
            }
        },
        actions = { Row(Modifier.padding(end = 12.dp), verticalAlignment = Alignment.CenterVertically, content = actions) },
        scrollBehavior = scrollBehavior,
        colors = TopAppBarDefaults.topAppBarColors(containerColor = pageColor(), scrolledContainerColor = pageColor()),
        modifier = modifier,
    )
}

/** A sheet's title row: the title centred, a round close button on the right. */
@Composable
fun SheetTitle(title: String, onClose: () -> Unit, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().padding(bottom = 4.dp), contentAlignment = Alignment.Center) {
        Text(title, style = MaterialTheme.typography.titleMediumEmphasized)
        CircleButton(Symbols.Close, "Close", onClose, Modifier.align(Alignment.CenterEnd), size = 32.dp)
    }
}

/**
 * The app's text field: a tall, fully rounded pill with a border all round, its label sitting
 * above it (never floating inside), and an optional error line below. Built on BasicTextField so
 * nothing is clipped by the pill: the icons sit in 40dp slots inside a 60dp-tall row.
 */
@Composable
fun RoundField(
    state: androidx.compose.foundation.text.input.TextFieldState,
    placeholder: String,
    modifier: Modifier = Modifier,
    label: String? = null,
    @DrawableRes leadingIcon: Int? = null,
    error: String? = null,
    keyboardOptions: androidx.compose.foundation.text.KeyboardOptions = androidx.compose.foundation.text.KeyboardOptions.Default,
    fieldModifier: Modifier = Modifier,
    onKeyboardAction: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val c = MaterialTheme.colorScheme
    val interaction = androidx.compose.runtime.remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val motion = MaterialTheme.motionScheme
    val borderColor by androidx.compose.animation.animateColorAsState(
        when { error != null -> c.error; focused -> c.primary; else -> c.outline.copy(alpha = 0.45f) },
        motion.defaultEffectsSpec(), label = "fieldBorder",
    )
    val borderWidth by androidx.compose.animation.core.animateDpAsState(if (focused || error != null) 2.dp else 1.dp, motion.fastSpatialSpec(), label = "fieldBorderW")
    androidx.compose.foundation.layout.Column(modifier) {
        if (label != null) Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            color = if (error != null) c.error else c.onSurfaceVariant,
            modifier = Modifier.padding(start = 20.dp, bottom = 8.dp),
        )
        androidx.compose.foundation.text.BasicTextField(
            state = state,
            modifier = fieldModifier.fillMaxWidth(),
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = c.onSurface),
            cursorBrush = androidx.compose.ui.graphics.SolidColor(if (error != null) c.error else c.primary),
            lineLimits = androidx.compose.foundation.text.input.TextFieldLineLimits.SingleLine,
            keyboardOptions = keyboardOptions,
            onKeyboardAction = onKeyboardAction?.let { f -> androidx.compose.foundation.text.input.KeyboardActionHandler { f() } },
            interactionSource = interaction,
            decorator = { inner ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 60.dp)
                        .background(dev.hextane.app.ui.theme.cardColor(), CircleShape)
                        .border(borderWidth, borderColor, CircleShape)
                        .padding(start = if (leadingIcon != null) 10.dp else 22.dp, end = if (trailing != null) 8.dp else 22.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (leadingIcon != null) Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                        Icon(painterResource(leadingIcon), null, Modifier.size(22.dp), tint = if (focused) c.primary else c.onSurfaceVariant)
                    }
                    Box(Modifier.weight(1f).padding(horizontal = if (leadingIcon != null) 6.dp else 0.dp, vertical = 16.dp)) {
                        if (state.text.isEmpty()) Text(placeholder, style = MaterialTheme.typography.bodyLarge, color = c.onSurfaceVariant.copy(alpha = 0.8f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        inner()
                    }
                    if (trailing != null) Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) { trailing() }
                }
            },
        )
        if (error != null) Text(
            error,
            style = MaterialTheme.typography.bodySmall,
            color = c.error,
            modifier = Modifier.padding(start = 20.dp, top = 6.dp),
        )
    }
}
