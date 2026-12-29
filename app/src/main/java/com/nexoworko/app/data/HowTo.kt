package com.nexoworko.app.data

/** How an exercise is done. [easier] and [harder] are other ways to do it, or empty. */
data class HowTo(val steps: List<String>, val avoid: String, val easier: String = "", val harder: String = "")

/** Short, general technique for every built-in exercise. */
object HowTos {
    // One per line: name | step;step;step | common mistake | easier | harder
    private val source = """
        Push-Up|Hands a little wider than your shoulders, body straight from head to heels.;Breathe in and lower until your chest is just above the floor, elbows about 45 degrees from your body.;Breathe out and push up without letting your hips drop.|Sagging hips, or elbows straight out to the sides.|Knee push-up, or hands on a table.|Pause at the bottom, or feet on a chair.
        Knee Push-Up|Knees on the floor, hands a little wider than your shoulders, straight from head to knees.;Lower your chest towards the floor, elbows about 45 degrees out.;Push up and keep your stomach tight.|Bending at the hips so only the head goes down.|Wall push-up.|Regular push-up.
        Wall Push-Up|Stand an arm's length from a wall, hands on it at shoulder height.;Bend your elbows and bring your chest towards the wall, body straight.;Push back until your arms are straight.|Letting the lower back sway.|Stand closer to the wall.|Hands on a table or a sofa.
        Incline Push-Up|Hands on the edge of a sturdy table, bench or chair against a wall.;Straight body, lower your chest to the edge.;Push away until your arms are straight.|Using something that can slide or tip.|A higher edge.|A lower edge, then the floor.
        Diamond Push-Up|Hands close together under your chest, thumbs and index fingers touching.;Lower with your elbows close to your body.;Push up until your arms are straight.|Elbows flaring out. Stop if your wrists or elbows hurt.|Do it on your knees.|Feet on a chair.
        Pike Push-Up|Hands on the floor, hips high, so you look like an upside-down V.;Bend your elbows and lower your head to a spot just in front of your hands.;Push back up with your hips still high.|Turning it into a push-up by dropping the hips.|Bend your knees, or lower only halfway.|Feet on a chair.
        Handstand Push-Up|Kick up to a handstand with your heels on a wall, hands shoulder width apart.;Tighten your stomach and lower your head slowly towards a pillow.;Push up until your arms are straight.|Trying it before you can hold a handstand for 30 seconds.|Pike push-up.|Pause just above the floor.
        Bench Dip|Hands on the edge of a sturdy chair against a wall, hips just in front of it.;Bend your elbows straight back until they are about 90 degrees.;Push up without locking your elbows hard.|Going too deep, or shoulders up by your ears.|Bend your knees and keep your feet close.|Straight legs, or feet on another chair.
        Superman|Lie face down with your arms stretched out in front.;Breathe out and lift arms, chest and legs a little off the floor.;Hold a second or two and lower slowly. Look at the floor.|Jerking up, or bending the neck back.|Lift only your arms or only your legs.|Hold for five seconds.
        Bird Dog|On hands and knees, hands under shoulders and knees under hips.;Reach one arm forward and the opposite leg back until both are level with your back.;Hold a second, come back and switch sides.|Arching the lower back or turning the hips.|Move only the leg.|Hold for five seconds, or touch elbow to knee in between.
        Cat Cow|On hands and knees, hands under shoulders and knees under hips.;Breathe out, push the floor away and round your back towards the ceiling.;Breathe in, let your stomach sink and look a little up. Move slowly.|Forcing the end positions. It should feel good.|Make the movement smaller.|
        Bodyweight Squat|Feet shoulder width apart, toes a little out.;Push your hips back and bend your knees as if sitting down, chest up.;Go as deep as you can with flat feet, then push up through the whole foot.|Knees falling in, or heels lifting.|Chair squat.|Three seconds down, or a jump squat.
        Chair Squat|Stand in front of a sturdy chair, feet shoulder width apart.;Push your hips back and lower slowly until you touch the seat.;Lean a little forward and stand up through your heels.|Dropping the last bit onto the chair.|A higher seat, or push with your hands.|Only touch the chair, then use no chair.
        Jump Squat|Squat down with your weight on the whole foot.;Jump straight up and swing your arms.;Land softly on your toes first and sink straight into the next squat.|Landing with stiff legs or knees falling in.|Rise onto your toes instead of jumping.|Jump higher, not faster.
        Pistol Squat|Stand on one leg with the other straight out in front.;Sit back and down slowly, arms forward for balance.;Push up through the whole foot without the other leg touching.|The knee falling in, or the heel lifting.|Sit down on a chair, or hold a door frame.|Pause at the bottom.
        Wall Sit|Lean your back against a wall and walk your feet out.;Slide down until your thighs are level with the floor, knees above your ankles.;Hold and breathe calmly, back flat on the wall.|Hands pushing on the thighs, or holding your breath.|Stay higher up.|Lift one foot at a time.
        Sissy Squat|Stand tall and hold on to something steady with one hand.;Rise onto your toes, push your knees forward and lean back with a straight line from knees to shoulders.;Go only as low as you control, then pull yourself up with your thighs.|Bending at the hips. Skip it if your knees complain.|Go only a third of the way down.|No hand support.
        Bodyweight Lunge|Stand tall with your feet hip width apart.;Take a long step forward and lower until the back knee is just above the floor.;Push off with the front foot, back to standing. Switch legs.|Steps that are too short, so the front heel lifts.|Hold a wall, or do not go as deep.|Walk forward from lunge to lunge.
        Bodyweight Reverse Lunge|Stand tall with your feet hip width apart.;Step back and lower until the back knee is just above the floor.;Push through the front heel, back to standing. Easier on the knees than stepping forward.|Leaning far forward or wobbling sideways.|Hold a chair.|Lift the knee high in front between each one.
        Side Lunge|Stand with your feet together.;Take a wide step to the side, push your hips back and bend that knee. The other leg stays straight.;Push back to the middle and switch sides.|The knee falling in over the foot.|A shorter step.|Pause at the bottom.
        Sliding Leg Curl|Lie on your back with your heels on a towel, or in socks, on a smooth floor. Lift your hips.;Slide your heels slowly out and keep your hips up.;Pull your heels back in under your knees.|Hips dropping on the way out.|Only slide out, then rest and reset.|One leg at a time.
        Glute Bridge|Lie on your back, knees bent, feet flat close to your hips.;Push through your heels and lift until knees, hips and shoulders are in line.;Squeeze for a second and lower slowly.|Lifting with the lower back instead of the glutes.|Lift only halfway.|Single leg glute bridge.
        Single Leg Glute Bridge|Lie on your back with one foot flat and the other leg straight.;Push through the heel and lift your hips, both sides level.;Lower slowly, and do all the reps before you switch.|One hip dropping.|Regular glute bridge.|Hold three seconds at the top.
        Donkey Kick|On hands and knees with a tight stomach.;Keep the knee bent and push one heel towards the ceiling until your thigh is level with your back.;Lower with control. All the reps, then switch.|Swinging, or arching the lower back.|A smaller movement.|Hold at the top for three seconds.
        Bodyweight Calf Raise|Stand with your feet hip width apart, a hand on the wall for balance.;Rise as high as you can on your toes.;Hold a second and lower slowly.|Bouncing quickly up and down.|Hold a chair with both hands.|One leg at a time, on a step.
        Tibialis Raise|Lean your back on a wall with your heels a foot length or two out.;Pull your toes up towards your shins with straight legs.;Lower slowly without letting the feet slap down.|Bending the hips to help.|Stand closer to the wall.|Move your feet further out.
        Plank|Elbows under your shoulders, forearms on the floor.;Lift your knees, squeeze stomach and glutes, and make a straight line from head to heels.;Breathe calmly and stop when your hips start to sink.|Hips sagging or sticking up.|Knees on the floor.|Lift one foot at a time.
        Side Plank|Lie on your side with your elbow under your shoulder, feet on top of each other.;Lift your hips until your body is straight.;Hold and breathe, then switch sides.|Hips dropping or rolling forward.|Knees bent and on the floor.|Lift the top leg.
        Shoulder Tap|High plank with your feet wider than your hips.;Lift one hand and tap the opposite shoulder.;Put it down softly and switch. Go slowly.|Hips rocking from side to side.|Do it on your knees.|Feet closer together.
        Mountain Climber|High plank with your hands under your shoulders.;Pull one knee towards your chest.;Switch legs in a steady rhythm with your hips low.|Hips bouncing up.|Step slowly instead of running.|Faster, or knee to opposite elbow.
        Hollow Hold|Lie on your back and press your lower back into the floor.;Lift shoulders and straight legs a little, arms behind your head.;Hold and breathe with your lower back still down.|The lower back lifting. Raise your legs if it does.|Bend your knees, arms by your sides.|Rock gently back and forth.
        L-Sit|Sit between two sturdy low supports with straight legs.;Press down, lower your shoulders and lift your hips.;Lift your legs until they are level with the floor and hold.|Shoulders up by the ears.|Bend your knees, or lift one leg.|Hands flat on the floor.
        Crunch|Lie on your back, knees bent, fingers lightly beside your head.;Breathe out and curl your shoulders off the floor. The lower back stays down.;Lower slowly without resting.|Pulling the head forward with your hands.|Arms along your body.|Three seconds down.
        Sit-Up|Lie on your back, knees bent, feet flat.;Breathe out and roll up until your chest is near your thighs.;Roll down slowly, one part of the back at a time.|Jerking up with the arms or pulling on the neck.|Crunch, or arms reaching forward.|Hold something heavy on your chest.
        Reverse Crunch|Lie on your back with your knees above your hips, arms by your sides.;Breathe out and curl your hips off the floor, knees towards your chest.;Lower slowly until your hips touch down.|Swinging the legs for speed.|A smaller curl.|Straighter legs.
        Lying Leg Raise|Lie on your back with straight legs, hands by your hips.;Lift your legs until they point at the ceiling.;Lower slowly, only as far as your lower back stays on the floor.|The lower back arching on the way down.|Bend your knees, or one leg at a time.|Stop just above the floor.
        Flutter Kicks|Lie on your back, lower back pressed down, shoulders a little up.;Lift straight legs a little and kick up and down in small, quick moves.;Keep breathing.|The lower back lifting. Raise your legs if it does.|Head down and legs higher.|Legs closer to the floor.
        Russian Twist|Sit with bent knees and lean back with a straight back.;Turn your chest to one side and touch the floor beside your hip.;Turn to the other side. Follow your hands with your eyes.|Only moving the arms, or rounding the back.|Feet on the floor.|Lift your feet, or hold a water bottle.
        Bicycle Crunch|Lie on your back, fingers beside your head, legs up.;Turn your shoulder towards the opposite knee while the other leg stretches out.;Switch sides slowly.|Pulling the neck, or going too fast.|Keep your feet higher.|Hold two seconds on each side.
        V-Up|Lie flat with your arms behind your head.;Breathe out and lift arms and straight legs at the same time until your hands reach for your feet.;Lower slowly with control.|Dropping down, so the lower back arches.|Bend your knees.|Do not let arms or legs touch the floor between reps.
        Dead Bug|Lie on your back, arms straight up, knees above your hips. Press your lower back down.;Slowly lower one arm behind you and stretch out the opposite leg.;Come back and switch sides.|The lower back lifting off the floor.|Move only the legs, or only touch a heel down.|Take five seconds for each side.
        Burpee|Squat down and put your hands on the floor.;Jump or step your feet back to a plank with a tight stomach.;Jump your feet in, stand up and jump with your arms high.|Hips sagging as the feet land.|Step instead of jumping.|Add a push-up.
        High Knees|Stand tall and run on the spot.;Lift each knee to hip height and pump your arms.;Land softly on the front of your feet.|Leaning back, or heavy landings.|March instead of running.|Faster, 30 seconds at a time.
        Jumping Jack|Stand with your feet together, arms by your sides.;Jump your feet out and swing your arms up.;Jump back, with soft knees when you land.|Landing on stiff legs.|Step out to one side at a time.|Faster, or sink into a squat.

        Bench Press|Eyes under the bar, feet flat, shoulder blades pulled back and down.;Lower the bar to the middle of your chest, elbows about 45 to 70 degrees out.;Push up and slightly back until your arms are straight.|Bouncing off the chest, or lifting without a spotter or safety arms.
        Incline Bench Press|Set the bench to about 30 degrees, shoulder blades back.;Lower the bar to your upper chest.;Push straight up over your shoulders.|A bench that is too steep, so the shoulders take over.
        Decline Bench Press|Lock your legs and lie with your shoulder blades back.;Lower the bar to your lower chest.;Push up until your arms are straight.|Unracking alone with a heavy bar.
        Dumbbell Bench Press|Sit with the dumbbells on your thighs and lie back with them.;Lower beside your chest until you feel a light stretch.;Push up and slightly together.|Letting the dumbbells drift out wide.
        Incline Dumbbell Press|Bench at about 30 degrees, shoulder blades back.;Lower beside your upper chest.;Push up until the dumbbells almost meet.|Arching so much that it becomes a flat press.
        Decline Dumbbell Press|Lock your legs and lie back with control.;Lower beside your lower chest.;Push up and slightly together.|Dropping the dumbbells instead of having them handed over.
        Dumbbell Fly|Lie on a bench with the dumbbells above your chest, elbows slightly bent.;Open your arms wide until you feel a stretch.;Bring them together as if hugging a tree.|Too heavy, so it turns into a press.
        Incline Dumbbell Fly|Bench at about 30 degrees, elbows slightly bent.;Open wide until your upper chest stretches.;Bring the dumbbells together over your chest.|Going deeper than your shoulders like.
        Chest Press Machine|Set the seat so the handles are at the middle of your chest.;Shoulder blades back, push until your arms are almost straight.;Return slowly without letting the weights touch.|Shoulders rolling forward.
        Incline Chest Press Machine|Set the seat so the handles start at your upper chest.;Push up and forward, back against the pad.;Return slowly.|Lifting your back off the pad.
        Pec Deck|Set the seat so your elbows are just below shoulder height.;Bring the arms together and squeeze your chest.;Open slowly until you feel a light stretch.|Letting the weight pull your shoulders back.
        Cable Crossover|Pulleys high, one foot forward, slight lean.;Bring your hands down and together in an arc, elbows slightly bent.;Return slowly until your chest stretches.|Pressing instead of moving in an arc.
        Low Cable Fly|Pulleys low, one foot forward.;Bring your hands up and together in front of your chest.;Lower slowly along the same arc.|Swinging with the body.
        Smith Machine Bench Press|Place the bench so the bar meets the middle of your chest.;Unhook, lower with control and touch lightly.;Push up and hook the bar when you finish.|Forgetting to set the safety stops.
        Chest Dip|Hold the bars with straight arms and lean your chest forward.;Lower until your upper arms are about level with the floor.;Push up without losing the lean.|Going too deep and straining the shoulders.
        Dumbbell Pullover|Lie on a bench and hold one dumbbell over your chest with both hands.;Lower it behind your head with slightly bent elbows.;Pull it back over your chest.|Arching the lower back to get further down.
        Close Neutral Press|Lie on a bench and press two dumbbells against each other, palms facing in.;Lower to your chest while you squeeze them together.;Push up without losing the squeeze.|Letting the dumbbells come apart.
        Deadlift|Bar over the middle of your feet, hands just outside your legs.;Flat back, chest up, take the slack out of the bar.;Push the floor away and stand tall with the bar close. Lower the same way.|Rounding the lower back or jerking the bar.
        Rack Pull|Set the bar just below or above your knees.;Flat back, tight stomach, pull your shoulders back.;Drive your hips forward and stand tall.|Leaning back at the top.
        Barbell Row|Hinge forward with a flat back, knees slightly bent.;Pull the bar to your lower ribs, elbows close.;Lower slowly to straight arms.|Standing up more for each rep.
        T-Bar Row|Hinge or lean on the pad, flat back.;Pull the handle to your chest and squeeze your shoulder blades.;Lower slowly to a stretch.|Jerking with the hips.
        Dumbbell Row|One hand and knee on a bench, back flat.;Pull the dumbbell towards your hip.;Lower until your arm is straight.|Turning the body to lift more.
        Chest Supported Row|Lie with your chest on an incline bench.;Pull the dumbbells back, elbows towards your hips.;Squeeze and lower slowly.|Lifting your chest off the bench.
        Seated Cable Row|Sit tall, knees slightly bent.;Pull the handle to your stomach and your shoulders back.;Let your arms stretch out without rounding your back.|Rocking back and forth.
        Machine Row|Set the pad so you can just reach the handles.;Pull your elbows back and squeeze your shoulder blades.;Return slowly to straight arms.|Leaving the pad to use the body.
        Lat Pulldown|Grip a little wider than your shoulders, thighs under the pad.;Lean slightly back and pull the bar to your upper chest.;Let it up slowly until your arms are straight.|Pulling behind the neck or swinging.
        Close Grip Lat Pulldown|Hold the narrow handle, thighs under the pad.;Pull to your upper chest with elbows close to your body.;Return slowly to a full stretch.|Leaning far back.
        Straight Arm Pulldown|Stand facing the cable, slight lean, arms almost straight.;Push the bar down in an arc to your thighs.;Return slowly to eye height.|Bending the elbows, so the triceps take over.
        Pull-Up|Hang from the bar, palms away from you, a little wider than your shoulders.;Pull your shoulders down and your chest towards the bar.;Lower slowly to straight arms.|Kicking and swinging, or half reps.
        Chin-Up|Hang from the bar, palms towards you, shoulder width.;Pull until your chin is over the bar.;Lower slowly to straight arms.|Shoulders up by the ears.
        Assisted Pull-Up|Set the help. More weight makes it easier.;Knees on the pad, pull your chest towards the bar.;Lower slowly to straight arms.|Dropping fast on the way down.
        Inverted Row|Hang under a bar at hip height, body straight, heels on the floor.;Pull your chest to the bar.;Lower slowly to straight arms.|Hips sagging.
        Back Extension|Set the pad just below your hips.;Lower your upper body with a flat back.;Lift until your body is straight, not further.|Bending backwards at the top.
        Good Morning|Bar on your upper back, feet hip width, knees slightly bent.;Push your hips back and lean forward with a flat back.;Drive your hips forward and stand up. Start very light.|Rounding the back.
        Barbell Shrug|Stand tall with the bar in front of your thighs.;Lift your shoulders straight up towards your ears.;Hold a second and lower slowly.|Rolling the shoulders.
        Dumbbell Shrug|Stand tall with a dumbbell in each hand.;Lift your shoulders straight up.;Hold a second and lower slowly.|Bending the elbows to help.
        Trap Bar Deadlift|Stand in the middle of the bar, hands on the handles.;Hips down, chest up, flat back.;Push the floor away and stand tall, then lower with control.|Rounding the back when it gets heavy.
        Overhead Press|Bar at your collarbone, hands just outside your shoulders, squeeze your glutes.;Press straight up and move your head through when the bar has passed.;Lower with control to your collarbone.|Leaning back and arching the lower back.
        Push Press|Bar on your shoulders, feet hip width.;Dip a little in your knees and drive up fast.;Finish by pressing to straight arms, then lower with soft knees.|Dipping forward instead of straight down.
        Dumbbell Shoulder Press|Sit with back support, dumbbells at ear height.;Press up until your arms are almost straight.;Lower slowly to your ears.|Arching away from the bench.
        Arnold Press|Start with the dumbbells in front of your chin, palms towards you.;Open your elbows and turn your palms out as you press up.;Reverse the same way down.|Rushing the turn.
        Shoulder Press Machine|Set the seat so the handles are at shoulder height.;Press up with your back on the pad.;Lower slowly until your hands are by your ears.|Shrugging the shoulders.
        Smith Machine Shoulder Press|Place the bench so the bar passes just in front of your face.;Unhook and lower to chin height.;Press up until your arms are almost straight.|Pressing behind the neck.
        Lateral Raise|Stand with the dumbbells by your sides, elbows slightly bent.;Lift out to the sides until shoulder height.;Lower slowly.|Swinging, or lifting with the hands higher than the elbows.
        Cable Lateral Raise|Stand sideways to a low pulley and hold the handle with the far hand.;Lift out to shoulder height.;Lower slowly against the pull.|Leaning to get the weight up.
        Lateral Raise Machine|Set the seat so the pads rest on your upper arms by the elbows.;Lift your elbows out to shoulder height.;Lower slowly.|Shrugging the shoulders.
        Front Raise|Stand with the dumbbells in front of your thighs.;Lift straight forward to shoulder height.;Lower slowly.|Leaning back to swing them up.
        Rear Delt Fly|Hinge forward with a flat back, arms hanging.;Lift out to the sides with slightly bent elbows.;Squeeze and lower slowly.|Too heavy, so the back does the work.
        Reverse Pec Deck|Sit facing the pad, handles at shoulder height.;Pull your arms back in an arc.;Return slowly without letting the weights touch.|Bending the elbows and rowing.
        Face Pull|Rope at face height, step back with straight arms.;Pull towards your face and spread the rope, elbows high.;Return slowly.|Too heavy, so you lean back.
        Upright Row|Hold the bar a bit wider than your shoulders.;Pull it up along your body until your elbows are at shoulder height.;Lower slowly.|A narrow grip or pulling higher, which pinches the shoulders.
        Landmine Press|One end of the bar in a corner or landmine, the other in your hand at your shoulder.;Press up and forward with a tight stomach.;Lower slowly to your shoulder.|Twisting the body.
        Cable External Rotation|Pulley at elbow height, elbow tucked to your side and bent 90 degrees.;Turn your forearm out away from your stomach.;Return slowly. Keep it light.|The elbow leaving your side.
        Barbell Curl|Stand tall, hands shoulder width, palms forward.;Curl the bar up with your elbows still by your sides.;Lower slowly to straight arms.|Swinging with the back.
        EZ Bar Curl|Hold the angled parts of the bar, elbows by your sides.;Curl up to your chest.;Lower slowly to straight arms.|Elbows drifting forward.
        Dumbbell Curl|Stand tall with the dumbbells by your sides.;Curl up while you turn your palms towards your shoulders.;Lower slowly to straight arms.|Swinging, or stopping halfway down.
        Hammer Curl|Hold the dumbbells with your palms facing each other.;Curl up without turning your hands.;Lower slowly.|Elbows moving forward.
        Incline Dumbbell Curl|Lean back on a bench at about 60 degrees, arms hanging.;Curl up with your upper arms still.;Lower slowly to a full stretch.|Shoulders rolling forward.
        Concentration Curl|Sit with your elbow against the inside of your thigh.;Curl the dumbbell towards your shoulder.;Lower slowly to a straight arm.|Moving the upper arm.
        Preacher Curl|Upper arms flat on the pad, armpits at the top.;Curl up until your forearms are almost upright.;Lower slowly, and stop just before straight.|Dropping into a straight arm with a heavy bar.
        Preacher Curl Machine|Set the seat so your upper arms lie flat on the pad.;Curl up and squeeze.;Lower slowly to almost straight arms.|Lifting your elbows off the pad.
        Cable Curl|Stand facing a low pulley, elbows by your sides.;Curl the bar to your chest.;Lower slowly against the pull.|Leaning back.
        Rope Hammer Curl|Hold the rope from a low pulley, palms facing each other.;Curl up towards your shoulders.;Lower slowly.|Elbows moving forward.
        Bayesian Curl|Stand with your back to a low pulley, arm behind your body.;Curl forward and up with the elbow still.;Lower slowly until your arm is stretched back.|Letting the elbow swing forward.
        Spider Curl|Lie with your chest on an incline bench, arms hanging straight down.;Curl up without moving your upper arms.;Lower slowly.|Swinging the arms.
        Zottman Curl|Curl up with your palms up.;Turn your palms down at the top.;Lower slowly with palms down, then turn back.|Rushing the way down.
        Triceps Pushdown|Stand close to the cable, elbows by your sides.;Push the bar down until your arms are straight.;Let it up slowly to about 90 degrees.|Elbows moving, or leaning over the bar.
        Rope Pushdown|Hold the rope with your elbows by your sides.;Push down and spread the rope at the bottom.;Return slowly.|Using the shoulders to push.
        Overhead Triceps Extension|Hold one dumbbell overhead with both hands.;Lower it behind your head with your elbows pointing up.;Straighten your arms.|Elbows flaring, or arching the back.
        Cable Overhead Triceps Extension|Face away from the cable with the rope behind your head.;Stretch your arms forward and up.;Bend slowly until you feel a stretch.|Moving the upper arms.
        Skull Crusher|Lie on a bench with the bar over your chest.;Bend only your elbows and lower the bar to your forehead or just behind.;Straighten your arms.|Elbows flaring out.
        Close Grip Bench Press|Hands about shoulder width on the bar, not closer.;Lower to your lower chest with elbows close to your body.;Push up until your arms are straight.|A grip so narrow that the wrists bend.
        Triceps Dip|Hold the bars with straight arms, body upright.;Bend your elbows straight back to about 90 degrees.;Push up until your arms are straight.|Leaning forward or going too deep.
        Dip Machine|Sit with your back on the pad, elbows bent beside you.;Push the handles down until your arms are straight.;Return slowly to about 90 degrees.|Shoulders up by the ears.
        Triceps Extension Machine|Set the seat so your elbows line up with the joint of the machine.;Push until your arms are straight.;Return slowly.|Elbows lifting off the pad.
        Triceps Kickback|Hinge forward, upper arm level with the floor.;Straighten your arm back.;Hold a second and bend slowly.|Swinging the upper arm.
        Wrist Curl|Forearms on your thighs or a bench, palms up, wrists over the edge.;Let the bar roll down towards your fingers.;Curl it up with your wrists.|Lifting the forearms.
        Reverse Wrist Curl|Forearms supported, palms down, wrists over the edge.;Lower the bar with your wrists.;Lift the back of your hands up. Use a light bar.|Too heavy, so the arms help.
        Reverse Curl|Hold the bar with palms down, shoulder width.;Curl up with elbows by your sides and straight wrists.;Lower slowly.|Bending the wrists.
        Farmer's Walk|Pick up two heavy weights with a flat back.;Stand tall, shoulders back, and walk with short, steady steps.;Put them down with bent knees.|Leaning to one side or rounding the back.
        Dead Hang|Hold a bar with straight arms, shoulder width.;Hang with your shoulders lightly pulled down.;Breathe calmly. Step down rather than drop.|Hanging on with sore shoulders.
        Plate Pinch|Pinch one or two plates between thumb and fingers.;Stand tall and hold them by your side.;Put them down before you lose the grip.|Toes under the plates.
        Squat|Bar on your upper back, feet shoulder width, toes a little out.;Breathe in, tighten your stomach and sit down between your hips.;Go as deep as your back stays flat, then push up through the whole foot.|Knees falling in, heels lifting or rounding the lower back.
        Front Squat|Bar on the front of your shoulders, elbows high.;Sit straight down with your chest up.;Push up and keep your elbows high.|Elbows dropping, so the bar rolls forward.
        Leg Press|Feet shoulder width in the middle of the plate, back and hips on the pad.;Lower until your knees are about 90 degrees.;Push up without locking your knees.|Going so deep that your hips roll off the pad.
        Hack Squat|Back and shoulders on the pads, feet shoulder width.;Lower with control as deep as your heels stay down.;Push up without locking your knees.|Knees falling in.
        Pendulum Squat|Back flat on the pad, feet a bit forward on the plate.;Sink slowly as deep as you control.;Push up through the whole foot.|Bouncing at the bottom.
        Belt Squat|Belt around your hips, feet shoulder width.;Sit down with your chest up.;Push up through the whole foot.|Leaning on the handles.
        Smith Machine Squat|Bar on your upper back, feet slightly in front of you.;Unhook and sit straight down.;Push up, and hook the bar when you finish.|Forgetting to set the safety stops.
        Leg Extension|Set the back so your knees line up with the joint of the machine.;Straighten your legs and squeeze for a second.;Lower slowly.|Kicking the weight up.
        Goblet Squat|Hold one dumbbell against your chest, elbows down.;Sit down between your knees with your chest up.;Push up through the whole foot.|The dumbbell pulling you forward.
        Bulgarian Split Squat|Back foot on a bench, front foot a long step ahead.;Lower straight down until the back knee is near the floor.;Push up through the front heel.|Standing too close to the bench.
        Dumbbell Lunge|Stand tall with a dumbbell in each hand.;Step forward and lower until the back knee is just above the floor.;Push back to standing and switch legs.|Short steps, so the front heel lifts.
        Barbell Lunge|Bar on your upper back, stomach tight.;Step forward and lower with control.;Push back to standing and switch legs.|Losing balance with too much weight.
        Step-Up|Whole foot on a sturdy box at knee height or lower.;Push through that heel and step up.;Lower slowly with the same leg.|Pushing off with the foot on the floor.
        Box Jump|Stand a short step from a sturdy box.;Swing your arms, jump and land softly with bent knees.;Stand tall, then step down.|Jumping down backwards, or a box that is too high.
        Romanian Deadlift|Stand tall with the bar, knees slightly bent.;Push your hips back and slide the bar down your thighs until your hamstrings stretch.;Drive your hips forward to stand up.|Rounding the back or bending the knees more and more.
        Stiff Leg Deadlift|Stand with almost straight legs and a flat back.;Hinge at your hips and lower the bar close to your legs.;Rise by pushing your hips forward.|Going lower than your back stays flat.
        Dumbbell Romanian Deadlift|Dumbbells in front of your thighs, knees slightly bent.;Push your hips back and lower along your legs.;Drive your hips forward to stand up.|The dumbbells drifting away from the legs.
        Lying Leg Curl|Lie with the pad just above your heels, knees just off the edge.;Curl your heels towards your hips.;Lower slowly to almost straight legs.|Hips lifting off the bench.
        Seated Leg Curl|Set the thigh pad firmly and the other pad above your heels.;Pull your heels down and back.;Return slowly.|Letting the weight pull your legs up fast.
        Standing Leg Curl|Stand against the pad with one heel under the roller.;Curl your heel towards your hip.;Lower slowly and switch legs.|Moving the hip to help.
        Nordic Curl|Kneel on something soft with your feet held down.;Lean forward slowly with a straight body and brake with your hamstrings.;Catch yourself with your hands and push back up.|Bending at the hips.
        Glute Ham Raise|Feet locked, knees just behind the pad.;Lower with a straight body until you are level with the floor.;Pull yourself up with your hamstrings.|Bending at the hips or arching.
        Hip Thrust|Upper back on a bench, padded bar over your hips.;Drive through your heels until your hips are level with your knees.;Squeeze with your chin down and lower slowly.|Arching the lower back at the top.
        Hip Thrust Machine|Belt or pad over your hips, feet flat.;Push your hips up until your body is level.;Squeeze a second and lower slowly.|Feet too far out or too close.
        Sumo Deadlift|Wide stance, toes out, hands inside your legs.;Hips down, chest up, knees over your toes.;Push the floor apart and stand tall with the bar close.|Hips shooting up first.
        Cable Kickback|Ankle strap on a low pulley, hold on to the machine.;Push your leg straight back and squeeze.;Return slowly.|Arching the back to get higher.
        Cable Pull Through|Face away from a low pulley with the rope between your legs.;Push your hips back with a flat back.;Drive your hips forward and stand tall.|Pulling with the arms.
        Hip Abduction Machine|Sit tall with the pads on the outside of your knees.;Push your knees apart.;Return slowly without letting the weights touch.|Using speed instead of control.
        Hip Adduction Machine|Sit tall with the pads on the inside of your knees.;Squeeze your knees together.;Open slowly to a comfortable stretch.|Starting wider than you can control.
        Standing Calf Raise|Front of your feet on the edge, shoulders under the pads.;Lower your heels to a stretch.;Rise as high as you can and hold a second.|Bouncing at the bottom.
        Seated Calf Raise|Front of your feet on the edge, pad over your knees.;Lower your heels to a stretch.;Rise as high as you can and hold a second.|Short, quick reps.
        Leg Press Calf Raise|Front of your feet on the lower edge of the plate, knees almost straight.;Let your toes come towards you.;Push away with your toes.|Feet slipping. Leave the safety stops on.
        Dumbbell Calf Raise|Stand with the front of your feet on a step, dumbbells by your sides.;Lower your heels to a stretch.;Rise high and hold a second.|Bending the knees to help.
        Cable Crunch|Kneel in front of a high pulley, rope beside your head.;Curl your elbows towards your thighs by rounding your stomach.;Return slowly.|Sitting back with the hips.
        Ab Crunch Machine|Set the seat so the pads meet your chest or shoulders.;Breathe out and curl forward.;Return slowly without letting the weights touch.|Pulling with the arms.
        Hanging Leg Raise|Hang from a bar with your shoulders lightly pulled down.;Lift your knees or straight legs and curl your hips up.;Lower slowly without swinging.|Swinging for speed.
        Ab Wheel Rollout|Kneel with the wheel under your shoulders, stomach tight.;Roll forward only as far as your back stays flat.;Pull back with your stomach.|The lower back sagging.
        Pallof Press|Stand sideways to a cable at chest height, hands at your chest.;Press straight out and resist the turn.;Hold two seconds and come back.|Letting the cable turn your body.
        Wood Chop|Stand sideways to a high pulley, hold with both hands.;Pull down across your body to the opposite knee and turn with your hips.;Return slowly.|Only pulling with the arms.
        Side Bend|Stand tall with one dumbbell by your side.;Bend slowly towards it.;Pull yourself up with the other side of your stomach.|Leaning forward or back.
        Power Clean|Start like a deadlift with a flat back.;Pull fast past your knees, stretch your hips and shrug.;Drop under and catch the bar on your shoulders, elbows high. Learn it with a coach.|Pulling early with the arms.
        Clean and Jerk|Clean the bar to your shoulders and stand up.;Dip a little and drive the bar up.;Catch it on straight arms, then bring your feet together. Learn it with a coach.|Pressing out the last bit with bent arms.
        Snatch|Wide grip, flat back, bar close.;Pull fast and stretch your hips fully.;Drop under and catch the bar on straight arms overhead. Learn it with a coach.|Letting the bar swing out in front.
        Thruster|Bar on your shoulders, elbows high.;Squat down with your chest up.;Drive up and press overhead in one movement.|Pressing before the legs are straight.
        Kettlebell Swing|Kettlebell a step ahead, flat back, hike it back between your legs.;Snap your hips forward so it floats to chest height.;Let it fall and push your hips back again.|Squatting and lifting with the arms.
        Kettlebell Clean and Press|Swing the kettlebell and guide it up to rest on your forearm.;Tighten your stomach and press overhead.;Lower to your shoulder, then down between your legs.|The kettlebell slamming on the wrist.
        Kettlebell Snatch|Swing the kettlebell with one arm, close to your body.;Pull your elbow high, then punch your hand up through.;Lock out overhead and lower with control.|Letting it flip over and hit the forearm.
        Turkish Get-Up|Lie down with the weight over your shoulder, that knee bent.;Roll to your elbow, your hand, then sweep the leg back to kneeling.;Stand up with your eyes on the weight, then go back the same way.|Bending the arm that holds the weight.
        Muscle-Up|Hang from the bar and start a small, controlled swing.;Pull fast towards your stomach and lean over the bar.;Push up to straight arms.|Trying before you own pull-ups and dips.
        Medicine Ball Slam|Lift the ball overhead and stretch out.;Slam it down in front of you with your stomach and back.;Squat to pick it up with a flat back.|Bending over with a round back.
        Sled Push|Hands on the poles, body leaning forward, straight back.;Drive with short, strong steps.;Push through the front of your feet.|Hips too high.
        Battle Ropes|Stand with bent knees, an end in each hand.;Make fast waves from your shoulders and arms.;Keep your stomach tight and breathe.|Standing up straight.
        Treadmill|Start slowly and clip on the safety cord.;Run tall with short, light steps.;Slow down for a couple of minutes before you stop.|Holding on to the rails.
        Walking|Walk tall and look ahead.;Swing your arms and roll from heel to toe.;Go fast enough to get warm, but still able to talk.|Looking down at a phone.
        Stationary Bike|Set the seat so your knee is slightly bent at the bottom.;Pedal with an even rhythm.;Relax your shoulders and keep your back long.|A seat that is too low.
        Rowing Machine|Push with your legs first.;Lean slightly back, then pull the handle to your lower ribs.;Arms forward first, then body, then legs.|Pulling with the arms first, or a round back.
        Elliptical|Stand tall with your whole foot on the pedal.;Push and pull with arms and legs together.;Keep an even rhythm.|Hanging on the handles.
        Stair Climber|Stand tall and step with the whole foot.;Push through your heels.;Touch the rails only for balance.|Leaning on the rails.
        Assault Bike|Set the seat so your knee is slightly bent at the bottom.;Push and pull with your arms while you pedal.;Build up speed gradually.|Starting at full speed.
        Ski Erg|Stand tall with your arms up.;Pull down with your stomach and arms and bend your hips and knees.;Rise and let your arms swing up again.|Only using the arms.
        Jump Rope|Elbows by your sides, turn the rope with your wrists.;Make small jumps on the front of your feet.;Land softly with bent knees.|Jumping too high.
        Swimming|Stretch out long in the water and look down.;Breathe out under water and in when you turn your head.;Find a pace you can keep.|Lifting the head high to breathe.
    """

    val all: Map<String, HowTo> = source.trimIndent().lines().filter { it.isNotBlank() }.associate { line ->
        val p = line.trim().split("|")
        Catalog.slug(p[0]) to HowTo(p[1].split(";"), p[2], p.getOrElse(3) { "" }, p.getOrElse(4) { "" })
    }
}
