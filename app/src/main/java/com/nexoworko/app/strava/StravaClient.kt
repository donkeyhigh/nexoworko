package com.nexoworko.app.strava

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import kotlinx.serialization.json.Json
import okhttp3.FormBody
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneOffset
import java.util.concurrent.TimeUnit

/** The app the user has made on Strava's page. */
@Serializable
data class StravaKeys(val id: String, val secret: String)

@Serializable
data class StravaTokens(val access: String, val refresh: String, /** Seconds since 1970. */ val expiresAt: Long, /** Shown after connecting. Strava lets nobody keep it. */ @Transient val name: String = "", /** What the user has said yes to. */ val scope: String = "") {
    val canRead get() = StravaClient.READ in scope
}

/** Something done and recorded elsewhere, such as a run. Strava lets nobody keep these, so they are never written to the phone. */
data class StravaActivityInfo(val id: Long, val day: LocalDate, val time: LocalTime, val name: String, val sport: String, val km: Double, val seconds: Int, val pulse: Int?, val device: String)

/** What Strava says about a file it was given. */
@Serializable
data class StravaUpload(val id: Long = 0, val error: String? = null, val status: String? = null, @SerialName("activity_id") val activityId: Long? = null) {
    /** The workout Strava already has for the same time, when that is why it said no. */
    val duplicateOf: Long? get() = error?.takeIf { "duplicate" in it.lowercase() }?.let { Regex("activit(?:y |ies/)(\\d+)").find(it) }?.groupValues?.get(1)?.toLongOrNull()
}

/** Strava said no, and will say so again. */
class StravaRefused(message: String, val code: Int = 0) : Exception(message)
/** The connection is gone, so the user has to connect again. */
class StravaSignedOut : Exception("Connect to Strava again")

/**
 * The few calls the app needs. They block. An [IOException] means that it may work later.
 * Strava moves the API to api-v3.strava.com, which opens on January 4, 2027. This address works until June 1, 2027.
 */
class StravaClient(private val server: () -> String = { SERVER }) {
    private val http = OkHttpClient.Builder().connectTimeout(15, TimeUnit.SECONDS).readTimeout(30, TimeUnit.SECONDS).build()
    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }

    /** The page where the user says yes. The Strava app opens it when it is installed. */
    fun askUrl(keys: StravaKeys, state: String, read: Boolean = false): String = "${server()}/oauth/mobile/authorize".toHttpUrl().newBuilder()
        .addQueryParameter("client_id", keys.id).addQueryParameter("redirect_uri", REDIRECT).addQueryParameter("response_type", "code")
        .addQueryParameter("approval_prompt", "auto").addQueryParameter("scope", if (read) "$SCOPE,$READ" else SCOPE).addQueryParameter("state", state).build().toString()

    fun connect(keys: StravaKeys, code: String, scope: String): StravaTokens = token(keys, "", scope, "grant_type" to "authorization_code", "code" to code)

    /** Strava hands out a new refresh token too, and the old one stops working. */
    fun refresh(keys: StravaKeys, old: StravaTokens): StravaTokens = token(keys, old.name, old.scope, "grant_type" to "refresh_token", "refresh_token" to old.refresh)

    @Serializable private class Athlete(val firstname: String = "", val lastname: String = "")
    @Serializable private class TokenReply(
        @SerialName("access_token") val access: String, @SerialName("refresh_token") val refresh: String, @SerialName("expires_at") val expiresAt: Long, val athlete: Athlete? = null,
    )

    private fun token(keys: StravaKeys, name: String, scope: String, vararg more: Pair<String, String>): StravaTokens {
        val form = FormBody.Builder().add("client_id", keys.id).add("client_secret", keys.secret).apply { more.forEach { (k, v) -> add(k, v) } }.build()
        val r = json.decodeFromString<TokenReply>(call(Request.Builder().url("${server()}/oauth/token").post(form)))
        return StravaTokens(r.access, r.refresh, r.expiresAt, r.athlete?.let { "${it.firstname} ${it.lastname}".trim() } ?: name, scope)
    }

    fun upload(access: String, f: StravaFile): StravaUpload {
        val form = MultipartBody.Builder().setType(MultipartBody.FORM)
            .addFormDataPart("data_type", "json").addFormDataPart("sport_type", f.sport).addFormDataPart("external_id", f.externalId)
            .addFormDataPart("description", f.description).addFormDataPart("trainer", "1")
            .apply { if (f.name.isNotBlank()) addFormDataPart("name", f.name) }
            .addFormDataPart("file", "${f.externalId}.json", f.json.toRequestBody("application/json".toMediaType())).build()
        return json.decodeFromString(call(Request.Builder().url("${server()}/api/v3/uploads").header("Authorization", "Bearer $access").post(form)))
    }

    fun status(access: String, id: Long): StravaUpload = json.decodeFromString(call(Request.Builder().url("${server()}/api/v3/uploads/$id").header("Authorization", "Bearer $access")))

    @Serializable private class Activity(
        val id: Long, val name: String = "", @SerialName("sport_type") val sport: String = "", @SerialName("start_date_local") val start: String, val distance: Double = 0.0,
        @SerialName("moving_time") val moving: Int = 0, @SerialName("average_heartrate") val pulse: Double? = null, @SerialName("device_name") val device: String? = null,
    )

    /** What was done on the days from [from] and before [until]. */
    fun activities(access: String, from: LocalDate, until: LocalDate): List<StravaActivityInfo> {
        val out = mutableListOf<StravaActivityInfo>()
        for (page in 1..5) {
            // A day more on both sides, because the phone may have been in another time zone.
            val url = "${server()}/api/v3/athlete/activities".toHttpUrl().newBuilder()
                .addQueryParameter("after", "${from.minusDays(1).atStartOfDay().toEpochSecond(ZoneOffset.UTC)}").addQueryParameter("before", "${until.plusDays(1).atStartOfDay().toEpochSecond(ZoneOffset.UTC)}")
                .addQueryParameter("page", "$page").addQueryParameter("per_page", "$PAGE").build()
            val list = json.decodeFromString<List<Activity>>(call(Request.Builder().url(url).header("Authorization", "Bearer $access")))
            list.mapTo(out) { a ->
                // Local time, although it ends with a Z.
                val at = LocalDateTime.parse(a.start.removeSuffix("Z"))
                StravaActivityInfo(a.id, at.toLocalDate(), at.toLocalTime(), a.name, a.sport.replace(Regex("(?<=[a-z])(?=[A-Z])"), " "), a.distance / 1000, a.moving, a.pulse?.let { Math.round(it).toInt() }, a.device.orEmpty())
            }
            if (list.size < PAGE) break
        }
        return out.filter { it.day >= from && it.day < until }.distinctBy { it.id }.sortedWith(compareBy({ it.day }, { it.time }))
    }

    fun disconnect(access: String) { call(Request.Builder().url("${server()}/oauth/deauthorize").header("Authorization", "Bearer $access").post(FormBody.Builder().build())) }

    private fun call(request: Request.Builder): String = http.newCall(request.build()).execute().use { r ->
        val body = r.body?.string().orEmpty()
        when {
            r.isSuccessful -> body
            r.code == 401 -> throw StravaSignedOut()
            // Too much at once, or trouble at their end.
            r.code == 429 || r.code >= 500 -> throw IOException("Strava answered ${r.code}")
            r.code == 402 || r.code == 403 -> throw StravaRefused("Strava said no. Check that your Strava subscription is active" + reason(body).let { if (it.isEmpty()) "" else " ($it)" }, r.code)
            else -> throw StravaRefused(reason(body).ifEmpty { "Strava answered ${r.code}" }, r.code)
        }
    }

    @Serializable private class Detail(val resource: String = "", val field: String = "", val code: String = "")
    @Serializable private class Problem(val message: String = "", val error: String? = null, val errors: List<Detail> = emptyList())

    private fun reason(body: String): String = runCatching {
        json.decodeFromString<Problem>(body).let { p -> plain(p.error ?: (listOf(p.message) + p.errors.map { "${it.field} ${it.code}" }).filter { it.isNotBlank() }.joinToString(": ")) }
    }.getOrDefault("")

    companion object {
        const val SERVER = "https://www.strava.com"
        /** Strava allows localhost for every app, and the scheme brings the user back here. */
        const val REDIRECT = "nexoworko://localhost/strava"
        /** To add workouts. */
        const val SCOPE = "activity:write"
        /** To show what Strava has. Asked for only when the user turns that on, and without the ones set to Only You. */
        const val READ = "activity:read"
        private const val PAGE = 100

        /** Strava's messages can have links in them. */
        fun plain(text: String) = text.replace(Regex("<[^>]*>"), "").replace("&quot;", "\"").replace("&#39;", "'").replace("&amp;", "&").replace(Regex("\\s+"), " ").trim().take(200)
    }
}
