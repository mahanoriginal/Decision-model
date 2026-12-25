package com.mahanoriginal.verdict.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mahanoriginal.verdict.domain.QuestionInterpretation
import com.mahanoriginal.verdict.domain.QuestionType
import com.mahanoriginal.verdict.domain.VerdictInterpreter
import com.mahanoriginal.verdict.share.VerdictShareHelper
import com.mahanoriginal.verdict.ui.components.AnimatedProbabilityBar
import com.mahanoriginal.verdict.ui.components.ErrorBanner
import com.mahanoriginal.verdict.ui.components.LtrText
import com.mahanoriginal.verdict.ui.components.NoulSplitBar
import com.mahanoriginal.verdict.ui.components.ScoreRubricTrack
import com.mahanoriginal.verdict.ui.components.SemanticBadge
import com.mahanoriginal.verdict.ui.components.VerdictCard
import com.mahanoriginal.verdict.ui.components.VerdictIconButton
import com.mahanoriginal.verdict.ui.components.VerdictIcons
import com.mahanoriginal.verdict.ui.components.VerdictPrimaryButton
import com.mahanoriginal.verdict.ui.components.VerdictSecondaryButton
import com.mahanoriginal.verdict.ui.components.VerdictWordmark
import com.mahanoriginal.verdict.ui.i18n.AppStrings
import com.mahanoriginal.verdict.ui.state.VerdictUiState
import com.mahanoriginal.verdict.ui.theme.TabularNumberStyle
import com.mahanoriginal.verdict.ui.theme.VerdictColors

@Composable
fun ResultsScreen(
    state: VerdictUiState,
    strings: AppStrings,
    onBackHome: () -> Unit,
    onAskFollowUp: () -> Unit,
    onEditQuestions: () -> Unit,
    onRerun: () -> Unit,
    onRegenerateQuestions: () -> Unit
) {
    val context = LocalContext.current
    val record = state.activeRecord
    val summary = state.activeSummary

    var rambleExpanded by remember { mutableStateOf(false) }
    val dashStrokeEarly = remember { PathEffect.dashPathEffect(floatArrayOf(14f, 10f), 0f) }

    if (record == null || summary == null) {
        androidx.compose.runtime.LaunchedEffect(Unit) { onBackHome() }
        return
    }

    val heroAccent = VerdictColors.forTone(summary.tone)
    val dashStroke = dashStrokeEarly

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(VerdictColors.Ink).statusBarsPadding().navigationBarsPadding(),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                VerdictIconButton(icon = VerdictIcons.Back, contentDescription = strings.backToRamble, onClick = onBackHome)
                VerdictWordmark()
                VerdictIconButton(icon = VerdictIcons.Share, contentDescription = strings.shareCard, onClick = { VerdictShareHelper.shareVerdictCardImage(context, record, summary) })
            }
        }

        item {
            val dashedModifier = if (summary.isCloseCall) {
                Modifier.drawBehind {
                    drawRoundRect(
                        color = VerdictColors.Amber,
                        cornerRadius = CornerRadius(24.dp.toPx(), 24.dp.toPx()),
                        style = Stroke(width = 1.5.dp.toPx(), pathEffect = dashStroke)
                    )
                }
            } else Modifier

            VerdictCard(
                modifier = dashedModifier,
                borderColor = if (summary.isCloseCall) VerdictColors.Ink else heroAccent,
                borderWidth = if (summary.isCloseCall) 0.dp else 1.5.dp
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    SemanticBadge(
                        text = if (summary.isCloseCall) strings.closeCallBadge else strings.verdictBadge,
                        accentColor = heroAccent,
                        filled = !summary.isCloseCall
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(text = strings.confidenceLabel, style = MaterialTheme.typography.labelSmall, color = VerdictColors.TextMuted)
                        LtrText(text = VerdictInterpreter.pct(summary.confidence), style = TabularNumberStyle.copy(fontSize = 15.sp), color = heroAccent)
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text(text = record.title, style = MaterialTheme.typography.bodyMedium, color = VerdictColors.TextSecondary)
                Spacer(modifier = Modifier.height(6.dp))
                Text(text = summary.headline, style = MaterialTheme.typography.displayMedium, color = VerdictColors.TextBone)
                Spacer(modifier = Modifier.height(8.dp))
                Text(text = summary.interpretationLine, style = MaterialTheme.typography.bodyLarge, color = VerdictColors.TextSecondary)

                if (summary.gateNotes.isNotEmpty() || summary.qualifierNotes.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(VerdictColors.SurfaceRaised)
                            .border(1.dp, VerdictColors.Border, RoundedCornerShape(14.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        summary.gateNotes.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium, color = VerdictColors.TextBone) }
                        summary.qualifierNotes.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium, color = VerdictColors.TextSecondary) }
                    }
                }

                summary.missingFactHint?.let { hint ->
                    Spacer(modifier = Modifier.height(12.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(VerdictColors.Amber.copy(alpha = 0.08f))
                            .border(1.dp, VerdictColors.Amber.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                            .padding(12.dp)
                    ) {
                        Text(text = strings.missingFactLabel, style = MaterialTheme.typography.labelSmall, color = VerdictColors.Amber)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(text = hint, style = MaterialTheme.typography.bodyMedium, color = VerdictColors.TextBone)
                    }
                }

                if (record.response.usedFallbackModel) {
                    Spacer(modifier = Modifier.height(10.dp))
                    LtrText(text = strings.fallbackModelNote(record.response.modelUsed), style = MaterialTheme.typography.labelSmall, color = VerdictColors.Amber)
                }

                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().clickable { rambleExpanded = !rambleExpanded },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(text = strings.yourRamble, style = MaterialTheme.typography.labelSmall, color = VerdictColors.TextMuted)
                    Icon(imageVector = if (rambleExpanded) VerdictIcons.ArrowUp else VerdictIcons.ArrowDown, contentDescription = null, tint = VerdictColors.TextMuted, modifier = Modifier.size(16.dp))
                }
                if (rambleExpanded) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(text = record.rawRamble, style = MaterialTheme.typography.bodyMedium, color = VerdictColors.TextSecondary)
                }
            }
        }

        if (summary.otherFramingWarning) {
            item {
                ErrorBanner(
                    message = strings.otherFramingWarning,
                    actionLabel = strings.regenerateQuestions,
                    onAction = onRegenerateQuestions,
                    isWarning = true
                )
            }
        }

        items(summary.questionInterpretations, key = { it.question.key }) { item ->
            QuestionResultCard(item = item, strings = strings)
        }

        item {
            VerdictCard(containerColor = VerdictColors.SurfaceRaised, contentPadding = PaddingValues(14.dp)) {
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    VerdictPrimaryButton(text = strings.askFollowUp, icon = VerdictIcons.Add, onClick = onAskFollowUp)
                    VerdictSecondaryButton(text = strings.editQuestions, icon = VerdictIcons.Edit, onClick = onEditQuestions)
                    VerdictSecondaryButton(text = strings.rerun, icon = VerdictIcons.Refresh, onClick = onRerun)
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    VerdictSecondaryButton(
                        text = strings.copySummary,
                        icon = VerdictIcons.Copy,
                        onClick = {
                            val txt = VerdictShareHelper.buildTextSummary(record, summary, strings.isFa)
                            VerdictShareHelper.copySummaryToClipboard(context, txt)
                            Toast.makeText(context, strings.copiedToast, Toast.LENGTH_SHORT).show()
                        }
                    )
                    VerdictSecondaryButton(
                        text = strings.shareCard,
                        icon = VerdictIcons.Share,
                        onClick = { VerdictShareHelper.shareVerdictCardImage(context, record, summary) }
                    )
                    VerdictSecondaryButton(
                        text = strings.shareText,
                        onClick = { VerdictShareHelper.shareText(context, VerdictShareHelper.buildTextSummary(record, summary, strings.isFa)) }
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(text = strings.savedToJournal, style = MaterialTheme.typography.labelSmall, color = VerdictColors.Teal)
                    LtrText(text = "${record.response.modelUsed} • ${record.response.usage.totalTokens} tok", style = MaterialTheme.typography.labelSmall, color = VerdictColors.TextMuted)
                }
            }
        }
    }
}

@Composable
private fun QuestionResultCard(item: QuestionInterpretation, strings: AppStrings) {
    var expanded by remember { mutableStateOf(false) }
    val accent = VerdictColors.forTone(item.tone)

    VerdictCard(borderColor = if (item.isCloseCall) VerdictColors.Amber.copy(alpha = 0.65f) else VerdictColors.Border) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                SemanticBadge(text = item.label, accentColor = accent)
                SemanticBadge(text = item.question.role.apiValue.uppercase(), accentColor = VerdictColors.TextSecondary)
            }
            LtrText(text = VerdictInterpreter.pct(item.answer.confidence), style = TabularNumberStyle.copy(fontSize = 14.sp), color = VerdictColors.TextSecondary)
        }

        Spacer(modifier = Modifier.height(10.dp))
        Text(text = item.question.instructions, style = MaterialTheme.typography.titleMedium, color = VerdictColors.TextBone)
        Spacer(modifier = Modifier.height(14.dp))

        when (item.answer.type) {
            QuestionType.NOUL -> {
                NoulSplitBar(
                    yesProbability = item.answer.noul ?: 0.5,
                    yesColor = accent,
                    yesLabel = if (strings.isFa) "بله" else "YES",
                    noLabel = if (strings.isFa) "خیر" else "NO"
                )
            }
            QuestionType.CHOICE -> {
                val sorted = item.answer.probabilities.entries.sortedByDescending { it.value }
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    sorted.forEachIndexed { idx, (optId, prob) ->
                        val isWinner = idx == 0
                        val optDesc = item.question.criteria.options.firstOrNull { it.id == optId }?.description
                        AnimatedProbabilityBar(
                            label = VerdictInterpreter.formatOptionName(optId, item.question),
                            probability = prob,
                            accentColor = if (isWinner) accent else VerdictColors.TextSecondary,
                            isWinner = isWinner,
                            subtext = if (expanded) optDesc else null
                        )
                    }
                }
                if (item.isCloseCall && item.runnerUpLabel != null && item.runnerUpProb != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "${strings.runnerUpLabel}: ${item.runnerUpLabel} (${VerdictInterpreter.pct(item.runnerUpProb)})",
                        style = MaterialTheme.typography.bodyMedium,
                        color = VerdictColors.Amber
                    )
                }
            }
            QuestionType.SCORE -> {
                val levelsCount = maxOf(item.question.criteria.levels.size, item.answer.legend.size, 2)
                LtrText(text = item.headline, style = TabularNumberStyle.copy(fontSize = 32.sp), color = accent)
                Spacer(modifier = Modifier.height(8.dp))
                ScoreRubricTrack(score = item.answer.score ?: 0.0, levelsCount = levelsCount, accentColor = accent)
                item.nearestLevelText?.let { nearest ->
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(text = nearest, style = MaterialTheme.typography.bodyMedium, color = VerdictColors.TextBone)
                }
                if (item.scorePolarizedWarning) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(text = strings.polarizedWarning, style = MaterialTheme.typography.bodyMedium, color = VerdictColors.Amber)
                }
                if (expanded && item.answer.probabilities.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (i in 0 until levelsCount) {
                            val p = item.answer.probabilities[i.toString()] ?: 0.0
                            val lbl = item.question.criteria.levels.getOrNull(i) ?: item.answer.legend[i.toString()] ?: "Level $i"
                            AnimatedProbabilityBar(label = "$i • $lbl", probability = p, accentColor = accent, isWinner = p >= 0.35)
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth().clickable { expanded = !expanded },
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = strings.details, style = MaterialTheme.typography.labelSmall, color = VerdictColors.TextMuted)
            Icon(imageVector = if (expanded) VerdictIcons.ArrowUp else VerdictIcons.ArrowDown, contentDescription = null, tint = VerdictColors.TextMuted, modifier = Modifier.size(16.dp))
        }
        if (expanded && item.answer.type == QuestionType.NOUL) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(text = "${strings.yesMeans} ${item.question.criteria.trueDescription.orEmpty()}", style = MaterialTheme.typography.bodyMedium, color = VerdictColors.TextSecondary)
            Spacer(modifier = Modifier.height(4.dp))
            Text(text = "${strings.noMeans} ${item.question.criteria.falseDescription.orEmpty()}", style = MaterialTheme.typography.bodyMedium, color = VerdictColors.TextSecondary)
        }
    }
}
