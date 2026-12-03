package com.wordmargin.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Words found since the app was opened. Nothing is written to storage. */
class Session {
    val pages = mutableStateListOf<PageWords>()
    var busy by mutableIntStateOf(0)
    var error by mutableStateOf<String?>(null)

    val wordCount: Int get() = pages.sumOf { it.words.size }

    fun knownWords(): List<String> =
        pages.flatMap { p -> p.words.map { it.w.lowercase() } }.distinct().takeLast(300)

    fun add(found: List<PageWords>) {
        val list = pages.toMutableList()
        for (p in found) {
            if (p.words.isEmpty()) continue
            val i = if (p.page != null) list.indexOfFirst { it.page == p.page } else -1
            if (i >= 0) {
                val old = list[i]
                val extra = p.words.filter { n -> old.words.none { it.w.equals(n.w, ignoreCase = true) } }
                list[i] = old.copy(words = old.words + extra)
            } else {
                list += p
            }
        }
        val sorted = list.sortedBy { it.page ?: Int.MAX_VALUE }
        pages.clear()
        pages.addAll(sorted)
    }

    fun remove(pageIndex: Int, wordIndex: Int) {
        val p = pages.getOrNull(pageIndex) ?: return
        val words = p.words.toMutableList()
        if (wordIndex !in words.indices) return
        words.removeAt(wordIndex)
        if (words.isEmpty()) pages.removeAt(pageIndex) else pages[pageIndex] = p.copy(words = words)
    }

    fun clear() {
        pages.clear()
        error = null
    }

    fun asText(): String = pages.joinToString("\n\n") { p ->
        (p.page?.let { "Page $it" } ?: "Page ?") + "\n" +
            p.words.joinToString("\n") { "${it.w} — ${it.bn}" }
    }
}
