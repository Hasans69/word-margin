package com.wordmargin.app

import android.content.ClipboardManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf

/**
 * The pop-up dictionary. Opens over other apps when you pick "Word Margin" from the
 * long-press text menu, or tap the floating bubble (then it reads the last copied word).
 */
class PopupActivity : ComponentActivity() {
    private val query = mutableStateOf("")
    private val token = mutableIntStateOf(0)
    private var fromBubble = false
    private var clipPending = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handle(intent)
        setContent {
            WordMarginTheme {
                PopupDictionary(
                    query = query,
                    token = token.intValue,
                    fromBubble = fromBubble,
                    onClose = { finish() },
                    onOpenApp = {
                        startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        finish()
                    }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    private fun handle(i: Intent?) {
        val selected = i?.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString()?.trim()
        fromBubble = i?.getBooleanExtra("bubble", false) == true
        if (!selected.isNullOrBlank()) {
            query.value = selected.take(80)
            token.intValue++
        } else if (fromBubble) {
            clipPending = true
        }
    }

    // Android only lets an app read the clipboard while its window has focus.
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (!hasFocus || !clipPending) return
        clipPending = false
        val cm = getSystemService(ClipboardManager::class.java)
        val text = runCatching {
            cm?.primaryClip?.getItemAt(0)?.coerceToText(this)?.toString()?.trim()
        }.getOrNull()
        if (!text.isNullOrBlank() && text.length <= 60) {
            query.value = text
            token.intValue++
        }
    }
}
