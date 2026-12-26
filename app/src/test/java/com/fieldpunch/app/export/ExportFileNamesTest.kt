package com.fieldpunch.app.export

import com.fieldpunch.app.data.db.ProjectEntity
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.time.LocalDateTime

class ExportFileNamesTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val project = ProjectEntity(
        id = 1,
        name = "Riverside TI",
        siteAddress = "",
        clientName = "",
        projectCode = "",
        notes = "",
        createdAt = 1,
        updatedAt = 1,
    )

    @Test
    fun sameDayExportsKeepDistinctTimestampedNames() {
        val dir = folder.newFolder("exports")
        val first = ExportFileNames.uniqueExportFile(
            dir,
            project,
            "pdf",
            LocalDateTime.of(2026, 12, 26, 9, 15, 1),
        )
        first.writeText("one")
        val second = ExportFileNames.uniqueExportFile(
            dir,
            project,
            "pdf",
            LocalDateTime.of(2026, 12, 26, 9, 15, 1),
        )
        assertThat(first.name).isEqualTo("FieldPunch_Riverside_TI_20261226_091501.pdf")
        assertThat(second.name).isEqualTo("FieldPunch_Riverside_TI_20261226_091501_2.pdf")
        assertThat(second.exists()).isFalse()
        val later = ExportFileNames.uniqueExportFile(
            dir,
            project,
            "csv",
            LocalDateTime.of(2026, 12, 26, 16, 2, 3),
        )
        assertThat(later.name).isEqualTo("FieldPunch_Riverside_TI_20261226_160203.csv")
    }
}
