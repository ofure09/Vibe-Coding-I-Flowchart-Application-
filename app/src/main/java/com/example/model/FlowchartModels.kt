package com.example.model

import com.squareup.moshi.JsonClass
import java.util.UUID

enum class ShapeType(
    val displayName: String,
    val defaultLabel: String,
    val defaultWidth: Float,
    val defaultHeight: Float,
    val minWidth: Float,
    val minHeight: Float,
) {
    OVAL(
        displayName = "Start / End",
        defaultLabel = "Start",
        defaultWidth = 176f,
        defaultHeight = 76f,
        minWidth = 110f,
        minHeight = 56f,
    ),
    RECTANGLE(
        displayName = "Process",
        defaultLabel = "Process step",
        defaultWidth = 196f,
        defaultHeight = 88f,
        minWidth = 120f,
        minHeight = 60f,
    ),
    DIAMOND(
        displayName = "Decision",
        defaultLabel = "Condition?",
        defaultWidth = 196f,
        defaultHeight = 128f,
        minWidth = 128f,
        minHeight = 88f,
    ),
    PARALLELOGRAM(
        displayName = "Input / Output",
        defaultLabel = "Input / Output",
        defaultWidth = 204f,
        defaultHeight = 84f,
        minWidth = 128f,
        minHeight = 60f,
    ),
    CIRCLE(
        displayName = "Connector",
        defaultLabel = "A",
        defaultWidth = 84f,
        defaultHeight = 84f,
        minWidth = 60f,
        minHeight = 60f,
    ),
}

enum class NodeTextAlign {
    START,
    CENTER,
    END,
}

@JsonClass(generateAdapter = true)
data class FlowchartNode(
    val id: String = UUID.randomUUID().toString(),
    val shapeType: ShapeType,
    val x: Float,
    val y: Float,
    val width: Float = shapeType.defaultWidth,
    val height: Float = shapeType.defaultHeight,
    val text: String = shapeType.defaultLabel,
    val textAlign: NodeTextAlign = NodeTextAlign.CENTER,
) {
    val centerX: Float get() = x + width / 2f
    val centerY: Float get() = y + height / 2f
}

@JsonClass(generateAdapter = true)
data class FlowchartEdge(
    val id: String = UUID.randomUUID().toString(),
    val sourceNodeId: String,
    val targetNodeId: String,
    val label: String = "",
)

@JsonClass(generateAdapter = true)
data class FlowchartDiagram(
    val nodes: List<FlowchartNode> = emptyList(),
    val edges: List<FlowchartEdge> = emptyList(),
    val panX: Float = 0f,
    val panY: Float = 0f,
    val zoom: Float = 1f,
)

data class FlowchartProject(
    val id: String,
    val title: String,
    val diagram: FlowchartDiagram,
    val createdAt: Long,
    val updatedAt: Long,
)

object StarterDiagrams {
    fun createSampleExamCheckDiagram(): FlowchartDiagram {
        val start = FlowchartNode(
            id = "n_start",
            shapeType = ShapeType.OVAL,
            x = 240f,
            y = 40f,
            width = 168f,
            height = 72f,
            text = "Start",
        )
        val input = FlowchartNode(
            id = "n_input",
            shapeType = ShapeType.PARALLELOGRAM,
            x = 224f,
            y = 160f,
            width = 200f,
            height = 80f,
            text = "Enter score",
        )
        val decision = FlowchartNode(
            id = "n_decision",
            shapeType = ShapeType.DIAMOND,
            x = 224f,
            y = 290f,
            width = 200f,
            height = 128f,
            text = "Score >= 50?",
        )
        val passProcess = FlowchartNode(
            id = "n_pass",
            shapeType = ShapeType.RECTANGLE,
            x = 40f,
            y = 472f,
            width = 176f,
            height = 84f,
            text = "Show Pass",
        )
        val retryProcess = FlowchartNode(
            id = "n_retry",
            shapeType = ShapeType.RECTANGLE,
            x = 432f,
            y = 472f,
            width = 176f,
            height = 84f,
            text = "Review & Retry",
        )
        val connector = FlowchartNode(
            id = "n_conn",
            shapeType = ShapeType.CIRCLE,
            x = 284f,
            y = 608f,
            width = 80f,
            height = 80f,
            text = "A",
        )
        val end = FlowchartNode(
            id = "n_end",
            shapeType = ShapeType.OVAL,
            x = 240f,
            y = 736f,
            width = 168f,
            height = 72f,
            text = "End",
        )

        val edges = listOf(
            FlowchartEdge(id = "e1", sourceNodeId = start.id, targetNodeId = input.id),
            FlowchartEdge(id = "e2", sourceNodeId = input.id, targetNodeId = decision.id),
            FlowchartEdge(id = "e3", sourceNodeId = decision.id, targetNodeId = passProcess.id, label = "YES"),
            FlowchartEdge(id = "e4", sourceNodeId = decision.id, targetNodeId = retryProcess.id, label = "NO"),
            FlowchartEdge(id = "e5", sourceNodeId = passProcess.id, targetNodeId = connector.id),
            FlowchartEdge(id = "e6", sourceNodeId = retryProcess.id, targetNodeId = connector.id),
            FlowchartEdge(id = "e7", sourceNodeId = connector.id, targetNodeId = end.id),
        )

        return FlowchartDiagram(
            nodes = listOf(start, input, decision, passProcess, retryProcess, connector, end),
            edges = edges,
        )
    }

    fun createBlankDiagram(): FlowchartDiagram = FlowchartDiagram()
}
