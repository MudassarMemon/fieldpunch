package com.fieldpunch.app.ui

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class PunchItemEditorActionsTest {
    @Test
    fun saveDraftIsShownOnlyWhileCreatingANewItem() {
        assertThat(PunchItemEditorActions.showSaveDraft(0L)).isTrue()
        assertThat(PunchItemEditorActions.showSaveDraft(12L)).isFalse()
    }
}
