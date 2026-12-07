/**
 * First launch and the open-folder explainer sheet.
 *
 * "Open a folder" first shows a sheet that explains Android's folder picker, then
 * "Choose folder" opens the picker. A cancelled pick just leaves the sheet open.
 */
package org.kurodev.dotnote.ui.welcome

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import org.kurodev.dotnote.R
import org.kurodev.dotnote.ui.dotline.DotArt
import org.kurodev.dotnote.ui.dotline.DotArtPatterns
import org.kurodev.dotnote.ui.dotline.DotlineBottomSheet
import org.kurodev.dotnote.ui.dotline.DotlineIcons
import org.kurodev.dotnote.ui.dotline.PrimaryButton
import org.kurodev.dotnote.ui.dotline.SecondaryButton
import org.kurodev.dotnote.ui.dotline.readableWidth
import org.kurodev.dotnote.ui.dotnoteViewModel
import org.kurodev.dotnote.ui.theme.Dotline
import org.kurodev.dotnote.ui.theme.DotnoteTheme
import org.kurodev.dotnote.ui.theme.Doto
import org.kurodev.dotnote.ui.theme.GeistMono

/** Screen entry: the welcome content plus the open-folder flow (sheet → picker). */
@Composable
fun WelcomeScreen(
    lostAccessTo: String?,
    onVaultOpened: () -> Unit,
    onCloneFromGit: () -> Unit,
) {
    // `rememberSaveable` keeps the sheet open across rotation.
    var sheetOpen by rememberSaveable { mutableStateOf(lostAccessTo != null) }
    WelcomeContent(onOpenFolder = { sheetOpen = true }, onCloneFromGit = onCloneFromGit)
    OpenFolderFlow(
        open = sheetOpen,
        lostAccessTo = lostAccessTo,
        onDismiss = { sheetOpen = false },
        onVaultOpened = onVaultOpened,
    )
}

@Composable
private fun WelcomeContent(
    onOpenFolder: () -> Unit,
    onCloneFromGit: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxSize()
            .background(Dotline.colors.bg)
            .safeDrawingPadding()
            .readableWidth(),
    ) {
        Column(
            Modifier
                .weight(1f)
                .padding(start = Dotline.space.s5, end = Dotline.space.s5, top = 64.dp),
            verticalArrangement = Arrangement.spacedBy(Dotline.space.s6),
        ) {
            DotArt(DotArtPatterns.NotePage, contentDescription = null)
            Column(verticalArrangement = Arrangement.spacedBy(Dotline.space.s3)) {
                Text("DOTNOTE", style = Dotline.type.dotM, color = Dotline.colors.ink)
                Column(verticalArrangement = Arrangement.spacedBy(Dotline.space.s1)) {
                    Text(stringResource(R.string.welcome_tagline), style = Dotline.type.title, color = Dotline.colors.ink)
                    Text(
                        stringResource(R.string.welcome_body),
                        style = Dotline.type.body,
                        color = Dotline.colors.inkMuted,
                    )
                }
            }
        }
        Column(
            Modifier.padding(start = Dotline.space.s4, end = Dotline.space.s4, bottom = Dotline.space.s6),
            verticalArrangement = Arrangement.spacedBy(Dotline.space.s3),
        ) {
            PrimaryButton(
                stringResource(R.string.welcome_open_folder),
                onClick = onOpenFolder,
                icon = DotlineIcons.Folder,
                modifier = Modifier.fillMaxWidth(),
            )
            SecondaryButton(
                stringResource(R.string.welcome_clone_from_git),
                onClick = onCloneFromGit,
                icon = DotlineIcons.GitBranch,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Preview(name = "Dark")
@Composable
private fun WelcomeDarkPreview() {
    DotnoteTheme(dark = true) { WelcomeContent(onOpenFolder = {}, onCloneFromGit = {}) }
}

@Preview(name = "Light")
@Composable
private fun WelcomeLightPreview() {
    DotnoteTheme(dark = false) { WelcomeContent(onOpenFolder = {}, onCloneFromGit = {}) }
}
