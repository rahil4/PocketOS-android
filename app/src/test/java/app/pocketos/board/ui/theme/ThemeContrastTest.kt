package app.pocketos.board.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeContrastTest {
    private fun contrast(foreground: Color, background: Color): Float {
        val a = foreground.luminance()
        val b = background.luminance()
        return (maxOf(a, b) + 0.05f) / (minOf(a, b) + 0.05f)
    }

    @Test
    fun secondaryAndStatusTextRemainReadableOnMainSurfaces() {
        listOf(
            LightBoardColors.muted to LightScheme.background,
            LightBoardColors.muted to LightScheme.surface,
            LightBoardColors.amber to LightScheme.surface,
            LightScheme.primary to LightScheme.surface,
            DarkBoardColors.muted to DarkScheme.background,
            DarkBoardColors.muted to DarkScheme.surface,
            DarkBoardColors.amber to DarkScheme.surface,
            DarkScheme.primary to DarkScheme.surface,
            LightBlueBoardColors.muted to LightBlueScheme.background,
            LightBlueBoardColors.muted to LightBlueScheme.surface,
            LightBlueBoardColors.amber to LightBlueScheme.surface,
            LightBlueScheme.primary to LightBlueScheme.surface,
            LightBlueScheme.onPrimary to LightBlueScheme.primary,
            DarkBlueBoardColors.muted to DarkBlueScheme.background,
            DarkBlueBoardColors.muted to DarkBlueScheme.surface,
            DarkBlueBoardColors.amber to DarkBlueScheme.surface,
            DarkBlueScheme.primary to DarkBlueScheme.surface,
            DarkBlueScheme.onPrimary to DarkBlueScheme.primary,
        ).forEach { (text, background) ->
            val ratio = contrast(text, background)
            assertTrue("Contrast $ratio is below 4.5:1 for $text on $background", ratio >= 4.5f)
        }
    }
}
