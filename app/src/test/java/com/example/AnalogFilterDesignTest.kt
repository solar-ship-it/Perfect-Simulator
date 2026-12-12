package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import com.example.domain.calculators.AnalogFilterEngine
import com.example.domain.calculators.AnalogFilterResponseType
import com.example.domain.calculators.AnalogFilterTopology
import com.example.domain.calculators.FilterApproximation
import com.example.domain.calculators.FilterOrderOption
import com.example.ui.screens.CalculatorsScreen
import com.example.ui.theme.PerfectSimulatorTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.PI
import kotlin.math.sqrt

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AnalogFilterDesignTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `butterworth 2nd-order sallen-key LPF and HPF synthesize exact components and -3dB cutoff`() {
        val lpf = AnalogFilterEngine.analyze(
            topology = AnalogFilterTopology.SALLEN_KEY,
            responseType = AnalogFilterResponseType.LOW_PASS,
            approximation = FilterApproximation.BUTTERWORTH,
            orderOption = FilterOrderOption.SECOND,
            cutoffHz = 1000.0,
            baseCapNf = 10.0
        )

        val stage = lpf.stages.single()
        assertEquals(1.0 / sqrt(2.0), stage.qFactor, 1e-4)
        assertEquals(-3.01, lpf.gainAtCutoffDb, 0.03)
        // C1 = 4*Q^2*C2 = 2 * C2 = 20 nF
        assertEquals(20e-9, stage.c1F, 1e-12)
        assertEquals(10e-9, stage.c2F, 1e-12)
        // Verify f0 = 1 / (2*pi*R*sqrt(C1*C2)) == 1000 Hz
        val synthesizedF0 = 1.0 / (2.0 * PI * stage.r1Ohm * sqrt(stage.c1F * stage.c2F))
        assertEquals(1000.0, synthesizedF0, 1e-2)
        // 2nd-order Butterworth at 2*fc drops by 10*log10(1 + 2^4) = -12.30 dB
        assertEquals(-12.304, lpf.attenuationAt2xOrHalfFcDb, 0.05)

        val hpf = AnalogFilterEngine.analyze(
            topology = AnalogFilterTopology.SALLEN_KEY,
            responseType = AnalogFilterResponseType.HIGH_PASS,
            approximation = FilterApproximation.BUTTERWORTH,
            orderOption = FilterOrderOption.SECOND,
            cutoffHz = 100.0,
            baseCapNf = 100.0
        )
        val hpStage = hpf.stages.single()
        assertEquals(-3.01, hpf.gainAtCutoffDb, 0.03)
        assertEquals(100e-9, hpStage.c1F, 1e-12)
        assertEquals(100e-9, hpStage.c2F, 1e-12)
        val hpF0 = 1.0 / (2.0 * PI * hpStage.c1F * sqrt(hpStage.r1Ohm * hpStage.r2Ohm))
        assertEquals(100.0, hpF0, 1e-2)
    }

    @Test
    fun `4th-order chebyshev and passive RC RLC compute exact poles, ripple, and component values`() {
        val cheby = AnalogFilterEngine.analyze(
            topology = AnalogFilterTopology.SALLEN_KEY,
            responseType = AnalogFilterResponseType.LOW_PASS,
            approximation = FilterApproximation.CHEBYSHEV,
            orderOption = FilterOrderOption.FOURTH,
            cutoffHz = 20_000.0,
            baseCapNf = 1.0,
            rippleDb = 0.5
        )
        assertEquals(4, cheby.effectiveOrder)
        assertEquals(2, cheby.stages.size)
        // Even-order unity-gain Sallen-Key Chebyshev returns to DC gain (0 dB) at fc with +rippleDb passband peaks
        assertEquals(0.0, cheby.gainAtCutoffDb, 0.02)
        assertEquals(0.50, cheby.sweepPoints.maxOf { it.magnitudeDb }, 0.05)
        assertTrue(cheby.actualMinus3DbHz > 20_000.0)
        assertEquals(-80, cheby.rollOffDbPerDecade)
        assertTrue(cheby.stages[0].qFactor > cheby.stages[1].qFactor)
        assertNotNull(cheby.minOpAmpGbwHz)

        val rc = AnalogFilterEngine.analyze(
            topology = AnalogFilterTopology.PASSIVE_RC,
            responseType = AnalogFilterResponseType.LOW_PASS,
            approximation = FilterApproximation.BUTTERWORTH,
            orderOption = FilterOrderOption.FIRST,
            cutoffHz = 10_000.0,
            baseCapNf = 10.0
        )
        assertEquals(1, rc.effectiveOrder)
        assertEquals(-3.01, rc.gainAtCutoffDb, 0.03)
        assertEquals(1591.55, rc.stages.single().r1Ohm, 0.5)
        assertEquals(1600.0, rc.stages.single().r1E24Ohm, 0.5)

        val rlc = AnalogFilterEngine.analyze(
            topology = AnalogFilterTopology.PASSIVE_RLC,
            responseType = AnalogFilterResponseType.HIGH_PASS,
            approximation = FilterApproximation.BUTTERWORTH,
            orderOption = FilterOrderOption.SECOND,
            cutoffHz = 1_000_000.0,
            baseCapNf = 1.0,
            loadResistanceOhm = 50.0
        )
        val rlcStage = rlc.stages.single()
        val lVal = rlcStage.lH!!
        val resFreq = 1.0 / (2.0 * PI * sqrt(lVal * rlcStage.c1F))
        assertEquals(1_000_000.0, resFreq, 10.0)
        assertEquals(-3.01, rlc.gainAtCutoffDb, 0.03)
        assertEquals(81, rlc.sweepPoints.size)
    }

    @Test
    fun `analog filter tool opens from calculators grid and updates presets, topologies, and charts`() {
        composeRule.setContent {
            PerfectSimulatorTheme {
                CalculatorsScreen()
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("calculators_grid").assertIsDisplayed()
        composeRule.onNodeWithTag("calculators_grid")
            .performScrollToNode(hasTestTag("calc_grid_card_analog_filter_lab"))
        composeRule.onNodeWithTag("calc_grid_card_analog_filter_lab").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("active_calculator_card").assertIsDisplayed()
        composeRule.onNodeWithTag("analog_filter_pane").assertIsDisplayed()
        composeRule.onNodeWithTag("af_summary_card").assertIsDisplayed()
        composeRule.onNodeWithTag("af_primary_result_text").assertTextContains("1.00 kHz", substring = true)

        // Interact with top presets & mode chips before scrolling down
        composeRule.onNodeWithTag("af_preset_antialias_4th_cheby").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("af_primary_result_text").assertTextContains("20.00 kHz", substring = true)

        composeRule.onNodeWithTag("af_resp_high_pass").performScrollTo().performClick()
        composeRule.waitForIdle()

        // Scroll down to verify schematic canvas, response plot, stage BOM cards, and ripple input
        composeRule.onNodeWithTag("af_schematic_canvas").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("af_response_canvas").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("af_stages_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("af_input_fc").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("af_input_ripple").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("calc_detail_back_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("calculators_grid").assertIsDisplayed()
    }
}
