package com.example

import com.example.data.FlowchartJsonSerializer
import com.example.editor.FlowchartGeometry
import com.example.editor.HistoryManager
import com.example.editor.ResizeHandle
import com.example.model.FlowchartDiagram
import com.example.model.FlowchartEdge
import com.example.model.FlowchartNode
import com.example.model.NodeTextAlign
import com.example.model.ShapeType
import com.example.model.StarterDiagrams
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FlowchartEditorUnitTest {

    @Test
    fun diamondBoundaryAndHitTestWorkAccurately() {
        val diamond = FlowchartNode(
            id = "d1",
            shapeType = ShapeType.DIAMOND,
            x = 100f,
            y = 100f,
            width = 200f,
            height = 120f,
            text = "Valid?",
        )
        val diagram = FlowchartDiagram(nodes = listOf(diamond))

        // Center hits diamond
        assertEquals("d1", FlowchartGeometry.hitTestNode(diagram, 200f, 160f)?.id)
        // Far bounding-box corner misses diamond
        assertNull(FlowchartGeometry.hitTestNode(diagram, 102f, 102f))

        // Bottom vertex boundary intersection
        val bottomAnchor = FlowchartGeometry.boundaryIntersection(diamond, 0f, 100f)
        assertEquals(200f, bottomAnchor.x, 0.5f)
        assertEquals(220f, bottomAnchor.y, 0.5f)

        // Resize handle hit test
        assertEquals(
            ResizeHandle.BOTTOM_RIGHT,
            FlowchartGeometry.hitTestResizeHandle(diamond, 298f, 218f, 1f),
        )
    }

    @Test
    fun edgeHitTestFindsConnectorNearSegment() {
        val n1 = FlowchartNode(id = "n1", shapeType = ShapeType.OVAL, x = 0f, y = 0f, width = 100f, height = 60f)
        val n2 = FlowchartNode(id = "n2", shapeType = ShapeType.RECTANGLE, x = 0f, y = 200f, width = 100f, height = 60f)
        val edge = FlowchartEdge(id = "e1", sourceNodeId = "n1", targetNodeId = "n2", label = "YES")
        val diagram = FlowchartDiagram(nodes = listOf(n1, n2), edges = listOf(edge))

        assertEquals("e1", FlowchartGeometry.hitTestEdge(diagram, 52f, 130f, 1f)?.id)
        assertNull(FlowchartGeometry.hitTestEdge(diagram, 200f, 130f, 1f))
    }

    @Test
    fun historyManagerUndoesAndRedoesAndClearsRedoOnNewEdit() {
        val history = HistoryManager()
        val s0 = FlowchartDiagram()
        val s1 = FlowchartDiagram(nodes = listOf(FlowchartNode(id = "1", shapeType = ShapeType.OVAL, x = 0f, y = 0f)))
        val s2 = FlowchartDiagram(nodes = listOf(FlowchartNode(id = "1", shapeType = ShapeType.OVAL, x = 32f, y = 32f)))

        history.recordState(s0)
        history.recordState(s1)
        assertTrue(history.canUndo)
        assertFalse(history.canRedo)

        val undone = history.undo(s2)
        assertEquals(s1, undone)
        assertTrue(history.canRedo)

        val redone = history.redo(s1)
        assertEquals(s2, redone)

        // Recording a new state clears redo
        val undoneAgain = history.undo(s2)!!
        history.recordState(undoneAgain)
        assertFalse(history.canRedo)
    }

    @Test
    fun moshiSerializerRoundTripsStarterDiagram() {
        val serializer = FlowchartJsonSerializer()
        val starter = StarterDiagrams.createSampleExamCheckDiagram().copy(
            panX = 42.5f,
            panY = -18f,
            zoom = 1.25f,
            nodes = StarterDiagrams.createSampleExamCheckDiagram().nodes.mapIndexed { idx, node ->
                if (idx == 1) node.copy(textAlign = NodeTextAlign.START) else node
            },
        )
        val json = serializer.toJson(starter)
        val restored = serializer.fromJson(json)

        assertNotNull(restored)
        assertEquals(starter.nodes.size, restored.nodes.size)
        assertEquals(starter.edges.size, restored.edges.size)
        assertEquals(NodeTextAlign.START, restored.nodes[1].textAlign)
        assertEquals("YES", restored.edges[2].label)
        assertEquals(1.25f, restored.zoom, 0.001f)
    }
}
