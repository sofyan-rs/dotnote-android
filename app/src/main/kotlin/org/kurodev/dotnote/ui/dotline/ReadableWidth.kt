/**
 * Content width on tablets and in landscape: a screen's background stays full width, its content
 * is centered and at most [maxWidth] wide, so rows, buttons and lines of text don't stretch across
 * a 2560 px screen. On phones (narrower than [maxWidth]) nothing changes.
 *
 * Put it after the modifiers that fill the screen (size, background, insets):
 * `Modifier.fillMaxSize().background(bg).safeDrawingPadding().readableWidth()`.
 */
package org.kurodev.dotnote.ui.dotline

import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Most screens: lists, settings, the Files grid. */
val ScreenMaxWidth = 840.dp

/** The editor: a comfortable line length for reading and writing. */
val TextMaxWidth = 760.dp

fun Modifier.readableWidth(maxWidth: Dp = ScreenMaxWidth): Modifier =
    this.wrapContentWidth(Alignment.CenterHorizontally).widthIn(max = maxWidth)
