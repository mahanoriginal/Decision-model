package com.mahanoriginal.verdict.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.mahanoriginal.verdict.domain.AppLanguage

private val VerdictDarkScheme = darkColorScheme(
    primary = VerdictColors.Lime,
    onPrimary = VerdictColors.Ink,
    primaryContainer = VerdictColors.DeepLime,
    onPrimaryContainer = VerdictColors.Ink,
    secondary = VerdictColors.Teal,
    onSecondary = VerdictColors.Ink,
    tertiary = VerdictColors.Amber,
    onTertiary = VerdictColors.Ink,
    error = VerdictColors.Coral,
    onError = VerdictColors.Ink,
    background = VerdictColors.Ink,
    onBackground = VerdictColors.TextBone,
    surface = VerdictColors.SurfaceRaised,
    onSurface = VerdictColors.TextBone,
    surfaceVariant = VerdictColors.Card,
    onSurfaceVariant = VerdictColors.TextSecondary,
    outline = VerdictColors.Border,
    outlineVariant = VerdictColors.ProbabilityTrack
)

@Composable
fun VerdictTheme(
    language: AppLanguage,
    content: @Composable () -> Unit
) {
    val isPersian = language == AppLanguage.FA
    val layoutDirection = if (isPersian) LayoutDirection.Rtl else LayoutDirection.Ltr

    CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
        MaterialTheme(
            colorScheme = VerdictDarkScheme,
            typography = verdictTypography(isPersian),
            content = content
        )
    }
}
