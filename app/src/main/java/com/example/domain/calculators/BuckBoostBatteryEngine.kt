package com.example.domain.calculators

import java.util.Locale
import kotlin.math.floor
import kotlin.math.sqrt

object BuckBoostBatteryEngine {

    enum class PowerConvTab(val label: String) {
        BUCK("Buck (Step-Down)"),
        BOOST("Boost (Step-Up)"),
        BATTERY("Battery Runtime")
    }

    data class BuckPreset(
        val id: String,
        val label: String,
        val vIn: Double,
        val vOut: Double,
        val iOutA: Double,
        val freqKhz: Double,
        val rippleRatioPct: Double = 30.0,
        val vRippleMv: Double = 50.0,
        val efficiencyPct: Double = 90.0
    )

    data class BoostPreset(
        val id: String,
        val label: String,
        val vIn: Double,
        val vOut: Double,
        val iOutA: Double,
        val freqKhz: Double,
        val rippleRatioPct: Double = 30.0,
        val vRippleMv: Double = 100.0,
        val efficiencyPct: Double = 88.0
    )

    data class BatteryPreset(
        val id: String,
        val label: String,
        val capacityMah: Double,
        val nominalV: Double,
        val loadCurrentMa: Double,
        val effPct: Double = 85.0,
        val usableDodPct: Double = 80.0,
        val chargeCurrentMa: Double = 500.0,
        val chargeEffPct: Double = 85.0
    )

    data class ConverterResult(
        val isValid: Boolean,
        val isBuck: Boolean,
        val dutyCycle: Double = 0.0,
        val dutyPct: Double = 0.0,
        val minInductanceUh: Double = 0.0,
        val recommendedInductanceUh: Double = 0.0,
        val deltaILa: Double = 0.0,
        val avgInductorA: Double = 0.0,
        val peakInductorA: Double = 0.0,
        val rmsInductorA: Double = 0.0,
        val iInAvgA: Double = 0.0,
        val minCapUf: Double = 0.0,
        val maxEsrMohm: Double = 0.0,
        val pOutW: Double = 0.0,
        val pInW: Double = 0.0,
        val pLossW: Double = 0.0,
        val efficiencyPct: Double = 0.0,
        val warning: String = ""
    )

    data class BatteryResult(
        val isValid: Boolean,
        val totalWh: Double = 0.0,
        val usableWh: Double = 0.0,
        val usableAh: Double = 0.0,
        val runtimeHours: Double = 0.0,
        val loadPowerW: Double = 0.0,
        val dischargeCRate: Double = 0.0,
        val chargeCRate: Double = 0.0,
        val chargeTimeHours: Double = 0.0,
        val warning: String = ""
    )

    val buckPresets = listOf(
        BuckPreset("buck_12_5_2", "12V→5V 2A", 12.0, 5.0, 2.0, 500.0, 30.0, 50.0, 90.0),
        BuckPreset("buck_24_12_3", "24V→12V 3A", 24.0, 12.0, 3.0, 400.0, 30.0, 100.0, 92.0),
        BuckPreset("buck_5_3v3_1", "5V→3.3V 1A", 5.0, 3.3, 1.0, 1000.0, 30.0, 30.0, 91.0),
        BuckPreset("buck_48_12_5", "48V→12V 5A", 48.0, 12.0, 5.0, 300.0, 25.0, 100.0, 89.0)
    )

    val boostPresets = listOf(
        BoostPreset("boost_3v7_5_1", "3.7V→5V 1A (Li-Ion)", 3.7, 5.0, 1.0, 600.0, 30.0, 50.0, 88.0),
        BoostPreset("boost_5_12_05", "5V→12V 0.5A", 5.0, 12.0, 0.5, 500.0, 30.0, 100.0, 86.0),
        BoostPreset("boost_12_24_2", "12V→24V 2A", 12.0, 24.0, 2.0, 400.0, 30.0, 150.0, 90.0),
        BoostPreset("boost_12_48_1", "12V→48V 1A", 12.0, 48.0, 1.0, 300.0, 30.0, 250.0, 84.0)
    )

    val batteryPresets = listOf(
        BatteryPreset("bat_18650_esp32", "18650 3000mAh ESP32", 3000.0, 3.7, 100.0, 85.0, 80.0, 1000.0, 85.0),
        BatteryPreset("bat_lipo_sensor", "LiPo 1000mAh Sensor", 1000.0, 3.7, 25.0, 88.0, 80.0, 500.0, 85.0),
        BatteryPreset("bat_lfp_ups", "12V 100Ah LFP UPS", 100_000.0, 12.8, 10_000.0, 90.0, 85.0, 20_000.0, 92.0),
        BatteryPreset("bat_ebike_48v", "48V 50Ah E-Bike", 50_000.0, 48.0, 15_000.0, 92.0, 80.0, 5_000.0, 90.0)
    )

    private val standardInductorsUh = listOf(
        1.0, 1.5, 2.2, 3.3, 4.7, 6.8,
        10.0, 15.0, 22.0, 33.0, 47.0, 68.0,
        100.0, 150.0, 220.0, 330.0, 470.0, 680.0,
        1000.0, 1500.0, 2200.0, 3300.0, 4700.0
    )

    fun nextStandardInductanceUh(minUh: Double): Double {
        return standardInductorsUh.firstOrNull { it >= minUh } ?: minUh
    }

    fun computeBuck(
        vIn: Double,
        vOut: Double,
        iOutA: Double,
        freqKhz: Double,
        rippleRatioPct: Double = 30.0,
        vRippleMv: Double = 50.0,
        efficiencyPct: Double = 90.0
    ): ConverterResult {
        if (vIn <= 0.0 || vOut <= 0.0 || iOutA <= 0.0 || freqKhz <= 0.0 || vRippleMv <= 0.0) {
            return ConverterResult(isValid = false, isBuck = true, warning = "Enter positive values for Vin, Vout, Iout, fsw, and ripple.")
        }
        if (vOut >= vIn) {
            return ConverterResult(isValid = false, isBuck = true, warning = "Buck requires Vin > Vout. Switch to Boost tab for step-up conversion.")
        }
        val eff = (efficiencyPct / 100.0).coerceIn(0.10, 1.0)
        val rippleRatio = (rippleRatioPct / 100.0).coerceIn(0.05, 1.50)
        val fSw = freqKhz * 1000.0
        val vRippleV = vRippleMv / 1000.0

        val duty = (vOut / (vIn * eff)).coerceIn(0.01, 0.99)
        val pOut = vOut * iOutA
        val pIn = pOut / eff
        val pLoss = (pIn - pOut).coerceAtLeast(0.0)
        val iInAvg = pIn / vIn

        val deltaIL = iOutA * rippleRatio
        val lMinUh = ((vOut * (vIn - vOut)) / (deltaIL * fSw * vIn)) * 1_000_000.0
        val iPeak = iOutA + deltaIL / 2.0
        val iRms = sqrt(iOutA * iOutA + (deltaIL * deltaIL) / 12.0)
        val cOutUf = (deltaIL / (8.0 * fSw * vRippleV)) * 1_000_000.0
        val maxEsrMohm = (vRippleV / deltaIL) * 1000.0

        val warning = when {
            vOut / (vIn * eff) >= 0.98 -> "Insufficient headroom: duty cycle near 100% at ${formatNum(efficiencyPct, 0)}% efficiency."
            duty > 0.85 -> "High duty cycle (${formatNum(duty * 100.0, 1)}%): verify switch bootstrap / dropout headroom."
            duty < 0.10 -> "Narrow pulse (${formatNum(duty * 100.0, 1)}%): check minimum on-time or lower fsw."
            else -> ""
        }

        return ConverterResult(
            isValid = true,
            isBuck = true,
            dutyCycle = duty,
            dutyPct = duty * 100.0,
            minInductanceUh = lMinUh,
            recommendedInductanceUh = nextStandardInductanceUh(lMinUh),
            deltaILa = deltaIL,
            avgInductorA = iOutA,
            peakInductorA = iPeak,
            rmsInductorA = iRms,
            iInAvgA = iInAvg,
            minCapUf = cOutUf,
            maxEsrMohm = maxEsrMohm,
            pOutW = pOut,
            pInW = pIn,
            pLossW = pLoss,
            efficiencyPct = eff * 100.0,
            warning = warning
        )
    }

    fun computeBoost(
        vIn: Double,
        vOut: Double,
        iOutA: Double,
        freqKhz: Double,
        rippleRatioPct: Double = 30.0,
        vRippleMv: Double = 100.0,
        efficiencyPct: Double = 88.0
    ): ConverterResult {
        if (vIn <= 0.0 || vOut <= 0.0 || iOutA <= 0.0 || freqKhz <= 0.0 || vRippleMv <= 0.0) {
            return ConverterResult(isValid = false, isBuck = false, warning = "Enter positive values for Vin, Vout, Iout, fsw, and ripple.")
        }
        if (vIn >= vOut) {
            return ConverterResult(isValid = false, isBuck = false, warning = "Boost requires Vout > Vin. Switch to Buck tab for step-down conversion.")
        }
        val eff = (efficiencyPct / 100.0).coerceIn(0.10, 1.0)
        val rippleRatio = (rippleRatioPct / 100.0).coerceIn(0.05, 1.50)
        val fSw = freqKhz * 1000.0
        val vRippleV = vRippleMv / 1000.0

        val duty = 1.0 - (vIn * eff) / vOut
        if (duty <= 0.0 || duty >= 0.96) {
            return ConverterResult(
                isValid = false,
                isBuck = false,
                warning = "Duty cycle out of practical boost range (D = ${formatNum(duty * 100.0, 1)}%). Increase Vin or efficiency."
            )
        }

        val pOut = vOut * iOutA
        val pIn = pOut / eff
        val pLoss = (pIn - pOut).coerceAtLeast(0.0)
        val iLAvg = iOutA / (1.0 - duty)

        val deltaIL = iLAvg * rippleRatio
        val lMinUh = ((vIn * duty) / (deltaIL * fSw)) * 1_000_000.0
        val iPeak = iLAvg + deltaIL / 2.0
        val iRms = sqrt(iLAvg * iLAvg + (deltaIL * deltaIL) / 12.0)
        val cOutUf = ((iOutA * duty) / (fSw * vRippleV)) * 1_000_000.0
        val maxEsrMohm = (vRippleV / iPeak) * 1000.0

        val warning = when {
            duty > 0.80 -> "Duty > 80% (${formatNum(duty * 100.0, 1)}%): severe RHP zero & high switch stress; consider flyback or coupled-inductor."
            duty > 0.70 -> "Elevated duty cycle (${formatNum(duty * 100.0, 1)}%): select low-Rds(on) MOSFET and low-DCR inductor."
            else -> ""
        }

        return ConverterResult(
            isValid = true,
            isBuck = false,
            dutyCycle = duty,
            dutyPct = duty * 100.0,
            minInductanceUh = lMinUh,
            recommendedInductanceUh = nextStandardInductanceUh(lMinUh),
            deltaILa = deltaIL,
            avgInductorA = iLAvg,
            peakInductorA = iPeak,
            rmsInductorA = iRms,
            iInAvgA = iLAvg,
            minCapUf = cOutUf,
            maxEsrMohm = maxEsrMohm,
            pOutW = pOut,
            pInW = pIn,
            pLossW = pLoss,
            efficiencyPct = eff * 100.0,
            warning = warning
        )
    }

    fun computeBattery(
        capacityMah: Double,
        nominalV: Double,
        loadCurrentMa: Double,
        effPct: Double = 85.0,
        usableDodPct: Double = 80.0,
        chargeCurrentMa: Double = 500.0,
        chargeEffPct: Double = 85.0
    ): BatteryResult {
        if (capacityMah <= 0.0 || nominalV <= 0.0 || loadCurrentMa <= 0.0) {
            return BatteryResult(isValid = false, warning = "Enter positive values for capacity, nominal voltage, and load current.")
        }
        val eff = (effPct / 100.0).coerceIn(0.10, 1.0)
        val dod = (usableDodPct / 100.0).coerceIn(0.05, 1.0)
        val chgEff = (chargeEffPct / 100.0).coerceIn(0.10, 1.0)

        val capAh = capacityMah / 1000.0
        val totalWh = capAh * nominalV
        val usableAh = capAh * dod
        val usableWh = totalWh * dod
        val effectiveMah = capacityMah * dod * eff
        val runtimeHours = effectiveMah / loadCurrentMa
        val loadPowerW = (loadCurrentMa / 1000.0) * nominalV
        val dischargeCRate = loadCurrentMa / capacityMah
        val chargeCRate = if (chargeCurrentMa > 0.0) chargeCurrentMa / capacityMah else 0.0
        val chargeTimeHours = if (chargeCurrentMa > 0.0) (capacityMah / chargeCurrentMa) / chgEff else 0.0

        val warning = buildString {
            if (dischargeCRate > 2.0) {
                append("High discharge rate (${formatNum(dischargeCRate, 2)}C): actual capacity may drop due to Peukert/heating effects.")
            }
            if (chargeCRate > 1.0) {
                if (isNotEmpty()) append(" ")
                append("Fast charge (${formatNum(chargeCRate, 2)}C): verify cell datasheet max charge current.")
            }
        }

        return BatteryResult(
            isValid = true,
            totalWh = totalWh,
            usableWh = usableWh,
            usableAh = usableAh,
            runtimeHours = runtimeHours,
            loadPowerW = loadPowerW,
            dischargeCRate = dischargeCRate,
            chargeCRate = chargeCRate,
            chargeTimeHours = chargeTimeHours,
            warning = warning
        )
    }

    fun formatDuration(hours: Double): String {
        if (!hours.isFinite() || hours <= 0.0) return "0m"
        val totalMinutes = (hours * 60.0).toLong()
        val days = totalMinutes / (24L * 60L)
        val remHours = (totalMinutes % (24L * 60L)) / 60L
        val mins = totalMinutes % 60L
        return when {
            days >= 1L -> "${days}d ${remHours}h"
            remHours >= 1L -> "${remHours}h ${mins}m"
            else -> "${mins.coerceAtLeast(1L)}m"
        }
    }

    fun formatNum(value: Double, decimals: Int = 2): String {
        if (!value.isFinite()) return "—"
        if (decimals == 0 || floor(value) == value && decimals <= 2) {
            return if (value >= 100.0 || decimals == 0) String.format(Locale.US, "%.0f", value)
            else String.format(Locale.US, "%.${decimals}f", value).trimEnd('0').trimEnd('.')
        }
        return String.format(Locale.US, "%.${decimals}f", value).trimEnd('0').trimEnd('.')
    }

    fun formatInductance(uH: Double): String = when {
        uH >= 1000.0 -> "${formatNum(uH / 1000.0, 2)} mH"
        uH >= 10.0 -> "${formatNum(uH, 1)} µH"
        else -> "${formatNum(uH, 2)} µH"
    }

    fun formatCapacitance(uF: Double): String = when {
        uF >= 1000.0 -> "${formatNum(uF / 1000.0, 2)} mF"
        uF >= 10.0 -> "${formatNum(uF, 1)} µF"
        else -> "${formatNum(uF, 2)} µF"
    }
}
