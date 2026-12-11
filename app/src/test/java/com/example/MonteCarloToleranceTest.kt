package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import com.example.domain.calculators.MonteCarloEngine
import com.example.domain.calculators.MonteCarloTopology
import com.example.domain.calculators.ToleranceDistribution
import com.example.domain.registry.CircuitTemplates
import com.example.ui.screens.CalculatorsScreen
import com.example.ui.theme.PerfectSimulatorTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MonteCarloToleranceTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `monte carlo engine computes yield, std dev, corners, histogram, and sensitivity accurately`() {
        val params = MonteCarloEngine.defaultParams(MonteCarloTopology.VOLTAGE_DIVIDER)
        val gaussian = MonteCarloEngine.runAnalysis(
            topology = MonteCarloTopology.VOLTAGE_DIVIDER,
            params = params,
            runs = 2000,
            distribution = ToleranceDistribution.GAUSSIAN_3SIGMA,
            lowerSpecLimit = 5.7,
            upperSpecLimit = 6.3,
            seed = 42L
        )
        val uniform = MonteCarloEngine.runAnalysis(
            topology = MonteCarloTopology.VOLTAGE_DIVIDER,
            params = params,
            runs = 2000,
            distribution = ToleranceDistribution.UNIFORM,
            lowerSpecLimit = 5.7,
            upperSpecLimit = 6.3,
            seed = 42L
        )

        assertEquals(6.0, gaussian.nominalValue, 1e-6)
        assertTrue(abs(gaussian.mean - 6.0) < 0.05)
        assertTrue(gaussian.stdDev > 0.01)
        // Uniform variance (tol^2/3) > Gaussian 3-sigma variance (tol^2/9)
        assertTrue(uniform.stdDev > gaussian.stdDev)
        assertTrue(gaussian.worstCaseMin <= gaussian.minSample + 1e-6)
        assertTrue(gaussian.worstCaseMax >= gaussian.maxSample - 1e-6)
        assertEquals(2000, gaussian.histogramBins.sumOf { it.count })

        // Sensitivities for R1 and R2 should dominate Vin (which is ±1%) and sum to ~100%
        val totalShare = gaussian.sensitivities.sumOf { it.varianceSharePercent }
        assertEquals(100.0, totalShare, 1.0)
        val r1Sens = gaussian.sensitivities.first { it.paramId == "r1" }
        val r2Sens = gaussian.sensitivities.first { it.paramId == "r2" }
        assertTrue(r1Sens.correlationR < 0.0)
        assertTrue(r2Sens.correlationR > 0.0)

        // Tighter spec reduces yield
        val tightSpec = MonteCarloEngine.runAnalysis(
            topology = MonteCarloTopology.VOLTAGE_DIVIDER,
            params = params,
            runs = 2000,
            distribution = ToleranceDistribution.GAUSSIAN_3SIGMA,
            lowerSpecLimit = 5.95,
            upperSpecLimit = 6.05,
            seed = 42L
        )
        assertTrue(tightSpec.yieldPercent < gaussian.yieldPercent)
        assertTrue(tightSpec.cpk < gaussian.cpk)
    }

    @Test
    fun `monte carlo engine runs MNA trials on active schematic project`() {
        val schematic = CircuitTemplates.voltageDividerPot()
        val schematicParams = MonteCarloEngine.extractSchematicParams(schematic, defaultTolPercent = 5.0)
        assertTrue(schematicParams.isNotEmpty())

        val result = MonteCarloEngine.runAnalysis(
            topology = MonteCarloTopology.ACTIVE_SCHEMATIC,
            params = schematicParams,
            runs = 40,
            distribution = ToleranceDistribution.GAUSSIAN_3SIGMA,
            seed = 99L,
            activeProject = schematic
        )

        assertTrue(result.convergedRuns >= 30)
        assertTrue(result.nominalValue > 0.0)
        assertTrue(result.histogramBins.sumOf { it.count } == result.convergedRuns)
    }

    @Test
    fun `monte carlo tool opens from calculators grid and renders distribution and sensitivity`() {
        composeRule.setContent {
            PerfectSimulatorTheme {
                CalculatorsScreen(
                    activeProject = CircuitTemplates.voltageDividerPot()
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("calculators_grid").assertIsDisplayed()
        composeRule.onNodeWithTag("calculators_grid")
            .performScrollToNode(hasTestTag("calc_grid_card_monte_carlo_lab"))
        composeRule.onNodeWithTag("calc_grid_card_monte_carlo_lab").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("active_calculator_card").assertIsDisplayed()
        composeRule.onNodeWithTag("monte_carlo_analyzer_pane").assertIsDisplayed()
        composeRule.onNodeWithTag("mc_yield_summary_card").assertIsDisplayed()
        composeRule.onNodeWithTag("mc_yield_percent_text").assertTextContains("Yield", substring = true)

        composeRule.onNodeWithTag("mc_histogram_canvas").performScrollTo().assertIsDisplayed()

        // Switch topology to RC Cutoff and apply 1% tolerance preset
        composeRule.onNodeWithTag("mc_topology_rc_cutoff").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("mc_tol_preset_1_0").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("mc_sensitivity_card").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("calc_detail_back_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("calculators_grid").assertIsDisplayed()
    }
}
