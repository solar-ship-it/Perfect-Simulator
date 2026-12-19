package com.example

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import com.example.domain.model.ComponentCategory
import com.example.domain.model.SimulationSupportLevel
import com.example.domain.registry.ComponentLibraryRegistry
import com.example.domain.registry.ComponentSearchFilter
import com.example.domain.registry.ComponentSortMode
import com.example.domain.registry.PinCountFilter
import com.example.ui.screens.QuickComponentPalettePanel
import com.example.ui.theme.PerfectSimulatorTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ComponentPaletteFilterTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `advancedSearch supports multi-token queries, shorthand aliases, and relevance sorting`() {
        val cbMatches = ComponentLibraryRegistry.advancedSearch(
            ComponentSearchFilter(query = "cb")
        )
        assertTrue(cbMatches.any { it.typeId == "circuit_breaker" })
        assertTrue(cbMatches.any { it.typeId == "mcb" })

        val threePhaseMotors = ComponentLibraryRegistry.advancedSearch(
            ComponentSearchFilter(query = "3ph motor")
        )
        assertTrue(threePhaseMotors.isNotEmpty())
        assertTrue(threePhaseMotors.all { spec ->
            val blob = "${spec.name} ${spec.typeId} ${spec.description} ${spec.datasheetSummary}".lowercase()
            blob.contains("motor")
        })

        // Exact refPrefix/name match ranks Resistor first for query "R"
        val rRanked = ComponentLibraryRegistry.advancedSearch(
            ComponentSearchFilter(query = "R", sortMode = ComponentSortMode.RELEVANCE)
        )
        assertEquals("resistor", rRanked.first().typeId)
    }

    @Test
    fun `advancedSearch filters by multi-category, simulation engine, switchable state, and pin count`() {
        val multiCat = ComponentLibraryRegistry.advancedSearch(
            ComponentSearchFilter(
                selectedCategories = setOf(
                    ComponentCategory.AC_DC_SOURCES,
                    ComponentCategory.PROTECTION_DISTRIBUTION
                )
            )
        )
        assertTrue(multiCat.any { it.category == ComponentCategory.AC_DC_SOURCES })
        assertTrue(multiCat.any { it.category == ComponentCategory.PROTECTION_DISTRIBUTION })
        assertTrue(multiCat.all {
            it.category == ComponentCategory.AC_DC_SOURCES || it.category == ComponentCategory.PROTECTION_DISTRIBUTION
        })

        val switchableTwoPin = ComponentLibraryRegistry.advancedSearch(
            ComponentSearchFilter(
                switchableOnly = true,
                pinCountFilter = PinCountFilter.TWO_PIN,
                supportLevels = setOf(SimulationSupportLevel.FULL_MNA)
            )
        )
        assertTrue(switchableTwoPin.any { it.typeId == "circuit_breaker" })
        assertTrue(switchableTwoPin.all {
            ComponentLibraryRegistry.isSwitchable(it) &&
                it.pins.size == 2 &&
                it.supportLevel == SimulationSupportLevel.FULL_MNA
        })

        val counts = ComponentLibraryRegistry.categoryCounts(ComponentSearchFilter())
        assertEquals(ComponentLibraryRegistry.getAllComponents().size, counts.values.sum())
    }

    @Test
    fun `palette search bar clears queries, filters multi-category, toggles advanced drawer, and places part`() {
        val total = ComponentLibraryRegistry.getAllComponents().size
        var placedTypeId: String? = null

        composeRule.setContent {
            PerfectSimulatorTheme {
                QuickComponentPalettePanel(
                    onPlaceComponent = { placedTypeId = it },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("palette_result_count_text").assertTextContains("$total of $total", substring = true)

        // Search input + clear button
        composeRule.onNodeWithTag("palette_search_input").performTextInput("circuit breaker")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("palette_place_circuit_breaker").assertIsDisplayed()
        composeRule.onNodeWithTag("palette_clear_search_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("palette_result_count_text").assertTextContains("$total of $total", substring = true)

        // Multi-select category filtering (Sources B + Protection H)
        composeRule.onNodeWithTag("palette_cat_B").performScrollTo().performClick()
        composeRule.onNodeWithTag("palette_cat_H").performScrollTo().performClick()
        composeRule.waitForIdle()
        val combinedExpected = ComponentLibraryRegistry.advancedSearch(
            ComponentSearchFilter(
                selectedCategories = setOf(
                    ComponentCategory.AC_DC_SOURCES,
                    ComponentCategory.PROTECTION_DISTRIBUTION
                )
            )
        ).size
        composeRule.onNodeWithTag("palette_result_count_text").assertTextContains("$combinedExpected of $total", substring = true)

        // Open advanced filter drawer and toggle ON/OFF Switchable + 2-Pin
        composeRule.onNodeWithTag("palette_filter_toggle_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("palette_advanced_filters_panel").assertIsDisplayed()
        composeRule.onNodeWithTag("palette_filter_switchable").performScrollTo().performClick()
        composeRule.onNodeWithTag("palette_pins_TWO_PIN").performScrollTo().performClick()
        // Close filter drawer so the filtered list has full viewport height
        composeRule.onNodeWithTag("palette_filter_toggle_btn").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("palette_component_list")
            .performScrollToNode(hasTestTag("palette_place_mcb"))
        composeRule.onNodeWithTag("palette_place_mcb").performClick()
        composeRule.waitForIdle()
        assertEquals("mcb", placedTypeId)
    }

    @Test
    fun `palette shows empty state and resets all filters via empty CTA`() {
        val total = ComponentLibraryRegistry.getAllComponents().size

        composeRule.setContent {
            PerfectSimulatorTheme {
                QuickComponentPalettePanel(
                    onPlaceComponent = {},
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("palette_search_input").performTextInput("zzzz_nonexistent_part")
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("palette_result_count_text").assertTextContains("0 of $total", substring = true)
        composeRule.onNodeWithTag("palette_empty_state").assertIsDisplayed()
        composeRule.onNodeWithTag("palette_empty_reset_btn").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("palette_result_count_text").assertTextContains("$total of $total", substring = true)
    }

    @Test
    fun `component family categorization covers resistors capacitors inductors transistors and opamps`() {
        val counts = ComponentLibraryRegistry.familyCounts(ComponentSearchFilter())
        assertTrue((counts[com.example.domain.registry.ComponentFamily.RESISTORS] ?: 0) >= 3)
        assertTrue((counts[com.example.domain.registry.ComponentFamily.CAPACITORS] ?: 0) >= 3)
        assertTrue((counts[com.example.domain.registry.ComponentFamily.INDUCTORS] ?: 0) >= 2)
        assertTrue((counts[com.example.domain.registry.ComponentFamily.TRANSISTORS] ?: 0) >= 5)
        assertTrue((counts[com.example.domain.registry.ComponentFamily.OPAMPS] ?: 0) >= 3)

        val opampHits = ComponentLibraryRegistry.advancedSearch(ComponentSearchFilter(query = "op-amp"))
        assertTrue(opampHits.any { it.typeId == "opamp" })
        val capHits = ComponentLibraryRegistry.advancedSearch(ComponentSearchFilter(query = "cap"))
        assertTrue(capHits.any { it.typeId == "capacitor" })
        val indHits = ComponentLibraryRegistry.advancedSearch(ComponentSearchFilter(query = "ind"))
        assertTrue(indHits.any { it.typeId == "inductor" })
    }

    @Test
    fun `sidebar family chips filter core categories and toggle collapsible section headers`() {
        var placedTypeId: String? = null
        var closed = false

        composeRule.setContent {
            PerfectSimulatorTheme {
                QuickComponentPalettePanel(
                    onPlaceComponent = { placedTypeId = it },
                    onClose = { closed = true },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        composeRule.waitForIdle()

        // Filter to Op-Amps family
        composeRule.onNodeWithTag("palette_family_opamps").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("palette_section_header_OPAMPS").assertIsDisplayed()
        composeRule.onNodeWithTag("palette_place_opamp").assertIsDisplayed()

        // Collapse and re-expand section header
        composeRule.onNodeWithTag("palette_section_header_OPAMPS").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("palette_section_header_OPAMPS").performClick()
        composeRule.waitForIdle()

        // Switch to Transistors and place MOSFET
        composeRule.onNodeWithTag("palette_family_transistors").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("palette_section_header_TRANSISTORS").assertIsDisplayed()
        composeRule.onNodeWithTag("palette_component_list")
            .performScrollToNode(hasTestTag("palette_place_mosfet_n"))
        composeRule.onNodeWithTag("palette_place_mosfet_n").performClick()
        assertEquals("mosfet_n", placedTypeId)

        // Close button works
        composeRule.onNodeWithTag("palette_close_btn").performClick()
        assertTrue(closed)
    }
}
