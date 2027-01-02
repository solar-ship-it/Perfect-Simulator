package com.example.domain.calculators

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.tan

enum class PanelOrientation(val label: String) {
    PORTRAIT("Portrait"),
    LANDSCAPE("Landscape")
}

enum class RccMountingType(
    val label: String,
    val structureKgPerModule: Double,
    val ballastFactor: Double,
    val note: String
) {
    BALLAST(
        label = "Ballast (No-Drill)",
        structureKgPerModule = 6.5,
        ballastFactor = 1.0,
        note = "Waterproof-safe concrete blocks on RCC slab; zero membrane penetration."
    ),
    ANCHOR(
        label = "Chemical Anchor",
        structureKgPerModule = 8.0,
        ballastFactor = 0.0,
        note = "Epoxy rebar/anchor bolts with bitumen waterproofing pads."
    ),
    PERGOLA(
        label = "Elevated Pergola",
        structureKgPerModule = 16.5,
        ballastFactor = 0.0,
        note = "2.4 m clear-height GI/MS canopy keeping RCC roof usable below."
    )
}

enum class ShadeSeason(val label: String, val dayOfYear: Int, val shortLabel: String) {
    WINTER_SOLSTICE("Winter Solstice (Dec 21)", 355, "Dec 21"),
    EQUINOX("Equinox (Mar 21)", 80, "Mar 21"),
    SUMMER_SOLSTICE("Summer Solstice (Jun 21)", 172, "Jun 21")
}

enum class ObstacleKind(
    val label: String,
    val defaultW: Double,
    val defaultD: Double,
    val defaultH: Double,
    val clearanceM: Double
) {
    WATER_TANK("Water Tank", 3.0, 2.5, 3.2, 0.8),
    STAIRHEAD("Stairhead / Lift Room", 4.0, 3.5, 3.0, 0.8),
    AC_CHILLER("AC / Chiller Unit", 2.2, 1.4, 1.5, 0.6),
    SKYLIGHT("Skylight / Shaft", 2.4, 2.0, 0.4, 0.5),
    ADJACENT_BUILDING("Adjacent Building", 8.0, 2.5, 8.5, 0.2)
}

data class RoofObstacle(
    val id: String,
    val name: String,
    val kind: ObstacleKind,
    /** Distance from West roof edge to obstacle's West edge (m). */
    val xM: Double,
    /** Distance from North roof edge to obstacle's North edge (m). */
    val yM: Double,
    /** Width along East–West axis (m). */
    val widthM: Double,
    /** Depth along North–South axis (m). */
    val depthM: Double,
    /** Height above the RCC roof slab (m). */
    val heightM: Double
)

enum class PanelShadeState {
    CLEAR,
    PARTIAL,
    HEAVY
}

data class PlacedModuleRect(
    val row: Int,
    val col: Int,
    val xM: Double,
    val yM: Double,
    val widthM: Double,
    val depthM: Double,
    val shadeState: PanelShadeState,
    val shadeFraction: Double,
    val shadedBy: String
)

data class ShadowPolygon(
    val sourceName: String,
    val points: List<Pair<Double, Double>>,
    val isParapet: Boolean = false
)

data class SolarAngles(
    val elevationDeg: Double,
    val azimuthDeg: Double,
    /** Shadow ground vector length per 1 m object height along +X (East). */
    val shadowDxPerM: Double,
    /** Shadow ground vector length per 1 m object height along +Y (South). */
    val shadowDyPerM: Double,
    val isDaytime: Boolean
)

data class RccLayoutInput(
    val roofLengthM: Double = 24.0, // East-West
    val roofWidthM: Double = 16.0,  // North-South
    val parapetHeightM: Double = 1.05,
    val setbackM: Double = 0.9,
    val walkwayWidthM: Double = 1.0,
    val hasCentralWalkway: Boolean = true,
    val latitudeDeg: Double = 23.81, // Dhaka default
    val season: ShadeSeason = ShadeSeason.WINTER_SOLSTICE,
    val sunHour: Double = 10.0,
    val moduleWattWp: Double = 585.0,
    val moduleLengthM: Double = 2.278,
    val moduleWidthM: Double = 1.134,
    val moduleWeightKg: Double = 28.5,
    val orientation: PanelOrientation = PanelOrientation.PORTRAIT,
    val tiltDeg: Double = 15.0,
    val mountingType: RccMountingType = RccMountingType.BALLAST,
    val autoShadeFreePitch: Boolean = true,
    val manualPitchM: Double = 2.6,
    val windSpeedMs: Double = 45.0,
    val slabAllowableKnPerM2: Double = 1.20,
    val autoExcludeHeavyShade: Boolean = false,
    val pshPerDay: Double = 4.65,
    val obstacles: List<RoofObstacle> = defaultObstacles()
) {
    companion object {
        fun defaultObstacles(): List<RoofObstacle> = listOf(
            RoofObstacle(
                id = "obs_stair",
                name = "Stairhead Room",
                kind = ObstacleKind.STAIRHEAD,
                xM = 1.2,
                yM = 1.0,
                widthM = 4.2,
                depthM = 3.6,
                heightM = 3.0
            ),
            RoofObstacle(
                id = "obs_tank",
                name = "OH Water Tank",
                kind = ObstacleKind.WATER_TANK,
                xM = 18.8,
                yM = 1.2,
                widthM = 3.2,
                depthM = 2.4,
                heightM = 3.4
            )
        )
    }
}

data class RccBomEstimate(
    val moduleCount: Int,
    val aluminiumRailMeters: Double,
    val midClamps: Int,
    val endClamps: Int,
    val ballastBlocks: Int,
    val ballastWeightKg: Double,
    val anchorBolts: Int,
    val suggestedInverterKw: Double
)

data class RccLayoutResult(
    val grossRoofAreaM2: Double,
    val usableRoofAreaM2: Double,
    val solarAngles: SolarAngles,
    val moduleFootprintW: Double,
    val moduleFootprintD: Double,
    val moduleProjectedHeightM: Double,
    val recommendedPitchM: Double,
    val usedPitchM: Double,
    val clearRowGapM: Double,
    val gcrPct: Double,
    val interRowShadowLenM: Double,
    val placedModules: List<PlacedModuleRect>,
    val shadows: List<ShadowPolygon>,
    val clearCount: Int,
    val partialShadeCount: Int,
    val heavyShadeCount: Int,
    val skippedShadeCount: Int,
    val totalModules: Int,
    val systemCapacityKwp: Double,
    val instantShadeLossPct: Double,
    val dailyYieldKwh: Double,
    val annualYieldMwh: Double,
    val panelWeightKg: Double,
    val structureWeightKg: Double,
    val ballastWeightKg: Double,
    val totalDeadLoadKg: Double,
    val uniformLoadKgPerM2: Double,
    val uniformLoadKnPerM2: Double,
    val windUpliftKn: Double,
    val structuralPass: Boolean,
    val structuralNote: String,
    val rowCount: Int,
    val bom: RccBomEstimate
)

data class MonthlyShadePoint(
    val monthIndex: Int,
    val monthLabel: String,
    val dayOfYear: Int,
    val avgShadeLossPct: Double,
    val estDailyYieldKwh: Double,
    val middayElevDeg: Double
)

object RccSolarLayoutEngine {

    /**
     * Computes solar elevation, azimuth (0° = N, 90° = E, 180° = S, 270° = W)
     * and shadow projection vector (dx East, dy South) per 1 m height.
     */
    fun computeSolarAngles(latitudeDeg: Double, dayOfYear: Int, solarHour: Double): SolarAngles {
        val latRad = Math.toRadians(latitudeDeg.coerceIn(-66.0, 66.0))
        val declDeg = 23.44 * sin(Math.toRadians((360.0 / 365.0) * (dayOfYear - 81)))
        val declRad = Math.toRadians(declDeg)
        val hourAngleDeg = (solarHour - 12.0) * 15.0
        val hourAngleRad = Math.toRadians(hourAngleDeg)

        val sinElev = sin(latRad) * sin(declRad) + cos(latRad) * cos(declRad) * cos(hourAngleRad)
        val elevRad = asin(sinElev.coerceIn(-1.0, 1.0))
        val elevDeg = Math.toDegrees(elevRad)

        val cosAz = ((sin(declRad) - sin(latRad) * sinElev) /
            (cos(latRad) * cos(elevRad)).coerceAtLeast(1e-6)).coerceIn(-1.0, 1.0)
        val rawAzDeg = Math.toDegrees(kotlin.math.acos(cosAz))
        val azDeg = if (hourAngleDeg < 0.0) rawAzDeg else 360.0 - rawAzDeg

        if (elevDeg <= 2.0) {
            return SolarAngles(
                elevationDeg = elevDeg.coerceAtLeast(0.0),
                azimuthDeg = azDeg,
                shadowDxPerM = 0.0,
                shadowDyPerM = 0.0,
                isDaytime = false
            )
        }

        // Sun direction unit vector in roof coordinates (+X = East, +Y = South)
        val azRad = Math.toRadians(azDeg)
        val sunEast = sin(azRad)
        val sunSouth = -cos(azRad)
        val shadowLen = (1.0 / tan(elevRad)).coerceIn(0.0, 8.0)

        return SolarAngles(
            elevationDeg = elevDeg,
            azimuthDeg = azDeg,
            shadowDxPerM = -sunEast * shadowLen,
            shadowDyPerM = -sunSouth * shadowLen,
            isDaytime = true
        )
    }

    /**
     * Computes minimum inter-row pitch (m) to avoid self-shading at 09:00 / 15:00
     * on Winter Solstice (Dec 21) for the given latitude.
     */
    fun computeShadeFreePitchM(
        panelChordM: Double,
        tiltDeg: Double,
        latitudeDeg: Double,
        referenceHour: Double = 9.0
    ): Double {
        val tiltRad = Math.toRadians(tiltDeg.coerceIn(0.0, 55.0))
        val horizProj = panelChordM * cos(tiltRad)
        val vertH = panelChordM * sin(tiltRad)
        val winterAngles = computeSolarAngles(latitudeDeg, ShadeSeason.WINTER_SOLSTICE.dayOfYear, referenceHour)
        val elevRad = Math.toRadians(winterAngles.elevationDeg.coerceAtLeast(12.0))
        val azRad = Math.toRadians(winterAngles.azimuthDeg)
        // North-South component of shadow (for South-facing rows)
        val shadowNsPerM = abs(cos(azRad)) / tan(elevRad)
        val shadowGap = (vertH * shadowNsPerM).coerceIn(0.0, 8.0)
        return (horizProj + max(0.35, shadowGap)).coerceIn(horizProj + 0.3, 12.0)
    }

    fun calculate(input: RccLayoutInput, overrideDayOfYear: Int? = null): RccLayoutResult {
        val roofL = input.roofLengthM.coerceIn(4.0, 200.0)
        val roofW = input.roofWidthM.coerceIn(4.0, 200.0)
        val grossArea = roofL * roofW

        val setback = input.setbackM.coerceIn(0.0, min(roofL, roofW) * 0.25)
        val usableL = (roofL - 2.0 * setback).coerceAtLeast(2.0)
        val usableW = (roofW - 2.0 * setback).coerceAtLeast(2.0)
        val obstacleArea = input.obstacles
            .filter { it.kind != ObstacleKind.ADJACENT_BUILDING }
            .sumOf { (it.widthM * it.depthM).coerceAtLeast(0.0) }
        val usableArea = (usableL * usableW - obstacleArea).coerceAtLeast(1.0)

        val modW = if (input.orientation == PanelOrientation.PORTRAIT) input.moduleWidthM else input.moduleLengthM
        val modChord = if (input.orientation == PanelOrientation.PORTRAIT) input.moduleLengthM else input.moduleWidthM
        val tiltRad = Math.toRadians(input.tiltDeg.coerceIn(0.0, 50.0))
        val modProjD = (modChord * cos(tiltRad)).coerceAtLeast(0.35)
        val modHeightM = modChord * sin(tiltRad)

        val effectiveDay = overrideDayOfYear ?: input.season.dayOfYear
        val solarAngles = computeSolarAngles(input.latitudeDeg, effectiveDay, input.sunHour)
        val recPitch = computeShadeFreePitchM(modChord, input.tiltDeg, input.latitudeDeg)
        val usedPitch = if (input.autoShadeFreePitch) recPitch else input.manualPitchM.coerceIn(modProjD + 0.15, 12.0)
        val clearGap = (usedPitch - modProjD).coerceAtLeast(0.1)
        val gcrPct = ((modProjD / usedPitch) * 100.0).coerceIn(5.0, 96.0)

        // Current-hour inter-row shadow length projected onto N-S axis
        val interRowShadowLen = if (solarAngles.isDaytime) {
            max(0.0, modHeightM * abs(solarAngles.shadowDyPerM))
        } else 0.0
        val interRowShadeFraction = ((interRowShadowLen - clearGap) / modProjD).coerceIn(0.0, 1.0)

        // Build cast shadow polygons for obstacles and parapet walls
        val shadows = mutableListOf<ShadowPolygon>()
        val effParapetH = if (input.mountingType == RccMountingType.PERGOLA) {
            (input.parapetHeightM - 2.4).coerceAtLeast(0.0)
        } else input.parapetHeightM.coerceAtLeast(0.0)

        if (solarAngles.isDaytime && effParapetH > 0.05) {
            val dx = solarAngles.shadowDxPerM * effParapetH
            val dy = solarAngles.shadowDyPerM * effParapetH
            // Only walls facing the sun cast inward shadows onto the roof
            if (dy > 0.05) { // North wall casts south (+Y)
                shadows.add(
                    ShadowPolygon(
                        "North Parapet",
                        listOf(0.0 to 0.0, roofL to 0.0, roofL to min(roofW, dy), 0.0 to min(roofW, dy)),
                        isParapet = true
                    )
                )
            }
            if (dy < -0.05) { // South wall casts north (-Y)
                shadows.add(
                    ShadowPolygon(
                        "South Parapet",
                        listOf(0.0 to max(0.0, roofW + dy), roofL to max(0.0, roofW + dy), roofL to roofW, 0.0 to roofW),
                        isParapet = true
                    )
                )
            }
            if (dx > 0.05) { // West wall casts east (+X)
                shadows.add(
                    ShadowPolygon(
                        "West Parapet",
                        listOf(0.0 to 0.0, min(roofL, dx) to 0.0, min(roofL, dx) to roofW, 0.0 to roofW),
                        isParapet = true
                    )
                )
            }
            if (dx < -0.05) { // East wall casts west (-X)
                shadows.add(
                    ShadowPolygon(
                        "East Parapet",
                        listOf(max(0.0, roofL + dx) to 0.0, roofL to 0.0, roofL to roofW, max(0.0, roofL + dx) to roofW),
                        isParapet = true
                    )
                )
            }
        }

        val obstacleShadowBounds = mutableListOf<Pair<String, RectBounds>>()
        if (solarAngles.isDaytime) {
            input.obstacles.forEach { obs ->
                val relH = if (input.mountingType == RccMountingType.PERGOLA) {
                    (obs.heightM - 2.4).coerceAtLeast(0.0)
                } else obs.heightM.coerceAtLeast(0.0)
                if (relH > 0.05) {
                    val dx = solarAngles.shadowDxPerM * relH
                    val dy = solarAngles.shadowDyPerM * relH
                    val topCorners = listOf(
                        obs.xM to obs.yM,
                        obs.xM + obs.widthM to obs.yM,
                        obs.xM + obs.widthM to obs.yM + obs.depthM,
                        obs.xM to obs.yM + obs.depthM
                    )
                    val projCorners = topCorners.map { (cx, cy) ->
                        (cx + dx).coerceIn(0.0, roofL) to (cy + dy).coerceIn(0.0, roofW)
                    }
                    val minX = min(obs.xM, projCorners.minOf { it.first }).coerceIn(0.0, roofL)
                    val maxX = max(obs.xM + obs.widthM, projCorners.maxOf { it.first }).coerceIn(0.0, roofL)
                    val minY = min(obs.yM, projCorners.minOf { it.second }).coerceIn(0.0, roofW)
                    val maxY = max(obs.yM + obs.depthM, projCorners.maxOf { it.second }).coerceIn(0.0, roofW)

                    // Build convex hull for accurate diagonal shadow shape
                    val hull = convexHull((topCorners.map { (x, y) -> x.coerceIn(0.0, roofL) to y.coerceIn(0.0, roofW) } + projCorners))
                    if (hull.size >= 3) {
                        shadows.add(ShadowPolygon(obs.name, hull, isParapet = false))
                        obstacleShadowBounds.add(obs.name to RectBounds(minX, minY, maxX, maxY))
                    }
                }
            }
        }

        // Convert parapet shadows to rects for fast module overlap evaluation
        val parapetRects = shadows.filter { it.isParapet }.map { poly ->
            poly.sourceName to RectBounds(
                poly.points.minOf { it.first },
                poly.points.minOf { it.second },
                poly.points.maxOf { it.first },
                poly.points.maxOf { it.second }
            )
        }
        val hullShadows = shadows.filterNot { it.isParapet }

        // Place modules row-by-row with walkway split and obstacle avoidance
        val placed = mutableListOf<PlacedModuleRect>()
        val moduleGapX = 0.03
        val walkHalf = if (input.hasCentralWalkway) input.walkwayWidthM.coerceIn(0.4, 3.0) / 2.0 else 0.0
        val centerX = roofL / 2.0

        val rowStep = usedPitch
        var yCursor = setback
        var rowIdx = 0
        var skippedHeavy = 0

        while (yCursor + modProjD <= roofW - setback + 1e-4) {
            var xCursor = setback
            var colIdx = 0
            while (xCursor + modW <= roofL - setback + 1e-4) {
                val mx0 = xCursor
                val mx1 = xCursor + modW
                val my0 = yCursor
                val my1 = yCursor + modProjD

                // Central O&M walkway gap
                val hitsWalkway = input.hasCentralWalkway &&
                    mx1 > (centerX - walkHalf) && mx0 < (centerX + walkHalf)
                if (hitsWalkway) {
                    xCursor = centerX + walkHalf + moduleGapX
                    continue
                }

                // Obstacle physical keep-out overlap
                val hitsObstacle = input.obstacles.any { obs ->
                    val pad = obs.kind.clearanceM
                    val ox0 = obs.xM - pad
                    val oy0 = obs.yM - pad
                    val ox1 = obs.xM + obs.widthM + pad
                    val oy1 = obs.yM + obs.depthM + pad
                    mx1 > ox0 && mx0 < ox1 && my1 > oy0 && my0 < oy1
                }
                if (hitsObstacle) {
                    xCursor += modW + moduleGapX
                    continue
                }

                // Evaluate shading across 5 sample points inside the module (corners inset + center)
                val samples = listOf(
                    (mx0 + modW * 0.2) to (my0 + modProjD * 0.2),
                    (mx0 + modW * 0.8) to (my0 + modProjD * 0.2),
                    (mx0 + modW * 0.5) to (my0 + modProjD * 0.5),
                    (mx0 + modW * 0.2) to (my0 + modProjD * 0.8),
                    (mx0 + modW * 0.8) to (my0 + modProjD * 0.8)
                )
                var shadedSamples = 0
                var shadeCause = ""
                samples.forEach { (sx, sy) ->
                    val hitParapet = parapetRects.firstOrNull { (_, r) ->
                        sx in r.minX..r.maxX && sy in r.minY..r.maxY
                    }
                    val hitObs = hullShadows.firstOrNull { poly -> pointInPolygon(sx, sy, poly.points) }
                    if (hitObs != null) {
                        shadedSamples++
                        if (shadeCause.isEmpty()) shadeCause = hitObs.sourceName
                    } else if (hitParapet != null) {
                        shadedSamples++
                        if (shadeCause.isEmpty()) shadeCause = hitParapet.first
                    }
                }
                val obsShadeFrac = shadedSamples / samples.size.toDouble()
                val rowShadeFrac = if (rowIdx > 0) interRowShadeFraction else 0.0
                val totalShadeFrac = max(obsShadeFrac, rowShadeFrac).coerceIn(0.0, 1.0)
                if (shadeCause.isEmpty() && rowShadeFrac > 0.08) {
                    shadeCause = "Front Row"
                }

                val state = when {
                    totalShadeFrac >= 0.40 -> PanelShadeState.HEAVY
                    totalShadeFrac >= 0.12 -> PanelShadeState.PARTIAL
                    else -> PanelShadeState.CLEAR
                }

                if (input.autoExcludeHeavyShade && state == PanelShadeState.HEAVY) {
                    skippedHeavy++
                } else {
                    placed.add(
                        PlacedModuleRect(
                            row = rowIdx + 1,
                            col = colIdx + 1,
                            xM = mx0,
                            yM = my0,
                            widthM = modW,
                            depthM = modProjD,
                            shadeState = state,
                            shadeFraction = totalShadeFrac,
                            shadedBy = shadeCause
                        )
                    )
                    colIdx++
                }
                xCursor += modW + moduleGapX
            }
            yCursor += rowStep
            rowIdx++
        }

        val totalModules = placed.size
        val clearCount = placed.count { it.shadeState == PanelShadeState.CLEAR }
        val partialCount = placed.count { it.shadeState == PanelShadeState.PARTIAL }
        val heavyCount = placed.count { it.shadeState == PanelShadeState.HEAVY }
        val systemKwp = (totalModules * input.moduleWattWp) / 1000.0

        val avgShadeFrac = if (totalModules > 0) placed.map { it.shadeFraction }.average() else 0.0
        val instantShadeLossPct = (avgShadeFrac * 100.0).coerceIn(0.0, 95.0)
        // Daily yield accounts for ~80% base PR and weighted annual shading impact
        val effectiveShadeLossAnnual = (avgShadeFrac * 0.45).coerceIn(0.0, 0.55)
        val dailyYieldKwh = systemKwp * input.pshPerDay * 0.80 * (1.0 - effectiveShadeLossAnnual)
        val annualYieldMwh = (dailyYieldKwh * 365.0) / 1000.0

        // Wind uplift & RCC structural load check
        val panelAreaTotalM2 = totalModules * (input.moduleLengthM * input.moduleWidthM)
        val windPressurePa = 0.613 * input.windSpeedMs * input.windSpeedMs * 0.72 * (0.4 + 0.6 * sin(tiltRad))
        val windUpliftKn = (windPressurePa * panelAreaTotalM2) / 1000.0

        // Recommended ballast: counter wind uplift with 1.35 safety factor on no-drill RCC roofs
        val rawBallastKg = if (input.mountingType == RccMountingType.BALLAST && totalModules > 0) {
            val reqDownforceN = windUpliftKn * 1000.0 * 1.35
            val minPerModule = (reqDownforceN / 9.81 / totalModules - input.moduleWeightKg - input.mountingType.structureKgPerModule)
                .coerceAtLeast(18.0)
            totalModules * minPerModule
        } else 0.0

        val panelWeightKg = totalModules * input.moduleWeightKg
        val structureWeightKg = totalModules * input.mountingType.structureKgPerModule
        val totalDeadLoadKg = panelWeightKg + structureWeightKg + rawBallastKg

        // Distributed over the array's occupied RCC slab footprint (or gross roof if empty)
        val footprintAreaM2 = if (totalModules > 0) (totalModules * modW * usedPitch).coerceAtLeast(1.0) else grossArea
        val uniformKgPerM2 = totalDeadLoadKg / footprintAreaM2
        val uniformKnPerM2 = (uniformKgPerM2 * 9.81) / 1000.0
        val allowable = input.slabAllowableKnPerM2.coerceAtLeast(0.3)
        val structuralPass = uniformKnPerM2 <= allowable
        val structuralNote = if (structuralPass) {
            "Safe for RCC slab (${fmt2(uniformKnPerM2)} ≤ ${fmt2(allowable)} kN/m² allowable)."
        } else {
            "Exceeds RCC allowance (${fmt2(uniformKnPerM2)} > ${fmt2(allowable)} kN/m²). Reduce ballast, tilt, or verify rebar."
        }

        val activeRows = placed.map { it.row }.distinct().size
        val railMeters = totalModules * (modW * 2.0 + 0.12)
        val ballastBlocks = if (input.mountingType == RccMountingType.BALLAST) ceil(rawBallastKg / 18.0).toInt() else 0
        val anchorBolts = if (input.mountingType == RccMountingType.BALLAST) 0 else totalModules * 2 + activeRows * 4
        val suggestedInvKw = max(0.0, floor((systemKwp / 1.15) * 2.0) / 2.0)

        return RccLayoutResult(
            grossRoofAreaM2 = grossArea,
            usableRoofAreaM2 = usableArea,
            solarAngles = solarAngles,
            moduleFootprintW = modW,
            moduleFootprintD = modProjD,
            moduleProjectedHeightM = modHeightM,
            recommendedPitchM = recPitch,
            usedPitchM = usedPitch,
            clearRowGapM = clearGap,
            gcrPct = gcrPct,
            interRowShadowLenM = interRowShadowLen,
            placedModules = placed,
            shadows = shadows,
            clearCount = clearCount,
            partialShadeCount = partialCount,
            heavyShadeCount = heavyCount,
            skippedShadeCount = skippedHeavy,
            totalModules = totalModules,
            systemCapacityKwp = systemKwp,
            instantShadeLossPct = instantShadeLossPct,
            dailyYieldKwh = dailyYieldKwh,
            annualYieldMwh = annualYieldMwh,
            panelWeightKg = panelWeightKg,
            structureWeightKg = structureWeightKg,
            ballastWeightKg = rawBallastKg,
            totalDeadLoadKg = totalDeadLoadKg,
            uniformLoadKgPerM2 = uniformKgPerM2,
            uniformLoadKnPerM2 = uniformKnPerM2,
            windUpliftKn = windUpliftKn,
            structuralPass = structuralPass,
            structuralNote = structuralNote,
            rowCount = activeRows,
            bom = RccBomEstimate(
                moduleCount = totalModules,
                aluminiumRailMeters = railMeters,
                midClamps = max(0, (totalModules - activeRows) * 2),
                endClamps = activeRows * 4,
                ballastBlocks = ballastBlocks,
                ballastWeightKg = rawBallastKg,
                anchorBolts = anchorBolts,
                suggestedInverterKw = suggestedInvKw
            )
        )
    }

    /**
     * Evaluates average daytime shading loss (%) for each calendar month (Jan–Dec)
     * across representative hours [9:00, 10:30, 12:00, 13:30, 15:00].
     */
    fun computeMonthlyShadeProfile(input: RccLayoutInput): List<MonthlyShadePoint> {
        val months = listOf(
            Triple(0, "Jan", 15),
            Triple(1, "Feb", 46),
            Triple(2, "Mar", 74),
            Triple(3, "Apr", 105),
            Triple(4, "May", 135),
            Triple(5, "Jun", 166),
            Triple(6, "Jul", 196),
            Triple(7, "Aug", 227),
            Triple(8, "Sep", 258),
            Triple(9, "Oct", 288),
            Triple(10, "Nov", 319),
            Triple(11, "Dec", 349)
        )
        val sampleHours = listOf(9.0, 10.5, 12.0, 13.5, 15.0)
        val baseInput = input.copy(autoExcludeHeavyShade = false)
        return months.map { (idx, label, day) ->
            val middayElev = computeSolarAngles(input.latitudeDeg, day, 12.0).elevationDeg
            val results = sampleHours.map { h ->
                calculate(baseInput.copy(sunHour = h), overrideDayOfYear = day)
            }
            val avgLoss = results.map { it.instantShadeLossPct }.average().coerceIn(0.0, 95.0)
            val estYield = results.map { it.dailyYieldKwh }.average().coerceAtLeast(0.0)
            MonthlyShadePoint(
                monthIndex = idx,
                monthLabel = label,
                dayOfYear = day,
                avgShadeLossPct = avgLoss,
                estDailyYieldKwh = estYield,
                middayElevDeg = middayElev
            )
        }
    }

    private data class RectBounds(val minX: Double, val minY: Double, val maxX: Double, val maxY: Double)

    private fun convexHull(points: List<Pair<Double, Double>>): List<Pair<Double, Double>> {
        val sorted = points.distinct().sortedWith(compareBy({ it.first }, { it.second }))
        if (sorted.size <= 2) return sorted
        fun cross(o: Pair<Double, Double>, a: Pair<Double, Double>, b: Pair<Double, Double>): Double =
            (a.first - o.first) * (b.second - o.second) - (a.second - o.second) * (b.first - o.first)

        val lower = mutableListOf<Pair<Double, Double>>()
        for (p in sorted) {
            while (lower.size >= 2 && cross(lower[lower.size - 2], lower.last(), p) <= 0.0) {
                lower.removeAt(lower.lastIndex)
            }
            lower.add(p)
        }
        val upper = mutableListOf<Pair<Double, Double>>()
        for (p in sorted.asReversed()) {
            while (upper.size >= 2 && cross(upper[upper.size - 2], upper.last(), p) <= 0.0) {
                upper.removeAt(upper.lastIndex)
            }
            upper.add(p)
        }
        return lower.dropLast(1) + upper.dropLast(1)
    }

    private fun pointInPolygon(x: Double, y: Double, poly: List<Pair<Double, Double>>): Boolean {
        if (poly.size < 3) return false
        var inside = false
        var j = poly.lastIndex
        for (i in poly.indices) {
            val xi = poly[i].first
            val yi = poly[i].second
            val xj = poly[j].first
            val yj = poly[j].second
            val intersects = ((yi > y) != (yj > y)) &&
                (x < (xj - xi) * (y - yi) / ((yj - yi).takeIf { abs(it) > 1e-9 } ?: 1e-9) + xi)
            if (intersects) inside = !inside
            j = i
        }
        return inside
    }

    private fun fmt2(v: Double): String = String.format(java.util.Locale.US, "%.2f", v)
}
