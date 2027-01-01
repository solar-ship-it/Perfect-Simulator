package com.example.ui.viewmodel

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.geometry.Offset
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.db.AppDatabase
import com.example.data.db.SimHistoryEntity
import com.example.data.repository.ProjectRepository
import com.example.data.settings.SettingsStore
import com.example.data.settings.UserSettings
import com.example.data.storage.BomExporter
import com.example.data.storage.DiagramExportStyle
import com.example.data.storage.ProjectSerialization
import com.example.data.storage.ReportExporter
import com.example.data.storage.SpiceNetlistCodec
import com.example.domain.model.*
import com.example.domain.registry.CircuitTemplates
import com.example.domain.registry.ComponentLibraryRegistry
import com.example.simulation.*
import com.example.ui.canvas.EditorToolMode
import com.example.ui.canvas.ManhattanRouter
import com.example.ui.theme.AppThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import kotlin.math.roundToInt

enum class ExportFormat(val label: String, val mime: String) {
    PDF("PDF Report", "application/pdf"),
    CSV("CSV Waveforms", "text/csv"),
    PNG("PNG Diagram", "image/png"),
    PROJECT_JSON("Project (.psim.json)", "application/json")
}

data class SimulatorUiState(
    val activeProject: CircuitProject = CircuitTemplates.rcLowPassFilter().copy(
        id = UUID.randomUUID().toString(),
        isTemplate = false
    ),
    val activeSheetId: String = "main",
    val toolMode: EditorToolMode = EditorToolMode.SELECT_MOVE,
    val selectedComponentIds: Set<String> = emptySet(),
    val selectedWireId: String? = null,
    val pendingWireStart: Pair<String, String>? = null,
    val activeWireLabel: String = "",
    val activeWireColorArgb: Long? = null,
    val clipboardComponents: List<PlacedComponent> = emptyList(),
    val clipboardWires: List<WireSegment> = emptyList(),
    val showLiveNodeLabels: Boolean = true,
    val zoomScale: Float = 1.0f,
    val panOffset: Offset = Offset(40f, 40f),
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val simConfig: SimulationConfig = SimulationConfig(),
    val simulationResult: SimulationResult? = null,
    val isSimulating: Boolean = false,
    val isAnimating: Boolean = false,
    val animationSpeed: Float = 1.0f,
    val animationFrameIndex: Int = 0,
    val animationPhase: Float = 0f,
    val drcIssues: List<DrcIssue> = emptyList(),
    val statusBanner: String? = null,
    val hasUnsavedChanges: Boolean = false
)

class SimulatorViewModel(application: Application) : AndroidViewModel(application) {

    private val db = AppDatabase.getInstance(application)
    private val repository = ProjectRepository(db.projectDao())
    private val settingsStore = SettingsStore(application)

    private val _uiState = MutableStateFlow(SimulatorUiState())
    val uiState: StateFlow<SimulatorUiState> = _uiState.asStateFlow()

    val settings: StateFlow<UserSettings> = settingsStore.settingsFlow.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), UserSettings()
    )

    val savedProjects: StateFlow<List<CircuitProject>> = repository.allProjects.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )

    val simHistory: StateFlow<List<SimHistoryEntity>> = repository.simHistory.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )

    val customPresets: StateFlow<List<CustomComponentPreset>> = repository.customPresets.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )

    private val undoStack = ArrayDeque<CircuitProject>()
    private val redoStack = ArrayDeque<CircuitProject>()
    private var animationJob: Job? = null
    private var autosaveJob: Job? = null
    private var liveSimJob: Job? = null

    init {
        viewModelScope.launch {
            repository.seedTemplatesIfEmpty()
            val recovery = settingsStore.settingsFlow.first().recoveryJson
            if (!recovery.isNullOrBlank()) {
                runCatching { ProjectSerialization.fromJson(recovery) }.getOrNull()?.let { recovered ->
                    _uiState.update { it.copy(activeProject = recovered, statusBanner = "Recovered unsaved workspace: ${recovered.name}") }
                }
            } else {
                // Default initial simulation on starter RC circuit so live metrics appear right away if user runs
                refreshDrc()
            }
        }
        startAnimationLoop()
    }

    private fun startAnimationLoop() {
        animationJob?.cancel()
        animationJob = viewModelScope.launch {
            while (true) {
                delay(33L) // ~30 FPS
                val st = _uiState.value
                if (st.isAnimating && st.simulationResult?.converged == true) {
                    val ts = st.simulationResult.timeSeries
                    val nextFrame = if (ts.isNotEmpty()) (st.animationFrameIndex + 1) % ts.size else 0
                    val nextPhase = (st.animationPhase + 0.03f * st.animationSpeed) % 1000f
                    _uiState.update {
                        it.copy(animationFrameIndex = nextFrame, animationPhase = nextPhase)
                    }
                }
            }
        }
    }

    private fun mutateProject(recordUndo: Boolean = true, transform: (CircuitProject) -> CircuitProject) {
        val current = _uiState.value.activeProject
        if (recordUndo) {
            undoStack.addLast(current)
            if (undoStack.size > 40) undoStack.removeFirst()
            redoStack.clear()
        }
        val updated = transform(current).copy(updatedAt = System.currentTimeMillis())
        _uiState.update {
            it.copy(
                activeProject = updated,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
                hasUnsavedChanges = true
            )
        }
        refreshDrc()
        scheduleAutosave(updated)
    }

    private fun scheduleAutosave(project: CircuitProject) {
        autosaveJob?.cancel()
        autosaveJob = viewModelScope.launch {
            delay(1200L)
            settingsStore.saveRecoverySnapshot(ProjectSerialization.toJson(project))
            if (settings.value.autosaveEnabled) {
                repository.saveProject(project)
                _uiState.update { it.copy(hasUnsavedChanges = false) }
            }
        }
    }

    fun refreshDrc() {
        val st = _uiState.value
        val net = ConnectivityEngine.compile(st.activeProject, st.activeSheetId)
        _uiState.update { it.copy(drcIssues = net.drcIssues) }
    }

    fun applyDrcAutoFix(issue: DrcIssue): String? {
        val st = _uiState.value
        val outcome = DrcAutoFixEngine.applyFix(
            project = st.activeProject,
            issue = issue,
            sheetId = st.activeSheetId,
            simResult = st.simulationResult
        )
        if (!outcome.applied) {
            _uiState.update { it.copy(statusBanner = outcome.summary) }
            return null
        }
        mutateProject(recordUndo = true) { outcome.project }
        _uiState.update { it.copy(statusBanner = outcome.summary) }
        if (st.simulationResult != null) {
            runSimulation()
        }
        return outcome.summary
    }

    fun autoFixAllDrc(): Int {
        val st = _uiState.value
        val (updated, fixedCount) = DrcAutoFixEngine.applyAllSafeFixes(
            project = st.activeProject,
            issues = st.drcIssues,
            sheetId = st.activeSheetId,
            simResult = st.simulationResult
        )
        if (fixedCount > 0) {
            mutateProject(recordUndo = true) { updated }
            _uiState.update { it.copy(statusBanner = "Auto-fixed $fixedCount DRC issue(s)") }
            if (st.simulationResult != null) {
                runSimulation()
            }
        } else {
            _uiState.update { it.copy(statusBanner = "No auto-fixable DRC issues") }
        }
        return fixedCount
    }

    fun undo() {
        if (undoStack.isEmpty()) return
        val prev = undoStack.removeLast()
        redoStack.addLast(_uiState.value.activeProject)
        _uiState.update {
            it.copy(
                activeProject = prev,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
                selectedComponentIds = emptySet(),
                selectedWireId = null
            )
        }
        refreshDrc()
    }

    fun redo() {
        if (redoStack.isEmpty()) return
        val next = redoStack.removeLast()
        undoStack.addLast(_uiState.value.activeProject)
        _uiState.update {
            it.copy(
                activeProject = next,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty()
            )
        }
        refreshDrc()
    }

    fun setToolMode(mode: EditorToolMode) {
        _uiState.update { it.copy(toolMode = mode, pendingWireStart = null) }
    }

    fun updateZoomPan(zoom: Float, pan: Offset) {
        _uiState.update { it.copy(zoomScale = zoom.coerceIn(0.35f, 3.5f), panOffset = pan) }
    }

    fun zoomBy(factor: Float, viewportWidthPx: Float = 0f, viewportHeightPx: Float = 0f) {
        _uiState.update { st ->
            val oldZoom = st.zoomScale
            val newZoom = (oldZoom * factor).coerceIn(0.35f, 3.5f)
            val newPan = if (viewportWidthPx > 0f && viewportHeightPx > 0f) {
                val center = Offset(viewportWidthPx / 2f, viewportHeightPx / 2f)
                val ratio = newZoom / oldZoom
                center - (center - st.panOffset) * ratio
            } else {
                st.panOffset
            }
            st.copy(zoomScale = newZoom, panOffset = newPan)
        }
    }

    fun fitToScreen(
        viewportWidthPx: Float = 0f,
        viewportHeightPx: Float = 0f,
        baseCellPx: Float = 54f
    ) {
        val st = _uiState.value
        val comps = st.activeProject.components.filter { it.sheetId == st.activeSheetId }
        if (viewportWidthPx <= 0f || viewportHeightPx <= 0f || comps.isEmpty()) {
            _uiState.update { it.copy(zoomScale = 1.0f, panOffset = Offset(32f, 80f)) }
            return
        }

        var minX = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY
        comps.forEach { c ->
            minX = minOf(minX, c.x - 2.4f)
            maxX = maxOf(maxX, c.x + 2.4f)
            minY = minOf(minY, c.y - 2.2f)
            maxY = maxOf(maxY, c.y + 2.2f)
            val spec = ComponentLibraryRegistry.findByTypeId(c.typeId)
            spec?.pins?.forEach { p ->
                val wp = c.getPinWorldPosition(p)
                minX = minOf(minX, wp.x - 1.2f)
                maxX = maxOf(maxX, wp.x + 1.2f)
                minY = minOf(minY, wp.y - 1.2f)
                maxY = maxOf(maxY, wp.y + 1.2f)
            }
        }
        st.activeProject.annotations.filter { it.sheetId == st.activeSheetId }.forEach { a ->
            minX = minOf(minX, a.x - 0.5f)
            maxX = maxOf(maxX, a.x + 5f)
            minY = minOf(minY, a.y - 1.0f)
            maxY = maxOf(maxY, a.y + 1.0f)
        }

        val worldW = (maxX - minX).coerceAtLeast(6f)
        val worldH = (maxY - minY).coerceAtLeast(6f)
        val padX = (viewportWidthPx * 0.08f).coerceAtLeast(24f)
        val padTop = (viewportHeightPx * 0.14f).coerceAtLeast(72f)
        val padBottom = (viewportHeightPx * 0.16f).coerceAtLeast(80f)
        val availW = (viewportWidthPx - padX * 2f).coerceAtLeast(80f)
        val availH = (viewportHeightPx - padTop - padBottom).coerceAtLeast(80f)

        val targetGridPx = minOf(availW / worldW, availH / worldH)
        val fitZoom = (targetGridPx / baseCellPx.coerceAtLeast(16f)).coerceIn(0.35f, 2.2f)
        val effectiveGridPx = baseCellPx * fitZoom

        val centerWorldX = (minX + maxX) / 2f
        val centerWorldY = (minY + maxY) / 2f
        val centerViewX = viewportWidthPx / 2f
        val centerViewY = padTop + availH / 2f

        val panX = centerViewX - centerWorldX * effectiveGridPx
        val panY = centerViewY - centerWorldY * effectiveGridPx
        _uiState.update { it.copy(zoomScale = fitZoom, panOffset = Offset(panX, panY)) }
    }

    fun selectComponent(instanceId: String?, multiSelect: Boolean) {
        _uiState.update { st ->
            if (instanceId == null) {
                st.copy(selectedComponentIds = emptySet(), selectedWireId = null)
            } else if (multiSelect) {
                val next = if (instanceId in st.selectedComponentIds) st.selectedComponentIds - instanceId else st.selectedComponentIds + instanceId
                st.copy(selectedComponentIds = next, selectedWireId = null)
            } else {
                st.copy(selectedComponentIds = setOf(instanceId), selectedWireId = null)
            }
        }
    }

    fun selectWire(wireId: String?) {
        _uiState.update { it.copy(selectedWireId = wireId, selectedComponentIds = emptySet()) }
    }

    fun selectComponentsInRect(
        minX: Float,
        minY: Float,
        maxX: Float,
        maxY: Float,
        additive: Boolean = false
    ) {
        val loX = minOf(minX, maxX)
        val hiX = maxOf(minX, maxX)
        val loY = minOf(minY, maxY)
        val hiY = maxOf(minY, maxY)
        _uiState.update { st ->
            val enclosed = st.activeProject.components
                .filter { it.sheetId == st.activeSheetId && it.x in loX..hiX && it.y in loY..hiY }
                .map { it.instanceId }
                .toSet()
            val next = if (additive) st.selectedComponentIds + enclosed else enclosed
            st.copy(
                selectedComponentIds = next,
                selectedWireId = null,
                statusBanner = if (next.isNotEmpty()) "Selected ${next.size} component(s)" else null
            )
        }
    }

    fun toggleLiveNodeLabels() {
        _uiState.update { it.copy(showLiveNodeLabels = !it.showLiveNodeLabels) }
    }

    fun setShowLiveNodeLabels(enabled: Boolean) {
        _uiState.update { it.copy(showLiveNodeLabels = enabled) }
    }

    fun addComponentToCanvas(typeId: String, gridX: Float = 10f, gridY: Float = 8f, preset: CustomComponentPreset? = null) {
        val sheetId = _uiState.value.activeSheetId
        var createdId = ""
        mutateProject { proj ->
            val offset = (proj.components.size % 5) * 1.5f
            val comp = ComponentLibraryRegistry.instantiateComponent(
                typeId = typeId,
                x = (gridX + offset).roundToInt().toFloat(),
                y = (gridY + (offset % 3)).roundToInt().toFloat(),
                existingComponents = proj.components,
                sheetId = sheetId,
                preset = preset
            )
            createdId = comp.instanceId
            proj.copy(components = proj.components + comp)
        }
        _uiState.update { it.copy(selectedComponentIds = setOf(createdId), statusBanner = "Placed component") }
    }

    fun recordUndoSnapshot() {
        val cur = _uiState.value.activeProject
        if (undoStack.lastOrNull() != cur) {
            undoStack.addLast(cur)
            if (undoStack.size > 60) undoStack.removeFirst()
            redoStack.clear()
            _uiState.update { it.copy(canUndo = undoStack.isNotEmpty(), canRedo = false) }
        }
    }

    fun moveComponent(instanceId: String, newX: Float, newY: Float) {
        mutateProject(recordUndo = false) { proj ->
            proj.copy(components = proj.components.map {
                if (it.instanceId == instanceId) it.copy(x = newX, y = newY) else it
            })
        }
    }

    fun moveSelectedBy(dx: Float, dy: Float, recordUndo: Boolean = false) {
        val sel = _uiState.value.selectedComponentIds
        if (sel.isEmpty() || (dx == 0f && dy == 0f)) return
        mutateProject(recordUndo = recordUndo) { proj ->
            proj.copy(
                components = proj.components.map { c ->
                    if (c.instanceId in sel) c.copy(x = c.x + dx, y = c.y + dy) else c
                },
                wires = proj.wires.map { w ->
                    if (w.startComponentId in sel && w.endComponentId in sel && w.waypoints.isNotEmpty()) {
                        w.copy(waypoints = w.waypoints.map { pt -> GridPoint(pt.x + dx, pt.y + dy) })
                    } else w
                }
            )
        }
    }

    fun rotateSelected(deltaDeg: Float = 90f) {
        val sel = _uiState.value.selectedComponentIds
        if (sel.isEmpty()) return
        mutateProject { proj ->
            proj.copy(components = proj.components.map {
                if (it.instanceId in sel) it.copy(rotationDeg = (it.rotationDeg + deltaDeg) % 360f) else it
            })
        }
    }

    fun mirrorSelected(horizontal: Boolean) {
        val sel = _uiState.value.selectedComponentIds
        if (sel.isEmpty()) return
        mutateProject { proj ->
            proj.copy(components = proj.components.map {
                if (it.instanceId in sel) {
                    if (horizontal) it.copy(mirrorX = !it.mirrorX) else it.copy(mirrorY = !it.mirrorY)
                } else it
            })
        }
    }

    fun duplicateSelected() {
        val sel = _uiState.value.selectedComponentIds
        if (sel.isEmpty()) return
        val newIds = mutableSetOf<String>()
        mutateProject { proj ->
            val idMap = mutableMapOf<String, String>()
            val existingSoFar = proj.components.toMutableList()
            val copies = proj.components.filter { it.instanceId in sel }.map { orig ->
                val inst = ComponentLibraryRegistry.instantiateComponent(
                    orig.typeId, orig.x + 2f, orig.y + 2f, existingSoFar
                ).copy(
                    rotationDeg = orig.rotationDeg,
                    mirrorX = orig.mirrorX,
                    mirrorY = orig.mirrorY,
                    numericParams = orig.numericParams,
                    stringParams = orig.stringParams,
                    customLabel = orig.customLabel,
                    sheetId = orig.sheetId
                )
                idMap[orig.instanceId] = inst.instanceId
                newIds.add(inst.instanceId)
                existingSoFar.add(inst)
                inst
            }
            val copiedWires = proj.wires.filter {
                it.startComponentId in idMap && it.endComponentId in idMap
            }.map { w ->
                w.copy(
                    id = "w_${UUID.randomUUID().toString().take(8)}",
                    startComponentId = idMap.getValue(w.startComponentId),
                    endComponentId = idMap.getValue(w.endComponentId),
                    waypoints = w.waypoints.map { pt -> GridPoint(pt.x + 2f, pt.y + 2f) }
                )
            }
            proj.copy(components = proj.components + copies, wires = proj.wires + copiedWires)
        }
        _uiState.update { it.copy(selectedComponentIds = newIds, statusBanner = "Duplicated ${newIds.size} component(s)") }
    }

    fun copySelected() {
        val st = _uiState.value
        val sel = st.selectedComponentIds
        if (sel.isEmpty()) return
        val copied = st.activeProject.components.filter { it.instanceId in sel }
        val copiedWires = st.activeProject.wires.filter {
            it.startComponentId in sel && it.endComponentId in sel
        }
        _uiState.update {
            it.copy(
                clipboardComponents = copied,
                clipboardWires = copiedWires,
                statusBanner = if (copiedWires.isNotEmpty()) {
                    "Copied ${copied.size} part(s) & ${copiedWires.size} wire(s)"
                } else {
                    "Copied ${copied.size} component(s)"
                }
            )
        }
    }

    fun pasteClipboard(offsetX: Float = 3f, offsetY: Float = 3f) {
        val st = _uiState.value
        val clip = st.clipboardComponents
        val clipWires = st.clipboardWires
        if (clip.isEmpty()) return
        val newIds = mutableSetOf<String>()
        var pastedWireCount = 0
        mutateProject { proj ->
            val idMap = mutableMapOf<String, String>()
            val existingSoFar = proj.components.toMutableList()
            val pasted = clip.map { orig ->
                val inst = ComponentLibraryRegistry.instantiateComponent(
                    orig.typeId, orig.x + offsetX, orig.y + offsetY, existingSoFar
                ).copy(
                    rotationDeg = orig.rotationDeg,
                    mirrorX = orig.mirrorX,
                    mirrorY = orig.mirrorY,
                    numericParams = orig.numericParams,
                    stringParams = orig.stringParams,
                    customLabel = orig.customLabel,
                    sheetId = st.activeSheetId
                )
                idMap[orig.instanceId] = inst.instanceId
                newIds.add(inst.instanceId)
                existingSoFar.add(inst)
                inst
            }
            val pastedWires = clipWires.filter {
                it.startComponentId in idMap && it.endComponentId in idMap
            }.map { w ->
                w.copy(
                    id = "w_${UUID.randomUUID().toString().take(8)}",
                    startComponentId = idMap.getValue(w.startComponentId),
                    endComponentId = idMap.getValue(w.endComponentId),
                    waypoints = w.waypoints.map { pt -> GridPoint(pt.x + offsetX, pt.y + offsetY) },
                    sheetId = st.activeSheetId
                )
            }
            pastedWireCount = pastedWires.size
            proj.copy(components = proj.components + pasted, wires = proj.wires + pastedWires)
        }
        _uiState.update {
            it.copy(
                selectedComponentIds = newIds,
                selectedWireId = null,
                statusBanner = if (pastedWireCount > 0) {
                    "Pasted ${newIds.size} part(s) & $pastedWireCount wire(s)"
                } else {
                    "Pasted ${newIds.size} component(s)"
                }
            )
        }
    }

    fun groupSelected() {
        val sel = _uiState.value.selectedComponentIds
        if (sel.size < 2) return
        val gid = UUID.randomUUID().toString().take(8)
        mutateProject { proj ->
            proj.copy(components = proj.components.map { if (it.instanceId in sel) it.copy(groupId = gid) else it })
        }
        _uiState.update { it.copy(statusBanner = "Grouped ${sel.size} components") }
    }

    fun ungroupSelected() {
        val sel = _uiState.value.selectedComponentIds
        mutateProject { proj ->
            proj.copy(components = proj.components.map { if (it.instanceId in sel) it.copy(groupId = null) else it })
        }
    }

    fun alignSelected(horizontal: Boolean) {
        val sel = _uiState.value.selectedComponentIds
        if (sel.size < 2) return
        mutateProject { proj ->
            val targets = proj.components.filter { it.instanceId in sel }
            val avg = if (horizontal) targets.map { it.y }.average().roundToInt().toFloat()
            else targets.map { it.x }.average().roundToInt().toFloat()
            proj.copy(components = proj.components.map {
                if (it.instanceId in sel) {
                    if (horizontal) it.copy(y = avg) else it.copy(x = avg)
                } else it
            })
        }
    }

    fun autoRenumberComponents() {
        mutateProject { proj ->
            val counters = mutableMapOf<String, Int>()
            val renamed = proj.components.map { c ->
                val prefix = ComponentLibraryRegistry.findByTypeId(c.typeId)?.refPrefix ?: "X"
                val idx = (counters[prefix] ?: 0) + 1
                counters[prefix] = idx
                c.copy(refDes = "$prefix$idx")
            }
            proj.copy(components = renamed)
        }
        _uiState.update { it.copy(statusBanner = "Auto-numbered all reference designators") }
    }

    fun deleteSelection() {
        val st = _uiState.value
        val selComps = st.selectedComponentIds
        val selWire = st.selectedWireId
        if (selComps.isEmpty() && selWire == null) return
        mutateProject { proj ->
            proj.copy(
                components = proj.components.filterNot { it.instanceId in selComps },
                wires = proj.wires.filterNot {
                    it.id == selWire || it.startComponentId in selComps || it.endComponentId in selComps
                }
            )
        }
        _uiState.update { it.copy(selectedComponentIds = emptySet(), selectedWireId = null) }
    }

    fun onPinTapped(componentId: String, pinId: String) {
        val pending = _uiState.value.pendingWireStart
        if (pending == null) {
            _uiState.update { it.copy(pendingWireStart = componentId to pinId, statusBanner = "Tap target terminal to complete wire") }
        } else {
            if (pending.first == componentId && pending.second == pinId) {
                _uiState.update { it.copy(pendingWireStart = null, statusBanner = null) }
                return
            }
            val curState = _uiState.value
            mutateProject { proj ->
                val newWire = WireSegment(
                    id = UUID.randomUUID().toString(),
                    startComponentId = pending.first,
                    startPinId = pending.second,
                    endComponentId = componentId,
                    endPinId = pinId,
                    colorArgb = curState.activeWireColorArgb,
                    netName = curState.activeWireLabel.trim(),
                    sheetId = curState.activeSheetId
                )
                proj.copy(wires = proj.wires + newWire)
            }
            val labelHint = _uiState.value.activeWireLabel.trim()
            _uiState.update {
                it.copy(
                    pendingWireStart = null,
                    statusBanner = if (labelHint.isNotEmpty()) "Connected wire [$labelHint]" else "Wire connected"
                )
            }
        }
    }

    fun updateComponentProperties(
        instanceId: String,
        refDes: String,
        customLabel: String,
        rotationDeg: Float,
        customColorArgb: Long?,
        numericParams: Map<String, Double>,
        stringParams: Map<String, String>
    ) {
        mutateProject { proj ->
            proj.copy(components = proj.components.map {
                if (it.instanceId == instanceId) {
                    it.copy(
                        refDes = refDes,
                        customLabel = customLabel,
                        rotationDeg = rotationDeg,
                        customColorArgb = customColorArgb,
                        numericParams = numericParams,
                        stringParams = stringParams
                    )
                } else it
            })
        }
    }

    /**
     * Smooth live slider tuning: updates a numeric parameter without spamming the undo stack,
     * then re-runs the active simulation with a short debounce so results update instantly.
     */
    fun updateComponentParamLive(instanceId: String, paramKey: String, newValue: Double) {
        mutateProject(recordUndo = false) { proj ->
            proj.copy(components = proj.components.map { c ->
                if (c.instanceId == instanceId) {
                    c.copy(numericParams = c.numericParams + (paramKey to newValue))
                } else c
            })
        }
        liveSimJob?.cancel()
        liveSimJob = viewModelScope.launch {
            delay(120L)
            runSimulation()
        }
    }

    fun toggleComponentPowerState(instanceId: String) {
        var updatedComp: PlacedComponent? = null
        mutateProject { proj ->
            proj.copy(components = proj.components.map { c ->
                if (c.instanceId == instanceId) {
                    DiagramSwitchHelper.toggledComponent(c).also { updatedComp = it }
                } else c
            })
        }
        updatedComp?.let { updated ->
            _uiState.update { it.copy(statusBanner = DiagramSwitchHelper.toggleStatusBanner(updated)) }
            if (_uiState.value.simulationResult != null) {
                runSimulation()
            }
        }
    }

    fun setActiveWireStyle(label: String, colorArgb: Long?) {
        val cleanLabel = label.trim().take(24)
        val colorName = WireStyleRegistry.swatchNameFor(colorArgb)
        val desc = if (cleanLabel.isNotEmpty()) "$cleanLabel ($colorName)" else colorName
        _uiState.update {
            it.copy(
                activeWireLabel = cleanLabel,
                activeWireColorArgb = colorArgb,
                statusBanner = "Wire rail style: $desc"
            )
        }
    }

    fun updateWireProperties(
        wireId: String,
        netName: String,
        colorArgb: Long?,
        applyToConnectedNet: Boolean = false
    ) {
        val cleanName = netName.trim().take(24)
        var updatedCount = 1
        mutateProject { proj ->
            val targetIds = if (applyToConnectedNet) {
                val compiled = ConnectivityEngine.compile(proj, _uiState.value.activeSheetId)
                val targetNode = compiled.wireToNode[wireId]
                if (targetNode != null) {
                    compiled.wireToNode.filterValues { it == targetNode }.keys
                } else {
                    setOf(wireId)
                }
            } else {
                setOf(wireId)
            }
            updatedCount = targetIds.size.coerceAtLeast(1)
            proj.copy(wires = proj.wires.map {
                if (it.id in targetIds) it.copy(netName = cleanName, colorArgb = colorArgb) else it
            })
        }
        val msg = if (applyToConnectedNet && updatedCount > 1) {
            "Applied rail style to $updatedCount connected wires"
        } else {
            "Wire style updated"
        }
        _uiState.update { it.copy(statusBanner = msg) }
    }

    fun addAnnotation(text: String, x: Float = 8f, y: Float = 3f) {
        if (text.isBlank()) return
        mutateProject { proj ->
            val ann = CircuitAnnotation(UUID.randomUUID().toString(), text, x, y, sheetId = _uiState.value.activeSheetId)
            proj.copy(annotations = proj.annotations + ann)
        }
    }

    fun addSubSheet(name: String) {
        if (name.isBlank()) return
        val newId = "sheet_${UUID.randomUUID().toString().take(6)}"
        mutateProject { proj ->
            proj.copy(sheets = proj.sheets + CircuitSheet(newId, name, isSubSheet = true))
        }
        _uiState.update { it.copy(activeSheetId = newId) }
    }

    fun selectSheet(sheetId: String) {
        _uiState.update { it.copy(activeSheetId = sheetId, selectedComponentIds = emptySet(), selectedWireId = null) }
    }

    fun setSimMode(mode: SimulationMode) {
        _uiState.update { it.copy(simConfig = it.simConfig.copy(mode = mode)) }
    }

    fun updateSimConfig(config: SimulationConfig) {
        _uiState.update { it.copy(simConfig = config) }
    }

    fun runSimulation(overrideMode: SimulationMode? = null) {
        val currentState = _uiState.value
        val config = if (overrideMode != null) currentState.simConfig.copy(mode = overrideMode) else currentState.simConfig
        _uiState.update { it.copy(isSimulating = true, simConfig = config, statusBanner = "Solving ${config.mode.shortName}...") }

        viewModelScope.launch {
            val result = withContext(Dispatchers.Default) {
                CircuitSimulationEngine.simulate(currentState.activeProject, config, currentState.activeSheetId)
            }
            repository.logSimulation(
                project = currentState.activeProject,
                mode = config.mode.displayName,
                converged = result.converged,
                elapsedMs = result.elapsedMs,
                summary = if (result.converged) "Converged in ${result.iterationsUsed} iter" else (result.solverLogs.lastOrNull() ?: "Failed")
            )
            _uiState.update {
                it.copy(
                    simulationResult = result,
                    isSimulating = false,
                    isAnimating = result.converged,
                    animationFrameIndex = 0,
                    drcIssues = result.drcIssues,
                    statusBanner = if (result.converged)
                        "${config.mode.shortName} converged (${result.elapsedMs}ms)"
                    else "Solver failed — inspect DRC / Console"
                )
            }
        }
    }

    fun stopSimulation() {
        _uiState.update { it.copy(isAnimating = false, statusBanner = "Simulation stopped") }
    }

    fun togglePlayPause() {
        _uiState.update { it.copy(isAnimating = !it.isAnimating) }
    }

    fun stepAnimation(delta: Int) {
        val st = _uiState.value
        val ts = st.simulationResult?.timeSeries ?: return
        if (ts.isEmpty()) return
        val next = ((st.animationFrameIndex + delta) % ts.size + ts.size) % ts.size
        _uiState.update { it.copy(isAnimating = false, animationFrameIndex = next) }
    }

    fun setAnimationSpeed(speed: Float) {
        _uiState.update { it.copy(animationSpeed = speed) }
    }

    fun saveCurrentProject() {
        val proj = _uiState.value.activeProject
        viewModelScope.launch {
            repository.saveProject(proj)
            settingsStore.saveRecoverySnapshot(null)
            _uiState.update { it.copy(hasUnsavedChanges = false, statusBanner = "Saved '${proj.name}'") }
        }
    }

    fun createNewBlankProject(name: String = "Untitled Circuit", folder: String = "General") {
        val proj = CircuitProject(
            id = UUID.randomUUID().toString(),
            name = name.ifBlank { "Untitled Circuit" },
            description = "Custom schematic project",
            folder = folder,
            symbolStandard = settings.value.symbolStandard
        )
        loadProject(proj)
    }

    fun loadTemplate(template: CircuitProject) {
        val copy = template.copy(
            id = UUID.randomUUID().toString(),
            name = "${template.name}",
            isTemplate = false,
            createdAt = System.currentTimeMillis(),
            updatedAt = System.currentTimeMillis()
        )
        loadProject(copy)
    }

    fun loadProject(project: CircuitProject) {
        undoStack.clear()
        redoStack.clear()
        _uiState.update {
            it.copy(
                activeProject = project,
                activeSheetId = project.sheets.firstOrNull()?.id ?: "main",
                selectedComponentIds = emptySet(),
                selectedWireId = null,
                pendingWireStart = null,
                simulationResult = null,
                isAnimating = false,
                canUndo = false,
                canRedo = false,
                statusBanner = "Loaded '${project.name}'"
            )
        }
        refreshDrc()
    }

    fun duplicateProject(project: CircuitProject) {
        viewModelScope.launch {
            val copy = project.copy(
                id = UUID.randomUUID().toString(),
                name = "${project.name} (Copy)",
                createdAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis()
            )
            repository.saveProject(copy)
            _uiState.update { it.copy(statusBanner = "Duplicated '${copy.name}'") }
        }
    }

    fun deleteProject(id: String) {
        viewModelScope.launch {
            repository.deleteProject(id)
            _uiState.update { it.copy(statusBanner = "Deleted project") }
        }
    }

    fun renameActiveProject(newName: String, newFolder: String) {
        if (newName.isBlank()) return
        mutateProject { proj -> proj.copy(name = newName.trim(), folder = newFolder.trim().ifBlank { "General" }) }
    }

    fun moveProjectToFolder(project: CircuitProject, newFolder: String) {
        val cleanFolder = newFolder.trim().ifBlank { "General" }
        val updated = project.copy(folder = cleanFolder, updatedAt = System.currentTimeMillis())
        viewModelScope.launch {
            repository.saveProject(updated)
            if (_uiState.value.activeProject.id == project.id) {
                _uiState.update {
                    it.copy(
                        activeProject = it.activeProject.copy(folder = cleanFolder, updatedAt = updated.updatedAt),
                        statusBanner = "Moved '${project.name}' to $cleanFolder"
                    )
                }
            } else {
                _uiState.update { it.copy(statusBanner = "Moved '${project.name}' to $cleanFolder") }
            }
        }
    }

    fun saveCustomPresetFromSelected(presetName: String) {
        val st = _uiState.value
        val compId = st.selectedComponentIds.firstOrNull() ?: return
        val comp = st.activeProject.components.firstOrNull { it.instanceId == compId } ?: return
        val spec = ComponentLibraryRegistry.findByTypeId(comp.typeId) ?: return
        val preset = CustomComponentPreset(
            id = UUID.randomUUID().toString(),
            name = presetName.ifBlank { "${spec.name} Custom" },
            baseTypeId = comp.typeId,
            category = spec.category,
            numericParams = comp.numericParams,
            stringParams = comp.stringParams
        )
        ComponentLibraryRegistry.savePreset(preset)
        viewModelScope.launch {
            repository.saveCustomPreset(preset)
            _uiState.update { it.copy(statusBanner = "Saved custom preset '${preset.name}'") }
        }
    }

    fun registerCustomPlugin(name: String, refPrefix: String, category: ComponentCategory, pinCount: Int, defaultResistance: Double) {
        val typeId = "custom_${name.lowercase().replace(Regex("[^a-z0-9]"), "_")}_${System.currentTimeMillis() % 1000}"
        val pins = if (pinCount == 3) {
            listOf(PinDefinition("p1", "1", -2f, 0f), PinDefinition("p2", "2", 2f, 0f), PinDefinition("p3", "3", 0f, 2f))
        } else {
            listOf(PinDefinition("p1", "1", -2f, 0f), PinDefinition("p2", "2", 2f, 0f))
        }
        val spec = ComponentSpec(
            typeId = typeId,
            name = name,
            refPrefix = refPrefix.uppercase().take(4).ifBlank { "X" },
            category = category,
            symbolShape = SymbolShape.RESISTOR,
            description = "User-defined custom plugin component model.",
            datasheetSummary = "Custom user model",
            pins = pins,
            parameters = listOf(ParameterDefinition("resistance", "Equivalent R", "Ω", defaultResistance, 0.01, 1e9)),
            supportLevel = SimulationSupportLevel.FULL_MNA,
            isCustomPlugin = true
        )
        ComponentLibraryRegistry.registerPluginComponent(spec)
        _uiState.update { it.copy(statusBanner = "Registered custom component '$name'") }
    }

    fun autoRouteWiresManhattan(): Int {
        val st = _uiState.value
        val result = ManhattanRouter.routeAllWires(st.activeProject, st.activeSheetId)
        if (result.routedCount > 0) {
            mutateProject(recordUndo = true) { proj ->
                proj.copy(wires = result.wires)
            }
            _uiState.update {
                it.copy(statusBanner = "Auto-routed ${result.routedCount} wires (${result.totalBends} bends)")
            }
        }
        return result.routedCount
    }

    fun exportBomCsv() {
        val ctx = getApplication<Application>()
        val st = _uiState.value
        val items = BomExporter.generateBom(st.activeProject)
        runCatching { BomExporter.shareBomCsv(ctx, st.activeProject.name, items) }
            .onFailure { err -> _uiState.update { it.copy(statusBanner = "BOM CSV export failed: ${err.message ?: "error"}") } }
    }

    fun exportBomPdf() {
        val ctx = getApplication<Application>()
        val st = _uiState.value
        val items = BomExporter.generateBom(st.activeProject)
        runCatching { BomExporter.shareBomPdf(ctx, st.activeProject.name, items) }
            .onFailure { err -> _uiState.update { it.copy(statusBanner = "BOM PDF export failed: ${err.message ?: "error"}") } }
    }

    fun exportSpiceNetlist() {
        val ctx = getApplication<Application>()
        val st = _uiState.value
        viewModelScope.launch {
            SpiceNetlistCodec.writeAndShareSpiceFile(ctx, st.activeProject, st.simConfig)
                .onSuccess { file -> _uiState.update { it.copy(statusBanner = "Ready to share ${file.name}") } }
                .onFailure { err -> _uiState.update { it.copy(statusBanner = "SPICE export failed: ${err.message ?: "error"}") } }
        }
    }

    fun importSpiceNetlist(netlistText: String): Boolean {
        return SpiceNetlistCodec.importFromSpice(netlistText)
            .onSuccess { res ->
                viewModelScope.launch { repository.saveProject(res.project) }
                loadProject(res.project)
                val warnSuffix = if (res.warnings.isNotEmpty()) " (${res.warnings.size} skipped)" else ""
                _uiState.update { it.copy(statusBanner = "Imported SPICE: ${res.importedCount} elements$warnSuffix") }
            }
            .onFailure { err ->
                _uiState.update { it.copy(statusBanner = "SPICE import failed: ${err.message ?: "invalid syntax"}") }
            }
            .isSuccess
    }

    fun importProjectJson(jsonStr: String) {
        runCatching { ProjectSerialization.fromJson(jsonStr) }
            .onSuccess { imported ->
                val ready = imported.copy(id = UUID.randomUUID().toString(), updatedAt = System.currentTimeMillis())
                viewModelScope.launch { repository.saveProject(ready) }
                loadProject(ready)
            }
            .onFailure {
                _uiState.update { it.copy(statusBanner = "Import failed: invalid .psim JSON format") }
            }
    }

    fun exportAndShare(
        format: ExportFormat,
        style: DiagramExportStyle = DiagramExportStyle.PRINT_LIGHT
    ) {
        val ctx = getApplication<Application>()
        val st = _uiState.value
        viewModelScope.launch {
            runCatching {
                val file: File = withContext(Dispatchers.IO) {
                    when (format) {
                        ExportFormat.PDF -> ReportExporter.exportPdfReport(ctx, st.activeProject, st.simulationResult, style)
                        ExportFormat.CSV -> ReportExporter.exportWaveformCsv(ctx, st.activeProject, st.simulationResult)
                        ExportFormat.PNG -> ReportExporter.exportSchematicPng(ctx, st.activeProject, st.simulationResult, st.activeSheetId, style)
                        ExportFormat.PROJECT_JSON -> ReportExporter.exportProjectFile(ctx, st.activeProject)
                    }
                }
                val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", file)
                val summary = buildShareSummary(st)
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = format.mime
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_SUBJECT, "${st.activeProject.name} (${format.label})")
                    putExtra(Intent.EXTRA_TEXT, summary)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                val chooser = Intent.createChooser(shareIntent, "Share ${format.label}").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                ctx.startActivity(chooser)
                _uiState.update { it.copy(statusBanner = "Ready to share ${file.name}") }
            }.onFailure { err ->
                _uiState.update { it.copy(statusBanner = "Share failed: ${err.message ?: "error"}") }
            }
        }
    }

    fun saveDiagramToDevice(
        format: ExportFormat,
        style: DiagramExportStyle = DiagramExportStyle.PRINT_LIGHT
    ) {
        val ctx = getApplication<Application>()
        val st = _uiState.value
        viewModelScope.launch {
            runCatching {
                val saved = withContext(Dispatchers.IO) {
                    when (format) {
                        ExportFormat.PNG -> ReportExporter.savePngToDevice(ctx, st.activeProject, st.simulationResult, st.activeSheetId, style)
                        ExportFormat.PDF -> ReportExporter.savePdfToDevice(ctx, st.activeProject, st.simulationResult, style)
                        else -> {
                            val file = if (format == ExportFormat.CSV) {
                                ReportExporter.exportWaveformCsv(ctx, st.activeProject, st.simulationResult)
                            } else {
                                ReportExporter.exportProjectFile(ctx, st.activeProject)
                            }
                            com.example.data.storage.SavedExportResult(file.name, file.absolutePath, null, file)
                        }
                    }
                }
                _uiState.update { it.copy(statusBanner = "Saved to ${saved.displayLocation}") }
            }.onFailure { err ->
                _uiState.update { it.copy(statusBanner = "Save failed: ${err.message ?: "error"}") }
            }
        }
    }

    fun writeDiagramToUri(
        uri: Uri,
        format: ExportFormat,
        style: DiagramExportStyle = DiagramExportStyle.PRINT_LIGHT
    ) {
        val ctx = getApplication<Application>()
        val st = _uiState.value
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    ctx.contentResolver.openOutputStream(uri)?.use { out ->
                        when (format) {
                            ExportFormat.PNG -> ReportExporter.writeSchematicPngToStream(out, st.activeProject, st.simulationResult, st.activeSheetId, style)
                            ExportFormat.PDF -> ReportExporter.writePdfReportToStream(out, st.activeProject, st.simulationResult, style)
                            ExportFormat.CSV -> {
                                val f = ReportExporter.exportWaveformCsv(ctx, st.activeProject, st.simulationResult)
                                f.inputStream().use { it.copyTo(out) }
                            }
                            ExportFormat.PROJECT_JSON -> {
                                out.write(ProjectSerialization.toJson(st.activeProject).toByteArray())
                            }
                        }
                    }
                }
                _uiState.update { it.copy(statusBanner = "Saved ${format.label} to selected location") }
            }.onFailure { err ->
                _uiState.update { it.copy(statusBanner = "Save As failed: ${err.message ?: "error"}") }
            }
        }
    }

    private fun buildShareSummary(st: SimulatorUiState): String {
        val p = st.activeProject
        val sim = st.simulationResult
        return buildString {
            append("${p.name} (${p.components.size} components, ${p.wires.size} wires, ${p.symbolStandard.label})")
            if (sim != null && sim.converged) {
                append("\nSim: ${sim.mode.displayName} | Pin=${DomainSimulators.formatEng(sim.totalInputPowerW, "W")} | Eff=${String.format(java.util.Locale.US, "%.1f%%", sim.efficiencyPercent)}")
            }
        }
    }

    fun setThemeMode(mode: AppThemeMode) { viewModelScope.launch { settingsStore.setThemeMode(mode) } }
    fun setSymbolStandard(std: SymbolStandard) {
        viewModelScope.launch { settingsStore.setSymbolStandard(std) }
        mutateProject(recordUndo = false) { it.copy(symbolStandard = std) }
    }
    fun setCurrency(currency: AppCurrency) { viewModelScope.launch { settingsStore.setCurrency(currency) } }
    fun setElectronFlow(enabled: Boolean) { viewModelScope.launch { settingsStore.setElectronFlow(enabled) } }
    fun setShowGrid(show: Boolean) { viewModelScope.launch { settingsStore.setShowGrid(show) } }
    fun setSnapToGrid(snap: Boolean) { viewModelScope.launch { settingsStore.setSnapToGrid(snap) } }
    fun setAutosave(enabled: Boolean) { viewModelScope.launch { settingsStore.setAutosave(enabled) } }
    fun toggleFavoriteTool(key: String) { viewModelScope.launch { settingsStore.toggleFavoriteTool(key) } }
    fun recordRecentTool(key: String, title: String) { viewModelScope.launch { settingsStore.recordRecentTool(key, title) } }
    fun clearRecentTools() { viewModelScope.launch { settingsStore.clearRecentTools() } }
    fun toggleDictionaryBookmark(termId: String) { viewModelScope.launch { settingsStore.toggleDictionaryBookmark(termId) } }
    fun toggleFavoriteIc(icId: String) { viewModelScope.launch { settingsStore.toggleFavoriteIc(icId) } }
    fun saveLabPreset(labKey: String, label: String, summary: String, data: String) {
        viewModelScope.launch { settingsStore.saveLabPreset(labKey, label, summary, data) }
    }
    fun importLabPresets(imported: List<com.example.data.settings.SavedLabPreset>): Int {
        val currentSigs = settings.value.savedLabPresets.map { "${it.labKey}|${it.label}|${it.data}" }.toSet()
        val expectedNew = imported.count { "${it.labKey}|${it.label}|${it.data}" !in currentSigs }
        viewModelScope.launch { settingsStore.importLabPresets(imported) }
        return expectedNew
    }
    fun deleteLabPreset(id: String) { viewModelScope.launch { settingsStore.deleteLabPreset(id) } }
    fun renameLabPreset(id: String, newLabel: String) {
        viewModelScope.launch { settingsStore.renameLabPreset(id, newLabel) }
    }
    fun clearLabPresets(labKey: String? = null) {
        viewModelScope.launch { settingsStore.clearLabPresets(labKey) }
    }
    fun dismissBanner() { _uiState.update { it.copy(statusBanner = null) } }
}
