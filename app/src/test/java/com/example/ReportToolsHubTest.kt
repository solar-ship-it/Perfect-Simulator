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
import com.example.ui.screens.ReportToolsHubPane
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
class ReportToolsHubTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun homeScreen_reportToolsButtonOpensHub() {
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
        composeRule.onNodeWithTag("home_nav_report_tools").performScrollTo().performClick()
        assertEquals("calc:report_tools_hub", openedToolKey)
    }

    @Test
    fun reportToolsHubPane_filtersAndLaunchesReportTools() {
        var openedLab: String? = null
        composeRule.setContent {
            PerfectSimulatorTheme {
                ReportToolsHubPane(onOpenLab = { openedLab = it })
            }
        }
        composeRule.onNodeWithTag("report_tools_hub_pane").assertIsDisplayed()
        composeRule.onNodeWithTag("report_group_audit_inspection").performScrollTo().performClick()
        composeRule.onNodeWithTag("report_tool_card_solar_audit_lab").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("report_tools_search_input").performScrollTo().performTextInput("Thermal")
        composeRule.onNodeWithTag("report_tool_card_thermal_drone_inspector_lab").performScrollTo().performClick()
        assertEquals("thermal_drone_inspector_lab", openedLab)
    }

    @Test
    fun calculatorsScreen_opensReportToolsHubAndNavigatesToTool() {
        assertTrue(GlobalAppSearch.search("Report Tools").any { it.payloadId == "report_tools_hub" })
        composeRule.setContent {
            PerfectSimulatorTheme {
                CalculatorsScreen(initialToolId = "report_tools_hub")
            }
        }
        composeRule.onNodeWithTag("report_tools_hub_pane").assertIsDisplayed()
        composeRule.onNodeWithTag("report_branding_toggle_btn").performScrollTo().performClick()
        composeRule.onNodeWithTag("report_branding_card_embedded").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("report_branding_toggle_btn").performScrollTo().performClick()
        composeRule.onNodeWithTag("report_tool_card_solar_boq_tender_lab").performScrollTo().performClick()
        composeRule.onNodeWithTag("solar_boq_tender_pane").assertIsDisplayed()
    }
}
