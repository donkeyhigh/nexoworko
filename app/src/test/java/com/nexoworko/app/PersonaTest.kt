package com.nexoworko.app

import com.nexoworko.app.ai.AiClient
import com.nexoworko.app.data.VoiceLanguage
import com.nexoworko.app.voice.Moment
import com.nexoworko.app.voice.Persona
import com.nexoworko.app.voice.Voices
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class PersonaTest {
    @Test fun `characters always have something new to say, and the plain ones keep quiet`() {
        for (p in Persona.choices) for (m in Moment.entries - listOf(Moment.BACK, Moment.LEGS)) {
            if (!p.chatty) { assertEquals("", p.line(m)); continue }
            assertTrue("$p $m", (p.honest || p.lines(m).size >= 2) && p.lines(m).all { it.length in 5..90 })
            var before = ""
            repeat(50) { val now = p.line(m, before, Random(it)); assertNotEquals(before, now); before = now }
        }
    }

    @Test fun `finds men and women among the phone's voices`() {
        val google = listOf("en-us-x-sfg-local", "en-us-x-tpf-local", "en-us-x-iom-local", "en-us-x-tpd-local", "en-gb-x-rjs-local", "en-us-language")
        assertEquals("en-us-x-sfg-local", Voices.suited(Persona.WOMAN, google).first())
        assertEquals("en-us-x-tpf-local", Voices.suited(Persona.GIRLFRIEND, google).first())
        assertEquals("en-us-x-tpd-local", Voices.suited(Persona.LIFEGUARD, google).first())
        assertEquals(listOf("en-us-x-iom-local", "en-us-x-tpd-local", "en-gb-x-rjs-local"), Voices.suited(Persona.MAN, google))
        assertEquals(true, Voices.female("en-US-SMTl01")); assertEquals(false, Voices.female("en-US-SMTm00"))
        assertEquals(true, Voices.female("en-us-x-sfg#female_1-local")); assertEquals(false, Voices.female("en-us-default#male_1"))
        assertNull(Voices.female("en-us-language"))
        assertTrue(Voices.suited(Persona.MAN, listOf("en-us-language")).isEmpty())
    }

    @Test fun `the AI plays the part, except where plain words matter`() {
        assertEquals("", AiClient.acting(Persona.MAN))
        val t = AiClient.acting(Persona.BOXER)
        assertTrue("boxer" in t && "pain" in t && "plain" in t)
    }

    @Test fun `only English and Norwegian are left`() = assertEquals(listOf("en-US", "en-GB", "nb-NO"), VoiceLanguage.entries.map { it.tag })
}
