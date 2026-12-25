package com.example.domain.reference

enum class IcCategory(val label: String) {
    TIMERS("Timers"),
    OP_AMPS("Op-Amps"),
    POWER("Power"),
    LOGIC("Logic & Drivers"),
    MCU("MCU Boards")
}

enum class IcPinType(val label: String) {
    POWER("PWR"),
    GROUND("GND"),
    ANALOG("ANALOG"),
    DIGITAL("GPIO"),
    OUTPUT("OUT"),
    CONTROL("CTRL"),
    NC("NC")
}

data class IcPin(
    val number: Int,
    val name: String,
    val type: IcPinType,
    val functions: String,
    val notes: String = ""
)

data class IcPreset(
    val id: String,
    val label: String,
    val summary: String,
    val valuesText: String,
    val focusPin: Int
)

data class IcSpec(
    val id: String,
    val name: String,
    val packageName: String,
    val category: IcCategory,
    val supplyRange: String,
    val maxCurrent: String,
    val summary: String,
    val leftPins: List<IcPin>,
    val rightPins: List<IcPin>,
    val tip: String = ""
) {
    val allPins: List<IcPin> get() = leftPins + rightPins
}

object IcPinoutRegistry {

    val specs: List<IcSpec> = listOf(
        IcSpec(
            id = "ne555",
            name = "NE555 Timer",
            packageName = "DIP-8 / SOIC-8",
            category = IcCategory.TIMERS,
            supplyRange = "4.5 V – 16 V DC",
            maxCurrent = "200 mA out",
            summary = "Classic precision timer for astable oscillators, monostable pulses, and PWM.",
            leftPins = listOf(
                IcPin(1, "GND", IcPinType.GROUND, "Ground (0 V)", "Common reference"),
                IcPin(2, "TRIG", IcPinType.CONTROL, "Trigger (Active LOW)", "Starts timing when < 1/3 VCC"),
                IcPin(3, "OUT", IcPinType.OUTPUT, "Timer Output", "Push-pull up to 200 mA source/sink"),
                IcPin(4, "RESET", IcPinType.CONTROL, "Reset (Active LOW)", "Tie to VCC when unused")
            ),
            rightPins = listOf(
                IcPin(8, "VCC", IcPinType.POWER, "Supply Voltage", "4.5 V to 16 V (+ bypass 100 nF)"),
                IcPin(7, "DISCH", IcPinType.CONTROL, "Discharge (Open Collector)", "Discharges timing capacitor C"),
                IcPin(6, "THRES", IcPinType.ANALOG, "Threshold Comparator", "Ends timing when > 2/3 VCC"),
                IcPin(5, "CTRL", IcPinType.ANALOG, "Control Voltage (2/3 VCC)", "Bypass to GND with 10 nF cap")
            ),
            tip = "Astable f ≈ 1.44 / ((R1 + 2·R2)·C). Always add a 10 nF capacitor on Pin 5 (CTRL)."
        ),
        IcSpec(
            id = "lm358",
            name = "LM358 Dual Op-Amp",
            packageName = "DIP-8 / SOIC-8",
            category = IcCategory.OP_AMPS,
            supplyRange = "3 V – 32 V (or ±1.5–16 V)",
            maxCurrent = "20–40 mA/ch",
            summary = "General-purpose single-supply dual operational amplifier with ground-sensing inputs.",
            leftPins = listOf(
                IcPin(1, "OUT1", IcPinType.OUTPUT, "Op-Amp 1 Output"),
                IcPin(2, "IN1-", IcPinType.ANALOG, "Op-Amp 1 Inverting Input"),
                IcPin(3, "IN1+", IcPinType.ANALOG, "Op-Amp 1 Non-Inverting Input"),
                IcPin(4, "GND", IcPinType.GROUND, "Negative Supply / GND")
            ),
            rightPins = listOf(
                IcPin(8, "VCC", IcPinType.POWER, "Positive Supply", "3 V to 32 V single supply"),
                IcPin(7, "OUT2", IcPinType.OUTPUT, "Op-Amp 2 Output"),
                IcPin(6, "IN2-", IcPinType.ANALOG, "Op-Amp 2 Inverting Input"),
                IcPin(5, "IN2+", IcPinType.ANALOG, "Op-Amp 2 Non-Inverting Input")
            ),
            tip = "Output swings down near 0 V, and up to VCC − 1.5 V (not full rail-to-rail high)."
        ),
        IcSpec(
            id = "lm741",
            name = "LM741 Op-Amp",
            packageName = "DIP-8",
            category = IcCategory.OP_AMPS,
            supplyRange = "±5 V – ±18 V dual supply",
            maxCurrent = "25 mA out",
            summary = "Classic internally compensated single operational amplifier for lab & analog learning.",
            leftPins = listOf(
                IcPin(1, "OFF1", IcPinType.ANALOG, "Offset Null 1", "Optional 10 kΩ trim pot wiper to V-"),
                IcPin(2, "IN-", IcPinType.ANALOG, "Inverting Input"),
                IcPin(3, "IN+", IcPinType.ANALOG, "Non-Inverting Input"),
                IcPin(4, "V-", IcPinType.GROUND, "Negative Supply Rail")
            ),
            rightPins = listOf(
                IcPin(8, "NC", IcPinType.NC, "No Connection"),
                IcPin(7, "V+", IcPinType.POWER, "Positive Supply Rail"),
                IcPin(6, "OUT", IcPinType.OUTPUT, "Amplifier Output"),
                IcPin(5, "OFF2", IcPinType.ANALOG, "Offset Null 2")
            ),
            tip = "Best operated with dual supplies (±12 V or ±15 V); GBW is ~1 MHz."
        ),
        IcSpec(
            id = "tl072",
            name = "TL072 JFET Op-Amp",
            packageName = "DIP-8 / SOIC-8",
            category = IcCategory.OP_AMPS,
            supplyRange = "±3.5 V – ±18 V",
            maxCurrent = "10 mA/ch",
            summary = "Low-noise, high-slew-rate (13 V/µs) JFET-input dual op-amp ideal for audio & active filters.",
            leftPins = listOf(
                IcPin(1, "OUT1", IcPinType.OUTPUT, "Channel 1 Output"),
                IcPin(2, "IN1-", IcPinType.ANALOG, "Channel 1 Inverting Input"),
                IcPin(3, "IN1+", IcPinType.ANALOG, "Channel 1 Non-Inverting Input"),
                IcPin(4, "VCC-", IcPinType.GROUND, "Negative Supply")
            ),
            rightPins = listOf(
                IcPin(8, "VCC+", IcPinType.POWER, "Positive Supply"),
                IcPin(7, "OUT2", IcPinType.OUTPUT, "Channel 2 Output"),
                IcPin(6, "IN2-", IcPinType.ANALOG, "Channel 2 Inverting Input"),
                IcPin(5, "IN2+", IcPinType.ANALOG, "Channel 2 Non-Inverting Input")
            ),
            tip = "Pin-compatible with LM358 but features ~10¹² Ω input impedance and 3 MHz GBW."
        ),
        IcSpec(
            id = "lm7805",
            name = "LM7805 5V Reg",
            packageName = "TO-220 (front view)",
            category = IcCategory.POWER,
            supplyRange = "7 V – 35 V input",
            maxCurrent = "1.0–1.5 A",
            summary = "Fixed +5 V linear voltage regulator with thermal shutdown and short-circuit protection.",
            leftPins = listOf(
                IcPin(1, "IN", IcPinType.POWER, "Unregulated DC Input", "7 V minimum (2 V dropout)"),
                IcPin(2, "GND", IcPinType.GROUND, "Ground (also metal tab)"),
                IcPin(3, "OUT", IcPinType.OUTPUT, "Regulated +5.0 V Output", "Use 100 nF ceramic cap near pin")
            ),
            rightPins = emptyList(),
            tip = "Heat dissipation P = (Vin − 5 V) × Iout. Use a heatsink above ~1 W."
        ),
        IcSpec(
            id = "74hc595",
            name = "74HC595 Shift Reg",
            packageName = "DIP-16 / SOIC-16",
            category = IcCategory.LOGIC,
            supplyRange = "2 V – 6 V DC",
            maxCurrent = "35 mA/pin (70 mA total)",
            summary = "8-bit serial-in, parallel-out shift register with storage latch & tri-state outputs.",
            leftPins = listOf(
                IcPin(1, "QB", IcPinType.OUTPUT, "Parallel Output B"),
                IcPin(2, "QC", IcPinType.OUTPUT, "Parallel Output C"),
                IcPin(3, "QD", IcPinType.OUTPUT, "Parallel Output D"),
                IcPin(4, "QE", IcPinType.OUTPUT, "Parallel Output E"),
                IcPin(5, "QF", IcPinType.OUTPUT, "Parallel Output F"),
                IcPin(6, "QG", IcPinType.OUTPUT, "Parallel Output G"),
                IcPin(7, "QH", IcPinType.OUTPUT, "Parallel Output H"),
                IcPin(8, "GND", IcPinType.GROUND, "Ground (0 V)")
            ),
            rightPins = listOf(
                IcPin(16, "VCC", IcPinType.POWER, "Supply (2–6 V)"),
                IcPin(15, "QA", IcPinType.OUTPUT, "Parallel Output A"),
                IcPin(14, "SER", IcPinType.DIGITAL, "Serial Data Input (DS/MOSI)"),
                IcPin(13, "OE'", IcPinType.CONTROL, "Output Enable (Active LOW)", "Tie to GND to enable"),
                IcPin(12, "RCLK", IcPinType.CONTROL, "Latch Clock (ST_CP / CS)", "Rising edge updates outputs"),
                IcPin(11, "SRCLK", IcPinType.CONTROL, "Shift Clock (SH_CP / SCK)"),
                IcPin(10, "SRCLR'", IcPinType.CONTROL, "Shift Clear (Active LOW)", "Tie to VCC when unused"),
                IcPin(9, "QH'", IcPinType.OUTPUT, "Cascade Serial Out", "Connect to next 595 SER")
            ),
            tip = "Chain multiple 74HC595s using only 3 MCU pins (SER, SRCLK, RCLK)."
        ),
        IcSpec(
            id = "l293d",
            name = "L293D H-Bridge",
            packageName = "DIP-16",
            category = IcCategory.LOGIC,
            supplyRange = "Logic 5 V / Motor 4.5–36 V",
            maxCurrent = "600 mA/ch (1.2 A peak)",
            summary = "Quad half-H / dual DC motor driver with built-in flyback clamp diodes.",
            leftPins = listOf(
                IcPin(1, "EN1,2", IcPinType.CONTROL, "Enable Bridge 1 & 2 (PWM)"),
                IcPin(2, "1A", IcPinType.DIGITAL, "Driver 1 Input"),
                IcPin(3, "1Y", IcPinType.OUTPUT, "Motor A Terminal 1"),
                IcPin(4, "GND", IcPinType.GROUND, "Heatsink & Ground"),
                IcPin(5, "GND", IcPinType.GROUND, "Heatsink & Ground"),
                IcPin(6, "2Y", IcPinType.OUTPUT, "Motor A Terminal 2"),
                IcPin(7, "2A", IcPinType.DIGITAL, "Driver 2 Input"),
                IcPin(8, "VCC2", IcPinType.POWER, "Motor Supply (4.5–36 V)")
            ),
            rightPins = listOf(
                IcPin(16, "VCC1", IcPinType.POWER, "Logic Supply (5 V)"),
                IcPin(15, "4A", IcPinType.DIGITAL, "Driver 4 Input"),
                IcPin(14, "4Y", IcPinType.OUTPUT, "Motor B Terminal 2"),
                IcPin(13, "GND", IcPinType.GROUND, "Heatsink & Ground"),
                IcPin(12, "GND", IcPinType.GROUND, "Heatsink & Ground"),
                IcPin(11, "3Y", IcPinType.OUTPUT, "Motor B Terminal 1"),
                IcPin(10, "3A", IcPinType.DIGITAL, "Driver 3 Input"),
                IcPin(9, "EN3,4", IcPinType.CONTROL, "Enable Bridge 3 & 4 (PWM)")
            ),
            tip = "Expect ~1.4–2.0 V internal drop across BJT stages; add a bulk cap across VCC2-GND."
        ),
        IcSpec(
            id = "esp32_devkit",
            name = "ESP32 DevKit V1",
            packageName = "30-pin Module (3.3 V logic)",
            category = IcCategory.MCU,
            supplyRange = "5 V VIN / 3.3 V logic",
            maxCurrent = "12 mA rec / 40 mA max GPIO",
            summary = "Dual-core Wi-Fi + BLE MCU with 12-bit ADC, DAC, touch, PWM, SPI, I2C, and UART.",
            leftPins = listOf(
                IcPin(1, "EN", IcPinType.CONTROL, "Enable / Reset (Active LOW)"),
                IcPin(2, "VP/G36", IcPinType.ANALOG, "ADC1_CH0 (Input Only)"),
                IcPin(3, "VN/G39", IcPinType.ANALOG, "ADC1_CH3 (Input Only)"),
                IcPin(4, "G34", IcPinType.ANALOG, "ADC1_CH6 (Input Only, no pullup)"),
                IcPin(5, "G35", IcPinType.ANALOG, "ADC1_CH7 (Input Only, no pullup)"),
                IcPin(6, "G32", IcPinType.ANALOG, "ADC1_CH4 • Touch9 • PWM"),
                IcPin(7, "G33", IcPinType.ANALOG, "ADC1_CH5 • Touch8 • PWM"),
                IcPin(8, "G25", IcPinType.ANALOG, "DAC1 • ADC2_CH8 • PWM"),
                IcPin(9, "G26", IcPinType.ANALOG, "DAC2 • ADC2_CH9 • PWM"),
                IcPin(10, "G27", IcPinType.DIGITAL, "ADC2_CH7 • Touch7 • PWM"),
                IcPin(11, "G14", IcPinType.DIGITAL, "HSPI SCK • ADC2_CH6 • Touch6"),
                IcPin(12, "G12", IcPinType.DIGITAL, "Strapping (Boot fail if HIGH) • HSPI MISO"),
                IcPin(13, "G13", IcPinType.DIGITAL, "HSPI MOSI • ADC2_CH4 • Touch4"),
                IcPin(14, "GND", IcPinType.GROUND, "Ground"),
                IcPin(15, "VIN", IcPinType.POWER, "External 5 V Input")
            ),
            rightPins = listOf(
                IcPin(30, "G23", IcPinType.DIGITAL, "VSPI MOSI • PWM"),
                IcPin(29, "G22", IcPinType.DIGITAL, "Default I2C SCL • PWM"),
                IcPin(28, "TX0", IcPinType.DIGITAL, "UART0 TX (USB Serial / Boot log)"),
                IcPin(27, "RX0", IcPinType.DIGITAL, "UART0 RX (USB Serial)"),
                IcPin(26, "G21", IcPinType.DIGITAL, "Default I2C SDA • PWM"),
                IcPin(25, "G19", IcPinType.DIGITAL, "VSPI MISO • PWM"),
                IcPin(24, "G18", IcPinType.DIGITAL, "VSPI SCK • PWM"),
                IcPin(23, "G5", IcPinType.DIGITAL, "VSPI CS • Strapping (PWM boot)"),
                IcPin(22, "TX2/G17", IcPinType.DIGITAL, "UART2 TX • PWM"),
                IcPin(21, "RX2/G16", IcPinType.DIGITAL, "UART2 RX • PWM"),
                IcPin(20, "G4", IcPinType.DIGITAL, "ADC2_CH0 • Touch0 • PWM"),
                IcPin(19, "G2", IcPinType.DIGITAL, "Onboard LED • Strapping (Boot)"),
                IcPin(18, "G15", IcPinType.DIGITAL, "HSPI CS • Strapping • Touch3"),
                IcPin(17, "GND", IcPinType.GROUND, "Ground"),
                IcPin(16, "3V3", IcPinType.POWER, "Regulated 3.3 V Rail")
            ),
            tip = "GPIOs are NOT 5 V tolerant! Prefer ADC1 (G32–G39) when Wi-Fi is active; ADC2 conflicts with Wi-Fi."
        ),
        IcSpec(
            id = "arduino_uno",
            name = "Arduino Uno R3",
            packageName = "ATmega328P (5 V logic)",
            category = IcCategory.MCU,
            supplyRange = "7–12 V VIN / 5 V USB",
            maxCurrent = "20 mA rec / 40 mA max pin",
            summary = "Standard 5 V microcontroller board with 14 digital I/O (6 PWM) and 6 10-bit ADC pins.",
            leftPins = listOf(
                IcPin(1, "RESET", IcPinType.CONTROL, "Reset (Active LOW)"),
                IcPin(2, "3.3V", IcPinType.POWER, "3.3 V Reg Out (50 mA max)"),
                IcPin(3, "5V", IcPinType.POWER, "Regulated 5 V Rail"),
                IcPin(4, "GND", IcPinType.GROUND, "Ground"),
                IcPin(5, "VIN", IcPinType.POWER, "Raw Input (7–12 V rec)"),
                IcPin(6, "A0", IcPinType.ANALOG, "ADC0 / D14"),
                IcPin(7, "A1", IcPinType.ANALOG, "ADC1 / D15"),
                IcPin(8, "A2", IcPinType.ANALOG, "ADC2 / D16"),
                IcPin(9, "A3", IcPinType.ANALOG, "ADC3 / D17"),
                IcPin(10, "A4/SDA", IcPinType.ANALOG, "I2C SDA • ADC4 / D18"),
                IcPin(11, "A5/SCL", IcPinType.ANALOG, "I2C SCL • ADC5 / D19")
            ),
            rightPins = listOf(
                IcPin(22, "D13", IcPinType.DIGITAL, "SPI SCK • Built-in LED"),
                IcPin(21, "D12", IcPinType.DIGITAL, "SPI MISO"),
                IcPin(20, "D11~", IcPinType.DIGITAL, "SPI MOSI • PWM"),
                IcPin(19, "D10~", IcPinType.DIGITAL, "SPI SS/CS • PWM"),
                IcPin(18, "D9~", IcPinType.DIGITAL, "PWM (Timer1)"),
                IcPin(17, "D8", IcPinType.DIGITAL, "Digital I/O"),
                IcPin(16, "D6~", IcPinType.DIGITAL, "PWM (Timer0)"),
                IcPin(15, "D5~", IcPinType.DIGITAL, "PWM (Timer0)"),
                IcPin(14, "D3~", IcPinType.DIGITAL, "INT1 • PWM (Timer2)"),
                IcPin(13, "D2", IcPinType.DIGITAL, "INT0 External Interrupt"),
                IcPin(12, "D0/D1", IcPinType.DIGITAL, "UART RX (D0) / TX (D1)")
            ),
            tip = "Avoid driving loads on D0/D1 when uploading sketches or using USB Serial Monitor."
        )
    )

    private val presetsByIc: Map<String, List<IcPreset>> = mapOf(
        "ne555" to listOf(
            IcPreset("555_blink_1hz", "1 Hz LED Blink", "Astable oscillator driving a status LED on Pin 3.", "R1=1 kΩ, R2=6.8 kΩ, C=100 µF → f≈0.99 Hz, D≈53.4%", 3),
            IcPreset("555_ir_38khz", "38 kHz IR Carrier", "High-frequency burst carrier for IR receiver modules.", "R1=1 kΩ, R2=1.4 kΩ, C=10 nF → f≈37.9 kHz", 3),
            IcPreset("555_one_shot", "100 ms Debounce", "Monostable pulse triggered on Pin 2 active-LOW edge.", "R=9.1 kΩ, C=10 µF → tW≈100 ms (tie Pin 4 to VCC)", 2)
        ),
        "lm358" to listOf(
            IcPreset("358_amp_11x", "×11 Single-Supply", "Non-inverting sensor amp from 0–5 V rail.", "Rin=1 kΩ, Rf=10 kΩ → Av=11 V/V (+20.8 dB)", 1),
            IcPreset("358_buffer", "ADC Buffer (×1)", "Tie Pin 1 (OUT1) straight to Pin 2 (IN1−).", "Low-impedance drive into MCU ADC pin", 3)
        ),
        "lm741" to listOf(
            IcPreset("741_inv_10x", "×−10 Inverter", "Classic dual-supply (±12 V) inverting amplifier.", "Rin=1 kΩ, Rf=10 kΩ → Av=−10 (180° phase)", 6),
            IcPreset("741_offset", "Offset Null Trim", "Use 10 kΩ pot across Pin 1 & 5 with wiper to V−.", "Zeros small input offset voltage drift", 1)
        ),
        "tl072" to listOf(
            IcPreset("072_audio_pre", "Audio Preamp ×10", "Low-noise JFET stage for mic or guitar signals.", "Rin=10 kΩ, Rf=91 kΩ → Av≈10.1, slew 13 V/µs", 1),
            IcPreset("072_sallen_key", "Sallen-Key LPF", "2nd-order active low-pass audio filter.", "Equal R=10 kΩ, C=15 nF → fc≈1.06 kHz", 3)
        ),
        "lm7805" to listOf(
            IcPreset("7805_basic", "5V / 500 mA PSU", "Standard linear rail from 9–12 V DC adapter.", "Cin=0.33 µF, Cout=0.1 µF; Pd=(9−5)×0.5 = 2 W (heatsink!)", 3),
            IcPreset("7805_thermal", "Heat Budget Check", "Check metal tab dissipation above 1 W.", "Tab is tied directly to Pin 2 (GND)", 2)
        ),
        "74hc595" to listOf(
            IcPreset("595_3pin", "3-Pin MCU Chain", "Drive 8–32 LEDs with SER, SRCLK & RCLK.", "Tie OE' (13) to GND and SRCLR' (10) to VCC", 14),
            IcPreset("595_cascade", "Cascade 2nd Chip", "Chain Pin 9 (QH') into next chip Pin 14 (SER).", "Share SRCLK (11) & RCLK (12) across chips", 9)
        ),
        "l293d" to listOf(
            IcPreset("l293_motor_a", "Motor A PWM", "Speed control via EN1,2 (Pin 1) PWM signal.", "1A=HIGH, 2A=LOW → forward; swap for reverse", 1),
            IcPreset("l293_split_pwr", "Split Logic/Motor", "Clean 5 V logic on Pin 16, 12 V motor on Pin 8.", "Tie all 4 center GND pins (4,5,12,13) to heatsink plane", 8)
        ),
        "esp32_devkit" to listOf(
            IcPreset("esp_i2c", "Default I2C Bus", "OLED/sensor bus on G21 (SDA) and G22 (SCL).", "Pull-ups 4.7 kΩ to 3.3 V (never 5 V!)", 29),
            IcPreset("esp_adc_wifi", "Wi-Fi Safe ADC1", "Read analog sensors while Wi-Fi is active.", "Use G32–G39 (ADC1); avoid ADC2 during Wi-Fi", 6),
            IcPreset("esp_spi", "VSPI Flash/LCD", "Fast hardware SPI pins for displays or SD.", "MOSI=G23, MISO=G19, SCK=G18, CS=G5", 30)
        ),
        "arduino_uno" to listOf(
            IcPreset("uno_i2c", "I2C Sensor Bus", "Standard Wire.h bus on A4 (SDA) & A5 (SCL).", "Works at 5 V logic with 4.7 kΩ pull-ups", 10),
            IcPreset("uno_spi", "SPI SD / Radio", "Hardware SPI on D10–D13.", "MOSI=D11, MISO=D12, SCK=D13, SS=D10", 20)
        )
    )

    fun presetsFor(icId: String): List<IcPreset> = presetsByIc[icId].orEmpty()

    fun search(query: String, category: IcCategory? = null): List<IcSpec> {
        val q = query.trim()
        return specs.filter { ic ->
            (category == null || ic.category == category) &&
                (q.isEmpty() ||
                    ic.name.contains(q, true) ||
                    ic.packageName.contains(q, true) ||
                    ic.summary.contains(q, true) ||
                    ic.allPins.any { it.name.contains(q, true) || it.functions.contains(q, true) })
        }
    }
}
