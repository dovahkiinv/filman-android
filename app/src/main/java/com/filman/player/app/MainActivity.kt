package com.filman.player.app

import android.app.Activity
import android.content.pm.ActivityInfo
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.annotation.RequiresApi
import androidx.appcompat.app.AppCompatActivity
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.filman.player.app.ui.details.MovieDetailsScreen
import com.filman.player.app.ui.details.SeriesDetailsScreen
import com.filman.player.app.ui.deviceauth.DEVICE_AUTHORIZATION_DEVICE_CODE_ARG
import com.filman.player.app.ui.deviceauth.DEVICE_AUTHORIZATION_ROUTE
import com.filman.player.app.ui.deviceauth.DEVICE_AUTHORIZATION_USER_CODE_ARG
import com.filman.player.app.ui.deviceauth.DeviceAuthorizationConfirmScreen
import com.filman.player.app.ui.deviceauth.buildDeviceAuthorizationRoute
import com.filman.player.app.ui.home.HomeScreen
import com.filman.player.app.ui.login.LoginScreen
import com.filman.player.app.ui.mylist.MyListScreen
import com.filman.player.app.ui.premium.PremiumBlockedScreen
import com.filman.player.app.ui.profile.ProfileScreen
import com.filman.player.app.ui.search.SearchScreen
import com.filman.player.app.ui.settings.SettingsScreen
import com.filman.player.core.data.api.SessionState
import com.filman.player.core.data.api.TokenManager
import com.filman.player.core.data.api.model.content.SeriesEpisodeView
import com.filman.player.core.data.network.ConnectivityMonitor
import com.filman.player.core.i18n.ProvideFilmanStrings
import com.filman.player.core.i18n.t
import com.filman.player.core.presentation.details.MovieDetailsViewModel
import com.filman.player.core.presentation.details.SeriesDetailsViewModel
import com.filman.player.core.presentation.deviceauth.DeviceAuthorizationConfirmViewModel
import com.filman.player.core.presentation.home.HomeViewModel
import com.filman.player.core.presentation.login.LoginViewModel
import com.filman.player.core.presentation.mylist.MyListViewModel
import com.filman.player.core.presentation.player.EpisodeNavigationTarget
import com.filman.player.core.presentation.player.RecommendationNavigationTarget
import com.filman.player.core.presentation.player.VideoPlayerViewModel
import com.filman.player.core.presentation.premium.PremiumBlockedViewModel
import com.filman.player.core.presentation.profile.ProfileViewModel
import com.filman.player.core.presentation.search.SearchViewModel
import com.filman.player.core.presentation.theme.FilmanTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {

    @Inject
    lateinit var tokenManager: TokenManager

    @Inject
    lateinit var connectivityMonitor: ConnectivityMonitor

    @RequiresApi(Build.VERSION_CODES.O)
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)
        setContent {
            ProvideFilmanStrings {
                FilmanTheme {
                    Surface(modifier = Modifier.fillMaxSize(), color = Color.Transparent) {
                        val sessionState by tokenManager.sessionState.collectAsState()
                        AppNavigation(
                            activity = this,
                            sessionState = sessionState,
                            connectivityMonitor = connectivityMonitor
                        )
                    }
                }
            }
        }
    }
}

sealed class Screen(
    val route: String,
    val labelKey: String,
    val filledIcon: ImageVector,
    val outlinedIcon: ImageVector
) {
    object Home : Screen("home", "nav.home", Icons.Filled.Home, Icons.Outlined.Home)
    object MyList : Screen("my_list", "nav.my_list", Icons.Filled.Add, Icons.Outlined.Add)
    object Profile : Screen("profile", "nav.profile", Icons.Filled.Person, Icons.Outlined.Person)
    object Search : Screen("search", "nav.search", Icons.Filled.Search, Icons.Filled.Search)
}

private object LoginDestination {
    const val BASE_ROUTE = "login"
    const val RETURN_TO_ARG = "return_to"
    const val ROUTE = "$BASE_ROUTE?$RETURN_TO_ARG={$RETURN_TO_ARG}"

    fun createRoute(returnTo: String? = null): String {
        val sanitizedReturnTo = returnTo?.takeIf { it.isNotBlank() } ?: return BASE_ROUTE
        return "$BASE_ROUTE?$RETURN_TO_ARG=${Uri.encode(sanitizedReturnTo)}"
    }
}

private object DeviceAuthorizationDestination {
    const val ROUTE =
        "$DEVICE_AUTHORIZATION_ROUTE?$DEVICE_AUTHORIZATION_DEVICE_CODE_ARG={$DEVICE_AUTHORIZATION_DEVICE_CODE_ARG}&$DEVICE_AUTHORIZATION_USER_CODE_ARG={$DEVICE_AUTHORIZATION_USER_CODE_ARG}"
}

private object SettingsDestination {
    const val ROUTE = "settings"
}

private object PremiumBlockedDestination {
    const val ROUTE = AppNavigationPolicy.PremiumBlockedRoute
}

private enum class PlayerOrientationMode {
    LANDSCAPE,
    PORTRAIT
}

@RequiresApi(Build.VERSION_CODES.O)
@Composable
fun AppNavigation(
    activity: Activity,
    sessionState: SessionState,
    connectivityMonitor: ConnectivityMonitor
) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentBackStack by navController.currentBackStack.collectAsState()
    val currentDestination = navBackStackEntry?.destination
    val currentRoute = currentDestination?.route.orEmpty()
    val backStackRoutes = currentBackStack.mapNotNull { entry -> entry.destination.route }
    val isLoggedIn = sessionState != SessionState.LoggedOut
    val hasAuthenticatedAccess = sessionState == SessionState.Authenticated
    val isOnline by connectivityMonitor.observeIsConnected()
        .collectAsState(initial = connectivityMonitor.isCurrentlyOnline())
    var pendingDeepLinkRoute by rememberSaveable {
        mutableStateOf(parseDeviceAuthorizationDeepLink(activity))
    }
    var shouldRefreshAfterReconnect by rememberSaveable { mutableStateOf(false) }
    var contentRefreshSignal by rememberSaveable { mutableStateOf(0) }
    var playerOrientationMode by rememberSaveable {
        mutableStateOf(PlayerOrientationMode.LANDSCAPE)
    }
    val isPlayerRoute = AppNavigationPolicy.isPlayerRoute(currentRoute)

    RouteOrientationEffect(
        activity = activity,
        isPlayerRoute = isPlayerRoute,
        playerOrientationMode = playerOrientationMode
    )

    LaunchedEffect(isPlayerRoute) {
        if (!isPlayerRoute) {
            playerOrientationMode = PlayerOrientationMode.LANDSCAPE
        }
    }

    LaunchedEffect(pendingDeepLinkRoute) {
        val route = pendingDeepLinkRoute ?: return@LaunchedEffect
        if (buildDeviceAuthorizationReturnRoute(navBackStackEntry) != route) {
            navController.navigate(route) {
                launchSingleTop = true
            }
        }
        pendingDeepLinkRoute = null
    }

    LaunchedEffect(sessionState, currentRoute, navBackStackEntry) {
        when (sessionState) {
            SessionState.LoggedOut -> {
                if (!currentRoute.startsWith(LoginDestination.BASE_ROUTE)) {
                    navController.navigate(
                        LoginDestination.createRoute(
                            returnTo = buildProtectedReturnRoute(navBackStackEntry)
                        )
                    ) {
                        popUpTo(0) { inclusive = true }
                    }
                }
            }

            SessionState.PremiumBlocked -> {
                if (currentRoute != PremiumBlockedDestination.ROUTE) {
                    navController.navigate(PremiumBlockedDestination.ROUTE) {
                        popUpTo(0) { inclusive = true }
                    }
                }
            }

            SessionState.Authenticated -> {
                if (currentRoute == PremiumBlockedDestination.ROUTE) {
                    navController.navigate(Screen.Home.route) {
                        popUpTo(0) { inclusive = true }
                    }
                }
            }
        }
    }

    LaunchedEffect(isOnline) {
        if (!isOnline) {
            shouldRefreshAfterReconnect = true
        } else if (shouldRefreshAfterReconnect) {
            contentRefreshSignal += 1
            shouldRefreshAfterReconnect = false
        }
    }

    val showBottomBar = AppNavigationPolicy.shouldShowBottomBar(
        route = currentRoute,
        isLoggedIn = hasAuthenticatedAccess
    )
    val selectedBottomTab = AppNavigationPolicy.selectedBottomTab(currentRoute)
    val sourceBottomTabToPop = AppNavigationPolicy.sourceBottomTabToPopBeforeTabSwitch(
        currentRoute = currentRoute,
        backStackRoutes = backStackRoutes
    )

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(
                    containerColor = Color(0xFF040404),
                    modifier = Modifier.height(72.dp),
                    tonalElevation = 0.dp
                ) {
                    AppNavigationPolicy.bottomBarItems.forEach { screen ->
                        val selected = selectedBottomTab == screen
                        val label = t(screen.labelKey)
                        NavigationBarItem(
                            icon = {
                                Icon(
                                    imageVector = if (selected) screen.filledIcon else screen.outlinedIcon,
                                    contentDescription = label,
                                    modifier = Modifier
                                        .size(22.dp)
                                        .offset(y = 4.dp)
                                )
                            },
                            label = {
                                Text(
                                    label,
                                    fontSize = 11.sp,
                                    modifier = Modifier.offset(y = (-4).dp)
                                )
                            },
                            selected = selected,
                            interactionSource = remember { MutableInteractionSource() },
                            onClick = {
                                if (sourceBottomTabToPop != null &&
                                    navController.popBackStack(sourceBottomTabToPop.route, false)
                                ) {
                                    if (sourceBottomTabToPop == screen) {
                                        return@NavigationBarItem
                                    }
                                }

                                if (AppNavigationPolicy.shouldPopToExistingBottomTab(
                                        currentRoute = currentRoute,
                                        targetTab = screen,
                                        backStackRoutes = backStackRoutes
                                    ) &&
                                    navController.popBackStack(screen.route, false)
                                ) {
                                    return@NavigationBarItem
                                }

                                navController.navigate(screen.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = Color.White,
                                selectedTextColor = Color.White,
                                unselectedIconColor = Color.Gray,
                                unselectedTextColor = Color.Gray,
                                indicatorColor = Color.Transparent
                            )
                        )
                    }
                }
            }
        },
        containerColor = Color.Transparent
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = when (sessionState) {
                SessionState.Authenticated -> Screen.Home.route
                SessionState.PremiumBlocked -> PremiumBlockedDestination.ROUTE
                SessionState.LoggedOut -> LoginDestination.BASE_ROUTE
            },
            modifier = Modifier.padding(innerPadding)
        ) {
                composable(
                    route = LoginDestination.ROUTE,
                    arguments = listOf(
                        navArgument(LoginDestination.RETURN_TO_ARG) {
                            type = NavType.StringType
                            nullable = true
                            defaultValue = null
                        }
                    )
                ) { backStackEntry ->
                    val returnTo = backStackEntry.arguments
                        ?.getString(LoginDestination.RETURN_TO_ARG)
                        ?.let(Uri::decode)
                    val loginViewModel: LoginViewModel = hiltViewModel()
                    LoginScreen(
                        viewModel = loginViewModel,
                        onLoginSuccess = {
                            navController.navigate(returnTo ?: Screen.Home.route) {
                                popUpTo(0) { inclusive = true }
                            }
                        }
                    )
                }
                composable(Screen.Home.route) {
                    val homeViewModel: HomeViewModel = hiltViewModel()
                    HomeScreen(
                        viewModel = homeViewModel,
                        refreshSignal = contentRefreshSignal,
                        onMovieClick = { id -> navController.navigate("movie/$id") },
                        onSeriesClick = { id -> navController.navigate("series/$id") },
                        onSearchClick = { navController.navigate(Screen.Search.route) }
                    )
                }
                composable(Screen.MyList.route) {
                    val myListViewModel: MyListViewModel = hiltViewModel()
                    MyListScreen(
                        viewModel = myListViewModel,
                        refreshSignal = contentRefreshSignal,
                        onMovieClick = { id -> navController.navigate("movie/$id") },
                        onSeriesClick = { id -> navController.navigate("series/$id") }
                    )
                }
                composable(Screen.Profile.route) {
                    val profileViewModel: ProfileViewModel = hiltViewModel()
                    ProfileScreen(
                        viewModel = profileViewModel,
                        refreshSignal = contentRefreshSignal,
                        onMovieClick = { id -> navController.navigate("movie/$id") },
                        onSeriesClick = { id -> navController.navigate("series/$id") },
                        onAppSettingsClick = { navController.navigate(SettingsDestination.ROUTE) },
                        onConnectTvClick = { navController.navigate(DEVICE_AUTHORIZATION_ROUTE) },
                        onLogoutSuccess = {
                            navController.navigate(LoginDestination.BASE_ROUTE) {
                                popUpTo(0) { inclusive = true }
                            }
                        }
                    )
                }
                composable(
                    route = DeviceAuthorizationDestination.ROUTE,
                    arguments = listOf(
                        navArgument(DEVICE_AUTHORIZATION_DEVICE_CODE_ARG) {
                            type = NavType.StringType
                            nullable = true
                            defaultValue = null
                        },
                        navArgument(DEVICE_AUTHORIZATION_USER_CODE_ARG) {
                            type = NavType.StringType
                            nullable = true
                            defaultValue = null
                        }
                    )
                ) { backStackEntry ->
                    val deviceCode = backStackEntry.arguments?.getString(DEVICE_AUTHORIZATION_DEVICE_CODE_ARG)
                    val userCode = backStackEntry.arguments?.getString(DEVICE_AUTHORIZATION_USER_CODE_ARG)
                    val viewModel: DeviceAuthorizationConfirmViewModel = hiltViewModel()

                    DeviceAuthorizationConfirmScreen(
                        viewModel = viewModel,
                        deviceCode = deviceCode,
                        prefilledUserCode = userCode,
                        isLoggedIn = isLoggedIn,
                        onBackClick = {
                            if (!navController.popBackStack()) {
                                navController.navigate(Screen.Profile.route) {
                                    popUpTo(0) { inclusive = true }
                                }
                            }
                        },
                        onDeviceCodeScanned = { scannedDeviceCode ->
                            val currentDestinationId = navController.currentBackStackEntry?.destination?.id
                            navController.navigate(
                                buildDeviceAuthorizationRoute(deviceCode = scannedDeviceCode)
                            ) {
                                launchSingleTop = true
                                if (currentDestinationId != null) {
                                    popUpTo(currentDestinationId) { inclusive = true }
                                }
                            }
                        },
                        onRequireLogin = { returnTo ->
                            navController.navigate(LoginDestination.createRoute(returnTo)) {
                                popUpTo(0) { inclusive = true }
                            }
                        },
                        onCloseFlow = {
                            if (!navController.popBackStack()) {
                                navController.navigate(Screen.Profile.route) {
                                    popUpTo(0) { inclusive = true }
                                }
                            }
                        }
                    )
                }
                composable(Screen.Search.route) {
                    val searchViewModel: SearchViewModel = hiltViewModel()
                    SearchScreen(
                        viewModel = searchViewModel,
                        refreshSignal = contentRefreshSignal,
                        onMovieClick = { id -> navController.navigate("movie/$id") },
                        onSeriesClick = { id -> navController.navigate("series/$id") },
                        onBackClick = { navController.popBackStack() }
                    )
                }
                composable(SettingsDestination.ROUTE) {
                    SettingsScreen(
                        onBackClick = { navController.popBackStack() }
                    )
                }
                composable(PremiumBlockedDestination.ROUTE) {
                    val premiumBlockedViewModel: PremiumBlockedViewModel = hiltViewModel()
                    val premiumUiState by premiumBlockedViewModel.uiState.collectAsState()

                    PremiumBlockedScreen(
                        isRefreshing = premiumUiState.isRefreshing,
                        isLoggingOut = premiumUiState.isLoggingOut,
                        error = premiumUiState.error,
                        onRetry = {
                            premiumBlockedViewModel.clearError()
                            premiumBlockedViewModel.retryRefresh()
                        },
                        onLogout = {
                            premiumBlockedViewModel.clearError()
                            premiumBlockedViewModel.logout()
                        }
                    )
                }
                composable(
                    route = "movie/{id}",
                    arguments = listOf(navArgument("id") { type = NavType.IntType })
                ) { backStackEntry ->
                    val id = backStackEntry.arguments?.getInt("id") ?: 0
                    val detailsViewModel: MovieDetailsViewModel = hiltViewModel()

                    MovieDetailsScreen(
                        id = id,
                        viewModel = detailsViewModel,
                        refreshSignal = contentRefreshSignal,
                        onBackClick = { navController.popBackStack() },
                        onPlayClick = { navController.navigate(buildPlayerRoute(movieId = id)) },
                        onPlayFromStartClick = {
                            navController.navigate(
                                buildPlayerRoute(movieId = id, startFromBeginning = true)
                            )
                        },
                        onSearchClick = { navController.navigate(Screen.Search.route) },
                        onMovieClick = { targetId -> navController.navigate("movie/$targetId") },
                        onSeriesClick = { targetId -> navController.navigate("series/$targetId") }
                    )
                }
                composable(
                    route = "series/{id}",
                    arguments = listOf(navArgument("id") { type = NavType.IntType })
                ) { backStackEntry ->
                    val id = backStackEntry.arguments?.getInt("id") ?: 0
                    val detailsViewModel: SeriesDetailsViewModel = hiltViewModel()

                    SeriesDetailsScreen(
                        id = id,
                        viewModel = detailsViewModel,
                        refreshSignal = contentRefreshSignal,
                        onBackClick = { navController.popBackStack() },
                        onPlayClick = { episode: SeriesEpisodeView? ->
                            val episodeId = episode?.id ?: -1
                            val season = episode?.season ?: -1
                            navController.navigate(
                                buildPlayerRoute(
                                    seriesId = id,
                                    season = season,
                                    episodeId = episodeId
                                )
                            )
                        },
                        onPlayFromStartClick = { episode: SeriesEpisodeView? ->
                            val episodeId = episode?.id ?: -1
                            val season = episode?.season ?: -1
                            navController.navigate(
                                buildPlayerRoute(
                                    seriesId = id,
                                    season = season,
                                    episodeId = episodeId,
                                    startFromBeginning = true
                                )
                            )
                        },
                        onSearchClick = { navController.navigate(Screen.Search.route) },
                        onMovieClick = { targetId -> navController.navigate("movie/$targetId") },
                        onSeriesClick = { targetId -> navController.navigate("series/$targetId") }
                    )
                }
                composable(
                    route = "player?movieId={movieId}&seriesId={seriesId}&season={season}&episodeId={episodeId}&startFromBeginning={startFromBeginning}",
                    arguments = listOf(
                        navArgument("movieId") {
                            type = NavType.IntType
                            defaultValue = -1
                        },
                        navArgument("seriesId") {
                            type = NavType.IntType
                            defaultValue = -1
                        },
                        navArgument("season") {
                            type = NavType.IntType
                            defaultValue = -1
                        },
                        navArgument("episodeId") {
                            type = NavType.IntType
                            defaultValue = -1
                        },
                        navArgument("startFromBeginning") {
                            type = NavType.BoolType
                            defaultValue = false
                        }
                    )
                ) { backStackEntry ->
                    val movieId = backStackEntry.arguments?.getInt("movieId") ?: -1
                    val seriesId = backStackEntry.arguments?.getInt("seriesId") ?: -1
                    val season = backStackEntry.arguments?.getInt("season") ?: -1
                    val episodeId = backStackEntry.arguments?.getInt("episodeId") ?: -1
                    val startFromBeginning =
                        backStackEntry.arguments?.getBoolean("startFromBeginning") ?: false
                    val playerViewModel: VideoPlayerViewModel = hiltViewModel()
                    com.filman.player.app.ui.player.PlayerScreen(
                        viewModel = playerViewModel,
                        movieId = movieId,
                        seriesId = seriesId,
                        season = season,
                        episodeId = episodeId,
                        startFromBeginning = startFromBeginning,
                        isLandscapeMode = playerOrientationMode == PlayerOrientationMode.LANDSCAPE,
                        onOrientationToggle = {
                            playerOrientationMode = if (playerOrientationMode == PlayerOrientationMode.LANDSCAPE) {
                                PlayerOrientationMode.PORTRAIT
                            } else {
                                PlayerOrientationMode.LANDSCAPE
                            }
                        },
                        onBackClick = { navController.popBackStack() },
                        onNavigateToEpisode = { target ->
                            val currentDestinationId = backStackEntry.destination.id
                            navController.navigate(
                                buildPlayerRoute(
                                    seriesId = target.seriesId,
                                    season = target.season,
                                    episodeId = target.episodeId
                                )
                            ) {
                                launchSingleTop = true
                                popUpTo(currentDestinationId) { inclusive = true }
                            }
                        },
                        onNavigateToRecommendation = { target ->
                            navController.navigateRecommendationTarget(target)
                        },
                        onNavigateToSeries = { recSeriesId -> navController.navigate("series/$recSeriesId") }
                    )
                }
            }
    }
}

private fun buildProtectedReturnRoute(backStackEntry: NavBackStackEntry?): String? {
    return buildDeviceAuthorizationReturnRoute(backStackEntry)
}

private fun buildDeviceAuthorizationReturnRoute(backStackEntry: NavBackStackEntry?): String? {
    val destinationRoute = backStackEntry?.destination?.route ?: return null
    if (!destinationRoute.startsWith(DEVICE_AUTHORIZATION_ROUTE)) {
        return null
    }

    val deviceCode = backStackEntry.arguments?.getString(DEVICE_AUTHORIZATION_DEVICE_CODE_ARG)
    val userCode = backStackEntry.arguments?.getString(DEVICE_AUTHORIZATION_USER_CODE_ARG)
    return buildDeviceAuthorizationRoute(
        deviceCode = deviceCode,
        userCode = userCode
    )
}

private fun parseDeviceAuthorizationDeepLink(activity: Activity): String? {
    val uri = activity.intent?.data ?: return null
    val pathSegments = uri.pathSegments.orEmpty()
    val matchesDeviceAuthorizationRoute =
        uri.scheme == "filman" &&
            uri.host == "auth" &&
            pathSegments == listOf("device", "confirm")

    if (!matchesDeviceAuthorizationRoute) {
        return null
    }

    val deviceCode = uri.getQueryParameter(DEVICE_AUTHORIZATION_DEVICE_CODE_ARG)
    val userCode = uri.getQueryParameter(DEVICE_AUTHORIZATION_USER_CODE_ARG)
    return buildDeviceAuthorizationRoute(
        deviceCode = deviceCode,
        userCode = userCode
    )
}

private fun buildPlayerRoute(
    movieId: Int = -1,
    seriesId: Int = -1,
    season: Int = -1,
    episodeId: Int = -1,
    startFromBeginning: Boolean = false
): String = "player?movieId=$movieId&seriesId=$seriesId&season=$season&episodeId=$episodeId" +
    "&startFromBeginning=$startFromBeginning"

private fun androidx.navigation.NavHostController.navigateRecommendationTarget(
    target: RecommendationNavigationTarget
) {
    val route = if (target.contentType == "series") {
        "series/${target.id}"
    } else {
        "movie/${target.id}"
    }
    navigate(route)
}

@Composable
private fun RouteOrientationEffect(
    activity: Activity,
    isPlayerRoute: Boolean,
    playerOrientationMode: PlayerOrientationMode
) {
    LaunchedEffect(activity, isPlayerRoute, playerOrientationMode) {
        when {
            !isPlayerRoute -> {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            }

            playerOrientationMode == PlayerOrientationMode.LANDSCAPE -> {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            }

            else -> activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
    }

    DisposableEffect(activity) {
        onDispose {
            activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }
}
