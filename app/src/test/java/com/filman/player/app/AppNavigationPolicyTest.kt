package com.filman.player.app

import com.filman.player.app.ui.deviceauth.DEVICE_AUTHORIZATION_DEVICE_CODE_ARG
import com.filman.player.app.ui.deviceauth.DEVICE_AUTHORIZATION_ROUTE
import com.filman.player.app.ui.deviceauth.DEVICE_AUTHORIZATION_USER_CODE_ARG
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppNavigationPolicyTest {

    @Test
    fun `login route should hide bottom bar`() {
        assertFalse(
            AppNavigationPolicy.shouldShowBottomBar(
                route = "login?return_to={return_to}",
                isLoggedIn = false
            )
        )
        assertFalse(
            AppNavigationPolicy.shouldShowBottomBar(
                route = AppNavigationPolicy.PremiumBlockedRoute,
                isLoggedIn = true
            )
        )
    }

    @Test
    fun `player route should hide bottom bar`() {
        assertFalse(
            AppNavigationPolicy.shouldShowBottomBar(
                route = "player?movieId={movieId}&seriesId={seriesId}&season={season}&episodeId={episodeId}&startFromBeginning={startFromBeginning}",
                isLoggedIn = true
            )
        )
        assertNull(
            AppNavigationPolicy.selectedBottomTab(
                "player?movieId={movieId}&seriesId={seriesId}&season={season}&episodeId={episodeId}&startFromBeginning={startFromBeginning}"
            )
        )
    }

    @Test
    fun `main tabs should show bottom bar and select matching tab`() {
        val primaryRoutes = listOf(Screen.Home, Screen.MyList, Screen.Profile)

        primaryRoutes.forEach { screen ->
            assertTrue(
                AppNavigationPolicy.shouldShowBottomBar(
                    route = screen.route,
                    isLoggedIn = true
                )
            )
            assertEquals(screen, AppNavigationPolicy.selectedBottomTab(screen.route))
        }
    }

    @Test
    fun `intermediate routes should show bottom bar without selected tab`() {
        val intermediateRoutes = listOf(
            Screen.Search.route,
            "settings",
            "movie/{id}",
            "series/{id}",
            "$DEVICE_AUTHORIZATION_ROUTE?$DEVICE_AUTHORIZATION_DEVICE_CODE_ARG={$DEVICE_AUTHORIZATION_DEVICE_CODE_ARG}&$DEVICE_AUTHORIZATION_USER_CODE_ARG={$DEVICE_AUTHORIZATION_USER_CODE_ARG}"
        )

        intermediateRoutes.forEach { route ->
            assertTrue(
                AppNavigationPolicy.shouldShowBottomBar(
                    route = route,
                    isLoggedIn = true
                )
            )
            assertNull(AppNavigationPolicy.selectedBottomTab(route))
        }
    }

    @Test
    fun `source bottom tab should resolve from intermediate back stack`() {
        assertEquals(
            Screen.MyList,
            AppNavigationPolicy.sourceBottomTab(
                listOf(
                    Screen.Home.route,
                    Screen.MyList.route,
                    "movie/{id}"
                )
            )
        )
        assertEquals(
            Screen.Profile,
            AppNavigationPolicy.sourceBottomTab(
                listOf(
                    Screen.Home.route,
                    Screen.Profile.route,
                    "settings"
                )
            )
        )
        assertEquals(
            Screen.Home,
            AppNavigationPolicy.sourceBottomTab(
                listOf(
                    Screen.Home.route,
                    "movie/{id}"
                )
            )
        )
    }

    @Test
    fun `intermediate route should pop back to source tab before switching tabs`() {
        assertEquals(
            Screen.Home,
            AppNavigationPolicy.sourceBottomTabToPopBeforeTabSwitch(
                currentRoute = "movie/{id}",
                backStackRoutes = listOf(
                    Screen.Home.route,
                    "movie/{id}"
                )
            )
        )
        assertEquals(
            Screen.Profile,
            AppNavigationPolicy.sourceBottomTabToPopBeforeTabSwitch(
                currentRoute = "settings",
                backStackRoutes = listOf(
                    Screen.Home.route,
                    Screen.Profile.route,
                    "settings"
                )
            )
        )
        assertNull(
            AppNavigationPolicy.sourceBottomTabToPopBeforeTabSwitch(
                currentRoute = Screen.Home.route,
                backStackRoutes = listOf(Screen.Home.route)
            )
        )
    }

    @Test
    fun `should pop to existing tab only when target is already on back stack`() {
        assertTrue(
            AppNavigationPolicy.shouldPopToExistingBottomTab(
                currentRoute = Screen.Profile.route,
                targetTab = Screen.Home,
                backStackRoutes = listOf(
                    Screen.Home.route,
                    Screen.Profile.route
                )
            )
        )
        assertFalse(
            AppNavigationPolicy.shouldPopToExistingBottomTab(
                currentRoute = Screen.Home.route,
                targetTab = Screen.Home,
                backStackRoutes = listOf(Screen.Home.route)
            )
        )
        assertFalse(
            AppNavigationPolicy.shouldPopToExistingBottomTab(
                currentRoute = Screen.Profile.route,
                targetTab = Screen.MyList,
                backStackRoutes = listOf(
                    Screen.Home.route,
                    Screen.Profile.route
                )
            )
        )
    }
}
