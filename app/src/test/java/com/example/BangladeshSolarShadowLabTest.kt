package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.example.domain.calculators.BangladeshSolarEngine
import com.example.domain.reference.DictionaryLabLinks
import com.example.domain.reference.ElectricalDictionary
import com.example.domain.reference.GlobalAppSearch
import com.example.domain.reference.OpenMeteoWeatherClient
import com.example.ui.screens.BangladeshSolarShadowLabPane
import com.example.ui.screens.CalculatorsScreen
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
class BangladeshSolarShadowLabTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun cities_containsAllTenDivisionalAndKeySitesWith12MonthData() {
        assertEquals(10, BangladeshSolarEngine.cities.size)
        val ids = BangladeshSolarEngine.cities.map { it.id }.toSet()
        listOf(
            "dhaka", "chattogram", "rajshahi", "khulna", "sylhet",
            "barishal", "rangpur", "mymensingh", "coxs_bazar", "cumilla"
        ).forEach { expected ->
            assertTrue("Missing city $expected", ids.contains(expected))
        }
        BangladeshSolarEngine.cities.forEach { city ->
            assertEquals(12, city.monthlyPsh.size)
            assertEquals(12, city.monthlyMaxTempC.size)
            assertEquals(12, city.monthlyRainMm.size)
            assertEquals(12, city.monthlyHumidityPct.size)
            assertTrue(city.lat in 20.5..26.8)
            assertTrue(city.lon in 88.0..92.8)
        }
    }

    @Test
    fun solarPosition_dhakaSolsticesAndSunriseNoonSunsetOrder() {
        val dhaka = BangladeshSolarEngine.cities.first { it.id == "dhaka" }
        val (junSr, junNoon, junSs) = BangladeshSolarEngine.computeSunriseSunset(dhaka.lat, dhaka.lon, 172)
        val (decSr, decNoon, decSs) = BangladeshSolarEngine.computeSunriseSunset(dhaka.lat, dhaka.lon, 355)

        assertTrue("Jun sunrise < noon < sunset", junSr < junNoon && junNoon < junSs)
        assertTrue("Dec sunrise < noon < sunset", decSr < decNoon && decNoon < decSs)
        assertTrue("Summer day longer than winter day", (junSs - junSr) > (decSs - decSr) + 2.0)

        val junNoonPos = BangladeshSolarEngine.computeSolarPosition(dhaka.lat, dhaka.lon, 172, junNoon)
        val decNoonPos = BangladeshSolarEngine.computeSolarPosition(dhaka.lat, dhaka.lon, 355, decNoon)

        assertTrue("Dhaka Jun 21 noon elevation > 85° (was ${junNoonPos.elevationDeg})", junNoonPos.elevationDeg > 85.0)
        assertTrue(
            "Dhaka Dec 21 noon elevation ~42.8° (was ${decNoonPos.elevationDeg})",
            decNoonPos.elevationDeg in 41.0..45.0
        )
    }

    @Test
    fun analyzeShadow_detectsObstacleShadingAndZeroHeightIsClear() {
        val dhaka = BangladeshSolarEngine.cities.first { it.id == "dhaka" }
        val clear = BangladeshSolarEngine.analyzeShadow(
            city = dhaka,
            dayOfYear = 355,
            selectedHourBst = 10.0,
            obstacleHeightM = 0.0,
            obstacleDistanceM = 10.0,
            obstacleBearingDeg = 180.0
        )
        assertEquals(0.0, clear.estimatedAnnualShadeLossPct, 0.001)
        assertEquals(0.0, clear.shadedHoursWinterSolstice, 0.001)

        val shaded = BangladeshSolarEngine.analyzeShadow(
            city = dhaka,
            dayOfYear = 355,
            selectedHourBst = 12.0,
            obstacleHeightM = 18.0,
            obstacleDistanceM = 10.0,
            obstacleBearingDeg = 180.0,
            obstacleWidthDeg = 40.0
        )
        assertTrue("Expected noon winter shading", shaded.hitsArrayNow)
        assertTrue("Expected Dec 21 shaded hours > 0", shaded.shadedHoursWinterSolstice > 0.0)
        assertTrue("Expected annual shade loss > 0%", shaded.estimatedAnnualShadeLossPct > 0.0)
        assertTrue(shaded.currentShadowLengthM > 10.0)
    }

    @Test
    fun rowSpacing_andAnnualCalendar_produceRealisticBangladeshMetrics() {
        val rajshahi = BangladeshSolarEngine.cities.first { it.id == "rajshahi" }
        val sylhet = BangladeshSolarEngine.cities.first { it.id == "sylhet" }

        val spacing = BangladeshSolarEngine.computeRowSpacing(
            city = rajshahi,
            moduleSlopeLengthM = 2.28,
            tiltDeg = 20.0,
            designHourBst = 9.0
        )
        assertTrue(spacing.isValid)
        assertTrue("Pitch must exceed collector projection", spacing.minRowPitchM > spacing.collectorProjM)
        assertTrue("GCR out of range: ${spacing.groundCoverageRatio}", spacing.groundCoverageRatio in 0.1..1.0)

        val rajCal = BangladeshSolarEngine.buildAnnualCalendar(rajshahi, 80.0)
        val sylCal = BangladeshSolarEngine.buildAnnualCalendar(sylhet, 80.0)
        assertEquals(12, rajCal.size)
        assertEquals(12, sylCal.size)

        val rajAvgPsh = rajCal.map { it.pshKwhM2Day }.average()
        val sylAvgPsh = sylCal.map { it.pshKwhM2Day }.average()
        assertTrue("Rajshahi ($rajAvgPsh) should have higher annual PSH than Sylhet ($sylAvgPsh)", rajAvgPsh > sylAvgPsh)
    }

    @Test
    fun openMeteoParser_parsesCurrentHourlyAndDailyPsh() {
        val sampleJson = """
            {
              "current": {
                "time": "2026-04-15T11:30",
                "temperature_2m": 33.4,
                "relative_humidity_2m": 61,
                "cloud_cover": 22,
                "wind_speed_10m": 11.2,
                "shortwave_radiation": 785.0,
                "weather_code": 1
              },
              "hourly": {
                "time": ["2026-04-15T06:00", "2026-04-15T12:00"],
                "shortwave_radiation": [80.0, 890.0],
                "direct_normal_irradiance": [120.0, 740.0],
                "diffuse_radiation": [35.0, 150.0],
                "temperature_2m": [25.0, 34.0],
                "cloud_cover": [10.0, 20.0]
              },
              "daily": {
                "time": ["2026-04-15"],
                "shortwave_radiation_sum": [18.0],
                "temperature_2m_max": [35.2],
                "temperature_2m_min": [24.1],
                "precipitation_probability_max": [15],
                "uv_index_max": [9.4],
                "sunrise": ["2026-04-15T05:37"],
                "sunset": ["2026-04-15T18:20"],
                "weather_code": [1]
              }
            }
        """.trimIndent()

        val parsed = OpenMeteoWeatherClient.parseOpenMeteoJson("Dhaka", sampleJson)
        assertEquals("Dhaka", parsed.cityName)
        assertEquals(33.4, parsed.currentTempC, 0.01)
        assertEquals(61, parsed.currentHumidityPct)
        assertEquals(22, parsed.currentCloudPct)
        assertEquals(785.0, parsed.currentGhiWm2, 0.01)
        assertEquals("Mainly Clear", parsed.weatherLabel)
        assertEquals(2, parsed.todayHourly.size)
        assertEquals("12:00", parsed.todayHourly[1].hourLabel)
        assertEquals(1, parsed.dailyForecast.size)
        assertEquals(5.0, parsed.dailyForecast[0].pshKwhM2Day, 0.001)
        assertEquals("05:37", parsed.dailyForecast[0].sunrise)
        assertEquals("18:20", parsed.dailyForecast[0].sunset)
    }

    @Test
    fun dictionaryAndSearch_coverAllBangladeshSolarTermsAndLab() {
        val bdHits = GlobalAppSearch.search("Bangladesh", limitPerKind = 6)
        assertTrue(bdHits.any { it.payloadId == "bd_solar_shadow_lab" })
        val shadowHits = GlobalAppSearch.search("Shadow", limitPerKind = 6)
        assertTrue(shadowHits.any { it.payloadId == "bd_solar_shadow_lab" })

        val newIds = listOf(
            "solar_azimuth", "solar_elevation", "row_pitch_pv",
            "inter_row_shading", "ghi_dni_dhi", "peak_sun_hours"
        )
        newIds.forEach { id ->
            val entry = ElectricalDictionary.entries.firstOrNull { it.id == id }
            assertNotNull("Missing dictionary entry $id", entry)
            val link = DictionaryLabLinks.findLabForEntry(entry!!)
            assertNotNull("Missing lab link for $id", link)
            assertEquals("calc:bd_solar_shadow_lab", link!!.toolKey)
        }
    }

    @Test
    fun bdSolarShadowLabPane_switchesCitiesTabsSavesPresetAndHandsOff() {
        var savedLabel: String? = null
        var handoffTarget: String? = null

        composeTestRule.setContent {
            PerfectSimulatorTheme {
                BangladeshSolarShadowLabPane(
                    onSavePreset = { _, label, _, _ -> savedLabel = label },
                    onHandoffToLab = { target, _ -> handoffTarget = target }
                )
            }
        }

        composeTestRule.onNodeWithTag("bd_solar_shadow_lab_pane").assertIsDisplayed()
        composeTestRule.onNodeWithTag("bd_shadow_result_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("bd_shadow_compass_chart").assertIsDisplayed()

        // Switch city & month
        composeTestRule.onNodeWithTag("bd_city_rajshahi").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("bd_month_6").performScrollTo().performClick()

        // Save preset
        composeTestRule.onNodeWithTag("bd_save_preset_btn").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("save_preset_name_input").performTextInput("Rajshahi Roof")
        composeTestRule.onNodeWithTag("confirm_save_preset_btn").performClick()
        assertEquals("Rajshahi Roof", savedLabel)

        // Handoff to MPPT Lab
        composeTestRule.onNodeWithTag("bd_handoff_mppt").performScrollTo().performClick()
        assertEquals("mppt_lab", handoffTarget)

        // Switch to Sun Path & Row tab
        composeTestRule.onNodeWithTag("bd_tab_sun_path").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("bd_sun_path_chart").assertIsDisplayed()
        composeTestRule.onNodeWithTag("bd_row_spacing_card").performScrollTo().assertIsDisplayed()

        // Switch to Solar Calendar tab
        composeTestRule.onNodeWithTag("bd_tab_calendar").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("bd_calendar_chart").assertIsDisplayed()
        composeTestRule.onNodeWithTag("bd_cal_row_4").performScrollTo().performClick()

        // Switch to Live Weather tab
        composeTestRule.onNodeWithTag("bd_tab_weather").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("bd_fetch_weather_btn").assertIsDisplayed()
    }

    @Test
    fun calculatorsScreen_opensBdSolarShadowLabViaInitialToolId() {
        composeTestRule.setContent {
            PerfectSimulatorTheme {
                CalculatorsScreen(initialToolId = "bd_solar_shadow_lab")
            }
        }
        composeTestRule.onNodeWithTag("bd_solar_shadow_lab_pane").assertIsDisplayed()
    }
}
