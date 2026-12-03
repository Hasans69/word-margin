package com.wordmargin.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Dictionary tab state. Lives for the app session; looked-up entries are cached so repeats are free. */
class DictState {
    var query by mutableStateOf("")
    var entry by mutableStateOf<DictEntry?>(null)
    var loading by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)
    val recent = mutableStateListOf<String>()
    val cache = mutableMapOf<String, DictEntry>()

    fun addRecent(word: String) {
        recent.removeAll { it.equals(word, ignoreCase = true) }
        recent.add(0, word)
        while (recent.size > 12) recent.removeAt(recent.size - 1)
    }
}

@Composable
private fun Pill(text: String, onClick: () -> Unit) {
    Text(
        text,
        color = Ink,
        fontSize = 14.sp,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(Color(0xFF2A2930))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp)
    )
}

@Composable
private fun PillRow(words: List<String>, onClick: (String) -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(androidx.compose.foundation.rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        words.forEach { w -> Pill(w) { onClick(w) } }
    }
}

fun DictEntry.asText(): String = buildString {
    append(word)
    if (ipa.isNotBlank()) append("  ").append(ipa)
    append('\n')
    senses.forEachIndexed { i, s ->
        append("${i + 1}. ")
        if (s.pos.isNotBlank()) append("(${s.pos}) ")
        append(s.bn)
        if (s.en.isNotBlank()) append(" — ").append(s.en)
        append('\n')
        if (s.example.isNotBlank()) append("   e.g. ").append(s.example).append('\n')
    }
    if (synonyms.isNotEmpty()) append("Synonyms: ").append(synonyms.joinToString(", ")).append('\n')
    if (antonyms.isNotEmpty()) append("Antonyms: ").append(antonyms.joinToString(", ")).append('\n')
}.trim()

@Composable
fun DictionaryScreen(
    state: DictState,
    saved: Boolean,
    textScale: Float,
    canSpeak: Boolean,
    bubbleOn: Boolean,
    modifier: Modifier,
    onBubble: () -> Unit,
    onSearch: (String) -> Unit,
    onStar: () -> Unit,
    onSpeak: (String) -> Unit,
    onCopy: (String) -> Unit,
) {
    val focus = LocalFocusManager.current
    fun go(q: String) {
        focus.clearFocus()
        onSearch(q)
    }

    Column(modifier.fillMaxWidth()) {
        TopBar("Look up any word or phrase") {}

        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = state.query,
                onValueChange = { state.query = it },
                placeholder = { Text("e.g. comely, or বিষণ্ণ") },
                singleLine = true,
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { go(state.query) }),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = { go(state.query) },
                enabled = state.query.isNotBlank() && !state.loading,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.height(56.dp)
            ) { Text("Look up") }
        }

        if (state.recent.isNotEmpty()) {
            Box(Modifier.padding(start = 16.dp, top = 10.dp)) {
                PillRow(state.recent.toList()) { go(it) }
            }
        }

        ScaledText(textScale) {
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp)
            ) {
                val entry = state.entry
                when {
                    state.loading -> Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = Gold)
                        Spacer(Modifier.width(12.dp))
                        Text("Looking up “${state.query.trim()}”…", color = Muted)
                    }

                    state.error != null -> Text(state.error.orEmpty(), color = Accent)

                    entry != null -> EntryCard(entry, saved, canSpeak, onStar, onSpeak, onCopy) { go(it) }

                    else -> EmptyState(
                        title = "Your pocket dictionary",
                        body = "Type any English word or phrase, or a Bengali word. You get Bengali meanings, " +
                            "definitions, examples, synonyms and pronunciation. Tap ★ to save it."
                    )
                }

                // Use the dictionary inside other apps
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 18.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Card)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Use it in any app", fontFamily = FontFamily.Serif, fontSize = 18.sp, color = Ink)
                    Text(
                        "Long-press a word in Chrome, a reader or any app, then pick “Word Margin” from the menu " +
                            "(look under ⋮ if you don't see it).",
                        color = Muted, fontSize = 14.sp, lineHeight = 20.sp
                    )
                    Row(
                        Modifier.fillMaxWidth().clickable(onClick = onBubble),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("Floating bubble", color = Ink, fontSize = 16.sp)
                            Text(
                                "Copy a word anywhere, then tap the bubble. Drag it to the bottom of the screen to close it.",
                                color = Muted, fontSize = 13.sp, lineHeight = 18.sp
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Switch(checked = bubbleOn, onCheckedChange = { onBubble() })
                    }
                }
            }
        }
    }
}

@Composable
fun EntryCard(
    e: DictEntry,
    saved: Boolean,
    canSpeak: Boolean,
    onStar: () -> Unit,
    onSpeak: (String) -> Unit,
    onCopy: (String) -> Unit,
    onWord: (String) -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Card)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    e.word, fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold,
                    fontSize = 34.sp, lineHeight = 38.sp, color = Ink
                )
                if (e.ipa.isNotBlank()) Text(e.ipa, color = Muted, fontSize = 16.sp)
            }
            if (canSpeak) {
                IconButton(onClick = { onSpeak(e.word) }) {
                    Icon(Icons.Default.PlayArrow, contentDescription = "Listen", tint = Accent)
                }
            }
            IconButton(onClick = onStar) {
                Icon(
                    Icons.Default.Star,
                    contentDescription = if (saved) "Remove from saved" else "Save this word",
                    tint = if (saved) Gold else Muted.copy(alpha = 0.4f)
                )
            }
        }

        if (e.note.isNotBlank()) {
            Text(
                e.note, color = BnInk, fontSize = 14.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF2E2423))
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }

        Box(Modifier.fillMaxWidth().height(1.dp).background(Line))

        e.senses.forEachIndexed { i, s ->
            Row {
                Text(
                    "${i + 1}", fontFamily = FontFamily.Serif, fontSize = 18.sp, color = Accent,
                    modifier = Modifier.width(26.dp)
                )
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    if (s.pos.isNotBlank()) {
                        Text(s.pos, fontFamily = FontFamily.Serif, fontStyle = FontStyle.Italic, fontSize = 13.sp, color = Muted)
                    }
                    if (s.bn.isNotBlank()) Text(s.bn, fontSize = 19.sp, lineHeight = 26.sp, color = BnInk)
                    if (s.en.isNotBlank()) Text(s.en, fontSize = 15.sp, lineHeight = 21.sp, color = Ink)
                    if (s.example.isNotBlank()) {
                        Text(
                            "“${s.example}”", fontFamily = FontFamily.Serif, fontStyle = FontStyle.Italic,
                            fontSize = 14.sp, lineHeight = 20.sp, color = Muted
                        )
                    }
                }
            }
        }

        if (e.synonyms.isNotEmpty()) {
            Text("Synonyms", color = Muted, fontSize = 13.sp)
            PillRow(e.synonyms, onWord)
        }
        if (e.antonyms.isNotEmpty()) {
            Text("Opposites", color = Muted, fontSize = 13.sp)
            PillRow(e.antonyms, onWord)
        }

        TextButton(onClick = { onCopy(e.asText()) }) { Text("Copy entry") }
    }
}
