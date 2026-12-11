package com.example.domain.model

/**
 * Centralizes diagram ON/OFF & changeover control definitions for power sources,
 * switches, circuit breakers, starters, protection relays, combiners, and logic inputs.
 */
object DiagramSwitchHelper {

    data class SwitchControlDescriptor(
        val paramKey: String,
        val defaultValue: Double,
        val highLabel: String,
        val lowLabel: String,
        val categoryTag: String
    )

    val sourceTypeIds: Set<String> = setOf(
        "dc_voltage", "ac_voltage", "three_phase_source", "current_source",
        "pulse_source", "square_source", "sine_source", "triangle_source", "function_generator",
        "battery", "battery_bank", "solar_pv_source", "programmable_source",
        "oscillator", "crystal_osc", "gen_sync", "gen_dc", "alternator", "diesel_generator",
        "solar_module", "solar_cell", "pv_array", "wind_turbine", "fuel_cell",
        "grid_connection", "bess", "bess_container", "bess_cabinet",
        "li_ion_battery", "lead_acid_battery"
    )

    val switchBreakerTypeIds: Set<String> = setOf(
        "switch_spst", "isolator", "circuit_breaker", "mcb", "mccb", "acb", "vcb",
        "rccb", "rcbo", "elcb", "fuse_switch", "motor_starter_dol", "star_delta_starter",
        "thermal_overload_relay", "overcurrent_relay", "earth_fault_relay", "diff_relay",
        "uv_ov_relay", "motor_prot_relay", "dist_board", "switchgear", "bbt_tapoff",
        "dc_combiner_box"
    )

    fun descriptorFor(typeId: String): SwitchControlDescriptor? = when (typeId) {
        in sourceTypeIds -> SwitchControlDescriptor(
            paramKey = "enabled",
            defaultValue = 1.0,
            highLabel = "ON",
            lowLabel = "OFF",
            categoryTag = "Source"
        )
        in switchBreakerTypeIds -> SwitchControlDescriptor(
            paramKey = "closed",
            defaultValue = 1.0,
            highLabel = "ON",
            lowLabel = "OFF",
            categoryTag = "Breaker / Switch"
        )
        "push_button" -> SwitchControlDescriptor(
            paramKey = "pressed",
            defaultValue = 0.0,
            highLabel = "ON",
            lowLabel = "OFF",
            categoryTag = "Push Button"
        )
        "digital_io" -> SwitchControlDescriptor(
            paramKey = "state",
            defaultValue = 1.0,
            highLabel = "ON",
            lowLabel = "OFF",
            categoryTag = "Logic Input"
        )
        "switch_spdt" -> SwitchControlDescriptor(
            paramKey = "position",
            defaultValue = 0.0,
            highLabel = "L2",
            lowLabel = "L1",
            categoryTag = "2-Way Throw"
        )
        "ats_changeover" -> SwitchControlDescriptor(
            paramKey = "sourceSelect",
            defaultValue = 0.0,
            highLabel = "GEN",
            lowLabel = "MAINS",
            categoryTag = "Changeover"
        )
        else -> null
    }

    fun isControllable(comp: PlacedComponent): Boolean = descriptorFor(comp.typeId) != null

    fun isSourceEnabled(comp: PlacedComponent): Boolean {
        if (comp.typeId !in sourceTypeIds) return true
        return comp.getParam("enabled", 1.0) >= 0.5
    }

    fun isElectricallyClosed(comp: PlacedComponent): Boolean {
        return when (comp.typeId) {
            "push_button" -> {
                val pressed = comp.getParam("pressed", 0.0) >= 0.5
                val nc = comp.getParam("normallyClosed", 0.0) >= 0.5
                if (nc) !pressed else pressed
            }
            in switchBreakerTypeIds -> comp.getParam("closed", 1.0) >= 0.5
            else -> true
        }
    }

    fun isOnOrActive(comp: PlacedComponent): Boolean {
        val desc = descriptorFor(comp.typeId) ?: return true
        return when (comp.typeId) {
            "push_button" -> isElectricallyClosed(comp)
            "switch_spdt", "ats_changeover" -> comp.getParam(desc.paramKey, desc.defaultValue) < 0.5
            else -> comp.getParam(desc.paramKey, desc.defaultValue) >= 0.5
        }
    }

    fun stateBadgeText(comp: PlacedComponent): String {
        val desc = descriptorFor(comp.typeId) ?: return ""
        return when (comp.typeId) {
            "push_button" -> if (isElectricallyClosed(comp)) "ON" else "OFF"
            else -> if (comp.getParam(desc.paramKey, desc.defaultValue) >= 0.5) desc.highLabel else desc.lowLabel
        }
    }

    fun actionChipText(comp: PlacedComponent): String {
        val state = stateBadgeText(comp)
        return "${comp.refDes}: $state"
    }

    fun toggledComponent(comp: PlacedComponent): PlacedComponent {
        val desc = descriptorFor(comp.typeId) ?: return comp
        val currentHigh = comp.getParam(desc.paramKey, desc.defaultValue) >= 0.5
        val nextVal = if (currentHigh) 0.0 else 1.0
        return comp.copy(numericParams = comp.numericParams + (desc.paramKey to nextVal))
    }

    fun toggleStatusBanner(updated: PlacedComponent): String {
        val state = stateBadgeText(updated)
        return "${updated.refDes} switched $state"
    }
}
