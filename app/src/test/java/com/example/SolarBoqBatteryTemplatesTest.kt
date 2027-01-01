package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.example.domain.calculators.BoqCategory
import com.example.domain.calculators.SolarBoqEngine
import com.example.domain.model.AppCurrency
import com.example.domain.reference.BatteryBessCatalog
import com.example.domain.reference.DictionaryLabLinks
import com.example.domain.reference.ElectricalDictionary
import com.example.domain.reference.GlobalAppSearch
import com.example.domain.registry.ComponentLibraryRegistry
import com.example.domain.registry.PanelsAndBatteryTemplates
import com.example.simulation.CircuitSimulationEngine
import com.example.simulation.ConnectivityEngine
import com.example.simulation.SimulationConfig
import com.example.simulation.SimulationMode
import com.example.ui.canvas.WireCrossoverHelper
import com.example.ui.screens.BatteryBessCatalogLabPane
import com.example.ui.screens.CalculatorsScreen
import com.example.ui.screens.SolarBoqLabPane
import com.example.ui.screens.SolarRoiCalculatorPane
import com.example.ui.theme.PerfectSimulatorTheme
import kotlin.math.abs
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
class SolarBoqBatteryTemplatesTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun solarBoqEngine_computesCategoriesDiscountMarginVatShadeAndPayback() {
        val baseItems = SolarBoqEngine.generateDefaultItems(
            systemKw = 10.0,
            panelWatts = 580.0,
            batteryKwh = 0.0,
            includeNetMeter = true,
            currency = AppCurrency.BDT
        )
        assertTrue(baseItems.any { it.category == BoqCategory.EQUIPMENT })
        assertTrue(baseItems.any { it.category == BoqCategory.BOS })
        assertTrue(baseItems.any { it.category == BoqCategory.SERVICES })
        assertFalse(baseItems.any { it.id == "battery_bank" })

        val withBattery = SolarBoqEngine.generateDefaultItems(
            systemKw = 10.0,
            panelWatts = 580.0,
            batteryKwh = 10.24,
            batteryModel = "Deye SE-G5.1 Pro-B",
            includeNetMeter = true,
            currency = AppCurrency.BDT
        )
        assertTrue(withBattery.any { it.id == "battery_bank" && it.quantity == 2.0 })

        val clean = SolarBoqEngine.calculate(
            items = baseItems,
            systemKw = 10.0,
            discountPct = 5.0,
            marginPct = 10.0,
            vatPct = 5.0,
            peakSunHours = 4.8,
            shadeLossPct = 0.0,
            tariffPerKwh = 11.5
        )
        val expectedBase = clean.equipmentSubtotal + clean.bosSubtotal + clean.servicesSubtotal
        assertEquals(expectedBase, clean.baseSubtotal, 0.01)
        assertEquals(expectedBase * 0.05, clean.discountAmount, 0.01)
        val afterDisc = expectedBase - clean.discountAmount
        assertEquals(afterDisc * 0.10, clean.marginAmount, 0.01)
        val taxable = afterDisc + clean.marginAmount
        assertEquals(taxable * 0.05, clean.vatAmount, 0.01)
        assertEquals(taxable + clean.vatAmount, clean.grandTotal, 0.01)
        assertEquals(clean.grandTotal / 10_000.0, clean.costPerWp, 0.001)
        assertTrue(clean.estSimplePaybackYr > 0.0)

        val shaded = SolarBoqEngine.calculate(
            items = baseItems,
            systemKw = 10.0,
            peakSunHours = 4.8,
            shadeLossPct = 12.0,
            tariffPerKwh = 11.5
        )
        assertTrue(shaded.estAnnualYieldKwh < clean.estAnnualYieldKwh)
        assertEquals(clean.estAnnualYieldKwh * 0.88, shaded.estAnnualYieldKwh, 0.5)
    }

    @Test
    fun batteryBessCatalog_hasAllBrandsAndComputesBackupRuntime() {
        assertEquals(10, BatteryBessCatalog.brands.size)
        assertEquals(13, BatteryBessCatalog.entries.size)
        BatteryBessCatalog.brands.forEach { brand ->
            assertTrue("Missing brand $brand", BatteryBessCatalog.entries.any { it.brand == brand })
        }
        BatteryBessCatalog.entries.forEach { b ->
            val expectedUsable = b.energyKwh * (b.usableDodPct / 100.0)
            assertEquals("${b.id} usable kWh", expectedUsable, b.usableKwh, 0.01)
            assertTrue("${b.id} cycleLife", b.cycleLife >= 1000)
        }

        val pylon = BatteryBessCatalog.entries.first { it.id == "pylon_us5000" }
        val okRes = BatteryBessCatalog.computeBackupRuntime(pylon, unitCount = 2, loadKw = 2.0, inverterEffPct = 93.0)
        assertTrue(okRes.peakLoadOk)
        assertTrue(okRes.runtimeHours > 3.5)
        assertEquals(pylon.energyKwh * 2.0, okRes.totalEnergyKwh, 0.01)

        val overRes = BatteryBessCatalog.computeBackupRuntime(pylon, unitCount = 1, loadKw = 8.0, inverterEffPct = 93.0)
        assertFalse(overRes.peakLoadOk)
    }

    @Test
    fun searchAndDictionaryLinks_resolveSolarBoqAndBatteryCatalog() {
        assertTrue(GlobalAppSearch.search("BOQ", limitPerKind = 6).any { it.payloadId == "solar_boq_lab" })
        assertTrue(GlobalAppSearch.search("Proposal", limitPerKind = 6).any { it.payloadId == "solar_boq_lab" })
        listOf("Battery", "Pylontech", "LUNA").forEach { kw ->
            assertTrue("Expected $kw -> battery_bess_catalog_lab", GlobalAppSearch.search(kw, limitPerKind = 6).any { it.payloadId == "battery_bess_catalog_lab" })
        }

        val boqEntry = ElectricalDictionary.entries.firstOrNull { it.id == "solar_boq_epc" }
        val batEntry = ElectricalDictionary.entries.firstOrNull { it.id == "battery_cycle_life" }
        assertNotNull(boqEntry)
        assertNotNull(batEntry)
        assertEquals("calc:solar_boq_lab", DictionaryLabLinks.findLabForEntry(boqEntry!!)?.toolKey)
        assertEquals("calc:battery_bess_catalog_lab", DictionaryLabLinks.findLabForEntry(batEntry!!)?.toolKey)
    }

    @Test
    fun newSolarTemplates_areOrthogonalDrcCleanAndConverge() {
        val targetIds = setOf("tpl_bd_net_metering_3ph", "tpl_hybrid_solar_lfp_backup")
        val templates = PanelsAndBatteryTemplates.all().filter { it.id in targetIds }
        assertEquals(2, templates.size)

        templates.forEach { tpl ->
            tpl.components.forEach { comp ->
                assertNotNull("${tpl.id}: unknown typeId ${comp.typeId}", ComponentLibraryRegistry.findByTypeId(comp.typeId))
            }
            tpl.wires.forEach { w ->
                val c1 = tpl.components.first { it.instanceId == w.startComponentId }
                val c2 = tpl.components.first { it.instanceId == w.endComponentId }
                val spec1 = ComponentLibraryRegistry.findByTypeId(c1.typeId)!!
                val spec2 = ComponentLibraryRegistry.findByTypeId(c2.typeId)!!
                assertTrue("${tpl.id}: invalid startPin ${w.startPinId} on ${c1.typeId}", spec1.pins.any { it.id == w.startPinId })
                assertTrue("${tpl.id}: invalid endPin ${w.endPinId} on ${c2.typeId}", spec2.pins.any { it.id == w.endPinId })

                val poly = WireCrossoverHelper.buildWirePolyline(w, tpl.components)
                for (i in 0 until poly.size - 1) {
                    val dx = abs(poly[i + 1].x - poly[i].x)
                    val dy = abs(poly[i + 1].y - poly[i].y)
                    assertFalse(
                        "${tpl.id}: diagonal wire ${w.id}[$i] (${poly[i]} -> ${poly[i + 1]})",
                        dx > 0.05f && dy > 0.05f
                    )
                }
            }
            val netlist = ConnectivityEngine.compile(tpl)
            assertTrue("${tpl.id}: compile failed", netlist.nodeCount > 0 && netlist.hasGround)
            assertTrue("${tpl.id}: DRC issues ${netlist.drcIssues}", netlist.drcIssues.isEmpty())

            val sim = CircuitSimulationEngine.simulate(
                tpl,
                SimulationConfig(mode = SimulationMode.TRANSIENT, durationSec = 0.04, timeStepSec = 0.0005)
            )
            assertTrue("${tpl.id}: simulation did not converge (${sim.solverLogs})", sim.converged)
            assertTrue("${tpl.id}: sim DRC issues ${sim.drcIssues}", sim.drcIssues.isEmpty())
        }
    }

    @Test
    fun solarBoqLabPane_appliesPrefillAddsItemRegeneratesAndHandsOff() {
        var handoffTarget: String? = null
        var handoffPrefill: Map<String, String> = emptyMap()

        composeTestRule.setContent {
            PerfectSimulatorTheme {
                SolarBoqLabPane(
                    initialPrefill = mapOf(
                        "arrayKw" to "15",
                        "city" to "Chattogram",
                        "psh" to "4.9",
                        "shadeLossPct" to "3.5",
                        "batteryKwh" to "10.2"
                    ),
                    onHandoffToLab = { target, prefill ->
                        handoffTarget = target
                        handoffPrefill = prefill
                    }
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("solar_boq_lab_pane").assertIsDisplayed()
        composeTestRule.onNodeWithTag("boq_summary_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("boq_item_battery_bank").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("boq_regenerate_btn").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("boq_handoff_roi_btn").performScrollTo().performClick()
        assertEquals("solar_roi_lab", handoffTarget)
        assertEquals("15", handoffPrefill["arrayKw"])
        assertEquals("4.9", handoffPrefill["psh"])
        assertEquals("3.5", handoffPrefill["shadeLossPct"])
        assertNotNull(handoffPrefill["installCost"])

        composeTestRule.onNodeWithTag("boq_add_item_btn").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("boq_custom_title_input").performScrollTo().performTextInput("DC Surge Arrester")
        composeTestRule.onNodeWithTag("boq_add_confirm_btn").performScrollTo().performClick()
        composeTestRule.waitForIdle()
    }

    @Test
    fun batteryBessCatalogLabPane_filtersSwitchesToRuntimeAndSendsToBoq() {
        var handoffTarget: String? = null
        var handoffPrefill: Map<String, String> = emptyMap()

        composeTestRule.setContent {
            PerfectSimulatorTheme {
                BatteryBessCatalogLabPane(
                    onHandoffToLab = { target, prefill ->
                        handoffTarget = target
                        handoffPrefill = prefill
                    }
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("battery_bess_catalog_pane").assertIsDisplayed()
        composeTestRule.onNodeWithTag("bat_search_input").performTextInput("LUNA")
        composeTestRule.onNodeWithTag("bat_card_huawei_luna_15").assertIsDisplayed()

        composeTestRule.onNodeWithTag("bat_tab_runtime_calc").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("bat_runtime_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("bat_send_boq_btn").performScrollTo().performClick()

        assertEquals("solar_boq_lab", handoffTarget)
        assertNotNull(handoffPrefill["batteryKwh"])
        assertNotNull(handoffPrefill["batteryModel"])
    }

    @Test
    fun solarRoiCalculatorPane_showsHandoffBannerAndOpensBoq() {
        var handoffTarget: String? = null
        var handoffPrefill: Map<String, String> = emptyMap()

        composeTestRule.setContent {
            PerfectSimulatorTheme {
                SolarRoiCalculatorPane(
                    initialPrefill = mapOf(
                        "arrayKw" to "12",
                        "city" to "Sylhet",
                        "psh" to "4.5",
                        "shadeLossPct" to "5.0"
                    ),
                    onHandoffToLab = { target, prefill ->
                        handoffTarget = target
                        handoffPrefill = prefill
                    }
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("solar_roi_handoff_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("solar_roi_open_boq_btn").performScrollTo().performClick()

        assertEquals("solar_boq_lab", handoffTarget)
        assertEquals("12", handoffPrefill["arrayKw"])
        assertEquals("4.5", handoffPrefill["psh"])
        assertEquals("5.0", handoffPrefill["shadeLossPct"])
        assertEquals("Sylhet", handoffPrefill["city"])
    }

    @Test
    fun calculatorsScreen_opensSolarBoqAndBatteryCatalogViaInitialToolId() {
        composeTestRule.setContent {
            PerfectSimulatorTheme {
                CalculatorsScreen(initialToolId = "solar_boq_lab")
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("solar_boq_lab_pane").assertIsDisplayed()
    }

    @Test
    fun calculatorsScreen_opensBatteryBessCatalogViaInitialToolId() {
        composeTestRule.setContent {
            PerfectSimulatorTheme {
                CalculatorsScreen(initialToolId = "battery_bess_catalog_lab")
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("battery_bess_catalog_pane").assertIsDisplayed()
    }
}
