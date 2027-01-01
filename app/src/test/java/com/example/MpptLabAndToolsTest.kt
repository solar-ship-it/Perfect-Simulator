package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.example.domain.calculators.MpptLabEngine
import com.example.domain.calculators.MpptLabEngine.MpptAlgorithm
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
import com.example.ui.screens.MpptLabPane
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
class MpptLabAndToolsTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun stringWindow_detectsColdOverVocAndValidatesOptimalRange() {
        val pass = MpptLabEngine.computeStringWindow(
            modVocV = 49.8, modVmpV = 41.6, modIscA = 13.9, modImpA = 13.2, modPmaxW = 550.0,
            betaVocPctPerC = -0.27, gammaPmpPctPerC = -0.34,
            minAmbientC = 5.0, maxCellC = 65.0, seriesCount = 12, parallelStrings = 2,
            invStartV = 180.0, invMpptMinV = 200.0, invMpptMaxV = 850.0, invAbsMaxV = 1000.0,
            invMaxIa = 32.0, invAcKw = 10.0
        )
        assertTrue(pass.isValid)
        assertEquals("PASS", pass.overallVerdict)
        assertTrue(pass.vocColdV > pass.vocStcV)
        assertTrue(pass.vmpHotV < pass.vmpStcV)
        assertTrue(pass.nsOptimal in pass.nsMin..pass.nsMax)

        val fail = MpptLabEngine.computeStringWindow(
            modVocV = 50.5, modVmpV = 42.1, modIscA = 13.8, modImpA = 13.1, modPmaxW = 550.0,
            betaVocPctPerC = -0.27, gammaPmpPctPerC = -0.34,
            minAmbientC = -15.0, maxCellC = 60.0, seriesCount = 19, parallelStrings = 1,
            invStartV = 180.0, invMpptMinV = 200.0, invMpptMaxV = 850.0, invAbsMaxV = 1000.0,
            invMaxIa = 26.0, invAcKw = 10.0
        )
        assertTrue(fail.isValid)
        assertEquals("FAIL", fail.vocStatus)
        assertEquals("FAIL", fail.overallVerdict)
    }

    @Test
    fun ivPvCurve_partialShadingWithBypassProducesMultiplePeaks() {
        val clear = MpptLabEngine.computeIvPvCurve(
            vocPerPanelV = 49.8, vmpPerPanelV = 41.6, iscA = 13.9, impA = 13.2,
            seriesPanels = 10, irradianceWm2 = 1000.0, ambientTempC = 25.0,
            shadedModules = 0, shadeIrradianceRatioPct = 35.0, bypassDiodesActive = true
        )
        assertTrue(clear.isValid)
        assertFalse(clear.hasMultiplePeaks)
        assertTrue(clear.fillFactor in 0.72..0.88)

        val shaded = MpptLabEngine.computeIvPvCurve(
            vocPerPanelV = 49.8, vmpPerPanelV = 41.6, iscA = 13.9, impA = 13.2,
            seriesPanels = 10, irradianceWm2 = 900.0, ambientTempC = 28.0,
            shadedModules = 3, shadeIrradianceRatioPct = 35.0, bypassDiodesActive = true
        )
        assertTrue(shaded.isValid)
        assertTrue("Expected multi-peak P-V curve under partial shading", shaded.hasMultiplePeaks)
        assertTrue(shaded.gmppP > shaded.localPeakP)
        assertTrue(shaded.gmpptRecoveryPct > 0.0)
        assertTrue(shaded.shadeMismatchLossPct > 5.0)
    }

    @Test
    fun trackingAlgorithms_globalSweepOutperformsConstantVoltageUnderShade() {
        val gmppt = MpptLabEngine.simulateTrackingAlgorithm(
            algorithm = MpptAlgorithm.GLOBAL_SWEEP,
            vocPerPanelV = 49.8, vmpPerPanelV = 41.6, iscA = 13.9, impA = 13.2,
            seriesPanels = 10, stepSizeV = 4.0,
            startIrradianceWm2 = 950.0, cloudDropWm2 = 450.0, partialShadeActive = true
        )
        assertTrue(gmppt.isValid)
        assertEquals(60, gmppt.traces.size)
        val cvEff = gmppt.comparisonSummary.getValue(MpptAlgorithm.CONSTANT_VOLTAGE)
        val gmpptEff = gmppt.comparisonSummary.getValue(MpptAlgorithm.GLOBAL_SWEEP)
        assertTrue("Expected GMPPT ($gmpptEff) > CV ($cvEff)", gmpptEff > cvEff)
        assertTrue(gmpptEff > 90.0)
    }

    @Test
    fun chargeController_mpptBeatsPwmAndSizesBuckPassives() {
        val r = MpptLabEngine.computeChargeController(
            arrayPowerW = 2400.0, vmpStcV = 118.0, vocStcV = 142.0,
            batteryNominalV = 48.0, peakSunHours = 4.8,
            ambientTempC = 32.0, minAmbientC = 5.0,
            switchingFreqKhz = 40.0, inductorRipplePct = 25.0, controllerMaxVinV = 200.0
        )
        assertTrue(r.isValid)
        assertTrue(r.voltageLimitOk)
        assertTrue(r.mpptPowerToBatW > r.pwmPowerToBatW)
        assertTrue(r.mpptGainPct > 20.0)
        assertTrue(r.inductorUh > 5.0)
        assertTrue(r.cinUf >= 10.0 && r.coutUf >= 10.0)
        assertTrue(r.recommendedControllerA >= r.mpptChargeCurrentA)
    }

    @Test
    fun clippingLoss_increasesWithHigherDcAcRatio() {
        val balanced = MpptLabEngine.computeClippingAndLoss(
            arrayDcKw = 10.0, inverterAcKw = 10.0, peakSunHours = 5.2,
            ambientTempC = 30.0, bifacialGainPct = 0.0, soilingPct = 3.0,
            mismatchCablePct = 2.5, mpptEffPct = 99.0, inverterEffPct = 97.5
        )
        val oversized = MpptLabEngine.computeClippingAndLoss(
            arrayDcKw = 16.0, inverterAcKw = 10.0, peakSunHours = 5.2,
            ambientTempC = 30.0, bifacialGainPct = 12.0, soilingPct = 3.0,
            mismatchCablePct = 2.5, mpptEffPct = 99.0, inverterEffPct = 97.5
        )
        assertTrue(balanced.isValid && oversized.isValid)
        assertTrue(oversized.clippingLossPct > balanced.clippingLossPct)
        assertTrue(balanced.performanceRatioPct in 55.0..95.0)
        assertTrue(oversized.annualYieldKwh > balanced.annualYieldKwh)
    }

    @Test
    fun dictionaryAndSearch_coverAllMpptTermsAndLab() {
        val hits = GlobalAppSearch.search("MPPT", limitPerKind = 6)
        assertTrue(hits.any { it.payloadId == "mppt_lab" })

        val mpptIds = listOf(
            "mppt", "voc_pv", "perturb_and_observe", "incremental_conductance",
            "global_mppt", "fill_factor_pv", "dc_ac_ratio", "clipping_loss_pv",
            "temp_coeff_voc", "bypass_diode_pv"
        )
        mpptIds.forEach { id ->
            val entry = ElectricalDictionary.entries.firstOrNull { it.id == id }
            assertNotNull("Missing dictionary entry $id", entry)
            val link = DictionaryLabLinks.findLabForEntry(entry!!)
            assertNotNull("Missing lab link for $id", link)
            assertEquals("calc:mppt_lab", link!!.toolKey)
        }
    }

    @Test
    fun mpptTemplate_isDrcCleanOrthogonalAndConverges() {
        val tpl = CircuitTemplates.getAllTemplates().firstOrNull { it.id == "tpl_mppt_po_buck_charger" }
        assertNotNull("Template tpl_mppt_po_buck_charger not registered", tpl)
        val project = tpl!!

        project.components.forEach { comp ->
            assertNotNull("Unknown typeId '${comp.typeId}'", ComponentLibraryRegistry.findByTypeId(comp.typeId))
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
                assertFalse("Diagonal segment in wire ${w.id}[$i]: ${poly[i]} -> ${poly[i + 1]}", dx > 0.05f && dy > 0.05f)
            }
        }

        val netlist = ConnectivityEngine.compile(project)
        assertTrue("ConnectivityEngine failed to compile", netlist.nodeCount > 0 && netlist.hasGround)
        assertTrue("Unexpected DRC issues: ${netlist.drcIssues}", netlist.drcIssues.isEmpty())

        val sim = CircuitSimulationEngine.simulate(
            project,
            SimulationConfig(mode = SimulationMode.TRANSIENT, durationSec = 0.04, timeStepSec = 0.0005)
        )
        assertTrue("Simulation did not converge: ${sim.solverLogs}", sim.converged)
        assertTrue("Unexpected sim DRC issues: ${sim.drcIssues}", sim.drcIssues.isEmpty())
    }

    @Test
    fun mpptLabPane_switchesAllTabsPresetsAndTriggersHandoff() {
        var handoffTarget: String? = null
        var savedLabel: String? = null

        composeTestRule.setContent {
            PerfectSimulatorTheme {
                MpptLabPane(
                    onSavePreset = { _, label, _, _ -> savedLabel = label },
                    onHandoffToLab = { target, _ -> handoffTarget = target }
                )
            }
        }

        composeTestRule.onNodeWithTag("mppt_lab_pane").assertIsDisplayed()
        composeTestRule.onNodeWithTag("mppt_string_result_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("mppt_window_chart").assertIsDisplayed()

        // Test save preset dialog
        composeTestRule.onNodeWithTag("mppt_save_string_preset_btn").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("save_preset_name_input").performTextInput("Roof 12s2p")
        composeTestRule.onNodeWithTag("confirm_save_preset_btn").performClick()
        assertEquals("Roof 12s2p", savedLabel)

        // Test handoff
        composeTestRule.onNodeWithTag("mppt_handoff_solar_roi").performScrollTo().performClick()
        assertEquals("solar_roi_lab", handoffTarget)

        // Switch across all remaining tabs
        composeTestRule.onNodeWithTag("mppt_tab_iv_pv_curve").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("mppt_iv_pv_chart").assertIsDisplayed()

        composeTestRule.onNodeWithTag("mppt_tab_tracking_algo").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("mppt_tracking_chart").assertIsDisplayed()
        composeTestRule.onNodeWithTag("mppt_algo_global_sweep").performScrollTo().performClick()

        composeTestRule.onNodeWithTag("mppt_tab_controller_sizing").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("mppt_controller_result_card").assertIsDisplayed()

        composeTestRule.onNodeWithTag("mppt_tab_clipping_loss").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("mppt_clipping_chart").assertIsDisplayed()
    }

    @Test
    fun calculatorsScreen_opensMpptLabViaInitialToolId() {
        composeTestRule.setContent {
            PerfectSimulatorTheme {
                CalculatorsScreen(initialToolId = "mppt_lab")
            }
        }
        composeTestRule.onNodeWithTag("mppt_lab_pane").assertIsDisplayed()
    }
}
