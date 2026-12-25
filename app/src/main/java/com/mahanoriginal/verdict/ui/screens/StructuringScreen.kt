package com.mahanoriginal.verdict.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mahanoriginal.verdict.ui.components.ErrorBanner
import com.mahanoriginal.verdict.ui.components.VerdictCard
import com.mahanoriginal.verdict.ui.components.VerdictIcons
import com.mahanoriginal.verdict.ui.components.VerdictPrimaryButton
import com.mahanoriginal.verdict.ui.components.VerdictSecondaryButton
import com.mahanoriginal.verdict.ui.components.VerdictWordmark
import com.mahanoriginal.verdict.ui.components.rememberReducedMotion
import com.mahanoriginal.verdict.ui.i18n.AppStrings
import com.mahanoriginal.verdict.ui.state.VerdictUiState
import com.mahanoriginal.verdict.ui.theme.VerdictColors
import kotlinx.coroutines.delay

@Composable
fun StructuringScreen(
    state: VerdictUiState,
    strings: AppStrings,
    onCancel: () -> Unit,
    onRetry: () -> Unit,
    onWriteManually: () -> Unit
) {
    var rambleExpanded by remember { mutableStateOf(false) }
    val reducedMotion = rememberReducedMotion()
    var visibleCards by remember { mutableIntStateOf(if (reducedMotion) 3 else 0) }

    LaunchedEffect(reducedMotion) {
        if (!reducedMotion) {
            for (i in 1..3) {
                delay(180L)
                visibleCards = i
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VerdictColors.Ink)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            VerdictWordmark()
            VerdictSecondaryButton(text = strings.cancel, onClick = onCancel)
        }

        Spacer(modifier = Modifier.height(18.dp))
        VerdictCard(
            containerColor = VerdictColors.SurfaceRaised,
            contentPadding = PaddingValues(14.dp),
            modifier = Modifier.clickable { rambleExpanded = !rambleExpanded }
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(text = strings.yourRamble, style = MaterialTheme.typography.labelSmall, color = VerdictColors.TextMuted)
                Icon(
                    imageVector = if (rambleExpanded) VerdictIcons.ArrowUp else VerdictIcons.ArrowDown,
                    contentDescription = null,
                    tint = VerdictColors.TextMuted,
                    modifier = Modifier.size(16.dp)
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = state.rambleText,
                style = MaterialTheme.typography.bodyMedium,
                color = VerdictColors.TextSecondary,
                maxLines = if (rambleExpanded) Int.MAX_VALUE else 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.height(22.dp))

        if (state.structuringError != null) {
            ErrorBanner(message = state.structuringError)
            Spacer(modifier = Modifier.height(18.dp))
            VerdictPrimaryButton(text = strings.retry, onClick = onRetry, icon = VerdictIcons.Refresh, modifier = Modifier.fillMaxWidth())
            Spacer(modifier = Modifier.height(10.dp))
            VerdictSecondaryButton(text = strings.writeQuestionsManually, onClick = onWriteManually, icon = VerdictIcons.Edit, modifier = Modifier.fillMaxWidth())
        } else {
            VerdictCard {
                strings.structuringStages.forEachIndexed { idx, label ->
                    val done = idx < state.structuringStage
                    val active = idx == state.structuringStage
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        done -> VerdictColors.Teal
                                        active -> VerdictColors.Lime
                                        else -> VerdictColors.ProbabilityTrack
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (done) {
                                Icon(imageVector = VerdictIcons.Check, contentDescription = null, tint = VerdictColors.Ink, modifier = Modifier.size(13.dp))
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = label,
                            style = MaterialTheme.typography.titleMedium,
                            color = when {
                                active -> VerdictColors.TextBone
                                done -> VerdictColors.TextSecondary
                                else -> VerdictColors.TextMuted
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))
            for (i in 1..3) {
                AnimatedVisibility(
                    visible = visibleCards >= i,
                    enter = fadeIn(tween(220)) + slideInVertically(tween(220)) { it / 4 }
                ) {
                    Column {
                        VerdictCard(containerColor = VerdictColors.SurfaceRaised, contentPadding = PaddingValues(16.dp)) {
                            Box(modifier = Modifier.width(76.dp).height(14.dp).clip(CircleShape).background(VerdictColors.ProbabilityTrack))
                            Spacer(modifier = Modifier.height(12.dp))
                            Box(modifier = Modifier.fillMaxWidth(0.9f).height(16.dp).clip(RoundedCornerShape(6.dp)).background(VerdictColors.Border))
                            Spacer(modifier = Modifier.height(8.dp))
                            Box(modifier = Modifier.fillMaxWidth(0.6f).height(12.dp).clip(RoundedCornerShape(6.dp)).background(VerdictColors.ProbabilityTrack))
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                    }
                }
            }
        }
    }
}
