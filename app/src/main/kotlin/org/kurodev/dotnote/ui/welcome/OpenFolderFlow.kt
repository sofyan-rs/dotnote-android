/**
 * "Open a folder" as a reusable flow: the explainer sheet, then Android's folder
 * picker, then the folder is saved as a vault and opened. Used by the welcome screen and the
 * vault screens. A cancelled pick leaves the sheet open; errors show inside the sheet.
 */
package org.kurodev.dotnote.ui.welcome

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.kurodev.dotnote.R
import org.kurodev.dotnote.ui.UiText
import org.kurodev.dotnote.ui.asString
import org.kurodev.dotnote.ui.dotline.DotlineBottomSheet
import org.kurodev.dotnote.ui.dotline.DotlineIcons
import org.kurodev.dotnote.ui.dotline.PrimaryButton
import org.kurodev.dotnote.ui.dotnoteViewModel
import org.kurodev.dotnote.ui.theme.Dotline
import org.kurodev.dotnote.ui.theme.Doto
import org.kurodev.dotnote.ui.theme.GeistMono

/**
 * Shows the explainer sheet while [open] is true. [lostAccessTo] switches the copy to
 * "open it again" for a vault whose folder permission is gone.
 */
@Composable
fun OpenFolderFlow(
    open: Boolean,
    lostAccessTo: String?,
    onDismiss: () -> Unit,
    onVaultOpened: () -> Unit,
) {
    val viewModel = dotnoteViewModel { WelcomeViewModel(it.vaultRegistry, it.vaultStore) }
    val error by viewModel.error.collectAsStateWithLifecycle()
    // Android's folder picker. It returns the folder's URI, or null if the user backed out.
    val pickFolder =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri: Uri? ->
            if (uri != null) {
                viewModel.addFolder(uri) {
                    onDismiss()
                    onVaultOpened()
                }
            }
        }
    if (open) {
        OpenFolderSheet(
            lostAccessTo = lostAccessTo,
            error = error,
            onChooseFolder = { pickFolder.launch(DOCUMENTS_FOLDER) },
            onDismiss = onDismiss,
        )
    }
}

/**
 * Where the folder picker starts: the phone's Documents folder (the explainer suggests
 * "Documents/Notes"). The picker falls back to its default if this folder doesn't exist.
 */
private val DOCUMENTS_FOLDER: Uri =
    android.provider.DocumentsContract.buildDocumentUri("com.android.externalstorage.documents", "primary:Documents")

/** The explainer sheet before Android's folder picker opens (1.2). */
@Composable
private fun OpenFolderSheet(
    lostAccessTo: String?,
    error: UiText?,
    onChooseFolder: () -> Unit,
    onDismiss: () -> Unit,
) {
    DotlineBottomSheet(onDismissRequest = onDismiss, spacing = 20.dp) {
        Column(Modifier.padding(horizontal = Dotline.space.s1), verticalArrangement = Arrangement.spacedBy(Dotline.space.s1)) {
            Text(
                if (lostAccessTo == null) {
                    stringResource(R.string.welcome_pick_folder_title)
                } else {
                    stringResource(R.string.welcome_open_again_title, lostAccessTo)
                },
                style = Dotline.type.title,
                color = Dotline.colors.ink,
            )
            Text(
                if (lostAccessTo == null) {
                    stringResource(R.string.welcome_picker_next)
                } else {
                    stringResource(R.string.welcome_lost_access_body)
                },
                style = Dotline.type.body,
                color = Dotline.colors.inkMuted,
            )
        }
        Column(Modifier.padding(horizontal = Dotline.space.s1), verticalArrangement = Arrangement.spacedBy(Dotline.space.s3)) {
            Step(
                number = "1",
                text =
                    styled(
                        stringResource(R.string.welcome_step_choose),
                        "Documents/Notes" to SpanStyle(fontFamily = GeistMono, fontSize = 13.sp),
                    ),
            )
            Step(
                number = "2",
                text =
                    styled(
                        stringResource(R.string.welcome_step_tap),
                        stringResource(R.string.welcome_use_this_folder) to SpanStyle(fontWeight = FontWeight.SemiBold),
                        stringResource(R.string.welcome_allow) to SpanStyle(fontWeight = FontWeight.SemiBold),
                    ),
            )
        }
        Row(
            Modifier
                .fillMaxWidth()
                .background(Dotline.colors.bg, Dotline.radius.m)
                .padding(Dotline.space.s4),
            horizontalArrangement = Arrangement.spacedBy(Dotline.space.s3),
        ) {
            Icon(DotlineIcons.Lock, contentDescription = null, tint = Dotline.colors.inkMuted, modifier = Modifier.size(20.dp))
            Text(
                stringResource(R.string.welcome_folder_only),
                style = Dotline.type.bodyS,
                color = Dotline.colors.inkMuted,
            )
        }
        if (error != null) Text(error.asString(), style = Dotline.type.bodyS, color = Dotline.colors.accentText)
        PrimaryButton(stringResource(R.string.welcome_choose_folder), onClick = onChooseFolder, modifier = Modifier.fillMaxWidth())
    }
}

/**
 * [template] with its `%1$s`, `%2$s`… replaced by [parts], each in its own style. Lets a
 * translation put the bold words wherever its grammar wants them.
 */
private fun styled(
    template: String,
    vararg parts: Pair<String, SpanStyle>,
): AnnotatedString =
    buildAnnotatedString {
        var start = 0
        for (match in Regex("%(\\d+)\\\$s").findAll(template)) {
            append(template.substring(start, match.range.first))
            val (text, style) = parts[match.groupValues[1].toInt() - 1]
            withStyle(style) { append(text) }
            start = match.range.last + 1
        }
        append(template.substring(start))
    }

@Composable
private fun Step(
    number: String,
    text: AnnotatedString,
) {
    // The number sits on the baseline of the text's first line, in a fixed column so every step's
    // text starts at the same x.
    Row(horizontalArrangement = Arrangement.spacedBy(Dotline.space.s3)) {
        // Numbers in Doto: display type at 24 sp, the smallest size Doto may be used at.
        Text(
            number,
            style = Dotline.type.dotM.copy(fontFamily = Doto, fontSize = 24.sp, lineHeight = 24.sp, fontWeight = FontWeight.Black),
            color = Dotline.colors.ink,
            textAlign = TextAlign.Center,
            // Doto's digits are taller than Geist's capitals, so on the shared baseline they stick
            // out above the first line. Drawn 3 dp lower they centre on its capitals. (A layout
            // offset would move the baseline with them and the Row would undo it.)
            modifier =
                Modifier
                    .width(24.dp)
                    .alignByBaseline()
                    .graphicsLayer { translationY = 3.dp.toPx() },
        )
        Text(text, style = Dotline.type.body, color = Dotline.colors.ink, modifier = Modifier.weight(1f).alignByBaseline())
    }
}
