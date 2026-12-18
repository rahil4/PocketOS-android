package app.pocketos.board.ui.settings

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.pocketos.board.data.repo.BackupService
import app.pocketos.board.data.repo.PrefRepository
import app.pocketos.board.data.repo.ReminderService
import app.pocketos.board.data.repo.RestoreKind
import app.pocketos.board.data.repo.RestorePreview
import app.pocketos.board.data.repo.SettingsRepository
import app.pocketos.board.data.repo.WebBackupImporter
import app.pocketos.board.data.repo.WebPreview
import app.pocketos.board.domain.AppSettings
import app.pocketos.board.domain.BackupFormat
import app.pocketos.board.domain.BackupStatus
import app.pocketos.board.domain.Digits
import app.pocketos.board.system.AppRestarter
import app.pocketos.board.system.AppUpdates
import app.pocketos.board.system.UpdateInstaller
import app.pocketos.board.ui.UiMessenger
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

data class BackupUi(
    val status: String = "",
    val filesStatus: String = "",
    val dataMb: Int = 1,
    val filesMb: Int = 0,
    /** پیام «در حال …» وقتی کاری در جریان است. */
    val busy: String? = null,
    val preview: RestorePreview? = null,
    /** پشتیبان وب‌اپ که تبدیل شده و منتظر تأیید است. */
    val web: WebPreview? = null,
    /** «۱۸ از ۲۰ فایل پیدا شد» پس از انتخاب ZIP فایل‌های وب‌اپ. */
    val webFiles: String? = null,
    val version: String = "",
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repo: SettingsRepository,
    private val reminders: ReminderService,
    private val backup: BackupService,
    private val web: WebBackupImporter,
    private val prefs: PrefRepository,
    private val ui: UiMessenger,
    private val clock: Clock,
) : ViewModel() {
    val state: StateFlow<AppSettings> = repo.state

    private val _backup = MutableStateFlow(BackupUi())
    val backupState: StateFlow<BackupUi> = _backup

    private val _updateStatus = MutableStateFlow<String?>(null)
    val updateStatus: StateFlow<String?> = _updateStatus
    private val _updateAvailable = MutableStateFlow(false)
    val updateAvailable: StateFlow<Boolean> = _updateAvailable

    private var availableUpdate: String? = null
    private var downloadedUpdate: File? = null

    fun checkUpdates() {
        if (_updateStatus.value == "در حال بررسی…") return
        _updateAvailable.value = false
        availableUpdate = null
        downloadedUpdate = null
        _updateStatus.value = "در حال بررسی…"
        viewModelScope.launch {
            try {
                val latest = AppUpdates.latest()
                val available = AppUpdates.newer(latest, AppUpdates.installedVersion(context))
                _updateAvailable.value = available
                availableUpdate = if (available) latest else null
                _updateStatus.value = if (available) "نسخهٔ $latest آماده است. فایل داخل برنامه دانلود و پس از تأیید شما نصب می‌شود." else "برنامه به‌روز است (آخرین نسخه: $latest)."
            } catch (_: Exception) {
                _updateStatus.value = "بررسی انجام نشد؛ اتصال اینترنت را بررسی کنید و دوباره تلاش کنید."
            }
        }
    }

    fun dismissUpdate() { _updateStatus.value = null }
    fun openUpdate() {
        val downloaded = downloadedUpdate
        if (downloaded != null && downloaded.exists()) {
            try {
                if (!UpdateInstaller.canInstall(context)) {
                    _updateStatus.value = "برای نصب، اجازهٔ نصب برنامه از این منبع را در تنظیمات اندروید فعال کنید؛ سپس روی نصب بزنید."
                    UpdateInstaller.requestInstallPermission(context)
                } else {
                    UpdateInstaller.install(context, downloaded)
                    dismissUpdate()
                }
            } catch (_: Exception) { _updateStatus.value = "باز کردن نصب‌کننده ممکن نشد؛ دوباره تلاش کنید." }
            return
        }
        val version = availableUpdate ?: return
        _updateAvailable.value = false
        _updateStatus.value = "در حال دانلود…"
        viewModelScope.launch {
            try {
                downloadedUpdate = UpdateInstaller.download(context, version)
                _updateAvailable.value = true
                _updateStatus.value = "دانلود و بررسی امضای نسخهٔ $version انجام شد. برای نصب تأیید کنید."
            } catch (_: Exception) {
                _updateAvailable.value = true
                _updateStatus.value = "دانلود یا اعتبارسنجی فایل انجام نشد؛ اینترنت و نسخهٔ برنامه را بررسی و دوباره تلاش کنید."
            }
        }
    }

    val updateButtonLabel: String get() = if (downloadedUpdate?.exists() == true) "نصب نسخهٔ جدید" else "دانلود نسخهٔ جدید"

    private var restoreUri: Uri? = null
    private var webFilesUri: Uri? = null

    init { refreshBackup() }

    fun update(change: (AppSettings) -> AppSettings) {
        viewModelScope.launch { repo.update(change) }
    }

    fun moveNavItem(route: String, direction: Int) {
        update { settings ->
            val order = settings.navOrder.toMutableList()
            val index = order.indexOf(route)
            val destination = index + direction
            if (index in order.indices && destination in order.indices) {
                java.util.Collections.swap(order, index, destination)
            }
            settings.copy(navOrder = order)
        }
    }

    fun sendTest() {
        viewModelScope.launch {
            ui.show(if (reminders.sendTest()) "اعلان آزمایشی فرستاده شد" else "اعلان‌ها خاموش است؛ اول مجوز اعلان را بدهید")
        }
    }

    // ── پشتیبان ──
    fun dataFileName(): String = BackupFormat.dataName(LocalDate.now(clock))

    fun filesFileName(): String = BackupFormat.filesName(LocalDate.now(clock))

    fun refreshBackup() {
        viewModelScope.launch {
            val days = BackupStatus.daysSince(prefs.getString(PrefRepository.LAST_DATA_BACKUP), LocalDate.now(clock))
            val filesDays = BackupStatus.daysSince(prefs.getString(PrefRepository.LAST_FILES_BACKUP), LocalDate.now(clock))
            val (dbMb, filesMb) = withContext(Dispatchers.IO) {
                val dbFile = context.getDatabasePath("board.db")
                val filesDir = File(context.filesDir, "files")
                mb(dbFile.length() + (File(dbFile.path + "-wal").takeIf { it.exists() }?.length() ?: 0L)) to
                    mb(filesDir.listFiles()?.sumOf { it.length() } ?: 0L)
            }
            val version = runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull().orEmpty()
            _backup.value = _backup.value.copy(status = BackupStatus.text(days), filesStatus = BackupStatus.text(filesDays), dataMb = dbMb, filesMb = filesMb, version = version)
        }
    }

    private fun mb(bytes: Long) = maxOf(1L, (bytes + 1_048_575) / 1_048_576).toInt()

    private fun sizeText(bytes: Long) = Digits.fa("%.1f".format(bytes / 1_048_576.0)).replace('.', '٫')

    fun createData(uri: Uri?) {
        uri ?: return
        run("در حال ساخت پشتیبان…") {
            val out = requireNotNull(context.contentResolver.openOutputStream(uri, "w")) { "محل ذخیره باز نشد" }
            val bytes = backup.writeData(out)
            ui.show("پشتیبان ساخته شد · ${sizeText(bytes)} مگابایت")
        }
    }

    fun createFiles(uri: Uri?) {
        uri ?: return
        run("در حال ساخت پشتیبان عکس‌ها و فایل‌ها…") {
            val out = requireNotNull(context.contentResolver.openOutputStream(uri, "w")) { "محل ذخیره باز نشد" }
            val (n, bytes) = backup.writeFiles(out)
            ui.show("پشتیبان ${Digits.fa(n)} فایل ساخته شد · ${sizeText(bytes)} مگابایت")
        }
    }

    private fun run(busy: String, block: suspend () -> Unit) {
        if (_backup.value.busy != null) return
        _backup.value = _backup.value.copy(busy = busy)
        viewModelScope.launch {
            try {
                block()
            } catch (_: Exception) {
                ui.show("ساخت پشتیبان انجام نشد. محل دیگری را امتحان کنید.")
            } finally {
                _backup.value = _backup.value.copy(busy = null)
                refreshBackup()
            }
        }
    }

    // ── بازیابی ──
    fun inspect(uri: Uri?) {
        uri ?: return
        restoreUri = uri
        webFilesUri = null
        run("در حال خواندن پشتیبان…") {
            val open = { requireNotNull(context.contentResolver.openInputStream(uri)) { "فایل باز نشد" } }
            // ZIP پشتیبان وب‌اپ؟ ← تبدیل به ساختار اپ؛ وگرنه پشتیبان خود اپ.
            val w = web.prepare(open)
            if (w != null) _backup.value = _backup.value.copy(web = w, webFiles = null, preview = null)
            else _backup.value = _backup.value.copy(preview = backup.inspect(open), web = null)
        }
    }

    fun dismissPreview() {
        _backup.value = _backup.value.copy(preview = null, web = null, webFiles = null)
        restoreUri = null
        webFilesUri = null
    }

    /** ZIP «فایل‌ها»ی وب‌اپ (اختیاری): فقط می‌شمارد که چند فایلِ ارجاع‌شده در آن هست. */
    fun pickWebFiles(uri: Uri?) {
        uri ?: return
        run("در حال خواندن فایل‌ها…") {
            val (found, wanted) = web.countFiles { requireNotNull(context.contentResolver.openInputStream(uri)) { "فایل باز نشد" } }
            webFilesUri = uri
            _backup.value = _backup.value.copy(webFiles = Digits.fa("$found از $wanted فایل در این ZIP پیدا شد"))
        }
    }

    /** جایگزینی با دادهٔ تبدیل‌شدهٔ وب‌اپ (و فایل‌ها اگر انتخاب شده)؛ سپس برنامه دوباره باز می‌شود. */
    fun confirmWebImport() {
        val w = _backup.value.web ?: return
        if (w.error != null) { dismissPreview(); return }
        val filesUri = webFilesUri
        run("در حال وارد کردن…") {
            if (filesUri != null) {
                web.importFiles { requireNotNull(context.contentResolver.openInputStream(filesUri)) { "فایل باز نشد" } }
            }
            if (backup.commitRestore()) AppRestarter.restart(context) else ui.show("وارد کردن آماده نشد؛ دوباره امتحان کنید.")
        }
    }

    fun confirmRestore() {
        val p = _backup.value.preview ?: return
        when (p.kind) {
            RestoreKind.DATA -> {
                // جایگزینی در شروع بعدی برنامه، پیش از باز شدن پایگاه‌داده؛ پس برنامه دوباره باز می‌شود.
                if (backup.commitRestore()) AppRestarter.restart(context) else ui.show("بازیابی آماده نشد؛ دوباره امتحان کنید.")
            }
            RestoreKind.FILES -> {
                val uri = restoreUri ?: return
                _backup.value = _backup.value.copy(preview = null)
                run("در حال بازیابی فایل‌ها…") {
                    val n = backup.restoreFiles { requireNotNull(context.contentResolver.openInputStream(uri)) { "فایل باز نشد" } }
                    ui.show(Digits.fa("$n فایل بازیابی شد"))
                }
            }
            RestoreKind.INVALID -> dismissPreview()
        }
    }
}
