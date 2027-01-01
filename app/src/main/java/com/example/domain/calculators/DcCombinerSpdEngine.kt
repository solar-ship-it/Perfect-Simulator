package com.example.domain.calculators

import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.ln
import kotlin.math.max

data class DcCombinerSpdInput(
    val modulesPerString: Int = 18,
    val parallelStrings: Int = 4,
    val panelVocV: Double = 51.8,
    val panelIscA: Double = 14.1,
    val betaVocPctPerC: Double = -0.25,
    val minTempC: Double = 5.0,
    val stringRunM: Double = 18.0,
    val mainRunM: Double = 25.0,
    val isCopper: Boolean = true,
    val maxVdropPct: Double = 2.0,
    val externalLpsPresent: Boolean = false,
    val acVoltageV: Double = 400.0,
    val soilResistivityOhmM: Double = 100.0,
    val rodLengthM: Double = 3.0,
    val rodDiameterMm: Double = 16.0,
    val targetEarthOhm: Double = 5.0
)

data class DcCombinerSpdResult(
    val vocStcStringV: Double,
    val vocColdStringV: Double,
    val dcBusClassV: Int,
    val gpvFuseMinA: Double,
    val gpvFuseRatingA: Int,
    val dcIsolatorMinA: Double,
    val dcIsolatorRatingA: Int,
    val totalIscA: Double,
    val stringCableMm2: Double,
    val stringVdropPct: Double,
    val mainCableMm2: Double,
    val mainVdropPct: Double,
    val dcSpdType: String,
    val dcSpdUcV: Int,
    val dcSpdImaxKa: Int,
    val dcSpdUpKv: Double,
    val acSpdType: String,
    val acSpdUcV: Int,
    val peConductorMm2: Double,
    val singleRodOhm: Double,
    val recommendedEarthPits: Int,
    val combinedEarthOhm: Double,
    val warnings: List<String>
)

object DcCombinerSpdEngine {

    private val stdFuseRatings = listOf(10, 12, 15, 16, 20, 25, 30, 32, 40)
    private val stdIsolatorRatings = listOf(20, 25, 32, 40, 50, 63, 80, 100, 125, 160, 200, 250, 315, 400)
    private val stdCableSizesMm2 = listOf(2.5, 4.0, 6.0, 10.0, 16.0, 25.0, 35.0, 50.0, 70.0, 95.0, 120.0, 150.0, 185.0, 240.0)

    // Conservative rooftop/solar conduit ampacity (A) in warm climates (~40C derated)
    private val cuAmpacity = mapOf(
        2.5 to 21.0, 4.0 to 28.0, 6.0 to 36.0, 10.0 to 50.0, 16.0 to 68.0,
        25.0 to 89.0, 35.0 to 110.0, 50.0 to 134.0, 70.0 to 171.0, 95.0 to 207.0,
        120.0 to 239.0, 150.0 to 275.0, 185.0 to 314.0, 240.0 to 370.0
    )

    private val alAmpacity = mapOf(
        2.5 to 16.0, 4.0 to 22.0, 6.0 to 28.0, 10.0 to 39.0, 16.0 to 53.0,
        25.0 to 70.0, 35.0 to 86.0, 50.0 to 104.0, 70.0 to 133.0, 95.0 to 161.0,
        120.0 to 186.0, 150.0 to 214.0, 185.0 to 245.0, 240.0 to 289.0
    )

    fun calculate(input: DcCombinerSpdInput): DcCombinerSpdResult {
        val ns = input.modulesPerString.coerceIn(1, 40)
        val np = input.parallelStrings.coerceIn(1, 32)
        val voc = input.panelVocV.coerceAtLeast(1.0)
        val isc = input.panelIscA.coerceAtLeast(0.1)
        val beta = if (input.betaVocPctPerC > 0) -input.betaVocPctPerC else input.betaVocPctPerC
        val tMin = input.minTempC.coerceIn(-30.0, 40.0)
        val strRun = input.stringRunM.coerceAtLeast(1.0)
        val mainRun = input.mainRunM.coerceAtLeast(1.0)
        val targetVd = input.maxVdropPct.coerceIn(0.5, 10.0)
        val rho = input.soilResistivityOhmM.coerceAtLeast(5.0)
        val rodL = input.rodLengthM.coerceIn(1.0, 10.0)
        val rodD = (input.rodDiameterMm.coerceIn(8.0, 60.0)) / 1000.0
        val targetR = input.targetEarthOhm.coerceIn(0.5, 25.0)

        val vocStcString = ns * voc
        val tempFactor = 1.0 + (beta / 100.0) * (tMin - 25.0)
        val vocColdString = vocStcString * tempFactor.coerceAtLeast(0.8)

        val dcBusClassV = when {
            vocColdString <= 600.0 -> 600
            vocColdString <= 1000.0 -> 1000
            else -> 1500
        }

        // IEC 62548 / IEC 60269-6 gPV string fuse: >= 1.56 x Isc
        val fuseMin = 1.56 * isc
        val fuseRating = stdFuseRatings.firstOrNull { it >= fuseMin } ?: (ceil(fuseMin / 5.0).toInt() * 5)

        // DC Combiner main load-break isolator: >= 1.25 x Np x Isc
        val totalIsc = np * isc
        val isoMin = 1.25 * totalIsc
        val isoRating = stdIsolatorRatings.firstOrNull { it >= isoMin } ?: (ceil(isoMin / 50.0).toInt() * 50)

        // Resistivity at ~60C solar cable temp (Ohm * mm2 / m)
        val rhoCable = if (input.isCopper) 0.0215 else 0.0355
        val ampTable = if (input.isCopper) cuAmpacity else alAmpacity
        val vmpEst = (vocStcString * 0.82).coerceAtLeast(10.0)

        fun pickCable(currentA: Double, lengthM: Double): Pair<Double, Double> {
            val reqAmp = currentA * 1.25
            for (s in stdCableSizesMm2) {
                val amp = ampTable[s] ?: 0.0
                val vdV = (2.0 * lengthM * currentA * rhoCable) / s
                val vdPct = (vdV / vmpEst) * 100.0
                if (amp >= reqAmp && vdPct <= targetVd) return s to vdPct
            }
            val biggest = stdCableSizesMm2.last()
            val vdPct = ((2.0 * lengthM * currentA * rhoCable) / biggest / vmpEst) * 100.0
            return biggest to vdPct
        }

        val (strCable, strVd) = pickCable(isc, strRun)
        val (mainCable, mainVd) = pickCable(totalIsc, mainRun)

        // SPD selection (IEC 61643-31 DC & IEC 61643-11 AC)
        val dcSpdType = if (input.externalLpsPresent) "Type I+II (T1+T2)" else "Type II (T2)"
        val reqDcUc = vocColdString * 1.15
        val dcSpdUcV = when {
            reqDcUc <= 600 -> 600
            reqDcUc <= 1000 -> 1000
            reqDcUc <= 1200 -> 1200
            else -> 1500
        }
        val dcSpdImax = if (input.externalLpsPresent) 50 else 40
        val dcSpdUp = when {
            dcSpdUcV <= 600 -> 2.5
            dcSpdUcV <= 1000 -> 4.0
            else -> 4.8
        }

        val acSpdType = if (input.externalLpsPresent) "Type I+II (3P+N)" else "Type II (3P+N)"
        val acSpdUcV = if (input.acVoltageV > 300.0) 385 else 275

        // PE / Equipotential bonding conductor (IEC 60364-5-54)
        val peConductorMm2 = when {
            mainCable <= 16.0 -> max(6.0, mainCable)
            mainCable <= 35.0 -> 16.0
            else -> stdCableSizesMm2.firstOrNull { it >= mainCable / 2.0 } ?: (mainCable / 2.0)
        }

        // Dwight formula for a single vertical earth rod: R = rho / (2*pi*L) * (ln(4*L/d) - 1)
        val dwightFactor = ln((4.0 * rodL) / rodD) - 1.0
        val singleRodOhm = (rho / (2.0 * PI * rodL)) * dwightFactor.coerceAtLeast(0.5)
        // Practical spacing factor (~1.12) for parallel interconnected rods
        var pits = ceil(singleRodOhm / targetR).toInt().coerceIn(1, 24)
        var combinedOhm = singleRodOhm / pits * if (pits > 1) 1.12 else 1.0
        while (combinedOhm > targetR && pits < 24) {
            pits++
            combinedOhm = singleRodOhm / pits * 1.12
        }

        val warnings = mutableListOf<String>()
        if (vocColdString > 1500.0) warnings += "Cold string Voc (${String.format("%.0f", vocColdString)} V) exceeds 1500 V DC class — reduce modules per string."
        if (np >= 3 && fuseRating < fuseMin) warnings += "String fuses are mandatory when 3+ parallel strings feed a bus."
        if (strVd > targetVd) warnings += "String cable V-drop exceeds ${String.format("%.1f", targetVd)}% limit."
        if (mainVd > targetVd) warnings += "Main DC cable V-drop exceeds ${String.format("%.1f", targetVd)}% limit."
        if (combinedOhm > targetR) warnings += "Earth resistance remains above ${String.format("%.1f", targetR)} Ω even with $pits pits — add bentonite/charcoal backfill."
        if (input.externalLpsPresent) warnings += "External LPS present: use Type I+II SPD and keep DC bonding leads < 0.5 m."

        return DcCombinerSpdResult(
            vocStcStringV = vocStcString,
            vocColdStringV = vocColdString,
            dcBusClassV = dcBusClassV,
            gpvFuseMinA = fuseMin,
            gpvFuseRatingA = fuseRating,
            dcIsolatorMinA = isoMin,
            dcIsolatorRatingA = isoRating,
            totalIscA = totalIsc,
            stringCableMm2 = strCable,
            stringVdropPct = strVd,
            mainCableMm2 = mainCable,
            mainVdropPct = mainVd,
            dcSpdType = dcSpdType,
            dcSpdUcV = dcSpdUcV,
            dcSpdImaxKa = dcSpdImax,
            dcSpdUpKv = dcSpdUp,
            acSpdType = acSpdType,
            acSpdUcV = acSpdUcV,
            peConductorMm2 = peConductorMm2,
            singleRodOhm = singleRodOhm,
            recommendedEarthPits = pits,
            combinedEarthOhm = combinedOhm,
            warnings = warnings
        )
    }
}
