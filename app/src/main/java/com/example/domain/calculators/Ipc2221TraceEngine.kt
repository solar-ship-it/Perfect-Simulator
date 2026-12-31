package com.example.domain.calculators

import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt

enum class IpcTraceSolveMode(val label: String) {
    SOLVE_WIDTH("Current → Width"),
    SOLVE_CURRENT("Width → Current")
}

enum class IpcBoardLayer(val label: String, val ipcK: Double) {
    EXTERNAL("External Layer (Air)", 0.048),
    INTERNAL("Internal Layer (FR4)", 0.024)
}

enum class TraceWidthUnit(val label: String) {
    MM("mm"),
    MIL("mil")
}

data class Ipc2221Preset(
    val id: String,
    val name: String,
    val solveMode: IpcTraceSolveMode,
    val layer: IpcBoardLayer,
    val currentA: Double,
    val traceWidthMm: Double,
    val copperOz: Double,
    val tempRiseC: Double,
    val ambientC: Double,
    val lengthMm: Double,
    val railVoltageV: Double
)

data class IpcCurvePoint(
    val widthMm: Double,
    val currentAt10C: Double,
    val currentAt20C: Double,
    val currentAtSelectedRise: Double
)

data class Ipc2221Result(
    val solveMode: IpcTraceSolveMode,
    val layer: IpcBoardLayer,
    val currentA: Double,
    val tempRiseC: Double,
    val ambientC: Double,
    val operatingTempC: Double,
    val copperOz: Double,
    val thicknessMil: Double,
    val thicknessMm: Double,
    val thicknessUm: Double,
    val requiredAreaMil2: Double,
    val requiredAreaMm2: Double,
    val widthMm: Double,
    val widthMil: Double,
    val externalWidthMm: Double,
    val externalWidthMil: Double,
    val internalWidthMm: Double,
    val internalWidthMil: Double,
    val lengthMm: Double,
    val resistanceMilliohm: Double,
    val voltageDropMv: Double,
    val voltageDropPercent: Double,
    val powerLossMw: Double,
    val recommendedStandardVias: Int,
    val curvePoints: List<IpcCurvePoint>
)

object Ipc2221TraceEngine {

    private const val IPC_B = 0.44
    private const val IPC_C = 0.725
    private const val MIL_TO_MM = 0.0254
    private const val OZ_TO_MIL = 1.3779527559 // 35 µm / 25.4 µm per mil
    private const val OZ_TO_MM = 0.035
    private const val RHO_CU_20C = 1.724e-8 // Ohm * m (annealed copper)
    private const val ALPHA_CU = 0.00393    // 1/C

    val presets: List<Ipc2221Preset> = listOf(
        Ipc2221Preset(
            id = "usb_5v_2a",
            name = "5V USB Power (2A)",
            solveMode = IpcTraceSolveMode.SOLVE_WIDTH,
            layer = IpcBoardLayer.EXTERNAL,
            currentA = 2.0,
            traceWidthMm = 0.80,
            copperOz = 1.0,
            tempRiseC = 10.0,
            ambientC = 25.0,
            lengthMm = 50.0,
            railVoltageV = 5.0
        ),
        Ipc2221Preset(
            id = "signal_10mil",
            name = "10 mil Signal Check",
            solveMode = IpcTraceSolveMode.SOLVE_CURRENT,
            layer = IpcBoardLayer.EXTERNAL,
            currentA = 0.9,
            traceWidthMm = 0.254,
            copperOz = 1.0,
            tempRiseC = 10.0,
            ambientC = 25.0,
            lengthMm = 80.0,
            railVoltageV = 3.3
        ),
        Ipc2221Preset(
            id = "motor_12v_5a",
            name = "12V Motor (5A, 2oz)",
            solveMode = IpcTraceSolveMode.SOLVE_WIDTH,
            layer = IpcBoardLayer.EXTERNAL,
            currentA = 5.0,
            traceWidthMm = 1.15,
            copperOz = 2.0,
            tempRiseC = 15.0,
            ambientC = 30.0,
            lengthMm = 60.0,
            railVoltageV = 12.0
        ),
        Ipc2221Preset(
            id = "bms_15a_int",
            name = "15A BMS Internal",
            solveMode = IpcTraceSolveMode.SOLVE_WIDTH,
            layer = IpcBoardLayer.INTERNAL,
            currentA = 15.0,
            traceWidthMm = 8.0,
            copperOz = 2.0,
            tempRiseC = 25.0,
            ambientC = 35.0,
            lengthMm = 45.0,
            railVoltageV = 48.0
        ),
        Ipc2221Preset(
            id = "bus_30a_heavy",
            name = "30A Bus (3oz Cu)",
            solveMode = IpcTraceSolveMode.SOLVE_WIDTH,
            layer = IpcBoardLayer.EXTERNAL,
            currentA = 30.0,
            traceWidthMm = 7.2,
            copperOz = 3.0,
            tempRiseC = 30.0,
            ambientC = 30.0,
            lengthMm = 75.0,
            railVoltageV = 24.0
        ),
        Ipc2221Preset(
            id = "led_24v_10a",
            name = "24V LED Strip (10A, 2oz)",
            solveMode = IpcTraceSolveMode.SOLVE_WIDTH,
            layer = IpcBoardLayer.EXTERNAL,
            currentA = 10.0,
            traceWidthMm = 3.2,
            copperOz = 2.0,
            tempRiseC = 15.0,
            ambientC = 35.0,
            lengthMm = 90.0,
            railVoltageV = 24.0
        ),
        Ipc2221Preset(
            id = "bms_50a_4oz",
            name = "50A BMS Bus (4oz Cu)",
            solveMode = IpcTraceSolveMode.SOLVE_WIDTH,
            layer = IpcBoardLayer.EXTERNAL,
            currentA = 50.0,
            traceWidthMm = 11.0,
            copperOz = 4.0,
            tempRiseC = 30.0,
            ambientC = 30.0,
            lengthMm = 50.0,
            railVoltageV = 48.0
        )
    )

    fun analyze(
        solveMode: IpcTraceSolveMode,
        layer: IpcBoardLayer,
        currentA: Double,
        traceWidthMm: Double,
        copperOz: Double,
        tempRiseC: Double,
        ambientC: Double = 25.0,
        lengthMm: Double = 50.0,
        railVoltageV: Double = 12.0
    ): Ipc2221Result {
        val oz = copperOz.coerceIn(0.25, 12.0)
        val thickMil = oz * OZ_TO_MIL
        val thickMm = oz * OZ_TO_MM
        val thickUm = oz * 35.0

        val rise = tempRiseC.coerceIn(1.0, 120.0)
        val amb = ambientC.coerceIn(-40.0, 125.0)
        val opTemp = amb + rise
        val lenMm = lengthMm.coerceIn(0.5, 5000.0)
        val vRail = railVoltageV.coerceIn(0.5, 1000.0)

        val resolvedCurrentA: Double
        val resolvedWidthMil: Double
        val resolvedWidthMm: Double
        val areaMil2: Double
        val extWidthMil: Double
        val intWidthMil: Double

        if (solveMode == IpcTraceSolveMode.SOLVE_WIDTH) {
            resolvedCurrentA = currentA.coerceIn(0.01, 500.0)
            val denom = layer.ipcK * rise.pow(IPC_B)
            areaMil2 = (resolvedCurrentA / denom).pow(1.0 / IPC_C)
            resolvedWidthMil = areaMil2 / thickMil
            resolvedWidthMm = resolvedWidthMil * MIL_TO_MM

            val extArea = (resolvedCurrentA / (IpcBoardLayer.EXTERNAL.ipcK * rise.pow(IPC_B))).pow(1.0 / IPC_C)
            val intArea = (resolvedCurrentA / (IpcBoardLayer.INTERNAL.ipcK * rise.pow(IPC_B))).pow(1.0 / IPC_C)
            extWidthMil = extArea / thickMil
            intWidthMil = intArea / thickMil
        } else {
            resolvedWidthMm = traceWidthMm.coerceIn(0.05, 200.0)
            resolvedWidthMil = resolvedWidthMm / MIL_TO_MM
            areaMil2 = resolvedWidthMil * thickMil
            resolvedCurrentA = layer.ipcK * rise.pow(IPC_B) * areaMil2.pow(IPC_C)
            extWidthMil = resolvedWidthMil
            intWidthMil = resolvedWidthMil
        }

        val areaMm2 = resolvedWidthMm * thickMm
        val areaM2 = areaMm2 * 1e-6
        val rhoOp = RHO_CU_20C * (1.0 + ALPHA_CU * (opTemp - 20.0))
        val resOhm = rhoOp * (lenMm / 1000.0) / areaM2.coerceAtLeast(1e-12)
        val resMilliohm = resOhm * 1000.0
        val vDropV = resolvedCurrentA * resOhm
        val vDropMv = vDropV * 1000.0
        val vDropPct = (vDropV / vRail) * 100.0
        val powerLossMw = resolvedCurrentA * resolvedCurrentA * resOhm * 1000.0

        // Standard 0.3mm drill / 1oz plated barrel handles ~1.5A continuously at ~10C rise
        val recVias = ceil(resolvedCurrentA / 1.5).toInt().coerceAtLeast(1)

        // Generate Current vs Trace Width curve around the resolved width
        val maxW = max(resolvedWidthMm * 2.2, 2.0).coerceAtMost(100.0)
        val minW = (maxW * 0.05).coerceAtLeast(0.1)
        val steps = 28
        val curve = (0..steps).map { idx ->
            val wMm = minW + (idx.toDouble() / steps) * (maxW - minW)
            val wMil = wMm / MIL_TO_MM
            val aMil2 = wMil * thickMil
            val i10 = layer.ipcK * 10.0.pow(IPC_B) * aMil2.pow(IPC_C)
            val i20 = layer.ipcK * 20.0.pow(IPC_B) * aMil2.pow(IPC_C)
            val iSel = layer.ipcK * rise.pow(IPC_B) * aMil2.pow(IPC_C)
            IpcCurvePoint(wMm, i10, i20, iSel)
        }

        return Ipc2221Result(
            solveMode = solveMode,
            layer = layer,
            currentA = resolvedCurrentA,
            tempRiseC = rise,
            ambientC = amb,
            operatingTempC = opTemp,
            copperOz = oz,
            thicknessMil = thickMil,
            thicknessMm = thickMm,
            thicknessUm = thickUm,
            requiredAreaMil2 = areaMil2,
            requiredAreaMm2 = areaMm2,
            widthMm = resolvedWidthMm,
            widthMil = resolvedWidthMil,
            externalWidthMm = extWidthMil * MIL_TO_MM,
            externalWidthMil = extWidthMil,
            internalWidthMm = intWidthMil * MIL_TO_MM,
            internalWidthMil = intWidthMil,
            lengthMm = lenMm,
            resistanceMilliohm = resMilliohm,
            voltageDropMv = vDropMv,
            voltageDropPercent = vDropPct,
            powerLossMw = powerLossMw,
            recommendedStandardVias = recVias,
            curvePoints = curve
        )
    }

    fun formatNum(value: Double, decimals: Int = 2): String =
        String.format(Locale.US, "%.${decimals}f", value)

    fun formatInput(value: Double): String {
        val rounded = (value * 1000.0).roundToInt() / 1000.0
        return if (abs(rounded - rounded.toLong()) < 1e-6) {
            rounded.toLong().toString()
        } else {
            rounded.toString()
        }
    }
}
