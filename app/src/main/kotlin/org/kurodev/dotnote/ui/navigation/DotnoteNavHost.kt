/**
 * The app's navigation graph: which composable shows for each route in [Routes.kt].
 *
 * The start destination depends on [StartScreen]: the files of the last vault, or the
 * welcome screen. Opening a vault from the welcome screen replaces it, so Back doesn't
 * return to the welcome screen.
 */
package org.kurodev.dotnote.ui.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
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
                    enter = fadeIn(tween(PageTransitions.BAR_MILLIS)) + expandHorizontally(PageTransitions.spec()),
                    exit = fadeOut(tween(PageTransitions.BAR_MILLIS)) + shrinkHorizontally(PageTransitions.spec()),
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
                        // See PageTransitions: tabs switch in place, any other screen slides in from the right.
                        enterTransition = { PageTransitions.run { enter() } },
                        exitTransition = { PageTransitions.run { exit() } },
                        popEnterTransition = { PageTransitions.run { popEnter() } },
                        popExitTransition = { PageTransitions.run { popExit() } },
                        predictivePopEnterTransition = { PageTransitions.run { gestureEnter() } },
                        predictivePopExitTransition = { PageTransitions.run { gestureExit() } },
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
            // circle slides to the new tab while the screens switch in place. It leaves with its tab
            // (fades as the next screen covers it) and comes back with it.
            AnimatedVisibility(
                visible = !rail && currentTab != null && !WindowInsets.isImeVisible,
                modifier = Modifier.align(Alignment.BottomCenter),
                enter = fadeIn(tween(PageTransitions.BAR_MILLIS)),
                exit = fadeOut(tween(PageTransitions.BAR_MILLIS)),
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

/** The tab a destination belongs to, or `null` for other screens (editor, sheets, welcome…). */
internal fun tabOf(destination: NavDestination): MainTab? =
    when {
        destination.hasRoute<Files>() -> MainTab.Files
        destination.hasRoute<Vaults>() -> MainTab.Vaults
        else -> null
    }
