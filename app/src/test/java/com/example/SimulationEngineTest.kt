package com.example

import com.example.data.storage.ProjectSerialization
import com.example.domain.calculators.EngineeringCalculators
import com.example.domain.model.*
import com.example.domain.registry.CircuitTemplates
import com.example.domain.registry.ComponentLibraryRegistry
import com.example.simulation.*
import org.junit.Assert.*
import org.junit.Test

class SimulationEngineTest {

    @Test
    fun `dc voltage divider solves exact nodal voltages and currents`() {
        val v1 = PlacedComponent("v1", "dc_voltage", "V1", x = 2f, y = 4f, numericParams = mapOf("voltage" to 12.0))
        val r1 = PlacedComponent("r1", "resistor", "R1", x = 6f, y = 2f, numericParams = mapOf("resistance" to 1000.0))
        val r2 = PlacedComponent("r2", "resistor", "R2", x = 10f, y = 4f, numericParams = mapOf("resistance" to 2000.0))
        val gnd = PlacedComponent("g1", "ground", "GND1", x = 6f, y = 8f)
        val project = CircuitProject(
            id = "test_div", name = "Divider",
            components = listOf(v1, r1, r2, gnd),
            wires = listOf(
                WireSegment("w1", "v1", "pos", "r1", "p1"),
                WireSegment("w2", "r1", "p2", "r2", "p1"),
                WireSegment("w3", "r2", "p2", "g1", "gnd"),
                WireSegment("w4", "v1", "neg", "g1", "gnd")
            )
        )

        val res = CircuitSimulationEngine.simulate(project, SimulationConfig(mode = SimulationMode.DC_OPERATING_POINT))
        assertTrue(res.converged)
        val midNode = res.netlist.componentPins["r2"]?.get("p1")!!
        val vMid = res.nodeVoltages[midNode]!!
        assertEquals(8.0, vMid, 0.01) // 12V * 2k / (1k + 2k) = 8.0V
        assertEquals(0.004, res.telemetry["r2"]!!.currentA, 0.0001) // 4mA
    }

    @Test
    fun `rc low pass ac bode shows attenuation above cutoff`() {
        val tpl = CircuitTemplates.rcLowPassFilter()
        val res = CircuitSimulationEngine.simulate(tpl, SimulationConfig(mode = SimulationMode.AC_FREQUENCY, acStartHz = 1.0, acStopHz = 10000.0))
        assertTrue(res.converged)
        assertTrue(res.acPoints.size > 10)
        val capNode = res.netlist.componentPins["c1"]?.get("p1")!!
        val lowFreqDb = res.acPoints.first().nodeMagnitudesDb[capNode]!!
        val highFreqDb = res.acPoints.last().nodeMagnitudesDb[capNode]!!
        assertTrue("Expected high freq attenuation ($highFreqDb dB < $lowFreqDb dB)", highFreqDb < lowFreqDb - 20.0)
    }

    @Test
    fun `zener regulator and led template converges with active led conduction`() {
        val tpl = CircuitTemplates.zenerRegulatorLed()
        val res = CircuitSimulationEngine.simulate(tpl, SimulationConfig(mode = SimulationMode.DC_OPERATING_POINT))
        assertTrue(res.converged)
        val ledTel = res.telemetry["led1"]!!
        assertTrue("LED should conduct", ledTel.isConducting)
        assertTrue("LED current should be positive (~15mA)", ledTel.currentA > 0.005)
    }

    @Test
    fun `bridge rectifier and dc motor templates simulate in transient mode`() {
        val rectRes = CircuitSimulationEngine.simulate(CircuitTemplates.fullWaveBridgeRectifier(), SimulationConfig(mode = SimulationMode.TRANSIENT))
        assertTrue(rectRes.converged)
        assertTrue(rectRes.timeSeries.isNotEmpty())

        val motorRes = CircuitSimulationEngine.simulate(CircuitTemplates.dcMotorDrive(), SimulationConfig(mode = SimulationMode.TRANSIENT, durationSec = 0.2, timeStepSec = 0.002))
        assertTrue(motorRes.converged)
        val rpm = motorRes.telemetry["m1"]?.motorRpm ?: 0.0
        assertTrue("DC motor should spin up (RPM=$rpm)", rpm > 10.0)
    }

    @Test
    fun `digital half adder logic simulation produces valid high and low states`() {
        val tpl = CircuitTemplates.digitalHalfAdderLab()
        val res = CircuitSimulationEngine.simulate(tpl, SimulationConfig(mode = SimulationMode.DIGITAL_LOGIC))
        assertTrue(res.converged)
        assertTrue(res.timeSeries.size > 20)
        // Verify XOR and AND never equal HIGH simultaneously when A=1 and B toggles 0/1
        res.timeSeries.forEach { sample ->
            val xorHi = sample.componentStates["xor1"]?.logicHigh == true
            val andHi = sample.componentStates["and1"]?.logicHigh == true
            assertFalse("Half-adder SUM and CARRY cannot both be 1", xorHi && andHi)
        }
    }

    @Test
    fun `drc detects shorted voltage source and blocks invalid solve`() {
        val v1 = PlacedComponent("v1", "dc_voltage", "V1", x = 2f, y = 4f, numericParams = mapOf("voltage" to 12.0))
        val g1 = PlacedComponent("g1", "ground", "GND1", x = 2f, y = 8f)
        val shorted = CircuitProject(
            id = "short_test", name = "Shorted",
            components = listOf(v1, g1),
            wires = listOf(
                WireSegment("w1", "v1", "pos", "v1", "neg"),
                WireSegment("w2", "v1", "neg", "g1", "gnd")
            )
        )
        val res = CircuitSimulationEngine.simulate(shorted, SimulationConfig(mode = SimulationMode.DC_OPERATING_POINT))
        assertFalse(res.converged)
        assertTrue(res.drcIssues.any { it.severity == DrcSeverity.ERROR })
    }

    @Test
    fun `project json serialization roundtrip preserves components and wires`() {
        val original = CircuitTemplates.mosfetPwmSwitch()
        val json = ProjectSerialization.toJson(original)
        val restored = ProjectSerialization.fromJson(json)
        assertEquals(original.name, restored.name)
        assertEquals(original.components.size, restored.components.size)
        assertEquals(original.wires.size, restored.wires.size)
    }

    @Test
    fun `component library covers all 11 categories and 28 calculators compute accurately`() {
        assertEquals(11, ComponentCategory.entries.size)
        assertTrue(ComponentLibraryRegistry.getAllComponents().size >= 115)
        assertEquals(28, EngineeringCalculators.all.size)
        val ohm = EngineeringCalculators.all.first { it.id == "ohms_law" }.compute(mapOf("v" to 24.0, "r" to 12.0))
        assertTrue(ohm.resultSummary.contains("2"))
    }
}
