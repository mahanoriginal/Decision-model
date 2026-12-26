package com.mahanoriginal.verdict.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.mahanoriginal.verdict.domain.AppLanguage
import com.mahanoriginal.verdict.ui.components.rememberReducedMotion
import com.mahanoriginal.verdict.ui.i18n.StringsCatalog
import com.mahanoriginal.verdict.ui.screens.HistoryScreen
import com.mahanoriginal.verdict.ui.screens.HomeRambleScreen
import com.mahanoriginal.verdict.ui.screens.OnboardingScreen
import com.mahanoriginal.verdict.ui.screens.ResultsScreen
import com.mahanoriginal.verdict.ui.screens.ReviewEditScreen
import com.mahanoriginal.verdict.ui.screens.SettingsScreen
import com.mahanoriginal.verdict.ui.screens.StructuringScreen
import com.mahanoriginal.verdict.ui.state.VerdictRoute
import com.mahanoriginal.verdict.ui.state.VerdictViewModel
import com.mahanoriginal.verdict.ui.theme.VerdictTheme

@Composable
fun VerdictApp(viewModel: VerdictViewModel) {
    val state by viewModel.uiState.collectAsState()
    val history by viewModel.historyRecords.collectAsState()
    val strings = StringsCatalog.forLanguage(state.settings.language)
    val reducedMotion = rememberReducedMotion()
    val rtlSign = if (state.settings.language == AppLanguage.FA) -1 else 1

    BackHandler(enabled = state.route != VerdictRoute.HOME && state.route != VerdictRoute.ONBOARDING) {
        when (state.route) {
            VerdictRoute.STRUCTURING -> viewModel.cancelStructuring()
            VerdictRoute.REVIEW,
            VerdictRoute.RESULTS,
            VerdictRoute.HISTORY,
            VerdictRoute.SETTINGS -> viewModel.navigateTo(VerdictRoute.HOME)
            else -> Unit
        }
    }

    VerdictTheme(language = state.settings.language) {
        AnimatedContent(
            targetState = state.route,
            transitionSpec = {
                if (reducedMotion) {
                    fadeIn(tween(1)) togetherWith fadeOut(tween(1))
                } else {
                    (fadeIn(tween(200)) + slideInHorizontally(tween(200)) { rtlSign * it / 10 }) togetherWith
                        (fadeOut(tween(180)) + slideOutHorizontally(tween(180)) { -rtlSign * it / 12 })
                }
            },
            label = "verdict_route"
        ) { route ->
            when (route) {
                VerdictRoute.ONBOARDING -> OnboardingScreen(
                    state = state,
                    strings = strings,
                    onToggleLanguage = viewModel::toggleLanguageQuick,
                    onTestConnection = viewModel::testApiKeyConnection,
                    onComplete = viewModel::completeOnboarding
                )

                VerdictRoute.HOME -> HomeRambleScreen(
                    state = state,
                    strings = strings,
                    recentRecord = history.firstOrNull(),
                    onOpenHistory = { viewModel.navigateTo(VerdictRoute.HISTORY) },
                    onOpenSettings = { viewModel.navigateTo(VerdictRoute.SETTINGS) },
                    onToggleLanguage = viewModel::toggleLanguageQuick,
                    onStartVoice = viewModel::startVoiceCapture,
                    onPauseVoice = viewModel::pauseVoiceCapture,
                    onResumeVoice = viewModel::resumeVoiceCapture,
                    onCancelVoice = viewModel::cancelVoiceCapture,
                    onFinishVoice = viewModel::finishVoiceCapture,
                    onToggleVoiceLocale = viewModel::toggleVoiceLocale,
                    onRambleChange = viewModel::setRambleText,
                    onClearRamble = viewModel::clearRamble,
                    onSetTypingMode = viewModel::setTypingMode,
                    onApplyPromptChip = viewModel::applyPromptChip,
                    onForcedTypeChange = viewModel::setForcedType,
                    onCountChange = viewModel::setCountPreference,
                    onStructureClick = viewModel::startStructuring,
                    onWriteManually = viewModel::openManualQuestionsFromRamble,
                    onOpenRecentRecord = viewModel::openRecordInResults
                )

                VerdictRoute.STRUCTURING -> StructuringScreen(
                    state = state,
                    strings = strings,
                    onCancel = viewModel::cancelStructuring,
                    onRetry = viewModel::startStructuring,
                    onWriteManually = viewModel::openManualQuestionsFromRamble
                )

                VerdictRoute.REVIEW -> ReviewEditScreen(
                    state = state,
                    strings = strings,
                    onBackToRamble = { viewModel.navigateTo(VerdictRoute.HOME) },
                    onOpenSettings = { viewModel.navigateTo(VerdictRoute.SETTINGS) },
                    onToggleRawJson = viewModel::toggleRawJsonPreview,
                    onUpdateInput = viewModel::updateStructuredInput,
                    onUpdateQuestion = viewModel::updateQuestion,
                    onSwitchType = viewModel::switchQuestionType,
                    onAddQuestion = viewModel::addQuestion,
                    onDuplicateQuestion = viewModel::duplicateQuestion,
                    onDeleteQuestion = viewModel::deleteQuestion,
                    onMoveQuestion = viewModel::moveQuestion,
                    onSubmitVerdict = viewModel::submitForVerdict
                )

                VerdictRoute.RESULTS -> ResultsScreen(
                    state = state,
                    strings = strings,
                    onBackHome = { viewModel.navigateTo(VerdictRoute.HOME) },
                    onAskFollowUp = viewModel::startFollowUpFromActive,
                    onEditQuestions = viewModel::editActiveQuestions,
                    onRerun = viewModel::rerunActiveVerdict,
                    onRegenerateQuestions = viewModel::startStructuring
                )

                VerdictRoute.HISTORY -> HistoryScreen(
                    records = history,
                    searchQuery = state.historySearch,
                    recentlyDeleted = state.recentlyDeletedRecord,
                    strings = strings,
                    onBack = { viewModel.navigateTo(VerdictRoute.HOME) },
                    onSearchChange = viewModel::updateHistorySearch,
                    onOpenRecord = viewModel::openRecordInResults,
                    onDeleteRecord = viewModel::deleteHistoryRecord,
                    onUndoDelete = viewModel::undoDeleteHistoryRecord,
                    onClearUndo = viewModel::clearUndoBanner
                )

                VerdictRoute.SETTINGS -> SettingsScreen(
                    state = state,
                    strings = strings,
                    onBack = { viewModel.navigateTo(VerdictRoute.HOME) },
                    onSaveSettings = viewModel::updateSettings,
                    onUpdateApiKey = viewModel::updateApiKeyFromSettings,
                    onClearApiKey = viewModel::clearApiKey,
                    onTestConnection = viewModel::testApiKeyConnection
                )
            }
        }
    }
}
