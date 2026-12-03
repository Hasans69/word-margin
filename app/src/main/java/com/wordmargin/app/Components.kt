package com.wordmargin.app

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Applies the user's chosen text size to everything inside. */
@Composable
fun ScaledText(scale: Float, content: @Composable () -> Unit) {
    val d = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(d.density, d.fontScale * scale), content = content)
}

fun starPath(cx: Float, cy: Float, r: Float): Path = Path().apply {
    for (i in 0 until 10) {
        val angle = -PI / 2 + i * PI / 5
        val rr = if (i % 2 == 0) r else r * 0.45f
        val x = cx + (rr * cos(angle)).toFloat()
        val y = cy + (rr * sin(angle)).toFloat()
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

/** Small app mark: a page with one underlined word. */
@Composable
fun LogoMark(dp: Dp) {
    Canvas(Modifier.size(dp)) {
        val w = size.width
        val h = size.height
        drawRoundRect(Color(0xFFECE6DA), Offset(w * 0.12f, h * 0.08f), Size(w * 0.76f, h * 0.84f), CornerRadius(w * 0.1f))
        val grey = Color(0xFF9C968C)
        val sw = h * 0.06f
        drawLine(grey, Offset(w * 0.26f, h * 0.28f), Offset(w * 0.74f, h * 0.28f), sw, StrokeCap.Round)
        drawLine(Color(0xFF201D19), Offset(w * 0.26f, h * 0.46f), Offset(w * 0.56f, h * 0.46f), sw * 1.2f, StrokeCap.Round)
        drawLine(Accent, Offset(w * 0.24f, h * 0.56f), Offset(w * 0.58f, h * 0.56f), sw * 0.8f, StrokeCap.Round)
        drawLine(grey, Offset(w * 0.26f, h * 0.72f), Offset(w * 0.66f, h * 0.72f), sw, StrokeCap.Round)
        drawPath(starPath(w * 0.74f, h * 0.48f, w * 0.1f), Gold)
    }
}

/** An open book with one starred, underlined word. Used for empty screens. */
@Composable
fun BookArt(modifier: Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val left = Path().apply {
            moveTo(w * 0.5f, h * 0.2f)
            quadraticBezierTo(w * 0.28f, h * 0.1f, w * 0.04f, h * 0.16f)
            lineTo(w * 0.04f, h * 0.88f)
            quadraticBezierTo(w * 0.28f, h * 0.82f, w * 0.5f, h * 0.94f)
            close()
        }
        val right = Path().apply {
            moveTo(w * 0.5f, h * 0.2f)
            quadraticBezierTo(w * 0.72f, h * 0.1f, w * 0.96f, h * 0.16f)
            lineTo(w * 0.96f, h * 0.88f)
            quadraticBezierTo(w * 0.72f, h * 0.82f, w * 0.5f, h * 0.94f)
            close()
        }
        drawPath(left, Color(0xFF2B2A30))
        drawPath(right, Color(0xFF33323A))
        val sw = h * 0.035f
        val faint = Muted.copy(alpha = 0.4f)
        for (i in 0 until 5) {
            val y = h * (0.34f + i * 0.11f)
            drawLine(faint, Offset(w * 0.11f, y), Offset(w * 0.42f, y), sw, StrokeCap.Round)
            if (i == 2) {
                drawLine(Ink, Offset(w * 0.58f, y), Offset(w * 0.78f, y), sw * 1.2f, StrokeCap.Round)
                drawLine(Accent, Offset(w * 0.57f, y + h * 0.055f), Offset(w * 0.79f, y + h * 0.055f), sw * 0.8f, StrokeCap.Round)
                drawLine(faint, Offset(w * 0.82f, y), Offset(w * 0.89f, y), sw, StrokeCap.Round)
            } else {
                drawLine(faint, Offset(w * 0.58f, y), Offset(w * 0.89f, y), sw, StrokeCap.Round)
            }
        }
        drawPath(starPath(w * 0.84f, h * 0.12f, w * 0.06f), Gold)
    }
}

@Composable
fun EmptyState(title: String, body: String, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        BookArt(Modifier.size(170.dp, 120.dp))
        Text(title, fontFamily = FontFamily.Serif, fontSize = 22.sp, color = Ink, textAlign = TextAlign.Center)
        Text(body, color = Muted, fontSize = 15.sp, lineHeight = 22.sp, textAlign = TextAlign.Center)
    }
}

@Composable
fun TopBar(subtitle: String, actions: @Composable RowScope.() -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        LogoMark(30.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("Word Margin", fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold, fontSize = 19.sp, color = Ink)
            Text(subtitle, color = Muted, fontSize = 11.sp)
        }
        actions()
    }
}

/** "p. 509 ———— 24 words" */
@Composable
fun PageHeader(page: Int?, count: Int) {
    Row(
        Modifier.fillMaxWidth().padding(top = 22.dp, bottom = 6.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        Text(
            "p.", fontFamily = FontFamily.Serif, fontStyle = FontStyle.Italic, fontSize = 18.sp, color = Accent,
            modifier = Modifier.padding(end = 4.dp, bottom = 4.dp)
        )
        Text(page?.toString() ?: "?", fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold, fontSize = 32.sp, color = Ink)
        Spacer(Modifier.width(12.dp))
        Box(Modifier.weight(1f).padding(bottom = 12.dp).height(1.dp).background(Line))
        Spacer(Modifier.width(12.dp))
        Text("$count words", color = Muted, fontSize = 13.sp, modifier = Modifier.padding(bottom = 6.dp))
    }
}

/** One word as an index card: margin line, English, Bengali, star. Tap for details. */
@Composable
fun WordCard(
    word: Word,
    starred: Boolean,
    open: Boolean,
    meta: String?,
    onToggle: () -> Unit,
    onStar: () -> Unit,
    onRemove: (() -> Unit)?,
    onLookup: (() -> Unit)? = null,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp)
            .height(IntrinsicSize.Min)
            .clip(RoundedCornerShape(16.dp))
            .background(Card)
            .clickable(onClick = onToggle)
    ) {
        Box(
            Modifier
                .width(4.dp)
                .fillMaxHeight()
                .background(if (starred) Gold else Accent.copy(alpha = 0.5f))
        )
        Column(Modifier.weight(1f).padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 2.dp)) {
            Text(word.w, fontFamily = FontFamily.Serif, fontSize = 19.sp, lineHeight = 25.sp, color = Ink)
            Text(word.bn, fontSize = 17.sp, lineHeight = 25.sp, color = BnInk)
            AnimatedVisibility(
                visible = open,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(Modifier.fillMaxWidth().height(1.dp).background(Line))
                    if (word.ctx.isNotBlank()) {
                        Text("“${word.ctx}”", fontFamily = FontFamily.Serif, fontStyle = FontStyle.Italic, fontSize = 15.sp, color = Ink)
                    }
                    if (word.en.isNotBlank()) Text(word.en, color = Muted, fontSize = 14.sp)
                    if (meta != null) Text(meta, color = Muted, fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        if (onLookup != null) {
                            TextButton(onClick = onLookup, contentPadding = PaddingValues(0.dp)) { Text("Full entry") }
                        }
                        if (onRemove != null) {
                            TextButton(onClick = onRemove, contentPadding = PaddingValues(0.dp)) { Text("Remove") }
                        }
                    }
                }
            }
        }
        IconButton(onClick = onStar, modifier = Modifier.align(Alignment.Top)) {
            Icon(
                Icons.Default.Star,
                contentDescription = if (starred) "Remove from saved" else "Save this word",
                tint = if (starred) Gold else Muted.copy(alpha = 0.35f)
            )
        }
    }
}

/** Corner brackets that show where to put the page. */
@Composable
fun FrameGuide(modifier: Modifier) {
    Canvas(modifier) {
        val inset = size.minDimension * 0.07f
        val l = inset
        val t = inset
        val r = size.width - inset
        val b = size.height - 108.dp.toPx()
        if (b <= t) return@Canvas
        val len = size.minDimension * 0.12f
        val c = Color.White.copy(alpha = 0.8f)
        val sw = 3.dp.toPx()
        fun seg(a: Offset, z: Offset) = drawLine(c, a, z, strokeWidth = sw, cap = StrokeCap.Round)
        seg(Offset(l, t), Offset(l + len, t)); seg(Offset(l, t), Offset(l, t + len))
        seg(Offset(r, t), Offset(r - len, t)); seg(Offset(r, t), Offset(r, t + len))
        seg(Offset(l, b), Offset(l + len, b)); seg(Offset(l, b), Offset(l, b - len))
        seg(Offset(r, b), Offset(r - len, b)); seg(Offset(r, b), Offset(r, b - len))
    }
}

@Composable
fun Shutter(enabled: Boolean, busy: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .size(78.dp)
            .clip(CircleShape)
            .border(4.dp, if (busy) Gold else Accent, CircleShape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(8.dp)
            .clip(CircleShape)
            .background(if (enabled) Color.White else Color.Gray)
    )
}

/** Simple "Page 489" heading for the compact list. */
@Composable
fun CompactPageHeader(page: Int?, count: Int) {
    Row(Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 2.dp), verticalAlignment = Alignment.Bottom) {
        Text(
            "Page " + (page?.toString() ?: "?"),
            fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold, fontSize = 22.sp, color = Ink
        )
        Spacer(Modifier.weight(1f))
        Text("$count", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(bottom = 3.dp))
    }
}

/** One line per word: "baying — কুকুরের গলা ছেড়ে ডাকা". Tap for the sentence, star, dictionary. */
@Composable
fun CompactWordRow(
    word: Word,
    starred: Boolean,
    open: Boolean,
    meta: String?,
    onToggle: () -> Unit,
    onStar: () -> Unit,
    onRemove: (() -> Unit)?,
    onLookup: (() -> Unit)? = null,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
            .padding(vertical = 2.dp)
    ) {
        Row {
            Text(
                buildAnnotatedString {
                    withStyle(SpanStyle(fontFamily = FontFamily.Serif, color = if (open) Accent else Ink)) {
                        append(word.w)
                    }
                    withStyle(SpanStyle(color = Muted)) { append(" — ") }
                    append(word.bn)
                },
                fontSize = 19.sp,
                lineHeight = 26.sp,
                color = Ink,
                modifier = Modifier.weight(1f)
            )
            if (starred) {
                Icon(
                    Icons.Default.Star, contentDescription = "Saved", tint = Gold,
                    modifier = Modifier.padding(start = 6.dp, top = 4.dp).size(16.dp)
                )
            }
        }
        AnimatedVisibility(
            visible = open,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = 8.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Card)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (word.ctx.isNotBlank()) {
                    Text("“${word.ctx}”", fontFamily = FontFamily.Serif, fontStyle = FontStyle.Italic, fontSize = 15.sp, color = Ink)
                }
                if (word.en.isNotBlank()) Text(word.en, color = Muted, fontSize = 14.sp)
                if (meta != null) Text(meta, color = Muted, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    TextButton(onClick = onStar, contentPadding = PaddingValues(0.dp)) {
                        Text(if (starred) "★ Saved" else "☆ Save", color = if (starred) Gold else Accent)
                    }
                    if (onLookup != null) {
                        TextButton(onClick = onLookup, contentPadding = PaddingValues(0.dp)) { Text("Full entry") }
                    }
                    if (onRemove != null) {
                        TextButton(onClick = onRemove, contentPadding = PaddingValues(0.dp)) { Text("Remove") }
                    }
                }
            }
        }
    }
}

/** Picks the compact row or the card, depending on Settings. */
@Composable
fun WordItem(
    compact: Boolean,
    word: Word,
    starred: Boolean,
    open: Boolean,
    meta: String?,
    onToggle: () -> Unit,
    onStar: () -> Unit,
    onRemove: (() -> Unit)?,
    onLookup: (() -> Unit)? = null,
) {
    if (compact) CompactWordRow(word, starred, open, meta, onToggle, onStar, onRemove, onLookup)
    else WordCard(word, starred, open, meta, onToggle, onStar, onRemove, onLookup)
}
