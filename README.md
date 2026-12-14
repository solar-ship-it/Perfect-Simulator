# Perfect Simulator

**Electrical & Electronics Engineering Workbench, MNA Circuit Simulator & Power Systems Toolkit for Android**

[![Version](https://img.shields.io/badge/Version-7.8.6.1-00B4D8.svg)]()
[![Android](https://img.shields.io/badge/Android-7.0%2B%20(API%2024%E2%80%9336)-3DDC84.svg)]()
[![Kotlin](https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7F52FF.svg)]()
[![Architecture](https://img.shields.io/badge/Architecture-MVVM%20%2B%20MNA%20Solver-blue.svg)]()

**Perfect Simulator** is a native Android schematic editor, multi-domain circuit simulator, virtual oscilloscope, and electrical engineering workbench built with **Kotlin**, **Jetpack Compose**, and **Material Design 3**. Designed for electrical engineers, power systems designers, solar/BESS integrators, technicians, and students, it runs completely offline with zero device permissions required.

---

## Key Features

### 1. Interactive Schematic Studio & MNA Circuit Solver
- **230+ Built-in Engineering Components** across passive parts, semiconductors, op-amps, digital logic gates, DC/AC motors, protection switchgear (MCB/MCCB/ACB/VCB/RCCB/RCBO), transformers, **Busbar Trunking Systems (BBT)** with tap-off boxes, **BESS** container/cabinet units, bidirectional PCS, and single-phase / 3-phase **On-Grid, Off-Grid & Hybrid Solar Inverters**.
- **Multi-Domain Simulation Engine**:
  - Modified Nodal Analysis (MNA) & Newton-Raphson non-linear solver
  - **DC Operating Point**, **Time-Domain Transient**, **AC Frequency / Bode**, and **Digital Logic** simulation modes
  - Live Design Rule Check (DRC) & fault diagnostics
- **Responsive Canvas & Export**:
  - Density-aware schematic rendering with non-overlapping collision-avoiding labels, pinch-zoom, and dedicated **Zoom In / Zoom Out / Fit** controls
  - Multi-page **PDF** engineering reports (vector schematics, BOM, netlist, branch telemetry, DRC diagnostics), high-res **PNG** schematics (Light Print & Dark Blueprint styles), **CSV** waveform exports, and `.psim.json` project sharing

### 2. Virtual Oscilloscope & Frequency Analyzer
- Real-time multi-channel waveform plotting (`V`, `I`, `P`)
- Built-in **FFT Spectrum Analyzer** for fundamental frequency detection and Total Harmonic Distortion (`THD%`)
- AC frequency sweep / Bode magnitude & phase visualization

### 3. 55 Ready-to-Simulate Templates & Labs
- **HT & LT Panels**: 11kV HT VCB Switchgear Panel (LA, Isolator, CT/PT, ANSI 50/51 & 51N), 11kV 3-Phase HT RMU & VCB Panel, 400V 3-Phase LT Main Switchboard (1600A ACB + LSIG + MCCB Feeders), and Dual-Incomer ATS & MCC Panel
- **PFI / APFC Capacitor Bank Panels**: 3-Step Detuned APFC/PFI Panel (Contactor + Timer stages with 7% detuning reactors) and 400V 3-Phase 100kVAr PFI Capacitor Bank
- **Battery Series & Parallel Connections**: 48V 100Ah Series Battery String (4 × 12V), 12V 400Ah Parallel Battery Bank with String Fuses & Equal Current Sharing, and 2S2P 24V 200Ah Series-Parallel Bank with BMS
- **House Wiring & AC Distribution Boards**: 1-phase home service wiring (Meter → RCCB → Sub-Circuits), 2-way SPDT staircase lighting, IPS/Inverter backup split DB, 1φ MDB, 3φ 400V SMDB, and ATS Dual-Bus Essential DB
- **Motor Circuits with Timers**: DOL Starter + On-Delay (TON) Timer, 3-phase Star-Delta (Y-Δ) Starter + Timer, Forward/Reverse Dead-Time Interlock, Sequential 2-Motor Startup, and Off-Delay (TOF) Pump Control
- **Substations & Switchgear**: 33kV/11kV Primary Grid Substation (LA, Isolator, VCB, CT/PT, 50/51 Relay), 11kV/400V Package Substation, Dual-Incomer Bus-Coupler Switchgear, and 1600A **BBT Busbar Trunking**
- **DC Combiner Boxes, Solar PV & BESS**: 4-String PV DC Combiner (gPV Fuses + Blocking Diodes + DC SPD), 1500VDC Utility Combiner → Central Inverter, On-Grid/Off-Grid/Hybrid Solar, Net Metering, and Container/Cabinet BESS
- **Analog, Power Electronics & Digital**: RC/RLC filters, non-inverting op-amp, 7805 linear PSU, Buck/Boost/DAB/LLC converters, pure-sine inverters, and digital adders/counters

### 4. Engineering Calculators, Converters & BDT Financial Tools
- **BESS Sizing Calculator & Single-Line Diagram**: Container & cabinet sizing, battery string matrix (`S × P`), PCS, transformer kVA & LV short-circuit `Isc`, PV coverage, and backup generator sizing
- **Solar ROI & Net-Metering Calculator (BDT / `৳`)**: Bangladeshi Taka (`৳`) tariff, CAPEX, LCOE, payback period, 25-year cash-flow milestones, and CO₂ offset
- **Home & Industrial Load Calculator**: 1-phase (`230 V`) and 3-phase (`400 V`) appliance bundles, diversity factor, breaker & Cu cable sizing, and monthly BDT energy cost
- **83 Formula Calculators & 42 Direct Electrical Converters**:
  - `Amps ↔ kW / kVA / VA / Volts / Watts`, `Volts ↔ Joules / eV`, `kW ↔ kWh / kVA / VA`, `mAh ↔ Wh`, `Watts ↔ mAh`
  - **Ohm's Law**, **Watts–Volts–Amps–Ohms Wheel**, **Power**, **Power Factor**, **Voltage Divider**, **Energy Cost (`৳` BDT)**, **Electricity Bill (`৳` BDT)**, and **Energy Consumption**
  - **Unit Converters**: SI electrical units, **AWG / mm² / kcmil** wire gauge table, and **AC Waveform RMS / Peak / Average**

### 5. Electrical & Electronics Dictionary
- **100+ A–Z Engineering Terms** across 8 categories (*Fundamentals & Laws*, *Components & Devices*, *Power & Protection*, *Solar PV & BESS*, *Analog & Power Electronics*, *Digital & Embedded*, *Motors & Machines*, and *Measurement & Signals*)
- Instant keyword/symbol search, A–Z quick-jump ribbon, formulas, field engineering notes, bookmarks, and clickable related-term links

---

## Tech Stack

| Layer | Technology |
|---|---|
| **Language** | Kotlin |
| **UI Framework** | Jetpack Compose + Material Design 3 (Adaptive `NavigationBar` / `NavigationRail`, Edge-to-Edge) |
| **Architecture** | MVVM (`ViewModel`, `StateFlow`, `collectAsStateWithLifecycle`) |
| **Local Storage** | Room Database (`projects`, `simulation_history`, `custom_presets`) + Preferences DataStore |
| **Serialization** | Moshi (Kotlin codegen / reflection) |
| **Navigation** | Jetpack Navigation Compose |
| **Testing** | JUnit 4 + Robolectric (`isIncludeAndroidResources = true`) |
| **Build System** | Gradle Kotlin DSL (`compileSdk 36`, `targetSdk 36`, `minSdk 24`) |

---

## Project Structure

```text
app/src/main/java/com/example/
├── data/
│   ├── db/            # Room database, DAOs & entities
│   ├── repository/    # Project & preset repository
│   ├── security/      # Runtime APK signing & Play Protect readiness inspector
│   ├── settings/      # DataStore user preferences
│   └── storage/       # PNG/PDF schematic renderer, CSV/JSON import & export
├── domain/
│   ├── calculators/   # BESS, Solar ROI (BDT), Load, Unit & 83 Formula calculators
│   ├── model/         # CircuitProject, ComponentSpec, Wire, Sheet models
│   ├── reference/     # Electrical & Electronics A–Z Dictionary
│   └── registry/      # 240+ built-in components & 55 circuit templates
├── simulation/        # MNA/NR CircuitSimulationEngine, Connectivity & FFT analyzer
└── ui/
    ├── canvas/        # Interactive Jetpack Compose schematic canvas & symbol renderer
    ├── screens/       # Home, Designer, Library, Instruments, Calculators, Dictionary, Files, Settings
    ├── theme/         # Material 3 theming & JetBrains Mono lab typography
    └── viewmodel/     # SimulatorViewModel & state management
```

---

## Getting Started

### Prerequisites
- **Android Studio** (Meerkat / Narwhal or newer with AGP 9.x support)
- **JDK 11+**
- **Android SDK 36** (`minSdk = 24`)

### Build & Run Tests
```bash
# Clone the repository
git clone https://github.com/<your-username>/perfect-simulator.git
cd perfect-simulator

# Run unit and Robolectric tests
./gradlew :app:testDebugUnitTest

# Build debug APK
./gradlew :app:assembleDebug
```

### Release Signing & Google Play Distribution
1. Generate or configure your private upload keystore (`my-upload-key.jks`) via `KEYSTORE_PATH`, `STORE_PASSWORD`, and `KEY_PASSWORD` environment variables (never commit keystores or secrets to Git).
2. Build a signed Release bundle:
   ```bash
   ./gradlew :app:bundleRelease
   ```
3. Distribute via **Google Play Console** with **Google Play App Signing** so Play Protect verifies the release signature for end users.
4. You can inspect the active build's SHA-256 certificate fingerprint and security posture anytime in **Settings → App Signing & Play Protect Security**.

---

## Security & Privacy
- **Zero Device Permissions**: Does not request storage, camera, location, contacts, or microphone permissions. Media/documents use Android's system Photo Picker, Storage Access Framework, `MediaStore`, and scoped `FileProvider`.
- **Network Hardening**: Enforces `usesCleartextTraffic="false"` and system-only certificate trust (`network_security_config.xml`).
- **Safe Data Handling**: Disables unencrypted backup extraction (`allowBackup="false"`), confines export files inside the app cache sandbox, enforces bounded `.psim.json` imports, and neutralizes CSV spreadsheet formula characters.

---

## Author

**MD Atikul Islam, M.Sc. in EEE**  
Email: `atikuldesk@gmail.com`

---

## License

Specify your preferred license here (e.g., MIT or Apache-2.0, or proprietary copyright notice).
