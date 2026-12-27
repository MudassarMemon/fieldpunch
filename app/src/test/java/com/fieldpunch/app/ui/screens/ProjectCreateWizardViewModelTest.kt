package com.fieldpunch.app.ui.screens

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.fieldpunch.app.data.db.FieldPunchDatabase
import com.fieldpunch.app.data.files.PhotoStorage
import com.fieldpunch.app.data.repo.FieldPunchRepository
import com.fieldpunch.app.ui.ProjectCreateWizard
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.Executors

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ProjectCreateWizardViewModelTest {
    private val executor = Executors.newSingleThreadExecutor()
    private val dispatcher = executor.asCoroutineDispatcher()
    private lateinit var db: FieldPunchDatabase
    private lateinit var storage: PhotoStorage
    private lateinit var repository: FieldPunchRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = FieldPunchDatabase.createInMemory(context)
        storage = PhotoStorage(context)
        repository = FieldPunchRepository(db, storage)
    }

    @After
    fun tearDown() {
        db.close()
        storage.projectsRoot().deleteRecursively()
        Dispatchers.resetMain()
        dispatcher.close()
        executor.shutdownNow()
    }

    @Test
    fun wizardKeepsEnteredValuesAcrossStepsAndSavesProject() = runBlocking {
        val vm = ProjectEditViewModel(repository, storage, projectId = 0L)
        vm.update { it.copy(name = "Wizard Tower") }
        vm.setWizardStep(ProjectCreateWizard.next(vm.state.value.wizardStep))
        vm.update { it.copy(siteAddress = "100 Site Rd", clientName = "Acme GC", projectCode = "WT-1", notes = "Lobby first") }
        vm.setWizardStep(ProjectCreateWizard.COVER)
        vm.setWizardStep(ProjectCreateWizard.TRADES)
        vm.addTrade("Fireproofing")
        vm.setWizardStep(ProjectCreateWizard.SUBCONTRACTORS)
        vm.addSubcontractor("Door Co")

        assertThat(vm.state.value.name).isEqualTo("Wizard Tower")
        assertThat(vm.state.value.siteAddress).isEqualTo("100 Site Rd")
        assertThat(vm.state.value.clientName).isEqualTo("Acme GC")
        assertThat(vm.state.value.projectCode).isEqualTo("WT-1")
        assertThat(vm.state.value.notes).isEqualTo("Lobby first")
        assertThat(vm.state.value.trades).contains("Fireproofing")
        assertThat(vm.state.value.subcontractors).contains("Door Co")

        var savedId = 0L
        vm.save { savedId = it }
        waitUntil { savedId != 0L }
        val saved = repository.getProject(savedId)!!
        assertThat(saved.name).isEqualTo("Wizard Tower")
        assertThat(saved.siteAddress).isEqualTo("100 Site Rd")
        assertThat(repository.getProjectTrades(savedId)).contains("Fireproofing")
        assertThat(repository.getProjectSubcontractors(savedId)).contains("Door Co")
        Unit
    }

    private suspend fun waitUntil(timeoutMs: Long = 4_000, condition: () -> Boolean) {
        val start = System.currentTimeMillis()
        while (!condition()) {
            if (System.currentTimeMillis() - start > timeoutMs) {
                throw AssertionError("Condition not met in ${timeoutMs}ms")
            }
            delay(25)
        }
    }
}
