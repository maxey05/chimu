package com.chimu.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.chimu.ChimuApp
import com.chimu.Identity
import com.chimu.Supa
import com.chimu.ui.theme.chimu
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.status.SessionStatus
import kotlin.math.abs
import kotlinx.coroutines.launch
import com.chimu.SampleData

/** Route id for "add a new one" on the entry and wallet forms. */
const val NEW_ID = "new"

private const val HOME = "home"
private const val GROUP = "group"
private const val GROUP_ADD = "group_add"
private const val GROUP_OPTIONS = "group_options"
private const val GROUP_FEED = "group_feed"
private const val GROUP_TXN = "group_txn"
private const val PROFILE = "profile"
private const val WALLETS = "wallets"
private const val BUDGETS = "budgets"
private const val INBOX = "inbox"
private const val AUTO_LOG = "autolog"
private const val TXN_FORM = "txn"
private const val WALLET_FORM = "wallet"
private const val BUDGET_FORM = "budget"
private const val RECURRING = "recurring"
private const val RECURRING_FORM = "recurring_item"
private const val GOALS = "goals"
private const val GOAL_FORM = "goal"
private const val GOAL_ADD = "goal_add"

private val EaseOutExpo = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

/**
 * The four tabs are not four routes any more. They are the pages of one pager that lives at [HOME] (v8), so a swipe
 * moves the whole screen as one strip and the next tab is already there under the finger. Forms and the other
 * screens are still routes of their own and open over it.
 */
private val TAB_ROUTES = setOf(HOME)

/**
 * The tabs' destination. Moving between tabs has no route change at all (the pager slides), and opening or leaving a form
 * still uses the normal transitions.
 */
private fun NavGraphBuilder.tab(route: String, content: @Composable (NavBackStackEntry) -> Unit) {
    composable(
        route = route,
        enterTransition = { if (initialState.destination.route in TAB_ROUTES) EnterTransition.None else null },
        exitTransition = { if (targetState.destination.route in TAB_ROUTES) ExitTransition.None else null },
        popEnterTransition = { if (initialState.destination.route in TAB_ROUTES) EnterTransition.None else null },
        popExitTransition = { if (targetState.destination.route in TAB_ROUTES) ExitTransition.None else null },
    ) { entry -> content(entry) }
}

/**
 * Decides what the person sees: setup help, the sign-in screen, or the app, with the animated loading screen
 * laid over it when the app starts.
 *
 * Being signed in comes from [com.chimu.Account], which is remembered on the phone. That is what
 * lets the app open straight into the user's data with no network (it is offline-first), while
 * supabase-kt restores and refreshes the real session in the background.
 *
 * The loading screen ([LaunchSplash]) sits on top while the screen underneath gets ready, then fades away over it.
 * "Ready" means what the person would otherwise have waited for with a spinner: their data open, or the sign-in
 * screen decided on.
 */
@Composable
fun ChimuRoot() {
    if (!Supa.isConfigured) {
        // Developer setup help: nothing to wait for, so no loading screen.
        LaunchedEffect(Unit) { LaunchGate.handOver() }
        SetupNeededScreen()
        return
    }

    val app = LocalContext.current.applicationContext as ChimuApp
    val status by Supa.client.auth.sessionStatus.collectAsState()
    val identity by app.account.identity.collectAsState()
    val openOwner by app.repo.openOwner.collectAsState()

    // A fresh sign-in, sign-up or restored session: remember who it is.
    LaunchedEffect(status) {
        (status as? SessionStatus.Authenticated)?.let { app.account.signedIn(it.session) }
    }

    val signedIn = identity
    Box(Modifier.fillMaxSize()) {
        when {
            signedIn != null -> MainShell(app, signedIn)
            status is SessionStatus.Initializing -> Splash()
            else -> AuthScreen()
        }
        val ready = if (signedIn != null) openOwner == signedIn.userId else status !is SessionStatus.Initializing
        LaunchSplash(ready)
    }
}

@Composable
private fun MainShell(app: ChimuApp, identity: Identity) {
    val openOwner by app.repo.openOwner.collectAsState()
    LaunchedEffect(identity.userId) {
        app.repo.open(identity.userId)
        app.sync.start(identity.userId) // shows what the phone remembers, then syncs once
        SampleData.loadOnceAfterSignIn(app) // TEMPORARY: debug builds only, see SampleData.kt
    }
    if (openOwner != identity.userId) {
        Splash()
        return
    }

    val nav = rememberNavController()
    val route = nav.currentBackStackEntryAsState().value?.destination?.route
    // The tabs are the pages of one pager (v8). It is kept here, above the NavHost, so it remembers which tab was open
    // while a form or another screen is on top.
    val tabPager = rememberPagerState(initialPage = NavTab.HOME.ordinal, pageCount = { NavTab.entries.size })
    val selectedTab = if (route == HOME) NavTab.entries[tabPager.currentPage] else null
    val onTab = selectedTab != null

    // The + button's two jobs. The scanner lives here (not on Home) so it works from every tab.
    val scanner = rememberReceiptScanner(app)
    var showAdd by remember { mutableStateOf(false) }
    val snackbars = remember { SnackbarHostState() }
    LaunchedEffect(scanner.busy) { if (scanner.busy) snackbars.showSnackbar("Saving the photo...") }
    LaunchedEffect(scanner.message) { scanner.message?.let { snackbars.showSnackbar(it) } }
    LaunchedEffect(scanner.error) { scanner.error?.let { snackbars.showSnackbar(it) } }

    // Things waiting for the person: Inbox items, and a failed sync (RULES 20: errors stay visible).
    val inbox by app.repo.inbox.collectAsState()
    val sync by app.sync.status.collectAsState()
    val attention = inbox.size + if (sync.error != null) 1 else 0

    // Changing tab, by a tap on the bar or the Home "See all" link, slides the pager there. A swipe is the pager's own
    // drag: the screens move together with the finger, and letting go snaps to the nearest tab (never skipping one).
    // With Android's animations off it just switches. Back from any other tab goes to Home, as it always did.
    val reduceMotion = rememberReduceMotion()
    val scope = rememberCoroutineScope()
    fun goToTab(tab: NavTab) {
        scope.launch {
            if (reduceMotion) {
                tabPager.scrollToPage(tab.ordinal)
            } else {
                val steps = abs(tab.ordinal - tabPager.currentPage)
                tabPager.animateScrollToPage(tab.ordinal, animationSpec = tween(300 + 120 * steps, easing = EaseOutExpo))
            }
        }
    }
    BackHandler(enabled = onTab && tabPager.currentPage != NavTab.HOME.ordinal) { goToTab(NavTab.HOME) }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbars, modifier = Modifier.padding(bottom = if (onTab) NavInset - 24.dp else 0.dp)) },
    ) { padding ->
        // Home and Transactions have a lavender wash at the top. The screen is padded below the status bar, so the wash
        // used to start under it and left a white strip across the top. This strip carries the wash's top colour up behind
        // the status bar, so the two meet with no seam. Other screens keep a white top; it fades between the two (v7).
        val washTop = MaterialTheme.chimu.topWash[0]
        val statusStrip by animateColorAsState(
            targetValue = if (selectedTab == NavTab.HOME || selectedTab == NavTab.TRANSACTIONS || selectedTab == NavTab.DASHBOARD) washTop else Color.White,
            animationSpec = tween(if (reduceMotion) 0 else 300),
            label = "statusStrip",
        )
        Box(Modifier.fillMaxWidth().height(padding.calculateTopPadding()).background(statusStrip))
        Box(Modifier.fillMaxSize().padding(padding)) {
        CompositionLocalProvider(LocalNavInset provides (if (onTab) NavInset else 0.dp)) {
        NavHost(nav, startDestination = HOME) {
            tab(HOME) {
                HorizontalPager(
                    state = tabPager,
                    modifier = Modifier.fillMaxSize(),
                    beyondViewportPageCount = 1, // the next tab is ready before it is swiped to
                    key = { it },
                ) { page ->
                    when (NavTab.entries[page]) {
                        NavTab.HOME -> HomeScreen(
                            app,
                            identity,
                            attention = attention,
                            onBalanceDetails = { nav.navigate(WALLETS) },
                            onProfile = { nav.navigate(PROFILE) },
                            onInbox = { nav.navigate(INBOX) },
                            onAutoLog = { nav.navigate(AUTO_LOG) },
                            onSeeAll = { goToTab(NavTab.TRANSACTIONS) },
                            onOpenTxn = { id -> nav.navigate("$TXN_FORM/$id") },
                        )
                        NavTab.TRANSACTIONS -> TransactionsScreen(
                            app,
                            onOpen = { id -> nav.navigate("$TXN_FORM/$id") },
                        )
                        NavTab.DASHBOARD -> DashboardScreen(
                            app,
                            identity,
                            onBudgets = { nav.navigate(BUDGETS) },
                            onRecurring = { nav.navigate(RECURRING) },
                            onGoals = { nav.navigate(GOALS) },
                            active = tabPager.currentPage == NavTab.DASHBOARD.ordinal,
                        )
                        NavTab.GROUP -> GroupScreen(
                            app,
                            onAdd = { mode -> nav.navigate("$GROUP_ADD/${mode.name}") },
                            onOpenGroup = { id -> nav.navigate("$GROUP_OPTIONS/$id") },
                        )
                    }
                }
            }
            composable(
                route = "$GROUP_ADD/{mode}",
                arguments = listOf(navArgument("mode") { type = NavType.StringType }),
            ) { entry ->
                val mode = AddGroupMode.values().firstOrNull { it.name == entry.arguments?.getString("mode") } ?: AddGroupMode.Join
                AddGroupScreen(app, mode, onClose = { nav.popBackStack() })
            }
            composable(
                route = "$GROUP_OPTIONS/{id}",
                arguments = listOf(navArgument("id") { type = NavType.StringType }),
            ) { entry ->
                val id = entry.arguments?.getString("id") ?: ""
                GroupOptionsScreen(app, id, onBack = { nav.popBackStack() }, onOpenFeed = { nav.navigate("$GROUP_FEED/$id") })
            }
            composable(
                route = "$GROUP_FEED/{id}",
                arguments = listOf(navArgument("id") { type = NavType.StringType }),
            ) { entry ->
                GroupFeedScreen(
                    app,
                    entry.arguments?.getString("id") ?: "",
                    onBack = { nav.popBackStack() },
                    onOpenOwn = { txnId -> nav.navigate("$TXN_FORM/$txnId") },
                    onOpenShared = { txnId -> nav.navigate("$GROUP_TXN/$txnId") },
                )
            }
            composable(
                route = "$GROUP_TXN/{id}",
                arguments = listOf(navArgument("id") { type = NavType.StringType }),
            ) { entry ->
                GroupTxnScreen(app, entry.arguments?.getString("id") ?: "", onClose = { nav.popBackStack() })
            }
            // Profile is not a tab: it opens from Home's account menu, slides in like any other screen and has a back arrow.
            composable(PROFILE) {
                ProfileScreen(
                    app,
                    identity,
                    onWallets = { nav.navigate(WALLETS) },
                    onInbox = { nav.navigate(INBOX) },
                    onAutoLog = { nav.navigate(AUTO_LOG) },
                    onBack = { nav.popBackStack() },
                )
            }
            composable(INBOX) {
                InboxScreen(
                    app,
                    onBack = { nav.popBackStack() },
                    onOpen = { id -> nav.navigate("$TXN_FORM/$id") },
                    onAutoLog = { nav.navigate(AUTO_LOG) },
                )
            }
            composable(AUTO_LOG) { AutoLogScreen(app, onBack = { nav.popBackStack() }) }

            composable(
                route = "$TXN_FORM/{id}",
                arguments = listOf(navArgument("id") { type = NavType.StringType }),
            ) { entry ->
                TxnFormScreen(app, entry.arguments?.getString("id") ?: NEW_ID, onClose = { nav.popBackStack() })
            }
            composable(WALLETS) {
                WalletsScreen(
                    app,
                    onBack = { nav.popBackStack() },
                    onOpen = { id -> nav.navigate("$WALLET_FORM/$id") },
                )
            }
            composable(
                route = "$WALLET_FORM/{id}",
                arguments = listOf(navArgument("id") { type = NavType.StringType }),
            ) { entry ->
                WalletFormScreen(app, entry.arguments?.getString("id") ?: NEW_ID, onClose = { nav.popBackStack() })
            }
            composable(BUDGETS) {
                BudgetsScreen(
                    app,
                    identity,
                    onBack = { nav.popBackStack() },
                    onOpen = { id -> nav.navigate("$BUDGET_FORM/$id") },
                )
            }
            composable(
                route = "$BUDGET_FORM/{id}",
                arguments = listOf(navArgument("id") { type = NavType.StringType }),
            ) { entry ->
                BudgetFormScreen(app, identity, entry.arguments?.getString("id") ?: NEW_ID, onClose = { nav.popBackStack() })
            }
            composable(RECURRING) {
                RecurringScreen(
                    app,
                    identity,
                    onBack = { nav.popBackStack() },
                    onOpen = { id -> nav.navigate("$RECURRING_FORM/$id") },
                )
            }
            composable(
                route = "$RECURRING_FORM/{id}",
                arguments = listOf(navArgument("id") { type = NavType.StringType }),
            ) { entry ->
                RecurringFormScreen(app, identity, entry.arguments?.getString("id") ?: NEW_ID, onClose = { nav.popBackStack() })
            }
            composable(GOALS) {
                GoalsScreen(
                    app,
                    identity,
                    onBack = { nav.popBackStack() },
                    onOpen = { id -> nav.navigate("$GOAL_FORM/$id") },
                    onAddTo = { id -> nav.navigate("$GOAL_ADD/$id") },
                )
            }
            composable(
                route = "$GOAL_FORM/{id}",
                arguments = listOf(navArgument("id") { type = NavType.StringType }),
            ) { entry ->
                GoalFormScreen(app, entry.arguments?.getString("id") ?: NEW_ID, onClose = { nav.popBackStack() })
            }
            composable(
                route = "$GOAL_ADD/{id}",
                arguments = listOf(navArgument("id") { type = NavType.StringType }),
            ) { entry ->
                AddToGoalScreen(app, entry.arguments?.getString("id") ?: "", onClose = { nav.popBackStack() })
            }
        }
        }
        if (onTab) {
            FloatingNav(
                selected = selectedTab,
                attention = attention,
                onSelect = { tab -> goToTab(tab) },
                onAdd = { showAdd = true },
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
        if (showAdd) {
            AddSheet(
                onDismiss = { showAdd = false },
                onScan = { showAdd = false; scanner.open() },
                onAddTransaction = { showAdd = false; nav.navigate("$TXN_FORM/$NEW_ID") },
            )
        }
        }
    }
}
