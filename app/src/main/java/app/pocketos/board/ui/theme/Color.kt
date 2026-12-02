package app.pocketos.board.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

/**
 * رنگ‌های دفتر؛ سبز آرام، زمینهٔ روشن گرم و تیرهٔ خوانا، آواتار آبی‌خاکستری و نوار پرونده‌های رنگی.
 * قرمز در هیچ‌جای اپ نیست؛ «مانده» کهربایی است.
 */
data class BoardColors(
    val amber: Color,
    val amberSoft: Color,
    /** رنگ «انجام شد» و تأیید (همان accent). */
    val ok: Color,
    val okSoft: Color,
    /** سطح بالاآمده (raised). */
    val slate: Color,
    val muted: Color,
    /** زمینهٔ ملایم accent (چیپ تگ). */
    val accentSoft: Color,
    val accentInk: Color,
    val line: Color,
    /** متقاضی: آواتار، نوار گروه و سربرگ. */
    val cu: Color,
    val cuBg: Color,
    val cuLine: Color,
    val cuInk: Color,
    val info: Color,
    /** رنگ نوار پرونده‌ها؛ پرونده با id % 6 یکی را برمی‌دارد. */
    val caseStripes: List<Color>,
)

internal val LightBoardColors = BoardColors(
    amber = Color(0xFF985C12), amberSoft = Color(0xFFF7EEDF),
    ok = Color(0xFF2F7D50), okSoft = Color(0xFFE2EDE7),
    slate = Color(0xFFEEF1EC), muted = Color(0xFF59695D),
    accentSoft = Color(0xFFE2EDE7), accentInk = Color.White,
    line = Color(0xFFDDE3DA),
    cu = Color(0xFF3F74B5), cuBg = Color(0xFFE8F0FA), cuLine = Color(0xFFC6D6EA), cuInk = Color.White,
    info = Color(0xFF2C6AA0),
    caseStripes = listOf(
        Color(0xFFB9801A), Color(0xFF7A5BC0), Color(0xFFC25A4B),
        Color(0xFF2D8F85), Color(0xFF5B9244), Color(0xFFB85D8A),
    ),
)

internal val DarkBoardColors = BoardColors(
    amber = Color(0xFFE2B872), amberSoft = Color(0xFF2B2418),
    ok = Color(0xFF8CC9A1), okSoft = Color(0xFF29382C),
    slate = Color(0xFF1F2822), muted = Color(0xFFAEBBB0),
    accentSoft = Color(0xFF29382C), accentInk = Color(0xFF0C1710),
    line = Color(0xFF262F29),
    cu = Color(0xFF6F9BD4), cuBg = Color(0xFF1A2634), cuLine = Color(0xFF2B3A4D), cuInk = Color(0xFF0B1420),
    info = Color(0xFF8BB6D9),
    caseStripes = listOf(
        Color(0xFFD9A441), Color(0xFF9B7FD6), Color(0xFFD9786A),
        Color(0xFF4FB3A9), Color(0xFF7FB56A), Color(0xFFD17FA8),
    ),
)

// خطا هم قرمز نیست: کهربایی. سطح‌های M3 (سطح پنجره‌ها، منوها) صریح تنظیم شده‌اند تا بنفشِ پیش‌فرض نیاید.
internal val LightScheme: ColorScheme = lightColorScheme(
    primary = Color(0xFF2F7D50), onPrimary = Color.White,
    primaryContainer = Color(0xFFE2EDE7), onPrimaryContainer = Color(0xFF1C2620),
    secondary = Color(0xFF59695D), onSecondary = Color.White,
    background = Color(0xFFF7F6EF), onBackground = Color(0xFF1C2620),
    surface = Color(0xFFFFFEFA), onSurface = Color(0xFF1C2620),
    surfaceVariant = Color(0xFFEEF1EC), onSurfaceVariant = Color(0xFF59695D),
    surfaceTint = Color(0xFF2F7D50),
    surfaceContainerLowest = Color(0xFFFFFEFA), surfaceContainerLow = Color(0xFFFFFEFA), surfaceContainer = Color(0xFFFFFEFA),
    surfaceContainerHigh = Color(0xFFFFFEFA), surfaceContainerHighest = Color(0xFFEEF1EC),
    outline = Color(0xFFDDE3DA), outlineVariant = Color(0xFFDDE3DA),
    error = Color(0xFF985C12), onError = Color.White,
    errorContainer = Color(0xFFF7EEDF), onErrorContainer = Color(0xFF5C3C08),
)

internal val DarkScheme: ColorScheme = darkColorScheme(
    primary = Color(0xFF8CC9A1), onPrimary = Color(0xFF0C1710),
    primaryContainer = Color(0xFF29382C), onPrimaryContainer = Color(0xFFE8EEE9),
    secondary = Color(0xFFAEBBB0), onSecondary = Color(0xFF111613),
    background = Color(0xFF111613), onBackground = Color(0xFFE8EEE9),
    surface = Color(0xFF192019), onSurface = Color(0xFFE8EEE9),
    surfaceVariant = Color(0xFF1F2822), onSurfaceVariant = Color(0xFFAEBBB0),
    surfaceTint = Color(0xFF8CC9A1),
    surfaceContainerLowest = Color(0xFF111613), surfaceContainerLow = Color(0xFF192019), surfaceContainer = Color(0xFF192019),
    surfaceContainerHigh = Color(0xFF1F2822), surfaceContainerHighest = Color(0xFF263029),
    outline = Color(0xFF262F29), outlineVariant = Color(0xFF262F29),
    error = Color(0xFFE2B872), onError = Color(0xFF111613),
    errorContainer = Color(0xFF2B2418), onErrorContainer = Color(0xFFF3DDA8),
)

// پالت آبی در دو حالت روشن و تیره؛ رنگ هشدار و نوار پرونده‌ها مستقل می‌مانند.
internal val LightBlueBoardColors = LightBoardColors.copy(
    ok = Color(0xFF306CA0), okSoft = Color(0xFFE2EEF8),
    slate = Color(0xFFEDF2F6), muted = Color(0xFF556773),
    accentSoft = Color(0xFFE2EEF8), accentInk = Color.White,
    line = Color(0xFFDAE3EB), info = Color(0xFF7555A0),
)
internal val DarkBlueBoardColors = DarkBoardColors.copy(
    ok = Color(0xFF91BEDF), okSoft = Color(0xFF263847),
    slate = Color(0xFF1D2832), muted = Color(0xFFACBBC6),
    accentSoft = Color(0xFF263847), accentInk = Color(0xFF0B1720),
    line = Color(0xFF26343E), info = Color(0xFFB9A5DD),
)
internal val LightBlueScheme = LightScheme.copy(
    primary = Color(0xFF306CA0), onPrimary = Color.White,
    primaryContainer = Color(0xFFE2EEF8), onPrimaryContainer = Color(0xFF192630),
    secondary = Color(0xFF556773),
    background = Color(0xFFF5F8FA), onBackground = Color(0xFF192630),
    surface = Color(0xFFFCFEFF), onSurface = Color(0xFF192630),
    surfaceVariant = Color(0xFFEDF2F6), onSurfaceVariant = Color(0xFF556773),
    surfaceTint = Color(0xFF306CA0),
    surfaceContainerLowest = Color(0xFFFCFEFF), surfaceContainerLow = Color(0xFFFCFEFF), surfaceContainer = Color(0xFFFCFEFF),
    surfaceContainerHigh = Color(0xFFFCFEFF), surfaceContainerHighest = Color(0xFFEDF2F6),
    outline = Color(0xFFDAE3EB), outlineVariant = Color(0xFFDAE3EB),
)
internal val DarkBlueScheme = DarkScheme.copy(
    primary = Color(0xFF91BEDF), onPrimary = Color(0xFF0B1720),
    primaryContainer = Color(0xFF263847), onPrimaryContainer = Color(0xFFE6EDF2),
    secondary = Color(0xFFACBBC6), onSecondary = Color(0xFF10171C),
    background = Color(0xFF10171C), onBackground = Color(0xFFE6EDF2),
    surface = Color(0xFF182129), onSurface = Color(0xFFE6EDF2),
    surfaceVariant = Color(0xFF1D2832), onSurfaceVariant = Color(0xFFACBBC6),
    surfaceTint = Color(0xFF91BEDF),
    surfaceContainerLowest = Color(0xFF10171C), surfaceContainerLow = Color(0xFF182129), surfaceContainer = Color(0xFF182129),
    surfaceContainerHigh = Color(0xFF1D2832), surfaceContainerHighest = Color(0xFF26343E),
    outline = Color(0xFF26343E), outlineVariant = Color(0xFF26343E),
)
