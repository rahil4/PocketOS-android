package app.pocketos.board.ui

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.HorizontalDivider
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.pocketos.board.ui.theme.board
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import app.pocketos.board.R
import app.pocketos.board.ui.calendar.CalendarScreen
import app.pocketos.board.ui.cases.CaseScreen
import app.pocketos.board.ui.customers.CustomerScreen
import app.pocketos.board.ui.customers.CustomersScreen
import app.pocketos.board.ui.evening.EveningScreen
import app.pocketos.board.ui.home.AttentionScreen
import app.pocketos.board.ui.home.HomeScreen
import app.pocketos.board.ui.search.SearchScreen
import app.pocketos.board.ui.chat.ChatScreen
import app.pocketos.board.domain.NavTarget
import app.pocketos.board.ui.settings.SettingsScreen
import app.pocketos.board.ui.inbox.InboxScreen
import app.pocketos.board.ui.warehouse.WarehouseScreen
import app.pocketos.board.ui.tags.TagScreen
import app.pocketos.board.ui.trash.TrashScreen
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.SharingStarted
import androidx.lifecycle.viewModelScope
import app.pocketos.board.data.repo.SettingsRepository
import app.pocketos.board.data.repo.ItemRepository
import app.pocketos.board.data.repo.TaskRepository
import app.pocketos.board.domain.Digits

private enum class Tab(val route: String, val label: Int, val icon: Int) {
    Customers("customers", R.string.tab_customers, R.drawable.ic_tab_people),
    Calendar("calendar", R.string.tab_calendar, R.drawable.ic_cal),
    Home("home", R.string.tab_home, R.drawable.ic_tab_home),
    Warehouse("warehouse", R.string.tab_warehouse, R.drawable.ic_tab_warehouse),
    Inbox("inbox", R.string.tab_inbox, R.drawable.ic_tab_inbox),
}

private const val CUSTOMER = "customer/{id}"
private const val CASE = "case/{id}"
private const val TRASH = "trash"
private const val INBOX = "inbox"
private const val ATTENTION = "attention"
private const val EVENING = "evening"
private const val SEARCH = "search?q={q}"
private const val CHAT = "chat"
private const val SETTINGS = "settings"
private const val TAG = "tag/{name}"

@HiltViewModel
class RootViewModel @Inject constructor(
    val messenger: UiMessenger,
    val calendarTarget: app.pocketos.board.ui.calendar.CalendarTarget,
    val launch: LaunchRequests,
    settings: SettingsRepository,
    items: ItemRepository,
    tasks: TaskRepository,
) : ViewModel() {
    val settings = settings.state
    val inboxCount = items.observeInboxCount().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)
    val warehouseCount = tasks.observeUnscheduledCount().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)
}

@Composable
fun BoardRoot(root: RootViewModel = hiltViewModel()) {
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val current = backStack?.destination?.route
    val snackbar = remember { SnackbarHostState() }
    val settings by root.settings.collectAsStateWithLifecycle()
    val inboxCount by root.inboxCount.collectAsStateWithLifecycle()
    val warehouseCount by root.warehouseCount.collectAsStateWithLifecycle()
    val tabs = settings.navOrder.mapNotNull { route -> Tab.entries.find { it.route == route } }

    LaunchedEffect(Unit) {
        root.messenger.events.collect { msg ->
            snackbar.currentSnackbarData?.dismiss()
            val result = snackbar.showSnackbar(msg.text, msg.actionLabel, duration = SnackbarDuration.Long)
            if (result == SnackbarResult.ActionPerformed) msg.action?.let { act -> root.messenger.scope.launch { act() } }
        }
    }

    // اعلان، ویجت و اشتراک: مقصد را باز می‌کنند.
    LaunchedEffect(Unit) {
        root.launch.route.collect { r ->
            if (r != null) {
                val dest = when (r) {
                    "home" -> Tab.Home.route
                    "calendar" -> Tab.Calendar.route
                    "customers" -> Tab.Customers.route
                    "evening" -> EVENING
                    "settings" -> SETTINGS
                    else -> null
                }
                if (dest != null) {
                    nav.navigate(dest) {
                        if (dest == Tab.Home.route || dest == Tab.Calendar.route || dest == Tab.Customers.route) popUpTo(nav.graph.findStartDestination().id)
                        launchSingleTop = true
                    }
                }
                root.launch.route.value = null
            }
        }
    }

    // صفحه‌های زیرمجموعهٔ «متقاضی‌ها» تب متقاضی‌ها را روشن نگه می‌دارند.
    val inCustomers = current == Tab.Customers.route || current == CUSTOMER || current == CASE || current == TRASH || current == TAG

    var snackbarBounds by remember { mutableStateOf<Rect?>(null) }
    Box(Modifier.fillMaxSize().pointerInput(snackbar) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            if (snackbar.currentSnackbarData != null && snackbarBounds?.contains(down.position) == false) {
                snackbar.currentSnackbarData?.dismiss()
            }
        }
    }) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            Column(Modifier.background(MaterialTheme.colorScheme.surface)) {
                HorizontalDivider(color = MaterialTheme.board.line)
                BoxWithConstraints(Modifier.fillMaxWidth().navigationBarsPadding()) {
                    val width = maxWidth / tabs.size
                    val activeIndex = tabs.indexOfFirst { tab ->
                        when (tab) {
                            Tab.Customers -> inCustomers
                            else -> current == tab.route
                        }
                    }
                    val offset by animateDpAsState(
                        targetValue = width * activeIndex.coerceAtLeast(0),
                        animationSpec = tween(220), label = "navigation-indicator",
                    )
                    if (activeIndex >= 0) {
                        Box(Modifier.offset(x = offset).width(width).padding(top = 7.dp), contentAlignment = Alignment.TopCenter) {
                            Box(Modifier.width(52.dp).height(36.dp).clip(RoundedCornerShape(50)).background(MaterialTheme.board.accentSoft))
                        }
                    }
                    Row(Modifier.fillMaxWidth()) {
                        tabs.forEach { tab ->
                            val on = when (tab) {
                                Tab.Customers -> inCustomers
                                else -> current == tab.route
                            }
                            val count = when (tab) { Tab.Inbox -> inboxCount; Tab.Warehouse -> warehouseCount; else -> 0 }
                            val label = stringResource(tab.label)
                            val color = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.board.muted
                            Column(
                                Modifier.weight(1f).defaultMinSize(minHeight = 64.dp).semantics(mergeDescendants = true) {
                                    selected = on
                                    contentDescription = if (count > 0) "$label، ${Digits.fa(count)} مورد" else label
                                }.clickable {
                                    if (tab == Tab.Home) {
                                        if (!nav.popBackStack(Tab.Home.route, inclusive = false)) {
                                            nav.navigate(Tab.Home.route) { launchSingleTop = true }
                                        }
                                    } else {
                                        nav.navigate(tab.route) {
                                            popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                            launchSingleTop = true
                                            restoreState = tab != Tab.Customers && tab != Tab.Inbox
                                        }
                                    }
                                }.padding(top = 7.dp, bottom = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Box(Modifier.width(52.dp).height(36.dp), contentAlignment = Alignment.Center) {
                                    Icon(painterResource(tab.icon), contentDescription = null, tint = color, modifier = Modifier.size(if (tab == Tab.Home) 30.dp else 24.dp))
                                    if (count > 0) {
                                        Box(Modifier.align(Alignment.TopEnd).clip(RoundedCornerShape(50))
                                            .background(MaterialTheme.colorScheme.primary).defaultMinSize(minWidth = 17.dp, minHeight = 17.dp)
                                            .padding(horizontal = 3.dp), contentAlignment = Alignment.Center) {
                                            Text(if (count > 99) "+۹۹" else Digits.fa(count), color = MaterialTheme.colorScheme.onPrimary, fontSize = 10.sp, lineHeight = 12.sp)
                                        }
                                    }
                                }
                                Text(label, color = color, style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (on) FontWeight.Bold else FontWeight.Normal, maxLines = 1)
                            }
                        }
                    }
                }
            }
        },
    ) { padding ->
        NavHost(nav, startDestination = Tab.Home.route, modifier = Modifier.padding(padding)) {
            composable(Tab.Home.route) {
                HomeScreen(
                    onOpenCustomer = { nav.navigate("customer/$it") },
                    onOpenCase = { nav.navigate("case/$it") },
                    onOpenTag = { nav.navigate("tag/" + Uri.encode(it)) },
                    onOpenAttention = { nav.navigate(ATTENTION) },
                    onOpenTomorrow = { day ->
                        root.calendarTarget.request.value = day
                        nav.navigate(Tab.Calendar.route) { launchSingleTop = true }
                    },
                    onOpenEvening = { nav.navigate(EVENING) },
                    onOpenSearch = { nav.navigate("search?q=") },
                    onOpenChat = { nav.navigate(CHAT) },
                    onOpenSettings = { nav.navigate(SETTINGS) },
                )
            }
            composable(ATTENTION) {
                AttentionScreen(
                    onBack = { nav.popBackStack() }, onOpenCustomer = { nav.navigate("customer/$it") },
                    onOpenCase = { nav.navigate("case/$it") }, onOpenTag = { nav.navigate("tag/" + Uri.encode(it)) },
                )
            }
            composable(CHAT) {
                ChatScreen(
                    onBack = { nav.popBackStack() },
                    onNavigate = { t ->
                        when (t) {
                            is NavTarget.Case -> nav.navigate("case/${t.id}")
                            is NavTarget.Customer -> nav.navigate("customer/${t.id}")
                            NavTarget.Inbox -> nav.navigate(INBOX)
                            is NavTarget.Tag -> nav.navigate("tag/" + Uri.encode(t.tag))
                            is NavTarget.Search -> nav.navigate("search?q=" + Uri.encode(t.q))
                        }
                    },
                )
            }
            composable(SETTINGS) { SettingsScreen(onBack = { nav.popBackStack() }, onOpenTrash = { nav.navigate(TRASH) }) }
            composable(EVENING) { EveningScreen(onBack = { nav.popBackStack() }) }
            composable(SEARCH, arguments = listOf(navArgument("q") { type = NavType.StringType; defaultValue = "" })) {
                SearchScreen(
                    onBack = { nav.popBackStack() }, onOpenCustomer = { nav.navigate("customer/$it") },
                    onOpenCase = { nav.navigate("case/$it") }, onOpenTag = { nav.navigate("tag/" + Uri.encode(it)) },
                    onOpenInbox = { nav.navigate(INBOX) },
                )
            }
            composable(Tab.Calendar.route) {
                CalendarScreen(onOpenCustomer = { nav.navigate("customer/$it") }, onOpenCase = { nav.navigate("case/$it") })
            }
            composable(Tab.Customers.route) {
                CustomersScreen(
                    onOpenCustomer = { nav.navigate("customer/$it") },
                    onOpenCase = { nav.navigate("case/$it") },
                    onOpenTrash = { nav.navigate(TRASH) },
                    onOpenInbox = { nav.navigate(INBOX) },
                )
            }
            composable(CUSTOMER, arguments = listOf(navArgument("id") { type = NavType.LongType })) {
                CustomerScreen(
                    onBack = { nav.popBackStack() }, onOpenCase = { nav.navigate("case/$it") },
                    onOpenTag = { nav.navigate("tag/" + Uri.encode(it)) },
                )
            }
            composable(CASE, arguments = listOf(navArgument("id") { type = NavType.LongType })) {
                CaseScreen(
                    onBack = { nav.popBackStack() }, onOpenCustomer = { nav.navigate("customer/$it") },
                    onOpenTag = { nav.navigate("tag/" + Uri.encode(it)) },
                )
            }
            composable(TRASH) { TrashScreen(onBack = { nav.popBackStack() }) }
            composable(Tab.Warehouse.route) {
                WarehouseScreen(onOpenCustomer = { nav.navigate("customer/$it") }, onOpenTag = { nav.navigate("tag/" + Uri.encode(it)) })
            }
            composable(INBOX) { InboxScreen(onBack = { nav.popBackStack() }, onOpenTag = { nav.navigate("tag/" + Uri.encode(it)) }) }
            composable(TAG, arguments = listOf(navArgument("name") { type = NavType.StringType })) {
                TagScreen(onBack = { nav.popBackStack() })
            }
        }
    }
    val currentSnackbar = snackbar.currentSnackbarData
    var lastSnackbar by remember { mutableStateOf<SnackbarData?>(null) }
    if (currentSnackbar != null) lastSnackbar = currentSnackbar
    LaunchedEffect(currentSnackbar) {
        if (currentSnackbar != null) {
            delay(if (currentSnackbar.visuals.actionLabel != null) 10_000L else 4_000L)
            currentSnackbar.dismiss()
        }
    }
    AnimatedVisibility(
        visible = currentSnackbar != null,
        modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp)
            .onGloballyPositioned { snackbarBounds = it.boundsInRoot() },
        enter = slideInHorizontally { it }, exit = slideOutHorizontally { it },
    ) { lastSnackbar?.let { Snackbar(snackbarData = it) } }
    }
}
