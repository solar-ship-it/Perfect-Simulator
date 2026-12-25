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
import com.example.domain.reference.ElectricalDictionary
import com.example.domain.reference.GlobalAppSearch
import com.example.domain.reference.GlobalSearchKind
import com.example.domain.reference.IcCategory
import com.example.domain.reference.IcPinoutRegistry
import com.example.ui.screens.AsciiTextEncodingConverterPane
import com.example.ui.screens.CalculatorsScreen
import com.example.ui.screens.DictionaryScreen
import com.example.ui.screens.Ipv4QuickConverterPane
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.PerfectSimulatorTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class IcPinoutsAndBookmarksTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `ic pinout registry contains all core ics and boards with accurate pins`() {
        val byId = IcPinoutRegistry.specs.associateBy { it.id }
        val expectedIds = setOf(
            "ne555", "lm358", "lm741", "tl072", "lm7805",
            "74hc595", "l293d", "esp32_devkit", "arduino_uno"
        )
        assertTrue(byId.keys.containsAll(expectedIds))

        assertEquals(8, byId.getValue("ne555").allPins.size)
        assertEquals(8, byId.getValue("lm358").allPins.size)
        assertEquals(8, byId.getValue("lm741").allPins.size)
        assertEquals(8, byId.getValue("tl072").allPins.size)
        assertEquals(3, byId.getValue("lm7805").allPins.size)
        assertEquals(16, byId.getValue("74hc595").allPins.size)
        assertEquals(16, byId.getValue("l293d").allPins.size)
        assertEquals(30, byId.getValue("esp32_devkit").allPins.size)
        assertEquals(22, byId.getValue("arduino_uno").allPins.size)

        assertTrue(IcPinoutRegistry.search("I2C").any { it.id == "esp32_devkit" })
        assertTrue(IcPinoutRegistry.search("I2C").any { it.id == "arduino_uno" })
        assertTrue(IcPinoutRegistry.search("555").any { it.id == "ne555" })
        assertTrue(IcPinoutRegistry.search("PWM", IcCategory.MCU).size == 2)

        val globalHits = GlobalAppSearch.search("ESP32")
        assertTrue(globalHits.any { it.kind == GlobalSearchKind.CALCULATOR && it.payloadId == "ic_pinout_lab" })
    }

    @Test
    fun `ic pinout lab opens from calculators inspects ne555 lm7805 and esp32 pins`() {
        composeRule.setContent {
            PerfectSimulatorTheme(themeMode = AppThemeMode.DARK_LAB) {
                CalculatorsScreen()
            }
        }

        composeRule.onNodeWithTag("calculators_grid").performScrollToKey("ic_pinout_lab")
        composeRule.onNodeWithTag("calc_grid_card_ic_pinout_lab").performClick()

        composeRule.onNodeWithTag("ic_pinout_lab_pane").assertIsDisplayed()
        composeRule.onNodeWithTag("ic_pin_3").performScrollTo().performClick()
        composeRule.onNodeWithTag("ic_selected_pin_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("ic_copy_pin_btn").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Timer Output", substring = true).assertIsDisplayed()

        // Switch to TO-220 voltage regulator (single inline pin row)
        composeRule.onNodeWithTag("ic_chip_lm7805").performScrollTo().performClick()
        composeRule.onNodeWithTag("ic_pin_2").performScrollTo().performClick()
        composeRule.onNodeWithText("Ground (also metal tab)", substring = true).performScrollTo().assertIsDisplayed()

        // Switch to ESP32 DevKit V1 and inspect I2C SCL (G22, pin 29)
        composeRule.onNodeWithTag("ic_chip_esp32_devkit").performScrollTo().performClick()
        composeRule.onNodeWithTag("ic_pin_29").performScrollTo().performClick()
        composeRule.onNodeWithText("Default I2C SCL", substring = true).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `dictionary screen displays persisted bookmarks and triggers toggle callback`() {
        val firstEntry = ElectricalDictionary.entries.first()
        var toggledId: String? = null

        composeRule.setContent {
            PerfectSimulatorTheme(themeMode = AppThemeMode.DARK_LAB) {
                DictionaryScreen(
                    onBack = {},
                    bookmarkedIds = setOf(firstEntry.id),
                    onToggleBookmark = { toggledId = it }
                )
            }
        }

        composeRule.onNodeWithTag("dict_cat_saved").assertIsDisplayed()
        composeRule.onNode(hasTestTag("dict_cat_saved") and hasText("Saved (1)")).assertIsDisplayed()

        composeRule.onNodeWithTag("dict_bookmark_${firstEntry.id}").performClick()
        assertEquals(firstEntry.id, toggledId)
    }

    @Test
    fun `cse encoding converter renders one tap copy buttons`() {
        composeRule.setContent {
            PerfectSimulatorTheme(themeMode = AppThemeMode.DARK_LAB) {
                AsciiTextEncodingConverterPane()
            }
        }

        composeRule.onNodeWithTag("copy_conv_utf_8_text").assertIsDisplayed()
        composeRule.onNodeWithTag("copy_conv_base64").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `ipv4 quick converter renders copy buttons for outputs and summary`() {
        composeRule.setContent {
            PerfectSimulatorTheme(themeMode = AppThemeMode.DARK_LAB) {
                Ipv4QuickConverterPane()
            }
        }

        composeRule.onNodeWithTag("copy_conv_32_bit_binary_ip").assertIsDisplayed()
        composeRule.onNodeWithTag("copy_ipv4_summary_btn").performScrollTo().assertIsDisplayed()
    }
}
