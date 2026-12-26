package com.fieldpunch.app.export.pdf

import com.fieldpunch.app.data.db.PunchItemEntity
import com.fieldpunch.app.data.db.PunchItemWithPhotos
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class PdfExportFilterTest {
    @Test
    fun openAndInProgressFilterExcludesDraftsAndClosedItems() {
        val options = PdfExportOptions(openAndInProgressOnly = true, includeDrafts = true)
        assertThat(PdfReportExporter.matchesFilters(row("DRAFT"), options)).isFalse()
        assertThat(PdfReportExporter.matchesFilters(row("OPEN"), options)).isTrue()
        assertThat(PdfReportExporter.matchesFilters(row("IN_PROGRESS"), options)).isTrue()
        assertThat(PdfReportExporter.matchesFilters(row("CLOSED"), options)).isFalse()
    }

    @Test
    fun hideDraftsStillRemovesDraftsFromAllItemsExport() {
        val options = PdfExportOptions(openAndInProgressOnly = false, includeDrafts = false)
        assertThat(PdfReportExporter.matchesFilters(row("DRAFT"), options)).isFalse()
        assertThat(PdfReportExporter.matchesFilters(row("OPEN"), options)).isTrue()
        assertThat(PdfReportExporter.matchesFilters(row("CLOSED"), options)).isTrue()
    }

    private fun row(status: String) = PunchItemWithPhotos(
        item = PunchItemEntity(
            id = 1,
            projectId = 1,
            itemNumber = 1,
            title = "Item",
            trade = "General",
            priority = "MEDIUM",
            status = status,
            createdAt = 1,
            updatedAt = 1,
        ),
        photos = emptyList(),
    )
}
