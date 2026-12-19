package dev.hextane.app.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.DropdownMenuGroup
import androidx.compose.material3.SelectableDropdownMenuItem
import androidx.compose.material3.DropdownMenuPopup
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonShapes
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialShapes
import dev.hextane.app.ui.theme.SketchShape
import dev.hextane.app.ui.theme.sketchBorder
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.util.Locale

/**
 * The switch used everywhere: a check in the thumb when on, drawn in the theme's accent colour
 * (rather than the default near-black), so it reads light and matches the palette.
 */
@Composable
fun HexSwitch(checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    val c = MaterialTheme.colorScheme
    androidx.compose.material3.Switch(
        checked = checked,
        onCheckedChange = onChange,
        enabled = enabled,
        colors = androidx.compose.material3.SwitchDefaults.colors(
            checkedIconColor = c.primary,
            disabledCheckedIconColor = c.primary.copy(alpha = 0.38f),
        ),
        thumbContent = if (checked) {
            { Icon(painterResource(Symbols.Check), null, Modifier.size(androidx.compose.material3.SwitchDefaults.IconSize)) }
        } else null,
    )
}

/** Section title above a group of rows. */
@Composable
fun Header(text: String, modifier: Modifier = Modifier) = Text(
    text,
    style = MaterialTheme.typography.titleSmallEmphasized,
    color = MaterialTheme.colorScheme.primary,
    modifier = modifier.padding(start = 4.dp, top = 24.dp, bottom = 8.dp),
)

@Composable
fun Gap() = Spacer(Modifier.height(ListItemDefaults.SegmentedGap))

/** Icons in colored circles (Android 16 settings style). */
@Composable
fun RoundIcon(@DrawableRes icon: Int, tertiary: Boolean = false) {
    val c = MaterialTheme.colorScheme
    Box(
        Modifier.size(40.dp).background(if (tertiary) c.tertiaryContainer else c.secondaryContainer, MaterialShapes.Cookie9Sided.toShape()),
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(icon), null, tint = if (tertiary) c.onTertiaryContainer else c.onSecondaryContainer, modifier = Modifier.size(20.dp))
    }
}

/**
 * The connected M3 Expressive button group (from Kairo): pressing a button springs it wider and
 * squeezes its neighbours; corners morph on the motion scheme.
 */
@Composable
fun <T> ConnectedGroup(
    options: List<T>,
    selected: T,
    label: (T) -> String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    height: Dp = 48.dp,
    onPick: (T) -> Unit,
) {
    val many = options.size >= 4
    ButtonGroup(
        overflowIndicator = {},
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
    ) {
        options.forEachIndexed { i, o ->
            customItem(
                buttonGroupContent = {
                    val interaction = remember { MutableInteractionSource() }
                    ToggleButton(
                        checked = o == selected,
                        onCheckedChange = { onPick(o) },
                        enabled = enabled,
                        interactionSource = interaction,
                        shapes = when {
                            options.size == 1 -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                            i == 0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                            i == options.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                            else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                        },
                        colors = ToggleButtonDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest),
                        contentPadding = PaddingValues(horizontal = if (many) 6.dp else 12.dp),
                        modifier = Modifier
                            .weight(if (many) label(o).length + 4f else 1f)
                            .animateWidth(interaction)
                            .height(height)
                            .semantics { role = Role.RadioButton },
                    ) { Text(label(o), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                },
                menuContent = {},
            )
        }
    }
}

/** One choice in a [DropdownChip]. */
data class ChipOption<T>(val value: T, val label: String, @DrawableRes val icon: Int? = null)

/**
 * A filter chip that opens an M3 Expressive menu (grouped, selectable items with a check that
 * morphs in). The chip shows the current choice; it is "selected" when that isn't the default.
 */
@Composable
fun <T> DropdownChip(
    @DrawableRes icon: Int,
    options: List<ChipOption<T>>,
    selected: T,
    default: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
) {
    var open by remember { mutableStateOf(false) }
    val current = options.firstOrNull { it.value == selected } ?: options.first()
    Box(modifier) {
        FilterChip(
            selected = selected != default,
            onClick = { open = true },
            label = { Text(current.label, maxLines = 1) },
            leadingIcon = { Icon(painterResource(icon), null, Modifier.size(FilterChipDefaults.IconSize)) },
            trailingIcon = { Icon(painterResource(Symbols.KeyboardArrowDown), null, Modifier.size(FilterChipDefaults.IconSize)) },
            shape = MaterialTheme.shapes.large,
        )
        DropdownMenuPopup(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuGroup(shapes = MenuDefaults.groupShape(0, 1)) {
                if (title != null) Text(
                    title,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
                options.forEachIndexed { i, o ->
                    SelectableDropdownMenuItem(
                        selected = o.value == selected,
                        onClick = { onSelect(o.value); open = false },
                        text = { Text(o.label) },
                        shapes = MenuDefaults.itemShape(i, options.size),
                        leadingIcon = o.icon?.let { res -> { Icon(painterResource(res), null) } },
                        selectedLeadingIcon = { Icon(painterResource(Symbols.Check), null) },
                    )
                }
            }
        }
    }
}

/** Slow constant turn for decorative shapes. */
@Composable
fun slowSpin(periodMs: Int): androidx.compose.runtime.State<Float> =
    rememberInfiniteTransition(label = "spin").animateFloat(
        0f, 360f, infiniteRepeatable(tween(periodMs, easing = LinearEasing), RepeatMode.Restart), label = "spin",
    )

/**
 * Empty screens (from Kairo): a large turning library shape with an icon on it that pops in on
 * the slow spatial spring, a title, a line of text, and optional extras below.
 */
@Composable
fun EmptyState(
    @DrawableRes icon: Int,
    title: String,
    body: String?,
    modifier: Modifier = Modifier,
    size: Dp = 180.dp,
    color: Color = MaterialTheme.colorScheme.secondaryContainer,
    extra: (@Composable () -> Unit)? = null,
) {
    val spin by slowSpin(48_000)
    val pop = remember { Animatable(0.6f) }
    val spec = MaterialTheme.motionScheme.slowSpatialSpec<Float>()
    LaunchedEffect(Unit) { pop.animateTo(1f, spec) }
    Column(
        modifier.fillMaxWidth().padding(vertical = 24.dp, horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.size(size).graphicsLayer { scaleX = pop.value; scaleY = pop.value }, contentAlignment = Alignment.Center) {
            Backdrop(color, Modifier.matchParentSize().graphicsLayer { rotationZ = spin })
            Icon(painterResource(icon), null, Modifier.size(size * 0.38f), tint = MaterialTheme.colorScheme.onSecondaryContainer)
        }
        Text(
            title, style = MaterialTheme.typography.headlineSmallEmphasized, color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp),
        )
        if (body != null) Text(body, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        if (extra != null) Box(Modifier.padding(top = 8.dp)) { extra() }
    }
}

/**
 * The big shape behind an illustration (empty states, onboarding). Classic: Material's
 * Cookie12 shape. Sketch: a hand-drawn blob traced twice in ink, like a pen doodle.
 */
@Composable
fun Backdrop(color: Color, modifier: Modifier = Modifier) {
    if (Symbols.sketch) {
        val ink = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
        Box(
            modifier
                .background(color, remember { SketchShape(radius = 400.dp, wobble = 4.dp, seed = 11) })
                .sketchBorder(ink, radius = 400.dp, width = 1.6.dp, wobble = 4.dp, seed = 11),
        )
    } else {
        Box(modifier.background(color, MaterialShapes.Cookie12Sided.toShape()))
    }
}

/** A small rounded tag ("Pre-release", "GitHub"). */
@Composable
fun Tag(text: String, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.tertiaryContainer, content: Color = MaterialTheme.colorScheme.onTertiaryContainer) {
    Text(
        text,
        style = MaterialTheme.typography.labelSmall,
        color = content,
        modifier = modifier.background(color, MaterialTheme.shapes.small).padding(horizontal = 6.dp, vertical = 2.dp),
        maxLines = 1,
    )
}

/** A fully rounded pill (a version number, a count). Reads well on any container. */
@Composable
fun Pill(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.secondaryContainer,
    content: Color = MaterialTheme.colorScheme.onSecondaryContainer,
) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = content,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
            .background(color, androidx.compose.foundation.shape.CircleShape)
            .padding(horizontal = 8.dp, vertical = 2.dp),
    )
}

/** Section title with a small count badge beside it ("Updates  3"). */
@Composable
fun Header(text: String, count: Int, modifier: Modifier = Modifier) {
    androidx.compose.foundation.layout.Row(
        modifier.padding(start = 4.dp, top = 24.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(text, style = MaterialTheme.typography.titleSmallEmphasized, color = MaterialTheme.colorScheme.primary)
        Pill(
            count.toString(),
            color = MaterialTheme.colorScheme.surfaceContainerHighest,
            content = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

fun mb(bytes: Long): String = String.format(Locale.US, "%.1f MB", bytes / 1_048_576.0)

/** "just now", "5 min ago", "3 h ago", "2 days ago". */
fun ago(millis: Long, now: Long = System.currentTimeMillis()): String {
    if (millis <= 0) return "never"
    val s = (now - millis) / 1000
    return when {
        s < 60 -> "just now"
        s < 3600 -> "${s / 60} min ago"
        s < 86_400 -> "${s / 3600} h ago"
        s < 86_400 * 30 -> "${s / 86_400} day${if (s / 86_400 == 1L) "" else "s"} ago"
        else -> java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM).format(java.util.Date(millis))
    }
}

/** Row content helper so callers can drop a trailing slot in. */
typealias RowSlot = @Composable RowScope.() -> Unit

/**
 * The app's mark. Classic: the filled silhouette in the primary color. Sketch: the colour mark,
 * a terracotta fill with a darker clay rim, which reads the same on paper and on charcoal.
 */
@Composable
fun HextaneMark(modifier: Modifier = Modifier, tint: Color = MaterialTheme.colorScheme.primary) {
    if (Symbols.sketch) {
        androidx.compose.foundation.Image(painterResource(dev.hextane.app.R.drawable.sk_hextane_color), null, modifier)
    } else {
        Icon(painterResource(Symbols.Hextane), null, modifier, tint = tint)
    }
}

/**
 * The button that starts an update, wherever one can start (list row, updates card, Updates tab,
 * app detail). Shaped like the + button: a rounded square that eases into a pill while pressed,
 * with the update disc (down arrow cut out of a filled circle) leading.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun UpdateButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    height: androidx.compose.ui.unit.Dp = 40.dp,
    enabled: Boolean = true,
) {
    val corner = height * 0.32f
    Button(
        onClick = onClick,
        enabled = enabled,
        shapes = ButtonShapes(
            shape = androidx.compose.foundation.shape.RoundedCornerShape(corner),
            pressedShape = androidx.compose.foundation.shape.RoundedCornerShape(height / 2),
        ),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 1.dp, pressedElevation = 0.dp),
        contentPadding = ButtonDefaults.contentPaddingFor(height, hasStartIcon = true),
        modifier = modifier.heightIn(min = height),
    ) {
        Icon(painterResource(Symbols.UpdateFill), null, Modifier.size(ButtonDefaults.iconSizeFor(height) + 2.dp))
        Spacer(Modifier.width(ButtonDefaults.iconSpacingFor(height)))
        Text(text, style = ButtonDefaults.textStyleFor(height), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/**
 * Compact form of [UpdateButton] for list rows: a small rounded square with the update disc, the
 * same shape language as the + button, so the version line beside it keeps its room.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun UpdateIconButton(onClick: () -> Unit, modifier: Modifier = Modifier, size: androidx.compose.ui.unit.Dp = 44.dp) {
    androidx.compose.material3.FilledIconButton(
        onClick = onClick,
        shapes = androidx.compose.material3.IconButtonShapes(
            shape = androidx.compose.foundation.shape.RoundedCornerShape(size * 0.32f),
            pressedShape = androidx.compose.foundation.shape.RoundedCornerShape(size / 2),
        ),
        modifier = modifier.size(size),
    ) {
        Icon(painterResource(Symbols.UpdateFill), "Update", Modifier.size(22.dp))
    }
}

/**
 * Reports one baseline (the first) as both first and last. Expressive list items size themselves
 * from the supporting slot's line count, read from those baselines; a Row of a text and a pill
 * reports two different ones and gets the tall three-line height. This keeps it one line.
 */
fun Modifier.singleLineBaseline(): Modifier = layout { measurable, constraints ->
    val p = measurable.measure(constraints)
    val first = p[androidx.compose.ui.layout.FirstBaseline]
    val lines: Map<androidx.compose.ui.layout.AlignmentLine, Int> = if (first == androidx.compose.ui.layout.AlignmentLine.Unspecified) emptyMap()
        else mapOf(androidx.compose.ui.layout.FirstBaseline to first, androidx.compose.ui.layout.LastBaseline to first)
    layout(p.width, p.height, lines) { p.place(0, 0) }
}
