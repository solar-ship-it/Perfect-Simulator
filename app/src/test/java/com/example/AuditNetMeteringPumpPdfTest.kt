package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.data.storage.AuditCheckItem
import com.example.data.storage.AuditCheckStatus
import com.example.data.storage.BessDispatchPdfExporter
import com.example.data.storage.BessDispatchReportMeta
import com.example.data.storage.ClientJobStore
import com.example.data.storage.CompanyBrandingProfile
import com.example.data.storage.CompanyBrandingStore
import com.example.data.storage.NetMeteringApplicationMeta
import com.example.data.storage.NetMeteringApprovalPdfExporter
import com.example.data.storage.SavedSiteAuditRecord
import com.example.data.storage.SingleLineDiagramPdfExporter
import com.example.data.storage.SiteAuditPdfExporter
import com.example.data.storage.SldProjectMeta
import com.example.data.storage.SolarBoqPdfExporter
import com.example.data.storage.SolarProposalMeta
import com.example.data.storage.SolarPumpPdfExporter
import com.example.data.storage.SolarPumpReportMeta
import com.example.data.storage.StringTestRow
import com.example.domain.calculators.BessDispatchEngine
import com.example.domain.calculators.BessDispatchInput
import com.example.domain.calculators.SolarBoqEngine
import com.example.domain.calculators.SolarPumpEngine
import com.example.domain.calculators.SolarPumpEngine.PipeMaterial
import com.example.domain.model.AppCurrency
import com.example.ui.screens.ClientJobsHubPane
import com.example.ui.screens.SolarAuditLabPane
import com.example.ui.screens.SolarBoqTenderPane
import com.example.ui.screens.SolarPumpLabPane
import com.example.ui.screens.SubstationProtectionLabPane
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
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi", shadows = [TestShadowPdfDocument::class])
class AuditNetMeteringPumpPdfTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun testClientJobAuditAndNetMeteringFieldsPersistAndPrefill() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val synced = ClientJobStore.syncSizingToActiveJob(
            context = context,
            systemKwp = 250.0,
            transformerKva = 500.0,
            consumerAccount = "BREB-GAZ-99881",
            substationName = "Tongi 132/33kV S/S",
            consumerCategory = "HT-1 Industrial",
            linkedAuditSummary = "96/100 (PASS) · 4 strings"
        )
        assertNotNull(synced)
        assertEquals("BREB-GAZ-99881", synced!!.consumerAccount)
        assertEquals("Tongi 132/33kV S/S", synced.substationName)
        assertEquals("96/100 (PASS) · 4 strings", synced.linkedAuditSummary)

        val prefill = ClientJobStore.buildPrefillMap(synced)
        assertEquals("BREB-GAZ-99881", prefill["consumerAccount"])
        assertEquals("Tongi 132/33kV S/S", prefill["substationName"])
        assertEquals("HT-1 Industrial", prefill["consumerCategory"])

        val summary = ClientJobStore.formatJobSummary(synced)
        assertTrue(summary.contains("BREB-GAZ-99881"))
        assertTrue(summary.contains("96/100 (PASS)"))
    }

    @Test
    fun testAllUpdatedPdfsWithSignatureAcceptanceBlockGenerateCleanFiles() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        CompanyBrandingStore.save(
            context,
            CompanyBrandingProfile(
                companyName = "Bengal Renewables Ltd.",
                licenseNo = "SREDA-EPC-2026",
                watermarkEnabled = true,
                pdfFooterNote = "Certified Engineering Deliverable"
            )
        )

        val nmFile = NetMeteringApprovalPdfExporter.exportPdfToFile(
            context = context,
            meta = NetMeteringApplicationMeta(
                applicantName = "Apex Spinning Ltd.",
                consumerAccountNumber = "BREB-GAZ-44102",
                utilityProvider = "BREB",
                substationName = "Tongi 132/33kV Grid S/S",
                transformerCapacityKva = 500.0,
                solarCapacityKwp = 250.0,
                engineerName = "Engr. M. Atikul Islam"
            )
        )
        assertTrue("Net-Metering PDF should exist and be non-empty", nmFile.exists() && nmFile.length() > 0L)

        val auditRec = SavedSiteAuditRecord(
            id = "aud_test_1",
            createdAtMs = System.currentTimeMillis(),
            clientName = "Apex Spinning Ltd.",
            siteAddress = "Gazipur, Dhaka",
            roofType = "RCC Concrete",
            utilityName = "BREB",
            meterLoadKw = 250.0,
            roofAreaSqm = 1800.0,
            tiltDeg = 18.0,
            azimuthDeg = 180.0,
            inspectorName = "Engr. Atikul Islam",
            inverterSn = "INV-01",
            netMeterSn = "NM-01",
            earthPitOhm = 1.4,
            insulationMOhm = 150.0,
            acLN = 231.0,
            acLE = 230.0,
            acNE = 0.6,
            rcdTripMs = 22.0,
            notes = "All DC string polarity and SPD checks passed.",
            checklist = listOf(AuditCheckItem("c1", "DC", "MC4 Polarity", AuditCheckStatus.PASS, weight = 3, critical = true)),
            strings = listOf(StringTestRow("s1", "STR-1", 612.0, 508.0, 13.8, 12.9, 180.0, true))
        )
        val auditPdf = SiteAuditPdfExporter.writeAuditPdf(context, auditRec)
        assertTrue("Site Audit PDF should exist and be non-empty", auditPdf.exists() && auditPdf.length() > 0L)

        val headFlow = SolarPumpEngine.computeHeadFlow(120.0, 5.5, 28.0, 6.0, 8.0, 180.0, 63.0, PipeMaterial.PVC_HDPE, 12.0, 62.0, 84.0)
        val pvVfd = SolarPumpEngine.computePvVfdSizing(headFlow.recommendedMotorKw, 400.0, true, 550.0, 41.6, 49.8, 1.35, 5.0, 120.0)
        val affinity = SolarPumpEngine.computeAffinityCurve(headFlow.flowM3PerHr, headFlow.totalDynamicHeadM, headFlow.recommendedMotorKw, 50.0, 40.0)
        val pumpPdf = SolarPumpPdfExporter.writePdf(
            context = context,
            meta = SolarPumpReportMeta(jobCode = "PUMP-01", clientName = "Bogura Agro Farm"),
            headFlow = headFlow,
            pvVfd = pvVfd,
            affinity = affinity
        )
        assertTrue("Solar Pump PDF should exist and be non-empty", pumpPdf.exists() && pumpPdf.length() > 0L)
        assertTrue(SolarPumpPdfExporter.formatSummary(SolarPumpReportMeta(), headFlow, pvVfd, affinity).contains("TDH"))

        val bessInput = BessDispatchInput(peakLoadKw = 450.0, solarKwp = 250.0, batteryCapacityKwh = 500.0, maxPcsKw = 250.0, peakShavingLimitKw = 280.0)
        val bessResult = BessDispatchEngine.simulate(bessInput)
        val bessPdf = BessDispatchPdfExporter.writePdf(context, BessDispatchReportMeta(jobCode = "BESS-01", clientName = "Apex Spinning"), bessInput, bessResult)
        assertTrue("BESS Dispatch PDF should exist and be non-empty", bessPdf.exists() && bessPdf.length() > 0L)

        val sldPdf = SingleLineDiagramPdfExporter.writeSldPdf(context, SldProjectMeta(clientName = "Apex Spinning", drawingNo = "SLD-01"))
        assertTrue("SLD PDF should exist and be non-empty", sldPdf.exists() && sldPdf.length() > 0L)

        val boqItems = SolarBoqEngine.generateDefaultItems(systemKw = 100.0)
        val boqSummary = SolarBoqEngine.calculate(items = boqItems, systemKw = 100.0)
        val boqPdf = SolarBoqPdfExporter.writeProposalPdf(
            context = context,
            meta = SolarProposalMeta("Apex Spinning", "Gazipur", 100.0, AppCurrency.BDT, 4.7, 3.0, 0.0, 10.0, 15.0),
            summary = boqSummary
        )
        assertTrue("Solar BOQ PDF should exist and be non-empty", boqPdf.exists() && boqPdf.length() > 0L)
    }

    @Test
    fun testSubstationHandoffsToTenderNetMeteringWithPrefill() {
        var handoffTarget = ""
        var handoffData: Map<String, String> = emptyMap()

        composeRule.setContent {
            PerfectSimulatorTheme {
                SubstationProtectionLabPane(
                    onHandoffToLab = { target, data ->
                        handoffTarget = target
                        handoffData = data
                    }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("sub_export_net_metering_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("sub_handoff_net_metering_btn").performScrollTo().performClick()
        assertEquals("solar_boq_tender_lab", handoffTarget)
        assertTrue(handoffData.containsKey("kva"))
        assertTrue(handoffData.containsKey("solarKwp"))
        assertTrue(handoffData.containsKey("substationName"))
        assertTrue(handoffData.containsKey("consumerAccount"))
    }

    @Test
    fun testSolarBoqTenderReceivesSubstationPrefill() {
        composeRule.setContent {
            PerfectSimulatorTheme {
                SolarBoqTenderPane(
                    initialPrefill = mapOf(
                        "clientName" to "Bengal Agro Mills",
                        "siteLocation" to "Narayanganj",
                        "solarKwp" to "350",
                        "kva" to "500",
                        "utility" to "DPDC",
                        "substationName" to "Fatullah 132/33kV S/S",
                        "consumerAccount" to "DPDC-994412"
                    )
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tender_handoff_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("tender_capacity_input").performScrollTo().assertTextContains("350.0")
        composeRule.onNodeWithTag("tender_tx_input").performScrollTo().assertTextContains("500")
        composeRule.onNodeWithTag("tender_utility_input").performScrollTo().assertTextContains("DPDC")
        composeRule.onNodeWithTag("tender_consumer_acc_input").performScrollTo().assertTextContains("DPDC-994412")
        composeRule.onNodeWithTag("tender_export_net_metering_pdf_btn").performScrollTo().performClick()
        composeRule.onNodeWithTag("tender_status_banner").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Exported Net-Metering PDF", substring = true).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun testSolarAuditActiveJobLoadAndSyncFlow() {
        composeRule.setContent {
            PerfectSimulatorTheme {
                SolarAuditLabPane()
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("audit_active_job_strip").assertIsDisplayed()
        composeRule.onNodeWithTag("audit_load_job_btn").performClick()
        composeRule.onNodeWithTag("audit_sync_job_btn").performClick()
        composeRule.onNodeWithTag("audit_status_text").assertTextContains("Synced audit", substring = true)
        composeRule.onNodeWithTag("audit_email_btn").assertIsDisplayed()
    }

    @Test
    fun testSolarPumpPdfExportAndAcCableHandoff() {
        var handoffTarget = ""
        var handoffData: Map<String, String> = emptyMap()

        composeRule.setContent {
            PerfectSimulatorTheme {
                SolarPumpLabPane(
                    onHandoffToLab = { target, data ->
                        handoffTarget = target
                        handoffData = data
                    }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("pump_export_pdf_btn").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("pump_copy_btn").performClick()
        composeRule.onNodeWithTag("pump_email_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("pump_handoff_motor").performScrollTo().performClick()
        assertEquals("motor_vfd_cable_lab", handoffTarget)
        assertEquals("CABLE", handoffData["tab"])
        assertEquals("true", handoffData["isThreePhase"])
    }

    @Test
    fun testClientJobsHubHasAuditTenderAndSolarPumpShortcuts() {
        var launched = ""
        composeRule.setContent {
            PerfectSimulatorTheme {
                ClientJobsHubPane(
                    onHandoffToLab = { id, _ -> launched = id }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("job_launch_solar_audit_lab").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("job_launch_solar_boq_tender_lab").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("job_launch_solar_pump_lab").performScrollTo().performClick()
        assertEquals("solar_pump_lab", launched)
    }
}
