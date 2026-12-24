package com.fieldpunch.app.export.pdf

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.fieldpunch.app.data.db.FieldPunchDatabase
import com.fieldpunch.app.data.files.PhotoStorage
import com.fieldpunch.app.data.markup.MarkupAnnotation
import com.fieldpunch.app.data.markup.MarkupColors
import com.fieldpunch.app.data.model.PhotoMetadata
import com.fieldpunch.app.data.model.PhotoTag
import com.fieldpunch.app.data.model.PunchPriority
import com.fieldpunch.app.data.model.PunchStatus
import com.fieldpunch.app.data.model.UpdateKind
import com.fieldpunch.app.data.repo.AppSettings
import com.fieldpunch.app.data.repo.FieldPunchRepository
import com.fieldpunch.app.data.sample.SamplePhotoFactory
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayOutputStream
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], shadows = [ShadowPdfDocument::class])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PdfReportExporterTest {
    private lateinit var context: Context
    private lateinit var db: FieldPunchDatabase
    private lateinit var storage: PhotoStorage
    private lateinit var repository: FieldPunchRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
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
    fun multiPagePdfContainsHeaderMagicAndMoreThanOnePage() = runTest {
        val projectId = repository.createProject(
            name = "PDF Pagination Jobsite",
            siteAddress = "500 Export Ave",
            clientName = "Report GC",
            projectCode = "PDF-15",
            notes = "Used to verify multi-page output",
        )
        repeat(16) { index ->
            val itemId = repository.createItem(
                projectId = projectId,
                title = "Punch item ${index + 1} with a reasonably long field title for wrapping",
                location = "Room ${100 + index}",
                trade = if (index % 2 == 0) "Electrical" else "Plumbing",
                priority = PunchPriority.entries[index % PunchPriority.entries.size],
                status = PunchStatus.entries[index % PunchStatus.entries.size],
                assignee = "Sub ${index + 1}",
                dueDateEpochDay = 20_000L + index,
                notes = "Notes for item ${index + 1}. Confirm the deficiency, photograph the condition, and close after reinspection.",
                trades = listOf(if (index % 2 == 0) "Electrical" else "Plumbing", "General"),
                subcontractors = listOf("Sub ${index + 1}", "Backup Sub"),
            )
            if (index == 0) {
                repository.setSubcontractorCompleted(itemId, "Sub 1", true)
                repository.addUpdate(itemId, UpdateKind.REWALK, "2 weeks later, still not addressed")
            }
            repository.addGeneratedPhoto(
                projectId,
                itemId,
                PhotoTag.ISSUE,
                "Issue ${index + 1}",
                metadata = PhotoMetadata(1_700_000_000_000 + index, 45.5123, -122.6784, 315f),
                markup = if (index == 0) {
                    listOf(MarkupAnnotation.Oval(MarkupColors.red, 0.2f, 0.2f, 0.7f, 0.7f))
                } else {
                    emptyList()
                },
            ) { dest ->
                SamplePhotoFactory.writeJobsitePhoto(dest, "Room ${100 + index}", "Issue", 0xFFB91C1C.toInt(), 800, 600)
            }
            repository.addGeneratedPhoto(projectId, itemId, PhotoTag.BEFORE, "Before ${index + 1}") { dest ->
                SamplePhotoFactory.writeJobsitePhoto(dest, "Room ${100 + index}", "Before", 0xFF1D4ED8.toInt(), 800, 600)
            }
        }

        val project = repository.getProject(projectId)!!
        val items = repository.getItemsWithPhotos(projectId)
        assertThat(items).hasSize(16)
        assertThat(items.all { it.photos.size >= 2 }).isTrue()
        assertThat(items.first().trades).contains("General")
        assertThat(items.first().updates).isNotEmpty()
        assertThat(items.first().photos.first().compassHeadingDegrees).isEqualTo(315f)

        val exporter = PdfReportExporter { pid, fileName -> storage.photoFile(pid, fileName) }
        val output = ByteArrayOutputStream()
        val result = exporter.export(
            project = project,
            items = items,
            settings = AppSettings(companyName = "FieldPunch Test Co", inspectorName = "Alex Inspector"),
            logoFile = null,
            options = PdfExportOptions(),
            output = output,
        )
        val bytes = output.toByteArray()
        val outFile = File(context.cacheDir, "pagination-test.pdf")
        outFile.writeBytes(bytes)

        assertThat(bytes.size).isGreaterThan(1000)
        assertThat(String(bytes.copyOfRange(0, 5))).isEqualTo("%PDF-")
        assertThat(result.pageCount).isGreaterThan(1)
        assertThat(countPdfPages(bytes)).isGreaterThan(1)
        assertThat(countPdfPages(bytes)).isEqualTo(result.pageCount)
        val pdfText = String(bytes, Charsets.ISO_8859_1)
        assertThat(pdfText).contains("Page 1 of ${result.pageCount}")
        assertThat(pdfText).contains("Page ${result.pageCount} of ${result.pageCount}")
    }

    private fun countPdfPages(bytes: ByteArray): Int {
        val text = String(bytes, Charsets.ISO_8859_1)
        val regex = Regex("""/Type\s*/Page(?!s)""")
        return regex.findAll(text).count()
    }
}
