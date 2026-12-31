package com.example.domain.calculators

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow

object SmdComponentDecoderEngine {

    enum class SmdMode(val label: String) {
        CAPACITOR("Capacitor"),
        INDUCTOR("Inductor"),
        FUSE("Fuse & Pkg")
    }

    data class CapacitorDecodeResult(
        val inputCode: String,
        val capacitancePf: Double,
        val formattedPrimary: String,
        val pfText: String,
        val nfText: String,
        val ufText: String,
        val scheme: String,
        val note: String = "",
        val isValid: Boolean
    )

    data class InductorDecodeResult(
        val inputCode: String,
        val inductanceUh: Double,
        val formattedPrimary: String,
        val nhText: String,
        val uhText: String,
        val mhText: String,
        val scheme: String,
        val note: String = "",
        val isValid: Boolean
    )

    data class FuseDecodeResult(
        val inputCode: String,
        val ratingAmps: Double?,
        val ratingText: String,
        val characteristic: String,
        val note: String,
        val isValid: Boolean
    )

    data class VoltageCodeInfo(val code: String, val voltage: String, val series: String)
    data class PackageSizeInfo(val code: String, val metric: String, val typicalRating: String)
    data class SmdPreset(val id: String, val label: String, val code: String, val mode: SmdMode)

    // EIA-198 2-character SMD capacitor mantissa table
    private val eia198Mantissa: Map<Char, Double> = mapOf(
        'A' to 1.0, 'B' to 1.1, 'C' to 1.2, 'D' to 1.3, 'E' to 1.5, 'F' to 1.6,
        'G' to 1.8, 'H' to 2.0, 'J' to 2.2, 'K' to 2.4, 'L' to 2.7, 'M' to 3.0,
        'N' to 3.3, 'P' to 3.6, 'Q' to 3.9, 'R' to 4.3, 'S' to 4.7, 'T' to 5.1,
        'U' to 5.6, 'V' to 6.2, 'W' to 6.8, 'X' to 7.5, 'Y' to 8.2, 'Z' to 9.1,
        'a' to 2.5, 'b' to 3.5, 'd' to 4.0, 'e' to 4.5, 'f' to 5.0, 'm' to 6.0,
        'n' to 7.0, 't' to 8.0, 'y' to 9.0
    )

    // Common fast-acting SMD fuse single-letter body markings (Littelfuse/Bourns 0603/1206 reference)
    private val fuseLetterRatings: Map<Char, Double> = mapOf(
        'A' to 0.063, 'B' to 0.125, 'C' to 0.25, 'D' to 0.375, 'E' to 0.5,
        'F' to 0.75, 'G' to 1.0, 'H' to 1.5, 'I' to 2.0, 'J' to 2.0,
        'K' to 2.5, 'L' to 3.0, 'M' to 3.5, 'N' to 4.0, 'O' to 4.5,
        'P' to 5.0, 'R' to 6.3, 'S' to 7.0, 'T' to 8.0, 'U' to 10.0,
        'V' to 12.0, 'W' to 15.0, 'X' to 20.0, 'Y' to 25.0, 'Z' to 30.0
    )

    val tantalumVoltageCodes: List<VoltageCodeInfo> = listOf(
        VoltageCodeInfo("G", "4 V", "Tantalum"),
        VoltageCodeInfo("J", "6.3 V", "Tantalum"),
        VoltageCodeInfo("A", "10 V", "Tantalum"),
        VoltageCodeInfo("C", "16 V", "Tantalum"),
        VoltageCodeInfo("D", "20 V", "Tantalum"),
        VoltageCodeInfo("E", "25 V", "Tantalum"),
        VoltageCodeInfo("V", "35 V", "Tantalum"),
        VoltageCodeInfo("T", "50 V", "Tantalum")
    )

    val packageSizes: List<PackageSizeInfo> = listOf(
        PackageSizeInfo("0402", "1005", "1/16 W • 50 V max"),
        PackageSizeInfo("0603", "1608", "1/10 W • 50 V max"),
        PackageSizeInfo("0805", "2012", "1/8 W • 150 V max"),
        PackageSizeInfo("1206", "3216", "1/4 W • 200 V max"),
        PackageSizeInfo("2410", "6125", "Fuse • 125–250 V AC/DC")
    )

    val capacitorPresets: List<SmdPreset> = listOf(
        SmdPreset("cap_104", "104 (100 nF)", "104", SmdMode.CAPACITOR),
        SmdPreset("cap_103", "103 (10 nF)", "103", SmdMode.CAPACITOR),
        SmdPreset("cap_220", "220 (22 pF)", "220", SmdMode.CAPACITOR),
        SmdPreset("cap_475", "475 (4.7 µF)", "475", SmdMode.CAPACITOR),
        SmdPreset("cap_4r7", "4R7 (4.7 pF)", "4R7", SmdMode.CAPACITOR),
        SmdPreset("cap_s4", "S4 (47 nF)", "S4", SmdMode.CAPACITOR)
    )

    val inductorPresets: List<SmdPreset> = listOf(
        SmdPreset("ind_100", "100 (10 µH)", "100", SmdMode.INDUCTOR),
        SmdPreset("ind_220", "220 (22 µH)", "220", SmdMode.INDUCTOR),
        SmdPreset("ind_4r7", "4R7 (4.7 µH)", "4R7", SmdMode.INDUCTOR),
        SmdPreset("ind_2r2", "2R2 (2.2 µH)", "2R2", SmdMode.INDUCTOR),
        SmdPreset("ind_r47", "R47 (0.47 µH)", "R47", SmdMode.INDUCTOR),
        SmdPreset("ind_471", "471 (470 µH)", "471", SmdMode.INDUCTOR)
    )

    val fusePresets: List<SmdPreset> = listOf(
        SmdPreset("fuse_e", "E (0.5 A)", "E", SmdMode.FUSE),
        SmdPreset("fuse_g", "G (1 A)", "G", SmdMode.FUSE),
        SmdPreset("fuse_j", "J (2 A)", "J", SmdMode.FUSE),
        SmdPreset("fuse_l", "L (3 A)", "L", SmdMode.FUSE),
        SmdPreset("fuse_p", "P (5 A)", "P", SmdMode.FUSE),
        SmdPreset("fuse_u", "U (10 A)", "U", SmdMode.FUSE)
    )

    fun decodeCapacitor(raw: String): CapacitorDecodeResult {
        val code = raw.trim()
        if (code.isEmpty()) {
            return invalidCap(code, "Enter a code like 104, 4R7, or S4.")
        }

        val upper = code.uppercase()

        // R-decimal notation in pF (e.g. 4R7, R22, 10R)
        if (upper.contains('R') && upper.matches(Regex("^\\d*R\\d*$")) && upper != "R") {
            val valPf = upper.replace('R', '.').toDoubleOrNull()
                ?: return invalidCap(code, "Invalid R-decimal capacitor code.")
            return buildCapResult(code, valPf, "R-Decimal (pF)", "Decimal point 'R' denotes picofarads (pF).")
        }

        // Standard 3-digit EIA code (e.g. 104 = 10 × 10⁴ pF = 100 nF)
        if (upper.matches(Regex("^\\d{3}$"))) {
            val sig = upper.substring(0, 2).toDouble()
            val exp = upper[2].digitToInt()
            if (exp >= 8) {
                return invalidCap(code, "3rd digit 8 or 9 is rarely used for standard SMD ceramic caps.")
            }
            val pf = sig * 10.0.pow(exp)
            val note = when {
                pf >= 1_000_000.0 -> "Bulk decoupling / filter range (typically X5R/X7R)."
                pf >= 10_000.0 -> "Standard IC bypass / decoupling value (typically X7R)."
                else -> "Timing, RF, or crystal load range (prefer C0G/NP0)."
            }
            return buildCapResult(code, pf, "3-Digit EIA (pF)", note)
        }

        // 2-character EIA-198 alphanumeric code (preserves case for lowercase mantissas)
        if (code.length == 2 && code[1].isDigit()) {
            val mantissa = eia198Mantissa[code[0]] ?: eia198Mantissa[upper[0]]
            if (mantissa != null) {
                val exp = code[1].digitToInt()
                val pf = mantissa * 10.0.pow(exp)
                return buildCapResult(code, pf, "EIA-198 2-Char", "Mantissa ${code[0]} ($mantissa) × 10^$exp pF.")
            }
        }

        // 1-2 digits direct pF (e.g. 22 = 22 pF)
        if (upper.matches(Regex("^\\d{1,2}$"))) {
            val pf = upper.toDouble()
            return buildCapResult(code, pf, "Direct (pF)", "Short ceramic marking read directly in pF.")
        }

        return invalidCap(code, "Unrecognized code. Try 104, 220, 4R7, or S4.")
    }

    fun encodeCapacitorPfToCode(pf: Double): String {
        if (pf <= 0.0) return "—"
        if (pf < 10.0) {
            return formatCompact(pf).replace('.', 'R')
        }
        val exp = floor(log10(pf)).toInt() - 1
        if (exp < 0) return formatCompact(pf)
        val mant = kotlin.math.round(pf / 10.0.pow(exp)).toInt()
        return if (mant >= 100) {
            "${mant / 10}${exp + 1}"
        } else {
            "$mant$exp"
        }
    }

    fun decodeInductor(raw: String): InductorDecodeResult {
        val code = raw.trim().uppercase()
        if (code.isEmpty()) {
            return invalidInd(code, "Enter a code like 100, 4R7, or 221.")
        }

        // R-decimal notation in µH (e.g. 4R7, R47, 2R2, 1R00)
        if (code.contains('R') && code.matches(Regex("^\\d*R\\d*$")) && code != "R") {
            val uh = code.replace('R', '.').toDoubleOrNull()
                ?: return invalidInd(code, "Invalid R-decimal inductor code.")
            return buildIndResult(code, uh, "R-Decimal (µH)", "Power/EMI inductor decimal notation in microhenries.")
        }

        // 3-digit EIA code in µH (e.g. 100 = 10 µH, 471 = 470 µH)
        if (code.matches(Regex("^\\d{3}$"))) {
            val sig = code.substring(0, 2).toDouble()
            val exp = code[2].digitToInt()
            if (exp >= 7) {
                return invalidInd(code, "Multiplier digit $exp exceeds typical SMD inductor values.")
            }
            val uh = sig * 10.0.pow(exp)
            val note = if (uh >= 10.0) "Common DC-DC buck/boost or input filter value." else "High-frequency RF or fast switching converter value."
            return buildIndResult(code, uh, "3-Digit EIA (µH)", note)
        }

        // 4-digit precision code in µH (e.g. 1000 = 100 µH)
        if (code.matches(Regex("^\\d{4}$"))) {
            val sig = code.substring(0, 3).toDouble()
            val exp = code[3].digitToInt()
            if (exp >= 6) {
                return invalidInd(code, "Multiplier digit $exp exceeds typical SMD inductor range.")
            }
            val uh = sig * 10.0.pow(exp)
            return buildIndResult(code, uh, "4-Digit EIA (µH)", "Precision 4-digit code in microhenries (µH).")
        }

        return invalidInd(code, "Unrecognized code. Try 100, 4R7, 2R2, or 471.")
    }

    fun decodeFuse(raw: String): FuseDecodeResult {
        val code = raw.trim().uppercase()
        if (code.isEmpty()) {
            return FuseDecodeResult(code, null, "—", "—", "Enter a letter (A–Z) or numeric marking (e.g. 050, 1.5A).", false)
        }

        if (code.length == 1 && fuseLetterRatings.containsKey(code[0])) {
            val amps = fuseLetterRatings.getValue(code[0])
            val ratingText = if (amps < 1.0) "${formatCompact(amps * 1000.0)} mA (${formatCompact(amps)} A)" else "${formatCompact(amps)} A"
            return FuseDecodeResult(
                inputCode = code,
                ratingAmps = amps,
                ratingText = ratingText,
                characteristic = "Fast-Acting (Typical 0603/1206)",
                note = "Single-letter codes vary by vendor (Littelfuse/Bourns/Bel) — always confirm voltage & I²t rating in the datasheet.",
                isValid = true
            )
        }

        val cleaned = code.removeSuffix("A").trim()
        val numVal = cleaned.toDoubleOrNull()
        if (numVal != null && numVal > 0.0) {
            val amps = if (cleaned.startsWith("0") && !cleaned.contains(".") && cleaned.length == 3) {
                numVal / 100.0
            } else {
                numVal
            }
            val ratingText = if (amps < 1.0) "${formatCompact(amps * 1000.0)} mA (${formatCompact(amps)} A)" else "${formatCompact(amps)} A"
            return FuseDecodeResult(
                inputCode = code,
                ratingAmps = amps,
                ratingText = ratingText,
                characteristic = "Direct Numeric Marking",
                note = "3-digit leading-zero codes (e.g. 050) often denote 0.50 A; confirm slow-blow vs fast-acting.",
                isValid = true
            )
        }

        return FuseDecodeResult(code, null, "Unknown", "—", "Try single letters A–Z (e.g. G, J, P) or numeric markings.", false)
    }

    private fun buildCapResult(code: String, pf: Double, scheme: String, note: String): CapacitorDecodeResult {
        val nf = pf / 1e3
        val uf = pf / 1e6
        val primary = when {
            uf >= 1.0 -> "${formatCompact(uf)} µF"
            nf >= 1.0 -> "${formatCompact(nf)} nF"
            else -> "${formatCompact(pf)} pF"
        }
        return CapacitorDecodeResult(
            inputCode = code,
            capacitancePf = pf,
            formattedPrimary = primary,
            pfText = "${formatCompact(pf)} pF",
            nfText = "${formatCompact(nf)} nF",
            ufText = "${formatCompact(uf)} µF",
            scheme = scheme,
            note = note,
            isValid = true
        )
    }

    private fun buildIndResult(code: String, uh: Double, scheme: String, note: String): InductorDecodeResult {
        val nh = uh * 1e3
        val mh = uh / 1e3
        val primary = when {
            mh >= 1.0 -> "${formatCompact(mh)} mH"
            uh >= 1.0 -> "${formatCompact(uh)} µH"
            else -> "${formatCompact(nh)} nH"
        }
        return InductorDecodeResult(
            inputCode = code,
            inductanceUh = uh,
            formattedPrimary = primary,
            nhText = "${formatCompact(nh)} nH",
            uhText = "${formatCompact(uh)} µH",
            mhText = "${formatCompact(mh)} mH",
            scheme = scheme,
            note = note,
            isValid = true
        )
    }

    private fun invalidCap(code: String, note: String) =
        CapacitorDecodeResult(code, 0.0, "Invalid", "—", "—", "—", "—", note, false)

    private fun invalidInd(code: String, note: String) =
        InductorDecodeResult(code, 0.0, "Invalid", "—", "—", "—", "—", note, false)

    private fun formatCompact(value: Double): String {
        val a = abs(value)
        return when {
            a == 0.0 -> "0"
            a >= 1000.0 -> String.format("%.1f", value).trimEnd('0').trimEnd('.')
            a >= 10.0 -> String.format("%.2f", value).trimEnd('0').trimEnd('.')
            a >= 1.0 -> String.format("%.3f", value).trimEnd('0').trimEnd('.')
            a >= 0.01 -> String.format("%.4f", value).trimEnd('0').trimEnd('.')
            else -> String.format("%.6f", value).trimEnd('0').trimEnd('.')
        }
    }
}
