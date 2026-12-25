package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import com.example.data.settings.RecentToolRecord
import com.example.domain.calculators.BooleanLogicEngine
import com.example.domain.calculators.LogicCellValue
import com.example.domain.registry.CircuitTemplates
import com.example.ui.screens.CalculatorsScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.PerfectSimulatorTheme
import org.junit.Assert.assertEquals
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
class BooleanKmapAndFavoritesTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `boolean engine evaluates parses and simplifies sop and pos with dont cares`() {
        // 3-var Majority: AB + BC + AC -> minterms 3, 5, 6, 7
        val majEval = BooleanLogicEngine.evaluateExpression("AB + BC + AC", 3)
        assertNull(majEval.error)
        assertNotNull(majEval.values)
        val majRes = BooleanLogicEngine.analyze(majEval.values!!, 3)
        assertEquals(listOf(3, 5, 6, 7), majRes.minterms)
        assertEquals(listOf(0, 1, 2, 4), majRes.maxterms)
        assertEquals(3, majRes.sopGroups.size)
        assertEquals(6, majRes.sopLiteralCount)

        // Verify minimized SOP & POS round-trip identically on all 8 rows
        val sopVerify = BooleanLogicEngine.evaluateExpression(majRes.sopExpression, 3)
        assertEquals(majRes.values, sopVerify.values)
        val posVerify = BooleanLogicEngine.evaluateExpression(majRes.posExpression, 3)
        assertEquals(majRes.values, posVerify.values)

        // 4-var BCD 7-Segment 'a' with don't cares 10..15 -> minimal SOP = A + C + BD + B'D' (6 literals)
        val segEval = BooleanLogicEngine.evaluateExpression(
            rawExpression = "A + C + BD + B'D'",
            varCount = 4,
            existingDontCares = setOf(10, 11, 12, 13, 14, 15)
        )
        assertNull(segEval.error)
        val segRes = BooleanLogicEngine.analyze(segEval.values!!, 4)
        assertEquals(6, segRes.dontCares.size)
        assertTrue("Expected <= 4 SOP groups for 7-seg 'a', got ${segRes.sopGroups}", segRes.sopGroups.size <= 4)
        assertTrue("Expected <= 6 literals for 7-seg 'a', got ${segRes.sopLiteralCount}", segRes.sopLiteralCount <= 6)

        // Verify simplified expression matches every non-X row
        val segVerify = BooleanLogicEngine.evaluateExpression(segRes.sopExpression, 4)
        assertNull(segVerify.error)
        for (m in 0 until 10) {
            assertEquals("Mismatch at m$m", segRes.values[m], segVerify.values!![m])
        }

        // Edge cases: all 0, all 1, invalid syntax
        val allZero = BooleanLogicEngine.analyze(List(4) { LogicCellValue.ZERO }, 2)
        assertEquals("0", allZero.sopExpression)
        assertEquals("0", allZero.posExpression)

        val allOne = BooleanLogicEngine.analyze(List(4) { LogicCellValue.ONE }, 2)
        assertEquals("1", allOne.sopExpression)
        assertEquals("1", allOne.posExpression)

        val invalid = BooleanLogicEngine.evaluateExpression("A + (B * Z)", 2)
        assertNotNull(invalid.error)
        assertNull(invalid.values)

        // Gray code ordering for 4-var K-map
        assertEquals(listOf(0, 1, 3, 2), BooleanLogicEngine.rowGrayCodes(4))
        assertEquals(listOf(0, 1, 3, 2), BooleanLogicEngine.colGrayCodes(4))
        assertEquals(15, BooleanLogicEngine.mintermAt(4, 3, 3))
    }

    @Test
    fun `boolean kmap lab switches tabs applies expression and pins tool`() {
        var toggledKey: String? = null
        var recordedPair: Pair<String, String>? = null

        composeRule.setContent {
            PerfectSimulatorTheme(themeMode = AppThemeMode.DARK_LAB) {
                CalculatorsScreen(
                    onToggleFavoriteTool = { toggledKey = it },
                    onRecordRecentTool = { k, t -> recordedPair = k to t }
                )
            }
        }

        composeRule.onNodeWithTag("calculators_grid").performScrollToKey("boolean_kmap_lab")
        composeRule.onNodeWithTag("calc_grid_card_boolean_kmap_lab").performClick()

        composeRule.onNodeWithTag("kmap_cell_0").assertIsDisplayed()
        composeRule.onNodeWithTag("kmap_cell_0").performClick()

        // Pin via star button
        composeRule.onNodeWithTag("tool_favorite_btn").performClick()
        assertEquals("calc:boolean_kmap_lab", toggledKey)
        assertEquals("calc:boolean_kmap_lab", recordedPair?.first)

        // Switch to Truth Table tab
        composeRule.onNodeWithTag("logic_tab_table").performClick()
        composeRule.onNodeWithTag("truth_table_card").assertIsDisplayed()

        // Switch to Expression tab, switch to 2V, apply XOR
        composeRule.onNodeWithTag("logic_tab_expr").performClick()
        composeRule.onNodeWithTag("logic_vars_2").performClick()
        composeRule.onNodeWithTag("logic_expr_input").performTextClearance()
        composeRule.onNodeWithTag("logic_expr_input").performTextInput("A ^ B")
        composeRule.onNodeWithTag("logic_apply_expr_btn").performClick()
        composeRule.onNodeWithTag("copy_sop_btn").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `home screen displays pinned favorites and recent tools and dispatches clicks`() {
        val opened = mutableListOf<String>()
        var cleared = false

        composeRule.setContent {
            PerfectSimulatorTheme(themeMode = AppThemeMode.LIGHT_BLUEPRINT) {
                HomeScreen(
                    activeProject = CircuitTemplates.rcLowPassFilter(),
                    recentProjects = emptyList(),
                    favoriteToolKeys = listOf("calc:boolean_kmap_lab"),
                    recentTools = listOf(RecentToolRecord("conv:special_ip_cidr", "IPv4 / CIDR")),
                    onOpenToolKey = { opened.add(it) },
                    onClearRecentTools = { cleared = true },
                    onNewBlankProject = {},
                    onOpenDesigner = {},
                    onOpenTemplate = { _, _ -> },
                    onOpenProject = {},
                    onOpenTemplatesGallery = {},
                    onNavigateRoute = {}
                )
            }
        }

        composeRule.onNodeWithTag("home_lazy_list").performScrollToKey("pinned_tools_section")
        composeRule.onNodeWithTag("home_pinned_tools_row").assertIsDisplayed()
        composeRule.onNodeWithTag("home_fav_tool_boolean_kmap_lab").performClick()

        composeRule.onNodeWithTag("home_lazy_list").performScrollToKey("recent_tools_section")
        composeRule.onNodeWithTag("home_recent_tool_special_ip_cidr").performClick()
        assertEquals(listOf("calc:boolean_kmap_lab", "conv:special_ip_cidr"), opened)

        composeRule.onNodeWithTag("home_clear_recent_tools_btn").performClick()
        assertTrue(cleared)
    }
}
