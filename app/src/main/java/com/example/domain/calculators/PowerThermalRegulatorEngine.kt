package com.example.domain.calculators

import java.util.Locale
import kotlin.math.abs

object PowerThermalRegulatorEngine {

    enum class ThermalLabMode(val label: String) {
        ZENER("Zener Shunt"),
        LDO("LDO Regulator"),
        HEATSINK("Heatsink Thermal")
    }

    data class ZenerPreset(
        val id: String,
        val label: String,
        val vInMin: Double,
        val vInMax: Double,
        val vZener: Double,
        val iLoadMinMa: Double,
        val iLoadMaxMa: Double,
        val iZMinMa: Double
    )

    data class ZenerResult(
        val isValid: Boolean,
        val warning: String,
        val rsMaxOhm: Double,
        val rsMinOhm: Double,
        val recommendedE12Ohm: Double,
        val recommendedE24Ohm: Double,
        val iZMinActualMa: Double,
        val iZMaxActualMa: Double,
        val iSourceMaxMa: Double,
        val pRsMaxMw: Double,
        val pZenerMaxMw: Double,
        val recommendedRsWattW: Double,
        val recommendedZenerWattW: Double,
        val efficiencyWorstPct: Double
    )

    data class LdoPreset(
        val id: String,
        val label: String,
        val vIn: Double,
        val vOut: Double,
        val iLoadMa: Double,
        val iQuiescentMa: Double,
        val vDropout: Double
    )

    data class LdoResult(
        val isValid: Boolean,
        val isInDropout: Boolean,
        val warning: String,
        val headroomV: Double,
        val pDropMw: Double,
        val pQuiescentMw: Double,
        val pTotalLossMw: Double,
        val pLoadMw: Double,
        val efficiencyPct: Double,
        val suggestedR2ForR1_240Ohm: Double
    )

    data class HeatsinkPreset(
        val id: String,
        val label: String,
        val powerW: Double,
        val ambientC: Double,
        val tjMaxC: Double,
        val rthJc: Double,
        val rthCs: Double,
        val rthSa: Double
    )

    data class HeatsinkResult(
        val isValid: Boolean,
        val isOverTemp: Boolean,
        val isWarm: Boolean,
        val tjC: Double,
        val tcC: Double,
        val tsC: Double,
        val ambientC: Double,
        val tjMaxC: Double,
        val totalRth: Double,
        val requiredRthSaMax: Double,
        val thermalMarginC: Double,
        val warning: String
    )

    private val e12Series = listOf(1.0, 1.2, 1.5, 1.8, 2.2, 2.7, 3.3, 3.9, 4.7, 5.6, 6.8, 8.2)
    private val e24Series = listOf(
        1.0, 1.1, 1.2, 1.3, 1.5, 1.6, 1.8, 2.0, 2.2, 2.4, 2.7, 3.0,
        3.3, 3.6, 3.9, 4.3, 4.7, 5.1, 5.6, 6.2, 6.8, 7.5, 8.2, 9.1
    )
    private val standardWattages = listOf(0.125, 0.25, 0.5, 1.0, 2.0, 3.0, 5.0, 10.0, 20.0)

    val zenerPresets: List<ZenerPreset> = listOf(
        ZenerPreset("zen_12_5v1", "12V→5.1V MCU", 11.0, 13.0, 5.1, 5.0, 25.0, 5.0),
        ZenerPreset("zen_24_12v", "24V→12V Logic", 22.0, 26.0, 12.0, 10.0, 40.0, 5.0),
        ZenerPreset("zen_9_3v3", "9V→3.3V Sensor", 8.0, 10.0, 3.3, 2.0, 15.0, 5.0),
        ZenerPreset("zen_15_6v2", "15V→6.2V Ref", 14.0, 16.0, 6.2, 1.0, 10.0, 5.0)
    )

    val ldoPresets: List<LdoPreset> = listOf(
        LdoPreset("ldo_ams1117", "5V→3.3V AMS1117", 5.0, 3.3, 500.0, 5.0, 1.1),
        LdoPreset("ldo_7805_12v", "12V→5V LM7805", 12.0, 5.0, 350.0, 5.0, 2.0),
        LdoPreset("ldo_9_3v3_low", "9V→3.3V Low-Iq", 9.0, 3.3, 150.0, 0.05, 0.35),
        LdoPreset("ldo_12_3v3_hot", "12V→3.3V 1A (Hot)", 12.0, 3.3, 1000.0, 5.0, 1.2),
        LdoPreset("ldo_dropout_chk", "3.8V→3.3V Dropout", 3.8, 3.3, 400.0, 4.0, 1.1)
    )

    val heatsinkPresets: List<HeatsinkPreset> = listOf(
        HeatsinkPreset("hs_to220_bare", "TO-220 Bare (1.5W)", 1.5, 25.0, 125.0, 3.0, 0.0, 62.0),
        HeatsinkPreset("hs_to220_clip", "TO-220 Clip-On", 3.0, 35.0, 125.0, 3.0, 0.8, 15.0),
        HeatsinkPreset("hs_to220_ext", "TO-220 Extruded", 8.0, 40.0, 150.0, 2.5, 0.5, 4.0),
        HeatsinkPreset("hs_sot223_pcb", "SOT-223 Cu Pour", 0.85, 35.0, 125.0, 15.0, 0.0, 45.0),
        HeatsinkPreset("hs_mosfet_25w", "MOSFET 25W Fin", 25.0, 40.0, 150.0, 1.2, 0.4, 1.8)
    )

    fun computeZener(
        vInMin: Double,
        vInMax: Double,
        vZener: Double,
        iLoadMinMa: Double,
        iLoadMaxMa: Double,
        iZMinMa: Double = 5.0
    ): ZenerResult {
        if (vZener <= 0.0 || vInMin <= 0.0 || vInMax < vInMin || iLoadMaxMa < 0.0 || iLoadMinMa < 0.0 || iLoadMaxMa < iLoadMinMa || iZMinMa <= 0.0) {
            return ZenerResult(false, "Check that VinMax ≥ VinMin > Vz and ILoadMax ≥ ILoadMin ≥ 0.", 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0)
        }
        if (vInMin <= vZener) {
            return ZenerResult(false, "VinMin (${formatNum(vInMin)} V) must be strictly above Vz (${formatNum(vZener)} V) to stay in regulation.", 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0)
        }

        val iMinTotalA = (iLoadMaxMa + iZMinMa) / 1000.0
        val rsMax = (vInMin - vZener) / iMinTotalA
        val e12 = Analog555LedOpAmpEngine.nearestStandardValue(rsMax, e12Series, preferCeiling = false).let { candidate ->
            // Prefer the largest standard E12 resistor <= rsMax so Iz never drops below iZMinMa
            if (candidate > rsMax) largestStandardAtMost(rsMax, e12Series) else candidate
        }
        val e24 = largestStandardAtMost(rsMax, e24Series)
        val rsActual = e12.coerceAtLeast(1.0)

        val iSourceMinMa = ((vInMin - vZener) / rsActual) * 1000.0
        val iSourceMaxMa = ((vInMax - vZener) / rsActual) * 1000.0
        val iZMinActualMa = (iSourceMinMa - iLoadMaxMa).coerceAtLeast(0.0)
        val iZMaxActualMa = (iSourceMaxMa - iLoadMinMa).coerceAtLeast(0.0)

        val pRsMaxW = ((vInMax - vZener) * (vInMax - vZener)) / rsActual
        val pZenerMaxW = vZener * (iZMaxActualMa / 1000.0)
        val recRsW = standardWattages.firstOrNull { it >= pRsMaxW * 2.0 } ?: 20.0
        val recZenerW = standardWattages.firstOrNull { it >= pZenerMaxW * 2.0 } ?: 20.0

        val pLoadW = vZener * (iLoadMaxMa / 1000.0)
        val pInMaxW = vInMax * (iSourceMaxMa / 1000.0)
        val effWorst = if (pInMaxW > 0.0) (pLoadW / pInMaxW) * 100.0 else 0.0

        val rsMinHint = (vInMax - vZener) / ((iLoadMinMa + (pZenerMaxW / vZener) * 1000.0).coerceAtLeast(1.0) / 1000.0)
        val warn = when {
            pZenerMaxW > 1.0 -> "High Zener dissipation (${formatNum(pZenerMaxW * 1000.0)} mW). Consider an LDO or buck converter."
            pRsMaxW > 1.0 -> "Series resistor burns ${formatNum(pRsMaxW * 1000.0)} mW. Use ≥ ${formatNum(recRsW)} W part or reduce Vin."
            iZMinActualMa < iZMinMa * 0.9 -> "Selected E12 leaves narrow knee-current margin (${formatNum(iZMinActualMa)} mA)."
            else -> ""
        }

        return ZenerResult(
            isValid = true,
            warning = warn,
            rsMaxOhm = rsMax,
            rsMinOhm = rsMinHint,
            recommendedE12Ohm = e12,
            recommendedE24Ohm = e24,
            iZMinActualMa = iZMinActualMa,
            iZMaxActualMa = iZMaxActualMa,
            iSourceMaxMa = iSourceMaxMa,
            pRsMaxMw = pRsMaxW * 1000.0,
            pZenerMaxMw = pZenerMaxW * 1000.0,
            recommendedRsWattW = recRsW,
            recommendedZenerWattW = recZenerW,
            efficiencyWorstPct = effWorst
        )
    }

    fun computeLdo(
        vIn: Double,
        vOut: Double,
        iLoadMa: Double,
        iQuiescentMa: Double,
        vDropout: Double
    ): LdoResult {
        if (vIn <= 0.0 || vOut <= 0.0 || vOut >= vIn || iLoadMa < 0.0 || iQuiescentMa < 0.0 || vDropout < 0.0) {
            return LdoResult(false, false, "Ensure Vin > Vout > 0 and non-negative currents.", 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0)
        }
        val headroom = vIn - vOut
        val inDropout = headroom < vDropout
        val iLoadA = iLoadMa / 1000.0
        val iQA = iQuiescentMa / 1000.0
        val pDropMw = headroom * iLoadA * 1000.0
        val pQMw = vIn * iQA * 1000.0
        val pTotalLossMw = pDropMw + pQMw
        val pLoadMw = vOut * iLoadA * 1000.0
        val pInMw = vIn * (iLoadA + iQA) * 1000.0
        val eff = if (pInMw > 0.0) (pLoadMw / pInMw) * 100.0 else 0.0

        // Standard LM317 / adjustable LDO formula: Vout = 1.25 * (1 + R2 / R1), with R1 = 240 Ω
        val r2 = ((vOut / 1.25) - 1.0).coerceAtLeast(0.0) * 240.0

        val warning = when {
            inDropout -> "Dropout fault: headroom (${formatNum(headroom)} V) < Vdropout (${formatNum(vDropout)} V). Output will sag!"
            pTotalLossMw >= 2000.0 -> "Heavy thermal loss (${formatNum(pTotalLossMw / 1000.0)} W). Mandatory heatsink or switch to a buck converter."
            pTotalLossMw >= 800.0 -> "Noticeable heat (${formatNum(pTotalLossMw / 1000.0)} W). Check Heatsink Thermal tab for Tj."
            else -> ""
        }

        return LdoResult(
            isValid = true,
            isInDropout = inDropout,
            warning = warning,
            headroomV = headroom,
            pDropMw = pDropMw,
            pQuiescentMw = pQMw,
            pTotalLossMw = pTotalLossMw,
            pLoadMw = pLoadMw,
            efficiencyPct = eff,
            suggestedR2ForR1_240Ohm = r2
        )
    }

    fun computeHeatsink(
        powerW: Double,
        ambientC: Double,
        tjMaxC: Double,
        rthJc: Double,
        rthCs: Double,
        rthSa: Double
    ): HeatsinkResult {
        if (powerW <= 0.0 || tjMaxC <= ambientC || rthJc < 0.0 || rthCs < 0.0 || rthSa < 0.0) {
            return HeatsinkResult(false, false, false, 0.0, 0.0, 0.0, ambientC, tjMaxC, 0.0, 0.0, 0.0, "Enter positive Power (W) and TjMax > Ambient (°C).")
        }
        val totalRth = rthJc + rthCs + rthSa
        val tj = ambientC + powerW * totalRth
        val tc = tj - powerW * rthJc
        val ts = tc - powerW * rthCs
        val reqRthSaMax = ((tjMaxC - ambientC) / powerW) - rthJc - rthCs
        val margin = tjMaxC - tj
        val overTemp = tj > tjMaxC
        val warm = !overTemp && margin < 20.0

        val warning = when {
            reqRthSaMax < 0.0 -> "Junction exceeds TjMax even with an ideal 0 °C/W heatsink! Reduce power or pick a lower RθJC package."
            overTemp -> "Thermal overload! Tj (${formatNum(tj)} °C) > TjMax (${formatNum(tjMaxC)} °C). Need RθSA ≤ ${formatNum(reqRthSaMax)} °C/W."
            warm -> "Tight thermal margin (${formatNum(margin)} °C). Consider a larger heatsink or airflow."
            else -> ""
        }

        return HeatsinkResult(
            isValid = true,
            isOverTemp = overTemp,
            isWarm = warm,
            tjC = tj,
            tcC = tc,
            tsC = ts,
            ambientC = ambientC,
            tjMaxC = tjMaxC,
            totalRth = totalRth,
            requiredRthSaMax = reqRthSaMax,
            thermalMarginC = margin,
            warning = warning
        )
    }

    private fun largestStandardAtMost(target: Double, series: List<Double>): Double {
        if (target <= 0.0) return 0.0
        val exp = kotlin.math.floor(kotlin.math.log10(target))
        val candidates = buildList {
            for (offset in -2..1) {
                val mult = Math.pow(10.0, exp + offset)
                series.forEach { add(it * mult) }
            }
        }.sorted()
        return candidates.lastOrNull { it <= target * 1.0001 } ?: candidates.first()
    }

    fun formatNum(value: Double): String {
        val a = abs(value)
        return when {
            a == 0.0 -> "0"
            a >= 1000.0 -> String.format(Locale.US, "%.1f", value).trimEnd('0').trimEnd('.')
            a >= 10.0 -> String.format(Locale.US, "%.2f", value).trimEnd('0').trimEnd('.')
            a >= 1.0 -> String.format(Locale.US, "%.2f", value).trimEnd('0').trimEnd('.')
            else -> String.format(Locale.US, "%.3f", value).trimEnd('0').trimEnd('.')
        }
    }

    fun formatPower(mw: Double): String =
        if (abs(mw) >= 1000.0) "${formatNum(mw / 1000.0)} W" else "${formatNum(mw)} mW"
}
