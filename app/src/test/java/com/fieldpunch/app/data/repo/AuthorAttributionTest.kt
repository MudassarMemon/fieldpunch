package com.fieldpunch.app.data.repo

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.fieldpunch.app.data.db.FieldPunchDatabase
import com.fieldpunch.app.data.files.PhotoStorage
import com.fieldpunch.app.data.model.PunchPriority
import com.fieldpunch.app.data.model.PunchStatus
import com.fieldpunch.app.data.model.UpdateKind
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AuthorAttributionTest {
    private lateinit var db: FieldPunchDatabase
    private lateinit var storage: PhotoStorage
    private lateinit var settings: SettingsRepository
    private lateinit var repository: FieldPunchRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = FieldPunchDatabase.createInMemory(context)
        storage = PhotoStorage(context)
        settings = SettingsRepository(context, storage)
        repository = FieldPunchRepository(db, storage) { settings.current().inspectorName }
    }

    @After
    fun tearDown() {
        db.close()
        storage.projectsRoot().deleteRecursively()
    }

    @Test
    fun createAndUpdateStoreInspectorNameAtTheTimeOfTheAction() = runTest {
        settings.setInspectorName("Alex Inspector")
        val projectId = repository.createProject("Author job", "", "", "", "")
        val itemId = repository.createItem(
            projectId, "Door", "Lobby", "General", PunchPriority.MEDIUM, PunchStatus.OPEN, "", null, "",
        )
        val created = repository.getUpdates(itemId)
        assertThat(created).isNotEmpty()
        assertThat(created.all { it.authorName == "Alex Inspector" }).isTrue()

        settings.setInspectorName("Jordan PM")
        repository.updateItem(repository.getItem(itemId)!!.copy(title = "Door closer"))
        val afterRename = repository.getUpdates(itemId)
        assertThat(afterRename.first().authorName).isEqualTo("Alex Inspector")
        assertThat(afterRename.last().authorName).isEqualTo("Jordan PM")
        assertThat(afterRename.any { it.body == "Title updated" && it.authorName == "Jordan PM" }).isTrue()
    }

    @Test
    fun blankInspectorNameLeavesAuthorEmptyAndExistingEntriesStayReadable() = runTest {
        settings.setInspectorName("   ")
        val projectId = repository.createProject("Blank author", "", "", "", "")
        val itemId = repository.createItem(
            projectId, "Leak", "Mech", "Plumbing", PunchPriority.HIGH, PunchStatus.OPEN, "", null, "",
        )
        assertThat(repository.getUpdates(itemId).all { it.authorName.isEmpty() }).isTrue()

        repository.addUpdate(itemId, UpdateKind.MANUAL, "Legacy note without author")
        val legacy = repository.getUpdates(itemId).last()
        assertThat(legacy.body).isEqualTo("Legacy note without author")
        assertThat(legacy.authorName).isEmpty()
    }
}
