package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.test.performTextReplacement
import com.example.data.settings.SavedLabPreset
import com.example.domain.calculators.PowerThermalRegulatorEngine
import com.example.domain.reference.DictionaryLabLinks
import com.example.domain.reference.ElectricalDictionary
import com.example.domain.reference.GlobalAppSearch
import com.example.domain.reference.GlobalSearchKind
import com.example.ui.screens.BjtBiasPane
import com.example.ui.screens.CalculatorsScreen
import com.example.ui.screens.Ipc2221TracePane
import com.example.ui.screens.TransformerDesignPane
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.PerfectSimulatorTheme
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
class PowerThermalAndLegacyLabsTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `power thermal engine calculates zener ldo and heatsink accurately`() {
        // Zener shunt: 11-13V -> 5.1V, IL 5-25mA, IzMin=5mA => RsMax = 5.9 / 0.03 = 196.67Ω, safe E12 = 180Ω
        val zen = PowerThermalRegulatorEngine.computeZener(11.0, 13.0, 5.1, 5.0, 25.0, 5.0)
        assertTrue(zen.isValid)
        assertEquals(196.67, zen.rsMaxOhm, 0.2)
        assertEquals(180.0, zen.recommendedE12Ohm, 0.1)
        assertTrue(zen.iZMinActualMa >= 5.0)
        assertFalse(PowerThermalRegulatorEngine.computeZener(4.0, 5.0, 5.1, 5.0, 10.0).isValid)

        // LDO: 5V -> 3.3V @ 500mA, Iq=5mA, Vdo=1.1V => Pd = 1.7*500 + 5*5 = 875mW
        val ldo = PowerThermalRegulatorEngine.computeLdo(5.0, 3.3, 500.0, 5.0, 1.1)
        assertTrue(ldo.isValid)
        assertFalse(ldo.isInDropout)
        assertEquals(1.7, ldo.headroomV, 0.001)
        assertEquals(875.0, ldo.pTotalLossMw, 0.5)
        assertEquals(393.6, ldo.suggestedR2ForR1_240Ohm, 0.5)

        // LDO dropout check
        val drop = PowerThermalRegulatorEngine.computeLdo(3.8, 3.3, 400.0, 4.0, 1.1)
        assertTrue(drop.isValid)
        assertTrue(drop.isInDropout)

        // Heatsink: 8W, Ta=40, TjMax=150, RthJC=2.5, RthCS=0.5, RthSA=4.0 => Tj=96, Tc=76, Ts=72
        val hs = PowerThermalRegulatorEngine.computeHeatsink(8.0, 40.0, 150.0, 2.5, 0.5, 4.0)
        assertTrue(hs.isValid)
        assertFalse(hs.isOverTemp)
        assertEquals(96.0, hs.tjC, 0.01)
        assertEquals(76.0, hs.tcC, 0.01)
        assertEquals(72.0, hs.tsC, 0.01)
        assertEquals(10.75, hs.requiredRthSaMax, 0.01)

        // Over-temp check
        val hot = PowerThermalRegulatorEngine.computeHeatsink(2.0, 25.0, 125.0, 3.0, 0.0, 62.0)
        assertTrue(hot.isOverTemp)

        // Search & dictionary link
        assertTrue(
            GlobalAppSearch.search("LDO").any {
                it.kind == GlobalSearchKind.CALCULATOR && it.payloadId == "power_ldo_thermal_lab"
            }
        )
        val zenerEntry = ElectricalDictionary.entries.first { it.id == "zener_diode" }
        assertEquals("calc:power_ldo_thermal_lab", DictionaryLabLinks.findLabForEntry(zenerEntry)?.toolKey)
    }

    @Test
    fun `power thermal lab switches tabs applies presets and saves custom preset`() {
        var savedKey: String? = null
        var savedLabel: String? = null
        var savedData: String? = null

        composeRule.setContent {
            PerfectSimulatorTheme(themeMode = AppThemeMode.DARK_LAB) {
                CalculatorsScreen(
                    onSaveLabPreset = { k, l, _, d ->
                        savedKey = k
                        savedLabel = l
                        savedData = d
                    }
                )
            }
        }

        composeRule.onNodeWithTag("calculators_grid").performScrollToKey("power_ldo_thermal_lab")
        composeRule.onNodeWithTag("calc_grid_card_power_ldo_thermal_lab").performClick()

        composeRule.onNodeWithTag("power_ldo_thermal_pane").assertIsDisplayed()
        composeRule.onNodeWithTag("zener_preset_zen_24_12v").performScrollTo().performClick()
        composeRule.onNodeWithTag("copy_zener_result_btn").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("thermal_tab_ldo").performClick()
        composeRule.onNodeWithTag("ldo_preset_ldo_12_3v3_hot").performScrollTo().performClick()
        composeRule.onNodeWithTag("copy_ldo_result_btn").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("thermal_tab_heatsink").performClick()
        composeRule.onNodeWithTag("hs_preset_hs_mosfet_25w").performScrollTo().performClick()
        composeRule.onNodeWithTag("copy_heatsink_result_btn").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("thermal_save_preset_btn").performScrollTo().performClick()
        composeRule.onNodeWithTag("save_preset_name_input").performTextReplacement("Bench MOSFET Sink")
        composeRule.onNodeWithTag("confirm_save_preset_btn").performClick()

        assertEquals("power_ldo_thermal_lab", savedKey)
        assertEquals("Bench MOSFET Sink", savedLabel)
        assertTrue(savedData?.startsWith("HS|25|40|150") == true)
    }

    @Test
    fun `bjt ipc and transformer labs show expanded presets copy buttons and custom preset actions`() {
        var deletedBjt: String? = null
        val bjtPreset = SavedLabPreset(
            id = "b1",
            labKey = "bjt_bias_lab",
            label = "My 12V Stage",
            summary = "Divider • VCE 6.0V, IC 2.0mA",
            data = "VOLTAGE_DIVIDER|ANALYZE_Q|12|150|0.7|39000|8200|2200|680|2|6"
        )
        composeRule.setContent {
            PerfectSimulatorTheme(themeMode = AppThemeMode.DARK_LAB) {
                BjtBiasPane(
                    savedPresets = listOf(bjtPreset),
                    onDeletePreset = { deletedBjt = it }
                )
            }
        }
        composeRule.onNodeWithTag("bjt_preset_emitter_3v3_led").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("copy_bjt_result_btn").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("delete_saved_preset_b1").performScrollTo().performClick()
        assertEquals("b1", deletedBjt)
    }

    @Test
    fun `ipc and transformer labs expose new presets and copy actions`() {
        composeRule.setContent {
            PerfectSimulatorTheme(themeMode = AppThemeMode.DARK_LAB) {
                Ipc2221TracePane()
            }
        }
        composeRule.onNodeWithTag("ipc_preset_bms_50a_4oz").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("copy_ipc_result_btn").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `transformer lab exposes inverter preset and copy button`() {
        composeRule.setContent {
            PerfectSimulatorTheme(themeMode = AppThemeMode.DARK_LAB) {
                TransformerDesignPane()
            }
        }
        composeRule.onNodeWithTag("tr_preset_inverter_12_230").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("copy_tr_result_btn").performScrollTo().assertIsDisplayed()
    }
}
