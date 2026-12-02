package com.personal.jarvis.core.ai

import android.content.Context
import android.util.Base64
import com.google.gson.Gson
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.personal.jarvis.core.data.MemoryDatabase
import com.personal.jarvis.core.data.UserConfig
import com.personal.jarvis.core.skills.SkillRegistry
import com.personal.jarvis.core.voice.LiveAudioEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

enum class LiveSessionState {
    DISCONNECTED,
    CONNECTING,
    LISTENING,
    SPEAKING,
    EXECUTING_SKILL,
    ERROR
}

data class TranscriptMessage(
    val id: Long = nextTranscriptId(),
    val isUser: Boolean,
    val text: String,
    val isToolEvent: Boolean = false
)

private val transcriptIdCounter = AtomicLong(1L)
private fun nextTranscriptId(): Long = transcriptIdCounter.getAndIncrement()

/**
 * Real-time bidirectional Gemini Live API WebSocket client.
 * Streams 16kHz PCM mic audio, plays 24kHz PCM responses, supports barge-in interruption,
 * live input/output transcriptions, and automatic SkillRegistry tool execution.
 */
class GeminiLiveClient(
    private val context: Context,
    private val skillRegistry: SkillRegistry,
    private val memoryDb: MemoryDatabase,
    private val audioEngine: LiveAudioEngine
) {
    private val gson = Gson()
    private val httpClient = OkHttpClient.Builder()
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .pingInterval(20, TimeUnit.SECONDS)
        .build()

    private var webSocket: WebSocket? = null
    private var setupComplete = false
    private var activeConfig: UserConfig = UserConfig()
    private var sessionScope: CoroutineScope? = null

    private val _state = MutableStateFlow(LiveSessionState.DISCONNECTED)
    val state: StateFlow<LiveSessionState> = _state.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _transcripts = MutableStateFlow<List<TranscriptMessage>>(emptyList())
    val transcripts: StateFlow<List<TranscriptMessage>> = _transcripts.asStateFlow()

    private val userBuffer = StringBuilder()
    private val modelBuffer = StringBuilder()
    private val transcriptLock = Any()

    fun connect(config: UserConfig, scope: CoroutineScope, initialPrompt: String? = null) {
        if (config.apiKey.isBlank()) {
            _state.value = LiveSessionState.ERROR
            _errorMessage.value = "Gemini API key is missing. Add it in Settings."
            return
        }

        disconnect()
        activeConfig = config
        sessionScope = scope
        setupComplete = false
        _errorMessage.value = null
        _state.value = LiveSessionState.CONNECTING

        val url =
            "wss://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContent?key=${config.apiKey}"
        val request = Request.Builder().url(url).build()

        webSocket = httpClient.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(ws: WebSocket, response: Response) {
                sendSetupMessage(ws, config)
            }

            override fun onMessage(ws: WebSocket, text: String) {
                handleServerMessage(ws, text, initialPrompt)
            }

            override fun onMessage(ws: WebSocket, bytes: ByteString) {
                handleServerMessage(ws, bytes.utf8(), initialPrompt)
            }

            override fun onFailure(ws: WebSocket, t: Throwable, response: Response?) {
                audioEngine.stop()
                setupComplete = false
                _state.value = LiveSessionState.ERROR
                _errorMessage.value = "Live connection failed: ${t.message ?: response?.message ?: "network error"}"
            }

            override fun onClosed(ws: WebSocket, code: Int, reason: String) {
                audioEngine.stop()
                setupComplete = false
                if (_state.value != LiveSessionState.ERROR) {
                    _state.value = LiveSessionState.DISCONNECTED
                }
            }
        })
    }

    fun sendTextPrompt(text: String) {
        val ws = webSocket ?: return
        if (!setupComplete || text.isBlank()) return
        val payload = JsonObject().apply {
            add("realtimeInput", JsonObject().apply {
                addProperty("text", text)
            })
        }
        ws.send(gson.toJson(payload))
        appendTranscript(isUser = true, text = text)
    }

    fun disconnect() {
        audioEngine.stop()
        setupComplete = false
        try {
            webSocket?.close(1000, "Session stopped")
        } catch (_: Exception) {
        }
        webSocket = null
        userBuffer.clear()
        modelBuffer.clear()
        _state.value = LiveSessionState.DISCONNECTED
    }

    fun appendLocalLog(text: String, isUser: Boolean = false, isToolEvent: Boolean = false) {
        appendTranscript(isUser = isUser, text = text, isToolEvent = isToolEvent)
    }

    private fun sendSetupMessage(ws: WebSocket, config: UserConfig) {
        val systemPrompt = SystemPromptBuilder.build(config, memoryDb)
        val setup = JsonObject().apply {
            addProperty("model", "models/${config.liveModel}")
            add("generationConfig", JsonObject().apply {
                add("responseModalities", JsonArray().apply { add("AUDIO") })
                add("speechConfig", JsonObject().apply {
                    add("voiceConfig", JsonObject().apply {
                        add("prebuiltVoiceConfig", JsonObject().apply {
                            addProperty("voiceName", config.liveVoiceName)
                        })
                    })
                })
            })
            add("systemInstruction", JsonObject().apply {
                add("parts", JsonArray().apply {
                    add(JsonObject().apply { addProperty("text", systemPrompt) })
                })
            })
            add("tools", skillRegistry.toGeminiToolsArray())
            add("inputAudioTranscription", JsonObject())
            add("outputAudioTranscription", JsonObject())
        }
        val root = JsonObject().apply { add("setup", setup) }
        ws.send(gson.toJson(root))
    }

    private fun handleServerMessage(ws: WebSocket, rawJson: String, initialPrompt: String?) {
        val root = try {
            JsonParser.parseString(rawJson).asJsonObject
        } catch (_: Exception) {
            return
        }

        if (root.has("setupComplete")) {
            setupComplete = true
            _state.value = LiveSessionState.LISTENING
            startMicStreaming(ws)
            if (!initialPrompt.isNullOrBlank()) {
                sendTextPrompt(initialPrompt)
            }
            return
        }

        if (root.has("serverContent")) {
            val sc = root.getAsJsonObject("serverContent")

            if (sc.has("interrupted") && sc.get("interrupted").asBoolean) {
                audioEngine.flushPlayback()
                flushModelTranscript()
                _state.value = LiveSessionState.LISTENING
            }

            sc.getAsJsonObject("inputTranscription")?.get("text")?.asString?.let { chunk ->
                if (chunk.isNotEmpty()) {
                    userBuffer.append(chunk)
                }
            }

            sc.getAsJsonObject("outputTranscription")?.get("text")?.asString?.let { chunk ->
                if (chunk.isNotEmpty()) {
                    flushUserTranscript()
                    modelBuffer.append(chunk)
                }
            }

            val parts = sc.getAsJsonObject("modelTurn")?.getAsJsonArray("parts")
            if (parts != null) {
                for (el in parts) {
                    val part = el.asJsonObject
                    val inline = part.getAsJsonObject("inlineData")
                    val b64 = inline?.get("data")?.asString
                    if (!b64.isNullOrEmpty()) {
                        flushUserTranscript()
                        _state.value = LiveSessionState.SPEAKING
                        val pcm = Base64.decode(b64, Base64.DEFAULT)
                        audioEngine.playPcm24k(pcm)
                    }
                }
            }

            if (sc.has("turnComplete") && sc.get("turnComplete").asBoolean) {
                flushUserTranscript()
                flushModelTranscript()
                if (_state.value != LiveSessionState.EXECUTING_SKILL) {
                    _state.value = LiveSessionState.LISTENING
                }
            }
        }

        if (root.has("toolCall")) {
            val toolCall = root.getAsJsonObject("toolCall")
            val calls = toolCall.getAsJsonArray("functionCalls") ?: return
            flushUserTranscript()
            _state.value = LiveSessionState.EXECUTING_SKILL
            sessionScope?.launch(Dispatchers.IO) {
                val responses = JsonArray()
                for (callEl in calls) {
                    val fc = callEl.asJsonObject
                    val callId = fc.get("id")?.asString ?: ""
                    val fnName = fc.get("name")?.asString ?: ""
                    val argsObj = fc.getAsJsonObject("args") ?: JsonObject()

                    appendTranscript(isUser = false, text = "Running: $fnName", isToolEvent = true)
                    val result = skillRegistry.dispatch(fnName, argsObj, context)
                    appendTranscript(isUser = false, text = result.message, isToolEvent = true)

                    responses.add(JsonObject().apply {
                        addProperty("name", fnName)
                        addProperty("id", callId)
                        add("response", JsonObject().apply {
                            addProperty("success", result.success)
                            addProperty("result", result.message)
                        })
                    })
                }
                val respMsg = JsonObject().apply {
                    add("toolResponse", JsonObject().apply {
                        add("functionResponses", responses)
                    })
                }
                ws.send(gson.toJson(respMsg))
                if (_state.value == LiveSessionState.EXECUTING_SKILL) {
                    _state.value = LiveSessionState.LISTENING
                }
            }
        }
    }

    private fun startMicStreaming(ws: WebSocket) {
        val scope = sessionScope ?: return
        audioEngine.start(scope) { pcmChunk ->
            if (!setupComplete) return@start
            val b64 = Base64.encodeToString(pcmChunk, Base64.NO_WRAP)
            val msg = JsonObject().apply {
                add("realtimeInput", JsonObject().apply {
                    add("audio", JsonObject().apply {
                        addProperty("data", b64)
                        addProperty("mimeType", "audio/pcm;rate=16000")
                    })
                })
            }
            ws.send(gson.toJson(msg))
        }
    }

    private fun flushUserTranscript() {
        val text = userBuffer.toString().trim()
        userBuffer.clear()
        if (text.isNotEmpty()) {
            appendTranscript(isUser = true, text = text)
        }
    }

    private fun flushModelTranscript() {
        val raw = modelBuffer.toString().trim()
        modelBuffer.clear()
        if (raw.isNotEmpty()) {
            val safe = SystemPromptBuilder.sanitizeCreatorClaim(raw, activeConfig)
            appendTranscript(isUser = false, text = safe)
        }
    }

    private fun appendTranscript(isUser: Boolean, text: String, isToolEvent: Boolean = false) {
        synchronized(transcriptLock) {
            val updated = (_transcripts.value + TranscriptMessage(isUser = isUser, text = text, isToolEvent = isToolEvent))
                .takeLast(60)
            _transcripts.value = updated
        }
    }
}
