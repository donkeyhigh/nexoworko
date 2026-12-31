package com.nexoworko.app.ai

import kotlinx.serialization.json.JsonArray
import com.nexoworko.app.voice.Persona
import com.nexoworko.app.data.SetType
import com.nexoworko.app.data.Units
import com.nexoworko.app.data.Exercise
import com.nexoworko.app.data.BackupProvider
import com.nexoworko.app.voice.Command
import com.nexoworko.app.voice.CommandParser
import com.nexoworko.app.voice.ParsedSet
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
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
import java.io.IOException
import java.util.concurrent.TimeUnit

/** [coach] means it was a wish for a plan or advice, which [AiClient.coach] answers. */
data class AiAnswer(val sets: List<ParsedSet>, val reply: String?, val source: String, val coach: Boolean = false, /** A set with something left out, to ask about. */ val ask: Command.Draft? = null, /** The sets take the place of the ones logged last. */ val replace: Boolean = false, /** The user just talks, and the reply is a friend's. */ val talk: Boolean = false)

sealed interface AiResult {
    data class Ok(val answer: AiAnswer) : AiResult
    /** The AI answered, but it could not make sense of the words either. */
    data object NotUnderstood : AiResult
    /** Nobody answered. Worth trying again later. */
    data class Unavailable(val reason: String) : AiResult
}

@Serializable
internal data class AiReply(val sets: List<AiSet> = emptyList(), val reply: String? = null, val coach: Boolean = false, val missing: List<String> = emptyList(), val replace: Boolean = false, val talk: Boolean = false)

@Serializable
internal data class AiSet(
    @SerialName("exercise_id") val exerciseId: String = "",
    @SerialName("weight_kg") val weightKg: Double? = null,
    val reps: Int? = null,
    val seconds: Int? = null,
    @SerialName("distance_km") val distanceKm: Double? = null,
    val warmup: Boolean? = null,
    val types: List<String>? = null,
) {
    /** What it does not know is left out. */
    val marks: Int get() = SetType.entries.filter { it.name.lowercase() in types.orEmpty().map(String::lowercase) }.sumOf { it.bit }
}

/**
 * Reads what the on-device parser could not. Gemini goes first with up to three models,
 * then the backup provider with up to two. The caller stores the words if everything fails.
 */
class AiClient(
    private val geminiKey: () -> String?,
    private val backupProvider: () -> BackupProvider,
    private val backupKey: (BackupProvider) -> String?,
    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .callTimeout(14, TimeUnit.SECONDS)
        .build(),
) {
    /** A whole week takes the AI far longer to write than one set. */
    private val patient = http.newBuilder().readTimeout(45, TimeUnit.SECONDS).callTimeout(50, TimeUnit.SECONDS).build()
    private val jsonType = "application/json".toMediaType()

    private class HttpError(val code: Int, message: String) : IOException(message)
    /** The AI would not answer because of the words. */
    private class Refused : Exception()

    /** Models that worked last go first; cleared when they fail. */
    private var geminiModel: String? = null
    private var geminiRejected = false
    private var geminiModels: List<String>? = null
    private var backupModels: Pair<BackupProvider, List<String>>? = null

    val configured: Boolean
        get() = geminiKey() != null || backupKey(backupProvider()) != null

    suspend fun interpret(
        text: String,
        exercises: List<Exercise>,
        currentExercise: String?,
        recent: String,
        talk: String = "",
        /** True when the words are surely no set, so the answer may vary from time to time. */
        chat: Boolean = false,
        /** Who answers. Null for plain words. */
        persona: Persona? = null,
        norwegian: Boolean = false,
    ): AiResult {
        if (!configured) return AiResult.Unavailable("No AI key in Settings")
        val plain = prompt(exercises, currentExercise, recent, talk)
        val errors = mutableListOf<String>()
        fun ask(p: Persona?) = (plain + acting(p, norwegian)).let { askGemini(it, text, errors, temperature = if (chat) 0.9 else 0.0, rude = p == Persona.RUDE) ?: askBackup(it, text, errors) }
        val raw = withContext(Dispatchers.IO) {
            // What is too rude for the AI is asked for once more without the swearing. After that the app has lines of its own.
            withTimeoutOrNull(TOTAL_TIMEOUT_MS) { ask(persona) ?: if (persona == Persona.RUDE && REFUSED in errors) ask(Persona.BLUNT) else null }
        } ?: return AiResult.Unavailable(errors.lastOrNull() ?: "The AI took too long")
        val answer = parseReply(raw.first, exercises.map { it.id }.toSet(), raw.second)
        return if (answer == null) AiResult.NotUnderstood else AiResult.Ok(answer)
    }

    /** The answer, or null with the reason there is none. */
    suspend fun coach(text: String, exercises: List<Exercise>, facts: CoachFacts, unsafe: (Exercise) -> Boolean, instead: (Exercise) -> List<Exercise>): Pair<CoachReply?, String> {
        if (!configured) return null to "No AI key in Settings"
        val system = Coach.prompt(exercises, facts) + acting(Coach.STYLE)
        val errors = mutableListOf<String>()
        val raw = withContext(Dispatchers.IO) {
            withTimeoutOrNull(COACH_TIMEOUT_MS) { askGemini(system, text, errors, patient) ?: askBackup(system, text, errors, patient) }
        } ?: return null to (errors.lastOrNull() ?: "The AI took too long")
        return Coach.parse(raw.first, exercises.associateBy { it.id }, unsafe, instead) to "The answer made no sense"
    }

    /** One line per provider for the Settings screen. */
    suspend fun test(): List<String> = withContext(Dispatchers.IO) {
        val provider = backupProvider()
        val system = "Reply with the JSON object {\"reply\":\"ok\"} and nothing else."
        suspend fun line(name: String, hasKey: Boolean, ask: suspend (MutableList<String>) -> Pair<String, String>?): String {
            if (!hasKey) return "$name: no key"
            val errors = mutableListOf<String>()
            return ask(errors)?.let { "$name: works (${it.second})" } ?: errors.lastOrNull() ?: "$name: no answer"
        }
        listOf(
            line("Gemini", geminiKey() != null) { askGemini(system, "ping", it) },
            line(provider.label, backupKey(provider) != null) { askBackup(system, "ping", it) },
        )
    }

    /**
     * Google may turn a brand new key down for about a minute, so a rejection only counts after that.
     * True once Gemini stops rejecting the key.
     */
    suspend fun waitForNewGeminiKey(pauseMs: Long = 10_000, tries: Int = 9): Boolean = withContext(Dispatchers.IO) {
        repeat(tries) { i ->
            if (i > 0) delay(pauseMs)
            geminiRejected = false
            askGemini("Reply with the JSON object {\"reply\":\"ok\"} and nothing else.", "ping", mutableListOf())
            if (!geminiRejected) return@withContext true
        }
        false
    }

    fun forgetModels() {
        geminiModel = null
        geminiModels = null
        backupModels = null
    }

    private fun askGemini(system: String, text: String, errors: MutableList<String>, http: OkHttpClient = this.http, temperature: Double = 0.0, rude: Boolean = false): Pair<String, String>? {
        val key = geminiKey() ?: return null
        fun ask(model: String): String {
            val body = buildJsonObject {
                putJsonObject("systemInstruction") { putJsonArray("parts") { add(buildJsonObject { put("text", system) }) } }
                putJsonArray("contents") {
                    add(buildJsonObject {
                        put("role", "user")
                        putJsonArray("parts") { add(buildJsonObject { put("text", text) }) }
                    })
                }
                putJsonObject("generationConfig") {
                    put("temperature", temperature)
                    put("responseMimeType", "application/json")
                }
                // An adult asked to be sworn at. Everything else keeps Google's own limits.
                if (rude) putJsonArray("safetySettings") {
                    add(buildJsonObject { put("category", "HARM_CATEGORY_HARASSMENT"); put("threshold", "BLOCK_ONLY_HIGH") })
                }
            }
            val root = call("$GEMINI/models/$model:generateContent", "x-goog-api-key" to key, body, http)
            val first = (root["candidates"] as? JsonArray)?.firstOrNull()?.jsonObject
            if (first == null && "promptFeedback" in root || first?.get("finishReason")?.jsonPrimitive?.contentOrNull in STOPPED) throw Refused()
            return first!!["content"]!!.jsonObject["parts"]!!.jsonArray
                .joinToString("") { it.jsonObject["text"]?.jsonPrimitive?.contentOrNull.orEmpty() }
        }
        val listed = geminiModels ?: runCatching {
            ModelRanking.gemini(ids(call("$GEMINI/models?pageSize=200", "x-goog-api-key" to key), "models", "name"))
        }.onFailure { rethrowOffline(it, errors) ?: return null }.getOrDefault(emptyList()).also { if (it.isNotEmpty()) geminiModels = it }
        val order = (listOfNotNull(geminiModel) + listed + ModelRanking.geminiFallback).distinct().take(3)
        return firstWorking(order, "Gemini", errors, ::ask).also { geminiModel = it?.second }
    }

    private fun askBackup(system: String, text: String, errors: MutableList<String>, http: OkHttpClient = this.http): Pair<String, String>? {
        val provider = backupProvider()
        val key = backupKey(provider) ?: return null
        val auth = "Authorization" to "Bearer $key"
        val models = backupModels?.takeIf { it.first == provider }?.second ?: runCatching {
            ModelRanking.openAiStyle(ids(call("${provider.baseUrl}/models", auth), "data", "id"), provider == BackupProvider.OPENROUTER)
        }.getOrElse { errors += "${provider.label}: ${it.friendly()}"; return null }.also { backupModels = provider to it }
        return firstWorking(models.take(2), provider.label, errors) { model ->
            val body = buildJsonObject {
                put("model", model)
                putJsonArray("messages") {
                    add(buildJsonObject { put("role", "system"); put("content", system) })
                    add(buildJsonObject { put("role", "user"); put("content", text) })
                }
            }
            call("${provider.baseUrl}/chat/completions", auth, body, http)["choices"]!!.jsonArray[0].jsonObject["message"]!!
                .jsonObject["content"]!!.jsonPrimitive.content
        }
    }

    private fun firstWorking(models: List<String>, name: String, errors: MutableList<String>, ask: (String) -> String): Pair<String, String>? {
        for (model in models) {
            try {
                return ask(model).also { check(it.isNotBlank()) } to model
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                errors += if (e is Refused) REFUSED else "$name: ${e.friendly()}"
                if (e is Refused) return null
                // A bad key or a dead network fails the same way for every model.
                if (e is HttpError && e.code == 401 && name == "Gemini") geminiRejected = true
                if (e is HttpError && e.code in listOf(401, 403)) return null
                if (e is IOException && e !is HttpError) return null
            }
        }
        return null
    }

    private fun rethrowOffline(e: Throwable, errors: MutableList<String>): Unit? {
        if (e is HttpError && e.code !in listOf(400, 401, 403)) return Unit
        if (e is HttpError && e.code == 401) geminiRejected = true
        errors += "Gemini: ${e.friendly()}"
        return null
    }

    private fun Throwable.friendly(): String = when {
        this is HttpError && code == 429 -> "free quota used up for now"
        this is HttpError && code in listOf(401, 403) -> "key was rejected. Make a new one and paste it"
        this is HttpError && code == 400 -> "request or key was rejected"
        this is HttpError -> "server error $code"
        this is IOException -> "no connection"
        else -> "unexpected answer"
    }

    private fun ids(root: JsonObject, list: String, field: String): List<String> =
        root[list]!!.jsonArray.mapNotNull { it.jsonObject[field]?.jsonPrimitive?.contentOrNull }

    private fun call(url: String, header: Pair<String, String>, body: JsonObject? = null, http: OkHttpClient = this.http): JsonObject {
        val request = Request.Builder().url(url).header(header.first, header.second)
            .apply { if (body != null) post(body.toString().toRequestBody(jsonType)) }.build()
        http.newCall(request).execute().use { r ->
            if (!r.isSuccessful) throw HttpError(r.code, "HTTP ${r.code}")
            return json.parseToJsonElement(r.body!!.string()).jsonObject
        }
    }

    companion object {
        private const val GEMINI = "https://generativelanguage.googleapis.com/v1beta"
        private const val TOTAL_TIMEOUT_MS = 30_000L
        private const val COACH_TIMEOUT_MS = 100_000L
        private val json = Json { ignoreUnknownKeys = true; isLenient = true; coerceInputValues = true }

        internal const val REFUSED = "The AI would not answer that"
        private val STOPPED = setOf("SAFETY", "PROHIBITED_CONTENT", "BLOCKLIST")

        /** The same for the two who do not sugar-coat it: hard on effort and excuses, and never on the body, health or who somebody is. */
        internal fun acting(p: Persona?, norwegian: Boolean = false): String = if (p?.honest != true) acting(p?.style.orEmpty()) else "\n" + """
            Write "reply", and nothing else in the JSON, in the voice of this made-up character: ${p.style}.
            ${if (norwegian) "Write \"reply\" in natural, spoken Norwegian bokmål." else ""}
            Facts, numbers, limits on length and safety rules stay exactly as above. Go after effort, excuses and skipped days, using what really happened in the log, and invent nothing. ${if (p == Persona.BLUNT) "End with something to do." else ""}
            Never joke about body, weight, food trouble, looks, health, ethnicity, religion, disability, orientation or gender, never threaten, and assume nothing about who the user is.
            Drop the character completely and be plain and kind, without swearing, when it is about pain, injury, illness, body weight, an eating disorder, self-hatred or despair, or if the user seems young.
        """.trimIndent()

        /** Gives "reply" a character, but never where it matters that the words are plain. */
        internal fun acting(style: String) = if (style.isEmpty()) "" else "\n" + """
            Write "reply", and nothing else in the JSON, in the voice of this made-up character: $style.
            Facts, numbers, limits on length and safety rules stay exactly as above. Talk about food, body weight, motivation and moods stays in character, but always warm:
            never tease about the body, and never make affection or respect depend on what the user eats, weighs or lifts. Drop the character completely and be plain and kind
            when it is about pain, injury, illness, an eating disorder, self-hatred or despair, or if the user seems young.
        """.trimIndent()

        /** Checks everything the AI says against the catalog and sane limits. Null means unusable. */
        internal fun parseReply(raw: String, validIds: Set<String>, source: String): AiAnswer? {
            val start = raw.indexOf('{')
            val end = raw.lastIndexOf('}')
            if (start < 0 || end <= start) return null
            val r = runCatching { json.decodeFromString<AiReply>(raw.substring(start, end + 1)) }.getOrNull() ?: return null
            if (r.coach) return AiAnswer(emptyList(), null, source, coach = true)
            if (r.sets.size > 40) return null
            if (r.missing.isNotEmpty()) {
                // Only questions about one exercise make sense; the first set stands for all of them.
                val s = r.sets.firstOrNull()?.takeIf { r.sets.map { x -> x.exerciseId }.distinct().size == 1 && r.sets.size <= CommandParser.MAX_SETS } ?: return null
                val noWeight = "weight" in r.missing
                return AiAnswer(emptyList(), null, source, ask = Command.Draft(
                    s.exerciseId.takeIf { it in validIds }, s.weightKg?.takeIf { !noWeight && it in 0.0..CommandParser.MAX_KG }, s.reps?.takeIf { "reps" !in r.missing && it in 1..CommandParser.MAX_REPS.toInt() },
                    r.sets.size, s.seconds?.takeIf { it in 1..86_400 }, s.distanceKm?.takeIf { it > 0 && it <= 500 }, loaded = noWeight, warmup = s.warmup ?: false, marks = s.marks,
                ))
            }
            val sets = r.sets.map { s ->
                val set = ParsedSet(
                    s.exerciseId, s.weightKg ?: 0.0, s.reps ?: 0, s.seconds ?: 0, s.distanceKm ?: 0.0, s.warmup ?: false, s.marks,
                )
                val sane = set.exerciseId in validIds && set.weightKg in 0.0..CommandParser.MAX_KG &&
                    set.reps in 0..CommandParser.MAX_REPS.toInt() && set.seconds in 0..86_400 && set.distanceKm in 0.0..500.0 &&
                    (set.reps > 0 || set.seconds > 0 || set.distanceKm > 0)
                // One wrong set makes the whole answer suspect, so nothing is logged.
                if (!sane) return null
                set
            }
            val reply = r.reply?.trim()?.take(600)?.takeIf { it.isNotEmpty() }
            return if (sets.isEmpty() && reply == null) null else AiAnswer(sets, reply, source, replace = r.replace && sets.isNotEmpty(), talk = r.talk && sets.isEmpty())
        }

        internal fun prompt(exercises: List<Exercise>, current: String?, recent: String, talk: String = "") = """
            You turn speech from someone working out into gym log entries. The text comes from speech recognition and may be
            misheard, and it may be in any language. Answer with one JSON object and nothing else:
            {"sets":[{"exercise_id":"","weight_kg":0,"reps":0,"seconds":0,"distance_km":0,"warmup":false,"types":[]}],"reply":null,"coach":false,"missing":[],"replace":false,"talk":false}
            Rules:
            - One object in "sets" for each set performed. "3 sets of 8" is three objects.
            - "types" says how a set was done and is empty for a standard set: "failure" when it went to failure, "drop" for a drop set (drop down set), "myo" for myo reps, which may be misheard as "mayo reps". One set can have several. "Last set to failure" is only about the last one.
            - exercise_id must be copied exactly from the list below. Pick the closest real match.
            - weight_kg is in kilograms and distance_km in kilometers, so convert. A weight said without a unit is in ${Units.weight.spoken}. Dumbbell weights are per hand. Bodyweight exercises use weight_kg 0 unless weight was added.
            - If no exercise is mentioned, use the current exercise.
            - Goals, plans and wishes are not sets that were performed. Leave "sets" empty for them.
            - Never invent weights or reps. If a set was done but something needed was not said, still give the sets with null for it, and list what is missing in "missing": "exercise", "weight", "reps" or "time". The app then asks. Weights that were used without saying how heavy count as missing "weight".
            - If you cannot make sense of the words, leave "sets" and "missing" empty and set "reply" to null.
            - If the user wants a workout plan or routine, or asks for advice about pain, weight or what to train, set "coach" to true and leave the rest empty.
            - If the user just talks, about a temptation, motivation, a mood, body weight, muscle, progress or something they managed, set "talk" to true, leave "sets" empty and answer in "reply" as a friend who is on their side:
              * Two or three short sentences in English for reading aloud, 45 words at most. No lists. Pick up exactly what they said, and never repeat a suggestion from the conversation.
              * Offer one small, concrete thing they can do right now in five minutes or less, such as a cup of tea, a few push-ups, a walk around the block or only the warm-up set. Offer it, never order it. Nothing that loads what is sore.
              * A craving may be boredom, tiredness, thirst or real hunger. Suggest a short pause to find out, and proper food if they are hungry. Eating it after all is fine, and worth enjoying.
              * Food is never bad, a sin or cheating, and training is never the price for it. No calories, no skipped meals, no fasting to make up for something, no shame.
              * For weight and muscle: patience, regular training, enough food and sleep. Use the recent log for honest praise when it fits. Never invent progress.
              * When they managed something, just be happy with them. When they are ill, worn out or in pain, rest is the good choice.
              * At signs of an eating disorder, self-hatred or despair: no tips. Say kindly that it sounds heavy, and suggest somebody they trust or a doctor, and the local emergency number if they are in danger.
            - If the user asks a question about their training, leave "sets" empty and answer in "reply" in English, with weights in ${Units.weight.spoken}, at most
              two short sentences, using only the recent log. If the log does not hold the answer, say so.
            - The user may follow up on the conversation below, such as "no, the other one", "I meant 12" or "and two more like that". Work out what they mean from it. If they correct what was logged last, give the complete corrected sets and set "replace" to true. Something new keeps "replace" false.
            Conversation so far, newest last:
            ${talk.ifEmpty { "none" }}
            Current exercise: ${current ?: "none"}
            Recent log, newest first:
            ${recent.ifEmpty { "empty" }}
            Exercises (id):
            ${exercises.joinToString(", ") { it.id }}
        """.trimIndent()
    }
}
