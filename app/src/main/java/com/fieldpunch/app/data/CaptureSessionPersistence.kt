package com.fieldpunch.app.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.UUID

/**
 * Persists an active [CaptureSessionState] atomically to a small JSON file so unsaved
 * captured photos survive OS process death and can be resumed or discarded on restart.
 */
class CaptureSessionPersistence(private val file: File) {

    constructor(context: Context) : this(File(context.filesDir, DEFAULT_FILE_NAME))

    fun save(session: CaptureSessionState?) {
        if (session == null || session.photos.isEmpty()) {
            clear()
            return
        }
        val payload = encodeCaptureSession(session)
        val parent = file.parentFile
        if (parent != null && !parent.exists()) {
            parent.mkdirs()
        }
        val tempFile = File(
            parent ?: file.absoluteFile.parentFile,
            ".tmp_${UUID.randomUUID().toString().take(8)}_${file.name}",
        )
        try {
            FileOutputStream(tempFile).use { out ->
                out.write(payload.toByteArray(Charsets.UTF_8))
                out.flush()
            }
            if (!tempFile.renameTo(file)) {
                if (file.exists()) file.delete()
                if (!tempFile.renameTo(file)) {
                    throw IOException("Failed to atomically persist capture session")
                }
            }
        } catch (e: Exception) {
            runCatching { tempFile.delete() }
            throw e
        }
    }

    fun loadValid(): CaptureSessionState? {
        if (!file.exists()) return null
        val decoded = runCatching {
            decodeCaptureSession(file.readText(Charsets.UTF_8))
        }.getOrNull()
        if (decoded == null) {
            clear()
            return null
        }
        val validPhotos = decoded.photos.mapNotNull { sp ->
            val origExists = sp.originalPath.isNotBlank() && File(sp.originalPath).exists()
            val dispExists = sp.displayPath.isNotBlank() && File(sp.displayPath).exists()
            when {
                origExists && dispExists -> sp
                origExists -> sp.copy(displayPath = sp.originalPath)
                dispExists -> sp.copy(originalPath = sp.displayPath)
                else -> null
            }
        }
        if (validPhotos.isEmpty()) {
            clear()
            return null
        }
        return decoded.copy(photos = validPhotos)
    }

    fun clear() {
        runCatching {
            if (file.exists()) file.delete()
        }
    }

    companion object {
        const val DEFAULT_FILE_NAME = "pending_capture_session.json"
    }
}

fun encodeCaptureSession(session: CaptureSessionState): String {
    val root = JSONObject()
    root.put("projectId", session.projectId)
    if (session.attachToItemId != null) {
        root.put("attachToItemId", session.attachToItemId)
    } else {
        root.put("attachToItemId", JSONObject.NULL)
    }
    if (session.rewalkItemId != null) {
        root.put("rewalkItemId", session.rewalkItemId)
    } else {
        root.put("rewalkItemId", JSONObject.NULL)
    }
    val photosArr = JSONArray()
    for (sp in session.photos) {
        val obj = JSONObject()
        obj.put("id", sp.id)
        obj.put("originalPath", sp.originalPath)
        obj.put("displayPath", sp.displayPath)
        obj.put("tag", sp.tag.name)
        obj.put("caption", sp.caption)
        obj.put("markupJson", sp.markupJson)
        val meta = sp.metadata
        if (meta.capturedAtMillis != null) obj.put("capturedAtMillis", meta.capturedAtMillis)
        if (meta.latitude != null) obj.put("latitude", meta.latitude)
        if (meta.longitude != null) obj.put("longitude", meta.longitude)
        if (meta.compassHeadingDegrees != null) obj.put("compassHeadingDegrees", meta.compassHeadingDegrees.toDouble())
        photosArr.put(obj)
    }
    root.put("photos", photosArr)
    return root.toString()
}

fun decodeCaptureSession(json: String?): CaptureSessionState? {
    if (json.isNullOrBlank()) return null
    return runCatching {
        val root = JSONObject(json)
        if (!root.has("projectId")) return@runCatching null
        val projectId = root.getLong("projectId")
        val attachToItemId = if (root.has("attachToItemId") && !root.isNull("attachToItemId")) {
            root.getLong("attachToItemId")
        } else null
        val rewalkItemId = if (root.has("rewalkItemId") && !root.isNull("rewalkItemId")) {
            root.getLong("rewalkItemId")
        } else null
        val arr = root.optJSONArray("photos") ?: JSONArray()
        val photos = List(arr.length()) { idx ->
            val obj = arr.getJSONObject(idx)
            SessionPhoto(
                id = obj.optString("id", ""),
                originalPath = obj.optString("originalPath", ""),
                displayPath = obj.optString("displayPath", ""),
                tag = PhotoTag.parse(obj.optString("tag", PhotoTag.ISSUE.name)),
                caption = obj.optString("caption", ""),
                metadata = PhotoMetadata(
                    capturedAtMillis = if (obj.has("capturedAtMillis") && !obj.isNull("capturedAtMillis")) {
                        obj.getLong("capturedAtMillis")
                    } else null,
                    latitude = if (obj.has("latitude") && !obj.isNull("latitude")) {
                        obj.getDouble("latitude")
                    } else null,
                    longitude = if (obj.has("longitude") && !obj.isNull("longitude")) {
                        obj.getDouble("longitude")
                    } else null,
                    compassHeadingDegrees = if (obj.has("compassHeadingDegrees") && !obj.isNull("compassHeadingDegrees")) {
                        obj.getDouble("compassHeadingDegrees").toFloat()
                    } else null,
                ),
                markupJson = obj.optString("markupJson", "[]"),
            )
        }.filter { it.id.isNotBlank() && (it.originalPath.isNotBlank() || it.displayPath.isNotBlank()) }

        CaptureSessionState(
            projectId = projectId,
            attachToItemId = attachToItemId,
            rewalkItemId = rewalkItemId,
            photos = photos,
        )
    }.getOrNull()
}
