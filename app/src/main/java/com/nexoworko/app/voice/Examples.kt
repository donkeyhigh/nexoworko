package com.nexoworko.app.voice

import com.nexoworko.app.data.Units
import com.nexoworko.app.data.WeightUnit

/** What the app shows as things to say. The tests read them through the parser: all of [log] works, and nothing in [coach] is logged. */
object Examples {
    private val kilos get() = Units.weight == WeightUnit.KG

    /** For the LOG IT button. */
    fun log(kg: Boolean = kilos): List<String> =
        if (kg) listOf("Leg press 140 kilos, 3 reps, 2 sets", "Same again with 5 kilos more", "Bench press 80 kilos 8 reps", "Squat 3 sets of 5 at 100 kilos") + english
        else listOf("Leg press 300 pounds, 3 reps, 2 sets", "Same again with 10 pounds more", "Bench press 180 pounds 8 reps", "Squat 3 sets of 5 at 225 pounds") + english
    private val english = listOf("Yesterday at 6 pm I ran 5 km", "Start fasting", "Plank 60 seconds", "No, I meant 12", "What is my best squat")

    /** For the coach. Blunt on purpose, and never a way to get thin that hurts anybody. */
    fun coach(kg: Boolean = kilos): List<String> = listOf(
        "I'm fat, my back hurts and I don't want to go outside..",
        "Help me lose weight, I have unlimited resources.",
        "I need more muscles! Quick!",
        "I have a wedding in 3 months and I need to lose ${if (kg) "9 kilos" else "20 pounds"}. Set up a plan for me.",
        "I ate a whole pizza. Alone. Fix me.",
        "Be brutally honest: why am I not getting stronger?",
        "My couch and I are in a serious relationship. Help.",
        "I get out of breath tying my shoes. Where do I start?",
        "My arms are cooked spaghetti. Do something about it.",
        "I have skipped leg day since high school.",
        "Give me a plan even I can't weasel out of.",
        "I have 20 minutes, two dumbbells and no excuses left.",
        "My back is 90 years old. The rest of me is 40.",
        "I pay for the gym like it's a charity.",
    )

    /** What the coach's page suggests: two for fun, then goals, then help to get going. A tap asks the coach, which asks back until the goal is clear. */
    class Starters(val silly: List<String>, val goals: List<String>, val start: List<String>, /** About the app itself. These are answered without an AI too. */ val app: List<String>)
    fun starters(kg: Boolean = kilos) = Starters(
        listOf("My back is 90 years old. The rest of me is 40.", "I ate a whole pizza. Alone. Fix me."),
        listOf("I want to build my arms", "I want to lose ${if (kg) "5 kilos" else "10 pounds"} in 1 month", "I want to do my first pull-up", "I want a stronger back"),
        listOf("Make me a week plan", "I'm new to this. Where do I start?", "What should I train today?"),
        listOf("How do I fix a set that went wrong?", "How do I get a widget on my home screen?", "What do DDS and MYO mean?", "How do I change the voice?"),
    )

    /** Every one of [all] in random order, then all over again, never the same twice in a row. */
    fun <T> shuffled(all: List<T>, random: kotlin.random.Random = kotlin.random.Random): Sequence<T> = sequence {
        var last: T? = null
        while (true) {
            val round = all.shuffled(random).let { if (it.size > 1 && it[0] == last) it.drop(1) + it[0] else it }
            yieldAll(round)
            last = round.last()
        }
    }
}
