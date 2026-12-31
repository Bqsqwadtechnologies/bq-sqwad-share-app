package com.bqsqwad.share.design

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** One complete colour set. Dark and Light are designed as a pair: same hues, tuned for contrast. */
data class BqPalette(
    val isDark: Boolean,
    val bg: Color, val bg2: Color, val surface: Color, val card: Color, val cardStrong: Color, val stroke: Color,
    val text: Color, val muted: Color, val faint: Color,
    val blue: Color, val cyan: Color, val violet: Color, val mint: Color, val orange: Color, val yellow: Color, val pink: Color, val red: Color,
    val heroStart: Color, val heroMid: Color, val heroEnd: Color,
    val glowAlpha: Float,
)

val DarkPalette = BqPalette(
    isDark = true,
    bg = Color(0xFF050A1A), bg2 = Color(0xFF0A1330), surface = Color(0xFF0E1838),
    card = Color(0x1AFFFFFF), cardStrong = Color(0x26FFFFFF), stroke = Color(0x24FFFFFF),
    text = Color(0xFFF3F6FF), muted = Color(0xFFA3ADCC), faint = Color(0xFF6B759A),
    blue = Color(0xFF2F6BFF), cyan = Color(0xFF00D4FF), violet = Color(0xFF8B5CFF), mint = Color(0xFF19E3B1),
    orange = Color(0xFFFF8A3D), yellow = Color(0xFFFFC94D), pink = Color(0xFFFF4D8D), red = Color(0xFFFF5470),
    heroStart = Color(0xFF13245C), heroMid = Color(0xFF0B1A47), heroEnd = Color(0xFF0A2B4D),
    glowAlpha = 1f,
)

val LightPalette = BqPalette(
    isDark = false,
    bg = Color(0xFFF3F6FC), bg2 = Color(0xFFE9EFFA), surface = Color(0xFFFFFFFF),
    card = Color(0xFFFFFFFF), cardStrong = Color(0xFFEEF3FF), stroke = Color(0x1F102A66),
    text = Color(0xFF0B1533), muted = Color(0xFF55617F), faint = Color(0xFF8B95B0),
    blue = Color(0xFF2458F5), cyan = Color(0xFF0A8FD8), violet = Color(0xFF7046F0), mint = Color(0xFF0E9F78),
    orange = Color(0xFFEE7424), yellow = Color(0xFFF2B21B), pink = Color(0xFFE83E7E), red = Color(0xFFE5394F),
    heroStart = Color(0xFFDCE7FF), heroMid = Color(0xFFEAF1FF), heroEnd = Color(0xFFDDF4FF),
    glowAlpha = 0.45f,
)

/** BQ Sqwad Share colours. Every value follows the active palette, so `Bq.*` switches with the theme. */
object Bq {
    var palette by mutableStateOf(DarkPalette)
    val isDark get() = palette.isDark
    val Bg get() = palette.bg
    val Bg2 get() = palette.bg2
    val Surface get() = palette.surface
    val Card get() = palette.card
    val CardStrong get() = palette.cardStrong
    val Stroke get() = palette.stroke
    val Text get() = palette.text
    val Muted get() = palette.muted
    val Faint get() = palette.faint
    val Blue get() = palette.blue
    val Cyan get() = palette.cyan
    val Violet get() = palette.violet
    val Mint get() = palette.mint
    val Orange get() = palette.orange
    val Yellow get() = palette.yellow
    val Pink get() = palette.pink
    val Red get() = palette.red
    /** Text/icons placed on a bright accent surface such as a yellow badge. */
    val OnAccent = Color(0xFF14110A)

    val Primary get() = Brush.linearGradient(listOf(Blue, Cyan))
    val Receive get() = Brush.linearGradient(listOf(Mint, Cyan))
    val Warm get() = Brush.linearGradient(listOf(Orange, Yellow))
    val Hot get() = Brush.linearGradient(listOf(Pink, Violet))
    val VioletBrush get() = Brush.linearGradient(listOf(Violet, Blue))
    val Success get() = Brush.linearGradient(listOf(if (isDark) Color(0xFF22C55E) else Color(0xFF16A34A), Mint))
    val Danger get() = Brush.linearGradient(listOf(Red, Pink))
    val Hero get() = Brush.linearGradient(listOf(palette.heroStart, palette.heroMid, palette.heroEnd))

    fun accent(name: String): Color = when (name) {
        "violet" -> Violet
        "mint" -> Mint
        "ember" -> Orange
        else -> Blue
    }
}

object ShareTokens {
    val Space = 16.dp
    val Radius = 22.dp
    val Touch = 48.dp
    val Royal get() = Bq.Blue
    val Sky get() = Bq.Cyan
    val Navy get() = Bq.Bg
    val Mint get() = Bq.Mint
}

val Poppins = FontFamily(
    Font(R.font.poppins_regular, FontWeight.Normal),
    Font(R.font.poppins_medium, FontWeight.Medium),
    Font(R.font.poppins_semibold, FontWeight.SemiBold),
    Font(R.font.poppins_bold, FontWeight.Bold),
    Font(R.font.poppins_extrabold, FontWeight.ExtraBold),
)

private fun t(size: Int, weight: FontWeight, line: Int = (size * 1.35).toInt(), spacing: Double = 0.0) =
    TextStyle(fontFamily = Poppins, fontWeight = weight, fontSize = size.sp, lineHeight = line.sp, letterSpacing = spacing.sp)

private val Type = Typography(
    displayLarge = t(44, FontWeight.ExtraBold, 50, -0.5),
    displayMedium = t(36, FontWeight.ExtraBold, 42, -0.4),
    displaySmall = t(28, FontWeight.Bold, 34, -0.2),
    headlineLarge = t(28, FontWeight.Bold, 34),
    headlineMedium = t(24, FontWeight.Bold, 30),
    headlineSmall = t(20, FontWeight.Bold, 26),
    titleLarge = t(18, FontWeight.SemiBold, 24),
    titleMedium = t(16, FontWeight.SemiBold, 22),
    titleSmall = t(14, FontWeight.SemiBold, 20),
    bodyLarge = t(16, FontWeight.Normal, 24),
    bodyMedium = t(14, FontWeight.Normal, 21),
    bodySmall = t(12, FontWeight.Normal, 17),
    labelLarge = t(14, FontWeight.SemiBold, 18, 0.1),
    labelMedium = t(12, FontWeight.Medium, 16, 0.2),
    labelSmall = t(10, FontWeight.Medium, 14, 0.3),
)

/** Resolves the saved theme setting ("dark", "light" or "system"). Dark is the default. */
@Composable
fun resolveDark(mode: String?): Boolean = when (mode) {
    "light" -> false
    "system" -> isSystemInDarkTheme()
    else -> true
}

@Composable
fun ShareTheme(dark: Boolean = true, accent: String = "royal", content: @Composable () -> Unit) {
    val palette = if (dark) DarkPalette else LightPalette
    if (Bq.palette !== palette) Bq.palette = palette
    val a = Bq.accent(accent)
    val scheme = if (dark) darkColorScheme(
        primary = a, onPrimary = Color.White, secondary = palette.cyan, onSecondary = palette.bg, tertiary = palette.mint,
        background = palette.bg, onBackground = palette.text, surface = palette.surface, onSurface = palette.text,
        surfaceVariant = palette.bg2, onSurfaceVariant = palette.muted, surfaceContainer = palette.bg2,
        surfaceContainerHigh = palette.surface, surfaceContainerHighest = Color(0xFF16224A), surfaceContainerLow = palette.bg2,
        outline = palette.stroke, outlineVariant = palette.stroke, error = palette.red,
    ) else lightColorScheme(
        primary = a, onPrimary = Color.White, secondary = palette.cyan, onSecondary = Color.White, tertiary = palette.mint,
        background = palette.bg, onBackground = palette.text, surface = palette.surface, onSurface = palette.text,
        surfaceVariant = palette.bg2, onSurfaceVariant = palette.muted, surfaceContainer = palette.surface,
        surfaceContainerHigh = palette.surface, surfaceContainerHighest = palette.bg2, surfaceContainerLow = palette.surface,
        outline = Color(0x33102A66), outlineVariant = palette.stroke, error = palette.red,
    )
    MaterialTheme(
        colorScheme = scheme,
        typography = Type,
        shapes = Shapes(
            small = RoundedCornerShape(12.dp),
            medium = RoundedCornerShape(ShareTokens.Radius),
            large = RoundedCornerShape(28.dp),
        ),
        content = content,
    )
}
