package com.filman.player.app

internal object AppNavigationPolicy {
    private const val PlayerRoutePrefix = "player"
    internal const val PremiumBlockedRoute = "premium_blocked"

    val bottomBarItems: List<Screen> = listOf(
        Screen.Home,
        Screen.MyList,
        Screen.Profile
    )

    fun isPlayerRoute(route: String): Boolean = route.startsWith(PlayerRoutePrefix)

    fun shouldShowBottomBar(
        route: String,
        isLoggedIn: Boolean
    ): Boolean {
        if (!isLoggedIn || route.isBlank() || route == PremiumBlockedRoute) {
            return false
        }

        return !isPlayerRoute(route)
    }

    fun selectedBottomTab(route: String): Screen? {
        return when (route) {
            Screen.Home.route -> Screen.Home
            Screen.MyList.route -> Screen.MyList
            Screen.Profile.route -> Screen.Profile
            else -> null
        }
    }

    fun sourceBottomTab(backStackRoutes: List<String>): Screen? {
        return backStackRoutes
            .asReversed()
            .firstNotNullOfOrNull(::selectedBottomTab)
    }

    fun sourceBottomTabToPopBeforeTabSwitch(
        currentRoute: String,
        backStackRoutes: List<String>
    ): Screen? {
        if (selectedBottomTab(currentRoute) != null) {
            return null
        }

        return sourceBottomTab(backStackRoutes)
    }

    fun shouldPopToExistingBottomTab(
        currentRoute: String,
        targetTab: Screen,
        backStackRoutes: List<String>
    ): Boolean {
        if (selectedBottomTab(currentRoute) == targetTab) {
            return false
        }

        return backStackRoutes.any { it == targetTab.route }
    }
}
