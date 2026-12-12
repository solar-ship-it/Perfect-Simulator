package com.example.domain.model

import java.util.Locale
import kotlin.math.abs

enum class AppCurrency(
    val code: String,
    val unitSymbol: String,
    val prefixSymbol: String,
    val displayName: String,
    val shortLabel: String,
    val defaultTariffPerKwh: Double,
    val defaultExportTariffPerKwh: Double,
    val defaultSolarCostPerKw: Double,
    val defaultAnnualOmCost: Double
) {
    BDT(
        code = "BDT",
        unitSymbol = "৳",
        prefixSymbol = "৳",
        displayName = "Bangladeshi Taka",
        shortLabel = "৳ BDT",
        defaultTariffPerKwh = 8.5,
        defaultExportTariffPerKwh = 6.0,
        defaultSolarCostPerKw = 85_000.0,
        defaultAnnualOmCost = 10_000.0
    ),
    INR(
        code = "INR",
        unitSymbol = "₹",
        prefixSymbol = "₹",
        displayName = "Indian Rupee",
        shortLabel = "₹ INR",
        defaultTariffPerKwh = 7.0,
        defaultExportTariffPerKwh = 4.0,
        defaultSolarCostPerKw = 55_000.0,
        defaultAnnualOmCost = 6_500.0
    ),
    PKR(
        code = "PKR",
        unitSymbol = "Rs",
        prefixSymbol = "Rs ",
        displayName = "Pakistani Rupee",
        shortLabel = "Rs PKR",
        defaultTariffPerKwh = 45.0,
        defaultExportTariffPerKwh = 22.0,
        defaultSolarCostPerKw = 140_000.0,
        defaultAnnualOmCost = 18_000.0
    ),
    USD(
        code = "USD",
        unitSymbol = "$",
        prefixSymbol = "$",
        displayName = "US Dollar",
        shortLabel = "$ USD",
        defaultTariffPerKwh = 0.16,
        defaultExportTariffPerKwh = 0.08,
        defaultSolarCostPerKw = 2_800.0,
        defaultAnnualOmCost = 250.0
    ),
    EUR(
        code = "EUR",
        unitSymbol = "€",
        prefixSymbol = "€",
        displayName = "Euro",
        shortLabel = "€ EUR",
        defaultTariffPerKwh = 0.30,
        defaultExportTariffPerKwh = 0.12,
        defaultSolarCostPerKw = 1_800.0,
        defaultAnnualOmCost = 180.0
    );

    fun formatAmount(amount: Double, decimals: Int = 0): String {
        val formatted = String.format(Locale.US, "%,.${decimals}f", amount)
        return "$prefixSymbol$formatted"
    }

    fun formatCompact(amount: Double): String {
        val clean = if (abs(amount - amount.toLong()) < 1e-4) {
            amount.toLong().toString()
        } else {
            String.format(Locale.US, "%.2f", amount)
        }
        return "$prefixSymbol$clean"
    }

    fun formatSigned(amount: Double, decimals: Int = 0): String {
        val sign = if (amount >= 0.0) "+" else "-"
        val formatted = String.format(Locale.US, "%,.${decimals}f", abs(amount))
        return "$sign$prefixSymbol$formatted"
    }

    fun formatPerKwh(rate: Double): String {
        val decimals = if (this == USD || this == EUR) 3 else 2
        val formatted = String.format(Locale.US, "%.${decimals}f", rate)
        return "$prefixSymbol$formatted/kWh"
    }

    companion object {
        fun fromOrdinalOrNull(ordinal: Int?): AppCurrency? =
            if (ordinal != null && ordinal in entries.indices) entries[ordinal] else null
    }
}
