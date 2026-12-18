package com.example.editor

import com.example.model.FlowchartDiagram
import com.example.model.FlowchartEdge
import com.example.model.FlowchartNode
import com.example.model.ShapeType
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

data class WorldPoint(val x: Float, val y: Float)

data class WorldBounds(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top
}

enum class ResizeHandle {
    TOP_LEFT,
    TOP_RIGHT,
    BOTTOM_LEFT,
    BOTTOM_RIGHT,
}

data class EdgeGeometry(
    val start: WorldPoint,
    val end: WorldPoint,
    val midpoint: WorldPoint,
)

object FlowchartGeometry {
    const val GRID_SIZE = 16f

    fun snapToGrid(value: Float, step: Float = GRID_SIZE): Float {
        return kotlin.math.round(value / step) * step
    }

    fun screenToWorld(
        screenX: Float,
        screenY: Float,
        panX: Float,
        panY: Float,
        zoom: Float,
    ): WorldPoint {
        return WorldPoint(
            x = (screenX - panX) / zoom,
            y = (screenY - panY) / zoom,
        )
    }

    fun worldToScreen(
        worldX: Float,
        worldY: Float,
        panX: Float,
        panY: Float,
        zoom: Float,
    ): WorldPoint {
        return WorldPoint(
            x = worldX * zoom + panX,
            y = worldY * zoom + panY,
        )
    }

    fun hitTestNode(diagram: FlowchartDiagram, worldX: Float, worldY: Float): FlowchartNode? {
        for (i in diagram.nodes.indices.reversed()) {
            val node = diagram.nodes[i]
            if (isPointInsideNode(node, worldX, worldY)) {
                return node
            }
        }
        return null
    }

    fun isPointInsideNode(node: FlowchartNode, px: Float, py: Float, padding: Float = 6f): Boolean {
        val left = node.x - padding
        val top = node.y - padding
        val right = node.x + node.width + padding
        val bottom = node.y + node.height + padding
        if (px < left || px > right || py < top || py > bottom) return false

        val cx = node.centerX
        val cy = node.centerY
        val rx = node.width / 2f + padding
        val ry = node.height / 2f + padding

        return when (node.shapeType) {
            ShapeType.RECTANGLE, ShapeType.PARALLELOGRAM -> true
            ShapeType.OVAL, ShapeType.CIRCLE -> {
                val nx = (px - cx) / rx
                val ny = (py - cy) / ry
                nx * nx + ny * ny <= 1.05f
            }
            ShapeType.DIAMOND -> {
                val nx = abs(px - cx) / rx
                val ny = abs(py - cy) / ry
                nx + ny <= 1.05f
            }
        }
    }

    fun hitTestResizeHandle(
        node: FlowchartNode,
        worldX: Float,
        worldY: Float,
        zoom: Float,
    ): ResizeHandle? {
        val threshold = 24f / zoom
        val corners = listOf(
            ResizeHandle.TOP_LEFT to WorldPoint(node.x, node.y),
            ResizeHandle.TOP_RIGHT to WorldPoint(node.x + node.width, node.y),
            ResizeHandle.BOTTOM_LEFT to WorldPoint(node.x, node.y + node.height),
            ResizeHandle.BOTTOM_RIGHT to WorldPoint(node.x + node.width, node.y + node.height),
        )
        for ((handle, pt) in corners) {
            if (hypot(worldX - pt.x, worldY - pt.y) <= threshold) {
                return handle
            }
        }
        return null
    }

    fun computeEdgeGeometry(
        source: FlowchartNode,
        target: FlowchartNode,
        hasReverseEdge: Boolean = false,
    ): EdgeGeometry {
        val sx = source.centerX
        val sy = source.centerY
        val tx = target.centerX
        val ty = target.centerY

        val dx = tx - sx
        val dy = ty - sy
        val dist = hypot(dx, dy).coerceAtLeast(1f)

        // Slight perpendicular offset when two nodes have bidirectional arrows
        val perpX = if (hasReverseEdge) (-dy / dist) * 14f else 0f
        val perpY = if (hasReverseEdge) (dx / dist) * 14f else 0f

        val start = boundaryIntersection(
            node = source,
            dirX = dx,
            dirY = dy,
        )
        val end = boundaryIntersection(
            node = target,
            dirX = -dx,
            dirY = -dy,
        )

        val shiftedStart = WorldPoint(start.x + perpX, start.y + perpY)
        val shiftedEnd = WorldPoint(end.x + perpX, end.y + perpY)
        val midpoint = WorldPoint(
            x = (shiftedStart.x + shiftedEnd.x) / 2f,
            y = (shiftedStart.y + shiftedEnd.y) / 2f,
        )
        return EdgeGeometry(start = shiftedStart, end = shiftedEnd, midpoint = midpoint)
    }

    fun boundaryIntersection(node: FlowchartNode, dirX: Float, dirY: Float): WorldPoint {
        val cx = node.centerX
        val cy = node.centerY
        val rx = (node.width / 2f).coerceAtLeast(1f)
        val ry = (node.height / 2f).coerceAtLeast(1f)

        if (abs(dirX) < 0.001f && abs(dirY) < 0.001f) {
            return WorldPoint(cx, cy + ry)
        }

        return when (node.shapeType) {
            ShapeType.RECTANGLE -> {
                val scale = 1f / max(abs(dirX) / rx, abs(dirY) / ry)
                WorldPoint(cx + dirX * scale, cy + dirY * scale)
            }
            ShapeType.PARALLELOGRAM -> {
                val skew = min(22f, node.width * 0.14f)
                val effectiveRx = (rx - skew * 0.35f).coerceAtLeast(10f)
                val scale = 1f / max(abs(dirX) / effectiveRx, abs(dirY) / ry)
                WorldPoint(cx + dirX * scale, cy + dirY * scale)
            }
            ShapeType.OVAL, ShapeType.CIRCLE -> {
                val denom = sqrt((dirX / rx) * (dirX / rx) + (dirY / ry) * (dirY / ry)).coerceAtLeast(0.001f)
                WorldPoint(cx + dirX / denom, cy + dirY / denom)
            }
            ShapeType.DIAMOND -> {
                val denom = (abs(dirX) / rx + abs(dirY) / ry).coerceAtLeast(0.001f)
                WorldPoint(cx + dirX / denom, cy + dirY / denom)
            }
        }
    }

    fun hitTestEdge(
        diagram: FlowchartDiagram,
        worldX: Float,
        worldY: Float,
        zoom: Float,
    ): FlowchartEdge? {
        val nodeMap = diagram.nodes.associateBy { it.id }
        val threshold = 22f / zoom
        var closestEdge: FlowchartEdge? = null
        var minDist = Float.MAX_VALUE

        for (edge in diagram.edges) {
            val source = nodeMap[edge.sourceNodeId] ?: continue
            val target = nodeMap[edge.targetNodeId] ?: continue
            val hasReverse = diagram.edges.any {
                it.sourceNodeId == edge.targetNodeId && it.targetNodeId == edge.sourceNodeId
            }
            val geom = computeEdgeGeometry(source, target, hasReverse)
            val dist = pointToSegmentDistance(
                px = worldX,
                py = worldY,
                x1 = geom.start.x,
                y1 = geom.start.y,
                x2 = geom.end.x,
                y2 = geom.end.y,
            )
            if (dist <= threshold && dist < minDist) {
                minDist = dist
                closestEdge = edge
            }
        }
        return closestEdge
    }

    fun pointToSegmentDistance(
        px: Float,
        py: Float,
        x1: Float,
        y1: Float,
        x2: Float,
        y2: Float,
    ): Float {
        val dx = x2 - x1
        val dy = y2 - y1
        val lengthSq = dx * dx + dy * dy
        if (lengthSq < 0.0001f) return hypot(px - x1, py - y1)
        val t = (((px - x1) * dx + (py - y1) * dy) / lengthSq).coerceIn(0f, 1f)
        val projX = x1 + t * dx
        val projY = y1 + t * dy
        return hypot(px - projX, py - projY)
    }

    fun computeDiagramBounds(diagram: FlowchartDiagram): WorldBounds? {
        if (diagram.nodes.isEmpty()) return null
        var minX = Float.MAX_VALUE
        var minY = Float.MAX_VALUE
        var maxX = -Float.MAX_VALUE
        var maxY = -Float.MAX_VALUE

        for (node in diagram.nodes) {
            minX = min(minX, node.x)
            minY = min(minY, node.y)
            maxX = max(maxX, node.x + node.width)
            maxY = max(maxY, node.y + node.height)
        }
        return WorldBounds(minX, minY, maxX, maxY)
    }

    fun computeArrowHeadPoints(start: WorldPoint, end: WorldPoint, arrowLength: Float = 15f): Pair<WorldPoint, WorldPoint> {
        val angle = atan2((end.y - start.y).toDouble(), (end.x - start.x).toDouble())
        val spread = PI / 7.0
        val p1 = WorldPoint(
            x = (end.x - arrowLength * cos(angle - spread)).toFloat(),
            y = (end.y - arrowLength * sin(angle - spread)).toFloat(),
        )
        val p2 = WorldPoint(
            x = (end.x - arrowLength * cos(angle + spread)).toFloat(),
            y = (end.y - arrowLength * sin(angle + spread)).toFloat(),
        )
        return p1 to p2
    }
}
