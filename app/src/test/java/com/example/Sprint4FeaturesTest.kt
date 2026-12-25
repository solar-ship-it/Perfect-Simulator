package com.example

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.domain.registry.CircuitTemplates
import com.example.simulation.CircuitSimulationEngine
import com.example.simulation.SimulationConfig
import com.example.simulation.SimulationMode
import com.example.ui.screens.ProjectsScreen
import com.example.ui.theme.PerfectSimulatorTheme
import com.example.ui.viewmodel.SimulatorViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Sprint4FeaturesTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `op amp non-inverting amplifier has realistic thermal dissipation and no thermal warning`() {
        val project = CircuitTemplates.opampNonInvertingAmp()
        val result = CircuitSimulationEngine.simulate(
            project = project,
            config = SimulationConfig(mode = SimulationMode.TRANSIENT)
        )
        assertTrue("Simulation should converge", result.converged)

        val u1 = project.components.firstOrNull { it.refDes == "U1" || it.typeId == "opamp" }
        assertNotNull("Op-amp U1 should exist in template", u1)
        val u1Tel = result.telemetry[u1!!.instanceId]
        assertNotNull("Telemetry for U1 should exist", u1Tel)
        assertTrue(
            "Expected realistic op-amp dissipation < 0.5 W, got ${u1Tel!!.powerWatts} W",
            u1Tel.powerWatts < 0.5
        )
        assertTrue(
            "Expected projected steady-state temp < 125 C, got ${u1Tel.steadyStateTempC} C",
            u1Tel.steadyStateTempC < 125.0
        )
        assertFalse(
            "Unexpected thermal warning on U1: ${result.drcIssues}",
            result.drcIssues.any {
                it.title.contains("Thermal Limit Exceeded") || it.description.contains("Thermal Limit Exceeded")
            }
        )
    }

    @Test
    fun `marquee select copy paste preserves internal wires and group move supports undo`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = SimulatorViewModel(app)
        val rc = CircuitTemplates.rcLowPassFilter().copy(id = "rc_sprint4_test", isTemplate = false)
        vm.loadProject(rc)

        val minX = rc.components.minOf { it.x } - 0.5f
        val maxX = rc.components.maxOf { it.x } + 0.5f
        val minY = rc.components.minOf { it.y } - 0.5f
        val maxY = rc.components.maxOf { it.y } + 0.5f

        vm.selectComponentsInRect(minX, minY, maxX, maxY, additive = false)
        assertEquals(rc.components.size, vm.uiState.value.selectedComponentIds.size)

        val originalPositions = vm.uiState.value.activeProject.components.associate { it.instanceId to (it.x to it.y) }
        vm.recordUndoSnapshot()
        vm.moveSelectedBy(2f, 1f)
        vm.uiState.value.activeProject.components.forEach { c ->
            val (ox, oy) = originalPositions.getValue(c.instanceId)
            assertEquals(ox + 2f, c.x, 0.001f)
            assertEquals(oy + 1f, c.y, 0.001f)
        }

        vm.undo()
        vm.uiState.value.activeProject.components.forEach { c ->
            val (ox, oy) = originalPositions.getValue(c.instanceId)
            assertEquals(ox, c.x, 0.001f)
            assertEquals(oy, c.y, 0.001f)
        }

        // Re-select all, copy, and paste — internal wires must be remapped to the new IDs
        vm.selectComponentsInRect(minX, minY, maxX, maxY, additive = false)
        val origIds = vm.uiState.value.selectedComponentIds
        val origCompCount = vm.uiState.value.activeProject.components.size
        val origWireCount = vm.uiState.value.activeProject.wires.size

        vm.copySelected()
        assertEquals(origWireCount, vm.uiState.value.clipboardWires.size)

        vm.pasteClipboard(offsetX = 4f, offsetY = 4f)
        val after = vm.uiState.value.activeProject
        val pastedIds = vm.uiState.value.selectedComponentIds
        assertEquals(origCompCount * 2, after.components.size)
        assertEquals(origWireCount * 2, after.wires.size)
        assertTrue("Pasted IDs must be distinct from originals", pastedIds.none { it in origIds })

        val pastedWires = after.wires.drop(origWireCount)
        assertTrue(
            "All pasted internal wires must connect pasted component IDs",
            pastedWires.all { it.startComponentId in pastedIds && it.endComponentId in pastedIds }
        )

        // Toggle live node labels
        assertTrue(vm.uiState.value.showLiveNodeLabels)
        vm.toggleLiveNodeLabels()
        assertFalse(vm.uiState.value.showLiveNodeLabels)
        vm.toggleLiveNodeLabels()
        assertTrue(vm.uiState.value.showLiveNodeLabels)
    }

    @Test
    fun `projects screen supports folder move search empty state and quick duplicate`() {
        val projA = CircuitTemplates.rcLowPassFilter().copy(id = "p_alpha", name = "Audio Filter", folder = "Analog", isTemplate = false)
        val projB = CircuitTemplates.fullWaveBridgeRectifier().copy(id = "p_beta", name = "Bridge Supply", folder = "Power Lab", isTemplate = false)

        var duplicatedId: String? = null
        var movedTo: Pair<String, String>? = null

        composeRule.setContent {
            PerfectSimulatorTheme {
                ProjectsScreen(
                    activeProject = projA,
                    projects = listOf(projA, projB),
                    history = emptyList(),
                    onOpenProject = {},
                    onLoadTemplate = {},
                    onCreateNew = { _, _ -> },
                    onDuplicate = { duplicatedId = it.id },
                    onDelete = {},
                    onExportProject = {},
                    onImportJson = {},
                    onRenameActive = { _, _ -> },
                    onMoveProjectToFolder = { proj, folder -> movedTo = proj.id to folder }
                )
            }
        }
        composeRule.waitForIdle()

        // Quick duplicate
        composeRule.onNodeWithTag("project_duplicate_btn_p_alpha").performClick()
        assertEquals("p_alpha", duplicatedId)

        // Move to folder dialog
        composeRule.onNodeWithTag("project_folder_btn_p_alpha").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("RF").performClick()
        composeRule.onNodeWithTag("move_folder_confirm_btn").performClick()
        assertEquals("p_alpha" to "RF", movedTo)

        // Search returns empty state and Clear Filter restores list
        composeRule.onNodeWithTag("projects_search_input").performTextInput("zzznomatch")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("projects_empty_state").assertIsDisplayed()
        composeRule.onNodeWithTag("projects_clear_filter_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("project_card_p_alpha").assertIsDisplayed()
        composeRule.onNodeWithTag("project_card_p_beta").assertIsDisplayed()
    }
}
