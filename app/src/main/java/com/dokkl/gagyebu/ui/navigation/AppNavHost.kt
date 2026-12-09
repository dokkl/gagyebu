package com.dokkl.gagyebu.ui.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.dokkl.gagyebu.ui.categories.CategoryManageScreen
import com.dokkl.gagyebu.ui.category.CategoryTransactionsScreen
import com.dokkl.gagyebu.ui.entry.EntryScreen
import com.dokkl.gagyebu.ui.importer.ImportScreen
import com.dokkl.gagyebu.ui.inbox.InboxScreen
import com.dokkl.gagyebu.ui.settings.SettingsScreen
import com.dokkl.gagyebu.ui.stats.StatsScreen
import com.dokkl.gagyebu.ui.transactions.TransactionsScreen
import java.time.YearMonth

object Routes {
    const val TRANSACTIONS = "transactions"
    const val STATS = "stats"
    const val INBOX = "inbox"
    const val SETTINGS = "settings"
    const val ENTRY = "entry?id={id}"
    fun entry(id: Long? = null) = if (id == null) "entry" else "entry?id=$id"

    const val CATEGORY_MANAGE = "categories"
    const val IMPORT = "import?month={month}"
    /** [month] 가 있으면 가져오기 기간을 그 달로 맞춘다 */
    fun import(month: YearMonth? = null) = if (month == null) "import" else "import?month=$month"
    const val CATEGORY = "category/{categoryId}?month={month}"
    fun category(categoryId: Long, month: YearMonth) = "category/$categoryId?month=$month"
}

private data class TopLevel(val route: String, val label: String, val icon: ImageVector)

private val topLevels = listOf(
    TopLevel(Routes.TRANSACTIONS, "내역", Icons.AutoMirrored.Filled.ReceiptLong),
    TopLevel(Routes.STATS, "통계", Icons.Filled.PieChart),
    TopLevel(Routes.INBOX, "확인", Icons.Filled.Inbox),
    TopLevel(Routes.SETTINGS, "설정", Icons.Filled.Settings),
)

@Composable
fun AppNavHost(viewModel: AppNavViewModel = hiltViewModel()) {
    val navController = rememberNavController()
    val pendingCount by viewModel.pendingCount.collectAsStateWithLifecycle()
    val sharedText by viewModel.sharedText.collectAsStateWithLifecycle()

    // 문자 앱에서 "공유 → 저금이 가계부"로 들어오면 가져오기 화면을 연다 (텍스트는 화면의 ViewModel 이 가져간다)
    LaunchedEffect(sharedText) {
        if (sharedText != null) navController.navigate(Routes.import()) { launchSingleTop = true }
    }
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route

    Scaffold(
        bottomBar = {
            if (topLevels.any { it.route == currentRoute }) {
                NavigationBar {
                    topLevels.forEach { item ->
                        NavigationBarItem(
                            selected = currentRoute == item.route,
                            onClick = {
                                navController.navigate(item.route) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = {
                                if (item.route == Routes.INBOX && pendingCount > 0) {
                                    BadgedBox(badge = { Badge { Text("$pendingCount") } }) {
                                        Icon(item.icon, contentDescription = item.label)
                                    }
                                } else {
                                    Icon(item.icon, contentDescription = item.label)
                                }
                            },
                            label = { Text(item.label) },
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Routes.TRANSACTIONS,
            modifier = Modifier.padding(innerPadding),
        ) {
            composable(Routes.TRANSACTIONS) {
                TransactionsScreen(
                    onAdd = { navController.navigate(Routes.entry()) },
                    onEdit = { id -> navController.navigate(Routes.entry(id)) },
                    onReimport = { month -> navController.navigate(Routes.import(month)) },
                )
            }
            composable(Routes.STATS) {
                StatsScreen(
                    onCategoryClick = { categoryId, month -> navController.navigate(Routes.category(categoryId, month)) },
                    onTransactionClick = { id -> navController.navigate(Routes.entry(id)) },
                )
            }
            composable(
                route = Routes.CATEGORY,
                arguments = listOf(
                    navArgument("categoryId") { type = NavType.LongType },
                    // YearMonth.toString() 형식 (예: 2026-12)
                    navArgument("month") { type = NavType.StringType; nullable = true; defaultValue = null },
                ),
            ) {
                CategoryTransactionsScreen(
                    onBack = { navController.popBackStack() },
                    onEdit = { id -> navController.navigate(Routes.entry(id)) },
                )
            }
            composable(Routes.INBOX) {
                InboxScreen(onEdit = { id -> navController.navigate(Routes.entry(id)) })
            }
            composable(Routes.SETTINGS) {
                SettingsScreen(
                    onManageCategories = { navController.navigate(Routes.CATEGORY_MANAGE) },
                    onImport = { navController.navigate(Routes.import()) },
                )
            }
            composable(
                route = Routes.IMPORT,
                arguments = listOf(navArgument("month") { type = NavType.StringType; nullable = true; defaultValue = null }),
            ) {
                ImportScreen(
                    onBack = { navController.popBackStack() },
                    onOpenInbox = {
                        navController.navigate(Routes.INBOX) {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                        }
                    },
                )
            }
            composable(Routes.CATEGORY_MANAGE) {
                CategoryManageScreen(onBack = { navController.popBackStack() })
            }
            composable(
                route = Routes.ENTRY,
                arguments = listOf(navArgument("id") { type = NavType.LongType; defaultValue = -1L }),
            ) {
                EntryScreen(onDone = { navController.popBackStack() })
            }
        }
    }
}
