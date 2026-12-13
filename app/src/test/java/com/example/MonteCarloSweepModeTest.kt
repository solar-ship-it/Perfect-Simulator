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
import com.example.simulation.CircuitSimulationEngine
import com.example.simulation.ConnectivityEngine
import com.example.simulation.MonteCarloDistType
import com.example.simulation.MonteCarloDomain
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MonteCarloSweepModeTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun buildDividerProject(): CircuitProject {
        val v1 = PlacedComponent("v1", "dc_voltage", "V1", x = 2f, y = 4f, numericParams = mapOf("voltage" to 12.0))
        val r1 = PlacedComponent("r1", "resistor", "R1", x = 6f, y = 4f, numericParams = mapOf("resistance" to 1000.0))
        val r2 = PlacedComponent("r2", "resistor", "R2", x = 10f, y = 6f, numericParams = mapOf("resistance" to 2000.0))
        val g1 = PlacedComponent("g1", "ground", "GND1", x = 6f, y = 10f)
        return CircuitProject(
            id = "mc_div",
            name = "MC Divider",
            components = listOf(v1, r1, r2, g1),
            wires = listOf(
                WireSegment("w1", "v1", "pos", "r1", "p1"),
                WireSegment("w2", "r1", "p2", "r2", "p1"),
                WireSegment("w3", "v1", "neg", "g1", "gnd"),
                WireSegment("w4", "r2", "p2", "g1", "gnd")
            )
        )
    }

    private fun buildRcLowPassProject(): CircuitProject {
        val v1 = PlacedComponent("v1", "ac_voltage", "VAC1", x = 2f, y = 4f, numericParams = mapOf("amplitude" to 5.0))
        val r1 = PlacedComponent("r1", "resistor", "R1", x = 6f, y = 4f, numericParams = mapOf("resistance" to 1000.0))
        val c1 = PlacedComponent("c1", "capacitor", "C1", x = 10f, y = 6f, numericParams = mapOf("capacitance" to 100e-9, "esr" to 0.0))
        val g1 = PlacedComponent("g1", "ground", "GND1", x = 6f, y = 10f)
        return CircuitProject(
            id = "mc_rc_lpf",
            name = "MC RC LPF",
            components = listOf(v1, r1, c1, g1),
            wires = listOf(
                WireSegment("w1", "v1", "pos", "r1", "p1"),
                WireSegment("w2", "r1", "p2", "c1", "p1"),
                WireSegment("w3", "v1", "neg", "g1", "gnd"),
                WireSegment("w4", "c1", "p2", "g1", "gnd")
            )
        )
    }

    @Test
    fun `dc divider monte carlo sweep captures signed sensitivities, tolerance scaling, and distribution spread`() {
        val proj = buildDividerProject()
        val netlist = ConnectivityEngine.compile(proj)
        val outNode = netlist.componentPins["r2"]!!["p1"]!!

        val res5 = CircuitSimulationEngine.simulate(
            proj,
            SimulationConfig(
                mode = SimulationMode.MONTE_CARLO,
                mcDomain = MonteCarloDomain.DC_OPERATING_POINT,
                mcRuns = 120,
                mcDefaultTolerancePct = 5.0,
                mcDistribution = MonteCarloDistType.GAUSSIAN_3SIGMA,
                mcTargetNode = outNode,
                mcSeed = 101L
            )
        )
        assertTrue(res5.converged)
        val mc5 = res5.monteCarloResult
        assertNotNull(mc5)
        mc5!!
        assertEquals(8.0, mc5.nominalValue, 0.02)
        assertEquals(120, mc5.convergedRuns)
        assertEquals(8.0, mc5.mean, 0.12)
        assertTrue("StdDev should be positive", mc5.stdDev > 0.02)

        val r1Sens = mc5.sensitivities.firstOrNull { it.refDes == "R1" }
        val r2Sens = mc5.sensitivities.firstOrNull { it.refDes == "R2" }
        assertNotNull(r1Sens)
        assertNotNull(r2Sens)
        assertTrue("Higher R1 lowers Vout (expected negative r, got ${r1Sens!!.correlationR})", r1Sens.correlationR < -0.3)
        assertTrue("Higher R2 raises Vout (expected positive r, got ${r2Sens!!.correlationR})", r2Sens.correlationR > 0.3)
        val totalVarShare = mc5.sensitivities.sumOf { it.varianceSharePercent }
        assertEquals(100.0, totalVarShare, 1.0)

        // Tighter ±1% tolerance must reduce stdDev significantly and improve Cpk vs ±10%
        val res1 = CircuitSimulationEngine.simulate(
            proj,
            SimulationConfig(
                mode = SimulationMode.MONTE_CARLO,
                mcDomain = MonteCarloDomain.DC_OPERATING_POINT,
                mcRuns = 120,
                mcDefaultTolerancePct = 1.0,
                mcDistribution = MonteCarloDistType.GAUSSIAN_3SIGMA,
                mcTargetNode = outNode,
                mcSpecMin = 7.75,
                mcSpecMax = 8.25,
                mcSeed = 101L
            )
        ).monteCarloResult!!

        val res10Uniform = CircuitSimulationEngine.simulate(
            proj,
            SimulationConfig(
                mode = SimulationMode.MONTE_CARLO,
                mcDomain = MonteCarloDomain.DC_OPERATING_POINT,
                mcRuns = 120,
                mcDefaultTolerancePct = 10.0,
                mcDistribution = MonteCarloDistType.UNIFORM,
                mcTargetNode = outNode,
                mcSpecMin = 7.75,
                mcSpecMax = 8.25,
                mcSeed = 101L
            )
        ).monteCarloResult!!

        assertTrue("±1% stdDev (${res1.stdDev}) must be smaller than ±5% (${mc5.stdDev})", res1.stdDev < mc5.stdDev * 0.4)
        assertTrue("±1% Cpk (${res1.cpk}) must exceed ±10% Uniform Cpk (${res10Uniform.cpk})", res1.cpk > res10Uniform.cpk)
        assertTrue("±1% yield (${res1.yieldPercent}%) must exceed ±10% Uniform yield (${res10Uniform.yieldPercent}%)", res1.yieldPercent > res10Uniform.yieldPercent)
    }

    @Test
    fun `ac bode monte carlo sweep tracks cutoff frequency spread envelope and inverse r c correlations`() {
        val rcProj = buildRcLowPassProject()
        val netlist = ConnectivityEngine.compile(rcProj)
        val outNode = netlist.componentPins["c1"]!!["p1"]!!

        val res = CircuitSimulationEngine.simulate(
            rcProj,
            SimulationConfig(
                mode = SimulationMode.MONTE_CARLO,
                mcDomain = MonteCarloDomain.AC_BODE_CUTOFF,
                mcRuns = 60,
                mcDefaultTolerancePct = 10.0,
                mcDistribution = MonteCarloDistType.GAUSSIAN_3SIGMA,
                mcTargetNode = outNode,
                acStartHz = 50.0,
                acStopHz = 50_000.0,
                acPointsPerDecade = 14,
                mcSeed = 77L
            )
        )
        assertTrue(res.converged)
        val mc = res.monteCarloResult!!
        assertEquals("Hz", mc.metricUnit)
        assertEquals(1591.55, mc.nominalValue, 45.0)
        assertTrue("Cutoff stdDev should reflect ±10% R and C variations", mc.stdDev > 25.0)

        val rSens = mc.sensitivities.first { it.refDes == "R1" }
        val cSens = mc.sensitivities.first { it.refDes == "C1" }
        assertTrue("Higher R reduces fc = 1/(2πRC) (r=${rSens.correlationR})", rSens.correlationR < -0.25)
        assertTrue("Higher C reduces fc = 1/(2πRC) (r=${cSens.correlationR})", cSens.correlationR < -0.25)

        assertTrue("AC Bode Monte Carlo should produce spread envelope", mc.envelopePoints.size >= 16)
        mc.envelopePoints.forEach { pt ->
            assertTrue("Envelope max >= nom", pt.maxValue >= pt.nominalValue - 1e-6)
            assertTrue("Envelope nom >= min", pt.nominalValue >= pt.minValue - 1e-6)
        }
    }

    @Test
    fun `transient and active semiconductor schematics support monte carlo parameter sweep`() {
        val rcTransient = CircuitTemplates.rcLowPassFilter()
        val transRes = CircuitSimulationEngine.simulate(
            rcTransient,
            SimulationConfig(
                mode = SimulationMode.MONTE_CARLO,
                mcDomain = MonteCarloDomain.TRANSIENT_PEAK,
                mcRuns = 35,
                mcDefaultTolerancePct = 8.0,
                durationSec = 0.02,
                mcSeed = 55L
            )
        )
        assertTrue(transRes.converged)
        val transMc = transRes.monteCarloResult!!
        assertEquals("V", transMc.metricUnit)
        assertTrue(transMc.nominalValue > 0.5)
        assertTrue(transMc.envelopePoints.size >= 20)

        // Active BJT switch template should extract BJT beta sensitivity
        val bjtProj = CircuitTemplates.npnTransistorLedDriver()
        val bjtRes = CircuitSimulationEngine.simulate(
            bjtProj,
            SimulationConfig(
                mode = SimulationMode.MONTE_CARLO,
                mcDomain = MonteCarloDomain.DC_OPERATING_POINT,
                mcRuns = 40,
                mcDefaultTolerancePct = 5.0,
                mcSeed = 99L
            )
        )
        assertTrue(bjtRes.converged)
        val bjtMc = bjtRes.monteCarloResult!!
        assertTrue(
            "Expected BJT beta parameter among extracted Monte Carlo sensitivities",
            bjtMc.sensitivities.any { it.paramKey == "beta" }
        )
    }

    @Test
    fun `oscilloscope monte carlo tab executes mna tolerance sweep and switches to ac bode envelope`() {
        val project = buildRcLowPassProject()
        var latestConfig = SimulationConfig(
            mode = SimulationMode.MONTE_CARLO,
            mcDomain = MonteCarloDomain.DC_OPERATING_POINT,
            mcRuns = 50,
            mcDefaultTolerancePct = 5.0,
            acStartHz = 50.0,
            acStopHz = 50_000.0,
            acPointsPerDecade = 12
        )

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

        // Open Monte Carlo tab & run DC sweep first
        composeRule.onNodeWithTag("instrument_tab_monte_carlo").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("scope_run_monte_carlo").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("scope_status_subtitle").assertTextContains("Yield", substring = true)

        // Interact with top horizontal tolerance & domain chips BEFORE scrolling down
        composeRule.onNodeWithTag("mc_scope_tol_1").performClick()
        composeRule.waitForIdle()
        assertEquals(1.0, latestConfig.mcDefaultTolerancePct, 0.01)

        composeRule.onNodeWithTag("mc_scope_domain_ac_bode_cutoff").performClick()
        composeRule.waitForIdle()
        assertEquals(MonteCarloDomain.AC_BODE_CUTOFF, latestConfig.mcDomain)
        composeRule.onNodeWithTag("scope_status_subtitle").assertTextContains("AC Bode", substring = true)

        // Scroll down to inspect yield, capability, histogram, envelope, sensitivity, and scatter plots
        composeRule.onNodeWithTag("mc_scope_yield_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("mc_scope_yield_text").performScrollTo().assertTextContains("% Yield", substring = true)
        composeRule.onNodeWithTag("mc_scope_cpk_text").performScrollTo().assertTextContains("Cpk:", substring = true)
        composeRule.onNodeWithTag("mc_scope_histogram_canvas").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("mc_scope_envelope_canvas").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("mc_scope_sensitivity_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("mc_scope_scatter_canvas").performScrollTo().assertIsDisplayed()
    }
}
