package com.mahanoriginal.verdict.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.mahanoriginal.verdict.data.db.VerdictDao
import com.mahanoriginal.verdict.data.db.VerdictEntity
import com.mahanoriginal.verdict.data.network.ConnectionTestReport
import com.mahanoriginal.verdict.data.network.ConnectionTester
import com.mahanoriginal.verdict.data.network.GeminiDecisionsClient
import com.mahanoriginal.verdict.data.network.GeminiStructuringClient
import com.mahanoriginal.verdict.data.network.GeminiTranscribeClient
import com.mahanoriginal.verdict.data.network.StructuringResult
import com.mahanoriginal.verdict.data.network.VerdictApiException
import com.mahanoriginal.verdict.domain.AppSettings
import com.mahanoriginal.verdict.domain.DecisionQuestion
import com.mahanoriginal.verdict.domain.DecisionResponse
import com.mahanoriginal.verdict.domain.ForcedQuestionType
import com.mahanoriginal.verdict.domain.QuestionCountPreference
import com.mahanoriginal.verdict.domain.StructuredPayload
import com.mahanoriginal.verdict.domain.VerdictInterpreter
import com.mahanoriginal.verdict.domain.VerdictRecord
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

class VerdictRepository(
    private val context: Context,
    val securePrefs: SecurePrefs,
    val quotaTracker: QuotaTracker,
    private val verdictDao: VerdictDao,
    private val structuringClient: GeminiStructuringClient,
    private val decisionsClient: GeminiDecisionsClient,
    private val transcribeClient: GeminiTranscribeClient,
    private val connectionTester: ConnectionTester
) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    fun isOnline(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
        val active = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(active) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    suspend fun testConnection(apiKey: String, settings: AppSettings): ConnectionTestReport {
        if (!isOnline()) throw VerdictApiException.Offline()
        return connectionTester.testBothModels(apiKey, settings)
    }

    suspend fun transcribeAudio(audioFile: File, mimeType: String, languageHint: String?): String {
        if (!isOnline()) throw VerdictApiException.Offline()
        val apiKey = securePrefs.getApiKey() ?: throw VerdictApiException.InvalidApiKey(401, "Missing API key.")
        val settings = securePrefs.loadSettings()
        quotaTracker.recordTranscribeCall()
        return transcribeClient.transcribeAudioFile(
            apiKey = apiKey,
            modelId = settings.transcribeModel,
            endpointMode = settings.transcribeEndpointMode,
            audioFile = audioFile,
            mimeType = mimeType,
            preferredLanguageHint = languageHint
        )
    }

    suspend fun structureRamble(
        ramble: String,
        forcedType: ForcedQuestionType,
        countPreference: QuestionCountPreference,
        onStageChange: (Int) -> Unit
    ): StructuringResult {
        if (!isOnline()) throw VerdictApiException.Offline()
        val apiKey = securePrefs.getApiKey() ?: throw VerdictApiException.InvalidApiKey(401, "Missing API key.")
        val settings = securePrefs.loadSettings()
        quotaTracker.recordStructuringCall()
        return structuringClient.structureRamble(
            apiKey = apiKey,
            modelId = settings.structuringModel,
            ramble = ramble,
            forcedType = forcedType,
            countPreference = countPreference,
            onStageChange = onStageChange
        )
    }

    suspend fun submitDecisions(
        rawRamble: String,
        payload: StructuredPayload,
        isPersianUi: Boolean
    ): Pair<VerdictRecord, DecisionResponse> {
        if (!isOnline()) throw VerdictApiException.Offline()
        val apiKey = securePrefs.getApiKey() ?: throw VerdictApiException.InvalidApiKey(401, "Missing API key.")
        val settings = securePrefs.loadSettings()
        quotaTracker.recordDecisionCall()

        val response = decisionsClient.evaluateDecisions(
            apiKey = apiKey,
            primaryModel = settings.decisionPrimaryModel,
            fallbackModel = settings.decisionFallbackModel,
            input = payload.input,
            questions = payload.questions
        )

        val summary = VerdictInterpreter.interpret(payload, response, isPersianUi)
        val now = System.currentTimeMillis()
        val entity = VerdictEntity(
            createdAtMillis = now,
            title = payload.title.ifBlank { rawRamble.take(48) },
            language = payload.language,
            rawRamble = rawRamble,
            structuredInput = payload.input,
            questionsJson = json.encodeToString(payload.questions),
            responseJson = json.encodeToString(response),
            mainVerdictHeadline = summary.headline,
            mainConfidence = summary.confidence,
            questionCount = payload.questions.size,
            topProbability = summary.topProbability,
            isCloseCall = summary.isCloseCall
        )
        val savedId = verdictDao.insert(entity)
        return entityToRecord(entity.copy(id = savedId)) to response
    }

    fun observeHistory(query: String): Flow<List<VerdictRecord>> {
        val source = if (query.isBlank()) verdictDao.observeAll() else verdictDao.search(query.trim())
        return source.map { list -> list.map(::entityToRecord) }
    }

    suspend fun restoreRecord(record: VerdictRecord): Long {
        val entity = VerdictEntity(
            id = record.id,
            createdAtMillis = record.createdAtMillis,
            title = record.title,
            language = record.language,
            rawRamble = record.rawRamble,
            structuredInput = record.structuredInput,
            questionsJson = json.encodeToString(record.questions),
            responseJson = json.encodeToString(record.response),
            mainVerdictHeadline = record.mainVerdictHeadline,
            mainConfidence = record.mainConfidence,
            questionCount = record.questions.size,
            topProbability = record.topProbability,
            isCloseCall = record.isCloseCall
        )
        return verdictDao.insert(entity)
    }

    suspend fun deleteHistoryItem(id: Long) = verdictDao.deleteById(id)

    private fun entityToRecord(entity: VerdictEntity): VerdictRecord {
        val questions: List<DecisionQuestion> = try { json.decodeFromString(entity.questionsJson) } catch (_: Exception) { emptyList() }
        val response: DecisionResponse = try { json.decodeFromString(entity.responseJson) } catch (_: Exception) { DecisionResponse() }
        return VerdictRecord(
            id = entity.id,
            createdAtMillis = entity.createdAtMillis,
            title = entity.title,
            language = entity.language,
            rawRamble = entity.rawRamble,
            structuredInput = entity.structuredInput,
            questions = questions,
            response = response,
            mainVerdictHeadline = entity.mainVerdictHeadline,
            mainConfidence = entity.mainConfidence,
            topProbability = entity.topProbability,
            isCloseCall = entity.isCloseCall
        )
    }
}
