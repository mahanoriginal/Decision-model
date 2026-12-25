package com.mahanoriginal.verdict.data.network

import com.mahanoriginal.verdict.domain.DecisionAnswer
import com.mahanoriginal.verdict.domain.DecisionQuestion
import com.mahanoriginal.verdict.domain.DecisionResponse
import com.mahanoriginal.verdict.domain.DecisionUsage
import com.mahanoriginal.verdict.domain.QuestionType
import com.mahanoriginal.verdict.domain.StructuringValidator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException

class GeminiDecisionsClient(private val httpClient: OkHttpClient) {
    private val mediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun evaluateDecisions(
        apiKey: String,
        primaryModel: String,
        fallbackModel: String,
        input: String,
        questions: List<DecisionQuestion>
    ): DecisionResponse = withContext(Dispatchers.IO) {
        try {
            executeSingle(apiKey, primaryModel, input, questions, usedFallback = false)
        } catch (e: VerdictApiException.ModelUnavailable) {
            if (fallbackModel.isNotBlank() && fallbackModel != primaryModel) {
                executeSingle(apiKey, fallbackModel, input, questions, usedFallback = true)
            } else {
                throw e
            }
        }
    }

    private fun executeSingle(
        apiKey: String,
        modelId: String,
        input: String,
        questions: List<DecisionQuestion>,
        usedFallback: Boolean
    ): DecisionResponse {
        val requestJson = StructuringValidator.buildDecisionsRequestJson(
            modelId = modelId,
            input = input,
            questions = questions
        )
        val request = Request.Builder()
            .url(DECISIONS_ENDPOINT)
            .addHeader("x-goog-api-key", apiKey)
            .addHeader("Content-Type", "application/json")
            .post(requestJson.toString().toRequestBody(mediaType))
            .build()

        val response = try {
            httpClient.newCall(request).execute()
        } catch (e: IOException) {
            throw VerdictApiException.Offline("Network error contacting Decisions API: ${e.message}")
        }

        response.use { resp ->
            val rawBody = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw ApiErrorParser.parseHttpError(resp.code, rawBody, modelId)
            }
            return DecisionsJsonParser.parse(rawBody, modelId, usedFallback, questions)
        }
    }

    companion object {
        const val DECISIONS_ENDPOINT = "https://generativelanguage.googleapis.com/v1beta/decisions"
    }
}

object DecisionsJsonParser {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    fun parse(
        rawJson: String,
        modelUsed: String,
        usedFallback: Boolean,
        questions: List<DecisionQuestion> = emptyList()
    ): DecisionResponse {
        val root: JsonObject = try {
            json.parseToJsonElement(rawJson).jsonObject
        } catch (_: Exception) {
            throw VerdictApiException.InvalidPayload("Decisions API returned unreadable JSON.")
        }

        val questionMap = questions.associateBy { it.key }
        val answersObj = try {
            root["answers"]?.jsonObject
        } catch (_: Exception) {
            null
        } ?: JsonObject(emptyMap())

        val parsedAnswers = linkedMapOf<String, DecisionAnswer>()
        for ((key, valueEl) in answersObj) {
            val ansObj = try {
                valueEl.jsonObject
            } catch (_: Exception) {
                continue
            }

            val inferredType = QuestionType.fromApi(ansObj["type"]?.jsonPrimitive?.contentOrNull)
                ?: questionMap[key]?.type
                ?: when {
                    ansObj["choice"] != null -> QuestionType.CHOICE
                    ansObj["score"] != null -> QuestionType.SCORE
                    else -> QuestionType.NOUL
                }

            val choice = ansObj["choice"]?.jsonPrimitive?.contentOrNull
            val noul = ansObj["noul"]?.jsonPrimitive?.doubleOrNull
            val score = ansObj["score"]?.jsonPrimitive?.doubleOrNull
            val confidence = ansObj["confidence"]?.jsonPrimitive?.doubleOrNull?.coerceIn(0.0, 1.0)
                ?: when (inferredType) {
                    QuestionType.NOUL -> noul?.let { maxOf(it, 1.0 - it) } ?: 0.5
                    else -> 0.5
                }

            val probabilities = linkedMapOf<String, Double>()
            try {
                ansObj["probabilities"]?.jsonObject?.forEach { (k, v) ->
                    v.jsonPrimitive.doubleOrNull?.let { d -> probabilities[k] = d.coerceIn(0.0, 1.0) }
                }
            } catch (_: Exception) {}

            val legend = linkedMapOf<String, String>()
            try {
                ansObj["legend"]?.jsonObject?.forEach { (k, v) ->
                    v.jsonPrimitive.contentOrNull?.let { s -> legend[k] = s }
                }
            } catch (_: Exception) {}

            parsedAnswers[key] = DecisionAnswer(
                type = inferredType,
                choice = choice,
                noul = noul?.coerceIn(0.0, 1.0),
                score = score,
                probabilities = probabilities,
                legend = legend,
                confidence = confidence
            )
        }

        val usageObj = try { root["usage"]?.jsonObject } catch (_: Exception) { null }
        val usage = DecisionUsage(
            totalInputTokens = usageObj?.get("total_input_tokens")?.jsonPrimitive?.intOrNull ?: 0,
            totalOutputTokens = usageObj?.get("total_output_tokens")?.jsonPrimitive?.intOrNull ?: 0,
            totalTokens = usageObj?.get("total_tokens")?.jsonPrimitive?.intOrNull ?: 0
        )

        return DecisionResponse(
            answers = parsedAnswers,
            usage = usage,
            modelUsed = modelUsed,
            usedFallbackModel = usedFallback
        )
    }
}
