/**
 * The MORE tab: the vaults on this phone (the open one tagged ● OPEN), and
 * "Add a vault" (open a folder, clone from git). ⋮ opens the vault actions — also for
 * the open vault. Also holds the THEME setting and
 * an ABOUT section (updates, about the app, report a bug).
 */
package com.dotnote.ui.vaults

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dotnote.BuildConfig
import com.dotnote.distribution.Distribution
import com.dotnote.settings.SavedVault
import com.dotnote.settings.ThemeMode
import com.dotnote.ui.dotline.DotlineBottomSheet
import com.dotnote.ui.dotline.DotlineIcons
import com.dotnote.ui.dotline.ListDivider
import com.dotnote.ui.dotline.ListGroup
import com.dotnote.ui.dotline.ListRow
import com.dotnote.ui.dotline.ListRowChevron
import com.dotnote.ui.dotline.ListRowValue
import com.dotnote.ui.dotline.MainTab
import com.dotnote.ui.dotline.ScreenTitle
import com.dotnote.ui.dotline.SectionLabel
import com.dotnote.ui.dotline.SegmentOption
import com.dotnote.ui.dotline.SegmentedControl
import com.dotnote.ui.dotline.SheetHeader
import com.dotnote.ui.dotnoteViewModel
import com.dotnote.ui.navigation.LocalBottomNavSpace
import com.dotnote.ui.navigation.MainTabs
import com.dotnote.ui.theme.Dotline
import com.dotnote.ui.welcome.OpenFolderFlow

/** What the vault screens can ask the app to show. */
class VaultNavigation(
    val onOpenFiles: () -> Unit,
    val onCloneFromGit: () -> Unit,
    val onSyncSettings: () -> Unit,
    /** Set or change the notes password of the open vault. */
    val onNotesPassword: (hasPassword: Boolean) -> Unit,
    /** No vault is left after removing one: back to the welcome screen. */
    val onNoVaultLeft: () -> Unit,
)

@Composable
fun VaultsScreen(navigation: VaultNavigation) {
    val viewModel = dotnoteViewModel { VaultsViewModel(it) }
    val vaults by viewModel.vaults.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val theme by viewModel.theme.collectAsStateWithLifecycle()
    var actionsFor by remember { mutableStateOf<SavedVault?>(null) }
    var openFolder by remember { mutableStateOf(false) }
    val uriHandler = LocalUriHandler.current
    var about by remember { mutableStateOf(false) }

    MainTabs {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
        ) {
            ScreenTitle(title = "MORE")
            Column(
                Modifier.padding(horizontal = Dotline.space.s4),
                verticalArrangement = Arrangement.spacedBy(Dotline.space.s2),
            ) {
                Text(
                    "A vault is any folder of markdown files. Your notes stay plain .md files on this phone.",
                    style = Dotline.type.body,
                    color = Dotline.colors.inkMuted,
                )
                if (message != null) Text(message.orEmpty(), style = Dotline.type.bodyS, color = Dotline.colors.accentText)
                SectionLabel("ON THIS PHONE", Modifier.padding(top = Dotline.space.s4))
                ListGroup {
                    vaults.forEachIndexed { index, item ->
                        if (index > 0) ListDivider()
                        ListRow(
                            title = item.vault.name,
                            subtitle = if (item.hasAccess) item.meta else "No access · tap to fix",
                            subtitleIsData = true,
                            leadingIcon = DotlineIcons.Vault,
                            minHeight = 72.dp,
                            onClick = {
                                if (viewModel.open(item.vault)) navigation.onOpenFiles() else openFolder = true
                            },
                            onMoreClick = { actionsFor = item.vault },
                            trailing = if (item.isOpen) ({ OpenTag() }) else null,
                        )
                    }
                }
                SectionLabel("ADD A VAULT", Modifier.padding(top = Dotline.space.s4))
                ListGroup {
                    ListRow(
                        "Open a folder",
                        leadingIcon = DotlineIcons.Folder,
                        onClick = { openFolder = true },
                        trailing = { ListRowChevron() },
                    )
                    ListDivider()
                    ListRow(
                        "Clone from git",
                        leadingIcon = DotlineIcons.GitBranch,
                        onClick = navigation.onCloneFromGit,
                        trailing = { ListRowChevron() },
                    )
                }
                // App-wide setting; lives here until there is a Settings screen.
                SectionLabel("THEME", Modifier.padding(top = Dotline.space.s4))
                SegmentedControl(
                    options = ThemeMode.entries.map { SegmentOption(it.name.uppercase()) },
                    selectedIndex = theme.ordinal,
                    onSelect = { viewModel.setTheme(ThemeMode.entries[it]) },
                )
                SectionLabel("ABOUT", Modifier.padding(top = Dotline.space.s4))
                ListGroup {
                    // "Check for updates" (GitHub build) or just the version (Play build).
                    Distribution.VersionRow()
                    ListDivider()
                    ListRow(
                        "About the app",
                        subtitle = "Developer and website",
                        leadingIcon = DotlineIcons.Info,
                        onClick = { about = true },
                        trailing = { ListRowChevron() },
                    )
                    ListDivider()
                    ListRow(
                        "Report a bug or suggestion",
                        subtitle = "Opens GitHub Issues",
                        leadingIcon = DotlineIcons.Bug,
                        onClick = { uriHandler.openUri(ISSUES_URL) },
                        trailing = { ListRowChevron() },
                    )
                }
                // Lets the last section scroll above the floating nav.
                Spacer(Modifier.height(Dotline.space.s5 + LocalBottomNavSpace.current))
            }
        }
    }

    if (about) {
        DotlineBottomSheet(onDismissRequest = { about = false }) {
            SheetHeader(icon = DotlineIcons.Info, title = "Dotnote", subtitle = "Version ${BuildConfig.VERSION_NAME}")
            Text(
                "This app is developed by Kurodev with Kotlin.",
                style = Dotline.type.body,
                color = Dotline.colors.inkMuted,
                modifier = Modifier.padding(horizontal = Dotline.space.s1),
            )
            ListGroup(inSheet = true) {
                ListRow(
                    "Kurodev website",
                    subtitle = "kurodev.org",
                    subtitleIsData = true,
                    leadingIcon = DotlineIcons.Globe,
                    inSheet = true,
                    // Opens the site in the browser.
                    onClick = { uriHandler.openUri(AUTHOR_URL) },
                    trailing = { ListRowChevron() },
                )
                // Not in the Play build (Payments policy).
                Distribution.supportUrl?.let { supportUrl ->
                    ListDivider()
                    ListRow(
                        "Give support",
                        subtitle = supportUrl.removePrefix("https://"),
                        subtitleIsData = true,
                        leadingIcon = DotlineIcons.Heart,
                        inSheet = true,
                        onClick = { uriHandler.openUri(supportUrl) },
                        trailing = { ListRowChevron() },
                    )
                }
            }
        }
    }

    actionsFor?.let { vault ->
        VaultActionsSheet(
            vault = vault,
            item = vaults.firstOrNull { it.vault.id == vault.id },
            viewModel = viewModel,
            navigation = navigation,
            onDismiss = { actionsFor = null },
        )
    }
    OpenFolderFlow(
        open = openFolder,
        lostAccessTo = null,
        onDismiss = {
            openFolder = false
            viewModel.clearMessage()
        },
        onVaultOpened = navigation.onOpenFiles,
    )
}

/** The author's website, linked from the ABOUT section. */
private const val AUTHOR_URL = "https://kurodev.org/"

/** Where bugs and suggestions go. */
private const val ISSUES_URL = "https://github.com/sofyan-rs/dotnote/issues"

/** "● OPEN" on the vault that's open now. */
@Composable
private fun OpenTag() {
    // Paired with the word OPEN, so the colour is never the only signal.
    Text("● OPEN", style = Dotline.type.label, color = Dotline.colors.positive)
}
