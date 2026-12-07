/**
 * Dimming of the app's chrome (the status bar strip, the bottom nav or rail) while a screen's
 * overlay is open, e.g. the Files "+" menu. A screen's own scrim only covers the space the
 * screen has, so without this the nav and status bar stay bright next to a dimmed screen: a white
 * band under it in the light theme.
 */
package org.kurodev.dotnote.ui.navigation

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import org.kurodev.dotnote.ui.dotline.DOTLINE_MOTION_MILLIS
import org.kurodev.dotnote.ui.theme.Dotline

/** Whether the chrome is dimmed; provided by [DotnoteNavHost]. `null` where there is no chrome (previews). */
val LocalChromeDim = compositionLocalOf<MutableState<Boolean>?> { null }

/** Dims the chrome while [dimmed] is true, and stops when the caller leaves the screen. */
@Composable
fun DimChromeWhile(dimmed: Boolean) {
    val state = LocalChromeDim.current ?: return
    DisposableEffect(dimmed, state) {
        state.value = dimmed
        onDispose { state.value = false }
    }
}

/**
 * Draws the scrim colour over this element while [dimmed], fading like the screen's own scrim.
 *
 * With [fadeIn] set, the scrim follows the bottom nav's own fade (transparent at the top, solid
 * from 62 % down): the screen's scrim already dims what shows through the top of the nav, so
 * dimming that part again would leave a darker line where the nav starts. With [behind] set the
 * (uniform) scrim is drawn before the children, so they stay bright on top of it.
 */
@Composable
fun Modifier.dimmedChrome(
    dimmed: Boolean,
    fadeIn: Boolean = false,
    behind: Boolean = false,
): Modifier {
    val alpha by animateFloatAsState(if (dimmed) 1f else 0f, tween(DOTLINE_MOTION_MILLIS * 2), label = "chromeDim")
    val scrim: Color = Dotline.colors.scrim
    return drawWithContent {
        // A backdrop is dimmed before its children are drawn, so what sits on it is not.
        val before = fadeIn || behind
        if (!before) drawContent()
        if (alpha > 0f) {
            val full = scrim.alpha * alpha
            if (fadeIn) {
                drawRect(
                    Brush.verticalGradient(
                        0f to scrim.copy(alpha = 0f),
                        NAV_FADE_END to scrim.copy(alpha = full * NAV_FADE_END_ALPHA),
                        NAV_SOLID_FROM to scrim.copy(alpha = full),
                    ),
                )
            } else {
                drawRect(scrim.copy(alpha = full))
            }
        }
        if (before) drawContent()
    }
}

// The bottom nav's background fade (see BottomNav): 0 at the top, 0.9 at 55 %, solid from 62 %.
private const val NAV_FADE_END = 0.55f
private const val NAV_FADE_END_ALPHA = 0.9f
private const val NAV_SOLID_FROM = 0.62f
