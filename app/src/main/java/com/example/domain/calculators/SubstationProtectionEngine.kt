package com.example.domain.calculators

import kotlin.math.ceil
import kotlin.math.pow
import kotlin.math.sqrt

data class SubstationProtectionInput(
    val transformerKva: Double = 1000.0,
    val primaryKv: Double = 11.0,
    val secondaryV: Double = 415.0,
    val percentZ: Double = 5.0,
    val gridFaultMva: Double = 350.0,
    val solarKwp: Double = 500.0,
    val isExportPermitted: Boolean = true,
    val reversePowerLimitPct: Double = 5.0,
    val faultClearanceTimeSec: Double = 0.5
)

data class SubstationProtectionResult(
    val flaHtA: Double,
    val flaLtA: Double,
    val iscLtKa: Double,
    val iscHtKa: Double,
    val faultMva: Double,
    val htCtRatio: String,
    val htMeteringCtRatio: String,
    val vcbBreakingKa: Int,
    val overcurrentPickupA: Double,
    val overcurrentTms: Double,
    val earthFaultPickupA: Double,
    val instantaneousTripA: Double,
    val ltAcbRatingA: Int,
    val ltAcbIcuKa: Int,
    val solarToTransformerRatioPct: Double,
    val reversePowerPickupA: Double,
    val minEarthCuMm2: Double,
    val minEarthAlMm2: Double,
    val warnings: List<String>
)

object SubstationProtectionEngine {

    private val stdCtRatios = listOf(15, 20, 25, 30, 40, 50, 75, 100, 150, 200, 300, 400, 600)
    private val stdAcbFrames = listOf(800, 1000, 1250, 1600, 2000, 2500, 3200, 4000, 5000, 6300)

    fun calculate(input: SubstationProtectionInput): SubstationProtectionResult {
        val kva = input.transformerKva.coerceAtLeast(50.0)
        val vHtKv = input.primaryKv.coerceAtLeast(1.0)
        val vLtV = input.secondaryV.coerceAtLeast(100.0)
        val zPct = input.percentZ.coerceIn(2.0, 12.0)
        val solarKw = input.solarKwp.coerceAtLeast(0.0)
        val tClear = input.faultClearanceTimeSec.coerceIn(0.1, 3.0)

        // Full load currents
        val flaHt = kva / (sqrt(3.0) * vHtKv)
        val flaLt = (kva * 1000.0) / (sqrt(3.0) * vLtV)

        // Symmetrical fault current
        val iscLt = (flaLt / (zPct / 100.0)) / 1000.0 // kA
        val iscHt = (flaHt / (zPct / 100.0)) / 1000.0 // kA
        val faultMva = kva / (zPct * 10.0)

        // HT Protection CT ratio (5P10 / 5P20)
        val ctPri = stdCtRatios.firstOrNull { it >= flaHt * 1.25 } ?: ceil(flaHt * 1.25 / 100.0).toInt() * 100
        val htCtRatio = "$ctPri/5 A"

        // Metering CT Ratio (Class 0.2S)
        val meterCtPri = stdCtRatios.firstOrNull { it >= flaHt } ?: ctPri
        val htMeteringCtRatio = "$meterCtPri/5 A"

        // VCB rating
        val vcbBreaking = if (iscHt > 25.0) 31 else 25

        // Overcurrent 51: 115% FLA
        val ocPickup = flaHt * 1.15
        val ocTms = 0.15

        // Earth Fault 51N: 15% FLA
        val efPickup = flaHt * 0.15
        val instTrip = flaHt * 8.0

        // LT ACB sizing
        val reqAcb = flaLt * 1.15
        val acbRating = stdAcbFrames.firstOrNull { it >= reqAcb } ?: 6300
        val acbIcu = if (iscLt > 50.0) 65 else 50

        // Solar check
        val solarRatio = (solarKw / kva) * 100.0
        val revPickup = if (!input.isExportPermitted) flaLt * (input.reversePowerLimitPct / 100.0) else 0.0

        // Adiabatic earthing conductor: S = (Isc * sqrt(t)) / k (k=143 for Cu, 95 for Al)
        val minCu = (iscLt * 1000.0 * sqrt(tClear)) / 143.0
        val minAl = (iscLt * 1000.0 * sqrt(tClear)) / 95.0

        val warnings = mutableListOf<String>()
        if (solarRatio > 70.0) {
            warnings += "Solar PV (${String.format("%.0f", solarKw)} kWp) is ${String.format("%.1f", solarRatio)}% of transformer kVA — exceeds standard 70% net-metering limit. Check utility approval."
        }
        if (iscLt > 50.0) {
            warnings += "Prospective LT fault is ${String.format("%.1f", iscLt)} kA — ensure 65kA/85kA high-breaking ACB and busbar withstand."
        }
        if (!input.isExportPermitted) {
            warnings += "Zero export active: ANSI 32R reverse power relay required with pickup ≤ ${String.format("%.1f", revPickup)} A."
        }
        if (vcbBreaking < 25) {
            warnings += "11kV VCB must have minimum 25kA breaking capacity per grid code."
        }

        return SubstationProtectionResult(
            flaHtA = flaHt,
            flaLtA = flaLt,
            iscLtKa = iscLt,
            iscHtKa = iscHt,
            faultMva = faultMva,
            htCtRatio = htCtRatio,
            htMeteringCtRatio = htMeteringCtRatio,
            vcbBreakingKa = vcbBreaking,
            overcurrentPickupA = ocPickup,
            overcurrentTms = ocTms,
            earthFaultPickupA = efPickup,
            instantaneousTripA = instTrip,
            ltAcbRatingA = acbRating,
            ltAcbIcuKa = acbIcu,
            solarToTransformerRatioPct = solarRatio,
            reversePowerPickupA = revPickup,
            minEarthCuMm2 = minCu,
            minEarthAlMm2 = minAl,
            warnings = warnings
        )
    }

    /**
     * IEC 60255 Standard Inverse trip time: t = TMS * 0.14 / ((I / Is)^0.02 - 1)
     */
    fun computeIdmtTripTimeSec(multipleOfPickup: Double, tms: Double): Double {
        if (multipleOfPickup <= 1.0) return 999.0
        val denom = multipleOfPickup.pow(0.02) - 1.0
        return if (denom <= 0.0) 999.0 else (tms * 0.14) / denom
    }
}
