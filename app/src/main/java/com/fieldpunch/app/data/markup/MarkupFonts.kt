package com.fieldpunch.app.data.markup

import android.graphics.Typeface

object MarkupFonts {
    const val SANS = "sans"
    const val SERIF = "serif"
    const val MONO = "mono"

    val all = listOf(
        "Sans" to SANS,
        "Serif" to SERIF,
        "Mono" to MONO,
    )

    fun normalize(value: String?): String = when (value?.lowercase()) {
        SERIF -> SERIF
        MONO -> MONO
        else -> SANS
    }

    fun typeface(font: String, bold: Boolean, italic: Boolean): Typeface {
        val family = when (normalize(font)) {
            SERIF -> Typeface.SERIF
            MONO -> Typeface.MONOSPACE
            else -> Typeface.SANS_SERIF
        }
        val style = when {
            bold && italic -> Typeface.BOLD_ITALIC
            bold -> Typeface.BOLD
            italic -> Typeface.ITALIC
            else -> Typeface.NORMAL
        }
        return Typeface.create(family, style)
    }
}
