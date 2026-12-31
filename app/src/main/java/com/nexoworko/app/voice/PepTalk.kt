package com.nexoworko.app.voice

/** What somebody who just talks may be on about. */
enum class Topic { CRAVING, TIRED, DOWN, WIN, /** Signs of real trouble, which get a plain and caring answer and no character. */ SERIOUS }

/** Free talk about temptations, motivation and progress. The AI answers when it can, and [line] when it cannot. */
object PepTalk {
    private val serious = Regex(
        "\\b(kill(ing)? myself|suicid\\w*|end my life|want(ed)? to die|(hurt|harm|cut)(ing)? myself|(i )?hate (myself|my body)|" +
            "starv(e|ing) myself|(made|make|making) myself (throw up|sick|vomit|puke)|throw(ing)? up (after|what)|purg(e|ed|ing)|(haven'?t|have not) eaten (in|for) (\\w+ )?days|" +
            "eating disorder|anorexi\\w*|bulimi\\w*|ta livet (mitt|av meg)|vil (bare )?dø|selvmord\\w*|skade meg selv|hater (meg selv|kroppen min)|sulter meg( selv)?|(kaster?|kastet|spyr?|spydde) opp (maten|etter)|spiseforstyrrelse\\w*)\\b",
    )
    private val craving = Regex(
        "\\b(cravings?|binge\\w*|sweet tooth|junk food|fast food|ice ?cream|chocolate|cookies?|candy|sweets|potato chips|crisps|pizza|burgers?|cakes?|dough?nuts?|soda|snacks?|snacking|cheat (day|meal)|" +
            "(ate|eaten|eating) (way |far )?too much|over(ate|eat|eating)|comfort eating|(so|always|still|really) hungry|(about|going|want|tempted|dying) to eat|" +
            "iskrem|(spise|kjøpe|ha|lyst på) (\\w+ ){0,3}is|sjokolade|godteri|snop|smågodt|kake[nr]?|boller?|brus|potetgull|søtsug\\w*|sug(en)? (etter|på)|snacks|skrubbsulten|(så|alltid) sulten|spist (alt)?for mye|overspis\\w*)\\b",
    )
    private val tired = Regex(
        "\\b((can'?t|can ?not) be bothered|(don'?t|do not|didn'?t) (really )?(feel like|want to) (train\\w*|work\\w*|go\\w*|lift\\w*|exercis\\w*|it|do\\w*|mov\\w*)|motivat\\w+|unmotivated|demotivated|(too|so) (tired|lazy)|exhausted|" +
            "skip (the gym|gym|my workout|the workout|training|leg day)|(want|about|going|ready) to (give up|quit)|pep ?talk|encourage me|encouragement|cheer me (up|on)|hype me( up)?|i can'?t do (this|it)|" +
            "orker ikke|gidder ikke|umotivert|motivasjon\\w*|motiver meg|(er|så) (lat|sliten|trøtt)|hei på meg|oppmuntr\\w+|(droppe|skulke) (treningen|trening|økten|økta)|gi(r)? opp|ikke lyst til å (trene|gå))\\b",
    )
    private val down = Regex(
        "\\b(not (losing|gaining|getting) (any\\w*|stronger|bigger|weight|muscles?)|no (results|progress)|(the scale|my weight) (won'?t|isn'?t|is not|doesn'?t|hasn'?t|is stuck)|(gained|put on) (some )?weight|plateau\\w*|" +
            "feel(ing)? (so )?(fat|ugly|discouraged|like a failure)|discouraged|ashamed|(it'?s|this is) not working|will i ever|" +
            "går ikke ned|ingen (resultater|fremgang|framgang)|vekta står|føler meg (så )?(feit|tjukk|stygg|mislykket|nede)|lagt på meg|skammer meg|det nytter ikke)\\b",
    )
    private val win = Regex(
        "\\b((i|i'?ve) (finally |have )?lost (\\w+ )?(weight|\\d+)|proud of (me|myself)|(i|finally) (did|made) it|feel(ing)? (so )?(great|amazing|strong)|stayed strong|resisted|(didn'?t|did not) (eat|buy|have) (the|any)|" +
            "jeg klarte det|stolt av meg( selv)?|sto imot|føler meg (så )?(sterk|bra)|gått ned)\\b",
    )
    // A plan or a sore back is for the coach.
    private val other = Regex("\\b(plan|routine|program(me)?|schedule|advice|hurts?|hurting|pain\\w*|sore|injur\\w*|treningsplan|treningsprogram|råd|vondt|smerter?|skade\\w*)\\b")

    /** Null when [text] is about something else. */
    fun topic(text: String): Topic? {
        val t = text.lowercase().replace('’', '\'')
        return when {
            serious.containsMatchIn(t) -> Topic.SERIOUS
            other.containsMatchIn(t) -> null
            win.containsMatchIn(t) -> Topic.WIN
            craving.containsMatchIn(t) -> Topic.CRAVING
            tired.containsMatchIn(t) -> Topic.TIRED
            down.containsMatchIn(t) -> Topic.DOWN
            else -> null
        }
    }

    const val CARE = "That sounds really heavy, and I'm glad you said it. Please talk to someone you trust or a doctor today. If you may be in danger, call your local emergency number right now."

    /** An answer that needs no network. */
    fun line(p: Persona, topic: Topic, before: String = "", norwegian: Boolean = false): String = lines(p, topic, norwegian).let { l -> l.filter { it != before }.ifEmpty { l }.random() }

    fun lines(p: Persona, topic: Topic, norwegian: Boolean = false): List<String> = if (topic == Topic.SERIOUS) listOf(CARE) else Honest.talk(p, topic, norwegian) ?: (LINES[p] ?: LINES.getValue(Persona.MAN)).getValue(topic)

    private fun four(craving: List<String>, tired: List<String>, down: List<String>, win: List<String>) =
        mapOf(Topic.CRAVING to craving, Topic.TIRED to tired, Topic.DOWN to down, Topic.WIN to win)

    private val LINES: Map<Persona, Map<Topic, List<String>>> = mapOf(
        Persona.WOMAN to four(
            listOf("How about a cup of tea and ten slow squats first? If you still want it after that, have it and enjoy it.", "Drink a glass of water and give it five minutes. If you're really hungry, make some proper food."),
            listOf("Just put your shoes on and do one easy set. If you still want to stop after that, you can.", "Aim for five minutes, not a whole workout. Starting is the hard part."),
            listOf("Progress is slow and uneven, and that's normal. Do one small thing today, such as a ten minute walk.", "One number doesn't tell the whole story. Look back in your log and see how far you've come."),
            listOf("Well done. You earned that feeling.", "That's great. Remember how this feels."),
        ),
        Persona.MAN to four(
            listOf("Make a cup of tea and do a few push-ups first. Still want it after that? Then have it and enjoy it.", "Could be boredom, could be hunger. Drink some water, wait five minutes, and eat properly if you're hungry."),
            listOf("Do the warm-up and nothing more. Then decide.", "Shoes on, one light set. That already counts."),
            listOf("It takes longer than anyone wants. Pick one small thing for today and do that.", "Bad weeks happen to everybody. Showing up again is what counts."),
            listOf("Good work. That's worth being proud of.", "Nice. Keep that one in mind for the hard days."),
        ),
        Persona.LIFEGUARD to four(
            listOf("Whoa, hero, hold that spoon! Tea first, then a couple of push-ups in slow motion. Still want it? Then enjoy it like a star.", "Even heroes get bored on a quiet beach. Walk around the block with your best hair, then see if you still want it."),
            listOf("Nobody feels like running until the music starts! Put on one song and move till it ends.", "Hero, just put the shoes on. Five minutes, and the wind does the rest of the hair."),
            listOf("Every wave goes out before it comes back in. Ten minutes of fresh air, hero, and the tide starts turning.", "You think I got this hair in a week? Patience. One small good thing today, and keep shining."),
            listOf("Look at you! Somebody turn up the synthesizers!", "That's hero stuff! I'd salute, but I'm holding my sunglasses."),
        ),
        Persona.BOXER to four(
            listOf("Hey, champ. Make some tea, throw a few push-ups, see if it was hunger or just a slow night. You still want it? Eat it. No shame.", "Sometimes a guy ain't hungry, he's just lonely in the kitchen. Take a little walk. If you're hungry, eat somethin' real."),
            listOf("I didn't wanna get up neither. Every mornin'. Just tie your shoes, champ, that's the whole fight.", "One round. That's all I'm askin'. You can quit after one round."),
            listOf("You ain't losin', champ. You're just in the middle rounds. Do one little thing today and come back tomorrow.", "Them stairs didn't get shorter. I just kept climbin'. You will too."),
            listOf("Hey, you did that! Nobody gave it to you!", "I knew it. I told everybody. That's my champ!"),
        ),
        Persona.MARIACHI to four(
            listOf("Ah, the sweet one calls your name. Let her wait, amigo. A cup of tea, ten push-ups, and if you still love her, enjoy her slowly.", "Is it hunger, amigo, or only a long evening? Walk under the stars for five minutes. Then decide."),
            listOf("Even the desert is tired, and still it is here each morning. Put on your boots, amigo. One set.", "You do not need fire to begin. One small spark. Five minutes."),
            listOf("The road is long and the dust hides how far you have walked. Look back, amigo. Then ten more steps today.", "A guitar out of tune is still a guitar. Be patient with yourself. One small thing today."),
            listOf("Bueno! Tonight the guitar plays only for you.", "I bow my hat, amigo. That was beautiful."),
        ),
        Persona.GIRLFRIEND to four(
            listOf("Hmm, how about a nice cup of tea and a couple of push-ups for me first, honey? Maybe you were just bored. If you still want it, save me a spoon.", "Come here, handsome. Five minutes walking with me in your ear, and if you still want it, we enjoy it together."),
            listOf("Aw, baby. Just put your shoes on for me and do one little set. I'll be right here watching.", "Five minutes, honey. That's all I'm asking. Then you can come cuddle."),
            listOf("Hey. I'm crazy about you exactly as you are. One little walk today, for us, and we keep going together.", "Honey, I see how hard you're trying. Be sweet to yourself, and give me one small thing today."),
            listOf("Oh, I'm so proud of you, baby! Come here!", "That's my man! I'm bragging about you to everybody."),
        ),
    )
}
