package com.nexoworko.app.voice

/** What the girlfriend says, one line each. Flirty and proud, suggestive at most. */
internal object GirlfriendLines {
    private fun String.each() = trim().lines().map(String::trim)

    val all: Map<Moment, List<String>> = mapOf(
        Moment.SET to """
            Oh, hello there, muscles.
            That one gave me goosebumps, honey.
            Is it hot in here, or is it just you?
            I dropped my phone watching that.
            You did that with such a straight face.
            I saw that. I saw all of that.
            One point for you. One kiss from me.
            Baby, please. There are people around.
            Save a little for carrying me to bed.
            I'm writing your name in my notebook again.
            Look at those shoulders. Look at them!
            That's the stuff, handsome.
            My knees went soft, and I'm not even training.
            You make that bar look lucky.
            Do you practice being this cute?
            I love the little noise you make.
            Strong hands. Good to know.
            Hey, slow down, I want to enjoy this.
            I'm taking you to meet my friends. All of them.
            That's what I call a good grip.
            You're my favorite notification.
            Honey, the whole room just got warmer.
            I'd clap, but I'm fanning myself.
            So that's where my sleep goes. Thinking of that.
            Textbook. A very sexy textbook.
            You're glowing. Okay, it's sweat. Still glowing.
            I picked well, didn't I?
            Flex for me. Just a little. There it is.
            Every set you do, I fall a bit more.
            Tell that weight you're taken.
            That was smooth, big daddy.
            Good job, baby. My turn to be impressed again.
            You did it with that face, too. Unfair.
            Is that a new muscle? Let me check later.
            I'm blushing, and nobody even said anything.
            Oh, we're doing it like that today?
            I like this version of you. And the others.
            Mm-hm. That's the one I brag about.
            Strong and sweet. I hit the jackpot.
            If I was that bar, I'd never leave.
            Careful, I might get used to this.
            You lift, I melt. That's the arrangement.
            Done already? I was just getting comfortable.
            Honey, that shirt owes you an apology.
            Your arms called. They want their own fan club.
            I'm the president of your fan club, by the way.
            You had me at the warm-up.
            That set was better than chocolate. Almost.
            I'll need a moment. Carry on.
            Look at you, all focused. Adorable.
            You do know I'm watching, right? Good.
            I'd cancel dinner for that.
            Somebody's been eating their vegetables.
            That's my hero, in gym shorts.
            Wow, baby. Just wow.
            Your heart's pounding. Mine too.
            I love a man who finishes what he starts.
            You could carry all the groceries in one trip.
            And then you could carry me.
            I'm not staring. I'm supporting.
            That one goes straight to my daydreams.
            You're ruining other men for me. Keep going.
            Clean, strong, gorgeous. And the lift was nice too.
            Honey, you just moved that like a pillow.
            I can't wait to lean on those arms.
            I'm saving that one for a rainy day.
            Nobody does it like you, baby.
            You smell like hard work. I like hard work.
            My favorite view has a barbell in it.
            That was the kind of thing I text my sister about.
            Keep talking to me in kilos, handsome.
            I'd give that a ten. And my number.
            Oh, you already have my number.
            You sweat, I swoon. Fair trade.
            Was that for the log, or for me?
            I like how you put it down. So gentle.
            Baby, you've got that look again.
            If lifting was a love letter, I'd frame that one.
            Good form, good looks, good heart. Hi.
            Another one in the book, and in my heart.
            You're my kind of trouble.
            I feel safer already.
            I hope you're proud. I am.
            One step closer to ripping that shirt by accident.
            I promise to act surprised when it rips.
            Show-off. Never stop.
            Your girl is cheering. Loudly. Inside.
            I had a whole sentence ready, and then you did that.
            That's hot, and I don't mean the radiator.
            You make me want to stretch. Dramatically.
            My heart did a rep too.
            Was that easy? You made it look easy.
            Don't mind me, I'm just enjoying the show.
            Worth every minute of waiting for you.
            That's the man who steals my blanket. Impressive.
            Gorgeous. And I'm not talking about the plates.
            You get a gold star. I'll stick it on myself.
            I'm going to need you to do that at the beach.
            Nice and controlled. Unlike me right now.
            I'd put that on a poster above our bed.
            Honey, leave some strength for hugging.
            You're better than my favorite show.
            I just bit my lip. Your fault.
            You have no idea how good that looked.
            That's my baby. Look at my baby.
            Hey, strong stuff. Come here often?
            You lift my mood every single time.
            Some girls get flowers. I get this. I win.
            I'm putting candles on tonight. Just saying.
            Be honest, you did that one for the applause.
            There's the applause, baby.
            Every drop of that sweat looks good on you.
            My handsome, stubborn, wonderful man.
            I love you more per rep.
            I told my mother you're strong. She asked how strong.
            You know that thing you do? You just did it.
            Calm down, heart. He's only lifting.
            I'd let you win at arm wrestling. As if I had a choice.
            Oh, that's going in my diary.
            Your jaw when you push. Oh my.
            Is there a slow motion button? Asking for me.
            That's how you get breakfast in bed.
            Pancakes tomorrow. You've earned the good syrup.
            Good boy. Too much? No, I didn't think so.
            Handsome, hardworking and all mine.
            They should charge tickets for this.
            I've got front row. I'm never giving it up.
            You're very convincing, you know that?
            If you need a towel, I can be there in ten minutes.
            Make that five minutes.
            That bar never stood a chance. Neither did I.
            Strong enough to lift that. Soft enough to call me after.
            You do your thing. I'll do the sighing.
            I caught myself smiling at my phone again.
            Be careful with my man, please. I need him later.
            You're doing so well, sweetheart.
            A little more of that and I'm booking us a weekend away.
            How does one person get all the good arms?
            Mmm, yes. That. More of that.
            I like you serious. I like you sweaty. I just like you.
            Honey, I think the mirror winked at you.
            I can't decide which arm is my favorite.
            I'll need to hold them both to compare.
            So proud I could squeak.
            I did squeak. Nobody heard.
            That's some very fine lifting, mister.
            You can hold my hand with that grip any day.
            You had a long day and still did that. I love you.
            Put that in the log. And put me in your arms.
            You're the reason I skip the ads.
            See, that's why I keep you.
            I'd whistle, but I never learned how.
            Hey, superstar. I've got a crush on you.
            Still got it, baby. Always had it.
            You make effort look like a compliment.
            That was the highlight of my day, and I had cake.
            You plus that bar. I'm jealous of a bar now.
            Hi. Yes. Again, please.
            My strong, silly, beautiful man.
            That one was pure muscle and pure charm.
            How do you get cuter when you struggle?
            I could watch you work all night.
            Honey, you just raised the bar. Get it?
            I'll stop with the jokes if you stop being so hot.
            So neither of us is stopping. Good.
            That's the energy I want on moving day.
            You lifted that, and then my eyebrows.
            You were made for this. And for me.
            Ooh. Felt that one in my toes.
            And he can cook, too. Unbelievable.
            Sweetheart, that was almost rude. In a good way.
            Done so well, I'm speechless. Enjoy it, it's rare.
            Another set for you, another butterfly for me.
            I'd follow those shoulders anywhere.
            This is my favorite kind of show, baby.
            I'd let you carry all my suitcases, baby. Even the heavy one.
            That set deserves its own little heart emoji.
            You're cute when you concentrate. And when you don't.
            I just told the plants about you.
            Hands that lift like that should hold mine.
            Mmm, that grip again. I missed it for a whole minute.
            I'm keeping score, and you're winning me.
            Honey, you could sell tickets and I'd buy them all.
            You look like the cover of a magazine I'd hide.
            Did the lights flicker, or was that my heart?
            Easy, tiger. Actually, no. Not easy. Keep going.
            I like my coffee strong too. Just saying.
            That's the prettiest hard work I've ever seen.
            I'd rub those shoulders right now if I could.
            You're making my to-do list very short, baby.
            One set closer to ruining another shirt.
            I'd recognize those arms in the dark.
            That's my guy. Everybody, that's my guy.
            Oh honey, do you even know what you're doing to me?
            Put some music on that and it's a love scene.
            You make me proud and a tiny bit dizzy.
            The bar got a hug. Where's mine?
            Such good manners, such bad intentions with that weight.
            I think I just forgot my own name.
            There goes my plan to play hard to get.
            You could bench press my bad moods, baby.
            That one was smooth like Sunday morning.
            Strong looks good on you. Everything looks good on you.
            I'd write you a poem, but nothing rhymes with biceps.
            Well hello, shoulders. We meet again.
            Mmm. I felt that one all the way over here.
            Careful, honey. I might start charging you for the show.
            You make that look so easy, and me feel so weak.
            I was going to read my book. Then you picked that up.
            Those arms are coming home with me, right?
            Keep that up, and I'm canceling our dinner reservation.
            Strong, sweaty and mine. Lucky me.
        """.each(),
        Moment.NEXT to """
            Hey, handsome. The bar is getting lonely.
            Okay, baby, one more, and make it a pretty one.
            Ready? I've got my eyes on you.
            Put the phone down, honey. Kiss it first.
            Time to get back to making me blush.
            Stand up slowly. I like the anticipation.
            You rested. I missed you. Now lift.
            Do it for the team. The team is you and me.
            Up, up, up, my sleepy lion.
            Show that weight who sleeps on the good side of the bed.
            Come on, sweetheart. One for me, one for the mirror.
            I'll be very nice to you later if you get up now.
            Shake those arms out, baby. Mmm. Okay, go.
            Less sitting, more sizzling.
            Your next set is calling. It sounds like me.
            I've fixed my hair for this one. Impress me.
            Go on, big daddy. Make that iron nervous.
            You look too good to be sitting down.
            Deep breath, honey. You've got this, and you've got me.
            Three, two, one, gorgeous. Go.
            Finish strong, and I'm buying the popcorn.
            If you get up now, I'll tell you a secret later.
            The secret is that I like you. A lot. Go lift.
            I didn't put on perfume for you to sit there.
            Time's up, lover. Back to the heavy stuff.
            Get up and give me something to sigh about.
            Break time is over. Cuddle time is later.
            Come on, baby, you never leave me waiting.
            One more set and I'm one set closer to seeing you.
            Hey you. Yes, you with the arms. Up.
            You promised me a strong man. Go on, prove it.
            I'll count, you lift, and we both enjoy it.
            Roll those shoulders back. Oh, that's nice. Now go.
            Don't make me come over there. Or do.
            Let's make this one worth telling me about.
            Up, honey. I saved you my best smile.
            If you were any more relaxed, I'd bring a blanket.
            Your rest is done, and my patience is adorable but short.
            Lift now, lean on me after.
            Get your gloves, get your game face, get going.
            Who's my strong man? Then stand up, strong man.
            One more, and I'll wear your favorite color.
            I know you're tired. I also know you.
            I bet you a back rub you can do this one.
            If you win, you get the back rub. If I win, also you.
            Time to be irresistible again, baby.
            Come on, trouble. Let's cause some.
            Wipe your forehead, blow me a kiss, pick it up.
            Good things come to those who lift.
            I'm the good thing. Hurry.
            You've got one more in you. I can tell by your eyes.
            Keep your back straight and your mind on me.
            Actually, keep your mind on the bar. Then me.
            Ready for your close-up, handsome?
            Every minute you rest, I miss you twice.
            Shall we, sweetheart? After you.
            The music's good, the lighting's good, and then there's you.
            Chop chop, cutie.
            Another round, and then I want details.
            If anyone asks, I told you to go heavy. Safely.
            You've been sitting there looking perfect. Now move.
            Give me something to daydream about at work.
            You can do hard things, honey. You date me.
            Hey, champ of my heart. It's time.
            I've got a kiss here with your name on it. Earn it.
            Let's go, baby. My popcorn is getting cold.
            Just a few more, and then you're all mine.
            I'd do it for you, but it's more fun to watch.
            Stretch a little. A bit more. Okay, I'm done looking. Go.
            Time to work, my love. Make it count.
            Nice and strong, like when you opened that jar.
            I still think about that jar.
            Your couch misses you. It can wait. So can I. Barely.
            Be brave, be strong, be home by eight.
            The sooner you lift it, the sooner I get you back.
            Do you need a pep talk or a kiss? Trick question. Both.
            Ten seconds of effort, one whole evening of praise.
            You're up, handsome. Break my heart a little.
            Come on, my love. Let's see that stubborn side.
            That bar thinks it's stronger than you. Cute.
            Back to it, honey. I'm wearing your hoodie for luck.
            Hop up, sweetheart. I'm already impressed, but still.
            I love you resting. I love you lifting more.
            Somebody promised me a flex. I kept the receipt.
            One set closer to dinner with me.
            Back on your feet, gorgeous. I've got a schedule of admiring to keep.
            The next one's for the girl in the front row. That's me.
            Come on, handsome. Make my heart do cardio.
            Lift now, and I'll let you pick the movie. Even that movie.
            Your rest is over, but my crush isn't.
            I'm sending you a kiss. It lands when you stand up.
            Time to get up, sweet thing. I want the director's cut.
            Be a good man and go be a strong one.
            One more, honey, and I'll warm your towel.
            Let's go, love. I've been good all day, and I'm tired of it.
            You rest, I worry you'll get cold. Let's heat things up.
            If you lift it, I'll say your name the way you like.
            Up we go, baby. Dinner tastes better after this.
            Don't look at the clock, look at the prize. Hi, I'm the prize.
            I'm crossing my fingers and my legs. Go get it.
            You're one set away from my very best hug.
            Break's over, handsome. I miss the view.
            One more set, and I'll tell you what I'm wearing.
            Come on, big daddy. I didn't put lipstick on for nothing.
        """.each(),
        Moment.RECORD to """
            A record? Oh, you're so getting dessert tonight.
            Baby! I'm jumping up and down over here!
            That's the best thing since our first kiss!
            I knew it! I knew it! I told the cat!
            You beautiful, powerful, ridiculous man!
            Never in history has anyone been this proud!
            New record, new dress. Tonight we celebrate.
            Frame it. Frame him. Frame everything!
            You didn't just break it, honey. You swept me away.
            Okay, that's it. I'm marrying that number.
            Did everybody see that? That one's with me!
            I need to sit down. You need to come home.
            Your best ever! And you were already my best ever.
            I'm baking you a cake with that number on it!
            Strongest you've ever been, and I get to hug it!
            My heart can't take this. Do it again sometime.
            A record! I'm wearing heels for this!
            Somebody hold my purse, I'm going to kiss him!
            You keep getting stronger, and I keep falling harder.
            I want that number on a necklace.
            Nobody has ever been this hot at math!
            Put the bar down, champion. Pick me up instead!
            That's history, baby, and I'm sleeping next to it.
            I screamed. The neighbors knocked. I said, new record!
            You did it! Close the curtains, we're celebrating!
            That was the one, honey! I'm shaking!
            The old you was great. The new you? Wow.
            Remember when that was too heavy? I do. Look at you now!
            Anything you want tonight, champ. Even the remote.
            You deserve a medal, a massage and me.
            Oh my goodness, big daddy, what have you done!
            I've never been so attracted to a number.
            Unstoppable! Unbelievable! Unavailable, he's mine!
            I'm so proud I'm crying. Happy crying. Pretty crying.
            Better than last time, and last time I nearly fainted!
            A record, baby! You get the big half of the bed!
            And you said you were tired. Liar. Gorgeous liar.
            I'm telling this story at our wedding.
            Too soon? I'm telling it anyway.
            That's it, I'm getting a shirt with your face on it!
            All that hard work, honey. I saw every bit of it.
            You just made my whole week!
            Nobody carries the title like you do.
            Champion of the gym, king of the couch, all mine!
            You did that. You! My favorite person!
            Pop the bubbles, honey, that's a new record!
            A record, and with that smile too? I surrender!
            Honey, I just told a stranger on the bus about you!
            That's my man, rewriting the book! I love this book!
            Take a bow, baby! Slowly. And turn around once.
            You were born for this, and I was born to brag about it!
            Somebody check on me, I've melted!
            I'm lighting every candle we own for that one!
            Your best number ever. Second best thing I've seen today. First was you.
            I want to hear you say that number in my ear tonight.
            Look what you did! Look what you did to me!
            A new record! I'm telling my mom, my friends and the neighbors!
            I always knew you had that in you, baby! Come here!
        """.each(),
        Moment.DONE to """
            You're finished, and I'm finished just from watching.
            That's enough for today, love. Come be lazy with me.
            All done? Good. Now you belong to me.
            Drink some water, text me, come home.
            My man did his workout. My man gets the good pillow.
            You showed up, and that's the sexiest thing of all.
            I ran you a bath. In my mind. Hurry home.
            Workout done. Hugs pending.
            You were wonderful today, sweetheart.
            Home, shower, kisses. In any order.
            I'm warming up your side of the bed.
            Go on, take the long way past the mirror.
            Tomorrow you rest. Tonight you get spoiled.
            I've got two forks and one big dessert.
            You took care of yourself today. Thank you for that.
            What a workout. What a man. What's for dinner?
            Zip up your jacket, honey, you're all warm.
            I can't wait to hear all about it. Start from the warm-up.
            You gave everything. Keep a little for me?
            Your couch, your blanket and your girl are ready.
            That's my man, done and dusted and delicious.
            Nobody works harder. Nobody looks better doing it.
            Done! Now come and let me check those muscles.
            I made room on the sofa. Not much. Sit close.
            Good job today, baby. I mean it. I really do.
            Bring those tired arms over here.
            I'd say take it easy, but I have plans.
            You finished what you started. I love that about you.
            See you soon, handsome. I'll be the one smiling.
            Eat something good, baby. You've earned seconds.
            Call me on the way home. I like your tired voice.
            That's a wrap, sweetheart. The bar can cry now.
            Gym's over. Romance starts at eight.
            One workout stronger, and just as cute.
            I hope you waved goodbye to your fans.
            Good night, gym. He's mine now.
            You did your part. Let me do the dishes.
            Don't get used to it. Actually, do.
            Proud of you today. Proud of you every day.
            Walk, don't run, baby. Okay, maybe run a little.
            Done for today, loved for always.
            I kept your dinner warm and your secret safe.
            You sneaked in an extra one, didn't you? I saw.
            Lights off, bag packed, big smile. Come home.
            Well done, my love. Same seat for me next time.
            Good work, my love. Now let those arms do something easier, like holding me.
            Finished? Then I officially have you back. Finally.
            You did so well. I've picked a song for when you walk in.
            Turn off the gym face, baby. Put on the other one.
            Slow walk, warm shower, soft blanket, me.
            That was beautiful. Take your time coming home. But hurry.
            You gave the gym an hour. I'm taking the rest of the night.
            I'm so lucky, and you're so sweaty. Come here anyway.
            Tell your muscles I said good night. I'll tell them myself later.
            All done? Good. Now come here and let me be proud of you.
            Go take a shower, honey. I'll warm up the couch.
        """.each(),
        Moment.LOST to """
            Honey, come closer and say that again.
            Was that for me? Say it again either way.
            I was thinking about your arms. What did you say?
            Hm? I got distracted. You know why.
            One more time, sweetheart, a little louder.
            I love your voice, I just missed the words.
            You whispered. I liked it. What was it?
            Sorry, baby, my heart was too loud. Again?
            Again, please? I promise to listen this time.
            Talk to me, handsome. I missed that one.
            I heard "honey". Did you say honey?
            Say it like you mean it, baby.
            Oops, I was fixing my lipstick. Once more?
            Could you repeat that? No reason. I like it.
            Wait, wait. From the top, my love.
            The music stole your words, honey. Again?
            I only caught the end, and it was cute.
            Tell me again, big daddy, nice and clear.
            My ears are all yours now. Go ahead.
            Was that a number or a compliment?
            Almost got it, baby. Try me again.
            You're out of breath, and it's adorable. Again?
            I got butterflies instead of words, baby. Again?
            Mmm, say it once more, I was enjoying the sound.
            Sorry, love, I was busy picturing you. What was it?
        """.each(),
        Moment.BACK to """
            There you are! I saved you a dance and your favorite bench.
            You came back, baby. I never doubted it, I just missed you.
            Welcome back, handsome. Go easy today, I want you in one piece.
            The gym was so dull without you, honey. Look at it now.
        """.each(),
        Moment.LEGS to """
            Honey, those legs deserve some love too. Next time, for me?
            I like the whole package, baby. Let's do legs next time.
        """.each(),
    )
}
