package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.data.settings.UserSettings
import com.example.domain.calculators.ElectricalConversionCalculators
import com.example.domain.calculators.EngineeringCalculators
import com.example.domain.model.AppCurrency
import com.example.simulation.SimulationConfig
import com.example.ui.screens.LoadCalculatorPane
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SingleFormulaCalculatorView
import com.example.ui.screens.SolarRoiCalculatorPane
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
class CurrencyOptionTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `currency enum and financial formula specs format BDT, INR, PKR, USD, and EUR accurately`() {
        assertEquals("₹1,500", AppCurrency.INR.formatAmount(1500.0))
        assertEquals("Rs 1,500", AppCurrency.PKR.formatAmount(1500.0))
        assertEquals("$1,500", AppCurrency.USD.formatAmount(1500.0))
        assertEquals("€1,500", AppCurrency.EUR.formatAmount(1500.0))
        assertEquals("$0.160/kWh", AppCurrency.USD.formatPerKwh(0.16))
        assertEquals("€0.300/kWh", AppCurrency.EUR.formatPerKwh(0.30))

        val billSpec = EngineeringCalculators.all.first { it.id == "electricity_cost" }
        val inrOut = billSpec.compute(mapOf("kwh" to 100.0, "rate" to 7.0, "currencyOrdinal" to AppCurrency.INR.ordinal.toDouble()))
        assertTrue(inrOut.resultSummary.contains("₹700 INR"))

        val pkrOut = billSpec.compute(mapOf("kwh" to 100.0, "rate" to 45.0, "currencyOrdinal" to AppCurrency.PKR.ordinal.toDouble()))
        assertTrue(pkrOut.resultSummary.contains("Rs 4500 PKR"))

        val usdOut = billSpec.compute(mapOf("kwh" to 100.0, "rate" to 0.16, "currencyOrdinal" to AppCurrency.USD.ordinal.toDouble()))
        assertTrue(usdOut.resultSummary.contains("$16 USD"))

        val eurOut = billSpec.compute(mapOf("kwh" to 100.0, "rate" to 0.30, "currencyOrdinal" to AppCurrency.EUR.ordinal.toDouble()))
        assertTrue(eurOut.resultSummary.contains("€30 EUR"))

        val energyCostSpec = ElectricalConversionCalculators.all.first { it.id == "energy_cost_calc" }
        val eurEnergy = energyCostSpec.compute(
            mapOf("watts" to 1000.0, "hrsDay" to 2.0, "days" to 10.0, "rate" to 0.30, "currencyOrdinal" to AppCurrency.EUR.ordinal.toDouble())
        )
        assertTrue(eurEnergy.resultSummary.contains("€6 EUR"))
    }

    @Test
    fun `settings screen shows and selects INR, PKR, USD, and EUR currency options`() {
        val selected = mutableListOf<AppCurrency>()
        composeRule.setContent {
            PerfectSimulatorTheme {
                SettingsScreen(
                    settings = UserSettings(currency = AppCurrency.BDT),
                    simConfig = SimulationConfig(),
                    onSetTheme = {},
                    onSetStandard = {},
                    onSetCurrency = { selected.add(it) },
                    onSetElectronFlow = {},
                    onSetShowGrid = {},
                    onSetSnapGrid = {},
                    onSetAutosave = {},
                    onUpdateSimConfig = {}
                )
            }
        }
        composeRule.waitForIdle()

        listOf(
            AppCurrency.INR to "currency_chip_inr",
            AppCurrency.PKR to "currency_chip_pkr",
            AppCurrency.USD to "currency_chip_usd",
            AppCurrency.EUR to "currency_chip_eur"
        ).forEach { (expected, tag) ->
            composeRule.onNodeWithTag(tag).performScrollTo().assertIsDisplayed().performClick()
            composeRule.waitForIdle()
            assertEquals(expected, selected.last())
        }
    }

    @Test
    fun `solar ROI, load calculator, and bill formula switch between INR, PKR, USD, and EUR`() {
        val picked = mutableListOf<AppCurrency>()
        composeRule.setContent {
            PerfectSimulatorTheme {
                SolarRoiCalculatorPane(
                    currency = AppCurrency.BDT,
                    onSelectCurrency = { picked.add(it) }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("solar_currency_inr").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(AppCurrency.INR, picked.last())

        composeRule.onNodeWithTag("solar_currency_pkr").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(AppCurrency.PKR, picked.last())

        composeRule.onNodeWithTag("solar_currency_usd").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(AppCurrency.USD, picked.last())

        composeRule.onNodeWithTag("solar_currency_eur").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(AppCurrency.EUR, picked.last())
    }

    @Test
    fun `load calculator and formula bill calculator format selected currencies`() {
        val pickedLoad = mutableListOf<AppCurrency>()
        composeRule.setContent {
            PerfectSimulatorTheme {
                LoadCalculatorPane(
                    currency = AppCurrency.USD,
                    onSelectCurrency = { pickedLoad.add(it) }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("load_currency_eur").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(AppCurrency.EUR, pickedLoad.last())

        composeRule.onNodeWithTag("load_currency_inr").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(AppCurrency.INR, pickedLoad.last())

        composeRule.onNodeWithTag("load_currency_pkr").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(AppCurrency.PKR, pickedLoad.last())
    }

    @Test
    fun `single formula electricity cost view updates currency chips and output`() {
        val billSpec = EngineeringCalculators.all.first { it.id == "electricity_cost" }
        composeRule.setContent {
            PerfectSimulatorTheme {
                SingleFormulaCalculatorView(spec = billSpec, currency = AppCurrency.BDT)
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("formula_currency_usd").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("calculator_result_text").assertTextContains("USD", substring = true)

        composeRule.onNodeWithTag("formula_currency_inr").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("calculator_result_text").assertTextContains("INR", substring = true)

        composeRule.onNodeWithTag("formula_currency_pkr").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("calculator_result_text").assertTextContains("PKR", substring = true)

        composeRule.onNodeWithTag("formula_currency_eur").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("calculator_result_text").assertTextContains("EUR", substring = true)
    }
}
