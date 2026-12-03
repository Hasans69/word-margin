package com.wordmargin.app

import android.content.Context

enum class Provider(
    val label: String,
    val keyLabel: String,
    val keyUrl: String,
    val keySite: String,
    val models: List<Pair<String, String>>,
) {
    CLAUDE(
        "Claude", "Claude API key",
        "https://console.anthropic.com/settings/keys", "console.anthropic.com",
        listOf(
            "claude-haiku-5-5" to "Haiku 5.5: cheapest",
            "claude-sonnet-5-5" to "Sonnet 5.5: better meanings, costs more",
        )
    ),
    OPENAI(
        "ChatGPT", "OpenAI API key",
        "https://platform.openai.com/api-keys", "platform.openai.com",
        listOf(
            "gpt-5.6-luna" to "GPT-5.6 Luna: cheapest",
            "gpt-5.4-mini" to "GPT-5.4 mini",
        )
    ),
    DEEPSEEK(
        "DeepSeek", "DeepSeek API key",
        "https://platform.deepseek.com/api_keys", "platform.deepseek.com",
        listOf(
            "deepseek-flash" to "DeepSeek Flash: very cheap, reads images",
        )
    );

    val defaultModel: String get() = models.first().first
}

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
    val provider: Provider,
    val keys: Map<Provider, String>,
    val models: Map<Provider, String>,
    val level: Level,
    val book: String,
    val autoSkip: Boolean,
    val textScale: Float,
    val compact: Boolean,
) {
    val apiKey: String get() = keys[provider].orEmpty()
    val model: String get() = models[provider]?.takeIf { it.isNotBlank() } ?: provider.defaultModel
}

class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("word_margin", Context.MODE_PRIVATE)

    fun load(): Settings {
        val keys = Provider.entries.associateWith { p ->
            sp.getString("key_${p.name}", null)
                ?: if (p == Provider.CLAUDE) sp.getString("api_key", "").orEmpty() else ""
        }
        val models = Provider.entries.associateWith { p ->
            sp.getString("model_${p.name}", null)
                ?: if (p == Provider.CLAUDE) sp.getString("model", p.defaultModel) ?: p.defaultModel else p.defaultModel
        }
        return Settings(
            provider = runCatching { Provider.valueOf(sp.getString("provider", "CLAUDE") ?: "CLAUDE") }
                .getOrDefault(Provider.CLAUDE),
            keys = keys,
            models = models,
            level = runCatching { Level.valueOf(sp.getString("level", "INTERMEDIATE") ?: "INTERMEDIATE") }
                .getOrDefault(Level.INTERMEDIATE),
            book = sp.getString("book", "") ?: "",
            autoSkip = sp.getBoolean("skip", true),
            textScale = sp.getFloat("text_scale", 0.85f),
            compact = sp.getBoolean("compact", true),
        )
    }

    fun save(s: Settings) {
        val e = sp.edit()
            .putString("provider", s.provider.name)
            .putString("level", s.level.name)
            .putString("book", s.book)
            .putBoolean("skip", s.autoSkip)
            .putFloat("text_scale", s.textScale)
            .putBoolean("compact", s.compact)
        Provider.entries.forEach { p ->
            e.putString("key_${p.name}", s.keys[p].orEmpty())
            e.putString("model_${p.name}", s.models[p] ?: p.defaultModel)
        }
        e.apply()
    }
}
