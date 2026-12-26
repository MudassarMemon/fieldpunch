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

    @Test
    fun removeDropsOnlyTheMatchingBatchPhoto() {
        val store = CaptureSessionStore()
        store.reset(projectId = 3)
        val first = SessionPhoto(
            id = "one",
            originalFile = File("a.jpg"),
            displayFile = File("a.jpg"),
            metadata = PhotoMetadata(1L),
        )
        val second = SessionPhoto(
            id = "two",
            originalFile = File("b.jpg"),
            displayFile = File("b.jpg"),
            metadata = PhotoMetadata(2L),
        )
        store.add(first)
        store.add(second)
        assertThat(store.remove("one")?.id).isEqualTo("one")
        assertThat(store.photos.map { it.id }).containsExactly("two")
        assertThat(store.remove("missing")).isNull()
    }
}
