package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.data.storage.LabReportExporter
import com.example.data.storage.LabReportPayload
import com.example.domain.calculators.Ipv6PortsEngine
import com.example.domain.calculators.PortProtocol
import com.example.ui.theme.AppThemeMode
import com.example.domain.reference.DictionaryCategory
import com.example.domain.reference.ElectricalDictionary
import com.example.ui.screens.CalculatorsScreen
import com.example.ui.theme.PerfectSimulatorTheme
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], shadows = [TestShadowPdfDocument::class])
class CseIpv6PortsAndPdfTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `ipv6 engine expands compresses classifies splits and builds reverse dns`() {
        val info48 = Ipv6PortsEngine.analyzeIpv6("2001:db8:abcd::1", 48)
        assertNotNull(info48)
        info48!!
        assertEquals("2001:0db8:abcd:0000:0000:0000:0000:0001", info48.expandedAddress)
        assertEquals("2001:db8:abcd::", info48.networkCompressed)
        assertEquals("2001:0db8:abcd:0000:0000:0000:0000:0000", info48.networkExpanded)
        assertEquals("2001:db8:abcd:ffff:ffff:ffff:ffff:ffff", info48.lastAddressCompressed)
        assertTrue(info48.addressType.contains("Documentation"))
        assertTrue(info48.reverseDnsPtr.endsWith(".ip6.arpa"))
        assertEquals("d.c.b.a.8.b.d.0.1.0.0.2.ip6.arpa", info48.reverseDnsPtr)

        val splits = Ipv6PortsEngine.splitIpv6Subnets("2001:db8:abcd::", 48, 52, maxSamples = 4)
        assertEquals(4, splits.size)
        assertEquals("2001:db8:abcd::/52", splits[0])
        assertEquals("2001:db8:abcd:1000::/52", splits[1])

        val loopback = Ipv6PortsEngine.analyzeIpv6("::1", 128)
        assertNotNull(loopback)
        assertTrue(loopback!!.addressType.contains("Loopback"))
        assertEquals("::1", loopback.compressedAddress)

        val linkLocal = Ipv6PortsEngine.analyzeIpv6("fe80::1", 64)
        assertNotNull(linkLocal)
        assertTrue(linkLocal!!.addressType.contains("Link-Local"))

        assertNull(Ipv6PortsEngine.analyzeIpv6("2001::db8::1", 64))
        assertNull(Ipv6PortsEngine.analyzeIpv6("not-an-ipv6", 64))
        assertNull(Ipv6PortsEngine.analyzeIpv6("2001:db8:::1", 64))
    }

    @Test
    fun `cidr cheat sheet and tcp udp ports directory are complete`() {
        val sheet = Ipv6PortsEngine.cidrCheatSheet
        assertEquals(25, sheet.size)
        assertEquals(8, sheet.first().prefix)
        assertEquals(32, sheet.last().prefix)

        val slash24 = sheet.first { it.prefix == 24 }
        assertEquals("255.255.255.0", slash24.subnetMask)
        assertEquals("0.0.0.255", slash24.wildcardMask)
        assertEquals(254L, slash24.usableHosts)

        val ports = Ipv6PortsEngine.wellKnownPorts
        assertTrue("Expected >= 45 ports, got ${ports.size}", ports.size >= 45)
        assertTrue(ports.any { it.port == 443 && it.isEncrypted })
        assertTrue(ports.any { it.port == 22 && it.protocol == PortProtocol.TCP && it.isEncrypted })
        assertTrue(ports.any { it.port == 53 && it.protocol == PortProtocol.BOTH })
        assertTrue(ports.any { it.port == 5432 && it.service.contains("PostgreSQL") })
        assertTrue(ports.any { it.port == 51820 && it.protocol == PortProtocol.UDP })
    }

    @Test
    fun `dictionary includes cse algorithms and networking terms`() {
        val dict = ElectricalDictionary
        assertTrue(dict.entries.any { it.category == DictionaryCategory.CSE_ALGORITHMS })
        assertTrue(dict.entries.any { it.category == DictionaryCategory.NETWORKING })

        listOf("Amdahl", "IPv6", "BGP", "IEEE 754", "VLSM").forEach { query ->
            val hits = dict.search(query)
            assertTrue("Expected dictionary match for '$query'", hits.isNotEmpty())
        }
    }

    @Test
    fun `lab report pdf exporter handles long values and multi page overflow`() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val rows = buildList {
            add("Expanded IPv6" to "2001:0db8:abcd:0012:3456:789a:bcde:f012")
            add("Reverse DNS PTR" to "2.1.0.f.e.d.c.b.a.9.8.7.6.5.4.3.2.1.0.0.d.c.b.a.8.b.d.0.1.0.0.2.ip6.arpa")
            for (i in 1..42) {
                add("Row $i Parameter" to "Sample port/service reference entry #$i with extended diagnostic description and TLS verification note")
            }
        }
        val payload = LabReportPayload(
            id = "sprint5_ipv6_ports",
            title = "IPv6, CIDR & Well-Known Ports Multi-Page Export Reference Report",
            subtitle = "Networking & Systems Lab",
            category = "Networking & Systems",
            formula = "IPv6 Total = 2^(128 - prefix)  |  /64 Subnets = 2^(64 - prefix)",
            keyValues = rows
        )
        val pdfFile = LabReportExporter.writeLabPdf(ctx, payload)
        assertTrue("PDF should exist", pdfFile.exists())
        assertTrue("PDF should be non-empty", pdfFile.length() > 10L)
        val content = pdfFile.readText(Charsets.US_ASCII)
        assertTrue("PDF header missing: $content", content.startsWith("%PDF-"))
        val pageMatch = Regex("""\((\d+) pages\)""").find(content)
        val pages = pageMatch?.groupValues?.get(1)?.toIntOrNull() ?: 0
        assertTrue("Expected multi-page overflow (>= 2 pages), got $pages in: $content", pages >= 2)
        val exportsDir = File(ctx.cacheDir, "exports").canonicalFile
        assertTrue(pdfFile.canonicalFile.path.startsWith(exportsDir.path + File.separator))
    }

    @Test
    fun `ipv6 cidr and ports lab navigates across tabs and filters ports`() {
        composeRule.setContent {
            PerfectSimulatorTheme(themeMode = AppThemeMode.DARK_LAB) {
                CalculatorsScreen()
            }
        }

        composeRule.onNodeWithTag("calculators_grid").performScrollToKey("cse_ipv6_ports_lab")
        composeRule.onNodeWithTag("calc_grid_card_cse_ipv6_ports_lab").performClick()

        composeRule.onNodeWithTag("ipv6_result_card").assertIsDisplayed()

        // Switch to CIDR Cheat Sheet tab
        composeRule.onNodeWithTag("ipv6_tab_cidr").performClick()
        composeRule.onNodeWithTag("cidr_cheat_list").assertIsDisplayed()

        // Switch to TCP/UDP Ports tab and filter for SSH
        composeRule.onNodeWithTag("ipv6_tab_ports").performClick()
        composeRule.onNodeWithTag("ports_search_input").performTextInput("ssh")
        composeRule.onNodeWithTag("port_card_22").assertIsDisplayed()
        composeRule.onNodeWithTag("port_card_80").assertDoesNotExist()
    }
}
