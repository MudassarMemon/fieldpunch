package com.fieldpunch.app.export

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import com.fieldpunch.app.data.db.ProjectEntity
import com.fieldpunch.app.data.files.PhotoStorage
import com.fieldpunch.app.data.repo.FieldPunchRepository
import com.fieldpunch.app.data.repo.SettingsRepository
import com.fieldpunch.app.export.csv.CsvExporter
import com.fieldpunch.app.export.pdf.PdfExportOptions
import com.fieldpunch.app.export.pdf.PdfReportExporter
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter

enum class ExportKind { PDF, CSV }

data class ExportArtifact(
    val file: File,
    val mimeType: String,
    val displayName: String,
    val pageCount: Int? = null,
)

class ExportService(
    private val context: Context,
    private val repository: FieldPunchRepository,
    private val settingsRepository: SettingsRepository,
    private val photoStorage: PhotoStorage,
) {
    private val pdfExporter = PdfReportExporter { projectId, fileName ->
        photoStorage.photoFile(projectId, fileName)
    }

    suspend fun exportPdf(projectId: Long, options: PdfExportOptions): ExportArtifact {
        val project = repository.getProject(projectId) ?: error("Project not found")
        val items = repository.getItemsWithPhotos(projectId)
        val settings = settingsRepository.current()
        val file = uniqueExportFile(project, "pdf")
        file.outputStream().use { out ->
            val result = pdfExporter.export(
                project = project,
                items = items,
                settings = settings,
                logoFile = settingsRepository.logoFileOrNull(),
                options = options,
                output = out,
            )
            return ExportArtifact(
                file = file,
                mimeType = "application/pdf",
                displayName = file.name,
                pageCount = result.pageCount,
            )
        }
    }

    suspend fun exportCsv(projectId: Long, options: PdfExportOptions): ExportArtifact {
        val project = repository.getProject(projectId) ?: error("Project not found")
        val detailed = repository.getItemsWithPhotos(projectId).filter { row ->
            PdfReportExporter.matchesFilters(row, options)
        }
        val items = detailed.map { it.item }
        val photos = detailed.associate { it.item.id to it.photos }
        val trades = detailed.associate { it.item.id to it.trades }
        val subs = detailed.associate { it.item.id to it.subcontractors }
        val updates = detailed.associate { it.item.id to it.updates.size }
        val csv = CsvExporter.export(project, items, photos, trades, subs, updates)
        val file = uniqueExportFile(project, "csv")
        file.writeText(csv, Charsets.UTF_8)
        return ExportArtifact(file = file, mimeType = "text/csv", displayName = file.name)
    }

    fun shareUri(file: File): Uri =
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)

    suspend fun copyToUri(file: File, destination: Uri) {
        context.contentResolver.openOutputStream(destination).use { out ->
            requireNotNull(out) { "Unable to open save destination" }
            file.inputStream().use { input -> input.copyTo(out) }
        }
    }

    private fun uniqueExportFile(project: ProjectEntity, extension: String): File {
        val stamp = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE)
        val safe = project.name.replace(Regex("[^A-Za-z0-9._-]+"), "_").trim('_').ifBlank { "project" }
        return File(photoStorage.exportsDir(), "FieldPunch_${safe}_$stamp.$extension")
    }
}
