package com.aboba.browser

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class GroqClient(
    private val apiKey: String,
    private val model: String = "llama-3.1-8b-instant"
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    suspend fun ask(prompt: String, pageContext: String = ""): String = withContext(Dispatchers.IO) {
        if (apiKey.isBlank() || apiKey == "ВСТАВЬ_СЮДА_СВОЙ_GROQ_API_КЛЮЧ") {
            return@withContext "Ошибка: не указан Groq API ключ. Открой MainActivity.kt и вставь ключ в поле GROQ_API_KEY."
        }

        val system = "Ты встроенный ИИ-помощник в мобильном браузере abobaBrowser. " +
                "Отвечай кратко, по делу, на русском языке, если пользователь не просит иначе. " +
                "Если дан контекст страницы, используй его."

        val userContent = if (pageContext.isNotBlank()) {
            "Контекст страницы (фрагмент):\n$pageContext\n\nВопрос пользователя: $prompt"
        } else {
            prompt
        }

        val messages = JSONArray().apply {
            put(JSONObject().put("role", "system").put("content", system))
            put(JSONObject().put("role", "user").put("content", userContent))
        }

        val bodyJson = JSONObject().apply {
            put("model", model)
            put("messages", messages)
            put("temperature", 0.4)
            put("max_tokens", 700)
        }

        val request = Request.Builder()
            .url("https://api.groq.com/openai/v1/chat/completions")
            .addHeader("Authorization", "Bearer $apiKey")
            .addHeader("Content-Type", "application/json")
            .post(bodyJson.toString().toRequestBody(jsonMedia))
            .build()

        try {
            client.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext "Ошибка Groq API (${response.code}): ${raw.take(500)}"
                }
                val json = JSONObject(raw)
                val choices = json.optJSONArray("choices")
                val content = choices
                    ?.optJSONObject(0)
                    ?.optJSONObject("message")
                    ?.optString("content")
                    ?.trim()
                if (content.isNullOrEmpty()) {
                    "Пустой ответ от модели. Сырой ответ: ${raw.take(300)}"
                } else {
                    content
                }
            }
        } catch (e: Exception) {
            "Ошибка сети/запроса: ${e.message}"
        }
    }
}
