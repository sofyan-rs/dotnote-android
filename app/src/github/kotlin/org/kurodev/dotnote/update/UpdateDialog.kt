/**
 * "Dotnote X is available": the release notes, and Update to download and install it.
 */
package org.kurodev.dotnote.update

import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import org.kurodev.dotnote.R
import org.kurodev.dotnote.ui.asString
import org.kurodev.dotnote.ui.dotline.DotlineDialog
import org.kurodev.dotnote.ui.dotline.PrimaryButton
import org.kurodev.dotnote.ui.dotline.SecondaryButton
import org.kurodev.dotnote.ui.theme.Dotline

@Composable
fun UpdateDialog() {
    val release by Updater.prompt.collectAsStateWithLifecycle()
    val state by Updater.state.collectAsStateWithLifecycle()
    val shown = release ?: return
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val downloading = state as? UpdateState.Downloading
    val installed = stringResource(R.string.update_installed_version, Updater.installedVersion(context))
    val prerelease = stringResource(R.string.update_prerelease)
    val failure = (state as? UpdateState.Failed)?.message?.asString()
    DotlineDialog(
        onDismissRequest = { Updater.prompt.value = null },
        title = stringResource(R.string.distribution_update_available, shown.version),
        body =
            buildString {
                append(installed)
                if (shown.prerelease) append(" ").append(prerelease)
                failure?.let { append("\n\n$it") }
            },
        extraContent =
            shown.notes.takeIf { it.isNotEmpty() }?.let { notes ->
                {
                    ReleaseNotes(notes, Modifier.heightIn(max = 280.dp).verticalScroll(rememberScrollState()))
                }
            },
        confirmButton = {
            PrimaryButton(
                text =
                    downloading?.let { stringResource(R.string.update_progress, (it.progress * 100).toInt()) }
                        ?: stringResource(R.string.update_update),
                enabled = downloading == null,
                compact = true,
                onClick = { scope.launch { Updater.update(context, shown) } },
                modifier = Modifier.weight(1f),
            )
        },
        dismissButton = {
            SecondaryButton(
                text = stringResource(R.string.update_later),
                compact = true,
                onClick = { Updater.prompt.value = null },
                modifier = Modifier.weight(1f),
            )
        },
    )
}
