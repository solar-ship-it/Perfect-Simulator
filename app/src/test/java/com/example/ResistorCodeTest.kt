package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import com.example.domain.calculators.ResistorBandColor
import com.example.domain.calculators.ResistorCodeEngine
import com.example.ui.screens.CalculatorsScreen
import com.example.ui.theme.PerfectSimulatorTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ResistorCodeTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `4-band and 5-band decoder and reverse value encoder compute IEC 60062 accurately`() {
        val decoded4 = ResistorCodeEngine.decode4Band(
            ResistorBandColor.YELLOW,
            ResistorBandColor.VIOLET,
            ResistorBandColor.RED,
            ResistorBandColor.GOLD
        )
        assertEquals(4700.0, decoded4.ohms, 1e-4)
        assertEquals(5.0, decoded4.tolerancePct, 1e-4)
        assertEquals(4465.0, decoded4.minOhms, 1e-3)
        assertEquals(4935.0, decoded4.maxOhms, 1e-3)

        val decoded5 = ResistorCodeEngine.decode5Band(
            ResistorBandColor.BROWN,
            ResistorBandColor.BLACK,
            ResistorBandColor.BLACK,
            ResistorBandColor.RED,
            ResistorBandColor.BROWN
        )
        assertEquals(10_000.0, decoded5.ohms, 1e-4)
        assertEquals(1.0, decoded5.tolerancePct, 1e-4)

        val frac4 = ResistorCodeEngine.decode4Band(
            ResistorBandColor.RED,
            ResistorBandColor.RED,
            ResistorBandColor.SILVER,
            ResistorBandColor.GOLD
        )
        assertEquals(0.22, frac4.ohms, 1e-4)

        val encoded4 = ResistorCodeEngine.encodeTo4Band(330.0, ResistorBandColor.GOLD)
        assertEquals(
            listOf(ResistorBandColor.ORANGE, ResistorBandColor.ORANGE, ResistorBandColor.BROWN, ResistorBandColor.GOLD),
            encoded4
        )

        val encoded5 = ResistorCodeEngine.encodeTo5Band(4750.0, ResistorBandColor.BROWN)
        assertEquals(
            listOf(
                ResistorBandColor.YELLOW,
                ResistorBandColor.VIOLET,
                ResistorBandColor.GREEN,
                ResistorBandColor.BROWN,
                ResistorBandColor.BROWN
            ),
            encoded5
        )
    }

    @Test
    fun `SMD decoder handles 3-digit, 4-digit, R-notation, jumper, and EIA-96 codes`() {
        assertEquals(4700.0, ResistorCodeEngine.decodeSmdMarking("472")!!.ohms, 1e-4)
        assertEquals(10_000.0, ResistorCodeEngine.decodeSmdMarking("1002")!!.ohms, 1e-4)
        assertEquals(4.7, ResistorCodeEngine.decodeSmdMarking("4R7")!!.ohms, 1e-4)
        assertEquals(0.22, ResistorCodeEngine.decodeSmdMarking("R22")!!.ohms, 1e-4)
        assertEquals(0.0, ResistorCodeEngine.decodeSmdMarking("000")!!.ohms, 1e-4)

        val eia01c = ResistorCodeEngine.decodeSmdMarking("01C")
        assertNotNull(eia01c)
        assertEquals(10_000.0, eia01c!!.ohms, 1e-4)
        assertEquals(1.0, eia01c.tolerancePct, 1e-4)

        val eia68x = ResistorCodeEngine.decodeSmdMarking("68X")
        assertNotNull(eia68x)
        assertEquals(49.9, eia68x!!.ohms, 1e-4)

        assertNull(ResistorCodeEngine.decodeSmdMarking("99Z")) // invalid EIA-96 > 96

        val smdSug = ResistorCodeEngine.encodeSmdFromOhms(10_000.0)
        assertEquals("103", smdSug.code3Digit)
        assertEquals("1002", smdSug.code4Digit)
        assertEquals("01C", smdSug.eia96Code)
    }

    @Test
    fun `resistor code tool opens from calculators grid and switches 4-band, 5-band, and SMD modes`() {
        composeRule.setContent {
            PerfectSimulatorTheme {
                CalculatorsScreen()
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("calculators_grid").assertIsDisplayed()
        composeRule.onNodeWithTag("calculators_grid")
            .performScrollToNode(hasTestTag("calc_grid_card_resistor_code_lab"))
        composeRule.onNodeWithTag("calc_grid_card_resistor_code_lab").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("active_calculator_card").assertIsDisplayed()
        composeRule.onNodeWithTag("resistor_code_pane").assertIsDisplayed()
        composeRule.onNodeWithTag("res_primary_result_text").assertTextContains("4.7 kΩ", substring = true)

        // Switch to 5-Band preset (10 kΩ 1%) while at top
        composeRule.onNodeWithTag("res_preset_5b_10k_1pct").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("res_primary_result_text").assertTextContains("10 kΩ ±1%", substring = true)

        // Switch to SMD mode and test EIA-96 & custom code input
        composeRule.onNodeWithTag("res_tab_smd").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("res_visual_canvas").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("res_smd_chip_68x").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("res_smd_input").performScrollTo().performTextReplacement("4R7")
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("calc_detail_back_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("calculators_grid").assertIsDisplayed()
    }
}
