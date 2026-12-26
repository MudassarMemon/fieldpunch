package com.fieldpunch.app.ui

object PunchTitles {
    const val UNTITLED_DRAFT = "Untitled draft"

    fun display(title: String): String = title.trim().ifBlank { UNTITLED_DRAFT }
}
