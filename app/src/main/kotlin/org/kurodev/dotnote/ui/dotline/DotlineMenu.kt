/**
 * DotlineMenu: the dropdown menu that opens from a ⋮ button (the editor's
 * note menu).
 *
 * Nothing OS 5.0 style: a `surface` panel, radius 16, a soft shadow and a hairline `line` edge,
 * 220 dp wide. Compact rows: 44 dp with a 20 dp icon and `body` text, split by hairline dividers
 * ([DotlineMenuDivider] between every row), and an optional red destructive row.
 * It wraps Material 3 `DropdownMenu`, which handles the popup, positioning and dismissal.
 *
 * Also in this file: [MoreButton], the round 48 dp ⋮ button used by the editor top bar and by
 * [ListRow] / [TreeRow].
 *
 * Usage:
 * ```
 * var open by remember { mutableStateOf(false) }
 * Box { // The menu opens below the Box that holds the anchor.
 *     MoreButton(onClick = { open = true }, contentDescription = "Note actions", open = open)
 *     DotlineMenu(expanded = open, onDismissRequest = { open = false }) {
 *         DotlineMenuItem("Rename", DotlineIcons.Edit, onClick = { open = false; ... })
 *         DotlineMenuDivider() // Between every two rows.
 *         DotlineMenuItem("Move to trash", DotlineIcons.Trash, destructive = true, onClick = { ... })
 *     }
 * }
 * ```
 */
package org.kurodev.dotnote.ui.dotline

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import org.kurodev.dotnote.ui.theme.Dotline
import org.kurodev.dotnote.ui.theme.DotnoteTheme

/** Menu width: compact, just wider than the longest row ("Move to trash", "Close all unpinned"). */
private val MenuWidth = 220.dp

/** Icon size in the ⋮ button. */
private val SmallIconSize = 20.dp

/** Compact row height and icon size (iOS-like 44 dp; the full-width row keeps the tap area wide). */
private val MenuRowHeight = 44.dp
private val MenuIconSize = 20.dp

/** The soft shadow under the panel. */
private val MenuShadow = 3.dp

/**
 * The menu panel. Place it in the same `Box` as its anchor (usually a [MoreButton]).
 *
 * The rows reach the panel's top and bottom edges (Material's own 8 dp padding is cancelled, see
 * [withoutMenuPadding]); a pressed first or last row is clipped to the rounded corners.
 *
 * @param expanded whether the menu is shown.
 * @param onDismissRequest called on a tap outside or Back; set your `expanded` state to `false`.
 * @param offset shift from the anchor's bottom-start (bottom-end in a right-aligned anchor).
 * @param content [DotlineMenuItem]s and [DotlineMenuDivider]s.
 */
@Composable
fun DotlineMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    offset: DpOffset = DpOffset(0.dp, 0.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        modifier = modifier.width(MenuWidth).withoutMenuPadding(),
        offset = offset,
        shape = Dotline.radius.m,
        containerColor = Dotline.colors.surface,
        // A soft shadow lifts it in light mode; the hairline edge keeps it visible on black.
        tonalElevation = 0.dp,
        shadowElevation = MenuShadow,
        border = BorderStroke(1.dp, Dotline.colors.line),
        content = content,
    )
}

/**
 * Cancels the 8 dp that Material's `DropdownMenu` puts above and below its rows. Material applies
 * our modifier outside that padding (modifier → padding → verticalScroll), so reporting the menu
 * 2 × 8 dp shorter and placing it 8 dp up makes the scrolling rows fill the panel edge to edge.
 */
private fun Modifier.withoutMenuPadding(): Modifier =
    layout { measurable, constraints ->
        val inset = DropdownMenuPadding.roundToPx()
        val placeable = measurable.measure(constraints)
        layout(placeable.width, (placeable.height - 2 * inset).coerceAtLeast(0)) {
            placeable.place(0, -inset)
        }
    }

/** The vertical padding Material's `DropdownMenu` puts around its content (not configurable). */
private val DropdownMenuPadding = 8.dp

/**
 * One 44 dp menu row: icon + text.
 *
 * @param destructive draws text and icon in `accentText` ("Move to trash").
 */
@Composable
fun DotlineMenuItem(
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    destructive: Boolean = false,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val contentColor = if (destructive) Dotline.colors.accentText else Dotline.colors.ink
    // The panel is `surface`, so a pressed row steps up to `surfaceRaised`.
    val background = if (pressed) Dotline.colors.surfaceRaised else Color.Transparent

    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = MenuRowHeight)
                .background(background)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null, // No Material ripple.
                    role = Role.Button,
                    onClick = onClick,
                ).insetFocusRing(interactionSource)
                .padding(horizontal = Dotline.space.s4),
        horizontalArrangement = Arrangement.spacedBy(Dotline.space.s3),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(MenuIconSize))
        Text(text = text, style = Dotline.type.body, color = contentColor)
    }
}

/** The 1 dp `line` hairline between two menu rows. */
@Composable
fun DotlineMenuDivider(modifier: Modifier = Modifier) {
    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(Dotline.colors.line),
    )
}

/**
 * The round 48 dp ⋮ button that opens actions.
 *
 * @param contentDescription what TalkBack says, e.g. "Actions for Example".
 * @param open `true` while its menu is open: the button gets a `surfaceRaised` fill (Editor-Menu).
 * @param tint icon colour: `inkMuted` in list rows, pass `Dotline.colors.ink` in top bars.
 * @param filled on a `surface` circle like [ScreenTitleAction], for screen headers.
 */
@Composable
fun MoreButton(
    onClick: () -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
    open: Boolean = false,
    tint: Color = Dotline.colors.inkMuted,
    filled: Boolean = false,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val background =
        when {
            open || pressed -> Dotline.colors.surfaceRaised
            filled -> Dotline.colors.surface
            else -> Color.Transparent
        }
    Box(
        // Order: the focus ring is drawn before clip, so the clip doesn't cut it off.
        modifier =
            modifier
                .size(Dotline.size.touchTarget)
                .focusRing(interactionSource, Dotline.radius.pill)
                .clip(Dotline.radius.pill)
                .background(background)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    role = Role.Button,
                    onClick = onClick,
                ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = DotlineIcons.More,
            contentDescription = contentDescription,
            tint = if (open) Dotline.colors.ink else tint,
            modifier = Modifier.size(SmallIconSize),
        )
    }
}

@Composable
private fun DotlineMenuPreviewContent() {
    var open by remember { mutableStateOf(true) }
    Box(Modifier.width(MenuWidth).height(460.dp), contentAlignment = Alignment.TopEnd) {
        Box {
            MoreButton(onClick = { open = true }, contentDescription = "Note actions", open = open, tint = Dotline.colors.ink)
            DotlineMenu(expanded = open, onDismissRequest = { open = false }) {
                DotlineMenuItem("Rename", DotlineIcons.Edit, onClick = {})
                DotlineMenuDivider()
                DotlineMenuItem("Move to…", DotlineIcons.MoveTo, onClick = {})
                DotlineMenuDivider()
                DotlineMenuItem("Pin note", DotlineIcons.Pin, onClick = {})
                DotlineMenuDivider()
                DotlineMenuItem("Copy path", DotlineIcons.Copy, onClick = {})
                DotlineMenuDivider()
                DotlineMenuItem("Share", DotlineIcons.Share, onClick = {})
                DotlineMenuDivider()
                DotlineMenuItem("Lock note", DotlineIcons.Lock, onClick = {})
                DotlineMenuDivider()
                DotlineMenuItem("Move to trash", DotlineIcons.Trash, destructive = true, onClick = {})
            }
        }
    }
}

@Preview(name = "Dark")
@Composable
private fun DotlineMenuDarkPreview() {
    DotnoteTheme(dark = true) {
        Box(Modifier.background(Dotline.colors.bg).padding(16.dp)) { DotlineMenuPreviewContent() }
    }
}

@Preview(name = "Light")
@Composable
private fun DotlineMenuLightPreview() {
    DotnoteTheme(dark = false) {
        Box(Modifier.background(Dotline.colors.bg).padding(16.dp)) { DotlineMenuPreviewContent() }
    }
}
