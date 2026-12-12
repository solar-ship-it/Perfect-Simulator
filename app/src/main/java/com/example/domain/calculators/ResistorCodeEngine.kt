package com.example.domain.calculators

import java.util.Locale
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToInt

enum class ResistorBandColor(
    val displayName: String,
    val shortCode: String,
    val argbHex: Long,
    val digit: Int?,
    val multiplier: Double?,
    val tolerancePct: Double?,
    val needsDarkText: Boolean = false
) {
    BLACK("Black", "BK", 0xFF1F2328, 0, 1.0, null),
    BROWN("Brown", "BN", 0xFF7C4A21, 1, 10.0, 1.0),
    RED("Red", "RD", 0xFFD93025, 2, 100.0, 2.0),
    ORANGE("Orange", "OG", 0xFFF97316, 3, 1_000.0, null),
    YELLOW("Yellow", "YE", 0xFFFACC15, 4, 10_000.0, null, needsDarkText = true),
    GREEN("Green", "GN", 0xFF16A34A, 5, 100_000.0, 0.5),
    BLUE("Blue", "BU", 0xFF2563EB, 6, 1_000_000.0, 0.25),
    VIOLET("Violet", "VT", 0xFF7C3AED, 7, 10_000_000.0, 0.1),
    GREY("Grey", "GY", 0xFF6B7280, 8, 100_000_000.0, 0.05),
    WHITE("White", "WH", 0xFFF3F4F6, 9, 1_000_000_000.0, null, needsDarkText = true),
    GOLD("Gold", "GD", 0xFFD4AF37, null, 0.1, 5.0, needsDarkText = true),
    SILVER("Silver", "SR", 0xFFC0C7D0, null, 0.01, 10.0, needsDarkText = true);

    companion object {
        val firstDigitOptions: List<ResistorBandColor> = entries.filter { it.digit != null && it.digit in 1..9 }
        val digitOptions: List<ResistorBandColor> = entries.filter { it.digit != null }
        val multiplierOptions: List<ResistorBandColor> = entries.filter { it.multiplier != null }
        val toleranceOptions: List<ResistorBandColor> = entries.filter { it.tolerancePct != null }
    }
}

enum class ResistorCalcTab(val label: String) {
    BAND_4("4-Band Color"),
    BAND_5("5-Band Color"),
    SMD("SMD Marking")
}

data class ResistorDecodedResult(
    val ohms: Double,
    val tolerancePct: Double,
    val minOhms: Double,
    val maxOhms: Double,
    val standardNote: String,
    val eiaOrCodeType: String
)

data class SmdEncodeSuggestions(
    val code3Digit: String,
    val code4Digit: String,
    val eia96Code: String?
)

data class ResistorPreset(
    val id: String,
    val name: String,
    val tab: ResistorCalcTab,
    val bands: List<ResistorBandColor>,
    val smdMarking: String
)

object ResistorCodeEngine {

    // Standard E96 3-digit base values (index 0 -> code "01", index 95 -> code "96")
    val e96Values: IntArray = intArrayOf(
        100, 102, 105, 107, 110, 113, 115, 118,
        121, 124, 127, 130, 133, 137, 140, 143,
        147, 150, 154, 158, 162, 165, 169, 174,
        178, 182, 187, 191, 196, 200, 205, 210,
        215, 221, 226, 232, 237, 243, 249, 255,
        261, 267, 274, 280, 287, 294, 301, 309,
        316, 324, 332, 340, 348, 357, 365, 374,
        383, 392, 402, 412, 422, 432, 442, 453,
        464, 475, 487, 499, 511, 523, 536, 549,
        562, 576, 590, 604, 619, 634, 649, 665,
        681, 698, 715, 732, 750, 768, 787, 806,
        825, 845, 866, 887, 909, 931, 953, 976
    )

    private val eia96Multipliers: Map<Char, Double> = mapOf(
        'Z' to 0.001,
        'Y' to 0.01,
        'R' to 0.01,
        'X' to 0.1,
        'S' to 0.1,
        'A' to 1.0,
        'B' to 10.0,
        'H' to 10.0,
        'C' to 100.0,
        'D' to 1_000.0,
        'E' to 10_000.0,
        'F' to 100_000.0
    )

    private val preferredEia96Reverse: List<Pair<Char, Double>> = listOf(
        'Z' to 0.001,
        'Y' to 0.01,
        'X' to 0.1,
        'A' to 1.0,
        'B' to 10.0,
        'C' to 100.0,
        'D' to 1_000.0,
        'E' to 10_000.0,
        'F' to 100_000.0
    )

    val presets: List<ResistorPreset> = listOf(
        ResistorPreset(
            id = "4b_4k7_5pct",
            name = "4.7 kΩ (5% 4-Band)",
            tab = ResistorCalcTab.BAND_4,
            bands = listOf(ResistorBandColor.YELLOW, ResistorBandColor.VIOLET, ResistorBandColor.RED, ResistorBandColor.GOLD),
            smdMarking = "472"
        ),
        ResistorPreset(
            id = "4b_330_5pct",
            name = "330 Ω (LED 4-Band)",
            tab = ResistorCalcTab.BAND_4,
            bands = listOf(ResistorBandColor.ORANGE, ResistorBandColor.ORANGE, ResistorBandColor.BROWN, ResistorBandColor.GOLD),
            smdMarking = "331"
        ),
        ResistorPreset(
            id = "5b_10k_1pct",
            name = "10.0 kΩ (1% 5-Band)",
            tab = ResistorCalcTab.BAND_5,
            bands = listOf(ResistorBandColor.BROWN, ResistorBandColor.BLACK, ResistorBandColor.BLACK, ResistorBandColor.RED, ResistorBandColor.BROWN),
            smdMarking = "1002"
        ),
        ResistorPreset(
            id = "smd_01c_10k",
            name = "EIA-96 01C (10 kΩ)",
            tab = ResistorCalcTab.SMD,
            bands = listOf(ResistorBandColor.BROWN, ResistorBandColor.BLACK, ResistorBandColor.BLACK, ResistorBandColor.RED, ResistorBandColor.BROWN),
            smdMarking = "01C"
        ),
        ResistorPreset(
            id = "smd_4r7",
            name = "SMD 4R7 (4.7 Ω)",
            tab = ResistorCalcTab.SMD,
            bands = listOf(ResistorBandColor.YELLOW, ResistorBandColor.VIOLET, ResistorBandColor.GOLD, ResistorBandColor.GOLD),
            smdMarking = "4R7"
        )
    )

    fun decode4Band(
        b1: ResistorBandColor,
        b2: ResistorBandColor,
        mult: ResistorBandColor,
        tol: ResistorBandColor
    ): ResistorDecodedResult {
        val d1 = b1.digit ?: 0
        val d2 = b2.digit ?: 0
        val m = mult.multiplier ?: 1.0
        val t = tol.tolerancePct ?: 5.0
        val ohms = (d1 * 10 + d2) * m
        return ResistorDecodedResult(
            ohms = ohms,
            tolerancePct = t,
            minOhms = ohms * (1.0 - t / 100.0),
            maxOhms = ohms * (1.0 + t / 100.0),
            standardNote = "IEC 60062 4-Band • ${b1.shortCode}-${b2.shortCode}-${mult.shortCode}-${tol.shortCode}",
            eiaOrCodeType = "4-Band Axial"
        )
    }

    fun decode5Band(
        b1: ResistorBandColor,
        b2: ResistorBandColor,
        b3: ResistorBandColor,
        mult: ResistorBandColor,
        tol: ResistorBandColor
    ): ResistorDecodedResult {
        val d1 = b1.digit ?: 0
        val d2 = b2.digit ?: 0
        val d3 = b3.digit ?: 0
        val m = mult.multiplier ?: 1.0
        val t = tol.tolerancePct ?: 1.0
        val ohms = (d1 * 100 + d2 * 10 + d3) * m
        return ResistorDecodedResult(
            ohms = ohms,
            tolerancePct = t,
            minOhms = ohms * (1.0 - t / 100.0),
            maxOhms = ohms * (1.0 + t / 100.0),
            standardNote = "IEC 60062 5-Band • ${b1.shortCode}-${b2.shortCode}-${b3.shortCode}-${mult.shortCode}-${tol.shortCode}",
            eiaOrCodeType = "5-Band Precision"
        )
    }

    fun encodeTo4Band(ohms: Double, tol: ResistorBandColor = ResistorBandColor.GOLD): List<ResistorBandColor> {
        val v = ohms.coerceIn(0.1, 9.9e10)
        val exp = floor(log10(v)).toInt()
        val multExp = exp - 1
        var mantissa = (v / 10.0.pow(multExp)).roundToInt()
        var adjExp = multExp
        if (mantissa >= 100) {
            mantissa /= 10
            adjExp += 1
        }
        val d1 = (mantissa / 10).coerceIn(1, 9)
        val d2 = (mantissa % 10).coerceIn(0, 9)
        val multColor = multiplierColorForExponent(adjExp)
        val b1 = ResistorBandColor.entries.first { it.digit == d1 }
        val b2 = ResistorBandColor.entries.first { it.digit == d2 }
        return listOf(b1, b2, multColor, tol)
    }

    fun encodeTo5Band(ohms: Double, tol: ResistorBandColor = ResistorBandColor.BROWN): List<ResistorBandColor> {
        val v = ohms.coerceIn(1.0, 9.99e11)
        val exp = floor(log10(v)).toInt()
        val multExp = exp - 2
        var mantissa = (v / 10.0.pow(multExp)).roundToInt()
        var adjExp = multExp
        if (mantissa >= 1000) {
            mantissa /= 10
            adjExp += 1
        }
        val d1 = (mantissa / 100).coerceIn(1, 9)
        val d2 = ((mantissa / 10) % 10).coerceIn(0, 9)
        val d3 = (mantissa % 10).coerceIn(0, 9)
        val multColor = multiplierColorForExponent(adjExp)
        val b1 = ResistorBandColor.entries.first { it.digit == d1 }
        val b2 = ResistorBandColor.entries.first { it.digit == d2 }
        val b3 = ResistorBandColor.entries.first { it.digit == d3 }
        return listOf(b1, b2, b3, multColor, tol)
    }

    private fun multiplierColorForExponent(exp: Int): ResistorBandColor = when (exp) {
        -2 -> ResistorBandColor.SILVER
        -1 -> ResistorBandColor.GOLD
        0 -> ResistorBandColor.BLACK
        1 -> ResistorBandColor.BROWN
        2 -> ResistorBandColor.RED
        3 -> ResistorBandColor.ORANGE
        4 -> ResistorBandColor.YELLOW
        5 -> ResistorBandColor.GREEN
        6 -> ResistorBandColor.BLUE
        7 -> ResistorBandColor.VIOLET
        8 -> ResistorBandColor.GREY
        9 -> ResistorBandColor.WHITE
        else -> if (exp < -2) ResistorBandColor.SILVER else ResistorBandColor.WHITE
    }

    fun decodeSmdMarking(rawInput: String): ResistorDecodedResult? {
        val code = rawInput.trim().uppercase(Locale.US).replace(" ", "")
        if (code.isEmpty()) return null

        // 0 / 000 / 0000 jumper
        if (code.all { it == '0' }) {
            return ResistorDecodedResult(
                ohms = 0.0,
                tolerancePct = 0.0,
                minOhms = 0.0,
                maxOhms = 0.05,
                standardNote = "Zero-Ohm Jumper Link (< 50 mΩ max)",
                eiaOrCodeType = "Zero-Ohm Jumper"
            )
        }

        // Milliohm 'M' radix notation (e.g., R050, M50, 2M5) -> R is decimal Ohm, M is milli-ohm
        if (code.contains('R') && !eia96Multipliers.containsKey(code.last())) {
            val numericStr = code.replace('R', '.')
            val ohms = numericStr.toDoubleOrNull() ?: return null
            val tol = if (code.length >= 4) 1.0 else 5.0
            return ResistorDecodedResult(
                ohms = ohms,
                tolerancePct = tol,
                minOhms = ohms * (1.0 - tol / 100.0),
                maxOhms = ohms * (1.0 + tol / 100.0),
                standardNote = "'R' Decimal Radix Code (${code.length}-char SMD)",
                eiaOrCodeType = if (code.length >= 4) "4-Char R-Notation" else "3-Char R-Notation"
            )
        }
        // Check 2nd-char or middle R when last char could be 'R' like "4R7" (last isn't R) vs "01R" (EIA-96!)
        if (code.contains('R') && code.indexOf('R') < code.length - 1) {
            val numericStr = code.replace('R', '.')
            val ohms = numericStr.toDoubleOrNull() ?: return null
            val tol = if (code.length >= 4) 1.0 else 5.0
            return ResistorDecodedResult(
                ohms = ohms,
                tolerancePct = tol,
                minOhms = ohms * (1.0 - tol / 100.0),
                maxOhms = ohms * (1.0 + tol / 100.0),
                standardNote = "'R' Decimal Radix Code",
                eiaOrCodeType = "SMD R-Notation"
            )
        }

        // EIA-96: 2 digits (01..96) + 1 multiplier letter (Z,Y,R,X,S,A,B,H,C,D,E,F)
        if (code.length == 3 && code[0].isDigit() && code[1].isDigit() && code[2].isLetter()) {
            val idxNum = code.substring(0, 2).toIntOrNull() ?: return null
            val mult = eia96Multipliers[code[2]] ?: return null
            if (idxNum !in 1..96) return null
            val baseVal = e96Values[idxNum - 1]
            val ohms = baseVal * mult
            val tol = 1.0
            return ResistorDecodedResult(
                ohms = ohms,
                tolerancePct = tol,
                minOhms = ohms * 0.99,
                maxOhms = ohms * 1.01,
                standardNote = "EIA-96 Table #$idxNum ($baseVal) × ${formatMult(mult)}",
                eiaOrCodeType = "EIA-96 (1% Precision)"
            )
        }

        // Standard 3-digit code (e.g., 472 -> 47 * 10^2)
        if (code.length == 3 && code.all { it.isDigit() }) {
            val sig = code.substring(0, 2).toInt()
            val exp = code[2].digitToInt()
            val ohms = sig * 10.0.pow(exp)
            val tol = 5.0
            return ResistorDecodedResult(
                ohms = ohms,
                tolerancePct = tol,
                minOhms = ohms * 0.95,
                maxOhms = ohms * 1.05,
                standardNote = "3-Digit SMD: $sig × 10^$exp Ω",
                eiaOrCodeType = "3-Digit Standard (5%)"
            )
        }

        // Precision 4-digit code (e.g., 1002 -> 100 * 10^2)
        if (code.length == 4 && code.all { it.isDigit() }) {
            val sig = code.substring(0, 3).toInt()
            val exp = code[3].digitToInt()
            val ohms = sig * 10.0.pow(exp)
            val tol = 1.0
            return ResistorDecodedResult(
                ohms = ohms,
                tolerancePct = tol,
                minOhms = ohms * 0.99,
                maxOhms = ohms * 1.01,
                standardNote = "4-Digit Precision SMD: $sig × 10^$exp Ω",
                eiaOrCodeType = "4-Digit Precision (1%)"
            )
        }

        return null
    }

    fun encodeSmdFromOhms(ohms: Double): SmdEncodeSuggestions {
        if (ohms <= 0.0) return SmdEncodeSuggestions("000", "0000", null)

        val code3 = if (ohms < 10.0) {
            val rounded = (ohms * 10.0).roundToInt() / 10.0
            if (rounded < 1.0) {
                val hundredths = (ohms * 100.0).roundToInt().coerceIn(1, 99)
                "R" + hundredths.toString().padStart(2, '0')
            } else {
                val whole = floor(rounded).toInt()
                val frac = ((rounded - whole) * 10.0).roundToInt().coerceIn(0, 9)
                "${whole}R${frac}"
            }
        } else {
            val exp = floor(log10(ohms)).toInt() - 1
            val sig = (ohms / 10.0.pow(exp)).roundToInt().coerceIn(10, 99)
            "${sig}${exp.coerceIn(0, 9)}"
        }

        val code4 = if (ohms < 100.0) {
            val s = String.format(Locale.US, "%.2f", ohms).replace('.', 'R')
            if (s.length > 4) s.take(4) else s
        } else {
            val exp = floor(log10(ohms)).toInt() - 2
            val sig = (ohms / 10.0.pow(exp)).roundToInt().coerceIn(100, 999)
            "${sig}${exp.coerceIn(0, 9)}"
        }

        // Find exact or nearest EIA-96 match
        var bestEia96: String? = null
        var bestRelErr = Double.MAX_VALUE
        for ((letter, mult) in preferredEia96Reverse) {
            for (idx in e96Values.indices) {
                val candidate = e96Values[idx] * mult
                val relErr = abs(candidate - ohms) / ohms
                if (relErr < bestRelErr) {
                    bestRelErr = relErr
                    if (relErr < 0.015) {
                        val numStr = (idx + 1).toString().padStart(2, '0')
                        bestEia96 = "$numStr$letter"
                    }
                }
            }
        }

        return SmdEncodeSuggestions(code3Digit = code3, code4Digit = code4, eia96Code = bestEia96)
    }

    fun parseResistanceInput(text: String): Double? {
        val clean = text.trim().uppercase(Locale.US).replace("Ω", "").replace("OHM", "").replace(" ", "")
        if (clean.isEmpty()) return null
        val mult = when {
            clean.endsWith("G") -> 1e9
            clean.endsWith("M") -> 1e6
            clean.endsWith("K") -> 1e3
            else -> 1.0
        }
        val numPart = if (mult != 1.0) clean.dropLast(1) else clean
        val base = numPart.toDoubleOrNull() ?: return null
        return base * mult
    }

    fun formatOhms(ohms: Double): String = when {
        ohms == 0.0 -> "0 Ω"
        ohms >= 1_000_000_000.0 -> "${trimZero(ohms / 1_000_000_000.0)} GΩ"
        ohms >= 1_000_000.0 -> "${trimZero(ohms / 1_000_000.0)} MΩ"
        ohms >= 1_000.0 -> "${trimZero(ohms / 1_000.0)} kΩ"
        else -> "${trimZero(ohms)} Ω"
    }

    private fun trimZero(v: Double): String {
        val str = String.format(Locale.US, "%.3f", v)
        return str.trimEnd('0').trimEnd('.')
    }

    private fun formatMult(m: Double): String = when {
        m >= 1000.0 -> "${(m / 1000.0).roundToInt()}k"
        m >= 1.0 -> m.roundToInt().toString()
        else -> m.toString()
    }
}
