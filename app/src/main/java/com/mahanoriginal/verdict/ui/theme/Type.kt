package com.mahanoriginal.verdict.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.mahanoriginal.verdict.R

val LatinFontFamily = FontFamily(
    Font(R.font.verdict_latin_regular, FontWeight.Normal),
    Font(R.font.verdict_latin_medium, FontWeight.Medium),
    Font(R.font.verdict_latin_semibold, FontWeight.SemiBold),
    Font(R.font.verdict_latin_bold, FontWeight.Bold)
)

val PersianFontFamily = FontFamily(
    Font(R.font.verdict_persian_regular, FontWeight.Normal),
    Font(R.font.verdict_persian_medium, FontWeight.Medium),
    Font(R.font.verdict_persian_semibold, FontWeight.SemiBold),
    Font(R.font.verdict_persian_bold, FontWeight.Bold)
)

fun verdictTypography(isPersian: Boolean): Typography {
    val primary = if (isPersian) PersianFontFamily else LatinFontFamily
    val displayTracking = if (isPersian) 0.sp else (-0.8).sp
    val labelTracking = if (isPersian) 0.sp else 0.96.sp

    return Typography(
        displayLarge = TextStyle(fontFamily = primary, fontWeight = FontWeight.Bold, fontSize = 40.sp, lineHeight = 46.sp, letterSpacing = displayTracking),
        displayMedium = TextStyle(fontFamily = primary, fontWeight = FontWeight.Bold, fontSize = 34.sp, lineHeight = 40.sp, letterSpacing = displayTracking),
        headlineMedium = TextStyle(fontFamily = primary, fontWeight = FontWeight.SemiBold, fontSize = 24.sp, lineHeight = 32.sp, letterSpacing = if (isPersian) 0.sp else (-0.3).sp),
        titleLarge = TextStyle(fontFamily = primary, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 28.sp),
        titleMedium = TextStyle(fontFamily = primary, fontWeight = FontWeight.Medium, fontSize = 17.sp, lineHeight = 24.sp),
        bodyLarge = TextStyle(fontFamily = primary, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 24.sp),
        bodyMedium = TextStyle(fontFamily = primary, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 21.sp),
        labelLarge = TextStyle(fontFamily = primary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, lineHeight = 18.sp, letterSpacing = labelTracking),
        labelMedium = TextStyle(fontFamily = primary, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = labelTracking),
        labelSmall = TextStyle(fontFamily = primary, fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 14.sp, letterSpacing = labelTracking)
    )
}

val TabularNumberStyle = TextStyle(
    fontFamily = LatinFontFamily,
    fontWeight = FontWeight.Bold,
    fontFeatureSettings = "tnum"
)
