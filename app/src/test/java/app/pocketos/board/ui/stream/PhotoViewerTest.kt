package app.pocketos.board.ui.stream

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntSize
import org.junit.Assert.assertEquals
import org.junit.Test

class PhotoViewerTest {
    @Test
    fun panIsBoundedAndResetAtOriginalSize() {
        val viewport = IntSize(200, 100)
        assertEquals(Offset.Zero, boundedPhotoOffset(Offset(90f, -30f), 1f, viewport))
        assertEquals(Offset(100f, -50f), boundedPhotoOffset(Offset(300f, -300f), 2f, viewport))
        assertEquals(Offset(25f, 10f), boundedPhotoOffset(Offset(25f, 10f), 2f, viewport))
    }
}
