package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import com.example.domain.calculators.TransformerDesignEngine
import com.example.domain.calculators.TransformerModelMode
import com.example.domain.calculators.TransformerPolarity
import com.example.ui.screens.CalculatorsScreen
import com.example.ui.theme.PerfectSimulatorTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.abs
import kotlin.math.sqrt

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TransformerDesignTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `ideal transformer computes exact turns ratio, reflected impedance, and max power transfer`() {
        val expectedOptN = sqrt(2500.0 / 8.0)
        val matched = TransformerDesignEngine.analyze(
            mode = TransformerModelMode.IDEAL,
            primaryV = 100.0,
            freqHz = 1000.0,
            primaryTurns = expectedOptN * 100.0,
            secondaryTurns = 100.0,
            primaryInductanceH = 1.0,
            secondaryInductanceH = 1.0,
            couplingK = 1.0,
            primaryDcrOhm = 0.0,
            secondaryDcrOhm = 0.0,
            sourceZOhm = 2500.0,
            loadROhm = 8.0,
            loadXOhm = 0.0,
            coreAreaCm2 = 6.5
        )

        assertEquals(expectedOptN, matched.turnsRatioNpOverNs, 1e-4)
        assertEquals(expectedOptN, matched.optimalMatchRatio, 1e-4)
        assertEquals(2500.0, matched.reflectedImpedanceRealOhm, 0.1)
        assertEquals(50.0, matched.primaryVoltageV, 0.05) // 100V divided equally between Rs and Zin
        assertTrue(matched.powerTransferPercent >= 99.99)
        assertEquals(100.0, matched.efficiencyPercent, 1e-4)
        assertTrue(matched.vswr <= 1.01)

        val mismatched = TransformerDesignEngine.analyze(
            mode = TransformerModelMode.IDEAL,
            primaryV = 100.0,
            freqHz = 1000.0,
            primaryTurns = 100.0,
            secondaryTurns = 100.0,
            primaryInductanceH = 1.0,
            secondaryInductanceH = 1.0,
            couplingK = 1.0,
            primaryDcrOhm = 0.0,
            secondaryDcrOhm = 0.0,
            sourceZOhm = 2500.0,
            loadROhm = 8.0,
            loadXOhm = 0.0,
            coreAreaCm2 = 6.5
        )
        assertTrue(mismatched.powerTransferPercent < 5.0)
        assertTrue(mismatched.reflectionCoeffMag > 0.9)
    }

    @Test
    fun `coupled transformer computes mutual inductance, aiding opposing, losses, polarity, and sweep`() {
        val inPhase = TransformerDesignEngine.analyze(
            mode = TransformerModelMode.COUPLED,
            primaryV = 10.0,
            freqHz = 1_000_000.0,
            primaryTurns = 20.0,
            secondaryTurns = 10.0,
            primaryInductanceH = 100e-6,
            secondaryInductanceH = 25e-6,
            couplingK = 0.96,
            primaryDcrOhm = 0.5,
            secondaryDcrOhm = 0.2,
            sourceZOhm = 50.0,
            loadROhm = 12.5,
            loadXOhm = 0.0,
            coreAreaCm2 = 0.8,
            polarity = TransformerPolarity.IN_PHASE
        )

        val inverting = TransformerDesignEngine.analyze(
            mode = TransformerModelMode.COUPLED,
            primaryV = 10.0,
            freqHz = 1_000_000.0,
            primaryTurns = 20.0,
            secondaryTurns = 10.0,
            primaryInductanceH = 100e-6,
            secondaryInductanceH = 25e-6,
            couplingK = 0.96,
            primaryDcrOhm = 0.5,
            secondaryDcrOhm = 0.2,
            sourceZOhm = 50.0,
            loadROhm = 12.5,
            loadXOhm = 0.0,
            coreAreaCm2 = 0.8,
            polarity = TransformerPolarity.INVERTING
        )

        assertEquals(48e-6, inPhase.mutualInductanceH, 1e-9)
        assertEquals(221e-6, inPhase.seriesAidingLH, 1e-9)
        assertEquals(29e-6, inPhase.seriesOpposingLH, 1e-9)
        assertEquals(2.0, inPhase.effectiveTurnsRatio, 1e-6)
        assertTrue(inPhase.efficiencyPercent in 80.0..99.9)
        assertTrue(inPhase.windingLossW > 0.0)
        assertEquals(33, inPhase.sweepPoints.size)

        // Polarity inversion shifts phase by ~180 deg
        val phaseDiff = abs(inPhase.secondaryPhaseDeg - inverting.secondaryPhaseDeg)
        assertEquals(180.0, if (phaseDiff > 180.0) 360.0 - phaseDiff else phaseDiff, 0.5)
    }

    @Test
    fun `transformer tool opens from calculators grid and updates presets, modes, and diagrams`() {
        composeRule.setContent {
            PerfectSimulatorTheme {
                CalculatorsScreen()
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("calculators_grid").assertIsDisplayed()
        composeRule.onNodeWithTag("calculators_grid")
            .performScrollToNode(hasTestTag("calc_grid_card_transformer_design_lab"))
        composeRule.onNodeWithTag("calc_grid_card_transformer_design_lab").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("active_calculator_card").assertIsDisplayed()
        composeRule.onNodeWithTag("transformer_design_pane").assertIsDisplayed()
        composeRule.onNodeWithTag("tr_summary_card").assertIsDisplayed()
        composeRule.onNodeWithTag("tr_ratio_text").assertTextContains("a =", substring = true)
        composeRule.onNodeWithTag("tr_diagram_canvas").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("tr_freq_canvas").performScrollTo().assertIsDisplayed()

        // Switch to Coupled RF Balun preset and test Auto-Match button + details card
        composeRule.onNodeWithTag("tr_preset_rf_balun_1_4").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tr_apply_opt_match_btn").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tr_details_card").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("calc_detail_back_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("calculators_grid").assertIsDisplayed()
    }
}
