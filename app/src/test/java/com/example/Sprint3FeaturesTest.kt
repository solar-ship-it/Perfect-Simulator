package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.data.storage.BomExporter
import com.example.domain.registry.CircuitTemplates
import com.example.simulation.CircuitSimulationEngine
import com.example.simulation.ParametricSweepConfig
import com.example.simulation.ParametricSweepEngine
import com.example.simulation.SimulationConfig
import com.example.simulation.SimulationMode
import com.example.simulation.SweepScaleSpacing
import com.example.ui.canvas.ManhattanRouter
import com.example.ui.canvas.WireCrossoverHelper
import com.example.ui.screens.InstrumentsScreen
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
import java.io.File
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Sprint3FeaturesTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `manhattan auto router produces orthogonal wire polylines for RC and bridge rectifier`() {
        listOf(
            CircuitTemplates.rcLowPassFilter(),
            CircuitTemplates.fullWaveBridgeRectifier()
        ).forEach { project ->
            val routed = ManhattanRouter.routeAllWires(project)
            assertTrue("Should route all wires in ${project.name}", routed.routedCount > 0)
            assertEquals(project.wires.size, routed.wires.size)
            routed.wires.forEach { wire ->
                val poly = WireCrossoverHelper.buildWirePolyline(wire, project.components)
                for (i in 0 until poly.lastIndex) {
                    val a = poly[i]
                    val b = poly[i + 1]
                    val isOrtho = abs(a.x - b.x) < 0.08f || abs(a.y - b.y) < 0.08f
                    assertTrue(
                        "Segment $i of wire ${wire.id} in ${project.name} not orthogonal: $a -> $b",
                        isOrtho
                    )
                }
            }
        }
    }

    @Test
    fun `parametric sweep steps resistor log values and tracks node voltage response`() {
        val project = CircuitTemplates.rcLowPassFilter()
        val parts = ParametricSweepEngine.listSweepableParts(project)
        val resistor = parts.firstOrNull { it.typeTag == "R" }
        assertNotNull("RC filter should expose a resistor to sweep", resistor)
        resistor!!

        val sim0 = CircuitSimulationEngine.simulate(project, SimulationConfig(mode = SimulationMode.DC_OPERATING_POINT))
        val targetNode = (1..sim0.netlist.nodeCount).firstOrNull() ?: 1

        val res = ParametricSweepEngine.runSweep(
            project = project,
            config = ParametricSweepConfig(
                componentId = resistor.instanceId,
                paramKey = resistor.paramKey,
                targetNode = targetNode,
                startValue = 100.0,
                stopValue = 10000.0,
                steps = 9,
                spacing = SweepScaleSpacing.LOG,
                analysisMode = SimulationMode.DC_OPERATING_POINT
            )
        )
        assertNotNull(res)
        res!!
        assertEquals(9, res.points.size)
        assertEquals(9, res.convergedCount)
        // Verify strictly increasing logarithmic progression
        for (i in 0 until res.points.lastIndex) {
            assertTrue(res.points[i + 1].paramValue > res.points[i].paramValue)
        }
        // Geometric midpoint of [100, 10000] is ~1000
        assertEquals(1000.0, res.points[4].paramValue, 1.0)
    }

    @Test
    fun `bom exporter groups identical parts excludes grounds and writes sandboxed csv`() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val rectifier = CircuitTemplates.fullWaveBridgeRectifier()
        val items = BomExporter.generateBom(rectifier)
        assertTrue("Expected non-empty BOM", items.isNotEmpty())
        assertFalse("Ground should be excluded from BOM", items.any { it.typeId == "ground" })

        val csv = BomExporter.formatCsv(items)
        assertTrue(csv.startsWith("Qty,Designators,Part Name,Value / Rating,Category,Notes"))
        val file = BomExporter.writeBomCsv(ctx, rectifier.name, items)
        assertTrue(file.exists() && file.length() > 30L)
        val exportsDir = File(ctx.cacheDir, "exports").canonicalFile
        assertTrue(file.canonicalFile.path.startsWith(exportsDir.path + File.separator))
    }

    @Test
    fun `oscilloscope sweep tab runs parametric sweep and renders plot and pdf export`() {
        val project = CircuitTemplates.rcLowPassFilter()
        val simRes = CircuitSimulationEngine.simulate(project, SimulationConfig(mode = SimulationMode.TRANSIENT))

        composeRule.setContent {
            PerfectSimulatorTheme {
                InstrumentsScreen(
                    project = project,
                    simulationResult = simRes,
                    onRunMode = {},
                    onExportWaveformCsv = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("instrument_tab_param_sweep").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("sweep_run_btn").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("sweep_results_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("sweep_share_pdf_btn").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("sweep_plot_canvas").performScrollTo().assertIsDisplayed()
    }
}
