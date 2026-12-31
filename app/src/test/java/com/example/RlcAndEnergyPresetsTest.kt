package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.example.data.settings.SavedLabPreset
import com.example.domain.calculators.RlcTransientEngine
import com.example.domain.reference.DictionaryLabLinks
import com.example.domain.reference.ElectricalDictionary
import com.example.domain.reference.GlobalAppSearch
import com.example.ui.screens.BessCalculatorPane
import com.example.ui.screens.CalculatorsScreen
import com.example.ui.screens.LoadCalculatorPane
import com.example.ui.screens.SolarRoiCalculatorPane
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
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi")
class RlcAndEnergyPresetsTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun rcAndRlStepResponsesCalculateCorrectly() {
        val rc = RlcTransientEngine.computeRc(rOhm = 1000.0, cUf = 10.0, vStep = 5.0, charging = true)
        assertTrue(rc.isValid)
        assertEquals(0.01, rc.tauSec, 1e-6)
        assertEquals(0.05, rc.settle5TauSec, 1e-6)
        assertEquals(15.915, rc.cutoffHz, 0.05)
        assertTrue(rc.samples.last().primary > 4.9)

        val rcDis = RlcTransientEngine.computeRc(rOhm = 1000.0, cUf = 10.0, vStep = 5.0, charging = false)
        assertTrue(rcDis.samples.first().primary > 4.9)
        assertTrue(rcDis.samples.last().primary < 0.05)

        val rl = RlcTransientEngine.computeRl(rOhm = 10.0, lMh = 100.0, vStep = 12.0)
        assertTrue(rl.isValid)
        assertEquals(0.01, rl.tauSec, 1e-6)
        assertEquals(1.2, rl.iSteadyA, 1e-6)
        assertTrue(rl.samples.last().primary > 1.18)
    }

    @Test
    fun rlcDampingRegimesAndResonance() {
        val under = RlcTransientEngine.computeRlc(rOhm = 25.0, lMh = 10.0, cUf = 4.0, vStep = 5.0, isParallel = false)
        assertTrue(under.isValid)
        assertEquals("Underdamped", under.dampingRegime)
        assertEquals(0.25, under.zeta, 0.01)
        assertEquals(2.0, under.qFactor, 0.05)
        assertTrue(under.overshootPct > 40.0)
        assertTrue(under.f0Hz in 790.0..805.0)

        val crit = RlcTransientEngine.computeRlc(rOhm = 100.0, lMh = 10.0, cUf = 4.0, vStep = 5.0, isParallel = false)
        assertEquals("Critically Damped", crit.dampingRegime)
        assertEquals(0.0, crit.overshootPct, 0.01)

        val over = RlcTransientEngine.computeRlc(rOhm = 200.0, lMh = 10.0, cUf = 4.0, vStep = 5.0, isParallel = false)
        assertEquals("Overdamped", over.dampingRegime)
        assertTrue(over.zeta > 1.5)

        val tank = RlcTransientEngine.computeRlc(rOhm = 2000.0, lMh = 1.0, cUf = 0.253, vStep = 5.0, isParallel = true)
        assertTrue(tank.isValid)
        assertEquals("Underdamped", tank.dampingRegime)
        assertTrue(tank.f0Hz in 9_900.0..10_100.0)
    }

    @Test
    fun searchAndDictionaryLinksCoverRlcEarthingApfcAndRf() {
        listOf("RLC", "Transient", "Damping").forEach { q ->
            val hits = GlobalAppSearch.search(q)
            assertTrue("Expected rlc_transient_lab for '$q'", hits.any { it.payloadId == "rlc_transient_lab" })
        }

        val expected = mapOf(
            "inductance" to "calc:rlc_transient_lab",
            "capacitance" to "calc:rlc_transient_lab",
            "snubber" to "calc:rlc_transient_lab",
            "earthing_system" to "calc:earthing_fault_lightning_lab",
            "neutral_pe" to "calc:earthing_fault_lightning_lab",
            "reactive_power" to "calc:power_factor_correction",
            "demand_factor" to "calc:load_lab",
            "susceptance_admittance" to "calc:tx_line_match_lab",
            "decibel" to "calc:bode_plot_lab"
        )
        expected.forEach { (id, toolKey) ->
            val entry = ElectricalDictionary.entries.firstOrNull { it.id == id }
            assertNotNull("Missing entry '$id'", entry)
            assertEquals("Link mismatch for '$id'", toolKey, DictionaryLabLinks.findLabForEntry(entry!!)?.toolKey)
        }
    }

    @Test
    fun rlcLabUiTabsPresetsAndSave() {
        var savedKey = ""
        var savedLabel = ""
        var savedData = ""

        composeRule.setContent {
            PerfectSimulatorTheme {
                CalculatorsScreen(
                    initialToolId = "rlc_transient_lab",
                    onSaveLabPreset = { key, label, _, data ->
                        savedKey = key
                        savedLabel = label
                        savedData = data
                    }
                )
            }
        }

        composeRule.onNodeWithTag("rlc_transient_pane").assertIsDisplayed()
        composeRule.onNodeWithTag("copy_rlc_result_btn").assertIsDisplayed()

        composeRule.onNodeWithTag("rlc_tab_rc_step").performClick()
        composeRule.onNodeWithTag("rc_preset_rc_10k_100u").performScrollTo().performClick()
        composeRule.onNodeWithTag("copy_rc_result_btn").assertIsDisplayed()

        composeRule.onNodeWithTag("rlc_tab_rl_step").performClick()
        composeRule.onNodeWithTag("rl_preset_rl_100_50m").performScrollTo().performClick()
        composeRule.onNodeWithTag("copy_rl_result_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("rl_save_preset_btn").performClick()
        composeRule.onNodeWithTag("save_preset_name_input").performTextInput(" Relay")
        composeRule.onNodeWithTag("confirm_save_preset_btn").performClick()

        assertEquals("rlc_transient_lab", savedKey)
        assertTrue(savedLabel.contains("Relay"))
        assertTrue(savedData.startsWith("RL|"))
    }

    @Test
    fun bessSolarAndLoadLabsSupportCopyAndCustomPresetDelete() {
        var deletedBess = ""
        val bessPreset = SavedLabPreset(
            id = "bess_p1",
            labKey = "bess_lab",
            label = "1MW Factory",
            summary = "1000kW • 1250 kVA PCS",
            data = "CONTAINER_40FT|1000|3.0|90|88|1500|400|11|1200|5.0|280|5.0"
        )
        composeRule.setContent {
            PerfectSimulatorTheme {
                BessCalculatorPane(savedPresets = listOf(bessPreset), onDeletePreset = { deletedBess = it })
            }
        }
        composeRule.onNodeWithTag("bess_save_preset_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("copy_bess_result_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("saved_preset_row_bess_p1").performClick()
        composeRule.onNodeWithTag("delete_saved_preset_bess_p1").performClick()
        assertEquals("bess_p1", deletedBess)
    }

    @Test
    fun solarRoiLabCopyAndPresetDelete() {
        var deletedId = ""
        val preset = SavedLabPreset(
            id = "sol_p1",
            labKey = "solar_roi_lab",
            label = "Rooftop 10kW",
            summary = "10kWp • 4.2y payback",
            data = "ON_GRID|10|4.8|80|850000|10|6|45|0.5|15000|25"
        )
        composeRule.setContent {
            PerfectSimulatorTheme {
                SolarRoiCalculatorPane(savedPresets = listOf(preset), onDeletePreset = { deletedId = it })
            }
        }
        composeRule.onNodeWithTag("solar_save_preset_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("copy_solar_result_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("saved_preset_row_sol_p1").performClick()
        composeRule.onNodeWithTag("delete_saved_preset_sol_p1").performClick()
        assertEquals("sol_p1", deletedId)
    }

    @Test
    fun loadLabCopyAndPresetDelete() {
        var deletedId = ""
        val preset = SavedLabPreset(
            id = "ld_p1",
            labKey = "load_lab",
            label = "Shop Profile",
            summary = "4.2kW • 8 units",
            data = "SINGLE_PHASE_230|230|80|20|9.5|LED Light~Lighting~18.0~6~0.95~1.0~8.0~true;;Split AC~HVAC~1500.0~1~0.88~3.0~6.0~true"
        )
        composeRule.setContent {
            PerfectSimulatorTheme {
                LoadCalculatorPane(savedPresets = listOf(preset), onDeletePreset = { deletedId = it })
            }
        }
        composeRule.onNodeWithTag("load_save_preset_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("copy_load_result_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("saved_preset_row_ld_p1").performClick()
        composeRule.onNodeWithTag("delete_saved_preset_ld_p1").performClick()
        assertEquals("ld_p1", deletedId)
    }
}
