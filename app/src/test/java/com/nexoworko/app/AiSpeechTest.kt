package com.nexoworko.app

import com.nexoworko.app.ai.AiSpeech
import com.nexoworko.app.voice.Persona
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.IOException
import java.util.Base64

class AiSpeechTest {
    @get:Rule val tmp = TemporaryFolder()
    private val sent = mutableListOf<String>()
    private var clock = 1_000_000L
    private val samples = ByteArray(4800) { it.toByte() }
    private val ok = 200 to """{"status":"completed","steps":[{"type":"thought"},{"type":"model_output","content":[{"type":"text","text":"x"},{"type":"audio","data":"${Base64.getEncoder().encodeToString(samples)}"}]}]}"""

    private fun speech(key: String? = "k", reply: (String) -> Pair<Int, String>) = AiSpeech({ key }, tmp.root, OkHttpClient.Builder().addInterceptor { chain ->
        val body = Buffer().also { chain.request().body!!.writeTo(it) }.readUtf8()
        sent += body
        val (code, answer) = reply(body)
        Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(code).message("x").body(answer.toResponseBody("application/json".toMediaType())).build()
    }.build()) { clock }

    private fun AiSpeech.get(text: String = "Hello", tone: String = "soft") = runBlocking { fetch(text, "Kore", tone) }

    @Test fun `a sentence is fetched once and kept as a sound file`() {
        val s = speech { ok }
        val f = s.get()!!
        assertEquals("RIFF", String(f.readBytes(), 0, 4))
        assertEquals(44 + samples.size, f.readBytes().size)
        assertEquals(f, s.get())
        assertEquals(1, sent.size)
        s.get(tone = "")
        assertEquals(2, sent.size)
        assertTrue("\"store\":false" in sent[0] && "\"style\":\"soft\"" in sent[0] && "{\"voice\":\"Kore\"}" in sent[0])
        assertFalse("annotations" in sent[1])
        assertTrue(tmp.root.listFiles()!!.none { it.name.endsWith(".part") })
    }

    @Test fun `a full quota tries the other model and then rests for a while`() {
        val s = speech { 429 to "{}" }
        assertNull(s.get())
        assertEquals(2, sent.size)
        assertFalse(s.ready)
        assertNotNull(s.problem.value)
        s.get("Other")
        assertEquals(2, sent.size)
        clock += 16 * 60_000L
        assertTrue(s.ready)
    }

    @Test fun `without quota only what is kept can be read, and a refusal is not repeated`() {
        var full = false
        val s = speech { if (full) 429 to "{}" else if ("rude" in it) 200 to """{"status":"failed","steps":[]}""" else ok }
        s.get("Kept"); s.get("rude"); val asked = sent.size
        assertNull(s.get("rude")); assertEquals(asked, sent.size)
        assertFalse(s.within("rude", "Kore", "soft")); assertTrue(s.within("New", "Kore", "soft"))
        full = true; s.get("Other")
        assertTrue(s.within("Kept", "Kore", "soft")); assertFalse(s.within("New", "Kore", "soft"))
    }

    @Test fun `recordings from the cache are moved and not fetched again`() {
        val s = speech { ok }
        val f = s.get()!!
        val folder = java.io.File(tmp.root, "kept")
        assertEquals(folder, AiSpeech.kept(folder, tmp.root))
        assertFalse(f.exists()); assertTrue(java.io.File(folder, f.name).exists())
        assertEquals(folder, AiSpeech.kept(folder, java.io.File(tmp.root, "none")))
    }

    @Test fun `a second model that works is kept, and clears the way`() {
        val s = speech { if ("flash-lite" in it) 429 to "{}" else ok }
        assertNotNull(s.get())
        assertTrue(s.ready)
        assertNull(s.problem.value)
        s.get("Other")
        assertEquals(3, sent.size)
    }

    @Test fun `a bad key, no network and no sound end in the phone's voice`() {
        val bad = speech { 400 to """[{"error":{"details":[{"reason":"API_KEY_INVALID"}]}}]""" }
        assertNull(bad.get()); assertEquals(1, sent.size); assertFalse(bad.ready)
        bad.reset(); assertTrue(bad.ready)
        assertNull(speech { throw IOException() }.get("b"))
        val mute = speech { 200 to """{"status":"failed","steps":[]}""" }
        assertNull(mute.get("c")); assertTrue(mute.ready)
        assertFalse(speech(key = null) { ok }.ready)
    }

    @Test fun `everybody has AI voices, and only characters a tone`() = Persona.choices.forEach {
        assertEquals(3, AiSpeech.voices(it).distinct().size)
        assertEquals(it.chatty, AiSpeech.tone(it).isNotEmpty())
    }
}
