package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.test.performTextInput
import com.example.domain.calculators.DevUtilsEngine
import com.example.domain.reference.GlobalAppSearch
import com.example.domain.reference.GlobalSearchHit
import com.example.domain.reference.GlobalSearchKind
import com.example.domain.registry.CircuitTemplates
import com.example.ui.screens.CalculatorsScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.PerfectSimulatorTheme
import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DevUtilsAndGlobalSearchTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `regex engine finds matches captures groups and reports invalid patterns`() {
        val ipv4 = DevUtilsEngine.regexPresets.first { it.id == "ipv4" }
        val res = DevUtilsEngine.testRegex(ipv4.pattern, ipv4.sampleText)
        assertNull(res.error)
        assertEquals(listOf("192.168.1.1", "8.8.8.8", "10.20.30.40"), res.matches.map { it.value })

        val semver = DevUtilsEngine.regexPresets.first { it.id == "semver" }
        val semRes = DevUtilsEngine.testRegex(semver.pattern, semver.sampleText)
        assertNull(semRes.error)
        assertEquals(3, semRes.matches.size)
        assertEquals(listOf("1", "2", "0", ""), semRes.matches[0].groups)

        val bad = DevUtilsEngine.testRegex("[unclosed", "test")
        assertNotNull(bad.error)
        assertTrue(bad.matches.isEmpty())
    }

    @Test
    fun `json formatter validates pretty prints minifies and catches trailing commas`() {
        val valid = DevUtilsEngine.formatJson("""{"a":1,"b":[true,null,"hi"]}""", indentSpaces = 2)
        assertNull(valid.error)
        assertNotNull(valid.formatted)
        assertEquals("""{"a":1,"b":[true,null,"hi"]}""", valid.minified)
        assertEquals(2, valid.keyCount)
        assertEquals(1, valid.objectCount)
        assertEquals(1, valid.arrayCount)

        val broken = DevUtilsEngine.formatJson("""{"a": 1, "b": 2,}""")
        assertNotNull(broken.error)
        assertNull(broken.formatted)
        assertTrue(broken.error!!.contains("comma", ignoreCase = true))
    }

    @Test
    fun `cron parser evaluates schedules and computes next 5 runs`() {
        val refCal = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 25, 10, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val every5 = DevUtilsEngine.parseCron("*/5 * * * *", referenceTimeMs = refCal.timeInMillis)
        assertTrue(every5.isValid)
        assertEquals(5, every5.nextRuns.size)
        assertTrue(every5.description.contains("Every 5 minutes"))

        val weekdays = DevUtilsEngine.parseCron("30 8 * * 1-5", referenceTimeMs = refCal.timeInMillis)
        assertTrue(weekdays.isValid)
        assertEquals(5, weekdays.nextRuns.size)
        assertTrue(weekdays.description.contains("weekdays"))

        val invalid = DevUtilsEngine.parseCron("99 * * * *")
        assertFalse(invalid.isValid)
        assertNotNull(invalid.error)
    }

    @Test
    fun `global app search finds tools converters templates dictionary and parts`() {
        val regexHits = GlobalAppSearch.search("regex")
        assertTrue(regexHits.any { it.kind == GlobalSearchKind.CALCULATOR && it.payloadId == "cse_dev_utils_lab" })

        val ipv6Hits = GlobalAppSearch.search("IPv6")
        assertTrue(ipv6Hits.any { it.kind == GlobalSearchKind.CALCULATOR && it.payloadId == "cse_ipv6_ports_lab" })
        assertTrue(ipv6Hits.any { it.kind == GlobalSearchKind.DICTIONARY })

        val resHits = GlobalAppSearch.search("Resistor")
        assertTrue(resHits.any { it.kind == GlobalSearchKind.COMPONENT })
    }

    @Test
    fun `dev utils lab switches regex json and cron tabs cleanly`() {
        composeRule.setContent {
            PerfectSimulatorTheme(themeMode = AppThemeMode.DARK_LAB) {
                CalculatorsScreen()
            }
        }

        composeRule.onNodeWithTag("calculators_grid").performScrollToKey("cse_dev_utils_lab")
        composeRule.onNodeWithTag("calc_grid_card_cse_dev_utils_lab").performClick()

        composeRule.onNodeWithTag("regex_matches_card").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("dev_tab_json").performClick()
        composeRule.onNodeWithTag("json_output_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("copy_json_output_btn").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("dev_tab_cron").performClick()
        composeRule.onNodeWithTag("cron_runs_card").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `home unified search filters and dispatches selected hit`() {
        var clickedHit: GlobalSearchHit? = null
        composeRule.setContent {
            PerfectSimulatorTheme(themeMode = AppThemeMode.LIGHT_BLUEPRINT) {
                HomeScreen(
                    activeProject = CircuitTemplates.rcLowPassFilter(),
                    recentProjects = emptyList(),
                    onOpenSearchHit = { clickedHit = it },
                    onNewBlankProject = {},
                    onOpenDesigner = {},
                    onOpenTemplate = { _, _ -> },
                    onOpenProject = {},
                    onOpenTemplatesGallery = {},
                    onNavigateRoute = {}
                )
            }
        }

        composeRule.onNodeWithTag("home_global_search_input").performTextInput("Regex")
        composeRule.onNodeWithTag("home_search_results_card").assertIsDisplayed()
        composeRule.onNodeWithTag("home_search_hit_calc:cse_dev_utils_lab").performClick()

        assertNotNull(clickedHit)
        assertEquals(GlobalSearchKind.CALCULATOR, clickedHit?.kind)
        assertEquals("cse_dev_utils_lab", clickedHit?.payloadId)
    }
}
