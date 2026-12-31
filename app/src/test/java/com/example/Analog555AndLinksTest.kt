package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToKey
import com.example.domain.calculators.Analog555LedOpAmpEngine
import com.example.domain.calculators.Analog555LedOpAmpEngine.OpAmpTopology
import com.example.domain.reference.DictionaryLabLinks
import com.example.domain.reference.ElectricalDictionary
import com.example.domain.reference.GlobalAppSearch
import com.example.domain.reference.GlobalSearchKind
import com.example.domain.reference.IcPinoutRegistry
import com.example.ui.screens.CalculatorsScreen
import com.example.ui.screens.DictionaryScreen
import com.example.ui.screens.IcPinoutLabPane
import com.example.ui.theme.AppThemeMode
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
class Analog555AndLinksTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `analog 555 timer led resistor and opamp engine compute accurate results`() {
        // 555 Astable: R1=1k, R2=6.8k, C=100uF => f ≈ 0.988 Hz, D ≈ 53.4%
        val ast = Analog555LedOpAmpEngine.computeAstable(1000.0, 6800.0, 100.0)
        assertTrue(ast.isValid)
        assertEquals(0.988, ast.frequencyHz, 0.01)
        assertEquals(53.4, ast.dutyCyclePct, 0.3)

        // 555 Monostable: R=9.1k, C=10uF => tW = 1.1 * 9100 * 10e-6 = 0.1001 s
        val mono = Analog555LedOpAmpEngine.computeMonostable(9100.0, 10.0)
        assertTrue(mono.isValid)
        assertEquals(0.1001, mono.pulseWidthSec, 0.002)

        // LED: 5V supply, 2V Vf, 15mA => R = 200Ω, nearest safe E12 = 220Ω, E24 = 200Ω
        val led = Analog555LedOpAmpEngine.computeLedResistor(5.0, 2.0, 15.0, 1, 1)
        assertTrue(led.isValid)
        assertEquals(200.0, led.exactResistorOhm, 0.1)
        assertEquals(220.0, led.nearestE12Ohm, 0.1)
        assertEquals(200.0, led.nearestE24Ohm, 0.1)
        assertEquals(45.0, led.resistorPowerMw, 0.5)

        // LED invalid headroom
        val badLed = Analog555LedOpAmpEngine.computeLedResistor(3.3, 3.2, 20.0, 2, 1)
        assertFalse(badLed.isValid)

        // Op-Amp Non-inverting: Rin=1k, Rf=10k => Av=11, Vin=0.5 => Vout=5.5V (unclipped on ±12V)
        val nonInv = Analog555LedOpAmpEngine.computeOpAmp(OpAmpTopology.NON_INVERTING, 1000.0, 10000.0, 0.5, 0.0, 12.0, -12.0)
        assertTrue(nonInv.isValid)
        assertEquals(11.0, nonInv.gainLinear, 0.001)
        assertEquals(5.5, nonInv.vOutClamped, 0.001)
        assertFalse(nonInv.isClipped)

        // Op-Amp clipping check on ±5V rails
        val clipped = Analog555LedOpAmpEngine.computeOpAmp(OpAmpTopology.INVERTING, 1000.0, 10000.0, 1.0, 0.0, 5.0, -5.0)
        assertTrue(clipped.isClipped)
        assertEquals(-5.0, clipped.vOutClamped, 0.001)
        assertEquals(180, clipped.phaseShiftDeg)

        // Global search hits the new lab
        assertTrue(
            GlobalAppSearch.search("555").any {
                it.kind == GlobalSearchKind.CALCULATOR && it.payloadId == "analog_555_led_opamp_lab"
            }
        )
    }

    @Test
    fun `analog 555 led opamp lab switches tabs presets and renders copy controls`() {
        composeRule.setContent {
            PerfectSimulatorTheme(themeMode = AppThemeMode.DARK_LAB) {
                CalculatorsScreen()
            }
        }

        composeRule.onNodeWithTag("calculators_grid").performScrollToKey("analog_555_led_opamp_lab")
        composeRule.onNodeWithTag("calc_grid_card_analog_555_led_opamp_lab").performClick()

        composeRule.onNodeWithTag("analog_555_led_opamp_pane").assertIsDisplayed()
        composeRule.onNodeWithTag("timer_preset_blink_1hz").performScrollTo().performClick()
        composeRule.onNodeWithTag("copy_555_result_btn").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("analog_tab_led").performClick()
        composeRule.onNodeWithTag("led_preset_white_12v_3").performScrollTo().performClick()
        composeRule.onNodeWithTag("copy_led_result_btn").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("analog_tab_opamp").performClick()
        composeRule.onNodeWithTag("opamp_preset_non_inv_11").performScrollTo().performClick()
        composeRule.onNodeWithTag("copy_opamp_result_btn").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `ic pinout lab supports pinned favorite ics and worked presets`() {
        var toggledIc: String? = null
        assertTrue(IcPinoutRegistry.presetsFor("ne555").isNotEmpty())
        assertTrue(IcPinoutRegistry.presetsFor("esp32_devkit").isNotEmpty())

        composeRule.setContent {
            PerfectSimulatorTheme(themeMode = AppThemeMode.DARK_LAB) {
                IcPinoutLabPane(
                    favoriteIcIds = setOf("ne555"),
                    onToggleFavoriteIc = { toggledIc = it }
                )
            }
        }

        composeRule.onNodeWithTag("ic_cat_pinned").assertIsDisplayed()
        composeRule.onNode(hasTestTag("ic_cat_pinned") and hasText("Pinned (1)")).assertIsDisplayed()
        composeRule.onNodeWithTag("ic_fav_toggle_btn").performScrollTo().performClick()
        assertEquals("ne555", toggledIc)

        composeRule.onNodeWithTag("ic_preset_555_ir_38khz").performScrollTo().performClick()
        composeRule.onNodeWithTag("ic_preset_detail_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("ic_copy_preset_btn").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `dictionary links open related calculator lab cleanly`() {
        val ledEntry = ElectricalDictionary.entries.first { it.id == "led" }
        val rcEntry = ElectricalDictionary.entries.first { it.id == "rc_time_constant" }
        assertNotNull(DictionaryLabLinks.findLabForEntry(ledEntry))
        assertEquals("calc:analog_555_led_opamp_lab", DictionaryLabLinks.findLabForEntry(rcEntry)?.toolKey)

        var openedKey: String? = null
        composeRule.setContent {
            PerfectSimulatorTheme(themeMode = AppThemeMode.DARK_LAB) {
                DictionaryScreen(
                    onBack = {},
                    initialQuery = "Light-Emitting Diode",
                    onOpenRelatedTool = { openedKey = it }
                )
            }
        }

        composeRule.onNodeWithTag("dict_entry_led").performScrollTo().performClick()
        composeRule.mainClock.advanceTimeBy(800L)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dict_open_lab_led").performScrollTo().assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertEquals("calc:analog_555_led_opamp_lab", openedKey)
    }
}
