package com.wordmargin.app

import android.Manifest
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import android.speech.tts.TextToSpeech
import java.util.Locale
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import android.content.pm.PackageManager
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class Tab { SCAN, DICT, SAVED }

@Composable
fun WordMarginApp() {
    val activity = LocalContext.current as ComponentActivity
    val prefs = remember { Prefs(activity) }
    val store = remember { SavedStore(activity) }
    var settings by remember { mutableStateOf(prefs.load()) }
    var showSettings by remember { mutableStateOf(settings.apiKey.isBlank()) }
    var cards by remember { mutableStateOf<List<Word>?>(null) }
    var confirmClear by remember { mutableStateOf(false) }
    var cameraOpen by remember { mutableStateOf(false) }
    var tab by remember { mutableStateOf(Tab.SCAN) }
    var expanded by remember { mutableStateOf<String?>(null) }
    val session = remember { Session() }
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    val snackbar = remember { SnackbarHostState() }
    val dict = remember { DictState() }

    // Floating bubble on/off. After the user grants "Display over other apps" we turn it on when they come back.
    var bubbleOn by remember { mutableStateOf(BubbleService.running) }
    var pendingBubble by remember { mutableStateOf(false) }
    DisposableEffect(Unit) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                store.reload()
                bubbleOn = BubbleService.running
                if (pendingBubble && android.provider.Settings.canDrawOverlays(activity)) {
                    pendingBubble = false
                    BubbleService.start(activity)
                    bubbleOn = true
                }
            }
        }
        activity.lifecycle.addObserver(observer)
        onDispose { activity.lifecycle.removeObserver(observer) }
    }
    fun toggleBubble() {
        when {
            bubbleOn -> {
                BubbleService.stop(activity)
                bubbleOn = false
            }
            android.provider.Settings.canDrawOverlays(activity) -> {
                BubbleService.start(activity)
                bubbleOn = true
            }
            else -> {
                pendingBubble = true
                Toast.makeText(activity, "Allow Word Margin, then come back", Toast.LENGTH_LONG).show()
                activity.startActivity(
                    Intent(
                        android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:${activity.packageName}")
                    )
                )
            }
        }
    }

    // Pronunciation with the phone's built-in text-to-speech
    var ttsReady by remember { mutableStateOf(false) }
    val tts = remember {
        TextToSpeech(activity) { status -> ttsReady = status == TextToSpeech.SUCCESS }
    }
    DisposableEffect(Unit) {
        onDispose { tts.shutdown() }
    }
    fun speak(text: String) {
        if (!ttsReady) return
        tts.language = Locale.US
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "wm")
    }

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

    fun copy(text: String) {
        clipboard.setText(AnnotatedString(text))
        Toast.makeText(activity, "Copied", Toast.LENGTH_SHORT).show()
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
    fun openGallery() = gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))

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

    fun lookup(raw: String) {
        val q = raw.trim()
        if (q.isEmpty()) return
        tab = Tab.DICT
        dict.query = q
        if (settings.apiKey.isBlank()) {
            showSettings = true
            return
        }
        dict.error = null
        dict.cache[q.lowercase()]?.let {
            dict.entry = it
            dict.addRecent(it.word.ifBlank { q })
            return
        }
        dict.loading = true
        scope.launch {
            try {
                val e = AiApi.lookup(settings.provider, settings.apiKey, settings.model, q)
                val entry = if (e.word.isBlank()) e.copy(word = q) else e
                dict.cache[q.lowercase()] = entry
                dict.entry = entry
                dict.addRecent(entry.word)
            } catch (e: ApiException) {
                dict.error = e.message
            } catch (e: java.io.IOException) {
                dict.error = "No internet, or the request timed out. Try again."
            } catch (e: Exception) {
                Log.e("WordMargin", "lookup", e)
                dict.error = "Something went wrong: ${e.message}"
            } finally {
                dict.loading = false
            }
        }
    }

    fun removeSaved(s: SavedWord) {
        store.remove(s)
        scope.launch {
            val r = snackbar.showSnackbar(
                message = "Removed “${s.w}” from saved",
                actionLabel = "Undo",
                duration = SnackbarDuration.Short
            )
            if (r == SnackbarResult.ActionPerformed) store.restore(s)
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF1C1816), Ground, Color(0xFF0E0E10))))
    ) {
        Scaffold(
            containerColor = Color.Transparent,
            snackbarHost = { SnackbarHost(snackbar) },
            bottomBar = { NavBar(tab, store.items.size) { tab = it } }
        ) { pad ->
            Column(Modifier.padding(pad).fillMaxSize()) {
                when (tab) {
                    Tab.SCAN -> {
                        TopBar(if (session.busy > 0) "Reading…" else "Snap a page, learn its words") {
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

                        if (cameraOpen) {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .weight(0.52f)
                                    .padding(horizontal = 12.dp)
                                    .clip(RoundedCornerShape(24.dp))
                                    .background(Color.Black)
                            ) {
                                if (hasCamera) {
                                    CameraPreview(imageCapture, activity, { camera = it }, Modifier.fillMaxSize())
                                    FrameGuide(Modifier.fillMaxSize())
                                }
                                Row(
                                    Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(16.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    FilledTonalButton(onClick = {
                                        torch = !torch
                                        camera?.cameraControl?.enableTorch(torch)
                                    }) { Text(if (torch) "Light on" else "Light") }
                                    Shutter(enabled = hasCamera, busy = session.busy > 0) { snap() }
                                    FilledTonalButton(onClick = { openGallery() }) { Text("Gallery") }
                                }
                            }
                        } else {
                            Row(
                                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Button(
                                    onClick = { openCamera() },
                                    modifier = Modifier.weight(1f).height(48.dp),
                                    shape = RoundedCornerShape(14.dp)
                                ) { Text("Open camera", fontSize = 16.sp, fontWeight = FontWeight.SemiBold) }
                                OutlinedButton(
                                    onClick = { openGallery() },
                                    modifier = Modifier.weight(1f).height(48.dp),
                                    shape = RoundedCornerShape(14.dp)
                                ) { Text("Gallery", fontSize = 16.sp) }
                            }
                        }

                        // Status
                        Column(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                            if (session.busy > 0) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = Gold)
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        if (session.busy == 1) "Reading the page…" else "Reading ${session.busy} pages…",
                                        color = Muted, fontSize = 14.sp
                                    )
                                }
                            }
                            session.error?.let { Text(it, color = Accent, fontSize = 14.sp) }
                        }

                        if (session.wordCount > 0) {
                            Row(
                                Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "${session.wordCount} words", color = Muted, fontSize = 14.sp,
                                    modifier = Modifier.padding(start = 8.dp)
                                )
                                Spacer(Modifier.weight(1f))
                                TextButton(onClick = { cards = session.pages.flatMap { it.words } }) { Text("Flashcards") }
                                TextButton(onClick = { copy(session.asText()) }) { Text("Copy") }
                                TextButton(onClick = { confirmClear = true }) { Text("Clear") }
                            }
                        }

                        ScaledText(settings.textScale) {
                            LazyColumn(
                                Modifier.fillMaxWidth().weight(if (cameraOpen) 0.48f else 1f),
                                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp)
                            ) {
                                if (session.pages.isEmpty() && session.busy == 0) {
                                    item {
                                        EmptyState(
                                            title = if (settings.apiKey.isBlank()) "One step first" else "Ready when you are",
                                            body = if (settings.apiKey.isBlank())
                                                "Tap the gear and add your ${settings.provider.keyLabel}."
                                            else
                                                "Open the camera and snap a page. Hard words show up here with Bengali meanings. Tap ★ to keep one."
                                        )
                                    }
                                }
                                session.pages.forEachIndexed { pi, p ->
                                    item {
                                        if (settings.compact) CompactPageHeader(p.page, p.words.size)
                                        else PageHeader(p.page, p.words.size)
                                    }
                                    p.words.forEachIndexed { wi, w ->
                                        item {
                                            val key = "$pi:$wi"
                                            val open = expanded == key
                                            WordItem(
                                                compact = settings.compact,
                                                word = w,
                                                starred = store.isSaved(w),
                                                open = open,
                                                meta = null,
                                                onToggle = { expanded = if (open) null else key },
                                                onStar = { store.toggle(w, p.page, settings.book) },
                                                onRemove = {
                                                    session.remove(pi, wi)
                                                    expanded = null
                                                },
                                                onLookup = { lookup(w.w) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Tab.DICT -> {
                        val entry = dict.entry
                        DictionaryScreen(
                            state = dict,
                            saved = entry != null && store.isSaved(entry.toWord()),
                            textScale = settings.textScale,
                            canSpeak = ttsReady,
                            bubbleOn = bubbleOn,
                            modifier = Modifier.weight(1f),
                            onBubble = { toggleBubble() },
                            onSearch = { lookup(it) },
                            onStar = { entry?.let { store.toggle(it.toWord(), null, "Dictionary") } },
                            onSpeak = { speak(it) },
                            onCopy = { copy(it) }
                        )
                    }

                    Tab.SAVED -> SavedScreen(
                        store = store,
                        textScale = settings.textScale,
                        compact = settings.compact,
                        modifier = Modifier.weight(1f),
                        onCards = { cards = it },
                        onCopy = { copy(it) },
                        onRemove = { removeSaved(it) },
                        onLookup = { lookup(it) }
                    )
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
    cards?.let { list ->
        Flashcards(list, settings.textScale) { cards = null }
    }
    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Clear this list?") },
            text = { Text("Words you starred stay in Saved. Everything else will be gone.") },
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
private fun NavBar(tab: Tab, savedCount: Int, onTab: (Tab) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(Color(0xFF111113))
            .padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        NavPill("Scan", Tab.SCAN, tab == Tab.SCAN, Modifier.weight(1f)) { onTab(Tab.SCAN) }
        NavPill("Dictionary", Tab.DICT, tab == Tab.DICT, Modifier.weight(1f)) { onTab(Tab.DICT) }
        NavPill(
            if (savedCount > 0) "Saved · $savedCount" else "Saved",
            Tab.SAVED, tab == Tab.SAVED, Modifier.weight(1f)
        ) { onTab(Tab.SAVED) }
    }
}

@Composable
private fun NavPill(label: String, kind: Tab, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val tint = if (selected) (if (kind == Tab.SAVED) Gold else Accent) else Muted
    Column(
        modifier
            .clip(RoundedCornerShape(18.dp))
            .background(if (selected) Accent.copy(alpha = 0.14f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        when (kind) {
            Tab.SCAN -> Canvas(Modifier.size(22.dp)) {
                val w = size.width
                val h = size.height
                val sw = w * 0.09f
                drawRoundRect(
                    tint, Offset(w * 0.06f, h * 0.26f), Size(w * 0.88f, h * 0.6f),
                    CornerRadius(w * 0.12f), style = Stroke(sw)
                )
                drawRect(tint, Offset(w * 0.34f, h * 0.14f), Size(w * 0.32f, h * 0.14f))
                drawCircle(tint, radius = w * 0.17f, center = Offset(w * 0.5f, h * 0.56f), style = Stroke(sw))
            }
            Tab.DICT -> Icon(Icons.Default.Search, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
            Tab.SAVED -> Icon(Icons.Default.Star, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
        }
        Text(
            label,
            color = if (selected) Ink else Muted,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            fontSize = 13.sp,
            maxLines = 1
        )
    }
}

@Composable
private fun SavedScreen(
    store: SavedStore,
    textScale: Float,
    compact: Boolean,
    modifier: Modifier,
    onCards: (List<Word>) -> Unit,
    onCopy: (String) -> Unit,
    onRemove: (SavedWord) -> Unit,
    onLookup: (String) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var open by remember { mutableStateOf<String?>(null) }
    val list = store.items.filter {
        query.isBlank() || "${it.w} ${it.bn} ${it.en} ${it.book}".contains(query.trim(), ignoreCase = true)
    }

    Column(modifier.fillMaxWidth()) {
        TopBar(if (store.items.isEmpty()) "Your starred words live here" else "${store.items.size} starred words") {}

        if (store.items.isEmpty()) {
            EmptyState(
                title = "Nothing saved yet",
                body = "Tap the ★ on any word while scanning. Starred words stay here even after you close the app."
            )
        } else {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search saved words") },
                singleLine = true,
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
            )
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    if (query.isBlank()) "Newest first" else "${list.size} found",
                    color = Muted, fontSize = 14.sp, modifier = Modifier.padding(start = 8.dp)
                )
                Spacer(Modifier.weight(1f))
                TextButton(onClick = { onCards(list.map { it.toWord() }) }, enabled = list.isNotEmpty()) { Text("Flashcards") }
                TextButton(
                    onClick = { onCopy(list.joinToString("\n") { "${it.w} — ${it.bn}" }) },
                    enabled = list.isNotEmpty()
                ) { Text("Copy") }
            }
            ScaledText(textScale) {
                LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp)
                ) {
                    if (list.isEmpty()) {
                        item {
                            Text(
                                "No saved word matches “$query”.",
                                color = Muted, textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth().padding(24.dp)
                            )
                        }
                    }
                    items(list, key = { "${it.time}:${it.w}" }) { s ->
                        val key = "${s.time}:${s.w}"
                        WordItem(
                            compact = compact,
                            word = s.toWord(),
                            starred = true,
                            open = open == key,
                            meta = s.meta,
                            onToggle = { open = if (open == key) null else key },
                            onStar = { onRemove(s) },
                            onRemove = null,
                            onLookup = { onLookup(s.w) }
                        )
                    }
                }
            }
        }
    }
}
