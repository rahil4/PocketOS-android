package app.pocketos.board.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28, 34])
class PhotoGalleryTest {
    @Test
    fun missingSourceFailsBeforeCreatingGalleryEntry() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val missing = File(context.cacheDir, "missing-photo-for-test.jpg").apply { delete() }
        val result = runCatching { PhotoGallery.save(context, missing, "photo.jpg", "image/jpeg") }
        assertTrue(result.isFailure)
    }
}
