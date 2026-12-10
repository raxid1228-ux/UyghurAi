package com.example.device

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

enum class UchkurFolderCategory(
    val folderName: String,
    val uyghurLabel: String
) {
    APPS("Apps", "ئەپلەر"),
    AUDIO("Audio", "ئاۋازلىق ھۆججەت"),
    VIDEO("Video", "فىلىم"),
    IMAGES("Images", "رەسىم"),
    DOCUMENTS("Documents", "ھۆججەت"),
    OTHER("Other", "باشقا");

    val relativeFolderPath: String
        get() = "Uchkur/$folderName"
}

data class SavedReceivedFile(
    val uriOrPath: String,
    val displayPath: String,
    val category: UchkurFolderCategory,
    val mimeType: String
)

/**
 * Zero-permission Scoped Storage manager for received Uchqur files.
 *
 * Organizes every received file into the phone's public Downloads/Uchkur directory:
 * - Download/Uchkur/Apps
 * - Download/Uchkur/Audio
 * - Download/Uchkur/Video
 * - Download/Uchkur/Images
 * - Download/Uchkur/Documents
 * - Download/Uchkur/Other
 */
object ReceivedFileStorage {

    private val appExtensions = setOf("apk", "aab", "xapk", "apks")
    private val audioExtensions = setOf("mp3", "wav", "m4a", "aac", "ogg", "flac", "opus", "amr", "wma", "mid", "midi")
    private val videoExtensions = setOf("mp4", "mkv", "avi", "mov", "webm", "3gp", "flv", "m4v", "ts", "wmv", "mpeg", "mpg")
    private val imageExtensions = setOf("jpg", "jpeg", "png", "webp", "gif", "heic", "heif", "bmp", "svg", "ico", "tif", "tiff")
    private val documentExtensions = setOf(
        "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx",
        "txt", "md", "csv", "vcf", "json", "xml", "epub", "rtf",
        "zip", "rar", "7z", "tar", "gz"
    )

    fun categorizeFile(fileName: String, mimeType: String? = null): UchkurFolderCategory {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        return when {
            ext in appExtensions || mimeType == "application/vnd.android.package-archive" -> UchkurFolderCategory.APPS
            ext in audioExtensions || mimeType?.startsWith("audio/") == true -> UchkurFolderCategory.AUDIO
            ext in videoExtensions || mimeType?.startsWith("video/") == true -> UchkurFolderCategory.VIDEO
            ext in imageExtensions || mimeType?.startsWith("image/") == true -> UchkurFolderCategory.IMAGES
            ext in documentExtensions || mimeType?.startsWith("text/") == true || mimeType == "application/pdf" ->
                UchkurFolderCategory.DOCUMENTS
            else -> UchkurFolderCategory.OTHER
        }
    }

    fun detectMimeType(fileName: String): String {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        if (ext == "apk") return "application/vnd.android.package-archive"
        if (ext == "vcf") return "text/vcard"
        if (ext == "md") return "text/markdown"
        val fromMap = runCatching { MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) }.getOrNull()
        if (!fromMap.isNullOrBlank()) return fromMap
        return when (categorizeFile(fileName)) {
            UchkurFolderCategory.APPS -> "application/vnd.android.package-archive"
            UchkurFolderCategory.AUDIO -> "audio/*"
            UchkurFolderCategory.VIDEO -> "video/*"
            UchkurFolderCategory.IMAGES -> "image/*"
            UchkurFolderCategory.DOCUMENTS -> "application/octet-stream"
            UchkurFolderCategory.OTHER -> "application/octet-stream"
        }
    }

    /**
     * Copies a received staging file into the phone's categorized Uchkur folder so it is
     * directly downloadable and visible in the phone's file manager / Downloads app.
     */
    suspend fun saveToPublicUchkurFolder(
        context: Context,
        sourceFile: File,
        fileName: String,
        deleteSource: Boolean = true
    ): SavedReceivedFile = withContext(Dispatchers.IO) {
        val safeName = ChecksumUtil.sanitizeFilename(fileName)
        val mime = detectMimeType(safeName)
        val category = categorizeFile(safeName, mime)
        val displayFolder = "${Environment.DIRECTORY_DOWNLOADS}/Uchkur/${category.folderName}"

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val savedUri = runCatching {
                val resolver = context.contentResolver
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, safeName)
                    put(MediaStore.MediaColumns.MIME_TYPE, mime)
                    put(MediaStore.MediaColumns.RELATIVE_PATH, displayFolder)
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: return@runCatching null
                try {
                    resolver.openOutputStream(uri)?.buffered(64 * 1024)?.use { out ->
                        sourceFile.inputStream().buffered(64 * 1024).use { input ->
                            input.copyTo(out, 64 * 1024)
                        }
                    } ?: error("Output stream unavailable")
                    val completeValues = ContentValues().apply {
                        put(MediaStore.MediaColumns.IS_PENDING, 0)
                    }
                    resolver.update(uri, completeValues, null, null)
                    uri
                } catch (ex: Exception) {
                    runCatching { resolver.delete(uri, null, null) }
                    throw ex
                }
            }.getOrNull()

            if (savedUri != null) {
                // Keep app internal storage clean once safely written to public Downloads/Uchkur/<Category>
                if (deleteSource) {
                    runCatching { sourceFile.delete() }
                }
                return@withContext SavedReceivedFile(
                    uriOrPath = savedUri.toString(),
                    displayPath = "Uchkur/${category.folderName}",
                    category = category,
                    mimeType = mime
                )
            }
        }

        // Fallback for API 24-28 or environments without MediaStore external volume
        val baseExternal = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
            ?: File(context.filesDir, "received")
        val targetDir = File(File(baseExternal, "Uchkur"), category.folderName).apply { mkdirs() }
        var dest = ChecksumUtil.resolveSafeChild(targetDir, safeName)
        if (dest.exists() && dest.canonicalPath != sourceFile.canonicalPath) {
            val base = safeName.substringBeforeLast('.', safeName)
            val ext = safeName.substringAfterLast('.', "")
            val stamped = if (ext.isNotEmpty() && ext != safeName) {
                "${base}_${System.currentTimeMillis()}.$ext"
            } else {
                "${base}_${System.currentTimeMillis()}"
            }
            dest = ChecksumUtil.resolveSafeChild(targetDir, stamped)
        }
        if (sourceFile.canonicalPath != dest.canonicalPath) {
            sourceFile.inputStream().buffered(64 * 1024).use { input ->
                dest.outputStream().buffered(64 * 1024).use { out ->
                    input.copyTo(out, 64 * 1024)
                }
            }
            if (deleteSource) {
                runCatching { sourceFile.delete() }
            }
        }
        SavedReceivedFile(
            uriOrPath = dest.absolutePath,
            displayPath = "Uchkur/${category.folderName}",
            category = category,
            mimeType = mime
        )
    }

    /**
     * Copies an existing received file (from content:// URI or file path) into a user-chosen
     * destination URI (e.g., via SAF CreateDocument) or saves a fresh copy into Download/Uchkur.
     */
    suspend fun copySavedFileToUri(
        context: Context,
        sourcePathOrUri: String,
        targetUri: Uri
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val inputStream = if (sourcePathOrUri.startsWith("content://")) {
                context.contentResolver.openInputStream(Uri.parse(sourcePathOrUri))
            } else {
                val file = File(sourcePathOrUri)
                if (file.exists()) file.inputStream() else null
            } ?: error("ھۆججەت تېپىلمىدى")

            inputStream.buffered(64 * 1024).use { src ->
                context.contentResolver.openOutputStream(targetUri)?.buffered(64 * 1024)?.use { dst ->
                    src.copyTo(dst, 64 * 1024)
                } ?: error("ساقلاش ئورنى ئېچىلمىدى")
            }
            Unit
        }
    }

    /**
     * Opens a received file in the phone's system app or file viewer.
     */
    fun openSavedFile(context: Context, pathOrUri: String, mimeType: String): Boolean {
        return runCatching {
            val uri = if (pathOrUri.startsWith("content://")) {
                Uri.parse(pathOrUri)
            } else {
                val file = File(pathOrUri)
                if (!file.exists()) return false
                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            }
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mimeType.ifBlank { "*/*" })
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(intent, "ھۆججەتنى ئېچىش").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
            true
        }.getOrDefault(false)
    }
}
