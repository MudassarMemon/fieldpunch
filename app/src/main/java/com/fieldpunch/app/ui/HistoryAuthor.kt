package com.fieldpunch.app.ui

object HistoryAuthor {
    fun storedName(inspectorName: String): String = inspectorName.trim()

    fun visibleName(authorName: String): String? =
        authorName.trim().takeIf { it.isNotEmpty() }

    fun historyMeta(timestamp: String, kindLabel: String, authorName: String): String {
        val author = visibleName(authorName)
        return if (author == null) {
            "$timestamp · $kindLabel"
        } else {
            "$timestamp · $kindLabel · $author"
        }
    }
}
