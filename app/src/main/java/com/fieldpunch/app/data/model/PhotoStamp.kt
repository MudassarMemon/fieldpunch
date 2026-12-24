package com.fieldpunch.app.data.model

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import java.io.File
import java.io.FileOutputStream
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.max

object PhotoStamp {
    fun formatTimestamp(
        millis: Long,
        zone: ZoneId = ZoneId.systemDefault(),
        locale: Locale = Locale.getDefault(),
    ): String {
        val zoned = Instant.ofEpochMilli(millis).atZone(zone)
        val dateTime = DateTimeFormatter.ofPattern("MMMM d, yyyy 'at' h:mm a", locale).format(zoned)
        val abbreviation = DateTimeFormatter.ofPattern("z", locale).format(zoned)
        return "$dateTime $abbreviation"
    }

    fun lines(
        metadata: PhotoMetadata,
        zone: ZoneId = ZoneId.systemDefault(),
        locale: Locale = Locale.getDefault(),
    ): List<String> {
        val lines = mutableListOf(formatTimestamp(metadata.capturedAtMillis, zone, locale))
        if (metadata.latitude != null && metadata.longitude != null) {
            lines += String.format(Locale.US, "%.5f, %.5f", metadata.latitude, metadata.longitude)
        }
        metadata.compassHeadingDegrees?.let { lines += CompassHeading.format(it) }
        return lines
    }

    fun hudLines(
        metadata: PhotoMetadata,
        zone: ZoneId = ZoneId.systemDefault(),
        locale: Locale = Locale.getDefault(),
    ): List<String> = lines(metadata, zone, locale)

    fun burnOnto(file: File, metadata: PhotoMetadata) {
        val source = BitmapFactory.decodeFile(file.absolutePath) ?: return
        val stamped = burn(source, metadata)
        FileOutputStream(file).use { out ->
            stamped.compress(Bitmap.CompressFormat.JPEG, 88, out)
        }
        if (stamped !== source) stamped.recycle()
        source.recycle()
    }

    fun burn(source: Bitmap, metadata: PhotoMetadata): Bitmap {
        val output = source.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(output)
        val lines = lines(metadata)
        val textSize = max(22f, output.width / 38f)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            this.textSize = textSize
            typeface = Typeface.DEFAULT_BOLD
        }
        val padding = textSize * 0.45f
        val lineHeight = textSize * 1.25f
        val textWidth = lines.maxOf { paint.measureText(it) }
        val boxWidth = textWidth + padding * 2
        val boxHeight = lineHeight * lines.size + padding * 2
        val left = output.width - boxWidth - padding
        val top = output.height - boxHeight - padding
        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#99000000") }
        canvas.drawRoundRect(RectF(left, top, left + boxWidth, top + boxHeight), padding, padding, bg)
        lines.forEachIndexed { index, line ->
            canvas.drawText(line, left + padding, top + padding + textSize + index * lineHeight, paint)
        }
        return output
    }
}
