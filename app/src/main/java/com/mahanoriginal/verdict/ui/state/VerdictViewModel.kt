package com.mahanoriginal.verdict.ui.state

import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.mahanoriginal.verdict.audio.AudioRecorderManager
import com.mahanoriginal.verdict.audio.SpeechFallbackManager
import com.mahanoriginal.verdict.data.DailyQuotaSnapshot
import com.mahanoriginal.verdict.data.VerdictRepository
import com.mahanoriginal.verdict.data.network.ConnectionTestReport
import com.mahanoriginal.verdict.data.network.ModelPingResult
import com.mahanoriginal.verdict.data.network.VerdictApiException
import com.mahanoriginal.verdict.domain.AppLanguage
import com.mahanoriginal.verdict.domain.AppSettings
import com.mahanoriginal.verdict.domain.ChoiceOption
import com.mahanoriginal.verdict.domain.CombinedVerdictSummary
import com.mahanoriginal.verdict.domain.DecisionQuestion
import com.mahanoriginal.verdict.domain.ForcedQuestionType
import com.mahanoriginal.verdict.domain.QuestionCountPreference
import com.mahanoriginal.verdict.domain.QuestionCriteria
import com.mahanoriginal.verdict.domain.QuestionRole
import com.mahanoriginal.verdict.domain.QuestionType
import com.mahanoriginal.verdict.domain.RepairFlags
import com.mahanoriginal.verdict.domain.StructuredPayload
import com.mahanoriginal.verdict.domain.StructuringValidator
import com.mahanoriginal.verdict.domain.VerdictInterpreter
import com.mahanoriginal.verdict.domain.VerdictRecord
import com.mahanoriginal.verdict.domain.VoiceEnginePreference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

enum class VerdictRoute {
    ONBOARDING,
    HOME,
    STRUCTURING,
    REVIEW,
    RESULTS,
    HISTORY,
    SETTINGS
}

enum class VoiceState {
    IDLE,
    RECORDING,
    PAUSED,
    TRANSCRIBING
}

data class VerdictUiState(
    val route: VerdictRoute = VerdictRoute.ONBOARDING,
    val settings: AppSettings = AppSettings(),
    val maskedApiKey: String? = null,
    val isOnline: Boolean = true,
    val quota: DailyQuotaSnapshot = DailyQuotaSnapshot("", 0, 500, 0, 10_000, 0, 300),
    val isTestingConnection: Boolean = false,
    val connectionReport: ConnectionTestReport? = null,
    val rambleText: String = "",
    val interimSpeechText: String = "",
    val isTypingMode: Boolean = false,
    val voiceState: VoiceState = VoiceState.IDLE,
    val voiceLocaleTag: String = "fa-IR",
    val recordingSeconds: Int = 0,
    val currentAmplitude: Float = 0f,
    val amplitudeHistory: List<Float> = emptyList(),
    val silenceHintVisible: Boolean = false,
    val forcedType: ForcedQuestionType = ForcedQuestionType.AUTO,
    val countPreference: QuestionCountPreference = QuestionCountPreference.AUTO,
    val homeError: String? = null,
    val homeErrorIsQuota: Boolean = false,
    val homeErrorIsAuth: Boolean = false,
    val structuringStage: Int = 0,
    val structuringError: String? = null,
    val editablePayload: StructuredPayload = StructuredPayload(),
    val repairFlags: RepairFlags = RepairFlags(),
    val inlineValidationErrors: Map<Int, List<String>> = emptyMap(),
    val showRawJson: Boolean = false,
    val isSubmittingDecisions: Boolean = false,
    val reviewError: String? = null,
    val reviewErrorIsAuth: Boolean = false,
    val activeRecord: VerdictRecord? = null,
    val activeSummary: CombinedVerdictSummary? = null,
    val historySearch: String = "",
    val recentlyDeletedRecord: VerdictRecord? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class VerdictViewModel(
    private val appContext: Context,
    private val repository: VerdictRepository
) : ViewModel() {

    private val audioRecorder = AudioRecorderManager(appContext)
    private val speechFallback = SpeechFallbackManager(appContext)

    private val _uiState = MutableStateFlow(initialState())
    val uiState: StateFlow<VerdictUiState> = _uiState.asStateFlow()

    private val historySearchFlow = MutableStateFlow("")

    val historyRecords: StateFlow<List<VerdictRecord>> = historySearchFlow
        .flatMapLatest { query -> repository.observeHistory(query) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private var recordingTickerJob: Job? = null
    private var structuringJob: Job? = null
    private var activeVoiceEngine: VoiceEnginePreference = VoiceEnginePreference.GEMINI_TRANSCRIBE

    private fun initialState(): VerdictUiState {
        val settings = repository.securePrefs.loadSettings()
        val startRoute = if (repository.securePrefs.isOnboardingComplete()) VerdictRoute.HOME else VerdictRoute.ONBOARDING
        return VerdictUiState(
            route = startRoute,
            settings = settings,
            maskedApiKey = repository.securePrefs.getMaskedApiKey(),
            isOnline = repository.isOnline(),
            quota = repository.quotaTracker.snapshot(),
            voiceLocaleTag = if (settings.language == AppLanguage.FA) "fa-IR" else "en-US"
        )
    }

    fun refreshConnectivityAndQuota() {
        _uiState.update {
            it.copy(
                isOnline = repository.isOnline(),
                quota = repository.quotaTracker.snapshot(),
                maskedApiKey = repository.securePrefs.getMaskedApiKey()
            )
        }
    }

    fun navigateTo(route: VerdictRoute) {
        refreshConnectivityAndQuota()
        _uiState.update { it.copy(route = route, homeError = null, reviewError = null) }
    }

    fun testApiKeyConnection(candidateKey: String) {
        val keyToTest = candidateKey.trim().ifBlank { repository.securePrefs.getApiKey().orEmpty() }
        if (keyToTest.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isTestingConnection = true, connectionReport = null) }
            try {
                val report = repository.testConnection(keyToTest, _uiState.value.settings)
                _uiState.update { it.copy(isTestingConnection = false, connectionReport = report) }
                if (report.allOk) hapticSoftPulse() else hapticDoubleTick()
            } catch (e: Exception) {
                val fail = ModelPingResult(_uiState.value.settings.structuringModel, false, e.message ?: "Connection failed")
                _uiState.update {
                    it.copy(
                        isTestingConnection = false,
                        connectionReport = ConnectionTestReport(fail, fail.copy(modelName = _uiState.value.settings.decisionPrimaryModel))
                    )
                }
                hapticDoubleTick()
            }
        }
    }

    fun completeOnboarding(apiKey: String) {
        val trimmed = apiKey.trim()
        if (trimmed.isBlank()) return
        repository.securePrefs.saveApiKey(trimmed)
        repository.securePrefs.setOnboardingComplete(true)
        _uiState.update {
            it.copy(
                maskedApiKey = repository.securePrefs.getMaskedApiKey(),
                connectionReport = null,
                route = VerdictRoute.HOME
            )
        }
        hapticSoftPulse()
    }

    fun updateApiKeyFromSettings(newKey: String) {
        val trimmed = newKey.trim()
        if (trimmed.isBlank()) return
        repository.securePrefs.saveApiKey(trimmed)
        _uiState.update {
            it.copy(maskedApiKey = repository.securePrefs.getMaskedApiKey(), connectionReport = null)
        }
        hapticSoftPulse()
    }

    fun clearApiKey() {
        repository.securePrefs.clearApiKey()
        repository.securePrefs.setOnboardingComplete(false)
        _uiState.update { it.copy(maskedApiKey = null, connectionReport = null, route = VerdictRoute.ONBOARDING) }
    }

    fun updateSettings(newSettings: AppSettings) {
        repository.securePrefs.saveSettings(newSettings)
        _uiState.update {
            it.copy(
                settings = newSettings,
                voiceLocaleTag = if (newSettings.language == AppLanguage.FA) "fa-IR" else "en-US"
            )
        }
    }

    fun toggleLanguageQuick() {
        val current = _uiState.value.settings
        val nextLang = if (current.language == AppLanguage.EN) AppLanguage.FA else AppLanguage.EN
        updateSettings(current.copy(language = nextLang))
    }

    fun setRambleText(text: String) {
        _uiState.update { it.copy(rambleText = text, homeError = null, silenceHintVisible = false) }
    }

    fun clearRamble() {
        _uiState.update { it.copy(rambleText = "", interimSpeechText = "", homeError = null) }
    }

    fun setTypingMode(typing: Boolean) {
        _uiState.update { it.copy(isTypingMode = typing, homeError = null) }
    }

    fun applyPromptChip(chip: String) {
        val current = _uiState.value.rambleText.trim()
        val next = if (current.isEmpty()) "$chip " else "$current\n$chip "
        _uiState.update { it.copy(rambleText = next, isTypingMode = true, homeError = null) }
    }

    fun setForcedType(type: ForcedQuestionType) { _uiState.update { it.copy(forcedType = type) } }
    fun setCountPreference(count: QuestionCountPreference) { _uiState.update { it.copy(countPreference = count) } }
    fun toggleVoiceLocale() {
        _uiState.update { it.copy(voiceLocaleTag = if (it.voiceLocaleTag == "fa-IR") "en-US" else "fa-IR") }
    }

    fun startVoiceCapture(forceSpeechFallback: Boolean = false) {
        refreshConnectivityAndQuota()
        hapticTick()

        val preferred = if (forceSpeechFallback) VoiceEnginePreference.ANDROID_SPEECH_RECOGNIZER else _uiState.value.settings.voiceEngine
        activeVoiceEngine = if (!_uiState.value.isOnline) VoiceEnginePreference.ANDROID_SPEECH_RECOGNIZER else preferred

        _uiState.update {
            it.copy(
                voiceState = VoiceState.RECORDING,
                recordingSeconds = 0,
                currentAmplitude = 0f,
                amplitudeHistory = emptyList(),
                interimSpeechText = "",
                silenceHintVisible = false,
                homeError = null
            )
        }

        if (activeVoiceEngine == VoiceEnginePreference.GEMINI_TRANSCRIBE) {
            try {
                audioRecorder.startRecording()
                startAmplitudeAndTimerLoop()
            } catch (_: Exception) {
                activeVoiceEngine = VoiceEnginePreference.ANDROID_SPEECH_RECOGNIZER
                startAndroidSpeechListening()
            }
        } else {
            startAndroidSpeechListening()
        }
    }

    private fun startAmplitudeAndTimerLoop() {
        recordingTickerJob?.cancel()
        recordingTickerJob = viewModelScope.launch {
            var elapsedMs = 0L
            var quietMs = 0L
            while (isActive) {
                delay(100L)
                if (_uiState.value.voiceState == VoiceState.RECORDING) {
                    elapsedMs += 100L
                    val amp = audioRecorder.readNormalizedAmplitude()
                    if (amp < 0.04f) quietMs += 100L else quietMs = 0L
                    _uiState.update { st ->
                        st.copy(
                            recordingSeconds = (elapsedMs / 1000L).toInt(),
                            currentAmplitude = amp,
                            amplitudeHistory = (st.amplitudeHistory + amp).takeLast(32),
                            silenceHintVisible = quietMs >= 4500L
                        )
                    }
                }
            }
        }
    }

    private fun startAndroidSpeechListening() {
        recordingTickerJob?.cancel()
        recordingTickerJob = viewModelScope.launch {
            var secs = 0
            while (isActive && _uiState.value.voiceState == VoiceState.RECORDING) {
                delay(1000L)
                secs++
                _uiState.update { it.copy(recordingSeconds = secs) }
            }
        }

        speechFallback.startListening(
            localeTag = _uiState.value.voiceLocaleTag,
            onRmsLevel = { amp ->
                _uiState.update { st -> st.copy(currentAmplitude = amp, amplitudeHistory = (st.amplitudeHistory + amp).takeLast(32)) }
            },
            onPartial = { partial ->
                _uiState.update { it.copy(interimSpeechText = partial, silenceHintVisible = false) }
            },
            onFinal = { finalText ->
                appendTranscript(finalText)
                _uiState.update { it.copy(voiceState = VoiceState.IDLE, interimSpeechText = "", currentAmplitude = 0f, isTypingMode = true) }
                recordingTickerJob?.cancel()
                hapticTick()
            },
            onSilenceHint = {
                val partial = _uiState.value.interimSpeechText.trim()
                if (partial.isNotEmpty()) appendTranscript(partial)
                _uiState.update { it.copy(voiceState = VoiceState.IDLE, interimSpeechText = "", currentAmplitude = 0f, silenceHintVisible = true) }
                recordingTickerJob?.cancel()
            },
            onError = { errMsg ->
                val partial = _uiState.value.interimSpeechText.trim()
                if (partial.isNotEmpty()) appendTranscript(partial)
                _uiState.update { it.copy(voiceState = VoiceState.IDLE, interimSpeechText = "", currentAmplitude = 0f, homeError = errMsg) }
                recordingTickerJob?.cancel()
                hapticDoubleTick()
            }
        )
    }

    fun pauseVoiceCapture() {
        if (activeVoiceEngine == VoiceEnginePreference.GEMINI_TRANSCRIBE) {
            audioRecorder.pauseRecording()
            _uiState.update { it.copy(voiceState = VoiceState.PAUSED, currentAmplitude = 0f) }
        }
    }

    fun resumeVoiceCapture() {
        if (activeVoiceEngine == VoiceEnginePreference.GEMINI_TRANSCRIBE) {
            audioRecorder.resumeRecording()
            _uiState.update { it.copy(voiceState = VoiceState.RECORDING) }
        }
    }

    fun cancelVoiceCapture() {
        recordingTickerJob?.cancel()
        audioRecorder.cancelRecording()
        speechFallback.stopAndDestroy()
        _uiState.update { it.copy(voiceState = VoiceState.IDLE, interimSpeechText = "", currentAmplitude = 0f, silenceHintVisible = false) }
        hapticTick()
    }

    fun finishVoiceCapture() {
        recordingTickerJob?.cancel()
        hapticTick()

        if (activeVoiceEngine == VoiceEnginePreference.ANDROID_SPEECH_RECOGNIZER) {
            val partial = _uiState.value.interimSpeechText.trim()
            speechFallback.stopListening()
            if (partial.isNotEmpty()) appendTranscript(partial)
            _uiState.update { it.copy(voiceState = VoiceState.IDLE, interimSpeechText = "", currentAmplitude = 0f, isTypingMode = true) }
            return
        }

        val recordedFile = audioRecorder.stopRecording()
        if (recordedFile == null) {
            _uiState.update { it.copy(voiceState = VoiceState.IDLE, currentAmplitude = 0f, silenceHintVisible = true) }
            return
        }
        transcribeAudioFileInternal(recordedFile, "audio/mp4")
    }

    private fun transcribeAudioFileInternal(file: File, mimeType: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(voiceState = VoiceState.TRANSCRIBING, currentAmplitude = 0f, homeError = null) }
            try {
                val hint = if (_uiState.value.voiceLocaleTag.startsWith("fa")) "Persian/English" else "English/Persian"
                val transcript = repository.transcribeAudio(file, mimeType, hint)
                appendTranscript(transcript)
                _uiState.update { it.copy(voiceState = VoiceState.IDLE, isTypingMode = true, quota = repository.quotaTracker.snapshot()) }
                hapticSoftPulse()
            } catch (e: VerdictApiException) {
                val msg = when (e) {
                    is VerdictApiException.QuotaExceeded ->
                        "Gemini Transcribe (${e.modelName}) hit daily quota (300/day, resets midnight PT). You can use Android SpeechRecognizer fallback or type below."
                    is VerdictApiException.InvalidApiKey ->
                        "API key rejected (${e.httpCode}). Update your key in Settings."
                    is VerdictApiException.Offline ->
                        "Offline — Gemini Transcribe needs internet. You can use on-device voice or type."
                    else ->
                        "Transcription failed (${e.message}). You can retry, use Android SpeechRecognizer, or type."
                }
                _uiState.update {
                    it.copy(
                        voiceState = VoiceState.IDLE,
                        isTypingMode = true,
                        homeError = msg,
                        homeErrorIsQuota = e is VerdictApiException.QuotaExceeded,
                        homeErrorIsAuth = e is VerdictApiException.InvalidApiKey,
                        quota = repository.quotaTracker.snapshot()
                    )
                }
                hapticDoubleTick()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        voiceState = VoiceState.IDLE,
                        isTypingMode = true,
                        homeError = "Transcription failed (${e.message ?: e.javaClass.simpleName}). You can retry, use Android SpeechRecognizer, or type."
                    )
                }
                hapticDoubleTick()
            } finally {
                try { file.delete() } catch (_: Exception) {}
            }
        }
    }

    private fun appendTranscript(segment: String) {
        val clean = segment.trim()
        if (clean.isEmpty()) return
        _uiState.update { st ->
            val existing = st.rambleText.trim()
            st.copy(rambleText = if (existing.isEmpty()) clean else "$existing\n$clean")
        }
    }

    fun handleSharedText(sharedText: String) {
        if (sharedText.isBlank() || !repository.securePrefs.isOnboardingComplete()) return
        appendTranscript(sharedText)
        _uiState.update { it.copy(route = VerdictRoute.HOME, isTypingMode = true) }
    }

    fun handleSharedAudioUri(uri: Uri, mimeType: String?) {
        if (!repository.securePrefs.isOnboardingComplete()) return
        _uiState.update { it.copy(route = VerdictRoute.HOME, isTypingMode = true) }
        viewModelScope.launch {
            val copied = withContext(Dispatchers.IO) {
                try {
                    val dir = File(appContext.cacheDir, "audio_cache").apply { mkdirs() }
                    val outFile = File(dir, "shared_${System.currentTimeMillis()}.audio")
                    appContext.contentResolver.openInputStream(uri)?.use { input ->
                        FileOutputStream(outFile).use { output -> input.copyTo(output) }
                    }
                    outFile.takeIf { it.exists() && it.length() > 0L }
                } catch (_: Exception) { null }
            }
            if (copied != null) transcribeAudioFileInternal(copied, mimeType ?: "audio/mpeg")
            else _uiState.update { it.copy(homeError = "Could not read shared audio file.") }
        }
    }

    fun startStructuring() {
        val ramble = _uiState.value.rambleText.trim()
        if (ramble.isEmpty()) return
        refreshConnectivityAndQuota()

        structuringJob?.cancel()
        _uiState.update {
            it.copy(route = VerdictRoute.STRUCTURING, structuringStage = 0, structuringError = null, homeError = null)
        }

        structuringJob = viewModelScope.launch {
            try {
                val res = repository.structureRamble(
                    ramble = ramble,
                    forcedType = _uiState.value.forcedType,
                    countPreference = _uiState.value.countPreference,
                    onStageChange = { stage -> _uiState.update { it.copy(structuringStage = stage) } }
                )
                _uiState.update {
                    it.copy(
                        route = VerdictRoute.REVIEW,
                        editablePayload = res.payload,
                        repairFlags = res.repairFlags,
                        inlineValidationErrors = emptyMap(),
                        reviewError = null,
                        quota = repository.quotaTracker.snapshot()
                    )
                }
                hapticSoftPulse()
            } catch (e: VerdictApiException) {
                _uiState.update {
                    it.copy(
                        structuringError = formatApiErrorMessage(e, _uiState.value.settings.language == AppLanguage.FA),
                        quota = repository.quotaTracker.snapshot()
                    )
                }
                hapticDoubleTick()
            } catch (e: Exception) {
                _uiState.update { it.copy(structuringError = e.message ?: "Unexpected structuring error.") }
                hapticDoubleTick()
            }
        }
    }

    fun cancelStructuring() {
        structuringJob?.cancel()
        _uiState.update { it.copy(route = VerdictRoute.HOME, structuringError = null) }
    }

    fun openManualQuestionsFromRamble() {
        val ramble = _uiState.value.rambleText.trim()
        val lang = StructuringValidator.detectDominantLanguage(ramble)
        val isFa = lang == "fa"
        val starter = DecisionQuestion(
            key = "main_decision",
            role = QuestionRole.MAIN,
            type = QuestionType.CHOICE,
            instructions = if (isFa) "بهترین اقدام در این موقعیت کدام است؟" else "Which course of action best fits this situation?",
            criteria = QuestionCriteria(
                options = listOf(
                    ChoiceOption("proceed", if (isFa) "انجام دادن اقدام اصلی با شرایط فعلی" else "Proceed with the main action under current facts"),
                    ChoiceOption("hold", if (isFa) "صبر کردن یا انجام ندادن در حال حاضر" else "Hold off or decline for now"),
                    ChoiceOption("other", if (isFa) "هر گزینه یا راهکار دیگری" else "Any other path not covered above")
                )
            ),
            rationale = if (isFa) "سوال دستی" else "Manual starter question"
        )
        _uiState.update {
            it.copy(
                route = VerdictRoute.REVIEW,
                editablePayload = StructuredPayload(
                    language = lang,
                    title = ramble.take(40).ifBlank { if (isFa) "تصمیم دستی" else "Manual Decision" },
                    input = ramble,
                    questions = listOf(starter)
                ),
                repairFlags = RepairFlags(),
                inlineValidationErrors = emptyMap(),
                structuringError = null
            )
        }
    }

    fun toggleRawJsonPreview() { _uiState.update { it.copy(showRawJson = !it.showRawJson) } }

    fun updateStructuredInput(newInput: String) {
        _uiState.update { st -> st.copy(editablePayload = st.editablePayload.copy(input = newInput), inlineValidationErrors = emptyMap()) }
    }

    fun updateQuestion(index: Int, updated: DecisionQuestion) {
        _uiState.update { st ->
            val list = st.editablePayload.questions.toMutableList()
            if (index in list.indices) list[index] = updated
            st.copy(editablePayload = st.editablePayload.copy(questions = list), inlineValidationErrors = st.inlineValidationErrors - index)
        }
    }

    fun switchQuestionType(index: Int, newType: QuestionType) {
        val current = _uiState.value.editablePayload.questions.getOrNull(index) ?: return
        updateQuestion(index, StructuringValidator.convertQuestionType(current, newType, _uiState.value.editablePayload.language))
    }

    fun addQuestion() {
        _uiState.update { st ->
            if (st.editablePayload.questions.size >= 10) return@update st
            val existingKeys = st.editablePayload.questions.map { it.key }.toSet()
            val newKey = StructuringValidator.deduplicateId("question_${existingKeys.size + 1}", existingKeys)
            val isFa = st.editablePayload.language == "fa"
            val q = DecisionQuestion(
                key = newKey,
                role = QuestionRole.SUPPORTING,
                type = QuestionType.NOUL,
                instructions = if (isFa) "آیا این شرط یا فرض در موقعیت فعلی برقرار است؟" else "Does this key condition hold in the current situation?",
                criteria = QuestionCriteria(
                    trueDescription = if (isFa) "شرط با توجه به شواهد برقرار است" else "The condition clearly holds",
                    falseDescription = if (isFa) "شرط برقرار نیست یا شواهد کافی نیست" else "The condition does not hold"
                ),
                rationale = if (isFa) "افزوده‌شده توسط شما" else "Added by you"
            )
            st.copy(editablePayload = st.editablePayload.copy(questions = st.editablePayload.questions + q), inlineValidationErrors = emptyMap())
        }
    }

    fun duplicateQuestion(index: Int) {
        _uiState.update { st ->
            val list = st.editablePayload.questions.toMutableList()
            if (index !in list.indices || list.size >= 10) return@update st
            val src = list[index]
            val newKey = StructuringValidator.deduplicateId("${src.key}_copy", list.map { it.key }.toSet())
            list.add(index + 1, src.copy(key = newKey, role = QuestionRole.SUPPORTING))
            st.copy(editablePayload = st.editablePayload.copy(questions = list), inlineValidationErrors = emptyMap())
        }
    }

    fun deleteQuestion(index: Int) {
        _uiState.update { st ->
            val list = st.editablePayload.questions.toMutableList()
            if (index !in list.indices || list.size <= 1) return@update st
            list.removeAt(index)
            st.copy(editablePayload = st.editablePayload.copy(questions = list), inlineValidationErrors = emptyMap())
        }
    }

    fun moveQuestion(index: Int, delta: Int) {
        _uiState.update { st ->
            val list = st.editablePayload.questions.toMutableList()
            val target = index + delta
            if (index !in list.indices || target !in list.indices) return@update st
            val item = list.removeAt(index)
            list.add(target, item)
            st.copy(editablePayload = st.editablePayload.copy(questions = list), inlineValidationErrors = emptyMap())
        }
    }

    fun submitForVerdict() {
        val st = _uiState.value
        val isFaUi = st.settings.language == AppLanguage.FA
        val validationErrors = StructuringValidator.validateBeforeSubmit(st.editablePayload.input, st.editablePayload.questions, isFaUi)
        if (validationErrors.isNotEmpty()) {
            _uiState.update { it.copy(inlineValidationErrors = validationErrors) }
            hapticDoubleTick()
            return
        }

        refreshConnectivityAndQuota()
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmittingDecisions = true, reviewError = null, reviewErrorIsAuth = false) }
            try {
                val (savedRecord, response) = repository.submitDecisions(
                    rawRamble = st.rambleText.ifBlank { st.editablePayload.input },
                    payload = st.editablePayload,
                    isPersianUi = isFaUi
                )
                val summary = VerdictInterpreter.interpret(st.editablePayload, response, isFaUi)
                _uiState.update {
                    it.copy(
                        isSubmittingDecisions = false,
                        activeRecord = savedRecord,
                        activeSummary = summary,
                        route = VerdictRoute.RESULTS,
                        quota = repository.quotaTracker.snapshot()
                    )
                }
                hapticSoftPulse()
            } catch (e: VerdictApiException) {
                _uiState.update {
                    it.copy(
                        isSubmittingDecisions = false,
                        reviewError = formatApiErrorMessage(e, isFaUi),
                        reviewErrorIsAuth = e is VerdictApiException.InvalidApiKey,
                        quota = repository.quotaTracker.snapshot()
                    )
                }
                hapticDoubleTick()
            } catch (e: Exception) {
                _uiState.update { it.copy(isSubmittingDecisions = false, reviewError = e.message ?: "Unexpected error evaluating decisions.") }
                hapticDoubleTick()
            }
        }
    }

    fun openRecordInResults(record: VerdictRecord) {
        val payload = StructuredPayload(record.language, record.title, record.structuredInput, record.questions)
        val summary = VerdictInterpreter.interpret(payload, record.response, _uiState.value.settings.language == AppLanguage.FA)
        _uiState.update {
            it.copy(
                rambleText = record.rawRamble,
                editablePayload = payload,
                activeRecord = record,
                activeSummary = summary,
                repairFlags = RepairFlags(),
                inlineValidationErrors = emptyMap(),
                route = VerdictRoute.RESULTS
            )
        }
    }

    fun editActiveQuestions() {
        val rec = _uiState.value.activeRecord ?: return
        _uiState.update {
            it.copy(
                rambleText = rec.rawRamble,
                editablePayload = StructuredPayload(rec.language, rec.title, rec.structuredInput, rec.questions),
                repairFlags = RepairFlags(),
                inlineValidationErrors = emptyMap(),
                reviewError = null,
                route = VerdictRoute.REVIEW
            )
        }
    }

    fun rerunActiveVerdict() {
        val rec = _uiState.value.activeRecord ?: return
        _uiState.update {
            it.copy(
                rambleText = rec.rawRamble,
                editablePayload = StructuredPayload(rec.language, rec.title, rec.structuredInput, rec.questions),
                route = VerdictRoute.REVIEW
            )
        }
        submitForVerdict()
    }

    fun startFollowUpFromActive() {
        val rec = _uiState.value.activeRecord ?: return
        val divider = if (rec.language == "fa") "\n\nتوضیح تکمیلی: " else "\n\nFollow-up context: "
        _uiState.update { it.copy(rambleText = rec.rawRamble.trim() + divider, isTypingMode = true, homeError = null, route = VerdictRoute.HOME) }
    }

    fun updateHistorySearch(query: String) {
        historySearchFlow.value = query
        _uiState.update { it.copy(historySearch = query) }
    }

    fun deleteHistoryRecord(record: VerdictRecord) {
        viewModelScope.launch {
            repository.deleteHistoryItem(record.id)
            _uiState.update { it.copy(recentlyDeletedRecord = record) }
        }
    }

    fun undoDeleteHistoryRecord() {
        val toRestore = _uiState.value.recentlyDeletedRecord ?: return
        viewModelScope.launch {
            repository.restoreRecord(toRestore)
            _uiState.update { it.copy(recentlyDeletedRecord = null) }
        }
    }

    fun clearUndoBanner() { _uiState.update { it.copy(recentlyDeletedRecord = null) } }

    private fun formatApiErrorMessage(e: VerdictApiException, isFa: Boolean): String = when (e) {
        is VerdictApiException.Offline ->
            if (isFa) "اتصال اینترنت برقرار نیست. متن و سوال‌های شما حفظ شده‌اند." else "No internet connection. Your ramble and questions are preserved."
        is VerdictApiException.InvalidApiKey ->
            if (isFa) "کلید API نامعتبر یا بدون مجوز است (${e.httpCode}). از تنظیمات آن را اصلاح کنید." else "API key rejected (HTTP ${e.httpCode}). Verify your key in Settings."
        is VerdictApiException.QuotaExceeded ->
            if (isFa) "سهمیه مدل ${e.modelName} پر شده است. سهمیه رایگان نیمه‌شب به وقت اقیانوس آرام صفر می‌شود. متن شما حفظ شده است." else "Quota exceeded on ${e.modelName}. Free-tier limits reset at midnight Pacific Time. Your data is preserved."
        is VerdictApiException.ModelUnavailable ->
            if (isFa) "مدل ${e.modelName} برای این پروژه در دسترس نیست (404). نام مدل را در تنظیمات بررسی کنید." else "Model '${e.modelName}' is unavailable for this project (404). Check model ID in Settings."
        is VerdictApiException.SafetyBlocked ->
            if (isFa) "درخواست توسط فیلتر ایمنی API مسدود شد (${e.errorCode}). می‌توانید متن را کمی بازنویسی کنید." else "Blocked by Gemini API safety policy (${e.errorCode}). Try rephrasing sensitive parts."
        is VerdictApiException.InvalidPayload -> e.message ?: "Invalid payload."
        is VerdictApiException.ServerError ->
            if (isFa) "خطای سرور (${e.httpCode}): ${e.message}" else "Server error (HTTP ${e.httpCode}): ${e.message}"
    }

    private fun vibrate(timings: LongArray, amplitudes: IntArray) {
        try {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            } ?: return
            if (!vibrator.hasVibrator()) return
            vibrator.vibrate(VibrationEffect.createWaveform(timings, amplitudes, -1))
        } catch (_: Exception) {}
    }

    fun hapticTick() = vibrate(longArrayOf(0, 18), intArrayOf(0, 120))
    fun hapticSoftPulse() = vibrate(longArrayOf(0, 28), intArrayOf(0, 160))
    fun hapticDoubleTick() = vibrate(longArrayOf(0, 20, 45, 24), intArrayOf(0, 150, 0, 180))

    override fun onCleared() {
        super.onCleared()
        recordingTickerJob?.cancel()
        structuringJob?.cancel()
        audioRecorder.cancelRecording()
        speechFallback.stopAndDestroy()
    }

    class Factory(
        private val appContext: Context,
        private val repository: VerdictRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = VerdictViewModel(appContext, repository) as T
    }
}
