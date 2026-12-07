/**
 * The SYNC tab: the LAST SYNC widget with **Sync now**,
 * the REPOSITORY group (remote, sign-in, auto-sync) and a note about conflicts.
 *
 * Only vaults cloned from git (kept in Dotnote's storage) can sync (ARCHITECTURE §9.1). For a
 * folder picked on the phone the tab explains that and offers **Clone from git** instead.
 */
package org.kurodev.dotnote.ui.sync

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.kurodev.dotnote.R
import org.kurodev.dotnote.sync.SyncPhase
import org.kurodev.dotnote.ui.UiText
import org.kurodev.dotnote.ui.asString
import org.kurodev.dotnote.ui.dotline.DotlineIcons
import org.kurodev.dotnote.ui.dotline.KuSwitch
import org.kurodev.dotnote.ui.dotline.ListDivider
import org.kurodev.dotnote.ui.dotline.ListGroup
import org.kurodev.dotnote.ui.dotline.ListRow
import org.kurodev.dotnote.ui.dotline.ListRowChevron
import org.kurodev.dotnote.ui.dotline.MainTab
import org.kurodev.dotnote.ui.dotline.PrimaryButton
import org.kurodev.dotnote.ui.dotline.ScreenTitleAction
import org.kurodev.dotnote.ui.dotline.SectionLabel
import org.kurodev.dotnote.ui.dotline.TopBar
import org.kurodev.dotnote.ui.dotline.readableWidth
import org.kurodev.dotnote.ui.dotnoteViewModel
import org.kurodev.dotnote.ui.theme.Dotline
import org.kurodev.dotnote.ui.theme.DotnoteTheme

/** Git-Sync rows are 64 dp tall (mockup). */
private val SyncRowHeight = 64.dp

/** Screen entry: wires the ViewModel to [SyncContent] and shows the sign-in sheet. */
@Composable
fun SyncScreen(
    onCloneFromGit: () -> Unit,
    onBack: () -> Unit,
) {
    val viewModel =
        dotnoteViewModel { SyncViewModel(it.syncController, it.vaultStore, it.settingsStore, it.tokenStore) }
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    var signInOpen by rememberSaveable { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().background(Dotline.colors.bg).safeDrawingPadding()) {
        TopBar {
            ScreenTitleAction(DotlineIcons.Back, stringResource(R.string.sync_back), onBack)
            Text(stringResource(R.string.sync_title).uppercase(), style = Dotline.type.label, color = Dotline.colors.inkMuted)
        }
        SyncContent(
            ui = ui,
            onSyncNow = viewModel::syncNow,
            onSignIn = { signInOpen = true },
            onAutoSyncChange = viewModel::setAutoSync,
            onCloneFromGit = onCloneFromGit,
        )
    }
    if (signInOpen) {
        SignInSheet(
            username = viewModel.savedUsername,
            hasToken = ui.hasSignIn,
            onSave = { username, token ->
                viewModel.saveSignIn(username, token)
                signInOpen = false
            },
            onDismiss = { signInOpen = false },
        )
    }
}

@Composable
private fun SyncContent(
    ui: SyncUi,
    onSyncNow: () -> Unit,
    onSignIn: () -> Unit,
    onAutoSyncChange: (Boolean) -> Unit,
    onCloneFromGit: () -> Unit,
) {
    // On a tablet the title and widgets stay a readable width, centred.
    Column(Modifier.fillMaxSize().readableWidth()) {
        // Title and a line under it, like the other pushed screens (Clone, Move to, Trash).
        Column(
            Modifier.padding(start = Dotline.space.s4, end = Dotline.space.s4, top = Dotline.space.s3),
            verticalArrangement = Arrangement.spacedBy(Dotline.space.s1),
        ) {
            Text(stringResource(R.string.sync_screen_title), style = Dotline.type.title, color = Dotline.colors.ink)
            if (ui.loaded && ui.connected) {
                Text(stringResource(R.string.sync_conflict_note), style = Dotline.type.bodyS, color = Dotline.colors.inkMuted)
            }
        }
        if (!ui.loaded) return@Column
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(
                    start = Dotline.space.s4,
                    end = Dotline.space.s4,
                    top = Dotline.space.s4,
                    bottom = Dotline.space.s6,
                ),
            verticalArrangement = Arrangement.spacedBy(Dotline.space.s5),
        ) {
            if (ui.connected) {
                LastSyncWidget(ui, onSyncNow)
                Repository(ui, onSignIn, onAutoSyncChange)
            } else {
                NotSyncable(ui.vaultName, onCloneFromGit)
            }
        }
    }
}

/** The `surface` r28 widget: LAST SYNC, status, hero time, summary, error, **Sync now**. */
@Composable
private fun LastSyncWidget(
    ui: SyncUi,
    onSyncNow: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(Dotline.colors.surface, Dotline.radius.l)
            .padding(Dotline.space.s4),
        verticalArrangement = Arrangement.spacedBy(Dotline.space.s4),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.sync_last_sync).uppercase(),
                style = Dotline.type.label,
                color = Dotline.colors.inkMuted,
                modifier = Modifier.weight(1f),
            )
            StatusChip(ui.phase)
        }
        // One TalkBack sentence for the hero ("Last sync 2 min ago") instead of two fragments.
        val spoken = ui.hero.spoken.asString()
        Row(
            Modifier.semantics(mergeDescendants = true) {
                contentDescription = spoken
            },
            horizontalArrangement = Arrangement.spacedBy(Dotline.space.s2),
        ) {
            // alignByBaseline: the small unit sits on the same text line as the big number.
            // At weight 900 Doto's dots merge into bars for "--"; a lighter weight keeps them dots.
            val heroStyle =
                if (ui.hero.never) {
                    Dotline.type.dotXl.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Normal)
                } else {
                    Dotline.type.dotXl
                }
            Text(ui.hero.number, style = heroStyle, color = Dotline.colors.ink, modifier = Modifier.alignByBaseline())
            Text(
                ui.hero.unit
                    .asString()
                    .uppercase(),
                style = Dotline.type.data,
                color = Dotline.colors.inkMuted,
                modifier = Modifier.alignByBaseline(),
            )
        }
        if (ui.summary != null) Text(ui.summary.asString(), style = Dotline.type.data, color = Dotline.colors.inkMuted)
        if (ui.message != null) {
            Text(
                ui.message.asString(),
                style = Dotline.type.bodyS,
                color = if (ui.isError) Dotline.colors.accentText else Dotline.colors.ink,
                // Read out by TalkBack when it appears.
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        val syncing = ui.phase == SyncPhase.Syncing
        PrimaryButton(
            text = stringResource(if (syncing) R.string.sync_syncing else R.string.sync_sync_now),
            onClick = onSyncNow,
            icon = DotlineIcons.Sync,
            enabled = !syncing,
            compact = true,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** "✓ Up to date" in `positive`, "Sync failed" in `accentText`, otherwise muted. */
@Composable
private fun StatusChip(phase: SyncPhase) {
    val (text, color) =
        when (phase) {
            SyncPhase.UpToDate -> stringResource(R.string.sync_status_up_to_date) to Dotline.colors.positive
            SyncPhase.Syncing -> stringResource(R.string.sync_syncing) to Dotline.colors.inkMuted
            SyncPhase.Error -> stringResource(R.string.sync_status_failed) to Dotline.colors.accentText
            SyncPhase.Idle -> stringResource(R.string.sync_status_not_synced) to Dotline.colors.inkMuted
        }
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        val icon =
            when (phase) {
                SyncPhase.UpToDate -> DotlineIcons.Check
                SyncPhase.Error -> DotlineIcons.Warning
                else -> null
            }
        if (icon != null) Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
        Text(text, style = Dotline.type.data, color = color)
    }
}

/** The REPOSITORY group: remote, sign-in, auto-sync switch. */
@Composable
private fun Repository(
    ui: SyncUi,
    onSignIn: () -> Unit,
    onAutoSyncChange: (Boolean) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Dotline.space.s2)) {
        SectionLabel(stringResource(R.string.sync_repository), Modifier.padding(horizontal = Dotline.space.s1))
        ListGroup {
            ListRow(title = stringResource(R.string.sync_remote), subtitle = ui.remote, subtitleIsData = true, minHeight = SyncRowHeight)
            ListDivider()
            ListRow(
                title = stringResource(R.string.sync_sign_in),
                subtitle = stringResource(if (ui.hasSignIn) R.string.sync_access_token else R.string.sync_not_set),
                subtitleIsData = true,
                minHeight = SyncRowHeight,
                onClick = onSignIn,
                trailing = { ListRowChevron() },
            )
            ListDivider()
            // The whole row is the switch: it handles the tap, the switch only draws.
            ListRow(
                title = stringResource(R.string.sync_auto_sync),
                subtitle = stringResource(R.string.sync_auto_sync_subtitle),
                minHeight = SyncRowHeight,
                role = Role.Switch,
                onClick = { onAutoSyncChange(!ui.autoSync) },
                trailing = { KuSwitch(checked = ui.autoSync, onCheckedChange = null) },
            )
        }
    }
}

/** For a picked folder (or no vault): why it can't sync, and the way to get a synced vault. */
@Composable
private fun NotSyncable(
    vaultName: String?,
    onCloneFromGit: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(Dotline.colors.surface, Dotline.radius.l)
            .padding(Dotline.space.s4),
        verticalArrangement = Arrangement.spacedBy(Dotline.space.s4),
    ) {
        Icon(DotlineIcons.GitBranch, contentDescription = null, tint = Dotline.colors.ink, modifier = Modifier.size(Dotline.size.icon))
        Column(verticalArrangement = Arrangement.spacedBy(Dotline.space.s1)) {
            Text(
                if (vaultName == null) {
                    stringResource(R.string.sync_no_vault_open)
                } else {
                    stringResource(R.string.sync_vault_doesnt_sync, vaultName)
                },
                style = Dotline.type.title,
                color = Dotline.colors.ink,
            )
            Text(
                stringResource(R.string.sync_not_syncable_body),
                style = Dotline.type.body,
                color = Dotline.colors.inkMuted,
            )
        }
        PrimaryButton(
            stringResource(R.string.sync_clone_from_git),
            onClick = onCloneFromGit,
            icon = DotlineIcons.GitBranch,
            compact = true,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

// ---- Previews ----

private val previewUi =
    SyncUi(
        loaded = true,
        vaultName = "Notes",
        connected = true,
        phase = SyncPhase.UpToDate,
        hero = lastSyncHero(0, 2 * 60_000L),
        summary = UiText.raw("main · 3 files pushed · 0 pulled"),
        remote = "github.com/sofyan-rs/notes.git",
        autoSync = true,
        hasSignIn = true,
    )

@Composable
private fun PreviewContent(ui: SyncUi) {
    Column(Modifier.fillMaxSize().background(Dotline.colors.bg)) {
        SyncContent(ui = ui, onSyncNow = {}, onSignIn = {}, onAutoSyncChange = {}, onCloneFromGit = {})
    }
}

@Preview(name = "Dark", heightDp = 844, widthDp = 390)
@Composable
private fun SyncDarkPreview() {
    DotnoteTheme(dark = true) { PreviewContent(previewUi) }
}

@Preview(name = "Light", heightDp = 844, widthDp = 390)
@Composable
private fun SyncLightPreview() {
    DotnoteTheme(dark = false) { PreviewContent(previewUi) }
}

@Preview(name = "Error, dark", heightDp = 844, widthDp = 390)
@Composable
private fun SyncErrorPreview() {
    DotnoteTheme(dark = true) {
        PreviewContent(
            previewUi.copy(
                phase = SyncPhase.Error,
                message = UiText.raw("Git couldn't sign in to the remote. Check the user name and access token, then sync again."),
                isError = true,
            ),
        )
    }
}

@Preview(name = "Picked folder, light", heightDp = 844, widthDp = 390)
@Composable
private fun SyncNotSyncablePreview() {
    DotnoteTheme(dark = false) { PreviewContent(SyncUi(loaded = true, vaultName = "Personal")) }
}
