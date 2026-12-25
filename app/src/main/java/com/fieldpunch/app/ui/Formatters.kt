package com.fieldpunch.app.ui

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

object Formatters {
    private val date: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE
    private val dateTime: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

    fun epochDay(value: Long?): String =
        value?.let { LocalDate.ofEpochDay(it).format(date) } ?: "No due date"

    fun timestamp(value: Long): String =
        dateTime.format(Instant.ofEpochMilli(value).atZone(ZoneId.systemDefault()))

    fun photoCount(count: Int): String = if (count == 1) "1 photo" else "$count photos"
}
