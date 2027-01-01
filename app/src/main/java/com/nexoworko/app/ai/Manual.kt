package com.nexoworko.app.ai

/**
 * How the app itself works, in short. The coach reads it before it answers, so it does not have to guess what a button is called,
 * and gives [answer] from it directly when there is no AI to ask.
 */
object Manual {
    /** [asked] finds a question about this, in English and Norwegian. */
    class Topic(val text: String, asked: String) { val asked = Regex("\\b($asked)\\b", RegexOption.IGNORE_CASE) }

    val topics = listOf(
        Topic(
            "Fixing a mistake: on Train, the cross to the left of a set removes it, and UNDO brings it back. Tap the numbers of a set to change them, or the pencil to change the whole exercise. You can also say \"no, I meant 12\". Older sets are under Train, Older sessions.",
            "(fix|correct|change|edit|delete|remove|undo)\\w* .{0,25}\\b(sets?|mistakes?|reps?)|(rette?r?|endrer?|slette?r?|fjerner?|angrer?) .{0,25}\\b(sett\\w*|feil\\w*|reps?)",
        ),
        Topic(
            "Widgets: hold a finger on an empty spot on the home screen, choose Widgets and find nexoworko. Or open Settings in the app and tap WIDGETS, where you can also build your own by dragging buttons onto a grid. The session list widgets have almost everything the start screen has.",
            "widgets?\\w*|hjemskjerm\\w*",
        ),
        Topic(
            "Fasting: tap FAST at the top of Train, or say \"start fasting\", and choose now or earlier. The button then shows how long it has lasted: hours and minutes, and days in front after 24 hours. The big FAST button further down on Train opens the log, where you can change or add a fast.",
            "(start|stop|track|change|log|see)\\w* .{0,20}\\bfast(s|ing)?|fast(ing)? (timer|clock|button|log)|(starter?|stoppe?r?|endrer?|logger?) .{0,20}\\bfast\\w*",
        ),
        Topic(
            "Logging: tap LOG IT and say what you did, like \"bench press 80 kilos 8 reps\". ADD SET adds one to an exercise with other numbers, and SAME logs the last one once more. Add by hand under the list works without talking. START WORKOUT is only needed when you want the big workout screen.",
            "(how|where|can) .{0,20}\\b(log|add|register) .{0,25}\\b(sets?|exercises?|workouts?)|(hvordan|hvor|kan) .{0,20}\\b(logge?r?|registrerer?|legger?) .{0,25}\\b(sett\\w*|øvelse\\w*|økt\\w*)",
        ),
        Topic("F, DDS and MYO beside a set mark it as to failure, a drop down set or MYO reps. None marked is a standard set.", "dds|myo( ?reps?)?|(what|hva) .{0,15}\\bF\\b.{0,15}\\b(button|mean|knapp\\w*|betyr)"),
        Topic(
            "Voices: Settings, Voice, Who talks back. There are plain ones, characters and two brutally honest ones, one of them for adults. MUTE at the top of Train turns the sound off; what is said is still written. The coach always has its own voice. AI voice needs a Gemini key.",
            "(change|choose|pick|turn off|mute|other|another)\\w* .{0,20}\\b(voices?|sound)|(bytter?|velger?|endrer?|slår? av|annen) .{0,20}\\b(stemme\\w*|lyd\\w*)",
        ),
        Topic(
            "Rest: a countdown starts after every set, with +30 and SKIP. Tap the countdown to change the rest for that exercise, or say \"always rest 3 minutes\". The common length, and rest after sets logged outside a workout, are in Settings, Workout.",
            "rest ?(timer|time|between|after)|(change|turn off|longer|shorter) .{0,15}\\brests?|pause(n|tid\\w*|klokk\\w*)|hviletid\\w*",
        ),
        Topic("AI key: Settings, AI, GET KEY. A Gemini key is free to make with a Google account. Logging, statistics and widgets work without it; the coach, unusual sentences and the AI voice need it.", "(ai|gemini|api)[- ]?(key|nøkkel\\w*)|nøkkel(en)?"),
        Topic(
            "Backup: Settings, Data. Pick a file for the automatic backup after every workout, or use EXPORT and IMPORT to move everything to another phone. AI keys are not in it.",
            "back ?ups?|export|import|(new|another) phone|sikkerhetskopi\\w*|eksport\\w*|importer\\w*|(ny|annen) (telefon|mobil)",
        ),
        Topic("Plans: MY PLANS further down on Train starts, copies or makes a workout. The coach can fill a whole week, and My week shows and changes it.", "(where|find|change|edit) .{0,20}\\b(my )?(plans?|week)\\b|(hvor|finner?|endrer?) .{0,20}\\b(plan\\w*|ukeplan\\w*)"),
        Topic("Injuries: say \"my left shoulder hurts\", or tap INJURIES under Exercises. The app then shows what to swap until you say it is better.", "(note|add|remove|register)\\w* .{0,20}\\binjur\\w*|(noterer?|fjerner?|registrerer?) .{0,20}\\bskade\\w*"),
        Topic("LOG IT can be on the left instead of the right: Settings, LOG IT on the left. It applies to the start screen and the widgets.", "left[- ]?hand\\w*|(move|switch|swap) .{0,20}\\b(log it|buttons?)|venstrehendt|(flytter?|bytter? plass) .{0,20}\\b(log it|knapp\\w*)"),
        Topic("Own words: Settings, Voice, MY COMMANDS. Let \"bp\" mean bench press, or let your own words start a rest. The voice language, English or Norwegian, is on the same page.", "(own|custom|my) (commands?|words)|voice language|(egne|mine) (kommandoer|ord)|(språk\\w*)"),
        Topic("Equipment: Exercises, MY EQUIPMENT. Tick what you have and how heavy it is, and lists, plans and the coach use only that.", "(my|add|set up) equipment|utstyr(et)? mitt|legger? inn utstyr"),
        Topic("Progress: records, weekly numbers, body weight and measurements, goals and the monthly report are on the Progress page. The Calendar shows every day.", "(where|see|find) .{0,20}\\b(records?|progress|statistics|graphs?|history|body ?weight)|(hvor|ser|finner?) .{0,20}\\b(rekord\\w*|framgang|fremgang|statistikk|graf\\w*|historikk)"),
        Topic("Lock screen: the running workout is shown as a notification with SAME, UNDO and the rest. Settings, Workout, Stay on the lock screen keeps the workout and Train on top while you train; everything else asks you to unlock.", "lock ?screen|låseskjerm\\w*"),
    )

    private val question = Regex("\\b(how|where|what|can i|can you|does|do i|is there|which|hvordan|hvor|hva|kan jeg|kan du|går det an|finnes det|hvilke\\w*)\\b", RegexOption.IGNORE_CASE)

    /** What the app can say about itself without an AI, or null when [text] is not clearly about it. */
    fun answer(text: String): String? = if (!question.containsMatchIn(text)) null else topics.firstOrNull { it.asked.containsMatchIn(text) }?.text

    /** All of it, for the AI. */
    val all = topics.joinToString("\n") { "- ${it.text}" }
}
