package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import com.example.domain.calculators.BodePlotEngine
import com.example.domain.calculators.BodeTopology
import com.example.ui.screens.CalculatorsScreen
import com.example.ui.theme.PerfectSimulatorTheme
import kotlin.math.PI
import kotlin.math.atan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BodePlotTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `bode engine computes exact rc lpf, rc hpf, and rl cutoff magnitude and phase`() {
        val r = 1000.0
        val c = 159.154943e-9 // fc ~ 1000 Hz
        val fc = BodePlotEngine.computeCutoffHz(BodeTopology.RC_LOW_PASS, r, 10e-3, c)
        assertEquals(1000.0, fc, 0.5)

        val atFc = BodePlotEngine.evaluateAtFrequency(BodeTopology.RC_LOW_PASS, fc, r, 10e-3, c)
        assertEquals(-3.0103, atFc.magnitudeDb, 0.05)
        assertEquals(-45.0, atFc.phaseDeg, 0.1)

        val tenFc = BodePlotEngine.evaluateAtFrequency(BodeTopology.RC_LOW_PASS, fc * 10.0, r, 10e-3, c)
        assertEquals(-20.043, tenFc.magnitudeDb, 0.05)
        assertEquals(-atan(10.0) * 180.0 / PI, tenFc.phaseDeg, 0.1)

        val hpfAtFc = BodePlotEngine.evaluateAtFrequency(BodeTopology.RC_HIGH_PASS, fc, r, 10e-3, c)
        assertEquals(-3.0103, hpfAtFc.magnitudeDb, 0.05)
        assertEquals(45.0, hpfAtFc.phaseDeg, 0.1)

        val rlFc = BodePlotEngine.computeCutoffHz(BodeTopology.RL_LOW_PASS, 100.0, 10e-3, c)
        assertEquals(1591.55, rlFc, 0.5)
        val rlAtFc = BodePlotEngine.evaluateAtFrequency(BodeTopology.RL_LOW_PASS, rlFc, 100.0, 10e-3, c)
        assertEquals(-3.0103, rlAtFc.magnitudeDb, 0.05)
        assertEquals(-45.0, rlAtFc.phaseDeg, 0.1)
    }

    @Test
    fun `bode engine computes rlc resonance, bandwidth, notch, and phase margin accurately`() {
        // RLC Low-Pass with Q = 2 -> peak > 0 dB and -180 deg asymptotic phase
        val rlcLpf = BodePlotEngine.analyze(
            topology = BodeTopology.RLC_LOW_PASS,
            resistanceOhm = 5.0,
            inductanceH = 1e-3,
            capacitanceF = 10e-6,
            passbandGainDb = 0.0,
            startHz = 100.0,
            stopHz = 100_000.0
        )
        assertEquals(1591.55, rlcLpf.cutoffOrCenterHz, 1.0)
        assertEquals(2.0, rlcLpf.qFactor ?: 0.0, 0.01)
        assertTrue("Resonant Q=2 LPF should exhibit positive peaking > 5 dB", rlcLpf.peakGainDb > 5.0)
        assertTrue("2nd-order LPF high-freq phase approaches -180°", rlcLpf.samples.last().phaseDeg < -170.0)

        // Gain crossover + phase margin detection when passbandGainDb = 10 dB
        val withGain = BodePlotEngine.analyze(
            topology = BodeTopology.RLC_LOW_PASS,
            resistanceOhm = 10.0,
            inductanceH = 1e-3,
            capacitanceF = 10e-6,
            passbandGainDb = 10.0,
            startHz = 100.0,
            stopHz = 100_000.0
        )
        assertNotNull(withGain.gainCrossoverHz)
        assertNotNull(withGain.phaseMarginDeg)
        assertTrue((withGain.phaseMarginDeg ?: -1.0) > 0.0)

        // RLC Band-Pass BW = R / (2*pi*L)
        val rlcBpf = BodePlotEngine.analyze(
            topology = BodeTopology.RLC_BAND_PASS,
            resistanceOhm = 15.7,
            inductanceH = 1e-3,
            capacitanceF = 253.3e-9,
            startHz = 100.0,
            stopHz = 1_000_000.0
        )
        assertEquals(15.7 / (2.0 * PI * 1e-3), rlcBpf.bandwidthHz ?: 0.0, 5.0)

        // 50 Hz Notch attenuation
        val notch50 = BodePlotEngine.evaluateAtFrequency(
            topology = BodeTopology.RLC_NOTCH,
            frequencyHz = 50.0,
            resistanceOhm = 10.0,
            inductanceH = 100e-3,
            capacitanceF = 101.321e-6
        )
        assertTrue("Notch at resonant frequency should attenuate strongly (< -40 dB)", notch50.magnitudeDb < -40.0)
    }

    @Test
    fun `bode plot analyzer card opens from calculators grid and renders magnitude and phase charts`() {
        composeRule.setContent {
            PerfectSimulatorTheme {
                CalculatorsScreen()
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("calculators_grid").assertIsDisplayed()
        composeRule.onNodeWithTag("calculators_grid")
            .performScrollToNode(hasTestTag("calc_grid_card_bode_plot_lab"))
        composeRule.onNodeWithTag("calc_grid_card_bode_plot_lab").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("active_calculator_card").assertIsDisplayed()
        composeRule.onNodeWithTag("bode_plot_analyzer_pane").assertIsDisplayed()
        composeRule.onNodeWithTag("bode_cutoff_text").assertTextContains("1.00 kHz", substring = true)

        // Switch to 10 kHz RLC Band-Pass preset
        composeRule.onNodeWithTag("bode_preset_rlc_bpf_10k").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("bode_cutoff_text").assertTextContains("10.00 kHz", substring = true)

        // Verify charts & probe readout are rendered
        composeRule.onNodeWithTag("bode_magnitude_canvas").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("bode_phase_canvas").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("bode_probe_readout_text").performScrollTo().assertIsDisplayed()

        // Navigate back to calculators grid
        composeRule.onNodeWithTag("calc_detail_back_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("calculators_grid").assertIsDisplayed()
    }
}
