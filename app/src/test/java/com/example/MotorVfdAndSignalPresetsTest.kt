package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.example.data.settings.SavedLabPreset
import com.example.domain.calculators.MotorVfdCableEngine
import com.example.domain.calculators.MotorVfdCableEngine.StarterType
import com.example.domain.reference.DictionaryLabLinks
import com.example.domain.reference.ElectricalDictionary
import com.example.domain.reference.GlobalAppSearch
import com.example.ui.screens.BodePlotAnalyzerPane
import com.example.ui.screens.CalculatorsScreen
import com.example.ui.screens.ThdSpectrumAnalyzerPane
import com.example.ui.screens.TransmissionLinePane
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi")
class MotorVfdAndSignalPresetsTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun motorSizingCalculatesFlaBreakerAndDolWarning() {
        val pump = MotorVfdCableEngine.computeMotor(
            isThreePhase = true,
            isHp = false,
            powerValue = 5.5,
            voltageV = 400.0,
            pf = 0.85,
            efficiencyPct = 88.0,
            starter = StarterType.DOL,
            cableLengthM = 25.0
        )
        assertTrue(pump.isValid)
        assertTrue(pump.flaA in 10.0..11.2)
        assertTrue(pump.recommendedBreakerA >= 16)
        assertTrue(pump.recommendedContactorA >= 12)
        assertTrue(pump.startingCurrentA > 60.0)
        assertTrue(pump.cableSizeMm2 >= 1.5)

        val bigDol = MotorVfdCableEngine.computeMotor(
            isThreePhase = true,
            isHp = false,
            powerValue = 15.0,
            voltageV = 400.0,
            pf = 0.86,
            efficiencyPct = 91.0,
            starter = StarterType.DOL,
            cableLengthM = 30.0
        )
        assertTrue(bigDol.warning.contains("Star-Delta"))
    }

    @Test
    fun vfdSpeedTorqueAndFieldWeakening() {
        val fan = MotorVfdCableEngine.computeVfd(
            poles = 4,
            baseFreqHz = 50.0,
            runFreqHz = 35.0,
            ratedKw = 7.5,
            slipPct = 3.0
        )
        assertTrue(fan.isValid)
        assertFalse(fan.inFieldWeakening)
        assertTrue(fan.actualRpmRun in 990.0..1020.0)
        assertEquals(100.0, fan.availableTorquePct, 0.1)
        assertTrue(fan.fanEnergySavingPct in 60.0..70.0)

        val over = MotorVfdCableEngine.computeVfd(
            poles = 2,
            baseFreqHz = 50.0,
            runFreqHz = 65.0,
            ratedKw = 4.0,
            slipPct = 3.0
        )
        assertTrue(over.inFieldWeakening)
        assertTrue(over.availableTorquePct < 80.0)
        assertTrue(over.warning.contains("Overspeed"))
    }

    @Test
    fun cableSizingAndParallelFallback() {
        val feeder = MotorVfdCableEngine.computeCable(
            isThreePhase = true,
            currentA = 45.0,
            voltageV = 400.0,
            lengthM = 40.0,
            pf = 0.85,
            maxDropPct = 3.0,
            isCopper = true,
            isXlpe = true
        )
        assertTrue(feeder.isValid)
        assertEquals(1, feeder.parallelRuns)
        assertTrue(feeder.ampacityA >= 45.0)
        assertTrue(feeder.voltageDropPct <= 3.0)

        val huge = MotorVfdCableEngine.computeCable(
            isThreePhase = true,
            currentA = 900.0,
            voltageV = 400.0,
            lengthM = 100.0,
            pf = 0.85,
            maxDropPct = 3.0,
            isCopper = true,
            isXlpe = true
        )
        assertTrue(huge.parallelRuns >= 2)
        assertTrue(huge.warning.contains("parallel"))
    }

    @Test
    fun searchAndDictionaryLinksCoverMotorProtectionAndPcb() {
        listOf("Motor", "VFD", "Cable").forEach { q ->
            val hits = GlobalAppSearch.search(q)
            assertTrue("Expected motor_vfd_cable_lab for '$q'", hits.any { it.payloadId == "motor_vfd_cable_lab" })
        }

        val expectedLinks = mapOf(
            "induction_motor" to "calc:motor_vfd_cable_lab",
            "vfd" to "calc:motor_vfd_cable_lab",
            "star_delta_starter" to "calc:motor_vfd_cable_lab",
            "mcb_mccb" to "calc:motor_vfd_cable_lab",
            "contactor" to "calc:motor_vfd_cable_lab",
            "bbt_busway" to "calc:motor_vfd_cable_lab",
            "current_density" to "calc:ipc_2221_trace_lab",
            "resistivity" to "calc:ipc_2221_trace_lab"
        )
        expectedLinks.forEach { (id, expectedTool) ->
            val entry = ElectricalDictionary.entries.firstOrNull { it.id == id }
            assertNotNull("Missing dictionary entry '$id'", entry)
            assertEquals("Link mismatch for '$id'", expectedTool, DictionaryLabLinks.findLabForEntry(entry!!)?.toolKey)
        }
    }

    @Test
    fun motorVfdCableLabUiTabsPresetsAndSave() {
        var savedKey = ""
        var savedLabel = ""
        var savedData = ""

        composeRule.setContent {
            PerfectSimulatorTheme {
                CalculatorsScreen(
                    initialToolId = "motor_vfd_cable_lab",
                    onSaveLabPreset = { key, label, _, data ->
                        savedKey = key
                        savedLabel = label
                        savedData = data
                    }
                )
            }
        }

        composeRule.onNodeWithTag("motor_vfd_cable_pane").assertIsDisplayed()
        composeRule.onNodeWithTag("copy_motor_result_btn").assertIsDisplayed()

        composeRule.onNodeWithTag("motor_tab_vfd").performClick()
        composeRule.onNodeWithTag("vfd_preset_vfd_15k_25hz").performScrollTo().performClick()
        composeRule.onNodeWithTag("copy_vfd_result_btn").assertIsDisplayed()

        composeRule.onNodeWithTag("motor_tab_cable").performClick()
        composeRule.onNodeWithTag("cable_preset_cbl_120a_80m").performScrollTo().performClick()
        composeRule.onNodeWithTag("copy_cable_result_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("cable_save_preset_btn").performClick()
        composeRule.onNodeWithTag("save_preset_name_input").performTextInput(" Main")
        composeRule.onNodeWithTag("confirm_save_preset_btn").performClick()

        assertEquals("motor_vfd_cable_lab", savedKey)
        assertTrue(savedLabel.contains("Main"))
        assertTrue(savedData.startsWith("CBL|"))
    }

    @Test
    fun bodeLabSupportsCopyAndCustomPresetDelete() {
        var deletedId = ""
        val preset = SavedLabPreset(
            id = "bode_p1",
            labKey = "bode_plot_lab",
            label = "Audio LPF 1kHz",
            summary = "RC LPF • fc 1 kHz",
            data = "RC_LOW_PASS|1.59|KOHM|10|MH|100|NF|0|10|100000"
        )
        composeRule.setContent {
            PerfectSimulatorTheme {
                BodePlotAnalyzerPane(savedPresets = listOf(preset), onDeletePreset = { deletedId = it })
            }
        }
        composeRule.onNodeWithTag("bode_save_preset_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("copy_bode_result_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("saved_preset_row_bode_p1").performClick()
        composeRule.onNodeWithTag("delete_saved_preset_bode_p1").performClick()
        assertEquals("bode_p1", deletedId)
    }

    @Test
    fun thdLabSupportsCopyAndCustomPresetDelete() {
        var deletedId = ""
        val preset = SavedLabPreset(
            id = "thd_p1",
            labKey = "thd_spectrum_lab",
            label = "VFD Feeder",
            summary = "THD-F 24% • 50Hz",
            data = "50|100|0.95|PERCENT_OF_H1|2:0,3:2,5:20,7:12,9:0,11:5"
        )
        composeRule.setContent {
            PerfectSimulatorTheme {
                ThdSpectrumAnalyzerPane(savedPresets = listOf(preset), onDeletePreset = { deletedId = it })
            }
        }
        composeRule.onNodeWithTag("thd_save_preset_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("copy_thd_result_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("saved_preset_row_thd_p1").performClick()
        composeRule.onNodeWithTag("delete_saved_preset_thd_p1").performClick()
        assertEquals("thd_p1", deletedId)
    }

    @Test
    fun txLineLabSupportsCopyAndCustomPresetDelete() {
        var deletedId = ""
        val preset = SavedLabPreset(
            id = "tx_p1",
            labKey = "tx_line_match_lab",
            label = "2.4GHz Coax",
            summary = "Line • 50Ω @ 2400MHz",
            data = "TERMINATED_LINE|L_NETWORK|COAXIAL|50|2400|120|0.66|80|50|0|75|35|2.25|0.9|2.95|0.035"
        )
        composeRule.setContent {
            PerfectSimulatorTheme {
                TransmissionLinePane(savedPresets = listOf(preset), onDeletePreset = { deletedId = it })
            }
        }
        composeRule.onNodeWithTag("tx_save_preset_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("copy_tx_result_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("saved_preset_row_tx_p1").performClick()
        composeRule.onNodeWithTag("delete_saved_preset_tx_p1").performClick()
        assertEquals("tx_p1", deletedId)
    }
}
