package com.fieldpunch.app.data.sample

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.fieldpunch.app.data.db.FieldPunchDatabase
import com.fieldpunch.app.data.files.PhotoStorage
import com.fieldpunch.app.data.model.PunchStatus
import com.fieldpunch.app.data.repo.FieldPunchRepository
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
class SampleProjectSeederTest {
    private lateinit var db: FieldPunchDatabase
    private lateinit var storage: PhotoStorage
    private lateinit var repository: FieldPunchRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = FieldPunchDatabase.createInMemory(context)
        storage = PhotoStorage(context)
        repository = FieldPunchRepository(db, storage)
    }

    @After
    fun tearDown() {
        db.close()
        storage.projectsRoot().deleteRecursively()
    }

    @Test
    fun sampleProjectShowcasesDraftPartialMarkupAndRewalk() = runTest {
        val projectId = SampleProjectSeeder(repository).loadSampleProject()
        val items = repository.getItemsWithPhotos(projectId)
        assertThat(items.any { it.item.status == PunchStatus.DRAFT.name }).isTrue()
        val partial = items.first { it.trades.size > 1 && it.subcontractors.size > 1 }
        assertThat(partial.subcontractors.count { it.isCompleted }).isEqualTo(1)
        assertThat(partial.subcontractors.count { !it.isCompleted }).isEqualTo(1)
        assertThat(partial.item.status).isEqualTo(PunchStatus.IN_PROGRESS.name)
        assertThat(partial.photos.any { it.markupJson.contains("oval") }).isTrue()
        assertThat(partial.photos.any { it.latitude != null && it.compassHeadingDegrees != null }).isTrue()
        assertThat(partial.updates.any { it.update.body.contains("2 weeks later") }).isTrue()
        assertThat(repository.getPhotosForProject(projectId).none { it.isWalkPhoto }).isTrue()
    }
}
