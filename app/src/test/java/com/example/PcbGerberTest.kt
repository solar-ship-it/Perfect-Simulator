package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import com.example.domain.calculators.BoardFabConfig
import com.example.domain.calculators.GerberLayer
import com.example.domain.calculators.NetlistFormat
import com.example.domain.calculators.PcbGerberEngine
import com.example.domain.registry.CircuitTemplates
import com.example.ui.screens.CalculatorsScreen
import com.example.ui.theme.PerfectSimulatorTheme
import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PcbGerberTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `pcb gerber engine generates valid RS-274X layers, Excellon drill, netlists, and zip archive`() {
        val rcProject = CircuitTemplates.rcLowPassFilter()
        val pkg = PcbGerberEngine.generate(rcProject, BoardFabConfig())

        assertTrue(pkg.boardWidthMm >= 40.0)
        assertTrue(pkg.boardHeightMm >= 30.0)
        assertTrue(pkg.footprints.size >= 4)
        assertTrue(pkg.pads.size >= 6)
        assertTrue(pkg.traces.isNotEmpty())
        assertEquals(4, pkg.mountingHolesMm.size)

        val fCu = pkg.gerbers[GerberLayer.F_CU]!!
        assertTrue(fCu.contains("%FSLAX36Y36*%"))
        assertTrue(fCu.contains("%MOMM*%"))
        assertTrue(fCu.contains("%ADD10C,"))
        assertTrue(fCu.contains("%ADD11R,"))
        assertTrue(fCu.contains("D03*"))
        assertTrue(fCu.contains("M02*"))

        val edge = pkg.gerbers[GerberLayer.EDGE_CUTS]!!
        assertTrue(edge.contains("X0Y0D02*"))
        assertTrue(edge.contains("M02*"))

        val drill = pkg.gerbers[GerberLayer.DRILL]!!
        assertTrue(drill.contains("M48"))
        assertTrue(drill.contains("METRIC,TZ"))
        assertTrue(drill.contains("T1C0.900"))
        assertTrue(drill.contains("T2C3.200"))
        assertTrue(drill.contains("M30"))

        val kicad = pkg.netlists[NetlistFormat.KICAD]!!
        assertTrue(kicad.contains("(export (version \"D\")"))
        assertTrue(kicad.contains("(components"))
        assertTrue(kicad.contains("(nets"))

        val spice = pkg.netlists[NetlistFormat.SPICE]!!
        assertTrue(spice.contains(".title"))
        assertTrue(spice.contains(".op"))
        assertTrue(spice.contains(".end"))

        val ipc = pkg.netlists[NetlistFormat.IPC_D_356]!!
        assertTrue(ipc.contains("317"))
        assertTrue(ipc.contains("999"))

        // Verify ZIP bundle contents
        val zipBytes = PcbGerberEngine.bundleZipBytes(pkg)
        val entries = mutableListOf<String>()
        ZipInputStream(ByteArrayInputStream(zipBytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                entries.add(entry.name)
                entry = zis.nextEntry
            }
        }
        assertTrue(entries.any { it.endsWith(".gtl") })
        assertTrue(entries.any { it.endsWith(".gbl") })
        assertTrue(entries.any { it.endsWith(".gts") })
        assertTrue(entries.any { it.endsWith(".gto") })
        assertTrue(entries.any { it.endsWith(".gm1") })
        assertTrue(entries.any { it.endsWith(".drl") })
        assertTrue(entries.any { it.endsWith(".net") })
        assertTrue(entries.any { it.endsWith(".cir") })
        assertTrue(entries.any { it.endsWith(".ipc") })
        assertTrue(entries.contains("README_FAB.txt"))
    }

    @Test
    fun `pcb gerber tool opens from calculators grid and previews gerbers, netlists, and bom`() {
        composeRule.setContent {
            PerfectSimulatorTheme {
                CalculatorsScreen(
                    activeProject = CircuitTemplates.rcLowPassFilter()
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("calculators_grid").assertIsDisplayed()
        composeRule.onNodeWithTag("calculators_grid")
            .performScrollToNode(hasTestTag("calc_grid_card_pcb_gerber_lab"))
        composeRule.onNodeWithTag("calc_grid_card_pcb_gerber_lab").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("active_calculator_card").assertIsDisplayed()
        composeRule.onNodeWithTag("pcb_gerber_generator_pane").assertIsDisplayed()
        composeRule.onNodeWithTag("pcb_board_size_text").assertTextContains("mm", substring = true)

        composeRule.onNodeWithTag("pcb_preview_canvas").performScrollTo().assertIsDisplayed()

        // Inspect RS-274X Gerber code
        composeRule.onNodeWithTag("pcb_code_preview").performScrollTo().assertTextContains("%FSLAX36Y36*%", substring = true)

        // Switch to Netlist tab -> KiCad .net preview
        composeRule.onNodeWithTag("pcb_tab_netlist").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("pcb_code_preview").performScrollTo().assertTextContains("(export (version", substring = true)

        // Switch to BOM & Nets tab
        composeRule.onNodeWithTag("pcb_tab_footprints").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("pcb_bom_nets_panel").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("calc_detail_back_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("calculators_grid").assertIsDisplayed()
    }
}
