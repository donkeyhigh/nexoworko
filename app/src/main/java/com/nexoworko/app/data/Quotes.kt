package com.nexoworko.app.data

import java.time.LocalDate
import kotlin.random.Random

data class Quote(val text: String, val who: String, val show: String) {
    /** The character and the show, also when they share a name. */
    val credit get() = "$who · $show"
}

object Quotes {
    /** One per line: text | speaker | show */
    val all: List<Quote> = """
        Gotta set the tone, boys!|Shoresy|Shoresy
        Who's gonna set the fucking tone?!|Shoresy|Shoresy
        Set the fucking tone!|Shoresy|Shoresy
        Never lose again.|Shoresy|Shoresy
        You gotta hate to lose more than you love to win.|Shoresy|Shoresy
        Go till you can't go no more.|Shoresy|Shoresy
        Run 'em up and fill 'em in.|Shoresy|Shoresy
        Give your balls a tug!|Shoresy|Letterkenny / Shoresy
        Are you ready? Good, 'cause you're goin'!|Jim #1, #2 & #3|Shoresy
        The b'ys are buzzin'.|Shoresy / the team|Shoresy
        You're such a fucking beauty.|Shoresy|Shoresy
        This team will never lose again.|Shoresy|Shoresy
        If you can be one thing, be efficient.|Wayne|Letterkenny
        If you're not ten minutes early, you're late.|Wayne|Letterkenny
        Pitter patter, let's get at 'er.|Wayne|Letterkenny
        I love leg day like I love my wife.|Boomtown|Letterkenny
        Skip leg day? Give your balls a tug.|Reilly & Jonesy / Shoresy|Letterkenny
        Wheel, snipe, celly, boys!|Reilly & Jonesy|Letterkenny
        Ferda!|Reilly & Jonesy|Letterkenny
        When a friend asks for help, you help him.|Wayne|Letterkenny
        It's fucking embarrassing!|Coach|Letterkenny
        Appies and nappies, boys.|Reilly & Jonesy|Letterkenny
        Dirty fucking dangles, boys!|Reilly & Jonesy|Letterkenny
        Let's get that W, boys!|Reilly & Jonesy|Letterkenny
        Where's the sacrifice?|Jonesy|Letterkenny
        Oh, c'mon, where's your jam, bud?|Reilly|Letterkenny
        We only got one shot at this. One chance. One win.|Coach|Letterkenny
        I see the muscle shirt came today. Muscles coming tomorrow?|Wayne|Letterkenny
        You're 10-ply, bud.|Wayne|Letterkenny
        Figure it out!|Wayne|Letterkenny
        Look, if you are coming, come correct.|Coach|Letterkenny
        Take down the sniper, boys!|Reilly & Jonesy|Letterkenny
        I'd be so good to you.|Shoresy|Shoresy
        If you're a sniper, you're a sniper.|Shoresy|Shoresy
        Big city slams, boys!|Reilly & Jonesy|Letterkenny
        You're such a fucking beauty, I sometimes forget what an odd-looking east coast cunt you are.|Shoresy|Shoresy
        If you've got a problem with Canada Gooses, you've got a problem with me, and I suggest you let that one marinate.|Wayne|Letterkenny
        There's such a thing as too much horn talk and a fella ought to be aware of it.|Wayne|Letterkenny
        Love is a lot like a hockey game. You gotta keep your head up.|Reilly & Jonesy|Letterkenny
        I'm not gonna stop until you love me.|Shoresy|Shoresy
        Dibs on digis!|Reilly & Jonesy|Letterkenny
        Who brought the fucking rocket, boys?|Reilly & Jonesy|Letterkenny
        Whose billet sister is a fucking rocket, boys?|Reilly & Jonesy|Letterkenny
        Is she a rocket? She's a total rocket.|Reilly & Jonesy|Letterkenny
    """.trimIndent().lines().map { line -> line.split("|").let { Quote(it[0], it[1], it[2]) } }

    /** The ones that suit a new record. */
    val forRecords: List<Quote> = listOf(
        "Never lose again.", "You're such a fucking beauty.", "This team will never lose again.", "The b'ys are buzzin'.", "Set the fucking tone!",
        "Give your balls a tug!", "Wheel, snipe, celly, boys!", "Ferda!", "Dirty fucking dangles, boys!", "Big city slams, boys!",
    ).map { text -> all.first { it.text == text } }

    /** Same quote all day. Every quote appears once before any repeats; [skip] is how many times the user asked for another. */
    fun forDay(day: LocalDate, skip: Int = 0): Quote {
        val n = day.toEpochDay()
        val order = all.shuffled(Random(Math.floorDiv(n, all.size.toLong())))
        return order[(Math.floorMod(n, all.size.toLong()).toInt() + skip) % all.size]
    }
}
