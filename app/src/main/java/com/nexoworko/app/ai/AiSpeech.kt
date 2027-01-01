package com.nexoworko.app.ai

import com.nexoworko.app.voice.Persona
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import java.util.Base64
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/** Sentences read by Google's AI voices. Each one is kept in [folder], so it is only fetched once. */
class AiSpeech(
    private val key: () -> String?,
    private val folder: File,
    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS).readTimeout(25, TimeUnit.SECONDS).callTimeout(30, TimeUnit.SECONDS).build(),
    private val now: () -> Long = System::currentTimeMillis,
) {
    /** Why the phone's own voice had to do, or null when all is well. */
    val problem = MutableStateFlow<String?>(null)

    @Volatile private var pausedUntil = 0L
    @Volatile private var works: String? = null
    private val few = Semaphore(2)
    /** What Google would not read, so it is not asked for again and again. */
    private val refused: MutableSet<File> = ConcurrentHashMap.newKeySet()

    val ready get() = key() != null && now() >= pausedUntil

    /** Forgets earlier failures, for a new key or a new try. */
    fun reset() { pausedUntil = 0; works = null; problem.value = null; refused.clear() }

    private fun file(text: String, voice: String, tone: String): File {
        val hash = MessageDigest.getInstance("SHA-256").digest("$voice|$tone|$text".toByteArray())
        return File(folder, hash.joinToString("") { "%02x".format(it) }.take(40) + ".wav")
    }

    fun stored(text: String, voice: String, tone: String): File? = file(text, voice, tone).takeIf { it.exists() }

    /** Whether [text] is on the phone already, or may be fetched now. */
    fun within(text: String, voice: String, tone: String) = file(text, voice, tone).let { it.exists() || ready && it !in refused }

    /** The spoken [text] as a sound file, or null when it could not be had. */
    suspend fun fetch(text: String, voice: String, tone: String): File? = withContext(Dispatchers.IO) {
        few.withPermit {
            val file = file(text, voice, tone)
            if (file.exists()) {
                file.setLastModified(now())
                return@withPermit file
            }
            if (!ready || file in refused) return@withPermit null
            val sound = ask(text, voice, tone) ?: return@withPermit null
            try {
                folder.mkdirs()
                val part = File.createTempFile("new", ".part", folder)
                part.writeBytes(sound)
                if (!part.renameTo(file)) part.delete()
                trim()
                file.takeIf { it.exists() }
            } catch (_: IOException) {
                null
            }
        }
    }

    private fun trim() {
        var room = MAX_BYTES
        folder.listFiles { f -> f.name.endsWith(".wav") }.orEmpty().sortedByDescending { it.lastModified() }.forEach { room -= it.length(); if (room < 0) it.delete() }
    }

    private fun ask(text: String, voice: String, tone: String): ByteArray? {
        val key = key() ?: return null
        for (model in (listOfNotNull(works) + MODELS).distinct()) {
            try {
                val request = Request.Builder().url(URL).header("x-goog-api-key", key)
                    .post(body(model, text, voice, tone).toString().toRequestBody("application/json".toMediaType())).build()
                val (code, answer) = http.newCall(request).execute().use { it.code to it.body?.string().orEmpty() }
                when {
                    code in 200..299 -> {
                        // No sound usually means that Google did not like the words. Another sentence may be fine.
                        val sound = sound(answer) ?: return null.also { refused += file(text, voice, tone); problem.value = "Google would not read one of the sentences" }
                        works = model
                        problem.value = null
                        pausedUntil = 0
                        return sound
                    }
                    code == 401 || code == 403 || "API_KEY_INVALID" in answer -> return pause("Google turned the key down", 10)
                    code == 429 -> pause("Google's quota is used up for now", 15)
                    else -> problem.value = "Google answered with error $code"
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: IOException) {
                return pause("No connection to Google", 1)
            }
        }
        return null
    }

    private fun pause(why: String, minutes: Int): ByteArray? {
        problem.value = why
        pausedUntil = now() + minutes * 60_000L
        return null
    }

    companion object {
        private const val URL = "https://generativelanguage.googleapis.com/v1beta/interactions"
        private const val MAX_BYTES = 100_000_000L

        /** [folder], with what is in [old] moved there. Android empties a cache as it likes, and then every sentence costs quota again. */
        fun kept(folder: File, old: File): File {
            folder.mkdirs()
            old.listFiles { f -> f.name.endsWith(".wav") }.orEmpty().forEach { it.renameTo(File(folder, it.name)) }
            return folder
        }

        /** The quick and cheap one goes first. */
        val MODELS = listOf("gemini-3.8-flash-lite-tts", "gemini-3.8-flash-tts")

        internal fun body(model: String, text: String, voice: String, tone: String): JsonObject = buildJsonObject {
            put("model", model)
            // Google keeps what it is sent unless told not to.
            put("store", false)
            putJsonArray("input") {
                add(buildJsonObject {
                    put("type", "user_input")
                    putJsonArray("content") {
                        add(buildJsonObject {
                            put("type", "text")
                            put("text", text)
                            if (tone.isNotEmpty()) putJsonArray("annotations") {
                                add(buildJsonObject { put("type", "speech_metadata"); put("style", tone) })
                            }
                        })
                    }
                })
            }
            putJsonObject("response_format") { put("type", "audio") }
            putJsonObject("generation_config") { putJsonArray("speech_config") { add(buildJsonObject { put("voice", voice) }) } }
        }

        /** The sound in an answer, as a WAV file. */
        internal fun sound(answer: String): ByteArray? = runCatching {
            val data = Json.parseToJsonElement(answer).jsonObject["steps"]!!.jsonArray
                .flatMap { it.jsonObject["content"] as? JsonArray ?: emptyList() }
                .last { it.jsonObject["type"]?.jsonPrimitive?.contentOrNull == "audio" }.jsonObject["data"]!!.jsonPrimitive.content
            wav(Base64.getDecoder().decode(data)).takeIf { it.size > 1000 }
        }.getOrNull()

        /** Bare samples get the header that a player needs. */
        internal fun wav(b: ByteArray, rate: Int = 24_000): ByteArray {
            if (b.size > 4 && String(b, 0, 4, Charsets.US_ASCII) == "RIFF") return b
            return ByteBuffer.allocate(44 + b.size).order(ByteOrder.LITTLE_ENDIAN)
                .put("RIFF".toByteArray()).putInt(36 + b.size).put("WAVEfmt ".toByteArray()).putInt(16)
                .putShort(1).putShort(1).putInt(rate).putInt(rate * 2).putShort(2).putShort(16)
                .put("data".toByteArray()).putInt(b.size).put(b).array()
        }

        /** Google's voices that suit [p], best first. */
        fun voices(p: Persona): List<String> = when (p) {
            Persona.WOMAN -> listOf("Kore", "Aoede", "Sulafat")
            Persona.MAN -> listOf("Charon", "Orus", "Iapetus")
            Persona.LIFEGUARD -> listOf("Achird", "Puck", "Sadachbia")
            Persona.BOXER -> listOf("Algenib", "Fenrir", "Alnilam")
            Persona.MARIACHI -> listOf("Algieba", "Enceladus", "Umbriel")
            Persona.GIRLFRIEND -> listOf("Achernar", "Sulafat", "Despina")
            Persona.BLUNT -> listOf("Zubenelgenubi", "Orus", "Alnilam")
            Persona.RUDE -> listOf("Algenib", "Umbriel", "Rasalgethi")
            Persona.COACH -> listOf("Sadaltager", "Charon", "Alnilam", "Schedar")
        }

        /** How [p] talks. Google advises to keep it short. */
        fun tone(p: Persona): String = when (p) {
            Persona.WOMAN, Persona.MAN -> ""
            Persona.LIFEGUARD -> "sunny, confident and playful"
            Persona.BOXER -> "gruff, warm, slow and heartfelt"
            Persona.MARIACHI -> "low, slow, smouldering and dramatic"
            Persona.GIRLFRIEND -> "soft, flirty, teasing and warm"
            Persona.BLUNT -> "casual, direct and a little impatient"
            Persona.RUDE -> "grumpy, sarcastic and lively"
            Persona.COACH -> "deep, warm, relaxed and dryly amused"
        }
    }
}
