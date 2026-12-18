package com.example.editor

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.FlowchartRepository
import com.example.data.PreferencesRepository
import com.example.model.FlowchartDiagram
import com.example.model.FlowchartEdge
import com.example.model.FlowchartNode
import com.example.model.FlowchartProject
import com.example.model.NodeTextAlign
import com.example.model.ShapeType
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.math.max
import kotlin.math.min

data class EditorUiState(
    val isLoading: Boolean = true,
    val projects: List<FlowchartProject> = emptyList(),
    val activeProjectId: String? = null,
    val projectTitle: String = "Flowchart",
    val createdAt: Long = System.currentTimeMillis(),
    val diagram: FlowchartDiagram = FlowchartDiagram(),
    val selectedNodeId: String? = null,
    val selectedEdgeId: String? = null,
    val pendingConnectFromNodeId: String? = null,
    val isArrowToolActive: Boolean = false,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val isDarkMode: Boolean = false,
    val hasUnsavedChanges: Boolean = false,
    val lastSavedAt: Long? = null,
    val editingNodeId: String? = null,
    val editingEdgeId: String? = null,
    val showProjectsSheet: Boolean = false,
    val showExportSheet: Boolean = false,
    val showRenameDialog: Boolean = false,
    val statusMessage: String? = null,
) {
    val selectedNode: FlowchartNode?
        get() = selectedNodeId?.let { id -> diagram.nodes.firstOrNull { it.id == id } }

    val selectedEdge: FlowchartEdge?
        get() = selectedEdgeId?.let { id -> diagram.edges.firstOrNull { it.id == id } }

    val selectedEdgeSourceIsDecision: Boolean
        get() {
            val edge = selectedEdge ?: return false
            return diagram.nodes.firstOrNull { it.id == edge.sourceNodeId }?.shapeType == ShapeType.DIAMOND
        }
}

class FlowchartViewModel(
    private val repository: FlowchartRepository,
    private val preferences: PreferencesRepository,
) : ViewModel() {

    private val history = HistoryManager()
    private val _uiState = MutableStateFlow(EditorUiState())
    val uiState: StateFlow<EditorUiState> = _uiState.asStateFlow()

    private var gestureStartSnapshot: FlowchartDiagram? = null
    private var autoSaveJob: Job? = null
    private var cascadeOffsetIndex = 0

    init {
        viewModelScope.launch {
            preferences.isDarkMode.collect { dark ->
                _uiState.update { it.copy(isDarkMode = dark) }
            }
        }
        viewModelScope.launch {
            repository.allProjects.collect { list ->
                _uiState.update { state ->
                    val updatedActive = list.firstOrNull { it.id == state.activeProjectId }
                    state.copy(
                        projects = list,
                        projectTitle = updatedActive?.title ?: state.projectTitle,
                    )
                }
            }
        }
        viewModelScope.launch {
            val lastId = preferences.lastProjectId.first()
            val project = lastId?.let { repository.getProject(it) } ?: repository.ensureStarterProject()
            loadProjectIntoEditor(project)
        }
    }

    private fun loadProjectIntoEditor(project: FlowchartProject) {
        history.clear()
        cascadeOffsetIndex = 0
        viewModelScope.launch { preferences.setLastProjectId(project.id) }
        _uiState.update {
            it.copy(
                isLoading = false,
                activeProjectId = project.id,
                projectTitle = project.title,
                createdAt = project.createdAt,
                diagram = project.diagram,
                selectedNodeId = null,
                selectedEdgeId = null,
                pendingConnectFromNodeId = null,
                isArrowToolActive = false,
                canUndo = false,
                canRedo = false,
                hasUnsavedChanges = false,
                lastSavedAt = project.updatedAt,
            )
        }
    }

    fun addShape(
        shapeType: ShapeType,
        worldX: Float? = null,
        worldY: Float? = null,
        viewportWidth: Float = 800f,
        viewportHeight: Float = 600f,
    ) {
        val current = _uiState.value.diagram
        val zoom = current.zoom.coerceAtLeast(0.25f)
        val center = FlowchartGeometry.screenToWorld(
            screenX = viewportWidth / 2f,
            screenY = viewportHeight / 2f,
            panX = current.panX,
            panY = current.panY,
            zoom = zoom,
        )
        val stepOffset = (cascadeOffsetIndex % 5) * 28f
        cascadeOffsetIndex++

        val rawX = (worldX ?: (center.x + stepOffset)) - shapeType.defaultWidth / 2f
        val rawY = (worldY ?: (center.y + stepOffset)) - shapeType.defaultHeight / 2f
        val snappedX = FlowchartGeometry.snapToGrid(rawX)
        val snappedY = FlowchartGeometry.snapToGrid(rawY)

        val newNode = FlowchartNode(
            shapeType = shapeType,
            x = snappedX,
            y = snappedY,
        )
        commitDiagramChange(
            newDiagram = current.copy(nodes = current.nodes + newNode),
            selectedNodeId = newNode.id,
            selectedEdgeId = null,
            cancelConnect = true,
        )
    }

    fun onNodeTapped(nodeId: String) {
        val state = _uiState.value
        val connectFrom = state.pendingConnectFromNodeId
        if (connectFrom != null) {
            if (connectFrom == nodeId) {
                _uiState.update {
                    it.copy(
                        pendingConnectFromNodeId = null,
                        statusMessage = "Connection cancelled",
                    )
                }
            } else {
                createEdge(connectFrom, nodeId)
            }
            return
        }

        if (state.isArrowToolActive) {
            _uiState.update {
                it.copy(
                    pendingConnectFromNodeId = nodeId,
                    selectedNodeId = nodeId,
                    selectedEdgeId = null,
                )
            }
            return
        }

        _uiState.update {
            it.copy(
                selectedNodeId = nodeId,
                selectedEdgeId = null,
            )
        }
    }

    fun onNodeDoubleTapped(nodeId: String) {
        _uiState.update {
            it.copy(
                selectedNodeId = nodeId,
                selectedEdgeId = null,
                pendingConnectFromNodeId = null,
                isArrowToolActive = false,
                editingNodeId = nodeId,
            )
        }
    }

    fun onEdgeTapped(edgeId: String) {
        _uiState.update {
            it.copy(
                selectedEdgeId = edgeId,
                selectedNodeId = null,
                pendingConnectFromNodeId = null,
                isArrowToolActive = false,
            )
        }
    }

    fun clearSelection() {
        _uiState.update {
            it.copy(
                selectedNodeId = null,
                selectedEdgeId = null,
                pendingConnectFromNodeId = null,
                isArrowToolActive = false,
            )
        }
    }

    fun toggleArrowTool() {
        val state = _uiState.value
        val nextActive = !state.isArrowToolActive
        _uiState.update {
            it.copy(
                isArrowToolActive = nextActive,
                pendingConnectFromNodeId = if (nextActive) state.selectedNodeId else null,
                selectedEdgeId = null,
            )
        }
    }

    fun startConnectFromSelected() {
        val nodeId = _uiState.value.selectedNodeId ?: return
        _uiState.update {
            it.copy(
                isArrowToolActive = true,
                pendingConnectFromNodeId = nodeId,
                selectedEdgeId = null,
            )
        }
    }

    fun cancelConnectMode() {
        _uiState.update {
            it.copy(
                isArrowToolActive = false,
                pendingConnectFromNodeId = null,
            )
        }
    }

    private fun createEdge(sourceId: String, targetId: String) {
        val current = _uiState.value.diagram
        if (sourceId == targetId) return
        val duplicate = current.edges.any {
            it.sourceNodeId == sourceId && it.targetNodeId == targetId
        }
        if (duplicate) {
            _uiState.update {
                it.copy(
                    pendingConnectFromNodeId = null,
                    isArrowToolActive = false,
                    statusMessage = "Those shapes are already connected",
                )
            }
            return
        }

        val sourceNode = current.nodes.firstOrNull { it.id == sourceId }
        val existingOutgoing = current.edges.count { it.sourceNodeId == sourceId }
        val defaultLabel = if (sourceNode?.shapeType == ShapeType.DIAMOND) {
            when (existingOutgoing) {
                0 -> "YES"
                1 -> "NO"
                else -> ""
            }
        } else {
            ""
        }

        val newEdge = FlowchartEdge(
            sourceNodeId = sourceId,
            targetNodeId = targetId,
            label = defaultLabel,
        )
        commitDiagramChange(
            newDiagram = current.copy(edges = current.edges + newEdge),
            selectedNodeId = null,
            selectedEdgeId = newEdge.id,
            cancelConnect = true,
        )
    }

    fun beginNodeGesture() {
        if (gestureStartSnapshot == null) {
            gestureStartSnapshot = _uiState.value.diagram
        }
    }

    fun moveNodeLive(nodeId: String, deltaWorldX: Float, deltaWorldY: Float) {
        _uiState.update { state ->
            val updatedNodes = state.diagram.nodes.map { node ->
                if (node.id == nodeId) {
                    node.copy(x = node.x + deltaWorldX, y = node.y + deltaWorldY)
                } else {
                    node
                }
            }
            state.copy(diagram = state.diagram.copy(nodes = updatedNodes))
        }
    }

    fun resizeNodeLive(
        nodeId: String,
        handle: ResizeHandle,
        deltaWorldX: Float,
        deltaWorldY: Float,
    ) {
        _uiState.update { state ->
            val updatedNodes = state.diagram.nodes.map { node ->
                if (node.id != nodeId) return@map node
                val minW = node.shapeType.minWidth
                val minH = node.shapeType.minHeight
                var x = node.x
                var y = node.y
                var w = node.width
                var h = node.height

                when (handle) {
                    ResizeHandle.BOTTOM_RIGHT -> {
                        w = max(minW, w + deltaWorldX)
                        h = max(minH, h + deltaWorldY)
                    }
                    ResizeHandle.BOTTOM_LEFT -> {
                        val right = x + w
                        w = max(minW, w - deltaWorldX)
                        x = right - w
                        h = max(minH, h + deltaWorldY)
                    }
                    ResizeHandle.TOP_RIGHT -> {
                        val bottom = y + h
                        w = max(minW, w + deltaWorldX)
                        h = max(minH, h - deltaWorldY)
                        y = bottom - h
                    }
                    ResizeHandle.TOP_LEFT -> {
                        val right = x + w
                        val bottom = y + h
                        w = max(minW, w - deltaWorldX)
                        h = max(minH, h - deltaWorldY)
                        x = right - w
                        y = bottom - h
                    }
                }
                node.copy(x = x, y = y, width = w, height = h)
            }
            state.copy(diagram = state.diagram.copy(nodes = updatedNodes))
        }
    }

    fun commitNodeGesture(nodeId: String? = null) {
        val before = gestureStartSnapshot ?: return
        gestureStartSnapshot = null

        var current = _uiState.value.diagram
        if (nodeId != null) {
            current = current.copy(
                nodes = current.nodes.map { node ->
                    if (node.id == nodeId) {
                        node.copy(
                            x = FlowchartGeometry.snapToGrid(node.x),
                            y = FlowchartGeometry.snapToGrid(node.y),
                            width = FlowchartGeometry.snapToGrid(node.width).coerceAtLeast(node.shapeType.minWidth),
                            height = FlowchartGeometry.snapToGrid(node.height).coerceAtLeast(node.shapeType.minHeight),
                        )
                    } else {
                        node
                    }
                },
            )
        }

        if (before != current) {
            history.recordState(before)
            _uiState.update {
                it.copy(
                    diagram = current,
                    canUndo = history.canUndo,
                    canRedo = history.canRedo,
                    hasUnsavedChanges = true,
                )
            }
            scheduleAutoSave()
        }
    }

    fun openNodeTextEditor(nodeId: String) {
        _uiState.update { it.copy(editingNodeId = nodeId) }
    }

    fun dismissNodeTextEditor() {
        _uiState.update { it.copy(editingNodeId = null) }
    }

    fun updateNodeText(nodeId: String, newText: String) {
        val current = _uiState.value.diagram
        val existing = current.nodes.firstOrNull { it.id == nodeId } ?: return
        if (existing.text == newText) {
            _uiState.update { it.copy(editingNodeId = null) }
            return
        }
        val updated = current.copy(
            nodes = current.nodes.map { if (it.id == nodeId) it.copy(text = newText) else it },
        )
        commitDiagramChange(updated, selectedNodeId = nodeId, selectedEdgeId = null)
        _uiState.update { it.copy(editingNodeId = null) }
    }

    fun cycleNodeTextAlignment(nodeId: String) {
        val current = _uiState.value.diagram
        val updated = current.copy(
            nodes = current.nodes.map { node ->
                if (node.id == nodeId) {
                    val nextAlign = when (node.textAlign) {
                        NodeTextAlign.START -> NodeTextAlign.CENTER
                        NodeTextAlign.CENTER -> NodeTextAlign.END
                        NodeTextAlign.END -> NodeTextAlign.START
                    }
                    node.copy(textAlign = nextAlign)
                } else {
                    node
                }
            },
        )
        commitDiagramChange(updated, selectedNodeId = nodeId, selectedEdgeId = null)
    }

    fun duplicateSelectedNode() {
        val state = _uiState.value
        val node = state.selectedNode ?: return
        val copy = node.copy(
            id = UUID.randomUUID().toString(),
            x = FlowchartGeometry.snapToGrid(node.x + 36f),
            y = FlowchartGeometry.snapToGrid(node.y + 36f),
        )
        commitDiagramChange(
            newDiagram = state.diagram.copy(nodes = state.diagram.nodes + copy),
            selectedNodeId = copy.id,
            selectedEdgeId = null,
        )
    }

    fun deleteSelected() {
        val state = _uiState.value
        val nodeId = state.selectedNodeId
        val edgeId = state.selectedEdgeId

        if (nodeId != null) {
            val updated = state.diagram.copy(
                nodes = state.diagram.nodes.filterNot { it.id == nodeId },
                edges = state.diagram.edges.filterNot {
                    it.sourceNodeId == nodeId || it.targetNodeId == nodeId
                },
            )
            commitDiagramChange(updated, selectedNodeId = null, selectedEdgeId = null, cancelConnect = true)
        } else if (edgeId != null) {
            val updated = state.diagram.copy(
                edges = state.diagram.edges.filterNot { it.id == edgeId },
            )
            commitDiagramChange(updated, selectedNodeId = null, selectedEdgeId = null)
        }
    }

    fun openEdgeLabelEditor(edgeId: String) {
        _uiState.update { it.copy(editingEdgeId = edgeId) }
    }

    fun dismissEdgeLabelEditor() {
        _uiState.update { it.copy(editingEdgeId = null) }
    }

    fun updateEdgeLabel(edgeId: String, newLabel: String) {
        val current = _uiState.value.diagram
        val existing = current.edges.firstOrNull { it.id == edgeId } ?: return
        val trimmed = newLabel.trim()
        if (existing.label == trimmed) {
            _uiState.update { it.copy(editingEdgeId = null) }
            return
        }
        val updated = current.copy(
            edges = current.edges.map { if (it.id == edgeId) it.copy(label = trimmed) else it },
        )
        commitDiagramChange(updated, selectedNodeId = null, selectedEdgeId = edgeId)
        _uiState.update { it.copy(editingEdgeId = null) }
    }

    fun flipEdgeDirection(edgeId: String) {
        val current = _uiState.value.diagram
        val updated = current.copy(
            edges = current.edges.map { edge ->
                if (edge.id == edgeId) {
                    edge.copy(
                        sourceNodeId = edge.targetNodeId,
                        targetNodeId = edge.sourceNodeId,
                    )
                } else {
                    edge
                }
            },
        )
        commitDiagramChange(updated, selectedNodeId = null, selectedEdgeId = edgeId)
    }

    fun undo() {
        val state = _uiState.value
        val previous = history.undo(state.diagram) ?: return
        val validNodeId = state.selectedNodeId?.takeIf { id -> previous.nodes.any { it.id == id } }
        val validEdgeId = state.selectedEdgeId?.takeIf { id -> previous.edges.any { it.id == id } }
        _uiState.update {
            it.copy(
                diagram = previous,
                selectedNodeId = validNodeId,
                selectedEdgeId = validEdgeId,
                pendingConnectFromNodeId = null,
                isArrowToolActive = false,
                canUndo = history.canUndo,
                canRedo = history.canRedo,
                hasUnsavedChanges = true,
            )
        }
        scheduleAutoSave()
    }

    fun redo() {
        val state = _uiState.value
        val next = history.redo(state.diagram) ?: return
        val validNodeId = state.selectedNodeId?.takeIf { id -> next.nodes.any { it.id == id } }
        val validEdgeId = state.selectedEdgeId?.takeIf { id -> next.edges.any { it.id == id } }
        _uiState.update {
            it.copy(
                diagram = next,
                selectedNodeId = validNodeId,
                selectedEdgeId = validEdgeId,
                pendingConnectFromNodeId = null,
                isArrowToolActive = false,
                canUndo = history.canUndo,
                canRedo = history.canRedo,
                hasUnsavedChanges = true,
            )
        }
        scheduleAutoSave()
    }

    fun panAndZoomViewport(
        panDeltaX: Float,
        panDeltaY: Float,
        zoomFactor: Float,
        centroidX: Float,
        centroidY: Float,
    ) {
        _uiState.update { state ->
            val oldZoom = state.diagram.zoom
            val newZoom = (oldZoom * zoomFactor).coerceIn(0.35f, 2.5f)
            val ratio = newZoom / oldZoom
            val newPanX = centroidX - (centroidX - state.diagram.panX) * ratio + panDeltaX
            val newPanY = centroidY - (centroidY - state.diagram.panY) * ratio + panDeltaY
            state.copy(
                diagram = state.diagram.copy(
                    panX = newPanX,
                    panY = newPanY,
                    zoom = newZoom,
                ),
            )
        }
    }

    fun stepZoom(factor: Float, viewportWidth: Float, viewportHeight: Float) {
        panAndZoomViewport(
            panDeltaX = 0f,
            panDeltaY = 0f,
            zoomFactor = factor,
            centroidX = viewportWidth / 2f,
            centroidY = viewportHeight / 2f,
        )
    }

    fun fitToScreen(viewportWidth: Float, viewportHeight: Float) {
        val diagram = _uiState.value.diagram
        val bounds = FlowchartGeometry.computeDiagramBounds(diagram)
        if (bounds == null || viewportWidth <= 0f || viewportHeight <= 0f) {
            _uiState.update {
                it.copy(diagram = it.diagram.copy(panX = 0f, panY = 0f, zoom = 1f))
            }
            return
        }

        val padding = 72f
        val availW = max(120f, viewportWidth - padding * 2f)
        val availH = max(120f, viewportHeight - padding * 2f)
        val scaleX = availW / max(1f, bounds.width)
        val scaleY = availH / max(1f, bounds.height)
        val fitZoom = min(scaleX, scaleY).coerceIn(0.4f, 1.35f)

        val contentCenterX = (bounds.left + bounds.right) / 2f
        val contentCenterY = (bounds.top + bounds.bottom) / 2f
        val newPanX = viewportWidth / 2f - contentCenterX * fitZoom
        val newPanY = viewportHeight / 2f - contentCenterY * fitZoom

        _uiState.update {
            it.copy(
                diagram = it.diagram.copy(
                    panX = newPanX,
                    panY = newPanY,
                    zoom = fitZoom,
                ),
            )
        }
    }

    fun saveNow() {
        autoSaveJob?.cancel()
        persistCurrentProject(showToast = true)
    }

    private fun scheduleAutoSave() {
        autoSaveJob?.cancel()
        autoSaveJob = viewModelScope.launch {
            delay(900L)
            persistCurrentProject(showToast = false)
        }
    }

    private fun persistCurrentProject(showToast: Boolean) {
        val state = _uiState.value
        val projectId = state.activeProjectId ?: return
        val now = System.currentTimeMillis()
        val project = FlowchartProject(
            id = projectId,
            title = state.projectTitle,
            diagram = state.diagram,
            createdAt = state.createdAt,
            updatedAt = now,
        )
        viewModelScope.launch {
            repository.saveProject(project)
            _uiState.update {
                it.copy(
                    hasUnsavedChanges = false,
                    lastSavedAt = now,
                    statusMessage = if (showToast) "Saved \"${state.projectTitle}\"" else it.statusMessage,
                )
            }
        }
    }

    fun setProjectsSheetVisible(visible: Boolean) {
        _uiState.update { it.copy(showProjectsSheet = visible) }
    }

    fun setExportSheetVisible(visible: Boolean) {
        _uiState.update { it.copy(showExportSheet = visible) }
    }

    fun setRenameDialogVisible(visible: Boolean) {
        _uiState.update { it.copy(showRenameDialog = visible) }
    }

    fun renameActiveProject(newTitle: String) {
        val clean = newTitle.trim()
        if (clean.isEmpty()) return
        val id = _uiState.value.activeProjectId ?: return
        _uiState.update {
            it.copy(
                projectTitle = clean,
                showRenameDialog = false,
                statusMessage = "Renamed to \"$clean\"",
            )
        }
        viewModelScope.launch {
            repository.renameProject(id, clean)
        }
    }

    fun renameProject(projectId: String, newTitle: String) {
        val clean = newTitle.trim()
        if (clean.isEmpty()) return
        if (projectId == _uiState.value.activeProjectId) {
            renameActiveProject(clean)
        } else {
            viewModelScope.launch {
                repository.renameProject(projectId, clean)
            }
        }
    }

    fun openProject(projectId: String) {
        if (projectId == _uiState.value.activeProjectId) {
            _uiState.update { it.copy(showProjectsSheet = false) }
            return
        }
        viewModelScope.launch {
            if (_uiState.value.hasUnsavedChanges) {
                persistCurrentProject(showToast = false)
            }
            val target = repository.getProject(projectId) ?: return@launch
            loadProjectIntoEditor(target)
            _uiState.update { it.copy(showProjectsSheet = false) }
        }
    }

    fun createNewProject(title: String, withSample: Boolean) {
        viewModelScope.launch {
            if (_uiState.value.hasUnsavedChanges) {
                persistCurrentProject(showToast = false)
            }
            val created = repository.createProject(title, withStarterSample = withSample)
            loadProjectIntoEditor(created)
            _uiState.update {
                it.copy(
                    showProjectsSheet = false,
                    statusMessage = "Created \"${created.title}\"",
                )
            }
        }
    }

    fun duplicateProject(project: FlowchartProject) {
        viewModelScope.launch {
            val copy = repository.duplicateProject(project)
            loadProjectIntoEditor(copy)
            _uiState.update {
                it.copy(
                    showProjectsSheet = false,
                    statusMessage = "Duplicated as \"${copy.title}\"",
                )
            }
        }
    }

    fun deleteProject(projectId: String) {
        viewModelScope.launch {
            val wasActive = projectId == _uiState.value.activeProjectId
            repository.deleteProject(projectId)
            if (wasActive) {
                val fallback = repository.ensureStarterProject()
                loadProjectIntoEditor(fallback)
            }
            _uiState.update { it.copy(statusMessage = "Project deleted") }
        }
    }

    fun toggleDarkMode() {
        val next = !_uiState.value.isDarkMode
        viewModelScope.launch {
            preferences.setDarkMode(next)
        }
    }

    fun notifyMessage(message: String) {
        _uiState.update { it.copy(statusMessage = message) }
    }

    fun consumeStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    private fun commitDiagramChange(
        newDiagram: FlowchartDiagram,
        selectedNodeId: String?,
        selectedEdgeId: String?,
        cancelConnect: Boolean = false,
    ) {
        val current = _uiState.value.diagram
        if (current != newDiagram) {
            history.recordState(current)
        }
        _uiState.update {
            it.copy(
                diagram = newDiagram,
                selectedNodeId = selectedNodeId,
                selectedEdgeId = selectedEdgeId,
                pendingConnectFromNodeId = if (cancelConnect) null else it.pendingConnectFromNodeId,
                isArrowToolActive = if (cancelConnect) false else it.isArrowToolActive,
                canUndo = history.canUndo,
                canRedo = history.canRedo,
                hasUnsavedChanges = true,
            )
        }
        scheduleAutoSave()
    }

    class Factory(
        private val repository: FlowchartRepository,
        private val preferences: PreferencesRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return FlowchartViewModel(repository, preferences) as T
        }
    }
}
