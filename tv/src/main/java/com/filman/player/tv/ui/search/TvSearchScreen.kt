package com.filman.player.tv.ui.search

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import com.filman.player.core.i18n.resolveUiText
import com.filman.player.core.i18n.t
import com.filman.player.core.presentation.search.SearchState
import com.filman.player.core.presentation.search.SearchViewModel
import com.filman.player.core.presentation.series.activePlaybackProgress
import com.filman.player.tv.ui.components.TvErrorState
import com.filman.player.tv.ui.home.TvMovieItem

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class, ExperimentalTvMaterial3Api::class)
@Composable
fun TvSearchScreen(
    viewModel: SearchViewModel,
    refreshSignal: Int = 0,
    onMovieClick: (Int) -> Unit,
    onSeriesClick: (Int) -> Unit,
    onBackClick: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    var searchQuery by remember { mutableStateOf("") }
    var isTextFieldFocused by remember { mutableStateOf(false) }
    val searchFocusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        searchFocusRequester.requestFocus()
    }

    LaunchedEffect(refreshSignal) {
        if (refreshSignal > 0) {
            viewModel.refreshCurrentQuery()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .padding(48.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 32.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                onClick = onBackClick,
                modifier = Modifier.size(48.dp),
                shape = androidx.tv.material3.ClickableSurfaceDefaults.shape(CircleShape),
                border = androidx.tv.material3.ClickableSurfaceDefaults.border(
                    border = androidx.tv.material3.Border(androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.3f))),
                    focusedBorder = androidx.tv.material3.Border(androidx.compose.foundation.BorderStroke(2.dp, Color.White))
                ),
                colors = androidx.tv.material3.ClickableSurfaceDefaults.colors(
                    containerColor = Color.Transparent,
                    contentColor = Color.White,
                    focusedContainerColor = Color.White,
                    focusedContentColor = Color.Black
                )
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Wróć", modifier = Modifier.size(24.dp))
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 16.dp)
                    .border(
                        width = if (isTextFieldFocused) 2.dp else 1.dp,
                        color = if (isTextFieldFocused) Color.White else Color.White.copy(alpha = 0.3f),
                        shape = RoundedCornerShape(24.dp)
                    )
            ) {
                TextField(
                    value = searchQuery,
                    onValueChange = { query ->
                        searchQuery = query
                        viewModel.onQueryChanged(query)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(searchFocusRequester)
                        .onFocusChanged { isTextFieldFocused = it.isFocused },
                    placeholder = { androidx.compose.material3.Text(t("search.field.placeholder"), color = Color.Gray) },
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                        disabledContainerColor = Color.Transparent,
                        cursorColor = MaterialTheme.colorScheme.primary,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    ),
                    shape = RoundedCornerShape(24.dp),
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = Color.Gray) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            Surface(
                                onClick = {
                                    searchQuery = ""
                                    viewModel.onQueryChanged("")
                                },
                                modifier = Modifier.size(36.dp),
                                shape = androidx.tv.material3.ClickableSurfaceDefaults.shape(CircleShape),
                                border = androidx.tv.material3.ClickableSurfaceDefaults.border(
                                    border = androidx.tv.material3.Border(androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.3f))),
                                    focusedBorder = androidx.tv.material3.Border(androidx.compose.foundation.BorderStroke(2.dp, Color.White))
                                ),
                                colors = androidx.tv.material3.ClickableSurfaceDefaults.colors(
                                    containerColor = Color.Transparent,
                                    contentColor = Color.White,
                                    focusedContainerColor = Color.White,
                                    focusedContentColor = Color.Black
                                )
                            ) {
                                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Icon(Icons.Default.Close, contentDescription = "Wyczyść", modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    },
                    singleLine = true
                )
            }
        }

        Box(modifier = Modifier.fillMaxSize()) {
            when (val state = uiState) {
                is SearchState.Idle -> {
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(Icons.Default.Search, null, modifier = Modifier.size(64.dp), tint = Color.DarkGray)
                        Text(t("search.empty_prompt"), color = Color.Gray, modifier = Modifier.padding(top = 16.dp))
                    }
                }
                is SearchState.Loading -> {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center), color = MaterialTheme.colorScheme.primary)
                }
                is SearchState.Success -> {
                    if (state.movies.isEmpty() && state.series.isEmpty()) {
                        Text(
                            "Brak wyników dla \"$searchQuery\"",
                            color = Color.Gray,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(bottom = 48.dp),
                            verticalArrangement = Arrangement.spacedBy(24.dp)
                        ) {
                            if (state.movies.isNotEmpty()) {
                                item {
                                    Text(
                                        "Filmy",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(vertical = 8.dp)
                                    )
                                }
                                item {
                                    FlowRow(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(24.dp),
                                        maxItemsInEachRow = 5
                                    ) {
                                        state.movies.forEach { movie ->
                                            TvMovieItem(
                                                title = movie.title,
                                                posterUrl = movie.posterUrl,
                                                progressPercentage = movie.playbackProgress?.percentage,
                                                onClick = { onMovieClick(movie.id) }
                                            )
                                        }
                                    }
                                }
                            }

                            if (state.series.isNotEmpty()) {
                                item {
                                    Text(
                                        "Seriale",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(top = 24.dp, bottom = 8.dp)
                                    )
                                }
                                item {
                                    FlowRow(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(24.dp),
                                        maxItemsInEachRow = 5
                                    ) {
                                        state.series.forEach { s ->
                                            TvMovieItem(
                                                title = s.title,
                                                posterUrl = s.posterUrl,
                                                progressPercentage = s.activePlaybackProgress()?.percentage,
                                                onClick = { onSeriesClick(s.id) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                is SearchState.Error -> {
                    TvErrorState(
                        message = resolveUiText(state.message).orEmpty(),
                        onPrimaryAction = viewModel::refreshCurrentQuery,
                        onSecondaryAction = onBackClick
                    )
                }
            }
        }
    }
}
