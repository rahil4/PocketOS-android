package app.pocketos.board.system

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdatesTest {
    @Test fun comparesNumericVersionsAndRejectsMalformedTags() {
        assertTrue(AppUpdates.newer("v1.10", "1.9"))
        assertTrue(AppUpdates.newer("v2.0", "1.99"))
        assertFalse(AppUpdates.newer("v1.5", "1.5.0"))
        assertFalse(AppUpdates.newer("v1.4", "1.5"))
        assertFalse(AppUpdates.newer("v2.0-beta", "1.5"))
        assertFalse(AppUpdates.newer("garbage", "1.5"))
    }
}
