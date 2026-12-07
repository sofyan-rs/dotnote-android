/**
 * What differs between the builds we ship: this is the `github` flavor (APKs on GitHub Releases).
 * It updates itself from the releases and links to Ko-fi. The `play` flavor has the same object in
 * src/play, without either: Play Store policy forbids self-updates and outside payment links.
 */
package org.kurodev.dotnote.distribution

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import org.kurodev.dotnote.BuildConfig
import org.kurodev.dotnote.R
import org.kurodev.dotnote.ui.asString
import org.kurodev.dotnote.ui.dotline.DotlineIcons
import org.kurodev.dotnote.ui.dotline.ListRow
import org.kurodev.dotnote.ui.dotline.ListRowChevron
import org.kurodev.dotnote.ui.dotline.ListRowValue
import org.kurodev.dotnote.ui.theme.Dotline
import org.kurodev.dotnote.update.UpdateDialog
import org.kurodev.dotnote.update.UpdateState
import org.kurodev.dotnote.update.Updater

object Distribution {
    /** Where people can support the author; `null` hides the row. */
    val supportUrl: String? = "https://ko-fi.com/kurodev"

    /** Runs once in the app's root: looks for a newer GitHub release; the dialog opens only if one exists. */
    @Composable
    fun StartupEffects() {
        val context = LocalContext.current
        LaunchedEffect(Unit) { Updater.checkOnStart(context) }
        UpdateDialog()
    }

    /** The first row of ABOUT on the More tab: "Check for updates" with the version. */
    @Composable
    fun VersionRow() {
        val context = LocalContext.current
        val scope = rememberCoroutineScope()
        val update by Updater.state.collectAsStateWithLifecycle()
        ListRow(
            stringResource(R.string.distribution_check_for_updates),
            subtitle =
                when (val u = update) {
                    UpdateState.Idle -> null
                    UpdateState.Checking -> stringResource(R.string.distribution_checking)
                    UpdateState.UpToDate -> stringResource(R.string.distribution_up_to_date)
                    is UpdateState.Available -> stringResource(R.string.distribution_update_available, u.release.version)
                    is UpdateState.Downloading ->
                        stringResource(R.string.distribution_downloading, u.release.version, (u.progress * 100).toInt())
                    is UpdateState.Failed -> u.message.asString()
                },
            leadingIcon = DotlineIcons.Refresh,
            onClick = {
                when (val u = update) {
                    is UpdateState.Available -> Updater.prompt.value = u.release
                    else -> scope.launch { Updater.check(context, prompt = true) }
                }
            },
            trailing = {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(Dotline.space.s3),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ListRowValue("v${BuildConfig.VERSION_NAME}")
                    ListRowChevron()
                }
            },
        )
    }
}
