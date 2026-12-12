package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import com.example.domain.calculators.BjtBiasEngine
import com.example.domain.calculators.BjtBiasTopology
import com.example.domain.calculators.BjtOperatingRegion
import com.example.domain.calculators.BjtSolveMode
import com.example.ui.screens.CalculatorsScreen
import com.example.ui.theme.PerfectSimulatorTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BjtBiasTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `voltage divider analyze computes exact Thevenin, Q-point, load line, and region transitions`() {
        val active = BjtBiasEngine.calculate(
            topology = BjtBiasTopology.VOLTAGE_DIVIDER,
            solveMode = BjtSolveMode.ANALYZE_Q,
            vccV = 12.0,
            beta = 150.0,
            vbeV = 0.7,
            r1Ohm = 39_000.0,
            r2Ohm = 8_200.0,
            rcOhm = 2_200.0,
            reOhm = 680.0
        )

        val expectedVth = 12.0 * (8200.0 / 47_200.0)
        val expectedRth = (39_000.0 * 8_200.0) / 47_200.0
        assertEquals(expectedVth, active.vthV, 1e-4)
        assertEquals(expectedRth, active.rthOhm, 0.05)
        assertEquals(BjtOperatingRegion.ACTIVE, active.region)
        assertTrue(active.stabilityFactor < 12.0)
        assertEquals(12_000.0 / (2200.0 + 680.0), active.icSatMa, 1e-3)
        assertEquals(12.0, active.vceCutoffV, 1e-4)
        assertTrue(active.maxUnclippedVpp > 3.0)

        // Saturation test: Fixed base with small RB driving heavy collector load
        val saturated = BjtBiasEngine.calculate(
            topology = BjtBiasTopology.FIXED_BASE,
            solveMode = BjtSolveMode.ANALYZE_Q,
            vccV = 5.0,
            beta = 100.0,
            vbeV = 0.7,
            r1Ohm = 1_000.0,
            rcOhm = 470.0
        )
        assertEquals(BjtOperatingRegion.SATURATION, saturated.region)
        assertEquals(0.2, saturated.vceV, 1e-4)

        // Cutoff test: divider below VBE
        val cutoff = BjtBiasEngine.calculate(
            topology = BjtBiasTopology.VOLTAGE_DIVIDER,
            solveMode = BjtSolveMode.ANALYZE_Q,
            vccV = 12.0,
            beta = 150.0,
            vbeV = 0.7,
            r1Ohm = 100_000.0,
            r2Ohm = 2_200.0,
            rcOhm = 2_200.0,
            reOhm = 680.0
        )
        assertEquals(BjtOperatingRegion.CUTOFF, cutoff.region)
        assertEquals(0.0, cutoff.icMa, 1e-6)
        assertEquals(12.0, cutoff.vceV, 1e-4)
    }

    @Test
    fun `q-point synthesis round-trips exact target IC and VCE across topologies`() {
        listOf(
            BjtBiasTopology.VOLTAGE_DIVIDER,
            BjtBiasTopology.FIXED_BASE,
            BjtBiasTopology.EMITTER_STABILIZED,
            BjtBiasTopology.COLLECTOR_FEEDBACK
        ).forEach { topo ->
            val synthesized = BjtBiasEngine.calculate(
                topology = topo,
                solveMode = BjtSolveMode.SYNTHESIZE_R,
                vccV = 12.0,
                beta = 160.0,
                vbeV = 0.7,
                targetIcMa = 3.0,
                targetVceV = 5.5
            )
            assertEquals(BjtOperatingRegion.ACTIVE, synthesized.region)
            assertEquals(3.0, synthesized.icMa, 1e-2)
            assertEquals(5.5, synthesized.vceV, 1e-2)

            val verified = BjtBiasEngine.calculate(
                topology = topo,
                solveMode = BjtSolveMode.ANALYZE_Q,
                vccV = 12.0,
                beta = 160.0,
                vbeV = 0.7,
                r1Ohm = synthesized.r1Ohm,
                r2Ohm = synthesized.r2Ohm,
                rcOhm = synthesized.rcOhm,
                reOhm = synthesized.reOhm
            )
            assertEquals(3.0, verified.icMa, 1e-2)
            assertEquals(5.5, verified.vceV, 1e-2)
        }
    }

    @Test
    fun `bjt bias tool opens from calculators grid and renders load line and Q-point synthesis`() {
        composeRule.setContent {
            PerfectSimulatorTheme {
                CalculatorsScreen()
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("calculators_grid").assertIsDisplayed()
        composeRule.onNodeWithTag("calculators_grid")
            .performScrollToNode(hasTestTag("calc_grid_card_bjt_bias_lab"))
        composeRule.onNodeWithTag("calc_grid_card_bjt_bias_lab").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("active_calculator_card").assertIsDisplayed()
        composeRule.onNodeWithTag("bjt_bias_pane").assertIsDisplayed()
        composeRule.onNodeWithTag("bjt_summary_card").assertIsDisplayed()
        composeRule.onNodeWithTag("bjt_primary_result_text").assertTextContains("Q(VCE=", substring = true)

        // Interact with top presets & mode chips before scrolling down
        composeRule.onNodeWithTag("bjt_preset_synth_5v_2ma").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("bjt_primary_result_text").assertTextContains("2.20V", substring = true)
        composeRule.onNodeWithTag("bjt_primary_result_text").assertTextContains("2.00mA", substring = true)

        // Scroll down to verify load-line canvas, resistors card, Center Q button, and synth inputs
        composeRule.onNodeWithTag("bjt_load_line_canvas").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("bjt_resistors_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("bjt_center_q_btn").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("bjt_input_target_ic").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("calc_detail_back_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("calculators_grid").assertIsDisplayed()
    }
}
