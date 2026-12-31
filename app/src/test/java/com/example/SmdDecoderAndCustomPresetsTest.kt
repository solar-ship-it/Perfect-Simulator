package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.test.performTextReplacement
import com.example.data.settings.SavedLabPreset
import com.example.domain.calculators.SmdComponentDecoderEngine
import com.example.domain.reference.DictionaryLabLinks
import com.example.domain.reference.ElectricalDictionary
import com.example.domain.reference.GlobalAppSearch
import com.example.domain.reference.GlobalSearchKind
import com.example.ui.screens.Analog555LedOpAmpLabPane
import com.example.ui.screens.CalculatorsScreen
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
class SmdDecoderAndCustomPresetsTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `smd decoder engine decodes capacitors inductors fuses and reverse codes`() {
        // Capacitor: 3-digit EIA, R-decimal, EIA-198 2-char, direct pF, reverse encoder
        val c104 = SmdComponentDecoderEngine.decodeCapacitor("104")
        assertTrue(c104.isValid)
        assertEquals(100_000.0, c104.capacitancePf, 0.1)
        assertEquals("100 nF", c104.formattedPrimary)

        val c4r7 = SmdComponentDecoderEngine.decodeCapacitor("4R7")
        assertTrue(c4r7.isValid)
        assertEquals(4.7, c4r7.capacitancePf, 0.01)
        assertEquals("4.7 pF", c4r7.formattedPrimary)

        val cS4 = SmdComponentDecoderEngine.decodeCapacitor("S4")
        assertTrue(cS4.isValid)
        assertEquals(47_000.0, cS4.capacitancePf, 0.1)
        assertEquals("47 nF", cS4.formattedPrimary)

        assertEquals("104", SmdComponentDecoderEngine.encodeCapacitorPfToCode(100_000.0))
        assertEquals("4R7", SmdComponentDecoderEngine.encodeCapacitorPfToCode(4.7))
        assertFalse(SmdComponentDecoderEngine.decodeCapacitor("XYZ").isValid)

        // Inductor: 3-digit, R-decimal, 4-digit
        val l100 = SmdComponentDecoderEngine.decodeInductor("100")
        assertTrue(l100.isValid)
        assertEquals(10.0, l100.inductanceUh, 0.01)
        assertEquals("10 µH", l100.formattedPrimary)

        val l4r7 = SmdComponentDecoderEngine.decodeInductor("4R7")
        assertTrue(l4r7.isValid)
        assertEquals(4.7, l4r7.inductanceUh, 0.01)

        val l471 = SmdComponentDecoderEngine.decodeInductor("471")
        assertTrue(l471.isValid)
        assertEquals(470.0, l471.inductanceUh, 0.1)
        assertFalse(SmdComponentDecoderEngine.decodeInductor("Q9").isValid)

        // Fuse: single letter & 3-digit leading zero
        val fG = SmdComponentDecoderEngine.decodeFuse("G")
        assertTrue(fG.isValid)
        assertEquals(1.0, fG.ratingAmps ?: 0.0, 0.001)
        assertEquals("1 A", fG.ratingText)

        val f050 = SmdComponentDecoderEngine.decodeFuse("050")
        assertTrue(f050.isValid)
        assertEquals(0.5, f050.ratingAmps ?: 0.0, 0.001)
        assertTrue(f050.ratingText.contains("500 mA"))
        assertFalse(SmdComponentDecoderEngine.decodeFuse("???").isValid)

        // Global search and dictionary links
        assertTrue(
            GlobalAppSearch.search("SMD").any {
                it.kind == GlobalSearchKind.CALCULATOR && it.payloadId == "smd_decoder_lab"
            }
        )
        val capEntry = ElectricalDictionary.entries.first { it.id == "capacitor_comp" }
        val fuseEntry = ElectricalDictionary.entries.first { it.id == "fuse" }
        assertEquals("calc:smd_decoder_lab", DictionaryLabLinks.findLabForEntry(capEntry)?.toolKey)
        assertEquals("calc:smd_decoder_lab", DictionaryLabLinks.findLabForEntry(fuseEntry)?.toolKey)
    }

    @Test
    fun `smd decoder lab switches tabs applies presets and saves custom preset`() {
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

        composeRule.onNodeWithTag("calculators_grid").performScrollToKey("smd_decoder_lab")
        composeRule.onNodeWithTag("calc_grid_card_smd_decoder_lab").performClick()

        composeRule.onNodeWithTag("smd_decoder_lab_pane").assertIsDisplayed()
        composeRule.onNodeWithTag("copy_smd_result_btn").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("smd_tab_inductor").performClick()
        composeRule.onNodeWithTag("smd_preset_ind_471").performScrollTo().performClick()
        composeRule.onAllNodesWithText("470 µH").onFirst().performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("smd_tab_fuse").performClick()
        composeRule.onNodeWithTag("smd_preset_fuse_p").performScrollTo().performClick()
        composeRule.onNodeWithText("5 A").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("smd_save_preset_btn").performScrollTo().performClick()
        composeRule.onNodeWithTag("save_preset_name_input").performTextReplacement("Rail Fuse 5A")
        composeRule.onNodeWithTag("confirm_save_preset_btn").performClick()

        assertEquals("smd_decoder_lab", savedKey)
        assertEquals("Rail Fuse 5A", savedLabel)
        assertEquals("FUSE|P", savedData)
    }

    @Test
    fun `analog lab shows expanded worked presets and manages saved custom presets`() {
        var deletedId: String? = null
        val customPreset = SavedLabPreset(
            id = "p1",
            labKey = "analog_555_led_opamp_lab",
            label = "My 555 Custom",
            summary = "Astable 1 kHz (53%)",
            data = "555|ASTABLE|1000|6800|0.1"
        )

        composeRule.setContent {
            PerfectSimulatorTheme(themeMode = AppThemeMode.DARK_LAB) {
                Analog555LedOpAmpLabPane(
                    savedPresets = listOf(customPreset),
                    onDeletePreset = { deletedId = it }
                )
            }
        }

        // Expanded presets present across all 3 tabs
        composeRule.onNodeWithTag("timer_preset_pwm_500hz").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("saved_preset_row_p1").performScrollTo().assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("delete_saved_preset_p1").performScrollTo().performClick()
        assertEquals("p1", deletedId)

        composeRule.onNodeWithTag("analog_tab_led").performClick()
        composeRule.onNodeWithTag("led_preset_green_12v").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("analog_tab_opamp").performClick()
        composeRule.onNodeWithTag("opamp_preset_sensor_100x").performScrollTo().assertIsDisplayed()
    }
}
