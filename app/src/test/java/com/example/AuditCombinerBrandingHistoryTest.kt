package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.data.storage.AuditCheckItem
import com.example.data.storage.AuditCheckStatus
import com.example.data.storage.CompanyBrandingProfile
import com.example.data.storage.CompanyBrandingStore
import com.example.data.storage.LocalReportHistoryStore
import com.example.data.storage.SavedProposalRecord
import com.example.data.storage.SavedSiteAuditRecord
import com.example.data.storage.StringTestRow
import com.example.domain.calculators.BoqCategory
import com.example.domain.calculators.BoqLineItem
import com.example.domain.calculators.DcCombinerSpdEngine
import com.example.domain.calculators.DcCombinerSpdInput
import com.example.domain.reference.DictionaryLabLinks
import com.example.domain.reference.ElectricalDictionary
import com.example.domain.reference.GlobalAppSearch
import com.example.ui.screens.CalculatorsScreen
import com.example.ui.screens.DcCombinerSpdLabPane
import com.example.ui.screens.SolarAuditLabPane
import com.example.ui.screens.SolarBoqLabPane
import com.example.ui.theme.PerfectSimulatorTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi")
class AuditCombinerBrandingHistoryTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun dcCombinerSpdEngine_sizesFuseIsolatorCableSpdAndEarthPits() {
        val base = DcCombinerSpdEngine.calculate(
            DcCombinerSpdInput(
                modulesPerString = 18,
                parallelStrings = 4,
                panelVocV = 51.8,
                panelIscA = 14.1,
                betaVocPctPerC = -0.25,
                minTempC = 5.0,
                isCopper = true,
                externalLpsPresent = false,
                soilResistivityOhmM = 100.0,
                rodLengthM = 3.0,
                targetEarthOhm = 5.0
            )
        )
        assertTrue(base.vocColdStringV > base.vocStcStringV)
        assertEquals(1000, base.dcBusClassV)
        assertTrue(base.gpvFuseRatingA >= base.gpvFuseMinA)
        assertEquals(25, base.gpvFuseRatingA) // 1.56 * 14.1 = 21.996 -> 25 A
        assertTrue(base.dcIsolatorRatingA >= 1.25 * 4 * 14.1)
        assertEquals("Type II (T2)", base.dcSpdType)
        assertTrue(base.dcSpdUcV >= 1000)
        assertTrue(base.recommendedEarthPits >= 2)
        assertTrue(base.combinedEarthOhm <= 5.0)

        val lpsAl = DcCombinerSpdEngine.calculate(
            DcCombinerSpdInput(
                modulesPerString = 22,
                parallelStrings = 6,
                panelVocV = 52.0,
                panelIscA = 14.5,
                isCopper = false,
                externalLpsPresent = true,
                soilResistivityOhmM = 250.0,
                targetEarthOhm = 2.0
            )
        )
        assertEquals(1500, lpsAl.dcBusClassV)
        assertEquals("Type I+II (T1+T2)", lpsAl.dcSpdType)
        assertTrue(lpsAl.warnings.any { it.contains("Type I+II") })
        assertTrue(lpsAl.recommendedEarthPits > base.recommendedEarthPits)
    }

    @Test
    fun localReportHistoryStore_andCompanyBranding_roundTripSafely() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()

        // Company branding
        val savedBrand = CompanyBrandingStore.save(
            ctx,
            CompanyBrandingProfile(
                companyName = "Bengal Solar EPC",
                tagline = "SREDA Enlisted Rooftop EPC",
                phone = "+880 1700 000000",
                email = "info@bengalsolar.example",
                address = "Banani, Dhaka",
                licenseNo = "SREDA-2026-01"
            )
        ).getOrThrow()
        val loadedBrand = CompanyBrandingStore.load(ctx)
        assertEquals(savedBrand.companyName, loadedBrand.companyName)
        assertTrue(loadedBrand.contactLine().contains("SREDA-2026-01"))

        // BOQ Proposal history
        val proposal = SavedProposalRecord(
            id = "prop_test_1",
            clientName = "Padma Textiles",
            siteLocation = "Gazipur, Bangladesh",
            systemKw = 50.0,
            currencyCode = "BDT",
            grandTotal = 2_850_000.0,
            items = listOf(
                BoqLineItem("pv", "PV Modules", "580W TOPCon", BoqCategory.EQUIPMENT, "pcs", 86.0, 15000.0)
            )
        )
        val afterSaveProp = LocalReportHistoryStore.saveProposal(ctx, proposal)
        assertTrue(afterSaveProp.any { it.id == "prop_test_1" && it.items.size == 1 })
        val afterDelProp = LocalReportHistoryStore.deleteProposal(ctx, "prop_test_1")
        assertTrue(afterDelProp.none { it.id == "prop_test_1" })

        // Site Audit history
        val audit = SavedSiteAuditRecord(
            id = "aud_test_1",
            clientName = "Meghna Cold Storage",
            siteAddress = "Narayanganj",
            utilityName = "DPDC",
            earthPitOhm = 1.6,
            checklist = listOf(AuditCheckItem("c1", "Structure", "Roof check", AuditCheckStatus.PASS)),
            strings = listOf(StringTestRow("s1", "STR-1", 620.0, 512.0, 14.0, 13.1, 190.0, true))
        )
        val afterSaveAud = LocalReportHistoryStore.saveAudit(ctx, audit)
        assertTrue(afterSaveAud.any { it.id == "aud_test_1" && it.strings.size == 1 })
        val afterDelAud = LocalReportHistoryStore.deleteAudit(ctx, "aud_test_1")
        assertTrue(afterDelAud.none { it.id == "aud_test_1" })
    }

    @Test
    fun searchAndDictionaryLinks_includeAuditAndDcCombinerLabs() {
        val auditHits = GlobalAppSearch.search("Commissioning", limitPerKind = 6)
        assertTrue(auditHits.any { it.payloadId == "solar_audit_lab" })

        val combHits = GlobalAppSearch.search("gPV", limitPerKind = 6)
        assertTrue(combHits.any { it.payloadId == "dc_combiner_spd_lab" })

        val fuseEntry = ElectricalDictionary.entries.first { it.id == "gpv_string_fuse" }
        assertEquals("calc:dc_combiner_spd_lab", DictionaryLabLinks.findLabForEntry(fuseEntry)?.toolKey)

        val commEntry = ElectricalDictionary.entries.first { it.id == "commissioning_ir_test" }
        assertEquals("calc:solar_audit_lab", DictionaryLabLinks.findLabForEntry(commEntry)?.toolKey)
    }

    @Test
    fun solarAuditLabPane_logsFlaggedStringAndSavesToHistory() {
        composeTestRule.setContent {
            PerfectSimulatorTheme {
                SolarAuditLabPane()
            }
        }
        composeTestRule.onNodeWithTag("solar_audit_lab_pane").assertIsDisplayed()
        composeTestRule.onNodeWithTag("audit_tab_comm").performClick()
        composeTestRule.onNodeWithTag("audit_add_string_btn").performClick()
        composeTestRule.onNodeWithTag("audit_new_str_voc").performTextClearance()
        composeTestRule.onNodeWithTag("audit_new_str_voc").performTextInput("420")
        composeTestRule.onNodeWithTag("audit_confirm_add_str_btn").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("audit_string_warning_card").assertIsDisplayed()

        composeTestRule.onNodeWithTag("audit_save_history_btn").performClick()
        composeTestRule.onNodeWithTag("audit_tab_history").performClick()
        composeTestRule.onNodeWithText("Green Roof Enterprise").assertIsDisplayed()
    }

    @Test
    fun dcCombinerSpdLabPane_andSolarBoqHistory_workEndToEnd() {
        var handoffTarget = ""
        composeTestRule.setContent {
            PerfectSimulatorTheme {
                DcCombinerSpdLabPane(onHandoffToLab = { t, _ -> handoffTarget = t })
            }
        }
        composeTestRule.onNodeWithTag("dc_comb_summary_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("dc_comb_al_chip").performClick()
        composeTestRule.onNodeWithTag("dc_comb_lps_chip").performClick()
        composeTestRule.onNodeWithTag("dc_comb_warnings_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("dc_comb_handoff_boq_btn").performScrollTo().performClick()
        assertEquals("solar_boq_lab", handoffTarget)
    }

    @Test
    fun solarBoqLabPane_savesProposalToLocalHistory() {
        composeTestRule.setContent {
            PerfectSimulatorTheme {
                SolarBoqLabPane()
            }
        }
        composeTestRule.onNodeWithTag("boq_save_history_btn").performClick()
        composeTestRule.onNodeWithTag("boq_toggle_history_btn").performClick()
        composeTestRule.onNodeWithText("Saved Proposal History").assertIsDisplayed()
    }

    @Test
    fun calculatorsScreen_opensAuditAndDcCombinerLabs() {
        composeTestRule.setContent {
            PerfectSimulatorTheme {
                CalculatorsScreen(initialToolId = "solar_audit_lab")
            }
        }
        composeTestRule.onNodeWithTag("solar_audit_lab_pane").assertIsDisplayed()
    }

    @Test
    fun calculatorsScreen_opensDcCombinerLab() {
        composeTestRule.setContent {
            PerfectSimulatorTheme {
                CalculatorsScreen(initialToolId = "dc_combiner_spd_lab")
            }
        }
        composeTestRule.onNodeWithTag("dc_combiner_spd_lab_pane").assertIsDisplayed()
    }
}
