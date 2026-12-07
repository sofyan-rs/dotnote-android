package org.kurodev.dotnote.ui.vaults

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import org.kurodev.dotnote.R
import org.kurodev.dotnote.settings.StartMode
import org.kurodev.dotnote.ui.dotline.DotlineBottomSheet
import org.kurodev.dotnote.ui.dotline.DotlineIcons
import org.kurodev.dotnote.ui.dotline.ListDivider
import org.kurodev.dotnote.ui.dotline.ListGroup
import org.kurodev.dotnote.ui.dotline.ListRow
import org.kurodev.dotnote.ui.dotline.ListRowChevron
import org.kurodev.dotnote.ui.dotline.ListRowValue
import org.kurodev.dotnote.ui.dotline.SheetHeader
import org.kurodev.dotnote.ui.theme.Dotline

@Composable
private fun startModeName(mode: StartMode): String =
    stringResource(
        when (mode) {
            StartMode.Last -> R.string.vaults_start_last
            StartMode.Live -> R.string.editor_mode_live
            StartMode.Source -> R.string.editor_mode_source
            StartMode.Preview -> R.string.editor_mode_preview
            StartMode.Split -> R.string.editor_mode_split
        },
    )

/** "Open notes in": the mode a note opens in, with the current choice as its value. */
@Composable
fun StartModeRow(
    current: StartMode,
    onClick: () -> Unit,
) {
    ListRow(
        stringResource(R.string.vaults_start_mode),
        leadingIcon = DotlineIcons.Edit,
        onClick = onClick,
        trailing = {
            Row(horizontalArrangement = Arrangement.spacedBy(Dotline.space.s3), verticalAlignment = Alignment.CenterVertically) {
                ListRowValue(startModeName(current))
                ListRowChevron()
            }
        },
    )
}

/** Pick the mode notes open in. Choosing one closes the sheet. */
@Composable
fun StartModeSheet(
    current: StartMode,
    onSelect: (StartMode) -> Unit,
    onDismiss: () -> Unit,
) {
    DotlineBottomSheet(onDismissRequest = onDismiss) {
        SheetHeader(icon = DotlineIcons.Edit, title = stringResource(R.string.vaults_start_mode))
        ListGroup(inSheet = true) {
            // Split only makes sense on a wide screen, unless it is already the choice.
            val wide = LocalConfiguration.current.screenWidthDp >= 720
            StartMode.entries.filter { wide || it != StartMode.Split || it == current }.forEachIndexed { index, mode ->
                if (index > 0) ListDivider()
                ListRow(
                    startModeName(mode),
                    inSheet = true,
                    selected = false,
                    role = Role.RadioButton,
                    onClick = {
                        onDismiss()
                        onSelect(mode)
                    },
                    trailing = {
                        if (mode == current) {
                            Icon(DotlineIcons.Check, contentDescription = stringResource(R.string.selected), tint = Dotline.colors.ink)
                        }
                    },
                )
            }
        }
    }
}
