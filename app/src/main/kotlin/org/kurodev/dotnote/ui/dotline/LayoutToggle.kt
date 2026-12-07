/**
 * LayoutToggle: the small two-segment pill at the end of the VAULT row on the Files tab that
 * switches between Grid (left, the default) and List (the tree).
 *
 * `navBar` pill (like the bottom nav); the active segment sits on `navSelected` in `ink`, the
 * other is `inkFaint`. Each segment is a radio button for TalkBack ("Grid", "List").
 */
package org.kurodev.dotnote.ui.dotline

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import org.kurodev.dotnote.R
import org.kurodev.dotnote.ui.theme.Dotline
import org.kurodev.dotnote.ui.theme.DotnoteTheme
import kotlin.math.roundToInt

/** Segment size (Doop mockup: 36×24 inside a 3 dp padded pill, a bit larger here for touch). */
private val SegmentWidth = 44.dp
private val SegmentHeight = 32.dp
private val ToggleIconSize = 18.dp

private val TogglePadding = 3.dp
private val SegmentGap = 2.dp

/**
 * Like the bottom nav: one `navSelected` pill slides between the segments with a spring, and
 * you can drag it across (it ticks and settles on the nearest segment).
 *
 * @param listLayout `true` when List is active, `false` for Grid.
 * @param onChange called with the chosen layout (`true` = List).
 * @param slideIn the toggle replaces the one of the other layout (the Files tab swaps its whole
 *   list when the layout changes): the pill starts on the other segment and slides over.
 */
@Composable
fun LayoutToggle(
    listLayout: Boolean,
    onChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    slideIn: Boolean = false,
) {
    val selectedIndex = if (listLayout) 1 else 0
    val step = with(LocalDensity.current) { (SegmentWidth + SegmentGap).toPx() }
    val slide = rememberSlideSelection(selectedIndex, step, initialIndex = if (slideIn) 1 - selectedIndex else selectedIndex)
    val highlighted = slide.highlighted(selectedIndex, step)
    val select = { index: Int -> onChange(index == 1) }
    Box(
        modifier =
            modifier
                .clip(Dotline.radius.pill)
                // The bottom nav's pair: navSelected stands out on navBar in both themes
                // (on `surface` the white segment vanished in light mode).
                .background(Dotline.colors.navBar)
                .slideToSelect(slide, count = 2, stepPx = step, selectedIndex = selectedIndex, onSelect = select)
                .padding(TogglePadding),
    ) {
        Box(
            Modifier
                .offset { IntOffset(slide.offset.value.roundToInt(), 0) }
                .size(SegmentWidth, SegmentHeight)
                .background(Dotline.colors.navSelected, Dotline.radius.pill),
        )
        Row(modifier = Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(SegmentGap)) {
            val gridLabel = stringResource(R.string.dotline_grid_layout)
            val listLabel = stringResource(R.string.dotline_list_layout)
            ToggleSegment(DotlineIcons.Grid, gridLabel, selected = !listLayout, lit = highlighted == 0, onClick = { select(0) })
            ToggleSegment(DotlineIcons.List, listLabel, selected = listLayout, lit = highlighted == 1, onClick = { select(1) })
        }
    }
}

/**
 * One segment: an icon over the sliding pill. [label] is what TalkBack reads ("Grid layout").
 * [lit]: the pill is on it (while dragging, maybe not selected yet).
 */
@Composable
private fun ToggleSegment(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    lit: Boolean,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val tint by animateColorAsState(
        targetValue = if (lit) Dotline.colors.ink else Dotline.colors.inkFaint,
        animationSpec = tween(DOTLINE_MOTION_MILLIS * 2),
        label = "segmentIcon",
    )
    Box(
        modifier =
            Modifier
                .size(SegmentWidth, SegmentHeight)
                .pressScale(interactionSource)
                .selectable(
                    selected = selected,
                    interactionSource = interactionSource,
                    indication = null,
                    role = Role.RadioButton,
                    onClick = onClick,
                ).semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(ToggleIconSize))
    }
}

@Preview(name = "Dark")
@Composable
private fun LayoutToggleDarkPreview() {
    DotnoteTheme(dark = true) {
        Box(Modifier.background(Dotline.colors.bg).padding(16.dp)) { LayoutToggle(listLayout = false, onChange = {}) }
    }
}

@Preview(name = "Light")
@Composable
private fun LayoutToggleLightPreview() {
    DotnoteTheme(dark = false) {
        Box(Modifier.background(Dotline.colors.bg).padding(16.dp)) { LayoutToggle(listLayout = true, onChange = {}) }
    }
}
