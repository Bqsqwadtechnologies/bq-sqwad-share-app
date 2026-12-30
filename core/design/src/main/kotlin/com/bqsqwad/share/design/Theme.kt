package com.bqsqwad.share.design

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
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

/**
 * BQ Sqwad Share palette. Two matched themes share one set of names, so every
 * screen switches together: "Midnight" (deep navy) and "Daylight" (clean white).
 * Accent hues are tuned per theme so text and icons keep strong contrast.
 */
object Bq {
    /** Set once per frame by [ShareTheme]; screens read colours through the getters below. */
    var isDark by mutableStateOf(true)

    private fun pick(dark: Long, light: Long) = Color(if (isDark) dark else light)

    val Bg get() = pick(0xFF050A1A, 0xFFF3F6FC)
    val Bg2 get() = pick(0xFF0A1330, 0xFFE8EEF9)
    val Surface get() = pick(0xFF0E1838, 0xFFFFFFFF)
    val Card get() = pick(0x1AFFFFFF, 0xFFFFFFFF)
    val CardStrong get() = pick(0x26FFFFFF, 0xFFEEF3FC)
    /** Track behind progress bars and rings. */
    val Track get() = pick(0x1FFFFFFF, 0xFFE2E8F4)
    val Stroke get() = pick(0x24FFFFFF, 0xFFDDE4F1)
    val Text get() = pick(0xFFF3F6FF, 0xFF0B1530)
    val Muted get() = pick(0xFFA3ADCC, 0xFF56617F)
    val Faint get() = pick(0xFF6B759A, 0xFF8C95AF)
    /** Text that sits on yellow badges and other bright fills in both themes. */
    val Ink = Color(0xFF0B1530)
    val Blue get() = pick(0xFF2F6BFF, 0xFF2459F0)
    val Cyan get() = pick(0xFF00D4FF, 0xFF0091C7)
    val Violet get() = pick(0xFF8B5CFF, 0xFF7445F0)
    val Mint get() = pick(0xFF19E3B1, 0xFF00A882)
    val Orange get() = pick(0xFFFF8A3D, 0xFFF0701F)
    val Yellow get() = pick(0xFFFFC94D, 0xFFFFB800)
    val Pink get() = pick(0xFFFF4D8D, 0xFFE8336F)
    val Red get() = pick(0xFFFF5470, 0xFFE0344F)

    val Primary get() = Brush.linearGradient(listOf(Blue, Cyan))
    val Receive get() = Brush.linearGradient(listOf(Mint, Cyan))
    val Warm get() = Brush.linearGradient(listOf(Orange, Yellow))
    val Hot get() = Brush.linearGradient(listOf(Pink, Violet))
    val VioletBrush get() = Brush.linearGradient(listOf(Violet, Blue))
    val Success get() = Brush.linearGradient(listOf(Color(0xFF22C55E), Mint))
    val Danger get() = Brush.linearGradient(listOf(Red, Pink))

    /** Big feature cards (home hero, profile). */
    val Hero get() = if (isDark) Brush.linearGradient(listOf(Color(0xFF13245C), Color(0xFF0B1A47), Color(0xFF0A2B4D)))
        else Brush.linearGradient(listOf(Color(0xFFFFFFFF), Color(0xFFEAF1FF), Color(0xFFE3F6FF)))
    /** Shadow used under white cards in Daylight; invisible in Midnight. */
    val Elevation get() = if (isDark) 0f else 1f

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
    val Royal = Bq.Blue
    val Sky = Bq.Cyan
    val Navy = Bq.Bg
    val Mint = Bq.Mint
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

@Composable
fun ShareTheme(dark: Boolean = true, accent: String = "royal", content: @Composable () -> Unit) {
    // Switch the palette before anything below reads it.
    if (Bq.isDark != dark) Bq.isDark = dark
    val a = Bq.accent(accent)
    val scheme = if (dark) darkColorScheme(
        primary = a, onPrimary = Color.White, secondary = Bq.Cyan, onSecondary = Bq.Bg, tertiary = Bq.Mint,
        background = Bq.Bg, onBackground = Bq.Text, surface = Bq.Surface, onSurface = Bq.Text,
        surfaceVariant = Bq.Bg2, onSurfaceVariant = Bq.Muted, surfaceContainer = Bq.Bg2,
        surfaceContainerHigh = Bq.Surface, surfaceContainerHighest = Color(0xFF16224A), surfaceContainerLow = Bq.Bg2,
        outline = Bq.Stroke, outlineVariant = Bq.Stroke, error = Bq.Red,
    ) else lightColorScheme(
        primary = a, onPrimary = Color.White, secondary = Bq.Cyan, onSecondary = Color.White, tertiary = Bq.Mint,
        background = Bq.Bg, onBackground = Bq.Text, surface = Bq.Surface, onSurface = Bq.Text,
        surfaceVariant = Bq.Bg2, onSurfaceVariant = Bq.Muted, surfaceContainer = Color(0xFFF7F9FE),
        surfaceContainerHigh = Color.White, surfaceContainerHighest = Color(0xFFEEF3FC), surfaceContainerLow = Color(0xFFF7F9FE),
        outline = Color(0xFFC9D3E6), outlineVariant = Bq.Stroke, error = Bq.Red,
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
