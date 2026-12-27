package com.fieldpunch.app

import android.app.Application
import com.fieldpunch.app.data.capture.CaptureSessionStore
import com.fieldpunch.app.data.capture.FieldMetadataCapture
import com.fieldpunch.app.data.db.FieldPunchDatabase
import com.fieldpunch.app.data.files.PhotoStorage
import com.fieldpunch.app.data.model.RecentlyDeletedNotices
import com.fieldpunch.app.data.repo.FieldPunchRepository
import com.fieldpunch.app.data.repo.SettingsRepository
import com.fieldpunch.app.data.sample.SampleProjectSeeder
import com.fieldpunch.app.export.ExportService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch

class FieldPunchApp : Application() {
    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        appScope.launch {
            container.repository.cleanupAllOrphans()
        }
    }
}

class AppContainer(app: Application) {
    val database: FieldPunchDatabase = FieldPunchDatabase.create(app)
    val photoStorage: PhotoStorage = PhotoStorage(app)
    val settingsRepository: SettingsRepository = SettingsRepository(app, photoStorage)
    val repository: FieldPunchRepository = FieldPunchRepository(database, photoStorage) {
        settingsRepository.current().inspectorName
    }
    val sampleSeeder: SampleProjectSeeder = SampleProjectSeeder(repository)
    val exportService: ExportService = ExportService(app, repository, settingsRepository, photoStorage)
    val captureSession: CaptureSessionStore = CaptureSessionStore()
    val metadataCapture: FieldMetadataCapture = FieldMetadataCapture(app)
    val recentlyDeletedNotices: RecentlyDeletedNotices = RecentlyDeletedNotices()
    private val _launchHomeRequests = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val launchHomeRequests: SharedFlow<Unit> = _launchHomeRequests.asSharedFlow()

    fun requestProjectsHomepage() {
        _launchHomeRequests.tryEmit(Unit)
    }
}
