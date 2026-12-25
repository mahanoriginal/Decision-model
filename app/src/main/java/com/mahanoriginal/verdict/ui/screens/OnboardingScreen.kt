package com.mahanoriginal.verdict.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.mahanoriginal.verdict.ui.components.LtrText
import com.mahanoriginal.verdict.ui.components.SemanticBadge
import com.mahanoriginal.verdict.ui.components.VerdictCard
import com.mahanoriginal.verdict.ui.components.VerdictIcons
import com.mahanoriginal.verdict.ui.components.VerdictPillChip
import com.mahanoriginal.verdict.ui.components.VerdictPrimaryButton
import com.mahanoriginal.verdict.ui.components.VerdictSecondaryButton
import com.mahanoriginal.verdict.ui.components.VerdictWordmark
import com.mahanoriginal.verdict.ui.i18n.AppStrings
import com.mahanoriginal.verdict.ui.state.VerdictUiState
import com.mahanoriginal.verdict.ui.theme.VerdictColors

@Composable
fun OnboardingScreen(
    state: VerdictUiState,
    strings: AppStrings,
    onToggleLanguage: () -> Unit,
    onTestConnection: (String) -> Unit,
    onComplete: (String) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var apiKeyInput by remember { mutableStateOf("") }
    var revealKey by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VerdictColors.Ink)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            VerdictWordmark(large = true)
            VerdictPillChip(label = if (strings.isFa) "EN" else "فارسی", selected = false, onClick = onToggleLanguage)
        }

        Spacer(modifier = Modifier.height(10.dp))
        Text(text = "${strings.tagline}  •  ${strings.subtitleFa}", style = MaterialTheme.typography.labelLarge, color = VerdictColors.TextMuted)

        Spacer(modifier = Modifier.height(26.dp))
        Text(text = strings.onboardingHeadline, style = MaterialTheme.typography.displayMedium, color = VerdictColors.TextBone)

        Spacer(modifier = Modifier.height(18.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OnboardingStepPill("01", strings.stepRamble, Modifier.weight(1f))
            OnboardingStepPill("02", strings.stepReview, Modifier.weight(1f))
            OnboardingStepPill("03", strings.stepDecide, Modifier.weight(1f))
        }

        Spacer(modifier = Modifier.height(22.dp))
        VerdictCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(text = strings.apiKeyLabel, style = MaterialTheme.typography.labelMedium, color = VerdictColors.TextSecondary)
                Text(
                    text = strings.paste,
                    style = MaterialTheme.typography.labelLarge,
                    color = VerdictColors.Lime,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            val pasted = clipboard.getText()?.text?.trim().orEmpty()
                            if (pasted.isNotEmpty()) apiKeyInput = pasted
                        }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = apiKeyInput,
                onValueChange = { apiKeyInput = it.trim() },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                placeholder = { LtrText(text = strings.apiKeyPlaceholder, color = VerdictColors.TextMuted) },
                visualTransformation = if (revealKey) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { revealKey = !revealKey }) {
                        Icon(
                            imageVector = if (revealKey) VerdictIcons.EyeOff else VerdictIcons.Eye,
                            contentDescription = "Toggle key visibility",
                            tint = VerdictColors.TextSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                },
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = VerdictColors.Lime,
                    unfocusedBorderColor = VerdictColors.Border,
                    focusedContainerColor = VerdictColors.SurfaceRaised,
                    unfocusedContainerColor = VerdictColors.SurfaceRaised,
                    focusedTextColor = VerdictColors.TextBone,
                    unfocusedTextColor = VerdictColors.TextBone,
                    cursorColor = VerdictColors.Lime
                )
            )

            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                VerdictSecondaryButton(
                    text = if (state.isTestingConnection) strings.testingConnection else strings.testConnection,
                    onClick = { onTestConnection(apiKeyInput) },
                    enabled = apiKeyInput.isNotBlank() && !state.isTestingConnection,
                    modifier = Modifier.weight(1f)
                )
                if (state.isTestingConnection) {
                    CircularProgressIndicator(color = VerdictColors.Lime, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
                }
            }

            state.connectionReport?.let { report ->
                Spacer(modifier = Modifier.height(14.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ModelStatusRow(report.structuringResult.modelName, report.structuringResult.ok, report.structuringResult.detail)
                    ModelStatusRow(report.decisionResult.modelName, report.decisionResult.ok, report.decisionResult.detail)
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
        VerdictCard(containerColor = VerdictColors.SurfaceRaised, contentPadding = PaddingValues(16.dp)) {
            Text(text = strings.modelSummaryTitle, style = MaterialTheme.typography.labelMedium, color = VerdictColors.Lime)
            Spacer(modifier = Modifier.height(6.dp))
            Text(text = strings.modelSummaryBody, style = MaterialTheme.typography.bodyMedium, color = VerdictColors.TextSecondary)
        }

        Spacer(modifier = Modifier.height(22.dp))
        VerdictPrimaryButton(
            text = strings.startDeciding,
            onClick = { onComplete(apiKeyInput) },
            enabled = apiKeyInput.length >= 10,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(12.dp))
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Text(
                text = strings.whereToGetKey,
                style = MaterialTheme.typography.bodyMedium,
                color = VerdictColors.TextSecondary,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://aistudio.google.com/apikey")))
                    }
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            )
        }
    }
}

@Composable
private fun OnboardingStepPill(num: String, title: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(VerdictColors.SurfaceRaised)
            .border(1.dp, VerdictColors.Border, RoundedCornerShape(18.dp))
            .padding(horizontal = 12.dp, vertical = 12.dp)
    ) {
        LtrText(text = num, style = MaterialTheme.typography.labelSmall, color = VerdictColors.Lime)
        Spacer(modifier = Modifier.height(4.dp))
        Text(text = title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = VerdictColors.TextBone)
    }
}

@Composable
fun ModelStatusRow(model: String, ok: Boolean, detail: String) {
    val accent = if (ok) VerdictColors.Teal else VerdictColors.Coral
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(accent.copy(alpha = 0.09f))
            .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier.size(22.dp).clip(CircleShape).background(accent.copy(alpha = 0.2f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(imageVector = if (ok) VerdictIcons.Check else VerdictIcons.Warning, contentDescription = null, tint = accent, modifier = Modifier.size(13.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            LtrText(text = model, style = MaterialTheme.typography.labelLarge, color = VerdictColors.TextBone)
            Text(text = detail, style = MaterialTheme.typography.bodyMedium, color = VerdictColors.TextSecondary)
        }
        SemanticBadge(text = if (ok) "OK" else "ERR", accentColor = accent)
    }
}
