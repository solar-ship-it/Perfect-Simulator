package com.example

import android.app.Application
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.core.app.ApplicationProvider
import com.example.data.settings.UserSettings
import com.example.data.storage.DiagramExportRenderer
import com.example.data.storage.DiagramExportStyle
import com.example.data.storage.ProjectSerialization
import com.example.data.storage.ReportExporter
import com.example.domain.model.CircuitProject
import com.example.domain.model.GridPoint
import com.example.domain.model.PlacedComponent
import com.example.domain.model.WireSegment
import com.example.domain.model.WireStyleRegistry
import com.example.ui.canvas.EditorToolMode
import com.example.ui.screens.DesignerScreen
import com.example.ui.screens.PropertiesInspectorPanel
import com.example.ui.theme.PerfectSimulatorTheme
import com.example.ui.viewmodel.SimulatorUiState
import com.example.ui.viewmodel.SimulatorViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WireColorAndLabelTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `wire style registry computes longest segment midpoint and swatch names`() {
        val poly = listOf(
            GridPoint(0f, 0f),
            GridPoint(1f, 0f),
            GridPoint(1f, 8f),
            GridPoint(2f, 8f)
        )
        val mid = WireStyleRegistry.longestSegmentMidpoint(poly)!!
        assertEquals(1f, mid.x, 0.01f)
        assertEquals(4f, mid.y, 0.01f)

        assertEquals("Auto", WireStyleRegistry.swatchNameFor(null))
        assertEquals("Red", WireStyleRegistry.swatchNameFor(0xFFEF4444))
        assertTrue(WireStyleRegistry.railPresets.any { it.label == "L1" && it.colorArgb == 0xFFEF4444 })
        assertTrue(WireStyleRegistry.railPresets.any { it.label == "+12V" && it.colorArgb == 0xFFF97316 })
    }

    @Test
    fun `viewmodel applies rail brush to new wires, propagates net styles, and preserves across serialization`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = SimulatorViewModel(app)

        val v1 = PlacedComponent("v1", "dc_voltage", "V1", x = 2f, y = 4f, numericParams = mapOf("voltage" to 12.0))
        val r1 = PlacedComponent("r1", "resistor", "R1", x = 8f, y = 4f, numericParams = mapOf("resistance" to 1000.0))
        val r2 = PlacedComponent("r2", "resistor", "R2", x = 14f, y = 4f, numericParams = mapOf("resistance" to 1000.0))
        val g1 = PlacedComponent("g1", "ground", "GND1", x = 8f, y = 10f)
        val w1 = WireSegment("w1", "v1", "pos", "r1", "p1")
        val w2 = WireSegment("w2", "r1", "p1", "r2", "p1")
        val w3 = WireSegment("w3", "r2", "p2", "g1", "gnd")

        val project = CircuitProject(
            id = "wire_rail_proj",
            name = "Multi-Rail Test",
            components = listOf(v1, r1, r2, g1),
            wires = listOf(w1, w2, w3)
        )
        vm.loadProject(project)

        // Single-wire update touches only w1
        vm.updateWireProperties("w1", "+12V_IN", 0xFFF97316, applyToConnectedNet = false)
        var wires = vm.uiState.value.activeProject.wires.associateBy { it.id }
        assertEquals("+12V_IN", wires["w1"]!!.netName)
        assertEquals(0xFFF97316, wires["w1"]!!.colorArgb)
        assertEquals("", wires["w2"]!!.netName)
        assertNull(wires["w2"]!!.colorArgb)

        // Propagate to connected net -> updates both w1 and w2 (shared node at r1.p1), leaves w3 unchanged
        vm.updateWireProperties("w1", "+12V_BUS", 0xFFEF4444, applyToConnectedNet = true)
        wires = vm.uiState.value.activeProject.wires.associateBy { it.id }
        assertEquals("+12V_BUS", wires["w1"]!!.netName)
        assertEquals(0xFFEF4444, wires["w1"]!!.colorArgb)
        assertEquals("+12V_BUS", wires["w2"]!!.netName)
        assertEquals(0xFFEF4444, wires["w2"]!!.colorArgb)
        assertEquals("", wires["w3"]!!.netName)
        assertNull(wires["w3"]!!.colorArgb)

        // New wires created with active wire brush inherit custom color and net label
        vm.setActiveWireStyle("GND_RET", 0xFF10B981)
        vm.onPinTapped("v1", "neg")
        vm.onPinTapped("g1", "gnd")
        val createdWire = vm.uiState.value.activeProject.wires.last()
        assertEquals("GND_RET", createdWire.netName)
        assertEquals(0xFF10B981, createdWire.colorArgb)

        // JSON serialization round-trip preserves wire colors & custom labels
        val json = ProjectSerialization.toJson(vm.uiState.value.activeProject)
        val restored = ProjectSerialization.fromJson(json)
        val restoredWire = restored.wires.first { it.id == "w1" }
        assertEquals("+12V_BUS", restoredWire.netName)
        assertEquals(0xFFEF4444, restoredWire.colorArgb)

        // Export PNG rendering works cleanly with colored & labeled multi-rail wires
        val bmp = ReportExporter.renderFullSchematicPngBitmap(restored, style = DiagramExportStyle.PRINT_LIGHT)
        assertEquals(2400, bmp.width)
        bmp.recycle()
    }

    @Test
    fun `properties inspector wire customizer edits label, swatch, preset, and apply-to-net`() {
        val v1 = PlacedComponent("v1", "dc_voltage", "V1", x = 2f, y = 4f)
        val r1 = PlacedComponent("r1", "resistor", "R1", x = 8f, y = 4f)
        val w1 = WireSegment("w1", "v1", "pos", "r1", "p1", colorArgb = null, netName = "")
        val proj = CircuitProject("p", "WireUI", components = listOf(v1, r1), wires = listOf(w1))

        var updatedId: String? = null
        var updatedLabel: String? = null
        var updatedColor: Long? = null
        var updatedApplyNet = false

        composeRule.setContent {
            PerfectSimulatorTheme {
                PropertiesInspectorPanel(
                    uiState = SimulatorUiState(activeProject = proj, selectedWireId = "w1"),
                    onUpdateComponent = { _, _, _, _, _, _, _ -> },
                    onUpdateWire = { id, net, col, applyNet ->
                        updatedId = id
                        updatedLabel = net
                        updatedColor = col
                        updatedApplyNet = applyNet
                    },
                    onRotate = {},
                    onMirror = {},
                    onDuplicate = {},
                    onDelete = {},
                    onSavePreset = {},
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        composeRule.waitForIdle()

        // Tap L1 rail preset then customize label and color swatch
        composeRule.onNodeWithTag("wire_rail_preset_l1").performScrollTo().performClick()
        composeRule.onNodeWithTag("wire_label_input").performScrollTo().performTextReplacement("BUS_12V")
        composeRule.onNodeWithTag("wire_color_swatch_purple").performScrollTo().performClick()
        composeRule.onNodeWithTag("wire_apply_net_switch").performScrollTo().performClick()
        composeRule.onNodeWithTag("wire_update_btn").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertEquals("w1", updatedId)
        assertEquals("BUS_12V", updatedLabel)
        assertEquals(0xFFA855F7, updatedColor)
        assertTrue(updatedApplyNet)
    }

    @Test
    fun `designer screen displays wire brush pill in wire mode and applies rail preset`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = SimulatorViewModel(app)
        vm.setToolMode(EditorToolMode.WIRE)

        composeRule.setContent {
            PerfectSimulatorTheme {
                val state = vm.uiState.collectAsStateWithLifecycle().value
                DesignerScreen(
                    viewModel = vm,
                    uiState = state,
                    settings = UserSettings(),
                    onNavigateToScope = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("wire_brush_pill").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("wire_brush_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("wire_rail_preset_l1").performScrollTo().performClick()
        composeRule.onNodeWithTag("wire_brush_dialog_apply").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("wire_brush_pill").assertTextContains("L1", substring = true)
        assertEquals("L1", vm.uiState.value.activeWireLabel)
        assertEquals(0xFFEF4444, vm.uiState.value.activeWireColorArgb)
    }
}
