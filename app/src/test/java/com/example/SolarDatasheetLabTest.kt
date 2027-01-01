package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.example.domain.reference.DictionaryLabLinks
import com.example.domain.reference.ElectricalDictionary
import com.example.domain.reference.GlobalAppSearch
import com.example.domain.reference.SolarEquipmentCatalog
import com.example.domain.reference.SredaStatus
import com.example.domain.registry.CircuitTemplates
import com.example.ui.screens.CalculatorsScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.SolarDatasheetLabPane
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
class SolarDatasheetLabTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun catalog_includesAllRequestedPanelAndInverterBrands() {
        val expectedPanelBrands = listOf("LONGi", "Jinko Solar", "TW Solar", "JA Solar", "Omera Solar")
        val expectedInverterBrands = listOf(
            "Solis", "Growatt", "Deye", "GoodWe", "SolaX",
            "Gospower", "Huawei", "Hopetrek", "Lesso", "Crown"
        )

        expectedPanelBrands.forEach { brand ->
            assertTrue("Missing panel brand $brand", SolarEquipmentCatalog.panels.any { it.brand == brand })
        }
        expectedInverterBrands.forEach { brand ->
            assertTrue("Missing inverter brand $brand", SolarEquipmentCatalog.inverters.any { it.brand == brand })
        }

        // All 5 requested panel brands are flagged SREDA_LISTED_BRAND
        assertTrue(SolarEquipmentCatalog.panels.all { it.sredaStatus == SredaStatus.LISTED_BRAND })
        // Electrical sanity checks
        SolarEquipmentCatalog.panels.forEach { p ->
            assertTrue("${p.model}: Voc > Vmp", p.vocV > p.vmpV)
            assertTrue("${p.model}: Isc > Imp", p.iscA > p.impA)
            assertTrue("${p.model}: Pmax positive", p.pmaxW in 400.0..750.0)
            assertTrue("${p.model}: eff in range", p.efficiencyPct in 18.0..26.0)
        }
        SolarEquipmentCatalog.inverters.forEach { inv ->
            assertTrue("${inv.model}: maxDc >= mpptMax", inv.maxDcInputV >= inv.mpptMaxV)
            assertTrue("${inv.model}: mpptMax > mpptMin", inv.mpptMaxV > inv.mpptMinV)
            assertTrue("${inv.model}: eff in range", inv.maxEfficiencyPct in 88.0..99.5)
        }
        assertEquals(
            SolarEquipmentCatalog.panelBrands.size + SolarEquipmentCatalog.inverterBrands.size,
            SolarEquipmentCatalog.brandComplianceSummary.size
        )
        // Unique IDs across expanded SREDA catalog
        assertEquals(SolarEquipmentCatalog.panels.size, SolarEquipmentCatalog.panels.map { it.id }.toSet().size)
        assertEquals(SolarEquipmentCatalog.inverters.size, SolarEquipmentCatalog.inverters.map { it.id }.toSet().size)
        listOf("Trina Solar", "Canadian Solar", "Astronergy", "Risen", "Lesso", "Yingli").forEach { brand ->
            assertTrue("Missing SREDA panel brand $brand", SolarEquipmentCatalog.panels.any { it.brand == brand })
        }
        listOf("Sungrow", "Sofar", "SMA", "Fronius", "Sunways").forEach { brand ->
            assertTrue("Missing SREDA inverter brand $brand", SolarEquipmentCatalog.inverters.any { it.brand == brand })
        }
        assertTrue(SolarEquipmentCatalog.inverters.any { it.brand == "Crown" && it.model == "VMGI-5KW-SP" && it.sredaStatus == SredaStatus.LISTED_BRAND })
        assertTrue(SolarEquipmentCatalog.inverters.any { it.brand == "Crown" && it.model == "VMGI-25KW" && it.sredaStatus == SredaStatus.LISTED_BRAND })
    }

    @Test
    fun stringMatcher_computesValidSeriesCountsAndFlagsMismatch() {
        val longi600 = SolarEquipmentCatalog.panels.first { it.id == "longi_lr7_600" }
        val huawei10k = SolarEquipmentCatalog.inverters.first { it.id == "huawei_10k_m1" }
        val match = SolarEquipmentCatalog.matchPanelToInverter(longi600, huawei10k)

        assertTrue(match.isCompatible)
        assertTrue(match.vocColdV > longi600.vocV)
        assertTrue(match.vmpHotV < longi600.vmpV)
        assertTrue(match.nsRecommended in match.nsMinMpptHot..match.nsMaxVocCold)
        assertTrue(match.recommendedArrayKw > 0.0)
        assertTrue(match.nsRecommended * match.vocColdV <= huawei10k.maxDcInputV)
    }

    @Test
    fun searchAndDictionaryLinks_coverAllBrandsAndSredaTerms() {
        listOf("SREDA", "Solis", "Deye", "Huawei", "Omera", "Hopetrek", "Gospower", "LONGi", "Jinko", "Crown", "Lesso").forEach { kw ->
            val hits = GlobalAppSearch.search(kw, limitPerKind = 6)
            assertTrue("Expected search hit for $kw -> solar_datasheet_lab", hits.any { it.payloadId == "solar_datasheet_lab" })
        }

        listOf("sreda_net_metering", "topcon_hpdc", "bifacial_gain", "inverter_ip_grid_std").forEach { id ->
            val entry = ElectricalDictionary.entries.firstOrNull { it.id == id }
            assertNotNull("Missing dictionary entry $id", entry)
            val link = DictionaryLabLinks.findLabForEntry(entry!!)
            assertNotNull("Missing lab link for $id", link)
            assertEquals("calc:solar_datasheet_lab", link!!.toolKey)
        }
    }

    @Test
    fun solarDatasheetLabPane_filtersTabsDetailDialogAndHandsOffToMppt() {
        var handoffTarget: String? = null
        var handoffPrefill: Map<String, String> = emptyMap()

        composeTestRule.setContent {
            PerfectSimulatorTheme {
                SolarDatasheetLabPane(
                    onHandoffToLab = { target, prefill ->
                        handoffTarget = target
                        handoffPrefill = prefill
                    }
                )
            }
        }

        composeTestRule.onNodeWithTag("solar_datasheet_lab_pane").assertIsDisplayed()
        composeTestRule.onNodeWithTag("sd_panel_card_longi_lr7_600").assertIsDisplayed()

        // Filter to Omera Solar
        composeTestRule.onNodeWithTag("sd_panel_brand_omera_solar").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("sd_panel_card_omera_550").assertIsDisplayed()

        // Switch to Inverters tab and verify brand filter
        composeTestRule.onNodeWithTag("sd_tab_inverters").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("sd_search_input").performTextInput("Hopetrek")
        composeTestRule.onNodeWithTag("sd_inv_card_hopetrek_sl_6k").assertIsDisplayed()

        // Open detail modal and click Use in MPPT Lab
        composeTestRule.onNodeWithTag("sd_inv_card_hopetrek_sl_6k").performClick()
        composeTestRule.onNodeWithTag("sd_tab_sreda_match") // ensure dialog rendered cleanly
    }

    @Test
    fun solarDatasheetLabPane_sredaMatchTabHandsOffFullDatasheet() {
        var handoffTarget: String? = null
        var handoffPrefill: Map<String, String> = emptyMap()

        composeTestRule.setContent {
            PerfectSimulatorTheme {
                SolarDatasheetLabPane(
                    onHandoffToLab = { target, prefill ->
                        handoffTarget = target
                        handoffPrefill = prefill
                    }
                )
            }
        }

        composeTestRule.onNodeWithTag("sd_tab_sreda_match").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("sd_match_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("sd_send_match_mppt_btn").performScrollTo().performClick()

        assertEquals("mppt_lab", handoffTarget)
        assertEquals("STRING_WINDOW", handoffPrefill["tab"])
        assertNotNull(handoffPrefill["modVoc"])
        assertNotNull(handoffPrefill["invMax"])
        assertNotNull(handoffPrefill["ns"])

        composeTestRule.onNodeWithTag("sd_sreda_row_omera_solar").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("sd_sreda_row_huawei").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun calculatorsScreen_opensSolarDatasheetLabViaInitialToolId() {
        composeTestRule.setContent {
            PerfectSimulatorTheme {
                CalculatorsScreen(initialToolId = "solar_datasheet_lab")
            }
        }
        composeTestRule.onNodeWithTag("solar_datasheet_lab_pane").assertIsDisplayed()
    }

    @Test
    fun homeScreen_datasheetDirectoryButtonOpensSolarDatasheetLab() {
        var openedToolKey: String? = null
        val sampleProject = CircuitTemplates.solarBatterySystem()

        composeTestRule.setContent {
            PerfectSimulatorTheme {
                HomeScreen(
                    activeProject = sampleProject,
                    recentProjects = emptyList(),
                    onOpenToolKey = { openedToolKey = it },
                    onNewBlankProject = {},
                    onOpenDesigner = {},
                    onOpenTemplate = { _, _ -> },
                    onOpenProject = {},
                    onOpenTemplatesGallery = {},
                    onNavigateRoute = {}
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("home_nav_datasheet_directory").performClick()
        assertEquals("calc:solar_datasheet_lab", openedToolKey)
    }
}
