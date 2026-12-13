package app.pocketos.board.system

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** دانلود فقط از انتشار رسمی؛ پیش از نصب، بسته و امضای APK بررسی می‌شوند. */
object UpdateInstaller {
    private val tagPattern = Regex("^v(\\d+(?:\\.\\d+){1,3})$")
    private const val MAX_BYTES = 100L * 1024 * 1024

    private fun trusted(url: URL): Boolean = url.protocol == "https" && url.port == -1 &&
        url.host.lowercase() in setOf("github.com", "release-assets.githubusercontent.com", "objects.githubusercontent.com")

    suspend fun download(context: Context, tag: String): File = withContext(Dispatchers.IO) {
        val version = requireNotNull(tagPattern.matchEntire(tag)?.groupValues?.get(1))
        val directory = File(context.cacheDir, "updates").apply { mkdirs() }
        val temporary = File(directory, "update.part.apk")
        val result = File(directory, "update.apk")
        temporary.delete()
        result.delete()
        try {
            var url = URL("https://github.com/rahil4/PocketOS-android/releases/download/$tag/board-$version.apk")
            var downloaded = false
            for (attempt in 0 until 6) {
                check(trusted(url)) { "Untrusted download host" }
                val conn = url.openConnection() as HttpURLConnection
                try {
                    conn.instanceFollowRedirects = false
                    conn.connectTimeout = 20_000
                    conn.readTimeout = 30_000
                    conn.setRequestProperty("User-Agent", "PocketOS-Android")
                    val status = conn.responseCode
                    if (status in 300..399) {
                        url = URL(url, requireNotNull(conn.getHeaderField("Location")))
                        continue
                    }
                    check(status == 200 && conn.contentLengthLong <= MAX_BYTES) { "Download failed" }
                    conn.inputStream.use { input -> temporary.outputStream().use { output ->
                        val buffer = ByteArray(32 * 1024)
                        var bytes = 0L
                        while (true) {
                            val n = input.read(buffer)
                            if (n < 0) break
                            bytes += n
                            check(bytes <= MAX_BYTES) { "APK too large" }
                            output.write(buffer, 0, n)
                        }
                        check(bytes > 0) { "Empty APK" }
                    } }
                    downloaded = true
                    break
                } finally { conn.disconnect() }
            }
            check(downloaded) { "Too many redirects" }
            verify(context, temporary, version)
            check(temporary.renameTo(result)) { "Could not save APK" }
            result
        } catch (e: Exception) {
            temporary.delete()
            result.delete()
            throw e
        }
    }

    @Suppress("DEPRECATION")
    private fun verify(context: Context, file: File, expectedVersion: String) {
        val pm = context.packageManager
        val flags = if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else PackageManager.GET_SIGNATURES
        val archive = requireNotNull(pm.getPackageArchiveInfo(file.absolutePath, flags))
        val installed = pm.getPackageInfo(context.packageName, flags)
        check(archive.packageName == context.packageName && archive.versionName == expectedVersion) { "Unexpected package or version" }
        fun signatures(info: PackageInfo): Set<String> = if (Build.VERSION.SDK_INT >= 28) {
            info.signingInfo?.apkContentsSigners?.map { it.toCharsString() }?.toSet().orEmpty()
        } else info.signatures?.map { it.toCharsString() }?.toSet().orEmpty()
        val installedSignatures = signatures(installed)
        check(installedSignatures.isNotEmpty() && installedSignatures == signatures(archive)) { "APK signature mismatch" }
        val newCode = if (Build.VERSION.SDK_INT >= 28) archive.longVersionCode else archive.versionCode.toLong()
        val oldCode = if (Build.VERSION.SDK_INT >= 28) installed.longVersionCode else installed.versionCode.toLong()
        check(newCode > oldCode) { "APK is not newer" }
    }

    fun canInstall(context: Context): Boolean = context.packageManager.canRequestPackageInstalls()

    fun requestInstallPermission(context: Context) {
        context.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun install(context: Context, file: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        context.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
