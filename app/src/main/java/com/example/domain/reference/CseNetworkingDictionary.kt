package com.example.domain.reference

/**
 * Computer Science Engineering (CSE) and Networking Engineering reference terms
 * merged into ElectricalDictionary.entries.
 */
object CseNetworkingDictionary {

    val entries: List<DictionaryEntry> = listOf(
        // ─── CSE & Algorithms ────────────────────────────────────────────────
        DictionaryEntry(
            id = "cse_amdahl_law",
            term = "Amdahl's Law",
            symbolOrAbbr = "S(N)",
            unit = "× speedup",
            category = DictionaryCategory.CSE_ALGORITHMS,
            definition = "Predicts the maximum theoretical speedup of a fixed-size workload when a fraction P can run in parallel across N processors.",
            formula = "S(N) = 1 / ((1 - P) + P / N)",
            practicalNote = "Even with infinite cores, 5% serial code caps total speedup at 20×.",
            relatedTerms = listOf("Gustafson's Law", "CPI", "Big-O Notation")
        ),
        DictionaryEntry(
            id = "cse_gustafson_law",
            term = "Gustafson's Law",
            symbolOrAbbr = "S(N)",
            unit = "× speedup",
            category = DictionaryCategory.CSE_ALGORITHMS,
            definition = "Scaled speedup law showing that larger problem sizes allow parallel systems to maintain high efficiency as core count grows.",
            formula = "S(N) = N - s · (N - 1)",
            practicalNote = "Complements Amdahl's Law for HPC and distributed data workloads.",
            relatedTerms = listOf("Amdahl's Law", "Throughput")
        ),
        DictionaryEntry(
            id = "cse_big_o",
            term = "Big-O Notation",
            symbolOrAbbr = "O(f(n))",
            unit = "ops",
            category = DictionaryCategory.CSE_ALGORITHMS,
            definition = "Asymptotic upper bound describing how algorithm runtime or memory grows as input size n approaches infinity.",
            formula = "T(n) ≤ c · f(n) for n ≥ n₀",
            practicalNote = "Prefer O(n log n) or O(n) over O(n²) when n exceeds tens of thousands.",
            relatedTerms = listOf("Hash Table", "Binary Search", "Entropy")
        ),
        DictionaryEntry(
            id = "cse_amat",
            term = "Average Memory Access Time",
            symbolOrAbbr = "AMAT",
            unit = "ns / cycles",
            category = DictionaryCategory.CSE_ALGORITHMS,
            definition = "Expected memory latency accounting for fast cache hits and slower cache-miss penalties across L1, L2, L3, and DRAM.",
            formula = "AMAT = HitTime + MissRate × MissPenalty",
            practicalNote = "Reducing L1 miss rate by 1% often outperforms raising clock speed slightly.",
            relatedTerms = listOf("CPU Cache", "DRAM", "CPI")
        ),
        DictionaryEntry(
            id = "cse_cpi",
            term = "Cycles Per Instruction",
            symbolOrAbbr = "CPI",
            unit = "cycles/inst",
            category = DictionaryCategory.CSE_ALGORITHMS,
            definition = "Average number of processor clock cycles required to retire one machine instruction.",
            formula = "ExecTime = (IC × CPI) / f_clk",
            practicalNote = "Modern superscalar CPUs achieve CPI < 1.0 (IPC > 1.0) on pipelined code.",
            relatedTerms = listOf("Amdahl's Law", "Average Memory Access Time")
        ),
        DictionaryEntry(
            id = "cse_twos_complement",
            term = "Two's Complement",
            symbolOrAbbr = "2's Comp",
            unit = "signed bits",
            category = DictionaryCategory.CSE_ALGORITHMS,
            definition = "Standard binary representation of signed integers where negation inverts all bits and adds 1, allowing unified add/sub hardware.",
            formula = "Range (W bits): -2^(W-1) to +2^(W-1) - 1",
            practicalNote = "Eliminates negative zero and simplifies ALU adder design.",
            relatedTerms = listOf("IEEE 754 Floating-Point", "Bitwise Operations")
        ),
        DictionaryEntry(
            id = "cse_ieee754",
            term = "IEEE 754 Floating-Point",
            symbolOrAbbr = "FP32 / FP64",
            unit = "bits",
            category = DictionaryCategory.CSE_ALGORITHMS,
            definition = "Binary floating-point standard packing sign, biased exponent, and normalized mantissa into 32-bit or 64-bit words.",
            formula = "V = (-1)^S × (1.M) × 2^(E - bias)",
            practicalNote = "FP32 uses bias 127 (7 decimal digits); 0.1 cannot be represented exactly in binary.",
            relatedTerms = listOf("Two's Complement", "Endianness")
        ),
        DictionaryEntry(
            id = "cse_endianness",
            term = "Endianness",
            symbolOrAbbr = "BE / LE",
            unit = "byte order",
            category = DictionaryCategory.CSE_ALGORITHMS,
            definition = "Ordering of bytes within multi-byte integers: Big-Endian puts MSB first (network byte order), Little-Endian puts LSB first (x86/ARM).",
            formula = "0x12345678 → BE: 12 34 56 78 | LE: 78 56 34 12",
            practicalNote = "Always convert with htons/ntohl when serializing IP/TCP header fields.",
            relatedTerms = listOf("IPv4", "TCP", "IEEE 754 Floating-Point")
        ),
        DictionaryEntry(
            id = "cse_shannon_entropy",
            term = "Shannon Entropy",
            symbolOrAbbr = "H(X)",
            unit = "bits/sym",
            category = DictionaryCategory.CSE_ALGORITHMS,
            definition = "Minimum average number of bits per symbol required to losslessly encode a discrete information source.",
            formula = "H(X) = -Σ p(x) · log₂(p(x))",
            practicalNote = "Sets the theoretical lower bound for Huffman, LZ77, and Zstandard compression.",
            relatedTerms = listOf("Huffman Coding", "Shannon-Hartley Theorem")
        ),
        DictionaryEntry(
            id = "cse_hash_collision",
            term = "Hash Collision & Birthday Bound",
            symbolOrAbbr = "SHA / CRC",
            unit = "bits",
            category = DictionaryCategory.CSE_ALGORITHMS,
            definition = "Occurs when two distinct inputs map to the same digest; probability reaches 50% near √(2^b) samples by the Birthday Paradox.",
            formula = "n₅₀ ≈ 1.1774 × 2^(b / 2)",
            practicalNote = "A 64-bit hash hits ~50% collision risk after ~5 billion items; use SHA-256 for security.",
            relatedTerms = listOf("CRC", "Big-O Notation")
        ),
        DictionaryEntry(
            id = "cse_raid",
            term = "RAID Storage Array",
            symbolOrAbbr = "RAID 0/1/5/6/10",
            unit = "TB / IOPS",
            category = DictionaryCategory.CSE_ALGORITHMS,
            definition = "Redundant Array of Independent Disks combining striping, mirroring, or parity to trade capacity for fault tolerance and speed.",
            formula = "RAID 5 usable = (N - 1) × DiskSize",
            practicalNote = "RAID is for availability, never a replacement for off-site backups.",
            relatedTerms = listOf("SSD Endurance (TBW/DWPD)", "SLA Availability")
        ),
        DictionaryEntry(
            id = "cse_ssd_endurance",
            term = "SSD Endurance (TBW / DWPD)",
            symbolOrAbbr = "TBW / DWPD",
            unit = "TB / writes·day",
            category = DictionaryCategory.CSE_ALGORITHMS,
            definition = "Total Terabytes Written and Drive Writes Per Day ratings indicating how many erase/program cycles flash NAND can sustain.",
            formula = "Years = (TBW × 1000) / (GB/day × WAF × 365.25)",
            practicalNote = "Higher write amplification (WAF) from small random writes shortens SSD lifespan.",
            relatedTerms = listOf("RAID Storage Array")
        ),
        DictionaryEntry(
            id = "cse_sla",
            term = "SLA Availability",
            symbolOrAbbr = "99.9%–99.999%",
            unit = "% uptime",
            category = DictionaryCategory.CSE_ALGORITHMS,
            definition = "Service-Level Agreement uptime target defining the maximum permissible downtime per month or year.",
            formula = "Downtime = Period × (1 - Availability)",
            practicalNote = "Five nines (99.999%) permits only 5.26 minutes of downtime per year.",
            relatedTerms = listOf("M/M/1 Queue", "Load Balancing")
        ),
        DictionaryEntry(
            id = "cse_deadlock",
            term = "Deadlock",
            symbolOrAbbr = "Coffman",
            unit = "state",
            category = DictionaryCategory.CSE_ALGORITHMS,
            definition = "Concurrency failure where two or more threads wait indefinitely for locks held by one another.",
            formula = "Mutual Exclusion + Hold & Wait + No Preemption + Circular Wait",
            practicalNote = "Break circular wait by always acquiring multiple locks in a strict global order.",
            relatedTerms = listOf("Mutex & Semaphore", "Thread")
        ),
        DictionaryEntry(
            id = "cse_acid",
            term = "ACID Transactions",
            symbolOrAbbr = "ACID",
            unit = "DB property",
            category = DictionaryCategory.CSE_ALGORITHMS,
            definition = "Atomicity, Consistency, Isolation, and Durability guarantees ensuring reliable database updates despite crashes or concurrency.",
            formula = "All-or-nothing commit + WAL durability",
            practicalNote = "Relational databases like PostgreSQL enforce ACID via write-ahead logs (WAL) and MVCC.",
            relatedTerms = listOf("Deadlock", "CAP Theorem")
        ),
        DictionaryEntry(
            id = "cse_cap",
            term = "CAP Theorem",
            symbolOrAbbr = "C / A / P",
            unit = "distributed",
            category = DictionaryCategory.CSE_ALGORITHMS,
            definition = "During a network partition (P), a distributed data store can guarantee either strong Consistency (C) or full Availability (A), not both.",
            formula = "P ⇒ Choose CP or AP",
            practicalNote = "Example: Raft/etcd are CP; Dynamo-style eventual stores are AP.",
            relatedTerms = listOf("ACID Transactions", "SLA Availability")
        ),
        DictionaryEntry(
            id = "cse_bitwise",
            term = "Bitwise Operations",
            symbolOrAbbr = "& | ^ ~ << >>",
            unit = "mask",
            category = DictionaryCategory.CSE_ALGORITHMS,
            definition = "CPU-level boolean and shift operations applied independently to each bit position for flags, masks, CRC, and subnet calculations.",
            formula = "Clear bit k: x & ~(1 << k)  |  Set bit k: x | (1 << k)",
            practicalNote = "IPv4 Network ID is computed as IP & SubnetMask using bitwise AND.",
            relatedTerms = listOf("Two's Complement", "CIDR Subnetting")
        ),
        DictionaryEntry(
            id = "cse_base64",
            term = "Base64 Encoding",
            symbolOrAbbr = "B64",
            unit = "+33% size",
            category = DictionaryCategory.CSE_ALGORITHMS,
            definition = "Encodes arbitrary binary bytes into 64 printable ASCII characters by mapping every 3 bytes (24 bits) into 4 six-bit symbols.",
            formula = "Output chars = 4 × ceil(bytes / 3)",
            practicalNote = "Used in MIME email, JWT tokens, PEM certificates, and JSON binary payloads.",
            relatedTerms = listOf("UTF-8 & ASCII", "TLS / HTTPS")
        ),

        // ─── Networking & Protocols ──────────────────────────────────────────
        DictionaryEntry(
            id = "net_cidr",
            term = "CIDR Subnetting",
            symbolOrAbbr = "CIDR /prefix",
            unit = "hosts",
            category = DictionaryCategory.NETWORKING,
            definition = "Classless Inter-Domain Routing allocates IP blocks on arbitrary bit boundaries instead of fixed A/B/C classes.",
            formula = "Usable IPv4 Hosts = 2^(32 - prefix) - 2",
            practicalNote = "RFC 3021 /31 point-to-point links use both addresses with zero broadcast overhead.",
            relatedTerms = listOf("VLSM", "IPv6", "Bitwise Operations")
        ),
        DictionaryEntry(
            id = "net_vlsm",
            term = "Variable-Length Subnet Masking",
            symbolOrAbbr = "VLSM",
            unit = "blocks",
            category = DictionaryCategory.NETWORKING,
            definition = "Dividing an IP network into subnets of differing sizes matched to each department's host count to eliminate wasted addresses.",
            formula = "Allocate largest subnet first aligned to 2^hostBits",
            practicalNote = "Reduces address waste dramatically compared with equal-sized fixed subnetting.",
            relatedTerms = listOf("CIDR Subnetting", "BGP")
        ),
        DictionaryEntry(
            id = "net_ipv6",
            term = "IPv6 Addressing",
            symbolOrAbbr = "IPv6",
            unit = "128-bit",
            category = DictionaryCategory.NETWORKING,
            definition = "Next-generation Internet Protocol using 128-bit hexadecimal addresses (8 hextets) with zero-compression '::' notation.",
            formula = "Total Addresses = 2^128 ≈ 3.4 × 10³⁸",
            practicalNote = "Standard SLAAC LAN subnet is /64; home ISPs typically delegate /56 or /48 prefixes.",
            relatedTerms = listOf("CIDR Subnetting", "DNS", "NAT")
        ),
        DictionaryEntry(
            id = "net_bdp",
            term = "Bandwidth-Delay Product",
            symbolOrAbbr = "BDP",
            unit = "bytes / KB",
            category = DictionaryCategory.NETWORKING,
            definition = "Maximum amount of unacknowledged data in flight on a network path needed to fully saturate link bandwidth.",
            formula = "BDP (bytes) = (Bandwidth_bps × RTT_s) / 8",
            practicalNote = "If TCP receive window < BDP, single-stream throughput stalls well below line rate.",
            relatedTerms = listOf("TCP", "Round-Trip Time (RTT)")
        ),
        DictionaryEntry(
            id = "net_tcp",
            term = "Transmission Control Protocol",
            symbolOrAbbr = "TCP",
            unit = "Layer 4",
            category = DictionaryCategory.NETWORKING,
            definition = "Connection-oriented transport providing reliable, ordered byte streams via 3-way handshake, sequence numbers, ACKs, and congestion control.",
            formula = "Max Throughput ≈ Window / RTT",
            practicalNote = "Use BBR or CUBIC congestion control and RFC 7323 window scaling on high-BDP WAN links.",
            relatedTerms = listOf("UDP", "Bandwidth-Delay Product", "TLS / HTTPS")
        ),
        DictionaryEntry(
            id = "net_udp",
            term = "User Datagram Protocol",
            symbolOrAbbr = "UDP",
            unit = "Layer 4",
            category = DictionaryCategory.NETWORKING,
            definition = "Connectionless, low-overhead 8-byte header transport ideal for DNS, VoIP, gaming, NTP, WireGuard, and QUIC/HTTP/3.",
            formula = "Header = 8 bytes (Src, Dst, Len, Checksum)",
            practicalNote = "No built-in retransmission—applications handle loss or timing themselves.",
            relatedTerms = listOf("TCP", "DNS", "QUIC")
        ),
        DictionaryEntry(
            id = "net_dns",
            term = "Domain Name System",
            symbolOrAbbr = "DNS",
            unit = "Port 53",
            category = DictionaryCategory.NETWORKING,
            definition = "Hierarchical distributed directory translating human-readable hostnames to IPv4 (A), IPv6 (AAAA), mail (MX), and pointer (PTR) records.",
            formula = "IPv6 PTR uses reversed nibbles under .ip6.arpa",
            practicalNote = "UDP port 53 serves normal queries; TCP 53 handles large responses and zone transfers.",
            relatedTerms = listOf("IPv6 Addressing", "TLS / HTTPS")
        ),
        DictionaryEntry(
            id = "net_nat",
            term = "Network Address Translation",
            symbolOrAbbr = "NAT / PAT",
            unit = "Layer 3/4",
            category = DictionaryCategory.NETWORKING,
            definition = "Maps private RFC 1918 IPv4 addresses to a public IPv4 address using tracked source-port mappings to conserve IPv4 space.",
            formula = "(PrivateIP:Port) ↔ (PublicIP:ExtPort)",
            practicalNote = "Carrier-Grade NAT (CGNAT) uses 100.64.0.0/10 when ISPs share public IPv4 addresses.",
            relatedTerms = listOf("CIDR Subnetting", "IPv6 Addressing")
        ),
        DictionaryEntry(
            id = "net_bgp",
            term = "Border Gateway Protocol",
            symbolOrAbbr = "BGP",
            unit = "TCP 179",
            category = DictionaryCategory.NETWORKING,
            definition = "Path-vector routing protocol that exchanges IPv4/IPv6 reachability prefixes between Autonomous Systems (AS) across the Internet.",
            formula = "Best path prefers Weight → LocalPref → AS_PATH → MED",
            practicalNote = "RPKI route origin validation helps prevent accidental BGP prefix hijacks.",
            relatedTerms = listOf("CIDR Subnetting", "OSPF", "VLAN")
        ),
        DictionaryEntry(
            id = "net_vlan",
            term = "VLAN (IEEE 802.1Q)",
            symbolOrAbbr = "VLAN",
            unit = "4-byte tag",
            category = DictionaryCategory.NETWORKING,
            definition = "Logically segments a single Ethernet switch fabric into isolated Layer 2 broadcast domains using a 12-bit VLAN ID tag (1–4094).",
            formula = "802.1Q Tag = 0x8100 TPID + PCP + DEI + 12-bit VID",
            practicalNote = "Tag adds 4 bytes to Ethernet frames (8 bytes with QinQ double-tagging).",
            relatedTerms = listOf("MTU", "OSI Model", "BGP")
        ),
        DictionaryEntry(
            id = "net_mtu",
            term = "Maximum Transmission Unit",
            symbolOrAbbr = "MTU / MSS",
            unit = "bytes",
            category = DictionaryCategory.NETWORKING,
            definition = "Largest Layer 3 IP packet payload an interface sends without fragmentation; Ethernet defaults to 1500 bytes (TCP MSS = 1460).",
            formula = "MSS = MTU - IP_Hdr (20/40B) - TCP_Hdr (20B)",
            practicalNote = "VPN tunnels (WireGuard/IPsec) reduce effective MTU—clamp MSS to avoid stalls.",
            relatedTerms = listOf("TCP", "VLAN (IEEE 802.1Q)")
        ),
        DictionaryEntry(
            id = "net_shannon_hartley",
            term = "Shannon-Hartley Theorem",
            symbolOrAbbr = "C",
            unit = "bps / Mbps",
            category = DictionaryCategory.NETWORKING,
            definition = "Upper theoretical data rate achievable without error over a noisy analog channel of bandwidth B and signal-to-noise ratio SNR.",
            formula = "C = B · log₂(1 + SNR)",
            practicalNote = "Doubling SNR in linear power yields only +1 bps/Hz; more bandwidth scales capacity faster.",
            relatedTerms = listOf("Shannon Entropy", "Free-Space Path Loss")
        ),
        DictionaryEntry(
            id = "net_fspl",
            term = "Free-Space Path Loss",
            symbolOrAbbr = "FSPL",
            unit = "dB",
            category = DictionaryCategory.NETWORKING,
            definition = "Attenuation of a radio wave spreading spherically through unobstructed space as a function of distance and carrier frequency.",
            formula = "FSPL = 20·log₁₀(d_km) + 20·log₁₀(f_GHz) + 92.45",
            practicalNote = "Doubling either distance or frequency increases path loss by +6.02 dB.",
            relatedTerms = listOf("Shannon-Hartley Theorem", "Optical Fiber Loss Budget")
        ),
        DictionaryEntry(
            id = "net_fiber_budget",
            term = "Optical Fiber Loss Budget",
            symbolOrAbbr = "dB Budget",
            unit = "dB / dBm",
            category = DictionaryCategory.NETWORKING,
            definition = "Total permissible optical attenuation between SFP transmitter and receiver including fiber length, fusion splices, connectors, and margin.",
            formula = "Rx_dBm = Tx_dBm - (L·α + 0.1·S + 0.5·C + Margin)",
            practicalNote = "Single-mode 1550 nm fiber typically loses ~0.22 dB/km vs ~0.35 dB/km at 1310 nm.",
            relatedTerms = listOf("Free-Space Path Loss")
        ),
        DictionaryEntry(
            id = "net_mm1",
            term = "M/M/1 Queue Model",
            symbolOrAbbr = "M/M/1",
            unit = "req/s, ms",
            category = DictionaryCategory.NETWORKING,
            definition = "Single-server queuing model with Poisson arrivals (λ) and exponential service times (µ) showing how latency spikes as utilization approaches 100%.",
            formula = "Wq = ρ / (µ - λ),  ρ = λ / µ",
            practicalNote = "At 90% utilization queue wait is 9× longer than at 50%—size headroom accordingly.",
            relatedTerms = listOf("SLA Availability", "Bandwidth-Delay Product")
        ),
        DictionaryEntry(
            id = "net_hamming",
            term = "Hamming Error-Correcting Code",
            symbolOrAbbr = "Hamming(n,k)",
            unit = "parity bits",
            category = DictionaryCategory.NETWORKING,
            definition = "Linear block code adding r parity bits to k data bits so any single-bit error can be located and corrected automatically.",
            formula = "2^r ≥ k + r + 1",
            practicalNote = "Adding one overall parity bit upgrades SEC to SECDED (used in ECC server RAM).",
            relatedTerms = listOf("Bitwise Operations", "Hash Collision & Birthday Bound")
        ),
        DictionaryEntry(
            id = "net_tls",
            term = "TLS / HTTPS",
            symbolOrAbbr = "TLS 1.3",
            unit = "Port 443",
            category = DictionaryCategory.NETWORKING,
            definition = "Cryptographic protocol delivering confidentiality, integrity, and server identity via X.509 certificates and ephemeral key exchange.",
            formula = "1-RTT handshake → AEAD (AES-GCM / ChaCha20-Poly1305)",
            practicalNote = "TLS 1.3 removed legacy RSA key transport and reduced handshake latency to 1 RTT.",
            relatedTerms = listOf("TCP", "Base64 Encoding")
        ),
        DictionaryEntry(
            id = "net_osi",
            term = "OSI 7-Layer Model",
            symbolOrAbbr = "L1–L7",
            unit = "layers",
            category = DictionaryCategory.NETWORKING,
            definition = "Conceptual networking stack dividing communication into Physical, Data Link, Network, Transport, Session, Presentation, and Application layers.",
            formula = "L1 Bits → L2 Frames → L3 Packets → L4 Segments → L7 Data",
            practicalNote = "Switches operate at L2 (MAC/VLAN), routers at L3 (IP), firewalls/proxies at L4–L7.",
            relatedTerms = listOf("VLAN (IEEE 802.1Q)", "TCP", "CIDR Subnetting")
        )
    )
}
