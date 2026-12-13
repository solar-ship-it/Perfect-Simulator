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
import com.example.simulation.SimulationConfig
import com.example.simulation.SimulationMode
import com.example.simulation.SimulationResult
import com.example.simulation.ThermalStatus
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
class ThermalDissipationTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `overstressed resistor transient simulation estimates rc rise steady state and overheat warning`() {
        // 10V across 100 ohm 0.5W resistor -> P = 1.0 W, R_thJA = 105 / 0.5 = 210 °C/W -> T_ss = 25 + 210 = 235 °C (> 155°C max)
        val project = CircuitProject(
            id = "test_res_thermal",
            name = "Resistor Thermal Test",
            components = listOf(
                PlacedComponent("v1", "dc_voltage", "V1", x = 2f, y = 4f, numericParams = mapOf("voltage" to 10.0)),
                PlacedComponent("r1", "resistor", "R1", x = 6f, y = 4f, numericParams = mapOf("resistance" to 100.0, "powerRating" to 0.5)),
                PlacedComponent("g1", "ground", "GND", x = 4f, y = 8f)
            ),
            wires = listOf(
                WireSegment("w1", "v1", "pos", "r1", "p1"),
                WireSegment("w2", "r1", "p2", "g1", "gnd"),
                WireSegment("w3", "v1", "neg", "g1", "gnd")
            )
        )

        val simRes = CircuitSimulationEngine.simulate(
            project,
            SimulationConfig(mode = SimulationMode.TRANSIENT, durationSec = 0.2, timeStepSec = 0.002, ambientTempC = 25.0)
        )
        assertTrue(simRes.converged)
        val report = simRes.thermalReport
        assertNotNull(report)
        report!!

        val r1Therm = report.components.firstOrNull { it.instanceId == "r1" }
        assertNotNull(r1Therm)
        r1Therm!!
        assertEquals(1.0, r1Therm.avgPowerW, 0.02)
        assertEquals(210.0, r1Therm.rThetaJa, 0.5)
        assertEquals(235.0, r1Therm.steadyStateTempC, 3.0)
        assertTrue("Transient temperature must rise above ambient", r1Therm.transientEndTempC > 25.001)
        assertEquals(ThermalStatus.OVERHEAT, r1Therm.status)
        assertEquals("r1", report.hottestComponentId)
        assertTrue(report.overheatCount >= 1)
        assertTrue("Expected DRC thermal warning for r1", simRes.drcIssues.any { it.id == "therm_r1" })

        // Verify per-sample temperature progression rises monotonically
        val temps = simRes.timeSeries.mapNotNull { it.componentStates["r1"]?.temperatureC }
        assertTrue(temps.size >= 10)
        assertTrue(temps.last() > temps.first())
    }

    @Test
    fun `linear voltage regulator ic dissipates pass drop heat and triggers thermal limit under heavy load`() {
        // 12V -> 7805 (5V out) -> 10 ohm load (0.5A): P_reg ≈ (12 - 5) * 0.5 = 3.5 W, R_thJA = 65°C/W -> T_ss > 250°C
        val project = CircuitProject(
            id = "test_ldo_thermal",
            name = "7805 Thermal Stress",
            components = listOf(
                PlacedComponent("v1", "dc_voltage", "VIN", x = 2f, y = 4f, numericParams = mapOf("voltage" to 12.0)),
                PlacedComponent("reg1", "voltage_regulator", "U_7805", x = 6f, y = 4f, numericParams = mapOf("vout" to 5.0, "dropout" to 2.0)),
                PlacedComponent("r1", "resistor", "RL", x = 10f, y = 4f, numericParams = mapOf("resistance" to 10.0, "powerRating" to 5.0)),
                PlacedComponent("g1", "ground", "GND", x = 6f, y = 8f)
            ),
            wires = listOf(
                WireSegment("w1", "v1", "pos", "reg1", "vin"),
                WireSegment("w2", "reg1", "vout", "r1", "p1"),
                WireSegment("w3", "v1", "neg", "g1", "gnd"),
                WireSegment("w4", "reg1", "gnd", "g1", "gnd"),
                WireSegment("w5", "r1", "p2", "g1", "gnd")
            )
        )

        val simRes = CircuitSimulationEngine.simulate(
            project,
            SimulationConfig(mode = SimulationMode.TRANSIENT, durationSec = 0.05, timeStepSec = 0.001, ambientTempC = 25.0)
        )
        assertTrue(simRes.converged)
        val report = simRes.thermalReport!!
        val regTherm = report.components.firstOrNull { it.instanceId == "reg1" }
        assertNotNull(regTherm)
        regTherm!!
        assertEquals("Linear Regulator IC", regTherm.categoryLabel)
        assertTrue("Regulator dissipation should be > 3.0 W (was ${regTherm.avgPowerW})", regTherm.avgPowerW > 3.0)
        assertTrue("Regulator steady-state temp should exceed 125°C (was ${regTherm.steadyStateTempC})", regTherm.steadyStateTempC > 125.0)
        assertEquals(ThermalStatus.OVERHEAT, regTherm.status)
        assertTrue("Transient trace should show temperature rise", regTherm.transientEndTempC > 25.0)
    }

    @Test
    fun `bjt transistor and opamp circuits model junction heating and ambient shift`() {
        val bjtProject = CircuitTemplates.npnTransistorLedDriver()
        val bjtAmb25 = CircuitSimulationEngine.simulate(
            bjtProject,
            SimulationConfig(mode = SimulationMode.TRANSIENT, durationSec = 0.02, timeStepSec = 0.0005, ambientTempC = 25.0)
        )
        val bjtAmb60 = CircuitSimulationEngine.simulate(
            bjtProject,
            SimulationConfig(mode = SimulationMode.TRANSIENT, durationSec = 0.02, timeStepSec = 0.0005, ambientTempC = 60.0)
        )
        assertTrue(bjtAmb25.converged)
        assertTrue(bjtAmb60.converged)

        val q1At25 = bjtAmb25.thermalReport!!.components.firstOrNull { it.instanceId == "q1" }
        val q1At60 = bjtAmb60.thermalReport!!.components.firstOrNull { it.instanceId == "q1" }
        assertNotNull(q1At25)
        assertNotNull(q1At60)
        assertEquals("BJT Transistor", q1At25!!.categoryLabel)
        assertTrue("Q1 should have positive dissipation", q1At25.avgPowerW > 0.0)
        assertEquals(35.0, q1At60!!.steadyStateTempC - q1At25.steadyStateTempC, 0.5)

        val opampProject = CircuitTemplates.opampNonInvertingAmp()
        val opampRes = CircuitSimulationEngine.simulate(
            opampProject,
            SimulationConfig(mode = SimulationMode.TRANSIENT, durationSec = 0.01, timeStepSec = 0.0002, ambientTempC = 25.0)
        )
        assertTrue(opampRes.converged)
        val u1Therm = opampRes.thermalReport!!.components.firstOrNull { it.instanceId == "u1" }
        assertNotNull(u1Therm)
        assertEquals("Analog / Mixed IC", u1Therm!!.categoryLabel)
        assertTrue("Op-amp U1 should dissipate quiescent + output stage heat", u1Therm.avgPowerW > 0.01)
    }

    @Test
    fun `oscilloscope thermal tab runs transient updates ambient and displays component breakdown`() {
        val project = CircuitTemplates.regulated7805LinearPsu()
        val initialCfg = SimulationConfig(mode = SimulationMode.TRANSIENT, durationSec = 0.04, timeStepSec = 0.0004, ambientTempC = 25.0)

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

        // Switch to Thermal tab while empty and run simulation from empty state CTA
        composeRule.onNodeWithTag("instrument_tab_thermal").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("thermal_empty_card").assertIsDisplayed()
        composeRule.onNodeWithTag("thermal_run_transient_btn").performClick()
        composeRule.waitForIdle()

        // Verify thermal KPIs & Ambient update BEFORE scrolling vertically
        composeRule.onNodeWithTag("thermal_hottest_text").assertTextContains("Hottest:", substring = true)
        composeRule.onNodeWithTag("thermal_totals_text").assertTextContains("Tamb: 25°C", substring = true)

        composeRule.onNodeWithTag("thermal_amb_60").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("thermal_totals_text").assertTextContains("Tamb: 60°C", substring = true)

        composeRule.onNodeWithTag("thermal_curve_mode_chip").performClick()
        composeRule.waitForIdle()

        // Scroll through curve canvas and component thermal list
        composeRule.onNodeWithTag("thermal_summary_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("thermal_curve_canvas").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("thermal_components_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("thermal_comp_lm7805").performScrollTo().assertIsDisplayed()
    }
}
