package com.example

import com.example.domain.registry.CircuitTemplates
import com.example.simulation.CircuitSimulationEngine
import com.example.simulation.DrcSeverity
import com.example.simulation.LinearAlgebra
import com.example.simulation.SimulationConfig
import com.example.simulation.SimulationMode
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import kotlin.math.PI
import kotlin.math.sin

class ExampleRobolectricTest {

    @Test
    fun `strings xml defines Perfect Simulator app name`() {
        val candidates = listOf(
            File("src/main/res/values/strings.xml"),
            File("app/src/main/res/values/strings.xml")
        )
        val file = candidates.firstOrNull { it.exists() }
        assertNotNull("strings.xml should exist", file)
        val xml = file!!.readText()
        assertTrue(xml.contains("<string name=\"app_name\">Perfect Simulator</string>"))
    }

    @Test
    fun `all built in engineering templates compile and converge`() {
        val templates = CircuitTemplates.getAllTemplates()
        assertEquals(30, templates.size)
        assertEquals(30, templates.map { it.id }.distinct().size)
        templates.forEach { tpl ->
            val mode = if (tpl.folder == "Digital Electronics") SimulationMode.DIGITAL_LOGIC else SimulationMode.TRANSIENT
            val res = CircuitSimulationEngine.simulate(tpl, SimulationConfig(mode = mode))
            assertTrue(
                "Template ${tpl.name} (${tpl.id}) had DRC errors: ${res.drcIssues}",
                res.drcIssues.none { it.severity == DrcSeverity.ERROR }
            )
            assertTrue("Template ${tpl.name} failed to converge: ${res.solverLogs}", res.converged)
            assertTrue("Template ${tpl.name} produced empty timeSeries", res.timeSeries.isNotEmpty())
        }
    }

    @Test
    fun `fft analyzer detects fundamental frequency accurately`() {
        val fs = 2000.0
        val f0 = 50.0
        val samples = (0 until 256).map { i -> 10.0 * sin(2.0 * PI * f0 * i / fs) }
        val fft = LinearAlgebra.computeFft(samples, fs)
        assertEquals(f0, fft.fundamentalHz, 10.0)
        assertTrue("Pure sine THD should be near 0% (was ${fft.thdPercent})", fft.thdPercent < 5.0)
    }

    @Test
    fun `build config reflects version 5 7 9`() {
        assertEquals(12, BuildConfig.VERSION_CODE)
        assertEquals("5.7.9", BuildConfig.VERSION_NAME)
    }
}
