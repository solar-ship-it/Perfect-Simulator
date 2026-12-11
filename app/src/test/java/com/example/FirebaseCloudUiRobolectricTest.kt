package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import com.example.data.firebase.CloudCircuitRepository
import com.example.data.settings.UserSettings
import com.example.simulation.SimulationConfig
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.PerfectSimulatorTheme
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FirebaseCloudUiRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `cloud repository document id validator matches firestore rules`() {
        assertTrue(CloudCircuitRepository.isValidDocId("proj_123-abc.json"))
        assertFalse(CloudCircuitRepository.isValidDocId(""))
        assertFalse(CloudCircuitRepository.isValidDocId("bad id with spaces"))
        assertFalse(CloudCircuitRepository.isValidDocId("bad/slash"))
        assertFalse(CloudCircuitRepository.isValidDocId("a".repeat(129)))
    }

    @Test
    fun `auth screen renders Google Sign-In entry point cleanly`() {
        composeRule.setContent {
            PerfectSimulatorTheme {
                AuthScreen(enableAutoSignIn = false)
            }
        }
        composeRule.onNodeWithTag("google_sign_in_button")
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun `settings screen shows signed-in account card and sign out button`() {
        composeRule.setContent {
            PerfectSimulatorTheme {
                SettingsScreen(
                    settings = UserSettings(),
                    simConfig = SimulationConfig(),
                    userDisplayName = "Atikul Islam",
                    userEmail = "atikuldesk@gmail.com",
                    syncedProjectsCount = 3,
                    onSignOut = {},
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
        composeRule.onNodeWithTag("settings_account_card").assertIsDisplayed()
        composeRule.onNodeWithTag("sign_out_button").assertIsDisplayed()
    }
}
