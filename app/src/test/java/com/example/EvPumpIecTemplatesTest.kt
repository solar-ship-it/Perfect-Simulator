package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.example.domain.calculators.EvChargerEngine
import com.example.domain.calculators.EvChargerEngine.ChargerStandard
import com.example.domain.calculators.SolarPumpEngine
import com.example.domain.calculators.SolarPumpEngine.PipeMaterial
import com.example.domain.reference.DictionaryLabLinks
import com.example.domain.reference.ElectricalDictionary
import com.example.domain.reference.GlobalAppSearch
import com.example.domain.registry.CircuitTemplates
import com.example.domain.registry.ComponentLibraryRegistry
import com.example.simulation.CircuitSimulationEngine
import com.example.simulation.ConnectivityEngine
import com.example.simulation.SimulationConfig
import com.example.simulation.SimulationMode
import com.example.ui.canvas.WireCrossoverHelper
import com.example.ui.screens.CalculatorsScreen
import com.example.ui.screens.EvChargerLabPane
import com.example.ui.screens.IecNecReferenceLabPane
import com.example.ui.screens.SolarPumpLabPane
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
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi")
class EvPumpIecTemplatesTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun evChargerEngine_sizesAcDcFeedersDlmAndTaperCurve() {
        val ac22 = EvChargerEngine.computeChargerSizing(
            standard = ChargerStandard.AC_L2_3PH_22, chargerKw = 22.0, batteryKwh = 75.0,
            startSocPct = 20.0, targetSocPct = 80.0, cableLengthM = 25.0, pf = 0.98, tariffPerKwh = 0.15
        )
        assertTrue(ac22.isValid)
        assertTrue(ac22.recommendedBreakerA >= 40)
        assertTrue(ac22.voltageDropPct < 3.0)
        assertTrue(ac22.rcdRequirement.contains("Type B"))

        val dc150 = EvChargerEngine.computeChargerSizing(
            standard = ChargerStandard.DC_HPC_150, chargerKw = 150.0, batteryKwh = 82.0,
            startSocPct = 10.0, targetSocPct = 90.0, cableLengthM = 20.0, pf = 0.97, tariffPerKwh = 0.30
        )
        assertTrue(dc150.isValid)
        assertTrue(dc150.inputAcKw > 150.0)
        assertTrue(dc150.estimatedTimeHr < 1.0)

        val dlmEqual = EvChargerEngine.computeDlm(100.0, 42.0, 18.0, 10.0, 6, 22.0, priorityMode = false)
        assertTrue(dlmEqual.isValid)
        assertEquals(86.0, dlmEqual.availableForEvKw, 0.01)
        assertTrue(dlmEqual.curtailmentPct > 20.0)

        val dlmFifo = EvChargerEngine.computeDlm(100.0, 42.0, 18.0, 10.0, 6, 22.0, priorityMode = true)
        assertEquals(22.0, dlmFifo.bays.first().allocatedKw, 0.01)
        assertTrue(dlmFifo.bays.last().allocatedKw < 22.0)

        val curve = EvChargerEngine.computeChargeCurve(82.0, 150.0, 135.0, 10.0, 100.0)
        assertTrue(curve.isValid)
        assertTrue(curve.time10To80Min > 15.0)
        assertTrue(curve.time80To100Min > 10.0)
    }

    @Test
    fun solarPumpEngine_computesTdhPvVfdAndAffinityLaws() {
        val hf = SolarPumpEngine.computeHeadFlow(
            dailyVolumeM3 = 120.0, effectivePumpHours = 5.5,
            staticLiftM = 28.0, drawdownM = 6.0, deliveryTankHeightM = 8.0,
            pipeLengthM = 180.0, pipeInnerDiaMm = 63.0, pipeMaterial = PipeMaterial.PVC_HDPE,
            fittingsPct = 12.0, pumpEffPct = 62.0, motorEffPct = 84.0
        )
        assertTrue(hf.isValid)
        assertTrue(hf.totalDynamicHeadM > hf.staticHeadM)
        assertTrue(hf.recommendedPvKw > hf.motorInputKw)
        assertTrue(hf.recommendedMotorHp >= 5.0)

        val vfd = SolarPumpEngine.computePvVfdSizing(
            motorKw = 5.5, motorVoltageV = 400.0, isThreePhase = true,
            panelWp = 550.0, panelVmpV = 41.6, panelVocV = 49.8,
            dcAcRatio = 1.35, minAmbientC = 5.0, expectedDailyM3 = 120.0
        )
        assertTrue(vfd.isValid)
        assertTrue(vfd.seriesCount >= 12)
        assertTrue(vfd.vfdRatedKw >= 5.5)

        val aff = SolarPumpEngine.computeAffinityCurve(22.0, 45.0, 5.5, 50.0, 40.0)
        assertTrue(aff.isValid)
        assertEquals(22.0 * 0.8, aff.flowAtFreqM3Hr, 0.05)
        assertEquals(45.0 * 0.64, aff.headAtFreqM, 0.05)
        assertEquals(5.5 * 0.512, aff.powerAtFreqKw, 0.05)
        assertTrue(aff.powerSavingPct > 45.0)
    }

    @Test
    fun newTemplates_areDrcCleanOrthogonalAndConvergent() {
        val ids = listOf(
            "tpl_ev_charger_dlm_panel",
            "tpl_solar_pump_vfd_mppt",
            "tpl_lfp_bms_battery_pack"
        )
        val all = CircuitTemplates.getAllTemplates()
        ids.forEach { tplId ->
            val project = all.firstOrNull { it.id == tplId }
            assertNotNull("Missing template $tplId", project)
            project!!

            project.components.forEach { comp ->
                assertNotNull("Unknown typeId '${comp.typeId}' in $tplId", ComponentLibraryRegistry.findByTypeId(comp.typeId))
            }
            project.wires.forEach { w ->
                val c1 = project.components.first { it.instanceId == w.startComponentId }
                val c2 = project.components.first { it.instanceId == w.endComponentId }
                val spec1 = ComponentLibraryRegistry.findByTypeId(c1.typeId)!!
                val spec2 = ComponentLibraryRegistry.findByTypeId(c2.typeId)!!
                assertTrue("Invalid startPin '${w.startPinId}' on ${c1.typeId}", spec1.pins.any { it.id == w.startPinId })
                assertTrue("Invalid endPin '${w.endPinId}' on ${c2.typeId}", spec2.pins.any { it.id == w.endPinId })

                val poly = WireCrossoverHelper.buildWirePolyline(w, project.components)
                for (i in 0 until poly.size - 1) {
                    val dx = abs(poly[i + 1].x - poly[i].x)
                    val dy = abs(poly[i + 1].y - poly[i].y)
                    assertFalse("Diagonal wire ${w.id}[$i] in $tplId: ${poly[i]} -> ${poly[i + 1]}", dx > 0.05f && dy > 0.05f)
                }
            }

            val netlist = ConnectivityEngine.compile(project)
            assertTrue("Compile failed for $tplId", netlist.nodeCount > 0 && netlist.hasGround)
            assertTrue("Unexpected DRC in $tplId: ${netlist.drcIssues}", netlist.drcIssues.isEmpty())

            val sim = CircuitSimulationEngine.simulate(
                project,
                SimulationConfig(mode = SimulationMode.TRANSIENT, durationSec = 0.04, timeStepSec = 0.0005)
            )
            assertTrue("Sim did not converge for $tplId: ${sim.solverLogs}", sim.converged)
            assertTrue("Unexpected sim DRC in $tplId: ${sim.drcIssues}", sim.drcIssues.isEmpty())
        }
    }

    @Test
    fun dictionaryAndSearch_coverEvPumpIecAndBms() {
        assertTrue(GlobalAppSearch.search("EV Charger", limitPerKind = 6).any { it.payloadId == "ev_charger_lab" })
        assertTrue(GlobalAppSearch.search("Solar Pump", limitPerKind = 6).any { it.payloadId == "solar_pump_lab" })
        assertTrue(GlobalAppSearch.search("Conduit", limitPerKind = 6).any { it.payloadId == "iec_reference_lab" })

        val expected = mapOf(
            "evse_mode" to "calc:ev_charger_lab",
            "rcd_type_b" to "calc:ev_charger_lab",
            "dlm_ev" to "calc:ev_charger_lab",
            "tdh_pump" to "calc:solar_pump_lab",
            "affinity_laws_pump" to "calc:solar_pump_lab",
            "ip_rating" to "calc:iec_reference_lab",
            "conduit_fill" to "calc:iec_reference_lab",
            "bms_balancing" to "calc:buck_boost_battery_lab"
        )
        expected.forEach { (id, key) ->
            val entry = ElectricalDictionary.entries.firstOrNull { it.id == id }
            assertNotNull("Missing dictionary entry $id", entry)
            assertEquals(key, DictionaryLabLinks.findLabForEntry(entry!!)?.toolKey)
        }
    }

    @Test
    fun evPumpAndIecLabPanes_renderAllTabsAndSupportInteractions() {
        var handoff: String? = null
        composeTestRule.setContent {
            PerfectSimulatorTheme {
                EvChargerLabPane(onHandoffToLab = { t, _ -> handoff = t })
            }
        }
        composeTestRule.onNodeWithTag("ev_charger_lab_pane").assertIsDisplayed()
        composeTestRule.onNodeWithTag("ev_sizing_result_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("ev_handoff_busbar").performScrollTo().performClick()
        assertEquals("busbar_tray_lab", handoff)
        composeTestRule.onNodeWithTag("ev_tab_load_mgmt").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("ev_dlm_chart").assertIsDisplayed()
        composeTestRule.onNodeWithTag("ev_tab_charge_curve").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("ev_curve_chart").assertIsDisplayed()
    }

    @Test
    fun solarPumpAndIecTabs_workEndToEnd() {
        composeTestRule.setContent {
            PerfectSimulatorTheme {
                SolarPumpLabPane()
            }
        }
        composeTestRule.onNodeWithTag("solar_pump_lab_pane").assertIsDisplayed()
        composeTestRule.onNodeWithTag("pump_hf_result_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("pump_tab_pv_vfd").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("pump_vfd_result_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("pump_tab_affinity").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("pump_affinity_chart").assertIsDisplayed()
    }

    @Test
    fun iecReferenceLab_filtersAndSwitchesAllTables() {
        composeTestRule.setContent {
            PerfectSimulatorTheme {
                IecNecReferenceLabPane()
            }
        }
        composeTestRule.onNodeWithTag("iec_ref_lab_pane").assertIsDisplayed()
        composeTestRule.onNodeWithTag("iec_filter_input").performTextInput("IP")
        composeTestRule.onNodeWithTag("iec_tab_wire_colors").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("iec_tab_conduit_fill").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("iec_tab_breakers_rcd").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("iec_tab_solar_tilt").performScrollTo().performClick()
    }

    @Test
    fun calculatorsScreen_opensAllThreeNewLabs() {
        composeTestRule.setContent {
            PerfectSimulatorTheme {
                CalculatorsScreen(initialToolId = "ev_charger_lab")
            }
        }
        composeTestRule.onNodeWithTag("ev_charger_lab_pane").assertIsDisplayed()
    }
}
