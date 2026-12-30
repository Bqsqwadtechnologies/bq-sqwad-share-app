package com.bqsqwad.share.design

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** BQ Sqwad Share palette: deep space navy with electric blue, cyan and mint light. */
object Bq {
    val Bg = Color(0xFF050A1A)
    val Bg2 = Color(0xFF0A1330)
    val Surface = Color(0xFF0E1838)
    val Card = Color(0x1AFFFFFF)
    val CardStrong = Color(0x26FFFFFF)
    val Stroke = Color(0x24FFFFFF)
    val Text = Color(0xFFF3F6FF)
    val Muted = Color(0xFFA3ADCC)
    val Faint = Color(0xFF6B759A)
    val Blue = Color(0xFF2F6BFF)
    val Cyan = Color(0xFF00D4FF)
    val Violet = Color(0xFF8B5CFF)
    val Mint = Color(0xFF19E3B1)
    val Orange = Color(0xFFFF8A3D)
    val Yellow = Color(0xFFFFC94D)
    val Pink = Color(0xFFFF4D8D)
    val Red = Color(0xFFFF5470)

    val Primary = Brush.linearGradient(listOf(Blue, Cyan))
    val Receive = Brush.linearGradient(listOf(Mint, Cyan))
    val Warm = Brush.linearGradient(listOf(Orange, Yellow))
    val Hot = Brush.linearGradient(listOf(Pink, Violet))
    val VioletBrush = Brush.linearGradient(listOf(Violet, Blue))
    val Success = Brush.linearGradient(listOf(Color(0xFF22C55E), Mint))
    val Danger = Brush.linearGradient(listOf(Red, Pink))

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

@Suppress("UNUSED_PARAMETER")
@Composable
fun ShareTheme(dark: Boolean = true, accent: String = "royal", content: @Composable () -> Unit) {
    val a = Bq.accent(accent)
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = a,
            onPrimary = Color.White,
            secondary = Bq.Cyan,
            onSecondary = Bq.Bg,
            tertiary = Bq.Mint,
            background = Bq.Bg,
            onBackground = Bq.Text,
            surface = Bq.Surface,
            onSurface = Bq.Text,
            surfaceVariant = Bq.Bg2,
            onSurfaceVariant = Bq.Muted,
            surfaceContainer = Bq.Bg2,
            surfaceContainerHigh = Bq.Surface,
            surfaceContainerHighest = Color(0xFF16224A),
            surfaceContainerLow = Bq.Bg2,
            outline = Bq.Stroke,
            outlineVariant = Bq.Stroke,
            error = Bq.Red,
        ),
        typography = Type,
        shapes = Shapes(
            small = RoundedCornerShape(12.dp),
            medium = RoundedCornerShape(ShareTokens.Radius),
            large = RoundedCornerShape(28.dp),
        ),
        content = content,
    )
}
