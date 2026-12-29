/** How screens move in the app's NavHost, as on iOS and in Dotcash: push from the side, tabs in place. */
package org.kurodev.dotnote.ui.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.toRoute

/**
 * A pushed screen slides in over the one before it, which moves a third as far and dims; back
 * plays it in reverse. A back gesture moves the screen with the finger, so its slide is linear.
 */
internal object PageTransitions {
    /** The bottom nav's fade when a screen opens over it or closes. */
    const val BAR_MILLIS = 180

    private const val PAGE_MILLIS = 420
    private const val PARALLAX = 0.3f
    private const val DIMMED = 0.6f

    /** Fast start and a long, soft stop, like UIKit's push. */
    private val Ease = CubicBezierEasing(0.32f, 0.72f, 0f, 1f)

    fun <T> spec(easing: Easing = Ease) = tween<T>(PAGE_MILLIS, easing = easing)

    fun AnimatedContentTransitionScope<NavBackStackEntry>.enter(): EnterTransition =
        if (isTabSwitch() || opensInstantly()) EnterTransition.None else slideIntoContainer(SlideDirection.Start, spec())

    fun AnimatedContentTransitionScope<NavBackStackEntry>.exit(): ExitTransition =
        if (isTabSwitch() || opensInstantly()) {
            ExitTransition.None
        } else {
            slideOutOfContainer(SlideDirection.Start, spec()) { parallax(it) } + fadeOut(spec(), DIMMED)
        }

    fun AnimatedContentTransitionScope<NavBackStackEntry>.popEnter(easing: Easing = Ease): EnterTransition =
        if (isTabSwitch()) {
            EnterTransition.None
        } else {
            slideIntoContainer(SlideDirection.End, spec(easing)) { parallax(it) } + fadeIn(spec(easing), DIMMED)
        }

    fun AnimatedContentTransitionScope<NavBackStackEntry>.popExit(easing: Easing = Ease): ExitTransition =
        if (isTabSwitch()) ExitTransition.None else slideOutOfContainer(SlideDirection.End, spec(easing))

    /** The screen before, peeking out under the finger. Without these two the NavHost shrinks the screen instead. */
    fun AnimatedContentTransitionScope<NavBackStackEntry>.gestureEnter(): EnterTransition = popEnter(LinearEasing)

    /** The screen under the finger, sliding out with it. */
    fun AnimatedContentTransitionScope<NavBackStackEntry>.gestureExit(): ExitTransition = popExit(LinearEasing)

    private fun parallax(fullSlide: Int): Int = (fullSlide * PARALLAX).toInt()

    /** Both ends are tabs (the bottom nav was used, or back between tabs). */
    private fun AnimatedContentTransitionScope<NavBackStackEntry>.isTabSwitch(): Boolean =
        tabOf(initialState.destination) != null && tabOf(targetState.destination) != null

    /** The screen coming in is an editor opened from a tab of open notes: no slide. */
    private fun AnimatedContentTransitionScope<NavBackStackEntry>.opensInstantly(): Boolean =
        targetState.destination.hasRoute<Editor>() && targetState.toRoute<Editor>().instant
}
