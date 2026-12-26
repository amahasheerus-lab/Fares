package com.amahasheeruslab.hurooffares.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import com.amahasheeruslab.hurooffares.R

object Ink {
    val navy = Color(0xFF22405A)
    val sea = Color(0xFF1F7A8C)
    val seaDeep = Color(0xFF17616F)
    val turquoise = Color(0xFF3FA7A3)
    val foam = Color(0xFFCFE8E4)
    val sand = Color(0xFFFBF3E4)
    val sandDeep = Color(0xFFE9D3AC)
    val sun = Color(0xFFF4B942)
    val amber = Color(0xFFD98E2B)
    val coral = Color(0xFFE8705A)
    val coralDeep = Color(0xFFB8432F)
    val leaf = Color(0xFF6FA76B)
    val leafDeep = Color(0xFF3F7049)
    val violet = Color(0xFF8A6BAE)
    val brown = Color(0xFF8B5E3C)
    val ivory = Color(0xFFFFFAF0)
    val muted = Color(0xFF55687A)
}

/** خط النسخ للحروف والكلمات المشكولة، وخط الواجهة لبقية النصوص. */
val Naskh = FontFamily(
    Font(R.font.scheherazade_regular, FontWeight.Normal),
    Font(R.font.scheherazade_bold, FontWeight.Bold),
)
val Rounded = FontFamily(
    Font(R.font.baloo_medium, FontWeight.Medium),
    Font(R.font.baloo_semibold, FontWeight.SemiBold),
)

val LocalCalm = staticCompositionLocalOf { false }

/** أبعاد النافذة بعد حواف النظام. */
data class Space(val width: Dp, val height: Dp) {
    val wide get() = width > height
    val short get() = minOf(width, height)
    val tablet get() = short.value >= 600
}

@Composable
fun FaresTheme(calm: Boolean, content: @Composable () -> Unit) {
    val base = TextStyle(fontFamily = Rounded, fontWeight = FontWeight.Medium, color = Ink.navy)
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Ink.sea, onPrimary = Color.White, secondary = Ink.coralDeep, background = Ink.sand,
            onBackground = Ink.navy, surface = Ink.ivory, onSurface = Ink.navy, onSurfaceVariant = Ink.muted,
            surfaceContainerHigh = Ink.ivory, primaryContainer = Ink.foam, onPrimaryContainer = Ink.navy,
        ),
        typography = Typography(
            headlineMedium = base.copy(fontSize = 26.sp, lineHeight = 36.sp, fontWeight = FontWeight.SemiBold),
            titleLarge = base.copy(fontSize = 21.sp, lineHeight = 30.sp, fontWeight = FontWeight.SemiBold),
            bodyLarge = base.copy(fontSize = 17.sp, lineHeight = 28.sp),
            bodyMedium = base.copy(fontSize = 15.sp, lineHeight = 24.sp),
            labelLarge = base.copy(fontSize = 17.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold),
        ),
    ) {
        // الواجهة عربية دائمًا مهما كانت لغة الجهاز.
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl, LocalCalm provides calm, content = content)
    }
}

@Composable
fun WithSpace(modifier: Modifier = Modifier, content: @Composable (Space) -> Unit) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        val space = Space(maxWidth, maxHeight)
        Box(Modifier.fillMaxSize()) { content(space) }
    }
}
