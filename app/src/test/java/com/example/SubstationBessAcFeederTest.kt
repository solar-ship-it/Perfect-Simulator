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
import com.example.data.storage.BessDispatchPdfExporter
import com.example.data.storage.BessDispatchReportMeta
import com.example.data.storage.ClientJobStore
import com.example.data.storage.CompanyBrandingProfile
import com.example.data.storage.CompanyBrandingStore
import com.example.data.storage.SingleLineDiagramPdfExporter
import com.example.data.storage.SldProjectMeta
import com.example.domain.calculators.BessDispatchEngine
import com.example.domain.calculators.BessDispatchInput
import com.example.domain.calculators.MotorVfdCableEngine
import com.example.domain.reference.SolarEquipmentCatalog
import com.example.ui.screens.BessDispatchLabPane
import com.example.ui.screens.ClientJobsHubPane
import com.example.ui.screens.MotorVfdCableLabPane
import com.example.ui.screens.RccSolarLayoutPane
import com.example.ui.screens.SubstationProtectionLabPane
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
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi", shadows = [TestShadowPdfDocument::class])
class SubstationBessAcFeederTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun testClientJobSubstationSyncAndSldTwoPagePdf() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val recTx = ClientJobStore.recommendTransformerKva(250.0)
        assertTrue("Recommended TX for 250kWp should be >= 500 kVA", recTx >= 500.0)

        val synced = ClientJobStore.syncSizingToActiveJob(
            context = context,
            systemKwp = 250.0,
            transformerKva = 500.0,
            linkedSubstationSummary = "500kVA · ACB 800A · VCB 25kA"
        )
        assertNotNull(synced)
        assertEquals(500.0, synced!!.transformerKva, 0.1)
        assertTrue(synced.linkedSubstationSummary.contains("500kVA"))

        val prefill = ClientJobStore.buildPrefillMap(synced)
        assertEquals("500", prefill["kva"])
        assertEquals("CABLE", prefill["tab"])
        assertTrue((prefill["totalAcKw"]?.toDoubleOrNull() ?: 0.0) > 100.0)
        assertTrue((prefill["currentA"]?.toDoubleOrNull() ?: 0.0) > 100.0)

        CompanyBrandingStore.save(
            context,
            CompanyBrandingProfile(
                companyName = "Bengal Solar EPC",
                pdfFooterNote = "Utility SLD Approval Set",
                watermarkEnabled = true
            )
        )
        val file = SingleLineDiagramPdfExporter.writeSldPdf(
            context = context,
            meta = SldProjectMeta(
                projectName = "500kVA Substation & 250kWp Solar",
                clientName = synced.clientName,
                transformerKva = 500.0,
                solarKwp = 250.0,
                drawingNo = "SLD-JOB-014"
            )
        )
        assertTrue("2-page SLD PDF should exist and be non-empty", file.exists() && file.length() > 0L)
    }

    @Test
    fun testAcBreakerAndFeederAutoSizingFromInverterKw() {
        val feeder50 = MotorVfdCableEngine.recommendAcFeederForInverter(inverterAcKw = 50.0, isThreePhase = true, voltageV = 400.0)
        assertTrue("50kW 3-phase rated current should be ~72.9A", feeder50.ratedCurrentA in 71.0..75.0)
        assertEquals("MCB", feeder50.breakerType)
        assertEquals(100, feeder50.recommendedBreakerA) // 72.9 * 1.25 = 91.1 -> 100A standard
        assertTrue(feeder50.cableResult.isValid)

        val feeder100 = MotorVfdCableEngine.recommendAcFeederForInverter(inverterAcKw = 100.0, isThreePhase = true, voltageV = 400.0)
        assertEquals("MCCB", feeder100.breakerType)
        assertEquals(200, feeder100.recommendedBreakerA)

        val brk500 = MotorVfdCableEngine.recommendBreakerForCurrent(720.0, isThreePhase = true)
        assertEquals("ACB", brk500.breakerType)
        assertEquals(1000, brk500.ratingA)

        val plan = SolarEquipmentCatalog.recommendStringAndInverterForArray(targetKwp = 100.0, panelWatts = 585.0)
        assertTrue(plan.isThreePhaseAc)
        assertTrue(plan.acRatedCurrentA > 100.0)
        assertTrue(plan.recommendedAcBreakerA >= 160)
    }

    @Test
    fun testBessDispatchTariffSensitivityAndTwoPagePdfExport() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val lowDiff = BessDispatchEngine.simulate(
            BessDispatchInput(
                peakLoadKw = 400.0,
                solarKwp = 480.0,
                batteryCapacityKwh = 600.0,
                maxPcsKw = 200.0,
                peakShavingLimitKw = 280.0,
                gridTariffOffPeakBdt = 8.5,
                gridTariffPeakBdt = 10.5
            )
        )
        val highDiff = BessDispatchEngine.simulate(
            BessDispatchInput(
                peakLoadKw = 400.0,
                solarKwp = 480.0,
                batteryCapacityKwh = 600.0,
                maxPcsKw = 200.0,
                peakShavingLimitKw = 280.0,
                gridTariffOffPeakBdt = 8.5,
                gridTariffPeakBdt = 18.0
            )
        )
        assertTrue("Excess solar should trigger CHARGE hours", lowDiff.hourlyRecords.any { it.bessAction == "CHARGE" })
        assertTrue("Higher peak tariff must yield higher monthly savings", highDiff.monthlySavingsBdt > lowDiff.monthlySavingsBdt)
        assertTrue("Simple payback should be positive", highDiff.simplePaybackYears > 0.0)

        val pdf = BessDispatchPdfExporter.writePdf(
            context = context,
            meta = BessDispatchReportMeta(jobCode = "JOB-BESS-99", clientName = "Apex Mills"),
            input = BessDispatchInput(peakLoadKw = 400.0, solarKwp = 480.0),
            result = highDiff
        )
        assertTrue("2-page BESS PDF should exist and be non-empty", pdf.exists() && pdf.length() > 0L)
    }

    @Test
    fun testSubstationLabJobSyncAndAcFeederHandoffUi() {
        var handoffTarget = ""
        var handoffPrefill: Map<String, String> = emptyMap()

        composeRule.setContent {
            PerfectSimulatorTheme {
                SubstationProtectionLabPane(
                    onHandoffToLab = { target, prefill ->
                        handoffTarget = target
                        handoffPrefill = prefill
                    }
                )
            }
        }
        composeRule.onNodeWithTag("sub_active_job_strip").assertIsDisplayed()
        composeRule.onNodeWithTag("sub_sync_job_btn").performClick()
        composeRule.onNodeWithTag("sub_handoff_ac_cable_btn").performScrollTo().performClick()
        assertEquals("motor_vfd_cable_lab", handoffTarget)
        assertEquals("CABLE", handoffPrefill["tab"])
        assertFalse(handoffPrefill["invKw"].isNullOrBlank())
    }

    @Test
    fun testMotorCableAutoFillFromInverterKwUi() {
        composeRule.setContent {
            PerfectSimulatorTheme {
                MotorVfdCableLabPane(
                    initialPrefill = mapOf(
                        "tab" to "CABLE",
                        "source" to "MPPT String Lab",
                        "invKw" to "50",
                        "isThreePhase" to "true",
                        "voltageV" to "400",
                        "pf" to "0.99"
                    )
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("cable_handoff_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("cable_current_input").assertTextContains("72.9")
        composeRule.onNodeWithTag("cable_ac_breaker_row").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("MCB 100 A", substring = true).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun testBessLabTariffControlsChartAndHandoffUi() {
        var handoffTarget = ""
        var handoffPrefill: Map<String, String> = emptyMap()

        composeRule.setContent {
            PerfectSimulatorTheme {
                BessDispatchLabPane(
                    onHandoffToLab = { target, prefill ->
                        handoffTarget = target
                        handoffPrefill = prefill
                    }
                )
            }
        }
        composeRule.onNodeWithTag("bess_active_job_strip").assertIsDisplayed()
        composeRule.onNodeWithTag("bess_offpeak_tariff_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("bess_peak_tariff_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("bess_export_pdf_btn").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("bess_dispatch_chart").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("bess_handoff_boq_btn").performScrollTo().performClick()
        assertEquals("solar_boq_tender_lab", handoffTarget)
        assertEquals("true", handoffPrefill["includeBattery"])
    }

    @Test
    fun testRccQuickAcCableHandoffUi() {
        var handoffTarget = ""
        var handoffPrefill: Map<String, String> = emptyMap()

        composeRule.setContent {
            PerfectSimulatorTheme {
                RccSolarLayoutPane(
                    onHandoffToLab = { target, prefill ->
                        handoffTarget = target
                        handoffPrefill = prefill
                    }
                )
            }
        }
        composeRule.onNodeWithTag("rcc_quick_ac_cable_btn").performScrollTo().performClick()
        assertEquals("motor_vfd_cable_lab", handoffTarget)
        assertEquals("CABLE", handoffPrefill["tab"])
        assertFalse(handoffPrefill["currentA"].isNullOrBlank())
    }

    @Test
    fun testClientJobsHubLinksSubstationAcCableAndBessUi() {
        composeRule.setContent {
            PerfectSimulatorTheme {
                ClientJobsHubPane(onHandoffToLab = { _, _ -> })
            }
        }
        composeRule.onNodeWithTag("job_launch_substation_protection_lab").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("job_launch_motor_vfd_cable_lab").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("job_launch_bess_dispatch_lab").performScrollTo().assertIsDisplayed()
    }
}
