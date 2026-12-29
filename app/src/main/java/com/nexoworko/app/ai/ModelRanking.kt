package com.nexoworko.app.ai

/** Picks models from the provider's live list, so renamed and retired models heal themselves. */
object ModelRanking {
    private val notChat = listOf(
        "embedding", "imagen", "veo", "aqa", "tts", "image", "audio", "live", "robotics", "computer-use", "learnlm", "medlm",
        "whisper", "guard", "vision-only", "moderation", "transcribe", "realtime", "dall-e", "sora", "orpheus", "instruct-ft",
    )
    private val version = Regex("gemini-(\\d+(?:\\.\\d+)?)")

    val geminiFallback = listOf(
        "gemini-3.5-flash-lite", "gemini-3.8-flash", "gemini-3.5-flash", "gemini-flash-lite-latest", "gemini-flash-latest",
    )

    fun gemini(ids: List<String>): List<String> = ids
        .map { it.removePrefix("models/") }
        .filter { id -> id.startsWith("gemini-") && notChat.none { it in id } }
        .filter { id -> (version.find(id)?.groupValues?.get(1)?.toDoubleOrNull() ?: 99.0) > 2.5 }
        .sortedByDescending(::geminiScore)

    private fun geminiScore(id: String): Double {
        var s = (version.find(id)?.groupValues?.get(1)?.toDoubleOrNull() ?: 3.4) * 45
        s += when {
            "lite" in id -> 520.0
            "flash" in id -> 470.0
            else -> 190.0
        }
        if ("preview" in id) s -= 30
        if ("exp" in id) s -= 110
        return s
    }

    /** For OpenAI-compatible providers. Small general models are plenty for reading a set. */
    fun openAiStyle(ids: List<String>, freeOnly: Boolean): List<String> = ids
        .filter { id -> notChat.none { it in id.lowercase() } && (!freeOnly || id.endsWith(":free")) }
        .sortedByDescending { raw ->
            val id = raw.lowercase()
            var s = 0
            if ("mini" in id || "flash" in id || "instant" in id) s += 20
            if ("llama-3.3-70b" in id || "llama-4" in id || "gpt-oss" in id) s += 40
            if (id.startsWith("gpt-")) s += 15
            if ("preview" in id || "base" in id || "code" in id || "search" in id) s -= 30
            s
        }
}
