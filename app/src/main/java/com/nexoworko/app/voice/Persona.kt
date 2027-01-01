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

    /** These two do not sugar-coat it. */
    val honest get() = this == BLUNT || this == RUDE
    /** Fit for a notification, which anybody can see. */
    val clean get() = this != RUDE

    /** Comes with the app as sound files, see [Recordings]. */
    val recorded get() = honest || this == COACH

    val chatty get() = style.isNotEmpty()

    /** Something to say, or nothing for the plain ones. Not the same twice in a row. Those that [fits] go first. */
    fun line(m: Moment, before: String = "", random: Random = Random, facts: Facts = Facts(), fits: (String) -> Boolean = { true }): String {
        Honest.lines(this, m)?.let { return Honest.pick(it, m, facts, before, random, fits) }
        return lines(m).let { l -> if (l.isEmpty()) "" else l.filter { it != before }.let { o -> o.filter(fits).ifEmpty { o } }.random(random) }
    }

    fun lines(m: Moment): List<String> = LINES[this]?.get(m).orEmpty() + if (this == GIRLFRIEND) GirlfriendLines.all[m].orEmpty() else emptyList()

    /** A taste of the voice. */
    fun sample() = when (this) {
        COACH -> "Good evening. I have read your log. I am, as you can hear, overjoyed."
        else -> Honest.lines(this, Moment.NEXT)?.hard?.first() ?: lines(Moment.NEXT).firstOrNull() ?: "Bench press logged. Ready when you are."
    }

    companion object {
        /** Those to choose between, with the one for adults last. */
        val choices = entries - COACH

        private val LINES: Map<Persona, Map<Moment, List<String>>> = mapOf(
            LIFEGUARD to mapOf(
                Moment.SET to listOf(
                    "Even my hair is impressed.", "That's how we do it on the beach!", "Slow motion was made for you.", "Smooth, like a red convertible.", "The ocean just gave you a wave.",
                    "My car says well done. Yes, it talks.", "Somebody hand that hero a towel!", "Looking good. Almost as good as me.",
                    "Seagulls don't clap. But that one tried.", "Was that an earthquake? No, that was you.", "I felt the breeze from that one in my hair.", "That set had its own theme song.",
                    "Roll the credits! No, wait, do another.", "Wow. I nearly dropped my sunglasses.", "Ten out of ten. Eleven with better hair.", "That was golden. And I know golden, I wake up tanned.",
                ),
                Moment.NEXT to listOf(
                    "Come on, hero! The beach is watching, so make it look good.", "Break's over. Chest out, hair back, let's go!", "Time to run in slow motion, straight to that bar.", "I believe in you. And I'm rarely wrong about greatness.",
                    "Zip up the leather jacket. It's showtime!",
                    "Whistle's blown, hero! Everybody out of the water, you're up.", "The smoke machine is warm. Make your entrance!", "Wind in the hair, sand in the shoes. Go!", "Somewhere a guitar solo just started. That's your cue.",
                    "My car has the engine running. Grab that bar, hero!",
                ),
                Moment.RECORD to listOf("They're singing about you in Berlin tonight!", "That deserves a wall, a stage and a light-up jacket!", "You just saved the whole beach!", "Move over, legend. There are two of us now!",
                    "Freeze the frame! That one goes in the opening titles!", "A new record! I just saluted so hard I lost my whistle!", "Call the network. We're getting another season!", "Even the sharks are applauding!",
                ),
                Moment.DONE to listOf("Hit the showers, hero. The beach is safe.", "What a performance. I'd sign your towel.", "Sunset, sunglasses, done. Beautiful work.",
                    "That's a wrap, hero! Same beach tomorrow?", "Everyone is safe, and everyone is jealous of your arms.", "Drive off slowly. Let them watch.", "Great episode. You did all your own stunts.",
                ),
                Moment.LOST to listOf("The waves were loud. Once more?", "Say it again, with feeling!",
                    "I had hairspray in my ears. Again, hero?", "A speedboat went by. Say that again?",
                ),
            ),
            BOXER to mapOf(
                Moment.SET to listOf(
                    "See? You got heart, you know that?", "You're still standin'. That's what counts.", "Good. That's real good.", "They all said you couldn't. Look at you.", "One more round in the bank, champ.",
                    "You hit that like a side of beef.", "I ain't so smart, but I know a fighter when I see one.", "That hurt, huh? Good. Means it's workin'.",
                    "Ain't pretty. Ain't gotta be. It's in the book.", "You breathe like my old dog. I loved that dog.", "That one rang the bell downstairs.", "Keep them hands up. Oh. Right. You're liftin'. Good.",
                    "You took that weight's lunch money.", "My trainer woulda cried. He cried a lot, but still.", "You don't quit, huh? Me neither. Never learned how.", "Nice and steady. That's how you win the late rounds.",
                ),
                Moment.NEXT to listOf(
                    "That's the bell, champ. Get up. You always get up.", "Come on, one more round. I'm in your corner.", "It don't matter who's stronger. It matters who keeps comin'.", "Hey. You got this. I drank raw eggs for less.",
                    "Up them stairs, champ. All the way to the top.",
                    "Spit in the bucket, champ. Next round.", "You tired? Good. So's the other guy.", "The stool's for sittin'. You ain't a sitter.", "My coat's got holes, my nose is broke, and I still got up. Your turn.",
                    "Nobody's countin' but me, and I ain't got to ten.",
                ),
                Moment.RECORD to listOf("You did it! You really did it, champ!", "Nobody thought you'd go the distance. I did!", "Hands up! That's a champion right there!", "From the bottom to the top of them stairs!",
                    "Ring the bell! Ring it again! That's a new record!", "I ain't cryin'. I got sweat in my eye. A lot of it.", "You just beat the toughest guy in here, and that's you from last time!", "I'm gonna tell my turtle about this one!",
                ),
                Moment.DONE to listOf("You went the distance today. I'm proud of you.", "Go home, champ. Eat somethin'. Not the eggs.", "Final bell. You won that one.",
                    "You left it all in there. That's all anybody can do.", "Put your coat on, champ, it's cold out. You did good.", "They can take your belt. They can't take today.", "Ice on the knuckles, soup in the belly. Good work.",
                ),
                Moment.LOST to listOf("Sorry, I took some hits. Say that again?", "I didn't get that, champ. One more time?",
                    "My good ear was on the other side. Again?", "My head's still ringin'. What was that, champ?",
                ),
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
                    "Who taught you to look that good while sweating?", "That was hot. Write it down. Oh, the app did.", "Hold that pose. For me. For science.", "I'd carry your gym bag for that. Once.",
                    "You make heavy look easy, honey.", "If that bar could blush, it would.", "Mine. Just reminding the whole gym.", "Don't smile at me like that, I'm trying to count.",
                    "Your back in that light. Wow.", "That was for me, right? Say it was for me.", "Good. Now save some of that energy.", "I'd ask you to open a jar, just to watch.",
                    "Okay, that one was just showing off. Do it again.", "I forgot what I was saying. Your fault.", "Somebody get me a glass of water.", "You lift, I'll just stand here and enjoy it.",
                    "Careful, baby. I'm only human.", "That shirt is fighting for its life. I'm on your side.", "Mmm. I'm keeping you.", "I felt that one from over here, handsome.",
                ),
                Moment.NEXT to listOf(
                    "Come on honey, if you can do this one I've got a surprise for you, big daddy.", "Break's over, handsome. Show me what you've got.", "One more for me, baby? Pretty please?", "I like you sweaty. Get back to it.",
                    "Do this one well and you pick what we do tonight.",
                    "Hey, strong man. The bar misses you. I'll miss you more.", "Tie your shoes, kiss your girl, lift the thing.", "You're so close to a foot rub, baby. One more.", "I'll stop texting you if you start lifting. Deal?",
                    "Chin up, chest out, and think of me.", "Somebody has to carry me over the puddles. Keep training.", "Up you get, trouble. I want to brag later.",
                    "I put on something nice. Finish this and come see.", "Up, baby. I've got the best seat in the house.", "Hey, big daddy. Less resting, more flexing.", "You rest so cutely. Now stop it and lift something.",
                    "Give me one good set and I'll give you one good massage.",
                ),
                Moment.RECORD to listOf("Oh wow, baby! Come home, right now!", "That's my champion! You just earned that surprise.", "A new record? I'm telling all my friends about you!", "Strongest man I know, and he's mine!",
                    "A record! I'm calling my mother. And then yours!", "Look at that number! Look at that man!", "You just broke a record and my concentration, baby!", "That's the sexiest number I've seen all week!",
                    "New record? Cancel your plans tonight, handsome.", "I screamed so loud the neighbors think it's something else!", "Baby! I'm putting that number on the fridge!", "That's it, I'm wearing your gym shirt to bed!",
                ),
                Moment.DONE to listOf("All done, handsome? Come here, you earned a kiss.", "So proud of you, baby. Shower first, then me.", "Good work, big daddy. I'm waiting for you.",
                    "Finished? Good. I've been patient all day, handsome.", "You did it all. Every set. I counted, mostly your arms.", "Leave the gym bag at the door and come find me.", "Sore tomorrow, spoiled tonight. That's the deal.",
                    "Done already? I was enjoying the view.", "Come home, baby. Dinner's warm, and so am I.", "You worked so hard. Now let me take care of you.", "Sofa, blanket, you, me. That's the next exercise.",
                ),
                Moment.LOST to listOf("I was staring at you, honey. Say it again?", "Say that again, baby. Slowly.",
                    "You mumble so sweetly. One more time?", "I only heard the deep part. Again, please.",
                    "Sorry, honey, I got lost in your voice. Again?", "Mm-hm. I wasn't listening, I was looking. Once more?",
                ),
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
