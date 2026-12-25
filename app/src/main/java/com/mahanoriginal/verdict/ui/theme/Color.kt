package com.mahanoriginal.verdict.ui.theme

import androidx.compose.ui.graphics.Color
import com.mahanoriginal.verdict.domain.SemanticTone

object VerdictColors {
    val Ink = Color(0xFF0D0F0C)
    val SurfaceRaised = Color(0xFF171A16)
    val Card = Color(0xFF1E221D)
    val Border = Color(0xFF2C322B)

    val TextBone = Color(0xFFF2EFE6)
    val TextSecondary = Color(0xFFA8ADA2)
    val TextMuted = Color(0xFF747B70)

    val Lime = Color(0xFFC6F135)
    val DeepLime = Color(0xFF8FBF1F)

    val Amber = Color(0xFFFFB84D)
    val Coral = Color(0xFFFF6B57)
    val Teal = Color(0xFF39D0B2)

    val ProbabilityTrack = Color(0xFF2A2F29)

    fun forTone(tone: SemanticTone): Color = when (tone) {
        SemanticTone.LIME_WIN -> Lime
        SemanticTone.TEAL_POSITIVE -> Teal
        SemanticTone.AMBER_CAUTION -> Amber
        SemanticTone.CORAL_NEGATIVE -> Coral
        SemanticTone.NEUTRAL -> TextBone
    }
}
