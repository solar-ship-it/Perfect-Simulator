package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.data.storage.CompanyBrandingProfile
import com.example.data.storage.RccLayoutPdfExporter
import com.example.domain.calculators.ObstacleKind
import com.example.domain.calculators.PanelOrientation
import com.example.domain.calculators.RccLayoutInput
import com.example.domain.calculators.RccMountingType
import com.example.domain.calculators.RccSolarLayoutEngine
import com.example.domain.calculators.RoofObstacle
import com.example.domain.calculators.ShadeSeason
import com.example.domain.reference.GlobalAppSearch
import com.example.domain.registry.CircuitTemplates
import com.example.ui.screens.CalculatorsScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.RccSolarLayoutPane
import com.example.ui.theme.PerfectSimulatorTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi", shadows = [TestShadowPdfDocument::class])
class RccSolarLayoutLabTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun engine_solarAnglesAndShadeFreePitchArePhysicallyConsistent() {
        val morning = RccSolarLayoutEngine.computeSolarAngles(23.81, ShadeSeason.WINTER_SOLSTICE.dayOfYear, 9.0)
        val noon = RccSolarLayoutEngine.computeSolarAngles(23.81, ShadeSeason.WINTER_SOLSTICE.dayOfYear, 12.0)
        val afternoon = RccSolarLayoutEngine.computeSolarAngles(23.81, ShadeSeason.WINTER_SOLSTICE.dayOfYear, 15.0)

        assertTrue(noon.elevationDeg > morning.elevationDeg)
        assertTrue(noon.elevationDeg > afternoon.elevationDeg)
        // Morning sun is East-South -> shadow casts West (-X)
        assertTrue("Morning shadow should point West", morning.shadowDxPerM < 0.0)
        // Afternoon sun is West-South -> shadow casts East (+X)
        assertTrue("Afternoon shadow should point East", afternoon.shadowDxPerM > 0.0)

        val pitchLowTilt = RccSolarLayoutEngine.computeShadeFreePitchM(2.278, 10.0, 23.81)
        val pitchHighTilt = RccSolarLayoutEngine.computeShadeFreePitchM(2.278, 25.0, 23.81)
        assertTrue("Higher tilt requires wider shade-free row pitch", pitchHighTilt > pitchLowTilt)
    }

    @Test
    fun engine_placesPanelsAvoidsObstaclesAndComputesStructuralLoad() {
        val input = RccLayoutInput(
            roofLengthM = 24.0,
            roofWidthM = 16.0,
            mountingType = RccMountingType.BALLAST,
            orientation = PanelOrientation.PORTRAIT,
            windSpeedMs = 45.0,
            season = ShadeSeason.WINTER_SOLSTICE,
            sunHour = 9.0,
            obstacles = listOf(
                RoofObstacle("obs1", "Tank", ObstacleKind.WATER_TANK, 10.0, 6.0, 4.0, 4.0, 3.5)
            )
        )
        val res = RccSolarLayoutEngine.calculate(input)
        assertTrue("Should place panels on 24x16m RCC roof", res.totalModules > 15)
        assertTrue("System kWp should match module count", res.systemCapacityKwp > 8.0)
        assertTrue("Ballast blocks should be positive for no-drill RCC", res.bom.ballastBlocks > 0)
        assertTrue("Parapet & tank shadows should exist", res.shadows.isNotEmpty())
        assertTrue("Uniform load should be positive", res.uniformLoadKnPerM2 > 0.1)

        // Ensure no panel overlaps the obstacle physical footprint
        val obs = input.obstacles.first()
        res.placedModules.forEach { m ->
            val overlaps = m.xM + m.widthM > obs.xM && m.xM < obs.xM + obs.widthM &&
                m.yM + m.depthM > obs.yM && m.yM < obs.yM + obs.depthM
            assertTrue("Module (${m.row},${m.col}) should not overlap tank", !overlaps)
        }

        // Elevated pergola clears low parapet shading & uses zero ballast
        val pergola = RccSolarLayoutEngine.calculate(input.copy(mountingType = RccMountingType.PERGOLA))
        assertEquals(0, pergola.bom.ballastBlocks)
        assertTrue(pergola.bom.anchorBolts > 0)

        // Auto-excluding heavy shade never increases module count
        val skipped = RccSolarLayoutEngine.calculate(input.copy(autoExcludeHeavyShade = true))
        assertTrue(skipped.totalModules <= res.totalModules)
    }

    @Test
    fun pane_rendersCanvasSwitchesTabsAddsObstacleAndSendsToBoq() {
        var handoffTarget: String? = null
        var handoffKw: String? = null
        var handoffShade: String? = null
        composeRule.setContent {
            PerfectSimulatorTheme {
                RccSolarLayoutPane(
                    onHandoffToLab = { target, prefill ->
                        handoffTarget = target
                        handoffKw = prefill["arrayKw"]
                        handoffShade = prefill["shadeLossPct"]
                    }
                )
            }
        }
        composeRule.onNodeWithTag("rcc_solar_layout_pane").assertIsDisplayed()
        composeRule.onNodeWithTag("rcc_layout_canvas").assertIsDisplayed()
        composeRule.onNodeWithTag("rcc_season_equinox").performScrollTo().performClick()
        composeRule.onNodeWithTag("rcc_summary_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("rcc_structural_verdict").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("rcc_monthly_shade_chart").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("rcc_save_layout_btn").performScrollTo().performClick()
        composeRule.onNodeWithTag("rcc_confirm_save_layout_btn").performScrollTo().performClick()
        composeRule.onNodeWithTag("rcc_status_banner").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("rcc_export_pdf_btn").performScrollTo().assertIsDisplayed()
        composeRule.waitForIdle()

        // Switch through tabs and add an obstacle inline
        composeRule.onNodeWithTag("rcc_tab_row").performScrollTo()
        composeRule.onNodeWithTag("rcc_tab_pv_pitch").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("rcc_orient_landscape").performScrollTo().performClick()
        composeRule.onNodeWithTag("rcc_tab_row").performScrollTo()
        composeRule.onNodeWithTag("rcc_tab_obstacles").performScrollTo().performClick()
        composeRule.onNodeWithTag("rcc_add_obs_ac_chiller").performScrollTo().performClick()
        composeRule.onNodeWithTag("rcc_obs_editor_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("rcc_obs_save_btn").performScrollTo().performClick()

        // Switch to BOM & Spec tab and trigger BOQ & ROI handoffs
        composeRule.onNodeWithTag("rcc_tab_row").performScrollTo()
        composeRule.onNodeWithTag("rcc_tab_bom_spec").performScrollTo().performClick()
        composeRule.onNodeWithTag("rcc_bom_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("rcc_send_boq_btn").performScrollTo().performClick()
        assertEquals("solar_boq_tender_lab", handoffTarget)
        assertTrue(!handoffKw.isNullOrBlank())
        assertTrue(!handoffShade.isNullOrBlank())

        composeRule.onNodeWithTag("rcc_send_roi_btn").performScrollTo().performClick()
        assertEquals("solar_roi_lab", handoffTarget)
        assertTrue(!handoffKw.isNullOrBlank())
        assertTrue(!handoffShade.isNullOrBlank())
    }

    @Test
    fun homeAndSearch_launchRccSolarLayoutLab() {
        assertTrue(GlobalAppSearch.search("RCC").any { it.payloadId == "rcc_solar_layout_lab" })
        var openedKey: String? = null
        composeRule.setContent {
            PerfectSimulatorTheme {
                HomeScreen(
                    activeProject = CircuitTemplates.solarBatterySystem(),
                    recentProjects = emptyList(),
                    onOpenToolKey = { openedKey = it },
                    onNewBlankProject = {},
                    onOpenDesigner = {},
                    onOpenTemplate = { _, _ -> },
                    onOpenProject = {},
                    onOpenTemplatesGallery = {},
                    onNavigateRoute = {}
                )
            }
        }
        composeRule.onNodeWithTag("home_nav_solar_design_tools").performScrollTo().performClick()
        assertEquals("calc:solar_design_tools_hub", openedKey)
    }

    @Test
    fun calculatorsScreen_opensRccSolarLayoutLab() {
        composeRule.setContent {
            PerfectSimulatorTheme {
                CalculatorsScreen(initialToolId = "rcc_solar_layout_lab")
            }
        }
        composeRule.onNodeWithTag("rcc_solar_layout_pane").assertIsDisplayed()
    }

    @Test
    fun monthlyShadeProfile_andPdfExporterPersistAndGeneratePdf() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val input = RccLayoutInput()
        val result = RccSolarLayoutEngine.calculate(input)
        val profile = RccSolarLayoutEngine.computeMonthlyShadeProfile(input)
        assertEquals(12, profile.size)
        assertEquals("Jan", profile.first().monthLabel)
        assertEquals("Dec", profile.last().monthLabel)
        assertTrue("Dec midday elevation should be lower than Jun", profile[11].middayElevDeg < profile[5].middayElevDeg)

        val saved = RccLayoutPdfExporter.saveLayout(context, "Unit Test Roof", input, result).getOrThrow()
        assertTrue(RccLayoutPdfExporter.loadLayouts(context).any { it.id == saved.id })
        val pdf = RccLayoutPdfExporter.exportPdfToFile(
            context = context,
            layoutName = "Unit Test Roof",
            input = input,
            result = result,
            monthlyProfile = profile,
            branding = CompanyBrandingProfile(companyName = "Apex Solar"),
            logoBitmap = null
        )
        assertTrue("RCC layout PDF should exist and be non-empty", pdf.exists() && pdf.length() > 0L)
        RccLayoutPdfExporter.deleteLayout(context, saved.id)
    }
}
