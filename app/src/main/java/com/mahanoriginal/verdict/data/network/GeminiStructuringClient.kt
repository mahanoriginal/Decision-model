package com.mahanoriginal.verdict.data.network

import com.mahanoriginal.verdict.domain.ForcedQuestionType
import com.mahanoriginal.verdict.domain.QuestionCountPreference
import com.mahanoriginal.verdict.domain.RepairFlags
import com.mahanoriginal.verdict.domain.StructuredPayload
import com.mahanoriginal.verdict.domain.StructuringPrompt
import com.mahanoriginal.verdict.domain.StructuringValidator
import com.mahanoriginal.verdict.domain.ValidationOutcome
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException

data class StructuringResult(
    val payload: StructuredPayload,
    val repairFlags: RepairFlags
)

class GeminiStructuringClient(private val httpClient: OkHttpClient) {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val mediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun structureRamble(
        apiKey: String,
        modelId: String,
        ramble: String,
        forcedType: ForcedQuestionType,
        countPreference: QuestionCountPreference,
        onStageChange: (Int) -> Unit = {}
    ): StructuringResult = withContext(Dispatchers.IO) {
        onStageChange(0)
        val firstPrompt = StructuringPrompt.buildPrompt(
            ramble = ramble,
            forcedType = forcedType,
            countPreference = countPreference
        )
        onStageChange(1)
        val firstRawText = executeGenerateContent(apiKey, modelId, firstPrompt)
        onStageChange(2)

        when (val firstCheck = StructuringValidator.validateAndRepair(firstRawText, ramble, forcedType)) {
            is ValidationOutcome.Valid -> {
                onStageChange(3)
                StructuringResult(firstCheck.payload, firstCheck.flags)
            }
            is ValidationOutcome.NeedsRetry -> {
                val retryPrompt = if (firstCheck.requiresCompression && firstCheck.rawPayloadJson != null) {
                    StructuringPrompt.buildCompressionPrompt(firstCheck.rawPayloadJson)
                } else {
                    StructuringPrompt.buildPrompt(
                        ramble = ramble,
                        forcedType = forcedType,
                        countPreference = countPreference,
                        retryCorrection = firstCheck.reason
                    )
                }
                val secondRawText = executeGenerateContent(apiKey, modelId, retryPrompt)
                onStageChange(3)
                when (val secondCheck = StructuringValidator.validateAndRepair(secondRawText, ramble, forcedType)) {
                    is ValidationOutcome.Valid -> {
                        val flags = if (firstCheck.requiresCompression) {
                            secondCheck.flags.copy(compressedInput = true)
                        } else secondCheck.flags
                        StructuringResult(secondCheck.payload, flags)
                    }
                    is ValidationOutcome.NeedsRetry -> {
                        throw VerdictApiException.InvalidPayload(
                            "Could not produce valid structured questions after retry: ${secondCheck.reason}"
                        )
                    }
                }
            }
        }
    }

    private fun executeGenerateContent(apiKey: String, modelId: String, promptText: String): String {
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$modelId:generateContent"
        val bodyObj: JsonObject = buildJsonObject {
            put("contents", buildJsonArray {
                add(buildJsonObject {
                    put("role", "user")
                    put("parts", buildJsonArray {
                        add(buildJsonObject { put("text", promptText) })
                    })
                })
            })
            put("generationConfig", buildJsonObject {
                put("temperature", 0.2)
                put("responseMimeType", "application/json")
                put("responseSchema", StructuringPrompt.buildResponseSchema())
            })
        }

        val request = Request.Builder()
            .url(url)
            .addHeader("x-goog-api-key", apiKey)
            .addHeader("Content-Type", "application/json")
            .post(bodyObj.toString().toRequestBody(mediaType))
            .build()

        val response = try {
            httpClient.newCall(request).execute()
        } catch (e: IOException) {
            throw VerdictApiException.Offline("Network error contacting structuring model: ${e.message}")
        }

        response.use { resp ->
            val rawBody = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw ApiErrorParser.parseHttpError(resp.code, rawBody, modelId)
            }
            return extractCandidateText(rawBody)
        }
    }

    private fun extractCandidateText(rawResponse: String): String {
        val root = try {
            json.parseToJsonElement(rawResponse).jsonObject
        } catch (_: Exception) {
            throw VerdictApiException.InvalidPayload("Malformed JSON from structuring model.")
        }

        val blockReason = root["promptFeedback"]?.jsonObject?.get("blockReason")?.jsonPrimitive?.contentOrNull
        if (!blockReason.isNullOrBlank()) {
            throw VerdictApiException.SafetyBlocked(blockReason, "Content was blocked ($blockReason).")
        }

        val candidates = root["candidates"]?.jsonArray
            ?: throw VerdictApiException.InvalidPayload("Structuring model returned no candidates.")
        val first = candidates.firstOrNull()?.jsonObject
            ?: throw VerdictApiException.InvalidPayload("Empty candidates list.")

        val finishReason = first["finishReason"]?.jsonPrimitive?.contentOrNull
        if (finishReason == "SAFETY" || finishReason == "PROHIBITED_CONTENT") {
            throw VerdictApiException.SafetyBlocked(finishReason, "Response blocked by safety policy ($finishReason).")
        }

        val parts = first["content"]?.jsonObject?.get("parts")?.jsonArray
            ?: throw VerdictApiException.InvalidPayload("Candidate had no content parts.")
        val text = parts.mapNotNull { it.jsonObject["text"]?.jsonPrimitive?.contentOrNull }.joinToString("")
        if (text.isBlank()) {
            throw VerdictApiException.InvalidPayload("Structuring model returned empty text.")
        }
        return text
    }
}
