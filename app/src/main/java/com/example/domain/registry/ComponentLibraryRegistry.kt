package com.example.domain.registry

import com.example.domain.model.*
import java.util.UUID

enum class PinCountFilter(val label: String) {
    ALL("Any Pins"),
    TWO_PIN("2-Pin"),
    THREE_PLUS("3+ Pins")
}

enum class ComponentSortMode(val label: String, val shortLabel: String) {
    RELEVANCE("Relevance", "Rel"),
    NAME_ASC("A–Z", "A–Z"),
    CATEGORY("Category", "Cat"),
    PIN_COUNT("Pins", "Pin")
}

enum class ComponentFamily(val label: String, val shortCode: String) {
    RESISTORS("Resistors", "R"),
    CAPACITORS("Capacitors", "C"),
    INDUCTORS("Inductors", "L"),
    TRANSISTORS("Transistors", "Q"),
    OPAMPS("Op-Amps", "U"),
    OTHER("More Parts", "+")
}

data class ComponentSearchFilter(
    val query: String = "",
    val selectedFamily: ComponentFamily? = null,
    val selectedCategories: Set<ComponentCategory> = emptySet(),
    val supportLevels: Set<SimulationSupportLevel> = emptySet(),
    val switchableOnly: Boolean = false,
    val pinCountFilter: PinCountFilter = PinCountFilter.ALL,
    val sortMode: ComponentSortMode = ComponentSortMode.RELEVANCE
) {
    val activeFacetCount: Int
        get() = (if (selectedFamily != null) 1 else 0) +
            selectedCategories.size +
            supportLevels.size +
            (if (switchableOnly) 1 else 0) +
            (if (pinCountFilter != PinCountFilter.ALL) 1 else 0)

    val hasAnyFilter: Boolean
        get() = query.isNotBlank() || activeFacetCount > 0
}

/**
 * Central extensible Component & Model Registry.
 * Holds built-in categories A–K plus user-created custom presets and runtime plugin components.
 */
object ComponentLibraryRegistry {

    private val builtInComponents: List<ComponentSpec> =
        BasicAndSourceComponents.all() +
        SemiAnalogDigitalComponents.all() +
        MachinesPowerProtectionComponents.all() +
        RenewableInstrumentsWiringComponents.all()

    private val customPlugins = mutableListOf<ComponentSpec>()
    private val presets = mutableListOf<CustomComponentPreset>()

    private val byIdMap: MutableMap<String, ComponentSpec> =
        builtInComponents.associateBy { it.typeId }.toMutableMap()

    fun getAllComponents(): List<ComponentSpec> = builtInComponents + customPlugins

    fun getByCategory(category: ComponentCategory): List<ComponentSpec> =
        getAllComponents().filter { it.category == category }

    fun findByTypeId(typeId: String): ComponentSpec? = byIdMap[typeId]

    fun isSwitchable(spec: ComponentSpec): Boolean =
        DiagramSwitchHelper.descriptorFor(spec.typeId) != null

    fun search(query: String, category: ComponentCategory? = null): List<ComponentSpec> =
        advancedSearch(
            ComponentSearchFilter(
                query = query,
                selectedCategories = category?.let { setOf(it) } ?: emptySet()
            )
        )

    fun advancedSearch(filter: ComponentSearchFilter): List<ComponentSpec> {
        val tokens = tokenizeQuery(filter.query)
        val matched = getAllComponents().filter { spec ->
            matchesFacets(spec, filter, includeCategories = true) &&
                matchesTokens(spec, tokens)
        }
        return sortResults(matched, tokens, filter.sortMode)
    }

    fun familyOf(spec: ComponentSpec): ComponentFamily = when (spec.typeId) {
        "resistor", "var_resistor", "potentiometer", "thermistor", "ldr", "mov" -> ComponentFamily.RESISTORS
        "capacitor", "var_capacitor", "polarized_capacitor" -> ComponentFamily.CAPACITORS
        "inductor", "var_inductor", "mutual_inductor" -> ComponentFamily.INDUCTORS
        "bjt_npn", "bjt_pnp", "mosfet_n", "mosfet_p", "igbt", "jfet", "ujt", "optocoupler" -> ComponentFamily.TRANSISTORS
        "opamp", "comparator", "instrumentation_amp", "diff_amp" -> ComponentFamily.OPAMPS
        else -> when (spec.symbolShape) {
            SymbolShape.RESISTOR, SymbolShape.VAR_RESISTOR, SymbolShape.POTENTIOMETER,
            SymbolShape.THERMISTOR_LDR, SymbolShape.MOV -> ComponentFamily.RESISTORS
            SymbolShape.CAPACITOR, SymbolShape.POLARIZED_CAP -> ComponentFamily.CAPACITORS
            SymbolShape.INDUCTOR -> ComponentFamily.INDUCTORS
            SymbolShape.BJT_NPN, SymbolShape.BJT_PNP, SymbolShape.MOSFET_N,
            SymbolShape.MOSFET_P, SymbolShape.IGBT, SymbolShape.JFET -> ComponentFamily.TRANSISTORS
            SymbolShape.OPAMP, SymbolShape.COMPARATOR -> ComponentFamily.OPAMPS
            else -> ComponentFamily.OTHER
        }
    }

    fun familyCounts(filter: ComponentSearchFilter): Map<ComponentFamily, Int> {
        val tokens = tokenizeQuery(filter.query)
        val counts = ComponentFamily.entries.associateWith { 0 }.toMutableMap()
        getAllComponents().forEach { spec ->
            if (matchesFacets(spec, filter, includeCategories = true, includeFamily = false) && matchesTokens(spec, tokens)) {
                val fam = familyOf(spec)
                counts[fam] = (counts[fam] ?: 0) + 1
            }
        }
        return counts
    }

    fun categoryCounts(filter: ComponentSearchFilter): Map<ComponentCategory, Int> {
        val tokens = tokenizeQuery(filter.query)
        val counts = ComponentCategory.entries.associateWith { 0 }.toMutableMap()
        getAllComponents().forEach { spec ->
            if (matchesFacets(spec, filter, includeCategories = false, includeFamily = true) && matchesTokens(spec, tokens)) {
                counts[spec.category] = (counts[spec.category] ?: 0) + 1
            }
        }
        return counts
    }

    private fun tokenizeQuery(query: String): List<String> =
        query.trim()
            .lowercase()
            .split(Regex("[\\s,]+"))
            .filter { it.isNotBlank() }

    private fun matchesFacets(
        spec: ComponentSpec,
        filter: ComponentSearchFilter,
        includeCategories: Boolean,
        includeFamily: Boolean = true
    ): Boolean {
        if (includeFamily && filter.selectedFamily != null && familyOf(spec) != filter.selectedFamily) {
            return false
        }
        if (includeCategories && filter.selectedCategories.isNotEmpty() && spec.category !in filter.selectedCategories) {
            return false
        }
        if (filter.supportLevels.isNotEmpty() && spec.supportLevel !in filter.supportLevels) {
            return false
        }
        if (filter.switchableOnly && !isSwitchable(spec)) {
            return false
        }
        when (filter.pinCountFilter) {
            PinCountFilter.ALL -> Unit
            PinCountFilter.TWO_PIN -> if (spec.pins.size != 2) return false
            PinCountFilter.THREE_PLUS -> if (spec.pins.size < 3) return false
        }
        return true
    }

    private fun tokenVariants(token: String): List<String> = when (token) {
        "3ph" -> listOf("3ph", "3-ph", "3-phase", "three-phase", "three phase", "three_phase")
        "1ph" -> listOf("1ph", "1-ph", "1-phase", "single-phase", "single phase", "single_phase")
        "cb" -> listOf("cb", "breaker", "mcb", "mccb", "acb", "vcb")
        "sw" -> listOf("sw", "switch", "isolator", "contactor")
        "tx" -> listOf("tx", "transformer", "xfmr")
        "pv" -> listOf("pv", "solar", "mppt")
        "res" -> listOf("res", "resistor", "potentiometer", "rheostat", "thermistor", "ldr")
        "cap" -> listOf("cap", "capacitor", "electrolytic")
        "ind" -> listOf("ind", "inductor", "coil")
        "opamp", "op-amp", "opamps" -> listOf("opamp", "op-amp", "operational", "comparator", "instrumentation", "diff_amp")
        "transistor", "bjt", "fet" -> listOf("transistor", "bjt", "mosfet", "igbt", "jfet", "ujt")
        "on/off", "toggle", "switchable" -> listOf(token, "switchable", "on/off")
        else -> listOf(token)
    }

    private fun specCorpus(spec: ComponentSpec): String {
        val paramsText = spec.parameters.joinToString(" ") { p ->
            buildString {
                append(p.key).append(' ')
                append(p.label).append(' ')
                if (p.unit.isNotBlank()) append(p.unit).append(' ')
                if (p.options.isNotEmpty()) append(p.options.joinToString(" "))
            }
        }
        val switchTag = if (isSwitchable(spec)) "on/off switchable toggle" else ""
        return buildString {
            append(spec.name).append(' ')
            append(spec.typeId).append(' ')
            append(spec.typeId.replace('_', ' ')).append(' ')
            append(spec.refPrefix).append(' ')
            append(spec.category.code).append(' ')
            append("cat:").append(spec.category.code).append(' ')
            append(spec.category.displayName).append(' ')
            append(spec.supportLevel.badge).append(' ')
            append(spec.datasheetSummary).append(' ')
            append(spec.description).append(' ')
            append(spec.pins.size).append("pin ").append(spec.pins.size).append("-pin ")
            append(paramsText).append(' ')
            append(switchTag)
        }.lowercase()
    }

    private fun matchesTokens(spec: ComponentSpec, tokens: List<String>): Boolean {
        if (tokens.isEmpty()) return true
        val corpus = specCorpus(spec)
        val normalizedCorpus = corpus.replace('_', ' ').replace('-', ' ')
        return tokens.all { token ->
            val variants = tokenVariants(token)
            variants.any { v ->
                val normV = v.replace('_', ' ').replace('-', ' ')
                corpus.contains(v) || normalizedCorpus.contains(normV)
            }
        }
    }

    private fun relevanceScore(spec: ComponentSpec, tokens: List<String>): Int {
        if (tokens.isEmpty()) return 0
        val nameLower = spec.name.lowercase()
        val typeLower = spec.typeId.lowercase()
        val prefixLower = spec.refPrefix.lowercase()
        val specSummaryLower = spec.datasheetSummary.lowercase()
        var score = 0
        tokens.forEach { token ->
            val variants = tokenVariants(token)
            var tokenBest = 0
            variants.forEach { v ->
                val s = when {
                    prefixLower == v || typeLower == v || nameLower == v -> 120
                    nameLower.startsWith(v) || typeLower.startsWith(v) -> 80
                    nameLower.split(' ', '-', '/', '_').any { it.startsWith(v) } -> 55
                    nameLower.contains(v) || typeLower.contains(v) -> 35
                    specSummaryLower.contains(v) -> 20
                    else -> 8
                }
                if (s > tokenBest) tokenBest = s
            }
            score += tokenBest
        }
        return score
    }

    private fun sortResults(
        specs: List<ComponentSpec>,
        tokens: List<String>,
        sortMode: ComponentSortMode
    ): List<ComponentSpec> = when (sortMode) {
        ComponentSortMode.RELEVANCE -> {
            if (tokens.isEmpty()) specs
            else specs.sortedWith(
                compareByDescending<ComponentSpec> { relevanceScore(it, tokens) }
                    .thenBy { it.category.ordinal }
                    .thenBy { it.name }
            )
        }
        ComponentSortMode.NAME_ASC -> specs.sortedBy { it.name.lowercase() }
        ComponentSortMode.CATEGORY -> specs.sortedWith(compareBy<ComponentSpec> { it.category.ordinal }.thenBy { it.name.lowercase() })
        ComponentSortMode.PIN_COUNT -> specs.sortedWith(compareBy<ComponentSpec> { it.pins.size }.thenBy { it.name.lowercase() })
    }

    /**
     * Extensible plugin registration allowing users or model packs to add new components at runtime.
     */
    fun registerPluginComponent(spec: ComponentSpec) {
        val pluginSpec = spec.copy(isCustomPlugin = true)
        customPlugins.removeAll { it.typeId == pluginSpec.typeId }
        customPlugins.add(pluginSpec)
        byIdMap[pluginSpec.typeId] = pluginSpec
    }

    fun savePreset(preset: CustomComponentPreset) {
        presets.removeAll { it.id == preset.id }
        presets.add(preset)
    }

    fun getPresets(): List<CustomComponentPreset> = presets.toList()

    fun instantiateComponent(
        typeId: String,
        x: Float,
        y: Float,
        existingComponents: List<PlacedComponent>,
        sheetId: String = "main",
        preset: CustomComponentPreset? = null
    ): PlacedComponent {
        val spec = findByTypeId(typeId) ?: builtInComponents.first()
        val prefix = spec.refPrefix
        val usedIndices = existingComponents
            .filter { it.refDes.startsWith(prefix) }
            .mapNotNull { it.refDes.removePrefix(prefix).toIntOrNull() }
            .toSet()
        var idx = 1
        while (idx in usedIndices) idx++

        val defaultNumeric = spec.parameters
            .filter { it.options.isEmpty() }
            .associate { it.key to it.defaultValue }
            .toMutableMap()
        val defaultStrings = spec.parameters
            .filter { it.options.isNotEmpty() }
            .associate { it.key to it.defaultOption }
            .toMutableMap()

        if (preset != null) {
            defaultNumeric.putAll(preset.numericParams)
            defaultStrings.putAll(preset.stringParams)
        }

        return PlacedComponent(
            instanceId = UUID.randomUUID().toString(),
            typeId = spec.typeId,
            refDes = "$prefix$idx",
            customLabel = preset?.name ?: "",
            x = x,
            y = y,
            sheetId = sheetId,
            numericParams = defaultNumeric,
            stringParams = defaultStrings
        )
    }
}
