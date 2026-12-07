/**
 * The app's navigation graph: which composable shows for each route in [Routes.kt].
 *
 * The start destination depends on [StartScreen]: the files of the last vault, or the
 * welcome screen. Opening a vault from the welcome screen replaces it, so Back doesn't
 * return to the welcome screen.
 */
package org.kurodev.dotnote.ui.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.IntOffset
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import org.kurodev.dotnote.core.VaultPath
import org.kurodev.dotnote.ui.dotline.BottomNav
import org.kurodev.dotnote.ui.dotline.LocalNavRail
import org.kurodev.dotnote.ui.dotline.MainTab
import org.kurodev.dotnote.ui.dotline.NavRail
import org.kurodev.dotnote.ui.dotline.NavRailMinWidth
import org.kurodev.dotnote.ui.dotnoteViewModel
import org.kurodev.dotnote.ui.editor.EditorScreen
import org.kurodev.dotnote.ui.files.FilesScreen
import org.kurodev.dotnote.ui.files.MoveToScreen
import org.kurodev.dotnote.ui.lock.ChangePasswordScreen
import org.kurodev.dotnote.ui.lock.LockActionsViewModel
import org.kurodev.dotnote.ui.lock.SetPasswordScreen
import org.kurodev.dotnote.ui.lock.UnlockScreen
import org.kurodev.dotnote.ui.search.SearchScreen
import org.kurodev.dotnote.ui.sync.CloneScreen
import org.kurodev.dotnote.ui.sync.SyncScreen
import org.kurodev.dotnote.ui.theme.Dotline
import org.kurodev.dotnote.ui.trash.TrashScreen
import org.kurodev.dotnote.ui.vaults.VaultNavigation
import org.kurodev.dotnote.ui.vaults.VaultsScreen
import org.kurodev.dotnote.ui.welcome.WelcomeScreen

/**
 * @param noteRequest a note to open (a widget tap, or a note just captured), or `null`.
 * @param onNoteRequestHandled called once that note is shown.
 * @param onDailyNote opens today's daily note (the Files tab's calendar button).
 */
@OptIn(ExperimentalLayoutApi::class) // isImeVisible
@Composable
fun DotnoteNavHost(
    start: StartScreen,
    noteRequest: NoteRequest? = null,
    onNoteRequestHandled: () -> Unit = {},
    onDailyNote: () -> Unit = {},
) {
    val navController = rememberNavController()
    val startRoute: Any = if (start is StartScreen.Welcome) Welcome(start.lostAccessTo) else Files

    // A widget tap or a captured note: show it on top of the Files tab (locked notes ask for the password first).
    val widgetLockActions = dotnoteViewModel { LockActionsViewModel(it) }
    LaunchedEffect(noteRequest) {
        val requested = noteRequest ?: return@LaunchedEffect
        if (navController.currentDestination?.hasRoute<Welcome>() == true) {
            navController.navigate(Files) { popUpTo<Welcome> { inclusive = true } }
        }
        val path = VaultPath(requested.path)
        val route: Any = if (widgetLockActions.needsUnlock(path)) Unlock(path.value) else Editor(path.value, requested.compose)
        navController.navigate(route) { popUpTo<Files>() }
        onNoteRequestHandled()
    }

    val chromeDim = remember { mutableStateOf(false) }
    val dimmed = chromeDim.value
    val createMenu = remember { mutableStateOf(false) }
    BoxWithConstraints(Modifier.fillMaxSize().background(Dotline.colors.bg)) {
        // Landscape or a wide screen (tablet): the tabs on the left instead of along the bottom.
        val rail = maxWidth > maxHeight || maxWidth >= NavRailMinWidth
        val backStackEntry by navController.currentBackStackEntryAsState()
        val currentTab = backStackEntry?.destination?.let(::tabOf)
        // While it hides, the bar keeps showing the tab it had.
        var shownTab by remember { mutableStateOf(MainTab.Files) }
        if (currentTab != null) shownTab = currentTab
        // The "+" in the nav: on the Files tab it opens the create menu; on another tab it goes
        // to Files first, where the menu belongs. The menu closes when another tab takes over.
        val createExpanded = createMenu.value && shownTab == MainTab.Files
        val onCreate: () -> Unit = {
            if (currentTab == null || currentTab == MainTab.Files) {
                createMenu.value = !createMenu.value
            } else {
                createMenu.value = true
                navController.navigateToTab(MainTab.Files)
            }
        }
        LaunchedEffect(currentTab) { if (currentTab != null && currentTab != MainTab.Files) createMenu.value = false }
        CompositionLocalProvider(LocalNavRail provides rail, LocalChromeDim provides chromeDim, LocalCreateMenu provides createMenu) {
            Row(Modifier.fillMaxSize()) {
                // The rail shows with the tabs only; a note or a setting takes the whole width.
                AnimatedVisibility(
                    visible = rail && currentTab != null,
                    enter = fadeIn(tween(NAV_FADE_MILLIS)) + expandHorizontally(tween(SLIDE_MILLIS)),
                    exit = fadeOut(tween(NAV_FADE_MILLIS)) + shrinkHorizontally(tween(SLIDE_MILLIS)),
                ) {
                    NavRail(
                        tabs = MainTab.entries,
                        selectedTab = shownTab,
                        onTabClick = navController::navigateToTab,
                        backdropModifier = Modifier.dimmedChrome(dimmed, behind = true),
                        pillModifier = Modifier.clip(Dotline.radius.pill).dimmedChrome(dimmed),
                        onCreate = onCreate,
                        createExpanded = createExpanded,
                    )
                }
                Box(Modifier.weight(1f).fillMaxHeight()) {
                    NavHost(
                        navController = navController,
                        startDestination = startRoute,
                        // Between tabs both screens slide, the way the bar points (a tab to the right comes in
                        // from the right). Any other screen (a note, a setting) slides in from the right over
                        // the one below, which moves back a little (parallax).
                        enterTransition = {
                            if (opensInstantly()) {
                                EnterTransition.None
                            } else if (isTabSwitch()) {
                                slideIntoContainer(
                                    slideDirection(),
                                    animationSpec = slideSpec,
                                )
                            } else {
                                slideIntoContainer(SlideDirection.Start, animationSpec = slideSpec)
                            }
                        },
                        exitTransition = {
                            if (opensInstantly()) {
                                ExitTransition.None
                            } else if (isTabSwitch()) {
                                slideOutOfContainer(slideDirection(), animationSpec = slideSpec)
                            } else {
                                slideOutHorizontally(slideSpec) {
                                    -it /
                                        PARALLAX
                                }
                            }
                        },
                        // Back is the opening in reverse: the closing screen (drawn on top while popping, also
                        // during the predictive back gesture) slides out to the right and uncovers the one
                        // below, which comes back from its parallax offset. Between tabs both slide.
                        popEnterTransition = {
                            if (isTabSwitch()) {
                                slideIntoContainer(SlideDirection.End, animationSpec = slideSpec)
                            } else {
                                slideInHorizontally(slideSpec) { -it / PARALLAX }
                            }
                        },
                        popExitTransition = { slideOutOfContainer(SlideDirection.End, animationSpec = slideSpec) },
                    ) {
                        composable<Welcome> { entry ->
                            WelcomeScreen(
                                lostAccessTo = entry.toRoute<Welcome>().lostAccessTo,
                                onVaultOpened = {
                                    navController.navigate(Files) { popUpTo<Welcome> { inclusive = true } }
                                },
                                onCloneFromGit = { navController.navigate(Clone) },
                            )
                        }
                        composable<Files> {
                            val lockActions = dotnoteViewModel { LockActionsViewModel(it) }
                            FilesScreen(
                                onOpenNote = { path ->
                                    // A locked note while the vault is locked asks for the password first (5.2).
                                    navController.navigate(if (lockActions.needsUnlock(path)) Unlock(path.value) else Editor(path.value))
                                },
                                onMoveItem = { path -> navController.navigate(MoveTo(path.value)) },
                                onManageVaults = { navController.navigateToTab(MainTab.Vaults) },
                                onCloneFromGit = { navController.navigate(Clone) },
                                onSearch = { navController.navigate(Search) },
                                onSync = { navController.navigate(Sync) },
                                onDailyNote = onDailyNote,
                                onLockNote = { path ->
                                    lockActions.toggleLock(
                                        path,
                                        onNeedsPassword = { navController.navigate(SetPassword(path.value)) },
                                        onNeedsUnlock = { navController.navigate(Unlock(path.value, toggleLock = true)) },
                                    )
                                },
                            )
                        }
                        composable<MoveTo> { entry ->
                            MoveToScreen(path = entry.toRoute<MoveTo>().path, onDone = { navController.popBackStack() })
                        }
                        composable<Unlock> { entry ->
                            val route = entry.toRoute<Unlock>()
                            UnlockScreen(
                                path = route.path,
                                toggleLock = route.toggleLock,
                                onDone = {
                                    if (route.toggleLock) {
                                        navController.popBackStack()
                                    } else {
                                        // Replace the unlock screen, so Back from the editor returns to Files.
                                        navController.navigate(Editor(route.path)) { popUpTo<Unlock> { inclusive = true } }
                                    }
                                },
                                onCancel = { navController.popBackStack() },
                            )
                        }
                        composable<SetPassword> { entry ->
                            SetPasswordScreen(notePath = entry.toRoute<SetPassword>().path, onDone = { navController.popBackStack() })
                        }
                        composable<ChangePassword> {
                            ChangePasswordScreen(onDone = { navController.popBackStack() })
                        }
                        composable<Search> {
                            val lockActions = dotnoteViewModel { LockActionsViewModel(it) }
                            SearchScreen(
                                onOpenNote = { path ->
                                    navController.navigate(if (lockActions.needsUnlock(path)) Unlock(path.value) else Editor(path.value))
                                },
                                onBack = { navController.popBackStack() },
                                onOpenNoteAt = { path, start, end ->
                                    navController.navigate(
                                        if (lockActions.needsUnlock(path)) {
                                            Unlock(path.value)
                                        } else {
                                            Editor(path.value, selectStart = start, selectEnd = end)
                                        },
                                    )
                                },
                            )
                        }
                        composable<Sync> {
                            SyncScreen(
                                onCloneFromGit = { navController.navigate(Clone) },
                                onBack = { navController.popBackStack() },
                            )
                        }
                        composable<Trash> {
                            TrashScreen(onBack = { navController.popBackStack() })
                        }
                        composable<Clone> {
                            CloneScreen(
                                // The new vault is open: show its files, with nothing to go back to (like Welcome).
                                onCloned = { navController.navigate(Files) { popUpTo(navController.graph.id) { inclusive = true } } },
                                onBack = { navController.popBackStack() },
                            )
                        }
                        composable<Vaults> {
                            VaultsScreen(
                                navigation =
                                    VaultNavigation(
                                        onOpenFiles = { navController.navigateToTab(MainTab.Files) },
                                        onCloneFromGit = { navController.navigate(Clone) },
                                        onTrash = { navController.navigate(Trash) },
                                        onSyncSettings = { navController.navigate(Sync) },
                                        onNotesPassword = { hasPassword ->
                                            navController.navigate(if (hasPassword) ChangePassword else SetPassword(null))
                                        },
                                        onNoVaultLeft = {
                                            navController.navigate(Welcome()) { popUpTo(navController.graph.id) { inclusive = true } }
                                        },
                                    ),
                            )
                        }
                        composable<Editor> { entry ->
                            val lockActions = dotnoteViewModel { LockActionsViewModel(it) }
                            val route = entry.toRoute<Editor>()
                            EditorScreen(
                                path = route.path,
                                compose = route.compose,
                                selection = if (route.selectStart >= 0) route.selectStart to route.selectEnd else null,
                                onBack = { navController.popBackStack() },
                                onMove = { path -> navController.navigate(MoveTo(path.value)) },
                                onOpenNote = { path ->
                                    navController.navigate(if (lockActions.needsUnlock(path)) Unlock(path.value) else Editor(path.value))
                                },
                                onSwitchNote = { path ->
                                    navController.navigate(
                                        if (lockActions.needsUnlock(path)) Unlock(path.value) else Editor(path.value, instant = true),
                                    ) {
                                        popUpTo<Editor> { inclusive = true }
                                    }
                                },
                                onNeedsUnlock = { path ->
                                    navController.navigate(Unlock(path.value)) { popUpTo<Editor> { inclusive = true } }
                                },
                                onLockNote = { path ->
                                    lockActions.toggleLock(
                                        path,
                                        onNeedsPassword = { navController.navigate(SetPassword(path.value)) },
                                        onNeedsUnlock = { navController.navigate(Unlock(path.value, toggleLock = true)) },
                                        // Locked or unlocked: the file has a new name, so reopen the editor on it.
                                        onDone = { newPath ->
                                            navController.navigate(Editor(newPath.value)) { popUpTo<Editor> { inclusive = true } }
                                        },
                                    )
                                },
                            )
                        }
                    }
                }
            }

            // On a phone (no rail): one bottom nav shared by the four tabs, floating over them. Its
            // circle slides to the new tab while the screens slide underneath. It leaves with its tab
            // (fades as the next screen covers it) and comes back with it.
            AnimatedVisibility(
                visible = !rail && currentTab != null && !WindowInsets.isImeVisible,
                modifier = Modifier.align(Alignment.BottomCenter),
                enter = fadeIn(tween(NAV_FADE_MILLIS, delayMillis = NAV_FADE_MILLIS)) + slideInHorizontally(slideSpec) { -it / PARALLAX },
                exit = fadeOut(tween(NAV_FADE_MILLIS)) + slideOutHorizontally(slideSpec) { -it / PARALLAX },
            ) {
                BottomNav(
                    tabs = MainTab.entries,
                    selectedTab = shownTab,
                    onTabClick = navController::navigateToTab,
                    backdropModifier = Modifier.dimmedChrome(dimmed, fadeIn = true),
                    pillModifier = Modifier.clip(Dotline.radius.pill).dimmedChrome(dimmed),
                    onCreate = onCreate,
                    createExpanded = createExpanded,
                )
            }
            // The status bar strip is outside the tab screens too: dim it with them.
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .windowInsetsTopHeight(WindowInsets.statusBars)
                    .dimmedChrome(dimmed),
            )
        }
    }
}

/** How long a screen takes to slide in or out. */
private const val SLIDE_MILLIS = 320
private val slideSpec = tween<IntOffset>(durationMillis = SLIDE_MILLIS, easing = FastOutSlowInEasing)

/** The screen underneath moves this fraction of its width (1/4) while another covers it. */
private const val PARALLAX = 4

/** The bottom nav fades in this long (after waiting as long, so it doesn't show over the closing screen). */
private const val NAV_FADE_MILLIS = 150

/** Both ends are tabs (the bottom nav was used), so both screens slide. */
private fun AnimatedContentTransitionScope<NavBackStackEntry>.isTabSwitch(): Boolean =
    tabOf(initialState.destination) != null && tabOf(targetState.destination) != null

/** The screen coming in is an editor opened from a tab of open notes: no slide. */
private fun AnimatedContentTransitionScope<NavBackStackEntry>.opensInstantly(): Boolean =
    targetState.destination.hasRoute<Editor>() && targetState.toRoute<Editor>().instant

/** The tab a destination belongs to, or `null` for other screens (editor, sheets, welcome…). */
private fun tabOf(destination: NavDestination): MainTab? =
    when {
        destination.hasRoute<Files>() -> MainTab.Files
        destination.hasRoute<Vaults>() -> MainTab.Vaults
        else -> null
    }

/**
 * Which way a forward navigation slides. Tab to tab: toward the tab's side of the bar.
 * Anything else (opening a note, a setting): the new screen comes from the right.
 */
private fun AnimatedContentTransitionScope<NavBackStackEntry>.slideDirection(): SlideDirection {
    val from = tabOf(initialState.destination)?.ordinal
    val to = tabOf(targetState.destination)?.ordinal
    return if (from != null && to != null && to < from) SlideDirection.End else SlideDirection.Start
}
