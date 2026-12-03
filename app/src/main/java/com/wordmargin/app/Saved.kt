package com.wordmargin.app

import android.content.Context
import androidx.compose.runtime.mutableStateListOf
import org.json.JSONArray
import org.json.JSONObject

data class SavedWord(
    val w: String,
    val bn: String,
    val en: String,
    val ctx: String,
    val page: Int?,
    val book: String,
    val time: Long,
) {
    fun toWord() = Word(w, bn, en, ctx)
    val meta: String?
        get() = listOfNotNull(book.ifBlank { null }, page?.let { "p. $it" }).joinToString(" · ").ifBlank { null }
}

/** Starred words. These are the only words the app keeps after it closes. */
class SavedStore(context: Context) {
    private val sp = context.getSharedPreferences("word_margin_saved", Context.MODE_PRIVATE)
    val items = mutableStateListOf<SavedWord>()

    init {
        reload()
    }

    /** Reads the saved list again (the pop-up dictionary may have added words). */
    fun reload() {
        items.clear()
        runCatching {
            val a = JSONArray(sp.getString("items", "[]") ?: "[]")
            for (i in 0 until a.length()) {
                val o = a.getJSONObject(i)
                items += SavedWord(
                    w = o.optString("w"),
                    bn = o.optString("bn"),
                    en = o.optString("en"),
                    ctx = o.optString("ctx"),
                    page = if (o.isNull("page")) null else o.optInt("page"),
                    book = o.optString("book"),
                    time = o.optLong("t"),
                )
            }
        }
    }

    private fun persist() {
        val a = JSONArray()
        items.forEach { s ->
            a.put(
                JSONObject()
                    .put("w", s.w).put("bn", s.bn).put("en", s.en).put("ctx", s.ctx)
                    .put("page", s.page ?: JSONObject.NULL)
                    .put("book", s.book).put("t", s.time)
            )
        }
        sp.edit().putString("items", a.toString()).apply()
    }

    fun isSaved(w: Word): Boolean = items.any { it.w.equals(w.w, ignoreCase = true) }

    fun toggle(w: Word, page: Int?, book: String) {
        val i = items.indexOfFirst { it.w.equals(w.w, ignoreCase = true) }
        if (i >= 0) items.removeAt(i)
        else items.add(0, SavedWord(w.w, w.bn, w.en, w.ctx, page, book, System.currentTimeMillis()))
        persist()
    }

    fun remove(s: SavedWord) {
        items.remove(s)
        persist()
    }

    fun restore(s: SavedWord) {
        if (items.none { it.w.equals(s.w, ignoreCase = true) }) {
            val sorted = (items + s).sortedByDescending { it.time }
            items.clear()
            items.addAll(sorted)
            persist()
        }
    }
}
