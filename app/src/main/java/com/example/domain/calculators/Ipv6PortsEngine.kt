package com.example.domain.calculators

import java.math.BigInteger

enum class PortProtocol(val label: String) {
    ALL("All"),
    TCP("TCP"),
    UDP("UDP"),
    BOTH("TCP/UDP")
}

data class NetworkPortEntry(
    val port: Int,
    val protocol: PortProtocol,
    val service: String,
    val category: String,
    val description: String,
    val isEncrypted: Boolean = false
)

data class CidrCheatEntry(
    val prefix: Int,
    val subnetMask: String,
    val wildcardMask: String,
    val totalAddresses: Long,
    val usableHosts: Long,
    val binaryMask: String,
    val classCEquivalent: String
)

data class Ipv6SubnetInfo(
    val inputAddress: String,
    val expandedAddress: String,
    val compressedAddress: String,
    val prefixLength: Int,
    val networkExpanded: String,
    val networkCompressed: String,
    val lastAddressExpanded: String,
    val lastAddressCompressed: String,
    val addressType: String,
    val totalAddressesText: String,
    val slash64CountText: String,
    val reverseDnsPtr: String,
    val binaryPrefixHint: String
)

object Ipv6PortsEngine {

    private val ONE = BigInteger.ONE
    private val TWO = BigInteger.valueOf(2)
    private val MASK_128 = ONE.shiftLeft(128).subtract(ONE)

    fun parseIpv6(raw: String): BigInteger? {
        val text = raw.trim().lowercase().substringBefore('/').substringBefore('%')
        if (text.isEmpty() || text.contains(":::")) return null
        val halves = text.split("::")
        if (halves.size > 2) return null

        val leftGroups = if (halves[0].isEmpty()) emptyList() else halves[0].split(':')
        val rightGroups = if (halves.size == 2 && halves[1].isNotEmpty()) halves[1].split(':') else emptyList()

        val allGroups = if (halves.size == 2) {
            val missing = 8 - (leftGroups.size + rightGroups.size)
            if (missing < 1) return null
            leftGroups + List(missing) { "0" } + rightGroups
        } else {
            if (leftGroups.size != 8) return null
            leftGroups
        }

        var result = BigInteger.ZERO
        for (g in allGroups) {
            if (g.isEmpty() || g.length > 4) return null
            val parsed = g.toIntOrNull(16) ?: return null
            if (parsed !in 0..0xFFFF) return null
            result = result.shiftLeft(16).or(BigInteger.valueOf(parsed.toLong()))
        }
        return result
    }

    private fun toGroups(value: BigInteger): IntArray {
        val v = value.and(MASK_128)
        return IntArray(8) { idx ->
            v.shiftRight((7 - idx) * 16).and(BigInteger.valueOf(0xFFFF)).toInt()
        }
    }

    fun formatExpanded(value: BigInteger): String =
        toGroups(value).joinToString(":") { g -> g.toString(16).padStart(4, '0') }

    /**
     * Canonical RFC 5952 compressed IPv6 representation (compresses longest run of >= 2 zero groups).
     */
    fun formatCompressed(value: BigInteger): String {
        val groups = toGroups(value)
        var bestStart = -1
        var bestLen = 0
        var curStart = -1
        var curLen = 0
        for (i in 0 until 8) {
            if (groups[i] == 0) {
                if (curStart == -1) curStart = i
                curLen++
                if (curLen > bestLen) {
                    bestStart = curStart
                    bestLen = curLen
                }
            } else {
                curStart = -1
                curLen = 0
            }
        }
        if (bestLen < 2) {
            return groups.joinToString(":") { it.toString(16) }
        }
        val left = groups.slice(0 until bestStart).joinToString(":") { it.toString(16) }
        val right = groups.slice((bestStart + bestLen) until 8).joinToString(":") { it.toString(16) }
        return "$left::$right"
    }

    fun buildReverseDnsPtr(network: BigInteger, prefixLength: Int): String {
        val nibbles = formatExpanded(network).replace(":", "")
        val keepNibbles = (prefixLength / 4).coerceIn(1, 32)
        return nibbles.take(keepNibbles).reversed().toCharArray().joinToString(".") + ".ip6.arpa"
    }

    fun formatBigCount(n: BigInteger): String {
        if (n <= BigInteger.valueOf(999_999_999L)) {
            return CseNetworkingEngine.formatCompactCount(n.toLong())
        }
        val s = n.toString()
        val exp = s.length - 1
        val lead = "${s[0]}.${s.substring(1, 3)}"
        return "$lead × 10^$exp"
    }

    fun classifyAddress(addr: BigInteger): String {
        val g = toGroups(addr)
        return when {
            addr == BigInteger.ZERO -> "Unspecified (::/128)"
            addr == ONE -> "Loopback (::1/128)"
            g[0] == 0xFE80 -> "Link-Local Unicast (fe80::/10)"
            (g[0] and 0xFE00) == 0xFC00 -> "Unique Local (fc00::/7)"
            (g[0] and 0xFF00) == 0xFF00 -> "Multicast (ff00::/8)"
            g[0] == 0x2001 && g[1] == 0x0DB8 -> "Documentation (2001:db8::/32)"
            g[0] == 0 && g[1] == 0 && g[2] == 0 && g[3] == 0 && g[4] == 0 && g[5] == 0xFFFF -> "IPv4-Mapped (::ffff:0:0/96)"
            (g[0] and 0xE000) == 0x2000 -> "Global Unicast (2000::/3)"
            else -> "Reserved / Special"
        }
    }

    fun analyzeIpv6(rawIp: String, rawPrefix: Int): Ipv6SubnetInfo? {
        val addr = parseIpv6(rawIp) ?: return null
        val prefix = rawPrefix.coerceIn(0, 128)
        val hostBits = 128 - prefix
        val mask = if (prefix == 0) BigInteger.ZERO else MASK_128.shiftLeft(hostBits).and(MASK_128)
        val network = addr.and(mask)
        val hostMask = if (hostBits == 0) BigInteger.ZERO else ONE.shiftLeft(hostBits).subtract(ONE)
        val last = network.or(hostMask)
        val total = TWO.pow(hostBits)
        val slash64Count = if (prefix <= 64) formatBigCount(TWO.pow(64 - prefix)) else "< 1 (/64)"
        val firstHex = formatExpanded(network).take(9)
        return Ipv6SubnetInfo(
            inputAddress = rawIp.trim(),
            expandedAddress = formatExpanded(addr),
            compressedAddress = formatCompressed(addr),
            prefixLength = prefix,
            networkExpanded = formatExpanded(network),
            networkCompressed = formatCompressed(network),
            lastAddressExpanded = formatExpanded(last),
            lastAddressCompressed = formatCompressed(last),
            addressType = classifyAddress(addr),
            totalAddressesText = formatBigCount(total),
            slash64CountText = slash64Count,
            reverseDnsPtr = buildReverseDnsPtr(network, prefix),
            binaryPrefixHint = "$firstHex... ($prefix net bits / $hostBits host bits)"
        )
    }

    fun splitIpv6Subnets(rawIp: String, basePrefix: Int, targetPrefix: Int, maxSamples: Int = 8): List<String> {
        val base = parseIpv6(rawIp) ?: return emptyList()
        val bp = basePrefix.coerceIn(0, 124)
        val tp = targetPrefix.coerceIn(bp + 1, 128)
        val baseNet = base.and(MASK_128.shiftLeft(128 - bp).and(MASK_128))
        val step = ONE.shiftLeft(128 - tp)
        val maxBlocks = if ((tp - bp) >= 30) maxSamples else minOf(maxSamples, 1 shl (tp - bp))
        return (0 until maxBlocks).map { idx ->
            val subNet = baseNet.add(step.multiply(BigInteger.valueOf(idx.toLong())))
            "${formatCompressed(subNet)}/$tp"
        }
    }

    val cidrCheatSheet: List<CidrCheatEntry> by lazy {
        (8..32).map { p ->
            val info = CseNetworkingEngine.analyzeSubnet("10.0.0.0", p)!!
            val eq = when {
                p < 24 -> "${1L shl (24 - p)} × /24"
                p == 24 -> "1 × /24"
                else -> "1/${1L shl (p - 24)} of /24"
            }
            CidrCheatEntry(
                prefix = p,
                subnetMask = info.subnetMask,
                wildcardMask = info.wildcardMask,
                totalAddresses = info.totalAddresses,
                usableHosts = info.usableHosts,
                binaryMask = info.maskBinary,
                classCEquivalent = eq
            )
        }
    }

    val wellKnownPorts: List<NetworkPortEntry> = listOf(
        NetworkPortEntry(20, PortProtocol.TCP, "FTP Data", "File Transfer", "File Transfer Protocol active data channel"),
        NetworkPortEntry(21, PortProtocol.TCP, "FTP Control", "File Transfer", "FTP command and control channel"),
        NetworkPortEntry(22, PortProtocol.TCP, "SSH / SFTP / SCP", "Remote", "Encrypted shell, file transfer, and tunneling", true),
        NetworkPortEntry(23, PortProtocol.TCP, "Telnet", "Remote", "Unencrypted legacy remote CLI (avoid in production)"),
        NetworkPortEntry(25, PortProtocol.TCP, "SMTP", "Mail", "Simple Mail Transfer Protocol relay"),
        NetworkPortEntry(53, PortProtocol.BOTH, "DNS", "Core Net", "Domain Name System queries & zone transfers"),
        NetworkPortEntry(67, PortProtocol.UDP, "DHCP Server", "Core Net", "Dynamic IP lease assignment (server port)"),
        NetworkPortEntry(68, PortProtocol.UDP, "DHCP Client", "Core Net", "Dynamic IP lease discovery (client port)"),
        NetworkPortEntry(69, PortProtocol.UDP, "TFTP", "File Transfer", "Trivial FTP for PXE boot & switch configs"),
        NetworkPortEntry(80, PortProtocol.TCP, "HTTP", "Web", "Hypertext Transfer Protocol (unencrypted)"),
        NetworkPortEntry(88, PortProtocol.BOTH, "Kerberos", "Security", "Active Directory / enterprise ticket authentication", true),
        NetworkPortEntry(110, PortProtocol.TCP, "POP3", "Mail", "Post Office Protocol v3 mailbox retrieval"),
        NetworkPortEntry(123, PortProtocol.UDP, "NTP", "Core Net", "Network Time Protocol clock synchronization"),
        NetworkPortEntry(143, PortProtocol.TCP, "IMAP", "Mail", "Internet Message Access Protocol"),
        NetworkPortEntry(161, PortProtocol.UDP, "SNMP", "Monitoring", "Simple Network Management Protocol polling"),
        NetworkPortEntry(162, PortProtocol.UDP, "SNMP Trap", "Monitoring", "Asynchronous device alerts to NMS"),
        NetworkPortEntry(179, PortProtocol.TCP, "BGP", "Routing", "Border Gateway Protocol inter-AS routing"),
        NetworkPortEntry(389, PortProtocol.BOTH, "LDAP", "Directory", "Lightweight Directory Access Protocol"),
        NetworkPortEntry(443, PortProtocol.BOTH, "HTTPS / HTTP/3", "Web", "TLS-encrypted web traffic (TCP & QUIC/UDP)", true),
        NetworkPortEntry(445, PortProtocol.TCP, "SMB / CIFS", "File Transfer", "Windows file sharing & IPC"),
        NetworkPortEntry(465, PortProtocol.TCP, "SMTPS", "Mail", "Implicit TLS SMTP mail submission", true),
        NetworkPortEntry(514, PortProtocol.UDP, "Syslog", "Monitoring", "Centralized network & server log streaming"),
        NetworkPortEntry(520, PortProtocol.UDP, "RIP", "Routing", "Routing Information Protocol (legacy distance-vector)"),
        NetworkPortEntry(587, PortProtocol.TCP, "SMTP Submission", "Mail", "Authenticated mail submission with STARTTLS", true),
        NetworkPortEntry(636, PortProtocol.TCP, "LDAPS", "Directory", "TLS-secured LDAP directory service", true),
        NetworkPortEntry(853, PortProtocol.BOTH, "DNS over TLS/QUIC", "Security", "Encrypted DNS resolution", true),
        NetworkPortEntry(1194, PortProtocol.BOTH, "OpenVPN", "VPN", "SSL/TLS virtual private network tunnel", true),
        NetworkPortEntry(1433, PortProtocol.TCP, "MS SQL Server", "Database", "Microsoft SQL Server TDS endpoint"),
        NetworkPortEntry(1521, PortProtocol.TCP, "Oracle DB", "Database", "Oracle TNS database listener"),
        NetworkPortEntry(1812, PortProtocol.UDP, "RADIUS Auth", "Security", "AAA network authentication & authorization", true),
        NetworkPortEntry(1883, PortProtocol.TCP, "MQTT", "IoT", "Lightweight publish/subscribe IoT messaging"),
        NetworkPortEntry(2049, PortProtocol.BOTH, "NFS", "File Transfer", "Network File System mounts"),
        NetworkPortEntry(2376, PortProtocol.TCP, "Docker TLS", "DevOps", "TLS-secured Docker daemon API", true),
        NetworkPortEntry(3306, PortProtocol.TCP, "MySQL / MariaDB", "Database", "Default MySQL wire protocol port"),
        NetworkPortEntry(3389, PortProtocol.BOTH, "RDP", "Remote", "Remote Desktop Protocol (Windows GUI)", true),
        NetworkPortEntry(5060, PortProtocol.BOTH, "SIP", "VoIP", "Session Initiation Protocol signaling"),
        NetworkPortEntry(5061, PortProtocol.TCP, "SIPS", "VoIP", "TLS-encrypted SIP signaling", true),
        NetworkPortEntry(5432, PortProtocol.TCP, "PostgreSQL", "Database", "PostgreSQL client wire protocol"),
        NetworkPortEntry(5672, PortProtocol.TCP, "AMQP", "Messaging", "RabbitMQ / message broker queue protocol"),
        NetworkPortEntry(6379, PortProtocol.TCP, "Redis", "Database", "In-memory key-value store & cache"),
        NetworkPortEntry(6443, PortProtocol.TCP, "Kubernetes API", "DevOps", "K8s control plane HTTPS API server", true),
        NetworkPortEntry(8080, PortProtocol.TCP, "HTTP Alt / Proxy", "Web", "Common app server & reverse proxy port"),
        NetworkPortEntry(8443, PortProtocol.TCP, "HTTPS Alt", "Web", "Alternate TLS admin & web console port", true),
        NetworkPortEntry(8883, PortProtocol.TCP, "MQTTS", "IoT", "TLS-encrypted MQTT IoT broker", true),
        NetworkPortEntry(9090, PortProtocol.TCP, "Prometheus", "Monitoring", "Time-series metrics server & UI"),
        NetworkPortEntry(9200, PortProtocol.TCP, "Elasticsearch", "Database", "Search & analytics REST endpoint"),
        NetworkPortEntry(27017, PortProtocol.TCP, "MongoDB", "Database", "Document database client port"),
        NetworkPortEntry(51820, PortProtocol.UDP, "WireGuard VPN", "VPN", "Modern kernel-space Noise-protocol VPN", true)
    )
}
