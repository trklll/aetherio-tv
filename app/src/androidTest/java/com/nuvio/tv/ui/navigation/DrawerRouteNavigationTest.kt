package com.nuvio.tv.ui.navigation

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.nuvio.tv.navigateToDrawerRoute
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DrawerRouteNavigationTest {
    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var navController: NavHostController

    @Test
    fun selectingHomeFromNestedDetailsReturnsToExistingHome() {
        setUpNavHost()

        composeRule.runOnIdle {
            val home = navController.currentBackStackEntry
            navController.navigate("detail/first")
            navController.navigate("detail/second")

            assertTrue(navigateToDrawerRoute(navController, Screen.Home.route))
            assertSame(home, navController.currentBackStackEntry)
        }
    }

    @Test
    fun returningToSearchDoesNotReopenItsPreviousDetail() {
        setUpNavHost()

        composeRule.runOnIdle {
            navigateToDrawerRoute(navController, Screen.Search.route)
            navController.navigate("detail/result")
            navigateToDrawerRoute(navController, Screen.Library.route)
            assertEquals(Screen.Library.route, navController.currentDestination?.route)

            navigateToDrawerRoute(navController, Screen.Search.route)
            assertEquals(Screen.Search.route, navController.currentDestination?.route)
        }
    }

    private fun setUpNavHost() {
        composeRule.setContent {
            navController = rememberNavController()
            NavHost(navController, startDestination = Screen.Home.route) {
                composable(Screen.Home.route) {}
                composable(Screen.Search.route) {}
                composable(Screen.Library.route) {}
                composable("detail/{id}") {}
            }
        }
    }
}
