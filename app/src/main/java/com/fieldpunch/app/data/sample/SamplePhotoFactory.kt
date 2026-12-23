package com.fieldpunch.app.data.sample

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import java.io.File
import java.io.FileOutputStream

object SamplePhotoFactory {
    fun writeJobsitePhoto(
        destination: File,
        title: String,
        subtitle: String,
        accent: Int,
        width: Int = 1200,
        height: Int = 900,
    ) {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.parseColor("#D9D3C5"))
        val wall = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#EFEAE0") }
        canvas.drawRect(0f, 0f, width.toFloat(), height * 0.62f, wall)
        val floor = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#B7B1A4") }
        canvas.drawRect(0f, height * 0.62f, width.toFloat(), height.toFloat(), floor)
        val stripe = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent }
        canvas.drawRect(0f, 0f, 28f, height.toFloat(), stripe)
        val tape = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F5C518") }
        canvas.drawRect(80f, height * 0.58f, width - 80f, height * 0.62f, tape)
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1F2933")
            textSize = 54f
            typeface = Typeface.DEFAULT_BOLD
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#374151")
            textSize = 34f
        }
        canvas.drawText(title, 64f, 120f, titlePaint)
        canvas.drawText(subtitle, 64f, 180f, subPaint)
        canvas.drawText("FieldPunch sample photo", 64f, height - 48f, subPaint)
        destination.parentFile?.mkdirs()
        FileOutputStream(destination).use { out ->
            val ok = bitmap.compress(Bitmap.CompressFormat.JPEG, 85, out)
            check(ok) { "Unable to compress sample photo" }
        }
        bitmap.recycle()
        check(destination.exists() && destination.length() > 0L) { "Sample photo was not written" }
    }
}
