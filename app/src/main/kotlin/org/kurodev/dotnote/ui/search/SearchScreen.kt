/**
 * The search screen: the quick switcher, search in note text, and "no results".
 *
 * The field is focused when the screen opens. With an empty query it shows RECENT notes as chips;
 * while typing it lists matching note NAMES (top result highlighted, opened by the keyboard's Go
 * key), then IN NOTES: notes whose text has every word, with a snippet; and a "Create note
 * “query”" row.
 */
package org.kurodev.dotnote.ui.search

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import org.kurodev.dotnote.R
import org.kurodev.dotnote.core.NoteNames
import org.kurodev.dotnote.core.Paths
import org.kurodev.dotnote.core.VaultPath
import org.kurodev.dotnote.ui.dotline.DotArt
import org.kurodev.dotnote.ui.dotline.DotArtPatterns
import org.kurodev.dotnote.ui.dotline.DotlineIcons
import org.kurodev.dotnote.ui.dotline.DotlineTextField
import org.kurodev.dotnote.ui.dotline.DotlineTextFieldStatus
import org.kurodev.dotnote.ui.dotline.ListDivider
import org.kurodev.dotnote.ui.dotline.ListGroup
import org.kurodev.dotnote.ui.dotline.ListRow
import org.kurodev.dotnote.ui.dotline.PrimaryButton
import org.kurodev.dotnote.ui.dotline.ScreenTitle
import org.kurodev.dotnote.ui.dotline.ScreenTitleAction
import org.kurodev.dotnote.ui.dotline.SectionLabel
import org.kurodev.dotnote.ui.dotnoteViewModel
import org.kurodev.dotnote.ui.theme.Dotline
import org.kurodev.dotnote.ui.theme.DotnoteTheme

@Composable
fun SearchScreen(
    onOpenNote: (VaultPath) -> Unit,
    onBack: () -> Unit,
    /** Open a note with its text from start until end selected (a hit in the note's text). */
    onOpenNoteAt: (VaultPath, Int, Int) -> Unit = { path, _, _ -> onOpenNote(path) },
) {
    val viewModel = dotnoteViewModel { SearchViewModel(it.vaultStore) }
    // Collecting the vault state recomposes the results when the vault changes.
    val vaultState by viewModel.state.collectAsStateWithLifecycle()
    val query = rememberTextFieldState()
    val focus = remember { FocusRequester() }
    val text = query.text.toString()
    val matches = remember(text, vaultState.root) { viewModel.matches(text) }
    // Text search reads files, so it waits until typing pauses; from 2 characters (1 matches most notes).
    var contents by remember { mutableStateOf(emptyList<ContentMatch>()) }
    var searching by remember { mutableStateOf(false) }
    LaunchedEffect(text, vaultState.root) {
        if (text.trim().length < MIN_TEXT_QUERY) {
            contents = emptyList()
            searching = false
            return@LaunchedEffect
        }
        searching = true
        delay(TEXT_SEARCH_DELAY_MILLIS)
        contents = viewModel.contentMatches(text, except = matches.map { it.path }.toSet())
        searching = false
    }
    val recent = remember(vaultState.openNotes) { viewModel.recent() }

    val open = { path: VaultPath ->
        viewModel.openNote(path)
        onOpenNote(path)
    }
    val create = { viewModel.createNote(text.trim()) { onOpenNote(it) } }
    // A text hit opens with the found word selected.
    val openHit = { content: ContentMatch ->
        viewModel.openNote(content.path)
        onOpenNoteAt(content.path, content.offset, content.offset + content.length)
    }
    // The keyboard's Go key: the top name match, else the top text match.
    val openTop = {
        val name = matches.firstOrNull()
        val hit = contents.firstOrNull()
        if (name != null) {
            open(name.path)
        } else if (hit != null) {
            openHit(hit)
        }
    }

    LaunchedEffect(Unit) { focus.requestFocus() }

    // A screen of its own (from the Files header), not a tab: no bottom nav to leave room for.
    Box(Modifier.fillMaxSize().background(Dotline.colors.bg).safeDrawingPadding()) {
        Column(Modifier.fillMaxSize()) {
            ScreenTitle(
                title = stringResource(R.string.files_search_title),
                actions = { ScreenTitleAction(DotlineIcons.Close, stringResource(R.string.files_cancel), onBack) },
            )
            DotlineTextField(
                state = query,
                label = null,
                placeholder = stringResource(R.string.files_search_text_placeholder),
                leadingIcon = DotlineIcons.Search,
                trailing = { if (text.isNotBlank()) DotlineTextFieldStatus(text = (matches.size + contents.size).toString()) },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                // "Go" on the keyboard opens the top result.
                onKeyboardAction = { openTop() },
                textFieldModifier = Modifier.focusRequester(focus),
                modifier =
                    Modifier.padding(
                        start = Dotline.space.s4,
                        end = Dotline.space.s4,
                        top = Dotline.space.s2,
                        bottom = Dotline.space.s3,
                    ),
            )
            when {
                text.isBlank() -> RecentNotes(recent, onOpen = open)
                matches.isEmpty() && contents.isEmpty() -> if (!searching) NoResults(text.trim(), onCreate = create)
                else -> Results(text.trim(), matches, contents, onOpen = open, onOpenHit = openHit, onCreate = create)
            }
        }
    }
}

@Composable
private fun Results(
    query: String,
    matches: List<SearchMatch>,
    contents: List<ContentMatch>,
    onOpen: (VaultPath) -> Unit,
    onOpenHit: (ContentMatch) -> Unit,
    onCreate: () -> Unit,
) {
    LazyColumn(
        // The search field has 12 dp under it already, so the list starts 8 dp lower, not 16.
        contentPadding =
            PaddingValues(start = Dotline.space.s4, end = Dotline.space.s4, top = Dotline.space.s2, bottom = Dotline.space.s4),
        verticalArrangement = Arrangement.spacedBy(Dotline.space.s2),
    ) {
        if (matches.isNotEmpty()) {
            item { SectionLabel(stringResource(R.string.files_search_names)) }
            item {
                ListGroup {
                    matches.forEachIndexed { index, match ->
                        if (index > 0) ListDivider()
                        MatchRow(match, highlighted = index == 0, onClick = { onOpen(match.path) })
                    }
                }
            }
        }
        if (contents.isNotEmpty()) {
            item {
                SectionLabel(
                    stringResource(R.string.files_search_in_notes, contents.size),
                    Modifier.padding(top = if (matches.isEmpty()) 0.dp else Dotline.space.s3),
                )
            }
            item {
                ListGroup {
                    contents.forEachIndexed { index, content ->
                        if (index > 0) ListDivider()
                        // With no name match, the top text match is the one Go opens.
                        ContentRow(content, highlighted = matches.isEmpty() && index == 0, onClick = { onOpenHit(content) })
                    }
                }
            }
        }
        item {
            ListGroup(Modifier.padding(top = Dotline.space.s3)) {
                ListRow(
                    title = stringResource(R.string.files_create_note_named, query),
                    leadingIcon = DotlineIcons.Plus,
                    onClick = onCreate,
                )
            }
        }
    }
}

/** A note with the query in its text: its title, the snippet with the words in ink semibold, its folder. */
@Composable
private fun ContentRow(
    content: ContentMatch,
    highlighted: Boolean,
    onClick: () -> Unit,
) {
    val colors = Dotline.colors
    val snippet =
        buildAnnotatedString {
            append(content.snippet)
            for ((start, end) in content.highlights) {
                addStyle(SpanStyle(color = colors.ink, fontWeight = FontWeight.SemiBold), start, end)
            }
        }
    Row(
        Modifier
            .fillMaxWidth()
            .background(if (highlighted) colors.surfaceRaised else androidx.compose.ui.graphics.Color.Transparent)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = Dotline.space.s4, vertical = Dotline.space.s3),
        horizontalArrangement = Arrangement.spacedBy(Dotline.space.s3),
    ) {
        Icon(DotlineIcons.Note, contentDescription = null, tint = colors.inkMuted, modifier = Modifier.padding(top = 2.dp).size(22.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                content.title,
                style = Dotline.type.headline.copy(fontWeight = FontWeight.Normal),
                color = colors.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(snippet, style = Dotline.type.bodyS, color = colors.inkMuted, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(content.folder, style = Dotline.type.data, color = colors.inkFaint, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Shortest query searched in note text. */
private const val MIN_TEXT_QUERY = 2

/** How long typing must pause before the text search runs. */
private const val TEXT_SEARCH_DELAY_MILLIS = 200L

/** A result: the matched part of the name in ink semibold + underline, the rest muted. */
@Composable
private fun MatchRow(
    match: SearchMatch,
    highlighted: Boolean,
    onClick: () -> Unit,
) {
    val colors = Dotline.colors
    val title =
        buildAnnotatedString {
            withStyle(SpanStyle(color = colors.inkMuted)) { append(match.title.substring(0, match.matchStart)) }
            withStyle(SpanStyle(color = colors.ink, fontWeight = FontWeight.SemiBold, textDecoration = TextDecoration.Underline)) {
                append(match.title.substring(match.matchStart, match.matchEnd))
            }
            withStyle(SpanStyle(color = colors.inkMuted)) { append(match.title.substring(match.matchEnd)) }
        }
    Row(
        Modifier
            .fillMaxWidth()
            // The top result (opened by the keyboard's Go key) gets the raised background.
            .background(if (highlighted) colors.surfaceRaised else androidx.compose.ui.graphics.Color.Transparent)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = Dotline.space.s4)
            .height(64.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dotline.space.s3),
    ) {
        Icon(
            if (match.isLocked) DotlineIcons.Lock else DotlineIcons.Note,
            contentDescription = null,
            tint = colors.inkMuted,
            modifier = Modifier.size(22.dp),
        )
        Column(Modifier.weight(1f)) {
            Text(title, style = Dotline.type.headline.copy(fontWeight = FontWeight.Normal), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(match.folder, style = Dotline.type.data, color = colors.inkMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun RecentNotes(
    recent: List<VaultPath>,
    onOpen: (VaultPath) -> Unit,
) {
    if (recent.isEmpty()) return
    Column(
        Modifier.padding(start = Dotline.space.s4, end = Dotline.space.s4, top = Dotline.space.s2, bottom = Dotline.space.s4),
        verticalArrangement = Arrangement.spacedBy(Dotline.space.s2),
    ) {
        SectionLabel(stringResource(R.string.files_search_recent))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Dotline.space.s2),
            verticalArrangement = Arrangement.spacedBy(Dotline.space.s2),
        ) {
            recent.forEach { path -> RecentChip(path, onClick = { onOpen(path) }) }
        }
    }
}

@Composable
private fun RecentChip(
    path: VaultPath,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .height(40.dp)
            .border(Dotline.size.stroke, Dotline.colors.lineStrong, Dotline.radius.pill)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = Dotline.space.s4),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (NoteNames.isLockedNote(path)) {
            Icon(
                DotlineIcons.Lock,
                contentDescription = stringResource(R.string.files_locked),
                tint = Dotline.colors.ink,
                modifier = Modifier.size(16.dp),
            )
        }
        Text(Paths.noteTitle(path), style = Dotline.type.bodyS, color = Dotline.colors.ink)
    }
}

/** No note matches. */
@Composable
private fun NoResults(
    query: String,
    onCreate: () -> Unit,
) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = Dotline.space.s6, vertical = Dotline.space.s6),
        verticalArrangement = Arrangement.spacedBy(Dotline.space.s5),
    ) {
        DotArt(DotArtPatterns.Magnifier, contentDescription = null, dotSize = 6.dp)
        Column(verticalArrangement = Arrangement.spacedBy(Dotline.space.s2)) {
            Text(stringResource(R.string.files_search_no_results, query), style = Dotline.type.title, color = Dotline.colors.ink)
            Text(stringResource(R.string.files_search_no_results_body), style = Dotline.type.body, color = Dotline.colors.inkMuted)
        }
        PrimaryButton(stringResource(R.string.files_create_note_named, query), onClick = onCreate, icon = DotlineIcons.Plus, compact = true)
    }
}

@Preview(name = "Dark")
@Composable
private fun NoResultsDarkPreview() {
    DotnoteTheme(dark = true) { NoResults("budget", onCreate = {}) }
}

@Preview(name = "Light")
@Composable
private fun NoResultsLightPreview() {
    DotnoteTheme(dark = false) { NoResults("budget", onCreate = {}) }
}
