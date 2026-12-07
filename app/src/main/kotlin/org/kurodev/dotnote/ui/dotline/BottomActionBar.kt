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
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import org.kurodev.dotnote.ui.theme.Dotline

@Composable
fun BottomActionBar(
    modifier: Modifier = Modifier,
    verticalArrangement: Arrangement.Vertical = Arrangement.spacedBy(Dotline.space.s3),
    content: @Composable ColumnScope.() -> Unit,
) {
    val line = Dotline.colors.line
    Column(
        modifier
            .fillMaxWidth()
            .background(Dotline.colors.surface)
            .drawBehind {
                val stroke = 1.dp.toPx()
                drawLine(line, Offset(0f, stroke / 2), Offset(size.width, stroke / 2), stroke)
            }.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
            .padding(start = Dotline.space.s4, end = Dotline.space.s4, top = Dotline.space.s4, bottom = Dotline.space.s4),
        verticalArrangement = verticalArrangement,
        content = content,
    )
}

/** `safeDrawingPadding()` without the bottom, for a screen whose [BottomActionBar] pads that. */
@Composable
fun Modifier.safeDrawingPaddingExceptBottom(): Modifier =
    windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
