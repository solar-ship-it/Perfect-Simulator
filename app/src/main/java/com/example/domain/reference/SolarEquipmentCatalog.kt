package com.example.domain.reference

import kotlin.math.floor
import kotlin.math.ceil

enum class SredaStatus(val badge: String, val detail: String) {
    LISTED_BRAND(
        badge = "SREDA Listed",
        detail = "Brand holds enlisted models on SREDA Net Metering database. Confirm exact model suffix on portal."
    ),
    VERIFY_MODEL(
        badge = "Verify Model",
        detail = "Commonly sold in Bangladesh; verify specific model compliance (BDS IEC 61727/62116/62109) on SREDA portal before net metering."
    ),
    NOT_LISTED(
        badge = "Check Portal",
        detail = "Available in Bangladesh market; not widely documented on SREDA net-metering list. Suitable for off-grid/backup unless newly enlisted."
    )
}

enum class InverterKind(val label: String) {
    ON_GRID("On-Grid"),
    HYBRID("Hybrid"),
    OFF_GRID("Off-Grid")
}

enum class SolarDirectoryTab(val label: String) {
    PANELS("Solar Panels"),
    INVERTERS("Inverters"),
    SREDA_MATCH("SREDA & Match")
}

data class SolarPanelDatasheet(
    val id: String,
    val brand: String,
    val series: String,
    val model: String,
    val pmaxW: Double,
    val vocV: Double,
    val vmpV: Double,
    val iscA: Double,
    val impA: Double,
    val efficiencyPct: Double,
    val tempCoeffVocPctPerC: Double,
    val tempCoeffPmpPctPerC: Double,
    val cellTech: String,
    val cellCount: Int,
    val dimensionsMm: String,
    val weightKg: Double,
    val bifacial: Boolean,
    val maxSystemV: Int,
    val warrantyProductYr: Int,
    val warrantyPerfYr: Int,
    val sredaStatus: SredaStatus,
    val bdOriginNote: String,
    val standards: String
)

data class SolarInverterDatasheet(
    val id: String,
    val brand: String,
    val series: String,
    val model: String,
    val kind: InverterKind,
    val phaseLabel: String, // "1Φ" or "3Φ"
    val ratedAcKw: Double,
    val maxPvKw: Double,
    val maxDcInputV: Double,
    val startupV: Double,
    val mpptMinV: Double,
    val mpptMaxV: Double,
    val mpptCount: Int,
    val stringsPerMppt: Int,
    val maxInputCurrentPerMpptA: Double,
    val maxEfficiencyPct: Double,
    val batteryVoltageNote: String,
    val ipRating: String,
    val warrantyYr: Int,
    val sredaStatus: SredaStatus,
    val bdAvailabilityNote: String,
    val standards: String
)

data class BrandComplianceRow(
    val brand: String,
    val category: String, // "Panel" or "Inverter"
    val modelCount: Int,
    val sredaStatus: SredaStatus,
    val note: String
)

data class StringMatchResult(
    val panel: SolarPanelDatasheet,
    val inverter: SolarInverterDatasheet,
    val vocColdV: Double,
    val vmpHotV: Double,
    val nsMinStart: Int,
    val nsMinMpptHot: Int,
    val nsMaxVocCold: Int,
    val nsMaxMppt: Int,
    val nsRecommended: Int,
    val parallelStringsPerMppt: Int,
    val recommendedArrayKw: Double,
    val dcAcRatio: Double,
    val currentOk: Boolean,
    val isCompatible: Boolean,
    val verdict: String,
    val notes: String
)

object SolarEquipmentCatalog {

    const val SREDA_PORTAL_NOTE =
        "Note: Electrical specs reflect typical manufacturer STC datasheets. Always verify exact model revisions and active enlistment validity on the official SREDA Net Metering e-Service portal (sreda.gov.bd) before utility submission."

    val panelBrands = listOf(
        "LONGi", "Jinko Solar", "TW Solar", "JA Solar", "Omera Solar",
        "Trina Solar", "Canadian Solar", "Astronergy", "Risen", "Lesso", "Yingli",
        "GCL", "Sunman"
    )

    val inverterBrands = listOf(
        "Solis", "Growatt", "Deye", "GoodWe", "SolaX",
        "Gospower", "Huawei", "Hopetrek", "Lesso", "Crown",
        "Sungrow", "Sofar", "SMA", "Fronius", "Sunways",
        "SAJ", "Chint Power", "KACO", "Inhenergy"
    )

    val panels: List<SolarPanelDatasheet> = listOf(
        // LONGi
        SolarPanelDatasheet(
            id = "longi_lr7_600", brand = "LONGi", series = "Hi-MO 7", model = "LR7-72HGD-600M",
            pmaxW = 600.0, vocV = 52.12, vmpV = 43.90, iscA = 14.45, impA = 13.67,
            efficiencyPct = 22.2, tempCoeffVocPctPerC = -0.23, tempCoeffPmpPctPerC = -0.28,
            cellTech = "N-type HPDC Bifacial", cellCount = 144, dimensionsMm = "2382 × 1134 × 30",
            weightKg = 33.5, bifacial = true, maxSystemV = 1500, warrantyProductYr = 12, warrantyPerfYr = 30,
            sredaStatus = SredaStatus.LISTED_BRAND, bdOriginNote = "Widely stocked in BD C&I & rooftop projects",
            standards = "IEC 61215 / 61730 / BDS"
        ),
        SolarPanelDatasheet(
            id = "longi_lr7_620", brand = "LONGi", series = "Hi-MO 7", model = "LR7-72HGD-620M",
            pmaxW = 620.0, vocV = 52.66, vmpV = 44.55, iscA = 14.81, impA = 13.92,
            efficiencyPct = 23.0, tempCoeffVocPctPerC = -0.23, tempCoeffPmpPctPerC = -0.28,
            cellTech = "N-type HPDC Bifacial", cellCount = 144, dimensionsMm = "2382 × 1134 × 30",
            weightKg = 33.5, bifacial = true, maxSystemV = 1500, warrantyProductYr = 12, warrantyPerfYr = 30,
            sredaStatus = SredaStatus.LISTED_BRAND, bdOriginNote = "Flagship high-output utility/factory module in BD",
            standards = "IEC 61215 / 61730 / BDS"
        ),
        SolarPanelDatasheet(
            id = "longi_lr5_580", brand = "LONGi", series = "Hi-MO 6", model = "LR5-72HTH-580M",
            pmaxW = 580.0, vocV = 52.21, vmpV = 44.06, iscA = 14.20, impA = 13.17,
            efficiencyPct = 22.5, tempCoeffVocPctPerC = -0.23, tempCoeffPmpPctPerC = -0.29,
            cellTech = "HPBC Monofacial", cellCount = 144, dimensionsMm = "2278 × 1134 × 30",
            weightKg = 27.5, bifacial = false, maxSystemV = 1500, warrantyProductYr = 15, warrantyPerfYr = 25,
            sredaStatus = SredaStatus.LISTED_BRAND, bdOriginNote = "Popular for premium residential rooftops in BD",
            standards = "IEC 61215 / 61730 / BDS"
        ),
        // Jinko Solar
        SolarPanelDatasheet(
            id = "jinko_580n", brand = "Jinko Solar", series = "Tiger Neo", model = "JKM580N-72HL4-V",
            pmaxW = 580.0, vocV = 52.31, vmpV = 43.35, iscA = 14.01, impA = 13.38,
            efficiencyPct = 22.45, tempCoeffVocPctPerC = -0.25, tempCoeffPmpPctPerC = -0.29,
            cellTech = "N-type TOPCon Mono", cellCount = 144, dimensionsMm = "2278 × 1134 × 30",
            weightKg = 27.0, bifacial = false, maxSystemV = 1500, warrantyProductYr = 12, warrantyPerfYr = 30,
            sredaStatus = SredaStatus.LISTED_BRAND, bdOriginNote = "Very common in BD net-metering installations",
            standards = "IEC 61215 / 61730 / BDS"
        ),
        SolarPanelDatasheet(
            id = "jinko_585bdv", brand = "Jinko Solar", series = "Tiger Neo", model = "JKM585N-72HL4-BDV",
            pmaxW = 585.0, vocV = 52.47, vmpV = 43.52, iscA = 14.09, impA = 13.44,
            efficiencyPct = 22.65, tempCoeffVocPctPerC = -0.25, tempCoeffPmpPctPerC = -0.29,
            cellTech = "N-type TOPCon Bifacial", cellCount = 144, dimensionsMm = "2278 × 1134 × 30",
            weightKg = 31.0, bifacial = true, maxSystemV = 1500, warrantyProductYr = 12, warrantyPerfYr = 30,
            sredaStatus = SredaStatus.LISTED_BRAND, bdOriginNote = "Dual-glass bifacial favored for white-roof RCC",
            standards = "IEC 61215 / 61730 / BDS"
        ),
        SolarPanelDatasheet(
            id = "jinko_615bdv", brand = "Jinko Solar", series = "Tiger Neo 78", model = "JKM615N-78HL4-BDV",
            pmaxW = 615.0, vocV = 56.50, vmpV = 46.84, iscA = 13.94, impA = 13.13,
            efficiencyPct = 22.00, tempCoeffVocPctPerC = -0.25, tempCoeffPmpPctPerC = -0.29,
            cellTech = "N-type TOPCon Bifacial", cellCount = 156, dimensionsMm = "2465 × 1134 × 30",
            weightKg = 34.0, bifacial = true, maxSystemV = 1500, warrantyProductYr = 12, warrantyPerfYr = 30,
            sredaStatus = SredaStatus.LISTED_BRAND, bdOriginNote = "Used in BD industrial RMG & factory rooftops",
            standards = "IEC 61215 / 61730 / BDS"
        ),
        // TW Solar (Tongwei)
        SolarPanelDatasheet(
            id = "tw_580hd", brand = "TW Solar", series = "TNC-G12R/M10", model = "TWMND-72HD580",
            pmaxW = 580.0, vocV = 52.30, vmpV = 43.93, iscA = 13.85, impA = 13.21,
            efficiencyPct = 22.5, tempCoeffVocPctPerC = -0.25, tempCoeffPmpPctPerC = -0.29,
            cellTech = "N-type TNC Bifacial", cellCount = 144, dimensionsMm = "2278 × 1134 × 30",
            weightKg = 31.5, bifacial = true, maxSystemV = 1500, warrantyProductYr = 12, warrantyPerfYr = 30,
            sredaStatus = SredaStatus.LISTED_BRAND, bdOriginNote = "Tongwei Tier-1 brand widely available via BD importers",
            standards = "IEC 61215 / 61730 / BDS"
        ),
        SolarPanelDatasheet(
            id = "tw_590hd", brand = "TW Solar", series = "TNC-M10", model = "TWMND-72HD590",
            pmaxW = 590.0, vocV = 52.70, vmpV = 44.27, iscA = 13.95, impA = 13.33,
            efficiencyPct = 22.8, tempCoeffVocPctPerC = -0.25, tempCoeffPmpPctPerC = -0.29,
            cellTech = "N-type TNC Bifacial", cellCount = 144, dimensionsMm = "2278 × 1134 × 30",
            weightKg = 31.5, bifacial = true, maxSystemV = 1500, warrantyProductYr = 12, warrantyPerfYr = 30,
            sredaStatus = SredaStatus.LISTED_BRAND, bdOriginNote = "High-efficiency industrial dual-glass module",
            standards = "IEC 61215 / 61730 / BDS"
        ),
        SolarPanelDatasheet(
            id = "tw_620nf", brand = "TW Solar", series = "TNC-G12R", model = "TWMNF-66HD620",
            pmaxW = 620.0, vocV = 49.00, vmpV = 40.90, iscA = 15.96, impA = 15.16,
            efficiencyPct = 22.95, tempCoeffVocPctPerC = -0.25, tempCoeffPmpPctPerC = -0.29,
            cellTech = "N-type Rectangular Bifacial", cellCount = 132, dimensionsMm = "2382 × 1134 × 30",
            weightKg = 32.8, bifacial = true, maxSystemV = 1500, warrantyProductYr = 12, warrantyPerfYr = 30,
            sredaStatus = SredaStatus.LISTED_BRAND, bdOriginNote = "Check inverter MPPT Imax >= 16A for single string",
            standards = "IEC 61215 / 61730 / BDS"
        ),
        // JA Solar
        SolarPanelDatasheet(
            id = "ja_580gb", brand = "JA Solar", series = "DeepBlue 4.0 Pro", model = "JAM72D40-580/GB",
            pmaxW = 580.0, vocV = 51.30, vmpV = 43.03, iscA = 14.36, impA = 13.48,
            efficiencyPct = 22.5, tempCoeffVocPctPerC = -0.25, tempCoeffPmpPctPerC = -0.29,
            cellTech = "N-type Bycium+ Bifacial", cellCount = 144, dimensionsMm = "2278 × 1134 × 30",
            weightKg = 31.8, bifacial = true, maxSystemV = 1500, warrantyProductYr = 12, warrantyPerfYr = 30,
            sredaStatus = SredaStatus.LISTED_BRAND, bdOriginNote = "Top BD choice for EPC rooftop net-metering",
            standards = "IEC 61215 / 61730 / BDS"
        ),
        SolarPanelDatasheet(
            id = "ja_590lb", brand = "JA Solar", series = "DeepBlue 4.0 Pro", model = "JAM72D40-590/LB",
            pmaxW = 590.0, vocV = 52.00, vmpV = 43.41, iscA = 14.35, impA = 13.59,
            efficiencyPct = 22.3, tempCoeffVocPctPerC = -0.25, tempCoeffPmpPctPerC = -0.29,
            cellTech = "N-type Bifacial Dual-Glass", cellCount = 144, dimensionsMm = "2333 × 1134 × 30",
            weightKg = 32.5, bifacial = true, maxSystemV = 1500, warrantyProductYr = 12, warrantyPerfYr = 30,
            sredaStatus = SredaStatus.LISTED_BRAND, bdOriginNote = "Robust mechanical rating for coastal wind zones",
            standards = "IEC 61215 / 61730 / BDS"
        ),
        SolarPanelDatasheet(
            id = "ja_550mr", brand = "JA Solar", series = "DeepBlue 3.0", model = "JAM72S30-550/MR",
            pmaxW = 550.0, vocV = 49.90, vmpV = 41.96, iscA = 14.00, impA = 13.11,
            efficiencyPct = 21.3, tempCoeffVocPctPerC = -0.275, tempCoeffPmpPctPerC = -0.35,
            cellTech = "P-type PERC Half-Cell", cellCount = 144, dimensionsMm = "2278 × 1134 × 30",
            weightKg = 27.3, bifacial = false, maxSystemV = 1500, warrantyProductYr = 12, warrantyPerfYr = 25,
            sredaStatus = SredaStatus.LISTED_BRAND, bdOriginNote = "Legacy workhorse module in BD market",
            standards = "IEC 61215 / 61730 / BDS"
        ),
        // Omera Solar (Bangladesh local assembly/brand)
        SolarPanelDatasheet(
            id = "omera_550", brand = "Omera Solar", series = "Omega N-TOPCon", model = "OSM-550N-144",
            pmaxW = 550.0, vocV = 50.28, vmpV = 41.63, iscA = 13.99, impA = 13.21,
            efficiencyPct = 21.29, tempCoeffVocPctPerC = -0.25, tempCoeffPmpPctPerC = -0.30,
            cellTech = "N-type TOPCon 16BB", cellCount = 144, dimensionsMm = "2278 × 1134 × 30",
            weightKg = 28.5, bifacial = true, maxSystemV = 1500, warrantyProductYr = 12, warrantyPerfYr = 25,
            sredaStatus = SredaStatus.LISTED_BRAND, bdOriginNote = "Prominent Bangladesh-based solar brand; BSTI/BUET tested lines",
            standards = "BDS IEC 61215 / 61730"
        ),
        SolarPanelDatasheet(
            id = "omera_580", brand = "Omera Solar", series = "Omega N-TOPCon", model = "OSM-580N-144",
            pmaxW = 580.0, vocV = 51.60, vmpV = 42.90, iscA = 14.22, impA = 13.52,
            efficiencyPct = 22.45, tempCoeffVocPctPerC = -0.25, tempCoeffPmpPctPerC = -0.29,
            cellTech = "N-type TOPCon Dual-Glass", cellCount = 144, dimensionsMm = "2278 × 1134 × 30",
            weightKg = 31.2, bifacial = true, maxSystemV = 1500, warrantyProductYr = 12, warrantyPerfYr = 30,
            sredaStatus = SredaStatus.LISTED_BRAND, bdOriginNote = "Local BD warranty & service support",
            standards = "BDS IEC 61215 / 61730"
        )
    ) + SredaApprovedModels.extraPanels

    val inverters: List<SolarInverterDatasheet> = listOf(
        // Solis
        SolarInverterDatasheet(
            id = "solis_5k_1p", brand = "Solis", series = "S6-GR1P", model = "S6-GR1P5K",
            kind = InverterKind.ON_GRID, phaseLabel = "1Φ", ratedAcKw = 5.0, maxPvKw = 7.5,
            maxDcInputV = 600.0, startupV = 120.0, mpptMinV = 90.0, mpptMaxV = 520.0,
            mpptCount = 2, stringsPerMppt = 1, maxInputCurrentPerMpptA = 14.0, maxEfficiencyPct = 97.7,
            batteryVoltageNote = "Grid-tied (No Battery)", ipRating = "IP66", warrantyYr = 5,
            sredaStatus = SredaStatus.LISTED_BRAND, bdAvailabilityNote = "Widely available in BD residential net-metering",
            standards = "BDS IEC 61727 / 62116 / 62109"
        ),
        SolarInverterDatasheet(
            id = "solis_30k_3p", brand = "Solis", series = "S5-GC", model = "S5-GC30K",
            kind = InverterKind.ON_GRID, phaseLabel = "3Φ", ratedAcKw = 30.0, maxPvKw = 45.0,
            maxDcInputV = 1100.0, startupV = 195.0, mpptMinV = 200.0, mpptMaxV = 1000.0,
            mpptCount = 3, stringsPerMppt = 2, maxInputCurrentPerMpptA = 32.0, maxEfficiencyPct = 98.7,
            batteryVoltageNote = "Grid-tied (No Battery)", ipRating = "IP66", warrantyYr = 5,
            sredaStatus = SredaStatus.LISTED_BRAND, bdAvailabilityNote = "Common in BD commercial & SME rooftops",
            standards = "BDS IEC 61727 / 62116 / 62109"
        ),
        SolarInverterDatasheet(
            id = "solis_6k_hyb", brand = "Solis", series = "S6-EH1P", model = "S6-EH1P6K-L-PLUS",
            kind = InverterKind.HYBRID, phaseLabel = "1Φ", ratedAcKw = 6.0, maxPvKw = 9.6,
            maxDcInputV = 600.0, startupV = 90.0, mpptMinV = 90.0, mpptMaxV = 500.0,
            mpptCount = 2, stringsPerMppt = 1, maxInputCurrentPerMpptA = 16.0, maxEfficiencyPct = 97.6,
            batteryVoltageNote = "48V LV (LFP / Lead-Acid)", ipRating = "IP66", warrantyYr = 5,
            sredaStatus = SredaStatus.LISTED_BRAND, bdAvailabilityNote = "Strong BD distributor support & SolisCloud",
            standards = "IEC 62109 / 61727 / 62116"
        ),
        // Growatt
        SolarInverterDatasheet(
            id = "growatt_min_5k", brand = "Growatt", series = "MIN TL-X", model = "MIN 5000TL-X",
            kind = InverterKind.ON_GRID, phaseLabel = "1Φ", ratedAcKw = 5.0, maxPvKw = 7.0,
            maxDcInputV = 550.0, startupV = 100.0, mpptMinV = 80.0, mpptMaxV = 550.0,
            mpptCount = 2, stringsPerMppt = 1, maxInputCurrentPerMpptA = 13.5, maxEfficiencyPct = 98.4,
            batteryVoltageNote = "Grid-tied (No Battery)", ipRating = "IP65", warrantyYr = 5,
            sredaStatus = SredaStatus.LISTED_BRAND, bdAvailabilityNote = "Very popular BD residential net-metering unit",
            standards = "BDS IEC 61727 / 62116 / 62109"
        ),
        SolarInverterDatasheet(
            id = "growatt_mid_20k", brand = "Growatt", series = "MID KTL3-X", model = "MID 20KTL3-X",
            kind = InverterKind.ON_GRID, phaseLabel = "3Φ", ratedAcKw = 20.0, maxPvKw = 30.0,
            maxDcInputV = 1100.0, startupV = 250.0, mpptMinV = 200.0, mpptMaxV = 1000.0,
            mpptCount = 2, stringsPerMppt = 2, maxInputCurrentPerMpptA = 26.0, maxEfficiencyPct = 98.8,
            batteryVoltageNote = "Grid-tied (No Battery)", ipRating = "IP65", warrantyYr = 5,
            sredaStatus = SredaStatus.LISTED_BRAND, bdAvailabilityNote = "Common C&I 3-phase inverter in Bangladesh",
            standards = "BDS IEC 61727 / 62116 / 62109"
        ),
        SolarInverterDatasheet(
            id = "growatt_spf_5k", brand = "Growatt", series = "SPF ES", model = "SPF 5000 ES",
            kind = InverterKind.OFF_GRID, phaseLabel = "1Φ", ratedAcKw = 5.0, maxPvKw = 6.0,
            maxDcInputV = 450.0, startupV = 120.0, mpptMinV = 120.0, mpptMaxV = 430.0,
            mpptCount = 1, stringsPerMppt = 1, maxInputCurrentPerMpptA = 18.0, maxEfficiencyPct = 93.0,
            batteryVoltageNote = "48V LV (Battery optional)", ipRating = "IP20", warrantyYr = 2,
            sredaStatus = SredaStatus.VERIFY_MODEL, bdAvailabilityNote = "Off-grid/backup — not for grid-export net metering",
            standards = "IEC 62109-1/2"
        ),
        // Deye
        SolarInverterDatasheet(
            id = "deye_5k_sg04", brand = "Deye", series = "SUN-SG04LP1", model = "SUN-5K-SG04LP1-EU",
            kind = InverterKind.HYBRID, phaseLabel = "1Φ", ratedAcKw = 5.0, maxPvKw = 6.5,
            maxDcInputV = 500.0, startupV = 125.0, mpptMinV = 150.0, mpptMaxV = 425.0,
            mpptCount = 2, stringsPerMppt = 1, maxInputCurrentPerMpptA = 13.0, maxEfficiencyPct = 97.6,
            batteryVoltageNote = "48V LV (LFP BMS CAN/RS485)", ipRating = "IP65", warrantyYr = 5,
            sredaStatus = SredaStatus.LISTED_BRAND, bdAvailabilityNote = "High demand in BD for hybrid load-shedding backup",
            standards = "BDS IEC 61727 / 62116 / 62109"
        ),
        SolarInverterDatasheet(
            id = "deye_12k_3p", brand = "Deye", series = "SUN-SG04LP3", model = "SUN-12K-SG04LP3-EU",
            kind = InverterKind.HYBRID, phaseLabel = "3Φ", ratedAcKw = 12.0, maxPvKw = 15.6,
            maxDcInputV = 800.0, startupV = 160.0, mpptMinV = 200.0, mpptMaxV = 650.0,
            mpptCount = 2, stringsPerMppt = 2, maxInputCurrentPerMpptA = 26.0, maxEfficiencyPct = 97.6,
            batteryVoltageNote = "48V LV (240A max chg/dischg)", ipRating = "IP65", warrantyYr = 5,
            sredaStatus = SredaStatus.LISTED_BRAND, bdAvailabilityNote = "Widely used for BD duplexes & small offices",
            standards = "BDS IEC 61727 / 62116 / 62109"
        ),
        SolarInverterDatasheet(
            id = "deye_50k_g04", brand = "Deye", series = "SUN-G04", model = "SUN-50K-G04",
            kind = InverterKind.ON_GRID, phaseLabel = "3Φ", ratedAcKw = 50.0, maxPvKw = 65.0,
            maxDcInputV = 1100.0, startupV = 250.0, mpptMinV = 200.0, mpptMaxV = 1000.0,
            mpptCount = 4, stringsPerMppt = 2, maxInputCurrentPerMpptA = 40.0, maxEfficiencyPct = 98.7,
            batteryVoltageNote = "Grid-tied (No Battery)", ipRating = "IP65", warrantyYr = 5,
            sredaStatus = SredaStatus.LISTED_BRAND, bdAvailabilityNote = "Commercial C&I net-metering inverter",
            standards = "BDS IEC 61727 / 62116 / 62109"
        ),
        // GoodWe
        SolarInverterDatasheet(
            id = "goodwe_5k_dns", brand = "GoodWe", series = "DNS G3", model = "GW5000-DNS-30",
            kind = InverterKind.ON_GRID, phaseLabel = "1Φ", ratedAcKw = 5.0, maxPvKw = 7.5,
            maxDcInputV = 600.0, startupV = 50.0, mpptMinV = 40.0, mpptMaxV = 560.0,
            mpptCount = 2, stringsPerMppt = 1, maxInputCurrentPerMpptA = 16.0, maxEfficiencyPct = 97.8,
            batteryVoltageNote = "Grid-tied (No Battery)", ipRating = "IP65", warrantyYr = 5,
            sredaStatus = SredaStatus.LISTED_BRAND, bdAvailabilityNote = "Available in BD with SEMS monitoring portal",
            standards = "BDS IEC 61727 / 62116 / 62109"
        ),
        SolarInverterDatasheet(
            id = "goodwe_10k_sdt", brand = "GoodWe", series = "SDT G3", model = "GW10K-SDT-30",
            kind = InverterKind.ON_GRID, phaseLabel = "3Φ", ratedAcKw = 10.0, maxPvKw = 15.0,
            maxDcInputV = 1100.0, startupV = 160.0, mpptMinV = 140.0, mpptMaxV = 1000.0,
            mpptCount = 2, stringsPerMppt = 1, maxInputCurrentPerMpptA = 16.0, maxEfficiencyPct = 98.4,
            batteryVoltageNote = "Grid-tied (No Battery)", ipRating = "IP66", warrantyYr = 5,
            sredaStatus = SredaStatus.LISTED_BRAND, bdAvailabilityNote = "3-phase residential/SME net-metering option",
            standards = "BDS IEC 61727 / 62116 / 62109"
        ),
        // SolaX
        SolarInverterDatasheet(
            id = "solax_5k_boost", brand = "SolaX", series = "X1-BOOST G4", model = "X1-BOOST-5.0-T-D",
            kind = InverterKind.ON_GRID, phaseLabel = "1Φ", ratedAcKw = 5.0, maxPvKw = 10.0,
            maxDcInputV = 600.0, startupV = 50.0, mpptMinV = 40.0, mpptMaxV = 560.0,
            mpptCount = 2, stringsPerMppt = 1, maxInputCurrentPerMpptA = 16.0, maxEfficiencyPct = 98.0,
            batteryVoltageNote = "Grid-tied (No Battery)", ipRating = "IP66", warrantyYr = 5,
            sredaStatus = SredaStatus.LISTED_BRAND, bdAvailabilityNote = "High 200% PV oversizing for monsoon roofs",
            standards = "BDS IEC 61727 / 62116 / 62109"
        ),
        SolarInverterDatasheet(
            id = "solax_10k_pro", brand = "SolaX", series = "X3-PRO G2", model = "X3-PRO-10K-G2",
            kind = InverterKind.ON_GRID, phaseLabel = "3Φ", ratedAcKw = 10.0, maxPvKw = 15.0,
            maxDcInputV = 1100.0, startupV = 200.0, mpptMinV = 160.0, mpptMaxV = 980.0,
            mpptCount = 2, stringsPerMppt = 1, maxInputCurrentPerMpptA = 16.0, maxEfficiencyPct = 98.5,
            batteryVoltageNote = "Grid-tied (No Battery)", ipRating = "IP66", warrantyYr = 5,
            sredaStatus = SredaStatus.LISTED_BRAND, bdAvailabilityNote = "SREDA-enlisted SolaX 3-phase series",
            standards = "BDS IEC 61727 / 62116 / 62109"
        ),
        // Gospower
        SolarInverterDatasheet(
            id = "gospower_gpeo_6k", brand = "Gospower", series = "GPEO IP54", model = "GPEO-6K-IP54",
            kind = InverterKind.OFF_GRID, phaseLabel = "1Φ", ratedAcKw = 6.0, maxPvKw = 6.5,
            maxDcInputV = 500.0, startupV = 85.0, mpptMinV = 85.0, mpptMaxV = 450.0,
            mpptCount = 1, stringsPerMppt = 1, maxInputCurrentPerMpptA = 18.0, maxEfficiencyPct = 93.5,
            batteryVoltageNote = "48V LV (Lead-Acid / LFP)", ipRating = "IP54", warrantyYr = 2,
            sredaStatus = SredaStatus.VERIFY_MODEL, bdAvailabilityNote = "Popular BD backup inverter; confirm grid-tie cert if exporting",
            standards = "IEC 62109-1/2"
        ),
        SolarInverterDatasheet(
            id = "gospower_gpex_5k", brand = "Gospower", series = "GPEX Hybrid", model = "GPEX-5KL1",
            kind = InverterKind.HYBRID, phaseLabel = "1Φ", ratedAcKw = 5.0, maxPvKw = 7.5,
            maxDcInputV = 550.0, startupV = 120.0, mpptMinV = 120.0, mpptMaxV = 550.0,
            mpptCount = 2, stringsPerMppt = 1, maxInputCurrentPerMpptA = 15.0, maxEfficiencyPct = 97.6,
            batteryVoltageNote = "48V LV (LFP BMS)", ipRating = "IP65", warrantyYr = 5,
            sredaStatus = SredaStatus.VERIFY_MODEL, bdAvailabilityNote = "Check exact model on SREDA portal before net metering",
            standards = "IEC 62109 / EN 50549"
        ),
        SolarInverterDatasheet(
            id = "gospower_gpex_10k", brand = "Gospower", series = "GPEX HV 3Φ", model = "GPEX-10KH3",
            kind = InverterKind.HYBRID, phaseLabel = "3Φ", ratedAcKw = 10.0, maxPvKw = 15.0,
            maxDcInputV = 1000.0, startupV = 200.0, mpptMinV = 200.0, mpptMaxV = 850.0,
            mpptCount = 2, stringsPerMppt = 1, maxInputCurrentPerMpptA = 15.0, maxEfficiencyPct = 97.9,
            batteryVoltageNote = "HV Battery (160–700V DC)", ipRating = "IP65", warrantyYr = 5,
            sredaStatus = SredaStatus.VERIFY_MODEL, bdAvailabilityNote = "Check SREDA enlistment for 3Φ net-metering",
            standards = "IEC 62109 / 61727"
        ),
        // Huawei
        SolarInverterDatasheet(
            id = "huawei_5k_l1", brand = "Huawei", series = "SUN2000-L1", model = "SUN2000-5KTL-L1",
            kind = InverterKind.HYBRID, phaseLabel = "1Φ", ratedAcKw = 5.0, maxPvKw = 7.5,
            maxDcInputV = 600.0, startupV = 100.0, mpptMinV = 90.0, mpptMaxV = 560.0,
            mpptCount = 2, stringsPerMppt = 1, maxInputCurrentPerMpptA = 12.5, maxEfficiencyPct = 98.4,
            batteryVoltageNote = "HV LUNA2000 Compatible", ipRating = "IP65", warrantyYr = 5,
            sredaStatus = SredaStatus.LISTED_BRAND, bdAvailabilityNote = "Tier-1 FusionSolar residential unit in BD",
            standards = "BDS IEC 61727 / 62116 / 62109"
        ),
        SolarInverterDatasheet(
            id = "huawei_10k_m1", brand = "Huawei", series = "SUN2000-M1", model = "SUN2000-10KTL-M1",
            kind = InverterKind.HYBRID, phaseLabel = "3Φ", ratedAcKw = 10.0, maxPvKw = 15.0,
            maxDcInputV = 1100.0, startupV = 200.0, mpptMinV = 140.0, mpptMaxV = 980.0,
            mpptCount = 2, stringsPerMppt = 1, maxInputCurrentPerMpptA = 13.5, maxEfficiencyPct = 98.6,
            batteryVoltageNote = "HV LUNA2000 Compatible", ipRating = "IP65", warrantyYr = 5,
            sredaStatus = SredaStatus.LISTED_BRAND, bdAvailabilityNote = "High-current M1 variant supports modern 580W+ panels",
            standards = "BDS IEC 61727 / 62116 / 62109"
        ),
        SolarInverterDatasheet(
            id = "huawei_50k_m3", brand = "Huawei", series = "SUN2000-M3", model = "SUN2000-50KTL-M3",
            kind = InverterKind.ON_GRID, phaseLabel = "3Φ", ratedAcKw = 50.0, maxPvKw = 75.0,
            maxDcInputV = 1100.0, startupV = 200.0, mpptMinV = 200.0, mpptMaxV = 1000.0,
            mpptCount = 4, stringsPerMppt = 2, maxInputCurrentPerMpptA = 30.0, maxEfficiencyPct = 98.5,
            batteryVoltageNote = "Grid-tied (AFCI built-in)", ipRating = "IP65", warrantyYr = 5,
            sredaStatus = SredaStatus.LISTED_BRAND, bdAvailabilityNote = "Benchmark C&I factory inverter across Bangladesh",
            standards = "BDS IEC 61727 / 62116 / 62109"
        ),
        SolarInverterDatasheet(
            id = "huawei_100k_m2", brand = "Huawei", series = "SUN2000-M2", model = "SUN2000-100KTL-M2",
            kind = InverterKind.ON_GRID, phaseLabel = "3Φ", ratedAcKw = 100.0, maxPvKw = 150.0,
            maxDcInputV = 1100.0, startupV = 200.0, mpptMinV = 200.0, mpptMaxV = 1000.0,
            mpptCount = 10, stringsPerMppt = 2, maxInputCurrentPerMpptA = 30.0, maxEfficiencyPct = 98.8,
            batteryVoltageNote = "Grid-tied (10 MPPTs, AFCI)", ipRating = "IP65", warrantyYr = 5,
            sredaStatus = SredaStatus.LISTED_BRAND, bdAvailabilityNote = "Flagship MW-scale RMG/industrial net-metering unit",
            standards = "BDS IEC 61727 / 62116 / 62109"
        ),
        // Hopetrek (Uniview subsidiary)
        SolarInverterDatasheet(
            id = "hopetrek_sl_6k", brand = "Hopetrek", series = "SL-A1 Hybrid", model = "SL-A1-6K",
            kind = InverterKind.HYBRID, phaseLabel = "1Φ", ratedAcKw = 6.0, maxPvKw = 9.0,
            maxDcInputV = 550.0, startupV = 100.0, mpptMinV = 90.0, mpptMaxV = 500.0,
            mpptCount = 2, stringsPerMppt = 1, maxInputCurrentPerMpptA = 16.0, maxEfficiencyPct = 97.6,
            batteryVoltageNote = "48V LV (LB5/LB16 LFP, <10ms UPS)", ipRating = "IP66", warrantyYr = 5,
            sredaStatus = SredaStatus.NOT_LISTED, bdAvailabilityNote = "Uniview brand sold in BD (UCC); verify SREDA status if net-metering",
            standards = "IEC 62109 / EN 50549"
        ),
        SolarInverterDatasheet(
            id = "hopetrek_th_12k", brand = "Hopetrek", series = "TH-A1 Hybrid", model = "TH-A1-12K",
            kind = InverterKind.HYBRID, phaseLabel = "3Φ", ratedAcKw = 12.0, maxPvKw = 18.0,
            maxDcInputV = 1000.0, startupV = 180.0, mpptMinV = 160.0, mpptMaxV = 850.0,
            mpptCount = 2, stringsPerMppt = 2, maxInputCurrentPerMpptA = 26.0, maxEfficiencyPct = 98.0,
            batteryVoltageNote = "HV/LV LFP (check sub-variant)", ipRating = "IP66", warrantyYr = 5,
            sredaStatus = SredaStatus.NOT_LISTED, bdAvailabilityNote = "Verify active SREDA enlistment before grid export approval",
            standards = "IEC 62109 / 61727"
        ),
        // Lesso
        SolarInverterDatasheet(
            id = "lesso_5k_tl", brand = "Lesso", series = "LSBH-TL", model = "LSBH5KTL",
            kind = InverterKind.ON_GRID, phaseLabel = "1Φ", ratedAcKw = 5.0, maxPvKw = 7.5,
            maxDcInputV = 550.0, startupV = 90.0, mpptMinV = 90.0, mpptMaxV = 520.0,
            mpptCount = 2, stringsPerMppt = 1, maxInputCurrentPerMpptA = 14.0, maxEfficiencyPct = 97.6,
            batteryVoltageNote = "Grid-tied (No Battery)", ipRating = "IP66", warrantyYr = 5,
            sredaStatus = SredaStatus.VERIFY_MODEL, bdAvailabilityNote = "Lesso PV panels are SREDA-listed; verify inverter model on portal",
            standards = "IEC 62109 / 61727 / 62116"
        ),
        SolarInverterDatasheet(
            id = "lesso_6k_tl", brand = "Lesso", series = "LSBH-TL", model = "LSBH6KTL",
            kind = InverterKind.ON_GRID, phaseLabel = "1Φ", ratedAcKw = 6.0, maxPvKw = 9.0,
            maxDcInputV = 550.0, startupV = 90.0, mpptMinV = 90.0, mpptMaxV = 520.0,
            mpptCount = 2, stringsPerMppt = 1, maxInputCurrentPerMpptA = 14.0, maxEfficiencyPct = 97.7,
            batteryVoltageNote = "Grid-tied (No Battery)", ipRating = "IP66", warrantyYr = 5,
            sredaStatus = SredaStatus.VERIFY_MODEL, bdAvailabilityNote = "Confirm exact LSBH inverter serial on SREDA database",
            standards = "IEC 62109 / 61727 / 62116"
        ),
        // Crown
        SolarInverterDatasheet(
            id = "crown_elego_6k", brand = "Crown", series = "Elego IP65", model = "Elego 6kW IP65",
            kind = InverterKind.HYBRID, phaseLabel = "1Φ", ratedAcKw = 6.0, maxPvKw = 7.0,
            maxDcInputV = 500.0, startupV = 120.0, mpptMinV = 120.0, mpptMaxV = 450.0,
            mpptCount = 1, stringsPerMppt = 1, maxInputCurrentPerMpptA = 18.0, maxEfficiencyPct = 93.5,
            batteryVoltageNote = "48V LV (BMS RS485/CAN)", ipRating = "IP65", warrantyYr = 2,
            sredaStatus = SredaStatus.VERIFY_MODEL, bdAvailabilityNote = "Select Crown models listed; verify specific Elego variant",
            standards = "IEC 62109-1/2"
        ),
        SolarInverterDatasheet(
            id = "crown_arceus_58", brand = "Crown", series = "Arceus", model = "Arceus-5.8KW",
            kind = InverterKind.OFF_GRID, phaseLabel = "1Φ", ratedAcKw = 5.8, maxPvKw = 6.0,
            maxDcInputV = 500.0, startupV = 120.0, mpptMinV = 120.0, mpptMaxV = 430.0,
            mpptCount = 1, stringsPerMppt = 1, maxInputCurrentPerMpptA = 18.0, maxEfficiencyPct = 93.0,
            batteryVoltageNote = "48V LV (Parallel up to 9)", ipRating = "IP21", warrantyYr = 2,
            sredaStatus = SredaStatus.VERIFY_MODEL, bdAvailabilityNote = "Off-grid/backup focus; check net-metering approval before export",
            standards = "IEC 62109-1/2"
        ),
        SolarInverterDatasheet(
            id = "crown_yorker_65", brand = "Crown", series = "Yorker Pro", model = "CSE-YP6.5K48VP1",
            kind = InverterKind.HYBRID, phaseLabel = "1Φ", ratedAcKw = 6.5, maxPvKw = 6.5,
            maxDcInputV = 500.0, startupV = 60.0, mpptMinV = 60.0, mpptMaxV = 450.0,
            mpptCount = 1, stringsPerMppt = 1, maxInputCurrentPerMpptA = 20.0, maxEfficiencyPct = 94.0,
            batteryVoltageNote = "48V LV (Works battery-less)", ipRating = "IP54", warrantyYr = 2,
            sredaStatus = SredaStatus.VERIFY_MODEL, bdAvailabilityNote = "Verify active SREDA grid-tie listing before installation",
            standards = "IEC 62109-1/2"
        )
    ) + SredaApprovedModels.extraInverters

    val brandComplianceSummary: List<BrandComplianceRow> by lazy {
        val panelRows = panelBrands.map { brand ->
            val models = panels.filter { it.brand == brand }
            BrandComplianceRow(
                brand = brand,
                category = "Panel",
                modelCount = models.size,
                sredaStatus = SredaStatus.LISTED_BRAND,
                note = when (brand) {
                    "Omera Solar" -> "Bangladesh-based brand; BSTI/BUET tested models enlisted"
                    else -> "Tier-1 brand with enlisted Net Metering models in BD"
                }
            )
        }
        val invRows = inverterBrands.map { brand ->
            val models = inverters.filter { it.brand == brand }
            val topStatus = when {
                models.any { it.sredaStatus == SredaStatus.LISTED_BRAND } -> SredaStatus.LISTED_BRAND
                models.any { it.sredaStatus == SredaStatus.VERIFY_MODEL } -> SredaStatus.VERIFY_MODEL
                else -> SredaStatus.NOT_LISTED
            }
            BrandComplianceRow(
                brand = brand,
                category = "Inverter",
                modelCount = models.size,
                sredaStatus = topStatus,
                note = when (brand) {
                    "Solis", "Growatt", "Deye", "GoodWe", "SolaX", "Huawei", "Sungrow", "Sofar", "SMA", "Fronius", "Sunways", "SAJ", "Chint Power", "KACO", "Inhenergy" ->
                        "Grid-tied/selected hybrid models enlisted on SREDA"
                    "Crown" -> "VMGI 1Φ/3Φ models approved on SREDA; verify off-grid SKUs"
                    "Lesso" -> "Lesso 595W panel enlisted; verify inverter series on SREDA portal"
                    "Gospower" -> "Strong backup/hybrid range in BD; confirm grid-tie cert"
                    else -> "Available via BD distributors; confirm active SREDA status"
                }
            )
        }
        panelRows + invRows
    }

    /** Matches a panel and inverter using Bangladesh design temperatures (5°C cold, 65°C max cell). */
    fun matchPanelToInverter(
        panel: SolarPanelDatasheet,
        inverter: SolarInverterDatasheet,
        minAmbientC: Double = 5.0,
        maxCellC: Double = 65.0
    ): StringMatchResult {
        val vocCold = panel.vocV * (1.0 + (panel.tempCoeffVocPctPerC / 100.0) * (minAmbientC - 25.0))
        val vmpHot = panel.vmpV * (1.0 + (panel.tempCoeffPmpPctPerC / 100.0) * (maxCellC - 25.0))

        val nsMinStart = ceil(inverter.startupV / vmpHot).toInt().coerceAtLeast(1)
        val nsMinMpptHot = ceil(inverter.mpptMinV / vmpHot).toInt().coerceAtLeast(1)
        val nsMin = maxOf(nsMinStart, nsMinMpptHot)

        val nsMaxVocCold = floor(inverter.maxDcInputV / vocCold).toInt()
        val nsMaxMppt = floor(inverter.mpptMaxV / panel.vmpV).toInt()
        val nsMax = minOf(nsMaxVocCold, nsMaxMppt)

        val isCompatible = nsMax >= nsMin && nsMax >= 1
        val nsRec = if (isCompatible) {
            val targetV = ((inverter.mpptMinV + inverter.mpptMaxV) * 0.58).coerceIn(inverter.mpptMinV, inverter.mpptMaxV)
            (targetV / panel.vmpV).toInt().coerceIn(nsMin, nsMax)
        } else {
            nsMax.coerceAtLeast(1)
        }

        val currentOk = panel.impA <= inverter.maxInputCurrentPerMpptA * 1.15
        val parallelPerMppt = (inverter.maxInputCurrentPerMpptA / panel.impA).toInt()
            .coerceIn(1, inverter.stringsPerMppt.coerceAtLeast(1))
        val totalStrings = parallelPerMppt * inverter.mpptCount
        val recArrayKw = (nsRec * totalStrings * panel.pmaxW) / 1000.0
        val dcAcRatio = recArrayKw / inverter.ratedAcKw.coerceAtLeast(0.1)

        val verdict = when {
            !isCompatible -> "INCOMPATIBLE"
            panel.impA > inverter.maxInputCurrentPerMpptA * 1.10 -> "CLIPPING RISK"
            dcAcRatio > 1.35 -> "OVER-SIZED DC"
            else -> "COMPATIBLE"
        }

        val notes = when {
            !isCompatible -> "Cold Voc=${fmt1(vocCold)}V or hot Vmp=${fmt1(vmpHot)}V leaves no valid series count inside ${fmt0(inverter.mpptMinV)}–${fmt0(inverter.mpptMaxV)}V (max ${fmt0(inverter.maxDcInputV)}V)."
            panel.impA > inverter.maxInputCurrentPerMpptA -> "Panel Imp (${fmt1(panel.impA)}A) slightly exceeds MPPT Imax (${fmt1(inverter.maxInputCurrentPerMpptA)}A); minor peak-sun clipping expected."
            else -> "Use $nsRec panels/string ($totalStrings total strings across ${inverter.mpptCount} MPPT). String Voc(5°C)=${fmt1(nsRec * vocCold)}V, Vmp(65°C)=${fmt1(nsRec * vmpHot)}V."
        }

        return StringMatchResult(
            panel = panel,
            inverter = inverter,
            vocColdV = vocCold,
            vmpHotV = vmpHot,
            nsMinStart = nsMinStart,
            nsMinMpptHot = nsMinMpptHot,
            nsMaxVocCold = nsMaxVocCold,
            nsMaxMppt = nsMaxMppt,
            nsRecommended = nsRec,
            parallelStringsPerMppt = parallelPerMppt,
            recommendedArrayKw = recArrayKw,
            dcAcRatio = dcAcRatio,
            currentOk = currentOk,
            isCompatible = isCompatible,
            verdict = verdict,
            notes = notes
        )
    }

    data class ArrayStringInverterPlan(
        val panel: SolarPanelDatasheet,
        val inverter: SolarInverterDatasheet,
        val inverterCount: Int,
        val nsPerString: Int,
        val totalStrings: Int,
        val stringsPerInverter: Int,
        val stringVocColdV: Double,
        val stringVmpHotV: Double,
        val stringIscDesignA: Double,
        val actualDcKwp: Double,
        val totalAcKw: Double,
        val dcAcRatio: Double,
        val verdict: String
    ) {
        val inverterDisplayName: String
            get() = if (inverterCount > 1) "${inverterCount}× ${inverter.brand} ${inverter.model}" else "${inverter.brand} ${inverter.model}"

        val isThreePhaseAc: Boolean
            get() = inverter.phaseLabel.startsWith("3") || totalAcKw >= 8.0

        val acRatedCurrentA: Double
            get() = if (isThreePhaseAc) {
                (totalAcKw * 1000.0) / (kotlin.math.sqrt(3.0) * 400.0 * 0.99)
            } else {
                (totalAcKw * 1000.0) / (230.0 * 0.99)
            }

        val recommendedAcBreakerA: Int
            get() = com.example.domain.calculators.MotorVfdCableEngine.recommendBreakerForCurrent(
                ratedCurrentA = acRatedCurrentA,
                isThreePhase = isThreePhaseAc
            ).ratingA

        val acBreakerType: String
            get() = com.example.domain.calculators.MotorVfdCableEngine.recommendBreakerForCurrent(
                ratedCurrentA = acRatedCurrentA,
                isThreePhase = isThreePhaseAc
            ).breakerType
    }

    fun recommendStringAndInverterForArray(
        targetKwp: Double,
        panelWatts: Double = 585.0,
        moduleCount: Int = 0,
        minAmbientC: Double = 5.0,
        maxCellC: Double = 65.0
    ): ArrayStringInverterPlan {
        val safeKw = targetKwp.coerceAtLeast(1.0)
        val panel = panels.minByOrNull {
            val wattDiff = kotlin.math.abs(it.pmaxW - panelWatts)
            val brandBonus = if (it.sredaStatus == SredaStatus.LISTED_BRAND) 0.0 else 5.0
            wattDiff + brandBonus
        } ?: panels.first()

        val effModules = if (moduleCount > 0) moduleCount else ceil((safeKw * 1000.0) / panel.pmaxW).toInt().coerceAtLeast(1)
        val actualDcKw = (effModules * panel.pmaxW) / 1000.0
        val wantThreePhase = actualDcKw >= 8.0

        val candidatePool = inverters
            .filter { it.kind != InverterKind.OFF_GRID }
            .filter { if (wantThreePhase) it.phaseLabel.startsWith("3") else it.phaseLabel.startsWith("1") }
            .ifEmpty { inverters.filter { it.kind != InverterKind.OFF_GRID } }

        var bestInv = candidatePool.first()
        var bestCount = 1
        var bestMatch = matchPanelToInverter(panel, bestInv, minAmbientC, maxCellC)
        var bestScore = Double.MAX_VALUE

        for (inv in candidatePool) {
            val m = matchPanelToInverter(panel, inv, minAmbientC, maxCellC)
            if (!m.isCompatible) continue
            val idealAc = actualDcKw / 1.15
            val cnt = kotlin.math.round(idealAc / inv.ratedAcKw.coerceAtLeast(0.5)).toInt().coerceAtLeast(1)
            val totalAc = cnt * inv.ratedAcKw
            val ratio = actualDcKw / totalAc.coerceAtLeast(0.1)
            val ratioPenalty = when {
                ratio in 1.04..1.26 -> kotlin.math.abs(ratio - 1.15) * 10.0
                ratio in 0.90..1.40 -> kotlin.math.abs(ratio - 1.15) * 24.0 + 3.0
                else -> kotlin.math.abs(ratio - 1.15) * 45.0 + 12.0
            }
            val unitPenalty = if (actualDcKw <= 130.0) (cnt - 1) * 3.5 else kotlin.math.abs(cnt - 2) * 1.2
            val sredaPenalty = if (inv.sredaStatus == SredaStatus.LISTED_BRAND) 0.0 else 4.0
            val phaseBonus = if (wantThreePhase == inv.phaseLabel.startsWith("3")) 0.0 else 15.0
            val totalScore = ratioPenalty + unitPenalty + sredaPenalty + phaseBonus
            if (totalScore < bestScore) {
                bestScore = totalScore
                bestInv = inv
                bestCount = cnt
                bestMatch = m
            }
        }

        val nsMin = bestMatch.nsMinMpptHot.coerceAtLeast(bestMatch.nsMinStart).coerceAtLeast(1)
        val nsMax = bestMatch.nsMaxVocCold.coerceAtMost(bestMatch.nsMaxMppt).coerceAtLeast(nsMin)
        val recNs = bestMatch.nsRecommended.coerceIn(nsMin, nsMax)

        // Pick series count in valid range that packs effModules with minimal leftover while staying close to recNs
        val bestNs = (nsMin..nsMax).minByOrNull { cand ->
            val rem = effModules % cand
            val tailPenalty = if (rem == 0) 0.0 else minOf(rem, cand - rem).toDouble() / cand * 2.0
            val distPenalty = kotlin.math.abs(cand - recNs) * 0.22
            tailPenalty + distPenalty
        } ?: recNs

        val totalStrings = ceil(effModules.toDouble() / bestNs.coerceAtLeast(1)).toInt().coerceAtLeast(1)
        val stringsPerInv = ceil(totalStrings.toDouble() / bestCount.coerceAtLeast(1)).toInt().coerceAtLeast(1)
        val totalAc = bestCount * bestInv.ratedAcKw
        val ratio = actualDcKw / totalAc.coerceAtLeast(0.1)

        return ArrayStringInverterPlan(
            panel = panel,
            inverter = bestInv,
            inverterCount = bestCount,
            nsPerString = bestNs,
            totalStrings = totalStrings,
            stringsPerInverter = stringsPerInv,
            stringVocColdV = bestNs * bestMatch.vocColdV,
            stringVmpHotV = bestNs * bestMatch.vmpHotV,
            stringIscDesignA = 1.25 * panel.iscA,
            actualDcKwp = actualDcKw,
            totalAcKw = totalAc,
            dcAcRatio = ratio,
            verdict = bestMatch.verdict
        )
    }

    private fun fmt0(v: Double) = String.format(java.util.Locale.US, "%.0f", v)
    private fun fmt1(v: Double) = String.format(java.util.Locale.US, "%.1f", v)
}
