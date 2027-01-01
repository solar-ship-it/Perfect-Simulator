package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.data.storage.NetMeteringApplicationMeta
import com.example.data.storage.NetMeteringApprovalPdfExporter
import com.example.data.storage.SingleLineDiagramPdfExporter
import com.example.data.storage.SldProjectMeta
import com.example.domain.calculators.BessDispatchEngine
import com.example.domain.calculators.BessDispatchInput
import com.example.domain.calculators.BoqTenderPricingEngine
import com.example.domain.calculators.SubstationProtectionEngine
import com.example.domain.calculators.SubstationProtectionInput
import com.example.domain.calculators.TenderBoqInput
import com.example.domain.reference.DictionaryLabLinks
import com.example.domain.reference.ElectricalDictionary
import com.example.domain.reference.GlobalAppSearch
import com.example.domain.registry.MotorAndSubstationTemplates
import com.example.ui.screens.BessDispatchLabPane
import com.example.ui.screens.CalculatorsScreen
import com.example.ui.screens.SiteInspectionInspectorPane
import com.example.ui.screens.SolarAuditLabPane
import com.example.ui.screens.SolarBoqTenderPane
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
        composeRule.onNodeWithTag("tender_capacity_input").assertIsDisplayed()
        composeRule.onNodeWithTag("tender_summary_card").assertIsDisplayed()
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
}
