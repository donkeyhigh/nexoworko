package com.nexoworko.app.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

/** Words the user has chosen, and what they should do: stand for a sentence, or carry out one action. */
@Serializable
@Entity(tableName = "custom_commands")
data class CustomCommand(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** One way of saying it per line. */
    val phrases: String,
    /** What the words really mean, in plain language. Empty when [action] is used. */
    val sentence: String = "",
    /** Name of a [CommandAction], or empty. */
    val action: String = "",
    /** Seconds, an exercise, a plan or a screen, depending on the action. */
    val arg: String = "",
    val enabled: Boolean = true,
    val createdAt: Long = 0,
) {
    val phraseList: List<String> get() = phrases.lines().filter { it.isNotBlank() }
    val kind: CommandAction? get() = CommandAction.entries.firstOrNull { it.name == action }
}

enum class ArgType { NONE, SECONDS, EXERCISE, ANY_EXERCISE, PLAN, SCREEN }

enum class CommandAction(val label: String, val arg: ArgType = ArgType.NONE) {
    REST("Start a rest", ArgType.SECONDS),
    SKIP_REST("Skip the rest"),
    SAME("Log the same set again"),
    UNDO("Undo the last set"),
    EXERCISE("Go to an exercise", ArgType.EXERCISE),
    NEXT("Next exercise in the plan"),
    PLAN("Switch to a plan", ArgType.PLAN),
    LAST("Tell me my last time", ArgType.ANY_EXERCISE),
    BEST("Tell me my record", ArgType.ANY_EXERCISE),
    FASTED("Mark the session as fasted"),
    NOT_FASTED("Mark it as not fasted"),
    START_FAST("Start fasting"),
    STOP_FAST("Stop fasting"),
    END_SUPERSET("End the superset"),
    BUTTONS("Show the buttons"),
    OPEN("Open a screen", ArgType.SCREEN),
    FINISH("Finish the workout"),
}

/** Screens a command can open. */
enum class Target(val label: String) {
    CALENDAR("Calendar"), EXERCISES("Exercises"), PROGRESS("Progress"), INJURIES("Injuries"), SETTINGS("Settings"),
    COMMANDS("My commands"), GUIDE("What can I say?"),
    COACH("AI coach"), WEEK("My week"), BODY("Body goals"), KIT("My equipment"), FASTING("Fasting"), LOG("Training log"), MEASUREMENTS("Measurements"), PLANS("My plans"), RECORDS("Records"), REPORT("Monthly report"),
}
