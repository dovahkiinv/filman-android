package com.filman.player.tv

import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.annotation.RequiresApi
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Surface
import com.filman.player.core.data.api.SessionState
import com.filman.player.core.data.api.TokenManager
import com.filman.player.core.data.api.model.content.SeriesEpisodeView
import com.filman.player.core.data.network.ConnectivityMonitor
import com.filman.player.core.i18n.ProvideFilmanStrings
import com.filman.player.core.presentation.details.MovieDetailsViewModel
import com.filman.player.core.presentation.details.SeriesDetailsViewModel
import com.filman.player.core.presentation.home.HomeViewModel
import com.filman.player.core.presentation.login.LoginViewModel
import com.filman.player.core.presentation.mylist.MyListViewModel
import com.filman.player.core.presentation.player.EpisodeNavigationTarget
import com.filman.player.core.presentation.premium.PremiumBlockedViewModel
import com.filman.player.core.presentation.player.VideoPlayerViewModel
import com.filman.player.core.presentation.search.SearchViewModel
import com.filman.player.core.presentation.theme.FilmanTheme
import com.filman.player.tv.ui.crash.TvCrashReporter
import com.filman.player.tv.ui.crash.TvCrashScreen
import com.filman.player.tv.ui.details.TvMovieDetailsScreen
import com.filman.player.tv.ui.details.TvSeriesDetailsScreen
import com.filman.player.tv.ui.home.TvHomeScreen
import com.filman.player.tv.ui.login.TvDeviceLoginViewModel
import com.filman.player.tv.ui.login.TvLoginScreen
import com.filman.player.tv.ui.mylist.TvMyListScreen
import com.filman.player.tv.ui.player.TvPlayerScreen
import com.filman.player.tv.ui.premium.TvPremiumBlockedScreen
import com.filman.player.tv.ui.search.TvSearchScreen
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import javax.inject.Named
import okhttp3.OkHttpClient

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {

    @Inject
    lateinit var tokenManager: TokenManager

    @Inject
    @Named("main")
    lateinit var okHttpClient: OkHttpClient

    @Inject
    lateinit var connectivityMonitor: ConnectivityMonitor

    @RequiresApi(Build.VERSION_CODES.O)
    @OptIn(ExperimentalTvMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)
        setContent {
            ProvideFilmanStrings {
                val sessionState by tokenManager.sessionState.collectAsState()
                val crashInfo = remember { TvCrashReporter.pending(this@MainActivity) }
                var showCrashScreen by remember { mutableStateOf(crashInfo != null) }

                FilmanTheme {
                    val pendingCrash = crashInfo
                    if (showCrashScreen && pendingCrash != null) {
                        TvCrashScreen(
                            crash = pendingCrash,
                            onRestart = {
                                TvCrashReporter.clear(this@MainActivity)
                                showCrashScreen = false
                            },
                            onClose = {
                                TvCrashReporter.clear(this@MainActivity)
                                showCrashScreen = false
                                finishAffinity()
                            }
                        )
                    } else {
                        Surface(
                            modifier = Modifier.fillMaxSize()
                        ) {
                            AppNavigation(
                                sessionState = sessionState,
                                connectivityMonitor = connectivityMonitor
                            )
                        }
                    }
                }
            }
        }
    }
}

@RequiresApi(Build.VERSION_CODES.O)
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun AppNavigation(
    sessionState: SessionState,
    connectivityMonitor: ConnectivityMonitor
) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val isOnline by connectivityMonitor.observeIsConnected()
        .collectAsState(initial = connectivityMonitor.isCurrentlyOnline())
    var refreshSignal by rememberSaveable { mutableIntStateOf(0) }
    var shouldRefreshAfterReconnect by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(sessionState, currentRoute) {
        when (sessionState) {
            SessionState.LoggedOut -> {
                if (currentRoute != LoginDestination.ROUTE) {
                    navController.navigate(LoginDestination.ROUTE) {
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
                if (currentRoute == LoginDestination.ROUTE || currentRoute == PremiumBlockedDestination.ROUTE) {
                    navController.navigate(HomeDestination.ROUTE) {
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
            refreshSignal += 1
            shouldRefreshAfterReconnect = false
        }
    }

    NavHost(
        navController = navController,
        startDestination = when (sessionState) {
            SessionState.Authenticated -> HomeDestination.ROUTE
            SessionState.PremiumBlocked -> PremiumBlockedDestination.ROUTE
            SessionState.LoggedOut -> LoginDestination.ROUTE
        }
    ) {
        composable(LoginDestination.ROUTE) {
            val loginViewModel: LoginViewModel = hiltViewModel()
            val deviceLoginViewModel: TvDeviceLoginViewModel = hiltViewModel()
            TvLoginScreen(
                viewModel = loginViewModel,
                deviceLoginViewModel = deviceLoginViewModel,
                onLoginSuccess = {
                    navController.navigate(HomeDestination.ROUTE) {
                        popUpTo(LoginDestination.ROUTE) { inclusive = true }
                    }
                }
            )
        }
        composable(HomeDestination.ROUTE) {
            val homeViewModel: HomeViewModel = hiltViewModel()
            TvHomeScreen(
                viewModel = homeViewModel,
                refreshSignal = refreshSignal,
                onMovieClick = { id -> navController.navigate(buildTvDetailsRoute(id, isSeries = false)) },
                onSeriesClick = { id -> navController.navigate(buildTvDetailsRoute(id, isSeries = true)) },
                onSearchClick = { navController.navigate("search") },
                onProfileClick = {
                    navController.navigate(LoginDestination.ROUTE) {
                        popUpTo(0) { inclusive = true }
                    }
                },
                onMyListNavigationClick = { navController.navigate("mylist") }
            )
        }
        composable(PremiumBlockedDestination.ROUTE) {
            val premiumBlockedViewModel: PremiumBlockedViewModel = hiltViewModel()
            val premiumUiState by premiumBlockedViewModel.uiState.collectAsState()

            LaunchedEffect(refreshSignal) {
                if (refreshSignal > 0) {
                    premiumBlockedViewModel.clearError()
                    premiumBlockedViewModel.retryRefresh()
                }
            }

            TvPremiumBlockedScreen(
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
        composable("search") {
            val searchViewModel: SearchViewModel = hiltViewModel()
            TvSearchScreen(
                viewModel = searchViewModel,
                refreshSignal = refreshSignal,
                onMovieClick = { id -> navController.navigate(buildTvDetailsRoute(id, isSeries = false)) },
                onSeriesClick = { id -> navController.navigate(buildTvDetailsRoute(id, isSeries = true)) },
                onBackClick = { navController.popBackStack() }
            )
        }
        composable("mylist") {
            val myListViewModel: MyListViewModel = hiltViewModel()
            TvMyListScreen(
                viewModel = myListViewModel,
                refreshSignal = refreshSignal,
                onMovieClick = { id -> navController.navigate(buildTvDetailsRoute(id, isSeries = false)) },
                onSeriesClick = { id -> navController.navigate(buildTvDetailsRoute(id, isSeries = true)) },
                onBackClick = { navController.popBackStack() }
            )
        }
        composable(
            route = "details/{id}/{isSeries}",
            arguments = listOf(
                navArgument("id") { type = NavType.IntType },
                navArgument("isSeries") { type = NavType.BoolType }
            )
        ) { backStackEntry ->
            val id = backStackEntry.arguments?.getInt("id") ?: 0
            val isSeries = backStackEntry.arguments?.getBoolean("isSeries") ?: false

            if (isSeries) {
                val detailsViewModel: SeriesDetailsViewModel = hiltViewModel()
                TvSeriesDetailsScreen(
                    id = id,
                    viewModel = detailsViewModel,
                    refreshSignal = refreshSignal,
                    onPlayClick = { episode: SeriesEpisodeView? ->
                        val episodeId = episode?.id ?: -1
                        val season = episode?.season ?: -1
                        navController.navigate(
                            buildTvPlayerRoute(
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
                            buildTvPlayerRoute(
                                seriesId = id,
                                season = season,
                                episodeId = episodeId,
                                startFromBeginning = true
                            )
                        )
                    },
                    onBackClick = { navController.popBackStack() },
                    onMovieClick = { recommendedId -> navController.navigate(buildTvDetailsRoute(recommendedId, isSeries = false)) },
                    onSeriesClick = { recommendedId -> navController.navigate(buildTvDetailsRoute(recommendedId, isSeries = true)) }
                )
            } else {
                val detailsViewModel: MovieDetailsViewModel = hiltViewModel()
                TvMovieDetailsScreen(
                    id = id,
                    viewModel = detailsViewModel,
                    refreshSignal = refreshSignal,
                    onPlayClick = { navController.navigate(buildTvPlayerRoute(movieId = id)) },
                    onPlayFromStartClick = {
                        navController.navigate(
                            buildTvPlayerRoute(movieId = id, startFromBeginning = true)
                        )
                    },
                    onBackClick = { navController.popBackStack() },
                    onMovieClick = { recommendedId -> navController.navigate(buildTvDetailsRoute(recommendedId, isSeries = false)) },
                    onSeriesClick = { recommendedId -> navController.navigate(buildTvDetailsRoute(recommendedId, isSeries = true)) }
                )
            }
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
            TvPlayerScreen(
                viewModel = playerViewModel,
                movieId = movieId,
                seriesId = seriesId,
                season = season,
                episodeId = episodeId,
                startFromBeginning = startFromBeginning,
                onBackClick = { navController.popBackStack() },
                onNavigateToEpisode = { target ->
                    val currentDestinationId = backStackEntry.destination.id
                    navController.navigate(
                        buildTvPlayerRoute(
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
                    val currentDestinationId = backStackEntry.destination.id
                    navController.navigate(
                        buildTvDetailsRoute(
                            id = target.id,
                            isSeries = target.contentType == "series"
                        )
                    ) {
                        launchSingleTop = true
                        popUpTo(currentDestinationId) { inclusive = true }
                    }
                },
                onNavigateToSeries = { recSeriesId ->
                    val currentDestinationId = backStackEntry.destination.id
                    navController.navigate(buildTvDetailsRoute(recSeriesId, isSeries = true)) {
                        launchSingleTop = true
                        popUpTo(currentDestinationId) { inclusive = true }
                    }
                }
            )
        }
    }
}

private object LoginDestination {
    const val ROUTE = "login"
}

private object HomeDestination {
    const val ROUTE = "home"
}

private object PremiumBlockedDestination {
    const val ROUTE = "premium_blocked"
}

private fun buildTvDetailsRoute(id: Int, isSeries: Boolean): String = "details/$id/$isSeries"

private fun buildTvPlayerRoute(
    movieId: Int = -1,
    seriesId: Int = -1,
    season: Int = -1,
    episodeId: Int = -1,
    startFromBeginning: Boolean = false
): String = "player?movieId=$movieId&seriesId=$seriesId&season=$season&episodeId=$episodeId" +
    "&startFromBeginning=$startFromBeginning"

private fun refreshCurrentTvDestination(navController: NavHostController) {
    val currentEntry = navController.currentBackStackEntry ?: return
    val refreshRoute = currentEntry.toTvRefreshRoute() ?: return

    navController.navigate(refreshRoute) {
        popUpTo(currentEntry.destination.id) { inclusive = true }
        launchSingleTop = true
    }
}

private fun NavBackStackEntry.toTvRefreshRoute(): String? {
    return when (destination.route) {
        LoginDestination.ROUTE -> LoginDestination.ROUTE
        HomeDestination.ROUTE -> HomeDestination.ROUTE
        PremiumBlockedDestination.ROUTE -> PremiumBlockedDestination.ROUTE
        "search" -> "search"
        "mylist" -> "mylist"
        "details/{id}/{isSeries}" -> {
            val id = arguments?.getInt("id") ?: return null
            val isSeries = arguments?.getBoolean("isSeries") ?: return null
            "details/$id/$isSeries"
        }

        "player?movieId={movieId}&seriesId={seriesId}&season={season}&episodeId={episodeId}&startFromBeginning={startFromBeginning}" -> {
            val movieId = arguments?.getInt("movieId") ?: -1
            val seriesId = arguments?.getInt("seriesId") ?: -1
            val season = arguments?.getInt("season") ?: -1
            val episodeId = arguments?.getInt("episodeId") ?: -1
            val startFromBeginning = arguments?.getBoolean("startFromBeginning") ?: false
            "player?movieId=$movieId&seriesId=$seriesId&season=$season&episodeId=$episodeId" +
                "&startFromBeginning=$startFromBeginning"
        }

        else -> destination.route
    }
}
