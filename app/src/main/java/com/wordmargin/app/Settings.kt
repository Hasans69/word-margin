package com.wordmargin.app

import android.content.Context

const val MODEL_HAIKU = "claude-haiku-5-5"
const val MODEL_SONNET = "claude-sonnet-5-5"

enum class Level(val label: String, val reader: String) {
    BEGINNER(
        "More words",
        "an intermediate learner (knows everyday English; include any word or phrase beyond the ~3,000 most common words)"
    ),
    INTERMEDIATE(
        "Balanced",
        "an upper-intermediate reader of English novels (skip common words; include uncommon, literary, descriptive and idiomatic items)"
    ),
    ADVANCED(
        "Only rare words",
        "an advanced reader (include only rare, archaic, literary, technical or tricky idiomatic items)"
    )
}

data class Settings(
    val apiKey: String,
    val model: String,
    val level: Level,
    val book: String,
    val autoSkip: Boolean,
)

class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("word_margin", Context.MODE_PRIVATE)

    fun load(): Settings = Settings(
        apiKey = sp.getString("api_key", "") ?: "",
        model = sp.getString("model", MODEL_HAIKU) ?: MODEL_HAIKU,
        level = runCatching { Level.valueOf(sp.getString("level", "INTERMEDIATE") ?: "INTERMEDIATE") }
            .getOrDefault(Level.INTERMEDIATE),
        book = sp.getString("book", "") ?: "",
        autoSkip = sp.getBoolean("skip", true),
    )

    fun save(s: Settings) {
        sp.edit()
            .putString("api_key", s.apiKey)
            .putString("model", s.model)
            .putString("level", s.level.name)
            .putString("book", s.book)
            .putBoolean("skip", s.autoSkip)
            .apply()
    }
}
