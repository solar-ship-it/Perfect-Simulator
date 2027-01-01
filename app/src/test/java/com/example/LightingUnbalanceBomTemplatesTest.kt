package com.example

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.example.data.settings.SavedLabPreset
import com.example.data.storage.BomExporter
import com.example.domain.calculators.LightingProtectionEngine
import com.example.domain.calculators.LightingProtectionEngine.DownstreamBreakerType
import com.example.domain.calculators.LightingProtectionEngine.UpstreamBreakerType
import com.example.domain.calculators.ThreePhaseUnbalanceEngine
import com.example.domain.calculators.ThreePhaseUnbalanceEngine.BranchCircuitItem
import com.example.domain.model.AppCurrency
import com.example.domain.reference.DictionaryLabLinks
import com.example.domain.reference.ElectricalDictionary
import com.example.domain.reference.GlobalAppSearch
import com.example.domain.registry.CircuitTemplates
import com.example.domain.registry.ComponentLibraryRegistry
import com.example.simulation.ConnectivityEngine
import com.example.ui.screens.CalculatorsScreen
import com.example.ui.screens.DesignerBomDialog
import com.example.ui.screens.LightingProtectionLabPane
import com.example.ui.screens.ThreePhaseUnbalanceLabPane
import com.example.ui.theme.PerfectSimulatorTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi")
class LightingUnbalanceBomTemplatesTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun lightingProtectionEngineMathCoversLumenLedDriverAndBreakerTcc() {
        val office = LightingProtectionEngine.computeLumenLayout(
            lengthM = 12.0,
            widthM = 8.0,
            mountHeightM = 3.0,
            workplaneM = 0.8,
            targetLux = 400.0,
            fixtureLumens = 4200.0,
            fixtureWattW = 34.0,
            uf = 0.68,
            mf = 0.80,
            threePhaseSupply = true
        )
        assertTrue(office.isValid)
        assertEquals(96.0, office.areaM2, 0.01)
        assertTrue("Expected achieved lux >= 400, got ${office.achievedLux}", office.achievedLux >= 400.0)
        assertTrue(office.count >= 16)
        assertTrue(office.lpdWPerM2 < 12.0)
        assertTrue(office.estimatedUgr in 13.0..25.0)
        assertFalse(
            LightingProtectionEngine.computeLumenLayout(0.0, 8.0, 3.0, 0.8, 400.0, 4200.0, 34.0, 0.68, 0.80, true).isValid
        )

        val led = LightingProtectionEngine.computeLedDriver(
            vfPerLed = 3.2,
            ifPerStringMa = 700.0,
            seriesCount = 16,
            parallelStrings = 4,
            efficiencyPct = 93.0,
            mainsV = 230.0,
            hoursPerDay = 14.0,
            tariffPerKwh = 0.12,
            legacyFixtureW = 400.0,
            fixtureCost = 110.0
        )
        assertTrue(led.isValid)
        assertEquals(51.2, led.complianceV, 0.01)
        assertEquals(2800.0, led.outputCurrentMa, 0.1)
        assertTrue(led.acInputPowerW > led.dcPowerW)
        assertTrue(led.annualSavingsCost > 0.0)
        assertTrue(led.simplePaybackYr in 0.1..5.0)

        val fullSel = LightingProtectionEngine.computeBreakerTcc(
            upType = UpstreamBreakerType.ACB_LSIG,
            upIrA = 1600.0,
            upIiMult = 12.0,
            upTsdMs = 200.0,
            dnType = DownstreamBreakerType.MCCB_TM,
            dnInA = 250.0,
            faultKa = 25.0
        )
        assertTrue(fullSel.isValid)
        assertEquals("FULL SELECTIVE", fullSel.selectivityStatus)
        assertTrue(fullSel.isSelective)
        assertTrue(fullSel.marginMs >= 100.0)
        assertEquals(29, fullSel.upstreamCurve.size)

        val overlap = LightingProtectionEngine.computeBreakerTcc(
            upType = UpstreamBreakerType.MCB_D,
            upIrA = 63.0,
            upIiMult = 14.0,
            upTsdMs = 0.0,
            dnType = DownstreamBreakerType.MCB_C,
            dnInA = 25.0,
            faultKa = 4.5
        )
        assertTrue(overlap.isValid)
        assertFalse(overlap.isSelective)
        assertTrue(overlap.selectivityStatus.contains("OVERLAP") || overlap.selectivityStatus.contains("PARTIAL"))
    }

    @Test
    fun threePhaseUnbalanceEngineComputesPhasorsTriplensBalancingAndNeutralSizing() {
        val balanced = ThreePhaseUnbalanceEngine.computePhasorNeutral(
            vll = 400.0, kwA = 15.0, kwB = 15.0, kwC = 15.0, pfA = 0.90, pfB = 0.90, pfC = 0.90, thd3Pct = 0.0
        )
        assertTrue(balanced.isValid)
        assertTrue(balanced.inFundamentalA < 0.1)
        assertTrue(balanced.inTotalRmsA < 0.1)
        assertTrue(balanced.unbalancePct < 0.1)

        val triplen = ThreePhaseUnbalanceEngine.computePhasorNeutral(
            vll = 400.0, kwA = 12.0, kwB = 12.0, kwC = 12.0, pfA = 0.95, pfB = 0.95, pfC = 0.95, thd3Pct = 36.0
        )
        assertTrue(triplen.isValid)
        assertTrue("3rd harmonic neutral current ${triplen.inTriplen3A} should exceed phase current ${triplen.iaRms}", triplen.inTriplen3A > triplen.iaRms)
        assertTrue(triplen.inTotalRmsA > triplen.iaRms)

        val heavy = ThreePhaseUnbalanceEngine.computePhasorNeutral(
            vll = 400.0, kwA = 28.0, kwB = 8.0, kwC = 12.0, pfA = 0.85, pfB = 0.90, pfC = 0.88, thd3Pct = 8.0
        )
        assertTrue(heavy.isValid)
        assertTrue(heavy.unbalancePct > 35.0)
        assertTrue(heavy.inFundamentalA > 40.0)

        val bal = ThreePhaseUnbalanceEngine.balanceBranchCircuits(
            vll = 400.0,
            circuits = listOf(
                BranchCircuitItem("C1", 9.0, 0),
                BranchCircuitItem("C2", 7.0, 0),
                BranchCircuitItem("C3", 6.5, 0),
                BranchCircuitItem("C4", 5.5, 1),
                BranchCircuitItem("C5", 4.0, 1),
                BranchCircuitItem("C6", 3.5, 2)
            )
        )
        assertTrue(bal.isValid)
        assertTrue(bal.afterUnbalancePct < bal.beforeUnbalancePct)
        assertTrue(bal.afterNeutralA < bal.beforeNeutralA)
        assertTrue(bal.reductionPct > 50.0)

        val nSize = ThreePhaseUnbalanceEngine.computeNeutralSizing(
            maxPhaseA = 120.0, neutralA = 145.0, triplenPct = 34.0, phaseMm2 = 50.0, lengthM = 40.0
        )
        assertTrue(nSize.isValid)
        assertEquals(0.86, nSize.harmonicDeratingFactor, 0.01)
        assertTrue(nSize.minNeutralMm2 >= 50.0)
        assertTrue(nSize.breakerRecommendation.contains("4P"))
    }

    @Test
    fun bomExporterAndDesignerBomDialogWorkWithLiveCostOverrides() {
        val swgTpl = CircuitTemplates.getAllTemplates().first { it.id == "tpl_lv_switchgear_3ph_bus_coupler" }
        val bom = BomExporter.generateBom(swgTpl)
        assertTrue(bom.isNotEmpty())
        assertTrue(bom.all { it.unitCostUsd > 0.0 && it.componentIds.isNotEmpty() })

        val csv = BomExporter.formatCsvWithCost(bom, emptyMap(), AppCurrency.USD)
        assertTrue(csv.contains("TOTAL (USD)"))
        val md = BomExporter.formatMarkdownBom(swgTpl.name, bom, emptyMap(), AppCurrency.BDT)
        assertTrue(md.contains("Bill of Materials"))
        assertTrue(md.contains("BDT"))

        var copiedMsg = ""
        composeRule.setContent {
            PerfectSimulatorTheme {
                DesignerBomDialog(
                    project = swgTpl,
                    currency = AppCurrency.USD,
                    onDismiss = {},
                    onSelectComponent = {},
                    onShareCsv = {},
                    onSharePdf = {},
                    onCopiedToast = { copiedMsg = it }
                )
            }
        }

        composeRule.onNodeWithTag("bom_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("bom_total_cost_text").assertIsDisplayed()
        composeRule.onNodeWithTag("bom_row_0").assertIsDisplayed()

        // Override unit cost on first row and ensure dialog stays responsive & recalculates
        composeRule.onNodeWithTag("bom_cost_edit_0").performClick()
        composeRule.onNodeWithTag("bom_unit_cost_input").performTextReplacement("250.00")
        composeRule.onNodeWithTag("bom_cost_confirm_btn").performClick()

        composeRule.onNodeWithTag("bom_copy_btn").performClick()
        assertTrue(copiedMsg.contains("CSV"))
        composeRule.onNodeWithTag("bom_copy_md_btn").performClick()
        assertTrue(copiedMsg.contains("Markdown"))
        assertNotEquals("", copiedMsg)
    }

    @Test
    fun lightingProtectionLabPaneUiTabsPresetsAndHandoffWork() {
        val presets = mutableStateListOf<SavedLabPreset>()
        var lastTarget = ""
        var lastPrefill: Map<String, String> = emptyMap()

        composeRule.setContent {
            PerfectSimulatorTheme {
                LightingProtectionLabPane(
                    currency = AppCurrency.USD,
                    savedPresets = presets,
                    onSavePreset = { key, label, summary, data ->
                        presets.add(SavedLabPreset("lp${presets.size}", key, label, summary, data))
                    },
                    onDeletePreset = { id -> presets.removeAll { it.id == id } },
                    onHandoffToLab = { target, prefill ->
                        lastTarget = target
                        lastPrefill = prefill
                    }
                )
            }
        }

        composeRule.onNodeWithTag("lighting_protection_pane").assertIsDisplayed()
        composeRule.onNodeWithTag("lumen_result_card").assertIsDisplayed()
        composeRule.onNodeWithTag("lumen_preset_highbay_300").performClick()
        composeRule.onNodeWithTag("copy_lumen_btn").performClick()

        composeRule.onNodeWithTag("lumen_save_preset_btn").performClick()
        composeRule.onNodeWithTag("save_preset_name_input").performTextReplacement("Warehouse Bay Lux")
        composeRule.onNodeWithTag("confirm_save_preset_btn").performClick()
        assertEquals(1, presets.size)
        assertTrue(presets.first().data.startsWith("LUMEN|"))

        composeRule.onNodeWithTag("handoff_lumen_to_unbal_btn").performScrollTo().performClick()
        assertEquals("three_phase_unbalance_lab", lastTarget)
        assertTrue(lastPrefill.containsKey("phaseKw"))

        composeRule.onNodeWithTag("lighting_tab_led_driver").performClick()
        composeRule.onNodeWithTag("ledd_result_card").assertIsDisplayed()
        composeRule.onNodeWithTag("ledd_preset_hb_150w").performClick()
        composeRule.onNodeWithTag("copy_ledd_btn").performClick()

        composeRule.onNodeWithTag("lighting_tab_breaker_tcc").performClick()
        composeRule.onNodeWithTag("tcc_result_card").assertIsDisplayed()
        composeRule.onNodeWithTag("tcc_preset_mcb_overlap").performClick()
        composeRule.onNodeWithTag("copy_tcc_btn").performClick()
    }

    @Test
    fun threePhaseUnbalanceLabPaneUiTabsPresetsAndHandoffWork() {
        val presets = mutableStateListOf<SavedLabPreset>()
        var lastTarget = ""
        var lastPrefill: Map<String, String> = emptyMap()

        composeRule.setContent {
            PerfectSimulatorTheme {
                ThreePhaseUnbalanceLabPane(
                    savedPresets = presets,
                    onSavePreset = { key, label, summary, data ->
                        presets.add(SavedLabPreset("up${presets.size}", key, label, summary, data))
                    },
                    onDeletePreset = { id -> presets.removeAll { it.id == id } },
                    onHandoffToLab = { target, prefill ->
                        lastTarget = target
                        lastPrefill = prefill
                    }
                )
            }
        }

        composeRule.onNodeWithTag("three_phase_unbalance_pane").assertIsDisplayed()
        composeRule.onNodeWithTag("unbal_result_card").assertIsDisplayed()
        composeRule.onNodeWithTag("unbal_preset_led_smps").performClick()
        composeRule.onNodeWithTag("copy_unbal_btn").performClick()

        composeRule.onNodeWithTag("unbal_save_preset_btn").performClick()
        composeRule.onNodeWithTag("save_preset_name_input").performTextReplacement("SMDB 3rd Harm")
        composeRule.onNodeWithTag("confirm_save_preset_btn").performClick()
        assertEquals(1, presets.size)
        assertTrue(presets.first().data.startsWith("UNBAL|"))

        composeRule.onNodeWithTag("handoff_unbal_to_busbar_btn").performScrollTo().performClick()
        assertEquals("busbar_tray_lab", lastTarget)
        assertTrue(lastPrefill.containsKey("currentA"))

        composeRule.onNodeWithTag("unbal_tab_load_balancer").performClick()
        composeRule.onNodeWithTag("bal_result_card").assertIsDisplayed()
        composeRule.onNodeWithTag("copy_bal_btn").performClick()

        composeRule.onNodeWithTag("unbal_tab_neutral_sizing").performClick()
        composeRule.onNodeWithTag("nsize_result_card").assertIsDisplayed()
        composeRule.onNodeWithTag("copy_nsize_btn").performClick()
    }

    @Test
    fun calculatorsScreenHandoffFromLightingToUnbalanceWorks() {
        composeRule.setContent {
            PerfectSimulatorTheme {
                CalculatorsScreen(initialToolId = "lighting_protection_lab")
            }
        }

        composeRule.onNodeWithTag("lighting_protection_pane").assertIsDisplayed()
        composeRule.onNodeWithTag("handoff_lumen_to_unbal_btn").performScrollTo().performClick()

        composeRule.onNodeWithTag("three_phase_unbalance_pane").assertIsDisplayed()
        composeRule.onNodeWithTag("unbal_result_card").assertIsDisplayed()
    }

    @Test
    fun newSwitchgearLedAndTccTemplatesAreValidAndLinkedInDictionaryAndSearch() {
        val allTemplates = CircuitTemplates.getAllTemplates()
        val expectedIds = listOf(
            "tpl_lv_switchgear_3ph_bus_coupler",
            "tpl_breaker_tcc_selectivity",
            "tpl_led_bay_lighting_panel"
        )
        expectedIds.forEach { tplId ->
            val tpl = allTemplates.firstOrNull { it.id == tplId }
            assertNotNull("Missing template '$tplId'", tpl)
            tpl!!
            assertTrue("Template $tplId has too few components", tpl.components.size >= 10)
            tpl.components.forEach { comp ->
                assertNotNull("Unknown typeId '${comp.typeId}' in $tplId", ComponentLibraryRegistry.findByTypeId(comp.typeId))
            }
            tpl.wires.forEach { wire ->
                val c1 = tpl.components.first { it.instanceId == wire.startComponentId }
                val c2 = tpl.components.first { it.instanceId == wire.endComponentId }
                val spec1 = ComponentLibraryRegistry.findByTypeId(c1.typeId)!!
                val spec2 = ComponentLibraryRegistry.findByTypeId(c2.typeId)!!
                assertTrue(
                    "Invalid startPin '${wire.startPinId}' on ${c1.typeId} in $tplId",
                    spec1.pins.any { it.id == wire.startPinId }
                )
                assertTrue(
                    "Invalid endPin '${wire.endPinId}' on ${c2.typeId} in $tplId",
                    spec2.pins.any { it.id == wire.endPinId }
                )
            }
            val compiled = ConnectivityEngine.compile(tpl)
            assertTrue("ConnectivityEngine failed to compile $tplId", compiled.nodeCount > 0 && compiled.hasGround)
            assertTrue("Unexpected DRC issues in $tplId: ${compiled.drcIssues}", compiled.drcIssues.isEmpty())
            val sim = com.example.simulation.CircuitSimulationEngine.simulate(
                tpl,
                com.example.simulation.SimulationConfig(
                    mode = com.example.simulation.SimulationMode.TRANSIENT,
                    durationSec = 0.04,
                    timeStepSec = 0.0005
                )
            )
            assertTrue("Simulation failed to converge for $tplId: ${sim.solverLogs}", sim.converged)
            assertTrue("Unexpected sim DRC issues in $tplId: ${sim.drcIssues}", sim.drcIssues.isEmpty())
            tpl.wires.forEach { w ->
                val poly = com.example.ui.canvas.WireCrossoverHelper.buildWirePolyline(w, tpl.components)
                for (i in 0 until poly.size - 1) {
                    val dx = kotlin.math.abs(poly[i + 1].x - poly[i].x)
                    val dy = kotlin.math.abs(poly[i + 1].y - poly[i].y)
                    assertFalse("Diagonal wire ${w.id}[$i] in $tplId", dx > 0.05f && dy > 0.05f)
                }
            }
        }

        val lightSearch = GlobalAppSearch.search("Lighting", limitPerKind = 6)
        assertTrue(lightSearch.any { it.payloadId == "lighting_protection_lab" })
        val unbalSearch = GlobalAppSearch.search("Unbalance", limitPerKind = 6)
        assertTrue(unbalSearch.any { it.payloadId == "three_phase_unbalance_lab" })

        val updatedLightIds = listOf(
            "luminous_flux", "illuminance_lux", "luminous_efficacy", "cri_lighting",
            "cct_kelvin", "led_driver_cc", "lumen_method_uf", "ugr_glare",
            "breaker_selectivity", "tcc_curve"
        )
        updatedLightIds.forEach { id ->
            val entry = ElectricalDictionary.entries.first { it.id == id }
            val link = DictionaryLabLinks.findLabForEntry(entry)
            assertEquals("calc:lighting_protection_lab", link?.toolKey)
        }

        val newUnbalIds = listOf("phase_unbalance", "neutral_current", "triplen_harmonics", "zero_sequence_current")
        newUnbalIds.forEach { id ->
            val entry = ElectricalDictionary.entries.first { it.id == id }
            val link = DictionaryLabLinks.findLabForEntry(entry)
            assertEquals("calc:three_phase_unbalance_lab", link?.toolKey)
        }
    }
}
