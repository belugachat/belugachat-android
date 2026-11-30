package com.belugachat.app.llm

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Response
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resumeWithException

/** Provider-neutral content block sent to a model. */
sealed interface Content {
    data class Text(val text: String) : Content
    data class Image(val mime: String, val base64: String) : Content
    data class Pdf(val name: String, val base64: String) : Content
    data class Thinking(val text: String, val signature: String?, val redacted: String?) : Content
    data class ToolUse(val id: String, val name: String, val input: JsonObject, val thoughtSignature: String? = null) : Content
    data class ToolResult(val toolUseId: String, val content: String, val isError: Boolean) : Content
}

data class LlmMessage(val role: String, val content: List<Content>)

data class ToolSpec(val name: String, val description: String, val inputSchema: JsonObject)

data class LlmRequest(
    val model: String,
    val system: String,
    val messages: List<LlmMessage>,
    val tools: List<ToolSpec> = emptyList(),
    val reasoning: String = "default",
)

sealed interface StreamEvent {
    data class TextDelta(val text: String) : StreamEvent
    data class ThinkingDelta(val text: String) : StreamEvent
    data class ThinkingSignature(val signature: String) : StreamEvent
    data class RedactedThinking(val data: String) : StreamEvent
    data class ToolCall(val id: String, val name: String, val arguments: String, val thoughtSignature: String? = null) : StreamEvent
    data class Usage(val inputTokens: Long, val outputTokens: Long) : StreamEvent
    data class Finished(val stopReason: String?) : StreamEvent
}

data class RemoteModel(val id: String, val displayName: String)

class ProviderException(message: String, val status: Int = 0) : Exception(message)

interface LlmClient {
    suspend fun listModels(): List<RemoteModel>
    fun stream(request: LlmRequest): Flow<StreamEvent>
}

object Http {
    val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.MINUTES)
            .writeTimeout(2, TimeUnit.MINUTES)
            .build()
    }

    /** Cancels an OkHttp call (and optional response) off the caller thread to avoid NetworkOnMainThreadException. */
    fun cancelCallAsync(call: Call, response: Response? = null) {
        runCatching {
            client.dispatcher.executorService.execute {
                runCatching { call.cancel() }
                runCatching { response?.close() }
            }
        }.onFailure {
            runCatching { call.cancel() }
            runCatching { response?.close() }
        }
    }
}

/** Awaits an OkHttp [Call] asynchronously and cancels it immediately on coroutine cancellation. */
@OptIn(ExperimentalCoroutinesApi::class)
suspend fun Call.awaitCancellable(): Response = suspendCancellableCoroutine { cont ->
    cont.invokeOnCancellation { Http.cancelCallAsync(this) }
    enqueue(
        object : Callback {
            override fun onResponse(call: Call, response: Response) {
                if (cont.isActive) {
                    cont.resume(response) { _, value, _ -> runCatching { value.close() } }
                } else {
                    runCatching { response.close() }
                }
            }

            override fun onFailure(call: Call, e: IOException) {
                if (cont.isActive) {
                    cont.resumeWithException(e)
                }
            }
        },
    )
}

/** Runs [block] while watching for coroutine cancellation so blocking socket reads unblock immediately. */
suspend fun <T> withCallCancellation(call: Call, response: Response? = null, block: suspend () -> T): T =
    coroutineScope {
        val cancelWatcher = launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                awaitCancellation()
            } finally {
                Http.cancelCallAsync(call, response)
            }
        }
        try {
            block()
        } catch (e: IOException) {
            if (!currentCoroutineContext().isActive) {
                throw CancellationException("Cancelled", e)
            }
            throw e
        } finally {
            cancelWatcher.cancel()
        }
    }

/** Pulls a human-readable message out of a provider error body. */
fun errorMessage(status: Int, body: String): String {
    val parsed = runCatching {
        val element = kotlinx.serialization.json.Json.parseToJsonElement(body)
        val root = when (element) {
            is JsonObject -> element
            is JsonArray -> element.firstOrNull() as? JsonObject
            else -> null
        } ?: return@runCatching null
        val error: JsonElement? = root["error"]
        when {
            error is JsonObject -> error["message"]?.jsonPrimitive?.contentOrNull
            error != null -> error.jsonPrimitive.contentOrNull
            else -> root["message"]?.jsonPrimitive?.contentOrNull
        }
    }.getOrNull()
    val hint = when (status) {
        401 -> "The API key was rejected. "
        403 -> "The API key is not allowed to do this. "
        404 -> "Not found (check the base URL or model). "
        429 -> "Rate limited or out of credit. "
        in 500..599 -> "The provider had a server error. "
        else -> ""
    }
    return "$hint${parsed ?: body.take(300).ifBlank { "HTTP $status" }}".trim()
}
