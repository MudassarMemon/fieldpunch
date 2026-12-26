package com.fieldpunch.app.ui

import com.fieldpunch.app.data.model.PunchStatus
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class PunchItemEditorActionsTest {
    @Test
    fun saveDraftIsShownOnlyWhileCreatingANewItem() {
        assertThat(PunchItemEditorActions.showSaveDraft(0L)).isTrue()
        assertThat(PunchItemEditorActions.showSaveDraft(12L)).isFalse()
    }

    @Test
    fun saveKeepsExistingDraftStatusAndPublishesNewDrafts() {
        assertThat(PunchItemEditorActions.statusForSave(0L, PunchStatus.DRAFT)).isEqualTo(PunchStatus.OPEN)
        assertThat(PunchItemEditorActions.statusForSave(12L, PunchStatus.DRAFT)).isEqualTo(PunchStatus.DRAFT)
        assertThat(PunchItemEditorActions.statusForSave(12L, PunchStatus.OPEN)).isEqualTo(PunchStatus.OPEN)
    }
}
