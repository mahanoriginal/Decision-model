package com.mahanoriginal.verdict.data.network

import android.util.Base64
import com.mahanoriginal.verdict.domain.TranscribeEndpointMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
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
import java.io.File
import java.io.IOException

class GeminiTranscribeClient(private val httpClient: OkHttpClient) {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun transcribeAudioFile(
        apiKey: String,
        modelId: String,
        endpointMode: TranscribeEndpointMode,
        audioFile: File,
        mimeType: String,
        preferredLanguageHint: String? = null
    ): String = withContext(Dispatchers.IO) {
        if (!audioFile.exists() || audioFile.length() == 0L) {
            throw VerdictApiException.InvalidPayload("Recorded audio is empty.")
        }

        val isLargeFile = audioFile.length() > INLINE_LIMIT_BYTES
        val uploadedFileUri: String? = if (isLargeFile) uploadToFilesApi(apiKey, audioFile, mimeType) else null
        val base64Audio: String? = if (!isLargeFile) Base64.encodeToString(audioFile.readBytes(), Base64.NO_WRAP) else null

        if (endpointMode == TranscribeEndpointMode.GENERATE_CONTENT_ONLY) {
            return@withContext transcribeViaGenerateContent(
                apiKey, modelId, mimeType, base64Audio, uploadedFileUri, preferredLanguageHint
            )
        }

        try {
            transcribeViaInteractions(apiKey, modelId, mimeType, base64Audio, uploadedFileUri)
        } catch (e: VerdictApiException) {
            when (e) {
                is VerdictApiException.InvalidApiKey,
                is VerdictApiException.QuotaExceeded,
                is VerdictApiException.Offline,
                is VerdictApiException.SafetyBlocked -> throw e
                else -> transcribeViaGenerateContent(
                    apiKey, modelId, mimeType, base64Audio, uploadedFileUri, preferredLanguageHint
                )
            }
        }
    }

    private fun transcribeViaInteractions(
        apiKey: String,
        modelId: String,
        mimeType: String,
        base64Data: String?,
        fileUri: String?
    ): String {
        val audioInput = buildJsonObject {
            put("type", "audio")
            put("mime_type", mimeType)
            if (fileUri != null) put("uri", fileUri)
            else if (base64Data != null) put("data", base64Data)
        }
        val body = buildJsonObject {
            put("model", modelId)
            put("input", buildJsonArray { add(audioInput) })
        }

        val request = Request.Builder()
            .url(INTERACTIONS_ENDPOINT)
            .addHeader("x-goog-api-key", apiKey)
            .addHeader("Content-Type", "application/json")
            .post(body.toString().toRequestBody(jsonMediaType))
            .build()

        val response = try {
            httpClient.newCall(request).execute()
        } catch (e: IOException) {
            throw VerdictApiException.Offline("Network error contacting Gemini Transcribe: ${e.message}")
        }

        response.use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) throw ApiErrorParser.parseHttpError(resp.code, raw, modelId)
            val transcript = extractTranscriptFromInteractions(raw)
            if (transcript.isBlank()) throw VerdictApiException.InvalidPayload("Interactions response did not contain transcript text.")
            return transcript.trim()
        }
    }

    private fun transcribeViaGenerateContent(
        apiKey: String,
        modelId: String,
        mimeType: String,
        base64Data: String?,
        fileUri: String?,
        languageHint: String?
    ): String {
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$modelId:generateContent"
        val instruction = buildString {
            append("Transcribe this audio verbatim. Preserve original languages including Persian and English code-switching without translating, summarizing, or adding commentary.")
            if (!languageHint.isNullOrBlank()) append(" Likely language: $languageHint.")
        }

        val mediaPart = if (fileUri != null) {
            buildJsonObject {
                put("fileData", buildJsonObject {
                    put("mimeType", mimeType)
                    put("fileUri", fileUri)
                })
            }
        } else {
            buildJsonObject {
                put("inlineData", buildJsonObject {
                    put("mimeType", mimeType)
                    put("data", base64Data.orEmpty())
                })
            }
        }

        val body = buildJsonObject {
            put("contents", buildJsonArray {
                add(buildJsonObject {
                    put("role", "user")
                    put("parts", buildJsonArray {
                        add(mediaPart)
                        add(buildJsonObject { put("text", instruction) })
                    })
                })
            })
            put("generationConfig", buildJsonObject { put("temperature", 0.0) })
        }

        val request = Request.Builder()
            .url(url)
            .addHeader("x-goog-api-key", apiKey)
            .addHeader("Content-Type", "application/json")
            .post(body.toString().toRequestBody(jsonMediaType))
            .build()

        val response = try {
            httpClient.newCall(request).execute()
        } catch (e: IOException) {
            throw VerdictApiException.Offline("Network error contacting transcribe model: ${e.message}")
        }

        response.use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) throw ApiErrorParser.parseHttpError(resp.code, raw, modelId)
            val root = try { json.parseToJsonElement(raw).jsonObject } catch (_: Exception) {
                throw VerdictApiException.InvalidPayload("Invalid transcribe response JSON.")
            }
            val parts = root["candidates"]?.jsonArray?.firstOrNull()?.jsonObject
                ?.get("content")?.jsonObject?.get("parts")?.jsonArray
                ?: throw VerdictApiException.InvalidPayload("No transcript returned.")
            val text = parts.mapNotNull { it.jsonObject["text"]?.jsonPrimitive?.contentOrNull }.joinToString(" ").trim()
            if (text.isBlank()) throw VerdictApiException.InvalidPayload("Empty transcript returned.")
            return text
        }
    }

    private fun uploadToFilesApi(apiKey: String, file: File, mimeType: String): String {
        val bytes = file.readBytes()
        val metadata = buildJsonObject {
            put("file", buildJsonObject { put("display_name", file.name) })
        }
        val startReq = Request.Builder()
            .url(FILES_UPLOAD_ENDPOINT)
            .addHeader("x-goog-api-key", apiKey)
            .addHeader("X-Goog-Upload-Protocol", "resumable")
            .addHeader("X-Goog-Upload-Command", "start")
            .addHeader("X-Goog-Upload-Header-Content-Length", bytes.size.toString())
            .addHeader("X-Goog-Upload-Header-Content-Type", mimeType)
            .addHeader("Content-Type", "application/json")
            .post(metadata.toString().toRequestBody(jsonMediaType))
            .build()

        val uploadUrl = try {
            httpClient.newCall(startReq).execute().use { resp ->
                if (!resp.isSuccessful) throw ApiErrorParser.parseHttpError(resp.code, resp.body?.string().orEmpty(), "files-api")
                resp.header("X-Goog-Upload-URL") ?: throw VerdictApiException.InvalidPayload("Files API did not return upload URL.")
            }
        } catch (e: IOException) {
            throw VerdictApiException.Offline("Network error starting audio upload: ${e.message}")
        }

        val uploadReq = Request.Builder()
            .url(uploadUrl)
            .addHeader("Content-Length", bytes.size.toString())
            .addHeader("X-Goog-Upload-Offset", "0")
            .addHeader("X-Goog-Upload-Command", "upload, finalize")
            .post(bytes.toRequestBody(mimeType.toMediaType()))
            .build()

        return try {
            httpClient.newCall(uploadReq).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) throw ApiErrorParser.parseHttpError(resp.code, raw, "files-api")
                val root = json.parseToJsonElement(raw).jsonObject
                root["file"]?.jsonObject?.get("uri")?.jsonPrimitive?.contentOrNull
                    ?: root["uri"]?.jsonPrimitive?.contentOrNull
                    ?: throw VerdictApiException.InvalidPayload("Uploaded file URI missing in Files API response.")
            }
        } catch (e: IOException) {
            throw VerdictApiException.Offline("Network error uploading audio: ${e.message}")
        }
    }

    private fun extractTranscriptFromInteractions(raw: String): String {
        val root = try { json.parseToJsonElement(raw).jsonObject } catch (_: Exception) { return "" }
        root["transcript"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }?.let { return it }
        root["text"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }?.let { return it }

        val collected = mutableListOf<String>()
        fun collectText(el: JsonElement?) {
            when (el) {
                is JsonObject -> {
                    el["text"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }?.let { collected.add(it) }
                    el["transcript"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }?.let { collected.add(it) }
                    collectText(el["outputs"])
                    collectText(el["output"])
                    collectText(el["content"])
                    collectText(el["parts"])
                }
                is JsonArray -> el.forEach { collectText(it) }
                else -> Unit
            }
        }
        collectText(root["outputs"])
        if (collected.isEmpty()) collectText(root["output"])
        return collected.joinToString(" ").trim()
    }

    companion object {
        const val INTERACTIONS_ENDPOINT = "https://generativelanguage.googleapis.com/v1beta/interactions"
        const val FILES_UPLOAD_ENDPOINT = "https://generativelanguage.googleapis.com/upload/v1beta/files"
        private const val INLINE_LIMIT_BYTES = 6L * 1024L * 1024L
    }
}
