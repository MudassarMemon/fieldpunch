package com.fieldpunch.app.export.csv

import com.fieldpunch.app.data.db.PhotoEntity
import com.fieldpunch.app.data.db.ProjectEntity
import com.fieldpunch.app.data.db.PunchItemEntity
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class CsvExporterTest {
    @Test
    fun escapeFollowsRfc4180() {
        assertThat(CsvExporter.escape("plain")).isEqualTo("plain")
        assertThat(CsvExporter.escape("a,b")).isEqualTo("\"a,b\"")
        assertThat(CsvExporter.escape("say \"hello\"")).isEqualTo("\"say \"\"hello\"\"\"")
        assertThat(CsvExporter.escape("line1\nline2")).isEqualTo("\"line1\nline2\"")
        assertThat(CsvExporter.escape("line1\r\nline2")).isEqualTo("\"line1\r\nline2\"")
    }

    @Test
    fun exportPreservesColumnsAndEscapesSpecialCharacters() {
        val project = ProjectEntity(
            id = 1,
            name = "Harbor, TI",
            siteAddress = "1 Main",
            clientName = "GC",
            projectCode = "H-1",
            notes = "",
            createdAt = 1_700_000_000_000,
            updatedAt = 1_700_000_000_000,
        )
        val item = PunchItemEntity(
            id = 9,
            projectId = 1,
            itemNumber = 1,
            title = "Door \"A\" stuck",
            location = "Lobby, east",
            trade = "Doors & Hardware",
            priority = "HIGH",
            status = "PARTIALLY_COMPLETED",
            assignee = "Pacific Door, Brightline",
            dueDateEpochDay = 20_000,
            notes = "Check latch\nand closer",
            createdAt = 1_700_000_000_000,
            updatedAt = 1_700_000_100_000,
        )
        val photos = mapOf(
            9L to listOf(
                PhotoEntity(
                    id = 1,
                    projectId = 1,
                    punchItemId = 9,
                    fileName = "a.jpg",
                    tag = "ISSUE",
                    caption = "one",
                    sortOrder = 0,
                    createdAt = 1,
                    capturedAtMillis = 1_700_000_000_000,
                    latitude = 45.5123,
                    longitude = -122.6784,
                    compassHeadingDegrees = 315f,
                    markupJson = "[{\"type\":\"oval\"}]",
                ),
                PhotoEntity(
                    id = 2,
                    projectId = 1,
                    punchItemId = 9,
                    fileName = "b.jpg",
                    tag = "BEFORE",
                    caption = "two",
                    sortOrder = 1,
                    createdAt = 1,
                ),
            ),
        )
        val trades = mapOf(9L to listOf("Doors & Hardware", "Carpentry"))
        val subs = mapOf(
            9L to listOf(
                com.fieldpunch.app.data.db.PunchItemSubcontractorEntity(9, "Pacific Door", true, 10L),
                com.fieldpunch.app.data.db.PunchItemSubcontractorEntity(9, "Brightline", false, null),
            ),
        )

        val csv = CsvExporter.export(project, listOf(item), photos, trades, subs, mapOf(9L to 3))
        val lines = csv.split("\r\n").filter { it.isNotEmpty() }
        assertThat(lines).hasSize(2)
        assertThat(lines[0]).isEqualTo(CsvExporter.HEADERS.joinToString(","))

        val parsed = parseCsvLine(lines[1] + if (item.notes.contains('\n')) "" else "")
        // The notes field contains a newline, so RFC 4180 keeps the record across physical lines.
        val records = parseCsv(csv)
        assertThat(records).hasSize(2)
        assertThat(records[0]).containsExactlyElementsIn(CsvExporter.HEADERS).inOrder()
        assertThat(records[1]).hasSize(CsvExporter.HEADERS.size)
        assertThat(records[1][0]).isEqualTo("Harbor, TI")
        assertThat(records[1][1]).isEqualTo("1")
        assertThat(records[1][2]).isEqualTo("Door \"A\" stuck")
        assertThat(records[1][3]).isEqualTo("Lobby, east")
        assertThat(records[1][4]).isEqualTo("Doors & Hardware; Carpentry")
        assertThat(records[1][6]).isEqualTo("In Progress")
        assertThat(records[1][7]).isEqualTo("Pacific Door [done]; Brightline [open]")
        assertThat(records[1][9]).isEqualTo("Check latch\nand closer")
        assertThat(records[1][10]).isEqualTo("2")
        assertThat(records[1][11]).contains("NW 315°")
        assertThat(records[1][12]).isEqualTo("3")
        assertThat(parsed).isNotNull()
    }

    @Test
    fun exportIncludesDraftStatus() {
        val project = ProjectEntity(id = 1, name = "Drafts", createdAt = 1, updatedAt = 1)
        val item = PunchItemEntity(
            id = 2,
            projectId = 1,
            itemNumber = 1,
            title = "Draft item",
            status = "DRAFT",
            createdAt = 1,
            updatedAt = 1,
        )
        val csv = CsvExporter.export(project, listOf(item), emptyMap())
        assertThat(csv).contains("Draft")
    }

    @Test
    fun untitledDraftExportsDisplayTitle() {
        val project = ProjectEntity(id = 1, name = "Drafts", createdAt = 1, updatedAt = 1)
        val item = PunchItemEntity(
            id = 3,
            projectId = 1,
            itemNumber = 2,
            title = "",
            status = "DRAFT",
            createdAt = 1,
            updatedAt = 1,
        )
        val csv = CsvExporter.export(project, listOf(item), emptyMap())
        assertThat(csv).contains("Untitled draft")
    }

    private fun parseCsv(text: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val current = mutableListOf<String>()
        val field = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < text.length) {
            val c = text[i]
            when {
                inQuotes && c == '"' && i + 1 < text.length && text[i + 1] == '"' -> {
                    field.append('"')
                    i++
                }
                c == '"' -> inQuotes = !inQuotes
                !inQuotes && c == ',' -> {
                    current += field.toString()
                    field.clear()
                }
                !inQuotes && c == '\r' && i + 1 < text.length && text[i + 1] == '\n' -> {
                    current += field.toString()
                    field.clear()
                    rows += current.toList()
                    current.clear()
                    i++
                }
                !inQuotes && c == '\n' -> {
                    current += field.toString()
                    field.clear()
                    rows += current.toList()
                    current.clear()
                }
                else -> field.append(c)
            }
            i++
        }
        if (field.isNotEmpty() || current.isNotEmpty()) {
            current += field.toString()
            rows += current.toList()
        }
        return rows
    }

    private fun parseCsvLine(line: String): List<String> = parseCsv("$line\r\n").first()
}
