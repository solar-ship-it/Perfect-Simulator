package com.example.ui.canvas

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.domain.model.*
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

data class SymbolRenderState(
    val isConducting: Boolean = false,
    val isTrippedOrFault: Boolean = false,
    val isSwitchClosed: Boolean = true,
    val ledIntensity: Float = 0f, // 0..1
    val rotorAngleDeg: Float = 0f,
    val logicStateHigh: Boolean? = null,
    val liveReadout: String? = null,
    val isSourceEnabled: Boolean = true
)

/**
 * Draws standardized IEC 60617 or ANSI/IEEE schematic symbols centered at (0,0) in grid units.
 */
object SchematicSymbolRenderer {

    fun DrawScope.drawComponentSymbol(
        spec: ComponentSpec,
        placed: PlacedComponent,
        gridPx: Float,
        standard: SymbolStandard,
        strokeColor: Color,
        accentColor: Color,
        faultColor: Color,
        activeColor: Color,
        renderState: SymbolRenderState,
        textMeasurer: TextMeasurer? = null
    ) {
        val strokeWidth = (2.1f).coerceAtLeast(gridPx * 0.085f)
        val isSourceOff = !renderState.isSourceEnabled
        val baseEffective = when {
            renderState.isTrippedOrFault -> faultColor
            placed.customColorArgb != null -> Color(placed.customColorArgb)
            else -> strokeColor
        }
        val effectiveColor = if (isSourceOff) baseEffective.copy(alpha = 0.42f) else baseEffective

        withTransform({
            rotate(placed.rotationDeg, pivot = Offset.Zero)
            scale(
                scaleX = if (placed.mirrorX) -1f else 1f,
                scaleY = if (placed.mirrorY) -1f else 1f,
                pivot = Offset.Zero
            )
        }) {
            val u = gridPx
            val stroke = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)

            // Draw terminal leads from pin positions toward body
            spec.pins.forEach { pin ->
                val px = pin.localX * u
                val py = pin.localY * u
                val leadTargetX = when {
                    pin.localX <= -1.5f -> -0.9f * u
                    pin.localX >= 1.5f -> 0.9f * u
                    else -> px
                }
                val leadTargetY = when {
                    pin.localY <= -1.5f -> -0.9f * u
                    pin.localY >= 1.5f -> 0.9f * u
                    else -> py
                }
                if (spec.symbolShape != SymbolShape.JUNCTION && spec.symbolShape != SymbolShape.WIRE_LABEL) {
                    drawLine(effectiveColor, Offset(px, py), Offset(leadTargetX, leadTargetY), strokeWidth)
                    if ((spec.symbolShape == SymbolShape.THREE_PHASE_SOURCE || spec.typeId == "gen_sync") &&
                        kotlin.math.abs(pin.localX) >= 1.5f && kotlin.math.abs(pin.localY) >= 0.8f
                    ) {
                        val rimX = if (pin.localX > 0f) 0.64f * u else -0.64f * u
                        val rimY = if (pin.localY > 0f) 0.64f * u else -0.64f * u
                        drawLine(effectiveColor, Offset(leadTargetX, leadTargetY), Offset(rimX, rimY), strokeWidth)
                    }
                }
            }

            when (spec.symbolShape) {
                SymbolShape.RESISTOR, SymbolShape.VAR_RESISTOR, SymbolShape.THERMISTOR_LDR, SymbolShape.MOV -> {
                    if (standard == SymbolStandard.IEC) {
                        drawRect(
                            color = effectiveColor,
                            topLeft = Offset(-0.9f * u, -0.35f * u),
                            size = Size(1.8f * u, 0.7f * u),
                            style = stroke
                        )
                    } else {
                        val path = Path().apply {
                            moveTo(-0.9f * u, 0f)
                            lineTo(-0.7f * u, -0.36f * u)
                            lineTo(-0.42f * u, 0.36f * u)
                            lineTo(-0.14f * u, -0.36f * u)
                            lineTo(0.14f * u, 0.36f * u)
                            lineTo(0.42f * u, -0.36f * u)
                            lineTo(0.7f * u, 0.36f * u)
                            lineTo(0.9f * u, 0f)
                        }
                        drawPath(path, effectiveColor, style = stroke)
                    }
                    if (spec.symbolShape == SymbolShape.VAR_RESISTOR || spec.symbolShape == SymbolShape.THERMISTOR_LDR) {
                        drawLine(accentColor, Offset(-0.7f * u, 0.65f * u), Offset(0.7f * u, -0.65f * u), strokeWidth)
                        drawLine(accentColor, Offset(0.7f * u, -0.65f * u), Offset(0.45f * u, -0.65f * u), strokeWidth)
                        drawLine(accentColor, Offset(0.7f * u, -0.65f * u), Offset(0.7f * u, -0.4f * u), strokeWidth)
                    }
                    if (spec.symbolShape == SymbolShape.MOV) {
                        drawLine(accentColor, Offset(-0.7f * u, -0.6f * u), Offset(0.7f * u, 0.6f * u), strokeWidth)
                    }
                }

                SymbolShape.POTENTIOMETER -> {
                    drawRect(effectiveColor, Offset(-0.9f * u, -0.32f * u), Size(1.8f * u, 0.64f * u), style = stroke)
                    val wiperRatio = (placed.getParam("wiperPos", 50.0) / 100.0).toFloat().coerceIn(0.05f, 0.95f)
                    val wx = (-0.8f + wiperRatio * 1.6f) * u
                    drawLine(accentColor, Offset(0f, -1.0f * u), Offset(wx, -0.32f * u), strokeWidth)
                    drawCircle(accentColor, radius = strokeWidth * 1.4f, center = Offset(wx, -0.35f * u))
                }

                SymbolShape.CAPACITOR, SymbolShape.POLARIZED_CAP -> {
                    drawLine(effectiveColor, Offset(-0.9f * u, 0f), Offset(-0.18f * u, 0f), strokeWidth)
                    drawLine(effectiveColor, Offset(0.18f * u, 0f), Offset(0.9f * u, 0f), strokeWidth)
                    drawLine(effectiveColor, Offset(-0.18f * u, -0.65f * u), Offset(-0.18f * u, 0.65f * u), strokeWidth * 1.3f)
                    if (spec.symbolShape == SymbolShape.POLARIZED_CAP) {
                        val arcPath = Path().apply {
                            moveTo(0.32f * u, -0.65f * u)
                            quadraticTo(0.06f * u, 0f, 0.32f * u, 0.65f * u)
                        }
                        drawPath(arcPath, effectiveColor, style = stroke)
                        // Plus sign on left
                        drawLine(accentColor, Offset(-0.65f * u, -0.45f * u), Offset(-0.45f * u, -0.45f * u), strokeWidth * 0.8f)
                        drawLine(accentColor, Offset(-0.55f * u, -0.55f * u), Offset(-0.55f * u, -0.35f * u), strokeWidth * 0.8f)
                    } else {
                        drawLine(effectiveColor, Offset(0.18f * u, -0.65f * u), Offset(0.18f * u, 0.65f * u), strokeWidth * 1.3f)
                    }
                }

                SymbolShape.INDUCTOR -> {
                    val path = Path().apply {
                        moveTo(-0.9f * u, 0f)
                        for (i in 0 until 4) {
                            val startX = (-0.9f + i * 0.45f) * u
                            val midX = startX + 0.225f * u
                            val endX = startX + 0.45f * u
                            quadraticTo(midX, -0.65f * u, endX, 0f)
                        }
                    }
                    drawPath(path, effectiveColor, style = stroke)
                }

                SymbolShape.TRANSFORMER, SymbolShape.AUTOTRANSFORMER -> {
                    // Primary coils on left, core bars in center, secondary coils on right
                    for (i in 0 until 3) {
                        val cy = (-0.6f + i * 0.6f) * u
                        drawArc(effectiveColor, -90f, 180f, false, Offset(-0.85f * u, cy - 0.3f * u), Size(0.55f * u, 0.6f * u), style = stroke)
                        drawArc(effectiveColor, 90f, 180f, false, Offset(0.3f * u, cy - 0.3f * u), Size(0.55f * u, 0.6f * u), style = stroke)
                    }
                    drawLine(accentColor, Offset(-0.1f * u, -0.8f * u), Offset(-0.1f * u, 0.8f * u), strokeWidth)
                    drawLine(accentColor, Offset(0.1f * u, -0.8f * u), Offset(0.1f * u, 0.8f * u), strokeWidth)
                }

                SymbolShape.FUSE -> {
                    drawRect(effectiveColor, Offset(-0.8f * u, -0.3f * u), Size(1.6f * u, 0.6f * u), style = stroke)
                    if (!renderState.isTrippedOrFault) {
                        drawLine(effectiveColor, Offset(-0.9f * u, 0f), Offset(0.9f * u, 0f), strokeWidth)
                    } else {
                        drawLine(faultColor, Offset(-0.9f * u, 0f), Offset(-0.25f * u, -0.15f * u), strokeWidth)
                        drawLine(faultColor, Offset(0.25f * u, 0.15f * u), Offset(0.9f * u, 0f), strokeWidth)
                    }
                }

                SymbolShape.SWITCH, SymbolShape.PUSH_BUTTON, SymbolShape.BREAKER, SymbolShape.PROTECTION_BREAKER -> {
                    if (spec.typeId == "switch_spdt" || spec.typeId == "ats_changeover") {
                        val isAts = spec.typeId == "ats_changeover"
                        val sel = placed.getParam("position", placed.getParam("sourceSelect", 0.0)) >= 0.5
                        val comPos = if (isAts) Offset(0.9f * u, 0f) else Offset(-0.9f * u, 0f)
                        val t1Pos = if (isAts) Offset(-0.9f * u, -1f * u) else Offset(0.9f * u, -1f * u)
                        val t2Pos = if (isAts) Offset(-0.9f * u, 1f * u) else Offset(0.9f * u, 1f * u)
                        if (isAts) {
                            drawRect(effectiveColor.copy(alpha = 0.45f), Offset(-0.6f * u, -0.75f * u), Size(1.2f * u, 1.5f * u), style = stroke)
                        }
                        drawCircle(effectiveColor, strokeWidth * 1.4f, comPos)
                        drawCircle(effectiveColor, strokeWidth * 1.4f, t1Pos)
                        drawCircle(effectiveColor, strokeWidth * 1.4f, t2Pos)
                        drawLine(activeColor, comPos, if (!sel) t1Pos else t2Pos, strokeWidth * 1.3f)
                    } else {
                        drawCircle(effectiveColor, strokeWidth * 1.4f, Offset(-0.8f * u, 0f))
                        drawCircle(effectiveColor, strokeWidth * 1.4f, Offset(0.8f * u, 0f))
                        val bladeColor = if (renderState.isTrippedOrFault) faultColor else if (renderState.isSwitchClosed) activeColor else effectiveColor
                        if (renderState.isSwitchClosed && !renderState.isTrippedOrFault) {
                            drawLine(bladeColor, Offset(-0.8f * u, 0f), Offset(0.8f * u, 0f), strokeWidth * 1.2f)
                        } else {
                            drawLine(bladeColor, Offset(-0.8f * u, 0f), Offset(0.65f * u, -0.65f * u), strokeWidth * 1.2f)
                        }
                        if (spec.symbolShape == SymbolShape.BREAKER || spec.symbolShape == SymbolShape.PROTECTION_BREAKER) {
                            drawRect(effectiveColor.copy(alpha = 0.5f), Offset(-0.5f * u, -0.75f * u), Size(1.0f * u, 1.1f * u), style = stroke)
                        }
                    }
                }

                SymbolShape.RELAY -> {
                    drawRect(effectiveColor, Offset(-0.9f * u, -0.9f * u), Size(1.8f * u, 1.8f * u), style = stroke)
                    // Coil on left
                    val coilColor = if (renderState.isConducting) activeColor else effectiveColor
                    drawRect(coilColor, Offset(-0.7f * u, -0.45f * u), Size(0.55f * u, 0.9f * u), style = stroke)
                    drawLine(coilColor, Offset(-0.7f * u, 0.45f * u), Offset(-0.15f * u, -0.45f * u), strokeWidth * 0.8f)
                    if (spec.typeId == "timer_relay") {
                        // Clock dial indicator for Timer Relay
                        drawCircle(accentColor, 0.25f * u, Offset(0.35f * u, -0.45f * u), style = stroke)
                        drawLine(accentColor, Offset(0.35f * u, -0.45f * u), Offset(0.35f * u, -0.6f * u), strokeWidth * 0.8f)
                        drawLine(accentColor, Offset(0.35f * u, -0.45f * u), Offset(0.48f * u, -0.45f * u), strokeWidth * 0.8f)
                    }
                    // Contact on right
                    val contactEnd = if (renderState.isConducting) Offset(0.7f * u, -0.45f * u) else Offset(0.4f * u, -0.1f * u)
                    drawLine(activeColor, Offset(0.7f * u, 0.45f * u), contactEnd, strokeWidth)
                }

                SymbolShape.GROUND, SymbolShape.EARTH, SymbolShape.NEUTRAL -> {
                    drawLine(effectiveColor, Offset(0f, -1f * u), Offset(0f, 0f), strokeWidth)
                    drawLine(effectiveColor, Offset(-0.65f * u, 0f), Offset(0.65f * u, 0f), strokeWidth * 1.2f)
                    drawLine(effectiveColor, Offset(-0.42f * u, 0.3f * u), Offset(0.42f * u, 0.3f * u), strokeWidth * 1.1f)
                    drawLine(effectiveColor, Offset(-0.18f * u, 0.6f * u), Offset(0.18f * u, 0.6f * u), strokeWidth)
                }

                SymbolShape.JUNCTION -> {
                    drawCircle(activeColor, radius = strokeWidth * 2.2f, center = Offset.Zero)
                }

                SymbolShape.TERMINAL_BLOCK -> {
                    drawRect(effectiveColor, Offset(-0.85f * u, -0.45f * u), Size(1.7f * u, 0.9f * u), style = stroke)
                    drawCircle(accentColor, strokeWidth * 1.6f, Offset(-0.4f * u, 0f), style = stroke)
                    drawCircle(accentColor, strokeWidth * 1.6f, Offset(0.4f * u, 0f), style = stroke)
                }

                SymbolShape.DC_SOURCE, SymbolShape.BATTERY -> {
                    drawCircle(effectiveColor, radius = 0.9f * u, center = Offset.Zero, style = stroke)
                    // + and - bars
                    drawLine(accentColor, Offset(-0.4f * u, -0.25f * u), Offset(0.4f * u, -0.25f * u), strokeWidth * 1.2f)
                    drawLine(effectiveColor, Offset(-0.22f * u, 0.25f * u), Offset(0.22f * u, 0.25f * u), strokeWidth * 1.6f)
                    drawLine(accentColor, Offset(-0.15f * u, -0.58f * u), Offset(0.15f * u, -0.58f * u), strokeWidth * 0.9f)
                    drawLine(accentColor, Offset(0f, -0.73f * u), Offset(0f, -0.43f * u), strokeWidth * 0.9f)
                }

                SymbolShape.THREE_PHASE_SOURCE -> {
                    drawCircle(effectiveColor, radius = 0.9f * u, center = Offset.Zero, style = stroke)
                    if (textMeasurer != null) {
                        val badgeLayout = textMeasurer.measure(
                            text = "3φ",
                            style = TextStyle(
                                color = effectiveColor,
                                fontSize = (u * 0.40f).coerceIn(9f, 30f).toSp(),
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1
                        )
                        drawText(
                            badgeLayout,
                            topLeft = Offset(-badgeLayout.size.width / 2f, -0.58f * u)
                        )
                        val waveY = 0.28f * u
                        val wavePath = Path().apply {
                            moveTo(-0.48f * u, waveY)
                            cubicTo(-0.26f * u, waveY - 0.36f * u, -0.04f * u, waveY - 0.36f * u, 0f, waveY)
                            cubicTo(0.04f * u, waveY + 0.36f * u, 0.26f * u, waveY + 0.36f * u, 0.48f * u, waveY)
                        }
                        drawPath(wavePath, accentColor, style = stroke)
                    } else {
                        val wavePath = Path().apply {
                            moveTo(-0.55f * u, 0f)
                            cubicTo(-0.3f * u, -0.55f * u, -0.05f * u, -0.55f * u, 0f, 0f)
                            cubicTo(0.05f * u, 0.55f * u, 0.3f * u, 0.55f * u, 0.55f * u, 0f)
                        }
                        drawPath(wavePath, accentColor, style = stroke)
                    }
                }

                SymbolShape.AC_SOURCE, SymbolShape.WAVE_GEN, SymbolShape.OSCILLATOR -> {
                    drawCircle(effectiveColor, radius = 0.9f * u, center = Offset.Zero, style = stroke)
                    val wavePath = Path().apply {
                        moveTo(-0.55f * u, 0f)
                        cubicTo(-0.3f * u, -0.55f * u, -0.05f * u, -0.55f * u, 0f, 0f)
                        cubicTo(0.05f * u, 0.55f * u, 0.3f * u, 0.55f * u, 0.55f * u, 0f)
                    }
                    drawPath(wavePath, accentColor, style = stroke)
                }

                SymbolShape.CURRENT_SOURCE -> {
                    drawCircle(effectiveColor, radius = 0.9f * u, center = Offset.Zero, style = stroke)
                    drawLine(accentColor, Offset(0f, 0.5f * u), Offset(0f, -0.5f * u), strokeWidth)
                    drawLine(accentColor, Offset(0f, -0.5f * u), Offset(-0.25f * u, -0.2f * u), strokeWidth)
                    drawLine(accentColor, Offset(0f, -0.5f * u), Offset(0.25f * u, -0.2f * u), strokeWidth)
                }

                SymbolShape.CONTROLLED_SOURCE -> {
                    val diamond = Path().apply {
                        moveTo(0f, -0.95f * u)
                        lineTo(0.95f * u, 0f)
                        lineTo(0f, 0.95f * u)
                        lineTo(-0.95f * u, 0f)
                        close()
                    }
                    drawPath(diamond, effectiveColor, style = stroke)
                    drawCircle(accentColor, strokeWidth * 1.5f, Offset.Zero)
                }

                SymbolShape.SOLAR_PV -> {
                    drawRect(effectiveColor, Offset(-0.9f * u, -0.8f * u), Size(1.8f * u, 1.6f * u), style = stroke)
                    drawLine(accentColor, Offset(-0.9f * u, 0f), Offset(0.9f * u, 0f), strokeWidth * 0.8f)
                    drawLine(accentColor, Offset(0f, -0.8f * u), Offset(0f, 0.8f * u), strokeWidth * 0.8f)
                    drawLine(Color(0xFFFACC15), Offset(-1.2f * u, -1.1f * u), Offset(-0.7f * u, -0.6f * u), strokeWidth)
                    drawLine(Color(0xFFFACC15), Offset(-0.7f * u, -1.25f * u), Offset(-0.25f * u, -0.8f * u), strokeWidth)
                }

                SymbolShape.DIODE, SymbolShape.ZENER, SymbolShape.SCHOTTKY, SymbolShape.LED, SymbolShape.PHOTODIODE, SymbolShape.DIAC -> {
                    val diodeColor = if (renderState.isConducting) activeColor else effectiveColor
                    if (spec.symbolShape == SymbolShape.LED && renderState.ledIntensity > 0.05f) {
                        val glowColor = when (placed.getStringParam("color", "Green")) {
                            "Red" -> Color(0xFFFF3B5C)
                            "Blue" -> Color(0xFF38BDF8)
                            "Amber" -> Color(0xFFFBBF24)
                            "White" -> Color(0xFFF8FAFC)
                            else -> Color(0xFF34D399)
                        }
                        drawCircle(glowColor.copy(alpha = (0.25f + 0.55f * renderState.ledIntensity).coerceIn(0f, 0.85f)), radius = 1.05f * u, center = Offset.Zero)
                    }
                    val tri = Path().apply {
                        moveTo(-0.45f * u, -0.5f * u)
                        lineTo(0.45f * u, 0f)
                        lineTo(-0.45f * u, 0.5f * u)
                        close()
                    }
                    drawPath(tri, diodeColor, style = stroke)
                    drawLine(diodeColor, Offset(0.45f * u, -0.55f * u), Offset(0.45f * u, 0.55f * u), strokeWidth * 1.2f)
                    if (spec.symbolShape == SymbolShape.ZENER) {
                        drawLine(diodeColor, Offset(0.45f * u, -0.55f * u), Offset(0.7f * u, -0.7f * u), strokeWidth)
                        drawLine(diodeColor, Offset(0.45f * u, 0.55f * u), Offset(0.2f * u, 0.7f * u), strokeWidth)
                    } else if (spec.symbolShape == SymbolShape.SCHOTTKY) {
                        drawLine(diodeColor, Offset(0.45f * u, -0.55f * u), Offset(0.68f * u, -0.55f * u), strokeWidth)
                        drawLine(diodeColor, Offset(0.68f * u, -0.55f * u), Offset(0.68f * u, -0.35f * u), strokeWidth)
                        drawLine(diodeColor, Offset(0.45f * u, 0.55f * u), Offset(0.22f * u, 0.55f * u), strokeWidth)
                        drawLine(diodeColor, Offset(0.22f * u, 0.55f * u), Offset(0.22f * u, 0.35f * u), strokeWidth)
                    } else if (spec.symbolShape == SymbolShape.LED) {
                        drawLine(accentColor, Offset(0.1f * u, -0.7f * u), Offset(0.55f * u, -1.1f * u), strokeWidth * 0.9f)
                        drawLine(accentColor, Offset(0.45f * u, -0.6f * u), Offset(0.9f * u, -1.0f * u), strokeWidth * 0.9f)
                    }
                }

                SymbolShape.SCR, SymbolShape.TRIAC -> {
                    val thyColor = if (renderState.isConducting) activeColor else effectiveColor
                    val tri = Path().apply {
                        moveTo(-0.45f * u, -0.45f * u)
                        lineTo(0.45f * u, 0f)
                        lineTo(-0.45f * u, 0.45f * u)
                        close()
                    }
                    drawPath(tri, thyColor, style = stroke)
                    drawLine(thyColor, Offset(0.45f * u, -0.5f * u), Offset(0.45f * u, 0.5f * u), strokeWidth)
                    drawLine(accentColor, Offset(0f, 1.0f * u), Offset(0.35f * u, 0.2f * u), strokeWidth)
                }

                SymbolShape.BRIDGE_RECTIFIER -> {
                    val diamond = Path().apply {
                        moveTo(0f, -0.95f * u)
                        lineTo(0.95f * u, 0f)
                        lineTo(0f, 0.95f * u)
                        lineTo(-0.95f * u, 0f)
                        close()
                    }
                    drawPath(diamond, effectiveColor, style = stroke)
                    drawLine(accentColor, Offset(-0.35f * u, 0f), Offset(0.35f * u, 0f), strokeWidth)
                }

                SymbolShape.BJT_NPN, SymbolShape.BJT_PNP -> {
                    val trColor = if (renderState.isConducting) activeColor else effectiveColor
                    drawCircle(trColor.copy(alpha = 0.55f), 0.92f * u, Offset.Zero, style = stroke)
                    drawLine(trColor, Offset(-0.35f * u, -0.55f * u), Offset(-0.35f * u, 0.55f * u), strokeWidth * 1.4f)
                    drawLine(trColor, Offset(-0.9f * u, 0f), Offset(-0.35f * u, 0f), strokeWidth)
                    drawLine(trColor, Offset(-0.35f * u, -0.25f * u), Offset(0.85f * u, -0.9f * u), strokeWidth)
                    drawLine(trColor, Offset(-0.35f * u, 0.25f * u), Offset(0.85f * u, 0.9f * u), strokeWidth)
                    drawCircle(accentColor, strokeWidth * 1.3f, Offset(0.45f * u, 0.62f * u))
                }

                SymbolShape.MOSFET_N, SymbolShape.MOSFET_P, SymbolShape.IGBT, SymbolShape.JFET -> {
                    val fetColor = if (renderState.isConducting) activeColor else effectiveColor
                    drawCircle(fetColor.copy(alpha = 0.55f), 0.92f * u, Offset.Zero, style = stroke)
                    // Insulated gate bar
                    drawLine(fetColor, Offset(-0.45f * u, -0.55f * u), Offset(-0.45f * u, 0.55f * u), strokeWidth * 1.2f)
                    drawLine(fetColor, Offset(-0.9f * u, 0.45f * u), Offset(-0.45f * u, 0.45f * u), strokeWidth)
                    // Broken channel segments
                    for (seg in listOf(-0.5f, 0f, 0.5f)) {
                        drawLine(fetColor, Offset(-0.22f * u, (seg - 0.14f) * u), Offset(-0.22f * u, (seg + 0.14f) * u), strokeWidth * 1.3f)
                    }
                    drawLine(fetColor, Offset(-0.22f * u, -0.5f * u), Offset(0.85f * u, -0.9f * u), strokeWidth)
                    drawLine(fetColor, Offset(-0.22f * u, 0.5f * u), Offset(0.85f * u, 0.9f * u), strokeWidth)
                    drawLine(accentColor, Offset(-0.22f * u, 0f), Offset(0.55f * u, 0f), strokeWidth)
                }

                SymbolShape.OPAMP, SymbolShape.COMPARATOR -> {
                    val tri = Path().apply {
                        moveTo(-0.9f * u, -0.95f * u)
                        lineTo(0.95f * u, 0f)
                        lineTo(-0.9f * u, 0.95f * u)
                        close()
                    }
                    drawPath(tri, effectiveColor, style = stroke)
                    // + and - signs
                    drawLine(accentColor, Offset(-0.7f * u, -0.45f * u), Offset(-0.42f * u, -0.45f * u), strokeWidth * 0.9f)
                    drawLine(accentColor, Offset(-0.56f * u, -0.59f * u), Offset(-0.56f * u, -0.31f * u), strokeWidth * 0.9f)
                    drawLine(effectiveColor, Offset(-0.7f * u, 0.45f * u), Offset(-0.42f * u, 0.45f * u), strokeWidth * 0.9f)
                }

                SymbolShape.GATE_AND, SymbolShape.GATE_NAND -> {
                    val path = Path().apply {
                        moveTo(-0.85f * u, -0.75f * u)
                        lineTo(0f, -0.75f * u)
                        cubicTo(0.85f * u, -0.75f * u, 0.85f * u, 0.75f * u, 0f, 0.75f * u)
                        lineTo(-0.85f * u, 0.75f * u)
                        close()
                    }
                    val gateColor = if (renderState.logicStateHigh == true) activeColor else effectiveColor
                    drawPath(path, gateColor, style = stroke)
                    if (spec.symbolShape == SymbolShape.GATE_NAND) {
                        drawCircle(gateColor, 0.16f * u, Offset(0.82f * u, 0f), style = stroke)
                    }
                }

                SymbolShape.GATE_OR, SymbolShape.GATE_NOR, SymbolShape.GATE_XOR, SymbolShape.GATE_XNOR -> {
                    val gateColor = if (renderState.logicStateHigh == true) activeColor else effectiveColor
                    val path = Path().apply {
                        moveTo(-0.85f * u, -0.75f * u)
                        quadraticTo(-0.3f * u, 0f, -0.85f * u, 0.75f * u)
                        quadraticTo(0.35f * u, 0.75f * u, 0.85f * u, 0f)
                        quadraticTo(0.35f * u, -0.75f * u, -0.85f * u, -0.75f * u)
                    }
                    drawPath(path, gateColor, style = stroke)
                    if (spec.symbolShape == SymbolShape.GATE_XOR || spec.symbolShape == SymbolShape.GATE_XNOR) {
                        val arc = Path().apply {
                            moveTo(-1.05f * u, -0.75f * u)
                            quadraticTo(-0.5f * u, 0f, -1.05f * u, 0.75f * u)
                        }
                        drawPath(arc, accentColor, style = stroke)
                    }
                    if (spec.symbolShape == SymbolShape.GATE_NOR || spec.symbolShape == SymbolShape.GATE_XNOR) {
                        drawCircle(gateColor, 0.16f * u, Offset(0.95f * u, 0f), style = stroke)
                    }
                }

                SymbolShape.GATE_NOT, SymbolShape.BUFFER -> {
                    val gateColor = if (renderState.logicStateHigh == true) activeColor else effectiveColor
                    val tri = Path().apply {
                        moveTo(-0.75f * u, -0.65f * u)
                        lineTo(0.65f * u, 0f)
                        lineTo(-0.75f * u, 0.65f * u)
                        close()
                    }
                    drawPath(tri, gateColor, style = stroke)
                    if (spec.symbolShape == SymbolShape.GATE_NOT) {
                        drawCircle(gateColor, 0.16f * u, Offset(0.82f * u, 0f), style = stroke)
                    }
                }

                SymbolShape.MOTOR_AC, SymbolShape.MOTOR_DC, SymbolShape.GENERATOR, SymbolShape.WIND_TURBINE -> {
                    drawCircle(effectiveColor, 0.95f * u, Offset.Zero, style = stroke)
                    val rotorRad = renderState.rotorAngleDeg * PI / 180.0
                    val rx = (cos(rotorRad) * 0.65f * u).toFloat()
                    val ry = (sin(rotorRad) * 0.65f * u).toFloat()
                    val rotorColor = if (renderState.isConducting) activeColor else accentColor
                    drawLine(rotorColor, Offset(-rx, -ry), Offset(rx, ry), strokeWidth * 1.2f)
                    drawLine(rotorColor, Offset(ry, -rx), Offset(-ry, rx), strokeWidth * 1.2f)
                    drawCircle(rotorColor, 0.25f * u, Offset.Zero)
                }

                SymbolShape.WIRE_LABEL, SymbolShape.OFF_PAGE_CONN -> {
                    val tagPath = Path().apply {
                        moveTo(-0.95f * u, 0f)
                        lineTo(-0.4f * u, -0.45f * u)
                        lineTo(0.95f * u, -0.45f * u)
                        lineTo(0.95f * u, 0.45f * u)
                        lineTo(-0.4f * u, 0.45f * u)
                        close()
                    }
                    drawPath(tagPath, accentColor, style = stroke)
                }

                else -> {
                    // IC / Converter / Instrument / Protection / Digital Block representation
                    drawRoundRect(
                        color = effectiveColor,
                        topLeft = Offset(-0.95f * u, -0.85f * u),
                        size = Size(1.9f * u, 1.7f * u),
                        cornerRadius = CornerRadius(0.2f * u, 0.2f * u),
                        style = stroke
                    )
                    // Internal symbol glyph hint
                    when (spec.symbolShape) {
                        SymbolShape.OSCILLOSCOPE, SymbolShape.SPECTRUM_ANALYZER, SymbolShape.LOGIC_ANALYZER -> {
                            val scopePath = Path().apply {
                                moveTo(-0.65f * u, 0.2f * u)
                                lineTo(-0.35f * u, -0.35f * u)
                                lineTo(0f, 0.35f * u)
                                lineTo(0.35f * u, -0.35f * u)
                                lineTo(0.65f * u, 0.1f * u)
                            }
                            drawPath(scopePath, activeColor, style = stroke)
                        }
                        SymbolShape.CONVERTER_DCDC, SymbolShape.CONVERTER_INVERTER, SymbolShape.CONVERTER_RECTIFIER, SymbolShape.VFD_CONTROLLER -> {
                            drawLine(accentColor.copy(alpha = 0.28f), Offset(-0.6f * u, 0.5f * u), Offset(0.6f * u, -0.5f * u), strokeWidth)
                        }
                        SymbolShape.CLOCK_GEN -> {
                            val clk = Path().apply {
                                moveTo(-0.6f * u, 0.3f * u)
                                lineTo(-0.3f * u, 0.3f * u)
                                lineTo(-0.3f * u, -0.3f * u)
                                lineTo(0.15f * u, -0.3f * u)
                                lineTo(0.15f * u, 0.3f * u)
                                lineTo(0.55f * u, 0.3f * u)
                            }
                            drawPath(clk, activeColor, style = stroke)
                        }
                        SymbolShape.BESS_CONTAINER -> {
                            // Container ribbing + battery cells + HVDC header
                            drawLine(accentColor.copy(alpha = 0.45f), Offset(-0.55f * u, -0.8f * u), Offset(-0.55f * u, 0.8f * u), strokeWidth * 0.7f)
                            drawLine(accentColor.copy(alpha = 0.45f), Offset(0.55f * u, -0.8f * u), Offset(0.55f * u, 0.8f * u), strokeWidth * 0.7f)
                            drawLine(activeColor, Offset(-0.32f * u, -0.25f * u), Offset(0.32f * u, -0.25f * u), strokeWidth * 1.2f)
                            drawLine(effectiveColor, Offset(-0.18f * u, 0.15f * u), Offset(0.18f * u, 0.15f * u), strokeWidth * 1.5f)
                        }
                        SymbolShape.BESS_CABINET -> {
                            // Modular rack shelves inside cabinet
                            for (ry in listOf(-0.45f, 0f, 0.45f)) {
                                drawRect(accentColor.copy(alpha = 0.75f), Offset(-0.65f * u, (ry - 0.15f) * u), Size(1.3f * u, 0.28f * u), style = Stroke(width = strokeWidth * 0.7f))
                            }
                        }
                        SymbolShape.BBT_TRUNKING -> {
                            // Outer protective metal duct + insulated Cu/Al heavy bars inside
                            val isAl = placed.getStringParam("conductor", "Copper (Cu)").startsWith("Aluminum")
                            val barColor = if (isAl) Color(0xFF94A3B8) else Color(0xFFF59E0B)
                            drawRect(effectiveColor.copy(alpha = 0.25f), Offset(-0.95f * u, -0.58f * u), Size(1.9f * u, 1.16f * u))
                            for (by in listOf(-0.28f, 0f, 0.28f)) {
                                drawLine(barColor, Offset(-0.9f * u, by * u), Offset(0.9f * u, by * u), strokeWidth * 1.4f)
                            }
                            // Tap-off saddle clamp notch
                            drawRect(accentColor, Offset(-0.22f * u, 0.55f * u), Size(0.44f * u, 0.30f * u), style = stroke)
                        }
                        SymbolShape.BBT_TAPOFF -> {
                            // Clamp jaws on bus side + internal switch/breaker blade
                            val bladeColor = if (renderState.isTrippedOrFault) faultColor else if (renderState.isSwitchClosed) activeColor else effectiveColor
                            drawLine(accentColor, Offset(-0.95f * u, -0.35f * u), Offset(-0.65f * u, -0.35f * u), strokeWidth * 1.3f)
                            drawLine(accentColor, Offset(-0.95f * u, 0.35f * u), Offset(-0.65f * u, 0.35f * u), strokeWidth * 1.3f)
                            drawCircle(effectiveColor, strokeWidth * 1.2f, Offset(-0.5f * u, 0.25f * u))
                            drawCircle(effectiveColor, strokeWidth * 1.2f, Offset(0.55f * u, 0.25f * u))
                            if (renderState.isSwitchClosed && !renderState.isTrippedOrFault) {
                                drawLine(bladeColor, Offset(-0.5f * u, 0.25f * u), Offset(0.55f * u, 0.25f * u), strokeWidth * 1.25f)
                            } else {
                                drawLine(bladeColor, Offset(-0.5f * u, 0.25f * u), Offset(0.45f * u, -0.35f * u), strokeWidth * 1.25f)
                            }
                        }
                        SymbolShape.BBT_FEEDER -> {
                            // End-feed cable lugs -> enclosed busbars
                            val isAl = placed.getStringParam("conductor", "Copper (Cu)").startsWith("Aluminum")
                            val barColor = if (isAl) Color(0xFF94A3B8) else Color(0xFFF59E0B)
                            drawCircle(accentColor, strokeWidth * 1.5f, Offset(-0.65f * u, -0.35f * u), style = stroke)
                            drawCircle(accentColor, strokeWidth * 1.5f, Offset(-0.65f * u, 0.35f * u), style = stroke)
                            drawLine(barColor, Offset(-0.35f * u, -0.25f * u), Offset(0.95f * u, -0.25f * u), strokeWidth * 1.3f)
                            drawLine(barColor, Offset(-0.35f * u, 0.25f * u), Offset(0.95f * u, 0.25f * u), strokeWidth * 1.3f)
                        }
                        SymbolShape.BUSBAR -> {
                            val barColor = if (renderState.isSwitchClosed) Color(0xFFF59E0B) else Color(0xFFF59E0B).copy(alpha = 0.40f)
                            if (renderState.isSwitchClosed) {
                                drawLine(barColor, Offset(-0.85f * u, -0.52f * u), Offset(0.85f * u, -0.52f * u), strokeWidth * 1.4f)
                                drawLine(barColor, Offset(-0.85f * u, 0.52f * u), Offset(0.85f * u, 0.52f * u), strokeWidth * 1.4f)
                            } else {
                                drawLine(barColor, Offset(-0.85f * u, -0.52f * u), Offset(-0.2f * u, -0.52f * u), strokeWidth * 1.3f)
                                drawLine(barColor, Offset(0.2f * u, -0.52f * u), Offset(0.85f * u, -0.52f * u), strokeWidth * 1.3f)
                                drawLine(barColor, Offset(-0.85f * u, 0.52f * u), Offset(-0.2f * u, 0.52f * u), strokeWidth * 1.3f)
                                drawLine(barColor, Offset(0.2f * u, 0.52f * u), Offset(0.85f * u, 0.52f * u), strokeWidth * 1.3f)
                                drawLine(faultColor, Offset(-0.25f * u, -0.68f * u), Offset(0.25f * u, 0.68f * u), strokeWidth * 1.1f)
                            }
                        }
                        SymbolShape.SURGE_ARRESTER -> {
                            drawLine(accentColor, Offset(-0.6f * u, 0.45f * u), Offset(-0.15f * u, -0.15f * u), strokeWidth)
                            drawLine(accentColor, Offset(-0.15f * u, -0.15f * u), Offset(0.15f * u, 0.15f * u), strokeWidth)
                            drawLine(accentColor, Offset(0.15f * u, 0.15f * u), Offset(0.6f * u, -0.45f * u), strokeWidth)
                        }
                        else -> {
                            drawCircle(accentColor.copy(alpha = 0.7f), 0.22f * u, Offset.Zero, style = stroke)
                        }
                    }
                }
            }

            // Draw short tag inside IC blocks when textMeasurer is available
            if (textMeasurer != null && spec.symbolShape in setOf(
                    SymbolShape.TIMER_555, SymbolShape.REGULATOR, SymbolShape.FLIP_FLOP,
                    SymbolShape.MUX_DEMUX, SymbolShape.ADDER_ALU, SymbolShape.COUNTER_REG,
                    SymbolShape.MEMORY_MCU, SymbolShape.INSTRUMENT_METER, SymbolShape.ENERGY_METER,
                    SymbolShape.PROTECTION_RELAY, SymbolShape.STARTER, SymbolShape.FILTER_BLOCK,
                    SymbolShape.CONVERTER_DCDC, SymbolShape.CONVERTER_INVERTER, SymbolShape.CONVERTER_RECTIFIER,
                    SymbolShape.VFD_CONTROLLER, SymbolShape.BESS_CONTAINER, SymbolShape.BESS_CABINET,
                    SymbolShape.BBT_TRUNKING, SymbolShape.BBT_TAPOFF, SymbolShape.BBT_FEEDER,
                    SymbolShape.BUSBAR, SymbolShape.SURGE_ARRESTER
                )
            ) {
                val badge = spec.refPrefix.take(4)
                val targetPx = (u * if (badge.length >= 4) 0.24f else 0.30f).coerceIn(9f, 28f)
                val layout = textMeasurer.measure(
                    text = badge,
                    style = TextStyle(
                        color = accentColor,
                        fontSize = targetPx.toSp(),
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1
                )
                drawText(
                    layout,
                    topLeft = Offset(-layout.size.width / 2f, -layout.size.height / 2f)
                )
            }

            // Draw OFF disconnect indicator on disabled sources or open controllable blocks
            if (isSourceOff) {
                drawLine(
                    color = faultColor.copy(alpha = 0.88f),
                    start = Offset(-0.72f * u, 0.72f * u),
                    end = Offset(0.72f * u, -0.72f * u),
                    strokeWidth = strokeWidth * 1.25f,
                    cap = StrokeCap.Round
                )
            } else if (!renderState.isSwitchClosed && spec.symbolShape in setOf(
                    SymbolShape.STARTER, SymbolShape.PROTECTION_RELAY, SymbolShape.BESS_CONTAINER, SymbolShape.BESS_CABINET
                )
            ) {
                drawLine(
                    color = faultColor.copy(alpha = 0.85f),
                    start = Offset(-0.78f * u, 0.78f * u),
                    end = Offset(0.78f * u, -0.78f * u),
                    strokeWidth = strokeWidth * 1.15f,
                    cap = StrokeCap.Round
                )
            }
        }
    }
}

enum class TerminalPhaseKind {
    L1,
    L2,
    L3,
    NEUTRAL,
    OTHER
}

object TerminalMarkings {
    fun isPowerSourceForMarking(comp: PlacedComponent): Boolean {
        return when (comp.typeId) {
            "three_phase_source",
            "gen_sync",
            "grid_connection",
            "diesel_generator",
            "alternator",
            "wind_turbine" -> true
            "ac_voltage" -> comp.getParam("amplitude", 12.0) >= 50.0
            else -> false
        }
    }

    fun resolveDisplayPinLabel(
        comp: PlacedComponent,
        spec: ComponentSpec,
        pin: PinDefinition,
        gridPx: Float,
        alwaysShowThresholdPx: Float = 24f
    ): String? {
        if (isPowerSourceForMarking(comp)) {
            return when (comp.typeId) {
                "three_phase_source", "gen_sync" -> when (pin.id) {
                    "l1" -> "L1"
                    "l2" -> "L2"
                    "l3" -> "L3"
                    "n" -> "N"
                    else -> pin.name
                }
                "grid_connection", "ac_voltage" -> when (pin.id) {
                    "pos" -> "L"
                    "neg" -> "N"
                    else -> pin.name
                }
                "diesel_generator", "alternator", "wind_turbine" -> when (pin.id) {
                    "out" -> "L"
                    "gnd" -> "N"
                    else -> pin.name
                }
                else -> pin.name
            }
        }
        if (gridPx < alwaysShowThresholdPx) return null
        val showSecondaryPins = spec.pins.size > 2 || comp.typeId in setOf(
            "bess_pcs", "bess_container", "bess_cabinet",
            "xfmr_1ph", "ct_sensor", "pt_sensor",
            "ongrid_inverter", "offgrid_inverter", "hybrid_inverter", "string_inverter",
            "solar_ongrid_3ph", "solar_offgrid_3ph", "solar_hybrid_3ph",
            "motor_3ph_ind", "motor_sync", "xfmr_3ph", "vfd_drive", "inverter_3ph",
            "ats_changeover", "dc_combiner_box", "opamp", "comparator"
        )
        return if (showSecondaryPins) pin.name else null
    }

    fun classifyPhase(label: String): TerminalPhaseKind {
        return when (label.uppercase()) {
            "L1", "L", "A", "U", "L1_BUS" -> TerminalPhaseKind.L1
            "L2", "B", "V" -> TerminalPhaseKind.L2
            "L3", "C", "W" -> TerminalPhaseKind.L3
            "N", "N/GND" -> TerminalPhaseKind.NEUTRAL
            else -> TerminalPhaseKind.OTHER
        }
    }
}

