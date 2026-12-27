package com.fieldpunch.app.data.markup

enum class MarkupHandle {
    BODY,
    START,
    END,
    LEFT,
    RIGHT,
    TOP,
    BOTTOM,
    TOP_LEFT,
    TOP_RIGHT,
    BOTTOM_LEFT,
    BOTTOM_RIGHT,
    DELETE,
}

enum class MarkupAction {
    NONE,
    SELECT,
    DESELECT,
    MOVE,
    RESIZE,
    DRAW,
    PLACE_SHAPE,
    PLACE_TEXT,
    EDIT_TEXT,
    ERASE,
    PAN,
    DELETE,
}

object MarkupTools {
    fun hasOptions(tool: MarkupTool): Boolean = tool != MarkupTool.PAN

    fun toggle(current: MarkupTool?, optionsOpen: Boolean, tapped: MarkupTool): Pair<MarkupTool, Boolean> {
        if (current == tapped && hasOptions(tapped)) return tapped to !optionsOpen
        return tapped to hasOptions(tapped)
    }
}

object MarkupInteraction {
    fun action(
        tool: MarkupTool?,
        hitId: String?,
        selectedId: String?,
        handle: MarkupHandle?,
        dragged: Boolean,
        editingText: Boolean = false,
    ): MarkupAction {
        if (tool == MarkupTool.ERASER) return MarkupAction.ERASE
        if (tool == MarkupTool.PAN) return if (dragged) MarkupAction.PAN else MarkupAction.NONE
        if (tool == MarkupTool.DRAW) return if (dragged) MarkupAction.DRAW else MarkupAction.NONE
        if (tool == MarkupTool.SHAPES) return if (dragged) MarkupAction.PLACE_SHAPE else MarkupAction.NONE
        if (tool == MarkupTool.TEXT && !editingText) {
            return if (!dragged) MarkupAction.PLACE_TEXT else MarkupAction.NONE
        }
        if (tool != MarkupTool.SELECT && !editingText) return MarkupAction.NONE
        if (handle == MarkupHandle.DELETE && !dragged) return MarkupAction.DELETE
        if (handle != null && handle != MarkupHandle.BODY && handle != MarkupHandle.DELETE) {
            return if (dragged) MarkupAction.RESIZE else MarkupAction.SELECT
        }
        return when {
            dragged && (hitId != null || selectedId != null && handle == MarkupHandle.BODY) -> MarkupAction.MOVE
            !dragged && hitId != null && hitId == selectedId -> MarkupAction.EDIT_TEXT
            hitId != null -> MarkupAction.SELECT
            else -> MarkupAction.DESELECT
        }
    }
}
