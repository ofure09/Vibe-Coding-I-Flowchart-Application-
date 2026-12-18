package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.FitScreen
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.editor.FlowchartGeometry
import com.example.editor.ResizeHandle
import com.example.model.FlowchartDiagram
import com.example.model.FlowchartEdge
import com.example.model.FlowchartNode
import com.example.model.NodeTextAlign
import com.example.model.ShapeType
import com.example.ui.theme.FlowchartExtendedColors
import com.example.ui.theme.LocalFlowchartColors
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.roundToInt

private enum class ActiveDragMode {
    NONE,
    PAN_ZOOM,
    MOVE_NODE,
    RESIZE_NODE,
}

@Composable
fun FlowchartCanvas(
    diagram: FlowchartDiagram,
    selectedNodeId: String?,
    selectedEdgeId: String?,
    pendingConnectFromNodeId: String?,
    onCanvasSizeChanged: (IntSize) -> Unit,
    onNodeTap: (String) -> Unit,
    onNodeDoubleTap: (String) -> Unit,
    onEdgeTap: (String) -> Unit,
    onEmptyTap: () -> Unit,
    onBeginNodeGesture: () -> Unit,
    onMoveNode: (nodeId: String, dx: Float, dy: Float) -> Unit,
    onResizeNode: (nodeId: String, handle: ResizeHandle, dx: Float, dy: Float) -> Unit,
    onCommitNodeGesture: (nodeId: String?) -> Unit,
    onPanAndZoom: (panDx: Float, panDy: Float, zoomFactor: Float, cx: Float, cy: Float) -> Unit,
    onZoomIn: () -> Unit,
    onZoomOut: () -> Unit,
    onFitToScreen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extColors = LocalFlowchartColors.current
    val textMeasurer = rememberTextMeasurer()

    val currentDiagram by rememberUpdatedState(diagram)
    val currentSelectedNodeId by rememberUpdatedState(selectedNodeId)

    val labelTextStyle = MaterialTheme.typography.bodyMedium.copy(
        color = extColors.inkPrimary,
        fontWeight = FontWeight.Medium,
    )
    val edgeLabelStyle = MaterialTheme.typography.labelSmall.copy(
        color = extColors.inkPrimary,
        fontWeight = FontWeight.SemiBold,
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(extColors.canvasBackground)
            .onSizeChanged(onCanvasSizeChanged)
            .testTag("flowchart_canvas"),
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = { tapOffset ->
                            val d = currentDiagram
                            val world = FlowchartGeometry.screenToWorld(
                                screenX = tapOffset.x,
                                screenY = tapOffset.y,
                                panX = d.panX,
                                panY = d.panY,
                                zoom = d.zoom,
                            )
                            val hitNode = FlowchartGeometry.hitTestNode(d, world.x, world.y)
                            if (hitNode != null) {
                                onNodeTap(hitNode.id)
                                return@detectTapGestures
                            }
                            val hitEdge = FlowchartGeometry.hitTestEdge(d, world.x, world.y, d.zoom)
                            if (hitEdge != null) {
                                onEdgeTap(hitEdge.id)
                                return@detectTapGestures
                            }
                            onEmptyTap()
                        },
                        onDoubleTap = { tapOffset ->
                            val d = currentDiagram
                            val world = FlowchartGeometry.screenToWorld(
                                screenX = tapOffset.x,
                                screenY = tapOffset.y,
                                panX = d.panX,
                                panY = d.panY,
                                zoom = d.zoom,
                            )
                            val hitNode = FlowchartGeometry.hitTestNode(d, world.x, world.y)
                            if (hitNode != null) {
                                onNodeDoubleTap(hitNode.id)
                            }
                        },
                    )
                }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val firstDown = awaitFirstDown(requireUnconsumed = false)
                        val dStart = currentDiagram
                        val startWorld = FlowchartGeometry.screenToWorld(
                            screenX = firstDown.position.x,
                            screenY = firstDown.position.y,
                            panX = dStart.panX,
                            panY = dStart.panY,
                            zoom = dStart.zoom,
                        )

                        var dragMode = ActiveDragMode.NONE
                        var activeNodeId: String? = null
                        var activeHandle: ResizeHandle? = null
                        var gestureCommitted = false

                        val selectedNode = currentSelectedNodeId?.let { id ->
                            dStart.nodes.firstOrNull { it.id == id }
                        }
                        val hitHandle = selectedNode?.let {
                            FlowchartGeometry.hitTestResizeHandle(it, startWorld.x, startWorld.y, dStart.zoom)
                        }
                        if (hitHandle != null && selectedNode != null) {
                            dragMode = ActiveDragMode.RESIZE_NODE
                            activeNodeId = selectedNode.id
                            activeHandle = hitHandle
                        } else {
                            val hitNode = FlowchartGeometry.hitTestNode(dStart, startWorld.x, startWorld.y)
                            if (hitNode != null) {
                                dragMode = ActiveDragMode.MOVE_NODE
                                activeNodeId = hitNode.id
                            } else {
                                dragMode = ActiveDragMode.PAN_ZOOM
                            }
                        }

                        var totalSingleFingerMove = 0f

                        do {
                            val event = awaitPointerEvent()
                            val pressedCount = event.changes.count { it.pressed }

                            if (pressedCount >= 2) {
                                // Switch seamlessly to pan/zoom when a second finger touches
                                if (gestureCommitted) {
                                    onCommitNodeGesture(activeNodeId)
                                    gestureCommitted = false
                                }
                                dragMode = ActiveDragMode.PAN_ZOOM
                                val zoomChange = event.calculateZoom()
                                val panChange = event.calculatePan()
                                val centroid = event.calculateCentroid(useCurrent = true)
                                if (zoomChange != 1f || panChange != Offset.Zero) {
                                    onPanAndZoom(
                                        panChange.x,
                                        panChange.y,
                                        zoomChange,
                                        centroid.x,
                                        centroid.y,
                                    )
                                    event.changes.forEach { if (it.positionChanged()) it.consume() }
                                }
                            } else if (pressedCount == 1) {
                                val change = event.changes.firstOrNull { it.pressed } ?: break
                                val delta = change.position - change.previousPosition
                                totalSingleFingerMove += delta.getDistance()

                                if (totalSingleFingerMove > 4f && delta != Offset.Zero) {
                                    val zoomNow = currentDiagram.zoom.coerceAtLeast(0.25f)
                                    when (dragMode) {
                                        ActiveDragMode.RESIZE_NODE -> {
                                            val nid = activeNodeId
                                            val handle = activeHandle
                                            if (nid != null && handle != null) {
                                                if (!gestureCommitted) {
                                                    onBeginNodeGesture()
                                                    gestureCommitted = true
                                                }
                                                onResizeNode(nid, handle, delta.x / zoomNow, delta.y / zoomNow)
                                                change.consume()
                                            }
                                        }
                                        ActiveDragMode.MOVE_NODE -> {
                                            val nid = activeNodeId
                                            if (nid != null) {
                                                if (!gestureCommitted) {
                                                    onBeginNodeGesture()
                                                    onNodeTap(nid)
                                                    gestureCommitted = true
                                                }
                                                onMoveNode(nid, delta.x / zoomNow, delta.y / zoomNow)
                                                change.consume()
                                            }
                                        }
                                        ActiveDragMode.PAN_ZOOM -> {
                                            onPanAndZoom(delta.x, delta.y, 1f, change.position.x, change.position.y)
                                            change.consume()
                                        }
                                        ActiveDragMode.NONE -> Unit
                                    }
                                }
                            }
                        } while (event.changes.any { it.pressed })

                        if (gestureCommitted) {
                            onCommitNodeGesture(activeNodeId)
                        }
                    }
                },
        ) {
            drawDotGrid(
                panX = diagram.panX,
                panY = diagram.panY,
                zoom = diagram.zoom,
                dotColor = extColors.dotGrid,
            )

            val nodeMap = diagram.nodes.associateBy { it.id }

            // Draw edges below nodes
            diagram.edges.forEach { edge ->
                val source = nodeMap[edge.sourceNodeId] ?: return@forEach
                val target = nodeMap[edge.targetNodeId] ?: return@forEach
                val hasReverse = diagram.edges.any {
                    it.sourceNodeId == edge.targetNodeId && it.targetNodeId == edge.sourceNodeId
                }
                drawFlowchartEdge(
                    edge = edge,
                    source = source,
                    target = target,
                    hasReverse = hasReverse,
                    isSelected = edge.id == selectedEdgeId,
                    panX = diagram.panX,
                    panY = diagram.panY,
                    zoom = diagram.zoom,
                    extColors = extColors,
                    textMeasurer = textMeasurer,
                    edgeLabelStyle = edgeLabelStyle,
                )
            }

            // Draw nodes
            diagram.nodes.forEach { node ->
                drawFlowchartNode(
                    node = node,
                    isSelected = node.id == selectedNodeId,
                    isPendingConnectSource = node.id == pendingConnectFromNodeId,
                    panX = diagram.panX,
                    panY = diagram.panY,
                    zoom = diagram.zoom,
                    extColors = extColors,
                    textMeasurer = textMeasurer,
                    baseTextStyle = labelTextStyle,
                )
            }
        }

        // Empty canvas helper prompt
        if (diagram.nodes.isEmpty()) {
            Surface(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp),
                shape = RoundedCornerShape(16.dp),
                color = extColors.chromeSurface.copy(alpha = 0.94f),
                tonalElevation = 2.dp,
            ) {
                Text(
                    text = stringResource(R.string.empty_canvas_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = extColors.inkSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .border(1.dp, extColors.chromeBorder, RoundedCornerShape(16.dp))
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                )
            }
        }

        // Zoom & Fit Controls Pill (top-end of workspace)
        ZoomControlsPill(
            zoomPercent = (diagram.zoom * 100f).roundToInt(),
            onZoomOut = onZoomOut,
            onZoomIn = onZoomIn,
            onFitToScreen = onFitToScreen,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(12.dp),
        )
    }
}

@Composable
private fun ZoomControlsPill(
    zoomPercent: Int,
    onZoomOut: () -> Unit,
    onZoomIn: () -> Unit,
    onFitToScreen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extColors = LocalFlowchartColors.current
    Surface(
        modifier = modifier
            .border(1.dp, extColors.chromeBorder, RoundedCornerShape(14.dp)),
        shape = RoundedCornerShape(14.dp),
        color = extColors.chromeSurface.copy(alpha = 0.95f),
        shadowElevation = 2.dp,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier.padding(horizontal = 4.dp),
        ) {
            IconButton(
                onClick = onZoomOut,
                modifier = Modifier.testTag("zoom_out_button"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Remove,
                    contentDescription = stringResource(R.string.action_zoom_out),
                    tint = extColors.inkPrimary,
                    modifier = Modifier.size(18.dp),
                )
            }
            Text(
                text = "$zoomPercent%",
                style = MaterialTheme.typography.labelSmall,
                color = extColors.inkSecondary,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            IconButton(
                onClick = onZoomIn,
                modifier = Modifier.testTag("zoom_in_button"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Add,
                    contentDescription = stringResource(R.string.action_zoom_in),
                    tint = extColors.inkPrimary,
                    modifier = Modifier.size(18.dp),
                )
            }
            IconButton(
                onClick = onFitToScreen,
                modifier = Modifier.testTag("fit_screen_button"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.FitScreen,
                    contentDescription = stringResource(R.string.action_fit_view),
                    tint = extColors.selectionAccent,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

private fun DrawScope.drawDotGrid(
    panX: Float,
    panY: Float,
    zoom: Float,
    dotColor: Color,
) {
    val worldStep = 32f
    val screenStep = worldStep * zoom
    if (screenStep < 10f) return

    val startWorldX = floor((-panX / zoom) / worldStep) * worldStep
    val endWorldX = ceil(((size.width - panX) / zoom) / worldStep) * worldStep
    val startWorldY = floor((-panY / zoom) / worldStep) * worldStep
    val endWorldY = ceil(((size.height - panY) / zoom) / worldStep) * worldStep

    val radius = (1.5f * zoom).coerceIn(1.1f, 2.4f)
    var wx = startWorldX
    while (wx <= endWorldX) {
        val sx = wx * zoom + panX
        var wy = startWorldY
        while (wy <= endWorldY) {
            val sy = wy * zoom + panY
            drawCircle(
                color = dotColor,
                radius = radius,
                center = Offset(sx, sy),
            )
            wy += worldStep
        }
        wx += worldStep
    }
}

private fun DrawScope.drawFlowchartEdge(
    edge: FlowchartEdge,
    source: FlowchartNode,
    target: FlowchartNode,
    hasReverse: Boolean,
    isSelected: Boolean,
    panX: Float,
    panY: Float,
    zoom: Float,
    extColors: FlowchartExtendedColors,
    textMeasurer: TextMeasurer,
    edgeLabelStyle: TextStyle,
) {
    val geom = FlowchartGeometry.computeEdgeGeometry(source, target, hasReverse)
    val startScreen = FlowchartGeometry.worldToScreen(geom.start.x, geom.start.y, panX, panY, zoom)
    val endScreen = FlowchartGeometry.worldToScreen(geom.end.x, geom.end.y, panX, panY, zoom)

    val strokeColor = if (isSelected) extColors.selectionAccent else extColors.connectorStroke
    val strokeWidth = (if (isSelected) 3.2f else 2.2f) * zoom.coerceIn(0.6f, 1.4f)

    drawLine(
        color = strokeColor,
        start = Offset(startScreen.x, startScreen.y),
        end = Offset(endScreen.x, endScreen.y),
        strokeWidth = strokeWidth,
        cap = StrokeCap.Round,
    )

    // Arrowhead
    val (p1, p2) = FlowchartGeometry.computeArrowHeadPoints(
        start = geom.start,
        end = geom.end,
        arrowLength = 15f,
    )
    val p1Screen = FlowchartGeometry.worldToScreen(p1.x, p1.y, panX, panY, zoom)
    val p2Screen = FlowchartGeometry.worldToScreen(p2.x, p2.y, panX, panY, zoom)

    val arrowPath = Path().apply {
        moveTo(endScreen.x, endScreen.y)
        lineTo(p1Screen.x, p1Screen.y)
        lineTo(p2Screen.x, p2Screen.y)
        close()
    }
    drawPath(path = arrowPath, color = strokeColor)

    // Optional label pill (e.g., YES / NO)
    if (edge.label.isNotBlank()) {
        val midScreen = FlowchartGeometry.worldToScreen(geom.midpoint.x, geom.midpoint.y, panX, panY, zoom)
        val scaledStyle = edgeLabelStyle.copy(
            fontSize = (11f * zoom).coerceIn(8f, 16f).sp,
            color = if (isSelected) extColors.selectionAccent else extColors.inkPrimary,
        )
        val measured = textMeasurer.measure(
            text = edge.label,
            style = scaledStyle,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        val padH = 8f * zoom
        val padV = 4f * zoom
        val boxW = measured.size.width + padH * 2f
        val boxH = measured.size.height + padV * 2f
        val topLeft = Offset(midScreen.x - boxW / 2f, midScreen.y - boxH / 2f)

        drawRoundRect(
            color = extColors.edgeLabelBackground,
            topLeft = topLeft,
            size = Size(boxW, boxH),
            cornerRadius = CornerRadius(8f * zoom, 8f * zoom),
        )
        drawRoundRect(
            color = if (isSelected) extColors.selectionAccent else extColors.chromeBorder,
            topLeft = topLeft,
            size = Size(boxW, boxH),
            cornerRadius = CornerRadius(8f * zoom, 8f * zoom),
            style = Stroke(width = 1.5f * zoom.coerceIn(0.7f, 1.3f)),
        )
        drawText(
            textLayoutResult = measured,
            topLeft = Offset(
                x = topLeft.x + padH,
                y = topLeft.y + padV,
            ),
        )
    }
}

private fun DrawScope.drawFlowchartNode(
    node: FlowchartNode,
    isSelected: Boolean,
    isPendingConnectSource: Boolean,
    panX: Float,
    panY: Float,
    zoom: Float,
    extColors: FlowchartExtendedColors,
    textMeasurer: TextMeasurer,
    baseTextStyle: TextStyle,
) {
    val left = node.x * zoom + panX
    val top = node.y * zoom + panY
    val width = node.width * zoom
    val height = node.height * zoom

    val shapeColors = extColors.colorsForShape(node.shapeType)
    val borderColor = when {
        isPendingConnectSource || isSelected -> extColors.selectionAccent
        else -> shapeColors.border
    }
    val strokeWidth = (if (isSelected || isPendingConnectSource) 3f else 2f) * zoom.coerceIn(0.6f, 1.4f)

    when (node.shapeType) {
        ShapeType.OVAL -> {
            val radius = height / 2f
            drawRoundRect(
                color = shapeColors.fill,
                topLeft = Offset(left, top),
                size = Size(width, height),
                cornerRadius = CornerRadius(radius, radius),
            )
            drawRoundRect(
                color = borderColor,
                topLeft = Offset(left, top),
                size = Size(width, height),
                cornerRadius = CornerRadius(radius, radius),
                style = Stroke(width = strokeWidth),
            )
        }
        ShapeType.RECTANGLE -> {
            val radius = 12f * zoom
            drawRoundRect(
                color = shapeColors.fill,
                topLeft = Offset(left, top),
                size = Size(width, height),
                cornerRadius = CornerRadius(radius, radius),
            )
            drawRoundRect(
                color = borderColor,
                topLeft = Offset(left, top),
                size = Size(width, height),
                cornerRadius = CornerRadius(radius, radius),
                style = Stroke(width = strokeWidth),
            )
        }
        ShapeType.DIAMOND -> {
            val path = Path().apply {
                moveTo(left + width / 2f, top)
                lineTo(left + width, top + height / 2f)
                lineTo(left + width / 2f, top + height)
                lineTo(left, top + height / 2f)
                close()
            }
            drawPath(path = path, color = shapeColors.fill)
            drawPath(
                path = path,
                color = borderColor,
                style = Stroke(width = strokeWidth, join = StrokeJoin.Round),
            )
        }
        ShapeType.PARALLELOGRAM -> {
            val skew = min(22f * zoom, width * 0.14f)
            val path = Path().apply {
                moveTo(left + skew, top)
                lineTo(left + width, top)
                lineTo(left + width - skew, top + height)
                lineTo(left, top + height)
                close()
            }
            drawPath(path = path, color = shapeColors.fill)
            drawPath(
                path = path,
                color = borderColor,
                style = Stroke(width = strokeWidth, join = StrokeJoin.Round),
            )
        }
        ShapeType.CIRCLE -> {
            val r = min(width, height) / 2f
            val center = Offset(left + width / 2f, top + height / 2f)
            drawCircle(color = shapeColors.fill, radius = r, center = center)
            drawCircle(
                color = borderColor,
                radius = r,
                center = center,
                style = Stroke(width = strokeWidth),
            )
        }
    }

    // Node text
    if (node.text.isNotBlank()) {
        val align = when (node.textAlign) {
            NodeTextAlign.START -> TextAlign.Start
            NodeTextAlign.CENTER -> TextAlign.Center
            NodeTextAlign.END -> TextAlign.End
        }
        val horizInset = when (node.shapeType) {
            ShapeType.DIAMOND -> width * 0.24f
            ShapeType.PARALLELOGRAM -> width * 0.18f
            ShapeType.CIRCLE -> width * 0.14f
            else -> 14f * zoom
        }
        val availTextWidth = (width - horizInset * 2f).coerceAtLeast(24f).roundToInt()
        val availTextHeight = (height - 12f * zoom).coerceAtLeast(18f).roundToInt()
        val scaledFontSize = (14f * zoom).coerceIn(9f, 22f).sp
        val measured = textMeasurer.measure(
            text = node.text,
            style = baseTextStyle.copy(
                fontSize = scaledFontSize,
                lineHeight = (18f * zoom).coerceIn(11f, 28f).sp,
                textAlign = align,
            ),
            constraints = Constraints(
                minWidth = availTextWidth,
                maxWidth = availTextWidth,
                maxHeight = availTextHeight,
            ),
            overflow = TextOverflow.Ellipsis,
        )
        val textX = left + horizInset
        val textY = top + (height - measured.size.height) / 2f
        drawText(
            textLayoutResult = measured,
            topLeft = Offset(textX, textY),
        )
    }

    // Selection bounding box & corner resize handles
    if (isSelected) {
        val boxPad = 6f * zoom
        val selLeft = left - boxPad
        val selTop = top - boxPad
        val selWidth = width + boxPad * 2f
        val selHeight = height + boxPad * 2f

        drawRect(
            color = extColors.selectionAccent.copy(alpha = 0.7f),
            topLeft = Offset(selLeft, selTop),
            size = Size(selWidth, selHeight),
            style = Stroke(
                width = 1.5f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f),
            ),
        )

        val handleRadius = 7.dp.toPx() * 0.65f
        val corners = listOf(
            Offset(left, top),
            Offset(left + width, top),
            Offset(left, top + height),
            Offset(left + width, top + height),
        )
        corners.forEach { corner ->
            drawCircle(
                color = extColors.chromeSurface,
                radius = handleRadius,
                center = corner,
            )
            drawCircle(
                color = extColors.selectionAccent,
                radius = handleRadius,
                center = corner,
                style = Stroke(width = 2.2.dp.toPx()),
            )
        }
    }
}
