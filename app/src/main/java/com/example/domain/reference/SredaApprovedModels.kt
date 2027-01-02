package com.example.domain.reference

/**
 * Additional verified SREDA Net Metering approved solar module, single-phase inverter,
 * and three-phase inverter models sourced from the official SREDA registries
 * (sreda.gov.bd / nsrra.sreda.gov.bd).
 *
 * Electrical values reflect typical manufacturer STC/grid-tied datasheets for the model class;
 * always verify exact SKU revision & active certificate validity on the official SREDA portal.
 */
object SredaApprovedModels {

    const val URL_APPROVED_MODULES =
        "https://sreda.gov.bd/pages/static-pages/approved-solar-modules-qvb15j-6b055628ace001488a66b02f"
    const val URL_APPROVED_3PH_INVERTERS =
        "https://sreda.gov.bd/pages/static-pages/approved-three-phase-inverter-qpexo4-6b0555ff9a2bfbb899a431ec"
    const val URL_APPROVED_1PH_INVERTERS =
        "https://sreda.gov.bd/pages/static-pages/approved-single-phase-inverter-ee64un-6b0555e9862c6f28f3d1a528"

    private const val PV_STD = "BDS IEC 61215 / 61730"
    private const val INV_STD = "BDS IEC 61727 / 62116 / 62109"

    private fun pv(
        id: String,
        brand: String,
        series: String,
        model: String,
        pmax: Double,
        voc: Double,
        vmp: Double,
        isc: Double,
        imp: Double,
        eff: Double,
        cells: Int,
        dim: String,
        wt: Double,
        tech: String = "N-type TOPCon Bifacial",
        bifacial: Boolean = true,
        betaVoc: Double = -0.25,
        gammaPmp: Double = -0.29,
        note: String = "SREDA Net Metering approved module"
    ) = SolarPanelDatasheet(
        id = id, brand = brand, series = series, model = model,
        pmaxW = pmax, vocV = voc, vmpV = vmp, iscA = isc, impA = imp,
        efficiencyPct = eff, tempCoeffVocPctPerC = betaVoc, tempCoeffPmpPctPerC = gammaPmp,
        cellTech = tech, cellCount = cells, dimensionsMm = dim, weightKg = wt,
        bifacial = bifacial, maxSystemV = 1500, warrantyProductYr = 12, warrantyPerfYr = 30,
        sredaStatus = SredaStatus.LISTED_BRAND, bdOriginNote = note, standards = PV_STD
    )

    private fun inv(
        id: String,
        brand: String,
        series: String,
        model: String,
        kind: InverterKind,
        phase: String,
        acKw: Double,
        maxPvKw: Double,
        maxDcV: Double,
        startV: Double,
        mpptMin: Double,
        mpptMax: Double,
        mpptCount: Int,
        strPerMppt: Int,
        maxI: Double,
        eff: Double,
        batt: String = "Grid-tied (No Battery)",
        ip: String = "IP65",
        note: String = "SREDA Net Metering approved inverter"
    ) = SolarInverterDatasheet(
        id = id, brand = brand, series = series, model = model,
        kind = kind, phaseLabel = phase, ratedAcKw = acKw, maxPvKw = maxPvKw,
        maxDcInputV = maxDcV, startupV = startV, mpptMinV = mpptMin, mpptMaxV = mpptMax,
        mpptCount = mpptCount, stringsPerMppt = strPerMppt, maxInputCurrentPerMpptA = maxI,
        maxEfficiencyPct = eff, batteryVoltageNote = batt, ipRating = ip, warrantyYr = 5,
        sredaStatus = SredaStatus.LISTED_BRAND, bdAvailabilityNote = note, standards = INV_STD
    )

    val extraPanels: List<SolarPanelDatasheet> = listOf(
        // LONGi
        pv("longi_lr5_590hgd", "LONGi", "Hi-MO 5/7", "LR5-72HGD-590M", 590.0, 51.85, 43.35, 14.42, 13.61, 22.8, 144, "2278 × 1134 × 30", 31.8, "N-type HPDC Bifacial", true, -0.23, -0.28),
        pv("longi_lr7_610hgd", "LONGi", "Hi-MO 7", "LR7-72HGD-610M", 610.0, 52.39, 44.22, 14.63, 13.80, 22.6, 144, "2382 × 1134 × 30", 33.5, "N-type HPDC Bifacial", true, -0.23, -0.28),
        pv("longi_lr7_620hth", "LONGi", "Hi-MO 6/7", "LR7-72HTH-620M", 620.0, 53.00, 44.80, 14.65, 13.84, 23.0, 144, "2382 × 1134 × 30", 32.0, "HPBC Monofacial", false, -0.23, -0.28),
        pv("longi_lr7_645hvh", "LONGi", "Hi-MO 9", "LR7-72HVH-645M", 645.0, 53.80, 45.35, 15.05, 14.22, 23.9, 144, "2382 × 1134 × 30", 32.5, "HPBC 2.0 Monofacial", false, -0.22, -0.26),
        pv("longi_lr8_625hgd", "LONGi", "Hi-MO X10/8", "LR8-66HGD-625M", 625.0, 48.60, 40.90, 16.12, 15.28, 23.1, 132, "2382 × 1134 × 30", 33.5, "N-type HPDC Bifacial", true, -0.23, -0.28),
        pv("longi_lr8_650hyd", "LONGi", "Hi-MO 9", "LR8-66HYD-650M", 650.0, 49.40, 41.60, 16.48, 15.63, 24.1, 132, "2382 × 1134 × 30", 33.5, "HPBC 2.0 Bifacial", true, -0.22, -0.26),
        pv("longi_lr8_650hvd", "LONGi", "Hi-MO 9", "LR8-66HVD-650M", 650.0, 49.40, 41.65, 16.45, 15.61, 24.1, 132, "2382 × 1134 × 30", 33.5, "HPBC 2.0 Bifacial", true, -0.22, -0.26),
        // Jinko Solar
        pv("jinko_550_bdvp", "Jinko Solar", "Tiger Pro", "JKM550M-72HL4-BDVP", 550.0, 49.62, 41.58, 14.03, 13.23, 21.3, 144, "2278 × 1134 × 30", 32.0, "P-type PERC Bifacial", true, -0.28, -0.35),
        pv("jinko_620_hl4m", "Jinko Solar", "Tiger Neo 66", "JKM620N-66HL4M-BDV", 620.0, 48.68, 40.66, 16.12, 15.25, 22.95, 132, "2382 × 1134 × 30", 32.4),
        pv("jinko_630_hl4m", "Jinko Solar", "Tiger Neo 66", "JKM630N-66HL4M-BDV", 630.0, 49.08, 41.02, 16.24, 15.36, 23.32, 132, "2382 × 1134 × 30", 32.4),
        pv("jinko_645_ql6", "Jinko Solar", "Tiger Neo 3.0", "JKM645N-66QL6-BDV", 645.0, 49.40, 41.32, 16.45, 15.61, 23.88, 132, "2382 × 1134 × 30", 32.5),
        pv("jinko_650_ql6", "Jinko Solar", "Tiger Neo 3.0", "JKM650N-66QL6-BDV", 650.0, 49.60, 41.50, 16.52, 15.66, 24.06, 132, "2382 × 1134 × 30", 32.5),
        pv("jinko_725_hl5", "Jinko Solar", "Tiger Neo 210", "JKM725N-66HL5-BDV", 725.0, 49.28, 41.15, 18.60, 17.62, 23.34, 132, "2384 × 1303 × 33", 38.0),
        // JA Solar
        pv("ja_555_mr", "JA Solar", "DeepBlue 3.0", "JAM72S30-555/MR", 555.0, 50.02, 42.11, 14.07, 13.18, 21.5, 144, "2278 × 1134 × 30", 27.3, "P-type PERC Half-Cell", false, -0.275, -0.35),
        pv("ja_605_lb", "JA Solar", "DeepBlue 4.0 Pro", "JAM66D45-605/LB", 605.0, 48.00, 40.25, 15.86, 15.03, 22.4, 132, "2382 × 1134 × 30", 33.1),
        pv("ja_625_lb", "JA Solar", "DeepBlue 4.0 Pro", "JAM66D45-625/LB", 625.0, 48.80, 40.95, 16.10, 15.26, 23.1, 132, "2382 × 1134 × 30", 33.1),
        pv("ja_640_lb", "JA Solar", "DeepBlue 4.0 Pro", "JAM66D45-640/LB", 640.0, 49.30, 41.40, 16.32, 15.46, 23.7, 132, "2382 × 1134 × 30", 33.1),
        // TW Solar
        pv("tw_615_nh", "TW Solar", "TNC-G12R", "TWMNH-66HD615", 615.0, 48.70, 40.65, 15.90, 15.13, 22.8, 132, "2382 × 1134 × 30", 32.8),
        pv("tw_720_nf", "TW Solar", "TNC-G12", "TWMNF-66HD720", 720.0, 49.10, 41.05, 18.50, 17.54, 23.2, 132, "2384 × 1303 × 33", 38.5),
        pv("tw_735_nf", "TW Solar", "TNC-G12", "TWMNF-66HD735", 735.0, 49.55, 41.45, 18.68, 17.73, 23.7, 132, "2384 × 1303 × 33", 38.5),
        // Omera Solar (Bangladesh)
        pv("omera_rn1_580", "Omera Solar", "RN1 TOPCon", "RN1-24S580B72N16B", 580.0, 51.60, 42.90, 14.22, 13.52, 22.45, 144, "2278 × 1134 × 30", 31.2, note = "SREDA-enlisted Bangladesh brand (BSTI/BUET)"),
        pv("omera_rn1_630", "Omera Solar", "RN1 TOPCon", "RN1-24S630B78N16B", 630.0, 56.85, 47.20, 14.12, 13.35, 22.54, 156, "2465 × 1134 × 30", 34.0, note = "SREDA-enlisted Bangladesh brand (BSTI/BUET)"),
        // Trina Solar
        pv("trina_580de19r", "Trina Solar", "Vertex", "TSM-580DE19R", 580.0, 45.20, 37.60, 16.32, 15.43, 21.5, 132, "2384 × 1096 × 30", 29.0, "P-type PERC Mono", false, -0.25, -0.34),
        pv("trina_620ne19r", "Trina Solar", "Vertex N", "TSM-620NE19R.70", 620.0, 48.60, 40.50, 16.16, 15.31, 22.9, 132, "2382 × 1134 × 30", 33.7),
        pv("trina_625neg19", "Trina Solar", "Vertex N", "TSM-625NEG19RC.70", 625.0, 48.80, 40.70, 16.22, 15.36, 23.1, 132, "2382 × 1134 × 30", 33.7),
        pv("trina_635neg19", "Trina Solar", "Vertex N", "TSM-635NEG19RC.20", 635.0, 49.20, 41.05, 16.32, 15.47, 23.5, 132, "2382 × 1134 × 30", 33.7),
        // Canadian Solar
        pv("cs_540ms", "Canadian Solar", "HiKu6", "CS6W-540MS", 540.0, 49.40, 41.50, 13.86, 13.02, 21.1, 144, "2261 × 1134 × 35", 27.6, "P-type PERC Mono", false, -0.26, -0.34),
        pv("cs_550ms", "Canadian Solar", "HiKu6", "CS6W-550MS", 550.0, 49.60, 41.90, 14.00, 13.13, 21.5, 144, "2261 × 1134 × 35", 27.6, "P-type PERC Mono", false, -0.26, -0.34),
        pv("cs_700tb", "Canadian Solar", "TOPBiHiKu7", "CS7N-700TB-AG", 700.0, 48.30, 40.20, 18.42, 17.42, 22.5, 132, "2384 × 1303 × 33", 37.8),
        pv("cs_715tb", "Canadian Solar", "TOPBiHiKu7", "CS7N-715TB-AG", 715.0, 48.90, 40.70, 18.56, 17.57, 23.0, 132, "2384 × 1303 × 33", 37.8),
        // Astronergy
        pv("astro_590hc", "Astronergy", "ASTRO N5", "CHSM72N(DG)/F-HC-590", 590.0, 52.00, 43.20, 14.32, 13.66, 22.8, 144, "2278 × 1134 × 30", 32.1),
        pv("astro_635bh", "Astronergy", "ASTRO N7", "CHSM66RN(DG)F-BH-635", 635.0, 48.95, 40.90, 16.38, 15.53, 23.5, 132, "2382 × 1134 × 30", 32.7),
        pv("astro_640rn", "Astronergy", "ASTRO N7", "CHSM66RN(DG)F-BH-640", 640.0, 49.15, 41.10, 16.44, 15.57, 23.7, 132, "2382 × 1134 × 30", 32.7),
        pv("astro_640n78", "Astronergy", "ASTRO N5s", "CHSM78N(DG)F-BH-640", 640.0, 56.60, 47.00, 14.28, 13.62, 22.9, 156, "2465 × 1134 × 30", 34.8),
        // Risen
        pv("risen_660m", "Risen", "Titan", "RSM132-8-660M", 660.0, 45.65, 38.05, 18.35, 17.35, 21.2, 132, "2384 × 1303 × 35", 35.5, "P-type PERC Mono", false, -0.25, -0.34),
        pv("risen_710bndg", "Risen", "Hyper-ion HJT", "RSM132-8-710BNDG", 710.0, 49.85, 42.10, 17.75, 16.87, 22.86, 132, "2384 × 1303 × 33", 38.2, "N-type HJT Bifacial", true, -0.22, -0.24),
        // Lesso
        pv("lesso_595hbd", "Lesso", "182 Bifacial", "595C(HBD)72(182)", 595.0, 52.35, 43.45, 14.42, 13.70, 23.0, 144, "2278 × 1134 × 30", 32.0, note = "SREDA-enlisted Lesso module (BSTI tested)"),
        // Yingli
        pv("yingli_410d", "Yingli", "YLM 2.0", "YL410D-36b 1/2", 410.0, 48.20, 40.30, 10.75, 10.17, 20.4, 144, "2000 × 1002 × 40", 22.5, "P-type PERC Mono", false, -0.29, -0.36),
        // GCL (verified on sreda.gov.bd)
        pv("gcl_m10_550", "GCL", "M10 Half-Cell", "GCL M10/72H550", 550.0, 49.90, 41.80, 13.95, 13.16, 21.3, 144, "2278 × 1134 × 30", 27.9, "P-type PERC Mono", false, -0.27, -0.35, note = "SREDA BSTI DHK-CC-0591 (2023-05-07)"),
        pv("gcl_nt12r_625", "GCL", "NT12R TOPCon", "GCL-NT12R/66GDF625", 625.0, 48.85, 40.70, 16.18, 15.36, 23.1, 132, "2382 × 1134 × 30", 32.5, note = "SREDA BSTI Ref# 413437 (2026-09-27)"),
        pv("gcl_nt12_720", "GCL", "NT12 TOPCon", "GCL-NT12/66GDF720", 720.0, 49.15, 41.10, 18.50, 17.52, 23.2, 132, "2384 × 1303 × 33", 38.2, note = "SREDA BSTI Ref# 413438 (2026-09-27)"),
        // Sunman (verified on sreda.gov.bd)
        pv("sunman_smf520", "Sunman", "eArc Lightweight", "SMF520J-12X12UW", 520.0, 49.20, 41.10, 13.48, 12.66, 20.6, 144, "2246 × 1126 × 2", 8.2, "Mono PERC Flexible", false, -0.28, -0.35, note = "SREDA BSTI Ref# 24077 (lightweight glass-free module)"),
        // Additional LONGi, Jinko & Trina SKUs verified on sreda.gov.bd
        pv("longi_lr8_620hgd", "LONGi", "Hi-MO 8", "LR8-66HGD-620M", 620.0, 48.45, 40.75, 16.05, 15.22, 23.0, 132, "2382 × 1134 × 30", 33.5, "N-type HPDC Bifacial", true, -0.23, -0.28),
        pv("jinko_585_vl", "Jinko Solar", "Tiger Neo", "JKM585N-72HL4-V-L", 585.0, 52.47, 43.52, 14.09, 13.44, 22.65, 144, "2278 × 1134 × 30", 27.5, "N-type TOPCon Mono", false, -0.25, -0.29),
        pv("jinko_630_78hl4", "Jinko Solar", "Tiger Neo 78", "JKM630N-78HL4BDV", 630.0, 56.95, 47.25, 14.15, 13.34, 22.54, 156, "2465 × 1134 × 30", 34.0),
        pv("trina_620neg19rc", "Trina Solar", "Vertex N", "TSM-620NEG19RC.70", 620.0, 48.60, 40.50, 16.16, 15.31, 22.9, 132, "2382 × 1134 × 30", 33.7),
        pv("trina_630neg19rc", "Trina Solar", "Vertex N", "TSM-630NEG19RC.20", 630.0, 49.00, 40.85, 16.27, 15.42, 23.3, 132, "2382 × 1134 × 30", 33.7)
    )

    val extraInverters: List<SolarInverterDatasheet> = listOf(
        // Single-Phase SREDA-approved
        inv("huawei_3k_l1", "Huawei", "SUN2000-L1", "SUN2000-3KTL-L1", InverterKind.HYBRID, "1Φ", 3.0, 4.5, 600.0, 100.0, 90.0, 560.0, 2, 1, 12.5, 98.3, "HV LUNA2000 Compatible"),
        inv("huawei_6k_l1", "Huawei", "SUN2000-L1", "SUN2000-6KTL-L1", InverterKind.HYBRID, "1Φ", 6.0, 9.0, 600.0, 100.0, 90.0, 560.0, 2, 1, 12.5, 98.4, "HV LUNA2000 Compatible"),
        inv("solis_eh1p_3k", "Solis", "S6-EH1P", "S6-EH1P3K-L-PLUS", InverterKind.HYBRID, "1Φ", 3.0, 4.8, 600.0, 90.0, 90.0, 500.0, 2, 1, 16.0, 97.2, "48V LV (LFP / Lead-Acid)", "IP66"),
        inv("solis_eh1p_5k", "Solis", "S6-EH1P", "S6-EH1P5K-L-PLUS", InverterKind.HYBRID, "1Φ", 5.0, 8.0, 600.0, 90.0, 90.0, 500.0, 2, 1, 16.0, 97.6, "48V LV (LFP / Lead-Acid)", "IP66"),
        inv("solis_eh1p_5k_pro", "Solis", "S6-EH1P PRO", "S6-EH1P5K-L-PRO", InverterKind.HYBRID, "1Φ", 5.0, 8.0, 600.0, 90.0, 90.0, 500.0, 2, 1, 16.0, 97.7, "48V LV (LFP BMS)", "IP66"),
        inv("solis_eh1p_8k", "Solis", "S6-EH1P", "S6-EH1P8K-L-PLUS", InverterKind.HYBRID, "1Φ", 8.0, 12.8, 600.0, 90.0, 90.0, 500.0, 2, 2, 22.0, 97.6, "48V LV (190A chg/dischg)", "IP66"),
        inv("solis_eh1p_10k", "Solis", "S6-EH1P", "S6-EH1P10K-L-PLUS", InverterKind.HYBRID, "1Φ", 10.0, 16.0, 600.0, 90.0, 90.0, 500.0, 3, 2, 22.0, 97.7, "48V LV (LFP BMS)", "IP66"),
        inv("growatt_mic_1k", "Growatt", "MIC TL-X", "MIC 1000TL-X", InverterKind.ON_GRID, "1Φ", 1.0, 1.4, 500.0, 50.0, 50.0, 500.0, 1, 1, 13.0, 97.4),
        inv("deye_3k_g04p1", "Deye", "SUN-G04P1", "SUN-3K-G04P1", InverterKind.ON_GRID, "1Φ", 3.0, 3.9, 550.0, 80.0, 70.0, 500.0, 1, 1, 13.0, 97.5),
        inv("deye_5k_g04", "Deye", "SUN-G04", "SUN-5K-G04", InverterKind.ON_GRID, "1Φ", 5.0, 6.5, 550.0, 80.0, 70.0, 500.0, 2, 1, 13.0, 97.5),
        inv("goodwe_1k_xs", "GoodWe", "XS G3", "GW1000-XS-30", InverterKind.ON_GRID, "1Φ", 1.0, 1.5, 600.0, 50.0, 40.0, 560.0, 1, 1, 15.0, 97.2),
        inv("goodwe_3k_esc10", "GoodWe", "ES-C10", "GW3000-ES-C10", InverterKind.HYBRID, "1Φ", 3.0, 4.5, 550.0, 60.0, 60.0, 500.0, 2, 1, 16.0, 97.6, "48V LV (LFP BMS)"),
        inv("goodwe_5k_esc10", "GoodWe", "ES-C10", "GW5000-ES-C10", InverterKind.HYBRID, "1Φ", 5.0, 7.5, 550.0, 60.0, 60.0, 500.0, 2, 1, 16.0, 97.6, "48V LV (LFP BMS)"),
        inv("goodwe_6k_esc10", "GoodWe", "ES-C10", "GW6000-ES-C10", InverterKind.HYBRID, "1Φ", 6.0, 9.0, 550.0, 60.0, 60.0, 500.0, 2, 1, 16.0, 97.6, "48V LV (LFP BMS)"),
        inv("solax_x1_hyb_3", "SolaX", "X1-HYB-LV", "X1-HYB-3.0-LV", InverterKind.HYBRID, "1Φ", 3.0, 4.5, 550.0, 90.0, 70.0, 500.0, 2, 1, 16.0, 97.5, "48V LV (LFP BMS)"),
        inv("solax_x1_hyb_5", "SolaX", "X1-HYB-LV", "X1-HYB-5.0-LV", InverterKind.HYBRID, "1Φ", 5.0, 7.5, 550.0, 90.0, 70.0, 500.0, 2, 1, 16.0, 97.6, "48V LV (LFP BMS)"),
        inv("solax_x1_boost_5k", "SolaX", "X1-BOOST G4", "X1-BOOST-5K-G4", InverterKind.ON_GRID, "1Φ", 5.0, 10.0, 600.0, 50.0, 40.0, 560.0, 2, 1, 16.0, 98.0, ip = "IP66"),
        inv("crown_vmgi_5k_sp", "Crown", "VMGI 1Φ", "VMGI-5KW-SP", InverterKind.ON_GRID, "1Φ", 5.0, 6.5, 550.0, 100.0, 90.0, 500.0, 2, 1, 14.0, 97.6, note = "SREDA-approved Crown 1Φ grid-tied model"),
        inv("crown_vmgi_6k_sp", "Crown", "VMGI 1Φ", "VMGI-6KW-SP", InverterKind.ON_GRID, "1Φ", 6.0, 7.8, 550.0, 100.0, 90.0, 500.0, 2, 1, 14.0, 97.7, note = "SREDA-approved Crown 1Φ grid-tied model"),
        inv("crown_vmgi_8k_sp", "Crown", "VMGI 1Φ", "VMGI-8KW-SP", InverterKind.ON_GRID, "1Φ", 8.0, 10.4, 600.0, 120.0, 90.0, 550.0, 2, 1, 16.0, 97.8, note = "SREDA-approved Crown 1Φ grid-tied model"),
        inv("sunways_sth_5k", "Sunways", "STH-LS", "STH-5KTL-LS", InverterKind.HYBRID, "1Φ", 5.0, 7.5, 600.0, 100.0, 90.0, 550.0, 2, 1, 15.0, 97.6, "48V LV (LFP BMS)", note = "SREDA BSTI Ref# 823281 (2026-09-16)"),
        inv("goodwe_3k_xs30", "GoodWe", "XS G3", "GW3000-XS-30", InverterKind.ON_GRID, "1Φ", 3.0, 4.5, 600.0, 50.0, 40.0, 560.0, 1, 1, 15.0, 97.6, note = "SREDA BUET Ref# 638219 (2026-07-07)"),
        inv("crown_vmgi_2k_sp", "Crown", "VMGI 1Φ", "VMGI-2KW-SP", InverterKind.ON_GRID, "1Φ", 2.0, 2.6, 500.0, 80.0, 70.0, 450.0, 1, 1, 13.0, 97.3, note = "SREDA-approved Crown 1Φ grid-tied model"),
        inv("solax_x1_mini_1_5", "SolaX", "X1-MINI G4", "X1-MINI-1.5K-G4", InverterKind.ON_GRID, "1Φ", 1.5, 3.0, 450.0, 50.0, 40.0, 450.0, 1, 1, 16.0, 97.1, ip = "IP66"),
        inv("solax_x1_mini_2_0", "SolaX", "X1-MINI G4", "X1-MINI-2.0K-G4", InverterKind.ON_GRID, "1Φ", 2.0, 4.0, 450.0, 50.0, 40.0, 450.0, 1, 1, 16.0, 97.2, ip = "IP66"),
        inv("solax_x1_mini_3_0", "SolaX", "X1-MINI G4", "X1-MINI-3.0K-G4", InverterKind.ON_GRID, "1Φ", 3.0, 6.0, 550.0, 50.0, 40.0, 520.0, 1, 1, 16.0, 97.5, ip = "IP66"),
        inv("deye_1_5k_g04p1", "Deye", "SUN-G04P1", "SUN-1.5K-G04P1-EU-AM1", InverterKind.ON_GRID, "1Φ", 1.5, 1.95, 500.0, 80.0, 70.0, 450.0, 1, 1, 13.0, 97.3),
        inv("deye_2k_g04p1", "Deye", "SUN-G04P1", "SUN-2K-G04P1-EU-AM1", InverterKind.ON_GRID, "1Φ", 2.0, 2.6, 500.0, 80.0, 70.0, 450.0, 1, 1, 13.0, 97.4),
        inv("growatt_mic_2k", "Growatt", "MIC TL-X", "MIC 2000TL-X", InverterKind.ON_GRID, "1Φ", 2.0, 2.8, 500.0, 50.0, 50.0, 500.0, 1, 1, 13.0, 97.6),
        inv("inhenergy_si_1k", "Inhenergy", "SI-S2", "SI-1K-S2", InverterKind.ON_GRID, "1Φ", 1.0, 1.3, 500.0, 60.0, 50.0, 450.0, 1, 1, 12.5, 97.0, note = "SREDA-approved Inhenergy 1Φ inverter"),
        inv("inhenergy_si_2k", "Inhenergy", "SI-S2", "SI-2K-S2", InverterKind.ON_GRID, "1Φ", 2.0, 2.6, 500.0, 60.0, 50.0, 450.0, 1, 1, 12.5, 97.2, note = "SREDA-approved Inhenergy 1Φ inverter"),

        // Three-Phase SREDA-approved
        inv("sungrow_sg15rt", "Sungrow", "SG RT-P2", "SG15RT-P2", InverterKind.ON_GRID, "3Φ", 15.0, 22.5, 1100.0, 180.0, 160.0, 1000.0, 2, 2, 25.0, 98.5),
        inv("sungrow_sg33cx", "Sungrow", "SG CX-P2", "SG33CX-P2", InverterKind.ON_GRID, "3Φ", 33.0, 49.5, 1100.0, 200.0, 200.0, 1000.0, 3, 2, 30.0, 98.7, ip = "IP66"),
        inv("sungrow_sg50cx", "Sungrow", "SG CX-P2", "SG50CX-P2", InverterKind.ON_GRID, "3Φ", 50.0, 75.0, 1100.0, 200.0, 200.0, 1000.0, 4, 2, 30.0, 98.5, ip = "IP66"),
        inv("sungrow_sg110cx", "Sungrow", "SG CX", "SG110CX", InverterKind.ON_GRID, "3Φ", 110.0, 154.0, 1100.0, 250.0, 200.0, 1000.0, 9, 2, 26.0, 98.7, ip = "IP66"),
        inv("sungrow_sg150cx", "Sungrow", "SG CX", "SG150CX", InverterKind.ON_GRID, "3Φ", 150.0, 225.0, 1100.0, 250.0, 200.0, 1000.0, 10, 2, 32.0, 98.8, ip = "IP66"),
        inv("sungrow_sg350hx", "Sungrow", "SG HX", "SG350HX-20", InverterKind.ON_GRID, "3Φ", 350.0, 525.0, 1500.0, 550.0, 500.0, 1500.0, 16, 2, 40.0, 99.0, ip = "IP66"),
        inv("huawei_8k_m0", "Huawei", "SUN2000-M0", "SUN2000-8KTL-M0", InverterKind.ON_GRID, "3Φ", 8.0, 12.0, 1100.0, 200.0, 140.0, 980.0, 2, 1, 11.0, 98.6),
        inv("huawei_30k_m3", "Huawei", "SUN2000-M3", "SUN2000-30KTL-M3", InverterKind.ON_GRID, "3Φ", 30.0, 45.0, 1100.0, 200.0, 200.0, 1000.0, 4, 2, 27.0, 98.7, ip = "IP66"),
        inv("huawei_36k_tl", "Huawei", "SUN2000", "SUN2000-36KTL", InverterKind.ON_GRID, "3Φ", 36.0, 54.0, 1100.0, 250.0, 200.0, 1000.0, 4, 2, 22.0, 98.6),
        inv("huawei_40k_m3", "Huawei", "SUN2000-M3", "SUN2000-40KTL-M3", InverterKind.ON_GRID, "3Φ", 40.0, 60.0, 1100.0, 200.0, 200.0, 1000.0, 4, 2, 27.0, 98.7, ip = "IP66"),
        inv("huawei_60k_m0", "Huawei", "SUN2000-M0", "SUN2000-60KTL-M0", InverterKind.ON_GRID, "3Φ", 60.0, 90.0, 1100.0, 200.0, 200.0, 1000.0, 6, 2, 22.0, 98.9),
        inv("huawei_100k_m1", "Huawei", "SUN2000-M1", "SUN2000-100KTL-M1", InverterKind.ON_GRID, "3Φ", 100.0, 150.0, 1100.0, 200.0, 200.0, 1000.0, 10, 2, 26.0, 98.8),
        inv("huawei_150k_mg0", "Huawei", "SUN2000-MG0", "SUN2000-150K-MG0", InverterKind.ON_GRID, "3Φ", 150.0, 225.0, 1100.0, 200.0, 200.0, 1000.0, 7, 3, 48.0, 98.8, ip = "IP66"),
        inv("huawei_330k_h1", "Huawei", "SUN2000-H1", "SUN2000-330KTL-H1", InverterKind.ON_GRID, "3Φ", 300.0, 450.0, 1500.0, 550.0, 500.0, 1500.0, 6, 4, 65.0, 99.0, ip = "IP66"),
        inv("solis_gr3p_15k", "Solis", "S5-GR3P", "S5-GR3P15K", InverterKind.ON_GRID, "3Φ", 15.0, 22.5, 1100.0, 180.0, 160.0, 1000.0, 2, 2, 32.0, 98.6, ip = "IP66"),
        inv("solis_eh3p_15k", "Solis", "S6-EH3P", "S6-EH3P15K02-NV-YD-L", InverterKind.HYBRID, "3Φ", 15.0, 24.0, 1000.0, 180.0, 200.0, 850.0, 2, 2, 32.0, 97.6, "48V LV (LFP BMS)", "IP66"),
        inv("solis_gc3p_60k", "Solis", "S6-GC3P", "S6-GC3P60K05-NV-ND", InverterKind.ON_GRID, "3Φ", 60.0, 90.0, 1100.0, 195.0, 180.0, 1000.0, 5, 2, 40.0, 98.7, ip = "IP66"),
        inv("solis_80k_5g", "Solis", "5G-PRO", "Solis-80K-5G-PRO", InverterKind.ON_GRID, "3Φ", 80.0, 120.0, 1100.0, 195.0, 180.0, 1000.0, 6, 2, 36.0, 98.7, ip = "IP66"),
        inv("solis_100k_5g", "Solis", "5G-PRO", "Solis-100K-5G-PRO", InverterKind.ON_GRID, "3Φ", 100.0, 150.0, 1100.0, 195.0, 180.0, 1000.0, 8, 2, 36.0, 98.7, ip = "IP66"),
        inv("solis_110k_5g", "Solis", "S5-GC", "S5-GC110K", InverterKind.ON_GRID, "3Φ", 110.0, 165.0, 1100.0, 195.0, 180.0, 1000.0, 10, 2, 32.0, 98.7, ip = "IP66"),
        inv("solis_125k_s6", "Solis", "S6-GC", "S6-GC125K", InverterKind.ON_GRID, "3Φ", 125.0, 187.5, 1100.0, 195.0, 180.0, 1000.0, 10, 2, 36.0, 98.8, ip = "IP66"),
        inv("solis_150k_s6", "Solis", "S6-GC3P", "S6-GC3P150K07-NV-ND", InverterKind.ON_GRID, "3Φ", 150.0, 225.0, 1100.0, 195.0, 180.0, 1000.0, 7, 3, 48.0, 98.8, ip = "IP66"),
        inv("growatt_sph_10k", "Growatt", "SPH BH-UP", "SPH 10000TL3 BH-UP", InverterKind.HYBRID, "3Φ", 10.0, 15.0, 1000.0, 160.0, 120.0, 1000.0, 2, 1, 13.5, 98.2, "HV Battery (100–550V DC)"),
        inv("growatt_mod_15k", "Growatt", "MOD KTL3-X", "MOD 15KTL3-X", InverterKind.ON_GRID, "3Φ", 15.0, 22.5, 1100.0, 160.0, 140.0, 1000.0, 2, 2, 26.0, 98.6, ip = "IP66"),
        inv("growatt_mid_30k", "Growatt", "MID KTL3-X", "MID 30KTL3-X", InverterKind.ON_GRID, "3Φ", 30.0, 45.0, 1100.0, 250.0, 200.0, 1000.0, 3, 2, 32.0, 98.8, ip = "IP66"),
        inv("growatt_max_150k", "Growatt", "MAX LV", "MAX 150KTL3-X LV", InverterKind.ON_GRID, "3Φ", 150.0, 225.0, 1100.0, 200.0, 180.0, 1000.0, 10, 2, 45.0, 98.8, ip = "IP66"),
        inv("goodwe_8k_et", "GoodWe", "ET-L-G10", "GW8K-ET-L-G10", InverterKind.HYBRID, "3Φ", 8.0, 12.0, 1000.0, 180.0, 200.0, 850.0, 2, 1, 16.0, 98.0, "48V LV (LFP BMS)", "IP66"),
        inv("goodwe_30k_sdt", "GoodWe", "SDT C30", "GW30K-SDT-C30", InverterKind.ON_GRID, "3Φ", 30.0, 45.0, 1100.0, 180.0, 180.0, 1000.0, 3, 2, 30.0, 98.6, ip = "IP66"),
        inv("goodwe_50k_et", "GoodWe", "ET 10", "GW50K-ET-10", InverterKind.HYBRID, "3Φ", 50.0, 75.0, 1000.0, 200.0, 200.0, 850.0, 4, 2, 30.0, 98.1, "HV Battery (200–800V DC)", "IP66"),
        inv("goodwe_125k_gt", "GoodWe", "GT Series", "GW125K-GT", InverterKind.ON_GRID, "3Φ", 125.0, 187.5, 1100.0, 200.0, 180.0, 1000.0, 10, 2, 36.0, 98.8, ip = "IP66"),
        inv("goodwe_150k_gt", "GoodWe", "GT G10", "GW150K-GT-G10", InverterKind.ON_GRID, "3Φ", 150.0, 225.0, 1100.0, 200.0, 180.0, 1000.0, 10, 2, 42.0, 98.8, ip = "IP66"),
        inv("solax_x3_mic_15k", "SolaX", "X3-MIC G2", "X3-MIC-15K-G2", InverterKind.ON_GRID, "3Φ", 15.0, 22.5, 1000.0, 150.0, 120.0, 980.0, 2, 2, 26.0, 98.3, ip = "IP66"),
        inv("solax_x3_neo_15k", "SolaX", "X3-NEO LV", "X3-NEO-15K-LV", InverterKind.HYBRID, "3Φ", 15.0, 22.5, 1000.0, 180.0, 160.0, 850.0, 2, 2, 32.0, 97.6, "48V LV (LFP BMS)", "IP65"),
        inv("solax_x3_pro_30k", "SolaX", "X3-PRO G2", "X3-PRO-30K-G2", InverterKind.ON_GRID, "3Φ", 30.0, 45.0, 1100.0, 200.0, 160.0, 980.0, 3, 2, 32.0, 98.5, ip = "IP66"),
        inv("solax_x3_mga_60k", "SolaX", "X3-MGA G2", "X3-MGA-60K-G2", InverterKind.ON_GRID, "3Φ", 60.0, 90.0, 1100.0, 200.0, 180.0, 1000.0, 6, 2, 32.0, 98.7, ip = "IP66"),
        inv("solax_x3_fth_100k", "SolaX", "X3-FORTH", "X3-FTH-100K", InverterKind.ON_GRID, "3Φ", 100.0, 150.0, 1100.0, 200.0, 180.0, 1000.0, 9, 2, 32.0, 98.6, ip = "IP66"),
        inv("solax_x3_fth_110k", "SolaX", "X3-FORTH", "X3-FTH-110K", InverterKind.ON_GRID, "3Φ", 110.0, 165.0, 1100.0, 200.0, 180.0, 1000.0, 10, 2, 32.0, 98.6, ip = "IP66"),
        inv("solax_x3_fth_125k", "SolaX", "X3-FORTH", "X3-FTH-125K", InverterKind.ON_GRID, "3Φ", 125.0, 187.5, 1100.0, 200.0, 180.0, 1000.0, 12, 2, 32.0, 98.6, ip = "IP66"),
        inv("deye_5k_g06", "Deye", "SUN-G06", "SUN-5K-G06", InverterKind.ON_GRID, "3Φ", 5.0, 6.5, 1000.0, 160.0, 140.0, 850.0, 2, 1, 13.0, 97.7),
        inv("deye_15k_g05", "Deye", "SUN-G05", "SUN-15K-G05", InverterKind.ON_GRID, "3Φ", 15.0, 19.5, 1000.0, 160.0, 140.0, 850.0, 2, 2, 26.0, 98.3),
        inv("deye_30k_g04", "Deye", "SUN-G04", "SUN-30K-G04", InverterKind.ON_GRID, "3Φ", 30.0, 39.0, 1100.0, 250.0, 200.0, 1000.0, 2, 3, 40.0, 98.6),
        inv("deye_36k_g04", "Deye", "SUN-G04", "SUN-36K-G04", InverterKind.ON_GRID, "3Φ", 36.0, 46.8, 1100.0, 250.0, 200.0, 1000.0, 3, 2, 32.0, 98.6),
        inv("sofar_33k_g3", "Sofar", "KTLX-G3", "SOFAR 33KTLX-G3", InverterKind.ON_GRID, "3Φ", 33.0, 49.5, 1100.0, 200.0, 180.0, 1000.0, 3, 2, 36.0, 98.6),
        inv("sofar_60000tl", "Sofar", "Commercial", "SOFAR 60000TL", InverterKind.ON_GRID, "3Φ", 60.0, 80.0, 1100.0, 250.0, 200.0, 950.0, 3, 4, 40.0, 98.6),
        inv("sofar_110k_g4", "Sofar", "KTLX-G4", "SOFAR 110KTLX-G4", InverterKind.ON_GRID, "3Φ", 110.0, 165.0, 1100.0, 200.0, 180.0, 1000.0, 10, 2, 36.0, 98.8, ip = "IP66"),
        inv("sma_stp_15_50", "SMA", "Sunny Tripower X", "STP 15-50", InverterKind.ON_GRID, "3Φ", 15.0, 22.5, 1000.0, 188.0, 260.0, 800.0, 3, 2, 24.0, 98.2),
        inv("sma_stp_110_60", "SMA", "CORE2", "STP 110-60", InverterKind.ON_GRID, "3Φ", 110.0, 165.0, 1100.0, 250.0, 500.0, 800.0, 12, 2, 26.0, 98.6, ip = "IP66"),
        inv("sma_stp_125_70", "SMA", "CORE2", "STP 125-70", InverterKind.ON_GRID, "3Φ", 125.0, 187.5, 1100.0, 250.0, 500.0, 800.0, 12, 2, 30.0, 98.6, ip = "IP66"),
        inv("fronius_eco_27", "Fronius", "Eco", "FRONIUS ECO 27.0-3-S", InverterKind.ON_GRID, "3Φ", 27.0, 37.8, 1000.0, 580.0, 580.0, 850.0, 1, 6, 47.7, 98.3),
        inv("crown_vmgi_3k", "Crown", "VMGI 3Φ", "VMGI-3KW", InverterKind.ON_GRID, "3Φ", 3.0, 4.2, 1000.0, 180.0, 160.0, 850.0, 2, 1, 13.0, 97.6, note = "SREDA-approved Crown 3Φ grid-tied model"),
        inv("crown_vmgi_5k", "Crown", "VMGI 3Φ", "VMGI-5KW", InverterKind.ON_GRID, "3Φ", 5.0, 7.0, 1000.0, 180.0, 160.0, 850.0, 2, 1, 13.0, 97.8, note = "SREDA-approved Crown 3Φ grid-tied model"),
        inv("crown_vmgi_15k", "Crown", "VMGI 3Φ", "VMGI-15KW", InverterKind.ON_GRID, "3Φ", 15.0, 21.0, 1000.0, 200.0, 180.0, 850.0, 2, 2, 26.0, 98.4, note = "SREDA-approved Crown 3Φ grid-tied model"),
        inv("crown_vmgi_20k", "Crown", "VMGI 3Φ", "VMGI-20KW", InverterKind.ON_GRID, "3Φ", 20.0, 28.0, 1100.0, 200.0, 180.0, 950.0, 2, 2, 26.0, 98.5, note = "SREDA-approved Crown 3Φ grid-tied model"),
        inv("crown_vmgi_25k", "Crown", "VMGI 3Φ", "VMGI-25KW", InverterKind.ON_GRID, "3Φ", 25.0, 35.0, 1100.0, 200.0, 180.0, 950.0, 2, 2, 30.0, 98.5, note = "SREDA-approved Crown 3Φ grid-tied model"),
        inv("sunways_stt_40k", "Sunways", "STT-KTL", "STT-40KTL", InverterKind.ON_GRID, "3Φ", 40.0, 56.0, 1100.0, 200.0, 180.0, 1000.0, 4, 2, 26.0, 98.6),
        // Additional Three-Phase models verified on sreda.gov.bd
        inv("solis_gc3p_40k", "Solis", "S6-GC3P", "S6-GC3P40K04-NV-ND", InverterKind.ON_GRID, "3Φ", 40.0, 60.0, 1100.0, 195.0, 180.0, 1000.0, 4, 2, 40.0, 98.7, ip = "IP66"),
        inv("growatt_mod_8k", "Growatt", "MOD KTL3-X", "MOD 8000TL3-X", InverterKind.ON_GRID, "3Φ", 8.0, 12.0, 1100.0, 160.0, 140.0, 1000.0, 2, 1, 16.0, 98.6, ip = "IP66"),
        inv("deye_8k_g06", "Deye", "SUN-G06", "SUN-8K-G06", InverterKind.ON_GRID, "3Φ", 8.0, 10.4, 1000.0, 160.0, 140.0, 850.0, 2, 1, 13.0, 98.0),
        inv("crown_vmgi_6k", "Crown", "VMGI 3Φ", "VMGI-6KW", InverterKind.ON_GRID, "3Φ", 6.0, 8.4, 1000.0, 180.0, 160.0, 850.0, 2, 1, 13.0, 97.9, note = "SREDA-approved Crown 3Φ grid-tied model"),
        inv("crown_vmgi_125k", "Crown", "VMGI 3Φ", "VMGI-125KW", InverterKind.ON_GRID, "3Φ", 125.0, 175.0, 1100.0, 200.0, 180.0, 1000.0, 10, 2, 32.0, 98.7, ip = "IP66", note = "SREDA-approved Crown 3Φ grid-tied model"),
        inv("saj_r6_25k", "SAJ", "R6 Series", "R6-25K-T2-32", InverterKind.ON_GRID, "3Φ", 25.0, 37.5, 1100.0, 180.0, 160.0, 1000.0, 2, 2, 32.0, 98.7, ip = "IP65", note = "SREDA-approved SAJ 3Φ inverter"),
        inv("saj_r6_40k", "SAJ", "R6 Series", "R6-40K-T4-32", InverterKind.ON_GRID, "3Φ", 40.0, 60.0, 1100.0, 180.0, 160.0, 1000.0, 4, 2, 32.0, 98.8, ip = "IP65", note = "SREDA-approved SAJ 3Φ inverter"),
        inv("saj_c6_100k", "SAJ", "C6 Series", "C6-100K-T9", InverterKind.ON_GRID, "3Φ", 100.0, 150.0, 1100.0, 200.0, 180.0, 1000.0, 9, 2, 32.0, 98.8, ip = "IP65", note = "SREDA-approved SAJ 3Φ C&I inverter"),
        inv("chint_sca100k", "Chint Power", "SCA EU", "SCA100K-T-EU", InverterKind.ON_GRID, "3Φ", 100.0, 150.0, 1100.0, 200.0, 180.0, 1000.0, 10, 2, 30.0, 98.7, ip = "IP66", note = "SREDA-approved Chint Power 3Φ inverter"),
        inv("chint_sca125k", "Chint Power", "SCA EU", "SCA125K-T-EU", InverterKind.ON_GRID, "3Φ", 125.0, 187.5, 1100.0, 200.0, 180.0, 1000.0, 12, 2, 30.0, 98.8, ip = "IP66", note = "SREDA-approved Chint Power 3Φ inverter"),
        inv("kaco_bp_92", "KACO", "blueplanet TL3", "KACO blueplanet 92.0 TL3 M1", InverterKind.ON_GRID, "3Φ", 92.0, 138.0, 1500.0, 645.0, 580.0, 1300.0, 1, 12, 160.0, 98.9, ip = "IP65", note = "SREDA-approved KACO utility string inverter")
    )
}
