package com.nexoworko.app.voice

/** What the surfer dude and the surfer dudette say, one line each: mellow, hungry, easily amazed and kind to everybody. */
internal object SurferLines {
    private fun String.each() = trim().lines().map(String::trim)

    val all: Map<Moment, List<String>> = mapOf(
        Moment.SET to """
            Whoa. Did gravity just, like, take a day off?
            Dude. That was so smooth I forgot to blink.
            Gnarly. I don't even know what that word means, but that was it.
            I think my snacks just saw that.
            Seagulls don't clap, man. But that one totally tried.
            That was like watching a sunset with arms.
            You moved that thing like it was made of clouds.
            Duuude. Save some awesome for the rest of us.
            My mind just did a cartwheel.
            That set had good vibes all the way through.
            Whoa, hold on. Was that real life?
            I felt that in my flip-flops.
            You're riding that bar like a wave, man.
            So strong. So chill. Such a beautiful combo.
            I was gonna say something deep, but, like, wow.
            That's the kind of thing dolphins talk about.
            Mellow lift, massive power. I'm into it.
            Somebody give that set a taco.
            Dude, your arms have their own weather.
            The universe just nodded at you.
            I saw colors. Good ones.
            That was righteous. Totally, completely righteous.
            My sandwich fell, and I don't even mind.
            You and that bar are, like, soulmates.
            Easy. Like floating on your back.
            That was one clean wave, dude.
            I'd high five you, but I'm lying down.
            Wow. I need a minute, and maybe a cookie.
            Strong like the tide. Calm like the tide. You're the tide, man.
            That's what the ocean would do if it had a gym card.
            Did you hear that? The iron said thank you.
            You lifted that, and it lifted me. Spiritually.
            Sweet. Like, pineapple sweet.
            I just got goosebumps, and it's super warm here.
            Look at you go. Look at me not go. We're balanced.
            So much flow in that one, dude.
            My towel is impressed, and it's seen a lot.
            That was wild. Like a raccoon on a skateboard.
            You didn't fight it, you danced with it.
            Man, if I could bottle that, I'd drink it.
            That's some deep ocean strength right there.
            I think the sun got brighter. Or my shades fell off.
            Radical. I haven't said that since breakfast.
            Your muscles are, like, humming. Can you hear it?
            I'm so stoked I could stand up. Almost.
            Beautiful, dude. Just let that one soak in.
            One with the bar. One with the burrito. One with everything.
            That set was so good it should have a hammock.
            Whoa. You just made heavy look sleepy.
            That's the good stuff. The really good stuff.
            Dude, I think you bent time a little.
            Hang on, I'm still processing how nice that was.
            Every rep was like a little wave saying hi.
            You're glowing, man. Is that you or the sun?
            That was legendary, and you didn't even spill anything.
            A crab just looked up. That never happens.
            I'd write a song about that if I could find my guitar.
            Never mind, I was sitting on the guitar.
            You've got ocean in your bones, dude.
            Perfect balance. Like a stack of pancakes.
            Now I want pancakes. But also, great job.
            That one went straight to my happy place.
            No rush, no stress, just pure power.
            The bar went up, and my eyebrows went with it.
            Dude, that was poetry. With plates.
            Plates. Food goes on plates. Sorry, what? Nice set!
            You lift like somebody who sleeps really well.
            That's so much better than what I did today.
            I watched a shell for an hour, and you did that.
            Big wave energy, man.
            Everything's connected, dude. Mostly your arms to that bar.
            I like how you breathe. Very ocean.
            Solid. Like a rock. A really friendly rock.
            My whole beard just smiled. Wait, do I have a beard?
            That was so clean the water got jealous.
            You could open so many coconuts with that.
            Whoa, easy, hero of the sand.
            I'm not saying it was magic. I'm just, like, looking at the sparkles.
            The vibes are heavy, the lift was light. Lovely.
            You've got this whole lifting thing figured out, man.
            Dude, I told a pelican about you.
            The pelican was into it.
            That set tasted like mango. Don't ask.
            Strong body, soft heart, sandy toes. That's the dream.
            Keep that rhythm, it's so soothing.
            You're doing great, and also, you're great.
            I blinked slowly, and you were still awesome.
            That's how mountains do it. Slow and sure.
            Right on, dude. Right all the way on.
            I think you just unlocked a new chakra. The biceps one.
            Somewhere a wave just broke in your honor.
            That was a full moon kind of lift.
            Did you feel that flow? I felt it from over here.
            You're like a warm breeze that can pick up a car.
            Man, I'm proud of you. And a bit hungry.
            That was so good, I'm gonna take a nap about it.
            You earned a smoothie the size of your head.
            Totally tubular. Yeah, I'm bringing that back.
            The sea is calm. You are strong. The chips are open.
            Every time you do that, a hammock swings somewhere.
            I have, like, zero notes. That was perfect.
            Dude, even your shadow looks stronger.
            You made that weight feel welcome.
            Nice and slow, like honey on a Sunday.
            I'd follow you into very shallow water.
            That was big. Like, whale big.
            Whales are so cool. So are you.
            Your aura just did a push-up.
            Whoa, that had some serious swell.
            You're in the zone, man. Is there food in the zone?
            Chill face, monster lift. Love it.
            That's going in my dream journal.
            Dude, you're basically a lighthouse. Strong and shiny.
            If kindness was a muscle, you'd have that too.
            The wave came, and you were so ready.
            That was super peaceful and kind of terrifying. Nice!
            I think the clouds made a thumbs up.
            Everything about that was just right, man.
            You lifted it, you let it go. That's life, dude.
            Deep. You're so deep. And your squats are too.
            I'd give you my last fry for that.
            Okay, half of my last fry.
            That bar's gonna remember you forever.
            Smooth as driftwood, dude.
            One more thing done. Look how nice that feels.
            You're totally surfing your own sea right now.
            Wicked. Pure, lazy, beautiful wicked.
            My flip-flop clapped. Just one. But it clapped.
            You know what that was? That was art.
            I feel like I worked out just from being near you.
            That was as good as finding money in your shorts.
            Keep shining, you big sunny human.
            Dude, the sand is vibrating.
            Oh, that's my phone. Still, amazing set.
            Strength is just love with a bit of weight on it.
            I don't know who let you be this cool.
            That's the sound of somebody getting stronger. Mmm.
            You're like breakfast, man. You make everything better.
            Whoa, nice. Like, seven waves out of five.
            I lost count, but it felt like the right number.
            The bar says namaste.
            You did it without even making it weird. Respect.
            That's a postcard, dude. I'd mail that.
            Calm water, strong current. That's you.
            Just so you know, I'm smiling really slowly.
            You're doing the work, and the work is doing you good.
            Groovy. My grandma says that, and she'd love you.
            That lift could calm a storm, man.
            Wow, okay. I'm awake now. Hi.
            You've got the power of, like, nine otters.
            Otters hold hands when they sleep. Anyway, great job.
            Effort level, wave. Style level, sunset.
            Dude, that was so good a cloud turned around to look.
            I'm nodding. It's a slow nod, but it's huge inside.
            You're the reason the tide shows up on time.
            That lift had a really friendly energy.
            Whoa, muscles. They were there the whole time, huh?
            I think you just gave the iron a better life.
            Like butter, man. Warm, heroic butter.
            Your breathing sounds like a good beach.
            That's how you win an argument with a barbell. Gently.
            Dude, I got sand in my eye. It's a happy sand.
            You lifted that like you were lifting a friend's mood.
            So heavy. So light. So heavy again. Far out.
            I'm gonna name my next surfboard after that set.
            You're making effort look like a vacation.
            Warm sun, cold drink, hot set. Perfect day.
            There's a wave in Hawaii that looks just like that.
            Man, you've got the calmest kind of crazy strong.
            That's what I call a full plate. Mmm, plate.
            I'd clap, but I'm holding a slice. Respect.
            Dude, you're like a sequoia in shorts.
            My soul just did a little wiggle.
            Strong enough to hold up the sky, chill enough not to brag.
            I love this part. The part where you're awesome.
            That was smooth like a seal on a slide.
            Keep going, man. You're painting with muscles.
            Whoa. I forgot where I was, and then, boom, you.
            Every plate on that bar had a good time.
            A tiny cheer just happened inside my hoodie.
            That was deep, dude. Snorkel deep.
            You've got the wisdom of a turtle and the arms of two gorillas.
            Nice one. The stars saw it. They're out there, even at noon.
            The more you lift, the lighter I feel. Weird, right?
            You didn't just do it, man. You were it.
            I think that set just healed my knee. I hurt it napping.
            Cool as a breeze, strong as a bus.
            Dude, I'd trade my best shell for that.
            That's the nicest thing I've seen since lunch.
            Lunch was really nice, so that says a lot.
            You're in tune, man. Like a guitar with legs.
            That bar went on a beautiful journey.
            Steady hands, happy heart, zero drama.
            I'm writing that down in the sand.
            You move slow, you lift big. That's the whole secret.
            Wow. Your strength has, like, layers. Like a cake.
            I'm not high, man, I'm just up here on this tower. Great view of that set.
            Dude, I just felt a breeze, and I think it was you.
            That set was like finding a taco in your pocket.
            You lift, I drift. What a team.
            My shades fogged up. In a good way.
            Somewhere, a turtle is super proud of you.
            Whoa. Even the waves are taking notes.
            That was heavy, man. Like, in both ways.
            Pure sunshine, dude. With a grip.
        """.each(),
        Moment.NEXT to """
            No rush, no stress. But, like, the bar is right there.
            Hey, dude. I think it's wave time.
            The rest was lovely. Now let's do the other lovely thing.
            Okay, deep breath in, big lift out.
            Time's a circle, man. And it's your turn again.
            Paddle on over, there's a good one coming.
            Up you drift, sleepy starfish.
            Dude, I dreamed you did another set. Make it real.
            The bar looks lonely. Go say hi.
            Nap later. Flow now.
            Ready when you are. And you are. I can feel it.
            Shake out the sand, let's ride.
            I'd come with you, but this towel has me.
            One more wave before the snacks, man.
            You rested so well. I'm honestly proud of that too.
            Slide on over and make some magic.
            Your muscles just texted me. They're stoked to go.
            Stand up slowly. Wow. Already impressive.
            The ocean never skips a wave, dude.
            Hey, champion of chill. Time for a little thunder.
            Roll your shoulders, feel the sun, pick up the thing.
            Let's go get it, at a reasonable speed.
            You've got this. And if you don't, try anyway, it's fun.
            Dude, wake up the biceps. Gently.
            I set an alarm for you. Then I slept through it. But go!
            The next one's calling. It has a really nice voice.
            Just one set, then back to being a beautiful puddle.
            Okay, team. By team I mean you. I'm moral support.
            Breathe in the salt, breathe out the couch.
            This one's gonna feel so good. Like new socks.
            It's just you, the bar and the big blue everything.
            Go on, dude. I saved you the best wave.
            Get vertical, my friend. It's all happening up there.
            The vibe has been restored. Lift away.
            Your break is done. My break is, like, a lifestyle.
            Let's do a little work, so the food tastes even better.
            Think of a mountain. Now think of a mountain with your face.
            Grab it like the last slice of pizza.
            There is pizza? No? Okay. Still, grab it.
            Easy does it, and easy gets it done.
            Smile first. Then lift. It totally works.
            Surf's up, and so are you. Almost. There you go.
            The universe cleared its schedule for your next set.
            Don't think too much. I never do, and look how calm I am.
            Hop on, this wave is going your way.
            Time to turn that chill into thrill.
            I believe in you, man. I also believe in mermaids.
            Put your phone down and let your soul do a set.
            Your arms are rested, your heart is open. Let's go.
            It's go o'clock, dude. I checked the sun.
            Start soft, finish strong, forget the middle.
            That bar won't lift itself. I waited an hour once.
            Another round of awesome, coming right up.
            Let the music in, let the weight up.
            Hey. You. Yeah. You're really good at this. Show me again.
            Be like water, dude. Really strong water.
            A little wave, a big wave, they're all your wave.
            Okay, last wiggle of the toes. And go.
            If you lift now, future you gives you a hug.
            Everybody's rooting for you, even the crabs.
            Float on up there. I'll guard your towel.
            One more, and we're so close to burritos.
            Nobody's in a hurry here. But, dude, it's time.
            Your spirit animal is stretching. I think it's a bear.
            Go do that thing where you're amazing.
            The sun's warm, the bar's cool, the moment's yours.
            I drew you a good luck heart in the sand.
            Then the tide took it. So it's with the ocean now. Go!
            Alright, dreamboat. Lift off.
            Let's make the floor happy to see that bar again.
            You bring the power, I'll bring the quiet cheering. Woo.
            All rested? Gorgeous. Let's drift into it.
            Every big wave starts as a little wobble.
            Take it slow, take it deep, take it home.
            You don't have to, man. You get to.
            The gym is just a beach without water. Dive in.
            Up and at it, sunshine. I mean that literally, you're sunshine.
            Let's stack one more good thing on today.
            Dude, I just had a feeling. It was about you crushing this.
            Grip it, breathe, be one with the heavy.
            Come on, one more groove before we snooze.
            I'd count you in, but I always get lost after two.
            One, two, uh. Just go, dude.
            The bar is ready to party. Quietly. With good form.
            You look rested. I look rested. Only one of us has to lift.
            Here comes your wave. Don't overthink it, just stand up.
            Dude, the bar winked at me. I think it meant you.
            Come on, sleepy thunder. Let's rumble.
            I made a wish on a pancake. It was about your next set.
            Wax the board, chalk the hands, feel the love.
            Time to be huge in a very relaxed way.
            You rest like a pro. Now lift like one.
            The good wave is never early. It's right now.
            Set down the worries, pick up the weight.
            Hey, sunshine. The heavy thing misses you.
            Just a little more, and then the whole evening is a hammock.
            Dude, let's do this while I'm still awake.
            Nobody's watching except me and a very supportive gull.
            Warm up the smile, the rest will follow.
            Another wave, another you. A slightly stronger you.
            Lift it like nobody's hungry.
            Somebody's hungry. It's me. Hurry, but, like, slowly.
            Dude, your towel can wait. The bar can't.
            Next wave's here, and it's got your name on it.
            Breathe in, dude. Now go be a friendly volcano.
        """.each(),
        Moment.RECORD to """
            Duuude! New record! I dropped my whole smoothie!
            Whoa. Whoa! Whoa? Whoa!
            That's the biggest wave you ever rode, man!
            I'm hugging a palm tree for you right now!
            You just went higher than my kite, dude!
            A record! I stood up for this! I actually stood up!
            Nobody's ever done that! I mean, you haven't! Until now!
            The ocean just stopped to look at you!
            Dude, I'm crying, and it's so peaceful!
            That was so epic my shades got shades!
            They're gonna carve you in sand, man! Huge!
            Best day ever! And I say that a lot, but this time, whoa!
            You broke it! And it was, like, meant to be broken!
            New record! Snacks for everybody! Who has snacks?
            I felt that one in a past life!
            Stop everything! Actually, I wasn't doing anything! Still, stop!
            You're officially the big kahuna of you!
            That number is so beautiful I want it on a surfboard!
            Man, you just opened a door in the sky!
            Total legend! I'm telling every wave about it!
            I've never run before, but I'd run to hug you!
            Dude! Past you is looking up at you like, whoa!
            My heart's doing cannonballs!
            That was cosmic! Somebody write it on the moon!
            All the seagulls are screaming! In a good way!
            You did it, you magnificent sea creature!
            I knew it! I didn't know it! But I felt it!
            Record! Ring the coconut!
            That's the strongest you've ever been, and it's only today!
            Okay, wow, I need to lie down again. Amazing!
            Level unlocked, dude! There are levels? There are levels!
            So much power, so little shouting! I love your style!
            That's your mountain now, man! Put a flag on it! Or a taco!
            Brand new best! It still has that new record smell!
            I'd give you the sun, but everybody's using it!
            You just made the whole beach two percent happier!
            Holy guacamole! And now I want guacamole!
            Every little wave took you here, dude! Look at you!
            Pinch me! Not hard! But, like, wow!
            You went full ocean, dude! Full ocean!
            I'm shaking! It might be the cold drink! But it's mostly you!
            That's one for the campfire, man! I'll tell it forever!
            A new best! The moon's gonna be so jealous!
            I thought I knew what strong was! I knew nothing, dude!
            Duuude! The horizon just moved over to make room for you!
        """.each(),
        Moment.DONE to """
            That's it, dude. Let it all go and find some food.
            You rode every wave today. Now just float.
            Beautiful session. The couch is so proud of you.
            All done. Time for the sacred burrito.
            You gave a lot. Now take a lot. Of snacks.
            The sea says good night, and so do I.
            Go be soft somewhere. You've been strong long enough.
            That was a whole journey, man. Thanks for letting me watch.
            Work's over. Let the sofa hold you.
            Breathe out. That was you being amazing.
            You came, you lifted, you stayed kind. That's huge.
            Rest those noodles, dude. They were steel a minute ago.
            Drink some water. It's like the ocean, but friendly.
            All done, dude. That's my favorite kind of done.
            I'm gonna nap in your honor.
            The sun's going down and you're going home stronger.
            Nothing left to do but feel good.
            You were like a slow, happy thunderstorm today.
            Shower, sandwich, stars. In that order.
            I loved every second of that. Most of them were calm.
            Good job, man. The day looks better with that in it.
            Put your feet in some grass if you can. It's so nice.
            That's a wrap. Mmm. Wrap.
            Carry your bag gently. It's seen some things.
            See you on the next wave, dude.
            Your body's gonna sleep like a baby whale.
            High five. Low five. Okay, just hold my hand a second.
            You planted some good seeds today. Muscle seeds.
            No more waves today. Only hammocks.
            Gym is closed. Kitchen is open. Life is good.
            You did the hard part. I did the lying down part. Team.
            Peace out, strong one. Eat something colorful.
            That was so wholesome I could cry into my cereal.
            Look back at that list, man. You did all of that.
            Float on home, dude. You earned the slow lane.
            Today was good. You made it good.
            Everything aches in a beautiful way. That's growth, man.
            Smell that? That's victory. And maybe your shoes.
            Big love, big lifts, big dinner. Good night, dude.
            You did good today. The kind of good that hums.
            Roll up the towel, man. We had a beautiful one.
            We did it, man. Mostly you. But I was here the whole time.
            Session's over, dude. Go hug a sandwich.
        """.each(),
        Moment.LOST to """
            Sorry, dude, I was watching a cloud. Say that again?
            Whoa, I spaced out. What was that?
            My ears are full of ocean. One more time?
            I heard you, but, like, not the words.
            Say it again, slower. Like a turtle would.
            Wait, was that a number or a dream?
            I was chewing. Could you repeat that, man?
            The wind took it, dude. Send another one.
            Hmm? I got lost in the chorus. Again?
            That sounded beautiful. What did it mean?
            I think a wave talked over you. Go again?
            My bad, I was being one with everything. Again?
            Almost got it, dude. It was right there.
            Run that by me again, nice and mellow.
            A little louder, man. The beach is sleepy.
            I was listening with my heart. Could you say it to my ears?
            Dude, that went right over my hat. Once more?
        """.each(),
        Moment.BACK to """
            Heyyy, you're back! I kept your towel warm.
            Dude! I thought you turned into a dolphin!
            Long time no wave, man. Start small, feel good.
            You were gone, and now you're not. Life is magic.
            The beach missed you. The bar missed you. I also missed you.
            Welcome back to the water. Take it easy today, dude.
            Every tide comes back in. Look, here you are.
            Time isn't real, man. You're right on schedule.
            Whoa, it's you! I was just napping about you!
            You found your way back. That's the coolest part.
            Hey, traveler. Sit, stretch, lift a little. No rush.
            Breaks are natural, dude. Even the moon takes nights off.
            There you are! I saved you a spot in the sun.
            You drifted out, you drifted in. That's just how the sea works.
        """.each(),
        Moment.LEGS to """
            Dude, your legs feel left out. Give them a wave next time.
            Great stuff, man. But, like, who's gonna hold up all that awesome?
            You can't stand on a board with just arms. I tried.
            Your legs called. Slowly. They'd love to hang out soon.
            Top half's surfing, bottom half's still in the van, dude.
            Next time, a little love for the legs? They carry you to the fridge.
            Trees have roots, man. Be a tree. Train the legs.
            Beautiful session. Legs next time, and the circle is complete.
        """.each(),
    )
}
