package com.nexoworko.app

import com.nexoworko.app.ai.Manual
import com.nexoworko.app.data.Backup
import com.nexoworko.app.data.Catalog
import com.nexoworko.app.data.Equipment
import com.nexoworko.app.data.Exercise
import com.nexoworko.app.data.Fasting
import com.nexoworko.app.data.GymDatabase
import com.nexoworko.app.data.Muscle
import com.nexoworko.app.data.Session
import com.nexoworko.app.data.SetEntry
import com.nexoworko.app.data.SetType
import com.nexoworko.app.data.Settings
import com.nexoworko.app.strava.StravaClient
import com.nexoworko.app.strava.StravaExercises
import com.nexoworko.app.strava.StravaFile
import com.nexoworko.app.strava.StravaKeys
import com.nexoworko.app.strava.StravaPost
import com.nexoworko.app.strava.StravaRefused
import com.nexoworko.app.strava.StravaRules
import com.nexoworko.app.strava.StravaSignedOut
import com.nexoworko.app.strava.StravaTokens
import com.nexoworko.app.strava.StravaUpload
import com.nexoworko.app.ui.line
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.concurrent.thread

class StravaTest {
    private val oslo = ZoneId.of("Europe/Oslo")
    private val start = Instant.parse("2027-01-15T17:00:00Z").toEpochMilli()
    private val own = Catalog.custom("custom-1", "Cable Thing", Muscle.BACK, Equipment.CABLE)
    private val exercises = Catalog.builtIn.associateBy { it.id } + (own.id to own)
    private fun set(id: String, kg: Double = 0.0, reps: Int = 0, seconds: Int = 0, km: Double = 0.0, warmup: Boolean = false, marks: Int = 0, at: Long = start, session: Long = 1) =
        SetEntry(0, session, id, kg, reps, seconds, km, warmup, at, marks)
    private val session = Session(1, start, start + 50 * Fasting.MINUTE, name = "Push", fasted = true)
    private fun file(vararg sets: SetEntry, s: Session = session) = StravaFile.of(s, sets.toList(), exercises::get, oslo)
    private fun StravaFile.root() = Json.parseToJsonElement(json).jsonObject
    private fun JsonObject.text(key: String) = get(key)?.jsonPrimitive?.content

    // ---- What is sent ------------------------------------------------------------------------------------------------

    /** Everything Strava lists, copied from developers.strava.com/docs/uploads on January 2, 2027. */
    private val listed = File("src/test/resources/strava-exercises.txt").readText().split(Regex("\\s+")).filter { it.isNotEmpty() }.toSet()

    @Test fun `every exercise has a name Strava knows`() {
        assertTrue(listed.size > 500)
        Catalog.builtIn.forEach { assertTrue("${it.id} ${StravaExercises.type(it)}", StravaExercises.type(it) in listed) }
        // One that is added to the catalog later needs a line in the list too.
        val closest = Catalog.builtIn.filter { !StravaExercises.exact(it) }.map { it.id }
        assertTrue("only the closest name: $closest", closest.size < 25)
        Muscle.entries.forEach { assertTrue(StravaExercises.type(Catalog.custom("x", "X", it, Equipment.CABLE)) in listed) }
        assertTrue(StravaExercises.type(null) in listed)
    }

    @Test fun `a workout becomes what Strava asks for`() {
        val f = file(set("bench-press", 20.0, 10, warmup = true), set("bench-press", 82.5, 8), set("plank", seconds = 60), set("treadmill", seconds = 600, km = 1.5), set("push-up", reps = 12))!!
        val root = f.root()
        assertEquals(listOf("1.0", "2027-01-15T17:00:00Z", "3600", "3000"), listOf("version", "start_time", "utc_offset", "elapsed_time").map { root.text(it) })
        val sets = root.getValue("sets").jsonArray.map { it.jsonObject }
        assertEquals("warm-ups stay here", listOf("BARBELL_BENCH_PRESS", "PLANK_GENERIC", "RUNNING", "PUSH_UP_GENERIC"), sets.map { it.text("exercise_type") })
        assertEquals(mapOf("exercise_type" to "BARBELL_BENCH_PRESS", "repetitions" to "8", "weight" to "82.5"), sets[0].mapValues { it.value.jsonPrimitive.content })
        assertEquals(listOf("600", "1500.0", null), listOf("duration", "distance", "weight").map { sets[2].text(it) })
        assertEquals(listOf("Push", "WeightTraining", "nexoworko-1-$start"), listOf(f.name, f.sport, f.externalId))
        assertFalse("fasting is nobody's business", "fast" in (f.json + f.description).lowercase())
        assertEquals("Workout", file(set("treadmill", seconds = 600))!!.sport)
        assertNull(file(set("bench-press", 20.0, 10, warmup = true)))
        assertNull(file())
    }

    @Test fun `the text has only what gets lost`() {
        assertEquals("Logged with nexoworko", file(set("bench-press", 80.0, 8))!!.description)
        val d = file(set("bench-press", 80.0, 8), set("bench-press", 80.0, 6, marks = SetType.FAILURE.bit), set("squat", 100.0, 5), set("custom-1", 30.0, 12))!!.description
        assertEquals("Bench Press: 80 kg × 8, 80 kg × 6 (failure)\nCable Thing: 30 kg × 12\nLogged with nexoworko", d)
    }

    @Test fun `a run logged afterwards starts when it began`() {
        val quick = Session(1, start, start)
        val root = file(set("treadmill", seconds = 1800), s = quick)!!.root()
        assertEquals(listOf("2027-01-15T16:30:00Z", "1800"), listOf(root.text("start_time"), root.text("elapsed_time")))
        assertEquals("60", file(set("squat", 60.0, 5), s = quick)!!.root().text("elapsed_time"))
    }

    @Test fun `a change shows, and a warm-up is none`() {
        val sets = listOf(set("squat", 60.0, 5))
        val print = StravaFile.print(session, sets)
        assertEquals(print, StravaFile.print(session.copy(fasted = false), sets + set("squat", 20.0, 5, warmup = true)))
        assertNotEquals(print, StravaFile.print(session, listOf(set("squat", 60.0, 6))))
        assertNotEquals(print, StravaFile.print(session.copy(name = "Legs"), sets))
    }

    // ---- When it is sent ---------------------------------------------------------------------------------------------

    @Test fun `nothing is sent or fetched by itself until it is turned on`() {
        assertFalse(Settings().stravaAuto)
        assertFalse(Settings().stravaShow)
        assertNull(StravaRules.wait(start, null, listOf(session), mapOf(1L to listOf(set("squat", 60.0, 5))), emptyList()))
    }

    @Test fun `a workout is due when its list closes`() {
        val sets = mapOf(1L to listOf(set("squat", 60.0, 5, at = start + 40 * Fasting.MINUTE)), 2L to listOf(set("squat", 20.0, 5, warmup = true, session = 2)))
        val all = listOf(session, Session(2, start, start + 1), Session(3, start, start + 1))
        // The end is ten minutes after the last set, so the last set counts.
        val closes = start + 40 * Fasting.MINUTE + 3 * Fasting.HOUR
        fun due(now: Long, since: Long = start, sent: Set<Long> = emptySet()) = StravaRules.due(now, since, all, sets, sent).map { it.id }
        assertEquals(emptyList<Long>(), due(closes - 1))
        assertEquals(listOf(1L), due(closes))
        assertEquals("sent already", emptyList<Long>(), due(closes, sent = setOf(1)))
        assertEquals("from before it was turned on", emptyList<Long>(), due(closes, since = closes))
        assertEquals("still running", emptyList<Long>(), StravaRules.due(closes, start, listOf(session.copy(endedAt = null)), sets, emptySet()).map { it.id })
        assertEquals(1000L, StravaRules.wait(closes - 1000, start, all, sets, emptyList()))
        assertEquals(0L, StravaRules.wait(closes + 1000, start, all, sets, emptyList()))
    }

    @Test fun `what did not get through is tried again, less and less often`() {
        fun wait(state: String, tries: Int) = StravaRules.wait(start + Fasting.MINUTE / 2, null, emptyList(), emptyMap(), listOf(StravaPost(1, state, tries = tries, at = start)))
        assertEquals(0L, wait(StravaPost.WAITING, 0))
        assertEquals(Fasting.MINUTE / 2, wait(StravaPost.WAITING, 1))
        assertTrue(wait(StravaPost.WAITING, 9)!! <= Fasting.HOUR)
        assertNull(wait(StravaPost.SENT, 0))
        assertNull(wait(StravaPost.FAILED, 1))
    }

    // ---- Talking to Strava -------------------------------------------------------------------------------------------

    private class Seen(val method: String, val path: String, val query: String, val auth: String?, val body: String)

    /** A small Strava on this machine. */
    private fun <T> strava(answer: (Seen) -> Pair<Int, String>, work: (StravaClient, List<Seen>) -> T): T {
        val seen = CopyOnWriteArrayList<Seen>()
        val server = ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"))
        thread(isDaemon = true) {
            while (true) {
                val socket = try { server.accept() } catch (e: IOException) { return@thread }
                socket.use { x ->
                    val input = x.getInputStream().buffered()
                    fun line(): String = buildString { while (true) { val c = input.read(); if (c < 0 || c == '\n'.code) break; if (c != '\r'.code) append(c.toChar()) } }
                    val (method, target) = line().split(' ')
                    val headers = generateSequence { line().ifEmpty { null } }.associate { it.substringBefore(':').lowercase() to it.substringAfter(':').trim() }
                    val body = input.readNBytes(headers["content-length"]?.toInt() ?: 0).decodeToString()
                    val s = Seen(method, target.substringBefore('?'), target.substringAfter('?', ""), headers["authorization"], body)
                    seen += s
                    val (code, text) = answer(s)
                    x.getOutputStream().write("HTTP/1.1 $code X\r\nContent-Length: ${text.toByteArray().size}\r\nConnection: close\r\n\r\n$text".toByteArray())
                }
            }
        }
        return server.use { work(StravaClient { "http://127.0.0.1:${it.localPort}" }, seen) }
    }

    private val keys = StravaKeys("123", "secret")

    @Test fun `asks for no more than it needs`() {
        val url = StravaClient().askUrl(keys, "abc")
        assertTrue(url, url.startsWith("https://www.strava.com/oauth/mobile/authorize?client_id=123&redirect_uri=nexoworko%3A%2F%2Flocalhost%2Fstrava&"))
        assertTrue(url, "scope=activity%3Awrite&" in url && "state=abc" in url && "secret" !in url)
        assertTrue("scope=activity%3Awrite%2Cactivity%3Aread&" in StravaClient().askUrl(keys, "abc", read = true))
        assertTrue(StravaTokens("", "", 0, scope = "read,activity:write,activity:read").canRead)
        assertFalse(StravaTokens("", "", 0, scope = "read,activity:write").canRead)
    }

    @Test fun `connects and renews`() = strava({ s ->
        200 to if ("refresh_token=r1" in s.body) """{"access_token":"a2","refresh_token":"r2","expires_at":20,"token_type":"Bearer"}"""
        else """{"access_token":"a1","refresh_token":"r1","expires_at":10,"athlete":{"id":1,"firstname":"Kari","lastname":"Nord","weight":null}}"""
    }) { c, seen ->
        val first = c.connect(keys, "code1", "activity:write")
        assertEquals(StravaTokens("a1", "r1", 10, "Kari Nord", "activity:write"), first)
        assertEquals("the name and the access are kept", StravaTokens("a2", "r2", 20, "Kari Nord", "activity:write"), c.refresh(keys, first))
        assertEquals("client_id=123&client_secret=secret&grant_type=authorization_code&code=code1", seen[0].body)
        val stored = Json.encodeToString(first)
        assertFalse("the name may not be kept", "Kari" in stored)
        assertEquals(first.copy(name = ""), Json.decodeFromString<StravaTokens>(stored))
    }

    @Test fun `uploads the file and hears how it went`() = strava({ s ->
        if (s.method == "POST") 201 to """{"id":9000000001,"id_str":"9000000001","external_id":"x.json","error":null,"status":"Your activity is still being processed.","activity_id":null}"""
        else 200 to """{"id":9000000001,"error":null,"status":"Your activity is ready.","activity_id":15000000002}"""
    }) { c, seen ->
        val f = file(set("squat", 60.0, 5))!!
        val up = c.upload("tok", f)
        assertEquals(StravaUpload(9000000001, null, "Your activity is still being processed.", null), up)
        assertEquals(15000000002, c.status("tok", up.id).activityId)
        assertEquals(listOf("/api/v3/uploads", "/api/v3/uploads/9000000001"), seen.map { it.path })
        assertTrue(seen.all { it.auth == "Bearer tok" })
        for (part in listOf("name=\"data_type\"", "name=\"sport_type\"", "WeightTraining", "name=\"name\"", "Push", "filename=\"${f.externalId}.json\"", f.json)) assertTrue(part, part in seen[0].body)
    }

    @Test fun `knows what may work later and what will not`() {
        fun fails(code: Int, body: String = "{}") = strava({ code to body }) { c, _ -> runCatching { c.status("tok", 1) }.exceptionOrNull() }
        assertTrue(fails(401) is StravaSignedOut)
        assertTrue(fails(429) is IOException)
        assertTrue(fails(503, "<html>") is IOException)
        assertTrue(fails(403, """{"message":"Forbidden"}""").let { it is StravaRefused && "subscription" in it.message!! && "Forbidden" in it.message!! })
        assertEquals("Bad Request: data_type invalid", fails(400, """{"message":"Bad Request","errors":[{"resource":"Upload","field":"data_type","code":"invalid"}]}""")?.message)
        assertEquals("Strava answered 404", fails(404, "")?.message)
        assertThrows(IOException::class.java) { StravaClient { "http://127.0.0.1:1" }.status("tok", 1) }
    }

    @Test fun `finds the twin when Strava has it already`() {
        assertEquals(21234316L, StravaUpload(error = "x.json duplicate of activity 21234316").duplicateOf)
        assertEquals(77L, StravaUpload(error = "x.json duplicate of <a href='/activities/77' target='_blank'>Push</a>").duplicateOf)
        assertNull(StravaUpload(error = "The file is broken, see activity 5").duplicateOf)
        assertNull(StravaUpload().duplicateOf)
        assertEquals("x duplicate of Push & more", StravaClient.plain("x duplicate of <a href='/activities/77'>Push</a> &amp;  more"))
    }

    @Test fun `shows what Strava has on its own day`() = strava({ s ->
        200 to if ("page=1" !in s.query) "[]" else """[
            {"id":2,"name":"Evening Run","sport_type":"TrailRun","start_date":"2027-01-31T23:30:00Z","start_date_local":"2027-01-31T18:30:00Z","distance":5230.4,"moving_time":1690,"average_heartrate":150.6,"device_name":"Garmin Forerunner 955","map":{"summary_polyline":"abc"}},
            {"id":1,"name":"Lunch","sport_type":"Ride","start_date_local":"2027-01-03T12:00:00Z","distance":0,"moving_time":600,"average_heartrate":null},
            {"id":3,"name":"Next month","sport_type":"Run","start_date_local":"2027-02-01T00:10:00Z"}]"""
    }) { c, seen ->
        val list = c.activities("tok", LocalDate.of(2027, 1, 1), LocalDate.of(2027, 2, 1))
        assertEquals(listOf(1L, 2L), list.map { it.id })
        assertEquals(LocalDate.of(2027, 1, 31), list[1].day)
        assertEquals("Trail Run · 5.23 km · 28:10 · 151 bpm", list[1].line())
        assertEquals("Garmin has to be named", "Garmin Forerunner 955", list[1].device)
        assertEquals("Ride · 10:00", list[0].line())
        assertEquals(1, seen.size)
    }

    /** Strava's rules forbid keeping this, and showing it to an AI. */
    @Test fun `what comes from Strava is neither stored nor known to the rest`() {
        File("src/main/java").walk().filter { it.extension == "kt" && "StravaActivityInfo" in it.readText() || it.extension == "kt" && "strava.months" in it.readText() }
            .forEach { assertTrue(it.name, it.name in setOf("Strava.kt", "StravaClient.kt", "StravaPage.kt")) }
        assertFalse(Json.encodeToString(Backup(createdAt = 1, sessions = emptyList(), sets = emptyList())).contains("polyline"))
    }

    // ---- The rest ----------------------------------------------------------------------------------------------------

    @Test fun `backups know what was sent, and old ones do not`() {
        val b = Backup(createdAt = 1, sessions = emptyList(), sets = emptyList(), strava = listOf(StravaPost(1, StravaPost.SENT, 2, 3, print = "a", at = 4)))
        assertEquals(b, Json.decodeFromString<Backup>(Json.encodeToString(b)))
        assertTrue(Json.decodeFromString<Backup>("""{"createdAt":1,"sessions":[],"sets":[]}""").strava.isEmpty())
    }

    @Test fun `the migration makes the table Room expects`() {
        fun tables(version: Int) = Json.parseToJsonElement(File("schemas/com.nexoworko.app.data.GymDatabase/$version.json").readText()).jsonObject.getValue("database").jsonObject.getValue("entities").jsonArray
            .map { it.jsonObject }.associateBy { it.getValue("tableName").jsonPrimitive.content }
        assertEquals(tables(12), tables(13) - "strava_posts")
        val sql = tables(13).getValue("strava_posts").getValue("createSql").jsonPrimitive.content.replace("\${TABLE_NAME}", "strava_posts").replace("`", "").replace(" )", ")")
        assertEquals(sql, GymDatabase.STRAVA)
        assertEquals(12 to 13, GymDatabase.FROM_12_TO_13.let { it.startVersion to it.endVersion })
    }

    @Test fun `the app can tell about it`() = assertTrue("under Settings, Strava" in Manual.answer("how do I connect strava?").orEmpty())
}
