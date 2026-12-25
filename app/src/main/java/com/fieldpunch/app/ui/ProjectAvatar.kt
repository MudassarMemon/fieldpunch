package com.fieldpunch.app.ui

object ProjectAvatar {
    val palette: List<Int> = listOf(
        0xFF0F766E.toInt(),
        0xFF1D4ED8.toInt(),
        0xFFB45309.toInt(),
        0xFFBE123C.toInt(),
        0xFF6D28D9.toInt(),
        0xFF047857.toInt(),
        0xFFC2410C.toInt(),
        0xFF0E7490.toInt(),
        0xFF9F1239.toInt(),
        0xFF365314.toInt(),
        0xFF1E3A8A.toInt(),
        0xFF7C2D12.toInt(),
    )

    fun letter(name: String): String {
        val first = name.trim().firstOrNull() ?: return "P"
        return first.uppercaseChar().toString()
    }

    fun color(projectId: Long, name: String): Int {
        val key = if (projectId != 0L) "id:$projectId" else "name:${name.trim()}"
        return palette[stableIndex(key, palette.size)]
    }

    fun stableIndex(key: String, modulo: Int): Int {
        require(modulo > 0) { "modulo must be positive" }
        var hash = 0
        key.forEach { ch -> hash = 31 * hash + ch.code }
        return (hash and 0x7fffffff) % modulo
    }
}
