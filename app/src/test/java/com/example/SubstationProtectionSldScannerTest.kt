package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.data.storage.CompanyBrandingProfile
import com.example.data.storage.NetMeteringApplicationMeta
import com.example.data.storage.NetMeteringApprovalPdfExporter
import com.example.data.storage.SingleLineDiagramPdfExporter
import com.example.data.storage.SldProjectMeta
import com.example.data.storage.ThermalAnomalyRecord
import com.example.data.storage.ThermalInspectionMeta
import com.example.data.storage.ThermalInspectionPdfExporter
import com.example.data.storage.ThermalSeverity
import com.example.domain.calculators.BessDispatchEngine
import com.example.domain.calculators.BessDispatchInput
import com.example.domain.calculators.BoqTenderPricingEngine
import com.example.domain.calculators.ScadaTelemetryEngine
import com.example.domain.calculators.SubstationProtectionEngine
import com.example.domain.calculators.SubstationProtectionInput
import com.example.domain.calculators.TenderBoqInput
import com.example.domain.reference.DictionaryLabLinks
import com.example.domain.reference.ElectricalDictionary
import com.example.domain.reference.GlobalAppSearch
import com.example.domain.registry.MotorAndSubstationTemplates
import com.example.ui.screens.BessDispatchLabPane
import com.example.ui.screens.CalculatorsScreen
import com.example.ui.screens.CloudSyncMarkupPane
import com.example.ui.screens.ScadaTelemetryLabPane
import com.example.ui.screens.SiteInspectionInspectorPane
import com.example.ui.screens.Solar3dRooftopHeatmapPane
import com.example.ui.screens.SolarAuditLabPane
import com.example.ui.screens.SolarBoqTenderPane
import com.example.ui.screens.SubstationProtectionLabPane
import com.example.ui.screens.ThermalDroneInspectorPane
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
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi", shadows = [TestShadowPdfDocument::class])
class SubstationProtectionSldScannerTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun testSubstationProtectionEngineCalculations() {
        val input = SubstationProtectionInput(
            transformerKva = 1000.0,
            primaryKv = 11.0,
            secondaryV = 415.0,
            percentZ = 5.0,
            solarKwp = 500.0,
            isExportPermitted = true
        )
        val result = SubstationProtectionEngine.calculate(input)

        assertTrue("HT FLA should be ~52.5A", abs(result.flaHtA - 52.49) < 0.2)
        assertTrue("LT FLA should be > 1300A", result.flaLtA > 1300.0)
        assertTrue("LT Fault kA should be > 20 kA", result.iscLtKa > 20.0)
        assertEquals(25, result.vcbBreakingKa)
        assertEquals(50.0, result.solarToTransformerRatioPct, 0.1)
    }

    @Test
    fun testBessDispatchEngineSimulation() {
        val input = BessDispatchInput(
            peakLoadKw = 500.0,
            solarKwp = 400.0,
            batteryCapacityKwh = 800.0,
            maxPcsKw = 250.0,
            peakShavingLimitKw = 250.0
        )
        val result = BessDispatchEngine.simulate(input)
        assertEquals(24, result.hourlyRecords.size)
        assertTrue("Max grid demand before should be > 0", result.maxGridDemandBeforeKw > 0.0)
        assertTrue("Monthly savings should be >= 0", result.monthlySavingsBdt >= 0.0)
    }

    @Test
    fun testBoqTenderPricingEngineGeneration() {
        val input = TenderBoqInput(
            systemCapacityKwp = 1000.0,
            inverterCapacityKw = 800.0,
            transformerKva = 1000.0,
            includeBattery = true
        )
        val result = BoqTenderPricingEngine.generate(input)
        assertTrue("BOQ line items should not be empty", result.items.isNotEmpty())
        assertTrue("Grand total should be > 0", result.grandTotalBdt > 0.0)
        assertTrue("Cost per watt should be reasonable", result.costPerWattBdt > 40.0)
    }

    @Test
    fun testNetMeteringApprovalPdfExportFileGeneration() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val meta = NetMeteringApplicationMeta(
            applicantName = "Square Textiles Ltd",
            consumerAccountNumber = "DESCO-99812",
            utilityProvider = "DESCO",
            transformerCapacityKva = 1000.0,
            solarCapacityKwp = 500.0
        )
        val file = NetMeteringApprovalPdfExporter.exportPdfToFile(context, meta)
        assertNotNull(file)
        assertTrue(file.exists())
    }

    @Test
    fun testBessDispatchLabComposeUi() {
        composeRule.setContent {
            PerfectSimulatorTheme {
                BessDispatchLabPane()
            }
        }
        composeRule.onNodeWithTag("bess_dispatch_lab_pane").assertIsDisplayed()
        composeRule.onNodeWithTag("bess_peak_load_input").assertIsDisplayed()
        composeRule.onNodeWithTag("bess_dispatch_summary_card").assertIsDisplayed()
    }

    @Test
    fun testSolarBoqTenderPaneComposeUi() {
        composeRule.setContent {
            PerfectSimulatorTheme {
                SolarBoqTenderPane()
            }
        }
        composeRule.onNodeWithTag("solar_boq_tender_pane").assertIsDisplayed()
        composeRule.onNodeWithTag("tender_capacity_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("tender_summary_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("tender_add_item_btn").performScrollTo().performClick()
        composeRule.onNodeWithTag("tender_item_editor_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("tender_item_save_btn").performScrollTo().performClick()
        composeRule.onNodeWithTag("tender_status_banner").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun testSiteInspectionInspectorPaneComposeUi() {
        composeRule.setContent {
            PerfectSimulatorTheme {
                SiteInspectionInspectorPane()
            }
        }
        composeRule.onNodeWithTag("site_inspection_inspector_pane").assertIsDisplayed()
        composeRule.onNodeWithTag("add_photo_tag_btn").assertIsDisplayed()
    }

    @Test
    fun testCalculatorsScreenOpensNewLabs() {
        composeRule.setContent {
            PerfectSimulatorTheme {
                CalculatorsScreen(initialToolId = "bess_dispatch_lab")
            }
        }
        composeRule.onNodeWithTag("bess_dispatch_lab_pane").assertIsDisplayed()
    }

    @Test
    fun testScadaTelemetryEnginePollingAndAlarms() {
        val closedState = ScadaTelemetryEngine.pollState(tickCount = 8, vcbClosedCommand = true)
        assertEquals(5, closedState.holdingRegisters.size)
        assertTrue("Active power should be positive when VCB closed", closedState.activePowerKw > 0.0)
        assertTrue("Elevated winding temp should trigger warning alarm", closedState.alarms.any { it.tagName == "TX_Winding_Temp" && it.severity == "WARNING" })

        val openState = ScadaTelemetryEngine.pollState(tickCount = 8, vcbClosedCommand = false)
        assertEquals(0.0, openState.activePowerKw, 0.001)
        assertFalse(openState.vcbClosed)
        assertEquals(0.0, openState.holdingRegisters.first { it.address == 40001 }.value, 0.001)
    }

    @Test
    fun testScadaTelemetryLabPaneComposeUiAndVcbToggle() {
        composeRule.setContent {
            PerfectSimulatorTheme {
                ScadaTelemetryLabPane()
            }
        }
        composeRule.onNodeWithTag("scada_telemetry_lab_pane").assertIsDisplayed()
        composeRule.onNodeWithTag("scada_toggle_vcb_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("scada_toggle_vcb_btn").performClick()
        composeRule.onNodeWithTag("scada_toggle_vcb_btn").assertTextContains("Close VCB")
    }

    @Test
    fun testCloudSyncMarkupPaneComposeUiAndPostComment() {
        composeRule.setContent {
            PerfectSimulatorTheme {
                CloudSyncMarkupPane()
            }
        }
        composeRule.onNodeWithTag("cloud_sync_markup_pane").assertIsDisplayed()
        composeRule.onNodeWithTag("cloud_markup_input").performScrollTo().performTextInput("Verify CT ratio")
        composeRule.onNodeWithTag("cloud_post_comment_btn").performScrollTo().performClick()
        composeRule.onNodeWithTag("cloud_sync_now_btn").performScrollTo().performClick()
    }

    @Test
    fun testSolar3dRooftopHeatmapPaneComposeUi() {
        composeRule.setContent {
            PerfectSimulatorTheme {
                Solar3dRooftopHeatmapPane()
            }
        }
        composeRule.onNodeWithTag("solar_3d_rooftop_heatmap_pane").assertIsDisplayed()
        composeRule.onNodeWithTag("roof_interactive_canvas").assertIsDisplayed()
        composeRule.onNodeWithTag("roof_mode_top_down_heatmap").performScrollTo().performClick()
        composeRule.onNodeWithTag("roof_parapet_toggle").performScrollTo().performClick()
        composeRule.onNodeWithTag("roof_sun_hour_slider").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("roof_tilt_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("roof_azimuth_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("roof_heatmap_summary_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("roof_row_shading_table").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun testThermalInspectionPdfExporterAndDeltaTRules() {
        assertEquals(ThermalSeverity.NORMAL, ThermalSeverity.classifyDeltaT(8.0))
        assertEquals(ThermalSeverity.MINOR, ThermalSeverity.classifyDeltaT(12.5))
        assertEquals(ThermalSeverity.MAJOR, ThermalSeverity.classifyDeltaT(22.0))
        assertEquals(ThermalSeverity.CRITICAL, ThermalSeverity.classifyDeltaT(31.0))

        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val meta = ThermalInspectionMeta(clientName = "Test Solar Plant", ambientTempC = 32.0, irradianceWm2 = 900.0)
        val records = listOf(
            ThermalAnomalyRecord(
                id = "t1",
                stringId = "STRING-07",
                defectType = "Bypass Diode Short",
                maxTempC = 70.0,
                deltaTC = 38.0,
                severity = ThermalSeverity.classifyDeltaT(38.0),
                action = "Replace bypass diode."
            )
        )
        assertTrue(ThermalInspectionPdfExporter.saveState(context, meta, records).isSuccess)
        val (loadedMeta, loadedList) = ThermalInspectionPdfExporter.loadState(context)
        assertEquals("Test Solar Plant", loadedMeta.clientName)
        assertEquals(1, loadedList.size)
        assertEquals(ThermalSeverity.CRITICAL, loadedList.first().severity)

        val branding = CompanyBrandingProfile(companyName = "Apex Solar EPC", phone = "+8801700000000")
        val pdfFile = ThermalInspectionPdfExporter.exportPdfToFile(
            context = context,
            meta = meta,
            anomalies = records,
            branding = branding,
            logoBitmap = null
        )
        assertTrue("Thermal PDF should exist and be non-empty", pdfFile.exists() && pdfFile.length() > 0L)
    }

    @Test
    fun testThermalDroneInspectorPaneComposeUi() {
        composeRule.setContent {
            PerfectSimulatorTheme {
                ThermalDroneInspectorPane()
            }
        }
        composeRule.onNodeWithTag("thermal_drone_inspector_pane").assertIsDisplayed()
        composeRule.onNodeWithTag("thermal_summary_card").assertIsDisplayed()
        composeRule.onNodeWithTag("thermal_add_btn").performScrollTo().performClick()
        composeRule.onNodeWithTag("thermal_editor_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("thermal_save_anomaly_btn").performScrollTo().performClick()
        composeRule.onNodeWithTag("thermal_status_banner").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("thermal_export_pdf_btn").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun testCalculatorsScreenOpensScadaLabAndGlobalSearchFindsAllFour() {
        val searchHits = listOf("SCADA", "Cloud Project Sync", "3D Rooftop", "Thermal Drone")
        searchHits.forEach { query ->
            assertTrue("GlobalAppSearch should match $query", GlobalAppSearch.search(query).isNotEmpty())
        }
        composeRule.setContent {
            PerfectSimulatorTheme {
                CalculatorsScreen(initialToolId = "scada_telemetry_lab")
            }
        }
        composeRule.onNodeWithTag("scada_telemetry_lab_pane").assertIsDisplayed()
    }
}
