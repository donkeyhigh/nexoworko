package com.nexoworko.app.ai

import com.nexoworko.app.data.Exercise
import com.nexoworko.app.data.Kind
import com.nexoworko.app.data.PlanItem
import com.nexoworko.app.data.Units
import com.nexoworko.app.data.WeekDay
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Advice, exercises to look at and maybe a whole week. [week] has all seven days. */
data class CoachReply(val text: String, val week: List<WeekDay>?, val exercises: List<String>)

/** What the coach may know when it answers. */
data class CoachFacts(val injuries: String, val avoid: List<String>, val week: String, val talk: String, val recent: String, /** Null when anything may be used. */ val kit: String? = null, val lacking: Set<String> = emptySet(), /** Nothing has been asked yet, and there is no plan to change. */ val first: Boolean = false)

object Coach {
    @Serializable private data class Reply(val reply: String? = null, val exercises: List<String> = emptyList(), val week: List<Day>? = null)
    @Serializable private data class Day(val day: Int = 0, val title: String = "", val goal: String = "", val exercises: List<Item> = emptyList())
    @Serializable private data class Item(val id: String = "", val sets: Int? = null, val reps: Int? = null, val seconds: Int? = null, val or: String? = null)

    private val json = Json { ignoreUnknownKeys = true; isLenient = true; coerceInputValues = true }

    private val asks = Regex(
        "\\b(routine|(work ?out|training|exercise|weekly|week) (plan|program|programme|schedule)|plan (for )?my (week|workouts|training)|" +
            "loo?se (some |more |a bit of )?(weight|fat|belly)|burn fat|(i'?m|i am) (so |too |very |really |a bit |a )*(fat|overweight|out of shape|beginner)|" +
            "in shape|(ask|the|my) coach|advice|what (should|can) i (train|do$|do (about|for|against))|(what|which|any) exercises (help|are good|can|should)|" +
            "treningsplan|treningsprogram|treningsopplegg|treningsrutine|ukeplan|ned i vekt|jeg er (for |så |litt )?(feit|tjukk|tykk|overvektig|nybegynner)|i bedre form|treneren|gi meg råd|hva (bør|kan|skal) jeg (trene|gjøre$|gjøre (med|mot|for))|hvilke øvelser (hjelper|er bra|bør|kan))\\b",
    )
    private val opens = Regex("(show |open |what is |what's |whats )?(me )?(my |the )?(week|week plan|weekly plan|plan for today|today'?s plan|todays plan)|(vis |åpne |hva er )?(ukeplanen( min)?|planen i dag|dagens plan)")

    private fun clean(text: String) = text.lowercase().replace('’', '\'').trim(' ', '.', '?', '!')
    /** A wish for a plan or for advice, as opposed to something to log. */
    fun wanted(text: String): Boolean = asks.containsMatchIn(clean(text)) || (sore.containsMatchIn(clean(text)) && question(text) != null)

    // Saying that something hurts is noted under Injuries. Asking about it needs an answer.
    private val sore = Regex("\\b(hurts?|hurting|pains?|painful|sore|ache|aches|aching|injur\\w*|strain(ed)?|sprain(ed)?|vondt|smerter?|skade[tnr]?)\\b")
    private val questions = Regex("\\b(what|which|how|why|should i|should my|can i|can you|could i|could you|is it|is there|do i|does (it|my|the)|can|will it|help me|hva|hvilke[nt]?|hvordan|hvorfor|bør jeg|kan jeg|kan du|skal jeg|er det|hjelp meg)\\b")
    private fun question(text: String): Int? = questions.find(clean(text))?.range?.first ?: 0.takeIf { text.trim().endsWith('?') }
    private val own = Regex("\\b(my|i have|i've|i hurt|min|mitt|mine|jeg har|vondt i)\\b")

    /** The parts of [text] that may tell about the user's own pain. A question in general, like "can squats cause knee pain", has none. */
    fun statements(text: String): List<String> {
        val t = clean(text)
        val at = question(text)
        val told = if (at == null) t else if (own.containsMatchIn(t)) t.substring(0, at).ifBlank { t } else return emptyList()
        return (listOf(told) + told.split(Regex("[.,;?!]+|\\b(and|but|so|og|men|så)\\b"))).map { it.trim() }.filter { it.isNotEmpty() }
    }
    private val page = Regex("(open |show |go to |talk to )?(me )?(my |the )?(ai )?coach|(åpne |vis |snakk med )?(ai[- ]?)?(coach|coachen|treneren)( min)?")
    fun opensCoach(text: String): Boolean = page.matches(clean(text))

    /**
     * Whether [text] tells about something done, so that a complete set in it can be logged from the talk with the coach.
     * Anything that may be a question, a plan or a wish goes to the coach instead.
     */
    fun reports(text: String): Boolean = clean(text).let { t -> t.length <= 160 && '?' !in text && !unsure.containsMatchIn(t) && !sore.containsMatchIn(t) }
    private val unsure = Regex(
        "\\b(what|which|how|why|when|who|should|shall|could|would|can|cannot|can't|may|might|must|will|won't|is|are|am i|does|if|plan(ned|ning|s)?|program|programme|routine|schedule|goals?|aim|target|want|wanna|wish|hope|like to|need|try|trying|" +
            "going to|gonna|about to|next|tomorrow|instead|make|give|set up|create|enough|better|too|advice|suggest|recommend|think|maybe|perhaps|never|didn't|did not|" +
            "hva|hvilken|hvilke|hvilket|hvordan|hvorfor|når|hvem|bør|burde|skal|skulle|kan|kunne|vil|ville|må|er|om jeg|hvis|planlegger|planer|opplegg|mål|målet|ønsker|håper|trenger|prøve|prøver|kommer til å|neste|i morgen|heller|lag|lage|gi|nok|bedre|for (mye|tungt|lite)|råd|foreslå|anbefal|tror|kanskje|aldri|ikke)\\b",
    )

    fun opensWeek(text: String): Boolean = opens.matches(clean(text))

    private val avoids = Regex("\\b(avoid|skip|leave out|without|no|not|nope|just note|second|unngå|dropp|uten|nei|ikke|bare|andre)\\b")
    private val helps = Regex("\\b(help|better|heal|yes|yeah|advice|coach|first|hjelp|bedre|bli bra|ja|råd|første)\\b")

    /** Answers "help to get better, or avoid it?". True for help, false for avoiding, null for something else. */
    fun wantsHelp(said: String): Boolean? = clean(said).let { if (avoids.containsMatchIn(it)) false else if (helps.containsMatchIn(it)) true else null }

    private val body = Regex("(show |open )?(my )?(body goals?|(body )?measurements)|(vis |åpne )?kroppsmål(ene)?( mine)?")
    fun opensBody(text: String): Boolean = body.matches(clean(text))

    private val kit = Regex("(show |open )?my (equipment|gear)|(vis |åpne )?(utstyret mitt|mitt utstyr)")
    fun opensKit(text: String): Boolean = kit.matches(clean(text))

    private val rest = Regex("(you|you can|let the ai|let the coach) (choose|decide|pick).*|(choose|decide|pick)( the rest)?( for me)?|surprise me|either|(du|velg|bestem)( kan)?( velge| bestemme)?( resten)?( for meg)?")

    /** Reads an answer to "[a] or [b]?". [found] is an exercise recognised in it. Null when it is neither. */
    fun choose(said: String, a: Exercise, b: Exercise, found: Exercise?): String? {
        if (found?.id == a.id || found?.id == b.id) return found.id
        val w = clean(said).split(Regex("[^\\p{L}]+")).filter { it.isNotEmpty() }.toSet()
        fun words(e: Exercise) = e.name.lowercase().split(Regex("[^a-z]+")).filter { it.length > 2 }.toSet()
        val first = (words(a) - words(b)).any { it in w } || w.any { it in setOf("first", "første") }
        val second = (words(b) - words(a)).any { it in w } || w.any { it in setOf("second", "last", "andre", "siste") }
        return if (first == second) null else if (first) a.id else b.id
    }
    fun leaves(said: String): Boolean = rest.matches(clean(said))

    /**
     * Checks everything against the catalog. What loads a sore body part is swapped for something in [instead] or left out,
     * whatever the AI says. Null means unusable.
     */
    internal fun parse(raw: String, exercises: Map<String, Exercise>, unsafe: (Exercise) -> Boolean, instead: (Exercise) -> List<Exercise>): CoachReply? {
        val start = raw.indexOf('{')
        val end = raw.lastIndexOf('}')
        if (start < 0 || end <= start) return null
        val r = runCatching { json.decodeFromString<Reply>(raw.substring(start, end + 1)) }.getOrNull() ?: return null
        val days = r.week.orEmpty().filter { it.day in 1..7 }.distinctBy { it.day }.associateBy { it.day }
        val week = (1..7).map { n ->
            val d = days[n]
            val used = mutableSetOf<String>()
            val items = d?.exercises.orEmpty().mapNotNull { i ->
                val wanted = exercises[i.id] ?: return@mapNotNull null
                val e = if (!unsafe(wanted)) wanted else instead(wanted).firstOrNull { !unsafe(it) && it.id !in used } ?: return@mapNotNull null
                if (!used.add(e.id)) return@mapNotNull null
                val same = e.id == wanted.id
                val timed = e.kind == Kind.TIMED || e.kind == Kind.CARDIO
                val seconds = i.seconds?.takeIf { it > 0 && (same || wanted.kind == e.kind) }
                val sets = (i.sets ?: if (e.kind == Kind.CARDIO) 1 else 3).coerceIn(1, 10)
                PlanItem(
                    e.id, if (e.kind == Kind.CARDIO && (seconds ?: 1200) >= 600) 1 else sets,
                    reps = if (timed) 0 else (i.reps?.takeIf { it > 0 } ?: 10).coerceIn(1, 50),
                    seconds = when (e.kind) { Kind.CARDIO -> (seconds ?: 1200).coerceIn(20, 7200); Kind.TIMED -> (seconds ?: 30).coerceIn(5, 299); else -> 0 },
                    // A hold and a lift can stand in for each other, but not for half an hour of cardio.
                    or = i.or?.let(exercises::get)?.takeIf { (it.kind == Kind.CARDIO) == (e.kind == Kind.CARDIO) && it.id != e.id && !unsafe(it) }?.id.orEmpty(),
                )
            }.take(12)
            val ids = items.map { it.id }.toSet()
            val offered = mutableSetOf<String>()
            val clean = items.map { if (it.or in ids || it.or.isNotEmpty() && !offered.add(it.or)) it.copy(or = "") else it }
            if (d == null || clean.isEmpty() && d.exercises.isNotEmpty()) WeekDay(n, "Rest day", "Rest, or a short walk if you feel like it")
            else WeekDay(n, d.title.trim().take(40).ifEmpty { if (clean.isEmpty()) "Rest day" else "Workout" }, d.goal.trim().take(160)).with(clean)
        }.takeIf { w -> w.any { it.list.isNotEmpty() } }
        val tips = r.exercises.mapNotNull(exercises::get).filterNot(unsafe).map { it.id }.distinct().take(6)
        val text = r.reply?.trim()?.take(1500).orEmpty()
        return if (text.isEmpty() && week == null) null else CoachReply(text.ifEmpty { "Here is your week." }, week, tips)
    }

    /** The coach is always the same, whoever talks in the rest of the app. */
    const val STYLE = "a composed, formal and deadpan coach: precise words, dry understatement, dignified, never raises the voice, never swears, and gives rare praise that therefore means something. Kind underneath"

    /** Said instead of a plan that came before anything was asked. */
    const val FIRST = "Let's get the goal right first. What do you want to reach, and by when? And how many days a week can you train, for how long each time?"

    /** A plan is only for somebody who has been asked what it is for, also when the AI forgets that. */
    internal fun held(r: CoachReply, first: Boolean) = if (first && r.week != null) CoachReply(FIRST, null, emptyList()) else r

    internal fun prompt(exercises: List<Exercise>, f: CoachFacts) = """
        You are the coach in a gym log app. The text may come from speech recognition and may be misheard, and it may be in any language.
        Answer in plain, warm English with one JSON object and nothing else:
        {"reply":"","exercises":[""],"week":[{"day":1,"title":"","goal":"","exercises":[{"id":"","sets":3,"reps":10,"seconds":0,"or":""}]}]}
        Rules:
        - "reply" is what you say: at most five short sentences, no lists or markup. Weights, if any, in ${Units.weight.spoken}.
        - "exercises" is for advice: up to five ids that suit what was asked. Empty when you make a week.
        - "week" is null unless the user wants a routine, a plan or a change to one, and you know what it is for. Then give all seven days, 1 is Monday. Send the whole week again for a change, and keep what was not mentioned.
        - Never make a new plan before the goal is clear, however the user starts: with a joke, with something specific, or with only "make me a plan". Find out one or two things at a time, with short questions in "reply" and "week" null: what they want to reach and by when, how many days a week and how long each time, how used to training they are, what equipment they have, and what hurts. Do not ask about what you already know from below or from the conversation.
        - When a goal is vague, ask what it would look like when it is reached. When it is faster than is healthy, say so kindly and suggest one that can be kept, and ask if that is all right.
        - When you know enough, usually after two to four answers, say the goal back in one sentence and ask if you should set it up. Give "week" only after a yes, or when the user tells you to stop asking. A small change to a plan that is there needs no questions unless it is unclear.
        ${if (f.first) "- This is your first answer in this conversation, and there is no plan yet. \"week\" must be null now. If the user wants to reach something, ask about it." else ""}
        - Say in "reply" what you still had to assume. Beginners get 2 to 4 training days, 4 to 6 exercises a day and simple, stable exercises. Do not train the same muscles hard two days in a row.
        - "title" is two to four words. "goal" is one short, concrete goal for that day that the user can manage, also on rest days, such as a 20 minute walk. A rest day has no exercises.
        - Exercise ids must be copied exactly from the list below. "reps" for strength. "seconds" for holds and cardio, with reps 0. Never state starting weights; say to start light instead.
        - "or" is another exercise from the list that does the same job, for the user to choose between. Give it for three to six exercises spread over the week when you make a new plan. Leave it empty elsewhere, and in changes to a plan.
        - Never use an id from "Avoid", neither as advice nor in the week. Go easy around what hurts.
        - You are not a doctor. When something hurts, give careful, gentle advice and say when to see a doctor or physio. For chest pain, fainting, numbness, loss of strength, loss of bladder control, pain after a fall or severe pain, tell the user to get medical help first and give no exercises.
        - Be kind and matter-of-fact about weight, never shaming. Suggest steady habits: strength, walking, sleep and ordinary food, about half a kilo a week at most. No crash diets, fasting plans, calorie targets or supplements. If the user seems very young, pregnant, or to have an eating disorder, do not help with weight loss; suggest talking to a doctor or someone they trust.
        - Only answer about training, health habits and this app.
        - When the user asks how the app works, answer only from "The app" below, naming the buttons as they are written there, with "week" null and no questions about goals. When it is not there, say that you do not know, and suggest "What can I say?" under Settings, Voice.
        The app:
${Manual.all.prependIndent("        ")}
        What hurts now: ${f.injuries.ifEmpty { "nothing reported" }}
        Equipment: ${f.kit?.let { "the user only has: $it. Use nothing else, and mind which weights there are" } ?: "unknown"}
        Avoid: ${f.avoid.joinToString(", ").ifEmpty { "nothing" }}
        Week plan so far: ${f.week.ifEmpty { "none" }}
        Recent log, newest first:
        ${f.recent.ifEmpty { "empty" }}
        Conversation so far:
        ${f.talk.ifEmpty { "none" }}
        Exercises (id):
        ${exercises.filter { it.id !in f.avoid && it.id !in f.lacking }.joinToString(", ") { it.id }}
    """.trimIndent()
}
