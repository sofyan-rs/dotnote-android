/**
 * Updates from Google Play, inside the app (Play In-App Updates, the flexible flow): Play asks,
 * downloads in the background while the app is used, and installs when the user restarts.
 *
 * Only a copy installed by Play gets this. For any other (adb, a debug build) Play answers with an
 * error, which counts as "couldn't check".
 */
package org.kurodev.dotnote.update

import android.content.Context
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import com.google.android.play.core.appupdate.AppUpdateInfo
import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.InstallStatus
import com.google.android.play.core.install.model.UpdateAvailability
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class PlayUpdate {
    /** Not checked yet, or the quiet check at launch failed. */
    Idle,
    Checking,
    UpToDate,
    Available,
    Downloading,

    /** Downloaded; restarting the app installs it. */
    Ready,
    Failed,
}

/** What Play's answer means for us. */
internal fun playUpdateOf(
    @InstallStatus installStatus: Int,
    @UpdateAvailability availability: Int,
    flexibleAllowed: Boolean,
): PlayUpdate =
    when (installStatus) {
        InstallStatus.DOWNLOADED -> PlayUpdate.Ready
        InstallStatus.PENDING, InstallStatus.DOWNLOADING, InstallStatus.INSTALLING -> PlayUpdate.Downloading
        else ->
            if (availability == UpdateAvailability.UPDATE_AVAILABLE && flexibleAllowed) PlayUpdate.Available else PlayUpdate.UpToDate
    }

/** One per process. Play calls back on the main thread, so nothing here needs a lock. */
object PlayUpdater {
    private val _state = MutableStateFlow(PlayUpdate.Idle)
    val state: StateFlow<PlayUpdate> = _state.asStateFlow()

    private var manager: AppUpdateManager? = null
    private var checkedOnStart = false

    /** Once per process, quietly: a failure (offline, not installed by Play) shows nothing. */
    fun checkOnStart(context: Context) {
        if (checkedOnStart) return
        checkedOnStart = true
        check(context, onFailure = PlayUpdate.Idle)
    }

    fun check(
        context: Context,
        onFailure: PlayUpdate = PlayUpdate.Failed,
    ) {
        if (_state.value == PlayUpdate.Checking) return
        _state.value = PlayUpdate.Checking
        manager(context)
            .appUpdateInfo
            .addOnSuccessListener { _state.value = it.toPlayUpdate() }
            .addOnFailureListener { _state.value = onFailure }
    }

    /** Shows Play's own "Update?" dialog through [launcher]. After a no, the update stays available. */
    fun start(
        context: Context,
        launcher: ActivityResultLauncher<IntentSenderRequest>,
    ) {
        val manager = manager(context)
        // Asked anew: Play accepts one AppUpdateInfo for one dialog only.
        manager.appUpdateInfo
            .addOnSuccessListener { info ->
                val now = info.toPlayUpdate()
                _state.value = now
                if (now == PlayUpdate.Available) {
                    manager.startUpdateFlowForResult(info, launcher, AppUpdateOptions.defaultOptions(AppUpdateType.FLEXIBLE))
                }
            }.addOnFailureListener { _state.value = PlayUpdate.Failed }
    }

    /** Installs the downloaded update; Play restarts the app. */
    fun install(context: Context) {
        manager(context).completeUpdate().addOnFailureListener { _state.value = PlayUpdate.Failed }
    }

    private fun manager(context: Context): AppUpdateManager =
        manager ?: AppUpdateManagerFactory.create(context.applicationContext).also { created ->
            manager = created
            // Never unregistered: it lives as long as the process, like this object.
            created.registerListener { install ->
                when (install.installStatus()) {
                    InstallStatus.PENDING, InstallStatus.DOWNLOADING -> _state.value = PlayUpdate.Downloading
                    InstallStatus.DOWNLOADED -> _state.value = PlayUpdate.Ready
                    InstallStatus.CANCELED -> _state.value = PlayUpdate.Available
                    InstallStatus.FAILED -> _state.value = PlayUpdate.Failed
                    else -> Unit
                }
            }
        }

    private fun AppUpdateInfo.toPlayUpdate() =
        playUpdateOf(installStatus(), updateAvailability(), isUpdateTypeAllowed(AppUpdateType.FLEXIBLE))
}
