package com.mahanoriginal.verdict.data.network

import com.mahanoriginal.verdict.domain.AppSettings
import com.mahanoriginal.verdict.domain.DecisionQuestion
import com.mahanoriginal.verdict.domain.QuestionCriteria
import com.mahanoriginal.verdict.domain.QuestionRole
import com.mahanoriginal.verdict.domain.QuestionType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException

data class ModelPingResult(
    val modelName: String,
    val ok: Boolean,
    val detail: String
)

data class ConnectionTestReport(
    val structuringResult: ModelPingResult,
    val decisionResult: ModelPingResult
) {
    val allOk: Boolean get() = structuringResult.ok && decisionResult.ok
}

class ConnectionTester(
    private val httpClient: OkHttpClient,
    private val decisionsClient: GeminiDecisionsClient
) {
    private val mediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun testBothModels(apiKey: String, settings: AppSettings): ConnectionTestReport =
        withContext(Dispatchers.IO) {
            val structRes = pingStructuringModel(apiKey.trim(), settings.structuringModel)
            val decisionRes = pingDecisionModel(apiKey.trim(), settings.decisionPrimaryModel, settings.decisionFallbackModel)
            ConnectionTestReport(structRes, decisionRes)
        }

    private fun pingStructuringModel(apiKey: String, modelId: String): ModelPingResult {
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$modelId:generateContent"
        val body = buildJsonObject {
            put("contents", buildJsonArray {
                add(buildJsonObject {
                    put("role", "user")
                    put("parts", buildJsonArray {
                        add(buildJsonObject { put("text", "Reply with OK.") })
                    })
                })
            })
            put("generationConfig", buildJsonObject { put("maxOutputTokens", 4) })
        }
        val req = Request.Builder()
            .url(url)
            .addHeader("x-goog-api-key", apiKey)
            .addHeader("Content-Type", "application/json")
            .post(body.toString().toRequestBody(mediaType))
            .build()

        return try {
            httpClient.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    ModelPingResult(modelId, true, "Connected")
                } else {
                    val err = ApiErrorParser.parseHttpError(resp.code, resp.body?.string().orEmpty(), modelId)
                    ModelPingResult(modelId, false, err.message ?: "HTTP ${resp.code}")
                }
            }
        } catch (_: IOException) {
            ModelPingResult(modelId, false, "Network unavailable")
        }
    }

    private suspend fun pingDecisionModel(
        apiKey: String,
        primary: String,
        fallback: String
    ): ModelPingResult {
        val probeQuestion = listOf(
            DecisionQuestion(
                key = "ping_check",
                role = QuestionRole.MAIN,
                type = QuestionType.NOUL,
                instructions = "Does this short test input state that the sky is clear?",
                criteria = QuestionCriteria(
                    trueDescription = "The input says the sky is clear",
                    falseDescription = "The input does not say the sky is clear"
                )
            )
        )
        return try {
            val resp = decisionsClient.evaluateDecisions(
                apiKey = apiKey,
                primaryModel = primary,
                fallbackModel = fallback,
                input = "The sky is clear today.",
                questions = probeQuestion
            )
            val detail = if (resp.usedFallbackModel) "Connected via fallback (${resp.modelUsed})" else "Connected (${resp.modelUsed})"
            ModelPingResult(resp.modelUsed, true, detail)
        } catch (e: Exception) {
            ModelPingResult(primary, false, e.message ?: "Connection failed")
        }
    }
}
