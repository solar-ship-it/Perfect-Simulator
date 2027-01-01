package com.example.domain.calculators

data class TenderBoqInput(
    val projectName: String = "1MW Rooftop Solar & 11kV Substation C&I Project",
    val systemCapacityKwp: Double = 1000.0,
    val inverterCapacityKw: Double = 800.0,
    val transformerKva: Double = 1000.0,
    val batteryStorageKwh: Double = 400.0,
    val includeBattery: Boolean = true,
    val panelWatt: Double = 580.0,
    val panelPriceBdtPerW: Double = 24.5,
    val inverterPriceBdtPerKw: Double = 4500.0,
    val transformerPriceBdtPerKva: Double = 1200.0,
    val batteryPriceBdtPerKwh: Double = 18000.0,
    val structurePriceBdtPerW: Double = 5.5,
    val cablingVatMarginPct: Double = 15.0,
    val vatRatePct: Double = 15.0,
    val contingencyPct: Double = 5.0,
    val epcMarginPct: Double = 12.0
)

data class TenderBoqLineItem(
    val category: String,
    val description: String,
    val qty: Double,
    val unit: String,
    val unitRateBdt: Double,
    val totalBdt: Double
)

data class TenderBoqResult(
    val items: List<TenderBoqLineItem>,
    val subtotalBdt: Double,
    val vatBdt: Double,
    val contingencyBdt: Double,
    val epcMarginBdt: Double,
    val grandTotalBdt: Double,
    val costPerWattBdt: Double,
    val costPerWpUsd: Double
)

object BoqTenderPricingEngine {

    fun generate(input: TenderBoqInput): TenderBoqResult {
        val wp = input.systemCapacityKwp * 1000.0
        val items = mutableListOf<TenderBoqLineItem>()

        // 1. PV Modules
        val panelCount = (wp / input.panelWatt).let { kotlin.math.ceil(it) }
        val panelTotal = panelCount * input.panelWatt * input.panelPriceBdtPerW
        items.add(
            TenderBoqLineItem(
                category = "Major Equipment",
                description = "N-Type TOPCon / Bifacial PV Modules (${input.panelWatt}W)",
                qty = panelCount,
                unit = "Pcs",
                unitRateBdt = input.panelWatt * input.panelPriceBdtPerW,
                totalBdt = panelTotal
            )
        )

        // 2. Inverters
        val invTotal = input.inverterCapacityKw * input.inverterPriceBdtPerKw
        items.add(
            TenderBoqLineItem(
                category = "Major Equipment",
                description = "Grid-Tied & Hybrid 3-Phase Solar Inverters (IP66, SREDA Listed)",
                qty = input.inverterCapacityKw,
                unit = "kW",
                unitRateBdt = input.inverterPriceBdtPerKw,
                totalBdt = invTotal
            )
        )

        // 3. Battery BESS (if included)
        var battTotal = 0.0
        if (input.includeBattery && input.batteryStorageKwh > 0) {
            battTotal = input.batteryStorageKwh * input.batteryPriceBdtPerKwh
            items.add(
                TenderBoqLineItem(
                    category = "Energy Storage",
                    description = "LiFePO4 LFP Rack Battery Bank with BMS and PCS",
                    qty = input.batteryStorageKwh,
                    unit = "kWh",
                    unitRateBdt = input.batteryPriceBdtPerKwh,
                    totalBdt = battTotal
                )
            )
        }

        // 4. Transformer & Substation
        val txTotal = input.transformerKva * input.transformerPriceBdtPerKva
        items.add(
            TenderBoqLineItem(
                category = "Substation & HT/LT",
                description = "Dyn11 5%Z Distribution Transformer (${input.transformerKva} kVA) + 11kV VCB Panel",
                qty = input.transformerKva,
                unit = "kVA",
                unitRateBdt = input.transformerPriceBdtPerKva,
                totalBdt = txTotal
            )
        )

        // 5. Mounting Structure
        val structTotal = wp * input.structurePriceBdtPerW
        items.add(
            TenderBoqLineItem(
                category = "Balance of System",
                description = "Hot-Dip Galvanized Raised RCC/Tin Roof Mounting Structure (Albedo Optimized)",
                qty = wp,
                unit = "Wp",
                unitRateBdt = input.structurePriceBdtPerW,
                totalBdt = structTotal
            )
        )

        // 6. DC/AC Cabling, SPD, Combiner boxes & Earthing
        val cablingTotal = (panelTotal + invTotal) * (input.cablingVatMarginPct / 100.0)
        items.add(
            TenderBoqLineItem(
                category = "Balance of System",
                description = "DC String Cables (XLPE), AC Armoured Cables, DCDB Combiner Boxes, SPDs & Earthing Mesh",
                qty = input.systemCapacityKwp,
                unit = "kWp",
                unitRateBdt = cablingTotal / input.systemCapacityKwp,
                totalBdt = cablingTotal
            )
        )

        // 7. Net Metering & Installation Labor
        val laborTotal = wp * 3.5 // 3.5 BDT/Wp installation & net-metering liaison fee
        items.add(
            TenderBoqLineItem(
                category = "EPC Services",
                description = "Installation, Testing, Commissioning, Safety Certification & Net-Metering Liaison",
                qty = wp,
                unit = "Wp",
                unitRateBdt = 3.5,
                totalBdt = laborTotal
            )
        )

        val subtotal = panelTotal + invTotal + battTotal + txTotal + structTotal + cablingTotal + laborTotal
        val vat = subtotal * (input.vatRatePct / 100.0)
        val contingency = subtotal * (input.contingencyPct / 100.0)
        val epcMargin = subtotal * (input.epcMarginPct / 100.0)
        val grandTotal = subtotal + vat + contingency + epcMargin

        val costPerW = if (wp > 0) grandTotal / wp else 0.0
        val usdRate = 117.5 // 1 USD = 117.5 BDT approx
        val costPerWpUsd = costPerW / usdRate

        return TenderBoqResult(
            items = items,
            subtotalBdt = subtotal,
            vatBdt = vat,
            contingencyBdt = contingency,
            epcMarginBdt = epcMargin,
            grandTotalBdt = grandTotal,
            costPerWattBdt = costPerW,
            costPerWpUsd = costPerWpUsd
        )
    }
}
