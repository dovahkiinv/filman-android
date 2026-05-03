package com.filman.player.tv.ui.home

import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import androidx.compose.ui.unit.dp
import androidx.test.espresso.Espresso
import com.filman.player.core.data.api.model.auth.MeView
import com.filman.player.core.i18n.ProvideFilmanStrings
import com.filman.player.core.presentation.profile.ProfileState
import com.filman.player.core.presentation.theme.FilmanTheme
import com.filman.player.tv.ui.components.TvUiTestTags
import com.filman.player.tv.ui.profile.TvProfileContent
import com.filman.player.tv.ui.profile.TvProfileEntryFocusTarget
import com.filman.player.tv.ui.settings.TvSettingsEntryFocusTarget
import com.filman.player.tv.ui.settings.TvSettingsScreen
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalTestApi::class)
class TvRightPanelHostTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun openingProfileMovesFocusFromTopbarIntoPanel() {
        setHarnessContent()

        node(TvUiTestTags.HOME_PROFILE_BUTTON).assertIsFocused()

        openProfilePanel()
        waitForTag(TvUiTestTags.PROFILE_BACK_BUTTON)

        node(TvUiTestTags.PROFILE_BACK_BUTTON).assertIsFocused()
        node(BACKGROUND_FEED_TAG).assertIsNotFocused()
    }

    @Test
    fun openingSettingsKeepsFocusInsideRightPanel() {
        setHarnessContent()

        openSettingsPanel()

        node(TvUiTestTags.SETTINGS_BACK_BUTTON).assertIsFocused()

        node(TvUiTestTags.SETTINGS_BACK_BUTTON).performKeyInput {
            pressKey(Key.DirectionLeft)
        }

        node(TvUiTestTags.SETTINGS_BACK_BUTTON).assertIsFocused()
        node(BACKGROUND_FEED_TAG).assertIsNotFocused()
    }

    @Test
    fun backFromSettingsReturnsFocusToSettingsItemInProfile() {
        setHarnessContent()

        openSettingsPanel()

        dispatchBack()
        waitForTag(TvUiTestTags.PROFILE_SETTINGS_ITEM)

        node(TvUiTestTags.PROFILE_SETTINGS_ITEM).assertIsFocused()
    }

    @Test
    fun closingProfileReturnsFocusToTopbarProfileButton() {
        setHarnessContent()

        openProfilePanel()
        waitForTag(TvUiTestTags.PROFILE_BACK_BUTTON)
        node(TvUiTestTags.PROFILE_BACK_BUTTON).assertIsFocused()

        dispatchBack()
        waitForTag(TvUiTestTags.HOME_PROFILE_BUTTON)

        node(TvUiTestTags.HOME_PROFILE_BUTTON).assertIsFocused()
    }

    @Test
    fun languageDialogRestoresFocusToLanguageRow() {
        setHarnessContent()

        openSettingsPanel()

        node(TvUiTestTags.SETTINGS_BACK_BUTTON).performKeyInput {
            pressKey(Key.DirectionDown)
        }
        node(TvUiTestTags.SETTINGS_LANGUAGE_ROW).assertIsFocused()

        node(TvUiTestTags.SETTINGS_LANGUAGE_ROW).performKeyInput {
            pressKey(Key.DirectionCenter)
        }
        waitForTag(TvUiTestTags.SETTINGS_LANGUAGE_OPTION_PREFIX + "pl")

        node(
            TvUiTestTags.SETTINGS_LANGUAGE_OPTION_PREFIX + "pl"
        ).assertIsFocused()

        Espresso.pressBack()
        composeRule.waitForIdle()
        waitForTag(TvUiTestTags.SETTINGS_LANGUAGE_ROW)

        node(TvUiTestTags.SETTINGS_LANGUAGE_ROW).assertIsFocused()
    }

    private fun setHarnessContent() {
        composeRule.setContent {
            ProvideFilmanStrings {
                FilmanTheme {
                    TvRightPanelHarness()
                }
            }
        }

        composeRule.waitForIdle()
    }

    private fun openSettingsPanel() {
        openProfilePanel()
        waitForTag(TvUiTestTags.PROFILE_BACK_BUTTON)
        node(TvUiTestTags.PROFILE_BACK_BUTTON).performKeyInput {
            pressKey(Key.DirectionDown)
        }
        node(TvUiTestTags.PROFILE_SETTINGS_ITEM).assertIsFocused()
        node(TvUiTestTags.PROFILE_SETTINGS_ITEM).performKeyInput {
            pressKey(Key.DirectionCenter)
        }
        waitForTag(TvUiTestTags.SETTINGS_BACK_BUTTON)
    }

    private fun openProfilePanel() {
        node(TvUiTestTags.HOME_PROFILE_BUTTON).performKeyInput {
            pressKey(Key.DirectionCenter)
        }
    }

    private fun dispatchBack() {
        composeRule.activityRule.scenario.onActivity { activity ->
            activity.onBackPressedDispatcher.onBackPressed()
        }
        composeRule.waitForIdle()
    }

    private fun waitForTag(tag: String) {
        composeRule.waitUntil(timeoutMillis = 10_000) {
            composeRule.onAllNodesWithTag(tag, useUnmergedTree = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun node(tag: String) = composeRule.onNodeWithTag(tag, useUnmergedTree = true)
}

private const val BACKGROUND_FEED_TAG = "tv.test.backgroundFeed"

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun TvRightPanelHarness() {
    var panelState by remember { mutableStateOf<TvRightPanelState?>(null) }
    var profileEntryFocusTarget by remember { mutableStateOf(TvProfileEntryFocusTarget.BackButton) }
    var returnFocusToProfileButton by remember { mutableStateOf(false) }

    val topBarProfileFocusRequester = remember { FocusRequester() }
    val backgroundFeedFocusRequester = remember { FocusRequester() }

    fun openProfilePanel() {
        profileEntryFocusTarget = TvProfileEntryFocusTarget.BackButton
        returnFocusToProfileButton = false
        panelState = TvRightPanelState.Profile
    }

    fun openSettingsPanel() {
        returnFocusToProfileButton = false
        panelState = TvRightPanelState.Settings
    }

    fun closePanelToHome() {
        panelState = null
        returnFocusToProfileButton = true
    }

    fun returnToProfile() {
        profileEntryFocusTarget = TvProfileEntryFocusTarget.SettingsItem
        panelState = TvRightPanelState.Profile
    }

    LaunchedEffect(Unit) {
        withFrameNanos { }
        withFrameNanos { }
        runCatching { topBarProfileFocusRequester.requestFocus() }
    }

    LaunchedEffect(panelState, returnFocusToProfileButton) {
        if (panelState == null && returnFocusToProfileButton) {
            withFrameNanos { }
            withFrameNanos { }
            runCatching { topBarProfileFocusRequester.requestFocus() }
            returnFocusToProfileButton = false
        }
    }

    BackHandler(enabled = panelState != null) {
        when (panelState) {
            TvRightPanelState.Profile -> closePanelToHome()
            TvRightPanelState.Settings -> returnToProfile()
            null -> Unit
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            Surface(
                onClick = ::openProfilePanel,
                modifier = Modifier
                    .testTag(TvUiTestTags.HOME_PROFILE_BUTTON)
                    .focusRequester(topBarProfileFocusRequester)
                    .focusProperties {
                        canFocus = panelState == null
                        up = FocusRequester.Cancel
                        down = backgroundFeedFocusRequester
                        left = FocusRequester.Cancel
                        right = FocusRequester.Cancel
                    },
                shape = androidx.tv.material3.ClickableSurfaceDefaults.shape(RoundedCornerShape(24.dp)),
                colors = androidx.tv.material3.ClickableSurfaceDefaults.colors(
                    containerColor = Color.Transparent,
                    contentColor = Color.White,
                    focusedContainerColor = Color.White,
                    focusedContentColor = Color.Black
                )
            ) {
                Text(
                    text = "Profil",
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                )
            }

            Surface(
                onClick = {},
                modifier = Modifier
                    .width(260.dp)
                    .height(140.dp)
                    .testTag(BACKGROUND_FEED_TAG)
                    .focusRequester(backgroundFeedFocusRequester)
                    .focusProperties {
                        canFocus = panelState == null
                        up = topBarProfileFocusRequester
                        down = FocusRequester.Cancel
                        left = FocusRequester.Cancel
                        right = FocusRequester.Cancel
                    },
                colors = androidx.tv.material3.ClickableSurfaceDefaults.colors(
                    containerColor = Color.DarkGray.copy(alpha = 0.5f),
                    contentColor = Color.White,
                    focusedContainerColor = Color.White,
                    focusedContentColor = Color.Black
                )
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = androidx.compose.ui.Alignment.Center) {
                    Text("Feed")
                }
            }
        }

        TvRightPanelHost(
            panelState = panelState,
            modifier = Modifier.align(androidx.compose.ui.Alignment.CenterEnd)
        ) { currentPanelState ->
            when (currentPanelState) {
                TvRightPanelState.Profile -> TvProfileContent(
                    state = ProfileState.Success(
                        user = MeView(
                            id = 7,
                            username = "tester",
                            email = "tester@example.com"
                        ),
                        continueWatching = emptyList()
                    ),
                    entryFocusTarget = profileEntryFocusTarget,
                    onBackClick = ::closePanelToHome,
                    onSettingsClick = ::openSettingsPanel,
                    onLogoutClick = {}
                )

                TvRightPanelState.Settings -> TvSettingsScreen(
                    entryFocusTarget = TvSettingsEntryFocusTarget.BackButton,
                    onBackClick = ::returnToProfile
                )
            }
        }
    }
}
