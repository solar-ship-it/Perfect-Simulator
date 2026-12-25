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
    fun `component library covers all 11 categories and calculators compute accurately`() {
        assertEquals(11, ComponentCategory.entries.size)
        assertTrue(ComponentLibraryRegistry.getAllComponents().size >= 134)
        assertEquals(103, EngineeringCalculators.all.size)
        assertEquals(103, EngineeringCalculators.all.map { it.id }.distinct().size)
        val ohm = EngineeringCalculators.all.first { it.id == "ohms_law" }.compute(mapOf("v" to 24.0, "r" to 12.0))
        assertTrue(ohm.resultSummary.contains("2"))
        val dab = EngineeringCalculators.all.first { it.id == "dab_power_transfer" }.compute(
            mapOf("v1" to 400.0, "v2" to 48.0, "nRatio" to 8.33, "phiDeg" to 30.0, "fswKhz" to 100.0, "lLkUh" to 25.0)
        )
        assertTrue(dab.resultSummary.contains("W"))
    }

    @Test
    fun `power converter templates and topologies simulate accurately`() {
        val buckRes = CircuitSimulationEngine.simulate(CircuitTemplates.dcDcConverterLab(), SimulationConfig(mode = SimulationMode.DC_OPERATING_POINT))
        assertTrue(buckRes.converged)
        val outNode = buckRes.netlist.componentPins["buck1"]?.get("vout")!!
        assertEquals(12.0, buckRes.nodeVoltages[outNode]!!, 0.2)

        val invRes = CircuitSimulationEngine.simulate(CircuitTemplates.inverterAcLoadLab(), SimulationConfig(mode = SimulationMode.TRANSIENT, durationSec = 0.04, timeStepSec = 0.0005))
        assertTrue(invRes.converged)
        val acNode = invRes.netlist.componentPins["inv1"]?.get("ac1")!!
        val vPeakMax = invRes.timeSeries.maxOf { kotlin.math.abs(it.nodeVoltages[acNode] ?: 0.0) }
        assertTrue("Inverter AC peak should be ~325V (was $vPeakMax)", vPeakMax > 300.0)
    }

    @Test
    fun `all electrical unit converters compute accurately`() {
        val cats = com.example.domain.calculators.ElectricalUnitConverters.categories
        assertEquals(22, cats.size)

        val vCat = cats.first { it.id == "voltage" }
        assertEquals(1000.0, vCat.convert(1.0, "kv", "v"), 1e-6)

        val pCat = cats.first { it.id == "power" }
        assertEquals(30.0, pCat.convert(1.0, "w", "dbm"), 1e-4)
        assertEquals(745.699872, pCat.convert(1.0, "hp_mech", "w"), 1e-3)

        val bCat = cats.first { it.id == "mag_density" }
        assertEquals(10000.0, bCat.convert(1.0, "t", "g"), 1e-4)

        val tCat = cats.first { it.id == "temperature" }
        assertEquals(212.0, tCat.convert(100.0, "c", "f"), 1e-6)

        val sine = com.example.domain.calculators.ElectricalUnitConverters.convertAcWaveformFromVrms(
            230.0, com.example.domain.calculators.AcWaveformType.SINE
        )
        assertEquals(325.269, sine.vPeak, 0.01)

        val kcmil = com.example.domain.calculators.ElectricalUnitConverters.areaMm2ToKcmil(50.0)
        assertEquals(50.0, com.example.domain.calculators.ElectricalUnitConverters.kcmilToAreaMm2(kcmil), 1e-6)
    }

    @Test
    fun `home and industrial load calculator computes totals, current, breaker and energy`() {
        val engine = com.example.domain.calculators.LoadCalculatorEngine
        assertTrue(engine.presets.size >= 40)

        // Custom unit conversions to watts
        val hpWatts = engine.toWatts(5.0, com.example.domain.calculators.PowerInputUnit.HORSEPOWER, 0.85)
        assertTrue(hpWatts > 4000.0)
        assertEquals(3000.0, engine.toWatts(3.0, com.example.domain.calculators.PowerInputUnit.KILOWATTS, 0.9), 1e-3)
        assertEquals(8000.0, engine.toWatts(10.0, com.example.domain.calculators.PowerInputUnit.KVA, 0.8), 1e-3)

        // 2BHK Home 1-phase 230V calculation
        val homeItems = engine.buildQuickFacilityBundle("home_2bhk")
        val homeSummary = engine.calculate(
            items = homeItems,
            supplySystem = com.example.domain.calculators.SupplySystemType.SINGLE_PHASE_230,
            systemVoltage = 230.0,
            diversityPercent = 80.0,
            futureMarginPercent = 20.0,
            tariffPerKwh = 8.5
        )
        assertTrue(homeSummary.connectedWatts > 4000.0)
        assertEquals(homeSummary.connectedWatts * 0.8, homeSummary.demandWatts, 1e-3)
        assertTrue(homeSummary.runningCurrentA > 15.0)
        assertTrue(homeSummary.recommendedBreakerA >= 20)
        assertTrue(homeSummary.dailyEnergyKwh > 5.0)
        assertTrue(homeSummary.estimatedMonthlyCost > 1000.0)

        // Factory 3-phase 400V calculation
        val factoryItems = engine.buildQuickFacilityBundle("factory_floor")
        val factorySummary = engine.calculate(
            items = factoryItems,
            supplySystem = com.example.domain.calculators.SupplySystemType.THREE_PHASE_400,
            systemVoltage = 400.0,
            diversityPercent = 85.0,
            futureMarginPercent = 25.0,
            tariffPerKwh = 10.5
        )
        assertTrue(factorySummary.connectedWatts > 50000.0)
        assertTrue(factorySummary.peakSurgeWatts > factorySummary.demandWatts)
        assertTrue(factorySummary.recommendedGeneratorKva > 60.0)
        assertTrue(factorySummary.recommendedCopperMm2 >= 35.0)
    }

    @Test
    fun `new regular and complex templates produce physically accurate voltages`() {
        val potRes = CircuitSimulationEngine.simulate(CircuitTemplates.voltageDividerPot(), SimulationConfig(mode = SimulationMode.DC_OPERATING_POINT))
        assertTrue(potRes.converged)
        val potWiperNode = potRes.netlist.componentPins["pot1"]?.get("wiper")!!
        assertEquals(6.0, potRes.nodeVoltages[potWiperNode]!!, 0.4)

        val opampRes = CircuitSimulationEngine.simulate(
            CircuitTemplates.opampNonInvertingAmp(),
            SimulationConfig(mode = SimulationMode.TRANSIENT, durationSec = 0.005, timeStepSec = 0.00005)
        )
        assertTrue(opampRes.converged)
        val outNode = opampRes.netlist.componentPins["u1"]?.get("out")!!
        val outPeak = opampRes.timeSeries.maxOf { kotlin.math.abs(it.nodeVoltages[outNode] ?: 0.0) }
        assertTrue("10x op-amp with 1Vpk input should peak ~10V (was $outPeak)", outPeak in 8.5..11.5)

        val psuRes = CircuitSimulationEngine.simulate(
            CircuitTemplates.regulated7805LinearPsu(),
            SimulationConfig(mode = SimulationMode.TRANSIENT, durationSec = 0.06, timeStepSec = 0.0005)
        )
        assertTrue(psuRes.converged)
        val v5Node = psuRes.netlist.componentPins["reg1"]?.get("vout")!!
        assertEquals(5.0, psuRes.timeSeries.last().nodeVoltages[v5Node] ?: 0.0, 0.6)

        val dualBusRes = CircuitSimulationEngine.simulate(CircuitTemplates.boostBuckDualRail(), SimulationConfig(mode = SimulationMode.DC_OPERATING_POINT))
        assertTrue(dualBusRes.converged)
        val v12Node = dualBusRes.netlist.componentPins["bck1"]?.get("vout")!!
        assertEquals(12.0, dualBusRes.nodeVoltages[v12Node] ?: 0.0, 1.5)
    }

    @Test
    fun `bess calculator and container cabinet circuit templates compute and simulate cleanly`() {
        val calc = com.example.domain.calculators.BessCalculatorEngine
        assertEquals(4, calc.presets.size)

        // 40ft Container System sizing check
        val contRes = calc.calculate(
            com.example.domain.calculators.BessSizingInput(
                enclosureType = com.example.domain.calculators.BessEnclosureType.CONTAINER_40FT,
                targetLoadKw = 1000.0,
                backupHours = 3.0,
                dcBusVoltage = 1500.0,
                acLowVoltageV = 400.0,
                mvGridVoltageKv = 11.0,
                pvArrayKwp = 1200.0
            )
        )
        assertTrue(contRes.usableEnergyKwh == 3000.0)
        assertTrue(contRes.grossRequiredKwh > 3500.0)
        assertTrue(contRes.enclosureCount >= 2)
        assertTrue(contRes.pcsRatedKva >= 1200.0)
        assertTrue(contRes.recommendedTransformerKva >= 1250)
        assertTrue(contRes.recommendedGeneratorKva >= 1500)
        assertTrue(contRes.pvRecommendedInverterKw > 1000.0)

        // Cabinet System sizing check
        val cabRes = calc.calculate(calc.presets.first().input)
        assertEquals(1, cabRes.enclosureCount)
        assertEquals(215.0, cabRes.actualInstalledKwh, 0.1)

        // Simulate Container, Cabinet & Microgrid BESS templates
        val contSim = CircuitSimulationEngine.simulate(
            CircuitTemplates.bessContainerUtilitySystem(),
            SimulationConfig(mode = SimulationMode.TRANSIENT, durationSec = 0.04, timeStepSec = 0.0005)
        )
        assertTrue(contSim.converged)
        val mvNode = contSim.netlist.componentPins["load1"]?.get("p1")!!
        val mvPeak = contSim.timeSeries.maxOf { kotlin.math.abs(it.nodeVoltages[mvNode] ?: 0.0) }
        assertTrue("11kV step-up MV bus should peak > 5kV (was $mvPeak)", mvPeak > 5000.0)

        val cabSim = CircuitSimulationEngine.simulate(
            CircuitTemplates.bessCabinetCommercialSystem(),
            SimulationConfig(mode = SimulationMode.TRANSIENT, durationSec = 0.04, timeStepSec = 0.0005)
        )
        assertTrue(cabSim.converged)
        val dcCabNode = cabSim.netlist.componentPins["pcs1"]?.get("dcp")!!
        assertTrue("Dual cabinet DC bus should stay > 700V", (cabSim.nodeVoltages[dcCabNode] ?: 0.0) > 700.0)
    }

    @Test
    fun `busbar trunking system components, templates, Cu vs Al drop, tap-off isolation, and calculator work accurately`() {
        // 1. Registry check
        val bbtTypes = listOf("bbt_trunking", "bbt_tapoff", "bbt_end_feed", "bbt_tee")
        bbtTypes.forEach { id ->
            assertNotNull("Component $id should be registered", ComponentLibraryRegistry.findByTypeId(id))
        }

        // 2. BBT templates simulate cleanly with active tap-off branch currents
        val factorySim = CircuitSimulationEngine.simulate(
            CircuitTemplates.bbtFactoryDistribution(),
            SimulationConfig(mode = SimulationMode.TRANSIENT, durationSec = 0.04, timeStepSec = 0.0005)
        )
        assertTrue(factorySim.converged)
        assertTrue(factorySim.drcIssues.none { it.severity == DrcSeverity.ERROR })
        val tap1Peak = factorySim.timeSeries.maxOf { kotlin.math.abs(it.branchCurrents["tap1"] ?: 0.0) }
        val tap2Peak = factorySim.timeSeries.maxOf { kotlin.math.abs(it.branchCurrents["tap2"] ?: 0.0) }
        val tap3Peak = factorySim.timeSeries.maxOf { kotlin.math.abs(it.branchCurrents["tap3"] ?: 0.0) }
        assertTrue("Tap 1 CNC should carry current (was $tap1Peak)", tap1Peak > 10.0)
        assertTrue("Tap 2 HVAC should carry current (was $tap2Peak)", tap2Peak > 5.0)
        assertTrue("Tap 3 Lighting should carry current (was $tap3Peak)", tap3Peak > 2.0)

        val riserSim = CircuitSimulationEngine.simulate(
            CircuitTemplates.bbtVerticalRiserSystem(),
            SimulationConfig(mode = SimulationMode.TRANSIENT, durationSec = 0.04, timeStepSec = 0.0005)
        )
        assertTrue(riserSim.converged)
        assertTrue(riserSim.drcIssues.none { it.severity == DrcSeverity.ERROR })

        // 3. Copper vs Aluminum voltage drop and tap-off isolation
        fun runBbtMaterialCase(conductor: String, tapClosed: Double): SimulationResult {
            val v1 = PlacedComponent("v1", "dc_voltage", "V400", x = 2f, y = 8f, numericParams = mapOf("voltage" to 400.0, "internalR" to 0.001))
            val bbt = PlacedComponent(
                "bbt1", "bbt_trunking", "BBT1", x = 8f, y = 6f,
                numericParams = mapOf("ratedCurrent" to 1600.0, "lengthM" to 30.0, "barR" to 0.004),
                stringParams = mapOf("conductor" to conductor)
            )
            val tap = PlacedComponent(
                "tap1", "bbt_tapoff", "TAP1", x = 8f, y = 10f, rotationDeg = 90f,
                numericParams = mapOf("ratedCurrent" to 630.0, "closed" to tapClosed, "ron" to 0.005)
            )
            val load = PlacedComponent("r1", "resistor", "RL1", x = 8f, y = 15f, rotationDeg = 90f, numericParams = mapOf("resistance" to 2.0, "powerRating" to 100000.0))
            val gnd = PlacedComponent("g1", "ground", "GND1", x = 5f, y = 18f)
            val proj = CircuitProject(
                id = "bbt_test", name = "BBT Test",
                components = listOf(v1, bbt, tap, load, gnd),
                wires = listOf(
                    WireSegment("w1", "v1", "pos", "bbt1", "in"),
                    WireSegment("w2", "bbt1", "tap", "tap1", "p1"),
                    WireSegment("w3", "tap1", "p2", "r1", "p1"),
                    WireSegment("w4", "r1", "p2", "g1", "gnd"),
                    WireSegment("w5", "v1", "neg", "g1", "gnd")
                )
            )
            return CircuitSimulationEngine.simulate(proj, SimulationConfig(mode = SimulationMode.DC_OPERATING_POINT))
        }

        val cuRes = runBbtMaterialCase("Copper (Cu)", 1.0)
        val alRes = runBbtMaterialCase("Aluminum (Al)", 1.0)
        val openTapRes = runBbtMaterialCase("Copper (Cu)", 0.0)
        assertTrue(cuRes.converged && alRes.converged && openTapRes.converged)

        val cuDrop = 400.0 - (cuRes.nodeVoltages[cuRes.netlist.componentPins["bbt1"]?.get("tap")!!] ?: 0.0)
        val alDrop = 400.0 - (alRes.nodeVoltages[alRes.netlist.componentPins["bbt1"]?.get("tap")!!] ?: 0.0)
        assertTrue("Aluminum BBT should exhibit higher voltage drop than Copper ($alDrop V > $cuDrop V)", alDrop > cuDrop * 1.4)
        assertTrue("Opening tap-off box should isolate load current", kotlin.math.abs(openTapRes.telemetry["r1"]?.currentA ?: 1.0) < 0.01)

        // 4. BBT voltage drop calculator
        val bbtCalc = EngineeringCalculators.all.first { it.id == "bbt_voltage_drop" }
        val cuCalc = bbtCalc.compute(mapOf("currentA" to 800.0, "lengthM" to 60.0, "voltageV" to 400.0, "pf" to 0.85, "ratingA" to 1600.0, "isAl" to 0.0))
        val alCalc = bbtCalc.compute(mapOf("currentA" to 800.0, "lengthM" to 60.0, "voltageV" to 400.0, "pf" to 0.85, "ratingA" to 1600.0, "isAl" to 1.0))
        assertTrue(cuCalc.resultSummary.contains("ΔV"))
        assertTrue(alCalc.resultSummary.contains("kW"))
        assertNotEquals(cuCalc.resultSummary, alCalc.resultSummary)
    }

    @Test
    fun `single-phase and three-phase on-grid, off-grid, and hybrid solar inverters are registered and simulate accurately`() {
        val inverterIds = listOf(
            "ongrid_inverter",
            "offgrid_inverter",
            "hybrid_inverter",
            "solar_ongrid_3ph",
            "solar_offgrid_3ph",
            "solar_hybrid_3ph"
        )
        inverterIds.forEach { id ->
            val spec = ComponentLibraryRegistry.findByTypeId(id)
            assertNotNull("Solar inverter $id must exist in library", spec)
            assertEquals(ComponentCategory.RENEWABLE_ENERGY, spec!!.category)
        }
        assertTrue(ComponentLibraryRegistry.search("three-phase").any { it.typeId == "solar_ongrid_3ph" })
        assertTrue(ComponentLibraryRegistry.search("off-grid").any { it.typeId == "solar_offgrid_3ph" })
        assertTrue(ComponentLibraryRegistry.search("hybrid").any { it.typeId == "solar_hybrid_3ph" })
        assertTrue(ComponentLibraryRegistry.search("single-phase").any { it.typeId == "hybrid_inverter" })

        // Verify 3-phase hybrid solar template converges with zero DRC errors and 120-degree shifted 230Vrms/326Vpk phase voltages
        val tpl3ph = CircuitTemplates.threePhaseHybridSolarSystem()
        val sim3ph = CircuitSimulationEngine.simulate(
            tpl3ph,
            SimulationConfig(mode = SimulationMode.TRANSIENT, durationSec = 0.04, timeStepSec = 0.0005)
        )
        assertTrue(sim3ph.converged)
        assertTrue(sim3ph.drcIssues.none { it.severity == DrcSeverity.ERROR || it.severity == DrcSeverity.WARNING })

        val uNode = sim3ph.netlist.componentPins["inv1"]?.get("u")!!
        val vNode = sim3ph.netlist.componentPins["inv1"]?.get("v")!!
        val wNode = sim3ph.netlist.componentPins["inv1"]?.get("w")!!
        val uPeak = sim3ph.timeSeries.maxOf { kotlin.math.abs(it.nodeVoltages[uNode] ?: 0.0) }
        val vPeak = sim3ph.timeSeries.maxOf { kotlin.math.abs(it.nodeVoltages[vNode] ?: 0.0) }
        val wPeak = sim3ph.timeSeries.maxOf { kotlin.math.abs(it.nodeVoltages[wNode] ?: 0.0) }
        assertTrue("3φ U phase peak should be ~323V (was $uPeak)", uPeak in 310.0..340.0)
        assertTrue("3φ V phase peak should be ~323V (was $vPeak)", vPeak in 310.0..340.0)
        assertTrue("3φ W phase peak should be ~323V (was $wPeak)", wPeak in 310.0..340.0)

        // Check line-to-line U-V voltage peaks around 400 * sqrt(2) = 565.7V
        val uvLlPeak = sim3ph.timeSeries.maxOf {
            kotlin.math.abs((it.nodeVoltages[uNode] ?: 0.0) - (it.nodeVoltages[vNode] ?: 0.0))
        }
        assertTrue("3φ line-to-line U-V peak should be ~560V (was $uvLlPeak)", uvLlPeak in 530.0..585.0)

        // Verify 3-phase on-grid & off-grid inverters also converge cleanly
        listOf("solar_ongrid_3ph", "solar_offgrid_3ph").forEach { invType ->
            val pv = PlacedComponent("pv1", "pv_array", "PV1", x = 2f, y = 4f)
            val inv = PlacedComponent("inv1", invType, "INV1", x = 8f, y = 4f, numericParams = mapOf("acVll" to 400.0, "frequency" to 50.0))
            val rU = PlacedComponent("ru", "resistor", "RU", x = 14f, y = 2f, numericParams = mapOf("resistance" to 20.0))
            val rV = PlacedComponent("rv", "resistor", "RV", x = 14f, y = 4f, numericParams = mapOf("resistance" to 20.0))
            val rW = PlacedComponent("rw", "resistor", "RW", x = 14f, y = 6f, numericParams = mapOf("resistance" to 20.0))
            val gnd = PlacedComponent("g1", "ground", "GND1", x = 8f, y = 10f)
            val proj = CircuitProject(
                id = "test_$invType", name = invType,
                components = listOf(pv, inv, rU, rV, rW, gnd),
                wires = listOf(
                    WireSegment("w1", "pv1", "pos", "inv1", "dcp"),
                    WireSegment("w2", "pv1", "neg", "g1", "gnd"),
                    WireSegment("w3", "inv1", "dcn", "g1", "gnd"),
                    WireSegment("w4", "inv1", "u", "ru", "p1"),
                    WireSegment("w5", "inv1", "v", "rv", "p1"),
                    WireSegment("w6", "inv1", "w", "rw", "p1"),
                    WireSegment("w7", "ru", "p2", "g1", "gnd"),
                    WireSegment("w8", "rv", "p2", "g1", "gnd"),
                    WireSegment("w9", "rw", "p2", "g1", "gnd")
                )
            )
            val res = CircuitSimulationEngine.simulate(proj, SimulationConfig(mode = SimulationMode.TRANSIENT, durationSec = 0.04, timeStepSec = 0.0005))
            assertTrue("$invType failed to converge", res.converged)
            val uN = res.netlist.componentPins["inv1"]?.get("u")!!
            val peak = res.timeSeries.maxOf { kotlin.math.abs(it.nodeVoltages[uN] ?: 0.0) }
            assertTrue("$invType phase peak should be > 300V (was $peak)", peak > 300.0)
        }
    }

    @Test
    fun `solar roi calculator and ready on-grid, off-grid, hybrid, and net metering templates work accurately`() {
        // 1. Solar ROI calculator engine & formula check
        val roiEngine = com.example.domain.calculators.SolarRoiCalculatorEngine
        assertEquals(4, roiEngine.presets.size)
        val roiRes = roiEngine.calculate(
            com.example.domain.calculators.SolarRoiInput(
                topology = com.example.domain.calculators.SolarSystemTopology.ON_GRID,
                systemKw = 10.0,
                peakSunHours = 5.0,
                performanceRatioPct = 80.0,
                totalInstallCost = 850000.0,
                importTariffPerKwh = 8.5,
                exportTariffPerKwh = 6.0,
                selfConsumePct = 50.0,
                annualOmCost = 10000.0,
                lifespanYears = 25
            )
        )
        assertEquals(14600.0, roiRes.year1GenerationKwh, 1.0)
        assertTrue("Payback should be ~7–10 years in BDT (was ${roiRes.paybackYears})", roiRes.paybackYears in 6.0..10.5)
        assertTrue("25-year ROI should exceed 150% (was ${roiRes.roiPercent})", roiRes.roiPercent > 150.0)
        assertTrue("LCOE should be in BDT/kWh (was ${roiRes.lcoePerKwh})", roiRes.lcoePerKwh in 1.5..6.0)
        assertEquals(25, roiRes.cashFlowRows.size)

        val formulaSpec = EngineeringCalculators.all.first { it.id == "solar_roi" }
        val formulaOut = formulaSpec.compute(mapOf("systemKw" to 10.0, "installCost" to 850000.0))
        assertTrue(formulaOut.resultSummary.contains("Payback"))
        assertTrue(formulaOut.resultSummary.contains("ROI"))
        assertTrue(formulaOut.steps.any { it.contains("৳") && !it.contains("$") })

        val billOut = EngineeringCalculators.all.first { it.id == "electricity_cost" }
            .compute(mapOf("kwh" to 100.0, "rate" to 8.5))
        assertTrue(billOut.resultSummary.contains("৳"))
        assertTrue(billOut.resultSummary.contains("BDT"))
        assertFalse(billOut.resultSummary.contains("$"))

        // 2. Ready templates: On-Grid, Off-Grid, Hybrid, and Net Metering
        val readyTemplates = listOf(
            CircuitTemplates.solarOnGridSystem(),
            CircuitTemplates.solarOffGridSystem(),
            CircuitTemplates.solarHybridSystem(),
            CircuitTemplates.solarNetMeteringDiagram()
        )
        readyTemplates.forEach { tpl ->
            val sim = CircuitSimulationEngine.simulate(
                tpl,
                SimulationConfig(mode = SimulationMode.TRANSIENT, durationSec = 0.04, timeStepSec = 0.0005)
            )
            assertTrue("${tpl.name} failed to converge", sim.converged)
            assertTrue("${tpl.name} had DRC issues: ${sim.drcIssues}", sim.drcIssues.isEmpty())
            val loadNode = sim.netlist.componentPins["rl1"]?.get("p1")!!
            val acPeak = sim.timeSeries.maxOf { kotlin.math.abs(it.nodeVoltages[loadNode] ?: 0.0) }
            assertTrue("${tpl.name} load AC peak should exceed 300V (was $acPeak)", acPeak > 300.0)
        }

        // Verify bidirectional net meter registers export current between 234V inverter bus & 230V utility grid
        val netSim = CircuitSimulationEngine.simulate(
            CircuitTemplates.solarNetMeteringDiagram(),
            SimulationConfig(mode = SimulationMode.TRANSIENT, durationSec = 0.04, timeStepSec = 0.0005)
        )
        val netMeterPeakA = netSim.timeSeries.maxOf { kotlin.math.abs(it.branchCurrents["netm1"] ?: 0.0) }
        assertTrue("Net meter should carry active power current (was $netMeterPeakA A)", netMeterPeakA > 5.0)
    }

    @Test
    fun `all 42 requested electrical conversion and engineering calculators compute accurately`() {
        val expectedIds = listOf(
            "amps_to_kw", "amps_to_kva", "amps_to_va", "amps_to_volts", "amps_to_watts",
            "ev_to_volts", "joules_to_watts", "joules_to_volts",
            "kva_to_amps", "kva_to_watts", "kva_to_kw", "kva_to_va",
            "kw_to_amps", "kw_to_kwh", "kw_to_va", "kw_to_kva",
            "kwh_to_kw", "kwh_to_watts", "mah_to_wh",
            "va_to_amps", "va_to_watts", "va_to_kw", "va_to_kva",
            "volts_to_amps", "volts_to_watts", "volts_to_kw", "volts_to_joules", "volts_to_ev",
            "watts_volts_amps_ohms", "watts_to_amps", "watts_to_joules", "watts_to_kwh",
            "watts_to_volts", "watts_to_va", "watts_to_mah",
            "power_factor_calc", "voltage_divider", "ohms_law", "power_calc",
            "energy_cost_calc", "electricity_cost", "energy_consumption"
        )
        val byId = EngineeringCalculators.all.associateBy { it.id }
        expectedIds.forEach { id ->
            val spec = byId[id]
            assertNotNull("Calculator $id should be registered", spec)
            val defaults = spec!!.inputs.associate { it.key to it.defaultValue }
            val out = spec.compute(defaults)
            assertTrue("Calculator $id summary should not be blank", out.resultSummary.isNotBlank())
            assertFalse("Calculator $id should not produce NaN", out.resultSummary.contains("NaN"))
        }

        // Spot-check exact formulas
        val ampsKw = byId["amps_to_kw"]!!.compute(mapOf("i" to 10.0, "v" to 230.0, "pf" to 1.0, "phase" to 2.0))
        assertTrue(ampsKw.resultSummary.contains("2.3 kW"))

        val evV = byId["ev_to_volts"]!!.compute(mapOf("ev" to 250.0, "q" to 1.0))
        assertTrue(evV.resultSummary.contains("250 V"))

        val jW = byId["joules_to_watts"]!!.compute(mapOf("j" to 5000.0, "t" to 10.0))
        assertTrue(jW.resultSummary.contains("500 W"))

        val mahWh = byId["mah_to_wh"]!!.compute(mapOf("mah" to 10000.0, "v" to 3.7))
        assertTrue(mahWh.resultSummary.contains("37 Wh"))

        val wMah = byId["watts_to_mah"]!!.compute(mapOf("w" to 3.7, "hrs" to 2.0, "v" to 3.7))
        assertTrue(wMah.resultSummary.contains("2000 mAh"))

        val wheel = byId["watts_volts_amps_ohms"]!!.compute(mapOf("v" to 24.0, "i" to 0.0, "r" to 8.0, "p" to 0.0))
        assertTrue(wheel.resultSummary.contains("I=3A"))
        assertTrue(wheel.resultSummary.contains("P=72W"))

        val div = byId["voltage_divider"]!!.compute(mapOf("vin" to 12.0, "r1" to 1000.0, "r2" to 2000.0))
        assertTrue(div.resultSummary.contains("Vout = 8 V"))

        val cost = byId["energy_cost_calc"]!!.compute(mapOf("watts" to 1000.0, "hrsDay" to 5.0, "days" to 10.0, "rate" to 8.5))
        assertTrue(cost.resultSummary.contains("৳425 BDT"))
    }

    @Test
    fun `electrical and electronics dictionary covers all domains with accurate search`() {
        val dict = com.example.domain.reference.ElectricalDictionary
        assertTrue("Dictionary should have >= 100 entries (was ${dict.entries.size})", dict.entries.size >= 100)
        assertEquals("Dictionary IDs must be unique", dict.entries.size, dict.entries.map { it.id }.distinct().size)

        // Every category should have multiple entries
        com.example.domain.reference.DictionaryCategory.entries.forEach { cat ->
            val catCount = dict.entries.count { it.category == cat }
            assertTrue("Category ${cat.label} should have >= 5 entries (had $catCount)", catCount >= 5)
        }

        // Every entry has non-blank term, symbol/abbr, and definition
        dict.entries.forEach { entry ->
            assertTrue("${entry.id} term blank", entry.term.isNotBlank())
            assertTrue("${entry.id} symbol blank", entry.symbolOrAbbr.isNotBlank())
            assertTrue("${entry.id} definition blank", entry.definition.isNotBlank())
        }

        // Key engineering terms searchable by name, abbreviation, or formula
        assertTrue(dict.search("Ohm's Law").any { it.id == "ohms_law" })
        assertTrue(dict.search("BBT").any { it.id == "bbt_busway" })
        assertTrue(dict.search("BESS").any { it.id == "bess" })
        assertTrue(dict.search("Net Metering").any { it.id == "net_metering" })
        assertTrue(dict.search("MOSFET").any { it.id == "mosfet" })
        assertTrue(dict.search("Vout = Vin / (1 - D)").any { it.id == "boost_converter" })

        // Category + letter filtering
        val pPower = dict.search(
            query = "",
            category = com.example.domain.reference.DictionaryCategory.POWER_SYSTEMS,
            startsWithLetter = 'P'
        )
        assertTrue(pPower.isNotEmpty())
        assertTrue(pPower.all {
            it.category == com.example.domain.reference.DictionaryCategory.POWER_SYSTEMS &&
                it.term.startsWith("P", ignoreCase = true)
        })
        assertTrue(dict.availableLetters().containsAll(listOf('A', 'B', 'C', 'D', 'F', 'I', 'M', 'O', 'P', 'R', 'S', 'T', 'V', 'W')))
    }

    @Test
    fun `security safeguards enforce bounded json import, csv formula neutralization, and certificate hashing`() {
        // 1. Oversized JSON payload rejected
        val hugeJson = "{ \"name\": \"${"A".repeat(2 * 1024 * 1024 + 32)}\" }"
        var rejected = false
        try {
            com.example.data.storage.ProjectSerialization.fromJson(hugeJson)
        } catch (_: IllegalArgumentException) {
            rejected = true
        }
        assertTrue("Oversized JSON import should be rejected", rejected)

        // 2. CSV formula injection neutralized
        assertEquals("'=cmd|' /C calc'!A0", com.example.data.storage.ReportExporter.sanitizeCsvCell("=cmd|' /C calc'!A0"))
        assertEquals("\"'+SUM(1,2)\"", com.example.data.storage.ReportExporter.sanitizeCsvCell("+SUM(1,2)"))
        assertEquals("R1", com.example.data.storage.ReportExporter.sanitizeCsvCell("R1"))

        // 3. SHA-256 hex digest formatting verified
        val digest = com.example.data.security.AppSecurityVerifier.computeSha256Hex("test-cert".toByteArray())
        assertEquals(95, digest.length) // 32 bytes * 2 hex chars + 31 colons
        assertTrue(digest.all { it in '0'..'9' || it in 'A'..'F' || it == ':' })
    }

    @Test
    fun `v581 house wiring, motor timer relays, substations, ac distribution boards, and dc combiners simulate accurately`() {
        // 1. Verify new components are registered
        listOf("switch_spdt", "timer_relay", "ats_changeover", "dc_combiner_box").forEach { id ->
            assertNotNull("Component $id must exist in registry", ComponentLibraryRegistry.findByTypeId(id))
        }

        // 2. DOL motor starter with 12ms On-Delay Timer (KT1): coil/motor stays OFF initially and energizes after t > 12ms
        val dolTpl = CircuitTemplates.getAllTemplates().first { it.id == "tpl_motor_dol_timer" }
        val dolSim = CircuitSimulationEngine.simulate(
            dolTpl,
            SimulationConfig(mode = SimulationMode.TRANSIENT, durationSec = 0.04, timeStepSec = 0.0005)
        )
        assertTrue("DOL timer template must converge", dolSim.converged)
        val coilNode = dolSim.netlist.componentPins["km1"]?.get("c1")!!
        val earlySamples = dolSim.timeSeries.filter { it.timeSec < 0.010 }
        val lateSamples = dolSim.timeSeries.filter { it.timeSec > 0.016 }
        assertTrue("Before 12ms TON delay, KM1 coil should remain near 0V", earlySamples.all { (it.nodeVoltages[coilNode] ?: 0.0) < 2.0 })
        assertTrue("After 12ms TON delay, KM1 coil should energize > 20V", lateSamples.any { (it.nodeVoltages[coilNode] ?: 0.0) > 20.0 })

        // 3. Sequential dual-motor starter: Motor 1 starts immediately, Motor 2 waits for 15ms TON timer
        val seqTpl = CircuitTemplates.getAllTemplates().first { it.id == "tpl_motor_seq_timer" }
        val seqSim = CircuitSimulationEngine.simulate(
            seqTpl,
            SimulationConfig(mode = SimulationMode.TRANSIENT, durationSec = 0.04, timeStepSec = 0.0005)
        )
        assertTrue(seqSim.converged)
        val m1Node = seqSim.netlist.componentPins["m1"]?.get("p1")!!
        val m2Node = seqSim.netlist.componentPins["m2"]?.get("p1")!!
        assertTrue("Motor 1 should start immediately (<10ms)", seqSim.timeSeries.filter { it.timeSec in 0.001..0.010 }.any { (it.nodeVoltages[m1Node] ?: 0.0) > 20.0 })
        assertTrue("Motor 2 should wait during 15ms TON (<12ms)", seqSim.timeSeries.filter { it.timeSec < 0.012 }.all { (it.nodeVoltages[m2Node] ?: 0.0) < 2.0 })
        assertTrue("Motor 2 should start after 15ms TON (>18ms)", seqSim.timeSeries.filter { it.timeSec > 0.018 }.any { (it.nodeVoltages[m2Node] ?: 0.0) > 20.0 })

        // 4. Verify all 16 new templates across the 5 v5.8.1 folders run cleanly with transient timing
        val newFolders = setOf(
            "House Wiring",
            "Motor & Timers",
            "Substations & Switchgear",
            "AC Distribution Boards",
            "DC Combiner Boxes"
        )
        val newTemplates = CircuitTemplates.getAllTemplates().filter { it.folder in newFolders }
        assertEquals(16, newTemplates.size)
        newTemplates.forEach { tpl ->
            val sim = CircuitSimulationEngine.simulate(
                tpl,
                SimulationConfig(mode = SimulationMode.TRANSIENT, durationSec = 0.04, timeStepSec = 0.0005)
            )
            assertTrue("${tpl.name} failed to converge: ${sim.solverLogs}", sim.converged)
            assertTrue(
                "${tpl.name} had DRC errors: ${sim.drcIssues}",
                sim.drcIssues.none { it.severity == DrcSeverity.ERROR }
            )
        }
    }

    @Test
    fun `v583 ht panel, lt panel, pfi panel, and battery series parallel templates simulate accurately`() {
        val v583Folders = setOf("HT & LT Panels", "PFI Panels", "Battery Connections")
        val v583Templates = CircuitTemplates.getAllTemplates().filter { it.folder in v583Folders }
        assertEquals(9, v583Templates.size)

        v583Templates.forEach { tpl ->
            val sim = CircuitSimulationEngine.simulate(
                tpl,
                SimulationConfig(mode = SimulationMode.TRANSIENT, durationSec = 0.04, timeStepSec = 0.0005)
            )
            assertTrue("${tpl.name} failed to converge: ${sim.solverLogs}", sim.converged)
            assertTrue(
                "${tpl.name} had DRC errors: ${sim.drcIssues}",
                sim.drcIssues.none { it.severity == DrcSeverity.ERROR }
            )
            val unconnectedWarnings = sim.drcIssues.filter { it.id.startsWith("open_") }
            assertTrue(
                "${tpl.name} has unconnected pins: $unconnectedWarnings",
                unconnectedWarnings.isEmpty()
            )
        }

        // Battery Series Connection: 4 x 12V -> ~48V bank voltage and ~12V first cell tap
        val serTpl = v583Templates.first { it.id == "tpl_battery_series_48v" }
        val serSim = CircuitSimulationEngine.simulate(serTpl, SimulationConfig(mode = SimulationMode.DC_OPERATING_POINT))
        assertTrue(serSim.converged)
        val serTapNode = serSim.netlist.componentPins["bat1"]?.get("pos")!!
        val serOutNode = serSim.netlist.componentPins["rl1"]?.get("p1")!!
        assertEquals(12.1, serSim.nodeVoltages[serTapNode] ?: 0.0, 0.5)
        assertEquals(48.3, serSim.nodeVoltages[serOutNode] ?: 0.0, 1.0)

        // Battery Parallel Connection: 4 x 12V -> ~12V bus and equal ~3A current sharing across all 4 strings
        val parTpl = v583Templates.first { it.id == "tpl_battery_parallel_12v" }
        val parSim = CircuitSimulationEngine.simulate(parTpl, SimulationConfig(mode = SimulationMode.DC_OPERATING_POINT))
        assertTrue(parSim.converged)
        val parLoadNode = parSim.netlist.componentPins["rl1"]?.get("p1")!!
        assertEquals(12.0, parSim.nodeVoltages[parLoadNode] ?: 0.0, 0.5)
        val fuseCurrents = listOf("f1", "f2", "f3", "f4").map { kotlin.math.abs(parSim.telemetry[it]?.currentA ?: 0.0) }
        val totalAmps = kotlin.math.abs(parSim.telemetry["a1"]?.currentA ?: 0.0)
        assertTrue("Parallel 12V load current should be ~12A (was $totalAmps)", totalAmps > 11.0)
        fuseCurrents.forEach { iStr ->
            assertEquals("Each parallel battery string must share ~1/4 load", totalAmps / 4.0, iStr, 0.15)
        }

        // Battery Series-Parallel 2S2P: 24V bus, equal 2-string current sharing, accurate BMS current
        val spTpl = v583Templates.first { it.id == "tpl_battery_series_parallel_24v" }
        val spSim = CircuitSimulationEngine.simulate(spTpl, SimulationConfig(mode = SimulationMode.DC_OPERATING_POINT))
        assertTrue(spSim.converged)
        val spLoadNode = spSim.netlist.componentPins["rl1"]?.get("p1")!!
        assertEquals(24.0, spSim.nodeVoltages[spLoadNode] ?: 0.0, 0.8)
        val iStrA = kotlin.math.abs(spSim.telemetry["f1"]?.currentA ?: 0.0)
        val iStrB = kotlin.math.abs(spSim.telemetry["f2"]?.currentA ?: 0.0)
        val iBms = kotlin.math.abs(spSim.telemetry["bms1"]?.currentA ?: 0.0)
        assertEquals(iStrA, iStrB, 0.1)
        assertEquals(iStrA + iStrB, iBms, 0.2)
    }

    @Test
    fun `power source terminal markings expose L1 L2 L3 N on 3-phase sources and L N on AC mains`() {
        val v3pSpec = ComponentLibraryRegistry.findByTypeId("three_phase_source")!!
        val v3p = PlacedComponent("v3p", "three_phase_source", "V3P1", x = 0f, y = 0f)
        val v3pLabels = v3pSpec.pins.map { pin ->
            com.example.ui.canvas.TerminalMarkings.resolveDisplayPinLabel(v3p, v3pSpec, pin, gridPx = 14f)
        }
        assertEquals(listOf("L1", "L2", "L3", "N"), v3pLabels)

        val genSpec = ComponentLibraryRegistry.findByTypeId("gen_sync")!!
        val gen = PlacedComponent("gs1", "gen_sync", "GS1", x = 0f, y = 0f)
        val genLabels = genSpec.pins.map { pin ->
            com.example.ui.canvas.TerminalMarkings.resolveDisplayPinLabel(gen, genSpec, pin, gridPx = 14f)
        }
        assertEquals(listOf("L1", "L2", "L3", "N"), genLabels)

        val gridSpec = ComponentLibraryRegistry.findByTypeId("grid_connection")!!
        val grid = PlacedComponent("grid1", "grid_connection", "GRID1", x = 0f, y = 0f)
        val gridLabels = gridSpec.pins.map { pin ->
            com.example.ui.canvas.TerminalMarkings.resolveDisplayPinLabel(grid, gridSpec, pin, gridPx = 14f)
        }
        assertEquals(listOf("L", "N"), gridLabels)

        val dgSpec = ComponentLibraryRegistry.findByTypeId("diesel_generator")!!
        val dg = PlacedComponent("dg1", "diesel_generator", "DG1", x = 0f, y = 0f)
        val dgLabels = dgSpec.pins.map { pin ->
            com.example.ui.canvas.TerminalMarkings.resolveDisplayPinLabel(dg, dgSpec, pin, gridPx = 14f)
        }
        assertEquals(listOf("L", "N"), dgLabels)

        val acSpec = ComponentLibraryRegistry.findByTypeId("ac_voltage")!!
        val mainsAc = PlacedComponent("ac1", "ac_voltage", "VAC1", x = 0f, y = 0f, numericParams = mapOf("amplitude" to 325.0))
        val signalAc = PlacedComponent("ac2", "ac_voltage", "VAC2", x = 0f, y = 0f, numericParams = mapOf("amplitude" to 5.0))
        assertEquals(
            listOf("L", "N"),
            acSpec.pins.map { com.example.ui.canvas.TerminalMarkings.resolveDisplayPinLabel(mainsAc, acSpec, it, gridPx = 14f) }
        )
        assertEquals(
            listOf(null, null),
            acSpec.pins.map { com.example.ui.canvas.TerminalMarkings.resolveDisplayPinLabel(signalAc, acSpec, it, gridPx = 14f) }
        )
    }
}
