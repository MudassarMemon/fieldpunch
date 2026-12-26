package com.fieldpunch.app.data.files

import android.content.Context
import android.net.Uri
import java.io.File
import java.util.UUID

class PhotoStorage(private val context: Context) {
    fun projectsRoot(): File = File(context.filesDir, "projects").apply { mkdirs() }

    fun projectDir(projectId: Long): File = File(projectsRoot(), projectId.toString())

    fun photosDir(projectId: Long): File = File(projectDir(projectId), "photos")

    fun photoFile(projectId: Long, fileName: String): File = File(photosDir(projectId), fileName)

    fun coverFile(projectId: Long, fileName: String = "cover.jpg"): File =
        File(projectDir(projectId).apply { mkdirs() }, fileName.ifBlank { "cover.jpg" })

    fun ensurePhotosDir(projectId: Long): File = photosDir(projectId).apply { mkdirs() }

    fun brandingDir(): File = File(context.filesDir, "branding").apply { mkdirs() }

    fun logoFile(): File = File(brandingDir(), "company_logo.jpg")

    fun exportsDir(): File = File(context.filesDir, "exports").apply { mkdirs() }

    fun cameraCacheDir(): File = File(context.cacheDir, "camera").apply { mkdirs() }

    fun newCameraCaptureFile(): File = File(cameraCacheDir(), "capture_${UUID.randomUUID()}.jpg")

    fun sessionDir(): File = File(context.cacheDir, "session").apply { mkdirs() }

    fun newSessionFile(): File = File(sessionDir(), "session_${UUID.randomUUID()}.jpg")

    fun newPhotoFileName(): String = "${UUID.randomUUID()}.jpg"

    fun importFromFile(projectId: Long, source: File): String {
        val fileName = newPhotoFileName()
        val dest = File(ensurePhotosDir(projectId), fileName)
        PhotoProcessor.processToJpeg(source, dest)
        return fileName
    }

    fun importSessionFromFile(source: File, metadata: com.fieldpunch.app.data.model.PhotoMetadata? = null): File {
        val dest = newSessionFile()
        PhotoProcessor.processToJpeg(source, dest)
        if (metadata != null) {
            com.fieldpunch.app.data.model.PhotoStamp.burnOnto(dest, metadata)
        }
        return dest
    }

    fun copyUriToCache(uri: Uri): File {
        val temp = File(cameraCacheDir(), "import_${UUID.randomUUID()}.bin")
        context.contentResolver.openInputStream(uri).use { input ->
            requireNotNull(input) { "Unable to open photo URI" }
            temp.outputStream().use { output -> input.copyTo(output) }
        }
        return temp
    }

    fun importSessionFromUri(uri: Uri): File {
        val dest = newSessionFile()
        val temp = copyUriToCache(uri)
        try {
            PhotoProcessor.processToJpeg(temp, dest)
        } finally {
            temp.delete()
        }
        return dest
    }

    fun importFromUri(projectId: Long, uri: Uri): String {
        val fileName = newPhotoFileName()
        val dest = File(ensurePhotosDir(projectId), fileName)
        val temp = File(cameraCacheDir(), "import_${UUID.randomUUID()}.bin")
        context.contentResolver.openInputStream(uri).use { input ->
            requireNotNull(input) { "Unable to open photo URI" }
            temp.outputStream().use { output -> input.copyTo(output) }
        }
        try {
            PhotoProcessor.processToJpeg(temp, dest)
        } finally {
            temp.delete()
        }
        return fileName
    }

    fun importCoverFromFile(projectId: Long, source: File): String {
        val dest = coverFile(projectId)
        PhotoProcessor.processToJpeg(source, dest)
        return dest.name
    }

    fun importCoverFromUri(projectId: Long, uri: Uri): String {
        val dest = coverFile(projectId)
        val temp = File(cameraCacheDir(), "cover_${UUID.randomUUID()}.bin")
        context.contentResolver.openInputStream(uri).use { input ->
            requireNotNull(input) { "Unable to open cover photo URI" }
            temp.outputStream().use { output -> input.copyTo(output) }
        }
        try {
            PhotoProcessor.processToJpeg(temp, dest)
        } finally {
            temp.delete()
        }
        return dest.name
    }

    fun pendingCoverFile(): File = File(cameraCacheDir(), "pending_project_cover.jpg")

    fun importPendingCoverFromFile(source: File): File {
        val dest = pendingCoverFile()
        PhotoProcessor.processToJpeg(source, dest)
        return dest
    }

    fun importPendingCoverFromUri(uri: Uri): File {
        val dest = pendingCoverFile()
        val temp = File(cameraCacheDir(), "pending_cover_${UUID.randomUUID()}.bin")
        context.contentResolver.openInputStream(uri).use { input ->
            requireNotNull(input) { "Unable to open cover photo URI" }
            temp.outputStream().use { output -> input.copyTo(output) }
        }
        try {
            PhotoProcessor.processToJpeg(temp, dest)
        } finally {
            temp.delete()
        }
        return dest
    }

    fun deleteCover(projectId: Long, fileName: String = "cover.jpg") {
        coverFile(projectId, fileName).delete()
    }

    fun deletePendingCover() {
        pendingCoverFile().delete()
    }

    fun importLogo(uri: Uri): File {
        val dest = logoFile()
        val temp = File(cameraCacheDir(), "logo_${UUID.randomUUID()}.bin")
        context.contentResolver.openInputStream(uri).use { input ->
            requireNotNull(input) { "Unable to open logo URI" }
            temp.outputStream().use { output -> input.copyTo(output) }
        }
        try {
            PhotoProcessor.processToJpeg(temp, dest)
        } finally {
            temp.delete()
        }
        return dest
    }

    fun writeGeneratedJpeg(projectId: Long, writer: (File) -> Unit): String {
        val fileName = newPhotoFileName()
        val dest = File(ensurePhotosDir(projectId), fileName)
        writer(dest)
        check(dest.exists() && dest.length() > 0L) { "Photo writer did not create ${dest.absolutePath}" }
        return fileName
    }

    fun deletePhoto(projectId: Long, fileName: String) {
        photoFile(projectId, fileName).delete()
    }

    fun deleteProjectFiles(projectId: Long) {
        projectDir(projectId).deleteRecursively()
    }

    fun deleteLogo() {
        logoFile().delete()
    }

    fun cleanupOrphans(projectId: Long, knownFileNames: Set<String>): Int {
        val dir = photosDir(projectId)
        if (!dir.exists()) return 0
        val files = dir.listFiles() ?: return 0
        var removed = 0
        files.forEach { file ->
            if (file.isFile && file.name !in knownFileNames) {
                if (file.delete()) removed++
            }
        }
        return removed
    }

    fun cleanupAllOrphans(knownByProject: Map<Long, Set<String>>): Int {
        var removed = 0
        val root = projectsRoot()
        root.listFiles()?.forEach { projectFolder ->
            val projectId = projectFolder.name.toLongOrNull()
            if (projectId == null) {
                projectFolder.deleteRecursively()
                return@forEach
            }
            if (projectId !in knownByProject) {
                projectFolder.deleteRecursively()
                removed++
            } else {
                removed += cleanupOrphans(projectId, knownByProject.getValue(projectId))
            }
        }
        return removed
    }
}
