/** The update toast: "Update available" with UPDATE, and "Update ready" with RESTART once downloaded. */
package org.kurodev.dotnote.update

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.kurodev.dotnote.R
import org.kurodev.dotnote.ui.dotline.DotlineIcons
import org.kurodev.dotnote.ui.dotline.DotlineSnackbarHost
import org.kurodev.dotnote.ui.dotline.readableWidth
import org.kurodev.dotnote.ui.theme.Dotline

/** What the toast's button and the version row do: Play's dialog, or the restart. */
@Composable
fun rememberApplyUpdate(): (PlayUpdate) -> Unit {
    val context = LocalContext.current
    // The answer needs no handling: after a yes the download reports to PlayUpdater.state.
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) {}
    return remember(context, launcher) {
        { update ->
            when (update) {
                PlayUpdate.Available -> PlayUpdater.start(context, launcher)
                PlayUpdate.Ready -> PlayUpdater.install(context)
                else -> Unit
            }
        }
    }
}

/** Shown for about ten seconds, over any screen; the More tab keeps offering the update after that. */
@Composable
fun UpdateToast() {
    val state by PlayUpdater.state.collectAsStateWithLifecycle()
    val apply = rememberApplyUpdate()
    val host = remember { SnackbarHostState() }
    val available = stringResource(R.string.update_available)
    val update = stringResource(R.string.update_update)
    val ready = stringResource(R.string.update_ready)
    val restart = stringResource(R.string.update_restart)
    LaunchedEffect(state) {
        val (message, action) =
            when (state) {
                PlayUpdate.Available -> available to update
                PlayUpdate.Ready -> ready to restart
                else -> return@LaunchedEffect
            }
        if (host.showSnackbar(message, action, duration = SnackbarDuration.Long) == SnackbarResult.ActionPerformed) apply(state)
    }
    // The empty part of the box takes no touches. The margin clears the bottom nav and the editor's toolbar.
    Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing), contentAlignment = Alignment.BottomCenter) {
        DotlineSnackbarHost(
            host,
            modifier = Modifier.readableWidth(),
            icon = DotlineIcons.Refresh,
            bottomMargin = Dotline.size.tabBarHeight + Dotline.space.s6,
        )
    }
}
