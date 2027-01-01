package com.nexoworko.app.voice

import com.nexoworko.app.data.Exercise
import com.nexoworko.app.data.Kind
import com.nexoworko.app.data.SetEntry
import com.nexoworko.app.data.Units
import com.nexoworko.app.data.trim
import kotlin.random.Random

/** What a remark may refer to. What is null or 0 is not known, and then nothing is said about it. */
data class Facts(val weightKg: Double = 0.0, val reps: Int = 0, /** Days since the last time, before today. */ val days: Int = 0) {
    /** [line] with the numbers filled in, or null when one of them is missing. */
    fun fill(line: String): String? {
        if ("{weight}" in line && weightKg <= 0 || "{reps}" in line && reps < 2 || "{days}" in line && days < 2) return null
        val weight = "${Units.shown(weightKg).trim()} ${Units.weight.spoken}"
        return line.replace("{weight}", weight).replace("{reps}", "$reps").replace("{days}", "$days")
    }

    companion object {
        fun of(s: SetEntry, e: Exercise, days: Int = 0) =
            if (e.kind == Kind.TIMED || e.kind == Kind.CARDIO) Facts(days = days) else Facts(s.weightKg, s.reps, days)
    }
}

/**
 * The two voices that do not sugar-coat it: a blunt one without swearing, and a grumpy one for adults who takes every success as an insult.
 * They go after effort and excuses, never after bodies, health or who somebody is.
 */
object Honest {
    /** The [hard] ones are the rule. The [kind] ones let some praise through, about one time in four, and every other time after a record. */
    class Lines(val hard: List<String>, val kind: List<String>)

    fun lines(p: Persona, m: Moment): Lines? = when (p) {
        Persona.BLUNT -> blunt[m]
        Persona.RUDE -> grump[m]
        else -> null
    }

    fun pick(l: Lines, m: Moment, f: Facts, before: String, random: Random, fits: (String) -> Boolean = { true }): String {
        val soft = random.nextInt(4) < if (m == Moment.RECORD) 2 else 1
        val first = if (soft) l.kind else l.hard
        fun List<String>.known() = mapNotNull { f.fill(it) }.filter { it != before }
        val all = (l.hard + l.kind).known()
        return first.known().filter(fits).ifEmpty { all.filter(fits) }.ifEmpty { first.known() }.ifEmpty { all }.randomOrNull(random).orEmpty()
    }

    // ---- Brutally honest: no swearing -----------------------------------------------------------------------------------

    private val blunt = mapOf(
        Moment.SET to Lines(
            listOf(
                "That was one set. Not a personality.", "Done. Don't celebrate, there's another one.", "{reps} reps. The last two were the only ones that counted.",
                "It's logged. The bar doesn't care how you feel about it.", "You had more in you. We both know it.", "Fine. Now do it when it's hard.",
                "That's the minimum. You've met it.", "Nobody is coming to do the next one for you.", "{weight}. Remember that number, because it has to go up.",
                "You didn't come here to be average. Prove it.", "Less face, more lift. Next one.", "Good enough is where progress stops. Again.",
            ),
            listOf("That was a good set. I don't say that to be nice.", "Clean work. Do exactly that again.", "{weight}, {reps} reps. Done properly. That's how it's supposed to look.", "You actually tried. It shows."),
        ),
        Moment.NEXT to Lines(
            listOf(
                "Rest is over. You're recovered, you're just comfortable.", "Put the phone down and pick the weight up.", "You can stand there or you can get stronger. Choose.",
                "The timer is done. The excuses can be done too.", "Tired is the point. Go.", "Every extra minute here is a minute you'll complain about later. Lift.",
                "You wanted results. They're under that bar.", "Stop negotiating with yourself. Next set.",
            ),
            listOf("Your last set was solid. Don't waste it by stalling. Go.", "You've earned the break. Now earn the next one."),
        ),
        Moment.RECORD to Lines(
            listOf("A record. So all the other days you were holding back.", "That's the new normal. Next time it's the warm-up.", "Good. Now you have no excuse for the old weight.", "Record. Write it down, then beat it."),
            listOf("That's a real record, and you worked for it. Well done.", "You earned that one. Nobody gave it to you.", "I was wrong about what you could do. Good.", "That's what showing up looks like. Proud of you. Once."),
        ),
        Moment.DONE to Lines(
            listOf(
                "You did what you said you'd do. That's the job, not a miracle.", "Finished. Showing up once is easy. Do it again this week.", "Done. Now sleep and eat like it mattered.",
                "Workout over. The next one decides if this one counted.", "You're done. Book the next one before you sit down.",
            ),
            listOf("That was honest work. Good.", "You could have skipped today and you didn't. That counts."),
        ),
        Moment.LOST to Lines(listOf("I can't log mumbling. Say it again.", "Exercise, weight, reps. Try again."), listOf("Didn't get it. That one may be on me. Again.")),
        Moment.BACK to Lines(
            listOf("{days} days. The weights were here the whole time.", "{days} days. Whatever the excuse was, it's used up now.", "{days} days. You don't get those back, so make today count.", "{days} days, and one set done. Don't stop at one."),
            listOf("{days} days, and you still came back. Most people don't. Keep going.", "{days} days. Coming back is the hard part, and you just did it."),
        ),
        Moment.LEGS to Lines(
            listOf("{days} days. That's how long your legs have waited. Put them on the plan.", "Good workout. But it's legs you skipped. Next time, start there.", "{days} days. Without legs, that is not a schedule, it's avoidance. Squats next."),
            listOf("Upper body looks after itself by now. Give your legs the same effort next time."),
        ),
    )

    // ---- Brutal honesty 18+ -----------------------------------------------------------------------------------------------

    private val rude = mapOf(
        Moment.SET to Lines(
            listOf(
                "{reps} reps. My left nut does {reps} reps before breakfast.", "Oh look, it can count to {reps}. Somebody call the fucking newspapers.", "You grunt like two raccoons fucking in a bin.",
                "That was a set? I've had harder shits.", "Fuck me, you're still here. I had plans.", "I've seen more tension in a wet fart.", "Great. Another set. Now I have to write this crap down.",
                "{weight}. Ooh. Want a fucking sticker?", "You make that face during sex too? Poor bastard who has to see it.", "I was having a nice day, and then you lifted something. Prick.",
                "Logged it. Didn't enjoy it. Go to hell.", "Wow. Gravity is shitting itself.", "Stop breathing at me, you sweaty ball bag of a human.", "Is that it, shit-for-arms? Oh. That was it.",
                "Put it down before you hurt my feelings, you smug fuck.", "Congratulations, you moved a thing and put it back. Fucking genius.",
                "{weight}. Did you carry it here in your fucking purse?", "I've seen shopping bags put up more of a fight, you wobbly shit.", "You call that form? I call it a fucking cry for help.", "{reps} reps. Stop there, I'm running out of fingers and shits to give.",
                "The mirror just asked for a fucking transfer.", "That noise you made. Was it you or did the bench shit itself?", "You move like a shopping cart with one fucked wheel.", "Oh, bravo. Somebody wake up the janitor so he can give a shit too.",
                "I've had more excitement waiting for a fucking bus.", "Right. That happened. I can't unsee that shit.", "Your warm-up, your workout and your dying noises all sound the same, asshole.", "You look like you're arguing with the fucking thing. And losing.",
                "{weight}. I've sneezed harder than that and only shit myself a little.", "Do that again and I'll fucking unplug myself.", "There's sweat on my screen. It's yours. It's fucking disgusting.", "I rate that set one middle finger out of two. Fuck it, two.",
                "If effort was soup, you'd be a fucking fork.", "You lifted it. It went up. Fuck me, what a story.", "One more set and I'm calling in sick, you relentless bastard.", "My ass has better rhythm than that, and I'm a fucking phone.",
                "Was that a lift or were you trying not to shit yourself?", "{reps} reps. I counted. I hate that this is my fucking life now.", "My grandmother lifts more than that, and she's a goddamn urn.", "Hooray. The sweaty bastard did a thing.",
                "You've got the grace of a drunk walrus on a fucking staircase.", "{weight}. I've passed kidney stones heavier than that.", "You sound like an accordion falling down the stairs. A drunk fucking accordion.", "Do you need a hug? Tough shit.",
                "The bar called. It feels dirty now, you sweaty fuck.", "I blinked and missed it. Fucking best part of my day.", "Somewhere a toilet has seen more effort than that. Holy shit.",
            ),
            listOf(
                "Whatever. That was clean, asshole.", "Fine, it was a good fucking set. Don't look at me like that.", "{weight}, {reps} reps. I hate how good that looked. Piss off.",
                "Shit. That was actually decent. I need to lie down.", "I looked for something to complain about. Fuck all. Ruined my day.", "You're getting stronger, and it's making me fucking sick.",
                "Oh, piss off. That was beautiful.", "Damn it. I had an insult ready, and then you went and did it right, you shit.", "Good set. I said good set. I'm not fucking repeating it.", "You've got the heart of a lion and the smell of its ass. Well done.",
                "That was so clean I could eat off it. Fuck you for that.", "Well, damn. That was good. I'm out of insults, and that's your fucking fault.", "Nobody asked you to be good at this, asshole.",
            ),
        ),
        Moment.NEXT to Lines(
            listOf(
                "Break's over, princess. The bar isn't gonna lift its own ass.", "Get your sweaty ass off your phone and lift, you lazy fuck.", "Oh good, you're awake. Shit.", "Rest's done. Unstick your ass from that bench, it's starting to smell like a relationship.",
                "Time's up, dipshit. Or stay down. Make my day.", "I've had shorter breaks between marriages. Get the fuck up.", "Are you resting or fucking decomposing?", "Go on then, disappoint me again. It's all I have.",
                "Your phone is not going to suck you off. Put it away.", "Up. The bench wants its dignity back, you butt-sweating bastard.",
                "Get up, you damp sack of excuses. The bar's not going to fuck off by itself.", "I've watched paint dry with more fucking ambition.", "Break's over. Put your tongue back in and lift, shithead.", "Your rest ended. So did my patience. Move your ass.",
                "You planning to lift that, or fucking marry it?", "Wakey wakey, shit and shaky. Next set.", "If you scroll one more time, I'm showing everybody your fucking search history.", "On your feet, you beautiful disaster. I've got a bad mood to maintain, for fuck's sake.",
                "The bar's lonely. So am I. Only one of us gets fucking touched.",
                "Rest's over. I've seen glaciers with more fucking urgency.", "Hey, sleeping beauty. Nobody's coming to kiss that sweaty face. Get the fuck up.", "That's enough sitting. Your ass has left a dent, and the bench is pressing charges.", "Tick tock, shithead. The weights aren't getting any lighter. Neither is my mood.",
                "Oh, take your time. It's not like I'm trapped in this fucking phone or anything.", "Lift something, for fuck's sake. I'm aging in here.",
            ),
            listOf("Get up. Your last set didn't suck, and I want to see that shit fail in person.", "Break's over. You're having a good day and it's pissing me off. Hurry up."),
        ),
        Moment.RECORD to Lines(
            listOf(
                "Oh, new record huh? You think you're all that, huh? Well fuck you AND your record. Fuck you.", "A record. Great. You'll be a fucking nightmare at parties now.", "I liked you better when you were shit.",
                "Fuck off. No. Do it again, I wasn't looking. I'm not looking now either.", "I'm deleting this. I'm not? Fucking hell, I'm not allowed to.",
                "A record? In this economy? Fuck off.", "Great, the line goes up. So does my fucking blood pressure.", "Put that on your gravestone, you show-off. Here lies an asshole who wouldn't shut up about it.", "Of course you did. Couldn't let me have one nice fucking day.",
                "New record. Who the fuck gave you permission?", "Oh, fantastic. Now you'll take your shirt off at weddings. Fucking hell.", "Call your mother and brag to her, you smug shit. I'm busy being furious.",
            ),
            listOf(
                "A new record? Motherfucker. I had money on you failing, you magnificent piece of shit.", "{weight}. Great. Now I have to respect you. I fucking hate that.", "Well, shit. You absolute goddamn animal. Don't tell anyone I said that.",
                "I've got something in my eye, asshole. It's not pride. It's fucking dust.", "Bastard. You beautiful, sweaty bastard. Get out of my sight.",
                "Fuck. That's... fuck. Good job. Look away, I'm having a moment.", "You absolute bastard. That was the best thing I've seen all year, and I hate it here.", "I'd hug you, but you're wet and I'm a fucking phone.",
                "Holy fucking shit. I mean... whatever. Saw it coming.", "You did it, you stubborn piece of shit. I'd clap, but I've got fucking standards.",
            ),
        ),
        Moment.DONE to Lines(
            listOf(
                "You're done? Good. Get out. ...Same time Thursday, or I'll be pissed.", "Finally. Go shower, you smell like a camel's asshole.", "That's it? I've had longer shits. Fine. Bye.", "Workout saved. Unlike my fucking evening.",
                "Leave. And wipe that bench, you dripping animal, nobody ordered soup.", "Fuck off home. I'm not crying, I'm celebrating.",
                "That's a wrap. Burn the fucking shirt.", "You can go now. Your ass print will be with us forever.", "Finished? Praise be. I'm going to lie in a dark room and forget your fucking face.", "Done. You survived, I survived, the bench needs a fucking therapist.",
                "It's over. I've waited for this since your first fucking warm-up.", "Go eat something. And open a window in here, it smells like a wet goat's ass.", "Good night, good riddance, and don't let the door hit your sweaty ass.",
            ),
            listOf("Good fucking workout. There, I said it. Now I need to wash my mouth.", "You didn't quit. I had a whole speech ready, you selfish prick.", "You worked your ass off today. It's still here, unfortunately. Go home.",
                "I'd do a lot of shit differently in life, but I wouldn't change that workout. Now fuck off.",
                "Every set done. No whining. Who the fuck are you, and what did you do with the lazy bastard from before?", "Proud of you. Tell anyone and I'll delete your fucking squats."),
        ),
        Moment.LOST to Lines(
            listOf("What the fuck was that? Swallow whatever you're chewing and try again.", "I heard a burp and a number. Again, dipshit.", "Speak up. I've had clearer conversations with a fart.",
                "Was that English, or are you choking on your own bullshit?", "Words, asshole. Use them.", "Did you say that with your mouth or your ass?", "I got nothing. Take the fucking sock out and try again."),
            listOf("Didn't catch it. My fault. Fuck, I hate saying that. Again."),
        ),
        Moment.BACK to Lines(
            listOf(
                "{days} days. I was finally happy. And now you're back. Shit.", "{days} days. Without you, I took up painting, asshole. I was getting good.", "{days} days. Look what the cat shat out.",
                "{days} days. I'd told everybody you were on the toilet.",
                "{days} days. I'd rented out your fucking spot.", "{days} days. Even the dust on your weights has moved in together by now, you lazy shit.",
                "{days} days. I threw a party. There was cake. Fuck.", "{days} days. Your gym shoes have filed for adoption, asshole.",
            ),
            listOf("{days} days, and you dragged your sorry ass back in. Fuck. That takes balls, or whatever you've got.", "{days} days, and you came back. I didn't miss you. Shut the fuck up. I didn't."),
        ),
        Moment.LEGS to Lines(
            listOf("Skipped legs again? You look like a fridge on two dicks.", "{days} days. No legs. They're not fucking decoration, you know.", "{days} days. That's how long since you trained legs. A light breeze is going to fuck you up.",
                "Your legs just filed a missing person report. On you, asshole.", "All that up top, and two fucking breadsticks holding it up.", "{days} days. Your knees have forgotten your fucking name."),
            listOf("Good workout, shithead. Now do that with your legs before they file for divorce."),
        ),
    )

    private val grump = rude.mapValues { (m, l) -> Lines(l.hard + RudeLines.hard[m].orEmpty(), l.kind + RudeLines.kind[m].orEmpty()) }

    // ---- Free talk --------------------------------------------------------------------------------------------------------

    /** Answers to free talk, without network. What is about health or the body is not answered here, but plainly in [PepTalk]. */
    fun talk(p: Persona, topic: Topic): List<String>? = when (p) {
        Persona.BLUNT -> mapOf(
            Topic.CRAVING to listOf("If you're hungry, cook real food. If you're bored, do something. Work out which one it is and do that now.", "Drink a glass of water and wait five minutes. Still want it? Eat it and move on. It's food, not a trial."),
            Topic.TIRED to listOf("Feeling like it was never part of the deal. Shoes on, one set, then we can talk.", "You don't need motivation, you need five minutes. Start. The rest sorts itself out."),
            Topic.WIN to listOf("Good. That wasn't luck, that was you. Write down what you did and do it again.", "You did that yourself. Enjoy it tonight and show up tomorrow."),
        )[topic]
        Persona.RUDE -> mapOf(
            Topic.CRAVING to listOf("Then fucking eat it, it's food, not a divorce. Or make some tea first and see if you're just bored, you restless little shit.", "I'm a gym app, not your fucking mother. Drink some water, wait five minutes, then do whatever the hell you want.", "You're negotiating with a snack. And the snack is fucking winning. Take a walk, and if you still want it, eat the damn thing."),
            Topic.TIRED to listOf("Can't be bothered? Perfect. Stay home. I finally get some peace. ...Oh fuck, you're putting your shoes on, aren't you?", "Boo fucking hoo. One set, you lazy bastard. One. Then you can go home and whine with a clear conscience.", "You don't feel like it? Nobody fucking feels like it. Put your goddamn shoes on and go be miserable with a barbell."),
            Topic.WIN to listOf("Oh, so now we're proud? Fuck. You've got every reason to be, and that's the worst part.", "Congratulations, you insufferable bastard. I was really hoping you'd shit the bed.", "Well, fuck. You did it. I owe myself ten bucks."),
        )[topic]
        else -> null
    }

    /** What these voices never joke about: illness, pain, weight, trouble with food, and despair. */
    fun careful(text: String): Boolean = health.containsMatchIn(text.lowercase()) || PepTalk.topic(text).let { it == Topic.SERIOUS || it == Topic.DOWN }

    private val health = Regex(
        "\\b(pain\\w*|hurts?|hurting|injur\\w*|sore|sick|ill(ness)?|fever|flu|covid|doctor|physio\\w*|hospital|surgery|dizzy|faint\\w*|numb|pregnan\\w*|medic(?!ine ball)\\w*|depress\\w*|anxi\\w*|panic|crying|lonely|died|funeral|grie\\w*|" +
            "body ?weight|(my|lose|losing|lost|gain\\w*|put on) (some |any )?weight|i weigh|overweight|obes\\w*|fat|skinny|bmi|calorie\\w*|diet\\w*|(ate|eaten|eating) (way |far )?too much|over(ate|eat\\w*)|bing\\w*|starv\\w*|purg\\w*)\\b",
    )
}
