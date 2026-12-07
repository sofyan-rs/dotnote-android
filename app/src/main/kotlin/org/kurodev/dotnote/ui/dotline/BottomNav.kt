/**
 * BottomNav: the tab bar at the bottom of the main screens.
 *
 * 4 tabs: FILES, SEARCH, SYNC, MORE ([MainTab]). Styled after Nothing OS 5.0: a floating
 * pill (`navBar`) with icons only, floating over the screen. The active tab sits in a circle
 * (`navSelected`) that slides between tabs (tap one, or drag along the pill), and is `ink`;
 * inactive tabs are `inkFaint`. The
 * tab names are read out by TalkBack, not shown.
 *
 * Seen in: Main (2.1), Empty-Vault (1.3), Vaults (6.2), Git-Sync (7.1).
 *
 * The bar works with any tab type that implements [BottomNavTab], so tests or other screens can
 * use their own tabs.
 */
package org.kurodev.dotnote.ui.dotline

import androidx.annotation.StringRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import org.kurodev.dotnote.R
import org.kurodev.dotnote.ui.theme.Dotline
import org.kurodev.dotnote.ui.theme.DotnoteTheme
import kotlin.math.roundToInt

/** Anything that can be a tab in [BottomNav]: a label (shown in caps) and an icon. */
interface BottomNavTab {
    val label: String
    val icon: ImageVector

    /** Localized name read by TalkBack; when `null`, [label] is read instead. */
    @get:StringRes
    val labelRes: Int?
        get() = null
}

/** The main tabs of the app, in bar order (the "+" sits between them; Sync is a button on Files). */
enum class MainTab(
    override val label: String,
    override val icon: ImageVector,
    @StringRes override val labelRes: Int,
) : BottomNavTab {
    Files("FILES", DotlineIcons.Folder, R.string.dotline_tab_files),
    Vaults("MORE", DotlineIcons.Sliders, R.string.dotline_tab_more),
}

/**
 * The bottom tab bar. It floats over the screen: there is no band behind it, only a soft fade
 * to `bg` so the pill stays readable over the content scrolling under it.
 *
 * @param tabs the tabs in order, e.g. `MainTab.entries`.
 * @param selectedTab the active tab.
 * @param onTabClick called with the tapped tab; navigate there.
 * @param backdropModifier applied to the fading backdrop only, under the pill (e.g. a dim that fades like it).
 * @param pillModifier applied to the pill itself (e.g. a uniform dim); the "+" is not part of it.
 * @param onCreate when set, a round "+" (`ink`) sits first in the pill; null for no button.
 * @param createExpanded the create menu is open: the "+" shows as "×".
 */
@Composable
fun <T : BottomNavTab> BottomNav(
    tabs: List<T>,
    selectedTab: T,
    onTabClick: (T) -> Unit,
    modifier: Modifier = Modifier,
    backdropModifier: Modifier = Modifier,
    pillModifier: Modifier = Modifier,
    onCreate: (() -> Unit)? = null,
    createExpanded: Boolean = false,
) {
    val bg = Dotline.colors.bg
    Box(
        modifier =
            modifier
                .fillMaxWidth()
                // Transparent at the top, fading to `bg` around the pill and solid behind the
                // system navigation bar, so content never shows under the system buttons.
                .background(Brush.verticalGradient(0f to bg.copy(alpha = 0f), 0.55f to bg.copy(alpha = 0.9f), 0.62f to bg))
                .then(backdropModifier)
                // Adds space for the system navigation bar (gesture pill or buttons) below the tabs.
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(vertical = Dotline.space.s3),
        contentAlignment = Alignment.Center,
    ) {
        // The active circle slides to the tapped tab (a spring, so it settles softly), or follows
        // a finger dragged along the pill and settles on the nearest tab. The "+" takes a slot
        // of its own in the middle, which the circle never rests on.
        val slots = NavSlots(tabs.size, withCreate = onCreate != null)
        val selectedSlot = slots.slotOf(tabs.indexOf(selectedTab).coerceAtLeast(0))
        val step = with(LocalDensity.current) { (ItemSize + ItemGap).toPx() }
        val slide = rememberSlideSelection(selectedSlot, step)
        val highlighted = slide.highlighted(selectedSlot, step)
        // The "+" is drawn over the pill, outside [pillModifier], so a dimmed screen leaves it bright.
        Box(contentAlignment = Alignment.CenterStart) {
            Box(
                Modifier
                    .height(Dotline.size.tabBarHeight)
                    .background(Dotline.colors.navBar, Dotline.radius.pill)
                    .then(pillModifier),
            ) {
                Box(
                    Modifier
                        .slideToSelect(
                            slide,
                            slots.count,
                            step,
                            selectedSlot,
                            onSelect = { slot -> slots.tabOf(slot)?.let { onTabClick(tabs[it]) } },
                            blockedIndex = slots.createSlot,
                        ).padding(PillPadding),
                ) {
                    Box(
                        Modifier
                            .offset { IntOffset(slide.offset.value.roundToInt(), 0) }
                            .size(ItemSize)
                            .background(Dotline.colors.navSelected, CircleShape),
                    )
                    Row(
                        // selectableGroup tells TalkBack these tabs belong together ("tab 1 of 2").
                        modifier = Modifier.selectableGroup(),
                        horizontalArrangement = Arrangement.spacedBy(ItemGap),
                    ) {
                        slots.forEach { slot, tabIndex ->
                            if (tabIndex == null) {
                                Spacer(Modifier.size(ItemSize))
                            } else {
                                BottomNavItem(
                                    tab = tabs[tabIndex],
                                    selected = tabs[tabIndex] == selectedTab,
                                    lit = slot == highlighted,
                                    onClick = { onTabClick(tabs[tabIndex]) },
                                )
                            }
                        }
                    }
                }
            }
            if (onCreate != null) {
                NavCreateButton(createExpanded, onCreate, Modifier.padding(start = PillPadding + (ItemSize + ItemGap) * slots.createSlot))
            }
        }
    }
}

/**
 * The places along the nav's pill: one per tab, plus one for the "+" in the middle when there
 * is one. The sliding circle moves over places, so it skips the "+".
 */
private class NavSlots(
    private val tabCount: Int,
    withCreate: Boolean,
) {
    /** The place of the "+", or -1 for none. */
    val createSlot: Int = if (withCreate) tabCount / 2 else -1
    val count: Int = tabCount + if (withCreate) 1 else 0

    fun slotOf(tabIndex: Int): Int = if (createSlot in 0..tabIndex) tabIndex + 1 else tabIndex

    /** The tab at [slot], or `null` for the "+". */
    fun tabOf(slot: Int): Int? =
        when {
            slot == createSlot -> null
            createSlot in 0 until slot -> slot - 1
            else -> slot
        }

    /** Calls [block] for each place with its tab index (`null` for the "+"). */
    inline fun forEach(block: (slot: Int, tabIndex: Int?) -> Unit) {
        for (slot in 0 until count) block(slot, tabOf(slot))
    }
}

/** The round "+" at the start of the nav: `ink` on the pill, turning into "×" while the menu is open. */
@Composable
private fun NavCreateButton(
    expanded: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val rotation by animateFloatAsState(if (expanded) 45f else 0f, tween(DOTLINE_MOTION_MILLIS * 2), label = "plusRotation")
    val description = stringResource(R.string.dotline_create_new)
    val state = stringResource(if (expanded) R.string.dotline_expanded else R.string.dotline_collapsed)
    Box(
        modifier =
            modifier
                .size(ItemSize)
                .pressScale(interactionSource)
                .focusRing(interactionSource, CircleShape)
                .background(Dotline.colors.ink, CircleShape)
                .clickable(interactionSource = interactionSource, indication = null, role = Role.Button, onClick = onClick)
                .semantics {
                    contentDescription = description
                    stateDescription = state
                },
        contentAlignment = Alignment.Center,
    ) {
        Icon(DotlineIcons.Plus, contentDescription = null, tint = Dotline.colors.onInk, modifier = Modifier.size(24.dp).rotate(rotation))
    }
}

/**
 * The tabs are a [NavRail] on the left rather than a [BottomNav]: set by the nav host in
 * landscape and on wide screens (tablets, unfolded foldables), where a bottom bar would take
 * height that's short, or sit far from the hand.
 */
val LocalNavRail = staticCompositionLocalOf { false }

/** Landscape, or at least this wide: the tabs go to a rail on the left. */
val NavRailMinWidth = 600.dp

/**
 * How tall the bottom nav is from the screen's bottom edge: the pill, its margins and the
 * system navigation bar. Tab screens keep this much space free at the end of their lists.
 * With a [NavRail] there is no bar at the bottom; only the system navigation bar's space.
 */
@Composable
fun bottomNavHeight(): Dp {
    val system = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    return if (LocalNavRail.current) system else Dotline.size.tabBarHeight + Dotline.space.s3 * 2 + system
}

/**
 * The tabs as a vertical pill, centred on the left edge: the same pill, circle and items as
 * [BottomNav], turned upright. Content sits to its right, so it needs no fade behind it. On a
 * screen too short for every tab (a small phone in landscape) the pill scrolls.
 */
@Composable
fun <T : BottomNavTab> NavRail(
    tabs: List<T>,
    selectedTab: T,
    onTabClick: (T) -> Unit,
    modifier: Modifier = Modifier,
    backdropModifier: Modifier = Modifier,
    pillModifier: Modifier = Modifier,
    onCreate: (() -> Unit)? = null,
    createExpanded: Boolean = false,
) {
    BoxWithConstraints(
        modifier =
            modifier
                .fillMaxHeight()
                .background(Dotline.colors.bg)
                .then(backdropModifier)
                // Clear of the status bar, a cutout on the left, and the system buttons when
                // they sit on this side in landscape.
                .windowInsetsPadding(
                    WindowInsets.statusBars
                        .union(WindowInsets.navigationBars)
                        .union(WindowInsets.displayCutout)
                        .only(WindowInsetsSides.Start + WindowInsetsSides.Vertical),
                ).padding(horizontal = Dotline.space.s3),
    ) {
        // At least the rail's height, so the pill stays centred while it fits; taller, it scrolls.
        Box(
            modifier =
                Modifier
                    .verticalScroll(rememberScrollState())
                    .heightIn(min = maxHeight)
                    .padding(vertical = Dotline.space.s3),
            contentAlignment = Alignment.Center,
        ) {
            RailPill(tabs, selectedTab, onTabClick, pillModifier, onCreate, createExpanded)
        }
    }
}

@Composable
private fun <T : BottomNavTab> RailPill(
    tabs: List<T>,
    selectedTab: T,
    onTabClick: (T) -> Unit,
    pillModifier: Modifier,
    onCreate: (() -> Unit)?,
    createExpanded: Boolean,
) {
    val slots = NavSlots(tabs.size, withCreate = onCreate != null)
    val selectedSlot = slots.slotOf(tabs.indexOf(selectedTab).coerceAtLeast(0))
    val step = with(LocalDensity.current) { (ItemSize + ItemGap).toPx() }
    val slide = rememberSlideSelection(selectedSlot, step)
    val highlighted = slide.highlighted(selectedSlot, step)
    Box(contentAlignment = Alignment.TopCenter) {
        Box(
            Modifier
                .width(Dotline.size.tabBarHeight)
                .background(Dotline.colors.navBar, Dotline.radius.pill)
                .then(pillModifier),
        ) {
            Box(
                Modifier
                    .slideToSelect(
                        slide,
                        slots.count,
                        step,
                        selectedSlot,
                        onSelect = { slot -> slots.tabOf(slot)?.let { onTabClick(tabs[it]) } },
                        vertical = true,
                        blockedIndex = slots.createSlot,
                    ).padding(PillPadding),
            ) {
                Box(
                    Modifier
                        .offset { IntOffset(0, slide.offset.value.roundToInt()) }
                        .size(ItemSize)
                        .background(Dotline.colors.navSelected, CircleShape),
                )
                Column(
                    modifier = Modifier.selectableGroup(),
                    verticalArrangement = Arrangement.spacedBy(ItemGap),
                ) {
                    slots.forEach { slot, tabIndex ->
                        if (tabIndex == null) {
                            Spacer(Modifier.size(ItemSize))
                        } else {
                            BottomNavItem(
                                tab = tabs[tabIndex],
                                selected = tabs[tabIndex] == selectedTab,
                                lit = slot == highlighted,
                                onClick = { onTabClick(tabs[tabIndex]) },
                            )
                        }
                    }
                }
            }
        }
        if (onCreate != null) {
            NavCreateButton(createExpanded, onCreate, Modifier.padding(top = PillPadding + (ItemSize + ItemGap) * slots.createSlot))
        }
    }
}

/** Space between the pill's edge and the circle of the active tab. */
private val PillPadding = 6.dp

/** Each tab is a circle as tall as the pill's inside (64 − 2 × 6 = 52 dp, above the 48 dp touch minimum). */
private val ItemSize = Dotline.size.tabBarHeight - PillPadding * 2

/** Space between two tabs. */
private val ItemGap = Dotline.space.s3

/** One tab: an icon over the sliding circle. */
@Composable
private fun BottomNavItem(
    tab: BottomNavTab,
    selected: Boolean,
    lit: Boolean,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    // The icon colour fades while the circle slides under it (lit: the circle is on it, which
    // while dragging may not be the selected tab yet).
    val iconColor by animateColorAsState(
        targetValue = if (lit) Dotline.colors.ink else Dotline.colors.inkFaint,
        animationSpec = tween(DOTLINE_MOTION_MILLIS * 2),
        label = "tabIcon",
    )
    val name = tab.labelRes?.let { stringResource(it) } ?: tab.label
    Box(
        modifier =
            Modifier
                .size(ItemSize)
                .pressScale(interactionSource)
                .focusRing(interactionSource, CircleShape)
                .selectable(
                    selected = selected,
                    interactionSource = interactionSource,
                    indication = null, // No Material ripple.
                    role = Role.Tab,
                    onClick = onClick,
                ).semantics { contentDescription = name },
        contentAlignment = Alignment.Center,
    ) {
        Icon(tab.icon, contentDescription = null, tint = iconColor)
    }
}

@Composable
private fun BottomNavPreviewContent() {
    var selected by remember { mutableStateOf(MainTab.Files) }
    BottomNav(tabs = MainTab.entries, selectedTab = selected, onTabClick = { selected = it })
}

@Preview(name = "Dark", widthDp = 390)
@Composable
private fun BottomNavDarkPreview() {
    DotnoteTheme(dark = true) {
        Box(Modifier.background(Dotline.colors.bg).padding(16.dp)) { BottomNavPreviewContent() }
    }
}

@Preview(name = "Light", widthDp = 390)
@Composable
private fun BottomNavLightPreview() {
    DotnoteTheme(dark = false) {
        Box(Modifier.background(Dotline.colors.bg).padding(16.dp)) { BottomNavPreviewContent() }
    }
}
