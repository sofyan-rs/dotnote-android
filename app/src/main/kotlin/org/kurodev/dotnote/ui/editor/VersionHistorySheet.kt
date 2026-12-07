/**
 * Version history: the earlier texts of the note (core NoteHistory), newest first. Tapping
 * one shows its text; "Restore this version" puts it in the editor, where it's saved like any
 * edit (so the text it replaces becomes a version too, and restoring can be undone).
 */
package org.kurodev.dotnote.ui.editor

import android.text.format.DateUtils
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.kurodev.dotnote.R
import org.kurodev.dotnote.core.NoteHistory
import org.kurodev.dotnote.ui.dotline.DotlineBottomSheet
import org.kurodev.dotnote.ui.dotline.DotlineIcons
import org.kurodev.dotnote.ui.dotline.ListDivider
import org.kurodev.dotnote.ui.dotline.ListGroup
import org.kurodev.dotnote.ui.dotline.ListRow
import org.kurodev.dotnote.ui.dotline.ListRowChevron
import org.kurodev.dotnote.ui.dotline.ListRowValue
import org.kurodev.dotnote.ui.dotline.PrimaryButton
import org.kurodev.dotnote.ui.dotline.SheetHeader
import org.kurodev.dotnote.ui.theme.Dotline

@Composable
internal fun VersionHistorySheet(
    /** Null while loading; empty when there are none (or the note is locked). */
    loadVersions: suspend () -> List<NoteHistory.Version>,
    readVersion: suspend (id: String) -> String?,
    locked: Boolean,
    onRestore: (text: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val versions by produceState<List<NoteHistory.Version>?>(null) { value = loadVersions() }
    var open by remember { mutableStateOf<NoteHistory.Version?>(null) }
    val maxHeight = LocalConfiguration.current.screenHeightDp.dp * 0.6f

    DotlineBottomSheet(onDismissRequest = onDismiss) {
        val current = open
        if (current == null) {
            SheetHeader(
                icon = DotlineIcons.History,
                title = stringResource(R.string.history_title),
                subtitle = stringResource(R.string.history_subtitle),
            )
            val list = versions
            when {
                locked -> EmptyText(stringResource(R.string.history_locked))
                list == null -> Unit
                list.size <= 1 -> EmptyText(stringResource(R.string.history_empty))
                else ->
                    ListGroup(inSheet = true) {
                        LazyColumn(Modifier.heightIn(max = maxHeight)) {
                            itemsIndexed(list, key = { _, version -> version.id }) { index, version ->
                                if (index > 0) ListDivider()
                                val isCurrent = index == 0
                                ListRow(
                                    relativeTime(version.time),
                                    subtitle = details(version),
                                    subtitleIsData = true,
                                    inSheet = true,
                                    // The newest version is the text in the editor now.
                                    onClick = if (isCurrent) null else ({ open = version }),
                                    trailing = {
                                        if (isCurrent) ListRowValue(stringResource(R.string.history_current)) else ListRowChevron()
                                    },
                                )
                            }
                        }
                    }
            }
        } else {
            val text by produceState<String?>(null, current.id) { value = readVersion(current.id) }
            ListGroup(inSheet = true) {
                ListRow(
                    stringResource(R.string.history_back),
                    leadingIcon = DotlineIcons.Back,
                    inSheet = true,
                    onClick = { open = null },
                )
            }
            SheetHeader(icon = DotlineIcons.History, title = relativeTime(current.time), subtitle = details(current))
            Text(
                text.orEmpty(),
                style = Dotline.type.data,
                color = Dotline.colors.inkMuted,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = maxHeight)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = Dotline.space.s1),
            )
            PrimaryButton(
                stringResource(R.string.history_restore),
                onClick = { text?.let(onRestore) },
                enabled = text != null,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun EmptyText(text: String) {
    Text(
        text,
        style = Dotline.type.body,
        color = Dotline.colors.inkMuted,
        modifier = Modifier.padding(horizontal = Dotline.space.s1),
    )
}

/** "Just now", "5 minutes ago", "Yesterday"... in the app's language. */
@Composable
private fun relativeTime(time: Long): String {
    val now = System.currentTimeMillis()
    // Android would say "0 minutes ago" for the last minute.
    if (now - time < DateUtils.MINUTE_IN_MILLIS) return stringResource(R.string.history_just_now)
    return DateUtils.getRelativeTimeSpanString(time, now, DateUtils.MINUTE_IN_MILLIS).toString()
}

/** "26 Nov, 14:32 · 1,204 chars". */
@Composable
private fun details(version: NoteHistory.Version): String {
    val context = LocalContext.current
    val date =
        DateUtils.formatDateTime(
            context,
            version.time,
            DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_ABBREV_MONTH,
        )
    return date + " · " + pluralStringResource(R.plurals.files_chars, version.size, version.size)
}
