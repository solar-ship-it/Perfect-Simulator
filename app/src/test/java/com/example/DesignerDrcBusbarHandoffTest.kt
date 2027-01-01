package com.example

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.example.data.settings.SavedLabPreset
import com.example.domain.calculators.BusbarTrayEngine
import com.example.domain.calculators.BusbarTrayEngine.BusbarEnclosure
import com.example.domain.calculators.BusbarTrayEngine.BusbarMaterial
import com.example.domain.calculators.BusbarTrayEngine.CableInsulation
import com.example.domain.calculators.BusbarTrayEngine.InstallMethod
import com.example.domain.calculators.BusbarTrayEngine.TrayType
import com.example.domain.model.CircuitProject
import com.example.domain.model.WireSegment
import com.example.domain.reference.DictionaryLabLinks
import com.example.domain.reference.ElectricalDictionary
import com.example.domain.reference.GlobalAppSearch
import com.example.domain.registry.CircuitTemplates
import com.example.domain.registry.ComponentLibraryRegistry
import com.example.simulation.CircuitSimulationEngine
import com.example.simulation.ConnectivityEngine
import com.example.simulation.DrcAutoFixEngine
import com.example.simulation.DrcIssue
import com.example.simulation.DrcSeverity
import com.example.simulation.SimulationConfig
import com.example.ui.screens.BusbarTrayLabPane
import com.example.ui.screens.CalculatorsScreen
import com.example.ui.screens.DesignerNetlistDialog
import com.example.ui.screens.SimulationConsolePanel
import com.example.ui.theme.PerfectSimulatorTheme
import com.example.ui.viewmodel.SimulatorUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi")
class DesignerDrcBusbarHandoffTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun drcAutoFixEngineFixesGroundResistancePolarityOpenAndParallelSources() {
        val v1 = ComponentLibraryRegistry.instantiateComponent("dc_voltage", 4f, 4f, emptyList())
            .copy(instanceId = "v1", refDes = "V1", numericParams = mapOf("voltage" to 12.0))
        val v2 = ComponentLibraryRegistry.instantiateComponent("dc_voltage", 10f, 4f, listOf(v1))
            .copy(instanceId = "v2", refDes = "V2", numericParams = mapOf("voltage" to 9.0))
        val r1 = ComponentLibraryRegistry.instantiateComponent("resistor", 16f, 4f, listOf(v1, v2))
            .copy(instanceId = "r1", refDes = "R1", numericParams = mapOf("resistance" to 0.0, "powerRating" to 0.25))
        val d1 = ComponentLibraryRegistry.instantiateComponent("led", 22f, 4f, listOf(v1, v2, r1))
            .copy(instanceId = "d1", refDes = "D1")

        // Parallel voltage sources V1 & V2, zero-ohm R1, missing ground, open D1
        val brokenProject = CircuitProject(
            id = "drc_test",
            name = "Broken DRC Project",
            components = listOf(v1, v2, r1, d1),
            wires = listOf(
                WireSegment("w1", "v1", "pos", "v2", "pos", netName = "+12V"),
                WireSegment("w2", "v1", "neg", "v2", "neg", netName = "RET"),
                WireSegment("w3", "v2", "pos", "r1", "p1", netName = "+12V"),
                WireSegment("w4", "r1", "p2", "d1", "anode")
            )
        )

        val compiledBefore = ConnectivityEngine.compile(brokenProject)
        assertTrue(compiledBefore.drcIssues.any { it.id == "no_gnd" && it.fixActionId == "add_ground" })
        assertTrue(compiledBefore.drcIssues.any { it.id.startsWith("bad_r_") && it.fixActionId?.startsWith("fix_resistance:") == true })
        assertTrue(compiledBefore.drcIssues.any { it.id.startsWith("par_src_") && it.fixActionId?.startsWith("disable_par_src:") == true })
        assertTrue(compiledBefore.drcIssues.any { it.id.startsWith("open_") && it.fixActionId?.startsWith("connect_open:") == true })

        val (fixedProject, fixCount) = DrcAutoFixEngine.applyAllSafeFixes(brokenProject, compiledBefore.drcIssues)
        assertTrue("Expected at least 3 fixes applied, got $fixCount", fixCount >= 3)
        assertTrue("Ground component should be added", fixedProject.components.any { it.typeId == "ground" })
        val fixedR1 = fixedProject.components.first { it.instanceId == "r1" }
        assertTrue("R1 resistance should be repaired above 0", fixedR1.getParam("resistance", 0.0) >= 100.0)

        // Verify node summary extraction on a working template
        val working = CircuitTemplates.rcLowPassFilter()
        val simRes = CircuitSimulationEngine.simulate(working, SimulationConfig())
        val summaries = DrcAutoFixEngine.buildNodeSummaries(working, "main", simRes)
        assertTrue(summaries.any { it.isGround && it.displayLabel.contains("Node 0") })
        assertTrue(summaries.any { it.connectedPins.isNotEmpty() && it.voltageV != null })

        // Verify LED overcurrent insertion fix when wired directly across 12V source
        val gnd = ComponentLibraryRegistry.instantiateComponent("ground", 4f, 12f, listOf(v1, d1))
            .copy(instanceId = "gnd1", refDes = "GND1")
        val directLedProject = CircuitProject(
            id = "led_hot",
            name = "Direct LED",
            components = listOf(v1, d1, gnd),
            wires = listOf(
                WireSegment("wl1", "v1", "pos", "d1", "anode"),
                WireSegment("wl2", "d1", "cathode", "gnd1", "gnd"),
                WireSegment("wl3", "v1", "neg", "gnd1", "gnd")
            )
        )
        val ledIssue = DrcIssue(
            id = "led_d1",
            severity = DrcSeverity.WARNING,
            title = "LED Overcurrent",
            description = "D1 current too high",
            componentId = "d1",
            resolution = "Add series resistor",
            fixActionId = "limit_led:d1",
            fixLabel = "Add 330 Ω"
        )
        val ledOutcome = DrcAutoFixEngine.applyFix(directLedProject, ledIssue)
        assertTrue(ledOutcome.applied)
        assertTrue("Series resistor should be inserted", ledOutcome.project.components.any { it.typeId == "resistor" })
    }

    @Test
    fun busbarTrayAndThermalDeratingMathAreAccurate() {
        val bus = BusbarTrayEngine.computeBusbar(
            material = BusbarMaterial.COPPER,
            widthMm = 80.0,
            thicknessMm = 10.0,
            barsPerPhase = 2,
            ambientTempC = 40.0,
            maxBusTempC = 90.0,
            enclosure = BusbarEnclosure.IP31_PANEL,
            isTinPlated = true,
            loadCurrentA = 1450.0,
            faultIscKa = 50.0,
            faultTimeSec = 1.0
        )
        assertTrue(bus.isValid)
        assertEquals(1600.0, bus.totalAreaMm2, 0.1)
        assertTrue("Rated ampacity ${bus.ratedAmpacityA} should exceed 1500 A", bus.ratedAmpacityA > 1500.0)
        assertTrue(bus.faultPass)
        assertTrue(bus.powerLossWPerMPerPhase > 0.0)

        val alBus = BusbarTrayEngine.computeBusbar(
            material = BusbarMaterial.ALUMINUM,
            widthMm = 80.0,
            thicknessMm = 10.0,
            barsPerPhase = 2,
            ambientTempC = 40.0,
            maxBusTempC = 90.0,
            enclosure = BusbarEnclosure.IP31_PANEL,
            isTinPlated = true,
            loadCurrentA = 1450.0,
            faultIscKa = 50.0,
            faultTimeSec = 1.0
        )
        assertTrue(alBus.isValid)
        assertTrue("Copper ampacity should exceed Aluminum for same geometry", bus.ratedAmpacityA > alBus.ratedAmpacityA)
        assertFalse(BusbarTrayEngine.computeBusbar(BusbarMaterial.COPPER, 0.0, 10.0, 1, 35.0, 80.0, BusbarEnclosure.VENTILATED, true, 100.0, 10.0, 1.0).isValid)

        val tray = BusbarTrayEngine.computeCableTray(
            trayWidthMm = 300.0,
            trayHeightMm = 60.0,
            trayType = TrayType.PERFORATED,
            cableCount = 4,
            cableOdMm = 38.0,
            singleCableAmpacityA = 235.0,
            spacedOneDiameter = false
        )
        assertTrue(tray.isValid)
        assertTrue(tray.fillPercent in 20.0..35.0)
        assertEquals(40.0, tray.maxAllowedFillPercent, 0.1)
        assertTrue(tray.effectiveAmpacityPerCableA < 235.0)

        val overloadedTray = BusbarTrayEngine.computeCableTray(
            trayWidthMm = 100.0,
            trayHeightMm = 50.0,
            trayType = TrayType.SOLID_BOTTOM,
            cableCount = 12,
            cableOdMm = 28.0,
            singleCableAmpacityA = 150.0,
            spacedOneDiameter = false
        )
        assertTrue(overloadedTray.fillPercent > overloadedTray.maxAllowedFillPercent)
        assertTrue(overloadedTray.recommendedWidthMm > 100)

        val derate = BusbarTrayEngine.computeThermalDerating(
            insulation = CableInsulation.XLPE_90,
            nominalAmpacityA = 180.0,
            ambientTempC = 40.0,
            groupedCircuits = 6,
            installMethod = InstallMethod.TRAY_TOUCHING,
            soilThermalResistivityKmPerW = 2.5,
            designLoadA = 85.0
        )
        assertTrue(derate.isValid)
        assertTrue(derate.tempFactorKt < 1.0)
        assertTrue(derate.groupingFactorKg < 0.70)
        assertTrue(derate.deratedAmpacityA in 60.0..120.0)
    }

    @Test
    fun dictionaryExpandedPowerAndLightingTermsAllLinkedAndSearchable() {
        val busbarHits = GlobalAppSearch.search("Busbar", limitPerKind = 6)
        assertTrue(busbarHits.any { it.payloadId == "busbar_tray_lab" })

        val lightingHits = GlobalAppSearch.search("Color Rendering Index", limitPerKind = 6)
        assertTrue(lightingHits.any { it.key == "dict:cri_lighting" })

        val newTermIds = listOf(
            "busbar_ampacity",
            "cable_tray_fill",
            "grouping_derating",
            "step_touch_potential",
            "detuned_reactor",
            "bus_coupler",
            "luminous_flux",
            "illuminance_lux",
            "luminous_efficacy",
            "cri_lighting",
            "cct_kelvin",
            "led_driver_cc",
            "lumen_method_uf",
            "ugr_glare"
        )
        newTermIds.forEach { id ->
            val entry = ElectricalDictionary.entries.firstOrNull { it.id == id }
            assertNotNull("Missing new dictionary entry '$id'", entry)
            assertNotNull("Missing lab link for '$id'", DictionaryLabLinks.findLabForEntry(entry!!))
        }

        // Regression guarantee: every single entry in ElectricalDictionary must map to a valid lab/calc
        ElectricalDictionary.entries.forEach { entry ->
            assertNotNull("Unlinked dictionary entry: ${entry.id}", DictionaryLabLinks.findLabForEntry(entry))
        }
    }

    @Test
    fun busbarTrayLabUiTabsPresetsCopyAndHandoffWork() {
        val presets = mutableStateListOf<SavedLabPreset>()
        var lastHandoffTarget = ""
        var lastHandoffPrefill: Map<String, String> = emptyMap()

        composeRule.setContent {
            PerfectSimulatorTheme {
                BusbarTrayLabPane(
                    savedPresets = presets,
                    onSavePreset = { key, label, summary, data ->
                        presets.add(SavedLabPreset("b${presets.size}", key, label, summary, data))
                    },
                    onDeletePreset = { id -> presets.removeAll { it.id == id } },
                    onHandoffToLab = { target, prefill ->
                        lastHandoffTarget = target
                        lastHandoffPrefill = prefill
                    }
                )
            }
        }

        composeRule.onNodeWithTag("busbar_tray_pane").assertIsDisplayed()
        composeRule.onNodeWithTag("busbar_result_card").assertIsDisplayed()
        composeRule.onNodeWithTag("copy_busbar_btn").performClick()

        composeRule.onNodeWithTag("busbar_save_preset_btn").performClick()
        composeRule.onNodeWithTag("save_preset_name_input").performTextReplacement("Main PCC 1600A")
        composeRule.onNodeWithTag("confirm_save_preset_btn").performClick()
        assertEquals(1, presets.size)
        assertTrue(presets.first().data.startsWith("BUS|"))

        composeRule.onNodeWithTag("handoff_busbar_to_cable_btn").performScrollTo().performClick()
        assertEquals("motor_vfd_cable_lab", lastHandoffTarget)
        assertEquals("CABLE", lastHandoffPrefill["tab"])

        composeRule.onNodeWithTag("busbar_tab_cable_tray").performClick()
        composeRule.onNodeWithTag("tray_result_card").assertIsDisplayed()
        composeRule.onNodeWithTag("copy_tray_btn").performClick()

        composeRule.onNodeWithTag("busbar_tab_thermal_derate").performClick()
        composeRule.onNodeWithTag("therm_result_card").assertIsDisplayed()
        composeRule.onNodeWithTag("copy_therm_btn").performClick()
    }

    @Test
    fun crossLabHandoffInCalculatorsScreenTransfersMotorCurrentToBusbarLab() {
        composeRule.setContent {
            PerfectSimulatorTheme {
                CalculatorsScreen(initialToolId = "motor_vfd_cable_lab")
            }
        }

        composeRule.onNodeWithTag("motor_vfd_cable_pane").assertIsDisplayed()
        composeRule.onNodeWithTag("motor_result_card").assertIsDisplayed()
        composeRule.onNodeWithTag("handoff_motor_to_busbar_btn").performScrollTo().performClick()

        composeRule.onNodeWithTag("busbar_tray_pane").assertIsDisplayed()
        composeRule.onNodeWithTag("busbar_result_card").assertIsDisplayed()
    }

    @Test
    fun simulationConsoleAutoFixAndNetlistDialogWork() {
        val sampleProject = CircuitTemplates.rcLowPassFilter()
        val issue = DrcIssue(
            id = "no_gnd",
            severity = DrcSeverity.ERROR,
            title = "Missing Ground",
            description = "No ground reference on sheet",
            resolution = "Place Ground node",
            fixActionId = "add_ground",
            fixLabel = "Add GND"
        )
        val uiState = SimulatorUiState(
            activeProject = sampleProject,
            drcIssues = listOf(issue)
        )
        var singleFixCalled = false
        var fixAllCalled = false
        var netlistOpened = false
        var autoRouteCalled = false

        composeRule.setContent {
            PerfectSimulatorTheme {
                SimulationConsolePanel(
                    uiState = uiState,
                    electronFlowMode = false,
                    onToggleElectronFlow = {},
                    onTogglePlayPause = {},
                    onStep = {},
                    onSpeedChange = {},
                    onSelectComponent = {},
                    onAutoFixDrc = { singleFixCalled = true },
                    onAutoFixAllDrc = { fixAllCalled = true },
                    onOpenNetlist = { netlistOpened = true }
                )
                DesignerNetlistDialog(
                    uiState = uiState,
                    onDismiss = {},
                    onSelectComponent = {},
                    onAutoRouteWires = { autoRouteCalled = true },
                    onAutoRenumber = {},
                    onAutoFixAllDrc = { fixAllCalled = true },
                    onShareSpice = {},
                    onCopiedSpice = {}
                )
            }
        }

        composeRule.onNodeWithTag("console_netlist_btn").performClick()
        assertTrue(netlistOpened)

        composeRule.onNodeWithTag("drc_autofix_no_gnd").performClick()
        assertTrue(singleFixCalled)

        composeRule.onNodeWithTag("designer_netlist_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("netlist_fix_all_drc_btn").performClick()
        assertTrue(fixAllCalled)

        composeRule.onNodeWithTag("netlist_autoroute_btn").performClick()
        assertTrue(autoRouteCalled)

        composeRule.onNodeWithTag("netlist_node_search_input").performTextReplacement("Node 0")
        composeRule.onNodeWithTag("netlist_tab_spice").performClick()
        composeRule.onNodeWithTag("netlist_spice_preview_text").assertIsDisplayed()
    }
}
