package app.unbothered.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import app.unbothered.R

/** Palette, taken from the Sky app icon. */
object C {
    val Sky = Color(0xFF6CB6FF)       // icon background, hero card, switches
    val SkyDeep = Color(0xFF1E6FD9)   // links and text that needs contrast on white
    val SkySoft = Color(0xFFE5F2FF)   // tinted chips and icon tiles
    val Ink = Color(0xFF0E1A2B)       // text, lenses, primary button
    val Muted = Color(0xFF6B7591)
    val Faint = Color(0xFF9AA2B8)
    val Surface = Color(0xFFF3F6FA)   // screen background
    val Card = Color.White
    val Line = Color(0xFFEEF0F5)
    val Off = Color(0xFFD5DAE6)
    val GreySoft = Color(0xFFEEF0F5)
    val Grey = Color(0xFF5A6480)
    val GreenSoft = Color(0xFFE3F8EC)
    val Green = Color(0xFF147A45)
    val Live = Color(0xFF1FD07A)
}

val Inter = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_bold, FontWeight.Bold),
)

/** Text styles used across the screens. */
object T {
    val display = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Bold, fontSize = 30.sp, lineHeight = 33.sp, letterSpacing = (-0.8).sp, color = C.Ink)
    val heroTitle = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Bold, fontSize = 30.sp, lineHeight = 33.sp, letterSpacing = (-0.8).sp, color = C.Ink)
    val brand = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Bold, fontSize = 20.sp, letterSpacing = (-0.3).sp, color = C.Ink)
    val section = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Bold, fontSize = 17.sp, letterSpacing = (-0.2).sp, color = C.Ink)
    val body = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 21.sp, color = C.Muted)
    val rowTitle = TextStyle(fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = C.Ink)
    val small = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Normal, fontSize = 13.sp, lineHeight = 17.sp, color = C.Muted)
    val caption = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Medium, fontSize = 12.sp, color = C.Muted)
    val overline = TextStyle(fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, letterSpacing = 0.8.sp, color = C.Muted)
    val stat = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Bold, fontSize = 26.sp, letterSpacing = (-0.8).sp, color = C.Ink)
    val link = TextStyle(fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = C.SkyDeep)
    val button = TextStyle(fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, color = Color.White)
    val tag = TextStyle(fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 11.sp)
}

private fun Typography.inter(): Typography = Typography(
    displayLarge = displayLarge.copy(fontFamily = Inter),
    displayMedium = displayMedium.copy(fontFamily = Inter),
    displaySmall = displaySmall.copy(fontFamily = Inter),
    headlineLarge = headlineLarge.copy(fontFamily = Inter),
    headlineMedium = headlineMedium.copy(fontFamily = Inter),
    headlineSmall = headlineSmall.copy(fontFamily = Inter),
    titleLarge = titleLarge.copy(fontFamily = Inter),
    titleMedium = titleMedium.copy(fontFamily = Inter),
    titleSmall = titleSmall.copy(fontFamily = Inter),
    bodyLarge = bodyLarge.copy(fontFamily = Inter),
    bodyMedium = bodyMedium.copy(fontFamily = Inter),
    bodySmall = bodySmall.copy(fontFamily = Inter),
    labelLarge = labelLarge.copy(fontFamily = Inter),
    labelMedium = labelMedium.copy(fontFamily = Inter, fontWeight = FontWeight.SemiBold),
    labelSmall = labelSmall.copy(fontFamily = Inter),
)

@Composable
fun UnbotheredTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = C.SkyDeep,
            onPrimary = Color.White,
            background = C.Surface,
            onBackground = C.Ink,
            surface = C.Card,
            onSurface = C.Ink,
        ),
        typography = Typography().inter(),
    ) {
        ProvideTextStyle(T.body, content)
    }
}
