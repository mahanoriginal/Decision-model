package com.mahanoriginal.verdict.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.mahanoriginal.verdict.domain.ForcedQuestionType
import com.mahanoriginal.verdict.domain.QuestionCountPreference
import com.mahanoriginal.verdict.domain.StructuringValidator
import com.mahanoriginal.verdict.domain.VerdictInterpreter
import com.mahanoriginal.verdict.domain.VerdictRecord
import com.mahanoriginal.verdict.ui.components.CompactLevelMeter
import com.mahanoriginal.verdict.ui.components.ErrorBanner
import com.mahanoriginal.verdict.ui.components.LtrText
import com.mahanoriginal.verdict.ui.components.MiniProbabilityBar
import com.mahanoriginal.verdict.ui.components.SemanticBadge
import com.mahanoriginal.verdict.ui.components.VerdictCard
import com.mahanoriginal.verdict.ui.components.VerdictIconButton
import com.mahanoriginal.verdict.ui.components.VerdictIcons
import com.mahanoriginal.verdict.ui.components.VerdictPillChip
import com.mahanoriginal.verdict.ui.components.VerdictPrimaryButton
import com.mahanoriginal.verdict.ui.components.VerdictSecondaryButton
import com.mahanoriginal.verdict.ui.components.VerdictWordmark
import com.mahanoriginal.verdict.ui.components.VoiceAmplitudeRings
import com.mahanoriginal.verdict.ui.i18n.AppStrings
import com.mahanoriginal.verdict.ui.state.VerdictUiState
import com.mahanoriginal.verdict.ui.state.VoiceState
import com.mahanoriginal.verdict.ui.theme.TabularNumberStyle
import com.mahanoriginal.verdict.ui.theme.VerdictColors
import java.util.Locale

@Composable
fun HomeRambleScreen(
    state: VerdictUiState,
    strings: AppStrings,
    recentRecord: VerdictRecord?,
    onOpenHistory: () -> Unit,
    onOpenSettings: () -> Unit,
    onToggleLanguage: () -> Unit,
    onStartVoice: (Boolean) -> Unit,
    onPauseVoice: () -> Unit,
    onResumeVoice: () -> Unit,
    onCancelVoice: () -> Unit,
    onFinishVoice: () -> Unit,
    onToggleVoiceLocale: () -> Unit,
    onRambleChange: (String) -> Unit,
    onClearRamble: () -> Unit,
    onSetTypingMode: (Boolean) -> Unit,
    onApplyPromptChip: (String) -> Unit,
    onForcedTypeChange: (ForcedQuestionType) -> Unit,
    onCountChange: (QuestionCountPreference) -> Unit,
    onStructureClick: () -> Unit,
    onWriteManually: () -> Unit,
    onOpenRecentRecord: (VerdictRecord) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var headlineIndex by remember { mutableIntStateOf(((System.currentTimeMillis() / 15_000L) % strings.headlines.size).toInt()) }
    var micDeniedHint by remember { mutableStateOf(false) }
    var pendingSpeechFallback by remember { mutableStateOf(false) }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            micDeniedHint = false
            onStartVoice(pendingSpeechFallback)
        } else {
            micDeniedHint = true
        }
    }

    fun requestMicAndRecord(forceFallback: Boolean = false) {
        pendingSpeechFallback = forceFallback
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            micDeniedHint = false
            onStartVoice(forceFallback)
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val isRecordingOrPaused = state.voiceState == VoiceState.RECORDING || state.voiceState == VoiceState.PAUSED
    val isTranscribing = state.voiceState == VoiceState.TRANSCRIBING
    val wordCount = StructuringValidator.wordCount(state.rambleText)
    val charCount = state.rambleText.length

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VerdictColors.Ink)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            VerdictWordmark()
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                VerdictPillChip(label = if (strings.isFa) "EN" else "FA", selected = false, onClick = onToggleLanguage)
                VerdictIconButton(icon = VerdictIcons.History, contentDescription = strings.historyTitle, onClick = onOpenHistory)
                VerdictIconButton(icon = VerdictIcons.Settings, contentDescription = strings.settingsTitle, onClick = onOpenSettings)
            }
        }

        if (!state.isOnline) {
            Spacer(modifier = Modifier.height(12.dp))
            ErrorBanner(message = strings.offlineBanner, isWarning = true)
        }

        if (micDeniedHint) {
            Spacer(modifier = Modifier.height(12.dp))
            ErrorBanner(message = strings.micPermissionNeeded, actionLabel = strings.grantMic, onAction = { requestMicAndRecord(false) }, isWarning = true)
        }

        state.homeError?.let { err ->
            Spacer(modifier = Modifier.height(12.dp))
            ErrorBanner(
                message = err,
                actionLabel = when {
                    state.homeErrorIsAuth -> strings.invalidKeyAction
                    state.homeErrorIsQuota -> strings.voiceAndroid
                    else -> null
                },
                onAction = when {
                    state.homeErrorIsAuth -> onOpenSettings
                    state.homeErrorIsQuota -> { { requestMicAndRecord(true) } }
                    else -> null
                },
                isWarning = state.homeErrorIsQuota
            )
        }

        Spacer(modifier = Modifier.height(18.dp))
        Text(
            text = strings.headlines[headlineIndex % strings.headlines.size],
            style = MaterialTheme.typography.displayMedium,
            color = VerdictColors.TextBone,
            modifier = Modifier.clickable { headlineIndex = (headlineIndex + 1) % strings.headlines.size }
        )

        Spacer(modifier = Modifier.height(18.dp))

        if (isRecordingOrPaused || isTranscribing) {
            VerdictCard(borderColor = VerdictColors.Lime.copy(alpha = 0.65f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(if (state.voiceState == VoiceState.PAUSED) VerdictColors.Amber else VerdictColors.Lime)
                        )
                        Text(
                            text = when (state.voiceState) {
                                VoiceState.RECORDING -> strings.listeningStatus
                                VoiceState.PAUSED -> strings.pausedStatus
                                VoiceState.TRANSCRIBING -> strings.transcribingStatus
                                VoiceState.IDLE -> ""
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = VerdictColors.TextBone
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        VerdictPillChip(label = if (state.voiceLocaleTag == "fa-IR") "FA" else "EN", selected = false, onClick = onToggleVoiceLocale)
                        LtrText(text = formatTimer(state.recordingSeconds), style = TabularNumberStyle.copy(fontSize = 15.sp), color = VerdictColors.Lime)
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                if (isTranscribing) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 22.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(color = VerdictColors.Lime, strokeWidth = 2.5.dp, modifier = Modifier.size(26.dp))
                        Spacer(modifier = Modifier.width(14.dp))
                        Text(text = strings.transcribingStatus, style = MaterialTheme.typography.titleMedium, color = VerdictColors.TextBone)
                    }
                } else {
                    Box(modifier = Modifier.fillMaxWidth().height(148.dp), contentAlignment = Alignment.Center) {
                        VoiceAmplitudeRings(amplitude = state.currentAmplitude, isActive = state.voiceState == VoiceState.RECORDING, modifier = Modifier.size(148.dp))
                        val scale = 1f + (state.currentAmplitude * 0.04f)
                        Box(
                            modifier = Modifier
                                .size(92.dp)
                                .scale(scale)
                                .clip(CircleShape)
                                .background(VerdictColors.Lime)
                                .clickable(onClick = onFinishVoice),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(imageVector = VerdictIcons.Stop, contentDescription = strings.tapToStop, tint = VerdictColors.Ink, modifier = Modifier.size(34.dp))
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    CompactLevelMeter(history = state.amplitudeHistory)

                    if (state.silenceHintVisible) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(text = strings.silenceHint, style = MaterialTheme.typography.bodyMedium, color = VerdictColors.Amber)
                    }

                    if (state.rambleText.isNotBlank() || state.interimSpeechText.isNotBlank()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(VerdictColors.SurfaceRaised)
                                .border(1.dp, VerdictColors.Border, RoundedCornerShape(16.dp))
                                .clickable { onFinishVoice(); onSetTypingMode(true) }
                                .padding(12.dp)
                        ) {
                            if (state.rambleText.isNotBlank()) {
                                Text(text = state.rambleText, style = MaterialTheme.typography.bodyMedium, color = VerdictColors.TextBone)
                            }
                            if (state.interimSpeechText.isNotBlank()) {
                                Text(text = state.interimSpeechText, style = MaterialTheme.typography.bodyMedium, color = VerdictColors.TextMuted)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        VerdictSecondaryButton(text = strings.cancel, onClick = onCancelVoice, modifier = Modifier.weight(1f))
                        VerdictSecondaryButton(
                            text = if (state.voiceState == VoiceState.PAUSED) strings.resume else strings.pause,
                            onClick = { if (state.voiceState == VoiceState.PAUSED) onResumeVoice() else onPauseVoice() },
                            modifier = Modifier.weight(1f)
                        )
                        VerdictPrimaryButton(text = strings.done, onClick = onFinishVoice, modifier = Modifier.weight(1f))
                    }
                }
            }
        } else if (!state.isTypingMode && state.rambleText.isBlank()) {
            Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Spacer(modifier = Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .size(124.dp)
                        .clip(CircleShape)
                        .background(VerdictColors.Lime)
                        .clickable { requestMicAndRecord(false) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(imageVector = VerdictIcons.Mic, contentDescription = strings.tapToRamble, tint = VerdictColors.Ink, modifier = Modifier.size(44.dp))
                }
                Spacer(modifier = Modifier.height(14.dp))
                Text(text = strings.tapToRamble, style = MaterialTheme.typography.titleMedium, color = VerdictColors.TextBone)
                Spacer(modifier = Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    VerdictSecondaryButton(text = strings.typeInstead, icon = VerdictIcons.Keyboard, onClick = { onSetTypingMode(true) })
                    VerdictPillChip(label = if (state.voiceLocaleTag == "fa-IR") "FA / EN" else "EN / FA", selected = false, onClick = onToggleVoiceLocale)
                }
                Spacer(modifier = Modifier.height(12.dp))
                VerdictSecondaryButton(
                    text = strings.writeQuestionsManually,
                    icon = VerdictIcons.Edit,
                    onClick = onWriteManually,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(modifier = Modifier.height(22.dp))
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                strings.promptChips.forEach { chip ->
                    VerdictPillChip(label = chip, selected = false, onClick = { onApplyPromptChip(chip) })
                }
            }
        } else {
            VerdictCard(contentPadding = PaddingValues(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(text = strings.wordsChars(wordCount, charCount), style = MaterialTheme.typography.labelMedium, color = VerdictColors.TextMuted)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = strings.paste,
                            style = MaterialTheme.typography.labelLarge,
                            color = VerdictColors.Lime,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    val pasted = clipboard.getText()?.text.orEmpty()
                                    if (pasted.isNotBlank()) {
                                        onRambleChange(if (state.rambleText.isBlank()) pasted else "${state.rambleText}\n$pasted")
                                    }
                                }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                        if (state.rambleText.isNotBlank()) {
                            Text(
                                text = strings.clear,
                                style = MaterialTheme.typography.labelLarge,
                                color = VerdictColors.Coral,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(onClick = onClearRamble)
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = state.rambleText,
                    onValueChange = onRambleChange,
                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 160.dp),
                    placeholder = { Text(text = strings.ramblePlaceholder, style = MaterialTheme.typography.bodyLarge, color = VerdictColors.TextMuted) },
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = VerdictColors.TextBone),
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = VerdictColors.Lime,
                        unfocusedBorderColor = VerdictColors.Border,
                        focusedContainerColor = VerdictColors.SurfaceRaised,
                        unfocusedContainerColor = VerdictColors.SurfaceRaised,
                        cursorColor = VerdictColors.Lime
                    )
                )

                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        VerdictIconButton(
                            icon = VerdictIcons.Mic,
                            contentDescription = strings.tapToRamble,
                            onClick = { requestMicAndRecord(false) },
                            tint = VerdictColors.Ink,
                            containerColor = VerdictColors.Lime
                        )
                        VerdictPillChip(label = if (state.voiceLocaleTag == "fa-IR") "FA" else "EN", selected = false, onClick = onToggleVoiceLocale)
                    }
                    if (state.rambleText.isBlank()) {
                        VerdictPillChip(label = strings.backToVoice, selected = false, onClick = { onSetTypingMode(false) })
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        VerdictCard(containerColor = VerdictColors.SurfaceRaised, contentPadding = PaddingValues(14.dp)) {
            Text(text = strings.questionTypeLabel, style = MaterialTheme.typography.labelSmall, color = VerdictColors.TextMuted)
            Spacer(modifier = Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                VerdictPillChip(strings.typeAuto, state.forcedType == ForcedQuestionType.AUTO, { onForcedTypeChange(ForcedQuestionType.AUTO) })
                VerdictPillChip(strings.typeYesNo, state.forcedType == ForcedQuestionType.NOUL, { onForcedTypeChange(ForcedQuestionType.NOUL) })
                VerdictPillChip(strings.typeChoice, state.forcedType == ForcedQuestionType.CHOICE, { onForcedTypeChange(ForcedQuestionType.CHOICE) })
                VerdictPillChip(strings.typeScore, state.forcedType == ForcedQuestionType.SCORE, { onForcedTypeChange(ForcedQuestionType.SCORE) })
            }

            Spacer(modifier = Modifier.height(12.dp))
            Text(text = strings.questionCountLabel, style = MaterialTheme.typography.labelSmall, color = VerdictColors.TextMuted)
            Spacer(modifier = Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                QuestionCountPreference.entries.forEach { pref ->
                    VerdictPillChip(pref.fixedCount?.toString() ?: strings.typeAuto, state.countPreference == pref, { onCountChange(pref) })
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))
        VerdictPrimaryButton(
            text = strings.structureMyRamble,
            onClick = onStructureClick,
            enabled = state.rambleText.isNotBlank() && state.isOnline && state.voiceState == VoiceState.IDLE,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(10.dp))
        VerdictSecondaryButton(
            text = strings.writeQuestionsManually,
            icon = VerdictIcons.Edit,
            onClick = onWriteManually,
            modifier = Modifier.fillMaxWidth()
        )

        if (recentRecord != null && state.voiceState == VoiceState.IDLE) {
            Spacer(modifier = Modifier.height(22.dp))
            Text(text = strings.recentVerdict, style = MaterialTheme.typography.labelSmall, color = VerdictColors.TextMuted)
            Spacer(modifier = Modifier.height(8.dp))
            VerdictCard(modifier = Modifier.clickable { onOpenRecentRecord(recentRecord) }, contentPadding = PaddingValues(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = recentRecord.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = VerdictColors.TextBone,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    SemanticBadge(
                        text = VerdictInterpreter.pct(recentRecord.mainConfidence),
                        accentColor = if (recentRecord.isCloseCall) VerdictColors.Amber else VerdictColors.Lime
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(text = recentRecord.mainVerdictHeadline, style = MaterialTheme.typography.bodyMedium, color = VerdictColors.TextSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Spacer(modifier = Modifier.height(10.dp))
                MiniProbabilityBar(probability = recentRecord.topProbability, accentColor = if (recentRecord.isCloseCall) VerdictColors.Amber else VerdictColors.Lime)
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}

private fun formatTimer(totalSeconds: Int): String =
    String.format(Locale.US, "%02d:%02d", totalSeconds / 60, totalSeconds % 60)
