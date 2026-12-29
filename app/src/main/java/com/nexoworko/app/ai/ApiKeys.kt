package com.nexoworko.app.ai

object ApiKeys {
    const val GEMINI_PAGE = "https://aistudio.google.com/apikey"

    /** What Google's keys have looked like so far: "AQ." now, "AIza" before. Only used to find a key inside other text. */
    private val known = Regex("""AQ\.[0-9A-Za-z_\-.]{20,}|AIza[0-9A-Za-z_\-]{30,}""")

    /**
     * The key in copied text, or null. Any single unbroken string will do, whatever it starts with, because
     * Google has changed the format before.
     */
    fun clean(text: String?): String? {
        val t = text?.trim().orEmpty()
        find(t)?.let { return it }
        val value = t.substringAfter("API_KEY=").trim().trim('"', '\'', '`')
        return value.takeIf { it.length in 20..300 && it.none(Char::isWhitespace) && "://" !in it }
    }

    /** Only a key that is certain to be Google's, for picking it up without being asked. */
    fun find(text: String?): String? = known.find(text.orEmpty())?.value?.trimEnd('.')
}
