package com.wordmargin.app

import android.Manifest
import android.content.pm.PackageManager
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.runtime.toMutableStateMap
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.material3.Slider
import kotlin.math.roundToInt
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun Choice(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Text(label)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsDialog(initial: Settings, onSave: (Settings) -> Unit, onDismiss: () -> Unit) {
    var provider by remember { mutableStateOf(initial.provider) }
    val keys = remember { Provider.entries.associateWith { initial.keys[it].orEmpty() }.toList().toMutableStateMap() }
    val models = remember { Provider.entries.associateWith { initial.models[it] ?: it.defaultModel }.toList().toMutableStateMap() }
    var level by remember { mutableStateOf(initial.level) }
    var book by remember { mutableStateOf(initial.book) }
    var skip by remember { mutableStateOf(initial.autoSkip) }
    var scale by remember { mutableStateOf(initial.textScale) }
    var compact by remember { mutableStateOf(initial.compact) }
    var showKey by remember { mutableStateOf(false) }
    val uri = LocalUriHandler.current

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Settings") },
        confirmButton = {
            TextButton(onClick = {
                onSave(
                    Settings(
                        provider = provider,
                        keys = keys.mapValues { it.value.trim() },
                        models = models.mapValues { it.value.trim() },
                        level = level,
                        book = book.trim(),
                        autoSkip = skip,
                        textScale = scale,
                        compact = compact,
                    )
                )
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("AI service", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Provider.entries.forEach { p ->
                        FilterChip(
                            selected = provider == p,
                            onClick = { provider = p; showKey = false },
                            label = { Text(p.label) }
                        )
                    }
                }

                OutlinedTextField(
                    value = keys[provider].orEmpty(),
                    onValueChange = { keys[provider] = it },
                    label = { Text(provider.keyLabel) },
                    singleLine = true,
                    visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingIcon = {
                        TextButton(onClick = { showKey = !showKey }) { Text(if (showKey) "Hide" else "Show") }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    "Stored only on this phone. Each service keeps its own key, so you can switch any time.",
                    color = Muted, fontSize = 13.sp
                )
                TextButton(onClick = { uri.openUri(provider.keyUrl) }) {
                    Text("Get a key at ${provider.keySite}")
                }

                Text("Model", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 4.dp))
                provider.models.forEach { (id, label) ->
                    Choice(label, models[provider] == id) { models[provider] = id }
                }
                OutlinedTextField(
                    value = models[provider].orEmpty(),
                    onValueChange = { models[provider] = it },
                    label = { Text("Model name (edit if the service renames it)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Word list style", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
                Choice("Compact: one line per word, like a notebook", compact) { compact = true }
                Choice("Cards: bigger, with a star on each word", !compact) { compact = false }

                Text(
                    "Word text size: ${(scale * 100).roundToInt()}%",
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.padding(top = 8.dp)
                )
                Slider(
                    value = scale,
                    onValueChange = { scale = (it * 20).roundToInt() / 20f },
                    valueRange = 0.6f..1.4f,
                    steps = 15
                )
                Text(
                    buildAnnotatedString {
                        withStyle(SpanStyle(fontFamily = FontFamily.Serif)) { append("comely") }
                        withStyle(SpanStyle(color = Muted)) { append("  —  ") }
                        append("সুদর্শন")
                    },
                    fontSize = (19 * scale).sp,
                    lineHeight = (27 * scale).sp,
                    color = Ink
                )

                Text("Which words", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
                Level.entries.forEach { l -> Choice(l.label, level == l) { level = l } }

                Row(
                    Modifier.fillMaxWidth().clickable { skip = !skip },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(checked = skip, onCheckedChange = { skip = it })
                    Text("Skip words already found this session")
                }

                OutlinedTextField(
                    value = book,
                    onValueChange = { book = it },
                    label = { Text("Book title (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    )
}

@Composable
fun Flashcards(all: List<Word>, textScale: Float, onClose: () -> Unit) {
    val deck = remember { all.shuffled().toMutableStateList() }
    var shown by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        val baseDensity = LocalDensity.current
        CompositionLocalProvider(
            LocalDensity provides Density(baseDensity.density, baseDensity.fontScale * textScale)
        ) {
        Surface(Modifier.fillMaxSize(), color = Ground) {
            Column(Modifier.fillMaxSize().padding(20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(if (deck.isEmpty()) "" else "${deck.size} left", color = Muted)
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = onClose) { Text("Close") }
                }
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(vertical = 16.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(Card)
                        .clickable(enabled = deck.isNotEmpty()) { shown = true }
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (deck.isEmpty()) {
                        Text("All done", fontFamily = FontFamily.Serif, fontSize = 36.sp, color = Ink)
                    } else {
                        val w = deck[0]
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Text(w.w, fontFamily = FontFamily.Serif, fontSize = 40.sp, lineHeight = 44.sp, color = Ink, textAlign = TextAlign.Center)
                            if (w.ctx.isNotBlank()) {
                                Text("“${w.ctx}”", fontFamily = FontFamily.Serif, fontStyle = FontStyle.Italic, color = Muted, textAlign = TextAlign.Center)
                            }
                            if (shown) {
                                Text(w.bn, fontSize = 28.sp, lineHeight = 36.sp, color = Accent, textAlign = TextAlign.Center)
                                if (w.en.isNotBlank()) Text(w.en, color = Muted, textAlign = TextAlign.Center)
                            } else {
                                Text("Tap to show meaning", color = Muted)
                            }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(
                        onClick = {
                            if (deck.isNotEmpty()) deck.add(deck.removeAt(0))
                            shown = false
                        },
                        modifier = Modifier.weight(1f).height(52.dp)
                    ) { Text("Again") }
                    Button(
                        onClick = {
                            if (deck.isNotEmpty()) deck.removeAt(0)
                            shown = false
                        },
                        modifier = Modifier.weight(1f).height(52.dp)
                    ) { Text("Got it") }
                }
            }
        }
        }
    }
}
