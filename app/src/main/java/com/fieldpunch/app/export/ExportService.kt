package com.fieldpunch.app.export

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import com.fieldpunch.app.data.AppSettings
import com.fieldpunch.app.data.PhotoEntity
import com.fieldpunch.app.data.PhotoFileStorage
import com.fieldpunch.app.data.ProjectEntity
import com.fieldpunch.app.data.PunchItemSubcontractor
import com.fieldpunch.app.data.PunchItemWithPhotos
import com.fieldpunch.app.data.PunchPriority
import com.fieldpunch.app.data.PunchStatus
import com.fieldpunch.app.data.countsForItems
import com.fieldpunch.app.data.displayPunchTitle
import com.fieldpunch.app.data.formatCompassHeading
import com.fieldpunch.app.data.formatShortTimestamp
import com.fieldpunch.app.data.historyMetaLine
import com.fieldpunch.app.data.photoMetadataSummary
import com.fieldpunch.app.data.NO_CAPTURE_TIME
import com.fieldpunch.app.data.PhotoMetadata
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.min
import kotlin.math.roundToInt

const val EXPORT_CACHE_MAX_AGE_MS = 24L * 60L * 60L * 1000L

data class ExportOptions(
    val openOnly: Boolean = false,
    val includeDrafts: Boolean = false,
    val tradeFilter: String? = null,
    val includeDeleted: Boolean = false,
    val showHistory: Boolean = true,
    val fileName: String? = null,
)

fun cleanupOldExportCache(
    context: Context,
    now: Long = System.currentTimeMillis(),
    maxAgeMs: Long = EXPORT_CACHE_MAX_AGE_MS,
): Int {
    val dir = File(context.cacheDir, "exports")
    if (!dir.exists() || !dir.isDirectory) return 0
    var deleted = 0
    dir.listFiles()?.forEach { file ->
        if (file.isFile && (now - file.lastModified() > maxAgeMs)) {
            if (runCatching { file.delete() }.getOrDefault(false)) {
                deleted++
            }
        }
    }
    return deleted
}

private fun writeAtomically(targetFile: File, writer: (FileOutputStream) -> Unit) {
    val parent = targetFile.parentFile ?: throw IOException("Missing parent directory for ${targetFile.name}")
    if (!parent.exists()) parent.mkdirs()
    val tempFile = File(parent, ".tmp_${UUID.randomUUID().toString().take(8)}_${targetFile.name}")
    try {
        FileOutputStream(tempFile).use { out ->
            writer(out)
            out.flush()
        }
        if (!tempFile.renameTo(targetFile)) {
            if (targetFile.exists()) targetFile.delete()
            if (!tempFile.renameTo(targetFile)) {
                throw IOException("Failed to move export file into place")
            }
        }
    } catch (e: Exception) {
        runCatching { tempFile.delete() }
        throw e
    }
}

data class ExportResult(
    val file: File,
    val mimeType: String,
    val itemCount: Int,
    val pageCount: Int? = null,
)

private fun sanitizeFileSlug(name: String): String =
    name.lowercase(Locale.US)
        .replace(Regex("[^a-z0-9]+"), "-")
        .trim('-')
        .ifEmpty { "project" }

fun buildExportFileName(projectName: String, ext: String): String {
    val dateStr = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    return "fieldpunch-${sanitizeFileSlug(projectName)}-$dateStr.$ext"
}

fun sanitizeExportFileName(
    requestedName: String?,
    defaultName: String,
    ext: String,
): String {
    val cleanExt = ext.trim().trimStart('.').lowercase(Locale.US)
    val illegalChars = Regex("[/\\\\:*?\"<>|\\u0000-\\u001F]")
    val knownExtSuffix = Regex("\\.(pdf|csv)$", RegexOption.IGNORE_CASE)

    fun cleanBase(raw: String?): String {
        val stripped = (raw ?: "")
            .replace(illegalChars, "")
            .replace(Regex("\\.{2,}"), ".")
            .trim()
            .trimEnd('.')
        val withoutExt = stripped
            .replace(knownExtSuffix, "")
            .trim()
            .trim('.')
        return withoutExt
    }

    val base = cleanBase(requestedName).ifBlank {
        cleanBase(defaultName).ifBlank { "fieldpunch-export" }
    }
    return if (cleanExt.isEmpty()) base else "$base.$cleanExt"
}

private fun matchesExportFilters(row: PunchItemWithPhotos, options: ExportOptions): Boolean {
    val item = row.item
    if (item.deletedAt != null) return options.includeDeleted
    if (item.status == PunchStatus.DRAFT && !options.includeDrafts) return false
    if (options.openOnly && item.status == PunchStatus.CLOSED) return false
    if (!options.tradeFilter.isNullOrBlank()) {
        if (options.tradeFilter !in item.trades && item.trade != options.tradeFilter) return false
    }
    return true
}

private fun escapeCsvCell(value: String): String {
    return if (value.contains(',') || value.contains('"') || value.contains('\n') || value.contains('\r')) {
        "\"${value.replace("\"", "\"\"")}\""
    } else value
}

private fun formatSubsCsv(subs: List<PunchItemSubcontractor>, fallbackAssignee: String): String {
    if (subs.isEmpty()) return fallbackAssignee
    return subs.joinToString("; ") { "${it.subcontractorName} [${if (it.isCompleted) "done" else "open"}]" }
}

internal fun photoMetadataCsv(photos: List<PhotoEntity>): String {
    return photos.mapNotNull { photo ->
        val parts = mutableListOf<String>()
        if (photo.capturedAtMillis > NO_CAPTURE_TIME) {
            parts.add(formatShortTimestamp(photo.capturedAtMillis))
        }
        if (photo.latitude != null && photo.longitude != null) {
            parts.add(String.format(Locale.US, "%.5f, %.5f", photo.latitude, photo.longitude))
        }
        if (photo.compassHeadingDegrees != null) {
            parts.add(formatCompassHeading(photo.compassHeadingDegrees))
        }
        if (photo.markupJson.isNotBlank() && photo.markupJson != "[]") {
            parts.add("marked up")
        }
        parts.joinToString(" · ").takeIf { it.isNotEmpty() }
    }.joinToString(" | ")
}

suspend fun exportCsvReport(
    context: Context,
    project: ProjectEntity,
    rows: List<PunchItemWithPhotos>,
    options: ExportOptions,
): ExportResult = withContext(Dispatchers.IO) {
    val filtered = rows.filter { matchesExportFilters(it, options) }.sortedBy { it.item.itemNumber }
    val headers = listOf(
        "Project Name", "Item Number", "Title", "Location", "Trades", "Priority", "Status",
        "Subcontractors", "Due Date", "Notes", "Photo Count", "Photo Metadata", "Update Count",
        "Created At", "Updated At",
    )
    val sb = StringBuilder()
    sb.append(headers.joinToString(",") { escapeCsvCell(it) }).append("\r\n")
    for (row in filtered) {
        val item = row.item
        val allPhotos = row.photos + row.updates.flatMap { it.photos }
        val cols = listOf(
            project.name,
            item.itemNumber.toString(),
            displayPunchTitle(item.title),
            item.location,
            (item.trades.ifEmpty { listOf("General") }).joinToString("; "),
            item.priority.label,
            if (item.deletedAt != null) "Deleted" else item.status.label,
            formatSubsCsv(item.subcontractors, item.assignee),
            item.dueDateIso ?: "",
            item.notes,
            allPhotos.size.toString(),
            photoMetadataCsv(allPhotos),
            row.updates.size.toString(),
            formatShortTimestamp(item.createdAt),
            formatShortTimestamp(item.updatedAt),
        )
        sb.append(cols.joinToString(",") { escapeCsvCell(it) }).append("\r\n")
    }
    cleanupOldExportCache(context)
    val dir = File(context.cacheDir, "exports").apply { mkdirs() }
    val resolvedName = sanitizeExportFileName(
        requestedName = options.fileName,
        defaultName = buildExportFileName(project.name, "csv"),
        ext = "csv",
    )
    val file = File(dir, resolvedName)
    writeAtomically(file) { out ->
        out.write(sb.toString().toByteArray(Charsets.UTF_8))
    }
    ExportResult(file = file, mimeType = "text/csv", itemCount = filtered.size)
}

private fun statusRgb(status: PunchStatus): Int = when (status) {
    PunchStatus.DRAFT -> Color.rgb(100, 116, 139)
    PunchStatus.OPEN -> Color.rgb(2, 132, 199)
    PunchStatus.IN_PROGRESS -> Color.rgb(124, 58, 237)
    PunchStatus.CLOSED -> Color.rgb(22, 163, 74)
}

private fun priorityRgb(priority: PunchPriority): Int = when (priority) {
    PunchPriority.LOW -> Color.rgb(107, 114, 128)
    PunchPriority.MEDIUM -> Color.rgb(217, 119, 6)
    PunchPriority.HIGH -> Color.rgb(234, 88, 12)
    PunchPriority.URGENT -> Color.rgb(220, 38, 38)
}

private fun wrapLines(text: String, paint: Paint, maxWidth: Float): List<String> {
    if (text.isBlank()) return emptyList()
    val result = mutableListOf<String>()
    for (paragraph in text.split("\n")) {
        val words = paragraph.split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.isEmpty()) {
            result.add("")
            continue
        }
        var current = words[0]
        for (i in 1 until words.size) {
            val candidate = "$current ${words[i]}"
            if (paint.measureText(candidate) <= maxWidth) {
                current = candidate
            } else {
                result.add(current)
                current = words[i]
            }
        }
        result.add(current)
    }
    return result
}

suspend fun exportPdfReport(
    context: Context,
    photoStorage: PhotoFileStorage,
    project: ProjectEntity,
    rows: List<PunchItemWithPhotos>,
    settings: AppSettings,
    options: ExportOptions,
): ExportResult = withContext(Dispatchers.IO) {
    val filtered = rows.filter { matchesExportFilters(it, options) }.sortedBy { it.item.itemNumber }
    val counts = countsForItems(rows.map { it.item })

    val pageW = 612
    val pageH = 792
    val margin = 36f
    val contentW = pageW - margin * 2f
    val contentBottom = pageH - margin - 26f

    val doc = PdfDocument()
    var pageNum = 0
    lateinit var currentPage: PdfDocument.Page
    lateinit var canvas: Canvas
    var y = margin

    val pages = mutableListOf<PdfDocument.Page>()

    val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(17, 24, 39)
        textSize = 17f
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }
    val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(75, 85, 99)
        textSize = 9.5f
    }
    val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(17, 24, 39)
        textSize = 11f
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }
    val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(55, 65, 81)
        textSize = 9f
    }
    val smallPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(100, 116, 139)
        textSize = 7.8f
    }
    val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.rgb(203, 213, 225)
        strokeWidth = 0.8f
    }
    val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    fun startNewPage(isFirst: Boolean) {
        if (pageNum > 0) {
            doc.finishPage(currentPage)
        }
        pageNum++
        currentPage = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create())
        canvas = currentPage.canvas
        y = margin

        // Header bar
        fillPaint.color = Color.rgb(249, 115, 22)
        canvas.drawRect(margin, y, margin + 4f, y + 32f, fillPaint)
        var textX = margin + 12f
        if (isFirst && settings.logoPath.isNotBlank()) {
            val logoBmp = photoStorage.loadBitmap(settings.logoPath, maxDim = 180)
            if (logoBmp != null) {
                val logoRect = RectF(textX, y, textX + 32f, y + 32f)
                canvas.drawBitmap(logoBmp, null, logoRect, null)
                logoBmp.recycle()
                textX += 40f
            }
        }
        canvas.drawText(project.name, textX, y + 14f, titlePaint)
        val headerSub = listOfNotNull(
            settings.companyName.ifBlank { null },
            project.projectCode.ifBlank { null },
            if (settings.inspectorName.isNotBlank()) "Inspector: ${settings.inspectorName}" else null,
            formatShortTimestamp(System.currentTimeMillis()),
        ).joinToString(" · ")
        canvas.drawText(headerSub, textX, y + 28f, subPaint)
        y += 40f

        if (isFirst) {
            if (project.siteAddress.isNotBlank() || project.clientName.isNotBlank()) {
                val meta = listOf(project.siteAddress, project.clientName).filter { it.isNotBlank() }.joinToString(" · ")
                canvas.drawText(meta, margin, y + 8f, subPaint)
                y += 18f
            }
            // KPI summary row
            val kpis = listOf(
                Triple("Open", counts.open.toString(), Color.rgb(2, 132, 199)),
                Triple("In Progress", counts.inProgress.toString(), Color.rgb(124, 58, 237)),
                Triple("Closed", counts.closed.toString(), Color.rgb(22, 163, 74)),
                Triple("Completion", "${(counts.completionFraction * 100f).roundToInt()}%", Color.rgb(249, 115, 22)),
            )
            val gap = 8f
            val boxW = (contentW - gap * 3f) / 4f
            val boxH = 42f
            kpis.forEachIndexed { idx, (label, value, col) ->
                val bx = margin + idx * (boxW + gap)
                fillPaint.color = Color.rgb(248, 250, 252)
                canvas.drawRoundRect(RectF(bx, y, bx + boxW, y + boxH), 6f, 6f, fillPaint)
                canvas.drawRoundRect(RectF(bx, y, bx + boxW, y + boxH), 6f, 6f, strokePaint)
                smallPaint.color = Color.rgb(100, 116, 139)
                canvas.drawText(label, bx + 10f, y + 14f, smallPaint)
                val valPaint = Paint(boldPaint).apply { color = col; textSize = 15f }
                canvas.drawText(value, bx + 10f, y + 33f, valPaint)
            }
            y += boxH + 14f
        } else {
            canvas.drawLine(margin, y, pageW - margin, y, strokePaint)
            y += 12f
        }

        // Draw footer on current page
        canvas.drawLine(margin, pageH - margin - 12f, pageW - margin, pageH - margin - 12f, strokePaint)
        smallPaint.color = Color.rgb(100, 116, 139)
        canvas.drawText("Generated with FieldPunch", margin, pageH - margin, smallPaint)
        val pgText = "Page $pageNum"
        canvas.drawText(pgText, pageW - margin - smallPaint.measureText(pgText), pageH - margin, smallPaint)
    }

    fun ensureSpace(needed: Float) {
        if (y + needed > contentBottom) {
            startNewPage(isFirst = false)
        }
    }

    fun drawBadge(text: String, x: Float, baselineY: Float, bgColor: Int): Float {
        val bp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 7.8f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val tw = bp.measureText(text)
        val padX = 6f
        val rect = RectF(x, baselineY - 10f, x + tw + padX * 2f, baselineY + 3f)
        fillPaint.color = bgColor
        canvas.drawRoundRect(rect, 4f, 4f, fillPaint)
        canvas.drawText(text, x + padX, baselineY - 1f, bp)
        return rect.width() + 6f
    }

    startNewPage(isFirst = true)

    if (filtered.isEmpty()) {
        canvas.drawText("No punch items match the selected export filters.", margin, y + 18f, bodyPaint)
    } else {
        for (row in filtered) {
            val item = row.item
            val pad = 10f
            val innerW = contentW - pad * 2f
            val notesLines = wrapLines(item.notes, bodyPaint, innerW)
            val metaLine = listOfNotNull(
                item.location.ifBlank { null }?.let { "Location: $it" },
                "Trade: ${(item.trades.ifEmpty { listOf("General") }).joinToString(", ")}",
                item.dueDateIso?.let { "Due: $it" },
            ).joinToString("  ·  ")
            val subsLine = if (item.subcontractors.isNotEmpty()) {
                "Subcontractors: " + item.subcontractors.joinToString(", ") {
                    "${it.subcontractorName} (${if (it.isCompleted) "Done" else "Open"})"
                }
            } else ""

            val cardH = 38f +
                (if (subsLine.isNotEmpty()) 13f else 0f) +
                (notesLines.size * 12f) +
                pad * 2f

            ensureSpace(cardH + 10f)

            val cardRect = RectF(margin, y, pageW - margin, y + cardH)
            fillPaint.color = Color.WHITE
            canvas.drawRoundRect(cardRect, 6f, 6f, fillPaint)
            canvas.drawRoundRect(cardRect, 6f, 6f, strokePaint)

            var cy = y + pad + 12f
            val titleText = "#${item.itemNumber}  ${displayPunchTitle(item.title)}"
            canvas.drawText(titleText, margin + pad, cy, boldPaint)
            cy += 14f

            var bx = margin + pad
            bx += drawBadge(
                if (item.deletedAt != null) "Deleted" else item.status.label,
                bx, cy,
                if (item.deletedAt != null) Color.rgb(220, 38, 38) else statusRgb(item.status),
            )
            drawBadge(item.priority.label, bx, cy, priorityRgb(item.priority))
            cy += 14f

            canvas.drawText(metaLine, margin + pad, cy, smallPaint)
            cy += 13f
            if (subsLine.isNotEmpty()) {
                canvas.drawText(subsLine, margin + pad, cy, smallPaint)
                cy += 13f
            }
            for (line in notesLines) {
                canvas.drawText(line, margin + pad, cy, bodyPaint)
                cy += 12f
            }
            y += cardH + 6f

            // Primary photos (2 per row)
            if (row.photos.isNotEmpty()) {
                row.photos.chunked(2).forEach { pair ->
                    val photoW = (contentW - 10f) / 2f
                    val photoH = 148f
                    val needed = photoH + 26f
                    ensureSpace(needed)
                    pair.forEachIndexed { idx, photo ->
                        val px = margin + idx * (photoW + 10f)
                        val bmp = photoStorage.loadBitmap(photo.displayPath, maxDim = 640)
                        if (bmp != null) {
                            val scale = min(photoW / bmp.width.toFloat(), photoH / bmp.height.toFloat())
                            val dw = bmp.width * scale
                            val dh = bmp.height * scale
                            val dest = RectF(px, y, px + dw, y + dh)
                            canvas.drawBitmap(bmp, null, dest, null)
                            canvas.drawRect(dest, strokePaint)
                            bmp.recycle()
                        }
                        val cap = listOfNotNull(
                            "[${photo.tag.label}]",
                            photo.caption.ifBlank { null },
                        ).joinToString(" ")
                        canvas.drawText(cap.take(52), px, y + photoH + 10f, smallPaint)
                        val metaStr = photoMetadataSummary(PhotoMetadata.fromPhotoEntity(photo))
                        if (metaStr.isNotBlank()) {
                            canvas.drawText(metaStr.take(58), px, y + photoH + 20f, smallPaint)
                        }
                    }
                    y += needed + 6f
                }
            }

            // Updates & History
            if (options.showHistory && row.updates.isNotEmpty()) {
                ensureSpace(24f)
                val barX = margin + 8f
                val indentX = margin + 16f
                val segTop = y
                smallPaint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                canvas.drawText("Updates & History", indentX, y + 9f, smallPaint)
                smallPaint.typeface = Typeface.DEFAULT
                y += 14f
                for (upd in row.updates) {
                    val metaStr = historyMetaLine(
                        formatShortTimestamp(upd.update.createdAt),
                        upd.update.kind.label,
                        upd.update.authorName,
                    )
                    val full = if (upd.update.body.isNotBlank()) "$metaStr — ${upd.update.body}" else metaStr
                    val lines = wrapLines(full, smallPaint, contentW - 20f)
                    ensureSpace(lines.size * 10.5f + 6f)
                    for (line in lines) {
                        canvas.drawText(line, indentX, y + 8f, smallPaint)
                        y += 10.5f
                    }
                    y += 3f
                }
                val barPaint = Paint(strokePaint).apply { strokeWidth = 1.6f }
                canvas.drawLine(barX, segTop, barX, y - 2f, barPaint)
                y += 6f
            } else {
                y += 4f
            }
        }
    }

    doc.finishPage(currentPage)
    cleanupOldExportCache(context)
    val dir = File(context.cacheDir, "exports").apply { mkdirs() }
    val resolvedName = sanitizeExportFileName(
        requestedName = options.fileName,
        defaultName = buildExportFileName(project.name, "pdf"),
        ext = "pdf",
    )
    val file = File(dir, resolvedName)
    try {
        writeAtomically(file) { out ->
            doc.writeTo(out)
        }
    } finally {
        doc.close()
    }

    ExportResult(
        file = file,
        mimeType = "application/pdf",
        itemCount = filtered.size,
        pageCount = pageNum,
    )
}

fun shareExportFile(context: Context, result: ExportResult): Boolean {
    return runCatching {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            result.file,
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = result.mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, result.file.name)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, "Share ${result.file.name}").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
        true
    }.getOrDefault(false)
}

fun openExportFile(context: Context, result: ExportResult): Boolean {
    return runCatching {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            result.file,
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, result.mimeType)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        true
    }.getOrDefault(false)
}

suspend fun saveExportFileToUri(context: Context, sourceFile: File, targetUri: Uri): Boolean =
    withContext(Dispatchers.IO) {
        runCatching {
            val out = context.contentResolver.openOutputStream(targetUri) ?: return@runCatching false
            out.use { outputStream ->
                sourceFile.inputStream().use { inputStream ->
                    inputStream.copyTo(outputStream)
                }
                outputStream.flush()
            }
            true
        }.getOrDefault(false)
    }
