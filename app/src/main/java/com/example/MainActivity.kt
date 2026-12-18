package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.FlowchartDatabase
import com.example.data.FlowchartRepository
import com.example.data.PreferencesRepository
import com.example.editor.FlowchartGeometry
import com.example.editor.FlowchartViewModel
import com.example.export.ExportEngine
import com.example.model.ShapeType
import com.example.ui.components.BottomShapeDock
import com.example.ui.components.ConnectModeBanner
import com.example.ui.components.EditTextDialog
import com.example.ui.components.ExportBottomSheet
import com.example.ui.components.FlowchartCanvas
import com.example.ui.components.FlowchartTopBar
import com.example.ui.components.LeftShapeRail
import com.example.ui.components.MiniShapeIcon
import com.example.ui.components.ProjectsBottomSheet
import com.example.ui.components.SelectionContextualToolbar
import com.example.ui.theme.FlowchartMakerTheme
import com.example.ui.theme.LocalFlowchartColors
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val db = FlowchartDatabase.getInstance(applicationContext)
        val repository = FlowchartRepository(db.projectDao())
        val preferences = PreferencesRepository(applicationContext)

        setContent {
            val vm: FlowchartViewModel = viewModel(
                factory = FlowchartViewModel.Factory(repository, preferences),
            )
            val uiState by vm.uiState.collectAsStateWithLifecycle()

            FlowchartMakerTheme(darkTheme = uiState.isDarkMode) {
                FlowchartMakerApp(viewModel = vm)
            }
        }
    }
}

@Composable
private fun FlowchartMakerApp(viewModel: FlowchartViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var canvasSize by remember { mutableStateOf(IntSize(800, 600)) }
    var canvasRootOffset by remember { mutableStateOf(Offset.Zero) }
    var hasDoneInitialFit by remember { mutableStateOf(false) }

    // Drag-and-drop state from tablet sidebar
    var draggingShape by remember { mutableStateOf<ShapeType?>(null) }
    var dragRootPosition by remember { mutableStateOf(Offset.Zero) }

    // Pending SAF export flags
    var pendingLightPaperForExport by remember { mutableStateOf(true) }

    val savePngLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("image/png"),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { stream ->
                        ExportEngine.exportPngToStream(
                            context = context,
                            diagram = uiState.diagram,
                            useLightPaper = pendingLightPaperForExport,
                            outputStream = stream,
                        )
                    }
                }.onSuccess {
                    viewModel.notifyMessage("PNG saved successfully")
                }.onFailure {
                    viewModel.notifyMessage("Could not save PNG")
                }
            }
        }
    }

    val savePdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf"),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { stream ->
                        ExportEngine.exportPdfToStream(
                            context = context,
                            diagram = uiState.diagram,
                            useLightPaper = pendingLightPaperForExport,
                            outputStream = stream,
                        )
                    }
                }.onSuccess {
                    viewModel.notifyMessage("PDF saved successfully")
                }.onFailure {
                    viewModel.notifyMessage("Could not save PDF")
                }
            }
        }
    }

    LaunchedEffect(uiState.statusMessage) {
        val msg = uiState.statusMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.consumeStatusMessage()
    }

    LaunchedEffect(uiState.activeProjectId, canvasSize) {
        if (!uiState.isLoading && canvasSize.width > 0 && canvasSize.height > 0 && !hasDoneInitialFit) {
            viewModel.fitToScreen(canvasSize.width.toFloat(), canvasSize.height.toFloat())
            hasDoneInitialFit = true
        }
    }

    // Reset initial-fit trigger whenever switching projects
    LaunchedEffect(uiState.activeProjectId) {
        hasDoneInitialFit = false
    }

    BackHandler(
        enabled = uiState.isArrowToolActive ||
            uiState.pendingConnectFromNodeId != null ||
            uiState.selectedNodeId != null ||
            uiState.selectedEdgeId != null,
    ) {
        viewModel.clearSelection()
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                val mod = keyEvent.isCtrlPressed || keyEvent.isMetaPressed
                when {
                    mod && keyEvent.isShiftPressed && keyEvent.key == Key.Z -> {
                        viewModel.redo()
                        true
                    }
                    mod && keyEvent.key == Key.Z -> {
                        viewModel.undo()
                        true
                    }
                    mod && keyEvent.key == Key.Y -> {
                        viewModel.redo()
                        true
                    }
                    mod && keyEvent.key == Key.S -> {
                        viewModel.saveNow()
                        true
                    }
                    mod && keyEvent.key == Key.D -> {
                        viewModel.duplicateSelectedNode()
                        true
                    }
                    (keyEvent.key == Key.Delete || keyEvent.key == Key.Backspace) &&
                        uiState.editingNodeId == null && uiState.editingEdgeId == null && !uiState.showRenameDialog -> {
                        viewModel.deleteSelected()
                        true
                    }
                    keyEvent.key == Key.Escape -> {
                        viewModel.clearSelection()
                        true
                    }
                    else -> false
                }
            },
    ) {
        val isCompact = maxWidth < 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                FlowchartTopBar(
                    isCompact = isCompact,
                    projectTitle = uiState.projectTitle,
                    hasUnsavedChanges = uiState.hasUnsavedChanges,
                    canUndo = uiState.canUndo,
                    canRedo = uiState.canRedo,
                    isDarkMode = uiState.isDarkMode,
                    onRenameClick = { viewModel.setRenameDialogVisible(true) },
                    onUndo = viewModel::undo,
                    onRedo = viewModel::redo,
                    onSave = viewModel::saveNow,
                    onOpenProjects = { viewModel.setProjectsSheetVisible(true) },
                    onToggleTheme = viewModel::toggleDarkMode,
                    onOpenExport = { viewModel.setExportSheetVisible(true) },
                )
            },
            bottomBar = {
                if (isCompact) {
                    BottomShapeDock(
                        isArrowToolActive = uiState.isArrowToolActive,
                        onAddShapeTap = { shape ->
                            viewModel.addShape(
                                shapeType = shape,
                                viewportWidth = canvasSize.width.toFloat(),
                                viewportHeight = canvasSize.height.toFloat(),
                            )
                        },
                        onToggleArrowTool = viewModel::toggleArrowTool,
                    )
                }
            },
        ) { innerPadding ->
            if (uiState.isLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    if (!isCompact) {
                        LeftShapeRail(
                            isArrowToolActive = uiState.isArrowToolActive,
                            onAddShapeTap = { shape ->
                                viewModel.addShape(
                                    shapeType = shape,
                                    viewportWidth = canvasSize.width.toFloat(),
                                    viewportHeight = canvasSize.height.toFloat(),
                                )
                            },
                            onDragStart = { shape, rootPos ->
                                draggingShape = shape
                                dragRootPosition = rootPos
                            },
                            onDragMove = { rootPos ->
                                dragRootPosition = rootPos
                            },
                            onDragEnd = {
                                val shape = draggingShape
                                draggingShape = null
                                if (shape != null) {
                                    val localX = dragRootPosition.x - canvasRootOffset.x
                                    val localY = dragRootPosition.y - canvasRootOffset.y
                                    if (localX in 0f..canvasSize.width.toFloat() &&
                                        localY in 0f..canvasSize.height.toFloat()
                                    ) {
                                        val world = FlowchartGeometry.screenToWorld(
                                            screenX = localX,
                                            screenY = localY,
                                            panX = uiState.diagram.panX,
                                            panY = uiState.diagram.panY,
                                            zoom = uiState.diagram.zoom,
                                        )
                                        viewModel.addShape(
                                            shapeType = shape,
                                            worldX = world.x,
                                            worldY = world.y,
                                        )
                                    }
                                }
                            },
                            onToggleArrowTool = viewModel::toggleArrowTool,
                        )
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .onGloballyPositioned { coords ->
                                canvasRootOffset = coords.positionInRoot()
                            },
                    ) {
                        FlowchartCanvas(
                            diagram = uiState.diagram,
                            selectedNodeId = uiState.selectedNodeId,
                            selectedEdgeId = uiState.selectedEdgeId,
                            pendingConnectFromNodeId = uiState.pendingConnectFromNodeId,
                            onCanvasSizeChanged = { canvasSize = it },
                            onNodeTap = viewModel::onNodeTapped,
                            onNodeDoubleTap = viewModel::onNodeDoubleTapped,
                            onEdgeTap = viewModel::onEdgeTapped,
                            onEmptyTap = viewModel::clearSelection,
                            onBeginNodeGesture = viewModel::beginNodeGesture,
                            onMoveNode = viewModel::moveNodeLive,
                            onResizeNode = viewModel::resizeNodeLive,
                            onCommitNodeGesture = viewModel::commitNodeGesture,
                            onPanAndZoom = viewModel::panAndZoomViewport,
                            onZoomIn = {
                                viewModel.stepZoom(
                                    factor = 1.2f,
                                    viewportWidth = canvasSize.width.toFloat(),
                                    viewportHeight = canvasSize.height.toFloat(),
                                )
                            },
                            onZoomOut = {
                                viewModel.stepZoom(
                                    factor = 0.83f,
                                    viewportWidth = canvasSize.width.toFloat(),
                                    viewportHeight = canvasSize.height.toFloat(),
                                )
                            },
                            onFitToScreen = {
                                viewModel.fitToScreen(
                                    viewportWidth = canvasSize.width.toFloat(),
                                    viewportHeight = canvasSize.height.toFloat(),
                                )
                            },
                        )

                        ConnectModeBanner(
                            visible = uiState.isArrowToolActive || uiState.pendingConnectFromNodeId != null,
                            hasSourceNode = uiState.pendingConnectFromNodeId != null,
                            onCancel = viewModel::cancelConnectMode,
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 12.dp),
                        )

                        SelectionContextualToolbar(
                            selectedNode = uiState.selectedNode,
                            selectedEdge = uiState.selectedEdge,
                            selectedEdgeSourceIsDecision = uiState.selectedEdgeSourceIsDecision,
                            onEditNodeText = viewModel::openNodeTextEditor,
                            onCycleAlign = viewModel::cycleNodeTextAlignment,
                            onStartConnect = viewModel::startConnectFromSelected,
                            onDuplicateNode = viewModel::duplicateSelectedNode,
                            onEditEdgeLabel = viewModel::openEdgeLabelEditor,
                            onQuickEdgeLabel = viewModel::updateEdgeLabel,
                            onFlipEdge = viewModel::flipEdgeDirection,
                            onDeleteSelected = viewModel::deleteSelected,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .then(if (!isCompact) Modifier.navigationBarsPadding() else Modifier)
                                .padding(bottom = 14.dp),
                        )
                    }
                }
            }
        }

        // Drag-and-drop ghost preview overlay
        draggingShape?.let { shape ->
            val extColors = LocalFlowchartColors.current
            Surface(
                modifier = Modifier.offset {
                    IntOffset(
                        x = (dragRootPosition.x - 64f).roundToInt(),
                        y = (dragRootPosition.y - 36f).roundToInt(),
                    )
                },
                shape = RoundedCornerShape(12.dp),
                color = extColors.chromeSurface.copy(alpha = 0.92f),
                border = BorderStroke(1.5.dp, extColors.selectionAccent),
                shadowElevation = 8.dp,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MiniShapeIcon(shapeType = shape, modifier = Modifier.size(28.dp))
                    Text(
                        text = shape.displayName,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            }
        }
    }

    // Dialogs & Sheets
    uiState.editingNodeId?.let { nodeId ->
        val node = uiState.diagram.nodes.firstOrNull { it.id == nodeId }
        if (node != null) {
            EditTextDialog(
                title = stringResource(R.string.edit_shape_text_title),
                initialText = node.text,
                placeholder = "Enter label",
                singleLine = false,
                onDismiss = viewModel::dismissNodeTextEditor,
                onConfirm = { newText -> viewModel.updateNodeText(nodeId, newText) },
            )
        }
    }

    uiState.editingEdgeId?.let { edgeId ->
        val edge = uiState.diagram.edges.firstOrNull { it.id == edgeId }
        if (edge != null) {
            EditTextDialog(
                title = stringResource(R.string.edit_edge_label_title),
                initialText = edge.label,
                placeholder = "Optional label (e.g. YES, NO)",
                quickSuggestions = listOf("YES", "NO"),
                singleLine = true,
                onDismiss = viewModel::dismissEdgeLabelEditor,
                onConfirm = { newLabel -> viewModel.updateEdgeLabel(edgeId, newLabel) },
            )
        }
    }

    if (uiState.showRenameDialog) {
        EditTextDialog(
            title = stringResource(R.string.rename_project_title),
            initialText = uiState.projectTitle,
            placeholder = "Flowchart name",
            singleLine = true,
            onDismiss = { viewModel.setRenameDialogVisible(false) },
            onConfirm = viewModel::renameActiveProject,
        )
    }

    if (uiState.showProjectsSheet) {
        ProjectsBottomSheet(
            projects = uiState.projects,
            activeProjectId = uiState.activeProjectId,
            onDismiss = { viewModel.setProjectsSheetVisible(false) },
            onSelectProject = viewModel::openProject,
            onCreateNew = viewModel::createNewProject,
            onRenameProject = viewModel::renameProject,
            onDuplicateProject = viewModel::duplicateProject,
            onDeleteProject = viewModel::deleteProject,
        )
    }

    if (uiState.showExportSheet) {
        ExportBottomSheet(
            projectTitle = uiState.projectTitle,
            isDarkMode = uiState.isDarkMode,
            onDismiss = { viewModel.setExportSheetVisible(false) },
            onSavePng = { lightPaper ->
                pendingLightPaperForExport = lightPaper
                viewModel.setExportSheetVisible(false)
                val filename = ExportEngine.sanitizeFilename(uiState.projectTitle) + ".png"
                savePngLauncher.launch(filename)
            },
            onSharePng = { lightPaper ->
                viewModel.setExportSheetVisible(false)
                scope.launch {
                    runCatching {
                        val uri = ExportEngine.createShareUriForPng(
                            context = context,
                            diagram = uiState.diagram,
                            title = uiState.projectTitle,
                            useLightPaper = lightPaper,
                        )
                        val intent = ExportEngine.buildShareIntent(uri, "image/png", uiState.projectTitle)
                        context.startActivity(Intent.createChooser(intent, "Share PNG"))
                    }.onFailure {
                        viewModel.notifyMessage("Could not prepare PNG share")
                    }
                }
            },
            onSavePdf = { lightPaper ->
                pendingLightPaperForExport = lightPaper
                viewModel.setExportSheetVisible(false)
                val filename = ExportEngine.sanitizeFilename(uiState.projectTitle) + ".pdf"
                savePdfLauncher.launch(filename)
            },
            onSharePdf = { lightPaper ->
                viewModel.setExportSheetVisible(false)
                scope.launch {
                    runCatching {
                        val uri = ExportEngine.createShareUriForPdf(
                            context = context,
                            diagram = uiState.diagram,
                            title = uiState.projectTitle,
                            useLightPaper = lightPaper,
                        )
                        val intent = ExportEngine.buildShareIntent(uri, "application/pdf", uiState.projectTitle)
                        context.startActivity(Intent.createChooser(intent, "Share PDF"))
                    }.onFailure {
                        viewModel.notifyMessage("Could not prepare PDF share")
                    }
                }
            },
        )
    }
}
