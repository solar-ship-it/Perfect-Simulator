package com.example.domain.calculators

import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * 20 Computer Science Engineering (CSE) and Networking Engineering formula calculators.
 * Integrated directly into EngineeringCalculators.all and CalculatorsScreen.
 */
object CseNetworkingCalculators {

    const val CAT_CSE = "CSE & Algorithms"
    const val CAT_NETWORKING = "Networking & Systems"

    val all: List<EngineeringCalculatorSpec> = listOf(
        // ─── CSE & Algorithms (11) ───────────────────────────────────────────
        EngineeringCalculatorSpec(
            "cse_amdahl_law", "Amdahl's Law Speedup", CAT_CSE,
            listOf(
                CalcInputField("parallelPct", "Parallel Fraction (P)", "%", 90.0),
                CalcInputField("cores", "Processor Cores (N)", "cores", 8.0)
            ),
            { m ->
                val p = ((m["parallelPct"] ?: 90.0) / 100.0).coerceIn(0.0, 0.9999)
                val n = (m["cores"] ?: 8.0).coerceAtLeast(1.0)
                val serial = 1.0 - p
                val speedup = 1.0 / (serial + p / n)
                val maxSpeedup = 1.0 / serial
                val eff = (speedup / n) * 100.0
                CalcOutput(
                    "Speedup = ${fmt(speedup)}×  |  Ceiling = ${fmt(maxSpeedup)}×",
                    "S(N) = 1 / ((1 - P) + P / N)",
                    listOf(
                        "Serial fraction = ${fmt(serial * 100)}%",
                        "Speedup at ${n.toInt()} cores = ${fmt(speedup)}× (efficiency ${fmt(eff)}%)",
                        "Infinite-core theoretical limit = ${fmt(maxSpeedup)}×"
                    )
                )
            }
        ),
        EngineeringCalculatorSpec(
            "cse_gustafson_law", "Gustafson's Scaled Speedup", CAT_CSE,
            listOf(
                CalcInputField("serialPct", "Serial Fraction (s)", "%", 10.0),
                CalcInputField("cores", "Processor Cores (N)", "cores", 16.0)
            ),
            { m ->
                val s = ((m["serialPct"] ?: 10.0) / 100.0).coerceIn(0.0, 1.0)
                val n = (m["cores"] ?: 16.0).coerceAtLeast(1.0)
                val speedup = n - s * (n - 1.0)
                val eff = (speedup / n) * 100.0
                CalcOutput(
                    "Scaled Speedup = ${fmt(speedup)}×  |  Eff = ${fmt(eff)}%",
                    "S(N) = N - s · (N - 1)",
                    listOf(
                        "Parallel workload scales linearly with problem size",
                        "Speedup = ${fmt(n)} - ${fmt(s)} × ${fmt(n - 1)} = ${fmt(speedup)}×"
                    )
                )
            }
        ),
        EngineeringCalculatorSpec(
            "cse_big_o_ops", "Big-O Runtime Estimator", CAT_CSE,
            listOf(
                CalcInputField("n", "Input Size (n)", "items", 10000.0),
                CalcInputField("opsPerSec", "CPU Throughput", "Mops/s", 100.0)
            ),
            { m ->
                val n = (m["n"] ?: 10000.0).coerceAtLeast(1.0)
                val rate = (m["opsPerSec"] ?: 100.0).coerceAtLeast(0.001) * 1e6
                val log2n = ln(n) / ln(2.0)
                val oN = n
                val oNLogN = n * log2n
                val oN2 = n * n
                val o2N = if (n > 100.0) Double.POSITIVE_INFINITY else 2.0.pow(n)
                CalcOutput(
                    "O(n log n) ≈ ${CseNetworkingEngine.formatDuration(oNLogN / rate)}  |  O(n²) ≈ ${CseNetworkingEngine.formatDuration(oN2 / rate)}",
                    "t = ops(n) / rate",
                    listOf(
                        "O(log n): ${fmt(log2n)} ops (${CseNetworkingEngine.formatDuration(log2n / rate)})",
                        "O(n): ${CseNetworkingEngine.formatEngCount(oN)} ops (${CseNetworkingEngine.formatDuration(oN / rate)})",
                        "O(n log n): ${CseNetworkingEngine.formatEngCount(oNLogN)} ops (${CseNetworkingEngine.formatDuration(oNLogN / rate)})",
                        "O(n²): ${CseNetworkingEngine.formatEngCount(oN2)} ops (${CseNetworkingEngine.formatDuration(oN2 / rate)})",
                        "O(2ⁿ): ${if (o2N.isFinite()) CseNetworkingEngine.formatEngCount(o2N) + " ops" else "Exceeds universe age"}"
                    )
                )
            }
        ),
        EngineeringCalculatorSpec(
            "cse_cpu_cpi_perf", "CPU Execution Time & CPI", CAT_CSE,
            listOf(
                CalcInputField("instructionsM", "Instruction Count", "M inst", 500.0),
                CalcInputField("cpi", "Avg Cycles / Inst (CPI)", "cyc", 1.4),
                CalcInputField("clockGhz", "Clock Frequency", "GHz", 3.2)
            ),
            { m ->
                val inst = (m["instructionsM"] ?: 500.0).coerceAtLeast(0.001) * 1e6
                val cpi = (m["cpi"] ?: 1.4).coerceAtLeast(0.05)
                val freqHz = (m["clockGhz"] ?: 3.2).coerceAtLeast(0.001) * 1e9
                val cycles = inst * cpi
                val timeSec = cycles / freqHz
                val mips = (freqHz / cpi) / 1e6
                CalcOutput(
                    "Time = ${CseNetworkingEngine.formatDuration(timeSec)}  |  ${fmt(mips)} MIPS",
                    "T = (IC · CPI) / f_clk,  MIPS = f_clk / (CPI · 10⁶)",
                    listOf(
                        "Total clock cycles = ${CseNetworkingEngine.formatEngCount(cycles)}",
                        "Execution time = ${CseNetworkingEngine.formatDuration(timeSec)}",
                        "Throughput = ${fmt(mips)} MIPS"
                    )
                )
            }
        ),
        EngineeringCalculatorSpec(
            "cse_cache_amat", "Cache AMAT & Miss Penalty", CAT_CSE,
            listOf(
                CalcInputField("l1HitNs", "L1 Hit Time", "ns", 1.0),
                CalcInputField("l1MissPct", "L1 Miss Rate", "%", 5.0),
                CalcInputField("l2HitNs", "L2 Hit Time", "ns", 4.0),
                CalcInputField("l2MissPct", "L2 Local Miss Rate", "%", 20.0),
                CalcInputField("ramNs", "Main RAM Latency", "ns", 65.0)
            ),
            { m ->
                val l1h = (m["l1HitNs"] ?: 1.0).coerceAtLeast(0.01)
                val l1m = ((m["l1MissPct"] ?: 5.0) / 100.0).coerceIn(0.0, 1.0)
                val l2h = (m["l2HitNs"] ?: 4.0).coerceAtLeast(0.01)
                val l2m = ((m["l2MissPct"] ?: 20.0) / 100.0).coerceIn(0.0, 1.0)
                val ram = (m["ramNs"] ?: 65.0).coerceAtLeast(1.0)
                val amatL2 = l2h + l2m * ram
                val amat = l1h + l1m * amatL2
                val globalMissPct = l1m * l2m * 100.0
                CalcOutput(
                    "AMAT = ${fmt(amat)} ns  |  Global Miss = ${fmt(globalMissPct)}%",
                    "AMAT = T_L1 + MR_L1 · (T_L2 + MR_L2 · T_RAM)",
                    listOf(
                        "L2 effective access time = ${fmt(amatL2)} ns",
                        "Overall AMAT = ${fmt(amat)} ns",
                        "DRAM access probability = ${fmt(globalMissPct)}%"
                    )
                )
            }
        ),
        EngineeringCalculatorSpec(
            "cse_memory_bandwidth", "DRAM Memory Bandwidth", CAT_CSE,
            listOf(
                CalcInputField("dataRateMTs", "Data Rate (DDR)", "MT/s", 5600.0),
                CalcInputField("busBits", "Bus Width / Channel", "bits", 64.0),
                CalcInputField("channels", "Memory Channels", "ch", 2.0),
                CalcInputField("effPct", "Bus Efficiency", "%", 80.0)
            ),
            { m ->
                val mts = (m["dataRateMTs"] ?: 5600.0).coerceAtLeast(1.0)
                val busBytes = (m["busBits"] ?: 64.0).coerceAtLeast(1.0) / 8.0
                val ch = (m["channels"] ?: 2.0).coerceAtLeast(1.0)
                val eff = ((m["effPct"] ?: 80.0) / 100.0).coerceIn(0.05, 1.0)
                val peakGBs = (mts * 1e6 * busBytes * ch) / 1e9
                val realGBs = peakGBs * eff
                CalcOutput(
                    "Peak = ${fmt(peakGBs)} GB/s  |  Real ≈ ${fmt(realGBs)} GB/s",
                    "BW = (MT/s) · (width / 8) · channels",
                    listOf(
                        "Bytes per transfer per channel = ${fmt(busBytes)} B",
                        "Theoretical peak = ${fmt(peakGBs)} GB/s (${fmt(peakGBs * 8)} Gbps)",
                        "Practical @ ${fmt(eff * 100)}% = ${fmt(realGBs)} GB/s"
                    )
                )
            }
        ),
        EngineeringCalculatorSpec(
            "cse_raid_capacity", "RAID Capacity & Redundancy", CAT_CSE,
            listOf(
                CalcInputField("raidLevel", "RAID (0, 1, 5, 6, 10)", "", 5.0),
                CalcInputField("drives", "Drive Count (N)", "disks", 4.0),
                CalcInputField("diskTb", "Single Drive Size", "TB", 4.0)
            ),
            { m ->
                val level = (m["raidLevel"] ?: 5.0).toInt()
                val n = (m["drives"] ?: 4.0).toInt().coerceAtLeast(2)
                val sizeTb = (m["diskTb"] ?: 4.0).coerceAtLeast(0.1)
                val rawTb = n * sizeTb
                val (usableTb, faults, label) = when (level) {
                    0 -> Triple(rawTb, 0, "RAID 0 (Striping)")
                    1 -> Triple(sizeTb, n - 1, "RAID 1 (Mirroring)")
                    5 -> Triple(max(0, n - 1) * sizeTb, if (n >= 3) 1 else 0, "RAID 5 (Single Parity)")
                    6 -> Triple(max(0, n - 2) * sizeTb, if (n >= 4) 2 else 0, "RAID 6 (Dual Parity)")
                    10 -> Triple((n / 2) * sizeTb, if (n >= 4) 1 else 0, "RAID 10 (Mirror + Stripe)")
                    else -> Triple(max(0, n - 1) * sizeTb, 1, "RAID 5 (Default)")
                }
                val eff = if (rawTb > 0) (usableTb / rawTb) * 100.0 else 0.0
                CalcOutput(
                    "Usable = ${fmt(usableTb)} TB (${fmt(eff)}%)  |  Faults = $faults",
                    "Efficiency = Usable / (N · DriveSize)",
                    listOf(
                        "$label with $n × ${fmt(sizeTb)} TB = ${fmt(rawTb)} TB raw",
                        "Usable space ≈ ${fmt(usableTb)} TB (${fmt(usableTb * 0.9095)} TiB)",
                        "Guaranteed drive failures survived: $faults"
                    )
                )
            }
        ),
        EngineeringCalculatorSpec(
            "cse_entropy_huffman", "Shannon Entropy & Compression", CAT_CSE,
            listOf(
                CalcInputField("alphabet", "Alphabet Size (M)", "symbols", 26.0),
                CalcInputField("pDominant", "Most Common Prob.", "%", 35.0),
                CalcInputField("rawSizeKb", "Message Length", "KB", 100.0)
            ),
            { m ->
                val mSize = (m["alphabet"] ?: 26.0).toInt().coerceIn(2, 256)
                val p1 = ((m["pDominant"] ?: 35.0) / 100.0).coerceIn(1.0 / mSize, 0.999)
                val pRest = (1.0 - p1) / (mSize - 1)
                val h = -(p1 * ln(p1) / ln(2.0) + (mSize - 1) * pRest * ln(pRest) / ln(2.0))
                val hMax = ln(mSize.toDouble()) / ln(2.0)
                val redundancy = (1.0 - h / hMax) * 100.0
                val minBytes = ((m["rawSizeKb"] ?: 100.0) * 1000.0 * (h / 8.0))
                CalcOutput(
                    "H = ${fmt(h)} bits/sym  |  Min Size ≈ ${fmt(minBytes / 1000.0)} KB",
                    "H(X) = -Σ p(x) · log₂(p(x))",
                    listOf(
                        "Max uniform entropy = ${fmt(hMax)} bits/symbol",
                        "Information redundancy = ${fmt(redundancy)}%",
                        "Theoretical compressed lower bound ≈ ${fmt(minBytes / 1000.0)} KB"
                    )
                )
            }
        ),
        EngineeringCalculatorSpec(
            "cse_storage_lifespan", "SSD Endurance (TBW / DWPD)", CAT_CSE,
            listOf(
                CalcInputField("capGb", "SSD Capacity", "GB", 1000.0),
                CalcInputField("tbw", "Rated Endurance (TBW)", "TB", 600.0),
                CalcInputField("dailyWriteGb", "Daily Host Writes", "GB/day", 120.0),
                CalcInputField("waf", "Write Amplification (WAF)", "", 1.5)
            ),
            { m ->
                val cap = (m["capGb"] ?: 1000.0).coerceAtLeast(1.0)
                val tbwGb = (m["tbw"] ?: 600.0).coerceAtLeast(1.0) * 1000.0
                val daily = (m["dailyWriteGb"] ?: 120.0).coerceAtLeast(0.1)
                val waf = (m["waf"] ?: 1.5).coerceAtLeast(1.0)
                val actualDaily = daily * waf
                val years = tbwGb / (actualDaily * 365.25)
                val dwpd5Yr = tbwGb / (cap * 5.0 * 365.25)
                CalcOutput(
                    "Est. Life ≈ ${fmt(years)} yrs  |  5-yr DWPD = ${fmt(dwpd5Yr)}",
                    "Years = (TBW · 1000) / (GB/day · WAF · 365.25)",
                    listOf(
                        "Effective NAND writes/day = ${fmt(actualDaily)} GB",
                        "Estimated lifespan = ${fmt(years)} years",
                        "5-year Drive Writes Per Day rating = ${fmt(dwpd5Yr)} DWPD"
                    )
                )
            }
        ),
        EngineeringCalculatorSpec(
            "cse_availability_sla", "SLA Uptime & Downtime Budget", CAT_CSE,
            listOf(
                CalcInputField("uptimePct", "Availability Target", "%", 99.99)
            ),
            { m ->
                val pct = (m["uptimePct"] ?: 99.99).coerceIn(50.0, 99.99999)
                val downFrac = (100.0 - pct) / 100.0
                val yearSec = 365.25 * 86400.0 * downFrac
                val monthSec = (365.25 / 12.0) * 86400.0 * downFrac
                val weekSec = 7.0 * 86400.0 * downFrac
                val daySec = 86400.0 * downFrac
                CalcOutput(
                    "Yr: ${CseNetworkingEngine.formatDuration(yearSec)}  |  Mo: ${CseNetworkingEngine.formatDuration(monthSec)}",
                    "Downtime = Period · (1 - Availability)",
                    listOf(
                        "Per Year: ${CseNetworkingEngine.formatDuration(yearSec)}",
                        "Per Month: ${CseNetworkingEngine.formatDuration(monthSec)}",
                        "Per Week: ${CseNetworkingEngine.formatDuration(weekSec)}",
                        "Per Day: ${CseNetworkingEngine.formatDuration(daySec)}"
                    )
                )
            }
        ),
        EngineeringCalculatorSpec(
            "cse_hash_collision", "Hash Collision (Birthday Paradox)", CAT_CSE,
            listOf(
                CalcInputField("bits", "Hash Digest Size", "bits", 64.0),
                CalcInputField("itemsM", "Generated Items (n)", "million", 10.0)
            ),
            { m ->
                val b = (m["bits"] ?: 64.0).coerceIn(4.0, 512.0)
                val n = (m["itemsM"] ?: 10.0).coerceAtLeast(1e-6) * 1e6
                val space = 2.0.pow(min(b, 500.0))
                val fiftyPctItems = 1.1774 * 2.0.pow(b / 2.0)
                val exponent = -(n * (n - 1.0)) / (2.0 * space)
                val probPct = if (exponent < -50.0) 100.0 else (1.0 - exp(exponent)) * 100.0
                CalcOutput(
                    "P(coll) ≈ ${if (probPct < 0.001) String.format("%.3e%%", probPct) else "${fmt(probPct)}%"}  |  50% @ ${CseNetworkingEngine.formatEngCount(fiftyPctItems)}",
                    "P ≈ 1 - e^(-n² / 2^(b+1))",
                    listOf(
                        "50% collision threshold ≈ ${CseNetworkingEngine.formatEngCount(fiftyPctItems)} items",
                        "Collision probability at n = ${CseNetworkingEngine.formatEngCount(n)}: ${if (probPct < 0.001) String.format("%.4e%%", probPct) else "${fmt(probPct)}%"}"
                    )
                )
            }
        ),

        // ─── Networking & Systems (9) ────────────────────────────────────────
        EngineeringCalculatorSpec(
            "net_bdp_tcp_window", "TCP Bandwidth-Delay Product", CAT_NETWORKING,
            listOf(
                CalcInputField("bwMbps", "Link Bandwidth", "Mbps", 1000.0),
                CalcInputField("rttMs", "Round-Trip Time (RTT)", "ms", 40.0),
                CalcInputField("winKb", "Configured TCP Window", "KB", 64.0)
            ),
            { m ->
                val bwBps = (m["bwMbps"] ?: 1000.0).coerceAtLeast(0.001) * 1e6
                val rttSec = (m["rttMs"] ?: 40.0).coerceAtLeast(0.001) / 1000.0
                val bdpBytes = (bwBps * rttSec) / 8.0
                val winBytes = (m["winKb"] ?: 64.0).coerceAtLeast(1.0) * 1024.0
                val maxTcpMbps = ((winBytes * 8.0) / rttSec) / 1e6
                val winScale = max(0, CseNetworkingEngine.ceilLog2(bdpBytes / 65535.0))
                CalcOutput(
                    "BDP = ${fmt(bdpBytes / 1024.0)} KB  |  Max TCP = ${fmt(min(maxTcpMbps, bwBps / 1e6))} Mbps",
                    "BDP = BW · RTT,  R_max = Window / RTT",
                    listOf(
                        "Required TCP window = ${fmt(bdpBytes / 1024.0)} KB (${fmt(bdpBytes / 1048576.0)} MB)",
                        "Min RFC 7323 window scale shift = $winScale",
                        "Single-stream throughput with ${fmt(winBytes / 1024.0)} KB window = ${fmt(maxTcpMbps)} Mbps"
                    )
                )
            }
        ),
        EngineeringCalculatorSpec(
            "net_shannon_nyquist", "Shannon & Nyquist Capacity", CAT_NETWORKING,
            listOf(
                CalcInputField("bwMhz", "Channel Bandwidth (B)", "MHz", 20.0),
                CalcInputField("snrDb", "Signal-to-Noise (SNR)", "dB", 25.0),
                CalcInputField("levels", "Nyquist Levels (M)", "QAM/PAM", 64.0)
            ),
            { m ->
                val b = (m["bwMhz"] ?: 20.0).coerceAtLeast(0.001)
                val snrDb = m["snrDb"] ?: 25.0
                val levels = (m["levels"] ?: 64.0).coerceAtLeast(2.0)
                val shannonMbps = CseNetworkingEngine.computeShannonCapacityMbps(b, snrDb)
                val nyquistMbps = 2.0 * b * (ln(levels) / ln(2.0))
                val specEff = shannonMbps / b
                CalcOutput(
                    "Shannon = ${fmt(shannonMbps)} Mbps  |  Nyquist = ${fmt(nyquistMbps)} Mbps",
                    "C = B·log₂(1 + SNR),  R_max = 2B·log₂(M)",
                    listOf(
                        "Shannon limit = ${fmt(shannonMbps)} Mbps (${fmt(specEff)} bps/Hz)",
                        "Noiseless Nyquist (${levels.toInt()}-level) = ${fmt(nyquistMbps)} Mbps",
                        "SNR linear ratio = ${fmt(10.0.pow(snrDb / 10.0))}"
                    )
                )
            }
        ),
        EngineeringCalculatorSpec(
            "net_fspl_link_budget", "RF Free-Space Path Loss (FSPL)", CAT_NETWORKING,
            listOf(
                CalcInputField("freqGhz", "Carrier Frequency", "GHz", 5.8),
                CalcInputField("distKm", "Link Distance", "km", 2.0),
                CalcInputField("txDbm", "Tx Power", "dBm", 20.0),
                CalcInputField("txGain", "Tx Antenna Gain", "dBi", 15.0),
                CalcInputField("rxGain", "Rx Antenna Gain", "dBi", 15.0),
                CalcInputField("losses", "Cable / Misc Loss", "dB", 3.0)
            ),
            { m ->
                val res = CseNetworkingEngine.computeLinkBudget(
                    frequencyGhz = m["freqGhz"] ?: 5.8,
                    distanceKm = m["distKm"] ?: 2.0,
                    txPowerDbm = m["txDbm"] ?: 20.0,
                    txGainDbi = m["txGain"] ?: 15.0,
                    rxGainDbi = m["rxGain"] ?: 15.0,
                    miscLossDb = m["losses"] ?: 3.0,
                    rxSensitivityDbm = -75.0
                )
                CalcOutput(
                    "FSPL = ${fmt(res.fsplDb)} dB  |  Rx = ${fmt(res.rxPowerDbm)} dBm",
                    "FSPL = 20·log₁₀(d_km) + 20·log₁₀(f_GHz) + 92.45",
                    listOf(
                        "EIRP = ${fmt(res.eirpDbm)} dBm",
                        "Free-space path loss = ${fmt(res.fsplDb)} dB",
                        "Received power = ${fmt(res.rxPowerDbm)} dBm (${res.statusLabel} vs -75 dBm)"
                    )
                )
            }
        ),
        EngineeringCalculatorSpec(
            "net_ethernet_overhead", "Ethernet & IP Packet Overhead", CAT_NETWORKING,
            listOf(
                CalcInputField("linkMbps", "Line Rate", "Mbps", 1000.0),
                CalcInputField("payloadB", "App Payload", "bytes", 1460.0),
                CalcInputField("l2l4HdrB", "L2+IP+TCP Headers", "bytes", 58.0),
                CalcInputField("vlanTag", "VLAN Tags (0/1/2)", "tags", 0.0)
            ),
            { m ->
                val lineBps = (m["linkMbps"] ?: 1000.0).coerceAtLeast(0.01) * 1e6
                val payload = (m["payloadB"] ?: 1460.0).coerceAtLeast(1.0)
                val hdr = (m["l2l4HdrB"] ?: 58.0).coerceAtLeast(0.0) + (m["vlanTag"] ?: 0.0).coerceIn(0.0, 2.0) * 4.0
                val l1Framing = 20.0 // 8B preamble/SFD + 12B IFG
                val wireBytes = payload + hdr + l1Framing
                val effPct = (payload / wireBytes) * 100.0
                val overheadPct = 100.0 - effPct
                val pps = lineBps / (wireBytes * 8.0)
                val goodputMbps = (lineBps * (payload / wireBytes)) / 1e6
                CalcOutput(
                    "Goodput = ${fmt(goodputMbps)} Mbps  |  Overhead = ${fmt(overheadPct)}%",
                    "Eff = Payload / (Payload + Headers + 20B L1)",
                    listOf(
                        "On-wire frame + IFG = ${fmt(wireBytes)} bytes",
                        "Packet rate = ${CseNetworkingEngine.formatEngCount(pps)} pps",
                        "Goodput = ${fmt(goodputMbps)} Mbps (${fmt(effPct)}% efficiency)"
                    )
                )
            }
        ),
        EngineeringCalculatorSpec(
            "net_queue_mm1", "M/M/1 Queue Latency & Util", CAT_NETWORKING,
            listOf(
                CalcInputField("arrivalRps", "Arrival Rate (λ)", "req/s", 80.0),
                CalcInputField("serviceRps", "Service Rate (µ)", "req/s", 100.0)
            ),
            { m ->
                val lam = (m["arrivalRps"] ?: 80.0).coerceAtLeast(0.01)
                val mu = (m["serviceRps"] ?: 100.0).coerceAtLeast(0.02)
                val rho = lam / mu
                if (rho >= 1.0) {
                    CalcOutput(
                        "UNSTABLE (ρ = ${fmt(rho * 100)}% ≥ 100%)",
                        "ρ = λ / µ  (requires λ < µ)",
                        listOf("Queue grows unboundedly when arrival rate meets or exceeds service rate.")
                    )
                } else {
                    val wSec = 1.0 / (mu - lam)
                    val wqSec = rho / (mu - lam)
                    val lq = (rho * rho) / (1.0 - rho)
                    val lSys = rho / (1.0 - rho)
                    CalcOutput(
                        "ρ = ${fmt(rho * 100)}%  |  Wait Wq = ${CseNetworkingEngine.formatDuration(wqSec)}",
                        "Wq = ρ / (µ - λ),  W = 1 / (µ - λ),  Lq = ρ² / (1 - ρ)",
                        listOf(
                            "Utilization ρ = ${fmt(rho * 100)}%",
                            "Avg queue wait Wq = ${CseNetworkingEngine.formatDuration(wqSec)}",
                            "Total response time W = ${CseNetworkingEngine.formatDuration(wSec)}",
                            "Avg items waiting Lq = ${fmt(lq)} (in system L = ${fmt(lSys)})"
                        )
                    )
                }
            }
        ),
        EngineeringCalculatorSpec(
            "net_fiber_loss_budget", "Optical Fiber Loss Budget", CAT_NETWORKING,
            listOf(
                CalcInputField("lengthKm", "Fiber Distance", "km", 10.0),
                CalcInputField("attnDbKm", "Attenuation (1310/1550nm)", "dB/km", 0.35),
                CalcInputField("splices", "Fusion Splices (0.1 dB)", "cnt", 4.0),
                CalcInputField("connectors", "Connectors (0.5 dB)", "cnt", 2.0),
                CalcInputField("txDbm", "SFP Tx Power", "dBm", -2.0),
                CalcInputField("marginDb", "Safety Margin", "dB", 3.0)
            ),
            { m ->
                val len = (m["lengthKm"] ?: 10.0).coerceAtLeast(0.0)
                val attn = (m["attnDbKm"] ?: 0.35).coerceAtLeast(0.0)
                val splices = (m["splices"] ?: 4.0).coerceAtLeast(0.0)
                val conns = (m["connectors"] ?: 2.0).coerceAtLeast(0.0)
                val tx = m["txDbm"] ?: -2.0
                val margin = (m["marginDb"] ?: 3.0).coerceAtLeast(0.0)
                val fiberLoss = len * attn
                val totalLoss = fiberLoss + splices * 0.1 + conns * 0.5 + margin
                val rxDbm = tx - totalLoss
                CalcOutput(
                    "Total Loss = ${fmt(totalLoss)} dB  |  Rx = ${fmt(rxDbm)} dBm",
                    "Loss = (L·α) + 0.1·Splices + 0.5·Conns + Margin",
                    listOf(
                        "Fiber attenuation = ${fmt(fiberLoss)} dB",
                        "Splice + connector loss = ${fmt(splices * 0.1 + conns * 0.5)} dB",
                        "Estimated Rx power = ${fmt(rxDbm)} dBm (incl. ${fmt(margin)} dB margin)"
                    )
                )
            }
        ),
        EngineeringCalculatorSpec(
            "net_voip_bandwidth", "VoIP Codec & Call Bandwidth", CAT_NETWORKING,
            listOf(
                CalcInputField("codecKbps", "Codec Bitrate (64=G.711, 8=G.729)", "kbps", 64.0),
                CalcInputField("calls", "Concurrent Calls", "calls", 25.0),
                CalcInputField("ppsPerCall", "Packets / Sec / Call", "pps", 50.0)
            ),
            { m ->
                val codecKbps = (m["codecKbps"] ?: 64.0).coerceAtLeast(1.0)
                val calls = (m["calls"] ?: 25.0).coerceAtLeast(1.0)
                val pps = (m["ppsPerCall"] ?: 50.0).coerceAtLeast(1.0)
                val headerBytes = 78.0 // Eth(18)+IP(20)+UDP(8)+RTP(12)+L1(20)
                val payloadBytes = (codecKbps * 1000.0 / 8.0) / pps
                val perCallKbps = ((payloadBytes + headerBytes) * 8.0 * pps) / 1000.0
                val totalMbps = (perCallKbps * calls) / 1000.0
                CalcOutput(
                    "Total = ${fmt(totalMbps)} Mbps  |  ${fmt(perCallKbps)} kbps/call",
                    "BW_call = (Payload + 78B L1–RTP) · 8 · PPS",
                    listOf(
                        "Voice payload per packet = ${fmt(payloadBytes)} bytes",
                        "Per-call wire bandwidth = ${fmt(perCallKbps)} kbps",
                        "${calls.toInt()} calls total = ${fmt(totalMbps)} Mbps (${fmt(pps * calls)} pps)"
                    )
                )
            }
        ),
        EngineeringCalculatorSpec(
            "net_crc_hamming", "Hamming Code Parity Bits", CAT_NETWORKING,
            listOf(
                CalcInputField("dataBits", "Data Bits (k)", "bits", 8.0)
            ),
            { m ->
                val k = (m["dataBits"] ?: 8.0).toInt().coerceIn(1, 4096)
                val r = CseNetworkingEngine.computeMinHammingParityBits(k)
                val n = k + r
                val ratePct = (k.toDouble() / n.toDouble()) * 100.0
                CalcOutput(
                    "Parity r = $r bits  |  Hamming($n, $k)",
                    "2^r ≥ k + r + 1",
                    listOf(
                        "Minimum SEC parity bits = $r (total codeword n = $n bits)",
                        "Code rate = ${fmt(ratePct)}% (overhead ${fmt(100.0 - ratePct)}%)",
                        "SECDED (+1 overall parity bit) = ${n + 1} bits"
                    )
                )
            }
        ),
        EngineeringCalculatorSpec(
            "net_subnet_hosts", "Quick CIDR Subnet & Hosts", CAT_NETWORKING,
            listOf(
                CalcInputField("prefix", "CIDR Prefix Length", "/0–32", 24.0)
            ),
            { m ->
                val p = (m["prefix"] ?: 24.0).toInt().coerceIn(0, 32)
                val info = CseNetworkingEngine.analyzeSubnet("192.168.1.0", p)!!
                val subnetsInC = if (p >= 24) 1L shl (p - 24) else 0L
                CalcOutput(
                    "${CseNetworkingEngine.formatCompactCount(info.usableHosts)} hosts  |  ${info.subnetMask}",
                    "Usable = 2^(32 - prefix) - 2",
                    listOf(
                        "Subnet mask = ${info.subnetMask} (wildcard ${info.wildcardMask})",
                        "Total addresses = ${CseNetworkingEngine.formatCompactCount(info.totalAddresses)}",
                        "Usable hosts = ${CseNetworkingEngine.formatCompactCount(info.usableHosts)}" +
                            if (subnetsInC > 0) " ($subnetsInC subnets per /24)" else ""
                    )
                )
            }
        )
    )

    private fun fmt(v: Double): String =
        if (!v.isFinite()) "—"
        else String.format("%.3f", v).trimEnd('0').trimEnd('.')
}
