/**
 * The MORE tab: the vaults on this phone (the open one tagged ● OPEN), and
 * "Add a vault" (open a folder, clone from git). ⋮ opens the vault actions — also for
 * the open vault. Also holds the APPEARANCE settings (theme, language) and
 * an ABOUT section (version, about the app, open source licenses, report a bug).
 */
package org.kurodev.dotnote.ui.vaults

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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.kurodev.dotnote.BuildConfig
import org.kurodev.dotnote.R
import org.kurodev.dotnote.distribution.Distribution
import org.kurodev.dotnote.settings.SavedVault
import org.kurodev.dotnote.settings.StartMode
import org.kurodev.dotnote.settings.ThemeMode
import org.kurodev.dotnote.ui.asString
import org.kurodev.dotnote.ui.dotline.DotlineBottomSheet
import org.kurodev.dotnote.ui.dotline.DotlineIcons
import org.kurodev.dotnote.ui.dotline.ListDivider
import org.kurodev.dotnote.ui.dotline.ListGroup
import org.kurodev.dotnote.ui.dotline.ListRow
import org.kurodev.dotnote.ui.dotline.ListRowChevron
import org.kurodev.dotnote.ui.dotline.ListRowValue
import org.kurodev.dotnote.ui.dotline.MainTab
import org.kurodev.dotnote.ui.dotline.ScreenTitle
import org.kurodev.dotnote.ui.dotline.SectionLabel
import org.kurodev.dotnote.ui.dotline.SegmentOption
import org.kurodev.dotnote.ui.dotline.SegmentedControl
import org.kurodev.dotnote.ui.dotline.SheetHeader
import org.kurodev.dotnote.ui.dotline.readableWidth
import org.kurodev.dotnote.ui.dotnoteViewModel
import org.kurodev.dotnote.ui.navigation.LocalBottomNavSpace
import org.kurodev.dotnote.ui.navigation.MainTabs
import org.kurodev.dotnote.ui.theme.Dotline
import org.kurodev.dotnote.ui.welcome.OpenFolderFlow

/** What the vault screens can ask the app to show. */
class VaultNavigation(
    val onOpenFiles: () -> Unit,
    val onCloneFromGit: () -> Unit,
    val onSyncSettings: () -> Unit,
    /** Open the Trash screen. */
    val onTrash: () -> Unit,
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
    var licenses by remember { mutableStateOf(false) }
    var language by remember { mutableStateOf(false) }

    MainTabs {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                // On a tablet the rows stay a readable width, centred.
                .readableWidth(),
        ) {
            ScreenTitle(title = stringResource(R.string.vaults_title))
            Column(
                Modifier.padding(horizontal = Dotline.space.s4),
                verticalArrangement = Arrangement.spacedBy(Dotline.space.s2),
            ) {
                Text(
                    stringResource(R.string.vaults_intro),
                    style = Dotline.type.body,
                    color = Dotline.colors.inkMuted,
                )
                message?.let { Text(it.asString(), style = Dotline.type.bodyS, color = Dotline.colors.accentText) }
                SectionLabel(stringResource(R.string.vaults_on_this_phone), Modifier.padding(top = Dotline.space.s4))
                ListGroup {
                    vaults.forEachIndexed { index, item ->
                        if (index > 0) ListDivider()
                        ListRow(
                            title = item.vault.name,
                            subtitle = if (item.hasAccess) item.meta.asString() else stringResource(R.string.vaults_no_access),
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
                SectionLabel(stringResource(R.string.files_vault), Modifier.padding(top = Dotline.space.s4))
                ListGroup {
                    ListRow(
                        stringResource(R.string.vaults_open_a_folder),
                        leadingIcon = DotlineIcons.Folder,
                        onClick = { openFolder = true },
                        trailing = { ListRowChevron() },
                    )
                    ListDivider()
                    ListRow(
                        stringResource(R.string.vaults_clone_from_git),
                        leadingIcon = DotlineIcons.GitBranch,
                        onClick = navigation.onCloneFromGit,
                        trailing = { ListRowChevron() },
                    )
                    ListDivider()
                    ListRow(
                        stringResource(R.string.vaults_trash),
                        subtitle = stringResource(R.string.vaults_trash_subtitle),
                        leadingIcon = DotlineIcons.Trash,
                        onClick = navigation.onTrash,
                        trailing = { ListRowChevron() },
                    )
                }
                DailyNotesSection()
                // App-wide setting; lives here until there is a Settings screen.
                SectionLabel(stringResource(R.string.vaults_appearance), Modifier.padding(top = Dotline.space.s4))
                val themeNames =
                    ThemeMode.entries.map {
                        when (it) {
                            ThemeMode.System -> stringResource(R.string.vaults_theme_system)
                            ThemeMode.Light -> stringResource(R.string.vaults_theme_light)
                            ThemeMode.Dark -> stringResource(R.string.vaults_theme_dark)
                        }
                    }
                SegmentedControl(
                    options = themeNames.map { SegmentOption(it.uppercase()) },
                    selectedIndex = theme.ordinal,
                    onSelect = { viewModel.setTheme(ThemeMode.entries[it]) },
                )
                ListGroup(Modifier.padding(top = Dotline.space.s1)) {
                    LanguageRow(onClick = { language = true })
                }
                SectionLabel(stringResource(R.string.vaults_start_mode), Modifier.padding(top = Dotline.space.s4))
                val startMode by viewModel.startMode.collectAsStateWithLifecycle()
                val startNames =
                    StartMode.entries.map {
                        when (it) {
                            StartMode.Last -> stringResource(R.string.vaults_start_last)
                            StartMode.Live -> stringResource(R.string.editor_mode_live)
                            StartMode.Source -> stringResource(R.string.editor_mode_source)
                            StartMode.Preview -> stringResource(R.string.editor_mode_preview)
                        }
                    }
                SegmentedControl(
                    options = startNames.map { SegmentOption(it.uppercase()) },
                    selectedIndex = startMode.ordinal,
                    onSelect = { viewModel.setStartMode(StartMode.entries[it]) },
                )
                SectionLabel(stringResource(R.string.vaults_about), Modifier.padding(top = Dotline.space.s4))
                ListGroup {
                    // "Check for updates" (GitHub build) or just the version (Play build).
                    Distribution.VersionRow()
                    ListDivider()
                    ListRow(
                        stringResource(R.string.vaults_about_app),
                        subtitle = stringResource(R.string.vaults_about_app_subtitle),
                        leadingIcon = DotlineIcons.Info,
                        onClick = { about = true },
                        trailing = { ListRowChevron() },
                    )
                    ListDivider()
                    ListRow(
                        stringResource(R.string.vaults_licenses),
                        subtitle = stringResource(R.string.vaults_licenses_subtitle),
                        leadingIcon = DotlineIcons.Code,
                        onClick = { licenses = true },
                        trailing = { ListRowChevron() },
                    )
                    ListDivider()
                    ListRow(
                        stringResource(R.string.vaults_report_bug),
                        subtitle = stringResource(R.string.vaults_report_bug_subtitle),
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

    if (licenses) {
        LicensesSheet(onDismiss = { licenses = false })
    }

    if (language) {
        LanguageSheet(onDismiss = { language = false })
    }

    if (about) {
        DotlineBottomSheet(onDismissRequest = { about = false }) {
            SheetHeader(
                icon = DotlineIcons.Info,
                title = "Dotnote",
                subtitle = stringResource(R.string.vaults_version, BuildConfig.VERSION_NAME),
            )
            Text(
                stringResource(R.string.vaults_about_body),
                style = Dotline.type.body,
                color = Dotline.colors.inkMuted,
                modifier = Modifier.padding(horizontal = Dotline.space.s1),
            )
            ListGroup(inSheet = true) {
                ListRow(
                    stringResource(R.string.vaults_author_website),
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
                        stringResource(R.string.vaults_give_support),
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
private const val ISSUES_URL = "https://github.com/sofyan-rs/dotnote-android/issues"

/** "● OPEN" on the vault that's open now. */
@Composable
private fun OpenTag() {
    // Paired with the word OPEN, so the colour is never the only signal.
    Text(stringResource(R.string.vaults_open_tag).uppercase(), style = Dotline.type.label, color = Dotline.colors.positive)
}
