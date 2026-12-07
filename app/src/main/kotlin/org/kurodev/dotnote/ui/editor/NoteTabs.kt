/**
 * The strip of open notes above the editor: tap one to switch to it, ✕ to close it. Same notes and
 * order as the "Open notes" row in Files.
 */
package org.kurodev.dotnote.ui.editor

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.kurodev.dotnote.R
import org.kurodev.dotnote.core.NoteNames
import org.kurodev.dotnote.core.OpenNote
import org.kurodev.dotnote.core.Paths
import org.kurodev.dotnote.core.VaultPath
import org.kurodev.dotnote.ui.dotline.DotlineIcons
import org.kurodev.dotnote.ui.theme.Dotline

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NoteTabs(
    notes: List<OpenNote>,
    current: VaultPath,
    onSelect: (VaultPath) -> Unit,
    onClose: (VaultPath) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = Dotline.space.s2, vertical = Dotline.space.s1),
        horizontalArrangement = Arrangement.spacedBy(Dotline.space.s1),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        notes.forEach { note ->
            val selected = note.path == current
            val requester = remember { BringIntoViewRequester() }
            if (selected) LaunchedEffect(current) { requester.bringIntoView() }
            val shape = Dotline.radius.s
            Row(
                Modifier
                    .bringIntoViewRequester(requester)
                    .height(40.dp)
                    .background(if (selected) Dotline.colors.surfaceRaised else Dotline.colors.surface, shape)
                    .clickable(role = Role.Tab) { if (!selected) onSelect(note.path) }
                    // A pinned note has no ✕: unpin it first.
                    .padding(start = Dotline.space.s3, end = if (note.pinned) Dotline.space.s3 else Dotline.space.s1),
                horizontalArrangement = Arrangement.spacedBy(Dotline.space.s2),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val tint = if (selected) Dotline.colors.ink else Dotline.colors.inkMuted
                if (NoteNames.isLockedNote(note.path)) Icon(DotlineIcons.Lock, null, tint = tint, modifier = Modifier.size(14.dp))
                if (note.pinned) Icon(DotlineIcons.Pin, null, tint = tint, modifier = Modifier.size(14.dp))
                Text(
                    Paths.noteTitle(note.path),
                    style = Dotline.type.body,
                    color = tint,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 160.dp),
                )
                if (!note.pinned) {
                    val closeLabel = stringResource(R.string.editor_close_tab)
                    Icon(
                        DotlineIcons.Close,
                        contentDescription = null,
                        tint = Dotline.colors.inkFaint,
                        modifier =
                            Modifier
                                .size(32.dp)
                                .clickable(role = Role.Button) { onClose(note.path) }
                                .padding(8.dp)
                                .semantics { contentDescription = closeLabel },
                    )
                }
            }
        }
    }
}
