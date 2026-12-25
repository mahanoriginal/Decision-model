package com.mahanoriginal.verdict.ui.screens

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mahanoriginal.verdict.domain.StructuredPayload
import com.mahanoriginal.verdict.domain.VerdictInterpreter
import com.mahanoriginal.verdict.domain.VerdictRecord
import com.mahanoriginal.verdict.share.VerdictShareHelper
import com.mahanoriginal.verdict.ui.components.LtrText
import com.mahanoriginal.verdict.ui.components.MiniProbabilityBar
import com.mahanoriginal.verdict.ui.components.SemanticBadge
import com.mahanoriginal.verdict.ui.components.VerdictCard
import com.mahanoriginal.verdict.ui.components.VerdictIconButton
import com.mahanoriginal.verdict.ui.components.VerdictIcons
import com.mahanoriginal.verdict.ui.i18n.AppStrings
import com.mahanoriginal.verdict.ui.theme.TabularNumberStyle
import com.mahanoriginal.verdict.ui.theme.VerdictColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(
    records: List<VerdictRecord>,
    searchQuery: String,
    recentlyDeleted: VerdictRecord?,
    strings: AppStrings,
    onBack: () -> Unit,
    onSearchChange: (String) -> Unit,
    onOpenRecord: (VerdictRecord) -> Unit,
    onDeleteRecord: (VerdictRecord) -> Unit,
    onUndoDelete: () -> Unit,
    onClearUndo: () -> Unit
) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val dateFmt = remember { SimpleDateFormat("MMM d • HH:mm", Locale.US) }

    LaunchedEffect(recentlyDeleted) {
        if (recentlyDeleted != null) {
            val res = snackbarHostState.showSnackbar(
                message = strings.deletedUndo,
                actionLabel = strings.undo,
                duration = SnackbarDuration.Short
            )
            if (res == SnackbarResult.ActionPerformed) onUndoDelete() else onClearUndo()
        }
    }

    val avgConfidence = remember(records) { if (records.isEmpty()) 0.0 else records.map { it.mainConfidence }.average() }

    Scaffold(containerColor = VerdictColors.Ink, snackbarHost = { SnackbarHost(snackbarHostState) }) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(innerPadding)
                .padding(horizontal = 18.dp, vertical = 14.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                VerdictIconButton(icon = VerdictIcons.Back, contentDescription = strings.backToRamble, onClick = onBack)
                Text(text = strings.historyTitle, style = MaterialTheme.typography.headlineMedium, color = VerdictColors.TextBone)
            }

            Spacer(modifier = Modifier.height(14.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                VerdictCard(modifier = Modifier.weight(1f), containerColor = VerdictColors.SurfaceRaised, contentPadding = PaddingValues(14.dp)) {
                    Text(strings.decisionsMade, style = MaterialTheme.typography.labelSmall, color = VerdictColors.TextMuted)
                    Spacer(modifier = Modifier.height(4.dp))
                    LtrText(text = records.size.toString(), style = TabularNumberStyle.copy(fontSize = 26.sp), color = VerdictColors.Lime)
                }
                VerdictCard(modifier = Modifier.weight(1f), containerColor = VerdictColors.SurfaceRaised, contentPadding = PaddingValues(14.dp)) {
                    Text(strings.avgConfidence, style = MaterialTheme.typography.labelSmall, color = VerdictColors.TextMuted)
                    Spacer(modifier = Modifier.height(4.dp))
                    LtrText(text = if (records.isEmpty()) "—" else VerdictInterpreter.pct(avgConfidence), style = TabularNumberStyle.copy(fontSize = 26.sp), color = VerdictColors.Teal)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                leadingIcon = { Icon(VerdictIcons.Search, null, tint = VerdictColors.TextMuted, modifier = Modifier.size(18.dp)) },
                placeholder = { Text(strings.searchHistoryHint, color = VerdictColors.TextMuted) },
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

            Spacer(modifier = Modifier.height(14.dp))
            if (records.isEmpty()) {
                Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                    Text(text = strings.emptyHistory, style = MaterialTheme.typography.bodyLarge, color = VerdictColors.TextMuted)
                }
            } else {
                LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(records, key = { it.id }) { record ->
                        val dismissState = rememberSwipeToDismissBoxState(
                            confirmValueChange = { value ->
                                if (value == SwipeToDismissBoxValue.EndToStart) {
                                    onDeleteRecord(record)
                                    true
                                } else false
                            }
                        )
                        SwipeToDismissBox(
                            state = dismissState,
                            enableDismissFromStartToEnd = false,
                            backgroundContent = {
                                Box(
                                    modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(24.dp)).background(VerdictColors.Coral.copy(alpha = 0.2f)).padding(horizontal = 24.dp),
                                    contentAlignment = Alignment.CenterEnd
                                ) {
                                    Icon(imageVector = VerdictIcons.Delete, contentDescription = strings.delete, tint = VerdictColors.Coral)
                                }
                            }
                        ) {
                            val accent = if (record.isCloseCall) VerdictColors.Amber else VerdictColors.Lime
                            VerdictCard(modifier = Modifier.clickable { onOpenRecord(record) }, contentPadding = PaddingValues(16.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    LtrText(text = dateFmt.format(Date(record.createdAtMillis)), style = MaterialTheme.typography.labelSmall, color = VerdictColors.TextMuted)
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        SemanticBadge(text = record.language.uppercase(), accentColor = VerdictColors.TextSecondary)
                                        SemanticBadge(text = strings.questionsCountBadge(record.questions.size), accentColor = VerdictColors.Teal)
                                        SemanticBadge(text = VerdictInterpreter.pct(record.mainConfidence), accentColor = accent)
                                    }
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(text = record.title, style = MaterialTheme.typography.titleMedium, color = VerdictColors.TextBone, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(text = record.mainVerdictHeadline, style = MaterialTheme.typography.bodyMedium, color = VerdictColors.TextSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Spacer(modifier = Modifier.height(10.dp))
                                MiniProbabilityBar(probability = record.topProbability, accentColor = accent)
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                    Text(
                                        text = strings.shareText,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = VerdictColors.Lime,
                                        modifier = Modifier
                                            .clickable {
                                                val payload = StructuredPayload(record.language, record.title, record.structuredInput, record.questions)
                                                val summary = VerdictInterpreter.interpret(payload, record.response, strings.isFa)
                                                VerdictShareHelper.shareText(context, VerdictShareHelper.buildTextSummary(record, summary, strings.isFa))
                                            }
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
