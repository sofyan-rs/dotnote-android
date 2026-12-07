/**
 * The Files tab's floating "+" button: a 56 dp `ink` circle bottom-right, 12 dp above the bottom
 * navigation. Tapping it dims the screen ([CreateFabScrim]) and opens its choices above it
 * ("New note", "New folder") as `surface` pills; the "+" turns into "×".
 *
 * The caller places both: the scrim over the whole screen, the button bottom-right.
 */
package org.kurodev.dotnote.ui.dotline

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import org.kurodev.dotnote.R
import org.kurodev.dotnote.ui.theme.Dotline
import org.kurodev.dotnote.ui.theme.DotnoteTheme

/** The round button (mockup: 56 dp, the big-button height). */
private val FabSize = 56.dp
private val FabIconSize = 24.dp

/** A choice pill: 48 dp tall (the touch target). */
private val ChoiceHeight = 48.dp
private val ChoiceIconSize = 20.dp

/** One choice above the button: [label] with [icon]. */
data class CreateFabChoice(
    val label: String,
    val icon: ImageVector,
    val onClick: () -> Unit,
)

/**
 * The "+" and, while [expanded], its [choices] stacked above it (the first one on top). Choosing
 * one closes the menu, then runs it.
 */
@Composable
fun CreateFab(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    choices: List<CreateFabChoice>,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(Dotline.space.s3),
    ) {
        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn(tween(DOTLINE_MOTION_MILLIS)) + slideInVertically(tween(DOTLINE_MOTION_MILLIS * 2)) { it / 4 },
            exit = fadeOut(tween(DOTLINE_MOTION_MILLIS)) + slideOutVertically(tween(DOTLINE_MOTION_MILLIS)) { it / 4 },
        ) {
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(Dotline.space.s2)) {
                choices.forEach { choice ->
                    ChoicePill(choice) {
                        onExpandedChange(false)
                        choice.onClick()
                    }
                }
            }
        }
        PlusButton(expanded = expanded, onClick = { onExpandedChange(!expanded) })
    }
}

/**
 * The choices of the create menu on their own, for a "+" that lives somewhere else (the bottom
 * nav): stacked, the first on top, lined up by [horizontalAlignment]. Choosing one closes the menu, then runs it.
 */
@Composable
fun CreateMenu(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    choices: List<CreateFabChoice>,
    modifier: Modifier = Modifier,
    horizontalAlignment: Alignment.Horizontal = Alignment.Start,
) {
    AnimatedVisibility(
        visible = expanded,
        modifier = modifier,
        enter = fadeIn(tween(DOTLINE_MOTION_MILLIS)) + slideInVertically(tween(DOTLINE_MOTION_MILLIS * 2)) { it / 4 },
        exit = fadeOut(tween(DOTLINE_MOTION_MILLIS)) + slideOutVertically(tween(DOTLINE_MOTION_MILLIS)) { it / 4 },
    ) {
        // Every pill as wide as the widest, so the stack reads as one block.
        Column(
            Modifier.width(IntrinsicSize.Max),
            horizontalAlignment = horizontalAlignment,
            verticalArrangement = Arrangement.spacedBy(Dotline.space.s2),
        ) {
            choices.forEach { choice ->
                ChoicePill(choice, Modifier.fillMaxWidth()) {
                    onExpandedChange(false)
                    choice.onClick()
                }
            }
        }
    }
}

/** Dims the screen behind the open menu; a tap on it closes the menu. Place it full-screen. */
@Composable
fun CreateFabScrim(
    expanded: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(visible = expanded, enter = fadeIn(tween(DOTLINE_MOTION_MILLIS * 2)), exit = fadeOut(tween(DOTLINE_MOTION_MILLIS))) {
        Box(
            modifier
                .fillMaxSize()
                .background(Dotline.colors.scrim)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss),
        )
    }
}

/** The 56 dp `ink` circle; its "+" turns 45° into "×" while the menu is open. */
@Composable
private fun PlusButton(
    expanded: Boolean,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val rotation by animateFloatAsState(if (expanded) 45f else 0f, tween(DOTLINE_MOTION_MILLIS * 2), label = "plusRotation")
    val description = stringResource(R.string.dotline_create_new)
    val state = stringResource(if (expanded) R.string.dotline_expanded else R.string.dotline_collapsed)
    Box(
        modifier =
            Modifier
                .pressScale(interactionSource)
                .focusRing(interactionSource, CircleShape)
                .size(FabSize)
                .background(Dotline.colors.ink, CircleShape)
                .clickable(interactionSource = interactionSource, indication = null, role = Role.Button, onClick = onClick)
                .semantics {
                    contentDescription = description
                    stateDescription = state
                },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            DotlineIcons.Plus,
            contentDescription = null,
            tint = Dotline.colors.onInk,
            modifier = Modifier.size(FabIconSize).rotate(rotation),
        )
    }
}

/** A `surface` pill with an icon and a label, right-aligned above the button. */
@Composable
private fun ChoicePill(
    choice: CreateFabChoice,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val shape = Dotline.radius.pill
    Row(
        modifier =
            modifier
                .pressScale(interactionSource)
                .focusRing(interactionSource, shape)
                .height(ChoiceHeight)
                .background(Dotline.colors.surface, shape)
                .border(1.dp, Dotline.colors.line, shape)
                .clickable(interactionSource = interactionSource, indication = null, role = Role.Button, onClick = onClick)
                .padding(start = Dotline.space.s4, end = Dotline.space.s5),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dotline.space.s2),
    ) {
        Icon(choice.icon, contentDescription = null, tint = Dotline.colors.ink, modifier = Modifier.size(ChoiceIconSize))
        Text(choice.label, style = Dotline.type.body.copy(fontWeight = FontWeight.Medium), color = Dotline.colors.ink)
    }
}

@Preview(name = "Dark, open")
@Composable
private fun CreateFabDarkPreview() {
    DotnoteTheme(dark = true) {
        var open by remember { mutableStateOf(true) }
        Box(Modifier.background(Dotline.colors.bg).padding(16.dp)) {
            CreateFab(
                expanded = open,
                onExpandedChange = { open = it },
                choices =
                    listOf(
                        CreateFabChoice("New note", DotlineIcons.NewNote) {},
                        CreateFabChoice("New folder", DotlineIcons.NewFolder) {},
                    ),
            )
        }
    }
}
