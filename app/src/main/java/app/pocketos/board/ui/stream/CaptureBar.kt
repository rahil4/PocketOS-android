package app.pocketos.board.ui.stream

import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pocketos.board.R
import app.pocketos.board.data.AudioRecorder
import app.pocketos.board.data.StoredFile
import app.pocketos.board.domain.Digits
import app.pocketos.board.ui.theme.board
import kotlinx.coroutines.delay

/**
 * دک ثبت: «ثبت در: …» و چهار دکمهٔ آیکونی (یادداشت، صدا، عکس، بیشتر). کار زمان‌دار هم از «یادداشت» ثبت می‌شود
 * (روز و تکرار از متن تشخیص داده می‌شود).
 * «بیشتر»: فایل، عکس از گالری، موقعیت من.
 */
@Composable
fun CaptureBar(vm: StreamViewModel, onPickTarget: () -> Unit, onNote: () -> Unit, homeStyle: Boolean = false) {
    val ctx = LocalContext.current
    val label by vm.targetLabel.collectAsStateWithLifecycle()
    var recording by remember { mutableStateOf(false) }
    var more by remember { mutableStateOf(false) }
    var camFile by remember { mutableStateOf<StoredFile?>(null) }

    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val f = camFile
        camFile = null
        if (f != null) { if (ok) vm.addStored(f) else vm.discard(f) }
    }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(10)) { vm.importUris(it) }
    val docs = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { vm.importUris(it) }
    val micPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) recording = true else Toast.makeText(ctx, "برای ضبط صدا مجوز میکروفون لازم است", Toast.LENGTH_SHORT).show()
    }
    val locPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r ->
        if (r.values.any { it }) vm.addLocation() else Toast.makeText(ctx, "برای موقعیت مجوز لازم است", Toast.LENGTH_SHORT).show()
    }

    fun has(p: String) = ContextCompat.checkSelfPermission(ctx, p) == PackageManager.PERMISSION_GRANTED

    if (recording) RecordDialog(vm) { recording = false }

    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background).navigationBarsPadding()) {
        HorizontalDivider(color = MaterialTheme.board.line)
        if (homeStyle) {
            Text("ثبت سریع", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 6.dp))
        }
        Row(
            Modifier.fillMaxWidth().clickable(onClick = onPickTarget).padding(horizontal = 20.dp, vertical = if (homeStyle) 4.dp else 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("ثبت در", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.board.muted)
            Text("  $label ▾", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Row(Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IconBtn(R.drawable.ic_note, "یادداشت", main = true, modifier = Modifier.weight(1f), showLabel = homeStyle, onClick = onNote)
            IconBtn(R.drawable.ic_mic, "صدا", modifier = Modifier.weight(1f), showLabel = homeStyle) {
                if (has(Manifest.permission.RECORD_AUDIO)) recording = true else micPermission.launch(Manifest.permission.RECORD_AUDIO)
            }
            IconBtn(R.drawable.ic_cam, "عکس", modifier = Modifier.weight(1f), showLabel = homeStyle) {
                val f = vm.files.create("photo.jpg", "image/jpeg")
                camFile = f
                camera.launch(vm.files.uriFor(f.path))
            }
            Box(Modifier.weight(1f)) {
                IconBtn(R.drawable.ic_plus, "بیشتر", modifier = Modifier.fillMaxWidth(), showLabel = homeStyle) { more = true }
                DropdownMenu(more, { more = false }) {
                    DropdownMenuItem({ Text("فایل") }, { more = false; docs.launch(arrayOf("*/*")) })
                    DropdownMenuItem({ Text("عکس از گالری") }, {
                        more = false
                        gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    })
                    DropdownMenuItem({ Text("موقعیت من") }, {
                        more = false
                        if (has(Manifest.permission.ACCESS_FINE_LOCATION) || has(Manifest.permission.ACCESS_COARSE_LOCATION)) vm.addLocation()
                        else locPermission.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                    })
                }
            }
        }
    }
}

@Composable
private fun IconBtn(icon: Int, desc: String, modifier: Modifier, main: Boolean = false, showLabel: Boolean = false, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier.height(if (showLabel) 58.dp else 48.dp).clip(shape)
            .background(if (main) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface)
            .then(if (main) Modifier else Modifier.border(1.dp, MaterialTheme.board.line, shape))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            val tint = if (main) MaterialTheme.board.accentInk else MaterialTheme.colorScheme.onSurface
            Icon(painterResource(icon), contentDescription = desc, tint = tint, modifier = Modifier.size(22.dp))
            if (showLabel) Text(desc, color = tint, style = MaterialTheme.typography.labelSmall, maxLines = 1)
        }
    }
}

/** ضبط صدا: شروع خودکار، زمان‌سنج، «ثبت» یا «بیخیال». */
@Composable
private fun RecordDialog(vm: StreamViewModel, onDone: () -> Unit) {
    val ctx = LocalContext.current
    val recorder = remember { AudioRecorder(ctx) }
    var file by remember { mutableStateOf<StoredFile?>(null) }
    var seconds by remember { mutableIntStateOf(0) }
    var failed by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val f = vm.files.create("audio.m4a", "audio/mp4")
        try {
            recorder.start(vm.files.file(f.path))
            file = f
        } catch (_: Exception) {
            vm.discard(f)
            failed = true
        }
        while (true) {
            delay(1000)
            seconds++
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            // اگر دیالوگ بدون «ثبت» بسته شد، ضبط نیمه‌کاره دور ریخته می‌شود.
            val f = file
            if (f != null) {
                recorder.stop()
                vm.discard(f)
            }
        }
    }
    LaunchedEffect(failed) {
        if (failed) {
            Toast.makeText(ctx, "ضبط صدا شروع نشد", Toast.LENGTH_SHORT).show()
            onDone()
        }
    }
    AlertDialog(
        onDismissRequest = onDone,
        title = { Text("در حال ضبط…") },
        text = { Text(Digits.fa("%d:%02d".format(seconds / 60, seconds % 60)), style = MaterialTheme.typography.headlineMedium) },
        confirmButton = {
            TextButton({
                val f = file
                if (f != null) {
                    file = null
                    if (recorder.stop()) vm.addStored(f) else vm.discard(f)
                }
                onDone()
            }) { Text("ثبت") }
        },
        dismissButton = { TextButton(onDone) { Text("بیخیال") } },
    )
}
