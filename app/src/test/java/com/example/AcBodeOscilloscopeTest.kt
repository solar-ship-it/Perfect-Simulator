package com.example

import androidx.compose.runtime.*
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.domain.model.CircuitProject
import com.example.domain.model.PlacedComponent
import com.example.domain.model.WireSegment
import com.example.domain.registry.CircuitTemplates
import com.example.simulation.BodeAnalyzer
import com.example.simulation.CircuitSimulationEngine
import com.example.simulation.SimulationConfig
import com.example.simulation.SimulationMode
import com.example.simulation.SimulationResult
import com.example.ui.screens.InstrumentsScreen
import com.example.ui.theme.PerfectSimulatorTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AcBodeOscilloscopeTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `rc low-pass mna ac sweep matches exact -3db cutoff, -45deg phase, and -20db per dec slope`() {
        val v1 = PlacedComponent("v1", "ac_voltage", "VAC1", x = 2f, y = 4f, numericParams = mapOf("amplitude" to 5.0))
        val r1 = PlacedComponent("r1", "resistor", "R1", x = 6f, y = 4f, numericParams = mapOf("resistance" to 1000.0))
        val c1 = PlacedComponent("c1", "capacitor", "C1", x = 10f, y = 6f, numericParams = mapOf("capacitance" to 100e-9, "esr" to 0.0))
        val g1 = PlacedComponent("g1", "ground", "GND1", x = 6f, y = 10f)
        val proj = CircuitProject(
            id = "rc_lpf_exact",
            name = "RC LPF Exact",
            components = listOf(v1, r1, c1, g1),
            wires = listOf(
                WireSegment("w1", "v1", "pos", "r1", "p1"),
                WireSegment("w2", "r1", "p2", "c1", "p1"),
                WireSegment("w3", "v1", "neg", "g1", "gnd"),
                WireSegment("w4", "c1", "p2", "g1", "gnd")
            )
        )

        val res = CircuitSimulationEngine.simulate(
            proj,
            SimulationConfig(mode = SimulationMode.AC_FREQUENCY, acStartHz = 10.0, acStopHz = 100_000.0, acPointsPerDecade = 24)
        )
        assertTrue(res.converged)
        val outNode = res.netlist.componentPins["c1"]!!["p1"]!!
        val summary = BodeAnalyzer.summarizeNode(res.acPoints, outNode)
        assertNotNull(summary)
        summary!!

        val expectedFc = 1.0 / (2.0 * Math.PI * 1000.0 * 100e-9) // 1591.55 Hz
        assertEquals(0.0, summary.dcGainDb, 0.05)
        assertNotNull(summary.cutoffHighHz)
        assertEquals(expectedFc, summary.cutoffHighHz!!, 25.0)
        assertEquals(-45.0, summary.phaseAtCutoffDeg!!, 1.5)
        assertEquals(-20.0, summary.highFreqSlopeDbPerDec!!, 1.0)
        assertTrue("High-freq phase should approach -90°", res.acPoints.last().nodePhasesDeg[outNode]!! < -85.0)
    }

    @Test
    fun `rc high-pass and rlc series resonance produce continuous phase and resonant peak`() {
        // High-Pass: V1 -> C1 -> R1 -> GND
        val v1 = PlacedComponent("v1", "ac_voltage", "VAC1", x = 2f, y = 4f, numericParams = mapOf("amplitude" to 12.0))
        val c1 = PlacedComponent("c1", "capacitor", "C1", x = 6f, y = 4f, numericParams = mapOf("capacitance" to 100e-9, "esr" to 0.0))
        val r1 = PlacedComponent("r1", "resistor", "R1", x = 10f, y = 6f, numericParams = mapOf("resistance" to 1000.0))
        val g1 = PlacedComponent("g1", "ground", "GND1", x = 6f, y = 10f)
        val hpf = CircuitProject(
            id = "rc_hpf",
            name = "RC HPF",
            components = listOf(v1, c1, r1, g1),
            wires = listOf(
                WireSegment("w1", "v1", "pos", "c1", "p1"),
                WireSegment("w2", "c1", "p2", "r1", "p1"),
                WireSegment("w3", "v1", "neg", "g1", "gnd"),
                WireSegment("w4", "r1", "p2", "g1", "gnd")
            )
        )
        val hpfRes = CircuitSimulationEngine.simulate(
            hpf,
            SimulationConfig(mode = SimulationMode.AC_FREQUENCY, acStartHz = 10.0, acStopHz = 100_000.0, acPointsPerDecade = 20)
        )
        assertTrue(hpfRes.converged)
        val hpfOut = hpfRes.netlist.componentPins["r1"]!!["p1"]!!
        val hpfSum = BodeAnalyzer.summarizeNode(hpfRes.acPoints, hpfOut)!!
        assertEquals(1591.55, hpfSum.cutoffLowHz!!, 30.0)
        assertEquals(45.0, hpfSum.phaseAtCutoffDeg!!, 2.0)
        assertEquals(0.0, hpfRes.acPoints.last().nodeMagnitudesDb[hpfOut]!!, 0.05)

        // Series RLC resonance across capacitor: 0° -> -180° smooth unwrapped phase & Q peak
        val rlcRes = CircuitSimulationEngine.simulate(
            CircuitTemplates.rlcSeriesResonance(),
            SimulationConfig(mode = SimulationMode.AC_FREQUENCY, acStartHz = 10.0, acStopHz = 20_000.0, acPointsPerDecade = 24)
        )
        assertTrue(rlcRes.converged)
        val tankCapNode = rlcRes.netlist.componentPins["c1"]!!["p1"]!!
        val rlcSum = BodeAnalyzer.summarizeNode(rlcRes.acPoints, tankCapNode)!!
        assertTrue("RLC resonant capacitor peak should exceed +5 dB (was ${rlcSum.peakGainDb})", rlcSum.peakGainDb > 5.0)
        assertEquals(503.3, rlcSum.peakFreqHz, 60.0)
        val lastPhase = rlcRes.acPoints.last().nodePhasesDeg[tankCapNode]!!
        assertTrue("High-freq 2nd-order RLC capacitor phase should approach -180° (was $lastPhase)", lastPhase < -165.0)
        // Verify smooth phase steps (no 360° wraparound glitches)
        for (i in 1 until rlcRes.acPoints.size) {
            val dp = abs(rlcRes.acPoints[i].nodePhasesDeg[tankCapNode]!! - rlcRes.acPoints[i - 1].nodePhasesDeg[tankCapNode]!!)
            assertTrue("Phase jump between adjacent points exceeded 180° ($dp°)", dp < 180.0)
        }
    }

    @Test
    fun `opamp non-inverting amplifier and 1ph transformer simulate accurately in ac bode mode`() {
        val opRes = CircuitSimulationEngine.simulate(
            CircuitTemplates.opampNonInvertingAmp(),
            SimulationConfig(mode = SimulationMode.AC_FREQUENCY, acStartHz = 10.0, acStopHz = 5_000_000.0, acPointsPerDecade = 16)
        )
        assertTrue(opRes.converged)
        val opOutNode = opRes.netlist.componentPins["u1"]!!["out"]!!
        val opSum = BodeAnalyzer.summarizeNode(opRes.acPoints, opOutNode)!!
        // Closed-loop gain = 1 + 9k/1k = 10 V/V = 20.0 dB
        assertEquals(20.0, opSum.dcGainDb, 0.15)
        // 3 MHz GBW / 10 = 300 kHz -3dB bandwidth
        assertNotNull(opSum.cutoffHighHz)
        assertTrue("10x op-amp (GBW=3MHz) -3dB BW should be ~300kHz (was ${opSum.cutoffHighHz})", opSum.cutoffHighHz!! in 200_000.0..420_000.0)

        // Coupled 1-phase transformer 230V -> 23V (-20 dB step-down)
        val ac = PlacedComponent("ac1", "ac_voltage", "VAC1", x = 2f, y = 4f, numericParams = mapOf("amplitude" to 230.0))
        val xf = PlacedComponent("t1", "transformer", "T1", x = 8f, y = 4f, numericParams = mapOf("primaryV" to 230.0, "secondaryV" to 23.0, "windingR" to 0.2))
        val rl = PlacedComponent("rl", "resistor", "RL1", x = 14f, y = 4f, numericParams = mapOf("resistance" to 100.0))
        val g1 = PlacedComponent("g1", "ground", "GND1", x = 8f, y = 10f)
        val xfProj = CircuitProject(
            id = "xfmr_ac",
            name = "Transformer AC",
            components = listOf(ac, xf, rl, g1),
            wires = listOf(
                WireSegment("w1", "ac1", "pos", "t1", "p1"),
                WireSegment("w2", "ac1", "neg", "g1", "gnd"),
                WireSegment("w3", "t1", "p2", "g1", "gnd"),
                WireSegment("w4", "t1", "s1", "rl", "p1"),
                WireSegment("w5", "t1", "s2", "g1", "gnd"),
                WireSegment("w6", "rl", "p2", "g1", "gnd")
            )
        )
        val xfRes = CircuitSimulationEngine.simulate(
            xfProj,
            SimulationConfig(mode = SimulationMode.AC_FREQUENCY, acStartHz = 50.0, acStopHz = 5000.0, acPointsPerDecade = 10)
        )
        assertTrue(xfRes.converged)
        val secNode = xfRes.netlist.componentPins["rl"]!!["p1"]!!
        val midPt = xfRes.acPoints[xfRes.acPoints.size / 2]
        assertEquals(-20.0, midPt.nodeMagnitudesDb[secNode]!!, 0.5)
    }

    @Test
    fun `oscilloscope screen runs ac bode sweep and plots magnitude, phase, cutoff, and cursor`() {
        val project = CircuitTemplates.rcLowPassFilter()
        var latestConfig = SimulationConfig(mode = SimulationMode.AC_FREQUENCY, acStartHz = 1.0, acStopHz = 10_000.0, acPointsPerDecade = 16)

        composeRule.setContent {
            var simResult by remember { mutableStateOf<SimulationResult?>(null) }
            var cfgState by remember { mutableStateOf(latestConfig) }
            PerfectSimulatorTheme {
                InstrumentsScreen(
                    project = project,
                    simulationResult = simResult,
                    onRunMode = { mode ->
                        val runCfg = cfgState.copy(mode = mode)
                        cfgState = runCfg
                        latestConfig = runCfg
                        simResult = CircuitSimulationEngine.simulate(project, runCfg)
                    },
                    onExportWaveformCsv = {},
                    simConfig = cfgState,
                    onUpdateSimConfig = {
                        cfgState = it
                        latestConfig = it
                    }
                )
            }
        }
        composeRule.waitForIdle()

        // Switch to Bode / DC tab and run AC Bode sweep
        composeRule.onNodeWithTag("instrument_tab_bode_sweep").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("scope_run_ac_bode").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("scope_status_subtitle").assertTextContains("AC Bode", substring = true)
        composeRule.onNodeWithTag("scope_status_subtitle").assertTextContains("freq pts", substring = true)
        composeRule.onNodeWithTag("bode_summary_card").assertIsDisplayed()
        composeRule.onNodeWithTag("bode_cutoff_text").assertTextContains("fc(-3dB):", substring = true)
        composeRule.onNodeWithTag("bode_cutoff_text").assertTextContains("15.", substring = true)

        // Tap CH1 chip to cycle probed node & preset sweep chip BEFORE scrolling down
        composeRule.onNodeWithTag("bode_preset_1_100000").performClick()
        composeRule.waitForIdle()
        assertEquals(1.0, latestConfig.acStartHz, 0.01)
        assertEquals(100_000.0, latestConfig.acStopHz, 0.01)

        composeRule.onNodeWithTag("scope_bode_mag_canvas").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("scope_bode_phase_canvas").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("bode_cursor_readout").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("bode_cursor_freq_text").assertTextContains("Frequency Cursor:", substring = true)

        // Tap CH1 chip in fixed header bar to cycle probed node cleanly
        composeRule.onNodeWithTag("scope_ch1_chip").performClick()
        composeRule.waitForIdle()
    }
}
