package com.example.editor

import com.example.model.FlowchartDiagram

class HistoryManager(private val maxHistory: Int = 60) {
    private val undoStack = ArrayDeque<FlowchartDiagram>()
    private val redoStack = ArrayDeque<FlowchartDiagram>()

    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()

    fun recordState(previousDiagram: FlowchartDiagram) {
        if (undoStack.lastOrNull() == previousDiagram) return
        undoStack.addLast(previousDiagram)
        if (undoStack.size > maxHistory) {
            undoStack.removeFirst()
        }
        redoStack.clear()
    }

    fun undo(currentDiagram: FlowchartDiagram): FlowchartDiagram? {
        if (undoStack.isEmpty()) return null
        val previous = undoStack.removeLast()
        redoStack.addLast(currentDiagram)
        return previous
    }

    fun redo(currentDiagram: FlowchartDiagram): FlowchartDiagram? {
        if (redoStack.isEmpty()) return null
        val next = redoStack.removeLast()
        undoStack.addLast(currentDiagram)
        return next
    }

    fun clear() {
        undoStack.clear()
        redoStack.clear()
    }
}
