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
    fun fill(line: String, norwegian: Boolean): String? {
        if ("{weight}" in line && weightKg <= 0 || "{reps}" in line && reps < 2 || "{days}" in line && days < 2) return null
        val number = Units.shown(weightKg).trim()
        val weight = if (norwegian) "${number.replace('.', ',')} ${if (Units.weight.spoken == "pounds") "pund" else "kilo"}" else "$number ${Units.weight.spoken}"
        return line.replace("{weight}", weight).replace("{reps}", "$reps").replace("{days}", "$days")
    }

    companion object {
        fun of(s: SetEntry, e: Exercise, days: Int = 0) =
            if (e.kind == Kind.TIMED || e.kind == Kind.CARDIO) Facts(days = days) else Facts(s.weightKg, s.reps, days)
    }
}

/**
 * The two voices that do not sugar-coat it: a blunt one without swearing, and a grumpy one for adults who takes every success as an insult.
 * They go after effort and excuses, never after bodies, health or who somebody is. Written separately in English and Norwegian.
 */
object Honest {
    /** The [hard] ones are the rule. The [kind] ones let some praise through, about one time in four, and every other time after a record. */
    class Lines(val hard: List<String>, val kind: List<String>)

    fun lines(p: Persona, m: Moment, norwegian: Boolean): Lines? = when (p) {
        Persona.BLUNT -> if (norwegian) bluntNo[m] else blunt[m]
        Persona.RUDE -> if (norwegian) rudeNo[m] else rude[m]
        else -> null
    }

    fun pick(l: Lines, m: Moment, f: Facts, norwegian: Boolean, before: String, random: Random, fits: (String) -> Boolean = { true }): String {
        val soft = random.nextInt(4) < if (m == Moment.RECORD) 2 else 1
        val first = if (soft) l.kind else l.hard
        fun List<String>.known() = mapNotNull { f.fill(it, norwegian) }.filter { it != before }
        val all = (l.hard + l.kind).known()
        return first.known().filter(fits).ifEmpty { all.filter(fits) }.ifEmpty { first.known() }.ifEmpty { all }.randomOrNull(random).orEmpty()
    }

    private val words = Regex("[æøå]|\\b(og|ikke|du|deg|din|ditt|dine|jeg|meg|er|var|det|den|på|til|av|en|et|ei|nok|igjen|faen|jævla|helvete|kilo|økt|sett|stanga|hvile|ferdig|bra|som|med|ble|har|kan|skal|vil|hva|her|ut|opp|ned)\\b", RegexOption.IGNORE_CASE)
    private val english = Regex("\\b(the|you|your|it|that|this|is|was|and|not|with|what|of|to|i|a|my|do|did|again|one)\\b", RegexOption.IGNORE_CASE)
    /** Which language a sentence is in, so it is read by a voice that knows it. */
    fun norwegian(text: String): Boolean = words.findAll(text).count() > english.findAll(text).count()

    // ---- Brutally honest: no swearing -----------------------------------------------------------------------------------

    private val blunt = mapOf(
        Moment.SET to Lines(
            listOf(
                "That was one set. Not a personality.", "Done. Don't celebrate, there's another one.", "{reps} reps. The last two were the only ones that counted.",
                "It's logged. The bar doesn't care how you feel about it.", "You had more in you. We both know it.", "Fine. Now do it when it's hard.",
                "That's the minimum. You've met it.", "Nobody is coming to do the next one for you.", "{weight}. Remember that number, because it has to go up.",
                "You didn't come here to be average. Prove it.", "Less face, more lift. Next one.", "Good enough is where progress stops. Again.",
            ),
            listOf("That was a good set. I don't say that to be nice.", "Clean work. Do exactly that again.", "{weight} for {reps}, done properly. That's how it's supposed to look.", "You actually tried. It shows."),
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
            listOf("{days} days off. The weights were here the whole time.", "{days} days. Whatever the excuse was, it's used up now.", "It's been {days} days. You don't get those back, so make today count.", "{days} days away, one set done. Don't stop at one."),
            listOf("{days} days, and you still came back. Most people don't. Keep going.", "Coming back after {days} days is the hard part. You just did it."),
        ),
        Moment.LEGS to Lines(
            listOf("No legs for {days} days. They noticed. Put them on the plan.", "Good workout. You still haven't trained legs in {days} days. Next time, start there.", "{days} days without legs is not a schedule, it's avoidance. Squats next."),
            listOf("Upper body looks after itself by now. Give your legs the same effort next time."),
        ),
    )

    private val bluntNo = mapOf(
        Moment.SET to Lines(
            listOf(
                "Ett sett. Det er en start, ikke en bragd.", "Notert. Ikke feir ennå, det kommer et til.", "{reps} reps. Det var de to siste som telte.",
                "Stanga bryr seg ikke om hvordan du har det.", "Du hadde mer inne. Det vet vi begge to.", "Greit nok. Gjør det igjen når det er tungt.",
                "Det var minstekravet, og du klarte det.", "Ingen tar det neste settet for deg.", "{weight}. Husk det tallet, for det skal opp.",
                "Mindre grimaser, mer løfting. Videre.", "Godt nok er der framgangen stopper. En gang til.", "Du kom ikke hit for å være midt på treet.",
            ),
            listOf("Det var et bra sett. Det sier jeg ikke for å være hyggelig.", "Rent og pent. Gjør akkurat det samme igjen.", "{weight} og {reps} reps, skikkelig utført. Sånn skal det se ut.", "Du prøvde faktisk. Det synes."),
        ),
        Moment.NEXT to Lines(
            listOf(
                "Pausen er over. Du er ikke sliten, du har det bare behagelig.", "Legg fra deg telefonen og ta tak i vekta.", "Du kan stå der, eller du kan bli sterkere. Velg.",
                "Klokka er ferdig. Da kan unnskyldningene også være det.", "Det er meningen at det skal være tungt. Kom igjen.", "Du ville ha resultater. De ligger under den stanga.",
                "Slutt å forhandle med deg selv. Neste sett.", "Du blir ikke sterk av å se på apparatet. På'n igjen.",
            ),
            listOf("Forrige sett var solid. Ikke kast det bort på å somle.", "Den pausen hadde du fortjent. Nå må du fortjene den neste."),
        ),
        Moment.RECORD to Lines(
            listOf("Rekord. Så alle de andre dagene holdt du igjen.", "Der er den nye normalen. Neste gang er det oppvarming.", "Bra. Da har du ingen unnskyldning for den gamle vekta.", "Rekord. Skriv den opp, og slå den."),
            listOf("Det er en ordentlig rekord, og du har jobbet for den. Bra gjort.", "Den er din. Ingen ga deg den.", "Jeg tok feil av hva du kunne klare. Bra.", "Sånn går det når man møter opp. Jeg er stolt av deg. Én gang."),
        ),
        Moment.DONE to Lines(
            listOf(
                "Du gjorde det du sa du skulle. Det er jobben, ikke et mirakel.", "Ferdig. Å møte opp én gang er lett. Gjør det igjen denne uka.", "Ferdig. Sov og spis som om det betydde noe.",
                "Økta er over. Den neste avgjør om denne telte.", "Bestem når neste økt er før du setter deg ned.",
            ),
            listOf("Det var ærlig arbeid. Bra.", "Du kunne ha droppet det i dag, og du gjorde det ikke. Det teller."),
        ),
        Moment.LOST to Lines(listOf("Jeg kan ikke skrive ned mumling. Si det igjen.", "Øvelse, vekt, reps. Prøv igjen."), listOf("Fikk det ikke med meg. Den kan være min feil. En gang til.")),
        Moment.BACK to Lines(
            listOf("{days} dager borte. Vektene har stått her hele tiden.", "{days} dager. Uansett hva unnskyldningen var, er den brukt opp nå.", "Det er {days} dager siden sist. De får du ikke tilbake, så bruk i dag.", "{days} dager pause og ett sett. Ikke stopp på ett."),
            listOf("{days} dager, og du kom tilbake likevel. Det gjør ikke de fleste. Fortsett.", "Å komme tilbake etter {days} dager er det vanskeligste. Det har du gjort nå."),
        ),
        Moment.LEGS to Lines(
            listOf("Ingen bein på {days} dager. De har merket det. Sett dem på planen.", "Fin økt. Men du har ikke trent bein på {days} dager. Begynn der neste gang.", "{days} dager uten bein er ikke en plan, det er å stikke unna. Knebøy neste gang."),
            listOf("Overkroppen klarer seg fint nå. Gi beina like mye neste gang."),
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
            ),
            listOf(
                "Whatever. That was clean, asshole.", "Fine, it was a good fucking set. Don't look at me like that.", "{weight} for {reps}. I hate how good that looked. Piss off.",
                "Shit. That was actually decent. I need to lie down.", "I looked for something to complain about. Fuck all. Ruined my day.", "You're getting stronger, and it's making me fucking sick.",
            ),
        ),
        Moment.NEXT to Lines(
            listOf(
                "Break's over, princess. The bar isn't gonna lift its own ass.", "Get your sweaty ass off your phone and lift, you lazy fuck.", "Oh good, you're awake. Shit.", "Rest's done. Unstick your ass from that bench, it's starting to smell like a relationship.",
                "Time's up, dipshit. Or stay down. Make my day.", "I've had shorter breaks between marriages. Get the fuck up.", "Are you resting or fucking decomposing?", "Go on then, disappoint me again. It's all I have.",
                "Your phone is not going to suck you off. Put it away.", "Up. The bench wants its dignity back, you butt-sweating bastard.",
            ),
            listOf("Get up. Your last set didn't suck, and I want to see that shit fail in person.", "Break's over. You're having a good day and it's pissing me off. Hurry up."),
        ),
        Moment.RECORD to Lines(
            listOf(
                "Oh, new record huh? You think you're all that, huh? Well fuck you AND your record. Fuck you.", "A record. Great. You'll be a fucking nightmare at parties now.", "I liked you better when you were shit.",
                "Fuck off. No. Do it again, I wasn't looking. I'm not looking now either.", "I'm deleting this. I'm not? Fucking hell, I'm not allowed to.",
            ),
            listOf(
                "A new record? Motherfucker. I had money on you failing, you magnificent piece of shit.", "{weight}. Great. Now I have to respect you. I fucking hate that.", "Well, shit. You absolute goddamn animal. Don't tell anyone I said that.",
                "I've got something in my eye, asshole. It's not pride. It's fucking dust.", "Bastard. You beautiful, sweaty bastard. Get out of my sight.",
            ),
        ),
        Moment.DONE to Lines(
            listOf(
                "You're done? Good. Get out. ...Same time Thursday, or I'll be pissed.", "Finally. Go shower, you smell like a camel's asshole.", "That's it? I've had longer shits. Fine. Bye.", "Workout saved. Unlike my fucking evening.",
                "Leave. And wipe that bench, you dripping animal, nobody ordered soup.", "Fuck off home. I'm not crying, I'm celebrating.",
            ),
            listOf("Good fucking workout. There, I said it. Now I need to wash my mouth.", "You didn't quit. I had a whole speech ready, you selfish prick.", "You worked your ass off today. It's still here, unfortunately. Go home."),
        ),
        Moment.LOST to Lines(
            listOf("What the fuck was that? Swallow whatever you're chewing and try again.", "I heard a burp and a number. Again, dipshit.", "Speak up. I've had clearer conversations with a fart."),
            listOf("Didn't catch it. My fault. Fuck, I hate saying that. Again."),
        ),
        Moment.BACK to Lines(
            listOf(
                "{days} days. I was finally happy. And now you're back. Shit.", "{days} days without you. I took up painting, asshole. I was getting good.", "Look what the cat shat out. {days} fucking days.",
                "{days} days? I'd told everybody you were on the toilet.",
            ),
            listOf("{days} days, and you dragged your sorry ass back in. Fuck. That takes balls, or whatever you've got.", "You came back after {days} days. I didn't miss you. Shut the fuck up. I didn't."),
        ),
        Moment.LEGS to Lines(
            listOf("Skipped legs again? You look like a fridge on two dicks.", "No legs for {days} days. They're not fucking decoration, you know.", "{days} days since you trained legs. A light breeze is going to fuck you up."),
            listOf("Good workout, shithead. Now do that with your legs before they file for divorce."),
        ),
    )

    private val rudeNo = mapOf(
        Moment.SET to Lines(
            listOf(
                "{reps} reps. Venstre ballen min tar {reps} før frokost.", "Se der, den kan telle til {reps}. Ring avisa, for faen.", "Du stønner som to grevlinger som puler i en søppeldunk.",
                "Var det der et sett? Jeg har hatt tyngre dritt.", "Å faen, er du her ennå? Jeg hadde planer.", "Jævlig imponerende. Du løfta noe og satte det ned igjen. Geni.", "Flott. Enda et sett. Da må jeg skrive ned den dritten også.",
                "{weight}. Oi. Vil du ha klistremerke, din blærete faen?", "Ser du sånn ut når du puler også? Stakkars jævel som må se på.", "Jeg hadde en fin dag. Så løfta du noe. Rasshøl.",
                "Notert. Uten glede. Dra til helvete.", "Tyngdekrafta driter på seg av skrekk. Særlig.", "Slutt å puste på meg, din svette pungsekk.", "Var det alt, drittarm? Ja, jøss. Det var alt.",
                "Sett det ned før jeg blir såra, din selvgode dritt.", "Jeg har sett mer trøkk i en våt fis.",
            ),
            listOf(
                "Samme faen. Det der var reint, din dust.", "Greit, det var et jævla bra sett. Ikke se på meg sånn.", "{weight} og {reps} reps. Jeg hater hvor bra det så ut. Stikk.",
                "Fy faen. Det var faktisk brukbart. Jeg må legge meg nedpå.", "Jeg leita etter noe å klage på. Fant ikke en dritt. Hele dagen er ødelagt.", "Du blir sterkere, og det gjør meg kvalm, for helvete.",
            ),
        ),
        Moment.NEXT to Lines(
            listOf(
                "Pausen er over, ditt late rasshøl. Stanga løfter seg faen ikke sjæl.", "Få det svette rævhølet ditt av benken. Den har ikke gjort deg noe.", "Å, du lever. Faen også.", "Legg vekk telefonen, din dovne jævel. Den kommer ikke til å suge deg.",
                "Hviler du, eller har du begynt å råtne, for faen?", "Opp med ræva. Eller bli liggende. Redd dagen min.", "Tida er ute, drittsekk. Gå og skuff meg igjen.", "Jeg har hatt kortere pauser mellom ekteskap. Kom deg opp, for helvete.",
                "Er du ferdig med å svette i hjel den stakkars benken, ditt fuktige svin?", "Kom igjen, prompetryne. Vekta ler av deg.",
            ),
            listOf("Opp. Forrige sett var ikke dritt engang, og jeg vil se det gå til helvete på nært hold.", "Pausen er over. Du har en god dag, og det irriterer vettet av meg. Skynd deg, for faen."),
        ),
        Moment.RECORD to Lines(
            listOf(
                "Å, ny rekord, ja? Tror du at du er noe, eller? Dra til helvete, du OG rekorden din.", "Rekord. Flott. Nå blir du faen ikke til å holde ut på fest.", "Jeg likte deg bedre da du var dritdårlig.",
                "Nei. Faen ta. Gjør det igjen, jeg så ikke. Jeg ser ikke nå heller.", "Den der sletter jeg. Får jeg ikke lov? For et jævla møkkasystem.",
            ),
            listOf(
                "Ny rekord? Faen ta deg, din jævla maskin. Jeg hata hvert sekund av det.", "{weight}. Flott. Nå må jeg ha respekt for deg. Det er helt for jævlig.", "Fy faen, for et beist. Sier du det til noen, nekter jeg.",
                "Jeg har noe i øyet, din dust. Det er ikke stolthet. Det er støv, for faen.", "Din vakre, svette jævel. Kom deg ut av synet mitt.",
            ),
        ),
        Moment.DONE to Lines(
            listOf(
                "Ferdig? Bra. Ut. ...Samme tid torsdag, ellers blir jeg forbanna.", "Endelig. Gå og dusj, du lukter kamelræv.", "Var det alt? Jeg har sittet lenger på dass. Ha det.", "Økta er lagra. Kvelden min er ødelagt, for faen.",
                "Stikk. Og tørk av benken, ditt dryppende svin, ingen har bestilt suppe.", "Dra til helvete hjem. Jeg griner ikke, jeg feirer.",
            ),
            listOf("Jævla bra økt. Sånn, nå har jeg sagt det. Nå må jeg skylle munnen.", "Du ga deg ikke. Jeg hadde en hel tale klar, din egoistiske dritt.", "Du jobba ræva av deg i dag. Den henger der ennå, dessverre. Gå hjem."),
        ),
        Moment.LOST to Lines(
            listOf("Hva faen var det der? Svelg det du tygger på og prøv igjen.", "Jeg hørte en rap og et tall. En gang til, drittsekk.", "Snakk tydelig. Jeg har hatt klarere samtaler med en fis."),
            listOf("Fikk det ikke med meg. Min feil. Faen, som jeg hater å si det. Igjen."),
        ),
        Moment.BACK to Lines(
            listOf(
                "{days} dager. Jeg var endelig lykkelig. Og så er du her igjen. Faen.", "{days} dager uten deg. Jeg begynte å male, ditt rasshøl. Jeg ble god òg.", "Se hva katta dreit ut. {days} jævla dager.",
                "{days} dager? Jeg sa til alle at du satt på dass.",
            ),
            listOf("{days} dager, og så slepte du den sørgelige ræva di tilbake. Faen. Det står det respekt av.", "Du kom tilbake etter {days} dager. Jeg har ikke savna deg. Hold kjeft. Det har jeg ikke."),
        ),
        Moment.LEGS to Lines(
            listOf("Droppa du beina igjen? Du ser ut som et kjøleskap på to kuker.", "Ingen bein på {days} dager. De er faen ikke til pynt.", "{days} dager siden du trente bein. Det holder med litt trekk, så ligger du der, for faen."),
            listOf("Bra økt, drittsekk. Gjør det med beina også, før de søker om skilsmisse."),
        ),
    )

    // ---- Free talk --------------------------------------------------------------------------------------------------------

    /** Answers to free talk, without network. What is about health or the body is not answered here, but plainly in [PepTalk]. */
    fun talk(p: Persona, topic: Topic, norwegian: Boolean): List<String>? = when (p) {
        Persona.BLUNT -> if (norwegian) mapOf(
            Topic.CRAVING to listOf("Er du sulten, så lag ordentlig mat. Kjeder du deg, så gjør noe. Finn ut hvilken av dem det er, og gjør det nå.", "Drikk et glass vann og vent i fem minutter. Vil du fortsatt ha det, så spis det og gå videre. Det er mat, ikke en rettssak."),
            Topic.TIRED to listOf("Lyst har ingenting med saken å gjøre. Ta på deg skoene og gjør ett sett. Så kan vi snakkes.", "Du trenger ikke motivasjon, du trenger fem minutter. Begynn, så ordner resten seg."),
            Topic.WIN to listOf("Bra. Det var ikke flaks, det var deg. Skriv ned hva du gjorde, og gjør det igjen.", "Det der fikk du til selv. Nyt det i kveld, og møt opp i morgen."),
        )[topic] else mapOf(
            Topic.CRAVING to listOf("If you're hungry, cook real food. If you're bored, do something. Work out which one it is and do that now.", "Drink a glass of water and wait five minutes. Still want it? Eat it and move on. It's food, not a trial."),
            Topic.TIRED to listOf("Feeling like it was never part of the deal. Shoes on, one set, then we can talk.", "You don't need motivation, you need five minutes. Start. The rest sorts itself out."),
            Topic.WIN to listOf("Good. That wasn't luck, that was you. Write down what you did and do it again.", "You did that yourself. Enjoy it tonight and show up tomorrow."),
        )[topic]
        Persona.RUDE -> if (norwegian) mapOf(
            Topic.CRAVING to listOf("Så spis det, for faen, det er mat, ikke en jævla skilsmisse. Eller lag en kopp te først og se om du bare kjeder deg, din rastløse dritt.", "Jeg er en treningsapp, ikke mora di. Drikk et glass vann, vent fem minutter, og gjør så hva faen du vil."),
            Topic.TIRED to listOf("Orker ikke? Perfekt. Bli hjemme. Jeg får endelig fred. ...Å faen, du tar på deg skoene, gjør du ikke?", "Buhu. Ett sett, din dovne jævel. Ett. Så kan du gå hjem og sutre med god samvittighet."),
            Topic.WIN to listOf("Å, så nå er vi stolte? Fy faen. Det har du grunn til òg, og det er det verste.", "Gratulerer, din ufordragelige jævel. Jeg håpa så inderlig på at du skulle drite deg ut."),
        )[topic] else mapOf(
            Topic.CRAVING to listOf("Then fucking eat it, it's food, not a divorce. Or make some tea first and see if you're just bored, you restless little shit.", "I'm a gym app, not your fucking mother. Drink some water, wait five minutes, then do whatever the hell you want."),
            Topic.TIRED to listOf("Can't be bothered? Perfect. Stay home. I finally get some peace. ...Oh fuck, you're putting your shoes on, aren't you?", "Boo fucking hoo. One set, you lazy bastard. One. Then you can go home and whine with a clear conscience."),
            Topic.WIN to listOf("Oh, so now we're proud? Fuck. You've got every reason to be, and that's the worst part.", "Congratulations, you insufferable bastard. I was really hoping you'd shit the bed."),
        )[topic]
        else -> null
    }

    /** What these voices never joke about: illness, pain, weight, trouble with food, and despair. */
    fun careful(text: String): Boolean = health.containsMatchIn(text.lowercase()) || PepTalk.topic(text).let { it == Topic.SERIOUS || it == Topic.DOWN }

    private val health = Regex(
        "\\b(pain\\w*|hurts?|hurting|injur\\w*|sore|sick|ill(ness)?|fever|flu|covid|doctor|physio\\w*|hospital|surgery|dizzy|faint\\w*|numb|pregnan\\w*|medic(?!ine ball)\\w*|depress\\w*|anxi\\w*|panic|crying|lonely|died|funeral|grie\\w*|" +
            "body ?weight|(my|lose|losing|lost|gain\\w*|put on) (some |any )?weight|i weigh|overweight|obes\\w*|fat|skinny|bmi|calorie\\w*|diet\\w*|(ate|eaten|eating) (way |far )?too much|over(ate|eat\\w*)|bing\\w*|starv\\w*|purg\\w*|" +
            "vondt|smerte\\w*|skad(e|et|a)\\w*|støl\\w*|syk(t|e|dom\\w*|meldt)?|feber|influensa|lege\\w*|fysio\\w*|sykehus\\w*|operasjon\\w*|svimmel\\w*|besvim\\w*|nummen|gravid\\w*|medisin(?!ball)\\w*|deprimert|depresjon\\w*|angst\\w*|gråt\\w*|ensom\\w*|død(e|en)?|begravelse\\w*|" +
            "vekta|veier|gå(tt)? ned i vekt|overvekt\\w*|feit\\w*|tjukk\\w*|tynn|kalori\\w*|diett\\w*|slank\\w*|spist (alt)?for mye|overspis\\w*)\\b",
    )
}
