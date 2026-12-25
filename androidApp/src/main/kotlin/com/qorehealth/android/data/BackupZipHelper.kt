package com.qorehealth.android.data

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.qorehealth.core.domain.model.FullBackupBundle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Exports and restores complete offline `.zip` backups containing `qore_backup.json`
 * plus any local media files stored under `filesDir/qore_media/`.
 */
object BackupZipHelper {
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true }

    suspend fun createAndShareZip(context: Context, bundle: FullBackupBundle): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val outDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val zipFile = File(outDir, "qore_health_full_backup.zip")
            ZipOutputStream(FileOutputStream(zipFile)).use { zos ->
                val payload = json.encodeToString(bundle).encodeToByteArray()
                zos.putNextEntry(ZipEntry("qore_backup.json"))
                zos.write(payload)
                zos.closeEntry()

                val mediaDir = File(context.filesDir, "qore_media")
                if (mediaDir.exists()) {
                    mediaDir.walkTopDown().filter { it.isFile }.forEach { f ->
                        val rel = f.relativeTo(mediaDir).invariantSeparatorsPath
                        zos.putNextEntry(ZipEntry("media/$rel"))
                        f.inputStream().use { it.copyTo(zos) }
                        zos.closeEntry()
                    }
                }
            }
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", zipFile)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/zip"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, "Save Full Backup ZIP").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        }.getOrDefault(false)
    }

    suspend fun readBackupZip(context: Context, uri: android.net.Uri): FullBackupBundle? = withContext(Dispatchers.IO) {
        runCatching {
            var backupJson: String? = null
            val mediaDir = File(context.filesDir, "qore_media").apply { mkdirs() }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                ZipInputStream(stream).use { zis ->
                    while (true) {
                        val entry = zis.nextEntry ?: break
                        if (entry.isDirectory) continue
                        val safeName = entry.name.replace('\\', '/')
                        if (safeName == "qore_backup.json") {
                            backupJson = zis.bufferedReader().readText()
                        } else if (safeName.startsWith("media/") && !safeName.contains("..")) {
                            val rel = safeName.removePrefix("media/")
                            val target = File(mediaDir, rel)
                            target.parentFile?.mkdirs()
                            FileOutputStream(target).use { zis.copyTo(it) }
                        }
                        zis.closeEntry()
                    }
                }
            }
            backupJson?.let { json.decodeFromString<FullBackupBundle>(it) }
        }.getOrNull()
    }

    /** Copies any user-picked Photo Picker URI into private app storage so it persists offline. */
    suspend fun copyMediaToAppStorage(context: Context, uri: android.net.Uri, subfolder: String): String? = withContext(Dispatchers.IO) {
        runCatching {
            val mime = context.contentResolver.getType(uri).orEmpty()
            val ext = when {
                mime.contains("gif") -> "gif"
                mime.contains("mp4") || mime.contains("video") -> "mp4"
                mime.contains("png") -> "png"
                else -> "jpg"
            }
            val dir = File(context.filesDir, "qore_media/$subfolder").apply { mkdirs() }
            val dest = File(dir, "${System.currentTimeMillis()}.$ext")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(dest).use { output -> input.copyTo(output) }
            }
            dest.absolutePath
        }.getOrNull()
    }
}
