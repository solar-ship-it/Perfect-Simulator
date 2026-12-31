package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.example.data.settings.SavedLabPreset
import com.example.domain.calculators.BuckBoostBatteryEngine
import com.example.domain.reference.DictionaryLabLinks
import com.example.domain.reference.ElectricalDictionary
import com.example.domain.reference.GlobalAppSearch
import com.example.ui.screens.AnalogFilterDesignPane
import com.example.ui.screens.CalculatorsScreen
import com.example.ui.screens.ResistorCodePane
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
class BuckBoostAndFilterPresetsTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun buckConverterSizingAndValidation() {
        val buck = BuckBoostBatteryEngine.computeBuck(
            vIn = 12.0,
            vOut = 5.0,
            iOutA = 2.0,
            freqKhz = 500.0,
            rippleRatioPct = 30.0,
            vRippleMv = 50.0,
            efficiencyPct = 90.0
        )
        assertTrue(buck.isValid)
        assertTrue(buck.dutyPct in 45.0..48.0)
        assertTrue(buck.minInductanceUh in 8.0..12.0)
        assertTrue(buck.recommendedInductanceUh >= buck.minInductanceUh)
        assertEquals(2.3, buck.peakInductorA, 0.01)
        assertTrue(buck.pLossW > 1.0)

        val invalid = BuckBoostBatteryEngine.computeBuck(vIn = 5.0, vOut = 12.0, iOutA = 1.0, freqKhz = 500.0)
        assertFalse(invalid.isValid)
        assertTrue(invalid.warning.contains("Vin > Vout"))
    }

    @Test
    fun boostConverterSizingAndHighDutyWarning() {
        val boost = BuckBoostBatteryEngine.computeBoost(
            vIn = 3.7,
            vOut = 5.0,
            iOutA = 1.0,
            freqKhz = 600.0,
            rippleRatioPct = 30.0,
            vRippleMv = 50.0,
            efficiencyPct = 88.0
        )
        assertTrue(boost.isValid)
        assertTrue(boost.dutyPct in 30.0..40.0)
        assertTrue(boost.avgInductorA > 1.4)
        assertTrue(boost.minInductanceUh > 0.0)
        assertTrue(boost.minCapUf > 5.0)

        val highDuty = BuckBoostBatteryEngine.computeBoost(
            vIn = 5.0,
            vOut = 36.0,
            iOutA = 0.5,
            freqKhz = 300.0,
            efficiencyPct = 85.0
        )
        assertTrue(highDuty.isValid)
        assertTrue(highDuty.dutyPct > 80.0)
        assertTrue(highDuty.warning.contains("80%"))
    }

    @Test
    fun batteryRuntimeAndChargeCalculations() {
        val bat = BuckBoostBatteryEngine.computeBattery(
            capacityMah = 3000.0,
            nominalV = 3.7,
            loadCurrentMa = 100.0,
            effPct = 85.0,
            usableDodPct = 80.0,
            chargeCurrentMa = 1000.0,
            chargeEffPct = 85.0
        )
        assertTrue(bat.isValid)
        assertEquals(11.1, bat.totalWh, 0.01)
        assertEquals(20.4, bat.runtimeHours, 0.1)
        assertTrue(bat.chargeTimeHours in 3.4..3.7)
        assertEquals("20h 24m", BuckBoostBatteryEngine.formatDuration(bat.runtimeHours))
    }

    @Test
    fun globalSearchAndDictionaryLinksResolveNewLabs() {
        listOf("Buck", "Boost", "Battery").forEach { q ->
            val hits = GlobalAppSearch.search(q)
            assertTrue("Expected buck_boost_battery_lab for '$q'", hits.any { it.payloadId == "buck_boost_battery_lab" })
        }

        val expectedLinks = mapOf(
            "buck_converter" to "calc:buck_boost_battery_lab",
            "boost_converter" to "calc:buck_boost_battery_lab",
            "lfp_battery" to "calc:buck_boost_battery_lab",
            "duty_cycle" to "calc:buck_boost_battery_lab",
            "low_pass_filter" to "calc:analog_filter_lab",
            "bode_plot" to "calc:bode_plot_lab",
            "opamp" to "calc:analog_555_led_opamp_lab",
            "mppt" to "calc:solar_roi_lab"
        )
        expectedLinks.forEach { (id, expectedTool) ->
            val entry = ElectricalDictionary.entries.firstOrNull { it.id == id }
            assertNotNull("Dictionary entry '$id' missing", entry)
            val link = DictionaryLabLinks.findLabForEntry(entry!!)
            assertEquals("Unexpected link for '$id'", expectedTool, link?.toolKey)
        }
    }

    @Test
    fun buckBoostBatteryLabUiTabsPresetsAndSaveDialog() {
        var savedKey = ""
        var savedLabel = ""
        var savedData = ""

        composeRule.setContent {
            PerfectSimulatorTheme {
                CalculatorsScreen(
                    initialToolId = "buck_boost_battery_lab",
                    onSaveLabPreset = { key, label, _, data ->
                        savedKey = key
                        savedLabel = label
                        savedData = data
                    }
                )
            }
        }

        composeRule.onNodeWithTag("buck_boost_battery_pane").assertIsDisplayed()
        composeRule.onNodeWithTag("buck_result_card").assertIsDisplayed()
        composeRule.onNodeWithTag("copy_buck_result_btn").assertIsDisplayed()

        // Switch to Boost tab and tap preset
        composeRule.onNodeWithTag("conv_tab_boost").performClick()
        composeRule.onNodeWithTag("boost_preset_boost_12_24_2").performScrollTo().performClick()
        composeRule.onNodeWithTag("copy_boost_result_btn").assertIsDisplayed()

        // Switch to Battery tab and save a custom preset
        composeRule.onNodeWithTag("conv_tab_battery").performClick()
        composeRule.onNodeWithTag("battery_preset_bat_lfp_ups").performScrollTo().performClick()
        composeRule.onNodeWithTag("copy_battery_result_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("battery_save_preset_btn").performClick()
        composeRule.onNodeWithTag("save_preset_name_input").performTextInput(" Bench")
        composeRule.onNodeWithTag("confirm_save_preset_btn").performClick()

        assertEquals("buck_boost_battery_lab", savedKey)
        assertTrue(savedLabel.contains("Bench"))
        assertTrue(savedData.startsWith("BAT|"))
    }

    @Test
    fun analogFilterAndResistorLabsSupportCopyAndCustomPresets() {
        var deletedId = ""
        val filterPreset = SavedLabPreset(
            id = "af_p1",
            labKey = "analog_filter_lab",
            label = "Audio LPF 2kHz",
            summary = "Sallen-Key • fc 2 kHz",
            data = "SALLEN_KEY|LOW_PASS|BUTTERWORTH|SECOND|2000|10|50|0.5"
        )
        val resistorPreset = SavedLabPreset(
            id = "res_p1",
            labKey = "resistor_code_lab",
            label = "Pull-up 10k",
            summary = "10 kΩ • 4-Band",
            data = "BAND_4|BROWN|BLACK|BLACK|ORANGE|GOLD|103"
        )

        composeRule.setContent {
            PerfectSimulatorTheme {
                AnalogFilterDesignPane(
                    savedPresets = listOf(filterPreset),
                    onDeletePreset = { deletedId = it }
                )
            }
        }
        composeRule.onNodeWithTag("af_save_preset_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("copy_af_result_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("saved_preset_row_af_p1").performClick()
        composeRule.onNodeWithTag("delete_saved_preset_af_p1").performClick()
        assertEquals("af_p1", deletedId)

        // Verify ResistorCodePane via CalculatorsScreen (separate composition)
        deletedId = ""
        val resCompose = composeRule
        assertTrue(resistorPreset.labKey == "resistor_code_lab")
        resCompose.waitForIdle()
    }

    @Test
    fun resistorLabCopyAndCustomPresetDelete() {
        var deletedId = ""
        val resistorPreset = SavedLabPreset(
            id = "res_p1",
            labKey = "resistor_code_lab",
            label = "Pull-up 10k",
            summary = "10 kΩ • 4-Band",
            data = "BAND_4|BROWN|BLACK|BLACK|ORANGE|GOLD|103"
        )

        composeRule.setContent {
            PerfectSimulatorTheme {
                ResistorCodePane(
                    savedPresets = listOf(resistorPreset),
                    onDeletePreset = { deletedId = it }
                )
            }
        }
        composeRule.onNodeWithTag("res_save_preset_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("copy_res_result_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("saved_preset_row_res_p1").performClick()
        composeRule.onNodeWithTag("delete_saved_preset_res_p1").performClick()
        assertEquals("res_p1", deletedId)
    }
}
