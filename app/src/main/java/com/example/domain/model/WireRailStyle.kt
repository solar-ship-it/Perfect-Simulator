package com.example.domain.model

import kotlin.math.hypot

data class WireColorSwatch(
    val id: String,
    val name: String,
    val colorArgb: Long?
)

data class WireRailPreset(
    val id: String,
    val label: String,
    val colorArgb: Long?,
    val description: String
)

object WireStyleRegistry {

    val colorSwatches: List<WireColorSwatch> = listOf(
        WireColorSwatch("auto", "Auto", null),
        WireColorSwatch("red", "Red", 0xFFEF4444),
        WireColorSwatch("amber", "Amber", 0xFFF59E0B),
        WireColorSwatch("blue", "Blue", 0xFF0284C7),
        WireColorSwatch("cyan", "Cyan", 0xFF00D4FF),
        WireColorSwatch("emerald", "Green", 0xFF10B981),
        WireColorSwatch("purple", "Purple", 0xFFA855F7),
        WireColorSwatch("pink", "Magenta", 0xFFEC4899),
        WireColorSwatch("orange", "Orange", 0xFFF97316),
        WireColorSwatch("slate", "Neutral", 0xFF64748B)
    )

    val railPresets: List<WireRailPreset> = listOf(
        WireRailPreset("auto", "Auto", null, "Automatic voltage color"),
        WireRailPreset("l1", "L1", 0xFFEF4444, "AC Phase A / L1"),
        WireRailPreset("l2", "L2", 0xFFF59E0B, "AC Phase B / L2"),
        WireRailPreset("l3", "L3", 0xFF0284C7, "AC Phase C / L3"),
        WireRailPreset("neutral", "N", 0xFF64748B, "AC Neutral"),
        WireRailPreset("gnd", "GND", 0xFF10B981, "Ground / PE Return"),
        WireRailPreset("v24", "+24V", 0xFFEF4444, "DC 24V Bus"),
        WireRailPreset("v12", "+12V", 0xFFF97316, "DC 12V Rail"),
        WireRailPreset("v5", "+5V", 0xFFA855F7, "5V Logic Rail"),
        WireRailPreset("v33", "+3.3V", 0xFF8B5CF6, "3.3V Logic Rail"),
        WireRailPreset("vneg", "-12V", 0xFF0284C7, "Negative DC Rail"),
        WireRailPreset("sig", "SIG", 0xFF00D4FF, "Analog / Control Signal"),
        WireRailPreset("pwm", "PWM", 0xFFEC4899, "Gate / PWM Drive")
    )

    fun swatchNameFor(colorArgb: Long?): String {
        if (colorArgb == null) return "Auto"
        return colorSwatches.firstOrNull { it.colorArgb == colorArgb }?.name ?: "Custom"
    }

    /**
     * Returns the midpoint of the longest straight segment in [poly] so wire net badges
     * align neatly along wire runs rather than sitting on 90-degree corners.
     */
    fun longestSegmentMidpoint(poly: List<GridPoint>): GridPoint? {
        if (poly.isEmpty()) return null
        if (poly.size == 1) return poly[0]
        var bestLen = -1.0
        var bestMid = poly[0]
        for (i in 0 until poly.lastIndex) {
            val a = poly[i]
            val b = poly[i + 1]
            val len = hypot((b.x - a.x).toDouble(), (b.y - a.y).toDouble())
            if (len > bestLen) {
                bestLen = len
                bestMid = GridPoint((a.x + b.x) * 0.5f, (a.y + b.y) * 0.5f)
            }
        }
        return bestMid
    }
}
