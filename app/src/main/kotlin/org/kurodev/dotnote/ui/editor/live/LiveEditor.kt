/**
 * Live mode: the note's markdown, drawn formatted. Markers show
 * (dimmed) only on the line(s) holding the cursor; task boxes toggle on tap; the caret is a 2 dp
 * `accent` bar.
 *
 * The field edits the same `TextFieldState` as Source mode; [LiveOutputTransformation] only
 * changes how it's drawn. Task boxes, rules and images are drawn on top of the text, at the
 * positions the text layout reports for their placeholder characters.
 */
package org.kurodev.dotnote.ui.editor.live

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import org.kurodev.dotnote.R
import org.kurodev.dotnote.core.LineKind
import org.kurodev.dotnote.ui.dotline.DotlineIcons
import org.kurodev.dotnote.ui.editor.ContinueLists
import org.kurodev.dotnote.ui.editor.ImageReader
import org.kurodev.dotnote.ui.editor.rememberMarkdownStyles
import org.kurodev.dotnote.ui.editor.rememberNoteImage
import org.kurodev.dotnote.ui.theme.Dotline
import kotlin.math.roundToInt

/** Task box size, border and the tap area around it (mockup: 20 dp box, 1.5 dp border, r4). */
private val TaskBoxSize = 20.dp
private val TaskTapWidth = 40.dp
private val TaskBoxRadius = 4.dp

/** Mockup: `padding: 24px 20px 0 20px`. */
private val LivePadding = PaddingValues(start = 20.dp, top = 24.dp, end = 20.dp, bottom = 24.dp)

/** Left plus right of [LivePadding]: the text is the screen width minus this. */
private val LiveHorizontalPadding = 40.dp

/**
 * The Live editor.
 *
 * @param state the note's buffer (shared with Source mode).
 * @param onToggleTask called with the start of a task line when its box is tapped.
 * @param readImage loads an image by its link, for image lines.
 */
@Composable
fun LiveEditor(
    state: TextFieldState,
    onToggleTask: (lineStart: Int) -> Unit,
    readImage: ImageReader,
    modifier: Modifier = Modifier,
    /** Focus the field (and so raise the keyboard) when it appears: a note just captured. */
    autoFocus: Boolean = false,
) {
    val styles = rememberMarkdownStyles()
    val focus = remember { FocusRequester() }
    if (autoFocus) LaunchedEffect(Unit) { focus.requestFocus() }
    // Line height each image line needs (by link), measured once its picture is loaded.
    val imageHeights = remember { mutableStateMapOf<String, TextUnit>() }
    val transformation = remember(styles) { LiveOutputTransformation(styles) { link -> imageHeights[link] } }
    // The latest text layout, set after each layout so the overlays can find their positions.
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val selection = state.selection
    // Same inputs as the transformation, so this is a cache hit.
    val render = LiveRenderer.render(state.text.toString(), selection.start, selection.end)
    val lastTap = remember { LastTap() }
    // Next to a heading or image line a line break is drawn as a zero-width space, so a tap right of
    // a line's last letter can land on the next line. Put the cursor back on the tapped line.
    LaunchedEffect(state) {
        snapshotFlow { state.selection }.collect { now ->
            val tapY = lastTap.takeRecent() ?: return@collect
            val textLayout = layout ?: return@collect
            cursorForTap(state.text, now, tapY, textLayout)?.let { end -> state.edit { placeCursorBeforeCharAt(end) } }
        }
    }

    BoxWithConstraints(modifier) {
        val viewport = maxHeight
        val contentWidth = maxWidth - LiveHorizontalPadding
        Box(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
            Box(Modifier.padding(LivePadding)) {
                BasicTextField(
                    state = state,
                    // At least the screen's height, so a tap below the text still focuses the field.
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = (viewport - 48.dp).coerceAtLeast(0.dp))
                            .focusRequester(focus)
                            .pointerInput(Unit) {
                                // Only watches (Initial pass, nothing consumed): where the last tap was.
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                                    lastTap.record(down.position.y)
                                }
                            },
                    // Full line height on every line: the blank line between two headings is a
                    // one-line paragraph of its own and would otherwise collapse.
                    textStyle = styles.body.copy(lineHeightStyle = FullLineHeight),
                    cursorBrush = SolidColor(Dotline.colors.accent),
                    inputTransformation = ContinueLists,
                    outputTransformation = transformation,
                    onTextLayout = { getResult -> layout = getResult() },
                )
                val current = layout
                if (current != null) {
                    LiveOverlays(render, current, onToggleTask, readImage, contentWidth, imageHeights, styles.body.fontSize)
                }
            }
        }
    }
}

/** Where the last finger went down in the field (y, in its coordinates) and when. */
private class LastTap {
    private var y = 0f
    private var at = 0L

    fun record(y: Float) {
        this.y = y
        at = System.currentTimeMillis()
    }

    /** The tap's y if it was within the last moment (so it caused the selection change), once. */
    fun takeRecent(): Float? {
        val recent = System.currentTimeMillis() - at < TAP_WINDOW_MILLIS
        at = 0L
        return if (recent) y else null
    }
}

/** How long after a tap a cursor move counts as caused by it. */
private const val TAP_WINDOW_MILLIS = 600L

/**
 * Where the cursor should be after a tap that landed past a paragraph edge, or `null` if it is fine.
 *
 * Next to a heading or image line, a line break is drawn as a zero-width space (see
 * LiveOutputTransformation): at the end of that line, and at the end of the line just above it.
 * A tap right of the last letter of such a line lands after the space, which is the start of
 * the next line. When the tap was on the line holding the space, the cursor goes back before it.
 */
private fun cursorForTap(
    text: CharSequence,
    selection: TextRange,
    tapY: Float,
    layout: TextLayoutResult,
): Int? {
    val cursor = selection.start
    if (!selection.collapsed || cursor == 0 || cursor > text.length || text[cursor - 1] != '\n') return null
    val render = LiveRenderer.render(text.toString(), cursor, cursor)
    // The cursor's position in the drawn text: shifted by the replacements before it.
    val drawn = cursor + render.replacements.filter { it.range.end <= cursor }.sumOf { it.text.length - it.range.length }
    val space = drawn - 1
    val edge =
        render.lines.any { line ->
            val ownParagraph = line.kind is LineKind.Heading || line.kind == LineKind.Image
            ownParagraph && (line.range.end == space || line.range.start == drawn)
        }
    if (!edge || space >= layout.layoutInput.text.length) return null
    return if (layout.getLineForVerticalPosition(tapY) == layout.getLineForOffset(space)) cursor - 1 else null
}

/** Task boxes, rules and images, placed over their placeholder characters. */
@Composable
private fun LiveOverlays(
    render: LiveRender,
    layout: TextLayoutResult,
    onToggleTask: (Int) -> Unit,
    readImage: ImageReader,
    contentWidth: Dp,
    imageHeights: MutableMap<String, TextUnit>,
    bodyFontSize: TextUnit,
) {
    val density = LocalDensity.current
    val textLength = layout.layoutInput.text.length
    // A task box is centred on the caps of its line (Geist caps ≈ 0.7 em above the baseline),
    // like in Preview; the middle of the line box sits lower than the letters.
    val capCenter = with(density) { bodyFontSize.toPx() * 0.35f }
    val boxSize = with(density) { TaskBoxSize.toPx() }
    for (task in render.tasks) {
        if (task.display >= textLength) continue // layout not caught up with the text yet
        val line = layout.getLineForOffset(task.display)
        val top = layout.getLineTop(line)
        val height = layout.getLineBottom(line) - top
        val x = layout.getHorizontalPosition(task.display, usePrimaryDirection = true)
        val boxTop = (layout.getLineBaseline(line) - capCenter - boxSize / 2 - top).roundToInt()
        TaskBox(
            checked = task.checked,
            boxTop = boxTop,
            onClick = { onToggleTask(task.lineStart) },
            modifier =
                Modifier
                    .offset { IntOffset(x.roundToInt(), top.roundToInt()) }
                    .size(width = TaskTapWidth, height = with(density) { height.toDp() }),
        )
    }
    for (block in render.blocks) {
        if (block.display > textLength) continue
        val line = layout.getLineForOffset(block.display)
        val top = layout.getLineTop(line)
        val bottom = layout.getLineBottom(line)
        val heightDp = with(density) { (bottom - top).toDp() }
        val offset = Modifier.offset { IntOffset(0, top.roundToInt()) }
        when (block.kind) {
            LineKind.Rule ->
                Box(offset.fillMaxWidth().height(heightDp), contentAlignment = Alignment.Center) {
                    Box(Modifier.fillMaxWidth().height(1.dp).background(Dotline.colors.line))
                }
            LineKind.Image ->
                block.link?.let { link ->
                    LiveImage(
                        link,
                        readImage,
                        contentWidth,
                        imageHeights,
                        offset.fillMaxWidth().height(heightDp).padding(vertical = Dotline.space.s1),
                    )
                }
            else -> Unit
        }
    }
}

@Composable
private fun LiveImage(
    link: String,
    readImage: ImageReader,
    contentWidth: Dp,
    imageHeights: MutableMap<String, TextUnit>,
    modifier: Modifier,
) {
    val bitmap by rememberNoteImage(link, readImage)
    val image = bitmap ?: return
    val density = LocalDensity.current
    // The whole picture, as wide as the text and as tall as its shape needs (like Preview); its
    // line grows to fit, padding included.
    val pictureHeight = contentWidth * image.height / image.width.coerceAtLeast(1)
    LaunchedEffect(link, pictureHeight) {
        imageHeights[link] = with(density) { (pictureHeight + Dotline.space.s1 * 2).toSp() }
    }
    Image(
        bitmap = image,
        contentDescription = null,
        contentScale = ContentScale.FillWidth,
        modifier = modifier.clip(Dotline.radius.m),
    )
}

/**
 * The 20 dp task box: outlined when open, `ink` with a check when done. [modifier] sizes the tap
 * area (the whole line); the box sits [boxTop] px from its top.
 */
@Composable
private fun TaskBox(
    checked: Boolean,
    boxTop: Int,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    val colors = Dotline.colors
    val shape =
        androidx.compose.foundation.shape
            .RoundedCornerShape(TaskBoxRadius)
    val description = stringResource(if (checked) R.string.editor_task_done else R.string.editor_task_open)
    Box(
        modifier
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Checkbox,
                onClick = onClick,
            ).semantics { contentDescription = description },
        contentAlignment = Alignment.TopStart,
    ) {
        val box =
            Modifier
                .offset { IntOffset(0, boxTop) }
                .size(TaskBoxSize)
                .clip(shape)
        if (checked) {
            Box(box.background(colors.ink), contentAlignment = Alignment.Center) {
                Icon(DotlineIcons.Check, contentDescription = null, tint = colors.onInk, modifier = Modifier.size(16.dp))
            }
        } else {
            Box(box.background(colors.bg).border(Dotline.size.stroke, colors.lineStrong, shape))
        }
    }
}
