package com.example.domain.registry

import com.example.domain.model.*
import java.util.UUID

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

    fun search(query: String, category: ComponentCategory? = null): List<ComponentSpec> {
        val q = query.trim().lowercase()
        return getAllComponents().filter { spec ->
            (category == null || spec.category == category) &&
            (q.isEmpty() ||
                spec.name.lowercase().contains(q) ||
                spec.typeId.lowercase().contains(q) ||
                spec.refPrefix.lowercase().contains(q) ||
                spec.description.lowercase().contains(q) ||
                spec.category.displayName.lowercase().contains(q))
        }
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
