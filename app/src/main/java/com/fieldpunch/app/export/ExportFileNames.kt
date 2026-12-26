package com.fieldpunch.app.export

import com.fieldpunch.app.data.db.ProjectEntity
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

object ExportFileNames {
    private val stampFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss")

    fun uniqueExportFile(
        exportsDir: File,
        project: ProjectEntity,
        extension: String,
        now: LocalDateTime = LocalDateTime.now(),
    ): File {
        val stamp = now.format(stampFormat)
        val safe = project.name.replace(Regex("[^A-Za-z0-9._-]+"), "_").trim('_').ifBlank { "project" }
        var candidate = File(exportsDir, "FieldPunch_${safe}_$stamp.$extension")
        var suffix = 2
        while (candidate.exists()) {
            candidate = File(exportsDir, "FieldPunch_${safe}_${stamp}_$suffix.$extension")
            suffix++
        }
        return candidate
    }
}
