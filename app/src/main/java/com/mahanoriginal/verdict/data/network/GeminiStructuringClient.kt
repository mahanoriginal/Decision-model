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
        var correction: String? = null
        var compressionJson: String? = null
        var lastReason = "unknown"
        // Primary model: up to 3 attempts. Then fallback model: 1 attempt.
        val modelsToTry = listOf(modelId, modelId, modelId, "gemini-3.5-flash-lite")
        for ((index, currentModel) in modelsToTry.withIndex()) {
            val prompt = if (compressionJson != null) {
                StructuringPrompt.buildCompressionPrompt(compressionJson!!)
            } else {
                StructuringPrompt.buildPrompt(
                    ramble = ramble,
                    forcedType = forcedType,
                    countPreference = countPreference,
                    retryCorrection = correction
                )
            }
            onStageChange(1)
            val rawText = try {
                executeGenerateContent(apiKey, currentModel, prompt)
            } catch (e: VerdictApiException.InvalidPayload) {
                lastReason = e.message ?: "malformed JSON"
                correction = "Your previous reply was not valid JSON. Reply with ONLY the JSON object, no markdown, no explanation."
                compressionJson = null
                continue
            }
            onStageChange(2)
            when (val check = StructuringValidator.validateAndRepair(rawText, ramble, forcedType)) {
                is ValidationOutcome.Valid -> {
                    onStageChange(3)
                    val flags = if (compressionJson != null) check.flags.copy(compressedInput = true) else check.flags
                    return@withContext StructuringResult(check.payload, flags)
                }
                is ValidationOutcome.NeedsRetry -> {
                    lastReason = check.reason
                    if (check.requiresCompression && check.rawPayloadJson != null) {
                        compressionJson = check.rawPayloadJson
                        correction = null
                    } else {
                        correction = check.reason
                        compressionJson = null
                    }
                }
            }
        }
        throw VerdictApiException.InvalidPayload(
            "Could not produce valid structured questions after 3 attempts + fallback: $lastReason"
        )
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
                if (!modelId.startsWith("gemma")) {
                    put("responseSchema", StructuringPrompt.buildResponseSchema())
                }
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
