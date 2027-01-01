package com.example

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.example.data.settings.PresetBackupCodec
import com.example.data.settings.SavedLabPreset
import com.example.domain.calculators.GeneratorAtsUpsEngine
import com.example.domain.calculators.GeneratorAtsUpsEngine.BatteryChemistry
import com.example.domain.calculators.GeneratorAtsUpsEngine.DutyRating
import com.example.domain.calculators.GeneratorAtsUpsEngine.NeutralSwitching
import com.example.domain.reference.DictionaryLabLinks
import com.example.domain.reference.ElectricalDictionary
import com.example.domain.reference.GlobalAppSearch
import com.example.domain.registry.CircuitTemplates
import com.example.domain.registry.ComponentLibraryRegistry
import com.example.ui.screens.GeneratorAtsUpsLabPane
import com.example.ui.screens.PresetManagerSection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi")
class GeneratorAtsUpsAndPresetBackupTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun dieselGeneratorAtsAndUpsSizingMathAreAccurate() {
        val dg = GeneratorAtsUpsEngine.computeDieselGenerator(
            continuousKw = 100.0,
            loadPf = 0.80,
            stepMotorKw = 22.0,
            inrushMult = 3.0,
            ambientTempC = 35.0,
            altitudeM = 150.0,
            tankLiters = 400.0,
            runHoursPerDay = 6.0,
            duty = DutyRating.STANDBY
        )
        assertTrue(dg.isValid)
        assertEquals(125.0, dg.continuousKva, 0.1)
        assertTrue(dg.siteDeratingFactor in 0.94..0.98)
        assertTrue(dg.selectedKva >= 160)
        assertTrue(dg.fuelBurnLph > 20.0)
        assertTrue(dg.autonomyHours in 6.0..20.0)
        assertFalse(GeneratorAtsUpsEngine.computeDieselGenerator(0.0, 0.8, 0.0, 2.0, 25.0, 0.0, 100.0, 4.0, DutyRating.STANDBY).isValid)

        val ats = GeneratorAtsUpsEngine.computeAtsChangeover(
            isThreePhase = true,
            voltageV = 400.0,
            loadKw = 85.0,
            loadPf = 0.85,
            sourceFaultKa = 25.0,
            gensetStartSec = 8.0,
            transferBreakMs = 80.0,
            retransferDelayMin = 5.0,
            neutralMode = NeutralSwitching.FOUR_POLE
        )
        assertTrue(ats.isValid)
        assertTrue(ats.loadCurrentA in 140.0..150.0)
        assertTrue(ats.recommendedFrameA >= 250)
        assertEquals(25, ats.breakingIcuKa)
        assertEquals("4P", ats.polesText)

        val ups = GeneratorAtsUpsEngine.computeOnlineUps(
            criticalLoadKw = 7.5,
            upsOutputPf = 0.90,
            backupMinutes = 30.0,
            dcBusVoltageV = 192.0,
            inverterEffPct = 94.0,
            chemistry = BatteryChemistry.VRLA_AGM
        )
        assertTrue(ups.isValid)
        assertEquals(10, ups.selectedUpsKva)
        assertEquals(16, ups.blocksPerString)
        assertTrue(ups.totalBatteriesCount >= 16)
        assertTrue(ups.dcCurrentA in 38.0..45.0)
        assertTrue(ups.heatBtuHr > 1000.0)
    }

    @Test
    fun presetJsonExportImportRoundTripAndMalformedHandling() {
        val original = listOf(
            SavedLabPreset("id1", "generator_ats_ups_lab", "160kVA Standby", "160 kVA • 30 L/h", "GEN|100|0.8|22|3|35|150|400|6|STANDBY"),
            SavedLabPreset("id2", "apfc_reactor_lab", "Plant APFC", "67.2 kVAR", "BANK|100")
        )
        val json = PresetBackupCodec.exportToJson(original)
        val parsed = PresetBackupCodec.parseFromJson(json)
        assertTrue(parsed.isSuccess)
        val list = parsed.getOrThrow()
        assertEquals(2, list.size)
        assertEquals("generator_ats_ups_lab", list[0].labKey)
        assertEquals("160kVA Standby", list[0].label)
        assertEquals("BANK|100", list[1].data)

        assertTrue(PresetBackupCodec.parseFromJson("").isFailure)
        assertTrue(PresetBackupCodec.parseFromJson("{not-json").isFailure)
        assertTrue(PresetBackupCodec.parseFromJson("""{"presets":[]}""").isFailure)
    }

    @Test
    fun solarCombinerAndGeneratorAtsTemplatesSearchAndDictionaryAreValid() {
        val hits = GlobalAppSearch.search("ATS", limitPerKind = 6)
        assertTrue(hits.any { it.payloadId == "generator_ats_ups_lab" })

        listOf("ups", "alternator_gen", "ats").forEach { id ->
            val entry = ElectricalDictionary.entries.first { it.id == id }
            assertEquals("calc:generator_ats_ups_lab", DictionaryLabLinks.findLabForEntry(entry)?.toolKey)
        }

        val allTemplates = CircuitTemplates.getAllTemplates()
        val requiredIds = listOf(
            "tpl_solar_dual_mppt_string",
            "tpl_dc_combiner_6str_hybrid",
            "tpl_dg_ats_ups_critical"
        )
        requiredIds.forEach { tid ->
            val tpl = allTemplates.firstOrNull { it.id == tid }
            assertTrue("Template $tid missing", tpl != null)
            val compMap = tpl!!.components.associateBy { it.instanceId }
            assertTrue("Template $tid should have wires", tpl.wires.isNotEmpty())
            tpl.components.forEach { comp ->
                val spec = ComponentLibraryRegistry.findByTypeId(comp.typeId)
                assertTrue("Unknown typeId ${comp.typeId} in $tid", spec != null)
            }
            tpl.wires.forEach { wire ->
                val startComp = compMap[wire.startComponentId]
                val endComp = compMap[wire.endComponentId]
                assertTrue("Missing start component ${wire.startComponentId} in $tid", startComp != null)
                assertTrue("Missing end component ${wire.endComponentId} in $tid", endComp != null)
                val startSpec = ComponentLibraryRegistry.findByTypeId(startComp!!.typeId)!!
                val endSpec = ComponentLibraryRegistry.findByTypeId(endComp!!.typeId)!!
                assertTrue(
                    "Invalid start pin ${wire.startPinId} on ${startComp.typeId} in $tid",
                    startSpec.pins.any { it.id == wire.startPinId }
                )
                assertTrue(
                    "Invalid end pin ${wire.endPinId} on ${endComp.typeId} in $tid",
                    endSpec.pins.any { it.id == wire.endPinId }
                )
            }
        }
    }

    @Test
    fun generatorAtsUpsLabUiTabsPresetsCopyAndSaveWork() {
        val presets = mutableStateListOf<SavedLabPreset>()
        composeRule.setContent {
            MaterialTheme {
                GeneratorAtsUpsLabPane(
                    savedPresets = presets,
                    onSavePreset = { key, label, summary, data ->
                        presets.add(SavedLabPreset("g${presets.size}", key, label, summary, data))
                    },
                    onDeletePreset = { id -> presets.removeAll { it.id == id } }
                )
            }
        }

        composeRule.onNodeWithTag("gau_dg_result_card").assertIsDisplayed()
        composeRule.onNodeWithTag("copy_gau_dg_btn").performClick()

        composeRule.onNodeWithTag("gau_dg_save_preset_btn").performClick()
        composeRule.onNodeWithTag("save_preset_name_input").performTextReplacement("Main Standby DG")
        composeRule.onNodeWithTag("confirm_save_preset_btn").performClick()
        assertEquals(1, presets.size)
        assertTrue(presets.first().data.startsWith("GEN|"))

        composeRule.onNodeWithTag("gau_tab_ats_load").performClick()
        composeRule.onNodeWithTag("gau_ats_result_card").assertIsDisplayed()
        composeRule.onNodeWithTag("copy_gau_ats_btn").performClick()

        composeRule.onNodeWithTag("gau_tab_online_ups").performClick()
        composeRule.onNodeWithTag("gau_ups_result_card").assertIsDisplayed()
        composeRule.onNodeWithTag("copy_gau_ups_btn").performClick()
    }

    @Test
    fun presetManagerExportImportAndOpenLabWork() {
        val presets = mutableStateListOf(
            SavedLabPreset("p1", "generator_ats_ups_lab", "Clinic DG", "60 kVA • 12 L/h", "GEN|40|0.8|10|2.5|30|100|200|6|STANDBY")
        )
        var openedLabKey = ""
        val sampleImportJson = PresetBackupCodec.exportToJson(
            listOf(SavedLabPreset("ext_1", "earthing_fault_lightning_lab", "Substation Grid", "0.7 Ω • 8 rods", "EARTH|100|3|20|8|400|220|0.8|25|0.5|COPPER"))
        )

        composeRule.setContent {
            MaterialTheme {
                PresetManagerSection(
                    presets = presets,
                    onRenamePreset = { id, lbl ->
                        val idx = presets.indexOfFirst { it.id == id }
                        if (idx >= 0) presets[idx] = presets[idx].copy(label = lbl)
                    },
                    onDeletePreset = { id -> presets.removeAll { it.id == id } },
                    onClearPresets = { presets.clear() },
                    onImportPresets = { incoming ->
                        var added = 0
                        incoming.forEach { p ->
                            if (presets.none { it.labKey == p.labKey && it.label == p.label && it.data == p.data }) {
                                presets.add(p)
                                added++
                            }
                        }
                        added
                    },
                    onOpenLab = { labKey -> openedLabKey = labKey }
                )
            }
        }

        // Open Lab button navigates to preset's lab
        composeRule.onNodeWithTag("mgr_open_lab_p1").performClick()
        assertEquals("generator_ats_ups_lab", openedLabKey)

        // Export JSON dialog renders JSON text and closes cleanly on Copy JSON
        composeRule.onNodeWithTag("preset_manager_export_btn").performClick()
        composeRule.onNodeWithTag("preset_export_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("preset_export_json_text").assertIsDisplayed()
        composeRule.onNodeWithTag("preset_export_copy_btn").performClick()
        composeRule.onNodeWithTag("preset_manager_status_text").assertIsDisplayed()

        // Import JSON dialog rejects bad JSON and imports valid JSON
        composeRule.onNodeWithTag("preset_manager_import_btn").performClick()
        composeRule.onNodeWithTag("preset_import_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("preset_import_json_input").performTextReplacement("{bad json")
        composeRule.onNodeWithTag("confirm_import_presets_btn").performClick()
        composeRule.onNodeWithTag("preset_import_error_text").assertIsDisplayed()

        composeRule.onNodeWithTag("preset_import_json_input").performTextReplacement(sampleImportJson)
        composeRule.onNodeWithTag("confirm_import_presets_btn").performClick()
        assertEquals(2, presets.size)
        composeRule.onNodeWithTag("mgr_preset_row_ext_1").assertIsDisplayed()
    }
}
