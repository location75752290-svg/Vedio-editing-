package com.example.domain.engine

import com.example.domain.model.BasicTimelineProject

/**
 * BasicEditHistoryManager manages non-destructive undo and redo stacks
 * for all Basic Editing operations.
 */
class BasicEditHistoryManager(maxHistorySize: Int = 30) {

    private val undoStack = ArrayDeque<BasicTimelineProject>()
    private val redoStack = ArrayDeque<BasicTimelineProject>()
    private val maxLimit = maxHistorySize

    fun recordState(project: BasicTimelineProject) {
        if (undoStack.isNotEmpty() && undoStack.last() == project) {
            return
        }
        if (undoStack.size >= maxLimit) {
            undoStack.removeFirst()
        }
        undoStack.addLast(project.copy())
        redoStack.clear()
    }

    fun canUndo(): Boolean = undoStack.size > 1

    fun canRedo(): Boolean = redoStack.isNotEmpty()

    fun undo(currentProject: BasicTimelineProject): BasicTimelineProject? {
        if (!canUndo()) return null
        val currentState = undoStack.removeLast()
        redoStack.addLast(currentState)
        return undoStack.lastOrNull()?.copy()
    }

    fun redo(currentProject: BasicTimelineProject): BasicTimelineProject? {
        if (!canRedo()) return null
        val nextState = redoStack.removeLast()
        undoStack.addLast(nextState.copy())
        return nextState.copy()
    }

    fun clear() {
        undoStack.clear()
        redoStack.clear()
    }
}
