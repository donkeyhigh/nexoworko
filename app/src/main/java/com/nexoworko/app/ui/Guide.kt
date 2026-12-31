package com.nexoworko.app.ui

import com.nexoworko.app.data.VoiceLanguage

/** Everything worth saying. The tests read every line through the parser, so this list cannot promise too much. */
object Guide {
    data class Line(val english: String, val norwegian: String, val does: String)
    data class Group(val title: String, val lines: List<Line>, val needsAi: Boolean = false)

    fun phrase(l: Line, language: VoiceLanguage) = if (language == VoiceLanguage.NORWEGIAN) l.norwegian else l.english

    val groups = listOf(
        Group("Log a set", listOf(
            Line("bench press 80 kilos 8 reps", "benkpress 80 kilo 8 reps", "Logs one set"),
            Line("80 for 8", "80 kilo 8 reps", "Same exercise as on screen"),
            Line("8 reps", "8 reps", "Same weight as last"),
            Line("squat 3 sets of 5 at 100 kilos", "knebøy 3 sett med 5 reps på 100 kilo", "Logs several sets"),
            Line("bench press 60 for 10 then 80 for 8", "benkpress 60 kilo 10 reps og så 80 kilo 8 reps", "Different sets in one go"),
            Line("yesterday at 6 pm I did bench press 80 kilos 8 reps", "i går klokka 18 tok jeg benkpress 80 kilo 8 reps", "Logged at that time"),
            Line("squat 100 kilos 5 reps two hours ago", "knebøy 100 kilo 5 reps for to timer siden", "Also \"this morning\" or \"on Monday\""),
            Line("warm up bench press 40 kilos 10 reps", "oppvarming benkpress 40 kilo 10 reps", "Kept out of averages and records"),
            Line("bench press 180 pounds 8 reps", "benkpress 180 pounds 8 reps", "Pounds are converted"),
            Line("leg press 140 kilos 3 reps 2 sets", "beinpress 140 kilo 3 reps 2 sett", "Any order works"),
            Line("leg press 140 kilos 8 reps to failure", "beinpress 140 kilo 8 reps til failure", "Marks the set as to failure"),
            Line("leg press 100 kilos 8 reps drop set 60 kilos 12 reps", "beinpress 100 kilo 8 reps dropsett 60 kilo 12 reps", "A drop down set after the first"),
            Line("leg press 80 kilos 12 myo reps", "beinpress 80 kilo 12 myo reps", "Marks it as MYO rep"),
            Line("plank 60 seconds", "planke 60 sekunder", "Time instead of reps"),
            Line("I did bench press 80 kilos 8 reps", "jeg tok benkpress 80 kilo 8 reps", "Works in the talk with the coach too, also without an AI key"),
            Line("treadmill 5 km 30 minutes", "tredemølle 5 km 30 minutter", "Cardio"),
        )),
        Group("Repeat and undo", listOf(
            Line("same again", "samme igjen", "Repeats the last set"),
            Line("no, I meant 12", "nei, jeg mente 12", "Corrects the last set"),
            Line("same with 5 kilos more", "samme med 5 kilo mer", "Logs it again, heavier"),
            Line("undo", "angre", "Removes the last set"),
        )),
        Group("Find your way", listOf(
            Line("bench press", "benkpress", "Goes to that exercise"),
            Line("next exercise", "neste øvelse", "Next one in the plan"),
            Line("superset with barbell row", "supersett med stangroing", "Switches between two exercises"),
            Line("end superset", "avslutt supersett", "Back to one exercise"),
            Line("what can I say", "hva kan jeg si", "Opens this list"),
            Line("my commands", "mine kommandoer", "Opens your own commands"),
            Line("my equipment", "utstyret mitt", "Opens the list of what you have"),
            Line("my week", "ukeplanen min", "Opens your week plan"),
            Line("body goals", "kroppsmål", "Opens weight, waist and other measurements"),
            Line("finish workout", "avslutt økten", "Saves the workout"),
        )),
        Group("Rest", listOf(
            Line("rest 90 seconds", "pause 90 sekunder", "Starts the timer"),
            Line("always rest 3 minutes", "alltid pause 3 minutter", "Remembered for this exercise"),
        )),
        Group("Ask", listOf(
            Line("how do I do a push-up", "hvordan gjør jeg armhevinger", "Shows and reads how it is done"),
            Line("what did I deadlift last time", "hva tok jeg i markløft sist", "Reads your last session"),
            Line("what is my best squat", "hva er rekorden min i knebøy", "Reads your record"),
        )),
        Group("Goals", listOf(
            Line("my goal is 100 kilos in bench press", "målet mitt er 100 kilo i benkpress", "One goal per exercise"),
            Line("goal squat 120 kilos 5 reps", "mål knebøy 120 kilo 5 reps", "With reps"),
            Line("how far to my goal", "hva er målet mitt", "Reads what is left"),
            Line("remove my goal", "fjern målet", "For the exercise on screen"),
        )),
        Group("Favorites", listOf(
            Line("favorite leg press", "favoriser beinpress", "Gives it a star, so it comes first"),
            Line("remove leg press from favorites", "fjern beinpress fra favoritter", "Takes the star away"),
        )),
        Group("You", listOf(
            Line("I'm fasted", "jeg er fastende", "Marks the session"),
            Line("not fasted", "ikke fastende", "Takes it back"),
            Line("monthly report", "månedsrapport", "Training, fasting and weight in one month"),
            Line("start fasting", "start fasten", "Starts the fasting clock"),
            Line("stop fasting", "stopp fasten", "Ends the fast"),
            Line("how long have I fasted", "hvor lenge har jeg fastet", "The clock, and how much is left"),
            Line("fasting goal 18 hours", "fastemål 18 timer", "Sets the goal"),
            Line("I weigh 82.5 kilos", "jeg veier 82,5 kilo", "Saves your body weight"),
            Line("my left shoulder hurts", "jeg har vondt i venstre skulder", "Shows what to swap"),
            Line("my left knee hurts 6 out of 10", "vondt i venstre kne 6 av 10", "Also writes down how much"),
            Line("my shoulder is better", "skulderen min er bedre", "Removes the warning"),
        )),
        Group("Just talk", listOf(
            Line("I'm about to eat a bunch of ice cream", "jeg har så lyst på iskrem", "A friendly word and something small to do first"),
            Line("I can't be bothered to train today", "jeg orker ikke å trene i dag", "Gets you started"),
            Line("the scale won't move", "jeg går ikke ned i vekt lenger", "Weight, muscle and patience"),
            Line("I'm proud of myself", "jeg er stolt av meg selv", "Somebody to share it with"),
            Line("give me a pep talk", "motiver meg", "Any time. With an AI key it answers what you really said"),
        )),
        Group("Coach", needsAi = true, lines = listOf(
            Line("coach", "treneren", "Opens the coach. It is an AI, so check with a doctor when it matters"),
            Line("help me set up a workout routine for a beginner", "lag en treningsplan for en nybegynner", "Builds a week with a goal for every day"),
            Line("I want to lose weight", "jeg vil gå ned i vekt", "Advice and exercises"),
            Line("my back hurts, what should I do", "jeg har vondt i ryggen, hva bør jeg gjøre", "Advice. Just saying that it hurts notes it"),
            Line("my back hurts and I'm overweight", "jeg har vondt i ryggen og jeg er overvektig", "Gentle advice around what hurts"),
        )),
        Group("With an AI key", needsAi = true, lines = listOf(
            Line("I did the same as Monday but 5 kilos more", "samme som på mandag, men 5 kilo mer", "Works it out from your log"),
            Line("have I trained legs this week", "har jeg trent bein denne uka", "Answers from your log"),
        )),
    )
}
