package com.wordmargin.app

import org.json.JSONArray
import org.json.JSONObject

data class Sense(val pos: String, val bn: String, val en: String, val example: String)

data class DictEntry(
    val word: String,
    val ipa: String,
    val senses: List<Sense>,
    val synonyms: List<String>,
    val antonyms: List<String>,
    val note: String,
) {
    /** Turns the entry into a word card so it can be starred. */
    fun toWord(): Word {
        val first = senses.firstOrNull()
        return Word(
            w = word,
            bn = senses.take(2).joinToString(", ") { it.bn }.ifBlank { first?.en.orEmpty() },
            en = first?.en.orEmpty(),
            ctx = first?.example.orEmpty(),
        )
    }
}

fun dictionaryPrompt(query: String): String = """
You are an English–Bengali dictionary for a Bengali-speaking reader of English novels.
Look up: "${query.replace("\"", "'").take(80)}"
- If it is an English word or phrase, give its dictionary entry. If misspelled, use the closest real word.
- If it is Bengali, give the entry for the best matching English word.
- Give up to 5 senses, most common first. Each has the part of speech in English ("noun", "verb", "adjective", "phrasal verb", "idiom"...),
  a short natural Bengali meaning (1-6 words), a short simple English definition, and one short example sentence (under 15 words) that you write yourself.
- Add up to 6 synonyms and up to 4 antonyms (English), and a one-line usage note in Bengali if useful (formal, old-fashioned, slang...), else "".
Reply with JSON only, no prose:
{"word":"comely","ipa":"/ˈkʌm.li/","senses":[{"pos":"adjective","bn":"সুদর্শন, রূপবান","en":"pleasant to look at; attractive","example":"She was a comely young woman."}],"synonyms":["attractive","handsome"],"antonyms":["plain"],"note":"পুরোনো ধাঁচের শব্দ"}
""".trim()

private fun JSONArray?.strings(): List<String> {
    if (this == null) return emptyList()
    return (0 until length()).mapNotNull { optString(it).trim().ifBlank { null } }
}

fun parseEntry(reply: String): DictEntry {
    val s = reply.replace("```json", "").replace("```", "")
    val a = s.indexOf('{')
    val b = s.lastIndexOf('}')
    if (a < 0 || b <= a) throw ApiException("Couldn't understand the reply. Try again.")
    val o = try {
        JSONObject(s.substring(a, b + 1))
    } catch (e: Exception) {
        throw ApiException("Couldn't understand the reply. Try again.")
    }
    val arr = o.optJSONArray("senses") ?: JSONArray()
    val senses = (0 until arr.length()).mapNotNull { i ->
        val x = arr.optJSONObject(i) ?: return@mapNotNull null
        val bn = x.optString("bn").trim()
        val en = x.optString("en").trim()
        if (bn.isEmpty() && en.isEmpty()) null
        else Sense(x.optString("pos").trim(), bn, en, x.optString("example").trim())
    }
    if (senses.isEmpty()) throw ApiException("No entry found for that word.")
    return DictEntry(
        word = o.optString("word").trim(),
        ipa = o.optString("ipa").trim(),
        senses = senses,
        synonyms = o.optJSONArray("synonyms").strings(),
        antonyms = o.optJSONArray("antonyms").strings(),
        note = o.optString("note").trim(),
    )
}
