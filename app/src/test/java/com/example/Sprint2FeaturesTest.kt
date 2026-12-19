package com.example

import android.content.Context
import android.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.data.storage.LabChartSeries
import com.example.data.storage.LabReportExporter
import com.example.data.storage.LabReportPayload
import com.example.data.storage.SpiceNetlistCodec
import com.example.ui.theme.AppThemeMode
import com.example.domain.registry.CircuitTemplates
import com.example.simulation.CircuitSimulationEngine
import com.example.simulation.SimulationConfig
import com.example.simulation.SimulationMode
import com.example.ui.screens.InstrumentsScreen
import com.example.ui.theme.PerfectSimulatorTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], shadows = [TestShadowPdfDocument::class])
class Sprint2FeaturesTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `spice value parser handles standard engineering suffixes`() {
        assertEquals(1500.0, SpiceNetlistCodec.parseSpiceValue("1.5k") ?: Double.NaN, 1e-6)
        assertEquals(100e-9, SpiceNetlistCodec.parseSpiceValue("100n") ?: Double.NaN, 1e-15)
        assertEquals(2.2e6, SpiceNetlistCodec.parseSpiceValue("2.2meg") ?: Double.NaN, 1.0)
        assertEquals(10e-6, SpiceNetlistCodec.parseSpiceValue("10u") ?: Double.NaN, 1e-12)
        assertEquals(4.7e-12, SpiceNetlistCodec.parseSpiceValue("4.7p") ?: Double.NaN, 1e-18)
        assertEquals(100.0, SpiceNetlistCodec.parseSpiceValue("100ohm") ?: Double.NaN, 1e-6)
    }

    @Test
    fun `spice RC sample netlist imports simulates and round-trips cleanly`() {
        val imported = SpiceNetlistCodec.importFromSpice(SpiceNetlistCodec.SAMPLE_RC_NETLIST).getOrThrow()
        assertTrue("Expected at least 4 components, got ${imported.importedCount}", imported.importedCount >= 4)

        val simRes = CircuitSimulationEngine.simulate(
            imported.project,
            SimulationConfig(mode = SimulationMode.TRANSIENT, durationSec = 0.005, timeStepSec = 0.00005)
        )
        assertTrue("Imported RC circuit should converge", simRes.converged)
        assertTrue("Transient waveform should have samples", simRes.timeSeries.isNotEmpty())

        val exported = SpiceNetlistCodec.exportToSpice(
            imported.project,
            SimulationConfig(mode = SimulationMode.TRANSIENT)
        )
        assertTrue("Export should contain V1: $exported", exported.contains("V1"))
        assertTrue("Export should contain R1: $exported", exported.contains("R1"))
        assertTrue("Export should contain C1: $exported", exported.contains("C1"))
        assertTrue("Export should contain .tran: $exported", exported.contains(".tran"))
        assertTrue("Export should end with .end: $exported", exported.contains(".end"))
    }

    @Test
    fun `spice BJT sample netlist preserves model beta and early voltage`() {
        val imported = SpiceNetlistCodec.importFromSpice(SpiceNetlistCodec.SAMPLE_BJT_AMP_NETLIST).getOrThrow()
        val q1 = imported.project.components.firstOrNull { it.typeId == "bjt_npn" }
        assertNotNull("Expected an imported NPN transistor", q1)
        assertEquals(150.0, q1!!.getParam("beta", 0.0), 1e-6)
        assertEquals(100.0, q1.getParam("va", 0.0), 1e-6)
    }

    @Test
    fun `lab PDF exporter generates non-empty report with embedded vector chart inside sandbox`() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val payload = LabReportPayload(
            id = "sprint2_tx_chart",
            title = "Tx Line Match Report",
            category = "RF Engineering",
            subtitle = "Broadband S-Parameter Sweep",
            formula = "Gamma = (ZL - Z0) / (ZL + Z0)",
            keyValues = listOf(
                "Z0" to "50 Ω",
                "ZL" to "100 Ω",
                "VSWR" to "2.00 : 1"
            ),
            chartTitle = "Broadband |S11| & |S21| (dB)",
            chartXLabel = "Frequency (MHz)",
            chartYUnit = "dB",
            chartSeries = listOf(
                LabChartSeries(
                    label = "|S11| dB",
                    colorRgb = Color.rgb(37, 99, 235),
                    points = List(25) { i ->
                        val f = 500.0 + i * 50.0
                        val s11 = -2.0 - 20.0 * kotlin.math.exp(-((f - 1000.0) / 180.0).let { it * it })
                        f to s11
                    }
                ),
                LabChartSeries(
                    label = "|S21| dB",
                    colorRgb = Color.rgb(16, 185, 129),
                    points = List(25) { i ->
                        val f = 500.0 + i * 50.0
                        f to (-0.2 - 0.5 * kotlin.math.abs(f - 1000.0) / 1000.0)
                    }
                )
            )
        )
        val pdfFile = LabReportExporter.writeLabPdf(ctx, payload)
        assertTrue("PDF should exist", pdfFile.exists())
        assertTrue("PDF should be non-empty", pdfFile.length() > 10L)
        val exportsDir = File(ctx.cacheDir, "exports").canonicalFile
        assertTrue(
            "PDF must reside in exports sandbox",
            pdfFile.canonicalFile.path.startsWith(exportsDir.path + File.separator)
        )
    }

    @Test
    fun `oscilloscope math chip toggles CH1 minus CH2 and renders cleanly in light theme`() {
        val rcProj = CircuitTemplates.rcLowPassFilter()
        val simRes = CircuitSimulationEngine.simulate(
            rcProj,
            SimulationConfig(mode = SimulationMode.TRANSIENT)
        )

        composeRule.setContent {
            PerfectSimulatorTheme(themeMode = AppThemeMode.LIGHT_BLUEPRINT) {
                InstrumentsScreen(
                    project = rcProj,
                    simulationResult = simRes,
                    onRunMode = {},
                    onExportWaveformCsv = {}
                )
            }
        }

        composeRule.onNodeWithTag("oscilloscope_display").assertIsDisplayed()
        composeRule.onNodeWithTag("scope_math_chip").performScrollTo().performClick()
        composeRule.onNodeWithTag("scope_math_readout").performScrollTo().assertIsDisplayed()
    }
}
