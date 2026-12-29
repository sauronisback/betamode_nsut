package com.betamode.app.safety

import android.util.Log
import com.betamode.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

enum class NotSureReason {
    MODEL_NOT_SURE,
    TIMEOUT,
    RATE_LIMIT,
    OFFLINE,
    BAD_RESPONSE,
    NO_API_KEY,
}

sealed class GeneralHelperChoice {
    data class Tap(val controlNumber: Int) : GeneralHelperChoice()
    data object Scroll : GeneralHelperChoice()
    data object Back : GeneralHelperChoice()
    data class NotSure(val reason: NotSureReason) : GeneralHelperChoice()
}

@Serializable
private data class ChoicePayload(
    val choice: String,
)

@Serializable
private data class GhMessage(
    val role: String,
    val content: String,
)

@Serializable
private data class GhChoice(
    val message: GhMessage,
)

@Serializable
private data class GhResponse(
    val choices: List<GhChoice> = emptyList(),
)

/**
 * Isolated Groq client for General Helper (beta) only.
 * Uses openai/gpt-oss-120b with reasoning_effort="low" and strict JSON schema output.
 * Never logs or exposes the API key or any family phone number.
 */
class GeneralHelperGroqClient {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(5000, TimeUnit.MILLISECONDS)
        .readTimeout(5000, TimeUnit.MILLISECONDS)
        .callTimeout(5500, TimeUnit.MILLISECONDS)
        .build()

    suspend fun decideNextStep(
        payload: GeneralHelperPayload,
        exactJsonPayload: String,
    ): GeneralHelperChoice = withContext(Dispatchers.IO) {
        val apiKey = BuildConfig.GROQ_API_KEY
        if (apiKey.isBlank()) return@withContext GeneralHelperChoice.NotSure(NotSureReason.NO_API_KEY)

        val allowedNumbers = payload.controls.map { it.n }.toSet()
        if (allowedNumbers.isEmpty()) {
            return@withContext GeneralHelperChoice.NotSure(NotSureReason.MODEL_NOT_SURE)
        }

        val allowedEnum = buildJsonArray {
            payload.controls.forEach { add(JsonPrimitive(it.n.toString())) }
            add(JsonPrimitive("SCROLL"))
            add(JsonPrimitive("BACK"))
            add(JsonPrimitive("NOT_SURE"))
        }

        val requestJson = buildJsonObject {
            put("model", MODEL_NAME)
            put("reasoning_effort", "low")
            put("temperature", 0)
            put("max_tokens", 240)
            put("response_format", buildJsonObject {
                put("type", "json_schema")
                put("json_schema", buildJsonObject {
                    put("name", "general_helper_choice")
                    put("strict", true)
                    put("schema", buildJsonObject {
                        put("type", "object")
                        put("properties", buildJsonObject {
                            put("choice", buildJsonObject {
                                put("type", "string")
                                put("enum", allowedEnum)
                            })
                        })
                        put("required", JsonArray(listOf(JsonPrimitive("choice"))))
                        put("additionalProperties", false)
                    })
                })
            })
            put("messages", buildJsonArray {
                add(buildJsonObject {
                    put("role", "system")
                    put(
                        "content",
                        "You help an Indian senior find ONE next button on an Android screen. " +
                            "Choose ONLY from the listed control numbers in `controls`, or SCROLL, BACK, or NOT_SURE. " +
                            "If the goal cannot be satisfied clearly from the listed controls, return NOT_SURE. Never guess.",
                    )
                })
                add(buildJsonObject {
                    put("role", "user")
                    put("content", exactJsonPayload)
                })
            })
        }

        val request = Request.Builder()
            .url("https://api.groq.com/openai/v1/chat/completions")
            .addHeader("Authorization", "Bearer $apiKey")
            .addHeader("Content-Type", "application/json")
            .post(requestJson.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()

        val startedNs = System.nanoTime()
        Log.d("BetaModeGeneral", "stage=groq_response status=REQUEST model=$MODEL_NAME app=${payload.app} controls=${payload.controls.size}")

        return@withContext suspendCancellableCoroutine<GeneralHelperChoice> { cont ->
            val call = client.newCall(request)
            cont.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    val elapsedMs = (System.nanoTime() - startedNs) / 1_000_000L
                    val cancelled = call.isCanceled() || e.message?.contains("cancel", ignoreCase = true) == true
                    val reason = when {
                        e is java.net.SocketTimeoutException || e.message?.contains("timeout", true) == true -> NotSureReason.TIMEOUT
                        e is java.net.UnknownHostException || e is java.net.ConnectException -> NotSureReason.OFFLINE
                        else -> NotSureReason.TIMEOUT
                    }
                    val logReason = if (cancelled) "CANCELLED" else reason.name
                    Log.w("BetaModeGeneral", "stage=groq_response status=FAILED reason=$logReason elapsedMs=${elapsedMs}ms")
                    if (cont.isActive) cont.resume(GeneralHelperChoice.NotSure(reason))
                }

                override fun onResponse(call: Call, response: Response) {
                    response.use {
                        val elapsedMs = (System.nanoTime() - startedNs) / 1_000_000L
                        val body = response.body?.string()
                        if (!response.isSuccessful) {
                            val reason = if (response.code == 429) NotSureReason.RATE_LIMIT else NotSureReason.BAD_RESPONSE
                            Log.w("BetaModeGeneral", "stage=groq_response status=HTTP_${response.code} reason=$reason elapsedMs=${elapsedMs}ms")
                            if (cont.isActive) cont.resume(GeneralHelperChoice.NotSure(reason))
                            return
                        }
                        val parsedChoice = runCatching {
                            val resp = json.decodeFromString<GhResponse>(body.orEmpty())
                            val content = resp.choices.firstOrNull()?.message?.content ?: return@runCatching null
                            json.decodeFromString<ChoicePayload>(content).choice
                        }.getOrNull()
                        val validated = validateChoice(parsedChoice, allowedNumbers)
                        Log.d("BetaModeGeneral", "stage=groq_response status=OK elapsedMs=${elapsedMs}ms choice=$validated")
                        if (cont.isActive) cont.resume(validated)
                    }
                }
            })
        }
    }

    companion object {
        const val MODEL_NAME = "openai/gpt-oss-120b"

        fun validateChoice(raw: String?, allowedNumbers: Set<Int>): GeneralHelperChoice {
            val clean = raw?.trim()?.uppercase()
            if (clean.isNullOrEmpty()) return GeneralHelperChoice.NotSure(NotSureReason.BAD_RESPONSE)
            return when (clean) {
                "SCROLL" -> GeneralHelperChoice.Scroll
                "BACK" -> GeneralHelperChoice.Back
                "NOT_SURE" -> GeneralHelperChoice.NotSure(NotSureReason.MODEL_NOT_SURE)
                else -> {
                    val num = clean.toIntOrNull()
                    if (num != null && num in allowedNumbers) {
                        GeneralHelperChoice.Tap(num)
                    } else {
                        GeneralHelperChoice.NotSure(NotSureReason.BAD_RESPONSE)
                    }
                }
            }
        }
    }
}

