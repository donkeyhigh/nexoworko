package com.nexoworko.app

import com.nexoworko.app.ai.AiClient
import com.nexoworko.app.ai.AiResult
import com.nexoworko.app.ai.ApiKeys
import com.nexoworko.app.ai.ModelRanking
import com.nexoworko.app.data.BackupProvider
import com.nexoworko.app.data.Catalog
import com.nexoworko.app.voice.ParsedSet
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class AiClientTest {
    private val calls = mutableListOf<String>()
    private val set = """{\"sets\":[{\"exercise_id\":\"squat\",\"weight_kg\":100,\"reps\":5}],\"reply\":null}"""
    private val geminiOk = 200 to """{"candidates":[{"content":{"parts":[{"text":"$set"}]}}]}"""
    private val backupOk = 200 to """{"choices":[{"message":{"content":"Sure! $set"}}]}"""
    private val geminiList = 200 to """{"models":[{"name":"models/gemini-9-flash-lite"},{"name":"models/gemini-9-flash"},{"name":"models/gemini-9-flash-tts"},{"name":"models/gemini-2.0-flash"}]}"""
    private val backupList = 200 to """{"data":[{"id":"whisper-large"},{"id":"llama-3.3-70b-versatile"}]}"""

    /** Answers every request from [reply] instead of the network. */
    private fun client(gemini: String? = "g", backup: String? = "b", reply: (String) -> Pair<Int, String>) = AiClient(
        { gemini }, { BackupProvider.GROQ }, { backup },
        OkHttpClient.Builder().addInterceptor { chain ->
            val url = chain.request().url.toString()
            calls += url
            val (code, body) = reply(url)
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(code).message("x")
                .body(body.toResponseBody("application/json".toMediaType())).build()
        }.build(),
    )

    private fun AiClient.ask() = runBlocking { interpret("squat 100 for 5", Catalog.builtIn, null, "") }
    private fun assertSquat(r: AiResult) = assertEquals(listOf(ParsedSet("squat", 100.0, 5)), (r as AiResult.Ok).answer.sets)

    @Test fun `gemini answers first`() {
        assertSquat(client { if ("generateContent" in it) geminiOk else geminiList }.ask())
        assertTrue(calls.last().contains("gemini-9-flash-lite"))
        assertFalse(calls.any { "groq" in it })
    }

    @Test fun `a failing model hands over to the next one and that one is remembered`() {
        val c = client { if ("flash-lite" in it) 429 to "{}" else if ("generateContent" in it) geminiOk else geminiList }
        assertSquat(c.ask())
        calls.clear()
        assertSquat(c.ask())
        assertEquals(1, calls.size)
        assertTrue("gemini-9-flash:" in calls.single())
    }

    @Test fun `waits for a brand new key but not for one that is refused for good`() {
        var asked = 0
        val c = client(backup = null) { if (asked++ < 2) 401 to "{}" else if ("generateContent" in it) geminiOk else geminiList }
        assertTrue(runBlocking { c.waitForNewGeminiKey(pauseMs = 1) })
        assertTrue(asked > 2)
        assertFalse(runBlocking { client { 401 to "{}" }.waitForNewGeminiKey(pauseMs = 1, tries = 3) })
        calls.clear()
        runBlocking { client { 403 to "{}" }.waitForNewGeminiKey(pauseMs = 1) }
        assertEquals(1, calls.size)
    }

    @Test fun `accepts keys whatever they start with`() {
        val new = "AQ.Ab8" + "x".repeat(45)
        val old = "AIza" + "y".repeat(35)
        val unknown = "Zz9_" + "q".repeat(40)
        for (k in listOf(new, old, unknown)) assertEquals(k, ApiKeys.clean(" $k\n"))
        assertEquals(new, ApiKeys.clean("My key is $new. Keep it safe!"))
        assertEquals(unknown, ApiKeys.clean("GEMINI_API_KEY=\"$unknown\""))
        listOf(null, "", "bench press 80 for 8", "short", ApiKeys.GEMINI_PAGE + "?a=" + "b".repeat(20)).forEach { assertNull(it, ApiKeys.clean(it)) }
        assertNull(ApiKeys.find(unknown))
    }

    @Test fun `backup takes over when gemini is down, offline or rejects the key`() {
        for (failure in listOf<() -> Pair<Int, String>>({ 503 to "{}" }, { throw IOException("offline") }, { 403 to "{}" }, { 200 to "{}" })) {
            assertSquat(client { if ("googleapis" in it) failure() else if (it.endsWith("/models")) backupList else backupOk }.ask())
        }
        assertFalse(calls.any { "whisper" in it })
    }

    @Test fun `everything down is reported as unavailable so the words are kept`() {
        val r = client { throw IOException("offline") }.ask()
        assertEquals("Groq: no connection", (r as AiResult.Unavailable).reason)
        assertTrue(client(null, null) { geminiOk }.ask() is AiResult.Unavailable)
    }

    @Test fun `backup alone is enough`() =
        assertSquat(client(gemini = null) { if (it.endsWith("/models")) backupList else backupOk }.ask())

    @Test fun `nonsense from the AI is never logged`() {
        val ids = Catalog.builtIn.map { it.id }.toSet()
        fun parse(s: String) = AiClient.parseReply(s, ids, "t")
        assertNull(parse("no idea"))
        assertNull(parse("""{"sets":[],"reply":null}"""))
        assertNull(parse("""{"sets":[{"exercise_id":"flying","weight_kg":10,"reps":5}]}"""))
        assertNull(parse("""{"sets":[{"exercise_id":"squat","weight_kg":9000,"reps":5}]}"""))
        assertNull(parse("""{"sets":[{"exercise_id":"squat","weight_kg":100}]}"""))
        assertEquals("You did 5.", parse("""{"sets":[],"reply":"You did 5."}""")?.reply)
    }

    @Test fun `ranking skips retired and non-chat models`() {
        assertEquals(
            listOf("gemini-3.5-flash-lite", "gemini-3.8-flash", "gemini-4-pro"),
            ModelRanking.gemini(listOf("models/gemini-4-pro", "models/gemini-3.8-flash", "models/gemini-3.5-flash-lite", "models/gemini-2.5-flash", "models/gemini-embedding-1", "models/gemini-3.5-flash-image")),
        )
    }
}
