package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import com.example.ui.screens.CalculatorsScreen
import com.example.ui.screens.ConvertersScreen
import com.example.ui.theme.PerfectSimulatorTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ToolsGridUiRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `calculators screen shows grid first and opens single calculator on click`() {
        var switchedToConverters = false
        composeRule.setContent {
            PerfectSimulatorTheme {
                CalculatorsScreen(
                    onSwitchToConverters = { switchedToConverters = true }
                )
            }
        }

        composeRule.onNodeWithTag("calculators_grid").assertIsDisplayed()
        composeRule.onNodeWithTag("calc_grid_card_bess_lab").assertIsDisplayed()
        assertTrue(
            "Single calculator card should be hidden while on grid",
            composeRule.onAllNodesWithTag("active_calculator_card").fetchSemanticsNodes().isEmpty()
        )

        // Scroll to and open a single calculator
        composeRule.onNodeWithTag("calculators_grid")
            .performScrollToNode(hasTestTag("calc_grid_card_ohms_law"))
        composeRule.onNodeWithTag("calc_grid_card_ohms_law").performClick()

        composeRule.onNodeWithTag("active_calculator_card").assertIsDisplayed()
        composeRule.onNodeWithTag("calc_detail_back_btn").assertIsDisplayed()
        assertTrue(
            "Calculators grid should be hidden while inside single calculator",
            composeRule.onAllNodesWithTag("calculators_grid").fetchSemanticsNodes().isEmpty()
        )

        // Return to grid
        composeRule.onNodeWithTag("calc_detail_back_btn").performClick()
        composeRule.onNodeWithTag("calculators_grid").assertIsDisplayed()

        // Switch page to Converters
        composeRule.onNodeWithTag("switch_to_converters_btn").performClick()
        assertTrue(switchedToConverters)
    }

    @Test
    fun `converters screen shows grid first and opens single converter on click`() {
        var switchedToCalculators = false
        composeRule.setContent {
            PerfectSimulatorTheme {
                ConvertersScreen(
                    onSwitchToCalculators = { switchedToCalculators = true }
                )
            }
        }

        composeRule.onNodeWithTag("converters_grid").assertIsDisplayed()
        composeRule.onNodeWithTag("conv_grid_card_special_wire_gauge").assertIsDisplayed()
        assertTrue(
            "Single converter card should be hidden while on grid",
            composeRule.onAllNodesWithTag("active_calculator_card").fetchSemanticsNodes().isEmpty()
        )

        // Scroll to and open direct conversion tool (Amps to kW)
        composeRule.onNodeWithTag("converters_grid")
            .performScrollToNode(hasTestTag("conv_grid_card_amps_to_kw"))
        composeRule.onNodeWithTag("conv_grid_card_amps_to_kw").performClick()

        composeRule.onNodeWithTag("active_calculator_card").assertIsDisplayed()
        composeRule.onNodeWithTag("conv_detail_back_btn").assertIsDisplayed()
        assertTrue(
            "Converters grid should be hidden while inside single converter",
            composeRule.onAllNodesWithTag("converters_grid").fetchSemanticsNodes().isEmpty()
        )

        // Return to converters grid
        composeRule.onNodeWithTag("conv_detail_back_btn").performClick()
        composeRule.onNodeWithTag("converters_grid").assertIsDisplayed()

        // Also verify SI unit converter opens singly
        composeRule.onNodeWithTag("converters_grid")
            .performScrollToNode(hasTestTag("conv_grid_card_unit_voltage"))
        composeRule.onNodeWithTag("conv_grid_card_unit_voltage").performClick()
        composeRule.onNodeWithTag("unit_converter_card").assertIsDisplayed()
        composeRule.onNodeWithTag("conv_detail_back_btn").performClick()
        composeRule.onNodeWithTag("converters_grid").assertIsDisplayed()

        // Switch page to Calculators
        composeRule.onNodeWithTag("switch_to_calculators_btn").performClick()
        assertTrue(switchedToCalculators)
    }

    @Test
    fun `sample style phase calculator renders radio buttons hides PF for DC and opens formula dialog`() {
        composeRule.setContent {
            PerfectSimulatorTheme {
                ConvertersScreen()
            }
        }

        composeRule.onNodeWithTag("converters_grid")
            .performScrollToNode(hasTestTag("conv_grid_card_amps_to_kw"))
        composeRule.onNodeWithTag("conv_grid_card_amps_to_kw").performClick()

        composeRule.onNodeWithText("Direct current").assertIsDisplayed()
        composeRule.onNodeWithText("Alternating single-phase").assertIsDisplayed()
        composeRule.onNodeWithText("Alternating three-phase").assertIsDisplayed()
        composeRule.onNodeWithTag("calc_input_pf").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("calc_action_btn").performScrollTo().assertIsDisplayed()

        // Selecting Direct current should hide Cos phi (pf) input row
        composeRule.onNodeWithText("Direct current").performClick()
        assertTrue(
            "Power factor input should be hidden in Direct current mode",
            composeRule.onAllNodesWithTag("calc_input_pf").fetchSemanticsNodes().isEmpty()
        )

        // Tapping f(x) opens Formula & Steps dialog
        composeRule.onNodeWithTag("tool_formula_btn").performClick()
        composeRule.onNodeWithText("Formula & Steps").assertIsDisplayed()
    }

    @Test
    fun `sample style power unit converter displays underlined input conversion button and framed results`() {
        composeRule.setContent {
            PerfectSimulatorTheme {
                ConvertersScreen()
            }
        }

        composeRule.onNodeWithTag("converters_grid")
            .performScrollToNode(hasTestTag("conv_grid_card_unit_power"))
        composeRule.onNodeWithTag("conv_grid_card_unit_power").performClick()

        composeRule.onNodeWithTag("unit_value_input").assertIsDisplayed()
        composeRule.onNodeWithTag("unit_convert_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("unit_converter_result").assertIsDisplayed()
        composeRule.onNodeWithText("0.1 kW", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("BTU/h", substring = true).performScrollTo().assertIsDisplayed()
    }
}
