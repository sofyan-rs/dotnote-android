/**
 * Long press on a card in the OPEN NOTES row (Files tab): pin it, or close cards.
 *
 * The row is the phone's version of desktop tabs. Closing a card only removes it from the row;
 * the note file stays. Pinned cards stay at the front and aren't closed by "Close others" or
 * "Close all unpinned". (Not in the original design.)
 */
package org.kurodev.dotnote.ui.files

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import org.kurodev.dotnote.R
import org.kurodev.dotnote.ui.dotline.DotlineBottomSheet
import org.kurodev.dotnote.ui.dotline.DotlineIcons
import org.kurodev.dotnote.ui.dotline.ListDivider
import org.kurodev.dotnote.ui.dotline.ListGroup
import org.kurodev.dotnote.ui.dotline.ListRow
import org.kurodev.dotnote.ui.dotline.SheetHeader

@Composable
fun OpenNoteActionsSheet(
    title: String,
    pinned: Boolean,
    onPin: () -> Unit,
    onClose: () -> Unit,
    onCloseOthers: () -> Unit,
    onCloseAll: () -> Unit,
    onDismiss: () -> Unit,
) {
    // Every action closes the sheet afterwards.
    fun then(action: () -> Unit): () -> Unit =
        {
            action()
            onDismiss()
        }

    DotlineBottomSheet(onDismissRequest = onDismiss) {
        SheetHeader(
            icon = DotlineIcons.Note,
            title = title,
            subtitle = stringResource(if (pinned) R.string.files_open_note_pinned else R.string.files_open_note),
        )
        ListGroup(inSheet = true) {
            ListRow(
                stringResource(if (pinned) R.string.files_unpin else R.string.files_pin),
                subtitle = if (pinned) null else stringResource(R.string.files_pin_subtitle),
                leadingIcon = DotlineIcons.Pin,
                inSheet = true,
                onClick = then(onPin),
            )
            ListDivider()
            ListRow(
                stringResource(R.string.files_close),
                subtitle = stringResource(R.string.files_close_subtitle),
                leadingIcon = DotlineIcons.Close,
                inSheet = true,
                onClick = then(onClose),
            )
            ListDivider()
            ListRow(
                stringResource(R.string.files_close_others),
                subtitle = stringResource(R.string.files_close_others_subtitle),
                leadingIcon = DotlineIcons.Close,
                inSheet = true,
                onClick = then(onCloseOthers),
            )
            ListDivider()
            ListRow(
                stringResource(R.string.files_close_all_unpinned),
                leadingIcon = DotlineIcons.Close,
                inSheet = true,
                onClick = then(onCloseAll),
            )
        }
    }
}
