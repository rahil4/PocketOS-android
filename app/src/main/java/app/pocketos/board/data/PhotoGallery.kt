package app.pocketos.board.data

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.coroutineContext

/** Copies the original bytes into the user's gallery only on explicit request. */
internal object PhotoGallery {
    suspend fun save(context: Context, source: File, name: String?, mime: String?) = withContext(Dispatchers.IO) {
        require(source.isFile && source.canRead()) { "Photo is unavailable" }
        val cleanName = name?.substringAfterLast('/')?.substringAfterLast('\\')?.trim().orEmpty()
        val map = MimeTypeMap.getSingleton()
        val guessedType = map.getMimeTypeFromExtension(cleanName.substringAfterLast('.', "").lowercase())
        val type = mime?.takeIf { it.startsWith("image/") } ?: guessedType?.takeIf { it.startsWith("image/") } ?: "image/jpeg"
        val extension = map.getExtensionFromMimeType(type) ?: "jpg"
        val displayName = cleanName.takeIf { it.isNotEmpty() && it.contains('.') } ?: "photo-${System.currentTimeMillis()}.$extension"
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
            put(MediaStore.Images.Media.MIME_TYPE, type)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Daftar")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }
        val resolver = context.contentResolver
        val uri = requireNotNull(resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)) { "Cannot create gallery image" }
        try {
            requireNotNull(resolver.openOutputStream(uri)) { "Cannot open gallery image" }.use { output ->
                source.inputStream().use { input ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    while (true) {
                        coroutineContext.ensureActive()
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                    }
                }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val ready = ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }
                check(resolver.update(uri, ready, null, null) > 0) { "Cannot publish gallery image" }
            }
        } catch (e: Exception) {
            runCatching { resolver.delete(uri, null, null) }
            throw e
        }
    }
}
