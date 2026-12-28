package com.asad.jarvis.agents

import com.asad.jarvis.data.security.SecurityManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Free-first optional OpenAI-compatible HTTP client (works with local Ollama, LM Studio,
 * Groq/OpenRouter free tiers, or any user-configured HTTPS endpoint).
 * If no endpoint is configured, returns null so JARVIS stays 100% functional offline.
 */
class OptionalAiClient(private val security: SecurityManager) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .build()

    suspend fun chat(systemPrompt: String, userPrompt: String): String? = withContext(Dispatchers.IO) {
        val endpoint = security.aiEndpointUrl
        if (endpoint.isBlank()) return@withContext null
        if (!endpoint.startsWith("https://") && !endpoint.startsWith("http://127.0.0.1")) {
            return@withContext null
        }

        val payload = JSONObject().apply {
            put("model", security.aiModelName.ifBlank { "llama3" })
            put("temperature", 0.3)
            put("messages", JSONArray().apply {
                put(JSONObject().put("role", "system").put("content", systemPrompt))
                put(JSONObject().put("role", "user").put("content", userPrompt))
            })
        }

        val builder = Request.Builder()
            .url(endpoint)
            .post(payload.toString().toRequestBody("application/json".toMediaType()))

        val apiKey = security.aiApiKey
        if (apiKey.isNotBlank()) {
            builder.header("Authorization", "Bearer $apiKey")
        }

        try {
            client.newCall(builder.build()).execute().use { response ->
                if (!response.isSuccessful) return@withContext null
                val body = response.body?.string() ?: return@withContext null
                val json = JSONObject(body)
                json.optJSONArray("choices")
                    ?.optJSONObject(0)
                    ?.optJSONObject("message")
                    ?.optString("content")
                    ?.takeIf { it.isNotBlank() }
            }
        } catch (_: Exception) {
            null
        }
    }
}
