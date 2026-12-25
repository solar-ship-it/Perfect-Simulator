package com.example.domain.calculators

import java.util.Base64
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToLong

enum class BitwiseOp(val label: String, val symbol: String) {
    AND("AND", "&"),
    OR("OR", "|"),
    XOR("XOR", "^"),
    NOT("NOT A", "~"),
    SHL("Shift Left", "<<"),
    SHR("Shift Right", ">>")
}

data class SubnetInfo(
    val ipAddress: String,
    val prefixLength: Int,
    val networkAddress: String,
    val broadcastAddress: String,
    val firstUsableHost: String,
    val lastUsableHost: String,
    val subnetMask: String,
    val wildcardMask: String,
    val totalAddresses: Long,
    val usableHosts: Long,
    val ipClass: String,
    val scopeLabel: String,
    val ipBinary: String,
    val maskBinary: String,
    val networkBinary: String,
    val ipHex: String,
    val ipDecimal: Long
)

data class VlsmAllocation(
    val name: String,
    val requiredHosts: Long,
    val prefixLength: Int,
    val networkAddress: String,
    val broadcastAddress: String,
    val firstUsable: String,
    val lastUsable: String,
    val subnetMask: String,
    val allocatedTotal: Long,
    val usableHosts: Long,
    val wastedHosts: Long,
    val overflow: Boolean
)

data class Float32Breakdown(
    val value: Float,
    val bitsHex: String,
    val bitsBinary: String,
    val signBit: String,
    val exponentBits: String,
    val exponentRaw: Int,
    val exponentUnbiased: Int,
    val mantissaBits: String
)

data class TransferTimeResult(
    val fileSizeBits: Double,
    val effectiveBps: Double,
    val seconds: Double,
    val formattedDuration: String,
    val overheadLossPct: Double,
    val throughputMBps: Double
)

data class LinkBudgetResult(
    val fsplDb: Double,
    val rxPowerDbm: Double,
    val eirpDbm: Double,
    val fadeMarginDb: Double,
    val statusLabel: String,
    val distanceCurve: List<Pair<Double, Double>>
)

object CseNetworkingEngine {

    fun parseIpv4(input: String): Long? {
        val parts = input.trim().split('.')
        if (parts.size != 4) return null
        var acc = 0L
        for (p in parts) {
            if (p.isEmpty() || p.any { !it.isDigit() }) return null
            val octet = p.toIntOrNull() ?: return null
            if (octet !in 0..255) return null
            acc = (acc shl 8) or octet.toLong()
        }
        return acc and 0xFFFFFFFFL
    }

    fun formatIpv4(ip: Long): String {
        val v = ip and 0xFFFFFFFFL
        return "${(v ushr 24) and 0xFF}.${(v ushr 16) and 0xFF}.${(v ushr 8) and 0xFF}.${v and 0xFF}"
    }

    fun toDottedBinary(ip: Long): String {
        val v = ip and 0xFFFFFFFFL
        return (3 downTo 0).joinToString(".") { shift ->
            ((v ushr (shift * 8)) and 0xFFL).toString(2).padStart(8, '0')
        }
    }

    fun prefixToMask(prefix: Int): Long {
        val p = prefix.coerceIn(0, 32)
        if (p == 0) return 0L
        return (0xFFFFFFFFL shl (32 - p)) and 0xFFFFFFFFL
    }

    fun analyzeSubnet(ipText: String, rawPrefix: Int): SubnetInfo? {
        val ip = parseIpv4(ipText) ?: return null
        val prefix = rawPrefix.coerceIn(0, 32)
        val mask = prefixToMask(prefix)
        val wildcard = mask.inv() and 0xFFFFFFFFL
        val network = ip and mask
        val broadcast = network or wildcard
        val total = 1L shl (32 - prefix)
        val (firstUsable, lastUsable, usable) = when {
            prefix == 32 -> Triple(network, network, 1L)
            prefix == 31 -> Triple(network, broadcast, 2L) // RFC 3021 point-to-point
            else -> Triple(network + 1L, broadcast - 1L, max(0L, total - 2L))
        }
        val firstOctet = ((ip ushr 24) and 0xFFL).toInt()
        val secondOctet = ((ip ushr 16) and 0xFFL).toInt()
        val ipClass = when (firstOctet) {
            in 0..127 -> "Class A"
            in 128..191 -> "Class B"
            in 192..223 -> "Class C"
            in 224..239 -> "Class D (Multicast)"
            else -> "Class E (Reserved)"
        }
        val scope = when {
            firstOctet == 10 -> "Private (RFC 1918)"
            firstOctet == 172 && secondOctet in 16..31 -> "Private (RFC 1918)"
            firstOctet == 192 && secondOctet == 168 -> "Private (RFC 1918)"
            firstOctet == 127 -> "Loopback (RFC 1122)"
            firstOctet == 169 && secondOctet == 254 -> "Link-Local (APIPA)"
            firstOctet == 100 && secondOctet in 64..127 -> "CGNAT (RFC 6598)"
            firstOctet in 224..239 -> "Multicast"
            firstOctet >= 240 -> "Experimental / Reserved"
            else -> "Public Routable"
        }
        return SubnetInfo(
            ipAddress = formatIpv4(ip),
            prefixLength = prefix,
            networkAddress = formatIpv4(network),
            broadcastAddress = formatIpv4(broadcast),
            firstUsableHost = formatIpv4(firstUsable),
            lastUsableHost = formatIpv4(lastUsable),
            subnetMask = formatIpv4(mask),
            wildcardMask = formatIpv4(wildcard),
            totalAddresses = total,
            usableHosts = usable,
            ipClass = ipClass,
            scopeLabel = scope,
            ipBinary = toDottedBinary(ip),
            maskBinary = toDottedBinary(mask),
            networkBinary = toDottedBinary(network),
            ipHex = "0x" + ip.toString(16).uppercase().padStart(8, '0'),
            ipDecimal = ip
        )
    }

    /**
     * Allocates variable-length subnet blocks sorted largest-first to prevent fragmentation.
     */
    fun allocateVlsm(
        baseIpText: String,
        basePrefix: Int,
        requests: List<Pair<String, Long>>
    ): List<VlsmAllocation> {
        val base = analyzeSubnet(baseIpText, basePrefix) ?: return emptyList()
        val baseStart = parseIpv4(base.networkAddress) ?: return emptyList()
        val baseEnd = baseStart + base.totalAddresses - 1L
        var cursor = baseStart

        return requests
            .filter { it.second > 0L }
            .sortedByDescending { it.second }
            .map { (name, reqHosts) ->
                val neededAddrs = if (reqHosts == 2L) 2L else reqHosts + 2L
                var hostBits = 0
                while ((1L shl hostBits) < neededAddrs && hostBits < 32) {
                    hostBits++
                }
                val prefix = (32 - hostBits).coerceIn(0, 32)
                val blockSize = 1L shl hostBits
                // Align cursor to blockSize boundary
                val rem = cursor % blockSize
                if (rem != 0L) cursor += (blockSize - rem)

                val net = cursor
                val bcast = net + blockSize - 1L
                val overflow = bcast > baseEnd
                val usable = when {
                    prefix == 32 -> 1L
                    prefix == 31 -> 2L
                    else -> blockSize - 2L
                }
                val first = if (prefix >= 31) net else net + 1L
                val last = if (prefix >= 31) bcast else bcast - 1L
                cursor = bcast + 1L
                VlsmAllocation(
                    name = name.ifBlank { "Subnet" },
                    requiredHosts = reqHosts,
                    prefixLength = prefix,
                    networkAddress = formatIpv4(net),
                    broadcastAddress = formatIpv4(bcast),
                    firstUsable = formatIpv4(first),
                    lastUsable = formatIpv4(last),
                    subnetMask = formatIpv4(prefixToMask(prefix)),
                    allocatedTotal = blockSize,
                    usableHosts = usable,
                    wastedHosts = max(0L, usable - reqHosts),
                    overflow = overflow
                )
            }
    }

    fun maskForBitWidth(bitWidth: Int): ULong = when (bitWidth) {
        8 -> 0xFFuL
        16 -> 0xFFFFuL
        32 -> 0xFFFFFFFFuL
        else -> 0xFFFFFFFFFFFFFFFFuL
    }

    fun parseUnsignedValue(text: String, radix: Int): ULong? {
        val cleaned = text.trim()
            .removePrefix("0x").removePrefix("0X")
            .removePrefix("0b").removePrefix("0B")
            .removePrefix("0o").removePrefix("0O")
            .replace("_", "").replace(" ", "")
        if (cleaned.isEmpty()) return null
        return cleaned.toULongOrNull(radix)
    }

    fun toSignedTwosComplement(unsignedValue: ULong, bitWidth: Int): Long {
        val masked = unsignedValue and maskForBitWidth(bitWidth)
        return when (bitWidth) {
            8 -> masked.toByte().toLong()
            16 -> masked.toShort().toLong()
            32 -> masked.toInt().toLong()
            else -> masked.toLong()
        }
    }

    fun computeBitwise(a: ULong, b: ULong, op: BitwiseOp, bitWidth: Int): ULong {
        val mask = maskForBitWidth(bitWidth)
        val ma = a and mask
        val mb = b and mask
        val shift = (mb.toInt()).coerceIn(0, bitWidth - 1)
        val raw = when (op) {
            BitwiseOp.AND -> ma and mb
            BitwiseOp.OR -> ma or mb
            BitwiseOp.XOR -> ma xor mb
            BitwiseOp.NOT -> ma.inv()
            BitwiseOp.SHL -> ma shl shift
            BitwiseOp.SHR -> ma shr shift
        }
        return raw and mask
    }

    fun formatBinaryGrouped(value: ULong, bitWidth: Int): String {
        val masked = value and maskForBitWidth(bitWidth)
        return masked.toString(2).padStart(bitWidth, '0').chunked(4).joinToString(" ")
    }

    fun formatHexPadded(value: ULong, bitWidth: Int): String {
        val digits = (bitWidth / 4).coerceAtLeast(2)
        val masked = value and maskForBitWidth(bitWidth)
        return masked.toString(16).uppercase().padStart(digits, '0')
    }

    fun breakdownFloat32(value: Float): Float32Breakdown {
        val bits = java.lang.Float.floatToRawIntBits(value).toUInt()
        val bin = bits.toString(2).padStart(32, '0')
        val expRaw = ((bits shr 23) and 0xFFu).toInt()
        return Float32Breakdown(
            value = value,
            bitsHex = "0x" + bits.toString(16).uppercase().padStart(8, '0'),
            bitsBinary = bin,
            signBit = bin.substring(0, 1),
            exponentBits = bin.substring(1, 9),
            exponentRaw = expRaw,
            exponentUnbiased = expRaw - 127,
            mantissaBits = bin.substring(9, 32)
        )
    }

    fun encodeTextToHex(text: String): String =
        text.toByteArray(Charsets.UTF_8).joinToString(" ") { b ->
            (b.toInt() and 0xFF).toString(16).uppercase().padStart(2, '0')
        }

    fun encodeTextToBinary(text: String): String =
        text.toByteArray(Charsets.UTF_8).joinToString(" ") { b ->
            (b.toInt() and 0xFF).toString(2).padStart(8, '0')
        }

    fun encodeTextToDecimalBytes(text: String): String =
        text.toByteArray(Charsets.UTF_8).joinToString(" ") { b ->
            (b.toInt() and 0xFF).toString()
        }

    fun encodeTextToBase64(text: String): String =
        Base64.getEncoder().encodeToString(text.toByteArray(Charsets.UTF_8))

    fun decodeBase64ToText(b64: String): String? = runCatching {
        String(Base64.getDecoder().decode(b64.trim()), Charsets.UTF_8)
    }.getOrNull()

    fun decodeHexToText(hex: String): String? {
        val clean = hex.replace("0x", "", ignoreCase = true)
            .replace(" ", "").replace(":", "").replace("-", "")
        if (clean.isEmpty() || clean.length % 2 != 0) return null
        return runCatching {
            val bytes = ByteArray(clean.length / 2) { i ->
                clean.substring(i * 2, i * 2 + 2).toInt(16).toByte()
            }
            String(bytes, Charsets.UTF_8)
        }.getOrNull()
    }

    fun computeTransferTime(
        fileSizeValue: Double,
        sizeUnitFactorBytes: Double,
        bandwidthMbps: Double,
        overheadPercent: Double
    ): TransferTimeResult {
        val sizeBytes = (fileSizeValue * sizeUnitFactorBytes).coerceAtLeast(0.0)
        val fileBits = sizeBytes * 8.0
        val overhead = overheadPercent.coerceIn(0.0, 90.0)
        val effectiveBps = (bandwidthMbps * 1e6 * (1.0 - overhead / 100.0)).coerceAtLeast(1.0)
        val seconds = fileBits / effectiveBps
        return TransferTimeResult(
            fileSizeBits = fileBits,
            effectiveBps = effectiveBps,
            seconds = seconds,
            formattedDuration = formatDuration(seconds),
            overheadLossPct = overhead,
            throughputMBps = effectiveBps / 8e6
        )
    }

    fun formatDuration(seconds: Double): String {
        if (!seconds.isFinite() || seconds < 0.0) return "—"
        if (seconds < 0.001) return "${String.format("%.2f", seconds * 1e6)} µs"
        if (seconds < 1.0) return "${String.format("%.2f", seconds * 1000.0)} ms"
        if (seconds < 60.0) return "${String.format("%.2f", seconds)} s"
        val totalSec = seconds.roundToLong()
        val days = totalSec / 86400
        val hours = (totalSec % 86400) / 3600
        val mins = (totalSec % 3600) / 60
        val secs = totalSec % 60
        return buildString {
            if (days > 0) append("${days}d ")
            if (hours > 0 || days > 0) append("${hours}h ")
            if (mins > 0 || hours > 0 || days > 0) append("${mins}m ")
            append("${secs}s")
        }.trim()
    }

    fun computeLinkBudget(
        frequencyGhz: Double,
        distanceKm: Double,
        txPowerDbm: Double,
        txGainDbi: Double,
        rxGainDbi: Double,
        miscLossDb: Double,
        rxSensitivityDbm: Double
    ): LinkBudgetResult {
        val f = frequencyGhz.coerceAtLeast(0.001)
        val d = distanceKm.coerceAtLeast(0.001)
        val fspl = 20.0 * log10(d) + 20.0 * log10(f) + 92.45
        val eirp = txPowerDbm + txGainDbi - miscLossDb
        val rxDbm = eirp + rxGainDbi - fspl
        val margin = rxDbm - rxSensitivityDbm
        val status = when {
            margin >= 15.0 -> "Strong Link"
            margin >= 6.0 -> "Healthy Margin"
            margin >= 0.0 -> "Marginal"
            else -> "Link Down"
        }
        val maxDist = (d * 2.5).coerceAtLeast(0.5)
        val steps = 28
        val curve = (0..steps).map { i ->
            val dk = (0.02 + (maxDist - 0.02) * i.toDouble() / steps).coerceAtLeast(0.01)
            val loss = 20.0 * log10(dk) + 20.0 * log10(f) + 92.45
            dk to (eirp + rxGainDbi - loss)
        }
        return LinkBudgetResult(
            fsplDb = fspl,
            rxPowerDbm = rxDbm,
            eirpDbm = eirp,
            fadeMarginDb = margin,
            statusLabel = status,
            distanceCurve = curve
        )
    }

    fun computeShannonCapacityMbps(bandwidthMhz: Double, snrDb: Double): Double {
        val bHz = bandwidthMhz.coerceAtLeast(0.0001) * 1e6
        val snrLinear = 10.0.pow(snrDb / 10.0)
        return (bHz * (ln(1.0 + snrLinear) / ln(2.0))) / 1e6
    }

    fun computeMinHammingParityBits(dataBits: Int): Int {
        val k = dataBits.coerceAtLeast(1)
        var r = 1
        while ((1L shl r) < (k.toLong() + r + 1L) && r < 40) {
            r++
        }
        return r
    }

    fun formatCompactCount(n: Long): String = when {
        n >= 1_000_000_000L -> "${String.format("%.2f", n / 1e9)}B"
        n >= 1_000_000L -> "${String.format("%.2f", n / 1e6)}M"
        n >= 1_000L -> String.format("%,d", n)
        else -> n.toString()
    }

    fun formatEngCount(v: Double): String {
        if (!v.isFinite()) return "∞"
        val a = kotlin.math.abs(v)
        return when {
            a == 0.0 -> "0"
            a >= 1e12 -> "${String.format("%.2f", v / 1e12)}T"
            a >= 1e9 -> "${String.format("%.2f", v / 1e9)}G"
            a >= 1e6 -> "${String.format("%.2f", v / 1e6)}M"
            a >= 1e3 -> "${String.format("%.2f", v / 1e3)}k"
            a >= 1.0 -> String.format("%.2f", v).trimEnd('0').trimEnd('.')
            a >= 1e-3 -> "${String.format("%.2f", v * 1e3)}m"
            else -> String.format("%.2e", v)
        }
    }

    fun ceilLog2(n: Double): Int = ceil(ln(n.coerceAtLeast(1.0)) / ln(2.0)).toInt()
    fun floorLog2(n: Double): Int = floor(ln(n.coerceAtLeast(1.0)) / ln(2.0)).toInt()
}
