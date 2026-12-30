package com.nexoworko.app.data

/**
 * How a set was done. A set can have several, and none makes it a standard set. They are stored as one number,
 * so the bits must never change.
 */
enum class SetType(val bit: Int, val label: String, /** For lists, where there is little room. */ val short: String, /** On the small buttons beside a set. */ val chip: String) {
    FAILURE(1, "To failure", "failure", "F"),
    DROP(2, "Drop Down Set", "drop set", "DDS"),
    MYO(4, "MYO rep", "myo reps", "MYO");

    companion object {
        val ALL = entries.sumOf { it.bit }
        fun of(marks: Int): List<SetType> = entries.filter { marks and it.bit != 0 }
        /** "failure, drop set", or empty for a standard set. */
        fun describe(marks: Int): String = of(marks).joinToString(", ") { it.short }
        /** [marks] with [type] switched on or off. */
        fun with(marks: Int, type: SetType, on: Boolean): Int = if (on) marks or type.bit else marks and type.bit.inv()
    }
}

/** The numbers and how it was done: "80 kg × 8 (failure)". */
fun SetEntry.full(kind: Kind): String = describe(kind) + SetType.describe(marks).let { if (it.isEmpty()) "" else " ($it)" }
