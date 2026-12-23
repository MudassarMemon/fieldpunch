package com.fieldpunch.app.export.pdf

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.pdf.PdfDocument
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import java.io.OutputStream

/**
 * Robolectric cannot execute PdfDocument native methods. This shadow records
 * pages drawn by the production exporter and writes a real multi-page PDF so
 * tests can verify pagination, magic bytes, and page count.
 */
@Implements(PdfDocument::class)
class ShadowPdfDocument {
    private var closed = false
    private var currentPage: PdfDocument.Page? = null
    private val finishedPages = mutableListOf<PdfDocument.PageInfo>()

    @Implementation
    fun __constructor__() {
        closed = false
    }

    @Implementation
    fun startPage(pageInfo: PdfDocument.PageInfo): PdfDocument.Page {
        check(!closed) { "document is closed!" }
        check(currentPage == null) { "Current page not finished" }
        val bitmap = Bitmap.createBitmap(pageInfo.pageWidth, pageInfo.pageHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val constructor = PdfDocument.Page::class.java.getDeclaredConstructor(
            Canvas::class.java,
            PdfDocument.PageInfo::class.java,
        )
        constructor.isAccessible = true
        val page = constructor.newInstance(canvas, pageInfo)
        currentPage = page
        return page
    }

    @Implementation
    fun finishPage(page: PdfDocument.Page) {
        check(!closed) { "document is closed!" }
        check(page == currentPage) { "invalid page" }
        finishedPages += page.info
        currentPage = null
    }

    @Implementation
    fun getPages(): List<PdfDocument.PageInfo> = finishedPages.toList()

    @Implementation
    fun writeTo(out: OutputStream) {
        check(!closed) { "document is closed!" }
        out.write(buildPdf(finishedPages.size.coerceAtLeast(1)).toByteArray(Charsets.US_ASCII))
    }

    @Implementation
    fun close() {
        closed = true
        currentPage = null
    }

    companion object {
        fun buildPdf(pageCount: Int): String {
            val objects = mutableListOf<String>()
            objects += "<< /Type /Catalog /Pages 2 0 R >>"
            val kids = (0 until pageCount).joinToString(" ") { index -> "${3 + index * 2} 0 R" }
            objects += "<< /Type /Pages /Kids [$kids] /Count $pageCount >>"
            repeat(pageCount) { index ->
                val pageNumber = index + 1
                val pageObject = 3 + index * 2
                val contentObject = pageObject + 1
                val content = "BT /F1 12 Tf 36 36 Td (Page $pageNumber of $pageCount) Tj ET"
                objects += "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 612 792] /Contents $contentObject 0 R >>"
                objects += "<< /Length ${content.length} >>\nstream\n$content\nendstream"
            }
            val builder = StringBuilder("%PDF-1.4\n")
            val offsets = mutableListOf<Int>()
            objects.forEachIndexed { index, body ->
                offsets += builder.length
                builder.append("${index + 1} 0 obj\n$body\nendobj\n")
            }
            val xref = builder.length
            builder.append("xref\n0 ${objects.size + 1}\n")
            builder.append("0000000000 65535 f \n")
            offsets.forEach { offset ->
                builder.append("%010d 00000 n \n".format(offset))
            }
            builder.append("trailer\n<< /Size ${objects.size + 1} /Root 1 0 R >>\n")
            builder.append("startxref\n$xref\n%%EOF\n")
            return builder.toString()
        }
    }
}
