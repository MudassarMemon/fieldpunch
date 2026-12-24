package com.fieldpunch.app.data.capture

import com.fieldpunch.app.data.model.PhotoMetadata
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.io.File

class CaptureSessionStoreTest {
    @Test
    fun beginNewPunchSessionClearsPhotosAndDirtyDetails() {
        val store = CaptureSessionStore()
        store.reset(projectId = 7)
        store.add(
            SessionPhoto(
                originalFile = File("a.jpg"),
                displayFile = File("a.jpg"),
                metadata = PhotoMetadata(1L),
            ),
        )
        store.dirtyDetails = true
        store.attachToItemId = 99L
        assertThat(store.hasUnsavedCreation()).isTrue()

        store.beginNewPunchSession(7)
        assertThat(store.photos).isEmpty()
        assertThat(store.dirtyDetails).isFalse()
        assertThat(store.attachToItemId).isNull()
        assertThat(store.projectId).isEqualTo(7)
        assertThat(store.hasUnsavedCreation()).isFalse()
    }
}
