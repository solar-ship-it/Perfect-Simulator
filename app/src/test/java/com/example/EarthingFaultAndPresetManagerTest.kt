package com.example

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.example.data.settings.SavedLabPreset
import com.example.domain.calculators.EarthingFaultLightningEngine
import com.example.domain.calculators.EarthingFaultLightningEngine.BreakerStatus
import com.example.domain.calculators.EarthingFaultLightningEngine.EarthConductorMaterial
import com.example.domain.calculators.EarthingFaultLightningEngine.LplLevel
import com.example.domain.reference.DictionaryLabLinks
import com.example.domain.reference.ElectricalDictionary
import com.example.domain.reference.GlobalAppSearch
import com.example.domain.registry.CircuitTemplates
import com.example.ui.screens.EarthingFaultLightningLabPane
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
class EarthingFaultAndPresetManagerTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun earthingGridMathMatchesExpectedRange() {
        val res = EarthingFaultLightningEngine.computeEarthing(
            rhoOhmM = 100.0,
            rodLengthM = 3.0,
            rodDiamMm = 20.0,
            rodCount = 8,
            gridAreaM2 = 400.0,
            totalBuriedM = 220.0,
            burialDepthM = 0.8,
            faultCurrentKa = 25.0,
            faultTimeSec = 0.5,
            material = EarthConductorMaterial.COPPER
        )
        assertTrue(res.isValid)
        assertTrue(res.singleRodOhm in 20.0..40.0)
        assertTrue(res.rodArrayOhm < res.singleRodOhm)
        assertTrue(res.matGridOhm in 1.5..4.0)
        assertTrue(res.combinedOhm < res.matGridOhm)
        // A = 25000 * sqrt(0.5) / 143 ≈ 123.6 mm²
        assertEquals(123.6, res.minConductorMm2, 1.5)
        assertTrue(res.allowStep50kgV > res.allowTouch50kgV)

        val bad = EarthingFaultLightningEngine.computeEarthing(0.0, 3.0, 20.0, 4, 100.0, 50.0, 0.5, 10.0, 0.5, EarthConductorMaterial.COPPER)
        assertFalse(bad.isValid)
    }

    @Test
    fun faultCurrentChecksBreakerAndCableAttenuation() {
        val ok = EarthingFaultLightningEngine.computeFault(
            xfmrKva = 1000.0, xfmrZpct = 5.0, vLineV = 400.0, rxRatio = 5.0,
            cableLenM = 25.0, cableMm2 = 185.0, isCopper = true, breakerKa = 36.0
        )
        assertTrue(ok.isValid)
        // 1000kVA / (sqrt(3)*400*0.05) ≈ 28.87 kA
        assertEquals(28.87, ok.busIsc3PhKa, 0.2)
        assertTrue(ok.busPeakIpKa > ok.busIsc3PhKa * 1.4)
        assertTrue(ok.endIsc3PhKa < ok.busIsc3PhKa)
        assertEquals(BreakerStatus.MARGINAL, ok.status)

        val upgrade = EarthingFaultLightningEngine.computeFault(
            xfmrKva = 2500.0, xfmrZpct = 6.25, vLineV = 415.0, rxRatio = 8.0,
            cableLenM = 5.0, cableMm2 = 300.0, isCopper = true, breakerKa = 36.0
        )
        assertEquals(BreakerStatus.UPGRADE, upgrade.status)
        assertTrue(upgrade.recommendedBreakerKa >= 50.0)
    }

    @Test
    fun lightningProtectionMatchesIec62305LplLevels() {
        val l1 = EarthingFaultLightningEngine.computeLightning(LplLevel.LPL_I, 12.0, 14.0, 20.0, 6.0)
        assertTrue(l1.isValid)
        assertEquals(20.0, l1.sphereRadiusM, 0.01)
        assertTrue(l1.protectedRadiusM > 3.0)
        assertEquals(7, l1.downConductorCount) // ceil(68 / 10) = 7

        val l3 = EarthingFaultLightningEngine.computeLightning(LplLevel.LPL_III, 8.0, 25.0, 40.0, 9.0)
        assertEquals(45.0, l3.sphereRadiusM, 0.01)
        assertTrue(l3.downConductorCount >= 8)
    }

    @Test
    fun searchDictionaryAndNewTemplatesAreWiredCleanly() {
        val hits = GlobalAppSearch.search("Earthing", limitPerKind = 5)
        assertTrue(hits.any { it.payloadId == "earthing_fault_lightning_lab" })

        listOf("earthing_system", "neutral_pe", "short_circuit_current", "spd").forEach { id ->
            val entry = ElectricalDictionary.entries.first { it.id == id }
            assertEquals("Expected $id -> earthing_fault_lightning_lab", "calc:earthing_fault_lightning_lab", DictionaryLabLinks.findLabForEntry(entry)?.toolKey)
        }

        val allTemplates = CircuitTemplates.getAllTemplates()
        val earTpl = allTemplates.first { it.id == "tpl_substation_earthing_lightning" }
        val fltTpl = allTemplates.first { it.id == "tpl_substation_fault_relay_feeder" }

        listOf(earTpl, fltTpl).forEach { tpl ->
            val compIds = tpl.components.map { it.instanceId }.toSet()
            assertTrue("Template ${tpl.id} should have wires", tpl.wires.isNotEmpty())
            tpl.wires.forEach { w ->
                assertTrue("Wire ${w.id} source ${w.startComponentId} missing in ${tpl.id}", w.startComponentId in compIds)
                assertTrue("Wire ${w.id} target ${w.endComponentId} missing in ${tpl.id}", w.endComponentId in compIds)
            }
        }
    }

    @Test
    fun earthingLabPaneTabsCopyAndSavePresetWork() {
        val presets = mutableStateListOf<SavedLabPreset>()
        composeRule.setContent {
            MaterialTheme {
                EarthingFaultLightningLabPane(
                    savedPresets = presets,
                    onSavePreset = { key, label, summary, data ->
                        presets.add(SavedLabPreset("e${presets.size}", key, label, summary, data))
                    },
                    onDeletePreset = { id -> presets.removeAll { it.id == id } }
                )
            }
        }

        composeRule.onNodeWithTag("efl_earth_result_card").assertIsDisplayed()
        composeRule.onNodeWithTag("copy_efl_earth_btn").performClick()

        composeRule.onNodeWithTag("efl_earth_save_preset_btn").performClick()
        composeRule.onNodeWithTag("save_preset_name_input").performTextReplacement("Main Sub Grid")
        composeRule.onNodeWithTag("confirm_save_preset_btn").performClick()
        assertEquals(1, presets.size)
        assertTrue(presets.first().data.startsWith("EARTH|"))

        composeRule.onNodeWithTag("efl_tab_fault").performClick()
        composeRule.onNodeWithTag("efl_fault_result_card").assertIsDisplayed()
        composeRule.onNodeWithTag("copy_efl_fault_btn").performClick()

        composeRule.onNodeWithTag("efl_tab_lightning").performClick()
        composeRule.onNodeWithTag("efl_ltn_result_card").assertIsDisplayed()
        composeRule.onNodeWithTag("copy_efl_ltn_btn").performClick()
    }

    @Test
    fun presetManagerFilterRenameCopyDeleteAndClearWork() {
        val presets = mutableStateListOf(
            SavedLabPreset("p1", "apfc_reactor_lab", "Plant APFC", "67.2 kVAR • 6 steps", "BANK|100"),
            SavedLabPreset("p2", "earthing_fault_lightning_lab", "North Grid", "0.85 Ω • 8 rods", "EARTH|100")
        )
        composeRule.setContent {
            MaterialTheme {
                PresetManagerSection(
                    presets = presets,
                    onRenamePreset = { id, newLabel ->
                        val idx = presets.indexOfFirst { it.id == id }
                        if (idx >= 0) presets[idx] = presets[idx].copy(label = newLabel)
                    },
                    onDeletePreset = { id -> presets.removeAll { it.id == id } },
                    onClearPresets = { labKey ->
                        if (labKey == null) presets.clear() else presets.removeAll { it.labKey == labKey }
                    }
                )
            }
        }

        composeRule.onNodeWithTag("mgr_preset_row_p1").assertIsDisplayed()
        composeRule.onNodeWithTag("mgr_preset_row_p2").assertIsDisplayed()

        // Filter by Earthing lab
        composeRule.onNodeWithTag("preset_filter_earthing_fault_lightning_lab").performClick()
        composeRule.onNodeWithTag("mgr_preset_row_p1").assertDoesNotExist()
        composeRule.onNodeWithTag("mgr_preset_row_p2").assertIsDisplayed()

        // Copy & Rename
        composeRule.onNodeWithTag("mgr_copy_preset_p2").performClick()
        composeRule.onNodeWithTag("mgr_rename_preset_p2").performClick()
        composeRule.onNodeWithTag("save_preset_name_input").performTextReplacement("South Grid")
        composeRule.onNodeWithTag("confirm_save_preset_btn").performClick()
        assertEquals("South Grid", presets.first { it.id == "p2" }.label)

        // Clear filtered lab (earthing only)
        composeRule.onNodeWithTag("preset_manager_clear_btn").performClick()
        composeRule.onNodeWithTag("confirm_clear_presets_btn").performClick()
        assertEquals(1, presets.size)
        assertEquals("p1", presets.first().id)

        // Delete remaining preset
        composeRule.onNodeWithTag("mgr_delete_preset_p1").performClick()
        assertTrue(presets.isEmpty())
        composeRule.onNodeWithTag("preset_manager_empty_text").assertIsDisplayed()
    }
}
