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
fun WordMarginApp() {
    val activity = LocalContext.current as ComponentActivity
    val prefs = remember { Prefs(activity) }
    var settings by remember { mutableStateOf(prefs.load()) }
    var showSettings by remember { mutableStateOf(settings.apiKey.isBlank()) }
    var showCards by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }
    var cameraOpen by remember { mutableStateOf(false) }
    var expanded by remember { mutableStateOf<String?>(null) }
    val session = remember { Session() }
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current

    var hasCamera by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(activity, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasCamera = granted
        if (granted) cameraOpen = true
        else session.error = "Camera permission wasn't given. You can still use Gallery."
    }

    fun openCamera() {
        if (hasCamera) cameraOpen = true else permission.launch(Manifest.permission.CAMERA)
    }

    fun process(load: () -> ByteArray) {
        if (settings.apiKey.isBlank()) {
            showSettings = true
            return
        }
        session.busy++
        session.error = null
        scope.launch {
            try {
                val jpeg = withContext(Dispatchers.Default) { load() }
                val known = if (settings.autoSkip) session.knownWords() else emptyList()
                val prompt = buildPrompt(settings.level, settings.book, known)
                val found = AiApi.extract(settings.provider, settings.apiKey, settings.model, jpeg, prompt)
                if (found.all { it.words.isEmpty() }) session.error = "No new words found on that page."
                session.add(found)
            } catch (e: ApiException) {
                session.error = e.message
            } catch (e: java.io.IOException) {
                session.error = "No internet, or the request timed out. Try again."
            } catch (e: Exception) {
                Log.e("WordMargin", "process", e)
                session.error = "Something went wrong: ${e.message}"
            } finally {
                session.busy--
            }
        }
    }

    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(10)) { uris ->
        uris.forEach { uri -> process { uriToJpeg(activity, uri) } }
    }

    val imageCapture = remember {
        ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY).build()
    }
    var camera by remember { mutableStateOf<Camera?>(null) }
    var torch by remember { mutableStateOf(false) }

    fun snap() {
        if (settings.apiKey.isBlank()) {
            showSettings = true
            return
        }
        imageCapture.takePicture(
            ContextCompat.getMainExecutor(activity),
            object : ImageCapture.OnImageCapturedCallback() {
                override fun onCaptureSuccess(image: ImageProxy) {
                    val bitmap = image.toBitmap()
                    val rotation = image.imageInfo.rotationDegrees
                    image.close()
                    process { bitmapToJpeg(bitmap, rotation) }
                }

                override fun onError(exception: ImageCaptureException) {
                    session.error = "Camera error: ${exception.message}"
                }
            }
        )
    }

    Surface(Modifier.fillMaxSize(), color = Ground) {
        Column(Modifier.fillMaxSize()) {
            // Top bar
            Row(
                Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Word Margin",
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 24.sp,
                    color = Ink
                )
                Spacer(Modifier.weight(1f))
                if (cameraOpen) {
                    TextButton(onClick = {
                        cameraOpen = false
                        torch = false
                    }) { Text("Close camera") }
                }
                IconButton(onClick = { showSettings = true }) {
                    Icon(Icons.Default.Settings, contentDescription = "Settings", tint = Ink)
                }
            }

            // Camera
            if (cameraOpen) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .weight(0.5f)
                        .padding(horizontal = 12.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color.Black)
                ) {
                    if (hasCamera) {
                        CameraPreview(imageCapture, activity, { camera = it }, Modifier.fillMaxSize())
                    } else {
                        Column(
                            Modifier.align(Alignment.Center).padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text("Word Margin needs the camera to read pages.", color = Ink, textAlign = TextAlign.Center)
                            Button(onClick = { permission.launch(Manifest.permission.CAMERA) }) { Text("Allow camera") }
                        }
                    }
                    Row(
                        Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilledTonalButton(
                            onClick = {
                                torch = !torch
                                camera?.cameraControl?.enableTorch(torch)
                            },
                            enabled = hasCamera
                        ) { Text(if (torch) "Light on" else "Light") }
                        Shutter(enabled = hasCamera) { snap() }
                        FilledTonalButton(onClick = {
                            gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }) { Text("Gallery") }
                    }
                }
            }

            // Buttons shown while the camera is closed
            if (!cameraOpen) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(
                        onClick = { openCamera() },
                        modifier = Modifier.weight(1f).height(56.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) { Text("Open camera", fontSize = 17.sp) }
                    OutlinedButton(
                        onClick = {
                            gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier.weight(1f).height(56.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) { Text("Gallery", fontSize = 17.sp) }
                }
            }

            // Status
            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                if (session.busy > 0) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = Accent)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            if (session.busy == 1) "Reading the page…" else "Reading ${session.busy} pages…",
                            color = Muted, fontSize = 14.sp
                        )
                    }
                }
                session.error?.let { Text(it, color = Accent, fontSize = 14.sp) }
            }

            // Results header
            if (session.wordCount > 0) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("${session.wordCount} words", color = Muted, fontSize = 14.sp, modifier = Modifier.padding(start = 8.dp))
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = { showCards = true }) { Text("Flashcards") }
                    TextButton(onClick = {
                        clipboard.setText(AnnotatedString(session.asText()))
                        Toast.makeText(activity, "Copied", Toast.LENGTH_SHORT).show()
                    }) { Text("Copy") }
                    TextButton(onClick = { confirmClear = true }) { Text("Clear") }
                }
            }

            // Word list, drawn at the chosen text size
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(baseDensity.density, baseDensity.fontScale * settings.textScale)
            ) {
            LazyColumn(
                Modifier.fillMaxWidth().weight(if (cameraOpen) 0.5f else 1f),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp)
            ) {
                if (session.pages.isEmpty()) {
                    item {
                        Text(
                            if (settings.apiKey.isBlank()) "Add your ${settings.provider.keyLabel} in Settings to start (tap the gear icon)."
                            else "Tap Open camera, point it at a page and tap the white button. Or pick photos from Gallery. Hard words with Bengali meanings will appear here.",
                            color = Muted,
                            modifier = Modifier.padding(top = 12.dp)
                        )
                    }
                }
                session.pages.forEachIndexed { pi, p ->
                    item {
                        Text(
                            p.page?.let { "Page $it" } ?: "Page ?",
                            fontFamily = FontFamily.Serif,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 23.sp,
                            color = Ink,
                            modifier = Modifier.padding(top = 18.dp, bottom = 2.dp)
                        )
                    }
                    p.words.forEachIndexed { wi, w ->
                        item {
                            val key = "$pi:$wi"
                            val open = expanded == key
                            WordRow(
                                word = w,
                                open = open,
                                onToggle = { expanded = if (open) null else key },
                                onRemove = {
                                    session.remove(pi, wi)
                                    expanded = null
                                }
                            )
                        }
                    }
                }
            }
            }
        }
    }

    if (showSettings) {
        SettingsDialog(
            initial = settings,
            onSave = {
                settings = it
                prefs.save(it)
                showSettings = false
            },
            onDismiss = { showSettings = false }
        )
    }
    if (showCards) {
        Flashcards(session.pages.flatMap { it.words }, settings.textScale) { showCards = false }
    }
    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Clear all words?") },
            text = { Text("They aren't saved anywhere. Copy them first if you want to keep them.") },
            confirmButton = {
                TextButton(onClick = {
                    session.clear()
                    expanded = null
                    confirmClear = false
                }) { Text("Clear") }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun Shutter(enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .size(78.dp)
            .clip(CircleShape)
            .border(4.dp, Accent, CircleShape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(8.dp)
            .clip(CircleShape)
            .background(if (enabled) Color.White else Color.Gray)
    )
}

@Composable
private fun WordRow(word: Word, open: Boolean, onToggle: () -> Unit, onRemove: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
            .padding(vertical = 8.dp)
    ) {
        Text(
            buildAnnotatedString {
                withStyle(SpanStyle(fontFamily = FontFamily.Serif, color = if (open) Accent else Ink)) {
                    append(word.w)
                }
                withStyle(SpanStyle(color = Muted)) { append("  —  ") }
                append(word.bn)
            },
            fontSize = 19.sp,
            lineHeight = 27.sp,
            color = Ink
        )
        if (open) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Card,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (word.ctx.isNotBlank()) {
                        Text("“${word.ctx}”", fontFamily = FontFamily.Serif, fontStyle = FontStyle.Italic, color = Ink)
                    }
                    if (word.en.isNotBlank()) Text(word.en, color = Muted, fontSize = 15.sp)
                    TextButton(onClick = onRemove, contentPadding = PaddingValues(0.dp)) { Text("Remove") }
                }
            }
        }
    }
}

@Composable
private fun CameraPreview(
    imageCapture: ImageCapture,
    owner: LifecycleOwner,
    onCamera: (Camera) -> Unit,
    modifier: Modifier,
) {
    val context = LocalContext.current
    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            val view = PreviewView(ctx).apply { scaleType = PreviewView.ScaleType.FILL_CENTER }
            val future = ProcessCameraProvider.getInstance(ctx)
            future.addListener({
                try {
                    val provider = future.get()
                    val preview = Preview.Builder().build().also { it.setSurfaceProvider(view.surfaceProvider) }
                    provider.unbindAll()
                    onCamera(provider.bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, preview, imageCapture))
                } catch (e: Exception) {
                    Log.e("WordMargin", "camera", e)
                }
            }, ContextCompat.getMainExecutor(ctx))
            view
        }
    )
    DisposableEffect(Unit) {
        onDispose {
            runCatching { ProcessCameraProvider.getInstance(context).get().unbindAll() }
        }
    }
}

@Composable
private fun Choice(label: String, selected: Boolean, onClick: () -> Unit) {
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
private fun SettingsDialog(initial: Settings, onSave: (Settings) -> Unit, onDismiss: () -> Unit) {
    var provider by remember { mutableStateOf(initial.provider) }
    val keys = remember { Provider.entries.associateWith { initial.keys[it].orEmpty() }.toList().toMutableStateMap() }
    val models = remember { Provider.entries.associateWith { initial.models[it] ?: it.defaultModel }.toList().toMutableStateMap() }
    var level by remember { mutableStateOf(initial.level) }
    var book by remember { mutableStateOf(initial.book) }
    var skip by remember { mutableStateOf(initial.autoSkip) }
    var scale by remember { mutableStateOf(initial.textScale) }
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
private fun Flashcards(all: List<Word>, textScale: Float, onClose: () -> Unit) {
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
