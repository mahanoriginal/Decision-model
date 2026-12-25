package com.mahanoriginal.verdict.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.mahanoriginal.verdict.domain.AppLanguage
import com.mahanoriginal.verdict.domain.AppSettings
import com.mahanoriginal.verdict.domain.TranscribeEndpointMode
import com.mahanoriginal.verdict.domain.VoiceEnginePreference
import com.mahanoriginal.verdict.ui.components.LtrText
import com.mahanoriginal.verdict.ui.components.MiniProbabilityBar
import com.mahanoriginal.verdict.ui.components.VerdictCard
import com.mahanoriginal.verdict.ui.components.VerdictIconButton
import com.mahanoriginal.verdict.ui.components.VerdictIcons
import com.mahanoriginal.verdict.ui.components.VerdictPillChip
import com.mahanoriginal.verdict.ui.components.VerdictPrimaryButton
import com.mahanoriginal.verdict.ui.components.VerdictSecondaryButton
import com.mahanoriginal.verdict.ui.i18n.AppStrings
import com.mahanoriginal.verdict.ui.state.VerdictUiState
import com.mahanoriginal.verdict.ui.theme.VerdictColors

@Composable
fun SettingsScreen(
    state: VerdictUiState,
    strings: AppStrings,
    onBack: () -> Unit,
    onSaveSettings: (AppSettings) -> Unit,
    onUpdateApiKey: (String) -> Unit,
    onClearApiKey: () -> Unit,
    onTestConnection: (String) -> Unit
) {
    val context = LocalContext.current
    var newKeyInput by remember { mutableStateOf("") }
    var structModel by remember(state.settings) { mutableStateOf(state.settings.structuringModel) }
    var decisionPrimary by remember(state.settings) { mutableStateOf(state.settings.decisionPrimaryModel) }
    var decisionFallback by remember(state.settings) { mutableStateOf(state.settings.decisionFallbackModel) }
    var transcribeModel by remember(state.settings) { mutableStateOf(state.settings.transcribeModel) }
    var endpointMode by remember(state.settings) { mutableStateOf(state.settings.transcribeEndpointMode) }
    var voiceEngine by remember(state.settings) { mutableStateOf(state.settings.voiceEngine) }
    var language by remember(state.settings) { mutableStateOf(state.settings.language) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VerdictColors.Ink)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            VerdictIconButton(icon = VerdictIcons.Back, contentDescription = strings.backToRamble, onClick = onBack)
            Text(text = strings.settingsTitle, style = MaterialTheme.typography.headlineMedium, color = VerdictColors.TextBone)
        }

        VerdictCard {
            Text(strings.quotaSection, style = MaterialTheme.typography.labelSmall, color = VerdictColors.Lime)
            Spacer(modifier = Modifier.height(10.dp))
            QuotaRow(strings.quotaStructuring, state.quota.structuringUsed, state.quota.structuringLimit)
            Spacer(modifier = Modifier.height(10.dp))
            QuotaRow(strings.quotaDecisions, state.quota.decisionsUsed, state.quota.decisionsLimit)
            Spacer(modifier = Modifier.height(10.dp))
            QuotaRow(strings.quotaTranscribe, state.quota.transcribeUsed, state.quota.transcribeLimit)
            Spacer(modifier = Modifier.height(10.dp))
            Text(text = strings.quotaResetNote, style = MaterialTheme.typography.bodyMedium, color = VerdictColors.TextMuted)
        }

        VerdictCard {
            Text(strings.languageSection, style = MaterialTheme.typography.labelSmall, color = VerdictColors.TextMuted)
            Spacer(modifier = Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                VerdictPillChip("English", language == AppLanguage.EN, {
                    language = AppLanguage.EN
                    onSaveSettings(state.settings.copy(language = AppLanguage.EN))
                })
                VerdictPillChip("فارسی (RTL)", language == AppLanguage.FA, {
                    language = AppLanguage.FA
                    onSaveSettings(state.settings.copy(language = AppLanguage.FA))
                })
            }
        }

        VerdictCard {
            Text(strings.apiKeySection, style = MaterialTheme.typography.labelSmall, color = VerdictColors.TextMuted)
            Spacer(modifier = Modifier.height(6.dp))
            LtrText(text = state.maskedApiKey ?: strings.noKeySaved, style = MaterialTheme.typography.titleMedium, color = VerdictColors.TextBone)
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = newKeyInput,
                onValueChange = { newKeyInput = it.trim() },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                placeholder = { LtrText("AIza...", color = VerdictColors.TextMuted) },
                visualTransformation = PasswordVisualTransformation(),
                shape = RoundedCornerShape(14.dp),
                colors = settingsFieldColors()
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                VerdictSecondaryButton(text = strings.testConnection, onClick = { onTestConnection(newKeyInput) }, modifier = Modifier.weight(1f))
                VerdictPrimaryButton(
                    text = strings.updateKey,
                    onClick = {
                        onUpdateApiKey(newKeyInput)
                        newKeyInput = ""
                        Toast.makeText(context, strings.settingsSaved, Toast.LENGTH_SHORT).show()
                    },
                    enabled = newKeyInput.length >= 10,
                    modifier = Modifier.weight(1f)
                )
            }
            state.connectionReport?.let { report ->
                Spacer(modifier = Modifier.height(10.dp))
                ModelStatusRow(report.structuringResult.modelName, report.structuringResult.ok, report.structuringResult.detail)
                Spacer(modifier = Modifier.height(6.dp))
                ModelStatusRow(report.decisionResult.modelName, report.decisionResult.ok, report.decisionResult.detail)
            }
            Spacer(modifier = Modifier.height(10.dp))
            VerdictSecondaryButton(
                text = strings.clearKey,
                onClick = onClearApiKey,
                borderColor = VerdictColors.Coral.copy(alpha = 0.5f),
                contentColor = VerdictColors.Coral,
                modifier = Modifier.fillMaxWidth()
            )
        }

        VerdictCard {
            Text(strings.voiceSection, style = MaterialTheme.typography.labelSmall, color = VerdictColors.TextMuted)
            Spacer(modifier = Modifier.height(8.dp))
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                VerdictPillChip(strings.voiceGemini, voiceEngine == VoiceEnginePreference.GEMINI_TRANSCRIBE, { voiceEngine = VoiceEnginePreference.GEMINI_TRANSCRIBE })
                VerdictPillChip(strings.voiceAndroid, voiceEngine == VoiceEnginePreference.ANDROID_SPEECH_RECOGNIZER, { voiceEngine = VoiceEnginePreference.ANDROID_SPEECH_RECOGNIZER })
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                VerdictPillChip(strings.endpointInteractions, endpointMode == TranscribeEndpointMode.INTERACTIONS_FIRST, { endpointMode = TranscribeEndpointMode.INTERACTIONS_FIRST })
                VerdictPillChip(strings.endpointGenerateContent, endpointMode == TranscribeEndpointMode.GENERATE_CONTENT_ONLY, { endpointMode = TranscribeEndpointMode.GENERATE_CONTENT_ONLY })
            }
        }

        VerdictCard {
            Text(strings.modelsSection, style = MaterialTheme.typography.labelSmall, color = VerdictColors.TextMuted)
            Spacer(modifier = Modifier.height(10.dp))
            ModelTextField("Structuring model", structModel) { structModel = it }
            Spacer(modifier = Modifier.height(8.dp))
            ModelTextField("Decision primary model", decisionPrimary) { decisionPrimary = it }
            Spacer(modifier = Modifier.height(8.dp))
            ModelTextField("Decision fallback model", decisionFallback) { decisionFallback = it }
            Spacer(modifier = Modifier.height(8.dp))
            ModelTextField("Transcribe model", transcribeModel) { transcribeModel = it }

            Spacer(modifier = Modifier.height(14.dp))
            VerdictPrimaryButton(
                text = strings.saveSettings,
                onClick = {
                    onSaveSettings(
                        AppSettings(
                            language = language,
                            structuringModel = structModel.trim(),
                            decisionPrimaryModel = decisionPrimary.trim(),
                            decisionFallbackModel = decisionFallback.trim(),
                            transcribeModel = transcribeModel.trim(),
                            transcribeEndpointMode = endpointMode,
                            voiceEngine = voiceEngine
                        )
                    )
                    Toast.makeText(context, strings.settingsSaved, Toast.LENGTH_SHORT).show()
                },
                modifier = Modifier.fillMaxWidth()
            )
        }

        VerdictCard(containerColor = VerdictColors.SurfaceRaised, contentPadding = PaddingValues(14.dp)) {
            Text(text = strings.privacyNote, style = MaterialTheme.typography.bodyMedium, color = VerdictColors.TextSecondary)
        }
    }
}

@Composable
private fun QuotaRow(label: String, used: Int, limit: Int) {
    val ratio = (used.toDouble() / limit.toDouble()).coerceIn(0.0, 1.0)
    val accent = when {
        ratio >= 0.9 -> VerdictColors.Coral
        ratio >= 0.7 -> VerdictColors.Amber
        else -> VerdictColors.Lime
    }
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = VerdictColors.TextBone)
            LtrText("$used / $limit", style = MaterialTheme.typography.labelLarge, color = accent)
        }
        Spacer(modifier = Modifier.height(4.dp))
        MiniProbabilityBar(probability = ratio, accentColor = accent)
    }
}

@Composable
private fun ModelTextField(label: String, value: String, onValueChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { LtrText(label, color = VerdictColors.TextMuted) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = settingsFieldColors()
    )
}

@Composable
private fun settingsFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = VerdictColors.Lime,
    unfocusedBorderColor = VerdictColors.Border,
    focusedContainerColor = VerdictColors.SurfaceRaised,
    unfocusedContainerColor = VerdictColors.SurfaceRaised,
    focusedTextColor = VerdictColors.TextBone,
    unfocusedTextColor = VerdictColors.TextBone,
    cursorColor = VerdictColors.Lime
)
