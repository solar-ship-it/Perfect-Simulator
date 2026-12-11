package com.example

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.calculators.ThdInputMode
import com.example.domain.calculators.ThdSpectrumEngine
import com.example.domain.model.*
import com.example.domain.registry.ComponentLibraryRegistry
import com.example.simulation.CircuitSimulationEngine
import com.example.simulation.SimulationConfig
import com.example.simulation.SimulationMode
import com.example.ui.screens.CalculatorsScreen
import com.example.ui.screens.DesignerScreen
import com.example.ui.screens.PropertiesInspectorPanel
import com.example.ui.theme.PerfectSimulatorTheme
import com.example.ui.viewmodel.SimulatorUiState
import com.example.ui.viewmodel.SimulatorViewModel
import kotlin.math.PI
import kotlin.math.sin
import kotlin.math.sqrt
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ThdAndDiagramSwitchTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `thd engine computes exact pure sine, distortion metrics, k-factor, and fft`() {
        val pure = ThdSpectrumEngine.analyze(
            fundamentalHz = 50.0,
            fundamentalRms = 230.0,
            harmonicInputs = emptyMap(),
            inputMode = ThdInputMode.PERCENT_OF_H1,
            displacementPf = 1.0
        )
        assertEquals(0.0, pure.thdFPercent, 1e-6)
        assertEquals(0.0, pure.thdRPercent, 1e-6)
        assertEquals(230.0, pure.totalRms, 1e-6)
        assertEquals(1.0, pure.truePowerFactor, 1e-6)
        assertEquals(1.0, pure.kFactor, 1e-6)
        assertEquals(sqrt(2.0), pure.crestFactor, 0.01)
        assertTrue(pure.ieee519VoltageCompliant)

        // Distorted waveform: H1 = 100A, H3 = 30%, H5 = 40% -> Hrms = 50A -> THD-F = 50%, total RMS = sqrt(12500)
        val distorted = ThdSpectrumEngine.analyze(
            fundamentalHz = 50.0,
            fundamentalRms = 100.0,
            harmonicInputs = mapOf(3 to 30.0, 5 to 40.0),
            inputMode = ThdInputMode.PERCENT_OF_H1,
            displacementPf = 0.95
        )
        assertEquals(50.0, distorted.thdFPercent, 1e-4)
        val expectedTotalRms = sqrt(100.0 * 100.0 + 30.0 * 30.0 + 40.0 * 40.0)
        assertEquals(expectedTotalRms, distorted.totalRms, 1e-4)
        assertEquals((50.0 / expectedTotalRms) * 100.0, distorted.thdRPercent, 1e-4)
        assertEquals(1.0 / sqrt(1.0 + 0.25), distorted.distortionFactor, 1e-4)
        assertEquals(0.95 / sqrt(1.0 + 0.25), distorted.truePowerFactor, 1e-4)
        // K-factor = (100^2*1 + 30^2*9 + 40^2*25) / 12500 = 58100 / 12500 = 4.648
        assertEquals(4.648, distorted.kFactor, 1e-3)
        assertFalse(distorted.ieee519VoltageCompliant)
        assertEquals(50.0, distorted.fftDominantHz, 1.0)
        assertTrue(distorted.fftFrequenciesHz.size >= 64)
        assertEquals(161, distorted.waveformCyclePoints.size)
    }

    @Test
    fun `thd transient extraction recovers fundamental and harmonic percentages`() {
        val sampleRate = 3200.0
        val n = 256
        val f1 = 50.0
        val amp1 = 100.0
        val samples = (0 until n).map { i ->
            val t = i / sampleRate
            amp1 * sin(2.0 * PI * f1 * t) +
                (0.25 * amp1) * sin(2.0 * PI * (3 * f1) * t) +
                (0.15 * amp1) * sin(2.0 * PI * (5 * f1) * t)
        }
        val (domHz, fundRms, extracted) = ThdSpectrumEngine.extractHarmonicsFromTransient(samples, sampleRate)
        assertEquals(50.0, domHz, 2.0)
        assertEquals(100.0 / sqrt(2.0), fundRms, 2.0)
        assertEquals(25.0, extracted[3] ?: 0.0, 2.5)
        assertEquals(15.0, extracted[5] ?: 0.0, 2.5)
    }

    @Test
    fun `diagram source and breaker on off toggles affect mna simulation accurately`() {
        val srcOn = PlacedComponent("v1", "dc_voltage", "V1", x = 2f, y = 4f, numericParams = mapOf("voltage" to 24.0, "enabled" to 1.0))
        val mcbOn = PlacedComponent("cb1", "mcb", "CB1", x = 6f, y = 2f, numericParams = mapOf("closed" to 1.0))
        val load = PlacedComponent("r1", "resistor", "R1", x = 10f, y = 4f, numericParams = mapOf("resistance" to 12.0))
        val gnd = PlacedComponent("g1", "ground", "GND1", x = 6f, y = 8f)
        val wires = listOf(
            WireSegment("w1", "v1", "pos", "cb1", "p1"),
            WireSegment("w2", "cb1", "p2", "r1", "p1"),
            WireSegment("w3", "r1", "p2", "g1", "gnd"),
            WireSegment("w4", "v1", "neg", "g1", "gnd")
        )
        val projAllOn = CircuitProject("sw_test", "Breaker & Source Test", components = listOf(srcOn, mcbOn, load, gnd), wires = wires)
        val resOn = CircuitSimulationEngine.simulate(projAllOn, SimulationConfig(mode = SimulationMode.DC_OPERATING_POINT))
        assertTrue(resOn.converged)
        assertEquals(24.0, resOn.telemetry["r1"]!!.voltageDropV, 0.1)
        assertEquals(2.0, resOn.telemetry["r1"]!!.currentA, 0.05)

        // Breaker OFF -> open circuit across load
        val mcbOff = DiagramSwitchHelper.toggledComponent(mcbOn)
        assertEquals(0.0, mcbOff.getParam("closed", 1.0), 1e-6)
        val resMcbOff = CircuitSimulationEngine.simulate(
            projAllOn.copy(components = listOf(srcOn, mcbOff, load, gnd)),
            SimulationConfig(mode = SimulationMode.DC_OPERATING_POINT)
        )
        assertTrue(resMcbOff.converged)
        assertTrue("Load voltage must drop to ~0V when MCB is OFF", resMcbOff.telemetry["r1"]!!.voltageDropV < 1e-3)
        assertTrue("Load current must drop to ~0A when MCB is OFF", resMcbOff.telemetry["r1"]!!.currentA < 1e-4)

        // Source OFF (while breaker stays ON) -> open-circuit / ~0V & 0W input
        val srcOff = DiagramSwitchHelper.toggledComponent(srcOn)
        assertEquals(0.0, srcOff.getParam("enabled", 1.0), 1e-6)
        val resSrcOff = CircuitSimulationEngine.simulate(
            projAllOn.copy(components = listOf(srcOff, mcbOn, load, gnd)),
            SimulationConfig(mode = SimulationMode.DC_OPERATING_POINT)
        )
        assertTrue(resSrcOff.converged)
        assertTrue("Load voltage must drop to ~0V when Source is OFF", resSrcOff.telemetry["r1"]!!.voltageDropV < 1e-3)
        assertTrue("Source input power must be ~0W when OFF", resSrcOff.totalInputPowerW < 1e-4)
    }

    @Test
    fun `disabled standby source in parallel does not trigger drc error and lets active source power load`() {
        val vPrimary = PlacedComponent("v1", "dc_voltage", "V1", x = 2f, y = 4f, numericParams = mapOf("voltage" to 12.0, "enabled" to 0.0))
        val vBackup = PlacedComponent("v2", "dc_voltage", "V2", x = 2f, y = 10f, numericParams = mapOf("voltage" to 48.0, "enabled" to 1.0))
        val load = PlacedComponent("r1", "resistor", "R1", x = 8f, y = 6f, numericParams = mapOf("resistance" to 24.0))
        val gnd = PlacedComponent("g1", "ground", "GND1", x = 8f, y = 10f)
        val wires = listOf(
            WireSegment("w1", "v1", "pos", "r1", "p1"),
            WireSegment("w2", "v2", "pos", "r1", "p1"),
            WireSegment("w3", "r1", "p2", "g1", "gnd"),
            WireSegment("w4", "v1", "neg", "g1", "gnd"),
            WireSegment("w5", "v2", "neg", "g1", "gnd")
        )
        val proj = CircuitProject("dual_src", "Dual Switched Source", components = listOf(vPrimary, vBackup, load, gnd), wires = wires)
        val res = CircuitSimulationEngine.simulate(proj, SimulationConfig(mode = SimulationMode.DC_OPERATING_POINT))
        assertTrue("Active backup should solve without Parallel Voltage Sources DRC error", res.converged)
        assertEquals(48.0, res.telemetry["r1"]!!.voltageDropV, 0.1)
        assertEquals(2.0, res.telemetry["r1"]!!.currentA, 0.05)
    }

    @Test
    fun `every controllable source switch and breaker spec declares its control param cleanly`() {
        (DiagramSwitchHelper.sourceTypeIds + DiagramSwitchHelper.switchBreakerTypeIds + setOf("push_button", "digital_io", "switch_spdt", "ats_changeover"))
            .forEach { typeId ->
                val spec = ComponentLibraryRegistry.findByTypeId(typeId)
                assertNotNull("Spec missing for $typeId", spec)
                val desc = DiagramSwitchHelper.descriptorFor(typeId)
                assertNotNull("Descriptor missing for $typeId", desc)
                val hasParam = spec!!.parameters.any { it.key == desc!!.paramKey }
                assertTrue("Component $typeId is missing control param ${desc!!.paramKey}", hasParam)
            }
    }

    @Test
    fun `thd calculator card opens spectrum analyzer from calculators grid`() {
        composeRule.setContent {
            PerfectSimulatorTheme {
                CalculatorsScreen()
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("calculators_grid").assertIsDisplayed()
        composeRule.onNodeWithTag("calculators_grid")
            .performScrollToNode(hasTestTag("calc_grid_card_thd_spectrum_lab"))
        composeRule.onNodeWithTag("calc_grid_card_thd_spectrum_lab").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("active_calculator_card").assertIsDisplayed()
        composeRule.onNodeWithTag("thd_spectrum_analyzer_pane").assertIsDisplayed()
        composeRule.onNodeWithTag("thd_result_percent_text").assertTextContains("91.35%")

        // Switch preset to Pure Sine -> 0.00%
        composeRule.onNodeWithTag("thd_preset_pure_sine").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("thd_result_percent_text").assertTextContains("0.00%")

        // Switch preset to 6-Pulse VFD -> 26.72%
        composeRule.onNodeWithTag("thd_preset_vfd_6pulse").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("thd_result_percent_text").assertTextContains("26.72%")

        composeRule.onNodeWithTag("thd_spectrum_canvas").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("thd_waveform_canvas").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("calc_detail_back_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("calculators_grid").assertIsDisplayed()
    }

    @Test
    fun `designer hud and properties switch toggle source and breaker on off state`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = SimulatorViewModel(app)
        val src = PlacedComponent("v_src", "dc_voltage", "V1", x = 4f, y = 4f, numericParams = mapOf("voltage" to 12.0, "enabled" to 1.0))
        val cb = PlacedComponent("cb_main", "circuit_breaker", "CB1", x = 8f, y = 4f, numericParams = mapOf("closed" to 1.0))
        val res = PlacedComponent("r_load", "resistor", "R1", x = 12f, y = 4f, numericParams = mapOf("resistance" to 100.0))
        val gnd = PlacedComponent("g1", "ground", "GND1", x = 8f, y = 8f)
        val project = CircuitProject(
            id = "ui_toggle_proj",
            name = "Toggle Lab",
            components = listOf(src, cb, res, gnd),
            wires = listOf(
                WireSegment("w1", "v_src", "pos", "cb_main", "p1"),
                WireSegment("w2", "cb_main", "p2", "r_load", "p1"),
                WireSegment("w3", "r_load", "p2", "g1", "gnd"),
                WireSegment("w4", "v_src", "neg", "g1", "gnd")
            )
        )
        vm.loadProject(project)
        vm.selectComponent("cb_main", false)

        composeRule.setContent {
            PerfectSimulatorTheme {
                val state = vm.uiState.collectAsStateWithLifecycle().value
                val stSettings = com.example.data.settings.UserSettings()
                DesignerScreen(
                    viewModel = vm,
                    uiState = state,
                    settings = stSettings,
                    onNavigateToScope = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("diagram_toggle_power_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("diagram_toggle_power_btn").assertTextContains("CB1: ON")
        composeRule.onNodeWithTag("diagram_toggle_power_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("diagram_toggle_power_btn").assertTextContains("CB1: OFF")
    }

    @Test
    fun `properties inspector displays m3 switch for controllable source and breaker`() {
        val src = PlacedComponent("v1", "dc_voltage", "V1", x = 2f, y = 4f, numericParams = mapOf("voltage" to 12.0, "enabled" to 1.0))
        var toggledId: String? = null
        val project = CircuitProject("p", "PropTest", components = listOf(src))
        composeRule.setContent {
            PerfectSimulatorTheme {
                PropertiesInspectorPanel(
                    uiState = SimulatorUiState(activeProject = project, selectedComponentIds = setOf("v1")),
                    onUpdateComponent = { _, _, _, _, _, _, _ -> },
                    onUpdateWire = { _, _, _, _ -> },
                    onRotate = {},
                    onMirror = {},
                    onDuplicate = {},
                    onDelete = {},
                    onSavePreset = {},
                    onTogglePowerState = { toggledId = it }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("prop_switch_enabled").performScrollTo().assertIsDisplayed().performClick()
        assertEquals("v1", toggledId)
    }
}
