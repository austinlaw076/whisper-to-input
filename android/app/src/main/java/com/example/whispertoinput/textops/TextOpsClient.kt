package com.example.whispertoinput.textops

import com.example.whispertoinput.data.TextOpsProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class TextOpsClient {
    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    suspend fun editText(
        profile: TextOpsProfile,
        targetText: String,
        command: String
    ): String = withContext(Dispatchers.IO) {
        if (profile.endpoint.isBlank()) throw Exception("TextOps endpoint is not configured.")
        if (profile.apiKey.isBlank()) throw Exception("TextOps API key is not configured.")

        val userMessage = "Text to edit:\n$targetText\n\nEditing command: $command"

        val bodyJson = JSONObject().apply {
            put("model", profile.model)
            put("messages", JSONArray().apply {
                put(JSONObject().apply {
                    put("role", "system")
                    put("content", profile.systemPrompt)
                })
                put(JSONObject().apply {
                    put("role", "user")
                    put("content", userMessage)
                })
            })
            put("max_tokens", 2000)
            put("temperature", 0.3)
        }.toString()

        val request = Request.Builder()
            .url(profile.endpoint)
            .addHeader("Authorization", "Bearer ${profile.apiKey}")
            .post(bodyJson.toRequestBody("application/json".toMediaType()))
            .build()

        val response = client.newCall(request).execute()
        if (!response.isSuccessful) {
            val body = response.body?.string() ?: ""
            throw Exception("TextOps error ${response.code}: $body")
        }

        val responseBody = response.body?.string() ?: throw Exception("Empty TextOps response")
        JSONObject(responseBody)
            .getJSONArray("choices")
            .getJSONObject(0)
            .getJSONObject("message")
            .getString("content")
            .trim()
    }
}
