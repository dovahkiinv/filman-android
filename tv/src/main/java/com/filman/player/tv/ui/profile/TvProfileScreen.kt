package com.filman.player.tv.ui.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Button
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.filman.player.core.i18n.resolveUiText
import com.filman.player.core.i18n.t
import com.filman.player.core.presentation.profile.ProfileState
import com.filman.player.core.presentation.profile.ProfileViewModel
import com.filman.player.tv.ui.components.TvUiTestTags

enum class TvProfileEntryFocusTarget {
    BackButton,
    SettingsItem
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun TvProfileScreen(
    viewModel: ProfileViewModel,
    entryFocusTarget: TvProfileEntryFocusTarget = TvProfileEntryFocusTarget.BackButton,
    onLogoutSuccess: () -> Unit,
    onBackClick: () -> Unit,
    onSettingsClick: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()

    Box(modifier = Modifier.fillMaxSize()) {
        when (val state = uiState) {
            is ProfileState.Loading -> {
                CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center),
                    color = MaterialTheme.colorScheme.primary
                )
            }

            is ProfileState.Error -> {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(text = resolveUiText(state.message).orEmpty(), color = Color.White)
                    Button(
                        onClick = { viewModel.loadProfileData() },
                        modifier = Modifier.padding(top = 16.dp)
                    ) {
                        Text(t("common.retry"))
                    }
                }
            }

            is ProfileState.Success -> {
                TvProfileContent(
                    state = state,
                    entryFocusTarget = entryFocusTarget,
                    onBackClick = onBackClick,
                    onSettingsClick = onSettingsClick,
                    onLogoutClick = {
                        viewModel.logout()
                        onLogoutSuccess()
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun TvProfileContent(
    state: ProfileState.Success,
    entryFocusTarget: TvProfileEntryFocusTarget,
    onBackClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onLogoutClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val backButtonFocusRequester = remember { FocusRequester() }
    val settingsItemFocusRequester = remember { FocusRequester() }
    val logoutItemFocusRequester = remember { FocusRequester() }

    LaunchedEffect(entryFocusTarget) {
        withFrameNanos { }
        withFrameNanos { }
        runCatching {
            when (entryFocusTarget) {
                TvProfileEntryFocusTarget.BackButton -> backButtonFocusRequester.requestFocus()
                TvProfileEntryFocusTarget.SettingsItem -> settingsItemFocusRequester.requestFocus()
            }
        }
    }

    androidx.compose.foundation.lazy.LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 32.dp, end = 32.dp, top = 32.dp, bottom = 32.dp)
    ) {
        item {
            androidx.tv.material3.IconButton(
                onClick = onBackClick,
                modifier = Modifier
                    .padding(bottom = 16.dp)
                    .testTag(TvUiTestTags.PROFILE_BACK_BUTTON)
                    .focusRequester(backButtonFocusRequester)
                    .focusProperties {
                        up = FocusRequester.Cancel
                        down = settingsItemFocusRequester
                        left = FocusRequester.Cancel
                        right = FocusRequester.Cancel
                    },
                colors = androidx.tv.material3.IconButtonDefaults.colors(
                    focusedContainerColor = Color.White,
                    focusedContentColor = Color.Black
                )
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = t("common.back"))
            }
        }

        item {
            Text(
                text = t("profile.title"),
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontWeight = FontWeight(950),
                    fontSize = 24.sp,
                    letterSpacing = (-1.2).sp
                ),
                color = Color.White,
                modifier = Modifier.padding(bottom = 16.dp)
            )
        }

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Default.AccountCircle,
                    contentDescription = null,
                    modifier = Modifier.size(96.dp),
                    tint = Color.Gray
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = state.user.username,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Black,
                    color = Color.White
                )
                state.user.email?.let { email ->
                    Text(
                        text = email,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.Gray,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
                val premiumUntil = state.user.premiumUntilLabel
                if (!premiumUntil.isNullOrBlank()) {
                    Text(
                        text = t("profile.premium_until", premiumUntil),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 16.dp)
                    )
                }
            }
        }

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                TvProfileMenuItem(
                    icon = Icons.Default.Settings,
                    title = t("settings.title"),
                    iconColor = Color.White,
                    modifier = Modifier
                        .testTag(TvUiTestTags.PROFILE_SETTINGS_ITEM)
                        .focusRequester(settingsItemFocusRequester)
                        .focusProperties {
                            up = backButtonFocusRequester
                            down = logoutItemFocusRequester
                            left = FocusRequester.Cancel
                            right = FocusRequester.Cancel
                        },
                    onClick = onSettingsClick
                )
                TvProfileMenuItem(
                    icon = Icons.AutoMirrored.Filled.ExitToApp,
                    title = t("profile.menu.logout"),
                    iconColor = Color.Red.copy(alpha = 0.8f),
                    modifier = Modifier
                        .focusRequester(logoutItemFocusRequester)
                        .focusProperties {
                            up = settingsItemFocusRequester
                            down = FocusRequester.Cancel
                            left = FocusRequester.Cancel
                            right = FocusRequester.Cancel
                        },
                    onClick = onLogoutClick
                )
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun TvProfileMenuItem(
    icon: ImageVector,
    title: String,
    iconColor: Color = Color.White,
    trailingContent: @Composable (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    androidx.tv.material3.Surface(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp),
        shape = androidx.tv.material3.ClickableSurfaceDefaults.shape(androidx.compose.foundation.shape.RoundedCornerShape(12.dp)),
        colors = androidx.tv.material3.ClickableSurfaceDefaults.colors(
            containerColor = Color.White.copy(alpha = 0.05f),
            focusedContainerColor = Color.White.copy(alpha = 0.8f),
            focusedContentColor = Color.Black
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconColor,
                modifier = Modifier.size(24.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 16.dp)
            )
            if (trailingContent != null) {
                trailingContent()
            } else {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = Color.Gray,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
