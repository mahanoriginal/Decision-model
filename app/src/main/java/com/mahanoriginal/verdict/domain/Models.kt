package com.mahanoriginal.verdict.domain

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class QuestionType(val apiValue: String) {
    @SerialName("noul")
    NOUL("noul"),
    @SerialName("choice")
    CHOICE("choice"),
    @SerialName("score")
    SCORE("score");

    companion object {
        fun fromApi(raw: String?): QuestionType? = when (raw?.trim()?.lowercase()) {
            "noul", "boolean", "yes_no", "yes-no" -> NOUL
            "choice" -> CHOICE
            "score" -> SCORE
            else -> null
        }
    }
}

@Serializable
enum class ForcedQuestionType(val promptValue: String) {
    AUTO("auto"),
    NOUL("noul"),
    CHOICE("choice"),
    SCORE("score")
}

@Serializable
enum class QuestionCountPreference(val fixedCount: Int?) {
    AUTO(null),
    ONE(1),
    THREE(3),
    FIVE(5),
    TEN(10)
}

@Serializable
enum class QuestionRole(val apiValue: String) {
    @SerialName("main")
    MAIN("main"),
    @SerialName("constraint")
    CONSTRAINT("constraint"),
    @SerialName("risk")
    RISK("risk"),
    @SerialName("urgency")
    URGENCY("urgency"),
    @SerialName("supporting")
    SUPPORTING("supporting");

    companion object {
        fun fromApi(raw: String?): QuestionRole = when (raw?.trim()?.lowercase()) {
            "main" -> MAIN
            "constraint" -> CONSTRAINT
            "risk" -> RISK
            "urgency" -> URGENCY
            else -> SUPPORTING
        }
    }
}

@Serializable
data class ChoiceOption(
    val id: String,
    val description: String
)

@Serializable
data class QuestionCriteria(
    @SerialName("true_description")
    val trueDescription: String? = null,
    @SerialName("false_description")
    val falseDescription: String? = null,
    val options: List<ChoiceOption> = emptyList(),
    val levels: List<String> = emptyList()
)

@Serializable
data class DecisionQuestion(
    val key: String,
    val role: QuestionRole = QuestionRole.SUPPORTING,
    val type: QuestionType = QuestionType.CHOICE,
    val instructions: String,
    val criteria: QuestionCriteria,
    val rationale: String = "",
    val confirmTwoLevels: Boolean = false
)

@Serializable
data class StructuredPayload(
    val language: String = "en",
    val title: String = "",
    val input: String = "",
    val questions: List<DecisionQuestion> = emptyList()
)

@Serializable
data class RepairFlags(
    val repairedKeys: List<String> = emptyList(),
    val insertedOtherForKeys: List<String> = emptyList(),
    val inventedNumbers: List<String> = emptyList(),
    val compressedInput: Boolean = false
)

@Serializable
data class DecisionAnswer(
    val type: QuestionType,
    val choice: String? = null,
    val noul: Double? = null,
    val score: Double? = null,
    val probabilities: Map<String, Double> = emptyMap(),
    val legend: Map<String, String> = emptyMap(),
    val confidence: Double = 0.0
)

@Serializable
data class DecisionUsage(
    @SerialName("total_input_tokens")
    val totalInputTokens: Int = 0,
    @SerialName("total_output_tokens")
    val totalOutputTokens: Int = 0,
    @SerialName("total_tokens")
    val totalTokens: Int = 0
)

@Serializable
data class DecisionResponse(
    val answers: Map<String, DecisionAnswer> = emptyMap(),
    val usage: DecisionUsage = DecisionUsage(),
    val modelUsed: String = "gemini-decision-2",
    val usedFallbackModel: Boolean = false
)

@Serializable
enum class AppLanguage(val code: String) {
    EN("en"),
    FA("fa")
}

@Serializable
enum class TranscribeEndpointMode {
    INTERACTIONS_FIRST,
    GENERATE_CONTENT_ONLY
}

@Serializable
enum class VoiceEnginePreference {
    GEMINI_TRANSCRIBE,
    ANDROID_SPEECH_RECOGNIZER
}

data class AppSettings(
    val language: AppLanguage = AppLanguage.EN,
    val structuringModel: String = DEFAULT_STRUCTURING_MODEL,
    val decisionPrimaryModel: String = DEFAULT_DECISION_PRIMARY_MODEL,
    val decisionFallbackModel: String = DEFAULT_DECISION_FALLBACK_MODEL,
    val transcribeModel: String = DEFAULT_TRANSCRIBE_MODEL,
    val transcribeEndpointMode: TranscribeEndpointMode = TranscribeEndpointMode.INTERACTIONS_FIRST,
    val voiceEngine: VoiceEnginePreference = VoiceEnginePreference.GEMINI_TRANSCRIBE
) {
    companion object {
        const val DEFAULT_STRUCTURING_MODEL = "gemini-3.5-flash-lite"
        const val FALLBACK_STRUCTURING_MODEL = "gemini-3.5-flash-lite"
        const val DEFAULT_DECISION_PRIMARY_MODEL = "gemini-decision-2"
        const val DEFAULT_DECISION_FALLBACK_MODEL = "gemini-decision-1"
        const val DEFAULT_TRANSCRIBE_MODEL = "gemini-transcribe-1"
    }
}

data class VerdictRecord(
    val id: Long = 0L,
    val createdAtMillis: Long,
    val title: String,
    val language: String,
    val rawRamble: String,
    val structuredInput: String,
    val questions: List<DecisionQuestion>,
    val response: DecisionResponse,
    val mainVerdictHeadline: String,
    val mainConfidence: Double,
    val topProbability: Double,
    val isCloseCall: Boolean
)
