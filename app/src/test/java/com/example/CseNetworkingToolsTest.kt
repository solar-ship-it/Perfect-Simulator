package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.test.performTextInput
import com.example.domain.calculators.BitwiseOp
import com.example.domain.calculators.CseNetworkingCalculators
import com.example.domain.calculators.CseNetworkingEngine
import com.example.domain.calculators.ElectricalUnitConverters
import com.example.ui.screens.CalculatorsScreen
import com.example.ui.screens.ConvertersScreen
import com.example.ui.theme.PerfectSimulatorTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CseNetworkingToolsTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `ipv4 cidr subnetting handles standard private rfc3021 and invalid inputs`() {
        val info = CseNetworkingEngine.analyzeSubnet("192.168.10.42", 24)
        assertNotNull(info)
        info!!
        assertEquals("192.168.10.0", info.networkAddress)
        assertEquals("192.168.10.255", info.broadcastAddress)
        assertEquals("192.168.10.1", info.firstUsableHost)
        assertEquals("192.168.10.254", info.lastUsableHost)
        assertEquals("255.255.255.0", info.subnetMask)
        assertEquals("0.0.0.255", info.wildcardMask)
        assertEquals(254L, info.usableHosts)
        assertEquals("Class C", info.ipClass)
        assertTrue(info.scopeLabel.contains("RFC 1918"))

        // RFC 3021 /31 point-to-point link
        val p2p = CseNetworkingEngine.analyzeSubnet("10.0.0.0", 31)!!
        assertEquals(2L, p2p.usableHosts)
        assertEquals("10.0.0.0", p2p.firstUsableHost)
        assertEquals("10.0.0.1", p2p.lastUsableHost)

        // Invalid IPv4
        assertNull(CseNetworkingEngine.analyzeSubnet("999.1.1.1", 24))
        assertNull(CseNetworkingEngine.analyzeSubnet("192.168.1", 24))
    }

    @Test
    fun `vlsm allocator packs subnets largest-first with zero overlap`() {
        val allocs = CseNetworkingEngine.allocateVlsm(
            baseIpText = "192.168.10.0",
            basePrefix = 24,
            requests = listOf("WAN" to 2L, "HQ" to 110L, "Servers" to 45L, "WiFi" to 26L)
        )
        assertEquals(4, allocs.size)
        assertEquals("HQ", allocs[0].name)
        assertEquals(25, allocs[0].prefixLength)
        assertEquals("192.168.10.0", allocs[0].networkAddress)
        assertEquals("Servers", allocs[1].name)
        assertEquals(26, allocs[1].prefixLength)
        assertEquals("192.168.10.128", allocs[1].networkAddress)
        assertEquals("WiFi", allocs[2].name)
        assertEquals(27, allocs[2].prefixLength)
        assertEquals("192.168.10.192", allocs[2].networkAddress)
        assertEquals("WAN", allocs[3].name)
        assertEquals(31, allocs[3].prefixLength)
        assertTrue(allocs.none { it.overflow })

        // Overflow detection
        val overflowAllocs = CseNetworkingEngine.allocateVlsm("192.168.1.0", 24, listOf("A" to 200L, "B" to 200L))
        assertFalse(overflowAllocs[0].overflow)
        assertTrue(overflowAllocs[1].overflow)
    }

    @Test
    fun `base bitwise twos complement and ieee754 float32 match expected values`() {
        assertEquals(0x0AuL, CseNetworkingEngine.computeBitwise(0xAAuL, 0x0FuL, BitwiseOp.AND, 8))
        assertEquals(0xAFuL, CseNetworkingEngine.computeBitwise(0xAAuL, 0x0FuL, BitwiseOp.OR, 8))
        assertEquals(0xA5uL, CseNetworkingEngine.computeBitwise(0xAAuL, 0x0FuL, BitwiseOp.XOR, 8))
        assertEquals(0x55uL, CseNetworkingEngine.computeBitwise(0xAAuL, 0uL, BitwiseOp.NOT, 8))
        assertEquals(-128L, CseNetworkingEngine.toSignedTwosComplement(0x80uL, 8))
        assertEquals(-1L, CseNetworkingEngine.toSignedTwosComplement(0xFFFFuL, 16))

        val f1 = CseNetworkingEngine.breakdownFloat32(1.0f)
        assertEquals("0x3F800000", f1.bitsHex)
        assertEquals("0", f1.signBit)
        assertEquals(127, f1.exponentRaw)
        assertEquals(0, f1.exponentUnbiased)

        val fNeg = CseNetworkingEngine.breakdownFloat32(-12.5f)
        assertEquals("1", fNeg.signBit)
        assertEquals(3, fNeg.exponentUnbiased)
    }

    @Test
    fun `ascii hex binary base64 encoding roundtrips cleanly`() {
        val sample = "CSE-Net 101!"
        val hex = CseNetworkingEngine.encodeTextToHex(sample)
        val b64 = CseNetworkingEngine.encodeTextToBase64(sample)
        val bin = CseNetworkingEngine.encodeTextToBinary("A")

        assertEquals(sample, CseNetworkingEngine.decodeHexToText(hex))
        assertEquals(sample, CseNetworkingEngine.decodeBase64ToText(b64))
        assertEquals("01000001", bin)
        assertNull(CseNetworkingEngine.decodeHexToText("ABC"))
    }

    @Test
    fun `transfer time shannon fspl hamming and all 20 cse formula calculators work`() {
        val tx = CseNetworkingEngine.computeTransferTime(
            fileSizeValue = 1.0,
            sizeUnitFactorBytes = 1e9,
            bandwidthMbps = 1000.0,
            overheadPercent = 0.0
        )
        assertEquals(8.0, tx.seconds, 1e-4)
        assertEquals(125.0, tx.throughputMBps, 1e-4)

        val cap = CseNetworkingEngine.computeShannonCapacityMbps(20.0, 20.0) // SNR = 100
        assertEquals(133.164, cap, 0.2)

        assertEquals(4, CseNetworkingEngine.computeMinHammingParityBits(8)) // Hamming(12,8)
        assertEquals(3, CseNetworkingEngine.computeMinHammingParityBits(4)) // Hamming(7,4)

        val budget = CseNetworkingEngine.computeLinkBudget(5.8, 2.0, 20.0, 15.0, 15.0, 3.0, -75.0)
        assertEquals(113.74, budget.fsplDb, 0.1)

        // Every formula calculator computes with valid summary and steps
        assertEquals(20, CseNetworkingCalculators.all.size)
        CseNetworkingCalculators.all.forEach { spec ->
            val defaults = spec.inputs.associate { it.key to it.defaultValue }
            val out = spec.compute(defaults)
            assertTrue("${spec.id} summary should not be blank", out.resultSummary.isNotBlank())
            assertTrue("${spec.id} formula should not be blank", out.formula.isNotBlank())
            assertTrue("${spec.id} steps should not be empty", out.steps.isNotEmpty())
        }

        // Verify new unit categories
        val byId = ElectricalUnitConverters.categories.associateBy { it.id }
        assertEquals(1024.0, byId.getValue("data_storage_bin").convert(1.0, "kib", "byte"), 1e-6)
        assertEquals(1000.0, byId.getValue("data_storage_dec").convert(1.0, "kb", "byte"), 1e-6)
        assertEquals(125.0, byId.getValue("network_bandwidth").convert(1.0, "gbps", "mb_s"), 1e-6)
        assertEquals(1000.0, byId.getValue("compute_time").convert(1.0, "ms", "us"), 1e-6)
        assertEquals(3200.0, byId.getValue("clock_rate").convert(3.2, "ghz", "mhz"), 1e-6)
        assertEquals(1000.0, byId.getValue("data_rate_packets").convert(1.0, "mpps", "kpps"), 1e-6)
    }

    @Test
    fun `calculators screen opens subnet vlsm and base bitwise ieee754 labs`() {
        composeRule.setContent {
            PerfectSimulatorTheme {
                CalculatorsScreen()
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("calculators_grid").performScrollToKey("cse_subnet_vlsm_lab")
        composeRule.onNodeWithTag("calc_grid_card_cse_subnet_vlsm_lab").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("cse_subnet_vlsm_pane").assertIsDisplayed()
        composeRule.onNodeWithTag("subnet_result_card").assertIsDisplayed()
        composeRule.onNodeWithTag("subnet_mode_vlsm_chip").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("vlsm_planner_card").assertIsDisplayed()
        composeRule.onNodeWithTag("calc_detail_back_btn").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("calculators_grid").performScrollToKey("cse_base_bitwise_lab")
        composeRule.onNodeWithTag("calc_grid_card_cse_base_bitwise_lab").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("bitwise_result_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("base_mode_float_chip").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("ieee754_result_card").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `converters screen filters data network and opens ascii encoding converter`() {
        composeRule.setContent {
            PerfectSimulatorTheme {
                ConvertersScreen()
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("conv_group_chip_data_network").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("conv_grid_card_special_ip_cidr").assertIsDisplayed()
        composeRule.onNodeWithTag("conv_grid_card_unit_network_bandwidth").assertIsDisplayed()

        composeRule.onNodeWithTag("conv_group_chip_computing").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("conv_grid_card_special_ascii_text").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("ascii_encoding_converter_pane").assertIsDisplayed()
        composeRule.onNodeWithTag("encoding_input").performTextInput(" OK")
        composeRule.waitForIdle()
    }
}
