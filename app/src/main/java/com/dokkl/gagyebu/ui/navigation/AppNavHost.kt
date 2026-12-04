package com.dokkl.gagyebu.ui.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.dokkl.gagyebu.ui.entry.EntryScreen
import com.dokkl.gagyebu.ui.stats.StatsScreen
import com.dokkl.gagyebu.ui.transactions.TransactionsScreen

object Routes {
    const val TRANSACTIONS = "transactions"
    const val STATS = "stats"
    const val ENTRY = "entry?id={id}"
    fun entry(id: Long? = null) = if (id == null) "entry" else "entry?id=$id"
}

private data class TopLevel(val route: String, val label: String, val icon: ImageVector)

private val topLevels = listOf(
    TopLevel(Routes.TRANSACTIONS, "내역", Icons.AutoMirrored.Filled.ReceiptLong),
    TopLevel(Routes.STATS, "통계", Icons.Filled.PieChart),
)

@Composable
fun AppNavHost() {
    val navController = rememberNavController()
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
                            icon = { Icon(item.icon, contentDescription = item.label) },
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
                )
            }
            composable(Routes.STATS) {
                StatsScreen()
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
