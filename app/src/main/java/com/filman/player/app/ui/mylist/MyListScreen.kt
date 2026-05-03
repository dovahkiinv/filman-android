package com.filman.player.app.ui.mylist

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.*
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.filman.player.app.ui.components.MovieItem
import com.filman.player.core.i18n.resolveUiText
import com.filman.player.core.i18n.t
import com.filman.player.core.presentation.mylist.MyListState
import com.filman.player.core.presentation.mylist.MyListViewModel
import com.filman.player.core.presentation.series.activePlaybackProgress

@Composable
fun MyListScreen(
    viewModel: MyListViewModel,
    refreshSignal: Int,
    onMovieClick: (Int) -> Unit,
    onSeriesClick: (Int) -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    var selectedTabIndex by remember { mutableIntStateOf(0) }
    val tabs = listOf(t("my_list.tab.watchlist"), t("my_list.tab.favourites"))

    // Odśwież dane przy każdym wejściu na ten ekran
    LaunchedEffect(Unit) {
        viewModel.loadData()
    }

    LaunchedEffect(refreshSignal) {
        if (refreshSignal > 0) {
            viewModel.refreshCurrentData()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .statusBarsPadding()
    ) {
        Text(
            text = t("my_list.title"),
            style = MaterialTheme.typography.headlineLarge.copy(
                fontWeight = FontWeight(950),
                fontSize = 20.sp,
                letterSpacing = (-1.2).sp
            ),
            color = Color.White,
            modifier = Modifier
                .padding(start = 16.dp, top = 4.dp, end = 16.dp, bottom = 12.dp)
        )

        TabRow(
            selectedTabIndex = selectedTabIndex,
            containerColor = Color.Black,
            contentColor = MaterialTheme.colorScheme.primary,
            indicator = { tabPositions ->
                TabRowDefaults.SecondaryIndicator(
                    modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTabIndex]),
                    color = MaterialTheme.colorScheme.primary
                )
            },
            divider = { HorizontalDivider(color = Color.DarkGray) }
        ) {
            tabs.forEachIndexed { index, title ->
                Tab(
                    selected = selectedTabIndex == index,
                    onClick = { selectedTabIndex = index },
                    text = { 
                        Text(
                            text = title, 
                            style = MaterialTheme.typography.titleMedium,
                            color = if (selectedTabIndex == index) Color.White else Color.Gray 
                        ) 
                    }
                )
            }
        }

        when (val state = uiState) {
            is MyListState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            is MyListState.Error -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(text = resolveUiText(state.message).orEmpty(), color = Color.Red)
                }
            }
            is MyListState.Success -> {
                val currentMovies = if (selectedTabIndex == 0) state.watchlistMovies else state.favouriteMovies
                val currentSeries = if (selectedTabIndex == 0) state.watchlistSeries else state.favouriteSeries

                if (currentMovies.isEmpty() && currentSeries.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(t("my_list.empty"), color = Color.Gray)
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        if (currentMovies.isNotEmpty()) {
                            item(span = { GridItemSpan(3) }) {
                                Text(t("content.movies"), style = MaterialTheme.typography.titleMedium, color = Color.Gray, modifier = Modifier.padding(bottom = 8.dp))
                            }
                            items(currentMovies) { movie ->
                                MovieItem(
                                    title = movie.title,
                                    posterUrl = movie.posterUrl,
                                    quality = movie.quality,
                                    version = movie.version,
                                    progressPercentage = movie.playbackProgress?.percentage,
                                    fillWidth = true,
                                    onClick = { onMovieClick(movie.id) }
                                )
                            }
                        }

                        if (currentSeries.isNotEmpty()) {
                            item(span = { GridItemSpan(3) }) {
                                Spacer(modifier = Modifier.height(16.dp))
                                Text(t("content.series"), style = MaterialTheme.typography.titleMedium, color = Color.Gray, modifier = Modifier.padding(bottom = 8.dp))
                            }
                            items(currentSeries) { series ->
                                MovieItem(
                                    title = series.title,
                                    posterUrl = series.posterUrl,
                                    quality = series.quality,
                                    version = series.version,
                                    progressPercentage = series.activePlaybackProgress()?.percentage,
                                    fillWidth = true,
                                    onClick = { onSeriesClick(series.id) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
