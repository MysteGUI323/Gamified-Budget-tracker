package com.studentbudget.tracker.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.studentbudget.tracker.R
import com.studentbudget.tracker.model.AppRoute
import com.studentbudget.tracker.ui.screens.AdvisorScreen
import com.studentbudget.tracker.ui.screens.BudgetScreen
import com.studentbudget.tracker.ui.screens.ExpensesScreen
import com.studentbudget.tracker.ui.screens.HistoryScreen
import com.studentbudget.tracker.ui.screens.SavingsScreen
import com.studentbudget.tracker.ui.screens.SettingsScreen
import com.studentbudget.tracker.ui.theme.BudgetTheme
import com.studentbudget.tracker.ui.theme.StudentBudgetTheme

private data class NavDestinationItem(
    val route: AppRoute,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val PRIMARY_NAV_ITEMS = listOf(
    NavDestinationItem(
        route = AppRoute.Expenses,
        labelRes = R.string.nav_expenses,
        selectedIcon = Icons.Filled.ReceiptLong,
        unselectedIcon = Icons.Outlined.ReceiptLong,
        testTag = "nav_expenses"
    ),
    NavDestinationItem(
        route = AppRoute.Budget,
        labelRes = R.string.nav_budget,
        selectedIcon = Icons.Filled.AccountBalanceWallet,
        unselectedIcon = Icons.Outlined.AccountBalanceWallet,
        testTag = "nav_budget"
    ),
    NavDestinationItem(
        route = AppRoute.Savings,
        labelRes = R.string.nav_savings,
        selectedIcon = Icons.Filled.Savings,
        unselectedIcon = Icons.Outlined.Savings,
        testTag = "nav_savings"
    ),
    NavDestinationItem(
        route = AppRoute.History,
        labelRes = R.string.nav_history,
        selectedIcon = Icons.Filled.BarChart,
        unselectedIcon = Icons.Outlined.BarChart,
        testTag = "nav_history"
    ),
    NavDestinationItem(
        route = AppRoute.Advisor,
        labelRes = R.string.nav_advisor,
        selectedIcon = Icons.Filled.AutoAwesome,
        unselectedIcon = Icons.Outlined.AutoAwesome,
        testTag = "nav_advisor"
    )
)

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
    val adminUnlocked by viewModel.adminUnlocked.collectAsStateWithLifecycle()
    val adminLockStatus by viewModel.adminLockStatus.collectAsStateWithLifecycle()
    val adminShakeTrigger by viewModel.adminShakeTrigger.collectAsStateWithLifecycle()

    val isWideScreen = widthSizeClass != WindowWidthSizeClass.Compact
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val isSettingsRoute = currentDestination?.hasRoute<AppRoute.Settings>() == true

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
            topBar = {
                Box(modifier = Modifier.background(colors.headerBg)) {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = colors.headerBg,
                            titleContentColor = colors.accent,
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
                                text = if (isSettingsRoute) {
                                    stringResource(R.string.nav_settings)
                                } else {
                                    "📚 ${stringResource(R.string.brand_title)}"
                                },
                                style = MaterialTheme.typography.titleLarge,
                                color = colors.accent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        actions = {
                            IconButton(
                                onClick = {
                                    if (isSettingsRoute) {
                                        navController.popBackStack()
                                    } else {
                                        navController.navigate(AppRoute.Settings) {
                                            launchSingleTop = true
                                        }
                                    }
                                },
                                modifier = Modifier.testTag("nav_settings_button")
                            ) {
                                Icon(
                                    imageVector = if (isSettingsRoute) {
                                        Icons.Filled.Settings
                                    } else {
                                        Icons.Outlined.Settings
                                    },
                                    contentDescription = stringResource(R.string.cd_settings),
                                    tint = if (isSettingsRoute) colors.accent else colors.textSecondary
                                )
                            }
                        }
                    )
                    HorizontalDivider(
                        color = colors.border.copy(alpha = 0.5f),
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )
                }
            },
            bottomBar = {
                if (!isWideScreen && !isSettingsRoute) {
                    NavigationBar(
                        containerColor = colors.headerBg,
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
                                    Text(
                                        text = label,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = Color.White,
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
                        containerColor = colors.headerBg,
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
                                    selectedIconColor = Color.White,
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
                        startDestination = AppRoute.Expenses,
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 1100.dp)
                            .fillMaxHeight()
                    ) {
                        composable<AppRoute.Expenses> {
                            ExpensesScreen(
                                expenses = appState.expenses,
                                onAddExpense = viewModel::addExpense,
                                onUpdateExpense = viewModel::updateExpense,
                                onRemoveExpense = viewModel::removeExpense
                            )
                        }
                        composable<AppRoute.Budget> {
                            BudgetScreen(
                                expenses = appState.expenses,
                                budget = appState.monthlyBudget,
                                budgetPeriod = appState.budgetPeriod,
                                needsPercent = appState.needsPercent,
                                trackingMode = appState.trackingMode,
                                isWideScreen = isWideScreen,
                                onSetBudgetConfig = viewModel::setBudgetConfig,
                                onSetTrackingMode = viewModel::setTrackingMode
                            )
                        }
                        composable<AppRoute.Savings> {
                            SavingsScreen(
                                savingsGoal = appState.savingsGoal,
                                currentSavings = appState.currentSavings,
                                savingsGoals = appState.savingsGoals,
                                totalXP = appState.totalXP,
                                level = appState.level,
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
                        composable<AppRoute.History> {
                            HistoryScreen(
                                expenses = appState.expenses,
                                isWideScreen = isWideScreen,
                                onClearAll = viewModel::clearExpenses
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
                                adminUnlocked = adminUnlocked,
                                adminLockStatus = adminLockStatus,
                                adminShakeTrigger = adminShakeTrigger,
                                onBack = { navController.popBackStack() },
                                onApplyTheme = viewModel::applyTheme,
                                onSerializeSaveFile = viewModel::serializeSaveFile,
                                onImportSaveFile = viewModel::importSaveFile,
                                onUnlockAdmin = viewModel::unlockAdmin,
                                onLockAdmin = viewModel::lockAdmin,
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
    }
}
