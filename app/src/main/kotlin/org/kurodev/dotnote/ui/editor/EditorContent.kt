/**
 * The editor's layout (Live, Source, Preview), without a ViewModel so it can be
 * previewed: top bar, LIVE | SOURCE | PREVIEW, the content of the chosen mode, and in Live and
 * Source the formatter bar with the status line, which sits right above the keyboard.
 */
package org.kurodev.dotnote.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.kurodev.dotnote.R
import org.kurodev.dotnote.core.Cursor
import org.kurodev.dotnote.core.LineEnding
import org.kurodev.dotnote.core.VaultPath
import org.kurodev.dotnote.settings.ViewMode
import org.kurodev.dotnote.ui.asString
import org.kurodev.dotnote.ui.dotline.DotlineIcons
import org.kurodev.dotnote.ui.dotline.FormatAction
import org.kurodev.dotnote.ui.dotline.FormatterBar
import org.kurodev.dotnote.ui.dotline.FormatterBarDefaults
import org.kurodev.dotnote.ui.dotline.SegmentOption
import org.kurodev.dotnote.ui.dotline.SegmentedControl
import org.kurodev.dotnote.ui.dotline.TextMaxWidth
import org.kurodev.dotnote.ui.dotline.pressScale
import org.kurodev.dotnote.ui.dotline.readableWidth
import org.kurodev.dotnote.ui.editor.live.LiveEditor
import org.kurodev.dotnote.ui.theme.Dotline
import org.kurodev.dotnote.ui.theme.DotnoteTheme

/** LIVE | SOURCE | PREVIEW, in the order of [ViewMode] (the control uppercases the labels). */
@Composable
private fun modeOptions(wide: Boolean): List<SegmentOption> =
    listOfNotNull(
        SegmentOption(stringResource(R.string.editor_mode_live), DotlineIcons.Edit),
        SegmentOption(stringResource(R.string.editor_mode_source), DotlineIcons.Code),
        SegmentOption(stringResource(R.string.editor_mode_preview), DotlineIcons.Eye),
        if (wide) SegmentOption(stringResource(R.string.editor_mode_split), DotlineIcons.Columns) else null,
    )

/** From this width (a tablet, or a phone unfolded) the editor offers Split. */
private const val SPLIT_MIN_WIDTH_DP = 720

/** Everything the editor layout calls back into. */
class EditorActions(
    val onBack: () -> Unit,
    val onMode: (ViewMode) -> Unit,
    val onFormat: (FormatAction) -> Unit,
    val onToggleTask: (Int) -> Unit,
    val onMenuAction: (EditorMenuAction) -> Unit,
    val readImage: ImageReader,
    /** A link to another note was tapped in Preview; the argument is the link as written. */
    val onOpenNoteLink: (String) -> Unit = {},
)

@Composable
fun EditorContent(
    ui: EditorUi,
    saveState: SaveState,
    pinned: Boolean,
    text: TextFieldState,
    actions: EditorActions,
    modifier: Modifier = Modifier,
    overlay: @Composable () -> Unit = {},
) {
    val wide = LocalConfiguration.current.screenWidthDp >= SPLIT_MIN_WIDTH_DP
    // A saved Split on a narrow screen shows as Live (the saved choice stays).
    val mode = if (ui.mode == ViewMode.Split && !wide) ViewMode.Live else ui.mode
    val split = mode == ViewMode.Split
    val find = remember { FindState() }
    val modeSwitchHidden = ModeSwitchPreference.hidden
    val onMenuAction: (EditorMenuAction) -> Unit = { action ->
        if (action == EditorMenuAction.ModeSwitch) {
            ModeSwitchPreference.hidden = !ModeSwitchPreference.hidden
        } else if (action == EditorMenuAction.Find) {
            find.open = true
            // Matches are drawn in the Source editor.
            if (mode == ViewMode.Live || mode == ViewMode.Preview) actions.onMode(ViewMode.Source)
        } else {
            actions.onMenuAction(action)
        }
    }
    // safeDrawingPadding includes the keyboard, so the formatter bar sits right above it.
    Column(
        modifier
            .fillMaxSize()
            .background(Dotline.colors.bg)
            .safeDrawingPadding(),
    ) {
        EditorTopBar(
            title = ui.title,
            location = ui.location,
            saveState = if (mode == ViewMode.Preview) null else saveState,
            pinned = pinned,
            modeSwitchHidden = modeSwitchHidden,
            onBack = actions.onBack,
            onMenuAction = onMenuAction,
        )
        if (find.open) FindBar(find, text.text)
        if (!modeSwitchHidden) {
            SegmentedControl(
                options = modeOptions(wide),
                selectedIndex = mode.ordinal,
                onSelect = { actions.onMode(ViewMode.entries[it]) },
                modifier =
                    Modifier.fillMaxWidth().padding(
                        start = Dotline.space.s4,
                        end = Dotline.space.s4,
                        top = Dotline.space.s2,
                        bottom = Dotline.space.s3,
                    ),
            )
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            // The text keeps a readable width (centred); the header, switch and toolbar span the window.
            Box(Modifier.fillMaxSize().then(if (split) Modifier else Modifier.readableWidth(TextMaxWidth))) {
                when {
                    ui.isLocked -> Message(stringResource(R.string.editor_locked_message))
                    ui.loadError != null -> Message(ui.loadError.asString())
                    !ui.loaded -> Unit
                    mode == ViewMode.Live ->
                        LiveEditor(text, actions.onToggleTask, actions.readImage, Modifier.fillMaxSize(), autoFocus = ui.focusOnOpen)
                    mode == ViewMode.Source ->
                        SourceEditor(
                            text,
                            Modifier.fillMaxSize(),
                            autoFocus = ui.focusOnOpen && !find.open,
                            find =
                                find
                                    .takeIf {
                                        it.open
                                    },
                        )
                    split ->
                        Row(Modifier.fillMaxSize()) {
                            SourceEditor(
                                text,
                                Modifier.weight(1f).fillMaxHeight(),
                                autoFocus = ui.focusOnOpen && !find.open,
                                find = find.takeIf { it.open },
                            )
                            Box(Modifier.fillMaxHeight().width(1.dp).background(Dotline.colors.line))
                            PreviewPane(text, actions, showEditPill = false, modifier = Modifier.weight(1f).fillMaxHeight())
                        }
                    else -> PreviewPane(text, actions)
                }
            }
            Box(Modifier.align(Alignment.BottomCenter)) { overlay() }
        }
        if (ui.loaded && mode != ViewMode.Preview) {
            StatusAndFormatter(mode == ViewMode.Live, ui, text, actions.onFormat)
        }
    }
}

@Composable
private fun StatusAndFormatter(
    live: Boolean,
    ui: EditorUi,
    text: TextFieldState,
    onFormat: (FormatAction) -> Unit,
) {
    val current = text.text.toString()
    val cursor = text.selection.start
    val position = Cursor.lineCol(current, cursor)
    // Counting graphemes walks the whole note; only redo it when the text changes.
    val chars = remember(current) { Cursor.charCount(current) }
    val source = !live
    FormatterBar(
        actions = FormatterBarDefaults.Actions,
        onAction = onFormat,
        line = position.line,
        column = position.column,
        chars = chars,
        activeActions = EditorFormatting.activeActions(current, cursor),
        headingLevel = EditorFormatting.headingLevel(current, cursor),
        lineEnding = if (source) ui.lineEnding.name else null,
    )
}

/** Preview: the rendered note, the floating Edit pill (→ Live), and `READ ONLY · N CHARS`. */
@Composable
private fun PreviewPane(
    text: TextFieldState,
    actions: EditorActions,
    modifier: Modifier = Modifier.fillMaxSize(),
    showEditPill: Boolean = true,
) {
    val current = text.text.toString()
    val chars = remember(current) { Cursor.charCount(current) }
    // The footer sits under the scrolling note (not on top of it); the Edit pill floats above both.
    Box(modifier) {
        androidx.compose.foundation.layout.Column(Modifier.fillMaxSize()) {
            // Links in the preview open through LocalUriHandler; catch our note links on the way.
            val browser = androidx.compose.ui.platform.LocalUriHandler.current
            val handler =
                remember(browser, actions) {
                    object : androidx.compose.ui.platform.UriHandler {
                        override fun openUri(uri: String) {
                            if (uri.startsWith(
                                    NOTE_LINK_SCHEME,
                                )
                            ) {
                                actions.onOpenNoteLink(uri.removePrefix(NOTE_LINK_SCHEME))
                            } else {
                                browser.openUri(uri)
                            }
                        }
                    }
                }
            androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalUriHandler provides handler) {
                MarkdownPreview(
                    current,
                    actions.readImage,
                    Modifier.weight(1f).fillMaxWidth(),
                    onToggleTask = actions.onToggleTask,
                )
            }
            Text(
                pluralStringResource(R.plurals.editor_read_only_chars, chars, chars).uppercase(),
                style = Dotline.type.label,
                color = Dotline.colors.inkFaint,
                modifier = Modifier.padding(horizontal = Dotline.space.s4, vertical = Dotline.space.s4),
            )
        }
        if (showEditPill) {
            EditPill(
                onClick = {
                    ModeSwitchPreference.hidden = false
                    actions.onMode(ViewMode.Live)
                },
                modifier = Modifier.align(Alignment.BottomEnd).padding(end = Dotline.space.s4, bottom = 56.dp),
            )
        }
    }
}

/** 56 dp `ink` pill with a pencil and "Edit" (mockup: 15 px medium, padding 20/24). */
@Composable
private fun EditPill(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Row(
        modifier
            .pressScale(interactionSource)
            .height(56.dp)
            .background(Dotline.colors.ink, Dotline.radius.pill)
            .clickable(interactionSource = interactionSource, indication = null, role = Role.Button, onClick = onClick)
            .padding(start = 20.dp, end = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(Dotline.space.s2),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(DotlineIcons.Edit, contentDescription = null, tint = Dotline.colors.onInk, modifier = Modifier.size(20.dp))
        Text(
            stringResource(R.string.editor_edit),
            style = Dotline.type.body.copy(fontSize = 15.sp, fontWeight = FontWeight.Medium),
            color = Dotline.colors.onInk,
        )
    }
}

@Composable
private fun Message(text: String) {
    Text(text, style = Dotline.type.body, color = Dotline.colors.inkMuted, modifier = Modifier.padding(Dotline.space.s5))
}

// ---- Previews -------------------------------------------------------------------------------

private const val SAMPLE =
    "# Example\n\nThis is a **bold** word, this is _italic_, and here's `inline code`.\n\n## Task list\n\n" +
        "- [ ] Write the report\n- [x] Buy groceries\n- [ ] Call the bank\n\n## Lists\n\n- Plain bullet one\n" +
        "- Plain bullet two\n\n1. First step\n2. Second step\n\n> Files on disk are the truth.\n"

@Composable
private fun EditorPreviewContent(mode: ViewMode) {
    val text = remember { TextFieldState(SAMPLE) }
    EditorContent(
        ui =
            EditorUi(
                path = VaultPath("Example.md"),
                location = "PERSONAL / EXAMPLE.MD",
                mode = mode,
                loaded = true,
                lineEnding = LineEnding.LF,
            ),
        saveState = SaveState.Saved,
        pinned = false,
        text = text,
        actions = EditorActions({}, {}, {}, {}, {}, readImage = { null }),
    )
}

@Preview(name = "Live dark", widthDp = 390, heightDp = 844)
@Composable
private fun EditorLiveDarkPreview() {
    DotnoteTheme(dark = true) { EditorPreviewContent(ViewMode.Live) }
}

@Preview(name = "Live light", widthDp = 390, heightDp = 844)
@Composable
private fun EditorLiveLightPreview() {
    DotnoteTheme(dark = false) { EditorPreviewContent(ViewMode.Live) }
}

@Preview(name = "Source dark", widthDp = 390, heightDp = 844)
@Composable
private fun EditorSourceDarkPreview() {
    DotnoteTheme(dark = true) { EditorPreviewContent(ViewMode.Source) }
}

@Preview(name = "Source light", widthDp = 390, heightDp = 844)
@Composable
private fun EditorSourceLightPreview() {
    DotnoteTheme(dark = false) { EditorPreviewContent(ViewMode.Source) }
}

@Preview(name = "Preview dark", widthDp = 390, heightDp = 844)
@Composable
private fun EditorPreviewDarkPreview() {
    DotnoteTheme(dark = true) { EditorPreviewContent(ViewMode.Preview) }
}

@Preview(name = "Preview light", widthDp = 390, heightDp = 844)
@Composable
private fun EditorPreviewLightPreview() {
    DotnoteTheme(dark = false) { EditorPreviewContent(ViewMode.Preview) }
}

/** Whether the Live / Source / Preview switch is hidden (hidden at first; menu ⋮ shows it), kept while the app runs so it holds for every note. */
internal object ModeSwitchPreference {
    var hidden by androidx.compose.runtime.mutableStateOf(true)
}
