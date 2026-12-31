package com.example

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.example.data.settings.SavedLabPreset
import com.example.domain.calculators.ApfcReactorEngine
import com.example.domain.calculators.ApfcReactorEngine.ResonanceRisk
import com.example.domain.reference.DictionaryLabLinks
import com.example.domain.reference.ElectricalDictionary
import com.example.domain.reference.GlobalAppSearch
import com.example.ui.screens.ApfcReactorLabPane
import com.example.ui.screens.MonteCarloAnalyzerPane
import com.example.ui.screens.PcbGerberGeneratorPane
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
class ApfcAndFinalPresetsTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun bankSizingComputesKvarStepsAndProtection() {
        val res = ApfcReactorEngine.computeBank(
            activePowerKw = 100.0,
            currentPf = 0.72,
            targetPf = 0.96,
            voltageV = 400.0,
            freqHz = 50.0,
            stepCount = 6,
            isDelta = true
        )
        assertTrue(res.isValid)
        // 100 * (tan(acos(0.72)) - tan(acos(0.96))) = 100 * (0.9639 - 0.2917) ≈ 67.22 kVAR
        assertEquals(67.2, res.qcRequiredKvar, 0.5)
        assertEquals(12.5, res.stepSizeKvar, 0.01)
        assertEquals(75.0, res.installedKvar, 0.01)
        assertTrue(res.kvaSaved > 30.0)
        assertTrue(res.currentSavedA > 45.0)
        assertTrue(res.capUfPerPhasePerStep > 50.0)
        assertTrue(res.recommendedMccbA >= res.totalBankCurrentA * 1.49)
        assertTrue(res.recommendedContactorA >= res.stepCurrentA * 1.42)

        val alreadyMet = ApfcReactorEngine.computeBank(100.0, 0.98, 0.95, 400.0, 50.0, 6)
        assertTrue(alreadyMet.isValid)
        assertEquals(0.0, alreadyMet.qcRequiredKvar, 0.001)

        val invalid = ApfcReactorEngine.computeBank(0.0, 0.72, 0.96, 400.0, 50.0, 6)
        assertFalse(invalid.isValid)
    }

    @Test
    fun detunedReactor7And14PercentMatchStandardValues() {
        val r7 = ApfcReactorEngine.computeReactor(
            bankKvar = 50.0,
            sysVoltageV = 400.0,
            freqHz = 50.0,
            detuningPct = 7.0
        )
        assertTrue(r7.isValid)
        assertEquals(3.78, r7.tuningOrder, 0.02)
        assertEquals(189.0, r7.tuningFreqHz, 1.0)
        assertEquals(430.1, r7.capVoltageRiseV, 0.5)
        assertEquals(440.0, r7.recommendedCapRatedV, 0.01)
        assertEquals(0.767, r7.reactorInductanceMh, 0.02)

        val r14 = ApfcReactorEngine.computeReactor(
            bankKvar = 100.0,
            sysVoltageV = 400.0,
            freqHz = 50.0,
            detuningPct = 14.0
        )
        assertTrue(r14.isValid)
        assertEquals(2.67, r14.tuningOrder, 0.02)
        assertEquals(133.6, r14.tuningFreqHz, 1.0)
        assertEquals(465.1, r14.capVoltageRiseV, 0.5)
        assertEquals(480.0, r14.recommendedCapRatedV, 0.01)
    }

    @Test
    fun resonanceCheckDetectsDangerAndDetunedSafety() {
        val danger = ApfcReactorEngine.computeResonance(
            xfmrKva = 500.0,
            xfmrZpct = 4.5,
            bankKvar = 200.0,
            freqHz = 50.0,
            detuningPct = 0.0
        )
        assertTrue(danger.isValid)
        assertEquals(7, danger.nearestOddHarmonic)
        assertEquals(ResonanceRisk.DANGER, danger.risk)
        assertTrue(danger.curve.size > 50)

        val safeDetuned = ApfcReactorEngine.computeResonance(
            xfmrKva = 1600.0,
            xfmrZpct = 6.0,
            bankKvar = 400.0,
            freqHz = 50.0,
            detuningPct = 7.0
        )
        assertTrue(safeDetuned.isValid)
        assertEquals(ResonanceRisk.SAFE, safeDetuned.risk)
        assertTrue(safeDetuned.effectiveOrder < 4.0)
    }

    @Test
    fun searchAndDictionaryLinkAllRemainingEntries() {
        val hits = GlobalAppSearch.search("APFC", limitPerKind = 5)
        assertTrue(hits.any { it.payloadId == "apfc_reactor_lab" })

        val capBank = ElectricalDictionary.entries.first { it.id == "capacitor_bank" }
        assertEquals("calc:apfc_reactor_lab", DictionaryLabLinks.findLabForEntry(capBank)?.toolKey)

        val checkIds = listOf("logic_gates", "adc", "hall_sensor", "thermistor", "bridge_rectifier", "mosfet", "wheatstone_bridge", "phase_angle")
        checkIds.forEach { id ->
            val entry = ElectricalDictionary.entries.first { it.id == id }
            assertNotNull("Expected link for $id", DictionaryLabLinks.findLabForEntry(entry))
        }

        val unlinked = ElectricalDictionary.entries.filter { DictionaryLabLinks.findLabForEntry(it) == null }.map { it.id }
        assertTrue("Expected all dictionary terms linked, but found unlinked: $unlinked", unlinked.isEmpty())
    }

    @Test
    fun apfcLabPaneTabsCopyAndSavePresetWork() {
        val presets = mutableStateListOf<SavedLabPreset>()
        composeRule.setContent {
            MaterialTheme {
                ApfcReactorLabPane(
                    savedPresets = presets,
                    onSavePreset = { key, label, summary, data ->
                        presets.add(SavedLabPreset("p${presets.size}", key, label, summary, data))
                    },
                    onDeletePreset = { id -> presets.removeAll { it.id == id } }
                )
            }
        }

        composeRule.onNodeWithTag("apfc_bank_result_card").assertIsDisplayed()
        composeRule.onNodeWithTag("copy_apfc_bank_btn").performClick()

        composeRule.onNodeWithTag("apfc_bank_save_preset_btn").performClick()
        composeRule.onNodeWithTag("save_preset_name_input").performTextReplacement("Plant A 100kW")
        composeRule.onNodeWithTag("confirm_save_preset_btn").performClick()
        assertEquals(1, presets.size)
        assertTrue(presets.first().data.startsWith("BANK|"))

        composeRule.onNodeWithTag("apfc_tab_reactor").performClick()
        composeRule.onNodeWithTag("apfc_reactor_result_card").assertIsDisplayed()
        composeRule.onNodeWithTag("copy_apfc_reactor_btn").performClick()

        composeRule.onNodeWithTag("apfc_tab_resonance").performClick()
        composeRule.onNodeWithTag("apfc_res_result_card").assertIsDisplayed()
        composeRule.onNodeWithTag("copy_apfc_resonance_btn").performClick()
    }

    @Test
    fun monteCarloAndPcbGerberSupportPresetsAndCopy() {
        val mcPresets = mutableStateListOf<SavedLabPreset>()
        composeRule.setContent {
            MaterialTheme {
                MonteCarloAnalyzerPane(
                    savedPresets = mcPresets,
                    onSavePreset = { key, label, summary, data ->
                        mcPresets.add(SavedLabPreset("mc1", key, label, summary, data))
                    },
                    onDeletePreset = { id -> mcPresets.removeAll { it.id == id } }
                )
            }
        }

        composeRule.onNodeWithTag("copy_mc_result_btn").performClick()
        composeRule.onNodeWithTag("mc_save_preset_btn").performClick()
        composeRule.onNodeWithTag("save_preset_name_input").performTextReplacement("Divider 1%")
        composeRule.onNodeWithTag("confirm_save_preset_btn").performClick()
        assertEquals(1, mcPresets.size)
        assertEquals("monte_carlo_lab", mcPresets.first().labKey)

        composeRule.onNodeWithTag("saved_preset_row_mc1").performClick()
        composeRule.onNodeWithTag("delete_saved_preset_mc1").performClick()
        assertTrue(mcPresets.isEmpty())
    }

    @Test
    fun pcbGerberSupportsPresetsAndCopy() {
        val pcbPresets = mutableStateListOf<SavedLabPreset>()
        composeRule.setContent {
            MaterialTheme {
                PcbGerberGeneratorPane(
                    savedPresets = pcbPresets,
                    onSavePreset = { key, label, summary, data ->
                        pcbPresets.add(SavedLabPreset("pcb1", key, label, summary, data))
                    },
                    onDeletePreset = { id -> pcbPresets.removeAll { it.id == id } }
                )
            }
        }

        composeRule.onNodeWithTag("copy_pcb_result_btn").performClick()
        composeRule.onNodeWithTag("pcb_save_preset_btn").performClick()
        composeRule.onNodeWithTag("save_preset_name_input").performTextReplacement("Wide Trace")
        composeRule.onNodeWithTag("confirm_save_preset_btn").performClick()
        assertEquals(1, pcbPresets.size)
        assertEquals("pcb_gerber_lab", pcbPresets.first().labKey)

        composeRule.onNodeWithTag("saved_preset_row_pcb1").performClick()
        composeRule.onNodeWithTag("delete_saved_preset_pcb1").performClick()
        assertTrue(pcbPresets.isEmpty())
    }
}
