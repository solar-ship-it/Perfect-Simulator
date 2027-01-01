package com.example.domain.calculators

import java.util.Calendar
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tan

object BangladeshSolarEngine {

    enum class BdSolarTab(val label: String) {
        SHADOW("Shadow Analysis"),
        SUN_PATH("Sun Path & Row"),
        CALENDAR("Solar Calendar"),
        WEATHER("Live Weather")
    }

    data class BdCity(
        val id: String,
        val name: String,
        val division: String,
        val lat: Double,
        val lon: Double,
        val elevationM: Int,
        /** 12 monthly typical PSH (kWh/m²/day), NASA POWER / SREDA Bangladesh climatology */
        val monthlyPsh: List<Double>,
        /** 12 monthly avg daytime high °C */
        val monthlyMaxTempC: List<Double>,
        /** 12 monthly avg rainfall mm */
        val monthlyRainMm: List<Double>,
        /** 12 monthly avg relative humidity % */
        val monthlyHumidityPct: List<Double>
    )

    data class SolarPosition(
        val hourBst: Double,
        val dayOfYear: Int,
        val declinationDeg: Double,
        val elevationDeg: Double,
        val azimuthDeg: Double, // 0=N, 90=E, 180=S, 270=W
        val isDaylight: Boolean
    )

    data class ShadowSample(
        val hourBst: Double,
        val elevationDeg: Double,
        val azimuthDeg: Double,
        val shadowLengthM: Double,
        val shadowBearingDeg: Double,
        val hitsArray: Boolean
    )

    data class ShadowAnalysisResult(
        val city: BdCity,
        val dayOfYear: Int,
        val selectedHourBst: Double,
        val currentPos: SolarPosition,
        val currentShadowLengthM: Double,
        val currentShadowBearingDeg: Double,
        val hitsArrayNow: Boolean,
        val sunriseHourBst: Double,
        val solarNoonHourBst: Double,
        val sunsetHourBst: Double,
        val dayLengthHours: Double,
        val noonElevationDeg: Double,
        val shadedHoursSelectedDay: Double,
        val shadedHoursWinterSolstice: Double,
        val shadedHoursSummerSolstice: Double,
        val estimatedAnnualShadeLossPct: Double,
        val hourlySamples: List<ShadowSample>,
        val jun21Arc: List<SolarPosition>,
        val equinoxArc: List<SolarPosition>,
        val dec21Arc: List<SolarPosition>,
        val selectedArc: List<SolarPosition>,
        val advice: String
    )

    data class RowSpacingResult(
        val isValid: Boolean,
        val warning: String = "",
        val designElevationDeg: Double = 0.0,
        val designAzimuthDeg: Double = 0.0,
        val collectorHeightM: Double = 0.0,
        val collectorProjM: Double = 0.0,
        val shadowLengthM: Double = 0.0,
        val minRowPitchM: Double = 0.0,
        val aisleGapM: Double = 0.0,
        val groundCoverageRatio: Double = 0.0,
        val optimalAnnualTiltDeg: Double = 0.0
    )

    data class MonthCalendarRow(
        val monthIndex: Int, // 1..12
        val monthName: String,
        val banglaSeason: String,
        val pshKwhM2Day: Double,
        val maxTempC: Double,
        val rainMm: Double,
        val humidityPct: Double,
        val sunriseBst: Double,
        val sunsetBst: Double,
        val dayLengthHr: Double,
        val optimalTiltDeg: Double,
        val estKwhPerKwpMonth: Double,
        val advisory: String
    )

    val monthNames = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
    val banglaSeasons = listOf(
        "Sheet (Winter)", "Basanta (Spring)", "Basanta (Spring)", "Grishma (Summer)",
        "Grishma (Summer)", "Barsha (Monsoon)", "Barsha (Monsoon)", "Barsha (Monsoon)",
        "Sharat (Autumn)", "Sharat (Autumn)", "Hemanta (Late Aut)", "Sheet (Winter)"
    )

    val cities = listOf(
        BdCity(
            "dhaka", "Dhaka", "Dhaka", 23.8103, 90.4125, 8,
            monthlyPsh = listOf(4.2, 5.0, 5.7, 5.9, 5.5, 4.6, 4.2, 4.5, 4.4, 4.8, 4.6, 4.1),
            monthlyMaxTempC = listOf(25.4, 28.6, 32.8, 34.4, 33.1, 31.9, 31.2, 31.6, 31.8, 31.4, 29.5, 26.5),
            monthlyRainMm = listOf(8.0, 22.0, 62.0, 145.0, 280.0, 355.0, 385.0, 320.0, 290.0, 165.0, 28.0, 10.0),
            monthlyHumidityPct = listOf(72.0, 66.0, 62.0, 71.0, 78.0, 84.0, 85.0, 84.0, 83.0, 78.0, 73.0, 74.0)
        ),
        BdCity(
            "chattogram", "Chattogram", "Chattogram", 22.3569, 91.7832, 12,
            monthlyPsh = listOf(4.5, 5.2, 5.8, 6.0, 5.4, 4.2, 3.8, 4.1, 4.4, 4.8, 4.7, 4.3),
            monthlyMaxTempC = listOf(26.1, 28.4, 31.0, 32.1, 32.0, 30.8, 30.2, 30.4, 31.0, 31.0, 29.4, 26.9),
            monthlyRainMm = listOf(7.0, 26.0, 58.0, 142.0, 310.0, 590.0, 710.0, 530.0, 265.0, 195.0, 48.0, 12.0),
            monthlyHumidityPct = listOf(70.0, 68.0, 72.0, 77.0, 81.0, 86.0, 87.0, 86.0, 84.0, 81.0, 76.0, 72.0)
        ),
        BdCity(
            "rajshahi", "Rajshahi", "Rajshahi", 24.3745, 88.6042, 18,
            monthlyPsh = listOf(4.4, 5.3, 6.1, 6.4, 6.0, 5.0, 4.5, 4.8, 4.7, 5.0, 4.8, 4.2),
            monthlyMaxTempC = listOf(24.2, 27.9, 33.4, 36.6, 35.4, 33.6, 32.4, 32.6, 32.6, 31.8, 29.1, 25.5),
            monthlyRainMm = listOf(9.0, 15.0, 28.0, 64.0, 155.0, 255.0, 310.0, 260.0, 240.0, 115.0, 16.0, 6.0),
            monthlyHumidityPct = listOf(74.0, 65.0, 56.0, 62.0, 72.0, 81.0, 84.0, 83.0, 82.0, 77.0, 74.0, 75.0)
        ),
        BdCity(
            "khulna", "Khulna", "Khulna", 22.8456, 89.5403, 7,
            monthlyPsh = listOf(4.3, 5.1, 5.9, 6.1, 5.6, 4.5, 4.1, 4.4, 4.5, 4.9, 4.7, 4.2),
            monthlyMaxTempC = listOf(25.7, 29.0, 33.0, 34.9, 34.1, 32.3, 31.4, 31.7, 32.0, 31.5, 29.4, 26.6),
            monthlyRainMm = listOf(12.0, 24.0, 42.0, 82.0, 210.0, 340.0, 365.0, 310.0, 265.0, 140.0, 26.0, 9.0),
            monthlyHumidityPct = listOf(74.0, 69.0, 65.0, 73.0, 79.0, 85.0, 86.0, 85.0, 84.0, 79.0, 75.0, 75.0)
        ),
        BdCity(
            "sylhet", "Sylhet", "Sylhet", 24.8949, 91.8687, 35,
            monthlyPsh = listOf(4.1, 4.8, 5.3, 5.1, 4.6, 3.6, 3.3, 3.7, 3.8, 4.4, 4.5, 4.1),
            monthlyMaxTempC = listOf(24.9, 27.6, 30.8, 31.2, 30.7, 30.5, 30.8, 31.2, 31.2, 30.6, 28.9, 26.0),
            monthlyRainMm = listOf(10.0, 32.0, 125.0, 360.0, 560.0, 820.0, 790.0, 630.0, 520.0, 215.0, 32.0, 11.0),
            monthlyHumidityPct = listOf(72.0, 67.0, 67.0, 76.0, 83.0, 88.0, 88.0, 87.0, 85.0, 81.0, 76.0, 74.0)
        ),
        BdCity(
            "barishal", "Barishal", "Barishal", 22.7010, 90.3535, 4,
            monthlyPsh = listOf(4.4, 5.1, 5.8, 6.0, 5.5, 4.3, 3.9, 4.2, 4.4, 4.8, 4.6, 4.2),
            monthlyMaxTempC = listOf(25.6, 28.5, 32.3, 33.7, 33.0, 31.3, 30.6, 30.8, 31.3, 31.2, 29.4, 26.6),
            monthlyRainMm = listOf(10.0, 24.0, 52.0, 110.0, 250.0, 420.0, 460.0, 390.0, 295.0, 175.0, 38.0, 10.0),
            monthlyHumidityPct = listOf(76.0, 72.0, 71.0, 78.0, 82.0, 87.0, 88.0, 87.0, 86.0, 82.0, 78.0, 77.0)
        ),
        BdCity(
            "rangpur", "Rangpur", "Rangpur", 25.7439, 89.2752, 34,
            monthlyPsh = listOf(3.9, 4.9, 5.7, 6.0, 5.6, 4.6, 4.2, 4.5, 4.4, 4.8, 4.5, 3.9),
            monthlyMaxTempC = listOf(23.1, 26.8, 31.5, 33.4, 32.4, 31.8, 31.6, 32.0, 31.7, 30.9, 28.3, 24.8),
            monthlyRainMm = listOf(8.0, 16.0, 34.0, 92.0, 260.0, 420.0, 440.0, 360.0, 310.0, 145.0, 14.0, 7.0),
            monthlyHumidityPct = listOf(78.0, 69.0, 61.0, 68.0, 78.0, 84.0, 85.0, 84.0, 84.0, 80.0, 76.0, 78.0)
        ),
        BdCity(
            "mymensingh", "Mymensingh", "Mymensingh", 24.7471, 90.4203, 19,
            monthlyPsh = listOf(4.1, 4.9, 5.6, 5.7, 5.2, 4.2, 3.9, 4.2, 4.2, 4.7, 4.5, 4.0),
            monthlyMaxTempC = listOf(24.5, 27.6, 31.8, 32.8, 31.9, 31.2, 31.1, 31.4, 31.4, 31.0, 29.0, 25.9),
            monthlyRainMm = listOf(9.0, 20.0, 55.0, 155.0, 320.0, 470.0, 480.0, 390.0, 330.0, 165.0, 22.0, 8.0),
            monthlyHumidityPct = listOf(76.0, 69.0, 66.0, 75.0, 82.0, 86.0, 87.0, 86.0, 85.0, 81.0, 77.0, 76.0)
        ),
        BdCity(
            "coxs_bazar", "Cox's Bazar", "Chattogram", 21.4272, 92.0058, 6,
            monthlyPsh = listOf(4.8, 5.5, 6.1, 6.2, 5.5, 3.9, 3.6, 4.0, 4.6, 5.1, 5.0, 4.6),
            monthlyMaxTempC = listOf(26.6, 28.4, 30.8, 32.1, 32.2, 30.4, 29.8, 30.0, 30.9, 31.2, 29.9, 27.4),
            monthlyRainMm = listOf(5.0, 18.0, 35.0, 105.0, 295.0, 860.0, 960.0, 720.0, 385.0, 230.0, 68.0, 14.0),
            monthlyHumidityPct = listOf(71.0, 70.0, 75.0, 79.0, 82.0, 88.0, 89.0, 88.0, 85.0, 81.0, 76.0, 73.0)
        ),
        BdCity(
            "cumilla", "Cumilla", "Chattogram", 23.4607, 91.1809, 10,
            monthlyPsh = listOf(4.3, 5.1, 5.7, 5.8, 5.3, 4.3, 4.0, 4.3, 4.4, 4.8, 4.6, 4.2),
            monthlyMaxTempC = listOf(25.3, 28.2, 32.0, 33.4, 32.5, 31.2, 30.8, 31.1, 31.4, 31.2, 29.3, 26.4),
            monthlyRainMm = listOf(8.0, 22.0, 68.0, 165.0, 295.0, 430.0, 460.0, 380.0, 270.0, 160.0, 32.0, 10.0),
            monthlyHumidityPct = listOf(74.0, 69.0, 68.0, 76.0, 81.0, 86.0, 87.0, 86.0, 84.0, 80.0, 75.0, 75.0)
        )
    )

    fun dayOfYearForMonth(month1To12: Int, dayOfMonth: Int = 15): Int {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, 2026) // non-leap year 365 days
            set(Calendar.MONTH, (month1To12 - 1).coerceIn(0, 11))
            set(Calendar.DAY_OF_MONTH, dayOfMonth.coerceIn(1, 28))
        }
        return cal.get(Calendar.DAY_OF_YEAR).coerceIn(1, 365)
    }

    /**
     * Exact NOAA/Spencer solar position for Bangladesh Standard Time (UTC+6, LSTM = 90°E).
     */
    fun computeSolarPosition(
        latDeg: Double,
        lonDeg: Double,
        dayOfYear: Int,
        hourBst: Double,
        tzOffsetHr: Double = 6.0
    ): SolarPosition {
        val n = dayOfYear.coerceIn(1, 365)
        val gamma = (2.0 * PI / 365.0) * (n - 1)
        // Spencer declination (radians)
        val declRad = 0.006918 - 0.399912 * cos(gamma) + 0.070257 * sin(gamma) -
            0.006758 * cos(2.0 * gamma) + 0.000907 * sin(2.0 * gamma) -
            0.002697 * cos(3.0 * gamma) + 0.00148 * sin(3.0 * gamma)
        // Equation of Time (minutes)
        val eotMin = 229.18 * (0.000075 + 0.001868 * cos(gamma) - 0.032077 * sin(gamma) -
            0.014615 * cos(2.0 * gamma) - 0.040849 * sin(2.0 * gamma))

        val lstmDeg = tzOffsetHr * 15.0 // 90.0°E for BST (UTC+6)
        val timeOffsetMin = eotMin + 4.0 * (lonDeg - lstmDeg)
        val tstMin = hourBst * 60.0 + timeOffsetMin
        val haDeg = (tstMin / 4.0) - 180.0
        val haRad = Math.toRadians(haDeg)
        val latRad = Math.toRadians(latDeg)

        val sinAlt = (sin(latRad) * sin(declRad) + cos(latRad) * cos(declRad) * cos(haRad)).coerceIn(-1.0, 1.0)
        val altRad = asin(sinAlt)
        val altDeg = Math.toDegrees(altRad)

        val cosAz = ((sin(declRad) - sin(latRad) * sin(altRad)) / (cos(latRad) * cos(altRad)).coerceAtLeast(1e-6))
            .coerceIn(-1.0, 1.0)
        val baseAzDeg = Math.toDegrees(acos(cosAz))
        val azDeg = if (sin(haRad) > 0.0) (360.0 - baseAzDeg) else baseAzDeg

        return SolarPosition(
            hourBst = hourBst,
            dayOfYear = n,
            declinationDeg = Math.toDegrees(declRad),
            elevationDeg = altDeg,
            azimuthDeg = (azDeg + 360.0) % 360.0,
            isDaylight = altDeg > 0.0
        )
    }

    /** Returns Triple(sunriseBst, solarNoonBst, sunsetBst). */
    fun computeSunriseSunset(latDeg: Double, lonDeg: Double, dayOfYear: Int, tzOffsetHr: Double = 6.0): Triple<Double, Double, Double> {
        val gamma = (2.0 * PI / 365.0) * (dayOfYear.coerceIn(1, 365) - 1)
        val declRad = 0.006918 - 0.399912 * cos(gamma) + 0.070257 * sin(gamma) -
            0.006758 * cos(2.0 * gamma) + 0.000907 * sin(2.0 * gamma) -
            0.002697 * cos(3.0 * gamma) + 0.00148 * sin(3.0 * gamma)
        val eotMin = 229.18 * (0.000075 + 0.001868 * cos(gamma) - 0.032077 * sin(gamma) -
            0.014615 * cos(2.0 * gamma) - 0.040849 * sin(2.0 * gamma))
        val lstmDeg = tzOffsetHr * 15.0
        val solarNoonBst = 12.0 - (eotMin + 4.0 * (lonDeg - lstmDeg)) / 60.0

        val latRad = Math.toRadians(latDeg)
        val zenithRad = Math.toRadians(90.833) // standard sunrise/sunset atmospheric refraction
        val cosHa = ((cos(zenithRad) / (cos(latRad) * cos(declRad))) - tan(latRad) * tan(declRad)).coerceIn(-1.0, 1.0)
        val halfDayHr = Math.toDegrees(acos(cosHa)) / 15.0
        return Triple(solarNoonBst - halfDayHr, solarNoonBst, solarNoonBst + halfDayHr)
    }

    fun analyzeShadow(
        city: BdCity,
        dayOfYear: Int,
        selectedHourBst: Double,
        obstacleHeightM: Double,
        obstacleDistanceM: Double,
        obstacleBearingDeg: Double, // direction FROM array TO obstacle (180° = South of array)
        obstacleWidthDeg: Double = 28.0
    ): ShadowAnalysisResult {
        val hObs = obstacleHeightM.coerceAtLeast(0.0)
        val dObs = obstacleDistanceM.coerceAtLeast(0.5)
        val bearing = (obstacleBearingDeg % 360.0 + 360.0) % 360.0
        val halfArc = (obstacleWidthDeg / 2.0).coerceIn(5.0, 90.0)

        fun evalHits(pos: SolarPosition): Boolean {
            if (!pos.isDaylight || hObs <= 0.0) return false
            val rawDiff = abs(((pos.azimuthDeg - bearing + 540.0) % 360.0) - 180.0)
            if (rawDiff > halfArc) return false
            val shadowLen = hObs / tan(Math.toRadians(pos.elevationDeg.coerceAtLeast(0.5)))
            return shadowLen >= dObs
        }

        fun daySamples(doy: Int): List<ShadowSample> {
            val out = mutableListOf<ShadowSample>()
            var h = 5.0
            while (h <= 19.0 + 1e-6) {
                val p = computeSolarPosition(city.lat, city.lon, doy, h)
                val sLen = if (p.elevationDeg > 0.5 && hObs > 0.0) {
                    (hObs / tan(Math.toRadians(p.elevationDeg))).coerceAtMost(hObs * 20.0)
                } else 0.0
                out += ShadowSample(
                    hourBst = h,
                    elevationDeg = p.elevationDeg,
                    azimuthDeg = p.azimuthDeg,
                    shadowLengthM = sLen,
                    shadowBearingDeg = (p.azimuthDeg + 180.0) % 360.0,
                    hitsArray = evalHits(p)
                )
                h += 0.25
            }
            return out
        }

        fun arcFor(doy: Int): List<SolarPosition> = (50..190 step 2).map { tick ->
            computeSolarPosition(city.lat, city.lon, doy, tick / 10.0)
        }.filter { it.elevationDeg >= -1.0 }

        val (sr, noon, ss) = computeSunriseSunset(city.lat, city.lon, dayOfYear)
        val noonPos = computeSolarPosition(city.lat, city.lon, dayOfYear, noon)
        val curPos = computeSolarPosition(city.lat, city.lon, dayOfYear, selectedHourBst)
        val curShadow = if (curPos.elevationDeg > 0.5 && hObs > 0.0) {
            (hObs / tan(Math.toRadians(curPos.elevationDeg))).coerceAtMost(hObs * 20.0)
        } else 0.0

        val selSamples = daySamples(dayOfYear)
        val decSamples = daySamples(355) // Dec 21
        val junSamples = daySamples(172) // Jun 21

        val selShadedHrs = selSamples.count { it.hitsArray } * 0.25
        val decShadedHrs = decSamples.count { it.hitsArray } * 0.25
        val junShadedHrs = junSamples.count { it.hitsArray } * 0.25

        // Sample 12 mid-month days weighted by sin(elevation) for realistic annual irradiance shading loss
        var totalWeight = 0.0
        var shadedWeight = 0.0
        for (m in 1..12) {
            val doy = dayOfYearForMonth(m, 15)
            for (s in daySamples(doy)) {
                if (s.elevationDeg > 0.0) {
                    val w = sin(Math.toRadians(s.elevationDeg))
                    totalWeight += w
                    if (s.hitsArray) shadedWeight += w
                }
            }
        }
        val annualLossPct = if (totalWeight > 0.0) (shadedWeight / totalWeight * 100.0).coerceIn(0.0, 100.0) else 0.0

        val advice = when {
            hObs <= 0.1 -> "No obstacle height entered — unobstructed horizon across all seasons."
            annualLossPct < 1.0 -> "Negligible shadow impact (${fmt1(annualLossPct)}% annual): safe clearance from obstacle."
            annualLossPct < 5.0 -> "Minor seasonal shading (${fmt1(annualLossPct)}%): enable GMPPT scanning or add bypass clearance."
            else -> "Significant shadow loss (${fmt1(annualLossPct)}% annual, ${fmt1(decShadedHrs)} h on Dec 21): increase setback or move panels."
        }

        return ShadowAnalysisResult(
            city = city,
            dayOfYear = dayOfYear,
            selectedHourBst = selectedHourBst,
            currentPos = curPos,
            currentShadowLengthM = curShadow,
            currentShadowBearingDeg = (curPos.azimuthDeg + 180.0) % 360.0,
            hitsArrayNow = evalHits(curPos),
            sunriseHourBst = sr,
            solarNoonHourBst = noon,
            sunsetHourBst = ss,
            dayLengthHours = (ss - sr).coerceAtLeast(0.0),
            noonElevationDeg = noonPos.elevationDeg,
            shadedHoursSelectedDay = selShadedHrs,
            shadedHoursWinterSolstice = decShadedHrs,
            shadedHoursSummerSolstice = junShadedHrs,
            estimatedAnnualShadeLossPct = annualLossPct,
            hourlySamples = selSamples,
            jun21Arc = arcFor(172),
            equinoxArc = arcFor(80),
            dec21Arc = arcFor(355),
            selectedArc = arcFor(dayOfYear),
            advice = advice
        )
    }

    /** IEC/SREDA inter-row shading clearance pitch (default Dec 21 at 9:00 AM BST). */
    fun computeRowSpacing(
        city: BdCity,
        moduleSlopeLengthM: Double,
        tiltDeg: Double,
        designHourBst: Double = 9.0,
        designDayOfYear: Int = 355 // Dec 21 winter solstice
    ): RowSpacingResult {
        if (moduleSlopeLengthM <= 0.1 || tiltDeg <= 0.0 || tiltDeg >= 85.0) {
            return RowSpacingResult(isValid = false, warning = "Enter valid panel slope length (>0.1 m) and tilt (1°–84°).")
        }
        val pos = computeSolarPosition(city.lat, city.lon, designDayOfYear, designHourBst)
        val elRad = Math.toRadians(pos.elevationDeg.coerceAtLeast(2.0))
        val tiltRad = Math.toRadians(tiltDeg)

        val heightM = moduleSlopeLengthM * sin(tiltRad)
        val projM = moduleSlopeLengthM * cos(tiltRad)
        val azFromSouth = Math.toRadians(abs(((pos.azimuthDeg - 180.0 + 540.0) % 360.0) - 180.0))
        val rawShadow = heightM / tan(elRad)
        val northSouthShadow = (rawShadow * abs(cos(azFromSouth))).coerceAtLeast(0.0)
        val pitch = projM + northSouthShadow
        val gcr = if (pitch > 0) (moduleSlopeLengthM / pitch).coerceIn(0.1, 1.0) else 0.0

        return RowSpacingResult(
            isValid = true,
            designElevationDeg = pos.elevationDeg,
            designAzimuthDeg = pos.azimuthDeg,
            collectorHeightM = heightM,
            collectorProjM = projM,
            shadowLengthM = northSouthShadow,
            minRowPitchM = pitch,
            aisleGapM = northSouthShadow,
            groundCoverageRatio = gcr,
            optimalAnnualTiltDeg = (city.lat * 0.87).coerceIn(10.0, 40.0)
        )
    }

    fun buildAnnualCalendar(city: BdCity, performanceRatioPct: Double = 80.0): List<MonthCalendarRow> {
        val daysInMonth = listOf(31, 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31)
        val pr = (performanceRatioPct / 100.0).coerceIn(0.5, 0.95)
        return (0 until 12).map { idx ->
            val m = idx + 1
            val doy = dayOfYearForMonth(m, 15)
            val (sr, _, ss) = computeSunriseSunset(city.lat, city.lon, doy)
            val declDeg = computeSolarPosition(city.lat, city.lon, doy, 12.0).declinationDeg
            val optTilt = (city.lat - declDeg * 0.72).coerceIn(8.0, 46.0)
            val psh = city.monthlyPsh[idx]
            val rain = city.monthlyRainMm[idx]
            val adv = when {
                rain >= 350.0 -> "Heavy monsoon cloud/rain — expect lower PV yield; self-cleaning active."
                rain <= 25.0 -> "Dry dusty season — schedule panel wash every 2–3 weeks (+4–7% yield)."
                psh >= 5.5 -> "Peak solar harvest month — ideal for full output & EV/pump loads."
                else -> "Balanced irradiance & moderate ambient temperature."
            }
            MonthCalendarRow(
                monthIndex = m,
                monthName = monthNames[idx],
                banglaSeason = banglaSeasons[idx],
                pshKwhM2Day = psh,
                maxTempC = city.monthlyMaxTempC[idx],
                rainMm = rain,
                humidityPct = city.monthlyHumidityPct[idx],
                sunriseBst = sr,
                sunsetBst = ss,
                dayLengthHr = (ss - sr).coerceAtLeast(0.0),
                optimalTiltDeg = optTilt,
                estKwhPerKwpMonth = psh * daysInMonth[idx] * pr,
                advisory = adv
            )
        }
    }

    fun formatHourBst(hour: Double): String {
        val wrapped = ((hour % 24.0) + 24.0) % 24.0
        val h = wrapped.toInt()
        val m = ((wrapped - h) * 60.0).roundToInt().coerceIn(0, 59)
        return String.format(Locale.US, "%02d:%02d", h, m)
    }

    fun bearingToCompass(deg: Double): String {
        val dirs = listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
        val idx = ((((deg % 360.0) + 360.0) % 360.0) / 45.0).roundToInt() % 8
        return dirs[idx]
    }

    private fun fmt1(v: Double): String = String.format(Locale.US, "%.1f", v)
}
