package com.nexoworko.app.strava

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import com.nexoworko.app.App
import com.nexoworko.app.MainActivity
import com.nexoworko.app.data.Catalog
import com.nexoworko.app.data.Equipment
import com.nexoworko.app.data.Exercise
import com.nexoworko.app.data.Fasting
import com.nexoworko.app.data.Muscle
import com.nexoworko.app.data.Session
import com.nexoworko.app.data.SetEntry
import com.nexoworko.app.data.WorkoutLog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException
import java.time.YearMonth
import java.util.UUID

/** Whether the app is connected, and as whom. */
data class StravaAccount(val connected: Boolean = false, val name: String = "", val busy: Boolean = false, val problem: String = "", /** May show what is on Strava. */ val canRead: Boolean = false)

/** One month from Strava, as it was at [at]. */
class StravaMonth(val at: Long, val list: List<StravaActivityInfo>)

/** When something is to be sent. Without Android, so it can be tested. */
object StravaRules {
    /** Workouts to send by themselves: over for good, with sets, never sent, and done after [since], when the user turned it on. */
    fun due(now: Long, since: Long, sessions: List<Session>, sets: Map<Long, List<SetEntry>>, sent: Set<Long>): List<Session> =
        open(since, sessions, sets, sent).filter { it.endedAt != null && WorkoutLog.closesAt(it, sets.getValue(it.id)) <= now }

    private fun open(since: Long, sessions: List<Session>, sets: Map<Long, List<SetEntry>>, sent: Set<Long>) =
        sessions.filter { s -> s.id !in sent && sets[s.id]?.let { StravaFile.working(it).isNotEmpty() && WorkoutLog.lastIn(s, it) >= since } == true }

    /** How long until there is something to do, or null. */
    fun wait(now: Long, /** Null when nothing is sent by itself. */ since: Long?, sessions: List<Session>, sets: Map<Long, List<SetEntry>>, posts: List<StravaPost>): Long? {
        val again = posts.filter { it.state == StravaPost.WAITING }.minOfOrNull { it.at + pause(it.tries) - now }
        val next = since?.let { open(it, sessions, sets, posts.map { p -> p.sessionId }.toSet()).minOfOrNull { s -> WorkoutLog.closesAt(s, sets.getValue(s.id)) - now } }
        return listOfNotNull(again, next).minOrNull()?.coerceAtLeast(0)
    }

    /** Longer for every time it did not work. */
    fun pause(tries: Int): Long = when (tries) { 0 -> 0; 1 -> 1; 2 -> 5; 3 -> 15; else -> 60 } * Fasting.MINUTE
}

/**
 * Sends workouts to the user's own Strava, and shows what else is there when the user wants that.
 * Strava's rules: what comes from there is shown only to the user, never reaches an AI, is not mixed with other data or counted in statistics,
 * and is not kept. So it lives in [months] and nowhere else: not in the database, GymData, backups, pictures or the log.
 */
class Strava(private val app: App) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val client = StravaClient { app.prefs.stravaServer ?: StravaClient.SERVER }
    private val working = Mutex()
    private val tokens = Mutex()
    /** Planning a job while it runs would stop it. It plans the next one itself when it is done. */
    @Volatile private var inJob = false

    /** Null until they are read. */
    val posts: StateFlow<Map<Long, StravaPost>?> = app.dao.stravaPosts().map { l -> l.associateBy { it.sessionId } }.stateIn(scope, SharingStarted.Eagerly, null)
    private val _account = MutableStateFlow(StravaAccount())
    val account: StateFlow<StravaAccount> = _account

    init { scope.launch { app.secrets.stravaTokens?.let { t -> _account.value = StravaAccount(true, t.name, canRead = t.canRead) } } }

    fun keys(): StravaKeys? = app.secrets.stravaKeys

    // ---- The connection --------------------------------------------------------------------------------------------------

    /** Opens Strava, where the user says yes. */
    fun ask(keys: StravaKeys, read: Boolean = false): Intent {
        val state = UUID.randomUUID().toString()
        app.secrets.stravaKeys = keys
        app.secrets.stravaState = state
        return Intent(Intent.ACTION_VIEW, Uri.parse(client.askUrl(keys, state, read)))
    }

    fun answered(uri: Uri): Job = scope.launch {
        val state = app.secrets.stravaState
        // Any app can send something here. Only an answer to what was just asked counts.
        if (state == null || uri.getQueryParameter("state") != state) return@launch
        app.secrets.stravaState = null
        val keys = keys() ?: return@launch
        val code = uri.getQueryParameter("code")
        val scopes = uri.getQueryParameter("scope").orEmpty()
        val before = _account.value
        // What went wrong with asking for more does not end a connection that works.
        fun not(problem: String) = if (before.connected) before.copy(problem = problem) else StravaAccount(problem = problem)
        // Saying no to more leaves what was there.
        if (before.connected && (code == null || StravaClient.SCOPE !in scopes)) { _account.value = before.copy(problem = "Strava did not give access to your activities"); return@launch }
        _account.value = when {
            code == null -> StravaAccount(problem = "Strava was not connected. You said no, or Strava did")
            StravaClient.SCOPE !in scopes -> StravaAccount(problem = "Leave the box for uploading activities checked, and try again")
            else -> {
                if (!before.connected) _account.value = StravaAccount(busy = true)
                try {
                    val t = client.connect(keys, code, scopes)
                    app.secrets.stravaTokens = t
                    // Access to read is only asked for when the user wants to see it.
                    app.prefs.update { it.copy(stravaShow = t.canRead) }
                    StravaAccount(true, t.name, canRead = t.canRead, problem = if (before.connected && !t.canRead) "Strava did not give access to your activities" else "")
                } catch (e: StravaSignedOut) {
                    not("Strava does not know that Client ID and Client Secret")
                } catch (e: StravaRefused) {
                    not(e.message.orEmpty())
                } catch (e: Exception) {
                    not("Could not reach Strava. Try again")
                }
            }
        }
        // What was waiting when the connection was lost.
        if (_account.value.connected) { work(); plan() }
    }

    fun disconnect(): Job = scope.launch {
        // Not while the tokens are being renewed, or the new ones would be stored afterwards.
        val old = tokens.withLock { app.secrets.stravaTokens.also { signOut(""); app.secrets.stravaKeys = null } }
        app.prefs.update { it.copy(stravaAuto = false, stravaShow = false) }
        working.withLock {
            // That a workout was sent is the user's own. The numbers Strava gave it are not, and go with the connection.
            app.dao.allStravaPosts().forEach {
                val p = it.copy(uploadId = null, activityId = null)
                app.dao.put(if (p.state == StravaPost.WAITING) p.copy(state = StravaPost.FAILED, problem = "Not connected to Strava") else p)
            }
            // Without network the app is still listed under My Apps on Strava, but the tokens are gone from here.
            if (old != null) runCatching { client.disconnect(old.access) }
        }
        plan()
    }

    private fun signOut(problem: String) {
        app.secrets.stravaTokens = null
        months.value = emptyMap()
        _account.value = StravaAccount(problem = problem)
    }

    /** Strava no longer knows the app. Nothing new when the user has just disconnected. */
    private fun lost() { if (app.secrets.stravaTokens != null) signOut("Strava has ended the connection. Connect again") }

    /** Once more with a new token when Strava turns this one down. */
    private suspend fun <T> ask(call: (String) -> T): T {
        val token = access()
        return try { call(token) } catch (e: StravaSignedOut) { call(access(not = token)) }
    }

    /** One that works for some minutes more, and is another than [not]. */
    private suspend fun access(not: String? = null): String = tokens.withLock {
        val t = app.secrets.stravaTokens ?: throw StravaSignedOut()
        if (t.expiresAt - System.currentTimeMillis() / 1000 > 300 && t.access != not) return t.access
        val keys = keys() ?: throw StravaSignedOut()
        val fresh = try { client.refresh(keys, t) } catch (e: StravaRefused) { if (e.code == 400) throw StravaSignedOut() else throw e }
        app.secrets.stravaTokens = fresh
        fresh.access
    }

    // ---- Showing -----------------------------------------------------------------------------------------------------------

    /** In memory only, and fetched again after an hour, so what is deleted on Strava goes away here too. */
    val months = MutableStateFlow<Map<YearMonth, StravaMonth>>(emptyMap())
    /** Why a month is not shown, or empty. */
    val showProblem = MutableStateFlow("")
    private val fetching = Mutex()

    fun hide() {
        app.prefs.update { it.copy(stravaShow = false) }
        months.value = emptyMap()
        showProblem.value = ""
    }

    fun show() { app.prefs.update { it.copy(stravaShow = true) } }

    /** Fetches [month] unless it was just done. */
    suspend fun load(month: YearMonth) = withContext(Dispatchers.IO) {
        fetching.withLock {
            val now = System.currentTimeMillis()
            months.update { m -> m.filterValues { now - it.at < FRESH_MS } }
            if (!_account.value.canRead || !app.prefs.settings.value.stravaShow || month in months.value || month > YearMonth.now()) return@withLock
            showProblem.value = try {
                val list = ask { client.activities(it, month.atDay(1), month.plusMonths(1).atDay(1)) }
                // Turned off or disconnected in the meantime.
                if (_account.value.canRead && app.prefs.settings.value.stravaShow) months.update { it + (month to StravaMonth(now, list)) }
                ""
            } catch (e: StravaSignedOut) {
                lost()
                "Connect to Strava again in Settings"
            } catch (e: StravaRefused) {
                e.message.orEmpty()
            } catch (e: IOException) {
                "Could not reach Strava right now"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                "Strava gave an answer the app does not understand"
            }
        }
    }

    // ---- Sending ---------------------------------------------------------------------------------------------------------

    fun setAuto(on: Boolean) {
        // Only what is done from now on. The log may go back for years.
        if (on) app.prefs.stravaSince = System.currentTimeMillis()
        app.prefs.update { it.copy(stravaAuto = on) }
        scope.launch { plan() }
    }

    private val auto get() = app.prefs.settings.value.stravaAuto && _account.value.connected

    /** The user wants this one sent, now or as soon as there is network. */
    fun send(sessionId: Long): Job = scope.launch {
        val old = app.dao.allStravaPosts().firstOrNull { it.sessionId == sessionId }
        if (old?.state == StravaPost.WAITING) return@launch
        app.dao.put(StravaPost(sessionId, StravaPost.WAITING, activityId = old?.activityId, at = System.currentTimeMillis()))
        work(); plan()
    }

    /** The user has ended these workouts, so there is no need to wait for more sets. */
    suspend fun finished(ids: List<Long>) {
        if (!auto) return
        val sent = app.dao.allStravaPosts().map { it.sessionId }
        val sets = app.dao.allSets().groupBy { it.sessionId }
        val ready = ids.filter { it !in sent && StravaFile.working(sets[it].orEmpty()).isNotEmpty() }
        ready.forEach { app.dao.put(StravaPost(it, StravaPost.WAITING, at = System.currentTimeMillis())) }
        if (ready.isNotEmpty()) scope.launch { work(); plan() }
    }

    /** Sends what waits and what is due. */
    private suspend fun work() = working.withLock {
        if (!_account.value.connected) return@withLock
        val now = System.currentTimeMillis()
        if (auto) {
            val sets = app.dao.allSets().groupBy { it.sessionId }
            StravaRules.due(now, app.prefs.stravaSince, app.dao.allSessions(), sets, app.dao.allStravaPosts().map { it.sessionId }.toSet())
                .forEach { app.dao.put(StravaPost(it.id, StravaPost.WAITING, at = now)) }
        }
        for (p in app.dao.allStravaPosts().filter { it.state == StravaPost.WAITING }) if (!sendOne(p)) break
    }

    /** False when there is no point in trying the next one now. */
    private suspend fun sendOne(waiting: StravaPost): Boolean {
        var p = waiting
        suspend fun store(to: StravaPost) { p = to.copy(at = System.currentTimeMillis()); app.dao.put(p) }
        val s = app.dao.allSessions().firstOrNull { it.id == p.sessionId }
        val sets = app.dao.allSets().filter { it.sessionId == p.sessionId }
        val own = app.dao.allCustomExercises().associate { it.id to Catalog.custom(it.id, it.name, Muscle.entries.firstOrNull { m -> m.name == it.muscle } ?: Muscle.FULL_BODY, Equipment.entries.firstOrNull { e -> e.name == it.equipment } ?: Equipment.BARBELL) }
        val known: Map<String, Exercise> = Catalog.builtIn.associateBy { it.id } + own
        val file = s?.let { StravaFile.of(it, sets, known::get) }
        if (file == null) { app.dao.deleteStravaPost(p.sessionId); return true }
        try {
            var up = p.uploadId?.let { id -> ask { client.status(it, id) } }
            if (up == null) {
                up = ask { client.upload(it, file) }
                store(p.copy(uploadId = up.id, print = StravaFile.print(s, sets)))
            }
            var left = 15
            while (up!!.activityId == null && up.error == null && left-- > 0) { delay(1500); up = ask { client.status(it, p.uploadId!!) } }
            val twin = up.duplicateOf
            when {
                up.activityId != null -> store(p.copy(state = StravaPost.SENT, activityId = up.activityId, problem = "", tries = 0))
                twin != null && twin == p.activityId -> store(p.copy(state = StravaPost.FAILED, uploadId = null, problem = "Strava still has the old one. Delete it there first"))
                // It arrived last time too, but the answer got lost.
                twin != null -> store(p.copy(state = StravaPost.SENT, activityId = twin, problem = "", tries = 0))
                up.error != null -> store(p.copy(state = StravaPost.FAILED, uploadId = null, problem = StravaClient.plain(up.error!!)))
                else -> store(p.copy(tries = p.tries + 1))
            }
            return true
        } catch (e: CancellationException) {
            throw e
        } catch (e: StravaSignedOut) {
            lost()
            // It goes on waiting, and is sent when the user has connected again.
            store(p)
        } catch (e: StravaRefused) {
            store(p.copy(state = StravaPost.FAILED, uploadId = null, problem = e.message.orEmpty()))
            return true
        } catch (e: IOException) {
            store(p.copy(tries = p.tries + 1))
        } catch (e: Exception) {
            store(p.copy(state = StravaPost.FAILED, problem = "Strava gave an answer the app does not understand"))
            return true
        }
        return false
    }

    // ---- Later -------------------------------------------------------------------------------------------------------------

    /** Lets Android wake the app when there is something to send and a network to send it on. */
    suspend fun plan() {
        if (inJob || working.isLocked) return
        val jobs = app.getSystemService(JobScheduler::class.java)
        val wait = if (app.secrets.stravaTokens == null) null else StravaRules.wait(
            System.currentTimeMillis(), app.prefs.stravaSince.takeIf { app.prefs.settings.value.stravaAuto },
            app.dao.allSessions(), app.dao.allSets().groupBy { it.sessionId }, app.dao.allStravaPosts(),
        )
        if (wait == null) { jobs.cancel(JOB); return }
        jobs.schedule(
            JobInfo.Builder(JOB, ComponentName(app, StravaJob::class.java)).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setMinimumLatency(wait).setPersisted(true).build(),
        )
    }

    internal fun run(done: () -> Unit): Job {
        inJob = true
        return scope.launch {
            try {
                app.secrets.stravaTokens?.let { if (!_account.value.connected) _account.value = StravaAccount(true, it.name, canRead = it.canRead) }
                // Ends a workout nobody finished, which is what makes it due.
                if (!app.visible) withContext(Dispatchers.Main) { app.gym.returned() }.join()
                work()
            } finally {
                done()
                inJob = false
            }
            plan()
        }
    }

    internal fun interrupted() { inJob = false }

    private companion object {
        const val JOB = 4711
        const val FRESH_MS = 60 * Fasting.MINUTE
    }
}

/** Runs when there is network and something to send. */
class StravaJob : JobService() {
    private var job: Job? = null

    override fun onStartJob(params: JobParameters): Boolean {
        job = (application as App).strava.run { jobFinished(params, false) }
        return true
    }

    /** Android wants the time back, or the network went away. */
    override fun onStopJob(params: JobParameters): Boolean {
        job?.cancel()
        (application as App).strava.interrupted()
        return true
    }
}

/** Where Strava sends the user back to. It shows nothing itself. */
class StravaActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        intent.data?.let { (application as App).strava.answered(it) }
        startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        finish()
    }
}
