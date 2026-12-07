package com.studentbudget.tracker.ui

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.studentbudget.tracker.R
import com.studentbudget.tracker.model.AppRoute
import com.studentbudget.tracker.ui.components.LevelChip
import com.studentbudget.tracker.ui.components.LevelUpCelebration
import com.studentbudget.tracker.ui.components.XpProgress
import com.studentbudget.tracker.ui.components.onColorFor
import com.studentbudget.tracker.ui.screens.AdvisorScreen
import com.studentbudget.tracker.ui.screens.ExpensesScreen
import com.studentbudget.tracker.ui.screens.HomeScreen
import com.studentbudget.tracker.ui.screens.SavingsScreen
import com.studentbudget.tracker.ui.screens.SettingsScreen
import com.studentbudget.tracker.ui.theme.BudgetTheme
import com.studentbudget.tracker.ui.theme.StudentBudgetTheme

private const val TAB_FADE_IN_MS = 150
private const val TAB_FADE_OUT_MS = 90

private data class NavDestinationItem(
    val route: AppRoute,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val PRIMARY_NAV_ITEMS = listOf(
    NavDestinationItem(
        route = AppRoute.Home,
        labelRes = R.string.nav_home,
        selectedIcon = Icons.Filled.Home,
        unselectedIcon = Icons.Outlined.Home,
        testTag = "nav_home"
    ),
    NavDestinationItem(
        route = AppRoute.Expenses,
        labelRes = R.string.nav_expenses,
        selectedIcon = Icons.AutoMirrored.Filled.ReceiptLong,
        unselectedIcon = Icons.AutoMirrored.Outlined.ReceiptLong,
        testTag = "nav_expenses"
    ),
    NavDestinationItem(
        route = AppRoute.Savings,
        labelRes = R.string.nav_savings,
        selectedIcon = Icons.Filled.Savings,
        unselectedIcon = Icons.Outlined.Savings,
        testTag = "nav_savings"
    ),
    NavDestinationItem(
        route = AppRoute.Advisor,
        labelRes = R.string.nav_advisor,
        selectedIcon = Icons.Filled.AutoAwesome,
        unselectedIcon = Icons.Outlined.AutoAwesome,
        testTag = "nav_advisor"
    )
)

private fun NavDestination?.titleRes(): Int = when {
    this?.hasRoute<AppRoute.Expenses>() == true -> R.string.nav_expenses
    this?.hasRoute<AppRoute.Savings>() == true -> R.string.nav_savings
    this?.hasRoute<AppRoute.Advisor>() == true -> R.string.nav_advisor
    this?.hasRoute<AppRoute.Settings>() == true -> R.string.nav_settings
    else -> R.string.nav_home
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudentBudgetApp(
    widthSizeClass: WindowWidthSizeClass,
    viewModel: MainViewModel = viewModel()
) {
    val appState by viewModel.appState.collectAsStateWithLifecycle()
    val chatMessages by viewModel.chatMessages.collectAsStateWithLifecycle()
    val advisorChatState by viewModel.advisorChatState.collectAsStateWithLifecycle()
    val quickTipsState by viewModel.quickTipsState.collectAsStateWithLifecycle()
    val useWebSearch by viewModel.useWebSearch.collectAsStateWithLifecycle()
    val savingsToast by viewModel.savingsToast.collectAsStateWithLifecycle()
    val levelFlash by viewModel.levelFlash.collectAsStateWithLifecycle()
    val levelUpCelebration by viewModel.levelUpCelebration.collectAsStateWithLifecycle()
    val deletedExpense by viewModel.deletedExpense.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message = message, duration = SnackbarDuration.Short)
        }
    }

    LaunchedEffect(deletedExpense) {
        val expense = deletedExpense ?: return@LaunchedEffect
        val result = snackbarHostState.showSnackbar(
            message = "Deleted \"${expense.description}\"",
            actionLabel = "Undo",
            duration = SnackbarDuration.Short
        )
        if (result == SnackbarResult.ActionPerformed) {
            viewModel.undoRemoveExpense()
        } else {
            viewModel.dismissDeletedExpense()
        }
    }

    val isWideScreen = widthSizeClass != WindowWidthSizeClass.Compact
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val isSettingsRoute = currentDestination?.hasRoute<AppRoute.Settings>() == true
    val isHomeRoute = currentDestination?.hasRoute<AppRoute.Home>() ?: true
    val xpProgress = remember(appState.totalXP, appState.level) {
        XpProgress.from(appState.totalXP, appState.level)
    }

    fun navigateToPrimary(route: AppRoute) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    StudentBudgetTheme(themeName = appState.theme) {
        val colors = BudgetTheme.colors

        Scaffold(
            containerColor = colors.bg,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = {
                SnackbarHost(hostState = snackbarHostState) { data ->
                    Snackbar(
                        snackbarData = data,
                        containerColor = colors.cardAlt,
                        contentColor = colors.textPrimary,
                        actionColor = colors.accent,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.testTag("undo_snackbar")
                    )
                }
            },
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = colors.headerBg,
                        scrolledContainerColor = colors.headerBg,
                        titleContentColor = colors.textPrimary,
                        actionIconContentColor = colors.textSecondary,
                        navigationIconContentColor = colors.textPrimary
                    ),
                    navigationIcon = {
                        if (isSettingsRoute) {
                            IconButton(
                                onClick = { navController.popBackStack() },
                                modifier = Modifier.testTag("settings_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = stringResource(R.string.cd_back)
                                )
                            }
                        }
                    },
                    title = {
                        Text(
                            text = if (isHomeRoute) {
                                stringResource(R.string.brand_title)
                            } else {
                                stringResource(currentDestination.titleRes())
                            },
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    actions = {
                        if (!isSettingsRoute) {
                            LevelChip(
                                progress = xpProgress,
                                onClick = { navigateToPrimary(AppRoute.Savings) }
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            IconButton(
                                onClick = {
                                    navController.navigate(AppRoute.Settings) { launchSingleTop = true }
                                },
                                modifier = Modifier.testTag("nav_settings_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Settings,
                                    contentDescription = stringResource(R.string.cd_settings)
                                )
                            }
                        }
                    }
                )
            },
            bottomBar = {
                if (!isWideScreen && !isSettingsRoute) {
                    NavigationBar(
                        containerColor = colors.card,
                        tonalElevation = 0.dp,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        PRIMARY_NAV_ITEMS.forEach { item ->
                            val selected = currentDestination?.hasRoute(item.route::class) == true
                            val label = stringResource(item.labelRes)
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToPrimary(item.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = label
                                    )
                                },
                                label = {
                                    Text(text = label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = onColorFor(colors.accent),
                                    selectedTextColor = colors.accent,
                                    indicatorColor = colors.accent,
                                    unselectedIconColor = colors.textSecondary,
                                    unselectedTextColor = colors.textSecondary
                                ),
                                modifier = Modifier.testTag(item.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isWideScreen && !isSettingsRoute) {
                    NavigationRail(
                        containerColor = colors.card,
                        modifier = Modifier
                            .fillMaxHeight()
                            .windowInsetsPadding(WindowInsets.safeDrawing)
                    ) {
                        PRIMARY_NAV_ITEMS.forEach { item ->
                            val selected = currentDestination?.hasRoute(item.route::class) == true
                            val label = stringResource(item.labelRes)
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToPrimary(item.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = onColorFor(colors.accent),
                                    selectedTextColor = colors.accent,
                                    indicatorColor = colors.accent,
                                    unselectedIconColor = colors.textSecondary,
                                    unselectedTextColor = colors.textSecondary
                                ),
                                modifier = Modifier.testTag(item.testTag)
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = AppRoute.Home,
                        // Quick cross-fade between tabs (the default is a slow 700 ms fade).
                        enterTransition = { fadeIn(animationSpec = tween(TAB_FADE_IN_MS)) },
                        exitTransition = { fadeOut(animationSpec = tween(TAB_FADE_OUT_MS)) },
                        popEnterTransition = { fadeIn(animationSpec = tween(TAB_FADE_IN_MS)) },
                        popExitTransition = { fadeOut(animationSpec = tween(TAB_FADE_OUT_MS)) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 1100.dp)
                            .fillMaxHeight()
                    ) {
                        composable<AppRoute.Home> {
                            HomeScreen(
                                state = appState,
                                levelFlash = levelFlash,
                                isWideScreen = isWideScreen,
                                onOpenSavings = { navigateToPrimary(AppRoute.Savings) },
                                onOpenExpenses = { navigateToPrimary(AppRoute.Expenses) },
                                onAddExpense = viewModel::addExpense,
                                onSetBudgetConfig = viewModel::setBudgetConfig,
                                onSetTrackingMode = viewModel::setTrackingMode,
                                onSetNoSpendToday = viewModel::setNoSpendToday
                            )
                        }
                        composable<AppRoute.Expenses> {
                            ExpensesScreen(
                                expenses = appState.expenses,
                                isWideScreen = isWideScreen,
                                onAddExpense = viewModel::addExpense,
                                onUpdateExpense = viewModel::updateExpense,
                                onRemoveExpense = viewModel::removeExpense,
                                onClearAll = viewModel::clearExpenses
                            )
                        }
                        composable<AppRoute.Savings> {
                            SavingsScreen(
                                savingsGoal = appState.savingsGoal,
                                currentSavings = appState.currentSavings,
                                savingsGoals = appState.savingsGoals,
                                totalXP = appState.totalXP,
                                level = appState.level,
                                unlockedAchievements = appState.unlockedAchievements,
                                savingsToast = savingsToast,
                                levelFlash = levelFlash,
                                isWideScreen = isWideScreen,
                                onSetSavingsGoal = viewModel::setSavingsGoal,
                                onDepositSavings = viewModel::depositSavings,
                                onWithdrawSavings = viewModel::withdrawSavings,
                                onAddSavingsGoal = viewModel::addSavingsGoal,
                                onRemoveSavingsGoal = viewModel::removeSavingsGoal,
                                onClaimSavingsGoal = viewModel::claimSavingsGoal
                            )
                        }
                        composable<AppRoute.Advisor> {
                            AdvisorScreen(
                                state = appState,
                                messages = chatMessages,
                                chatUiState = advisorChatState,
                                quickTipsState = quickTipsState,
                                useWebSearch = useWebSearch,
                                onToggleWebSearch = viewModel::toggleWebSearch,
                                onFetchQuickTips = viewModel::fetchQuickTips,
                                onDismissQuickTips = viewModel::dismissQuickTips,
                                onSendMessage = viewModel::sendAdvisorMessage,
                                onClearChat = viewModel::clearAdvisorChat,
                                onDismissError = viewModel::dismissAdvisorError
                            )
                        }
                        composable<AppRoute.Settings> {
                            SettingsScreen(
                                currentTheme = appState.theme,
                                reminderEnabled = appState.reminderEnabled,
                                reminderHour = appState.reminderHour,
                                reminderMinute = appState.reminderMinute,
                                onSetReminder = viewModel::setReminder,
                                goTymeSyncEnabled = appState.goTymeSyncEnabled,
                                goTymeLog = appState.goTymeLog,
                                goTymeIssue = appState.goTymeIssue,
                                onSetGoTymeSync = viewModel::setGoTymeSync,
                                onUndoGoTyme = viewModel::undoGoTymeTransfer,
                                onDismissGoTymeIssue = viewModel::dismissGoTymeIssue,
                                onBack = { navController.popBackStack() },
                                onApplyTheme = viewModel::applyTheme,
                                onSerializeSaveFile = viewModel::serializeSaveFile,
                                onImportSaveFile = viewModel::importSaveFile,
                                onResetSavings = viewModel::resetSavings,
                                onResetXP = viewModel::resetXP,
                                onResetSavingsAndXP = viewModel::resetSavingsAndXP,
                                onFullReset = viewModel::fullReset
                            )
                        }
                    }
                }
            }
        }

        LevelUpCelebration(
            level = levelUpCelebration,
            onDismiss = viewModel::dismissLevelUpCelebration
        )
    }
}
