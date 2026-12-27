package com.fieldpunch.app.data.markup

enum class MarkupGestureEnd { NONE, COMMIT, TRANSFORM }

class MarkupGestureTracker {
    var transforming: Boolean = false
        private set
    var drawing: Boolean = false
        private set

    fun onDown() {
        transforming = false
        drawing = true
    }

    fun onPointerCount(pressedCount: Int) {
        if (pressedCount >= 2) {
            transforming = true
            drawing = false
        }
    }

    fun onUp(): MarkupGestureEnd {
        val result = when {
            transforming -> MarkupGestureEnd.TRANSFORM
            drawing -> MarkupGestureEnd.COMMIT
            else -> MarkupGestureEnd.NONE
        }
        transforming = false
        drawing = false
        return result
    }

    companion object {
        fun shouldPanAndZoom(pressedCount: Int): Boolean = pressedCount >= 2

        fun shouldDiscardInProgressMark(secondFingerSeen: Boolean): Boolean = secondFingerSeen
    }
}
