package com.fieldpunch.app.data.markup

class MarkupHistory(initial: List<MarkupAnnotation> = emptyList()) {
    private val undoStack = ArrayDeque<List<MarkupAnnotation>>()
    private val redoStack = ArrayDeque<List<MarkupAnnotation>>()

    var current: List<MarkupAnnotation> = initial
        private set

    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()

    fun commit(next: List<MarkupAnnotation>) {
        if (next == current) return
        undoStack.addLast(current)
        current = next
        redoStack.clear()
    }

    fun undo(): List<MarkupAnnotation>? {
        val previous = undoStack.removeLastOrNull() ?: return null
        redoStack.addLast(current)
        current = previous
        return current
    }

    fun redo(): List<MarkupAnnotation>? {
        val next = redoStack.removeLastOrNull() ?: return null
        undoStack.addLast(current)
        current = next
        return current
    }

    fun clearAll() {
        commit(emptyList())
    }

    fun reset(annotations: List<MarkupAnnotation>) {
        undoStack.clear()
        redoStack.clear()
        current = annotations
    }
}
