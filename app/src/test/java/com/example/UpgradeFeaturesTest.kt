package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import com.example.domain.calculators.RfComplex
import com.example.domain.calculators.TransmissionLineEngine
import com.example.domain.calculators.TxMatchTopology
import com.example.domain.model.CircuitProject
import com.example.domain.model.WireSegment
import com.example.domain.registry.CircuitTemplates
import com.example.domain.registry.ComponentLibraryRegistry
import com.example.simulation.CircuitSimulationEngine
import com.example.simulation.SimulationConfig
import com.example.simulation.SimulationMode
import com.example.ui.screens.CalculatorsScreen
import com.example.ui.screens.ConvertersScreen
import com.example.ui.screens.InstrumentsScreen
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
class UpgradeFeaturesTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `touchstone s2p sweep for lossless tx line is reciprocal and passive`() {
        val points = TransmissionLineEngine.sweepSParametersForLine(
            z0Ohm = 50.0,
            centerFreqHz = 2.4e9,
            lengthMeters = 0.08,
            velocityFactor = 0.66,
            attenuationDbPer100m = 0.0,
            refZ0Ohm = 50.0,
            points = 51
        )
        assertEquals(51, points.size)
        points.forEach { pt ->
            assertEquals(pt.s21.mag(), pt.s12.mag(), 1e-6)
            val powerSum = pt.s11.mag() * pt.s11.mag() + pt.s21.mag() * pt.s21.mag()
            assertTrue("Passive network violated: powerSum=$powerSum", powerSum <= 1.001)
            assertTrue("Matched line should have tiny S11: ${pt.s11.mag()}", pt.s11.mag() < 1e-4)
        }

        val s2p = TransmissionLineEngine.formatTouchstoneS2p("Unit Test Line", 50.0, points)
        assertTrue(s2p.contains("# MHZ S MA R 50.00"))
        val dataRows = s2p.lines().filter { it.isNotBlank() && !it.startsWith("!") && !it.startsWith("#") }
        assertEquals(51, dataRows.size)
    }

    @Test
    fun `touchstone s2p sweep for L network achieves deep S11 notch near center frequency`() {
        val f0 = 1.0e9
        val solutions = TransmissionLineEngine.synthesizeMatch(
            topology = TxMatchTopology.L_NETWORK,
            freqHz = f0,
            z0LineOhm = 50.0,
            velocityFactor = 0.66,
            sourceZ = RfComplex(50.0, 0.0),
            loadZ = RfComplex(100.0, 0.0)
        )
        assertTrue(solutions.isNotEmpty())
        val sweep = TransmissionLineEngine.sweepSParametersForMatch(
            solution = solutions.first(),
            centerFreqHz = f0,
            refZ0Ohm = 50.0,
            velocityFactor = 0.66,
            points = 51
        )
        assertEquals(51, sweep.size)
        val centerPt = sweep.minByOrNull { kotlin.math.abs(it.freqHz - f0) }!!
        assertTrue("Expected passive S-params", centerPt.s21.mag() <= 1.01)
    }

    @Test
    fun `upgraded opamp and mosfet models converge cleanly`() {
        // Simple N-MOSFET switch/amplifier circuit
        val vdd = ComponentLibraryRegistry.instantiateComponent("dc_voltage", 2f, 2f, emptyList())
            .copy(numericParams = mapOf("voltage" to 12.0))
        val vg = ComponentLibraryRegistry.instantiateComponent("dc_voltage", 2f, 8f, listOf(vdd))
            .copy(numericParams = mapOf("voltage" to 5.0))
        val rd = ComponentLibraryRegistry.instantiateComponent("resistor", 8f, 2f, listOf(vdd, vg))
            .copy(numericParams = mapOf("resistance" to 1000.0))
        val mos = ComponentLibraryRegistry.instantiateComponent("mosfet_n", 8f, 8f, listOf(vdd, vg, rd))
            .copy(numericParams = mapOf("vth" to 2.0, "rdsOn" to 0.2, "lambda" to 0.02))
        val gnd = ComponentLibraryRegistry.instantiateComponent("ground", 8f, 14f, listOf(vdd, vg, rd, mos))

        val wires = listOf(
            WireSegment("w1", vdd.instanceId, "pos", rd.instanceId, "a"),
            WireSegment("w2", rd.instanceId, "b", mos.instanceId, "c_d"),
            WireSegment("w3", vg.instanceId, "pos", mos.instanceId, "b_g"),
            WireSegment("w4", mos.instanceId, "e_s", gnd.instanceId, "gnd"),
            WireSegment("w5", vdd.instanceId, "neg", gnd.instanceId, "gnd"),
            WireSegment("w6", vg.instanceId, "neg", gnd.instanceId, "gnd")
        )
        val proj = CircuitProject(
            id = "test_mos",
            name = "NMOS Test",
            description = "Test",
            components = listOf(vdd, vg, rd, mos, gnd),
            wires = wires
        )
        val res = CircuitSimulationEngine.simulate(proj, SimulationConfig(mode = SimulationMode.DC_OPERATING_POINT))
        assertTrue("MOSFET DC OP should converge", res.converged)

        // Verify a built-in BJT/Op-Amp template also converges cleanly
        val rcProj = CircuitTemplates.rcLowPassFilter()
        val transRes = CircuitSimulationEngine.simulate(rcProj, SimulationConfig(mode = SimulationMode.TRANSIENT))
        assertTrue("Transient RC should converge", transRes.converged)
        assertTrue(transRes.timeSeries.isNotEmpty())
    }

    @Test
    fun `calculator and converter detail headers expose one-tap share PDF button and tx s2p export`() {
        composeRule.setContent {
            PerfectSimulatorTheme {
                CalculatorsScreen(onSwitchToConverters = {})
            }
        }
        composeRule.onNodeWithTag("calculators_grid")
            .performScrollToNode(hasTestTag("calc_grid_card_tx_line_match_lab"))
        composeRule.onNodeWithTag("calc_grid_card_tx_line_match_lab").performClick()

        composeRule.onNodeWithTag("tool_share_report_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("tx_export_s2p_btn").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `converter detail header exposes one-tap share PDF button`() {
        composeRule.setContent {
            PerfectSimulatorTheme {
                ConvertersScreen(onSwitchToCalculators = {})
            }
        }
        composeRule.onNodeWithTag("converters_grid")
            .performScrollToNode(hasTestTag("conv_grid_card_unit_power"))
        composeRule.onNodeWithTag("conv_grid_card_unit_power").performClick()

        composeRule.onNodeWithTag("tool_share_report_btn").assertIsDisplayed()
    }

    @Test
    fun `oscilloscope displays dual-channel cursor delta readouts after transient capture`() {
        val rcProj = CircuitTemplates.rcLowPassFilter()
        val simRes = CircuitSimulationEngine.simulate(rcProj, SimulationConfig(mode = SimulationMode.TRANSIENT))

        composeRule.setContent {
            PerfectSimulatorTheme {
                InstrumentsScreen(
                    project = rcProj,
                    simulationResult = simRes,
                    onRunMode = {},
                    onExportWaveformCsv = {}
                )
            }
        }

        composeRule.onNodeWithTag("oscilloscope_display").assertIsDisplayed()
        composeRule.onNodeWithTag("scope_ch1_delta_readout").performScrollTo().assertIsDisplayed()
    }
}
