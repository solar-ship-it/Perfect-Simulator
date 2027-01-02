package com.example

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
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
import com.example.data.storage.AuditVerdict
import com.example.data.storage.ClientJobFolder
import com.example.data.storage.ClientJobStore
import com.example.data.storage.CompanyBrandingProfile
import com.example.data.storage.CompanyBrandingStore
import com.example.data.storage.LocalReportHistoryStore
import com.example.data.storage.RccLayoutPdfExporter
import com.example.data.storage.ProjectMarkupItem
import com.example.data.storage.ProjectReviewSession
import com.example.data.storage.ReviewMarkupPdfExporter
import com.example.data.storage.SavedSiteAuditRecord
import com.example.data.storage.SiteAuditPdfExporter
import com.example.data.storage.SolarBoqPdfExporter
import com.example.data.storage.SolarProposalMeta
import com.example.data.storage.StringTestRow
import com.example.domain.calculators.BoqCategory
import com.example.domain.calculators.BoqLineItem
import com.example.domain.calculators.RccLayoutInput
import com.example.domain.calculators.RccSolarLayoutEngine
import com.example.domain.calculators.SolarBoqEngine
import com.example.domain.model.AppCurrency
import com.example.domain.reference.SolarEquipmentCatalog
import com.example.ui.screens.CompanyBrandingCard
import com.example.ui.screens.DcCombinerSpdLabPane
import com.example.ui.screens.MpptLabPane
import com.example.ui.screens.RccSolarLayoutPane
import com.example.ui.screens.SolarAuditLabPane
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
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi", shadows = [TestShadowPdfDocument::class])
class BrandingHandoffAuditScoreTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun brandingStore_persistsWatermarkAndFooter_andExportsAllPdfsWithBranding() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val logoBmp = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
        val saved = CompanyBrandingStore.save(
            ctx,
            CompanyBrandingProfile(
                companyName = "Delta Solar EPC",
                tagline = "Tier-1 Rooftop Engineering",
                phone = "+880 1711 000000",
                licenseNo = "SREDA-402",
                watermarkEnabled = true,
                watermarkOpacityPct = 15,
                watermarkText = "DELTA CONFIDENTIAL",
                pdfFooterNote = "Valid 15 days • Certified EPC"
            )
        ).getOrThrow()

        val loaded = CompanyBrandingStore.load(ctx)
        assertTrue(loaded.watermarkEnabled)
        assertEquals(15, loaded.watermarkOpacityPct)
        assertEquals("DELTA CONFIDENTIAL", loaded.resolvedWatermarkStamp())
        assertEquals("Valid 15 days • Certified EPC", loaded.pdfFooterNote)

        val footer = CompanyBrandingStore.resolveFooterText(loaded, "Commercial Solar Proposal")
        assertTrue(footer.contains("Valid 15 days"))
        assertTrue(footer.contains("Delta Solar EPC"))
        assertTrue(footer.contains("Commercial Solar Proposal"))

        val disabledFooter = CompanyBrandingStore.resolveFooterText(
            loaded.copy(pdfFooterNote = ""),
            "Site Audit"
        )
        assertFalse(disabledFooter.contains("Valid 15 days"))

        val items = listOf(BoqLineItem("pv", "PV Array", "585W", BoqCategory.EQUIPMENT, "pcs", 86.0, 14500.0))
        val summary = SolarBoqEngine.calculate(items = items, systemKw = 50.0)
        val boqPdf = SolarBoqPdfExporter.writeProposalPdf(
            context = ctx,
            meta = SolarProposalMeta(
                clientName = "Meghna Mills",
                siteLocation = "Narayanganj",
                systemKw = 50.0,
                currency = AppCurrency.BDT,
                peakSunHours = 4.7,
                shadeLossPct = 2.0,
                discountPct = 0.0,
                marginPct = 8.0,
                vatPct = 5.0
            ),
            summary = summary,
            branding = saved,
            logoBitmap = logoBmp
        )
        assertTrue(boqPdf.exists() && boqPdf.length() > 0L)

        val rccInput = RccLayoutInput()
        val rccRes = RccSolarLayoutEngine.calculate(rccInput)
        val rccPdf = RccLayoutPdfExporter.exportPdfToFile(
            context = ctx,
            layoutName = "Meghna Roof",
            input = rccInput,
            result = rccRes,
            monthlyProfile = RccSolarLayoutEngine.computeMonthlyShadeProfile(rccInput),
            branding = saved,
            logoBitmap = logoBmp
        )
        assertTrue(rccPdf.exists() && rccPdf.length() > 0L)

        val auditRec = SavedSiteAuditRecord(
            clientName = "Meghna Mills",
            siteAddress = "Narayanganj",
            checklist = listOf(AuditCheckItem("c1", "Structure", "Roof check", AuditCheckStatus.PASS, weight = 3, critical = true)),
            strings = listOf(StringTestRow("s1", "STR-1", 620.0, 512.0, 14.0, 13.2, 180.0, true))
        )
        val auditPdf = SiteAuditPdfExporter.writeAuditPdf(ctx, auditRec, saved, logoBmp)
        assertTrue(auditPdf.exists() && auditPdf.length() > 0L)

        val markupPdf = ReviewMarkupPdfExporter.exportPdfToFile(
            context = ctx,
            session = ProjectReviewSession(
                projectName = "Meghna 50 kWp",
                jobCode = "JOB-MEGHNA-50",
                reviewerName = "Engr. Karim"
            ),
            items = listOf(ProjectMarkupItem(drawingRef = "MK-01", comment = "Add parapet clearance")),
            branding = saved,
            logoBitmap = logoBmp
        )
        assertTrue(markupPdf.exists() && markupPdf.length() > 0L)
        logoBmp.recycle()
    }

    @Test
    fun solarCatalog_recommendsValidInverterAndStringPlan_acrossScales() {
        listOf(10.0 to 18, 50.0 to 86, 250.0 to 428).forEach { (kwp, modules) ->
            val plan = SolarEquipmentCatalog.recommendStringAndInverterForArray(
                targetKwp = kwp,
                panelWatts = 585.0,
                moduleCount = modules
            )
            assertTrue("Expected nsPerString >= 8 for $kwp kWp, got ${plan.nsPerString}", plan.nsPerString >= 8)
            assertTrue("Expected totalStrings >= 1 for $kwp kWp", plan.totalStrings >= 1)
            assertTrue("Cold string Voc ${plan.stringVocColdV} must fit inverter max ${plan.inverter.maxDcInputV}", plan.stringVocColdV <= plan.inverter.maxDcInputV)
            assertTrue("Hot string Vmp ${plan.stringVmpHotV} must reach MPPT min ${plan.inverter.mpptMinV}", plan.stringVmpHotV >= plan.inverter.mpptMinV)
            assertTrue("DC/AC ratio ${plan.dcAcRatio} should be reasonable", plan.dcAcRatio in 0.85..1.45)
        }

        val job = ClientJobFolder(
            jobCode = "JOB-50K",
            clientName = "Padma Spinning",
            siteLocation = "Savar, Dhaka",
            systemKwp = 48.0,
            panelWatts = 585.0,
            shadeLossPct = 3.2
        )
        val prefill = ClientJobStore.buildPrefillMap(job)
        assertEquals("48.0", prefill["arrayKw"])
        assertTrue(!prefill["ns"].isNullOrBlank())
        assertTrue(!prefill["np"].isNullOrBlank())
        assertTrue(!prefill["npTotal"].isNullOrBlank())
        assertTrue(!prefill["invMin"].isNullOrBlank())
        assertTrue(!prefill["modVoc"].isNullOrBlank())
        assertTrue(!prefill["invModel"].isNullOrBlank())
    }

    @Test
    fun auditScoreEngine_computesPassConditionalAndHold_andRoundTripsWeights() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val baseChecks = listOf(
            AuditCheckItem("c1", "Structure", "Slab load", AuditCheckStatus.PASS, weight = 3, critical = true),
            AuditCheckItem("c2", "DC", "MC4 seated", AuditCheckStatus.PASS, weight = 3, critical = true),
            AuditCheckItem("c3", "Shading", "Sweep done", AuditCheckStatus.PASS, weight = 1, critical = false)
        )
        val passRec = SavedSiteAuditRecord(
            id = "score_test_pass",
            clientName = "Pass Site",
            siteAddress = "Dhaka",
            earthPitOhm = 1.9,
            insulationMOhm = 150.0,
            rcdTripMs = 22.0,
            checklist = baseChecks,
            strings = listOf(StringTestRow("s1", "STR-1", 612.0, 508.0, 13.8, 12.9, 180.0, true))
        )
        val passSummary = LocalReportHistoryStore.evaluateAuditScore(passRec)
        assertEquals(100, passSummary.overallScorePct)
        assertEquals(AuditVerdict.PASS, passSummary.verdict)

        val condRec = passRec.copy(
            checklist = listOf(
                baseChecks[0],
                baseChecks[1],
                baseChecks[2].copy(status = AuditCheckStatus.ATTENTION)
            )
        )
        val condSummary = LocalReportHistoryStore.evaluateAuditScore(condRec)
        assertEquals(AuditVerdict.CONDITIONAL, condSummary.verdict)
        assertTrue(condSummary.overallScorePct in 85..99)

        val critFailRec = passRec.copy(
            checklist = listOf(
                baseChecks[0].copy(status = AuditCheckStatus.FAIL, note = "Parapet anchor loose"),
                baseChecks[1],
                baseChecks[2]
            )
        )
        val critFailSummary = LocalReportHistoryStore.evaluateAuditScore(critFailRec)
        assertEquals(1, critFailSummary.criticalFailCount)
        assertEquals(AuditVerdict.FAIL, critFailSummary.verdict)

        val badEarthRec = passRec.copy(earthPitOhm = 8.4)
        val earthFailSummary = LocalReportHistoryStore.evaluateAuditScore(badEarthRec)
        assertEquals(AuditVerdict.FAIL, earthFailSummary.verdict)
        assertTrue(earthFailSummary.electricalFailures.any { it.contains("Earth pit") })

        // JSON persistence preserves critical & weight
        LocalReportHistoryStore.saveAudit(ctx, critFailRec)
        val reloaded = LocalReportHistoryStore.listAudits(ctx).first { it.id == "score_test_pass" }
        assertTrue(reloaded.checklist.first().critical)
        assertEquals(3, reloaded.checklist.first().weight)
        assertEquals("Parapet anchor loose", reloaded.checklist.first().note)
        LocalReportHistoryStore.deleteAudit(ctx, "score_test_pass")
    }

    @Test
    fun rccPane_showsLiveStringSizingStrip_andHandsOffToMpptAndCombiner() {
        var target = ""
        var handoffPrefill: Map<String, String> = emptyMap()
        composeRule.setContent {
            PerfectSimulatorTheme {
                RccSolarLayoutPane(
                    onHandoffToLab = { t, prefill ->
                        target = t
                        handoffPrefill = prefill
                    }
                )
            }
        }
        composeRule.onNodeWithTag("rcc_live_string_strip").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("rcc_quick_mppt_btn").performScrollTo().performClick()
        assertEquals("mppt_lab", target)
        assertTrue(!handoffPrefill["ns"].isNullOrBlank())
        assertTrue(!handoffPrefill["np"].isNullOrBlank())
        assertTrue(!handoffPrefill["modVoc"].isNullOrBlank())
        assertTrue(!handoffPrefill["arrayKw"].isNullOrBlank())

        composeRule.onNodeWithTag("rcc_quick_combiner_btn").performScrollTo().performClick()
        assertEquals("dc_combiner_spd_lab", target)
        assertTrue(!handoffPrefill["npTotal"].isNullOrBlank())
        assertTrue(!handoffPrefill["voc"].isNullOrBlank())
    }

    @Test
    fun mpptAndDcCombiner_autoFillFromRccArrayKwp_andShowHandoffBanner() {
        var nextTarget = ""
        var nextPrefill: Map<String, String> = emptyMap()
        composeRule.setContent {
            PerfectSimulatorTheme {
                MpptLabPane(
                    initialPrefill = mapOf(
                        "source" to "RCC Layout",
                        "arrayKw" to "32.0",
                        "panelWatts" to "585",
                        "moduleCount" to "55"
                    ),
                    onHandoffToLab = { t, p ->
                        nextTarget = t
                        nextPrefill = p
                    }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("mppt_handoff_banner").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("mppt_handoff_dc_combiner").performScrollTo().performClick()
        assertEquals("dc_combiner_spd_lab", nextTarget)
        assertTrue(!nextPrefill["ns"].isNullOrBlank())
        assertTrue(!nextPrefill["voc"].isNullOrBlank())
    }

    @Test
    fun dcCombinerPane_autoFillsStringsFromArrayKw_withoutExplicitNsNp() {
        composeRule.setContent {
            PerfectSimulatorTheme {
                DcCombinerSpdLabPane(
                    initialPrefill = mapOf(
                        "source" to "Client Job",
                        "arrayKw" to "25.0",
                        "panelWatts" to "585"
                    )
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dc_comb_handoff_banner").assertIsDisplayed()
    }

    @Test
    fun solarAuditPane_updatesScoreOnCriticalFail_supportsFilterAndCustomCheck() {
        composeRule.setContent {
            PerfectSimulatorTheme {
                SolarAuditLabPane()
            }
        }
        composeRule.onNodeWithTag("audit_score_card").assertIsDisplayed()
        composeRule.onNodeWithTag("audit_score_value").assertTextContains("100 / 100")
        composeRule.onNodeWithTag("audit_verdict_badge").assertIsDisplayed()
        composeRule.onNodeWithText("PASS").assertIsDisplayed()

        // Fail a critical item (c1) -> triggers FAIL - HOLD
        composeRule.onNodeWithTag("audit_chk_c1_fail").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("FAIL - HOLD").assertIsDisplayed()

        // Filter to issues only
        composeRule.onNodeWithTag("audit_chk_filter_issues").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("audit_chk_c1_fail").assertIsDisplayed()

        // Add custom audit check item
        composeRule.onNodeWithTag("audit_add_check_btn").performScrollTo().performClick()
        composeRule.onNodeWithTag("audit_new_check_title").performScrollTo().performTextInput("Inverter clearance >= 500mm")
        composeRule.onNodeWithTag("audit_confirm_add_check_btn").performScrollTo().performClick()
        composeRule.onNodeWithTag("audit_chk_filter_all").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Protection: Inverter clearance >= 500mm", substring = true).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun companyBrandingCard_editsAndSavesWatermarkAndFooterNote() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        composeRule.setContent {
            PerfectSimulatorTheme {
                CompanyBrandingCard()
            }
        }
        composeRule.onNodeWithTag("branding_watermark_toggle").assertIsDisplayed()
        composeRule.onNodeWithTag("branding_watermark_opacity_22").performClick()
        composeRule.onNodeWithTag("branding_footer_note_input").performTextClearance()
        composeRule.onNodeWithTag("branding_footer_note_input").performTextInput("Certified EPC Proposal")
        composeRule.onNodeWithTag("branding_save_btn").performClick()
        composeRule.waitForIdle()

        val loaded = CompanyBrandingStore.load(ctx)
        assertEquals(22, loaded.watermarkOpacityPct)
        assertEquals("Certified EPC Proposal", loaded.pdfFooterNote)
    }
}
