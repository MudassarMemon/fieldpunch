package com.fieldpunch.app.export

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.pdf.PdfDocument
import androidx.test.core.app.ApplicationProvider
import com.fieldpunch.app.data.AppSettings
import com.fieldpunch.app.data.PhotoFileStorage
import com.fieldpunch.app.data.ProjectEntity
import com.fieldpunch.app.data.PunchItemEntity
import com.fieldpunch.app.data.PunchItemWithPhotos
import com.fieldpunch.app.data.PunchPriority
import com.fieldpunch.app.data.PunchStatus
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.util.ReflectionHelpers
import java.io.OutputStream

/**
 * Robolectric 4.16.1 does not bundle a native PdfDocument shadow (nativeCreateDocument returns 0).
 * This test shadow backs each page with a real Canvas and emits a valid minimal PDF header/body.
 */
@Implements(PdfDocument::class)
class TestShadowPdfDocument {
    private val finishedPages = mutableListOf<PdfDocument.PageInfo>()
    private val bitmaps = mutableListOf<Bitmap>()
    private var closed = false
    private var currentPage: PdfDocument.Page? = null

    @Implementation
    protected fun __constructor__() {
        closed = false
    }

    @Implementation
    protected fun startPage(pageInfo: PdfDocument.PageInfo): PdfDocument.Page {
        check(!closed) { "document is closed!" }
        check(currentPage == null) { "current page not finished" }
        val bmp = Bitmap.createBitmap(
            pageInfo.pageWidth.coerceAtLeast(1),
            pageInfo.pageHeight.coerceAtLeast(1),
            Bitmap.Config.ARGB_8888,
        )
        bitmaps.add(bmp)
        val canvas = Canvas(bmp)
        val page = ReflectionHelpers.callConstructor(
            PdfDocument.Page::class.java,
            ReflectionHelpers.ClassParameter.from(Canvas::class.java, canvas),
            ReflectionHelpers.ClassParameter.from(PdfDocument.PageInfo::class.java, pageInfo),
        )
        currentPage = page
        return page
    }

    @Implementation
    protected fun finishPage(page: PdfDocument.Page) {
        check(!closed) { "document is closed!" }
        check(currentPage === page) { "page is not current" }
        finishedPages.add(page.info)
        currentPage = null
    }

    @Implementation
    protected fun getPages(): List<PdfDocument.PageInfo> = finishedPages.toList()

    @Implementation
    protected fun writeTo(out: OutputStream) {
        check(!closed) { "document is closed!" }
        check(currentPage == null) { "current page not finished" }
        val pdf = buildString {
            append("%PDF-1.4\n")
            append("1 0 obj << /Type /Catalog /Pages 2 0 R >> endobj\n")
            append("2 0 obj << /Type /Pages /Count ${finishedPages.size} >> endobj\n")
            append("%%EOF\n")
        }
        out.write(pdf.toByteArray(Charsets.US_ASCII))
    }

    @Implementation
    protected fun close() {
        closed = true
        bitmaps.forEach { if (!it.isRecycled) it.recycle() }
        bitmaps.clear()
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], shadows = [TestShadowPdfDocument::class])
class ExportServiceTest {

    @Test
    fun `sanitizeExportFileName strips path separators and illegal characters`() {
        val result = sanitizeExportFileName(
            requestedName = "  ../reports\\Q4:2026*draft?\"<>|  ",
            defaultName = "fieldpunch-default-2026-12-31.pdf",
            ext = "pdf",
        )
        assertFalse(result.contains('/'))
        assertFalse(result.contains('\\'))
        assertFalse(result.contains(':'))
        assertFalse(result.contains('*'))
        assertFalse(result.contains('?'))
        assertFalse(result.contains(".."))
        assertEquals("reportsQ42026draft.pdf", result)
    }

    @Test
    fun `sanitizeExportFileName falls back to default when blank or only illegal chars`() {
        assertEquals(
            "fieldpunch-default.pdf",
            sanitizeExportFileName("   ", "fieldpunch-default.pdf", "pdf"),
        )
        assertEquals(
            "fieldpunch-default.csv",
            sanitizeExportFileName("///...***", "fieldpunch-default.pdf", "csv"),
        )
        assertEquals(
            "fieldpunch-default.pdf",
            sanitizeExportFileName(".pdf", "fieldpunch-default.pdf", "pdf"),
        )
    }

    @Test
    fun `sanitizeExportFileName avoids duplicate extensions and swaps mismatched extension`() {
        assertEquals(
            "walkthrough-report.pdf",
            sanitizeExportFileName("walkthrough-report.pdf", "default.pdf", "pdf"),
        )
        assertEquals(
            "walkthrough-report.pdf",
            sanitizeExportFileName("walkthrough-report.PDF", "default.pdf", "pdf"),
        )
        assertEquals(
            "walkthrough-report.csv",
            sanitizeExportFileName("walkthrough-report.pdf", "default.csv", "csv"),
        )
        assertEquals(
            "walkthrough-report.csv",
            sanitizeExportFileName("walkthrough-report.CSV", "default.csv", "csv"),
        )
        assertEquals(
            "bldg.2-final.pdf",
            sanitizeExportFileName("bldg.2-final", "default.pdf", "pdf"),
        )
    }

    @Test
    fun `exportCsvReport writes real file with requested name and expected header row`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val project = sampleProject()
        val rows = sampleRows(project.id)

        val result = exportCsvReport(
            context = context,
            project = project,
            rows = rows,
            options = ExportOptions(fileName = "  site/walk:summary.csv  "),
        )

        assertTrue("CSV file should exist", result.file.exists())
        assertEquals("sitewalksummary.csv", result.file.name)
        assertEquals("text/csv", result.mimeType)
        assertEquals(1, result.itemCount)

        val lines = result.file.readLines(Charsets.UTF_8)
        assertTrue("CSV should have header and at least one item row", lines.size >= 2)
        assertTrue(
            "CSV header should start with Project Name,Item Number,Title",
            lines.first().startsWith("Project Name,Item Number,Title,Location,Trades,Priority,Status"),
        )
        assertTrue("CSV row should include item title", lines[1].contains("Fix lobby door closer"))
        result.file.delete()
    }

    @Test
    fun `exportPdfReport writes real PDF file starting with PDF header and requested name`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val photoStorage = PhotoFileStorage(context)
        val project = sampleProject()
        val rows = sampleRows(project.id)

        val result = exportPdfReport(
            context = context,
            photoStorage = photoStorage,
            project = project,
            rows = rows,
            settings = AppSettings(companyName = "Northline GC", inspectorName = "Alex"),
            options = ExportOptions(fileName = "Final Punch Walk.pdf"),
        )

        assertTrue("PDF file should exist", result.file.exists())
        assertEquals("Final Punch Walk.pdf", result.file.name)
        assertEquals("application/pdf", result.mimeType)
        assertEquals(1, result.itemCount)
        assertTrue("PDF should have at least 1 page", (result.pageCount ?: 0) >= 1)

        val bytes = result.file.readBytes()
        assertTrue("PDF bytes should not be empty", bytes.size > 16)
        val magic = String(bytes.copyOfRange(0, 4), Charsets.US_ASCII)
        assertEquals("%PDF", magic)
        result.file.delete()
    }

    @Test
    fun `ExportOptions defaults includeDeleted to false and filters deleted items accordingly`() = runTest {
        val defaults = ExportOptions()
        assertFalse("ExportOptions().includeDeleted must default to false", defaults.includeDeleted)

        val context = ApplicationProvider.getApplicationContext<Context>()
        val photoStorage = PhotoFileStorage(context)
        val project = sampleProject()
        val liveRow = sampleRows(project.id).first()
        val deletedRow = PunchItemWithPhotos(
            item = PunchItemEntity(
                id = 12L,
                projectId = project.id,
                itemNumber = 2,
                title = "Soft deleted ceiling patch",
                location = "Hallway",
                trade = "Drywall & Paint",
                trades = listOf("Drywall & Paint"),
                priority = PunchPriority.LOW,
                status = PunchStatus.OPEN,
                deletedAt = 1_700_000_000_000L,
            ),
            photos = emptyList(),
            updates = emptyList(),
        )
        val rows = listOf(liveRow, deletedRow)

        val defaultCsv = exportCsvReport(context, project, rows, ExportOptions())
        assertEquals(1, defaultCsv.itemCount)
        val defaultCsvText = defaultCsv.file.readText(Charsets.UTF_8)
        assertTrue(defaultCsvText.contains("Fix lobby door closer"))
        assertFalse(defaultCsvText.contains("Soft deleted ceiling patch"))
        defaultCsv.file.delete()

        val withDeletedCsv = exportCsvReport(context, project, rows, ExportOptions(includeDeleted = true))
        assertEquals(2, withDeletedCsv.itemCount)
        val withDeletedCsvText = withDeletedCsv.file.readText(Charsets.UTF_8)
        assertTrue(withDeletedCsvText.contains("Soft deleted ceiling patch"))
        withDeletedCsv.file.delete()

        val defaultPdf = exportPdfReport(context, photoStorage, project, rows, AppSettings(), ExportOptions())
        assertEquals(1, defaultPdf.itemCount)
        defaultPdf.file.delete()

        val withDeletedPdf = exportPdfReport(
            context,
            photoStorage,
            project,
            rows,
            AppSettings(),
            ExportOptions(includeDeleted = true),
        )
        assertEquals(2, withDeletedPdf.itemCount)
        withDeletedPdf.file.delete()
    }

    private fun sampleProject() = ProjectEntity(
        id = 7L,
        name = "Harbor Clinic TI",
        siteAddress = "100 Harbor Way",
        clientName = "Harbor Health",
        projectCode = "HC-101",
    )

    private fun sampleRows(projectId: Long) = listOf(
        PunchItemWithPhotos(
            item = PunchItemEntity(
                id = 11L,
                projectId = projectId,
                itemNumber = 1,
                title = "Fix lobby door closer",
                location = "Lobby 101",
                trade = "Doors & Hardware",
                trades = listOf("Doors & Hardware"),
                priority = PunchPriority.HIGH,
                status = PunchStatus.OPEN,
                notes = "Door slams shut; adjust sweep valve.",
            ),
            photos = emptyList(),
            updates = emptyList(),
        )
    )
}
