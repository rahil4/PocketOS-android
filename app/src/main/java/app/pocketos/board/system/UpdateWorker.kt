package app.pocketos.board.system

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import app.pocketos.board.R
import app.pocketos.board.MainActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.TimeUnit

object AppUpdates {
    const val RELEASES_URL = "https://github.com/rahil4/PocketOS-android/releases/latest"
    private const val API = "https://api.github.com/repos/rahil4/PocketOS-android/releases/latest"
    private val versionPattern = Regex("^v?(\\d+(?:\\.\\d+){1,3})$")

    fun newer(candidate: String, installed: String): Boolean {
        fun parts(value: String): List<Int>? = versionPattern.matchEntire(value)?.groupValues?.get(1)
            ?.split('.')?.map { it.toIntOrNull() ?: return null }
        val a = parts(candidate) ?: return false
        val b = parts(installed) ?: return false
        for (i in 0 until maxOf(a.size, b.size)) {
            val diff = (a.getOrNull(i) ?: 0).compareTo(b.getOrNull(i) ?: 0)
            if (diff != 0) return diff > 0
        }
        return false
    }

    @Suppress("DEPRECATION")
    fun installedVersion(context: Context): String {
        val pkg = context.packageManager.getPackageInfo(context.packageName, 0)
        // نسخه‌های منتشرشدهٔ قدیمی همگی versionName=1.0 دارند. نسخهٔ ۱.۵ با build ۷۱ ساخته شد.
        val code = if (Build.VERSION.SDK_INT >= 28) pkg.longVersionCode else pkg.versionCode.toLong()
        return if (pkg.versionName == "1.0" && code >= 71) "1.5" else pkg.versionName ?: "1.0"
    }

    suspend fun latest(): String = withContext(Dispatchers.IO) {
        val connection = URL(API).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 15000
            connection.readTimeout = 15000
            connection.setRequestProperty("Accept", "application/vnd.github+json")
            connection.setRequestProperty("User-Agent", "PocketOS-Android")
            check(connection.responseCode == 200) { "Update check failed" }
            val text = connection.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(text)
            check(!json.optBoolean("draft") && !json.optBoolean("prerelease"))
            json.getString("tag_name").also { check(versionPattern.matches(it)) }
        } finally { connection.disconnect() }
    }

    fun openReleases(context: Context) {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(RELEASES_URL)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

class UpdateWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = try {
        val version = AppUpdates.latest()
        val notifications = NotificationManagerCompat.from(applicationContext)
        val prefs = applicationContext.getSharedPreferences("update_notifications", Context.MODE_PRIVATE)
        if (AppUpdates.newer(version, AppUpdates.installedVersion(applicationContext)) &&
            prefs.getString("last_notified", null) != version && notifications.areNotificationsEnabled() &&
            (Build.VERSION.SDK_INT < 33 || applicationContext.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED)) {
            val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(NotificationChannel("updates", "به‌روزرسانی برنامه", NotificationManager.IMPORTANCE_DEFAULT))
            val intent = Intent(applicationContext, MainActivity::class.java)
                .putExtra(MainActivity.EXTRA_ROUTE, "settings")
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            val pending = PendingIntent.getActivity(applicationContext, 42, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            val notification = NotificationCompat.Builder(applicationContext, "updates")
                .setSmallIcon(R.drawable.ic_note).setContentTitle("نسخهٔ جدید دفتر آماده است")
                .setContentText("نسخهٔ $version؛ برای دانلود و نصب لمس کنید")
                .setContentIntent(pending).setAutoCancel(true).build()
            notifications.notify(4201, notification)
            prefs.edit().putString("last_notified", version).apply()
        }
        Result.success()
    } catch (_: Exception) { Result.retry() }

    companion object {
        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<UpdateWorker>(24, TimeUnit.HOURS)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork("check_app_updates", ExistingPeriodicWorkPolicy.KEEP, request)
        }
    }
}
