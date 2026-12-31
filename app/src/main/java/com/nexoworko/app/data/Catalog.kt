package com.nexoworko.app.data

enum class Muscle(val label: String, val group: String) {
    CHEST("Chest", "Push"),
    BACK("Back", "Pull"),
    SHOULDERS("Shoulders", "Push"),
    BICEPS("Biceps", "Pull"),
    TRICEPS("Triceps", "Push"),
    FOREARMS("Forearms", "Pull"),
    QUADS("Quads", "Legs"),
    HAMSTRINGS("Hamstrings", "Legs"),
    GLUTES("Glutes", "Legs"),
    CALVES("Calves", "Legs"),
    CORE("Core", "Core"),
    FULL_BODY("Full body", "Full body"),
    CARDIO("Cardio", "Cardio"),
}

enum class Equipment(val label: String) {
    BARBELL("Barbell"),
    DUMBBELL("Dumbbell"),
    MACHINE("Machine"),
    CABLE("Cable"),
    BODYWEIGHT("Bodyweight"),
    KETTLEBELL("Kettlebell"),
    CARDIO("Cardio"),
}

/** How a set of this exercise is measured. */
enum class Kind { WEIGHT, BODYWEIGHT, TIMED, CARDIO }

data class Exercise(
    val id: String,
    val name: String,
    val muscle: Muscle,
    val equipment: Equipment,
    val kind: Kind,
    val aliases: List<String> = emptyList(),
    /** Dumbbell weights are logged per hand, so volume counts both unless a single dumbbell is used. */
    val loadFactor: Int = 1,
    val custom: Boolean = false,
)

object Catalog {

    fun slug(name: String) = name.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-')

    fun custom(id: String, name: String, muscle: Muscle, equipment: Equipment) =
        Exercise(id, name, muscle, equipment, kindFor(equipment), loadFactor = factorFor(equipment), custom = true)

    private fun kindFor(e: Equipment) = when (e) {
        Equipment.BODYWEIGHT -> Kind.BODYWEIGHT
        Equipment.CARDIO -> Kind.CARDIO
        else -> Kind.WEIGHT
    }

    private fun factorFor(e: Equipment) = if (e == Equipment.DUMBBELL) 2 else 1

    /*
     * One exercise per line: name | equipment | spoken aliases | flags
     * Flags: "timed" = measured in seconds, "single" = one dumbbell in total.
     * The id is derived from the name, so renaming a line orphans its history.
     */
    private val source: Map<Muscle, String> = mapOf(
        Muscle.CHEST to """
            Bench Press|BARBELL|bench;flat bench;barbell bench press;barbell bench;flat bench press;chest press barbell
            Incline Bench Press|BARBELL|incline bench;incline barbell bench press;incline barbell press;incline press
            Decline Bench Press|BARBELL|decline bench;decline press
            Dumbbell Bench Press|DUMBBELL|dumbbell bench;dumbbell press;flat dumbbell press;dumbbell chest press
            Incline Dumbbell Press|DUMBBELL|incline dumbbell bench;incline dumbbell bench press;dumbbell incline press
            Decline Dumbbell Press|DUMBBELL|decline dumbbell bench press
            Dumbbell Fly|DUMBBELL|dumbbell flies;dumbbell flyes;chest fly;chest flies;chest flyes
            Incline Dumbbell Fly|DUMBBELL|incline fly;incline flies
            Chest Press Machine|MACHINE|chest press;machine chest press;machine press;seated chest press
            Incline Chest Press Machine|MACHINE|incline machine press;incline chest press
            Pec Deck|MACHINE|pec fly;pec deck fly;machine fly;peck deck;butterfly;pec dec
            Cable Crossover|CABLE|cable fly;cable flies;cable cross over;cable chest fly
            Low Cable Fly|CABLE|low to high cable fly;low cable crossover
            Smith Machine Bench Press|MACHINE|smith bench;smith bench press
            Push-Up|BODYWEIGHT|pushup;press up
            Incline Push-Up|BODYWEIGHT|incline pushup
            Knee Push-Up|BODYWEIGHT|knee pushup;kneeling push up
            Wall Push-Up|BODYWEIGHT|wall pushup
            Chest Dip|BODYWEIGHT|weighted dip;dip
            Dumbbell Pullover|DUMBBELL|pullover;pull over|single
            Close Neutral Press|DUMBBELL|squeeze press;hex press
        """,
        Muscle.BACK to """
            Deadlift|BARBELL|dead lift;conventional deadlift;barbell deadlift
            Rack Pull|BARBELL|block pull
            Barbell Row|BARBELL|bent over row;bent over barbell row;barbell rows;pendlay row
            T-Bar Row|MACHINE|t bar;tbar row;tee bar row
            Dumbbell Row|DUMBBELL|one arm row;single arm row;one arm dumbbell row;single arm dumbbell row
            Chest Supported Row|DUMBBELL|chest supported dumbbell row;incline dumbbell row;seal row
            Seated Cable Row|CABLE|cable row;seated row;low row
            Machine Row|MACHINE|row machine;hammer strength row;seated row machine
            Lat Pulldown|CABLE|lat pull down;pulldown;pull down;lats pulldown;wide grip pulldown;let pulldown;lat pull
            Close Grip Lat Pulldown|CABLE|close grip pulldown;close grip pull down;v bar pulldown
            Straight Arm Pulldown|CABLE|straight arm pull down;lat pushdown;cable pullover
            Pull-Up|BODYWEIGHT|pullup;weighted pull up;wide grip pull up
            Chin-Up|BODYWEIGHT|chinup;weighted chin up
            Assisted Pull-Up|MACHINE|assisted pullup;pull up machine
            Inverted Row|BODYWEIGHT|body row;australian pull up
            Back Extension|BODYWEIGHT|hyperextension;hyper extension;lower back extension;roman chair
            Superman|BODYWEIGHT|supermans;superman hold
            Bird Dog|BODYWEIGHT|bird dogs
            Cat Cow|BODYWEIGHT|cat camel;cat stretch
            Good Morning|BARBELL|goodmorning
            Barbell Shrug|BARBELL|shrug;trap shrug
            Dumbbell Shrug|DUMBBELL|
            Trap Bar Deadlift|BARBELL|hex bar deadlift;trap bar
        """,
        Muscle.SHOULDERS to """
            Overhead Press|BARBELL|ohp;military press;shoulder press barbell;barbell shoulder press;standing press;strict press
            Push Press|BARBELL|
            Dumbbell Shoulder Press|DUMBBELL|shoulder press;seated dumbbell press;dumbbell overhead press;seated shoulder press
            Arnold Press|DUMBBELL|arnolds
            Shoulder Press Machine|MACHINE|machine shoulder press;overhead press machine
            Smith Machine Shoulder Press|MACHINE|smith shoulder press;smith overhead press
            Lateral Raise|DUMBBELL|side raise;side lateral raise;dumbbell lateral raise;lat raise;lateral race
            Cable Lateral Raise|CABLE|cable side raise
            Lateral Raise Machine|MACHINE|machine lateral raise
            Front Raise|DUMBBELL|dumbbell front raise;front delt raise
            Rear Delt Fly|DUMBBELL|reverse fly;rear delt;rear delt flies;bent over fly;rear delt raise
            Reverse Pec Deck|MACHINE|rear delt machine;reverse pec fly;reverse machine fly
            Face Pull|CABLE|facepull;face pulls
            Upright Row|BARBELL|upright barbell row
            Handstand Push-Up|BODYWEIGHT|handstand pushup
            Pike Push-Up|BODYWEIGHT|pike pushup
            Landmine Press|BARBELL|
            Cable External Rotation|CABLE|external rotation;rotator cuff
        """,
        Muscle.BICEPS to """
            Barbell Curl|BARBELL|standing barbell curl;straight bar curl
            EZ Bar Curl|BARBELL|easy bar curl;ez curl;easy curl
            Dumbbell Curl|DUMBBELL|bicep curl;biceps curl;curl;arm curl
            Hammer Curl|DUMBBELL|dumbbell hammer curl;hammers
            Incline Dumbbell Curl|DUMBBELL|incline curl
            Concentration Curl|DUMBBELL||single
            Preacher Curl|BARBELL|preacher
            Preacher Curl Machine|MACHINE|machine preacher curl;bicep curl machine;machine curl;biceps curl machine
            Cable Curl|CABLE|cable bicep curl;cable biceps curl
            Rope Hammer Curl|CABLE|cable hammer curl;rope curl
            Bayesian Curl|CABLE|bayesian cable curl
            Spider Curl|DUMBBELL|
            Zottman Curl|DUMBBELL|
        """,
        Muscle.TRICEPS to """
            Triceps Pushdown|CABLE|tricep pushdown;tricep push down;triceps push down;pushdown;cable pushdown;press down
            Rope Pushdown|CABLE|rope push down;tricep rope;triceps rope;tricep rope pushdown;triceps rope pushdown
            Overhead Triceps Extension|DUMBBELL|overhead tricep extension;overhead extension;french press;dumbbell tricep extension|single
            Cable Overhead Triceps Extension|CABLE|cable overhead extension;overhead cable extension;overhead rope extension
            Skull Crusher|BARBELL|skullcrusher;lying tricep extension;lying triceps extension;skull crushers
            Close Grip Bench Press|BARBELL|close grip bench;narrow bench press
            Triceps Dip|BODYWEIGHT|tricep dip;parallel bar dip
            Bench Dip|BODYWEIGHT|
            Dip Machine|MACHINE|assisted dip;seated dip machine;machine dip
            Triceps Extension Machine|MACHINE|tricep extension machine;tricep machine;triceps machine;tricep extension;triceps extension
            Triceps Kickback|DUMBBELL|tricep kickback;kickback
            Diamond Push-Up|BODYWEIGHT|diamond pushup
        """,
        Muscle.FOREARMS to """
            Wrist Curl|BARBELL|barbell wrist curl;forearm curl
            Reverse Wrist Curl|BARBELL|
            Reverse Curl|BARBELL|reverse barbell curl
            Farmer's Walk|DUMBBELL|farmers walk;farmer walk;farmers carry;farmer carry|timed
            Dead Hang|BODYWEIGHT|bar hang;hang|timed
            Plate Pinch|BARBELL|pinch grip|timed
        """,
        Muscle.QUADS to """
            Squat|BARBELL|back squat;barbell squat;barbell back squat;squad;squads
            Front Squat|BARBELL|barbell front squat
            Leg Press|MACHINE|45 degree leg press;seated leg press;lay press
            Hack Squat|MACHINE|hack squat machine
            Pendulum Squat|MACHINE|
            Belt Squat|MACHINE|
            Smith Machine Squat|MACHINE|smith squat
            Leg Extension|MACHINE|quad extension;leg extensions;leg extension machine;knee extension
            Goblet Squat|DUMBBELL|dumbbell squat|single
            Bulgarian Split Squat|DUMBBELL|bulgarian;bulgarians;split squat;bulgarian squat
            Dumbbell Lunge|DUMBBELL|lunge;walking lunge;reverse lunge
            Barbell Lunge|BARBELL|
            Step-Up|DUMBBELL|step up;dumbbell step up
            Sissy Squat|BODYWEIGHT|
            Bodyweight Squat|BODYWEIGHT|air squat
            Chair Squat|BODYWEIGHT|sit to stand;box squat
            Jump Squat|BODYWEIGHT|squat jump;jumping squat
            Bodyweight Lunge|BODYWEIGHT|bodyweight lunges
            Bodyweight Reverse Lunge|BODYWEIGHT|bodyweight reverse lunges
            Side Lunge|BODYWEIGHT|lateral lunge
            Pistol Squat|BODYWEIGHT|one leg squat;single leg squat
            Wall Sit|BODYWEIGHT||timed
            Box Jump|BODYWEIGHT|
        """,
        Muscle.HAMSTRINGS to """
            Romanian Deadlift|BARBELL|rdl;romanian dead lift;barbell rdl;romanian
            Stiff Leg Deadlift|BARBELL|stiff legged deadlift;straight leg deadlift
            Dumbbell Romanian Deadlift|DUMBBELL|dumbbell rdl;dumbbell deadlift
            Lying Leg Curl|MACHINE|leg curl;hamstring curl;prone leg curl
            Seated Leg Curl|MACHINE|seated hamstring curl
            Standing Leg Curl|MACHINE|
            Nordic Curl|BODYWEIGHT|nordic hamstring curl;nordics
            Sliding Leg Curl|BODYWEIGHT|towel leg curl;slider leg curl
            Glute Ham Raise|BODYWEIGHT|ghr
        """,
        Muscle.GLUTES to """
            Hip Thrust|BARBELL|barbell hip thrust;hip trust
            Hip Thrust Machine|MACHINE|machine hip thrust;glute drive
            Glute Bridge|BODYWEIGHT|bridge
            Single Leg Glute Bridge|BODYWEIGHT|single leg bridge;one leg bridge;one leg glute bridge
            Donkey Kick|BODYWEIGHT|donkey kicks
            Sumo Deadlift|BARBELL|sumo;sumo dead lift
            Cable Kickback|CABLE|glute kickback;cable glute kickback
            Cable Pull Through|CABLE|pull through
            Hip Abduction Machine|MACHINE|hip abduction;abductor;abductor machine;abduction
            Hip Adduction Machine|MACHINE|hip adduction;adductor;adductor machine;adduction
        """,
        Muscle.CALVES to """
            Standing Calf Raise|MACHINE|calf raise;calf raises;calves;calf raise machine
            Seated Calf Raise|MACHINE|seated calf;seated calves
            Leg Press Calf Raise|MACHINE|calf press;leg press calves
            Dumbbell Calf Raise|DUMBBELL|
            Bodyweight Calf Raise|BODYWEIGHT|
            Tibialis Raise|BODYWEIGHT|tib raise
        """,
        Muscle.CORE to """
            Plank|BODYWEIGHT|front plank;planks|timed
            Side Plank|BODYWEIGHT||timed
            Hollow Hold|BODYWEIGHT|hollow body hold|timed
            L-Sit|BODYWEIGHT|l sit|timed
            Crunch|BODYWEIGHT|ab crunch;crunches
            Cable Crunch|CABLE|kneeling cable crunch;rope crunch
            Ab Crunch Machine|MACHINE|ab machine;crunch machine;machine crunch
            Sit-Up|BODYWEIGHT|situp;decline sit up
            Hanging Leg Raise|BODYWEIGHT|leg raise;hanging knee raise;knee raise;captains chair
            Lying Leg Raise|BODYWEIGHT|
            Reverse Crunch|BODYWEIGHT|reverse crunches
            Flutter Kicks|BODYWEIGHT|flutter kick|timed
            Shoulder Tap|BODYWEIGHT|shoulder taps;plank shoulder tap;plank tap
            Russian Twist|BODYWEIGHT|russian twists
            Bicycle Crunch|BODYWEIGHT|bicycle crunches
            Mountain Climber|BODYWEIGHT|mountain climbers
            Ab Wheel Rollout|BODYWEIGHT|ab wheel;ab roller;ab rollout;roll out
            Pallof Press|CABLE|
            Wood Chop|CABLE|cable wood chop;woodchopper;wood chopper
            V-Up|BODYWEIGHT|v up
            Dead Bug|BODYWEIGHT|
            Side Bend|DUMBBELL|dumbbell side bend|single
        """,
        Muscle.FULL_BODY to """
            Power Clean|BARBELL|clean;hang clean
            Clean and Jerk|BARBELL|clean and jerk
            Snatch|BARBELL|power snatch
            Thruster|BARBELL|thrusters
            Kettlebell Swing|KETTLEBELL|swing;kettle bell swing
            Kettlebell Clean and Press|KETTLEBELL|kettlebell press;kettle bell clean and press
            Kettlebell Snatch|KETTLEBELL|
            Turkish Get-Up|KETTLEBELL|turkish get up
            Burpee|BODYWEIGHT|burpees
            High Knees|BODYWEIGHT|high knee run|timed
            Jumping Jack|BODYWEIGHT|jumping jacks;star jump;star jumps|timed
            Muscle-Up|BODYWEIGHT|muscle up
            Medicine Ball Slam|BODYWEIGHT|ball slam;slam ball
            Sled Push|MACHINE|prowler push;sled
            Battle Ropes|CARDIO|battle rope
        """,
        Muscle.CARDIO to """
            Treadmill|CARDIO|treadmill run;running;run;ran;jog;jogging;jogged
            Walking|CARDIO|walk;walked;incline walk;treadmill walk
            Stationary Bike|CARDIO|bike;cycling;exercise bike;spinning;spin bike;cycle
            Rowing Machine|CARDIO|rower;rowing;erg;row erg
            Elliptical|CARDIO|cross trainer;elliptical trainer
            Stair Climber|CARDIO|stairmaster;stair master;stairs
            Assault Bike|CARDIO|air bike;echo bike
            Ski Erg|CARDIO|skierg;ski machine
            Jump Rope|CARDIO|skipping;skipping rope;jumping rope
            Swimming|CARDIO|swim
        """,
    )

    val builtIn: List<Exercise> = source.flatMap { (muscle, block) ->
        block.trimIndent().lines().filter { it.isNotBlank() }.map { line ->
            val p = line.trim().split("|")
            val equipment = Equipment.valueOf(p[1])
            val flags = p.getOrElse(3) { "" }
            Exercise(
                id = slug(p[0]),
                name = p[0],
                muscle = muscle,
                equipment = equipment,
                kind = if (flags == "timed") Kind.TIMED else kindFor(equipment),
                aliases = p.getOrElse(2) { "" }.split(";").filter { it.isNotBlank() },
                loadFactor = if (flags == "single") 1 else factorFor(equipment),
            )
        }
    }
}

data class Plan(val id: String, val name: String, val exerciseIds: List<String>, val custom: Boolean = false)

object BuiltInPlans {
    private fun plan(name: String, vararg exercises: String) =
        Plan(Catalog.slug(name), name, exercises.map(Catalog::slug))

    val all = listOf(
        plan("At home", "Bodyweight Squat", "Push-Up", "Glute Bridge", "Superman", "Plank", "Dead Bug"),
        plan("Push", "Bench Press", "Incline Dumbbell Press", "Dumbbell Shoulder Press", "Lateral Raise", "Triceps Pushdown", "Overhead Triceps Extension"),
        plan("Pull", "Deadlift", "Lat Pulldown", "Seated Cable Row", "Face Pull", "Barbell Curl", "Hammer Curl"),
        plan("Legs", "Squat", "Romanian Deadlift", "Leg Press", "Leg Extension", "Lying Leg Curl", "Standing Calf Raise"),
        plan("Full body", "Squat", "Bench Press", "Barbell Row", "Overhead Press", "Lying Leg Curl", "Plank"),
    )
}
