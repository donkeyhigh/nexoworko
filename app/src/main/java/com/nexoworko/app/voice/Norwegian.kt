package com.nexoworko.app.voice

/**
 * Rewrites Norwegian gym talk as the English phrases [CommandParser] knows, so there is only one parser to maintain.
 * Words that are not in the tables pass through untouched and end up as "unclear" instead of being guessed.
 */
object Norwegian {

    private val phrases: List<Pair<List<String>, String>> = listOf(
        // Questions and commands
        "hva tok jeg i" to "what last", "hva tok jeg pa" to "what last", "hva loftet jeg i" to "what last",
        "hva er rekorden min i" to "what best", "hva er min rekord i" to "what best", "hva er personlig rekord i" to "what best",
        "hva er rekorden i" to "what best", "hva er maks i" to "what best",
        "forrige gang" to "last time", "sist gang" to "last time", "sist" to "last",
        "hva kan jeg si" to "what can i say", "hjelp" to "help", "mine kommandoer" to "my commands",
        "mal" to "goal", "malet" to "goal", "fjern malet" to "remove goal", "fjern mal" to "remove goal", "slett malet" to "remove goal", "malsetting" to "goal",
        "hva er malet" to "what goal", "hvor langt er det igjen til malet" to "what goal",
        "favoritt" to "favorite", "favoritten" to "favorite", "favoritter" to "favorites", "favorittene" to "favorites", "favoriser" to "favorite", "legg til" to "add",
        "angre" to "undo", "slett siste" to "undo last", "slett det" to "undo that", "slett" to "undo", "fjern siste" to "undo last",
        "samme igjen" to "same again", "samme som sist" to "same as last", "en gang til" to "same again", "ett til" to "same again",
        "et til" to "same again", "samme" to "same", "igjen" to "again",
        "neste ovelse" to "next exercise", "neste" to "next",
        "avslutt okten" to "finish workout", "avslutt okta" to "finish workout", "avslutt trening" to "finish workout",
        "avslutt treningen" to "finish workout", "avslutt treninga" to "finish workout", "avslutt" to "finish workout",
        "jeg er ferdig" to "finish workout", "ferdig med okten" to "finish workout", "ferdig med okta" to "finish workout",
        "jeg er fastende" to "fasted", "jeg faster" to "fasted", "ikke fastende" to "not fasted", "jeg er ikke fastende" to "not fasted",
        "start faste" to "start fasting", "start fasten" to "start fasting", "start fasting" to "start fasting", "begynn a faste" to "start fasting", "begynte a faste" to "started fasting", "starter a faste" to "start fasting",
        "stopp faste" to "stop fasting", "stopp fasten" to "stop fasting", "stopp fasting" to "stop fasting", "avslutt fasten" to "stop fasting", "avslutt faste" to "stop fasting", "bryt fasten" to "break fast",
        "manedsrapport" to "monthly report", "manedsrapporten" to "monthly report", "vis" to "show",
        "fastemal" to "fasting goal", "fastemalet" to "fasting goal", "nar er fasten ferdig" to "when is fasting done", "nar er fasten over" to "when is fasting done",
        "hvor lenge er det igjen av fasten" to "how long left of fasting", "hvor mye er det igjen av fasten" to "how long left of fasting",
        "hvor lenge har jeg fastet" to "how long have i fasted",
        "fastende" to "fasted", "pause" to "rest", "hvil" to "rest",
        "alltid pause" to "always rest", "alltid hvil" to "always rest", "supersett med" to "superset with", "supersett" to "superset",
        "avslutt supersett" to "end superset", "stopp supersett" to "end superset",
        "jeg veier" to "i weigh", "kroppsvekt" to "bodyweight", "kroppsvekten min er" to "my bodyweight is", "vekten min er" to "my weight is",
        // Pain
        "skadet" to "injured", "skada" to "injured", "skade i" to "injury in", "strekk i" to "strained", "vrikket" to "sprained", "er bedre" to "is better",
        "er bra igjen" to "is healed", "er frisk" to "is healed", "min" to "my", "mitt" to "my", "mine" to "my",
        "ovre rygg" to "upper back", "nedre rygg" to "lower back", "larhals" to "hamstring", "lar" to "thigh", "laret" to "thigh", "legg" to "calf", "leggen" to "calf",
        "lyske" to "groin", "lysken" to "groin", "fot" to "foot", "foten" to "foot", "hand" to "hand", "handa" to "hand", "hel" to "heel", "haelen" to "heel",
        "bryst" to "chest", "brystet" to "chest", "mage" to "stomach", "magen" to "stomach", "underarm" to "forearm", "underarmen" to "forearm", "armen" to "arm",
        "bein" to "leg", "beinet" to "leg", "ribbein" to "ribs", "skuldra" to "shoulder", "knaerne" to "knees", "rumpa" to "glute",
        "vondt i" to "pain in", "jeg har vondt i" to "pain in", "gjor vondt" to "hurts", "gjor ikke vondt" to "doesnt hurt",
        "ikke vondt i" to "no pain in", "ikke lenger vondt i" to "no pain in", "venstre" to "left", "hoyre" to "right",
        "skulder" to "shoulder", "skulderen" to "shoulder", "kne" to "knee", "kneet" to "knee", "rygg" to "back", "ryggen" to "back",
        "korsrygg" to "lower back", "korsryggen" to "lower back", "albue" to "elbow", "albuen" to "elbow", "handledd" to "wrist",
        "handleddet" to "wrist", "hofte" to "hip", "hofta" to "hip", "hoften" to "hip", "nakke" to "neck", "nakken" to "neck",
        "ankel" to "ankle", "ankelen" to "ankle",
        // Units and small words
        "repetisjoner" to "reps", "repetisjon" to "reps", "repsa" to "reps", "ganger" to "times",
        "sett" to "sets", "serier" to "sets", "serie" to "sets",
        "kiloer" to "kilos", "sekunder" to "seconds", "sekund" to "seconds", "minutter" to "minutes", "minutt" to "minutes",
        "time" to "hours", "timer" to "hours", "kilometer" to "kilometers", "meter" to "meters",
        "nei" to "no", "beklager" to "sorry", "unnskyld" to "sorry", "vent" to "wait", "jeg mente" to "i meant", "jeg mener" to "i mean", "mente" to "i meant", "jeg sa" to "i said", "det var" to "it was", "det skulle vaere" to "it should be",
        "skulle vaere" to "should be", "gjor det til" to "make it", "endre det til" to "change it to", "endre til" to "change it to", "ikke" to "not", "men" to "but",
        "mer" to "more", "mindre" to "less", "faerre" to "fewer", "tyngre" to "heavier", "lettere" to "lighter", "det samme" to "same", "samme ovelse" to "same exercise", "samme vekt" to "same weight",
        "vekter" to "weights", "vekt" to "weight", "vektene" to "weights", "manualer" to "dumbbells", "manual" to "dumbbell", "kettlebells" to "kettlebells",
        "uten vekt" to "no weight", "uten vekter" to "no weight", "ingen vekt" to "no weight", "ingen vekter" to "no weight", "bare kroppsvekt" to "bodyweight",
        "de veide" to "they weighed", "veide" to "weighed", "omtrent" to "about", "cirka" to "about", "ca" to "about", "omkring" to "about", "rundt" to "around", "var" to "were",
        "med" to "with", "pa" to "at", "ganget med" to "x", "og sa" to "then", "deretter" to "then", "sa" to "then", "og" to "and",
        "jeg" to "i", "tok" to "did", "gjorde" to "did", "loftet" to "did", "i" to "in", "av" to "of", "per hand" to "per hand",
        "oppvarmingssett" to "warmup", "oppvarming" to "warmup", "hver" to "each", "arm" to "arm", "na" to "now", "som" to "it",
        // How a set was done
        "til utmattelse" to "to failure", "til failure" to "to failure", "til total utmattelse" to "to failure", "til det stoppet" to "to failure", "helt til utmattelse" to "to failure", "til jeg ikke klarte mer" to "to failure", "failure" to "failure",
        "dropp sett" to "drop set", "droppsett" to "drop set", "dropsett" to "drop set", "drop sett" to "drop set", "drop down sett" to "drop set", "dropset" to "drop set", "drop set" to "drop set", "drop down set" to "drop set", "dropsets" to "drop sets",
        "myoreps" to "myo reps", "myorep" to "myo reps", "myo reps" to "myo reps", "myo repetisjoner" to "myo reps", "myosett" to "myo sets", "myo sett" to "myo sets", "myorepsett" to "myo rep sets",
        "siste sett" to "last set", "siste settet" to "last set", "det siste settet" to "last set", "siste" to "last",
        // Exercises
        "benkpress" to "bench press", "benk press" to "bench press", "benken" to "bench press", "benk" to "bench press",
        "skra benkpress" to "incline bench press", "skrabenk" to "incline bench press", "skrabenkpress" to "incline bench press",
        "smal benkpress" to "close grip bench press",
        "benkpress med manualer" to "dumbbell bench press", "manualpress" to "dumbbell bench press",
        "skra manualpress" to "incline dumbbell press", "skrapress med manualer" to "incline dumbbell press",
        "brystpress" to "chest press machine", "brystpress i maskin" to "chest press machine", "flies" to "dumbbell fly",
        "flies med manualer" to "dumbbell fly", "kabelflies" to "cable fly", "armhevinger" to "push up", "armheving" to "push up",
        "kneboy" to "squat", "knebøy" to "squat", "frontboy" to "front squat", "front kneboy" to "front squat",
        "markloft" to "deadlift", "mark loft" to "deadlift", "rumensk markloft" to "romanian deadlift",
        "strake markloft" to "stiff leg deadlift", "sumo markloft" to "sumo deadlift", "sumomarkloft" to "sumo deadlift",
        "nedtrekk" to "lat pulldown", "smalt nedtrekk" to "close grip lat pulldown",
        "sittende roing" to "seated cable row", "kabelroing" to "seated cable row", "stangroing" to "barbell row",
        "roing med stang" to "barbell row", "manualroing" to "dumbbell row", "roing med manual" to "dumbbell row",
        "romaskin" to "rowing machine", "ryggstrekk" to "back extension", "rygghev" to "back extension",
        "kroppsheving" to "chin up", "kroppshevinger" to "chin up", "hang ups" to "chin up",
        "skulderpress" to "dumbbell shoulder press", "skulderpress med stang" to "overhead press",
        "skulderpress med manualer" to "dumbbell shoulder press", "militaerpress" to "overhead press", "sidehev" to "lateral raise",
        "fronthev" to "front raise", "omvendt flies" to "rear delt fly",
        "bicepscurl" to "dumbbell curl", "bicepscurl med stang" to "barbell curl", "hammercurl" to "hammer curl",
        "stangcurl" to "barbell curl", "triceps pushdown" to "triceps pushdown", "triceps nedpress" to "triceps pushdown",
        "nedpress" to "triceps pushdown", "fransk press" to "skull crusher", "smalbenk" to "close grip bench press",
        "beinpress" to "leg press", "benpress" to "leg press", "leggpress" to "calf press",
        "beinspark" to "leg extension", "benspark" to "leg extension", "leg extension" to "leg extension",
        "larcurl" to "leg curl", "lar curl" to "leg curl", "sittende larcurl" to "seated leg curl",
        "utfall" to "lunge", "bulgarske utfall" to "bulgarian split squat", "bulgarsk utfall" to "bulgarian split squat",
        "hofteloft" to "hip thrust", "seteloft" to "glute bridge", "tahev" to "calf raise", "sittende tahev" to "seated calf raise",
        "planke" to "plank", "sideplanke" to "side plank", "situps" to "sit up", "sit ups" to "sit up",
        "hengende beinhev" to "hanging leg raise", "beinhev" to "lying leg raise", "dips" to "dip",
        "armhevinger pa kna" to "knee push up", "armhevinger pa knaerne" to "knee push up", "armhevinger mot vegg" to "wall push up",
        "kneboy uten vekter" to "bodyweight squat", "kneboy til stol" to "chair squat", "hoppende kneboy" to "jump squat", "utfall uten vekter" to "bodyweight lunge",
        "sideutfall" to "side lunge", "hoye kneloft" to "high knees", "sprellemann" to "jumping jack", "sprellemenn" to "jumping jack", "katt og ku" to "cat cow", "fjellklatrer" to "mountain climber",
        "tredemolle" to "treadmill", "molle" to "treadmill", "loping" to "running", "lop" to "running", "jogging" to "jogging",
        "gange" to "walking", "gatur" to "walking", "sykkel" to "bike", "sykling" to "cycling", "spinning" to "spinning",
        "ellipsemaskin" to "elliptical", "trappemaskin" to "stair climber", "hoppetau" to "jump rope", "svomming" to "swimming",
    ).map { (from, to) -> fold(from).split(" ") to to }.sortedByDescending { it.first.size }

    private val small = mapOf(
        "null" to 0, "en" to 1, "ett" to 1, "et" to 1, "to" to 2, "tre" to 3, "fire" to 4, "fem" to 5, "seks" to 6, "sju" to 7,
        "syv" to 7, "atte" to 8, "ni" to 9, "ti" to 10, "elleve" to 11, "tolv" to 12, "tretten" to 13, "fjorten" to 14,
        "femten" to 15, "seksten" to 16, "sytten" to 17, "atten" to 18, "nitten" to 19,
    )
    private val tens = mapOf(
        "tjue" to 20, "tyve" to 20, "tretti" to 30, "tredve" to 30, "forti" to 40, "forr" to 40, "femti" to 50, "seksti" to 60,
        "sytti" to 70, "atti" to 80, "nitti" to 90,
    )
    private val upTo99: Map<String, Int> = buildMap {
        putAll(small); putAll(tens)
        tens.forEach { (t, tv) -> small.filterValues { it in 1..9 }.forEach { (s, sv) -> put(t + s, tv + sv); put(s + "og" + t, tv + sv) } }
    }

    private fun fold(s: String) = s.lowercase().replace("æ", "ae").replace("ø", "o").replace("å", "a").replace("é", "e")

    fun toEnglish(text: String): String {
        val words = fold(text)
            .replace(Regex("(\\d),(\\d)"), "$1.$2")
            .replace(Regex("(\\d)([a-z])"), "$1 $2")
            .replace(Regex("[^a-z0-9.:×]+"), " ")
            .split(" ").filter { it.isNotEmpty() }
        val out = mutableListOf<String>()
        var i = 0
        while (i < words.size) {
            // Phrases first, so "en gang til" is a command and not the number one.
            val phrase = phrases.firstOrNull { (from, _) -> i + from.size <= words.size && words.subList(i, i + from.size) == from }
            if (phrase != null) {
                out += phrase.second
                i += phrase.first.size
                continue
            }
            val number = number(words, i)
            if (number != null) {
                out += number.first
                i = number.second
            } else {
                out += words[i++]
            }
        }
        return out.joinToString(" ")
    }

    /** Reads a number starting at [start]; returns it with the index after it. */
    private fun number(w: List<String>, start: Int): Pair<String, Int>? {
        var i = start
        var value: String
        if (w[i].toDoubleOrNull() != null) {
            value = w[i++]
        } else {
            var total = 0
            val hundreds = when {
                w[i] == "hundre" -> 1.also { i++ }
                w.getOrNull(i + 1) == "hundre" && small[w[i]] in 1..9 -> small.getValue(w[i]).also { i += 2 }
                w[i].endsWith("hundre") && small[w[i].removeSuffix("hundre")] in 1..9 -> small.getValue(w[i].removeSuffix("hundre")).also { i++ }
                else -> 0
            }
            total += hundreds * 100
            if (hundreds > 0 && w.getOrNull(i) == "og" && w.getOrNull(i + 1) in upTo99) i++
            val first = upTo99[w.getOrNull(i)]
            if (first != null && (hundreds > 0 || i == start)) {
                val next = w.getOrNull(i + 1)
                when {
                    // "åtti to"
                    first >= 20 && first % 10 == 0 && small[next] in 1..9 -> { total += first + small.getValue(next!!); i += 2 }
                    // "to og åtti"
                    first in 1..9 && next == "og" && w.getOrNull(i + 2) in tens -> { total += first + tens.getValue(w[i + 2]); i += 3 }
                    else -> { total += first; i++ }
                }
            } else if (hundreds == 0) {
                return null
            }
            value = total.toString()
        }
        if (w.getOrNull(i) == "komma" || w.getOrNull(i) == "punkt") {
            val digit = w.getOrNull(i + 1)?.let { d -> small[d]?.takeIf { it <= 9 }?.toString() ?: d.takeIf { it.all(Char::isDigit) } }
            if (digit != null) { value = "$value.$digit"; i += 2 }
        } else if (w.getOrNull(i) == "og" && w.getOrNull(i + 1) in setOf("en", "et") && w.getOrNull(i + 2) in setOf("halv", "halvt")) {
            value = "$value.5"; i += 3
        }
        return value to i
    }
}
