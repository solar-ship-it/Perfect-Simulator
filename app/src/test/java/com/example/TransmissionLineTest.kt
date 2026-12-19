package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import com.example.domain.calculators.RfComplex
import com.example.domain.calculators.TransmissionLineEngine
import com.example.domain.calculators.TxGeometryType
import com.example.domain.calculators.TxMatchTopology
import com.example.ui.screens.CalculatorsScreen
import com.example.ui.theme.PerfectSimulatorTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TransmissionLineTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `matched load yields zero reflection and unity VSWR`() {
        val res = TransmissionLineEngine.analyzeLine(
            z0Ohm = 50.0,
            freqHz = 2.4e9,
            lengthMeters = 0.15,
            velocityFactor = 0.66,
            attenuationDbPer100m = 0.0,
            loadZ = RfComplex(50.0, 0.0)
        )
        assertEquals(0.0, res.gammaLoad.mag(), 1e-6)
        assertEquals(1.0, res.vswr, 1e-6)
        assertEquals(50.0, res.inputZ.re, 1e-4)
        assertEquals(0.0, res.inputZ.im, 1e-4)
        assertEquals(100.0, res.transmittedPowerPct, 1e-4)
    }

    @Test
    fun `quarter wave and half wave lossless transformations match textbook identities`() {
        val freq = 1.0e9
        val vf = 1.0
        val lambda = 299_792_458.0 / freq
        val zl = RfComplex(100.0, 50.0)

        // λ/4: Zin = Z0^2 / ZL
        val qRes = TransmissionLineEngine.analyzeLine(50.0, freq, lambda / 4.0, vf, 0.0, zl)
        val expectedQ = RfComplex(2500.0, 0.0) / zl
        assertEquals(expectedQ.re, qRes.inputZ.re, 0.05)
        assertEquals(expectedQ.im, qRes.inputZ.im, 0.05)

        // λ/2: Zin = ZL
        val hRes = TransmissionLineEngine.analyzeLine(50.0, freq, lambda / 2.0, vf, 0.0, zl)
        assertEquals(zl.re, hRes.inputZ.re, 0.05)
        assertEquals(zl.im, hRes.inputZ.im, 0.05)
    }

    @Test
    fun `lossy transmission line attenuates input reflection coefficient`() {
        val freq = 1.0e9
        val len = 10.0 // meters
        val attenDbPer100m = 30.0 // 3 dB one-way -> 6 dB round-trip
        val res = TransmissionLineEngine.analyzeLine(
            z0Ohm = 50.0,
            freqHz = freq,
            lengthMeters = len,
            velocityFactor = 0.66,
            attenuationDbPer100m = attenDbPer100m,
            loadZ = RfComplex(150.0, 0.0)
        )
        assertEquals(0.5, res.gammaLoad.mag(), 1e-4)
        assertEquals(3.0, res.totalLineLossDb, 1e-4)
        // Round-trip attenuation = 6 dB => factor 10^(-6/20) ≈ 0.50119
        assertEquals(0.5 * 0.501187, res.gammaInput.mag(), 1e-3)
    }

    @Test
    fun `complex conjugate L-network matching achieves near-unity VSWR across step-up and step-down`() {
        val cases = listOf(
            RfComplex(50.0, 0.0) to RfComplex(100.0, 40.0),
            RfComplex(50.0, 0.0) to RfComplex(15.0, -25.0),
            RfComplex(50.0, 20.0) to RfComplex(120.0, -35.0)
        )
        cases.forEach { (zs, zl) ->
            val solutions = TransmissionLineEngine.synthesizeMatch(
                topology = TxMatchTopology.L_NETWORK,
                freqHz = 900e6,
                z0LineOhm = 50.0,
                velocityFactor = 0.66,
                sourceZ = zs,
                loadZ = zl
            )
            assertTrue("Expected at least 2 L-match solutions for $zs -> $zl", solutions.size >= 2)
            solutions.forEach { sol ->
                assertEquals("Real part must match ZS.re", zs.re, sol.matchedZin.re, 0.2)
                assertEquals("Imag part must cancel ZS.im", -zs.im, sol.matchedZin.im, 0.2)
                assertTrue("Residual VSWR should be < 1.02 (was ${sol.residualVswr})", sol.residualVswr < 1.02)
            }
        }
    }

    @Test
    fun `quarter wave and shunt stub matching achieve exact impedance match`() {
        val qw = TransmissionLineEngine.synthesizeMatch(
            topology = TxMatchTopology.QUARTER_WAVE,
            freqHz = 1e9,
            z0LineOhm = 50.0,
            velocityFactor = 0.66,
            sourceZ = RfComplex(50.0, 0.0),
            loadZ = RfComplex(150.0, 0.0)
        ).first()
        assertEquals(kotlin.math.sqrt(50.0 * 150.0), qw.sectionImpedanceOhm, 1e-3)
        assertTrue(qw.residualVswr < 1.01)

        listOf(TxMatchTopology.SHUNT_STUB_SHORT, TxMatchTopology.SHUNT_STUB_OPEN).forEach { topo ->
            val stubs = TransmissionLineEngine.synthesizeMatch(
                topology = topo,
                freqHz = 433.92e6,
                z0LineOhm = 50.0,
                velocityFactor = 0.70,
                sourceZ = RfComplex(50.0, 0.0),
                loadZ = RfComplex(25.0, -35.0)
            )
            assertEquals(2, stubs.size)
            stubs.forEach { s ->
                assertEquals(50.0, s.matchedZin.re, 0.2)
                assertEquals(0.0, s.matchedZin.im, 0.2)
                assertTrue("Stub VSWR should be < 1.02 for $topo (was ${s.residualVswr})", s.residualVswr < 1.02)
            }
        }
    }

    @Test
    fun `physical line geometries compute accurate characteristic impedance`() {
        // RG-58 coax: d=0.9mm, D=2.95mm, PE er=2.25 -> ~47-50 Ohm
        val coax = TransmissionLineEngine.calculateGeometry(TxGeometryType.COAXIAL, 1e9, 2.25, 0.9, 2.95)
        assertEquals(47.4, coax.z0Ohm, 1.5)
        assertEquals(0.667, coax.velocityFactor, 0.01)

        // FR-4 microstrip: W=3.0mm, H=1.6mm, er=4.4, t=0.035mm -> ~50 Ohm
        val ms = TransmissionLineEngine.calculateGeometry(TxGeometryType.MICROSTRIP, 1.8e9, 4.4, 3.0, 1.6, 0.035)
        assertEquals(50.0, ms.z0Ohm, 3.0)
        assertTrue(ms.effectiveEr in 2.5..4.4)

        // Air twin-lead: d=1.0mm, S=6.13mm, er=1.0 -> ~300 Ohm
        val twin = TransmissionLineEngine.calculateGeometry(TxGeometryType.TWIN_LEAD, 100e6, 1.0, 1.0, 6.13)
        assertEquals(300.0, twin.z0Ohm, 2.0)
    }

    @Test
    fun `transmission line calculator opens from grid switches modes and applies geometry Z0`() {
        composeRule.setContent {
            PerfectSimulatorTheme {
                CalculatorsScreen()
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("calculators_grid").assertIsDisplayed()
        composeRule.onNodeWithTag("calculators_grid")
            .performScrollToNode(hasTestTag("calc_grid_card_tx_line_match_lab"))
        composeRule.onNodeWithTag("calc_grid_card_tx_line_match_lab").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("tx_line_pane").assertIsDisplayed()
        composeRule.onNodeWithTag("tx_primary_result_text").assertTextContains("VSWR", substring = true)
        composeRule.onNodeWithTag("tx_smith_chart_canvas").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("tx_standing_wave_canvas").performScrollTo().assertIsDisplayed()

        // Switch to Impedance Matching mode
        composeRule.onNodeWithTag("tx_mode_impedance_match").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tx_match_diagram_canvas").performScrollTo().assertIsDisplayed()

        // Try Shunt Stub topology
        composeRule.onNodeWithTag("tx_match_topo_shunt_stub_short").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tx_primary_result_text").performScrollTo().assertTextContains("VSWR", substring = true)

        // Switch to Geometry mode and apply Z0 back to Tx Line
        composeRule.onNodeWithTag("tx_mode_line_geometry").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tx_geom_canvas").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("tx_apply_geom_z0_btn").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tx_standing_wave_canvas").performScrollTo().assertIsDisplayed()

        // Return to grid
        composeRule.onNodeWithTag("calc_detail_back_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("calculators_grid").assertIsDisplayed()
    }
}
