package com.beluuwuleo.itemappraiser.data

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.concurrent.TimeUnit

class OpenRouterClient {
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .callTimeout(120, TimeUnit.SECONDS)
        .build()

    suspend fun testConnection(apiKey: String, model: String) {
        request(
            apiKey = apiKey,
            model = model,
            messages = JSONArray().put(
                JSONObject()
                    .put("role", "user")
                    .put("content", "Reply with OK only."),
            ),
            maxTokens = 10,
        )
    }

    suspend fun appraise(
        apiKey: String,
        model: String,
        resolver: ContentResolver,
        front: Uri,
        back: Uri,
        contextNotes: String,
    ): String = withContext(Dispatchers.IO) {
        val frontDataUrl = encodeImage(resolver, front)
        val backDataUrl = encodeImage(resolver, back)
        val itemPrompt = buildString {
            append(
                "Assess the item shown in the two attached photos. The first is the front " +
                    "and the second is the back. Be candid about uncertainty and do not " +
                    "claim authenticity from photos alone. Give a practical resale estimate, " +
                    "not an insurance or replacement value. Format your response with these " +
                    "sections: Identified Item Name; Condition Assessment; Estimated Resale " +
                    "Value Range (USD, and local currency only if the user specifies one); " +
                    "Key Value Factors; Listing Tips. Mention visible flaws separately for " +
                    "the front and back and state when details cannot be confirmed."
            )
            if (contextNotes.isNotBlank()) {
                append("\n\nAdditional details from the owner: ")
                append(contextNotes.trim())
            }
        }
        val userContent = JSONArray()
            .put(JSONObject().put("type", "text").put("text", itemPrompt))
            .put(imageContent(frontDataUrl))
            .put(imageContent(backDataUrl))

        request(
            apiKey = apiKey,
            model = model,
            messages = JSONArray().put(
                JSONObject()
                    .put("role", "user")
                    .put("content", userContent),
            ),
            maxTokens = 1200,
        )
    }

    private suspend fun request(
        apiKey: String,
        model: String,
        messages: JSONArray,
        maxTokens: Int,
    ): String = withContext(Dispatchers.IO) {
        val payload = JSONObject()
            .put("model", model)
            .put("messages", messages)
            .put("max_tokens", maxTokens)
        val request = Request.Builder()
            .url("https://openrouter.ai/api/v1/chat/completions")
            .header("Authorization", "Bearer $apiKey")
            .header("Content-Type", "application/json")
            .header("HTTP-Referer", "https://github.com/beluuwuleo1/local-ai-item-appraiser")
            .header("X-Title", "Local AI Item Appraiser")
            .post(payload.toString().toRequestBody("application/json".toMediaType()))
            .build()

        httpClient.newCall(request).execute().use { response ->
            val responseText = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val detail = runCatching {
                    JSONObject(responseText)
                        .optJSONObject("error")
                        ?.optString("message")
                        .orEmpty()
                }.getOrDefault("")
                val fallback = when (response.code) {
                    401 -> "The API key was rejected. Check your OpenRouter key."
                    402 -> "OpenRouter reports insufficient credits for this request."
                    404 -> "The selected model was not found or is unavailable."
                    429 -> "OpenRouter rate limit reached. Try again shortly."
                    else -> "OpenRouter returned HTTP ${response.code}."
                }
                throw IOException(detail.ifBlank { fallback })
            }

            val body = JSONObject(responseText)
            val message = body.optJSONArray("choices")
                ?.optJSONObject(0)
                ?.optJSONObject("message")
                ?: throw IOException("OpenRouter returned a response without a message.")
            val content = extractContent(message.opt("content"))
            if (content.isBlank()) {
                throw IOException("The selected model returned an empty response.")
            }
            content
        }
    }

    private fun extractContent(content: Any?): String = when (content) {
        is String -> content
        is JSONArray -> buildString {
            for (index in 0 until content.length()) {
                val part = content.optJSONObject(index)
                if (part?.optString("type") == "text") {
                    append(part.optString("text"))
                }
            }
        }
        else -> ""
    }

    private fun imageContent(dataUrl: String): JSONObject = JSONObject()
        .put("type", "image_url")
        .put("image_url", JSONObject().put("url", dataUrl))

    private fun encodeImage(resolver: ContentResolver, uri: Uri): String {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            ?: throw IOException("Could not read one of the selected photos.")
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            throw IOException("One of the selected photos could not be decoded.")
        }

        val sampleSize = calculateSampleSize(bounds.outWidth, bounds.outHeight, MAX_IMAGE_SIDE)
        val bitmap = resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(
                stream,
                null,
                BitmapFactory.Options().apply { inSampleSize = sampleSize },
            )
        } ?: throw IOException("Could not read one of the selected photos.")

        return try {
            val bytes = ByteArrayOutputStream().use { output ->
                if (!bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, output)) {
                    throw IOException("A selected photo could not be compressed.")
                }
                output.toByteArray()
            }
            "data:image/jpeg;base64," +
                Base64.encodeToString(bytes, Base64.NO_WRAP)
        } finally {
            bitmap.recycle()
        }
    }

    private fun calculateSampleSize(width: Int, height: Int, maxSide: Int): Int {
        var sampleSize = 1
        while (width / sampleSize > maxSide || height / sampleSize > maxSide) {
            sampleSize *= 2
        }
        return sampleSize
    }

    private companion object {
        const val MAX_IMAGE_SIDE = 1280
        const val JPEG_QUALITY = 82
    }
}
