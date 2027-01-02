package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.example.domain.reference.GlobalAppSearch
import com.example.domain.registry.CircuitTemplates
import com.example.ui.screens.CalculatorsScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.SolarDesignToolsHubPane
import com.example.ui.theme.PerfectSimulatorTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi")
class SolarDesignToolsHubTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun homeScreen_solarDesignToolsButtonOpensHub() {
        var openedToolKey: String? = null
        composeRule.setContent {
            PerfectSimulatorTheme {
                HomeScreen(
                    activeProject = CircuitTemplates.solarBatterySystem(),
                    recentProjects = emptyList(),
                    onOpenToolKey = { openedToolKey = it },
                    onNewBlankProject = {},
                    onOpenDesigner = {},
                    onOpenTemplate = { _, _ -> },
                    onOpenProject = {},
                    onOpenTemplatesGallery = {},
                    onNavigateRoute = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_nav_solar_design_tools").performScrollTo().performClick()
        assertEquals("calc:solar_design_tools_hub", openedToolKey)
    }

    @Test
    fun solarDesignToolsHubPane_filtersByCategoryAndSearch() {
        var openedTool: String? = null
        composeRule.setContent {
            PerfectSimulatorTheme {
                SolarDesignToolsHubPane(onOpenTool = { openedTool = it })
            }
        }
        composeRule.onNodeWithTag("solar_design_tools_hub_pane").assertIsDisplayed()
        composeRule.onNodeWithTag("solar_quick_datasheets_btn").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("solar_group_layout_shade").performScrollTo().performClick()
        composeRule.onNodeWithTag("solar_tool_card_rcc_solar_layout_lab").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("solar_group_bess_storage").performScrollTo().performClick()
        composeRule.onNodeWithTag("solar_tool_card_bess_dispatch_lab").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("solar_group_all").performScrollTo().performClick()
        composeRule.onNodeWithTag("solar_tools_search_input").performScrollTo().performTextInput("Thermal")
        composeRule.onNodeWithTag("solar_tool_card_thermal_drone_inspector_lab").performScrollTo().performClick()
        assertEquals("thermal_drone_inspector_lab", openedTool)
    }

    @Test
    fun calculatorsScreen_opensSolarDesignToolsHubAndLaunchesRccLayout() {
        assertTrue(GlobalAppSearch.search("Solar Design Tools").any { it.payloadId == "solar_design_tools_hub" })
        composeRule.setContent {
            PerfectSimulatorTheme {
                CalculatorsScreen(initialToolId = "solar_design_tools_hub")
            }
        }
        composeRule.onNodeWithTag("solar_design_tools_hub_pane").assertIsDisplayed()
        composeRule.onNodeWithTag("solar_tool_card_rcc_solar_layout_lab").performScrollTo().performClick()
        composeRule.onNodeWithTag("rcc_solar_layout_pane").assertIsDisplayed()
    }
}
