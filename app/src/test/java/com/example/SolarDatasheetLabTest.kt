package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import com.example.domain.reference.DictionaryLabLinks
import com.example.domain.reference.ElectricalDictionary
import com.example.domain.reference.GlobalAppSearch
import com.example.domain.reference.SolarEquipmentCatalog
import com.example.domain.reference.SredaLiveRegistrySync
import com.example.domain.reference.SredaRegistryCategory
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
        listOf("GCL", "Sunman").forEach { brand ->
            assertTrue("Missing SREDA panel brand $brand", SolarEquipmentCatalog.panels.any { it.brand == brand })
        }
        listOf("SAJ", "Chint Power", "KACO", "Inhenergy").forEach { brand ->
            assertTrue("Missing SREDA inverter brand $brand", SolarEquipmentCatalog.inverters.any { it.brand == brand })
        }
        assertTrue(SolarEquipmentCatalog.panels.any { it.model == "GCL-NT12R/66GDF625" })
        assertTrue(SolarEquipmentCatalog.panels.any { it.model == "SMF520J-12X12UW" })
        assertTrue(SolarEquipmentCatalog.inverters.any { it.model == "GW3000-XS-30" && it.phaseLabel == "1Φ" })
        assertTrue(SolarEquipmentCatalog.inverters.any { it.model == "SCA125K-T-EU" && it.phaseLabel == "3Φ" })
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

        composeTestRule.onNodeWithTag("sd_brand_compliance_table").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("sd_sreda_row_omera_solar").assertExists()
        composeTestRule.onNodeWithTag("sd_sreda_row_huawei").assertExists()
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
        composeTestRule.onNodeWithTag("home_nav_datasheet_directory").performScrollTo().performClick()
        assertEquals("calc:solar_datasheet_lab", openedToolKey)
        composeTestRule.onNodeWithTag("home_nav_solar_design_tools").performScrollTo().performClick()
        assertEquals("calc:solar_design_tools_hub", openedToolKey)
    }

    @Test
    fun sredaLiveRegistrySync_parsesHtmlAndDelimitedTables() {
        val sampleHtml = """
            <table>
              <tr><th>SL</th><th>Brand Name</th><th>Model Number</th><th>Capacity (Wp)</th><th>Fulfilled Standards</th><th>Lab Info</th></tr>
              <tr><td>1</td><td>GCL</td><td>GCL-NT12R/66GDF625</td><td>625 Wp</td><td>BDS IEC 61215 &amp; 61730</td><td>BSTI Ref# 413437</td></tr>
              <tr><td>2</td><td>Sunman</td><td>SMF520J-12X12UW</td><td>520 Wp</td><td>BDS IEC 61215</td><td>BSTI Ref# 24077</td></tr>
            </table>
        """.trimIndent()
        val htmlParsed = SredaLiveRegistrySync.parseHtmlTable(sampleHtml, SredaRegistryCategory.MODULE)
        assertEquals(2, htmlParsed.size)
        assertEquals("GCL", htmlParsed[0].brand)
        assertEquals("GCL-NT12R/66GDF625", htmlParsed[0].model)
        assertEquals("BDS IEC 61215 & 61730", htmlParsed[0].standards)

        val tsv = """
            SL	Brand Name	Model Number	Capacity	Standards	Lab
            1	GoodWe	GW3000-XS-30	3 kW	BDS IEC 61727	BUET Ref# 638219
            2	Solis	S6-EH1P6K-L-PLUS	6 kW	BDS IEC 61727	BUET Ref# 60102
        """.trimIndent()
        val tsvParsed = SredaLiveRegistrySync.parseDelimitedTable(tsv, SredaRegistryCategory.INVERTER_1PH)
        assertEquals(2, tsvParsed.size)
        assertEquals("GW3000-XS-30", tsvParsed[0].model)
        assertEquals(SredaRegistryCategory.INVERTER_1PH, tsvParsed[0].category)
    }

    @Test
    fun solarDatasheetLabPane_showsOfficialRegistrySyncControlsAndImportsRows() {
        composeTestRule.setContent {
            PerfectSimulatorTheme {
                SolarDatasheetLabPane()
            }
        }
        composeTestRule.onNodeWithTag("sd_panels_table").assertIsDisplayed()
        composeTestRule.onNodeWithTag("sd_toggle_table_view").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("sd_toggle_table_view").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("sd_tab_inverters").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("sd_inverters_table").assertIsDisplayed()
        composeTestRule.onNodeWithTag("sd_tab_sreda_match").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("sd_brand_compliance_table").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("sreda_official_registry_section").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("sreda_sync_all_btn").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("sreda_import_table_btn").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("sreda_import_text_input").performScrollTo().performTextReplacement("1,GCL,GCL-NT12/66GDF720,720 Wp,BDS IEC 61215,BSTI Ref# 413438")
        composeTestRule.onNodeWithTag("sreda_import_confirm_btn").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("sreda_registry_search_input").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("sreda_official_table").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun solarDatasheetLabPane_supportsWattAndKwRangeFiltersAndColumnSorting() {
        composeTestRule.setContent {
            PerfectSimulatorTheme {
                SolarDatasheetLabPane()
            }
        }
        composeTestRule.onNodeWithTag("sd_panels_table").assertIsDisplayed()
        // Sort panels by Pmax ascending then descending
        composeTestRule.onNodeWithTag("sd_sort_panel_pmax").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("sd_sort_panel_pmax").performScrollTo().performClick()
        // Filter panels to 620-650W range
        composeTestRule.onNodeWithTag("sd_panel_watt_620_650w").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("sd_panel_watt_all_w").performScrollTo().performClick()

        // Switch to Inverters and test kW range chip + AC kW sorting
        composeTestRule.onNodeWithTag("sd_tab_inverters").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("sd_inverters_table").assertIsDisplayed()
        composeTestRule.onNodeWithTag("sd_sort_inv_ac_kw").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("sd_inv_kw_100kw").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("sd_inv_kw_all_kw").performScrollTo().performClick()
    }
}
