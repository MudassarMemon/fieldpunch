package com.fieldpunch.app.export.pdf

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.fieldpunch.app.data.db.PhotoEntity
import com.fieldpunch.app.data.db.ProjectEntity
import com.fieldpunch.app.data.db.PunchItemSubcontractorEntity
import com.fieldpunch.app.data.db.PunchItemWithPhotos
import com.fieldpunch.app.data.db.PunchUpdateWithPhotos
import com.fieldpunch.app.data.files.PhotoProcessor
import com.fieldpunch.app.data.model.CompassHeading
import com.fieldpunch.app.data.model.PunchPriority
import com.fieldpunch.app.data.model.PunchStatus
import com.fieldpunch.app.data.model.UpdateKind
import com.fieldpunch.app.data.repo.AppSettings
import com.fieldpunch.app.data.repo.FieldPunchRepository
import java.io.File
import java.io.OutputStream
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

data class PdfExportOptions(
    val openAndInProgressOnly: Boolean = false,
    val includeDrafts: Boolean = true,
    val tradeFilter: String? = null,
)

data class PdfExportResult(
    val pageCount: Int,
    val itemCount: Int,
    val byteCount: Long,
)

class PdfReportExporter(
    private val photoFileResolver: (projectId: Long, fileName: String) -> File,
) {
    fun export(
        project: ProjectEntity,
        items: List<PunchItemWithPhotos>,
        settings: AppSettings,
        logoFile: File?,
        options: PdfExportOptions,
        output: OutputStream,
        reportDate: LocalDate = LocalDate.now(),
    ): PdfExportResult {
        val filtered = items.filter { matchesFilters(it, options) }
        val pages = paginate(project, filtered, settings, logoFile, reportDate)
        val document = PdfDocument()
        try {
            pages.forEachIndexed { index, page ->
                val info = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, index + 1).create()
                val pdfPage = document.startPage(info)
                drawPage(pdfPage.canvas, page, index + 1, pages.size, project, settings, logoFile, reportDate, filtered)
                document.finishPage(pdfPage)
            }
            document.writeTo(output)
        } finally {
            document.close()
        }
        return PdfExportResult(pageCount = pages.size, itemCount = filtered.size, byteCount = 0)
    }

    private fun paginate(
        project: ProjectEntity,
        items: List<PunchItemWithPhotos>,
        settings: AppSettings,
        logoFile: File?,
        reportDate: LocalDate,
    ): List<PagePlan> {
        val pages = mutableListOf<PagePlan>()
        var current = PagePlan(includeCover = true)
        var y = coverHeight(project, settings, logoFile, reportDate, items)
        val contentBottom = PAGE_HEIGHT - MARGIN - FOOTER_HEIGHT

        fun newPage() {
            pages += current
            current = PagePlan(includeCover = false)
            y = MARGIN + CONTINUATION_HEADER
        }

        if (items.isEmpty()) {
            current.blocks += DrawBlock.EmptyMessage
            pages += current
            return pages
        }

        items.forEach { row ->
            sliceItem(row).forEach { slice ->
                val height = measureSlice(slice)
                if (y + height > contentBottom && current.blocks.isNotEmpty()) {
                    newPage()
                }
                if (y + height > contentBottom) {
                    splitOversizedSlice(slice, contentBottom - y).forEachIndexed { idx, piece ->
                        if (idx > 0) newPage()
                        current.blocks += DrawBlock.ItemSlice(piece)
                        y += measureSlice(piece) + ITEM_GAP
                    }
                } else {
                    current.blocks += DrawBlock.ItemSlice(slice)
                    y += height + ITEM_GAP
                }
            }
        }
        pages += current
        return pages
    }

    private fun sliceItem(row: PunchItemWithPhotos): List<ItemSlice> {
        val slices = mutableListOf<ItemSlice>()
        val photos = row.photos
        if (photos.isEmpty()) {
            slices += ItemSlice(row, emptyList(), emptyList(), continued = false, showDetails = true)
        } else {
            var remaining = photos
            var first = true
            while (remaining.isNotEmpty()) {
                val take = if (first) PHOTOS_FIRST_SLICE else PHOTOS_CONT_SLICE
                val chunk = remaining.take(take)
                remaining = remaining.drop(take)
                slices += ItemSlice(row, chunk, emptyList(), continued = !first, showDetails = first)
                first = false
            }
        }
        row.updates.forEach { update ->
            val updatePhotos = update.photos
            if (updatePhotos.isEmpty()) {
                slices += ItemSlice(row, emptyList(), listOf(update), continued = true, showDetails = false, historyOnly = true)
            } else {
                var remaining = updatePhotos
                var first = true
                while (remaining.isNotEmpty()) {
                    val chunk = remaining.take(PHOTOS_CONT_SLICE)
                    remaining = remaining.drop(chunk.size)
                    slices += ItemSlice(
                        row = row,
                        photos = chunk,
                        updates = if (first) listOf(update.copy(photos = emptyList())) else emptyList(),
                        continued = true,
                        showDetails = false,
                        historyOnly = true,
                        historyContinued = !first,
                    )
                    first = false
                }
            }
        }
        return slices
    }

    private fun splitOversizedSlice(slice: ItemSlice, available: Float): List<ItemSlice> {
        if (slice.photos.size <= 1 && slice.updates.size <= 1) return listOf(slice)
        val result = mutableListOf<ItemSlice>()
        var remainingPhotos = slice.photos
        var remainingUpdates = slice.updates
        var first = slice.showDetails
        var continued = slice.continued
        var budget = available
        while (remainingPhotos.isNotEmpty() || remainingUpdates.isNotEmpty()) {
            val photoTake = remainingPhotos.take(1)
            val updateTake = if (photoTake.isEmpty()) remainingUpdates.take(1) else emptyList()
            var takePhotos = photoTake.size
            while (takePhotos < remainingPhotos.size && takePhotos < PHOTOS_CONT_SLICE) {
                val next = slice.copy(
                    photos = remainingPhotos.take(takePhotos + 1),
                    updates = if (first) remainingUpdates else emptyList(),
                    continued = continued,
                    showDetails = first,
                )
                if (measureSlice(next) > budget) break
                takePhotos++
            }
            val chunkPhotos = remainingPhotos.take(takePhotos.coerceAtLeast(if (remainingPhotos.isEmpty()) 0 else 1))
            remainingPhotos = remainingPhotos.drop(chunkPhotos.size)
            val chunkUpdates = if (chunkPhotos.isEmpty()) remainingUpdates.take(1) else if (first) remainingUpdates else emptyList()
            if (chunkPhotos.isEmpty()) remainingUpdates = remainingUpdates.drop(chunkUpdates.size)
            else if (first) remainingUpdates = emptyList()
            result += slice.copy(
                photos = chunkPhotos,
                updates = chunkUpdates,
                continued = continued,
                showDetails = first,
                historyOnly = slice.historyOnly,
            )
            first = false
            continued = true
            budget = PAGE_HEIGHT - MARGIN - FOOTER_HEIGHT - MARGIN - CONTINUATION_HEADER
        }
        return result.ifEmpty { listOf(slice) }
    }

    private fun measureSlice(slice: ItemSlice): Float {
        var height = CARD_PADDING * 2
        if (slice.showDetails) {
            height += 22f
            height += 16f
            height += textHeight(tradeLine(slice.row), CONTENT_WIDTH - CARD_PADDING * 2, smallPaint()) + 4f
            height += textHeight(subLine(slice.row), CONTENT_WIDTH - CARD_PADDING * 2, smallPaint()) + 4f
            if (slice.row.item.notes.isNotBlank()) {
                height += textHeight(slice.row.item.notes, CONTENT_WIDTH - CARD_PADDING * 2, bodyPaint()) + 6f
            }
        } else if (!slice.historyOnly) {
            height += 18f
        } else {
            height += 18f
        }
        slice.updates.forEach { update ->
            height += textHeight(updateLine(update), CONTENT_WIDTH - CARD_PADDING * 2, smallPaint()) + 6f
        }
        if (slice.photos.isNotEmpty()) {
            val rows = (slice.photos.size + PHOTOS_PER_ROW - 1) / PHOTOS_PER_ROW
            height += 8f + rows * (THUMB_HEIGHT + CAPTION_HEIGHT + 6f)
        }
        return height
    }

    private fun coverHeight(
        project: ProjectEntity,
        settings: AppSettings,
        logoFile: File?,
        reportDate: LocalDate,
        items: List<PunchItemWithPhotos>,
    ): Float {
        var height = MARGIN
        height += if (logoFile?.exists() == true) 64f else 8f
        height += 28f
        height += 26f
        height += textHeight(project.siteAddress.ifBlank { "Site address not set" }, CONTENT_WIDTH, bodyPaint())
        height += 16f * 4
        height += 52f
        height += 18f
        return height
    }

    private fun drawPage(
        canvas: Canvas,
        page: PagePlan,
        pageNumber: Int,
        pageCount: Int,
        project: ProjectEntity,
        settings: AppSettings,
        logoFile: File?,
        reportDate: LocalDate,
        items: List<PunchItemWithPhotos>,
    ) {
        canvas.drawColor(Color.WHITE)
        var y = MARGIN
        if (page.includeCover) {
            y = drawCover(canvas, project, settings, logoFile, reportDate, items, y)
        } else {
            y = drawContinuationHeader(canvas, project, y)
        }
        page.blocks.forEach { block ->
            when (block) {
                DrawBlock.EmptyMessage -> {
                    canvas.drawText("No punch items match the selected export filters.", MARGIN, y + 20f, bodyPaint())
                    y += 36f
                }
                is DrawBlock.ItemSlice -> {
                    val height = measureSlice(block.slice)
                    drawItemCard(canvas, block.slice, y, height)
                    y += height + ITEM_GAP
                }
            }
        }
        drawFooter(canvas, pageNumber, pageCount)
    }

    private fun drawCover(
        canvas: Canvas,
        project: ProjectEntity,
        settings: AppSettings,
        logoFile: File?,
        reportDate: LocalDate,
        items: List<PunchItemWithPhotos>,
        startY: Float,
    ): Float {
        var y = startY
        val logo = logoFile?.takeIf { it.exists() }?.let { PhotoProcessor.decodeSampled(it, 256) }
        if (logo != null) {
            val dest = RectF(MARGIN, y, MARGIN + 56f, y + 56f)
            canvas.drawBitmap(logo, null, dest, Paint(Paint.FILTER_BITMAP_FLAG))
            logo.recycle()
            y += 64f
        }
        val company = settings.companyName.ifBlank { "FieldPunch" }
        canvas.drawText(company, MARGIN, y + 18f, titlePaint())
        y += 28f
        canvas.drawText(project.name, MARGIN, y + 16f, headingPaint())
        y += 24f
        y = drawWrapped(canvas, project.siteAddress.ifBlank { "Site address not set" }, MARGIN, y, CONTENT_WIDTH, bodyPaint())
        y += 6f
        canvas.drawText("Client / GC: ${project.clientName.ifBlank { "—" }}", MARGIN, y + 12f, bodyPaint())
        y += 16f
        canvas.drawText("Project code: ${project.projectCode.ifBlank { "—" }}", MARGIN, y + 12f, bodyPaint())
        y += 16f
        canvas.drawText("Inspector / PM: ${settings.inspectorName.ifBlank { "—" }}", MARGIN, y + 12f, bodyPaint())
        y += 16f
        canvas.drawText("Report date: ${reportDate.format(DateTimeFormatter.ISO_LOCAL_DATE)}", MARGIN, y + 12f, bodyPaint())
        y += 22f

        val counts = FieldPunchRepository.countsFor(items.map { it.item })
        val boxWidth = (CONTENT_WIDTH - 18f) / 4f
        drawKpi(canvas, MARGIN, y, boxWidth, "Total", counts.total.toString(), Color.parseColor("#1F2933"))
        drawKpi(canvas, MARGIN + boxWidth + 6f, y, boxWidth, "Open / Draft", (counts.open + counts.draft).toString(), Color.parseColor("#B45309"))
        drawKpi(canvas, MARGIN + (boxWidth + 6f) * 2, y, boxWidth, "Active", counts.inProgress.toString(), Color.parseColor("#1D4ED8"))
        drawKpi(canvas, MARGIN + (boxWidth + 6f) * 3, y, boxWidth, "Closed", counts.closed.toString(), Color.parseColor("#2F6B4F"))
        y += 58f
        canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, rulePaint())
        return y + 12f
    }

    private fun drawContinuationHeader(canvas: Canvas, project: ProjectEntity, startY: Float): Float {
        canvas.drawText("${project.name} — Punch Report", MARGIN, startY + 14f, headingPaint())
        canvas.drawLine(MARGIN, startY + 22f, PAGE_WIDTH - MARGIN, startY + 22f, rulePaint())
        return startY + CONTINUATION_HEADER
    }

    private fun drawKpi(canvas: Canvas, x: Float, y: Float, width: Float, label: String, value: String, color: Int) {
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = Color.parseColor("#F4F1EC") }
        canvas.drawRoundRect(RectF(x, y, x + width, y + 46f), 6f, 6f, fill)
        val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            textSize = 16f
            typeface = Typeface.DEFAULT_BOLD
        }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = Color.parseColor("#4B5563")
            textSize = 9f
        }
        canvas.drawText(value, x + 8f, y + 20f, valuePaint)
        canvas.drawText(label, x + 8f, y + 36f, labelPaint)
    }

    private fun drawItemCard(canvas: Canvas, slice: ItemSlice, top: Float, height: Float) {
        val rect = RectF(MARGIN, top, PAGE_WIDTH - MARGIN, top + height)
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FBFAF7") }
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#D6D1C7")
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }
        canvas.drawRoundRect(rect, 8f, 8f, fill)
        canvas.drawRoundRect(rect, 8f, 8f, stroke)

        var y = top + CARD_PADDING
        val item = slice.row.item
        val textWidth = CONTENT_WIDTH - CARD_PADDING * 2
        if (slice.showDetails) {
            val title = "#${item.itemNumber}  ${com.fieldpunch.app.ui.PunchTitles.display(item.title)}"
            canvas.drawText(ellipsize(title, textWidth - 150f, headingPaint()), MARGIN + CARD_PADDING, y + 14f, headingPaint())
            drawBadge(canvas, PAGE_WIDTH - MARGIN - CARD_PADDING - 148f, y, PunchStatus.fromStorage(item.status).label, statusColor(item.status))
            drawBadge(canvas, PAGE_WIDTH - MARGIN - CARD_PADDING - 72f, y, PunchPriority.fromStorage(item.priority).label, priorityColor(item.priority))
            y += 22f
            canvas.drawText("Location: ${item.location.ifBlank { "—" }}    Due: ${item.dueDateEpochDay?.let { LocalDate.ofEpochDay(it).format(DateTimeFormatter.ISO_LOCAL_DATE) } ?: "—"}", MARGIN + CARD_PADDING, y + 12f, smallPaint())
            y += 16f
            y = drawWrapped(canvas, tradeLine(slice.row), MARGIN + CARD_PADDING, y, textWidth, smallPaint())
            y += 2f
            y = drawWrapped(canvas, subLine(slice.row), MARGIN + CARD_PADDING, y, textWidth, smallPaint())
            y += 2f
            if (item.notes.isNotBlank()) {
                y = drawWrapped(canvas, item.notes, MARGIN + CARD_PADDING, y, textWidth, bodyPaint())
                y += 4f
            }
        } else if (slice.historyOnly) {
            val label = if (slice.historyContinued) {
                "#${item.itemNumber}  ${com.fieldpunch.app.ui.PunchTitles.display(item.title)} — history continued"
            } else {
                "#${item.itemNumber}  ${com.fieldpunch.app.ui.PunchTitles.display(item.title)} — updates & history"
            }
            canvas.drawText(ellipsize(label, textWidth, headingPaint()), MARGIN + CARD_PADDING, y + 12f, headingPaint())
            y += 18f
        } else {
            canvas.drawText("#${item.itemNumber}  ${com.fieldpunch.app.ui.PunchTitles.display(item.title)} (continued)", MARGIN + CARD_PADDING, y + 12f, headingPaint())
            y += 18f
        }
        slice.updates.forEach { update ->
            y = drawWrapped(canvas, updateLine(update), MARGIN + CARD_PADDING, y, textWidth, smallPaint())
            y += 4f
        }
        if (slice.photos.isNotEmpty()) {
            y += 6f
            slice.photos.chunked(PHOTOS_PER_ROW).forEach { rowPhotos ->
                rowPhotos.forEachIndexed { index, photo ->
                    val x = MARGIN + CARD_PADDING + index * (THUMB_WIDTH + 8f)
                    drawThumb(canvas, photo, x, y)
                }
                y += THUMB_HEIGHT + CAPTION_HEIGHT + 6f
            }
        }
    }

    private fun drawThumb(canvas: Canvas, photo: PhotoEntity, x: Float, y: Float) {
        val dest = RectF(x, y, x + THUMB_WIDTH, y + THUMB_HEIGHT)
        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#E7E2D8") }
        canvas.drawRoundRect(dest, 4f, 4f, bg)
        val file = photoFileResolver(photo.projectId, photo.fileName)
        val bitmap = PhotoProcessor.decodeSampled(file, 480)
        if (bitmap != null) {
            val fitted = PdfThumbFit.fitCenter(bitmap.width.toFloat(), bitmap.height.toFloat(), dest)
            canvas.drawBitmap(bitmap, null, fitted, Paint(Paint.FILTER_BITMAP_FLAG))
            bitmap.recycle()
        }
        val captionPaint = smallPaint()
        var lineY = y + THUMB_HEIGHT + 10f
        val caption = buildString {
            append(photo.tag.lowercase().replaceFirstChar { it.titlecase() })
            if (photo.caption.isNotBlank()) {
                append(" · ")
                append(photo.caption)
            }
        }
        canvas.drawText(ellipsize(caption, THUMB_WIDTH, captionPaint), x, lineY, captionPaint)
        lineY += 10f
        canvas.drawText(ellipsize(timestamp(photo.capturedAtMillis), THUMB_WIDTH, captionPaint), x, lineY, captionPaint)
        lineY += 10f
        val gps = if (photo.latitude != null && photo.longitude != null) {
            String.format(Locale.US, "%.5f, %.5f", photo.latitude, photo.longitude)
        } else {
            "GPS unavailable"
        }
        val heading = photo.compassHeadingDegrees?.let { CompassHeading.format(it) } ?: "Heading unavailable"
        canvas.drawText(ellipsize("$gps  ·  $heading", THUMB_WIDTH, captionPaint), x, lineY, captionPaint)
    }

    private fun drawBadge(canvas: Canvas, x: Float, y: Float, text: String, color: Int) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
        val width = 70f
        canvas.drawRoundRect(RectF(x, y, x + width, y + 16f), 8f, 8f, paint)
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = Color.WHITE
            textSize = 7.5f
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(ellipsize(text, width - 6f, textPaint), x + width / 2f, y + 11.5f, textPaint)
    }

    private fun drawFooter(canvas: Canvas, pageNumber: Int, pageCount: Int) {
        val y = PAGE_HEIGHT - MARGIN + 4f
        canvas.drawLine(MARGIN, PAGE_HEIGHT - MARGIN - 8f, PAGE_WIDTH - MARGIN, PAGE_HEIGHT - MARGIN - 8f, rulePaint())
        val paint = smallPaint()
        canvas.drawText("FieldPunch  ·  Offline punch report  ·  No watermark", MARGIN, y, paint)
        val pageLabel = "Page $pageNumber of $pageCount"
        val width = paint.measureText(pageLabel)
        canvas.drawText(pageLabel, PAGE_WIDTH - MARGIN - width, y, paint)
    }

    private fun drawWrapped(
        canvas: Canvas,
        text: String,
        x: Float,
        y: Float,
        width: Float,
        paint: TextPaint,
    ): Float {
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width.toInt())
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setIncludePad(false)
            .build()
        canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
        return y + layout.height
    }

    private fun textHeight(text: String, width: Float, paint: TextPaint): Float {
        if (text.isBlank()) return 0f
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width.toInt())
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setIncludePad(false)
            .build()
        return layout.height.toFloat()
    }

    private fun ellipsize(text: String, maxWidth: Float, paint: Paint): String {
        if (paint.measureText(text) <= maxWidth) return text
        var end = text.length
        while (end > 0 && paint.measureText(text.substring(0, end) + "…") > maxWidth) {
            end--
        }
        return text.substring(0, end) + "…"
    }

    private fun tradeLine(row: PunchItemWithPhotos): String {
        val trades = row.trades.ifEmpty { listOf(row.item.trade) }
        return "Trades: ${trades.joinToString(", ")}"
    }

    private fun subLine(row: PunchItemWithPhotos): String {
        if (row.subcontractors.isEmpty()) {
            return "Subcontractors: ${row.item.assignee.ifBlank { "—" }}"
        }
        val parts = row.subcontractors.joinToString("   ") { sub ->
            val mark = if (sub.isCompleted) "[✓]" else "[ ]"
            "$mark ${sub.subcontractorName}"
        }
        return "Subcontractors: $parts    ${FieldPunchRepository.partialCompletionLabel(row.subcontractors)}"
    }

    private fun updateLine(update: PunchUpdateWithPhotos): String {
        val kind = UpdateKind.fromStorage(update.update.kind).label
        val author = com.fieldpunch.app.ui.HistoryAuthor.visibleName(update.update.authorName)
        return if (author == null) {
            "${timestamp(update.update.createdAt)}  ·  $kind  ·  ${update.update.body}"
        } else {
            "${timestamp(update.update.createdAt)}  ·  $kind  ·  $author  ·  ${update.update.body}"
        }
    }

    private fun timestamp(value: Long): String =
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").format(Instant.ofEpochMilli(value).atZone(ZoneId.systemDefault()))

    private fun statusColor(status: String): Int = when (PunchStatus.fromStorage(status)) {
        PunchStatus.DRAFT -> Color.parseColor("#6B7280")
        PunchStatus.OPEN -> Color.parseColor("#B45309")
        PunchStatus.IN_PROGRESS -> Color.parseColor("#1D4ED8")
        PunchStatus.CLOSED -> Color.parseColor("#2F6B4F")
    }

    private fun priorityColor(priority: String): Int = when (PunchPriority.fromStorage(priority)) {
        PunchPriority.LOW -> Color.parseColor("#4B5563")
        PunchPriority.MEDIUM -> Color.parseColor("#1D4ED8")
        PunchPriority.HIGH -> Color.parseColor("#B45309")
        PunchPriority.URGENT -> Color.parseColor("#B91C1C")
    }

    private fun titlePaint() = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#1F2933")
        textSize = 18f
        typeface = Typeface.DEFAULT_BOLD
    }

    private fun headingPaint() = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#1F2933")
        textSize = 12f
        typeface = Typeface.DEFAULT_BOLD
    }

    private fun bodyPaint() = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#1F2933")
        textSize = 10f
    }

    private fun smallPaint() = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#4B5563")
        textSize = 8.5f
    }

    private fun rulePaint() = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#D6D1C7")
        strokeWidth = 1f
    }

    private data class PagePlan(
        val includeCover: Boolean,
        val blocks: MutableList<DrawBlock> = mutableListOf(),
    )

    private sealed class DrawBlock {
        data object EmptyMessage : DrawBlock()
        data class ItemSlice(val slice: PdfReportExporter.ItemSlice) : DrawBlock()
    }

    data class ItemSlice(
        val row: PunchItemWithPhotos,
        val photos: List<PhotoEntity>,
        val updates: List<PunchUpdateWithPhotos>,
        val continued: Boolean,
        val showDetails: Boolean,
        val historyOnly: Boolean = false,
        val historyContinued: Boolean = false,
    )

    companion object {
        const val PAGE_WIDTH = 612
        const val PAGE_HEIGHT = 792
        private const val MARGIN = 36f
        private const val FOOTER_HEIGHT = 28f
        private const val CONTINUATION_HEADER = 32f
        private const val CONTENT_WIDTH = PAGE_WIDTH - MARGIN * 2
        private const val CARD_PADDING = 10f
        private const val ITEM_GAP = 8f
        private const val THUMB_WIDTH = 160f
        private const val THUMB_HEIGHT = 110f
        private const val CAPTION_HEIGHT = 34f
        private const val PHOTOS_PER_ROW = 3
        private const val PHOTOS_FIRST_SLICE = 3
        private const val PHOTOS_CONT_SLICE = 6

        fun matchesFilters(row: PunchItemWithPhotos, options: PdfExportOptions): Boolean {
            val status = PunchStatus.fromStorage(row.item.status)
            if (!options.includeDrafts && status == PunchStatus.DRAFT) return false
            val statusOk = !options.openAndInProgressOnly ||
                status == PunchStatus.OPEN ||
                status == PunchStatus.IN_PROGRESS
            val trades = row.trades.ifEmpty { row.item.trade.split(",").map { it.trim() } }
            val tradeOk = options.tradeFilter.isNullOrBlank() ||
                trades.any { it == options.tradeFilter } ||
                row.item.trade == options.tradeFilter
            return statusOk && tradeOk
        }
    }
}
