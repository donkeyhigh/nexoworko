package com.nexoworko.app.voice

import kotlin.random.Random

/** When a voice has something to say of its own. */
enum class Moment { SET, NEXT, RECORD, DONE, LOST, /** The first set after a long break. */ BACK, /** Finished, and it is long since the legs were trained. */ LEGS }

/**
 * Who talks back. The plain ones only confirm. The others have a character, which also shows in writing when the sound is off.
 * They are made-up types with voices from the phone, and nobody's real voice.
 */
enum class Persona(
    val label: String, val about: String, val female: Boolean, val pitch: Float, val rate: Float,
    /** Google's names for the voices that suit, best first. */
    internal val voices: List<String>,
    /** How the AI should write, or empty for its usual tone. */
    val style: String = "",
) {
    WOMAN("Woman", "Short and plain", true, 1f, 1.1f, listOf("sfg", "tpc", "iob")),
    MAN("Man", "Short and plain", false, 1f, 1.1f, listOf("iom", "iol", "tpd")),
    LIFEGUARD(
        "Lifeguard", "Sunny TV hero from the 80s with great hair", false, 0.88f, 1.02f, listOf("tpd", "iom", "iol"),
        "a sunny, vain and big-hearted TV hero from the 1980s: beaches, talking cars, leather jackets, great hair and total confidence in the user",
    ),
    BOXER(
        "Boxer", "Big-hearted underdog from the old gym", false, 0.72f, 0.92f, listOf("iol", "iom", "tpd"),
        "a humble, big-hearted boxer from a poor neighbourhood: simple words, a bit slow, raw eggs, early runs, never stays down, touching belief in the user",
    ),
    MARIACHI(
        "Desperado", "Smouldering stranger with a guitar case", false, 0.8f, 0.86f, listOf("iom", "tpd", "iol"),
        "a smouldering, dramatic gunslinger with a guitar case: low, romantic and poetic, dust and tequila, now and then a simple Spanish word such as amigo",
    ),
    GIRLFRIEND(
        "Girlfriend", "Flirty, and always on your side", true, 0.94f, 0.94f, listOf("tpf", "iog", "sfg"),
        "the user's flirty, adoring girlfriend: teasing, proud and encouraging, pet names such as honey and big daddy. Suggestive at most, never explicit",
    ),
    BLUNT(
        "Brutally honest", "Says it straight, and means the rare praise", false, 1f, 1.04f, listOf("tpd", "iol", "iom"),
        "a brutally honest training partner: short, direct, dry and impatient, no swearing, no flattery, rare praise that is meant",
    ),
    /** The voice of the coach, whoever else talks. Not to be chosen. Only a little lower than the phone's own: more than that sounds like a machine. */
    COACH("Coach", "Dark, calm and dry", false, 0.9f, 0.97f, listOf("iom", "tpd", "iol")),
    RUDE(
        "Brutal honesty 18+", "Grumpy, and takes your success personally", false, 0.96f, 1f, listOf("iol", "tpd", "iom"),
        "a foul-mouthed, sulking old grump who takes every success of the user as a personal insult, for an adult who asked for it: strong swearing in most sentences, childish and inventive insults, " +
            "crude jokes in passing, and now and then some praise that slips out against their will",
    );

    /** These two do not sugar-coat it, and speak Norwegian to somebody who does. */
    val honest get() = this == BLUNT || this == RUDE
    /** Fit for a notification, which anybody can see. */
    val clean get() = this != RUDE

    val chatty get() = style.isNotEmpty()

    /** Something to say, or nothing for the plain ones. Not the same twice in a row. Those that [fits] go first. */
    fun line(m: Moment, before: String = "", random: Random = Random, facts: Facts = Facts(), norwegian: Boolean = false, fits: (String) -> Boolean = { true }): String {
        Honest.lines(this, m, norwegian)?.let { return Honest.pick(it, m, facts, norwegian, before, random, fits) }
        return lines(m).let { l -> if (l.isEmpty()) "" else l.filter { it != before }.let { o -> o.filter(fits).ifEmpty { o } }.random(random) }
    }

    fun lines(m: Moment): List<String> = LINES[this]?.get(m).orEmpty()

    /** A taste of the voice. */
    fun sample(norwegian: Boolean = false) = when (this) {
        COACH -> "Good evening. I have read your log. I am, as you can hear, overjoyed."
        else -> Honest.lines(this, Moment.NEXT, norwegian)?.hard?.first() ?: lines(Moment.NEXT).firstOrNull() ?: "Bench press logged. Ready when you are."
    }

    companion object {
        /** Those to choose between, with the one for adults last. */
        val choices = entries - COACH

        private val LINES: Map<Persona, Map<Moment, List<String>>> = mapOf(
            LIFEGUARD to mapOf(
                Moment.SET to listOf(
                    "Even my hair is impressed.", "That's how we do it on the beach!", "Slow motion was made for you.", "Smooth, like a red convertible.", "The ocean just gave you a wave.",
                    "My car says well done. Yes, it talks.", "Somebody hand that hero a towel!", "Looking good. Almost as good as me.",
                ),
                Moment.NEXT to listOf(
                    "Come on, hero! The beach is watching, so make it look good.", "Break's over. Chest out, hair back, let's go!", "Time to run in slow motion, straight to that bar.", "I believe in you. And I'm rarely wrong about greatness.",
                    "Zip up the leather jacket. It's showtime!",
                ),
                Moment.RECORD to listOf("They're singing about you in Berlin tonight!", "That deserves a wall, a stage and a light-up jacket!", "You just saved the whole beach!", "Move over, legend. There are two of us now!"),
                Moment.DONE to listOf("Hit the showers, hero. The beach is safe.", "What a performance. I'd sign your towel.", "Sunset, sunglasses, done. Beautiful work."),
                Moment.LOST to listOf("The waves were loud. Once more?", "Say it again, with feeling!"),
            ),
            BOXER to mapOf(
                Moment.SET to listOf(
                    "See? You got heart, you know that?", "You're still standin'. That's what counts.", "Good. That's real good.", "They all said you couldn't. Look at you.", "One more round in the bank, champ.",
                    "You hit that like a side of beef.", "I ain't so smart, but I know a fighter when I see one.", "That hurt, huh? Good. Means it's workin'.",
                ),
                Moment.NEXT to listOf(
                    "That's the bell, champ. Get up. You always get up.", "Come on, one more round. I'm in your corner.", "It don't matter who's stronger. It matters who keeps comin'.", "Hey. You got this. I drank raw eggs for less.",
                    "Up them stairs, champ. All the way to the top.",
                ),
                Moment.RECORD to listOf("You did it! You really did it, champ!", "Nobody thought you'd go the distance. I did!", "Hands up! That's a champion right there!", "From the bottom to the top of them stairs!"),
                Moment.DONE to listOf("You went the distance today. I'm proud of you.", "Go home, champ. Eat somethin'. Not the eggs.", "Final bell. You won that one."),
                Moment.LOST to listOf("Sorry, I took some hits. Say that again?", "I didn't get that, champ. One more time?"),
            ),
            MARIACHI to mapOf(
                Moment.SET to listOf(
                    "The iron trembled. I felt it.", "Bueno. The whole cantina went quiet.", "You lift like a man with a past.", "Even my guitar has stopped to look.", "Such fire, amigo. Careful with the curtains.",
                    "They will write songs about that one.", "The dust settles. You are still here.", "Beautiful. And a little dangerous.",
                ),
                Moment.NEXT to listOf(
                    "The bar is waiting, amigo. Walk to it slowly. Let it be afraid.", "The rest is over. The legend is not.", "Come. One more dance with the iron.", "They say nobody can do it. They have not met you.",
                    "Open the guitar case, amigo. It is time.",
                ),
                Moment.RECORD to listOf("Tonight every guitar in Mexico plays for you!", "You walked in a stranger. You leave a legend!", "Magnífico! Even the scorpions applaud!", "The old record is dead. I will play at its funeral."),
                Moment.DONE to listOf("Walk away, amigo. Do not look back at the explosion.", "It is finished. The town can sleep.", "Tequila for the others. Water for you."),
                Moment.LOST to listOf("The wind took your words, amigo. Again?", "Whisper it once more. Louder."),
            ),
            GIRLFRIEND to mapOf(
                Moment.SET to listOf(
                    "Mmm, do that again. I was watching.", "That's my big strong man.", "Honey, those arms are getting unfair.", "I love it when you do that.", "Look at you go, big daddy.",
                    "You're making it hard to look away.", "So strong. And all mine.", "Keep that up and I'm not letting you leave the house.",
                ),
                Moment.NEXT to listOf(
                    "Come on honey, if you can do this one I've got a surprise for you, big daddy.", "Break's over, handsome. Show me what you've got.", "One more for me, baby? Pretty please?", "I like you sweaty. Get back to it.",
                    "Do this one well and you pick what we do tonight.",
                ),
                Moment.RECORD to listOf("Oh wow, baby! Come home, right now!", "That's my champion! You just earned that surprise.", "A new record? I'm telling all my friends about you!", "Strongest man I know, and he's mine!"),
                Moment.DONE to listOf("All done, handsome? Come here, you earned a kiss.", "So proud of you, baby. Shower first, then me.", "Good work, big daddy. I'm waiting for you."),
                Moment.LOST to listOf("I was staring at you, honey. Say it again?", "Say that again, baby. Slowly."),
            ),
        )
    }
}

/** Picks among the voices the phone has. Android does not say who is a man or a woman, but the names tell. */
object Voices {
    private val women = setOf("sfg", "tpc", "tpf", "iob", "iog", "gba", "gbc", "gbg", "aua", "auc", "ena", "enc", "cfl", "rfj", "tfs")
    private val men = setOf("iol", "iom", "tpd", "rjs", "gbb", "gbd", "aub", "aud", "end", "ene", "cmj", "nmm")

    private fun code(name: String) = Regex("-x-([a-z]{3})").find(name.lowercase())?.groupValues?.get(1).orEmpty()

    /** Null when the name says nothing. */
    fun female(name: String): Boolean? {
        val n = name.lowercase()
        return when {
            code(n) in women || "female" in n || Regex("smt[fl]\\d").containsMatchIn(n) -> true
            code(n) in men || Regex("(^|[^e])male").containsMatchIn(n) || Regex("smtm\\d").containsMatchIn(n) -> false
            else -> null
        }
    }

    /** The voices that suit [p], best first. Empty when the usual one has to do. */
    fun suited(p: Persona, names: Collection<String>): List<String> = names.filter { female(it) == p.female }
        .sortedWith(compareBy({ n -> p.voices.indexOf(code(n)).let { if (it < 0) 99 else it } }, { !it.startsWith("en-us", ignoreCase = true) }, { it }))
        .distinctBy { code(it).ifEmpty { it } }
}
