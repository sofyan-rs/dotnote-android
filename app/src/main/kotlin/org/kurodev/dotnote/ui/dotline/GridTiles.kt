/**
 * The pieces of the Files tab's Grid layout:
 * - [FolderTile]: a folder as a 64 dp tile (icon, name, "12 ITEMS"); tap goes into it;
 * - [NoteTile]: a note as a card with its title, a plain-text snippet (up to 6 lines) and a
 *   mono time; heights differ, so they sit in a staggered 2-column grid. A locked note shows a
 *   dot-matrix texture with a lock instead of text. The note being edited gets the red dot
 *   and `surfaceRaised`;
 * - [GridBreadcrumb]: back button + "PERSONAL / JOURNAL" once you are inside a folder.
 *
 * Long press opens the same actions sheet as ⋮ in the List layout.
 */
package org.kurodev.dotnote.ui.dotline

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import org.kurodev.dotnote.R
import org.kurodev.dotnote.ui.theme.Dotline
import org.kurodev.dotnote.ui.theme.DotnoteTheme

private val FolderTileHeight = 64.dp
private val FolderIconSize = 22.dp
private val PinIconSize = 14.dp
private val CurrentDotSize = 6.dp
private val LockTextureHeight = 64.dp
private val SnippetLines = 6

/** Shared press feedback and clicks of a grid tile: `surface`, `surfaceRaised` while pressed or [raised]. */
@Composable
private fun Modifier.tile(
    raised: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
    onLongClickLabel: String,
): Modifier {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    return this
        .pressScale(interactionSource)
        .focusRing(interactionSource, Dotline.radius.m)
        .clip(Dotline.radius.m)
        .background(if (pressed || raised) Dotline.colors.surfaceRaised else Dotline.colors.surface)
        .combinedClickable(
            interactionSource = interactionSource,
            indication = null, // No Material ripple: the pressed background is the feedback.
            role = Role.Button,
            onLongClick = onLongClick,
            onLongClickLabel = onLongClickLabel,
            onClick = onClick,
        )
}

/**
 * A folder in the grid.
 *
 * @param caption mono line under the name, e.g. "12 items" (uppercased for you).
 */
@Composable
fun FolderTile(
    name: String,
    caption: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
) {
    val longClickLabel = stringResource(R.string.dotline_folder_actions)
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .height(FolderTileHeight)
                .tile(raised = false, onClick = onClick, onLongClick = onLongClick, onLongClickLabel = longClickLabel)
                .padding(start = 14.dp, end = Dotline.space.s3),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dotline.space.s3),
    ) {
        Icon(DotlineIcons.Folder, contentDescription = null, tint = Dotline.colors.ink, modifier = Modifier.size(FolderIconSize))
        Column {
            Text(
                text = name,
                style = Dotline.type.body.copy(fontWeight = FontWeight.Medium),
                color = Dotline.colors.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(text = caption.uppercase(), style = Dotline.type.label, color = Dotline.colors.inkFaint, maxLines = 1)
        }
    }
}

/**
 * A note in the grid.
 *
 * @param snippet plain-text preview; `null` shows nothing (empty note, or not read yet).
 * @param meta mono line at the bottom, e.g. "2 min ago" or "Editing" (uppercased for you).
 * @param isCurrent the note opened last: red dot and `surfaceRaised`.
 */
@Composable
fun NoteTile(
    title: String,
    snippet: String?,
    meta: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isLocked: Boolean = false,
    isCurrent: Boolean = false,
    isPinned: Boolean = false,
    onLongClick: (() -> Unit)? = null,
) {
    val longClickLabel = stringResource(R.string.dotline_note_actions)
    val state =
        listOfNotNull(
            if (isCurrent) stringResource(R.string.dotline_current_note) else null,
            if (isPinned) stringResource(R.string.dotline_pinned) else null,
            if (isLocked) stringResource(R.string.dotline_locked) else null,
        ).joinToString(stringResource(R.string.dotline_state_separator))
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .tile(raised = isCurrent, onClick = onClick, onLongClick = onLongClick, onLongClickLabel = longClickLabel)
                .semantics {
                    stateDescription = state
                }.padding(start = Dotline.space.s4, end = Dotline.space.s4, top = 14.dp, bottom = Dotline.space.s3),
        verticalArrangement = Arrangement.spacedBy(Dotline.space.s2),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(Dotline.space.s2)) {
            Text(
                text = title,
                style = Dotline.type.body.copy(fontWeight = FontWeight.Medium),
                color = Dotline.colors.ink,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (isPinned || isCurrent) {
                Row(
                    modifier = Modifier.padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (isPinned) {
                        Icon(
                            DotlineIcons.Pin,
                            contentDescription = null,
                            tint = Dotline.colors.inkMuted,
                            modifier = Modifier.size(PinIconSize),
                        )
                    }
                    if (isCurrent) {
                        Box(Modifier.size(CurrentDotSize).background(Dotline.colors.accent, CircleShape))
                    }
                }
            }
        }
        when {
            isLocked -> LockTexture()
            snippet != null ->
                Text(
                    text = snippet,
                    style = Dotline.type.bodyS,
                    color = Dotline.colors.inkMuted,
                    maxLines = SnippetLines,
                    overflow = TextOverflow.Ellipsis,
                )
        }
        Text(text = meta.uppercase(), style = Dotline.type.label, color = Dotline.colors.inkFaint, maxLines = 1)
    }
}

/** A field of 8 dp-pitch dots with a lock in the middle: a locked note never shows its text. */
@Composable
private fun LockTexture() {
    val dotColor = Dotline.colors.lineStrong
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(LockTextureHeight)
                .clip(Dotline.radius.s)
                .drawBehind {
                    val pitch = Dotline.size.dotPitch.toPx()
                    val radius = 1.2.dp.toPx()
                    var y = pitch / 2
                    while (y < size.height) {
                        var x = pitch / 2
                        while (x < size.width) {
                            drawCircle(dotColor, radius, Offset(x, y))
                            x += pitch
                        }
                        y += pitch
                    }
                },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(32.dp).background(Dotline.colors.surface, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(DotlineIcons.Lock, contentDescription = null, tint = Dotline.colors.inkMuted, modifier = Modifier.size(18.dp))
        }
    }
}

/**
 * Where you are in the Grid layout: a round back button, then the parent path faint and the
 * current folder in `ink`, all mono caps. Each part of the path is a crumb you can tap.
 *
 * @param crumbs from the vault root to the current folder; the last one is the current folder.
 * @param onCrumbClick called with the index of the tapped crumb (not the last one).
 * @param onBack goes one folder up.
 */
@Composable
fun GridBreadcrumb(
    crumbs: List<String>,
    onCrumbClick: (Int) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dotline.space.s2),
    ) {
        val backInteraction = remember { MutableInteractionSource() }
        Box(
            modifier =
                Modifier
                    .size(32.dp)
                    .pressScale(backInteraction)
                    .clip(CircleShape)
                    .background(Dotline.colors.surface)
                    .clickable(
                        interactionSource = backInteraction,
                        indication = null,
                        role = Role.Button,
                        onClickLabel = stringResource(R.string.dotline_up_one_folder),
                        onClick = onBack,
                    ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                DotlineIcons.Back,
                contentDescription = stringResource(R.string.dotline_back),
                tint = Dotline.colors.ink,
                modifier = Modifier.size(18.dp),
            )
        }
        // Long paths keep the end: the current folder matters most.
        val shown = if (crumbs.size > 3) listOf(0, -1) + (crumbs.size - 2 until crumbs.size) else crumbs.indices.toList()
        Row(
            modifier = Modifier.semantics { heading() },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            shown.forEachIndexed { position, index ->
                if (position > 0) Text(" / ", style = Dotline.type.data, color = Dotline.colors.inkFaint)
                val last = index == crumbs.lastIndex
                val text = if (index < 0) "…" else crumbs[index].uppercase()
                Text(
                    text = text,
                    style = Dotline.type.data,
                    color = if (last) Dotline.colors.ink else Dotline.colors.inkFaint,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier =
                        if (last || index < 0) {
                            Modifier.weight(1f, fill = false)
                        } else {
                            Modifier.clickable(role = Role.Button) { onCrumbClick(index) }
                        },
                )
            }
        }
    }
}

@Composable
private fun GridTilesPreviewContent() {
    Column(verticalArrangement = Arrangement.spacedBy(Dotline.space.s3)) {
        GridBreadcrumb(listOf("Personal", "Journal"), onCrumbClick = {}, onBack = {})
        Row(horizontalArrangement = Arrangement.spacedBy(Dotline.space.s3)) {
            FolderTile("Journal", "4 items", onClick = {}, modifier = Modifier.weight(1f))
            FolderTile("Projects", "7 items", onClick = {}, modifier = Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Dotline.space.s3)) {
            NoteTile(
                "Weekly review",
                "Shipped 1.2.0 with GitHub updates and drag tabs. Next week: grid layout for Files.",
                "Editing",
                onClick = {},
                isCurrent = true,
                isPinned = true,
                modifier = Modifier.weight(1f),
            )
            NoteTile("Passwords", null, "Locked", onClick = {}, isLocked = true, modifier = Modifier.weight(1f))
        }
    }
}

@Preview(name = "Dark", widthDp = 390)
@Composable
private fun GridTilesDarkPreview() {
    DotnoteTheme(dark = true) {
        Box(Modifier.background(Dotline.colors.bg).padding(16.dp)) { GridTilesPreviewContent() }
    }
}

@Preview(name = "Light", widthDp = 390)
@Composable
private fun GridTilesLightPreview() {
    DotnoteTheme(dark = false) {
        Box(Modifier.background(Dotline.colors.bg).padding(16.dp)) { GridTilesPreviewContent() }
    }
}
