package com.example.domain.calculators

import com.example.domain.model.AppCurrency
import kotlin.math.ceil

enum class BoqCategory(val label: String) {
    EQUIPMENT("Equipment"),
    BOS("BOS & Protection"),
    SERVICES("Metering & Services")
}

data class BoqLineItem(
    val id: String,
    val title: String,
    val spec: String,
    val category: BoqCategory,
    val unit: String,
    val quantity: Double,
    val unitPrice: Double
) {
    val lineTotal: Double get() = quantity.coerceAtLeast(0.0) * unitPrice.coerceAtLeast(0.0)
}

data class SolarBoqSummary(
    val items: List<BoqLineItem>,
    val equipmentSubtotal: Double,
    val bosSubtotal: Double,
    val servicesSubtotal: Double,
    val baseSubtotal: Double,
    val discountAmount: Double,
    val marginAmount: Double,
    val taxableAmount: Double,
    val vatAmount: Double,
    val grandTotal: Double,
    val costPerWp: Double,
    val estAnnualYieldKwh: Double,
    val estAnnualSavings: Double,
    val estSimplePaybackYr: Double
)

object SolarBoqEngine {

    /**
     * Generates a realistic turnkey itemized Solar PV BOQ scaled to the active currency.
     * Baseline unit rates are anchored in BDT and scaled proportionally for USD/EUR.
     */
    fun generateDefaultItems(
        systemKw: Double,
        panelWatts: Double = 580.0,
        panelModel: String = "N-Type TOPCon Bifacial",
        inverterModel: String = "Grid-Tied String Inverter",
        batteryKwh: Double = 0.0,
        batteryModel: String = "48V 100Ah LFP Module",
        includeNetMeter: Boolean = true,
        currency: AppCurrency = AppCurrency.BDT
    ): List<BoqLineItem> {
        val kw = systemKw.coerceAtLeast(1.0)
        val pw = panelWatts.coerceIn(250.0, 750.0)
        val panelCount = ceil((kw * 1000.0) / pw).toInt().coerceAtLeast(1)
        val scale = currency.defaultSolarCostPerKw / AppCurrency.BDT.defaultSolarCostPerKw

        val list = mutableListOf(
            BoqLineItem(
                id = "pv_modules",
                title = "Solar PV Modules",
                spec = "$panelModel (${pw.toInt()}W)",
                category = BoqCategory.EQUIPMENT,
                unit = "pcs",
                quantity = panelCount.toDouble(),
                unitPrice = roundPrice(12800.0 * (pw / 580.0) * scale, currency)
            ),
            BoqLineItem(
                id = "inverter",
                title = "Solar Inverter",
                spec = "$inverterModel (${fmt1(kw)} kW class)",
                category = BoqCategory.EQUIPMENT,
                unit = "set",
                quantity = 1.0,
                unitPrice = roundPrice(
                    when {
                        kw <= 6.0 -> kw * 18500.0
                        kw <= 20.0 -> kw * 14500.0
                        else -> kw * 11500.0
                    } * scale,
                    currency
                )
            )
        )

        if (batteryKwh > 0.1) {
            val packCount = ceil(batteryKwh / 5.12).toInt().coerceAtLeast(1)
            list += BoqLineItem(
                id = "battery_bank",
                title = "Battery / BESS Pack",
                spec = "$batteryModel (${fmt1(batteryKwh)} kWh total)",
                category = BoqCategory.EQUIPMENT,
                unit = "pack",
                quantity = packCount.toDouble(),
                unitPrice = roundPrice(142000.0 * scale, currency)
            )
        }

        list += listOf(
            BoqLineItem(
                id = "structure",
                title = "Mounting Structure",
                spec = "HDG/Anodized Al tilted rail & clamps",
                category = BoqCategory.BOS,
                unit = "kWp",
                quantity = kw,
                unitPrice = roundPrice(7500.0 * scale, currency)
            ),
            BoqLineItem(
                id = "dc_cable",
                title = "DC Solar Cable & MC4",
                spec = "4–6 mm² XLPO UV-rated + MC4 pairs",
                category = BoqCategory.BOS,
                unit = "kWp",
                quantity = kw,
                unitPrice = roundPrice(3200.0 * scale, currency)
            ),
            BoqLineItem(
                id = "ac_cable",
                title = "AC Feeder Cable & Tray",
                spec = "Cu/XLPE armored cable & conduit",
                category = BoqCategory.BOS,
                unit = "kWp",
                quantity = kw,
                unitPrice = roundPrice(3600.0 * scale, currency)
            ),
            BoqLineItem(
                id = "combiner_spd",
                title = "DC/AC DB, SPD & Breakers",
                spec = "Type-II SPD, gPV fuse, MCCB/RCCB",
                category = BoqCategory.BOS,
                unit = "lot",
                quantity = 1.0,
                unitPrice = roundPrice((18000.0 + kw * 2200.0) * scale, currency)
            ),
            BoqLineItem(
                id = "earthing_la",
                title = "Earthing & Lightning Protection",
                spec = "DC/AC earth pits, Cu strips & LA rod",
                category = BoqCategory.BOS,
                unit = "set",
                quantity = 1.0,
                unitPrice = roundPrice((16000.0 + kw * 1000.0) * scale, currency)
            ),
            BoqLineItem(
                id = "installation",
                title = "Installation & Commissioning",
                spec = "Rigging, wiring, testing & handover",
                category = BoqCategory.SERVICES,
                unit = "kWp",
                quantity = kw,
                unitPrice = roundPrice(5800.0 * scale, currency)
            )
        )

        if (includeNetMeter) {
            list += BoqLineItem(
                id = "net_meter",
                title = "Net-Metering & Utility Fee",
                spec = "Bi-directional meter, SREDA docs & test",
                category = BoqCategory.SERVICES,
                unit = "lot",
                quantity = 1.0,
                unitPrice = roundPrice(28000.0 * scale, currency)
            )
        }

        return list
    }

    fun calculate(
        items: List<BoqLineItem>,
        systemKw: Double,
        discountPct: Double = 0.0,
        marginPct: Double = 0.0,
        vatPct: Double = 5.0,
        peakSunHours: Double = 4.7,
        shadeLossPct: Double = 0.0,
        performanceRatioPct: Double = 80.0,
        tariffPerKwh: Double = 11.5
    ): SolarBoqSummary {
        val eq = items.filter { it.category == BoqCategory.EQUIPMENT }.sumOf { it.lineTotal }
        val bos = items.filter { it.category == BoqCategory.BOS }.sumOf { it.lineTotal }
        val srv = items.filter { it.category == BoqCategory.SERVICES }.sumOf { it.lineTotal }
        val base = eq + bos + srv
        val disc = base * (discountPct.coerceIn(0.0, 50.0) / 100.0)
        val afterDisc = (base - disc).coerceAtLeast(0.0)
        val margin = afterDisc * (marginPct.coerceIn(0.0, 60.0) / 100.0)
        val taxable = afterDisc + margin
        val vat = taxable * (vatPct.coerceIn(0.0, 30.0) / 100.0)
        val grand = taxable + vat

        val kw = systemKw.coerceAtLeast(0.1)
        val effPr = (performanceRatioPct.coerceIn(50.0, 95.0) / 100.0) *
            (1.0 - shadeLossPct.coerceIn(0.0, 80.0) / 100.0)
        val annualKwh = kw * peakSunHours.coerceAtLeast(1.0) * 365.0 * effPr
        val annualSavings = annualKwh * tariffPerKwh.coerceAtLeast(0.1)
        val payback = if (annualSavings > 0.0) (grand / annualSavings) else 0.0

        return SolarBoqSummary(
            items = items,
            equipmentSubtotal = eq,
            bosSubtotal = bos,
            servicesSubtotal = srv,
            baseSubtotal = base,
            discountAmount = disc,
            marginAmount = margin,
            taxableAmount = taxable,
            vatAmount = vat,
            grandTotal = grand,
            costPerWp = grand / (kw * 1000.0),
            estAnnualYieldKwh = annualKwh,
            estAnnualSavings = annualSavings,
            estSimplePaybackYr = payback
        )
    }

    private fun roundPrice(v: Double, currency: AppCurrency): Double = when (currency) {
        AppCurrency.BDT -> kotlin.math.round(v / 50.0) * 50.0
        else -> kotlin.math.round(v * 10.0) / 10.0
    }

    private fun fmt1(v: Double) = String.format(java.util.Locale.US, "%.1f", v)
}
