package com.mahanoriginal.verdict.ui.screens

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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mahanoriginal.verdict.domain.ChoiceOption
import com.mahanoriginal.verdict.domain.DecisionQuestion
import com.mahanoriginal.verdict.domain.QuestionType
import com.mahanoriginal.verdict.domain.StructuringValidator
import com.mahanoriginal.verdict.ui.components.ErrorBanner
import com.mahanoriginal.verdict.ui.components.LtrText
import com.mahanoriginal.verdict.ui.components.SemanticBadge
import com.mahanoriginal.verdict.ui.components.VerdictCard
import com.mahanoriginal.verdict.ui.components.VerdictIcons
import com.mahanoriginal.verdict.ui.components.VerdictPillChip
import com.mahanoriginal.verdict.ui.components.VerdictPrimaryButton
import com.mahanoriginal.verdict.ui.components.VerdictSecondaryButton
import com.mahanoriginal.verdict.ui.i18n.AppStrings
import com.mahanoriginal.verdict.ui.state.VerdictUiState
import com.mahanoriginal.verdict.ui.theme.VerdictColors
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject

private val prettyJson = Json { prettyPrint = true }

@Composable
fun ReviewEditScreen(
    state: VerdictUiState,
    strings: AppStrings,
    onBackToRamble: () -> Unit,
    onOpenSettings: () -> Unit,
    onToggleRawJson: () -> Unit,
    onUpdateInput: (String) -> Unit,
    onUpdateQuestion: (Int, DecisionQuestion) -> Unit,
    onSwitchType: (Int, QuestionType) -> Unit,
    onAddQuestion: () -> Unit,
    onDuplicateQuestion: (Int) -> Unit,
    onDeleteQuestion: (Int) -> Unit,
    onMoveQuestion: (Int, Int) -> Unit,
    onSubmitVerdict: () -> Unit
) {
    val payload = state.editablePayload
    var contextExpanded by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = VerdictColors.Ink,
        bottomBar = {
            Surface(
                color = VerdictColors.SurfaceRaised,
                modifier = Modifier.fillMaxWidth().border(1.dp, VerdictColors.Border).navigationBarsPadding()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    VerdictSecondaryButton(text = strings.backToRamble, onClick = onBackToRamble, enabled = !state.isSubmittingDecisions)
                    VerdictPrimaryButton(
                        text = if (state.isSubmittingDecisions) strings.submittingVerdict else strings.getVerdict,
                        onClick = onSubmitVerdict,
                        enabled = !state.isSubmittingDecisions && state.isOnline,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().statusBarsPadding().imePadding().padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = strings.reviewTitle, style = MaterialTheme.typography.headlineMedium, color = VerdictColors.TextBone)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(text = strings.reviewSubtitle, style = MaterialTheme.typography.bodyMedium, color = VerdictColors.TextSecondary)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    VerdictPillChip(label = strings.rawJson, selected = state.showRawJson, onClick = onToggleRawJson)
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SemanticBadge(text = strings.questionsCountBadge(payload.questions.size), accentColor = VerdictColors.Lime)
                    SemanticBadge(text = strings.oneRequestBadge, accentColor = VerdictColors.Teal)
                }
            }

            if (state.repairFlags.repairedKeys.isNotEmpty()) {
                item { ErrorBanner(message = strings.repairedKeysBanner, isWarning = true) }
            }
            if (state.repairFlags.insertedOtherForKeys.isNotEmpty()) {
                item { ErrorBanner(message = strings.insertedOtherBanner, isWarning = true) }
            }
            if (state.repairFlags.inventedNumbers.isNotEmpty()) {
                item { ErrorBanner(message = strings.numberWarningBanner(state.repairFlags.inventedNumbers.joinToString(", ")), isWarning = true) }
            }
            state.inlineValidationErrors[-1]?.let { globalErrs ->
                item { ErrorBanner(message = globalErrs.joinToString("\n")) }
            }
            state.reviewError?.let { err ->
                item {
                    ErrorBanner(
                        message = err,
                        actionLabel = if (state.reviewErrorIsAuth) strings.invalidKeyAction else null,
                        onAction = if (state.reviewErrorIsAuth) onOpenSettings else null
                    )
                }
            }

            if (state.showRawJson) {
                item {
                    val reqObj = StructuringValidator.buildDecisionsRequestJson(state.settings.decisionPrimaryModel, payload.input, payload.questions)
                    val formatted = prettyJson.encodeToString(JsonObject.serializer(), reqObj)
                    VerdictCard(containerColor = VerdictColors.SurfaceRaised) {
                        LtrText(
                            text = formatted,
                            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace, fontSize = 12.sp, lineHeight = 17.sp),
                            color = VerdictColors.TextSecondary
                        )
                    }
                }
            }

            item {
                VerdictCard(containerColor = VerdictColors.SurfaceRaised, contentPadding = PaddingValues(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable { contextExpanded = !contextExpanded },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(text = strings.contextSummaryLabel, style = MaterialTheme.typography.labelSmall, color = VerdictColors.TextMuted, modifier = Modifier.weight(1f))
                        Icon(imageVector = if (contextExpanded) VerdictIcons.ArrowUp else VerdictIcons.ArrowDown, contentDescription = null, tint = VerdictColors.TextSecondary, modifier = Modifier.size(18.dp))
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    if (contextExpanded) {
                        OutlinedTextField(
                            value = payload.input,
                            onValueChange = onUpdateInput,
                            modifier = Modifier.fillMaxWidth(),
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = VerdictColors.TextBone),
                            shape = RoundedCornerShape(14.dp),
                            colors = verdictFieldColors()
                        )
                    } else {
                        Text(text = payload.input, style = MaterialTheme.typography.bodyMedium, color = VerdictColors.TextSecondary, maxLines = 4)
                    }
                }
            }

            itemsIndexed(items = payload.questions, key = { idx, q -> "${q.key}_$idx" }) { index, question ->
                EditableQuestionCard(
                    index = index,
                    totalCount = payload.questions.size,
                    question = question,
                    strings = strings,
                    errors = state.inlineValidationErrors[index].orEmpty(),
                    wasRepaired = question.key in state.repairFlags.repairedKeys,
                    insertedOther = question.key in state.repairFlags.insertedOtherForKeys,
                    onUpdate = { onUpdateQuestion(index, it) },
                    onSwitchType = { onSwitchType(index, it) },
                    onMoveUp = { onMoveQuestion(index, -1) },
                    onMoveDown = { onMoveQuestion(index, 1) },
                    onDuplicate = { onDuplicateQuestion(index) },
                    onDelete = { onDeleteQuestion(index) }
                )
            }

            if (payload.questions.size < 10) {
                item {
                    VerdictSecondaryButton(text = strings.addQuestion, icon = VerdictIcons.Add, onClick = onAddQuestion, modifier = Modifier.fillMaxWidth())
                }
            }

            if (state.isSubmittingDecisions) {
                item {
                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(color = VerdictColors.Lime, strokeWidth = 2.5.dp, modifier = Modifier.size(22.dp))
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(text = strings.submittingVerdict, style = MaterialTheme.typography.bodyMedium, color = VerdictColors.TextSecondary)
                    }
                }
            }
        }
    }
}

@Composable
private fun EditableQuestionCard(
    index: Int,
    totalCount: Int,
    question: DecisionQuestion,
    strings: AppStrings,
    errors: List<String>,
    wasRepaired: Boolean,
    insertedOther: Boolean,
    onUpdate: (DecisionQuestion) -> Unit,
    onSwitchType: (QuestionType) -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit
) {
    val typeAccent = when (question.type) {
        QuestionType.CHOICE -> VerdictColors.Lime
        QuestionType.NOUL -> VerdictColors.Teal
        QuestionType.SCORE -> VerdictColors.Amber
    }
    val typeBadgeLabel = when (question.type) {
        QuestionType.NOUL -> "YES / NO"
        QuestionType.CHOICE -> "CHOICE"
        QuestionType.SCORE -> "SCORE"
    }

    VerdictCard(borderColor = if (errors.isNotEmpty()) VerdictColors.Coral else VerdictColors.Border) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                SemanticBadge(text = typeBadgeLabel, accentColor = typeAccent, filled = true)
                SemanticBadge(text = question.role.apiValue.uppercase(), accentColor = VerdictColors.TextSecondary)
                if (wasRepaired || insertedOther) {
                    SemanticBadge(text = "AUTO-FIXED", accentColor = VerdictColors.Amber)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onMoveUp, enabled = index > 0) {
                    Icon(VerdictIcons.ArrowUp, "Move up", tint = if (index > 0) VerdictColors.TextSecondary else VerdictColors.Border, modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onMoveDown, enabled = index < totalCount - 1) {
                    Icon(VerdictIcons.ArrowDown, "Move down", tint = if (index < totalCount - 1) VerdictColors.TextSecondary else VerdictColors.Border, modifier = Modifier.size(18.dp))
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            VerdictPillChip(strings.typeYesNo, question.type == QuestionType.NOUL, { onSwitchType(QuestionType.NOUL) })
            VerdictPillChip(strings.typeChoice, question.type == QuestionType.CHOICE, { onSwitchType(QuestionType.CHOICE) })
            VerdictPillChip(strings.typeScore, question.type == QuestionType.SCORE, { onSwitchType(QuestionType.SCORE) })
        }

        Spacer(modifier = Modifier.height(12.dp))
        OutlinedTextField(
            value = question.instructions,
            onValueChange = { onUpdate(question.copy(instructions = it)) },
            modifier = Modifier.fillMaxWidth(),
            textStyle = MaterialTheme.typography.titleMedium.copy(color = VerdictColors.TextBone),
            shape = RoundedCornerShape(14.dp),
            colors = verdictFieldColors()
        )

        if (question.rationale.isNotBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(text = "${strings.aiChosePrefix}: ${question.rationale}", style = MaterialTheme.typography.bodyMedium, color = VerdictColors.TextMuted)
        }

        Spacer(modifier = Modifier.height(12.dp))
        when (question.type) {
            QuestionType.NOUL -> {
                OutlinedTextField(
                    value = question.criteria.trueDescription.orEmpty(),
                    onValueChange = { v -> onUpdate(question.copy(criteria = question.criteria.copy(trueDescription = v))) },
                    label = { Text(strings.yesMeans, color = VerdictColors.Teal) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = verdictFieldColors()
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = question.criteria.falseDescription.orEmpty(),
                    onValueChange = { v -> onUpdate(question.copy(criteria = question.criteria.copy(falseDescription = v))) },
                    label = { Text(strings.noMeans, color = VerdictColors.Coral) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = verdictFieldColors()
                )
            }

            QuestionType.CHOICE -> {
                val options = question.criteria.options
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    options.forEachIndexed { optIdx, opt ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(VerdictColors.SurfaceRaised)
                                .border(1.dp, VerdictColors.Border, RoundedCornerShape(14.dp))
                                .padding(10.dp)
                        ) {
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedTextField(
                                    value = opt.id,
                                    onValueChange = { newId ->
                                        val next = options.toMutableList()
                                        next[optIdx] = opt.copy(id = newId.lowercase().replace(' ', '_'))
                                        onUpdate(question.copy(criteria = question.criteria.copy(options = next)))
                                    },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                    textStyle = MaterialTheme.typography.labelLarge.copy(color = VerdictColors.Lime),
                                    shape = RoundedCornerShape(10.dp),
                                    colors = verdictFieldColors()
                                )
                                IconButton(
                                    onClick = {
                                        if (optIdx > 0) {
                                            val next = options.toMutableList()
                                            val item = next.removeAt(optIdx)
                                            next.add(optIdx - 1, item)
                                            onUpdate(question.copy(criteria = question.criteria.copy(options = next)))
                                        }
                                    },
                                    enabled = optIdx > 0
                                ) {
                                    Icon(VerdictIcons.ArrowUp, null, tint = VerdictColors.TextSecondary, modifier = Modifier.size(16.dp))
                                }
                                IconButton(
                                    onClick = {
                                        if (options.size > 2) {
                                            val next = options.toMutableList().apply { removeAt(optIdx) }
                                            onUpdate(question.copy(criteria = question.criteria.copy(options = next)))
                                        }
                                    },
                                    enabled = options.size > 2
                                ) {
                                    Icon(VerdictIcons.Close, null, tint = VerdictColors.Coral, modifier = Modifier.size(16.dp))
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            OutlinedTextField(
                                value = opt.description,
                                onValueChange = { newDesc ->
                                    val next = options.toMutableList()
                                    next[optIdx] = opt.copy(description = newDesc)
                                    onUpdate(question.copy(criteria = question.criteria.copy(options = next)))
                                },
                                modifier = Modifier.fillMaxWidth(),
                                textStyle = MaterialTheme.typography.bodyMedium.copy(color = VerdictColors.TextBone),
                                shape = RoundedCornerShape(10.dp),
                                colors = verdictFieldColors()
                            )
                        }
                    }

                    if (options.size < 8) {
                        VerdictSecondaryButton(
                            text = strings.addOption,
                            icon = VerdictIcons.Add,
                            onClick = {
                                val next = options + ChoiceOption("option_${options.size + 1}", "")
                                onUpdate(question.copy(criteria = question.criteria.copy(options = next)))
                            }
                        )
                    }
                }
            }

            QuestionType.SCORE -> {
                val levels = question.criteria.levels
                Text(text = strings.lowToHighHint, style = MaterialTheme.typography.labelSmall, color = VerdictColors.TextMuted)
                Spacer(modifier = Modifier.height(6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    levels.forEachIndexed { lvlIdx, lvl ->
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            LtrText(text = "$lvlIdx", style = MaterialTheme.typography.labelLarge, color = VerdictColors.Amber, modifier = Modifier.width(20.dp))
                            OutlinedTextField(
                                value = lvl,
                                onValueChange = { newText ->
                                    val next = levels.toMutableList()
                                    next[lvlIdx] = newText
                                    onUpdate(question.copy(criteria = question.criteria.copy(levels = next)))
                                },
                                modifier = Modifier.weight(1f),
                                textStyle = MaterialTheme.typography.bodyMedium.copy(color = VerdictColors.TextBone),
                                shape = RoundedCornerShape(12.dp),
                                colors = verdictFieldColors()
                            )
                            IconButton(
                                onClick = {
                                    if (levels.size > 2) {
                                        val next = levels.toMutableList().apply { removeAt(lvlIdx) }
                                        onUpdate(question.copy(criteria = question.criteria.copy(levels = next)))
                                    }
                                },
                                enabled = levels.size > 2
                            ) {
                                Icon(VerdictIcons.Close, null, tint = VerdictColors.Coral, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                    if (levels.size == 2) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { onUpdate(question.copy(confirmTwoLevels = !question.confirmTwoLevels)) }) {
                            Checkbox(
                                checked = question.confirmTwoLevels,
                                onCheckedChange = { onUpdate(question.copy(confirmTwoLevels = it)) },
                                colors = CheckboxDefaults.colors(checkedColor = VerdictColors.Lime, checkmarkColor = VerdictColors.Ink)
                            )
                            Text(text = strings.confirmTwoLevelsLabel, style = MaterialTheme.typography.bodyMedium, color = VerdictColors.Amber)
                        }
                    }
                    if (levels.size < 10) {
                        VerdictSecondaryButton(
                            text = strings.addLevel,
                            icon = VerdictIcons.Add,
                            onClick = { onUpdate(question.copy(criteria = question.criteria.copy(levels = levels + ""))) }
                        )
                    }
                }
            }
        }

        if (errors.isNotEmpty()) {
            Spacer(modifier = Modifier.height(10.dp))
            errors.forEach { err ->
                Text(text = "• $err", style = MaterialTheme.typography.bodyMedium, color = VerdictColors.Coral)
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            VerdictSecondaryButton(text = strings.duplicate, icon = VerdictIcons.Copy, onClick = onDuplicate, enabled = totalCount < 10, modifier = Modifier.weight(1f))
            VerdictSecondaryButton(
                text = strings.delete,
                icon = VerdictIcons.Delete,
                onClick = onDelete,
                enabled = totalCount > 1,
                borderColor = VerdictColors.Coral.copy(alpha = 0.45f),
                contentColor = VerdictColors.Coral,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun verdictFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = VerdictColors.Lime,
    unfocusedBorderColor = VerdictColors.Border,
    focusedContainerColor = VerdictColors.SurfaceRaised,
    unfocusedContainerColor = VerdictColors.SurfaceRaised,
    focusedTextColor = VerdictColors.TextBone,
    unfocusedTextColor = VerdictColors.TextBone,
    cursorColor = VerdictColors.Lime
)
