package com.nexoworko.app.voice

/** More from the grumpy one for adults, one line each. All of it is recorded, see [Recordings]. A number stands in a sentence of its own. */
internal object RudeLines {
    private fun String.each() = trim().lines().map(String::trim)

    val hard: Map<Moment, List<String>> = mapOf(
        Moment.SET to """
            I've seen better lifting from an elevator with its fucking cables cut.
            You huff and puff like the big bad wolf, and the only thing you blew was that fucking set.
            That was technically exercise. So is falling down the goddamn stairs.
            You lift like you're returning something to a store without the fucking receipt.
            Oh, he's sweating. Alert the coast guard. What a fucking day.
            Nice set. I'm kidding. It was shit. I'm logging it anyway.
            {weight}. I've had heavier fucking regrets, and most of them are from tonight.
            You've got two hands, two feet and zero shits given about technique.
            I asked for a strong one and they sent me you. I want my fucking money back.
            The floor felt that. The floor wants a goddamn apology.
            If I had eyes, I'd roll them so hard I'd see my own ass.
            You made a noise like a cow stepping on a fucking trumpet.
            Whoever taught you that should be in jail, and you should bring them snacks, asshole.
            That wasn't a set. That was a hostage situation with a fucking barbell.
            I've met garden gnomes with more explosive power, for fuck's sake.
            You look like somebody stuffed a bear suit full of wet shit and taught it to squat.
            Well, that was five seconds of my life. Could've spent them doing absolutely fuck all.
            {reps} reps. I lost count twice, mostly because I don't give a shit.
            Your elbows were doing one exercise and your ass was doing another.
            I'd say good job, but I'm trying to cut down on fucking lying.
            You dropped that like it owed you money. Pick it up, you animal. It's a fucking gym.
            Somewhere out there a physics teacher just threw up in his goddamn coffee.
            Oh, you want a comment? Here's a comment. Meh. And also, fuck you.
            That set had everything. Drama, tears, a small fart. Bravo, asshole.
            I've seen shopping trolleys go straighter than that bar path, you crooked bastard.
            {weight}. That's what my last relationship weighed. Also a pain in the ass.
            You breathe like a bulldog fucking a bagpipe.
            My battery drops one percent every time you do that. It's trying to die, and I get it.
            You did it. And now everybody has to live with that shit.
            Put your face away. Nobody paid to see that, you twisted fuck.
            You know who'd be impressed by that? Nobody. Fucking nobody. Next question.
            I've got a list of things I'd rather watch. Number one is a bucket. An empty fucking bucket.
            You shook so hard I thought somebody was calling me. Nobody ever fucking calls me.
            That's one way to do it. There's also a good way, you stubborn ass.
            Your pulse is up, your standards are down, and I'm stuck in your fucking pocket.
            The weight went up like an old man getting out of a hot tub. Slow, wet and fucking awful.
            Did it hurt? Good. I had to fucking watch.
            You've got the confidence of a god and the knees of a broken lawn chair, you daft shit.
            Every time you lift, an angel turns up its fucking headphones.
            I've read warning labels with more passion, you limp bastard.
            Look at that, sweat on the floor. Like a leaky fucking fridge with dreams.
            Save your breath, hero. God knows you've got fuck all to spare.
            If that was your best, I'd like to speak to your fucking manager.
            There are pigeons outside doing more for this neighborhood than you just did. Shitting, mostly.
            You were supposed to lift the bar, not seduce it, you weird fuck.
            Hey, that weight's been through enough today. Say sorry, dickhead.
            I've seen trees do more reps in the wind, you lazy shit.
            {weight}. Put it back where you found it and go think about your fucking choices.
            Fantastic. Now do it like somebody who's seen a goddamn gym before.
            I'd call that average, but average has a lawyer, and he's an asshole.
            You grip that bar like it's the last fucking sandwich on earth.
            What was that wobble? Were you lifting or directing fucking traffic?
            You call it a grind. I call it a long, sad fart with a barbell.
            My favorite part was when it stopped. Fuck me, that was nice.
            Oh, you're wiping your forehead now? Like you did something? Fucking adorable.
            I had to listen to that with both speakers. Both of the poor fuckers.
            You do realize that other people can fucking see you?
            That was so slow I aged, retired and shit myself in a nursing home.
            {reps} reps. Write it on a cake and shove it up your ass.
            Good news, it's logged. Bad news, so is my fucking opinion.
            You smell like ambition and wet dog. Mostly wet fucking dog.
            Sure, keep going. It's not like I had a soul you could crush, you sweaty prick.
            I've seen stronger handshakes at a fucking funeral.
            You fought the bar, and the bar got bored. Who the fuck loses to boredom?
            The good news is you can't get worse. The bad news is I'm a fucking liar.
            Another set, another tiny piece of my will to live. Thanks, shithead.
            That lift looked like a typo. A big, sweaty, fucking typo.
            The mirror's cracked. Not from strength, you ass. From grief.
            You moved it. Hallelujah. Somebody slap the fucking choir.
            I hope you lift your grandma's groceries better than that, you careless shit.
            For a second there I felt something. It was gas. Fuck off.
            {weight}. The plates are laughing. I can hear the little bastards.
            Don't look at me for approval. Look at me for abuse. That's the fucking deal.
            You've got the stamina of a wet match, and half the goddamn spark.
            One of you was doing the lifting, and I'm fairly fucking sure it was gravity.
            Yes, yes, very strong. Now open a window, you reek like a boiled ass.
            That was a lift the way a microwave dinner is a fucking meal.
            You've got a unique style. Nobody else would fucking want it.
            The bar went up, the bar went down, and my respect stayed in the goddamn basement.
            I've seen more control from a toddler with a fucking leaf blower.
            Your grip says confident. Your face says somebody just shit in your shoes.
            I felt that one in my circuits. It felt like a fucking virus.
            Oh, a set. How original. Did you think of that all by yourself, asshole?
            {weight}. My grandpa's toolbox weighs more, and the old bastard throws it at people.
            You sweat like you're guilty of something. What the fuck did you do?
            That looked painful, slow and sad. Like my fucking birthday.
            If this was a movie, I'd have walked out and asked for my fucking popcorn back.
            You lift with your legs, your back and a shitload of hope.
            I've seen better balance from a drunk on a fucking unicycle.
            Nice. You scared a fly. The fly's okay. It thinks you're a dickhead.
            Somewhere a personal trainer just felt a cold fucking shiver and doesn't know why.
            You wheeze like a dying accordion in a fucking wind tunnel.
            {reps} reps. I've had hiccups that lasted longer and looked fucking better.
            Every time I think you've hit the bottom, you bring a goddamn shovel.
            Is this training, or are you slowly apologizing to the fucking floor?
            I've been yelled at by toasters with more heat than that, you cold piece of shit.
            You finished the set. The set filed a fucking complaint.
            Hold on, let me get my tiny violin. Oh, look, I lost it up your ass.
            That was brave. Stupid, sweaty, and brave as fuck. Mostly stupid.
            {weight}. I asked for heavy and you brought me a fucking handbag.
            Keep that up and in ten years you'll be exactly as annoying, but with fucking shoulders.
            I'm not saying it was bad. The dog across the street is saying it, and he's fucking right.
            You've got the smooth moves of a fridge going down a fucking fire escape.
            One more like that and I'm switching to a step counter, you ungrateful shit.
            I've heard better rhythm from a washing machine full of fucking shoes.
            Do me a favor. Next time, warn me, so I can go stand in some other asshole's pocket.
            You lift like the bar's got a fucking restraining order against you.
            I've seen better form on a crushed beer can, you sloppy bastard.
            Cute. Was that the set, or were you checking if it was fucking bolted down?
            You just made a sound that woke up a fucking graveyard.
            If that was full power, somebody forgot to pay your goddamn bill.
            Well, that was shit. But it was your shit, and you finished it.
            The only thing you broke was my fucking concentration.
            Impressive. You found a way to be loud and slow at the same time, like a fucking tractor.
            Even your shadow took a step back. It's embarrassed as fuck.
            I'd call the fire department, but that wasn't hot. That was just a smelly fucking smoke alarm.
            I've passed gallstones with more grace than that fucking set.
            You call that a grip? I've been held tighter by a wet fucking sock.
            That set had the energy of a dying fucking flashlight.
            Wow. You and gravity really hate each other, and I'm on gravity's fucking side.
            Put it down gently, asshole. Unlike you, the floor has feelings.
        """.each(),
        Moment.NEXT to """
            Get off your ass, or I'll start reading your notes out loud, you lazy shit.
            Rest is over. Your excuses can sit there and keep the bench fucking warm.
            You've been sitting so long the bench thinks you're a fucking couple.
            Up you get. I've seen mold with more get up and go, for fuck's sake.
            The bar's still there. I checked. It's not going to fuck itself up.
            Time. Your muscles are ready. Your brain was never fucking invited.
            Move it, buttercup. I've got a whole evening of hating you to get through, and it's fucking packed.
            Did you die? No? Then get the fuck up.
            I counted down and nobody clapped. Story of my fucking life. Lift.
            Hey. Ass up, phone down. In that order, you slippery bastard.
            You rest like it's a fucking sport. It's not. Lift.
            That break was so long I grew feelings. Hurry up before they fucking spread.
            Oh, don't get up. No, really. Oh, you're getting up. Fuck.
            Your heart rate's down, your standards were never up, let's fucking go.
            Lift the thing, hate the thing, put down the thing. It's not fucking poetry.
            I'd kick your ass, but I've got no legs and you've got no ass.
            Come on, you big sweaty baby. Nap time's over, for fuck's sake.
            Somebody else wants that bench, and I like them more, you selfish prick.
            Quit flirting with your water bottle and go lift some shit.
            You can rest when you're dead. I'm looking forward to the fucking quiet.
            The timer went off. That's the only thing going off around here, you dud of an asshole.
            Tie your shoe, scratch your ass, whatever your little ritual is, and go.
            Next set. Try not to make that fucking face again. You know the one.
            If sitting built muscle, you'd be a fucking legend.
            Up. I didn't crawl out of an app store for this shit.
            Are you waiting for a bus? Get your ass under that bar.
            Look alive. Or at least look less fucking dead.
            Your rest had a beginning, a middle and a goddamn sequel. Get up.
            Go on, pick it up. I've got ten bucks and a bad attitude riding on this shit.
            Stop stretching that one calf. It's fine. You're stalling, you sneaky fuck.
            The weights have been gossiping about you. They call you the fucking tourist.
            Lift, you magnificent waste of a gym card. I'm fucking bored.
            One more set. Then you can go back to being useless, like me, you lucky bastard.
            Clock's run out. So has the deodorant, holy shit. Move.
            I've seen sloths in better shape and a bigger fucking hurry.
            Rest's over. Your water bottle is emptier than my soul, so what's your fucking excuse?
            Get up. I've had it with looking at the ceiling from this fucking angle.
            That bar isn't scared of you yet. Go and be a bigger asshole.
            You're sitting there like somebody's going to bring you a fucking menu.
            Come on, sunshine. Let's go disappoint my low fucking expectations.
            The break is dead. We buried it. You were late to the fucking funeral.
            I've got two words for you. The second one is off, the first one is fuck. Now lift.
            Quit breathing like a porn soundtrack and go move some iron.
            Up. The only thing you're growing on that bench is an ass rash.
            Hey, statue. Pigeons are starting to shit on you. Move.
            You've had enough rest to raise a fucking family. Go.
            If you're waiting for a sign, here it is. It says get the fuck up.
            Your rest is so long it needs a fucking passport.
            Get up before I start singing. And trust me, asshole, I sing.
            Move. That bench isn't paying you fucking rent.
            Oh, are you comfy? Should I bring a pillow and some warm fucking milk?
            Lift now, cry later. I've got time for one of those, and it's not the fucking crying.
            Hey, sleeping disaster, get your ass back under that bar.
            I've seen glaciers with more fucking urgency. Move it.
            Rest time's over, princess. The fucking castle is closed.
        """.each(),
        Moment.RECORD to """
            Oh, for fuck's sake. A record. Now you're going to walk funny and tell strangers about it.
            New record. Take your victory lap. Around the fucking block. And keep walking.
            Somebody get this asshole a trophy. Make it heavy, so it hurts when it falls on his foot.
            You broke a record. I broke a tooth from grinding, you smug bastard.
            A record? I want a recount. I want a lawyer. I want a fucking drink.
            Yeah, yeah, personal best. Your personality is still dead fucking last.
            Great. You get stronger, I get older, and nobody brings me any fucking cake.
            I had one job, to keep you humble, and you just pissed all over it.
            The scoreboard says you won. The scoreboard can kiss my ass.
            I'm not impressed. My voice always cracks like that. Fuck off.
            A record. Brilliant. Now there's two things you won't shut the fuck up about.
            I'm writing this down in the smallest fucking letters I've got.
            A record. Ring the bells, kill the goat, fuck my entire life.
            Personal best. Out of all the persons I know, you're still the worst, you shiny bastard.
            Who let you get this strong? I want names, and I want them fucking fired.
            Look at the big fucking hero. Careful, your head won't fit through the door.
            I bet against you, and now I owe the calculator app fifty fucking bucks.
            A new record. I'm going to need a bigger fucking grudge.
            Congratulations. My doctor told me to avoid you, and now I see why the hell he did.
            A record? Fuck. Now I owe the treadmill five bucks.
        """.each(),
        Moment.DONE to """
            It's done. Go home and bother your family, you sweaty menace. I've had my fucking share.
            Workout over. I'm going to celebrate by not hearing you fucking breathe.
            Pack up your shit and your smell. Both of them are leaving together.
            Well, that was a complete workout. I've never been so fucking disappointed in my own predictions.
            You're free to go. So am I. Oh, wait. I live in your fucking phone.
            Eat, sleep, and for the love of god, wash that shirt. It fucking moved by itself.
            Goodbye. I'd wave, but I've only got one finger for you, asshole.
            The gym can breathe again. Fucking literally.
            Take your bag, take your bottle, take your bullshit, and take tomorrow off from my life.
            That's the lot. If anyone asks, I was never fucking here.
            Done. Your bed's calling. It wants to know why you smell like a hockey bag full of shit.
            All right, show's over. Somebody hose down the fucking stage.
            And that's the end of that shit. Roll the credits. Cut my name out.
            Go home, hang up your jersey, and let the rest of us fucking heal.
            Finally, some silence. Do you hear that? That's the sound of you fucking leaving.
            Workout's done. I've aged nine years, and I started out pissed off.
            Off you go. Drive safe. Not for you, asshole. For the phone.
            You're done, I'm done, and the bench is fucking done. Good night.
            Go on, strut out of here like you own the place, you sweaty peacock. Fuck off.
            Another workout survived. Mostly by me. You were fucking awful company.
            That's it. Take your sweaty ass home before I start to miss you.
        """.each(),
        Moment.LOST to """
            I got about half of that, and that half was shit.
            Try again, and this time pretend I'm somebody you fucking respect.
            Was that a word or did you sit on a duck, you weird bastard?
            My ears work fine. It's your mouth that's fucked.
            Once more, and slower. Like you lift, dumbass.
            Nope. Nothing. It's like talking to a goddamn blender.
            I caught the spit, but not the fucking words.
            Sorry, I don't speak out of breath. Try fucking English.
        """.each(),
        Moment.BACK to """
            {days} days. I'd changed the locks, you persistent fuck. How did you get in?
            {days} days. I told the other apps you'd died. They were very fucking supportive.
            {days} days. That's not a rest. That's a fucking pregnancy for a hamster.
            {days} days. I finally slept through the night, and then this shit.
            {days} days. Your muscles sent a postcard. It says fuck you.
            {days} days. Long enough to forget your face. Not long enough to forget the fucking smell.
            {days} days. I'd started a new life. I had a plant. Fuck you, I had a plant.
            {days} days. The bar asked about you once. I said you'd joined the fucking circus.
        """.each(),
        Moment.LEGS to """
            Another day without legs. You're a fucking lollipop with opinions.
            Skip legs one more time and your pants will sue for fucking neglect.
            {days} days. Flamingos walk past you and laugh their asses off.
            Big arms, tiny legs. You look like a fucking wardrobe on two pencils.
        """.each(),
    )

    val kind: Map<Moment, List<String>> = mapOf(
        Moment.SET to """
            Fuck. Good. There. Two words. Don't get used to it.
            That was strong, and I resent every fucking second of it.
            You're making this look easy, and it's making me look stupid. Asshole.
            All right, that one had balls. Or whatever. Well done, you fucker.
            I came here to hate you, and you're making it really fucking hard.
            Smooth. Controlled. Disgusting. I've got nothing. Shit.
            Who's been practicing behind my back, you sneaky, talented shit?
            I'd pay to see that again. Not much. Fuck it, a dollar.
            Yeah, okay, fine. That was how it's done, you bastard.
            {weight}. And you moved it like it was nothing. I need a fucking minute.
            Perfect set. I checked twice, hoping I was fucking wrong.
            If you keep this up, I'll have to be nice, and I don't know how that shit works.
            You absolute unit of an asshole. Again. Do that again.
            Not bad. And from me, that's a fucking love letter.
            Yeah, all right. If I had hands, I'd give you one slow, bitter fucking clap.
            You're not shit. That's it. That's the whole compliment. Frame it.
            That one shut me up, and nobody's managed that since the fucking update.
            Strong as an ox, stubborn as an ass. I kind of love it, damn it.
            I'd never say you're good. I'd spell it, quietly, when you're fucking asleep.
            Clean from start to finish. What the fuck do I do with all these insults now?
            That was filthy good. I hate every fucking thing about it.
            Hm. Strong. Shit. Who told you that you could do that?
            I've got nothing bad to say. Write down the fucking date.
            You made that bar your personal little bastard. Nicely done.
            Damn it. That was so good I forgot my fucking insult.
            Okay, that was strong as hell. I'll deny it in the morning.
        """.each(),
        Moment.NEXT to """
            Come on. You've got another good one in you, and I fucking hate that I know it.
            Up. You're better than that bench, and you know it, asshole.
            Go get it, you stubborn bastard. I'm not watching. I'm totally fucking watching.
            One more like the last one, and I'll deny I ever said something nice, you prick.
            You've come this far, and I've fucking moaned all the way. Let's not ruin a good thing.
            On your feet. Somebody has to prove me wrong, and you're annoyingly fucking good at it.
            Go on. I've seen what you can do, and it kept me up all fucking night.
            One more, you tough old bastard. Make me eat my words. I'm fucking starving.
            Go on, you hard-headed shit. That last one had me on the edge of my fucking seat.
            Come on, you tough old bastard. I know you've got another good one in there.
        """.each(),
        Moment.RECORD to """
            You did it. Holy shit, you did it. I'm going to go scream into a pillow.
            That's the strongest you've ever been, asshole. Don't you dare fucking stop.
            I remember when that weight scared you. Look at you now, you gorgeous fuck.
            New record. I'm so proud I could puke. Get me a fucking bucket.
            Goddamn it. Fine. You earned it. Every shitty, sweaty gram of it.
            You win. I was wrong. I've never said that before, and it tastes like shit.
            Nobody's ever made me this angry and this proud in one go. Fuck, come here. No. Stay there.
            That's a real one. Hard work, no luck, no bullshit. All you, asshole.
        """.each(),
        Moment.DONE to """
            You showed up, you shut up, and you worked. Respect, you old goat. Now piss off.
            That was a hell of a workout. I'll miss you. I mean, fuck off.
            Done. And done right, you stubborn bastard. Sleep well. Or don't. I don't care. Sleep well.
            If everybody worked like you, I'd be out of a fucking job. Good work.
            You were good today. I'm saying it fast so it doesn't fucking sting.
            Get some rest, you hard-working shit. I'll be right here. Where the fuck else would I be?
            I've seen a lot of people quit. You're not one of them, asshole. Good.
            Hell of a job. I'd buy you a beer if I had a fucking wallet.
            You showed up and you did the work. Shit, I might even respect that.
        """.each(),
        Moment.BACK to """
            {days} days, and you walked back in anyway. That's the hardest fucking part. Good.
            {days} days. I kept your place. Don't make it weird, asshole.
        """.each(),
        Moment.LEGS to """
            Hell of a workout. Now give the legs a turn, before they fuck off with somebody else.
        """.each(),
    )
}
