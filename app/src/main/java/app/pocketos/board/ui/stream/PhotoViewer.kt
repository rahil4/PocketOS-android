package app.pocketos.board.ui.stream

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import app.pocketos.board.data.PhotoGallery
import app.pocketos.board.data.db.ItemEntity
import coil.compose.AsyncImage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

internal fun boundedPhotoOffset(offset: Offset, scale: Float, size: IntSize): Offset {
    if (scale <= 1f || size.width <= 0 || size.height <= 0) return Offset.Zero
    val maxX = (size.width * (scale - 1f) / 2f).coerceAtLeast(0f)
    val maxY = (size.height * (scale - 1f) / 2f).coerceAtLeast(0f)
    return Offset(offset.x.coerceIn(-maxX, maxX), offset.y.coerceIn(-maxY, maxY))
}

/** نمایش عکس بدون تغییر فایل اصلی؛ بزرگ‌نمایی فقط روی نمای تصویر اعمال می‌شود. */
@Composable
fun PhotoViewer(item: ItemEntity, vm: StreamViewModel, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val path = item.filePath ?: return
    val scope = rememberCoroutineScope()
    var scale by remember(path) { mutableFloatStateOf(1f) }
    var offset by remember(path) { mutableStateOf(Offset.Zero) }
    var viewport by remember { mutableStateOf(IntSize.Zero) }
    var saving by remember { mutableStateOf(false) }
    var imageError by remember(path) { mutableStateOf(false) }

    fun saveToGallery() {
        if (saving) return
        saving = true
        scope.launch {
            try {
                PhotoGallery.save(ctx.applicationContext, vm.files.file(path), item.fileName, item.mime)
                Toast.makeText(ctx, "عکس در گالری ذخیره شد", Toast.LENGTH_SHORT).show()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                Toast.makeText(ctx, "ذخیرهٔ عکس ممکن نشد؛ فایل و فضای خالی را بررسی کنید", Toast.LENGTH_LONG).show()
            } finally {
                saving = false
            }
        }
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) saveToGallery()
        else Toast.makeText(ctx, "برای ذخیره در گالری، مجوز حافظه لازم است", Toast.LENGTH_LONG).show()
    }

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().background(Color.Black).statusBarsPadding().navigationBarsPadding()) {
            Box(
                Modifier.weight(1f).fillMaxWidth().clipToBounds().onSizeChanged {
                    viewport = it
                    offset = boundedPhotoOffset(offset, scale, it)
                }.pointerInput(path) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val nextScale = (scale * zoom).coerceIn(1f, 5f)
                        offset = boundedPhotoOffset(offset * (nextScale / scale) + pan, nextScale, viewport)
                        scale = nextScale
                    }
                },
                contentAlignment = Alignment.Center,
            ) {
                AsyncImage(
                    model = vm.files.file(path), contentDescription = item.fileName ?: "عکس",
                    onError = { imageError = true }, onSuccess = { imageError = false },
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize().graphicsLayer {
                        scaleX = scale; scaleY = scale
                        translationX = offset.x; translationY = offset.y
                    },
                )
                if (imageError) Text("عکس پیدا نشد یا قابل نمایش نیست", color = Color.White)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                TextButton(onClick = {
                    if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P &&
                        ContextCompat.checkSelfPermission(ctx, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED
                    ) permission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE) else saveToGallery()
                }, enabled = !saving) { Text(if (saving) "در حال ذخیره…" else "ذخیره در گالری", color = Color.White) }
                TextButton({ shareFile(ctx, vm.files, item) }) { Text("اشتراک", color = Color.White) }
            }
            Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                TextButton({ scale = 1f; offset = Offset.Zero }) { Text("اندازهٔ اصلی", color = Color.White) }
                TextButton({ vm.pin(item); onClose() }) { Text(if (item.pinnedAt != null) "برداشتن سنجاق" else "سنجاق", color = Color.White) }
                TextButton(onClose) { Text("بستن", color = Color.White) }
            }
        }
    }
}
