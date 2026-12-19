package com.example

import androidx.compose.runtime.*
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.domain.registry.CircuitTemplates
import com.example.simulation.CircuitSimulationEngine
import com.example.simulation.FftDistortionAnalyzer
import com.example.simulation.FftWindowType
import com.example.simulation.SimulationConfig
import com.example.simulation.SimulationMode
import com.example.simulation.SimulationResult
import com.example.ui.screens.InstrumentsScreen
import com.example.ui.theme.PerfectSimulatorTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.PI
import kotlin.math.sin
import kotlin.math.sqrt

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FftThdOscilloscopeTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `pure 50hz sine measures low thd high sinad and ieee 519 compliance across windows`() {
        val fs = 5000.0
        val f0 = 50.0
        val amp = 10.0
        // 800 samples = 160ms = 8 cycles (cleanly resolves main lobe across all window types)
        val samples = List(800) { i -> amp * sin(2.0 * PI * f0 * i / fs) }

        listOf(FftWindowType.HANN, FftWindowType.BLACKMAN, FftWindowType.FLAT_TOP).forEach { win ->
            val res = FftDistortionAnalyzer.analyze(samples, fs, windowType = win)
            assertNotNull(res)
            res!!
            assertEquals(50.0, res.fundamentalHz, 1.5)
            assertEquals(amp / sqrt(2.0), res.fundamentalRmsV, 0.25)
            assertTrue("Pure sine THD with ${win.label} should be < 1% (was ${res.thdFPercent}%)", res.thdFPercent < 1.0)
            assertTrue("Expected IEEE 519 pass for pure sine", res.ieee519Compliant)
            assertTrue("Expected SINAD > 35 dB for ${win.label} (was ${res.sinadDb})", res.sinadDb > 35.0)
            assertTrue("Expected SFDR > 35 dBc for ${win.label} (was ${res.sfdrDb})", res.sfdrDb > 35.0)
            assertTrue("Expected purity > 97% (was ${res.purityScorePercent})", res.purityScorePercent > 97.0)
        }

        val hamming = FftDistortionAnalyzer.analyze(samples, fs, windowType = FftWindowType.HAMMING)!!
        assertEquals(50.0, hamming.fundamentalHz, 1.5)
        assertTrue("Hamming THD should be < 1% (was ${hamming.thdFPercent}%)", hamming.thdFPercent < 1.0)
        assertTrue("Hamming SFDR should exceed 35 dBc (was ${hamming.sfdrDb})", hamming.sfdrDb > 35.0)
    }

    @Test
    fun `synthetic harmonic signal matches exact thd-f thd-r and odd-even asymmetry`() {
        val fs = 6400.0
        val f0 = 50.0
        val h1 = 10.0
        // 20% H3 (150 Hz) + 10% H5 (250 Hz) -> theoretical THD-F = sqrt(20^2 + 10^2) = 22.36%
        val samples = List(512) { i ->
            val t = i / fs
            h1 * sin(2.0 * PI * f0 * t) +
                (0.20 * h1) * sin(2.0 * PI * 3.0 * f0 * t) +
                (0.10 * h1) * sin(2.0 * PI * 5.0 * f0 * t)
        }

        val res = FftDistortionAnalyzer.analyze(samples, fs, windowType = FftWindowType.BLACKMAN)
        assertNotNull(res)
        res!!
        val expectedThdF = sqrt(20.0 * 20.0 + 10.0 * 10.0) // 22.36%
        val expectedThdR = (expectedThdF / sqrt(100.0 * 100.0 + expectedThdF * expectedThdF)) * 100.0 // 21.82%
        assertEquals(expectedThdF, res.thdFPercent, 1.2)
        assertEquals(expectedThdR, res.thdRPercent, 1.2)
        assertFalse("22.36% THD must fail IEEE 519 (<=5%)", res.ieee519Compliant)
        assertTrue("Odd harmonic RMS should dominate Even harmonic RMS", res.oddHarmonicRmsV > res.evenHarmonicRmsV * 5.0)

        val h3 = res.harmonics.first { it.order == 3 }
        val h5 = res.harmonics.first { it.order == 5 }
        assertEquals(20.0, h3.percentOfH1, 1.2)
        assertEquals(10.0, h5.percentOfH1, 1.0)
        assertTrue(h3.exceedsIeeeIndivLimit)
    }

    @Test
    fun `nonlinear transient rectifier simulation yields measurable harmonics in fft analyzer`() {
        val rectifier = CircuitTemplates.fullWaveBridgeRectifier()
        val simRes = CircuitSimulationEngine.simulate(
            rectifier,
            SimulationConfig(mode = SimulationMode.TRANSIENT, durationSec = 0.06, timeStepSec = 0.00025)
        )
        assertTrue(simRes.converged)
        assertTrue(simRes.timeSeries.size >= 40)

        val outNode = simRes.netlist.componentPins["c1"]?.get("p1") ?: 2
        val samples = simRes.timeSeries.map { it.nodeVoltages[outNode] ?: 0.0 }
        val dt = (simRes.timeSeries.last().timeSec - simRes.timeSeries.first().timeSec) / (simRes.timeSeries.size - 1)
        val res = FftDistortionAnalyzer.analyze(samples, 1.0 / dt, windowType = FftWindowType.HANN)
        assertNotNull(res)
        res!!
        assertTrue(res.harmonics.size >= 3)
        assertTrue("Crest factor must be positive", res.crestFactor > 0.5)
    }

    @Test
    fun `oscilloscope fft thd tab runs capture, switches window and scale, and renders spectrum and harmonics`() {
        val project = CircuitTemplates.fullWaveBridgeRectifier()
        val initialCfg = SimulationConfig(mode = SimulationMode.TRANSIENT, durationSec = 0.04, timeStepSec = 0.0002)

        composeRule.setContent {
            var simResult by remember { mutableStateOf<SimulationResult?>(null) }
            var cfgState by remember { mutableStateOf(initialCfg) }
            PerfectSimulatorTheme {
                InstrumentsScreen(
                    project = project,
                    simulationResult = simResult,
                    onRunMode = { mode ->
                        val nextCfg = cfgState.copy(mode = mode)
                        cfgState = nextCfg
                        simResult = CircuitSimulationEngine.simulate(project, nextCfg)
                    },
                    onExportWaveformCsv = {},
                    simConfig = cfgState,
                    onUpdateSimConfig = { cfgState = it }
                )
            }
        }
        composeRule.waitForIdle()

        // Switch to FFT tab while empty and trigger Capture directly from empty state button
        composeRule.onNodeWithTag("instrument_tab_fft_spectrum").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("fft_empty_card").assertIsDisplayed()
        composeRule.onNodeWithTag("fft_run_capture_btn").performClick()
        composeRule.waitForIdle()

        // Verify FFT & THD KPIs and PDF share action render cleanly
        composeRule.onNodeWithTag("fft_thd_summary_card").assertIsDisplayed()
        composeRule.onNodeWithTag("fft_purity_badge").assertIsDisplayed()
        composeRule.onNodeWithTag("fft_share_pdf_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("fft_fundamental_text").assertTextContains("f₀=", substring = true)
        composeRule.onNodeWithTag("fft_thd_text").assertTextContains("THD-F:", substring = true)
        composeRule.onNodeWithTag("fft_purity_metrics_text").assertTextContains("SINAD:", substring = true)
        composeRule.onNodeWithTag("fft_odd_even_text").assertTextContains("Purity:", substring = true)

        // Interact with top horizontal chips BEFORE scrolling down
        composeRule.onNodeWithTag("fft_win_blackman").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("fft_scale_linear_rms").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("fft_span_chip").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("fft_log_axis_chip").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("fft_dc_chip").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("fft_compare_ch2_chip").performClick()
        composeRule.waitForIdle()

        // Verify window change updated card header and scroll to spectrum, cursor, and harmonic table
        composeRule.onNodeWithTag("fft_thd_summary_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("fft_spectrum_canvas").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("fft_cursor_readout").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("fft_cursor_slider").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("fft_harmonics_card").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `scope view shows live THD shortcut chip that opens FFT spectrum analyzer directly`() {
        val project = CircuitTemplates.fullWaveBridgeRectifier()
        val simRes = CircuitSimulationEngine.simulate(
            project,
            SimulationConfig(mode = SimulationMode.TRANSIENT, durationSec = 0.04, timeStepSec = 0.0002)
        )

        composeRule.setContent {
            PerfectSimulatorTheme {
                InstrumentsScreen(
                    project = project,
                    simulationResult = simRes,
                    onRunMode = {},
                    onExportWaveformCsv = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("scope_open_fft_chip").assertIsDisplayed().assertTextContains("THD", substring = true).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("fft_thd_summary_card").assertIsDisplayed()
        composeRule.onNodeWithTag("fft_spectrum_canvas").performScrollTo().assertIsDisplayed()
    }
}
