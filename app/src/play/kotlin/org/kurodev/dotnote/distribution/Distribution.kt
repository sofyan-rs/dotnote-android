/**
 * What differs between the builds we ship: this is the `play` flavor (Google Play). Updates come
 * from Play, through its own in-app updates (no APK downloads, no REQUEST_INSTALL_PACKAGES), and
 * there is no link to outside payments. The `github` flavor has the same object in src/github.
 */
package org.kurodev.dotnote.distribution

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.kurodev.dotnote.BuildConfig
import org.kurodev.dotnote.R
import org.kurodev.dotnote.ui.dotline.DotlineIcons
import org.kurodev.dotnote.ui.dotline.ListRow
import org.kurodev.dotnote.ui.dotline.ListRowChevron
import org.kurodev.dotnote.ui.dotline.ListRowValue
import org.kurodev.dotnote.ui.theme.Dotline
import org.kurodev.dotnote.update.PlayUpdate
import org.kurodev.dotnote.update.PlayUpdater
import org.kurodev.dotnote.update.UpdateToast
import org.kurodev.dotnote.update.rememberApplyUpdate

object Distribution {
    /** No support link on Play (Payments policy). */
    val supportUrl: String? = null

    /** Runs once in the app's root: asks Play for a newer version; the toast shows only if one exists. */
    @Composable
    fun StartupEffects() {
        val context = LocalContext.current
        LaunchedEffect(Unit) { PlayUpdater.checkOnStart(context) }
        UpdateToast()
    }

    /** The first row of ABOUT on the More tab: "Check for updates" with the version. */
    @Composable
    fun VersionRow() {
        val context = LocalContext.current
        val update by PlayUpdater.state.collectAsStateWithLifecycle()
        val apply = rememberApplyUpdate()
        ListRow(
            stringResource(R.string.distribution_check_for_updates),
            subtitle =
                stringResource(
                    when (update) {
                        PlayUpdate.Idle -> R.string.distribution_updates_from_play
                        PlayUpdate.Checking -> R.string.distribution_checking
                        PlayUpdate.UpToDate -> R.string.distribution_up_to_date
                        PlayUpdate.Available -> R.string.update_available
                        PlayUpdate.Downloading -> R.string.update_downloading
                        PlayUpdate.Ready -> R.string.update_ready
                        PlayUpdate.Failed -> R.string.update_check_failed
                    },
                ),
            leadingIcon = DotlineIcons.Refresh,
            onClick = {
                when (update) {
                    PlayUpdate.Available, PlayUpdate.Ready -> apply(update)
                    PlayUpdate.Checking, PlayUpdate.Downloading -> Unit
                    else -> PlayUpdater.check(context)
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
