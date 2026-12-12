package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import com.example.domain.calculators.Ipc2221TraceEngine
import com.example.domain.calculators.IpcBoardLayer
import com.example.domain.calculators.IpcTraceSolveMode
import com.example.ui.screens.CalculatorsScreen
import com.example.ui.theme.PerfectSimulatorTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.pow

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Ipc2221TraceTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `ipc2221 solve width computes exact external vs internal ratio and copper oz scaling`() {
        val ext1oz = Ipc2221TraceEngine.analyze(
            solveMode = IpcTraceSolveMode.SOLVE_WIDTH,
            layer = IpcBoardLayer.EXTERNAL,
            currentA = 2.0,
            traceWidthMm = 1.0,
            copperOz = 1.0,
            tempRiseC = 10.0,
            ambientC = 25.0,
            lengthMm = 50.0,
            railVoltageV = 5.0
        )
        val int1oz = Ipc2221TraceEngine.analyze(
            solveMode = IpcTraceSolveMode.SOLVE_WIDTH,
            layer = IpcBoardLayer.INTERNAL,
            currentA = 2.0,
            traceWidthMm = 1.0,
            copperOz = 1.0,
            tempRiseC = 10.0,
            ambientC = 25.0,
            lengthMm = 50.0,
            railVoltageV = 5.0
        )
        val ext2oz = Ipc2221TraceEngine.analyze(
            solveMode = IpcTraceSolveMode.SOLVE_WIDTH,
            layer = IpcBoardLayer.EXTERNAL,
            currentA = 2.0,
            traceWidthMm = 1.0,
            copperOz = 2.0,
            tempRiseC = 10.0,
            ambientC = 25.0,
            lengthMm = 50.0,
            railVoltageV = 5.0
        )

        val expectedAreaMil2 = (2.0 / (0.048 * 10.0.pow(0.44))).pow(1.0 / 0.725)
        assertEquals(expectedAreaMil2, ext1oz.requiredAreaMil2, 1e-4)

        // Internal layer k=0.024 vs External k=0.048 => width ratio is 2^(1/0.725) ~= 2.6009
        val expectedLayerRatio = 2.0.pow(1.0 / 0.725)
        assertEquals(expectedLayerRatio, int1oz.widthMm / ext1oz.widthMm, 1e-3)
        assertEquals(ext1oz.internalWidthMm, int1oz.widthMm, 1e-4)

        // Doubling copper oz halves required trace width for the same cross-sectional area
        assertEquals(ext1oz.widthMm * 0.5, ext2oz.widthMm, 1e-4)
        assertEquals(35.0, ext1oz.operatingTempC, 1e-4)
        assertEquals(2, ext1oz.recommendedStandardVias)
    }

    @Test
    fun `ipc2221 solve current round-trips solve width and produces monotonic curve and electrical drop`() {
        val solvedWidth = Ipc2221TraceEngine.analyze(
            solveMode = IpcTraceSolveMode.SOLVE_WIDTH,
            layer = IpcBoardLayer.EXTERNAL,
            currentA = 5.0,
            traceWidthMm = 1.0,
            copperOz = 2.0,
            tempRiseC = 15.0,
            ambientC = 30.0,
            lengthMm = 60.0,
            railVoltageV = 12.0
        )

        val roundTrip = Ipc2221TraceEngine.analyze(
            solveMode = IpcTraceSolveMode.SOLVE_CURRENT,
            layer = IpcBoardLayer.EXTERNAL,
            currentA = 1.0,
            traceWidthMm = solvedWidth.widthMm,
            copperOz = 2.0,
            tempRiseC = 15.0,
            ambientC = 30.0,
            lengthMm = 60.0,
            railVoltageV = 12.0
        )

        assertEquals(5.0, roundTrip.currentA, 1e-3)
        assertEquals(solvedWidth.resistanceMilliohm, roundTrip.resistanceMilliohm, 1e-3)
        assertEquals(roundTrip.currentA * roundTrip.resistanceMilliohm, roundTrip.voltageDropMv, 1e-3)
        assertEquals(
            roundTrip.currentA * roundTrip.currentA * roundTrip.resistanceMilliohm,
            roundTrip.powerLossMw,
            1e-3
        )
        assertEquals(29, roundTrip.curvePoints.size)

        for (i in 1 until roundTrip.curvePoints.size) {
            val prev = roundTrip.curvePoints[i - 1]
            val curr = roundTrip.curvePoints[i]
            assertTrue(curr.widthMm > prev.widthMm)
            assertTrue(curr.currentAtSelectedRise > prev.currentAtSelectedRise)
            assertTrue(curr.currentAt20C > prev.currentAt20C)
            assertTrue(curr.currentAt20C > curr.currentAt10C)
        }
    }

    @Test
    fun `ipc2221 tool opens from calculators grid and updates modes, layers, and presets`() {
        composeRule.setContent {
            PerfectSimulatorTheme {
                CalculatorsScreen()
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("calculators_grid").assertIsDisplayed()
        composeRule.onNodeWithTag("calculators_grid")
            .performScrollToNode(hasTestTag("calc_grid_card_ipc_2221_trace_lab"))
        composeRule.onNodeWithTag("calc_grid_card_ipc_2221_trace_lab").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("active_calculator_card").assertIsDisplayed()
        composeRule.onNodeWithTag("ipc_2221_trace_pane").assertIsDisplayed()
        composeRule.onNodeWithTag("ipc_summary_card").assertIsDisplayed()
        composeRule.onNodeWithTag("ipc_primary_result_text").assertTextContains("mm", substring = true)

        // Switch to Width -> Current solve mode (at top of pane)
        composeRule.onNodeWithTag("ipc_mode_solve_current").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("ipc_primary_result_text").assertTextContains("A max", substring = true)

        // Apply 12V Motor preset & switch to internal layer (still at top of pane)
        composeRule.onNodeWithTag("ipc_preset_motor_12v_5a").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("ipc_layer_internal").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("ipc_primary_result_text").assertTextContains("mm", substring = true)

        // Scroll down to verify geometry canvas, ampacity curve, copper weight chips, and inputs
        composeRule.onNodeWithTag("ipc_cross_section_canvas").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("ipc_curve_canvas").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("ipc_input_current").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("ipc_oz_2").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("calc_detail_back_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("calculators_grid").assertIsDisplayed()
    }
}
