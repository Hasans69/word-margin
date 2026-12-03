package com.wordmargin.app

import android.speech.tts.TextToSpeech
import android.util.Log
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import java.util.Locale

/** Entries looked up in the pop-up, kept while the app process lives so repeats are free. */
object DictCache {
    val map = HashMap<String, DictEntry>()
}

@Composable
fun PopupDictionary(
    query: MutableState<String>,
    token: Int,
    fromBubble: Boolean,
    onClose: () -> Unit,
    onOpenApp: () -> Unit,
) {
    val context = LocalContext.current
    val settings = remember { Prefs(context).load() }
    val store = remember { SavedStore(context) }
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    val clipboard = LocalClipboardManager.current
    var entry by remember { mutableStateOf<DictEntry?>(null) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    var ttsReady by remember { mutableStateOf(false) }
    val tts = remember { TextToSpeech(context) { status -> ttsReady = status == TextToSpeech.SUCCESS } }
    DisposableEffect(Unit) { onDispose { tts.shutdown() } }

    fun lookup(raw: String) {
        val q = raw.trim()
        if (q.isEmpty()) return
        focus.clearFocus()
        error = null
        if (settings.apiKey.isBlank()) {
            error = "Open Word Margin and add your API key in Settings first."
            return
        }
        DictCache.map[q.lowercase()]?.let {
            entry = it
            return
        }
        loading = true
        scope.launch {
            try {
                val e = AiApi.lookup(settings.provider, settings.apiKey, settings.model, q)
                val fixed = if (e.word.isBlank()) e.copy(word = q) else e
                DictCache.map[q.lowercase()] = fixed
                entry = fixed
            } catch (e: ApiException) {
                error = e.message
            } catch (e: java.io.IOException) {
                error = "No internet, or the request timed out."
            } catch (e: Exception) {
                Log.e("WordMargin", "popup", e)
                error = "Something went wrong: ${e.message}"
            } finally {
                loading = false
            }
        }
    }

    LaunchedEffect(token) {
        if (token > 0) lookup(query.value)
    }

    val swallow = remember { MutableInteractionSource() }
    val scrim = remember { MutableInteractionSource() }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.35f))
            .clickable(interactionSource = scrim, indication = null) { onClose() }
            .imePadding()
    ) {
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .heightIn(max = 600.dp)
                .clip(RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp))
                .background(Ground)
                .clickable(interactionSource = swallow, indication = null) {}
                .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 8.dp)
        ) {
            Box(
                Modifier
                    .align(Alignment.CenterHorizontally)
                    .width(40.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Line)
            )
            Row(
                Modifier.fillMaxWidth().padding(top = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = query.value,
                    onValueChange = { query.value = it },
                    placeholder = { Text(if (fromBubble) "Copy a word, or type one" else "Type a word") },
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { lookup(query.value) }),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = { lookup(query.value) },
                    enabled = query.value.isNotBlank() && !loading,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.height(56.dp)
                ) { Text("Look up") }
            }

            ScaledText(settings.textScale) {
                Column(
                    Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = 12.dp)
                ) {
                    val e = entry
                    when {
                        loading -> Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = Gold)
                            Spacer(Modifier.width(12.dp))
                            Text("Looking up “${query.value.trim()}”…", color = Muted)
                        }

                        error != null -> Text(error.orEmpty(), color = Accent)

                        e != null -> EntryCard(
                            e = e,
                            saved = store.isSaved(e.toWord()),
                            canSpeak = ttsReady,
                            onStar = { store.toggle(e.toWord(), null, "Dictionary") },
                            onSpeak = {
                                if (ttsReady) {
                                    tts.language = Locale.US
                                    tts.speak(it, TextToSpeech.QUEUE_FLUSH, null, "wm")
                                }
                            },
                            onCopy = {
                                clipboard.setText(AnnotatedString(it))
                                Toast.makeText(context, "Copied", Toast.LENGTH_SHORT).show()
                            },
                            onWord = {
                                query.value = it
                                lookup(it)
                            }
                        )

                        else -> Text(
                            if (fromBubble) "Copy a word in any app, then tap the bubble. Or type a word above."
                            else "Type a word above.",
                            color = Muted, fontSize = 15.sp
                        )
                    }
                }
            }

            Row(Modifier.fillMaxWidth()) {
                TextButton(onClick = onOpenApp) { Text("Open Word Margin") }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onClose) { Text("Close") }
            }
        }
    }
}
