/**
 * The only Activity. It draws edge to edge and hosts the Compose UI.
 */
package org.kurodev.dotnote

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.widget.Toast
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.util.Consumer
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.kurodev.dotnote.capture.CaptureIntent
import org.kurodev.dotnote.distribution.Distribution
import org.kurodev.dotnote.settings.ThemeMode
import org.kurodev.dotnote.ui.dotnoteViewModel
import org.kurodev.dotnote.ui.navigation.AppViewModel
import org.kurodev.dotnote.ui.navigation.DotnoteNavHost
import org.kurodev.dotnote.ui.navigation.StartScreen
import org.kurodev.dotnote.ui.theme.Dotline
import org.kurodev.dotnote.ui.theme.DotnoteTheme
import org.kurodev.dotnote.widget.OpenNoteIntent

// FragmentActivity (a ComponentActivity with fragment support) because the fingerprint dialog
// (androidx.biometric BiometricPrompt) is shown through a fragment.
class MainActivity : FragmentActivity() {
    /** Before Android 13, the app's own language (AppLocale) is applied here. */
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLocale.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Transparent system bars; their icons turn dark or light with the system theme.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        setContent {
            val appViewModel = dotnoteViewModel { AppViewModel(it) }
            // A widget tap carries a note to open; "New note", "Today" and shares make one. At launch, or
            // later while running.
            DisposableEffect(Unit) {
                handleIntent(appViewModel, intent)
                val listener = Consumer<Intent> { handleIntent(appViewModel, it) }
                addOnNewIntentListener(listener)
                onDispose { removeOnNewIntentListener(listener) }
            }
            val context = LocalContext.current
            LaunchedEffect(appViewModel) {
                appViewModel.messages.collect { Toast.makeText(context, it.resolve(context.resources), Toast.LENGTH_SHORT).show() }
            }
            val theme by appViewModel.theme.collectAsStateWithLifecycle()
            val start by appViewModel.start.collectAsStateWithLifecycle()
            val dark =
                when (theme) {
                    ThemeMode.System -> isSystemInDarkTheme()
                    ThemeMode.Light -> false
                    ThemeMode.Dark -> true
                }
            // Status and navigation bar icons follow the app's theme (it can differ from the phone's).
            DisposableEffect(dark) {
                val style =
                    if (dark) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                onDispose {}
            }
            DotnoteTheme(dark = dark) {
                // Settings load in a few milliseconds; show the plain background until then.
                if (start == StartScreen.Loading) {
                    Box(Modifier.fillMaxSize().background(Dotline.colors.bg))
                } else {
                    val noteRequest by appViewModel.noteRequest.collectAsStateWithLifecycle()
                    DotnoteNavHost(
                        start,
                        noteRequest,
                        onNoteRequestHandled = appViewModel::noteRequestHandled,
                        onDailyNote = appViewModel::openDailyNote,
                    )
                }
                // GitHub build: looks for a newer release once per launch. Play build: nothing.
                Distribution.StartupEffects()
            }
        }
    }

    private fun handleIntent(
        appViewModel: AppViewModel,
        intent: Intent,
    ) {
        OpenNoteIntent.parse(intent)?.let { (vaultId, path) ->
            OpenNoteIntent.consume(intent)
            appViewModel.openNote(vaultId, path)
            return
        }
        if (intent.action == CaptureIntent.ACTION_DAILY_NOTE) {
            CaptureIntent.consume(intent)
            appViewModel.openDailyNote()
            return
        }
        val request = CaptureIntent.parse(intent) ?: return
        CaptureIntent.consume(intent)
        appViewModel.capture { CaptureIntent.read(contentResolver, request) }
    }
}
