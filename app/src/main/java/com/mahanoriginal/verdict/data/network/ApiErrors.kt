package com.mahanoriginal.verdict.data.network

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

sealed class VerdictApiException(message: String, cause: Throwable? = null) : Exception(message, cause) {
    class Offline(message: String = "No internet connection") : VerdictApiException(message)
    class InvalidApiKey(val httpCode: Int, message: String) : VerdictApiException(message)
    class SafetyBlocked(val errorCode: String, message: String) : VerdictApiException(message)
    class ModelUnavailable(val modelName: String, message: String) : VerdictApiException(message)
    class QuotaExceeded(val modelName: String, message: String) : VerdictApiException(message)
    class InvalidPayload(message: String) : VerdictApiException(message)
    class ServerError(val httpCode: Int, message: String) : VerdictApiException(message)
}

object ApiErrorParser {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    fun parseHttpError(httpCode: Int, responseBody: String, modelName: String): VerdictApiException {
        var apiCode = ""
        var apiMessage = ""
        try {
            val root = json.parseToJsonElement(responseBody).jsonObject
            val errObj = root["error"]?.jsonObject
            apiCode = errObj?.get("status")?.jsonPrimitive?.contentOrNull
                ?: errObj?.get("code")?.jsonPrimitive?.contentOrNull
                ?: ""
            apiMessage = errObj?.get("message")?.jsonPrimitive?.contentOrNull ?: ""
        } catch (_: Exception) {
            apiMessage = responseBody.take(220)
        }

        val combined = "$apiCode $apiMessage".lowercase()
        return when (httpCode) {
            401, 403 -> VerdictApiException.InvalidApiKey(
                httpCode = httpCode,
                message = apiMessage.ifBlank { "API key rejected ($httpCode). Verify your Google AI Studio key." }
            )
            404 -> VerdictApiException.ModelUnavailable(
                modelName = modelName,
                message = apiMessage.ifBlank { "Model '$modelName' is not available for this project." }
            )
            429 -> VerdictApiException.QuotaExceeded(
                modelName = modelName,
                message = apiMessage.ifBlank { "Daily or rate quota reached for $modelName." }
            )
            400 -> {
                if (combined.contains("safety") || combined.contains("prohibited") || combined.contains("blocked")) {
                    VerdictApiException.SafetyBlocked(
                        errorCode = apiCode.ifBlank { "safety" },
                        message = apiMessage.ifBlank { "Request blocked by API safety policy." }
                    )
                } else {
                    VerdictApiException.InvalidPayload(
                        apiMessage.ifBlank { "Bad request ($httpCode). Review your input or questions." }
                    )
                }
            }
            else -> VerdictApiException.ServerError(
                httpCode = httpCode,
                message = apiMessage.ifBlank { "Request failed with HTTP $httpCode." }
            )
        }
    }
}
