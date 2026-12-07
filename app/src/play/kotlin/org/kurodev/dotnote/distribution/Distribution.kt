/**
 * What differs between the builds we ship: this is the `play` flavor (Google Play). The Play
 * Store updates the app, so there is no self-updater (and no REQUEST_INSTALL_PACKAGES), and no
 * link to outside payments. The `github` flavor has the same object in src/github.
 */
package org.kurodev.dotnote.distribution

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import org.kurodev.dotnote.BuildConfig
import org.kurodev.dotnote.R
import org.kurodev.dotnote.ui.dotline.DotlineIcons
import org.kurodev.dotnote.ui.dotline.ListRow
import org.kurodev.dotnote.ui.dotline.ListRowValue

object Distribution {
    /** No support link on Play (Payments policy). */
    val supportUrl: String? = null

    /** Nothing to do at launch: updates come from the Play Store. */
    @Composable
    fun StartupEffects() = Unit

    /** The first row of ABOUT on the More tab: just the version. */
    @Composable
    fun VersionRow() {
        ListRow(
            stringResource(R.string.distribution_version),
            subtitle = stringResource(R.string.distribution_updates_from_play),
            leadingIcon = DotlineIcons.Refresh,
            trailing = { ListRowValue("v${BuildConfig.VERSION_NAME}") },
        )
    }
}
