package com.nexoworko.app.data

import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.encodeToString
import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.nexoworko.app.BuildConfig
import com.nexoworko.app.strava.StravaKeys
import com.nexoworko.app.strava.StravaTokens
import com.nexoworko.app.voice.Persona
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

enum class BackupProvider(val label: String, val baseUrl: String) {
    GROQ("Groq", "https://api.groq.com/openai/v1"),
    OPENROUTER("OpenRouter", "https://openrouter.ai/api/v1"),
    OPENAI("OpenAI", "https://api.openai.com/v1"),
}

data class Settings(
    /** Off only takes the sound away. What the voice would say is still written. */
    val speak: Boolean = true,
    /** The sounds for records. The voice needs them on, so there is one switch for the voice and one for everything. */
    val sounds: Boolean = true,
    val persona: Persona = Persona.WOMAN,
    /** Which of the phone's suitable voices, counted from the best. */
    val voiceTurn: Int = 0,
    /** Google's AI voices instead of the phone's. */
    val aiVoice: Boolean = false,
    val volumeKeyMic: Boolean = true,
    /** Open the microphone by itself when the rest is over. */
    val handsFree: Boolean = true,
    val weightUnit: WeightUnit = WeightUnit.KG,
    val distanceUnit: DistanceUnit = DistanceUnit.METRIC,
    val restSeconds: Int = 90,
    /** Rest after a set that is logged without a started workout too, from the start screen or a widget. */
    val restAnywhere: Boolean = true,
    /** LOG IT on the left side of the other buttons. On the right it is under the thumb of a right hand. */
    val logLeft: Boolean = false,
    val barWeight: Double = 20.0,
    /** Only what can be done with the equipment under My equipment. */
    val onlyMine: Boolean = false,
    val celebrate: Boolean = true,
    /** Off silences every notification. The choices below are kept for when it is turned on again. */
    val notifications: Boolean = true,
    /** Tell when the rest is over and the app is not on screen. */
    val restNotice: Boolean = true,
    /** On training days. */
    val remindersOn: Boolean = false,
    /** After [inactivityDays] without a workout. */
    val nudgeOn: Boolean = false,
    /** ISO weekdays, Monday = 1. */
    val trainingDays: Set<Int> = setOf(1, 3, 5),
    val reminderMinute: Int = 17 * 60,
    val inactivityDays: Int = 4,
    val weeklyReport: Boolean = true,
    /** Last month in short, on the first. */
    val monthlyReport: Boolean = true,
    /** Hours to fast. */
    val fastGoal: Int = 16,
    /** Say so when a fast reaches the goal. */
    val fastNotice: Boolean = true,
    /** The running workout as a notification with buttons, also on the lock screen. */
    val lockScreen: Boolean = true,
    /** The app itself on top of the lock screen while a workout runs. */
    val overLock: Boolean = false,
    /** Copy the app's calendar to one of its own among the calendars on the phone. */
    val calendarSync: Boolean = false,
    /** Send workouts to Strava when they are over. */
    val stravaAuto: Boolean = false,
    /** Show what Strava has in the calendar. */
    val stravaShow: Boolean = false,
    val backupUri: String? = null,
    val backupProvider: BackupProvider = BackupProvider.GROQ,
)

class Prefs(context: Context) {
    private val p = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    /** Written when the user says yes to the voice for adults. It stays on this phone, so a restored app has to ask again. */
    private val agreed = File(context.noBackupFilesDir, "adult")
    /** The voice for adults came with a restored app, and nobody has said yes to it on this phone. */
    val asksAgain = MutableStateFlow(p.getString("persona", null) == Persona.RUDE.name && !agreed.exists())
    fun agree() { runCatching { agreed.createNewFile() } }

    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<Settings> = _settings

    init { follow(_settings.value) }

    /** The last month that began with a report, as "2027-01". */
    var monthTold: String
        get() = p.getString("monthTold", null).orEmpty()
        set(value) { p.edit().putString("monthTold", value).apply() }

    /** When the last goal that needs no more telling was reached. */
    /** Whether the exercises on the start screen are open, as the switch was left. */
    var expanded: Boolean
        get() = p.getBoolean("expanded", true)
        set(value) { p.edit().putBoolean("expanded", value).apply() }
    var fastTold: Long
        get() = p.getLong("fastTold", 0)
        set(value) { p.edit().putLong("fastTold", value).apply() }

    /** When the running rest ends and how many seconds it is in all. The widgets count down to it, also after Android has closed the app. */
    var rest: Pair<Long, Int>?
        get() = p.getLong("restEndsAt", 0).takeIf { it > System.currentTimeMillis() }?.let { it to p.getInt("restTotal", 0) }
        set(value) { p.edit().putLong("restEndsAt", value?.first ?: 0).putInt("restTotal", value?.second ?: 0).apply() }

    /** What was logged last and when, so a widget can take it back. */
    var logged: Pair<Long, List<Long>>?
        get() = p.getString("logged", null)?.split(",")?.mapNotNull(String::toLongOrNull)?.takeIf { it.size > 1 }?.let { it.first() to it.drop(1) }
        set(value) { p.edit().putString("logged", value?.let { (at, ids) -> (listOf(at) + ids).joinToString(",") }).apply() }

    /** The sets removed last, so they can be put back. */
    var removed: Removed?
        get() = p.getString("removed", null)?.let { runCatching { Json.decodeFromString<Removed>(it) }.getOrNull() }?.takeIf { it.fresh(System.currentTimeMillis()) }
        set(value) { p.edit().putString("removed", value?.let { Json.encodeToString(it) }).apply() }

    /** When sending to Strava by itself was turned on. Older workouts stay here. */
    var stravaSince: Long
        get() = p.getLong("stravaSince", 0)
        set(value) { p.edit().putLong("stravaSince", value).apply() }

    /** Another server instead of Strava, for tests with a debug build. */
    var stravaServer: String?
        get() = if (BuildConfig.DEBUG) p.getString("stravaServer", null) else null
        set(value) { p.edit().putString("stravaServer", value).apply() }

    private fun follow(s: Settings) { Units.weight = s.weightUnit; Units.distance = s.distanceUnit }

    private inline fun <reified T : Enum<T>> enum(key: String, default: T): T =
        enumValues<T>().firstOrNull { it.name == p.getString(key, null) } ?: default

    private fun load(): Settings {
        val d = Settings()
        return Settings(
            speak = p.getBoolean("speak", d.speak),
            sounds = p.getBoolean("sounds", d.sounds),
            persona = (if (p.getString("persona", null) == "LIFEGUARD") Persona.DUDE else enum("persona", d.persona)).let { if (it == Persona.COACH || it == Persona.RUDE && !agreed.exists()) d.persona else it },
            voiceTurn = p.getInt("voiceTurn", d.voiceTurn),
            aiVoice = p.getBoolean("aiVoice", d.aiVoice),
            volumeKeyMic = p.getBoolean("volumeKeyMic", d.volumeKeyMic),
            handsFree = p.getBoolean("handsFree", d.handsFree),
            weightUnit = enum("weightUnit", d.weightUnit),
            distanceUnit = enum("distanceUnit", d.distanceUnit),
            restSeconds = p.getInt("restSeconds", d.restSeconds),
            restAnywhere = p.getBoolean("restAnywhere", d.restAnywhere),
            logLeft = p.getBoolean("logLeft", d.logLeft),
            barWeight = p.getFloat("barWeight", d.barWeight.toFloat()).toDouble(),
            onlyMine = p.getBoolean("onlyMine", d.onlyMine),
            celebrate = p.getBoolean("celebrate", d.celebrate),
            notifications = p.getBoolean("notifications", d.notifications),
            restNotice = p.getBoolean("restNotice", d.restNotice),
            remindersOn = p.getBoolean("remindersOn", d.remindersOn),
            // It used to come with the reminders, with 0 days for off.
            nudgeOn = p.getBoolean("nudgeOn", p.getBoolean("remindersOn", d.remindersOn) && p.getInt("inactivityDays", d.inactivityDays) > 0),
            trainingDays = p.getString("trainingDays", null)?.split(",")?.mapNotNull { it.toIntOrNull() }?.toSet() ?: d.trainingDays,
            reminderMinute = p.getInt("reminderMinute", d.reminderMinute),
            inactivityDays = p.getInt("inactivityDays", d.inactivityDays).takeIf { it > 0 } ?: d.inactivityDays,
            weeklyReport = p.getBoolean("weeklyReport", d.weeklyReport),
            monthlyReport = p.getBoolean("monthlyReport", d.monthlyReport),
            fastGoal = p.getInt("fastGoal", d.fastGoal),
            fastNotice = p.getBoolean("fastNotice", d.fastNotice),
            lockScreen = p.getBoolean("lockScreen", d.lockScreen),
            overLock = p.getBoolean("overLock", d.overLock),
            calendarSync = p.getBoolean("calendarSync", d.calendarSync),
            stravaShow = p.getBoolean("stravaShow", d.stravaShow),
            stravaAuto = p.getBoolean("stravaAuto", d.stravaAuto),
            backupUri = p.getString("backupUri", null),
            backupProvider = enum("backupProvider", d.backupProvider),
        )
    }

    fun update(change: (Settings) -> Settings) {
        val s = change(_settings.value)
        p.edit()
            .putBoolean("speak", s.speak)
            .putBoolean("sounds", s.sounds)
            .putString("persona", s.persona.name)
            .putInt("voiceTurn", s.voiceTurn)
            .putBoolean("aiVoice", s.aiVoice)
            .putBoolean("volumeKeyMic", s.volumeKeyMic)
            .putBoolean("handsFree", s.handsFree)
            .putString("weightUnit", s.weightUnit.name)
            .putString("distanceUnit", s.distanceUnit.name)
            .putInt("restSeconds", s.restSeconds)
            .putBoolean("restAnywhere", s.restAnywhere)
            .putBoolean("logLeft", s.logLeft)
            .putFloat("barWeight", s.barWeight.toFloat())
            .putBoolean("onlyMine", s.onlyMine)
            .putBoolean("celebrate", s.celebrate)
            .putBoolean("notifications", s.notifications)
            .putBoolean("restNotice", s.restNotice)
            .putBoolean("remindersOn", s.remindersOn)
            .putBoolean("nudgeOn", s.nudgeOn)
            .putString("trainingDays", s.trainingDays.sorted().joinToString(","))
            .putInt("reminderMinute", s.reminderMinute)
            .putInt("inactivityDays", s.inactivityDays)
            .putBoolean("weeklyReport", s.weeklyReport)
            .putBoolean("monthlyReport", s.monthlyReport)
            .putInt("fastGoal", s.fastGoal)
            .putBoolean("fastNotice", s.fastNotice)
            .putBoolean("lockScreen", s.lockScreen)
            .putBoolean("overLock", s.overLock)
            .putBoolean("calendarSync", s.calendarSync)
            .putBoolean("stravaShow", s.stravaShow)
            .putBoolean("stravaAuto", s.stravaAuto)
            .putString("backupUri", s.backupUri)
            .putString("backupProvider", s.backupProvider.name)
            .apply()
        follow(s)
        _settings.value = s
    }
}

/** API keys, encrypted at rest and excluded from Android's cloud backup. */
class Secrets(private val context: Context) {
    private val store: SharedPreferences? by lazy {
        // A restored or damaged keystore makes the old file unreadable; start clean and let the user paste the key again.
        runCatching { open() }.recoverCatching {
            context.deleteSharedPreferences("secrets")
            open()
        }.getOrNull()
    }

    private fun open() = EncryptedSharedPreferences.create(
        context,
        "secrets",
        MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
    )

    private fun get(key: String) = runCatching { store?.getString(key, null) }.getOrNull()?.takeIf { it.isNotBlank() }

    var gemini: String?
        get() = get("gemini")
        set(value) { store?.edit()?.putString("gemini", value?.trim())?.apply() }

    private inline fun <reified T> read(key: String): T? = get(key)?.let { runCatching { Json.decodeFromString<T>(it) }.getOrNull() }
    /** Written at once: Strava's old token is dead as soon as there is a new one. */
    private inline fun <reified T> write(key: String, value: T?) { store?.edit()?.putString(key, value?.let { Json.encodeToString(it) })?.commit() }

    var stravaKeys: StravaKeys?
        get() = read("stravaKeys")
        set(value) = write("stravaKeys", value)
    var stravaTokens: StravaTokens?
        get() = read("stravaTokens")
        set(value) = write("stravaTokens", value)
    /** What the answer from Strava has to have with it. */
    var stravaState: String?
        get() = get("stravaState")
        set(value) { store?.edit()?.putString("stravaState", value)?.commit() }

    fun backupKey(p: BackupProvider) = get("backup_${p.name}")
    fun setBackupKey(p: BackupProvider, value: String?) { store?.edit()?.putString("backup_${p.name}", value?.trim())?.apply() }
}
