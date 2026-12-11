package com.example

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.example.data.settings.UserSettings
import com.example.simulation.SimulationConfig
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.PerfectSimulatorTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SettingsAboutUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `settings shows profile picture, linkedin and github buttons, and version only`() {
        val openedUrls = mutableListOf<String>()
        val fakeUriHandler = object : UriHandler {
            override fun openUri(uri: String) {
                openedUrls.add(uri)
            }
        }

        composeRule.setContent {
            PerfectSimulatorTheme {
                CompositionLocalProvider(LocalUriHandler provides fakeUriHandler) {
                    SettingsScreen(
                        settings = UserSettings(),
                        simConfig = SimulationConfig(),
                        onSetTheme = {},
                        onSetStandard = {},
                        onSetElectronFlow = {},
                        onSetShowGrid = {},
                        onSetSnapGrid = {},
                        onSetAutosave = {},
                        onUpdateSimConfig = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("settings_list").performScrollToNode(hasTestTag("settings_about_card"))
        composeRule.onNodeWithTag("settings_about_card").assertIsDisplayed()
        composeRule.onNodeWithTag("about_profile_image").assertIsDisplayed()
        composeRule.onNodeWithTag("about_linkedin_btn").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("about_github_btn").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        assertEquals(
            listOf(
                "https://www.linkedin.com/in/md-atikul-islam/",
                "https://github.com/solar-ship-it/Perfect-Simulator"
            ),
            openedUrls
        )

        composeRule.onNodeWithTag("settings_list").performScrollToNode(hasTestTag("settings_version_card"))
        composeRule.onNodeWithTag("settings_version_card").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_version_text")
            .assertTextContains("Version ${BuildConfig.VERSION_NAME}")

        composeRule.onNodeWithTag("settings_security_card").assertDoesNotExist()
        composeRule.onNodeWithText("App Signing & Play Protect Security", substring = true).assertDoesNotExist()
        composeRule.onNodeWithText("SHA-256", substring = true).assertDoesNotExist()
    }
}
