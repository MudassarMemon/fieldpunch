package com.fieldpunch.app.ui

import com.fieldpunch.app.data.model.PunchStatus

object PunchItemEditorActions {
    fun showSaveDraft(itemId: Long): Boolean = itemId == 0L

    fun statusForSave(itemId: Long, status: PunchStatus): PunchStatus =
        if (itemId == 0L && status == PunchStatus.DRAFT) PunchStatus.OPEN else status
}
