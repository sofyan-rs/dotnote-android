/**
 * BottomActionBar: the pinned bottom of a full-screen form (Clone, Set password, Unlock, Move
 * to, …). Its button(s) sit on a `surface` band with a hairline `line` on top, so the fields that
 * scroll above never run into the button.
 *
 * The band also covers the navigation bar and, while it's open, the keyboard: it pads the bottom
 * safe-drawing insets itself. So the screen pads only its top and sides, with
 * [safeDrawingPaddingExceptBottom] in place of `safeDrawingPadding()`:
 * ```
 * Column(Modifier.fillMaxSize().background(bg).safeDrawingPaddingExceptBottom().readableWidth()) {
 *     Column(Modifier.weight(1f).verticalScroll(…)) { … }
 *     BottomActionBar { PrimaryButton(…, modifier = Modifier.fillMaxWidth()) }
 * }
 * ```
 */
package org.kurodev.dotnote.ui.dotline

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import org.kurodev.dotnote.ui.theme.Dotline

@Composable
fun BottomActionBar(
    modifier: Modifier = Modifier,
    verticalArrangement: Arrangement.Vertical = Arrangement.spacedBy(Dotline.space.s3),
    content: @Composable ColumnScope.() -> Unit,
) {
    val line = Dotline.colors.line
    val windowWidth = LocalWindowInfo.current.containerSize.width
    Column(
        modifier
            .fullBleed(windowWidth)
            .background(Dotline.colors.surface)
            .drawBehind {
                val stroke = 1.dp.toPx()
                drawLine(line, Offset(0f, stroke / 2), Offset(size.width, stroke / 2), stroke)
            }.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
            .padding(top = Dotline.space.s4, bottom = Dotline.space.s4),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // The band is as wide as the window; the buttons keep the screen's readable width.
        Column(
            Modifier.readableWidth().fillMaxWidth().padding(horizontal = Dotline.space.s4),
            verticalArrangement = verticalArrangement,
            content = content,
        )
    }
}

/**
 * As wide as the window even when a parent limits its width ([readableWidth] on a tablet), kept
 * centred on the window. A bar's background then spans the screen while its buttons stay narrow.
 */
internal fun Modifier.fullBleed(windowWidth: Int): Modifier =
    layout { measurable, constraints ->
        val parentWidth = constraints.maxWidth
        val fullWidth = maxOf(parentWidth, windowWidth)
        val placeable = measurable.measure(constraints.copy(minWidth = fullWidth, maxWidth = fullWidth))
        layout(parentWidth, placeable.height) { placeable.place(-(fullWidth - parentWidth) / 2, 0) }
    }

/** `safeDrawingPadding()` without the bottom, for a screen whose [BottomActionBar] pads that. */
@Composable
fun Modifier.safeDrawingPaddingExceptBottom(): Modifier =
    windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
