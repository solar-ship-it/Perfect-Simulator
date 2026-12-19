package com.example.domain.calculators

import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acosh
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.cosh
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sinh
import kotlin.math.sqrt
import kotlin.math.tan

private const val SPEED_OF_LIGHT = 299_792_458.0
private const val DB_PER_NEPER = 8.685889638065035

/** Complex number helper for RF transmission line and impedance matching math. */
data class RfComplex(val re: Double, val im: Double = 0.0) {
    operator fun plus(other: RfComplex) = RfComplex(re + other.re, im + other.im)
    operator fun minus(other: RfComplex) = RfComplex(re - other.re, im - other.im)
    operator fun times(other: RfComplex) = RfComplex(
        re * other.re - im * other.im,
        re * other.im + im * other.re
    )
    operator fun times(scalar: Double) = RfComplex(re * scalar, im * scalar)
    operator fun div(scalar: Double) = RfComplex(re / scalar, im / scalar)
    operator fun div(other: RfComplex): RfComplex {
        val denom = other.re * other.re + other.im * other.im
        if (denom < 1e-24) return RfComplex(0.0, 0.0)
        return RfComplex(
            (re * other.re + im * other.im) / denom,
            (im * other.re - re * other.im) / denom
        )
    }

    fun conj() = RfComplex(re, -im)
    fun mag() = sqrt(re * re + im * im)
    fun magSq() = re * re + im * im
    fun angleRad() = atan2(im, re)
    fun angleDeg() = Math.toDegrees(angleRad())
    fun inv(): RfComplex = RfComplex(1.0, 0.0) / this

    fun format(decimals: Int = 2, unit: String = "Ω"): String {
        val safeRe = if (abs(re) < 1e-6) 0.0 else re
        val safeIm = if (abs(im) < 1e-6) 0.0 else im
        val reStr = TxLineFormatter.num(safeRe, decimals)
        if (abs(safeIm) < 0.005) return "$reStr $unit".trim()
        val sign = if (safeIm >= 0.0) "+" else "−"
        val imStr = TxLineFormatter.num(abs(safeIm), decimals)
        return "$reStr $sign j$imStr $unit".trim()
    }

    companion object {
        val ZERO = RfComplex(0.0, 0.0)
        val ONE = RfComplex(1.0, 0.0)

        fun fromPolar(mag: Double, angleRad: Double) =
            RfComplex(mag * cos(angleRad), mag * sin(angleRad))

        fun expComplex(z: RfComplex): RfComplex {
            val ea = exp(z.re.coerceIn(-40.0, 40.0))
            return RfComplex(ea * cos(z.im), ea * sin(z.im))
        }

        fun tanh(z: RfComplex): RfComplex {
            // Numerically stable complex tanh(a + jb)
            if (z.re > 18.0) return ONE
            if (z.re < -18.0) return RfComplex(-1.0, 0.0)
            val a2 = 2.0 * z.re
            val b2 = 2.0 * z.im
            val denom = cosh(a2) + cos(b2)
            if (abs(denom) < 1e-18) {
                return RfComplex(0.0, if (sin(b2) >= 0.0) 1e9 else -1e9)
            }
            return RfComplex(sinh(a2) / denom, sin(b2) / denom)
        }
    }
}

enum class TxLineMode(val label: String, val shortLabel: String) {
    TERMINATED_LINE("Transmission Line", "Tx Line"),
    IMPEDANCE_MATCH("Impedance Matching", "Z-Match"),
    LINE_GEOMETRY("Line Geometry", "Geometry")
}

enum class TxGeometryType(val label: String) {
    COAXIAL("Coaxial Cable"),
    MICROSTRIP("Microstrip PCB"),
    TWIN_LEAD("Twin-Lead")
}

enum class TxMatchTopology(val label: String, val shortLabel: String) {
    L_NETWORK("L-Network (Complex)", "L-Net"),
    QUARTER_WAVE("Quarter-Wave (λ/4)", "λ/4 Xfmr"),
    SHUNT_STUB_SHORT("Shunt Stub (Short)", "Short Stub"),
    SHUNT_STUB_OPEN("Shunt Stub (Open)", "Open Stub")
}

enum class MatchElementKind {
    SHUNT_LOAD,
    SERIES_LOAD,
    SERIES_SOURCE,
    SHUNT_SOURCE,
    QUARTER_WAVE_LINE,
    STUB_SHORT,
    STUB_OPEN
}

data class MatchReactanceComponent(
    val placement: MatchElementKind,
    val label: String,
    val reactanceOhm: Double,
    val isInductive: Boolean,
    val componentValueText: String,
    val valueBase: Double, // Henries or Farads
    val unitHint: String
)

data class MatchNetworkSolution(
    val id: String,
    val title: String,
    val subtitle: String,
    val topology: TxMatchTopology,
    val elements: List<MatchReactanceComponent>,
    val qFactor: Double,
    val estBandwidthHz: Double,
    val matchedZin: RfComplex,
    val residualVswr: Double,
    val returnLossDb: Double,
    val smithPath: List<RfComplex>, // Normalized Γ points (w.r.t. Z0 = RS) from load toward source
    // Optional stub / quarter-wave physical data
    val sectionImpedanceOhm: Double = 0.0,
    val lineDistanceLambda: Double = 0.0,
    val lineDistanceMm: Double = 0.0,
    val stubLengthLambda: Double = 0.0,
    val stubLengthMm: Double = 0.0,
    val note: String = ""
)

data class StandingWaveSample(
    val fractionFromLoad: Double,
    val vMagNorm: Double,
    val iMagNorm: Double
)

data class TxLinePreset(
    val id: String,
    val name: String,
    val mode: TxLineMode,
    val topology: TxMatchTopology,
    val z0Ohm: Double,
    val freqMhz: Double,
    val lengthMm: Double,
    val velocityFactor: Double,
    val attenuationDbPer100m: Double,
    val rsOhm: Double,
    val xsOhm: Double,
    val rlOhm: Double,
    val xlOhm: Double
)

data class TxLineAnalysisResult(
    val z0Ohm: Double,
    val freqHz: Double,
    val lengthMeters: Double,
    val velocityFactor: Double,
    val attenuationDbPer100m: Double,
    val loadZ: RfComplex,
    val inputZ: RfComplex,
    val inputYMs: RfComplex,
    val gammaLoad: RfComplex,
    val gammaInput: RfComplex,
    val vswr: Double,
    val returnLossDb: Double,
    val mismatchLossDb: Double,
    val reflectedPowerPct: Double,
    val transmittedPowerPct: Double,
    val wavelengthM: Double,
    val electricalLengthDeg: Double,
    val electricalLengthLambda: Double,
    val groupVelocityMs: Double,
    val propagationDelayNs: Double,
    val totalLineLossDb: Double,
    val smithArcPoints: List<RfComplex>,
    val standingWave: List<StandingWaveSample>
)

data class TxGeometryResult(
    val geometry: TxGeometryType,
    val z0Ohm: Double,
    val effectiveEr: Double,
    val velocityFactor: Double,
    val capacitancePfPerM: Double,
    val inductanceNhPerM: Double,
    val propagationDelayNsPerM: Double,
    val wavelengthMm: Double,
    val formulaSummary: String
)

object TxLineFormatter {
    fun num(v: Double, decimals: Int = 2): String {
        if (!v.isFinite()) return "∞"
        val safe = if (abs(v) < 1e-9) 0.0 else v
        return String.format(Locale.US, "%.${decimals}f", safe)
    }

    fun compact(v: Double): String {
        if (!v.isFinite()) return "∞"
        val av = abs(v)
        return when {
            av == 0.0 -> "0"
            av >= 1000.0 -> String.format(Locale.US, "%.0f", v)
            av >= 100.0 -> String.format(Locale.US, "%.1f", v)
            av >= 10.0 -> String.format(Locale.US, "%.2f", v)
            else -> String.format(Locale.US, "%.3f", v).trimEnd('0').trimEnd('.')
        }
    }

    fun frequency(freqHz: Double): String = when {
        freqHz >= 1e9 -> "${compact(freqHz / 1e9)} GHz"
        freqHz >= 1e6 -> "${compact(freqHz / 1e6)} MHz"
        freqHz >= 1e3 -> "${compact(freqHz / 1e3)} kHz"
        else -> "${compact(freqHz)} Hz"
    }

    fun inductance(henries: Double): String {
        val h = abs(henries)
        return when {
            h >= 1e-3 -> "${compact(h * 1e3)} mH"
            h >= 1e-6 -> "${compact(h * 1e6)} µH"
            h >= 1e-9 -> "${compact(h * 1e9)} nH"
            else -> "${compact(h * 1e12)} pH"
        }
    }

    fun capacitance(farads: Double): String {
        val f = abs(farads)
        return when {
            f >= 1e-6 -> "${compact(f * 1e6)} µF"
            f >= 1e-9 -> "${compact(f * 1e9)} nF"
            f >= 1e-12 -> "${compact(f * 1e12)} pF"
            else -> "${compact(f * 1e15)} fF"
        }
    }

    fun lengthMm(mm: Double): String = when {
        abs(mm) >= 1000.0 -> "${num(mm / 1000.0, 2)} m"
        abs(mm) >= 10.0 -> "${num(mm / 10.0, 2)} cm"
        else -> "${num(mm, 2)} mm"
    }

    fun input(v: Double): String {
        val asLong = v.toLong()
        return if (v == asLong.toDouble()) asLong.toString() else String.format(Locale.US, "%.4f", v).trimEnd('0').trimEnd('.')
    }
}

object TransmissionLineEngine {

    val presets: List<TxLinePreset> = listOf(
        TxLinePreset(
            id = "rg58_2400",
            name = "50Ω Coax 2.4 GHz",
            mode = TxLineMode.TERMINATED_LINE,
            topology = TxMatchTopology.L_NETWORK,
            z0Ohm = 50.0,
            freqMhz = 2400.0,
            lengthMm = 120.0,
            velocityFactor = 0.66,
            attenuationDbPer100m = 80.0,
            rsOhm = 50.0,
            xsOhm = 0.0,
            rlOhm = 75.0,
            xlOhm = 35.0
        ),
        TxLinePreset(
            id = "lmatch_900",
            name = "50→100+j40 L-Match",
            mode = TxLineMode.IMPEDANCE_MATCH,
            topology = TxMatchTopology.L_NETWORK,
            z0Ohm = 50.0,
            freqMhz = 900.0,
            lengthMm = 80.0,
            velocityFactor = 0.66,
            attenuationDbPer100m = 20.0,
            rsOhm = 50.0,
            xsOhm = 0.0,
            rlOhm = 100.0,
            xlOhm = 40.0
        ),
        TxLinePreset(
            id = "qwave_1g",
            name = "50→150Ω λ/4 Match",
            mode = TxLineMode.IMPEDANCE_MATCH,
            topology = TxMatchTopology.QUARTER_WAVE,
            z0Ohm = 50.0,
            freqMhz = 1000.0,
            lengthMm = 50.0,
            velocityFactor = 0.66,
            attenuationDbPer100m = 0.0,
            rsOhm = 50.0,
            xsOhm = 0.0,
            rlOhm = 150.0,
            xlOhm = 0.0
        ),
        TxLinePreset(
            id = "stub_433",
            name = "50→25-j35 Stub",
            mode = TxLineMode.IMPEDANCE_MATCH,
            topology = TxMatchTopology.SHUNT_STUB_SHORT,
            z0Ohm = 50.0,
            freqMhz = 433.92,
            lengthMm = 100.0,
            velocityFactor = 0.70,
            attenuationDbPer100m = 0.0,
            rsOhm = 50.0,
            xsOhm = 0.0,
            rlOhm = 25.0,
            xlOhm = -35.0
        ),
        TxLinePreset(
            id = "dipole_75",
            name = "75Ω Antenna 100 MHz",
            mode = TxLineMode.TERMINATED_LINE,
            topology = TxMatchTopology.L_NETWORK,
            z0Ohm = 75.0,
            freqMhz = 100.0,
            lengthMm = 2000.0,
            velocityFactor = 0.82,
            attenuationDbPer100m = 6.5,
            rsOhm = 75.0,
            xsOhm = 0.0,
            rlOhm = 50.0,
            xlOhm = -20.0
        ),
        TxLinePreset(
            id = "fr4_microstrip",
            name = "PCB Microstrip 1.8G",
            mode = TxLineMode.LINE_GEOMETRY,
            topology = TxMatchTopology.L_NETWORK,
            z0Ohm = 50.0,
            freqMhz = 1800.0,
            lengthMm = 45.0,
            velocityFactor = 0.55,
            attenuationDbPer100m = 0.0,
            rsOhm = 50.0,
            xsOhm = 0.0,
            rlOhm = 50.0,
            xlOhm = 0.0
        )
    )

    fun reflectionCoefficient(z: RfComplex, z0Ohm: Double): RfComplex {
        val z0 = RfComplex(z0Ohm.coerceAtLeast(1e-6), 0.0)
        return (z - z0) / (z + z0)
    }

    fun impedanceFromGamma(gamma: RfComplex, z0Ohm: Double): RfComplex {
        val onePlus = RfComplex.ONE + gamma
        val oneMinus = RfComplex.ONE - gamma
        return (onePlus / oneMinus) * z0Ohm
    }

    fun vswrFromGammaMag(gammaMag: Double): Double {
        val g = gammaMag.coerceIn(0.0, 0.999999)
        return if (g >= 0.999999) Double.POSITIVE_INFINITY else (1.0 + g) / (1.0 - g)
    }

    fun returnLossDbFromGammaMag(gammaMag: Double): Double {
        val g = gammaMag.coerceAtLeast(1e-9)
        return -20.0 * log10(g.coerceAtMost(1.0))
    }

    /**
     * Exact analysis of a lossy or lossless transmission line terminated in a complex load ZL.
     */
    fun analyzeLine(
        z0Ohm: Double,
        freqHz: Double,
        lengthMeters: Double,
        velocityFactor: Double,
        attenuationDbPer100m: Double,
        loadZ: RfComplex
    ): TxLineAnalysisResult {
        val safeZ0 = z0Ohm.coerceIn(1.0, 2000.0)
        val safeFreq = freqHz.coerceIn(1.0, 1e12)
        val safeLen = lengthMeters.coerceIn(0.0, 1000.0)
        val safeVf = velocityFactor.coerceIn(0.1, 1.0)
        val safeAtten = attenuationDbPer100m.coerceIn(0.0, 5000.0)
        val safeLoad = RfComplex(loadZ.re.coerceAtLeast(1e-4), loadZ.im)

        val vp = SPEED_OF_LIGHT * safeVf
        val wavelength = vp / safeFreq
        val beta = 2.0 * PI / wavelength
        val alpha = (safeAtten / 100.0) / DB_PER_NEPER // Np/m
        val gammaProp = RfComplex(alpha, beta)

        val z0C = RfComplex(safeZ0, 0.0)
        val gammaL = reflectionCoefficient(safeLoad, safeZ0)
        val expNeg2gl = RfComplex.expComplex(gammaProp * (-2.0 * safeLen))
        val gammaIn = gammaL * expNeg2gl

        val tanhGl = RfComplex.tanh(gammaProp * safeLen)
        val zIn = z0C * ((safeLoad + z0C * tanhGl) / (z0C + safeLoad * tanhGl))
        val yInMs = zIn.inv() * 1000.0

        val gMag = gammaL.mag().coerceIn(0.0, 1.0)
        val vswr = vswrFromGammaMag(gMag)
        val rlDb = returnLossDbFromGammaMag(gMag)
        val reflPowerPct = (gMag * gMag) * 100.0
        val txPowerPct = (1.0 - gMag * gMag).coerceAtLeast(0.0) * 100.0
        val mismatchLossDb = if (gMag >= 0.999999) Double.POSITIVE_INFINITY else -10.0 * log10((1.0 - gMag * gMag).coerceAtLeast(1e-12))

        val elecLambda = safeLen / wavelength
        val elecDeg = (elecLambda * 360.0) % 360.0
        val delayNs = (safeLen / vp) * 1e9
        val totalLossDb = (safeAtten / 100.0) * safeLen

        // Rotation trajectory on Smith chart from load (d=0) to input (d=l)
        val arcSteps = 48
        val smithArc = (0..arcSteps).map { idx ->
            val d = safeLen * (idx.toDouble() / arcSteps)
            gammaL * RfComplex.expComplex(gammaProp * (-2.0 * d))
        }

        // Standing wave envelope |V(d)| and |I(d)| normalized by incident wave magnitude |V+|
        val swSteps = 48
        val swSamples = (0..swSteps).map { idx ->
            val frac = idx.toDouble() / swSteps // 0 = load, 1 = source
            val d = safeLen * frac
            val gLocal = gammaL * RfComplex.expComplex(gammaProp * (-2.0 * d))
            val attenGrow = exp((alpha * d).coerceIn(0.0, 6.0))
            val vMag = attenGrow * (RfComplex.ONE + gLocal).mag()
            val iMag = attenGrow * (RfComplex.ONE - gLocal).mag()
            StandingWaveSample(fractionFromLoad = frac, vMagNorm = vMag, iMagNorm = iMag)
        }

        return TxLineAnalysisResult(
            z0Ohm = safeZ0,
            freqHz = safeFreq,
            lengthMeters = safeLen,
            velocityFactor = safeVf,
            attenuationDbPer100m = safeAtten,
            loadZ = safeLoad,
            inputZ = zIn,
            inputYMs = yInMs,
            gammaLoad = gammaL,
            gammaInput = gammaIn,
            vswr = vswr,
            returnLossDb = rlDb,
            mismatchLossDb = mismatchLossDb,
            reflectedPowerPct = reflPowerPct,
            transmittedPowerPct = txPowerPct,
            wavelengthM = wavelength,
            electricalLengthDeg = elecDeg,
            electricalLengthLambda = elecLambda,
            groupVelocityMs = vp,
            propagationDelayNs = delayNs,
            totalLineLossDb = totalLossDb,
            smithArcPoints = smithArc,
            standingWave = swSamples
        )
    }

    /**
     * Generates all valid matching solutions for the chosen topology and complex source/load pair.
     * Target condition: input impedance looking into network+load equals Z_S* (conjugate match).
     */
    fun synthesizeMatch(
        topology: TxMatchTopology,
        freqHz: Double,
        z0LineOhm: Double,
        velocityFactor: Double,
        sourceZ: RfComplex,
        loadZ: RfComplex
    ): List<MatchNetworkSolution> {
        val safeFreq = freqHz.coerceIn(1.0, 1e12)
        val safeSource = RfComplex(sourceZ.re.coerceAtLeast(1e-3), sourceZ.im)
        val safeLoad = RfComplex(loadZ.re.coerceAtLeast(1e-3), loadZ.im)
        return when (topology) {
            TxMatchTopology.L_NETWORK -> synthesizeComplexLNetwork(safeFreq, safeSource, safeLoad)
            TxMatchTopology.QUARTER_WAVE -> synthesizeQuarterWave(safeFreq, velocityFactor.coerceIn(0.1, 1.0), safeSource, safeLoad)
            TxMatchTopology.SHUNT_STUB_SHORT -> synthesizeShuntStub(safeFreq, z0LineOhm.coerceIn(1.0, 2000.0), velocityFactor.coerceIn(0.1, 1.0), safeLoad, shorted = true)
            TxMatchTopology.SHUNT_STUB_OPEN -> synthesizeShuntStub(safeFreq, z0LineOhm.coerceIn(1.0, 2000.0), velocityFactor.coerceIn(0.1, 1.0), safeLoad, shorted = false)
        }
    }

    private fun reactanceToComponent(
        placement: MatchElementKind,
        label: String,
        xOhm: Double,
        freqHz: Double
    ): MatchReactanceComponent {
        val omega = 2.0 * PI * freqHz
        val isInd = xOhm >= 0.0
        val magX = abs(xOhm).coerceAtLeast(1e-6)
        return if (isInd) {
            val lH = magX / omega
            MatchReactanceComponent(
                placement = placement,
                label = label,
                reactanceOhm = xOhm,
                isInductive = true,
                componentValueText = "L = ${TxLineFormatter.inductance(lH)}",
                valueBase = lH,
                unitHint = "H"
            )
        } else {
            val cF = 1.0 / (omega * magX)
            MatchReactanceComponent(
                placement = placement,
                label = label,
                reactanceOhm = xOhm,
                isInductive = false,
                componentValueText = "C = ${TxLineFormatter.capacitance(cF)}",
                valueBase = cF,
                unitHint = "F"
            )
        }
    }

    private fun synthesizeComplexLNetwork(
        freqHz: Double,
        zs: RfComplex,
        zl: RfComplex
    ): List<MatchNetworkSolution> {
        val rs = zs.re
        val xs = zs.im
        val rl = zl.re
        val xl = zl.im
        val zNorm = rs.coerceAtLeast(1.0)
        val solutions = mutableListOf<MatchNetworkSolution>()

        // Conjugate target at source side: Z_target = RS - j*XS
        val zTarget = zs.conj()

        // Family A: Shunt element (B_p) at LOAD, Series element (X_s) toward SOURCE
        // Need Re(1 / (Y_L + j*B_p)) = R_S  =>  G_L / (G_L^2 + (B_L + B_p)^2) = R_S
        val yL = zl.inv()
        val gL = yL.re
        val bL = yL.im
        val radicandA = gL / rs - gL * gL
        if (radicandA >= -1e-9) {
            val root = sqrt(max(0.0, radicandA))
            listOf(root, -root).distinctBy { kotlin.math.round(it * 1e7) }.forEachIndexed { idx, bTarget ->
                val bShunt = bTarget - bL
                val zMid = RfComplex(gL, bTarget).inv()
                val xSeries = (-xs) - zMid.im
                val xShunt = if (abs(bShunt) < 1e-9) 1e9 else -1.0 / bShunt

                val elems = mutableListOf<MatchReactanceComponent>()
                if (abs(bShunt) > 1e-7) {
                    elems.add(reactanceToComponent(MatchElementKind.SHUNT_LOAD, "Shunt", xShunt, freqHz))
                }
                if (abs(xSeries) > 1e-3) {
                    elems.add(reactanceToComponent(MatchElementKind.SERIES_SOURCE, "Series", xSeries, freqHz))
                }
                val zIn = if (abs(bShunt) > 1e-7) {
                    RfComplex(gL, bL + bShunt).inv() + RfComplex(0.0, xSeries)
                } else {
                    zl + RfComplex(0.0, xSeries)
                }
                val gammaRes = (zIn - zTarget) / (zIn + zs)
                val gResMag = gammaRes.mag().coerceIn(0.0, 1.0)
                val q = max(abs(bTarget) / gL.coerceAtLeast(1e-9), abs(zMid.im) / rs.coerceAtLeast(1e-9))
                val bw = if (q > 1e-3) freqHz / q else freqHz * 10.0

                val smithPath = buildList {
                    val p0 = reflectionCoefficient(zl, zNorm)
                    add(p0)
                    // Sweep shunt susceptance from 0 -> bShunt
                    for (s in 1..16) {
                        val frac = s / 16.0
                        val zStep = RfComplex(gL, bL + bShunt * frac).inv()
                        add(reflectionCoefficient(zStep, zNorm))
                    }
                    // Sweep series reactance from 0 -> xSeries
                    for (s in 1..16) {
                        val frac = s / 16.0
                        add(reflectionCoefficient(zMid + RfComplex(0.0, xSeries * frac), zNorm))
                    }
                }

                val isLp = elems.any { it.placement == MatchElementKind.SERIES_SOURCE && it.isInductive } &&
                    elems.any { it.placement == MatchElementKind.SHUNT_LOAD && !it.isInductive }
                val isHp = elems.any { it.placement == MatchElementKind.SERIES_SOURCE && !it.isInductive } &&
                    elems.any { it.placement == MatchElementKind.SHUNT_LOAD && it.isInductive }
                val styleTag = when {
                    isLp -> "Low-Pass"
                    isHp -> "High-Pass"
                    else -> "Branch ${idx + 1}"
                }

                solutions.add(
                    MatchNetworkSolution(
                        id = "l_shunt_load_$idx",
                        title = "Shunt-Load / Series-Src ($styleTag)",
                        subtitle = if (elems.isEmpty()) "Already matched" else elems.joinToString(" + ") {
                            "${it.label} ${if (it.isInductive) "L" else "C"}"
                        },
                        topology = TxMatchTopology.L_NETWORK,
                        elements = elems,
                        qFactor = q,
                        estBandwidthHz = bw,
                        matchedZin = zIn,
                        residualVswr = vswrFromGammaMag(gResMag),
                        returnLossDb = returnLossDbFromGammaMag(gResMag),
                        smithPath = smithPath,
                        note = if (abs(xs) > 1e-4) "Cancels source reactance X_S = ${TxLineFormatter.num(xs, 1)}Ω for conjugate match." else "Transforms ${zl.format(1)} → ${zTarget.format(1)}."
                    )
                )
            }
        }

        // Family B: Series element (X_s) at LOAD, Shunt element (B_p) toward SOURCE
        // Need Re(1 / (Z_L + j*X_s)) = G_target = Re(1 / Z_S*)
        val yTarget = zTarget.inv()
        val gTarget = yTarget.re
        val bTarget = yTarget.im
        val radicandB = rl / gTarget - rl * rl
        if (radicandB >= -1e-9) {
            val root = sqrt(max(0.0, radicandB))
            listOf(root, -root).distinctBy { kotlin.math.round(it * 1e7) }.forEachIndexed { idx, xMidTotal ->
                val xSeries = xMidTotal - xl
                val zMid = RfComplex(rl, xMidTotal)
                val yMid = zMid.inv()
                val bShunt = bTarget - yMid.im
                val xShunt = if (abs(bShunt) < 1e-9) 1e9 else -1.0 / bShunt

                val elems = mutableListOf<MatchReactanceComponent>()
                if (abs(xSeries) > 1e-3) {
                    elems.add(reactanceToComponent(MatchElementKind.SERIES_LOAD, "Series", xSeries, freqHz))
                }
                if (abs(bShunt) > 1e-7) {
                    elems.add(reactanceToComponent(MatchElementKind.SHUNT_SOURCE, "Shunt", xShunt, freqHz))
                }
                val zIn = (yMid + RfComplex(0.0, bShunt)).inv()
                val gammaRes = (zIn - zTarget) / (zIn + zs)
                val gResMag = gammaRes.mag().coerceIn(0.0, 1.0)
                val q = max(abs(xMidTotal) / rl.coerceAtLeast(1e-9), abs(yMid.im) / gTarget.coerceAtLeast(1e-9))
                val bw = if (q > 1e-3) freqHz / q else freqHz * 10.0

                val smithPath = buildList {
                    add(reflectionCoefficient(zl, zNorm))
                    for (s in 1..16) {
                        val frac = s / 16.0
                        add(reflectionCoefficient(zl + RfComplex(0.0, xSeries * frac), zNorm))
                    }
                    for (s in 1..16) {
                        val frac = s / 16.0
                        val zStep = (yMid + RfComplex(0.0, bShunt * frac)).inv()
                        add(reflectionCoefficient(zStep, zNorm))
                    }
                }

                val isLp = elems.any { it.placement == MatchElementKind.SERIES_LOAD && it.isInductive } &&
                    elems.any { it.placement == MatchElementKind.SHUNT_SOURCE && !it.isInductive }
                val isHp = elems.any { it.placement == MatchElementKind.SERIES_LOAD && !it.isInductive } &&
                    elems.any { it.placement == MatchElementKind.SHUNT_SOURCE && it.isInductive }
                val styleTag = when {
                    isLp -> "Low-Pass"
                    isHp -> "High-Pass"
                    else -> "Branch ${idx + 1}"
                }

                solutions.add(
                    MatchNetworkSolution(
                        id = "l_series_load_$idx",
                        title = "Series-Load / Shunt-Src ($styleTag)",
                        subtitle = if (elems.isEmpty()) "Already matched" else elems.joinToString(" + ") {
                            "${it.label} ${if (it.isInductive) "L" else "C"}"
                        },
                        topology = TxMatchTopology.L_NETWORK,
                        elements = elems,
                        qFactor = q,
                        estBandwidthHz = bw,
                        matchedZin = zIn,
                        residualVswr = vswrFromGammaMag(gResMag),
                        returnLossDb = returnLossDbFromGammaMag(gResMag),
                        smithPath = smithPath,
                        note = if (abs(xs) > 1e-4) "Conjugate match with series element at load." else "Avoids shunt element at reactive load node."
                    )
                )
            }
        }

        // Deduplicate nearly identical networks (e.g. RL == RS)
        return solutions.sortedBy { it.qFactor }.distinctBy { sol ->
            sol.elements.joinToString("|") { "${it.placement}:${(it.reactanceOhm * 10).toInt()}" }
        }
    }

    private fun synthesizeQuarterWave(
        freqHz: Double,
        vf: Double,
        zs: RfComplex,
        zl: RfComplex
    ): List<MatchNetworkSolution> {
        val rs = zs.re.coerceAtLeast(1e-3)
        val rl = zl.re.coerceAtLeast(1e-3)
        val xl = zl.im
        val wavelengthM = (SPEED_OF_LIGHT * vf) / freqHz
        val qLenMm = (wavelengthM / 4.0) * 1000.0
        val zq = sqrt(rs * rl)
        val q = abs(rl - rs) / (2.0 * zq)
        val bw = if (q > 1e-3) freqHz / q else freqHz * 2.0

        val elems = mutableListOf<MatchReactanceComponent>()
        if (abs(xl) > 1e-3) {
            elems.add(reactanceToComponent(MatchElementKind.SERIES_LOAD, "Tune-out", -xl, freqHz))
        }
        elems.add(
            MatchReactanceComponent(
                placement = MatchElementKind.QUARTER_WAVE_LINE,
                label = "λ/4 Line",
                reactanceOhm = zq,
                isInductive = false,
                componentValueText = "Zq = ${TxLineFormatter.num(zq, 2)} Ω • ${TxLineFormatter.lengthMm(qLenMm)}",
                valueBase = zq,
                unitHint = "Ω"
            )
        )

        val zAfterTune = RfComplex(rl, 0.0)
        val zIn = RfComplex((zq * zq) / zAfterTune.re, 0.0)
        val gammaRes = reflectionCoefficient(zIn, rs)
        val gResMag = gammaRes.mag().coerceIn(0.0, 1.0)

        val smithPath = buildList {
            add(reflectionCoefficient(zl, rs))
            if (abs(xl) > 1e-3) {
                for (s in 1..12) {
                    add(reflectionCoefficient(RfComplex(rl, xl * (1.0 - s / 12.0)), rs))
                }
            }
            val gQStart = reflectionCoefficient(zAfterTune, zq)
            for (s in 0..24) {
                val theta = -PI * (s / 24.0)
                val zStep = impedanceFromGamma(gQStart * RfComplex.fromPolar(1.0, theta), zq)
                add(reflectionCoefficient(zStep, rs))
            }
        }

        return listOf(
            MatchNetworkSolution(
                id = "quarter_wave_0",
                title = "Quarter-Wave Transformer (λ/4)",
                subtitle = "Zq = √(RS·RL) = ${TxLineFormatter.num(zq, 2)} Ω",
                topology = TxMatchTopology.QUARTER_WAVE,
                elements = elems,
                qFactor = q,
                estBandwidthHz = bw,
                matchedZin = zIn,
                residualVswr = vswrFromGammaMag(gResMag),
                returnLossDb = returnLossDbFromGammaMag(gResMag),
                smithPath = smithPath,
                sectionImpedanceOhm = zq,
                lineDistanceLambda = 0.25,
                lineDistanceMm = qLenMm,
                note = if (abs(xl) > 1e-3) "Series element cancels load reactance before λ/4 section." else "Purely real resistive transformation at f0."
            )
        )
    }

    private fun synthesizeShuntStub(
        freqHz: Double,
        z0Ohm: Double,
        vf: Double,
        zl: RfComplex,
        shorted: Boolean
    ): List<MatchNetworkSolution> {
        val wavelengthM = (SPEED_OF_LIGHT * vf) / freqHz
        val rl = zl.re / z0Ohm
        val xl = zl.im / z0Ohm

        // Solve t = tan(βd) such that normalized admittance Re(y(d)) == 1
        // Equation: (rl - 1) * t^2 - 2 * xl * t + (rl - rl^2 - xl^2) = 0
        val a = rl - 1.0
        val b = -2.0 * xl
        val c = rl - rl * rl - xl * xl
        val tRoots = if (abs(a) < 1e-9) {
            if (abs(b) > 1e-9) listOf(-c / b) else listOf(0.0)
        } else {
            val disc = (b * b - 4.0 * a * c).coerceAtLeast(0.0)
            val s = sqrt(disc)
            listOf((-b + s) / (2.0 * a), (-b - s) / (2.0 * a))
        }

        val y0 = 1.0 / z0Ohm
        return tRoots.mapIndexed { idx, t ->
            var dLambda = atan(t) / (2.0 * PI)
            if (dLambda < 0.0) dLambda += 0.5

            // Normalized line impedance & admittance at distance d from load
            val zNormD = if (abs(t) > 1e6) {
                RfComplex(1.0, 0.0) / RfComplex(rl, xl)
            } else {
                val num = RfComplex(rl, xl + t)
                val den = RfComplex(1.0 - xl * t, rl * t)
                num / den
            }
            val yNormD = zNormD.inv()
            val bStubNorm = -yNormD.im // Cancels line susceptance

            // Stub length: shorted => y_stub = -j*cot(βl) = j*b => tan(βl) = -1/b
            //              open    => y_stub =  j*tan(βl) = j*b => tan(βl) = b
            val rawBetaL = if (shorted) {
                if (abs(bStubNorm) < 1e-9) PI / 2.0 else atan(-1.0 / bStubNorm)
            } else {
                atan(bStubNorm)
            }
            var lStubLambda = rawBetaL / (2.0 * PI)
            while (lStubLambda < 0.0) lStubLambda += 0.5

            // Verify matched input impedance mathematically
            val betaD = 2.0 * PI * dLambda
            val betaL = 2.0 * PI * lStubLambda
            val yStubActual = if (shorted) {
                val tanL = tan(betaL)
                RfComplex(0.0, if (abs(tanL) < 1e-9) -1e9 else -1.0 / tanL) * y0
            } else {
                RfComplex(0.0, tan(betaL)) * y0
            }
            val zLineActual = if (abs(tan(betaD)) > 1e6) {
                RfComplex(z0Ohm * z0Ohm, 0.0) / zl
            } else {
                val zt = RfComplex(0.0, tan(betaD))
                val z0c = RfComplex(z0Ohm, 0.0)
                z0c * ((zl + z0c * zt) / (z0c + zl * zt))
            }
            val zInMatched = (zLineActual.inv() + yStubActual).inv()
            val gRes = reflectionCoefficient(zInMatched, z0Ohm).mag().coerceIn(0.0, 1.0)

            val dMm = dLambda * wavelengthM * 1000.0
            val lMm = lStubLambda * wavelengthM * 1000.0
            val stubX = if (abs(bStubNorm) < 1e-9) 1e9 else -z0Ohm / bStubNorm

            val gLoad = reflectionCoefficient(zl, z0Ohm)
            val smithPath = buildList {
                // Constant-VSWR arc from load to distance d
                for (s in 0..20) {
                    val frac = s / 20.0
                    add(gLoad * RfComplex.fromPolar(1.0, -4.0 * PI * dLambda * frac))
                }
                // Shunt stub moves along g = 1 circle to origin (0,0)
                for (s in 1..16) {
                    val frac = s / 16.0
                    val yStep = yNormD + RfComplex(0.0, bStubNorm * frac)
                    val zStep = yStep.inv() * z0Ohm
                    add(reflectionCoefficient(zStep, z0Ohm))
                }
            }

            MatchNetworkSolution(
                id = "stub_${if (shorted) "sc" else "oc"}_$idx",
                title = "${if (shorted) "Shorted" else "Open"} Shunt Stub #${idx + 1}",
                subtitle = "d = ${TxLineFormatter.num(dLambda, 3)}λ (${TxLineFormatter.lengthMm(dMm)}) • l = ${TxLineFormatter.num(lStubLambda, 3)}λ (${TxLineFormatter.lengthMm(lMm)})",
                topology = if (shorted) TxMatchTopology.SHUNT_STUB_SHORT else TxMatchTopology.SHUNT_STUB_OPEN,
                elements = listOf(
                    MatchReactanceComponent(
                        placement = if (shorted) MatchElementKind.STUB_SHORT else MatchElementKind.STUB_OPEN,
                        label = if (shorted) "Short Stub" else "Open Stub",
                        reactanceOhm = stubX,
                        isInductive = stubX >= 0.0,
                        componentValueText = "l_s = ${TxLineFormatter.lengthMm(lMm)} (${TxLineFormatter.num(lStubLambda, 3)}λ)",
                        valueBase = lStubLambda,
                        unitHint = "λ"
                    )
                ),
                qFactor = abs(bStubNorm).coerceAtLeast(0.5),
                estBandwidthHz = freqHz / abs(bStubNorm).coerceAtLeast(0.8),
                matchedZin = zInMatched,
                residualVswr = vswrFromGammaMag(gRes),
                returnLossDb = returnLossDbFromGammaMag(gRes),
                smithPath = smithPath,
                sectionImpedanceOhm = z0Ohm,
                lineDistanceLambda = dLambda,
                lineDistanceMm = dMm,
                stubLengthLambda = lStubLambda,
                stubLengthMm = lMm,
                note = "Line ${TxLineFormatter.num(dLambda, 3)}λ from load reaches Re(y) = 1.0 (G = ${TxLineFormatter.num(y0 * 1000.0, 1)} mS)."
            )
        }.sortedBy { it.lineDistanceLambda + it.stubLengthLambda }
    }

    /**
     * Physical transmission line geometry synthesis (Coaxial, Microstrip IPC-2141, Twin-Lead).
     */
    fun calculateGeometry(
        geometry: TxGeometryType,
        freqHz: Double,
        er: Double,
        dimAMm: Double, // Coax: inner d | Microstrip: trace W | Twin-Lead: wire d
        dimBMm: Double, // Coax: shield D | Microstrip: substrate H | Twin-Lead: spacing S
        thicknessMm: Double = 0.035 // Microstrip copper thickness (1 oz = 0.035 mm)
    ): TxGeometryResult {
        val safeEr = er.coerceIn(1.0, 20.0)
        val safeFreq = freqHz.coerceIn(1.0, 1e12)

        return when (geometry) {
            TxGeometryType.COAXIAL -> {
                val d = dimAMm.coerceAtLeast(0.01)
                val bigD = dimBMm.coerceAtLeast(d * 1.05)
                val z0 = (138.0 / sqrt(safeEr)) * log10(bigD / d)
                val vf = 1.0 / sqrt(safeEr)
                val vp = SPEED_OF_LIGHT * vf
                val cPerM = 1.0 / (z0 * vp)
                val lPerM = z0 / vp
                TxGeometryResult(
                    geometry = geometry,
                    z0Ohm = z0,
                    effectiveEr = safeEr,
                    velocityFactor = vf,
                    capacitancePfPerM = cPerM * 1e12,
                    inductanceNhPerM = lPerM * 1e9,
                    propagationDelayNsPerM = (1.0 / vp) * 1e9,
                    wavelengthMm = (vp / safeFreq) * 1000.0,
                    formulaSummary = "Z0 = (138 / √εr) · log₁₀(D / d)"
                )
            }

            TxGeometryType.MICROSTRIP -> {
                val w = dimAMm.coerceAtLeast(0.05)
                val h = dimBMm.coerceAtLeast(0.02)
                val t = thicknessMm.coerceIn(0.0, h * 0.5)
                // Effective width correction (IPC-2141 / Hammerstad)
                val wEff = if (t > 0.0) {
                    w + (t / PI) * (1.0 + ln(2.0 * h / t))
                } else w
                val ratio = wEff / h
                // Hammerstad-Jensen effective dielectric constant
                val eEff = (safeEr + 1.0) / 2.0 +
                    ((safeEr - 1.0) / 2.0) * (1.0 / sqrt(1.0 + 12.0 / ratio))
                val z0 = if (ratio <= 1.0) {
                    (60.0 / sqrt(eEff)) * ln(8.0 / ratio + ratio / 4.0)
                } else {
                    (120.0 * PI) / (sqrt(eEff) * (ratio + 1.393 + 0.667 * ln(ratio + 1.444)))
                }
                val vf = 1.0 / sqrt(eEff)
                val vp = SPEED_OF_LIGHT * vf
                val cPerM = 1.0 / (z0 * vp)
                val lPerM = z0 / vp
                TxGeometryResult(
                    geometry = geometry,
                    z0Ohm = z0,
                    effectiveEr = eEff,
                    velocityFactor = vf,
                    capacitancePfPerM = cPerM * 1e12,
                    inductanceNhPerM = lPerM * 1e9,
                    propagationDelayNsPerM = (1.0 / vp) * 1e9,
                    wavelengthMm = (vp / safeFreq) * 1000.0,
                    formulaSummary = "Hammerstad-Jensen microstrip • εeff = ${TxLineFormatter.num(eEff, 2)}"
                )
            }

            TxGeometryType.TWIN_LEAD -> {
                val d = dimAMm.coerceAtLeast(0.05)
                val s = dimBMm.coerceAtLeast(d * 1.1)
                val z0 = (120.0 / sqrt(safeEr)) * acosh(s / d)
                val vf = 1.0 / sqrt(safeEr)
                val vp = SPEED_OF_LIGHT * vf
                val cPerM = 1.0 / (z0 * vp)
                val lPerM = z0 / vp
                TxGeometryResult(
                    geometry = geometry,
                    z0Ohm = z0,
                    effectiveEr = safeEr,
                    velocityFactor = vf,
                    capacitancePfPerM = cPerM * 1e12,
                    inductanceNhPerM = lPerM * 1e9,
                    propagationDelayNsPerM = (1.0 / vp) * 1e9,
                    wavelengthMm = (vp / safeFreq) * 1000.0,
                    formulaSummary = "Z0 = (120 / √εr) · acosh(S / d)"
                )
            }
        }
    }

    data class SParameterPoint(
        val freqHz: Double,
        val s11: RfComplex,
        val s21: RfComplex,
        val s12: RfComplex,
        val s22: RfComplex
    )

    private data class AbcdMatrix(
        val a: RfComplex,
        val b: RfComplex,
        val c: RfComplex,
        val d: RfComplex
    ) {
        operator fun times(other: AbcdMatrix) = AbcdMatrix(
            a = a * other.a + b * other.c,
            b = a * other.b + b * other.d,
            c = c * other.a + d * other.c,
            d = c * other.b + d * other.d
        )

        fun toSParameters(z0Ohm: Double, freqHz: Double): SParameterPoint {
            val z0 = z0Ohm.coerceAtLeast(1.0)
            val denom = a + (b / z0) + (c * z0) + d
            val s11 = (a + (b / z0) - (c * z0) - d) / denom
            val s21 = RfComplex(2.0, 0.0) / denom
            val det = a * d - b * c
            val s12 = (det * 2.0) / denom
            val s22 = (RfComplex(-a.re, -a.im) + (b / z0) - (c * z0) + d) / denom
            return SParameterPoint(freqHz, s11, s21, s12, s22)
        }

        companion object {
            val IDENTITY = AbcdMatrix(RfComplex.ONE, RfComplex.ZERO, RfComplex.ZERO, RfComplex.ONE)
            fun seriesImpedance(z: RfComplex) = AbcdMatrix(RfComplex.ONE, z, RfComplex.ZERO, RfComplex.ONE)
            fun shuntAdmittance(y: RfComplex) = AbcdMatrix(RfComplex.ONE, RfComplex.ZERO, y, RfComplex.ONE)
            fun txLine(z0: Double, gammaL: RfComplex): AbcdMatrix {
                // cosh(a+jb) = cosh(a)cos(b) + j*sinh(a)sin(b)
                val ch = RfComplex(cosh(gammaL.re) * cos(gammaL.im), sinh(gammaL.re) * sin(gammaL.im))
                val sh = RfComplex(sinh(gammaL.re) * cos(gammaL.im), cosh(gammaL.re) * sin(gammaL.im))
                return AbcdMatrix(ch, sh * z0, sh / z0, ch)
            }
        }
    }

    /**
     * Generates a broadband S-parameter sweep (51 points around center frequency)
     * for either a terminated transmission line segment or a synthesized matching network.
     */
    fun sweepSParametersForLine(
        z0Ohm: Double,
        centerFreqHz: Double,
        lengthMeters: Double,
        velocityFactor: Double,
        attenuationDbPer100m: Double,
        refZ0Ohm: Double = z0Ohm,
        points: Int = 51
    ): List<SParameterPoint> {
        val fMin = (centerFreqHz * 0.2).coerceAtLeast(1e3)
        val fMax = centerFreqHz * 2.2
        val vp = SPEED_OF_LIGHT * velocityFactor.coerceIn(0.1, 1.0)
        val alpha = (attenuationDbPer100m.coerceAtLeast(0.0) / 100.0) / DB_PER_NEPER
        return (0 until points).map { idx ->
            val f = fMin + (fMax - fMin) * (idx.toDouble() / (points - 1).coerceAtLeast(1))
            val beta = 2.0 * PI * f / vp
            val abcd = AbcdMatrix.txLine(z0Ohm.coerceAtLeast(1.0), RfComplex(alpha * lengthMeters, beta * lengthMeters))
            abcd.toSParameters(refZ0Ohm, f)
        }
    }

    fun sweepSParametersForMatch(
        solution: MatchNetworkSolution,
        centerFreqHz: Double,
        refZ0Ohm: Double = 50.0,
        velocityFactor: Double = 0.66,
        points: Int = 51
    ): List<SParameterPoint> {
        val fMin = (centerFreqHz * 0.2).coerceAtLeast(1e3)
        val fMax = centerFreqHz * 2.2
        val vp = SPEED_OF_LIGHT * velocityFactor.coerceIn(0.1, 1.0)

        return (0 until points).map { idx ->
            val f = fMin + (fMax - fMin) * (idx.toDouble() / (points - 1).coerceAtLeast(1))
            val omega = 2.0 * PI * f
            var total = AbcdMatrix.IDENTITY

            when (solution.topology) {
                TxMatchTopology.QUARTER_WAVE -> {
                    val qLenM = solution.lineDistanceMm / 1000.0
                    val beta = 2.0 * PI * f / vp
                    total = total * AbcdMatrix.txLine(solution.sectionImpedanceOhm.coerceAtLeast(1.0), RfComplex(0.0, beta * qLenM))
                    solution.elements.filter { it.placement == MatchElementKind.SERIES_LOAD }.forEach { elem ->
                        val z = if (elem.isInductive) RfComplex(0.0, omega * elem.valueBase) else RfComplex(0.0, -1.0 / (omega * elem.valueBase).coerceAtLeast(1e-12))
                        total = total * AbcdMatrix.seriesImpedance(z)
                    }
                }
                TxMatchTopology.SHUNT_STUB_SHORT, TxMatchTopology.SHUNT_STUB_OPEN -> {
                    val beta = 2.0 * PI * f / vp
                    val dM = solution.lineDistanceMm / 1000.0
                    val lM = solution.stubLengthMm / 1000.0
                    val y0 = 1.0 / solution.sectionImpedanceOhm.coerceAtLeast(1.0)
                    val isShort = solution.topology == TxMatchTopology.SHUNT_STUB_SHORT
                    val yStub = if (isShort) {
                        val t = tan(beta * lM)
                        RfComplex(0.0, if (abs(t) < 1e-9) -1e9 else -y0 / t)
                    } else {
                        RfComplex(0.0, y0 * tan(beta * lM))
                    }
                    total = AbcdMatrix.shuntAdmittance(yStub) * AbcdMatrix.txLine(solution.sectionImpedanceOhm.coerceAtLeast(1.0), RfComplex(0.0, beta * dM))
                }
                TxMatchTopology.L_NETWORK -> {
                    val ordered = solution.elements.sortedBy {
                        when (it.placement) {
                            MatchElementKind.SHUNT_SOURCE -> 0
                            MatchElementKind.SERIES_SOURCE -> 1
                            MatchElementKind.SERIES_LOAD -> 2
                            MatchElementKind.SHUNT_LOAD -> 3
                            else -> 4
                        }
                    }
                    ordered.forEach { elem ->
                        val z = if (elem.isInductive) RfComplex(0.0, omega * elem.valueBase) else RfComplex(0.0, -1.0 / (omega * elem.valueBase).coerceAtLeast(1e-12))
                        total = if (elem.placement == MatchElementKind.SHUNT_SOURCE || elem.placement == MatchElementKind.SHUNT_LOAD) {
                            total * AbcdMatrix.shuntAdmittance(z.inv())
                        } else {
                            total * AbcdMatrix.seriesImpedance(z)
                        }
                    }
                }
            }
            total.toSParameters(refZ0Ohm, f)
        }
    }

    /** Formats a list of S-parameter points into standard Touchstone 1.0 (.s2p) text (`# MHZ S MA R <Z0>`). */
    fun formatTouchstoneS2p(
        title: String,
        refZ0Ohm: Double,
        points: List<SParameterPoint>
    ): String = buildString {
        appendLine("! Perfect Simulator RF Touchstone 1.0 Export")
        appendLine("! Circuit: $title")
        appendLine("# MHZ S MA R ${TxLineFormatter.num(refZ0Ohm, 2)}")
        appendLine("! Freq(MHz)  |S11| angS11  |S21| angS21  |S12| angS12  |S22| angS22")
        points.forEach { pt ->
            val fMhz = pt.freqHz / 1e6
            appendLine(
                String.format(
                    Locale.US,
                    "%.4f  %.6f %.2f  %.6f %.2f  %.6f %.2f  %.6f %.2f",
                    fMhz,
                    pt.s11.mag(), pt.s11.angleDeg(),
                    pt.s21.mag(), pt.s21.angleDeg(),
                    pt.s12.mag(), pt.s12.angleDeg(),
                    pt.s22.mag(), pt.s22.angleDeg()
                )
            )
        }
    }
}
