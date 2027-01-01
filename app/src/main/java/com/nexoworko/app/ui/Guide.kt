package com.nexoworko.app.ui

/** Everything worth saying. The tests read every line through the parser, so this list cannot promise too much. */
object Guide {
    data class Line(val phrase: String, val does: String)
    data class Group(val title: String, val lines: List<Line>, val needsAi: Boolean = false)

    val groups = listOf(
        Group("Log a set", listOf(
            Line("bench press 80 kilos 8 reps", "Logs one set"),
            Line("80 for 8", "Same exercise as on screen"),
            Line("8 reps", "Same weight as last"),
            Line("squat 3 sets of 5 at 100 kilos", "Logs several sets"),
            Line("bench press 60 for 10 then 80 for 8", "Different sets in one go"),
            Line("yesterday at 6 pm I did bench press 80 kilos 8 reps", "Logged at that time"),
            Line("squat 100 kilos 5 reps two hours ago", "Also \"this morning\" or \"on Monday\""),
            Line("warm up bench press 40 kilos 10 reps", "Kept out of averages and records"),
            Line("bench press 180 pounds 8 reps", "Pounds are converted"),
            Line("leg press 140 kilos 3 reps 2 sets", "Any order works"),
            Line("leg press 140 kilos 8 reps to failure", "Marks the set as to failure"),
            Line("leg press 100 kilos 8 reps drop set 60 kilos 12 reps", "A drop down set after the first"),
            Line("leg press 80 kilos 12 myo reps", "Marks it as MYO rep"),
            Line("plank 60 seconds", "Time instead of reps"),
            Line("I did bench press 80 kilos 8 reps", "Works in the talk with the coach too, also without an AI key"),
            Line("treadmill 5 km 30 minutes", "Cardio"),
        )),
        Group("Repeat and undo", listOf(
            Line("same again", "Repeats the last set"),
            Line("no, I meant 12", "Corrects the last set"),
            Line("same with 5 kilos more", "Logs it again, heavier"),
            Line("undo", "Removes the last set"),
        )),
        Group("Find your way", listOf(
            Line("bench press", "Goes to that exercise"),
            Line("next exercise", "Next one in the plan"),
            Line("superset with barbell row", "Switches between two exercises"),
            Line("end superset", "Back to one exercise"),
            Line("what can I say", "Opens this list"),
            Line("my commands", "Opens your own commands"),
            Line("my equipment", "Opens the list of what you have"),
            Line("my week", "Opens your week plan"),
            Line("body goals", "Opens weight, waist and other measurements"),
            Line("finish workout", "Saves the workout"),
        )),
        Group("Rest", listOf(
            Line("rest 90 seconds", "Starts the timer"),
            Line("always rest 3 minutes", "Remembered for this exercise"),
        )),
        Group("Ask", listOf(
            Line("how do I do a push-up", "Shows and reads how it is done"),
            Line("what did I deadlift last time", "Reads your last session"),
            Line("what is my best squat", "Reads your record"),
        )),
        Group("Goals", listOf(
            Line("my goal is 100 kilos in bench press", "One goal per exercise"),
            Line("goal squat 120 kilos 5 reps", "With reps"),
            Line("how far to my goal", "Reads what is left"),
            Line("remove my goal", "For the exercise on screen"),
        )),
        Group("Favorites", listOf(
            Line("favorite leg press", "Gives it a star, so it comes first"),
            Line("remove leg press from favorites", "Takes the star away"),
        )),
        Group("You", listOf(
            Line("I'm fasted", "Marks the session"),
            Line("not fasted", "Takes it back"),
            Line("monthly report", "Training, fasting and weight in one month"),
            Line("start fasting", "Starts the fasting clock"),
            Line("stop fasting", "Ends the fast"),
            Line("how long have I fasted", "The clock, and how much is left"),
            Line("fasting goal 18 hours", "Sets the goal"),
            Line("I weigh 82.5 kilos", "Saves your body weight"),
            Line("my left shoulder hurts", "Shows what to swap"),
            Line("my left knee hurts 6 out of 10", "Also writes down how much"),
            Line("my shoulder is better", "Removes the warning"),
        )),
        Group("Just talk", listOf(
            Line("I'm about to eat a bunch of ice cream", "A friendly word and something small to do first"),
            Line("I can't be bothered to train today", "Gets you started"),
            Line("the scale won't move", "Weight, muscle and patience"),
            Line("I'm proud of myself", "Somebody to share it with"),
            Line("give me a pep talk", "Any time. With an AI key it answers what you really said"),
        )),
        Group("Coach", needsAi = true, lines = listOf(
            Line("coach", "Opens the coach. It is an AI, so check with a doctor when it matters"),
            Line("help me set up a workout routine for a beginner", "Builds a week with a goal for every day"),
            Line("I want to lose weight", "Advice and exercises"),
            Line("my back hurts, what should I do", "Advice. Just saying that it hurts notes it"),
            Line("my back hurts and I'm overweight", "Gentle advice around what hurts"),
        )),
        Group("With an AI key", needsAi = true, lines = listOf(
            Line("I did the same as Monday but 5 kilos more", "Works it out from your log"),
            Line("have I trained legs this week", "Answers from your log"),
        )),
    )
}
