@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.cozychat

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import kotlinx.coroutines.delay

// ---------- Emoji -> SVG icon (what the HTML did with its UI emojis) ----------
val EmojiIcons: Map<String, String> = mapOf(
    "💬" to "chat", "📞" to "phone", "🎥" to "video", "🧭" to "compass", "⚙" to "settings", "➕" to "plus",
    "🔍" to "search", "📷" to "camera", "🖼" to "image", "🔗" to "link", "📄" to "file", "📍" to "pin",
    "📌" to "pushpin", "👤" to "user", "👥" to "users", "↩" to "reply", "📋" to "copy", "🗑" to "trash",
    "🎤" to "mic", "🎙" to "mic", "🔊" to "volume", "🔇" to "volume-off", "🔕" to "bell-off", "🔔" to "bell",
    "📅" to "calendar", "🔒" to "lock", "🔐" to "shield", "🔑" to "key", "🌙" to "moon", "🎨" to "palette",
    "☀" to "sun", "👁" to "eye", "🙈" to "eye-off", "🗂" to "archive", "🗄" to "archive", "📁" to "folder",
    "❓" to "help", "🚪" to "logout", "✅" to "check", "✔" to "check", "☁" to "cloud", "⭐" to "star",
    "🔳" to "qr", "😊" to "smile", "📤" to "share", "🔄" to "refresh", "📱" to "smartphone", "🖥" to "monitor",
    "🏷" to "tag", "⏱" to "clock", "⏳" to "clock", "🧹" to "eraser", "🎁" to "gift", "📊" to "bar-chart",
    "❌" to "x", "🚫" to "ban", "⛔" to "ban", "🟢" to "dot", "✏" to "pencil", "📎" to "paperclip",
    "⬇" to "download", "⚠" to "warning", "🌐" to "globe", "✨" to "spark", "🔥" to "flame", "📟" to "tablet",
    "💻" to "monitor", "✉" to "mail"
)

@Composable
fun EmojiIcon(e: String, size: Dp = 20.dp, tint: Color? = null) {
    val pal = LocalPal.current
    val key = e.replace("\uFE0F", "")
    val name = EmojiIcons[key]
    if (name == null) {
        Txt(e, size = size.value * 0.95f, maxLines = 1)
        return
    }
    val c = tint ?: when (key) {
        "✅", "✔" -> DarkGreen
        "❌" -> Red
        "🟢" -> Green
        "⭐" -> pal.ac
        else -> pal.tx
    }
    ZIcon(name, size = size, tint = c, filled = key == "🟢" || key == "⭐")
}

/** Splits "🗑️ Delete" style labels into (emoji, text). */
fun splitLead(label: String): Pair<String, String> {
    val i = label.indexOf(' ')
    if (i <= 0) return "" to label
    val head = label.substring(0, i)
    val lead = head.firstOrNull() ?: return "" to label
    return if (lead.isLetterOrDigit()) "" to label else head to label.substring(i + 1)
}

// ---------- Bottom sheet helpers ----------
@Composable
fun SheetTitle(text: String, center: Boolean = false, modifier: Modifier = Modifier) {
    Head(text, modifier.fillMaxWidth().padding(bottom = 10.dp), size = 17.6f, align = if (center) TextAlign.Center else null)
}

@Composable
fun SheetText(text: String, center: Boolean = false, modifier: Modifier = Modifier) {
    Txt(text, modifier.fillMaxWidth().padding(bottom = 12.dp), color = LocalPal.current.mu, align = if (center) TextAlign.Center else null)
}

@Composable
fun SheetBtn(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: String? = null,
    danger: Boolean = false,
    enabled: Boolean = true,
    trailing: (@Composable () -> Unit)? = null
) {
    val pal = LocalPal.current
    val (lead, text) = if (icon == null) splitLead(label) else "" to label
    Row(
        modifier.fillMaxWidth()
            .alpha(if (enabled) 1f else 0.5f)
            .tap(onClick, down = 0.96f, enabled = enabled)
            .neu(RR(20), fill = pal.c2)
            .padding(13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) { ZIcon(icon, size = 20.dp, tint = if (danger) Red else pal.tx); Spacer(Modifier.width(10.dp)) }
        else if (lead.isNotEmpty()) { EmojiIcon(lead, 20.dp, if (danger) Red else null); Spacer(Modifier.width(10.dp)) }
        Txt(text, Modifier.weight(1f), weight = FontWeight.Bold, color = if (danger) Red else pal.tx)
        if (trailing != null) trailing()
    }
}

/** 3-column tinted tiles (.ag). items = (icon name, label, tint). */
@Composable
fun SheetTiles(items: List<Triple<String, String, Color>>, onTap: (Int) -> Unit, columns: Int = 3) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        items.chunked(columns).forEachIndexed { rowI, row ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEachIndexed { colI, it ->
                    val idx = rowI * columns + colI
                    Column(
                        Modifier.weight(1f).tap({ onTap(idx) }, down = 0.92f).neu(RR(22), fill = it.third).padding(vertical = 14.dp, horizontal = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        ZIcon(it.first, size = 29.dp, tint = Ink)
                        Txt(it.second, size = 12.8f, color = Ink, maxLines = 1)
                    }
                }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
fun ConfirmSheet(
    title: String, text: String, confirmLabel: String, confirmIcon: String,
    onConfirm: () -> Unit, dismiss: () -> Unit, cancelLabel: String = "Cancel"
) {
    SheetTitle(title)
    if (text.isNotEmpty()) SheetText(text)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SheetBtn(confirmLabel, { dismiss(); onConfirm() }, icon = confirmIcon)
        SheetBtn(cancelLabel, dismiss)
    }
}

@Composable
fun SheetHost() {
    val app = LocalApp.current
    val entry = app.sheetEntry
    var shown by remember { mutableStateOf<SheetEntry?>(null) }
    if (entry != null) shown = entry
    BackHandler(enabled = entry != null) { app.closeSheet() }
    val maxH = (LocalConfiguration.current.screenHeightDp * 0.84f).dp
    Box(Modifier.fillMaxSize()) {
        AnimatedVisibility(visible = entry != null, enter = fadeIn(tween(250)), exit = fadeOut(tween(200))) {
            Box(Modifier.fillMaxSize().background(Color(0x77000000)).plainTap({ app.closeSheet() }))
        }
        AnimatedVisibility(
            visible = entry != null,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically(spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)) { it },
            exit = slideOutVertically(tween(220)) { it } + fadeOut(tween(220))
        ) {
            val e = shown
            if (e != null) {
                Column(
                    Modifier
                        .widthIn(max = 560.dp)
                        .fillMaxWidth()
                        .heightIn(max = maxH)
                        .plainTap({})
                        .neu(RoundedCornerShape(topStart = 36.dp, topEnd = 36.dp))
                        .clip(RoundedCornerShape(topStart = 36.dp, topEnd = 36.dp))
                        .verticalScroll(rememberScrollState())
                        .navigationBarsPadding()
                        .imePadding()
                        .padding(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 18.dp)
                ) {
                    key(e.id) { e.content { app.closeSheet() } }
                }
            }
        }
    }
}

// ---------- Popups (the "Pop-up messages" styles) ----------
@Composable
fun PopupHost() {
    val app = LocalApp.current
    val pal = LocalPal.current
    val p = app.popup
    val style = app.S.s("pop")
    val dur = app.S.s("pdur")
    LaunchedEffect(p?.id) {
        if (p != null && dur != "Until tapped") {
            delay(if (dur == "1.5 s") 1500L else if (dur == "5 s") 5000L else 3000L)
            app.dismissPopup()
        }
    }
    var shown by remember { mutableStateOf<PopupMsg?>(null) }
    if (p != null) shown = p
    val top = style == "Banner" || style == "Island" || style == "Glass"
    val center = style == "Center"
    Box(
        Modifier.fillMaxSize().then(if (top) Modifier.statusBarsPadding() else Modifier.navigationBarsPadding()),
        contentAlignment = if (top) Alignment.TopCenter else if (center) Alignment.Center else Alignment.BottomCenter
    ) {
        AnimatedVisibility(
            visible = p != null,
            enter = if (top) slideInVertically(spring(0.7f, Spring.StiffnessMedium)) { -it } + fadeIn()
            else if (center) scaleIn(spring(0.7f), initialScale = 0.8f) + fadeIn()
            else slideInVertically(spring(0.7f, Spring.StiffnessMedium)) { it / 2 } + fadeIn(),
            exit = if (top) slideOutVertically { -it } + fadeOut() else if (center) scaleOut(targetScale = 0.9f) + fadeOut() else slideOutVertically { it / 2 } + fadeOut()
        ) {
            val m = shown
            if (m != null) PopupCard(style, m, false) { m.onClick?.invoke(); app.dismissPopup() }
        }
    }
}

@Composable
fun PopupCard(style: String, m: PopupMsg, preview: Boolean = false, onTap: () -> Unit) {
    val bottomPad = if (preview) 0.dp else 92.dp
    val pal = LocalPal.current
    val sub = m.sub
    val textBlock: @Composable (Color, Color) -> Unit = { c1, c2 ->
        Column(Modifier.widthIn(max = 280.dp)) {
            Head(m.title, size = 15.2f, color = c1, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            if (sub.isNotEmpty()) Txt(sub, size = 12.5f, color = c2, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        }
    }
    when (style) {
        "Island" -> Row(
            Modifier.padding(8.dp).tap(onTap, down = 0.97f).neu(RR(30), fill = Color.Black).padding(start = 14.dp, end = 20.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) { EmojiIcon(m.icon, 22.dp, Color.White); textBlock(Color.White, Color(0xBBFFFFFF)) }
        "Glass" -> Row(
            Modifier.padding(horizontal = 14.dp, vertical = 10.dp).fillMaxWidth().tap(onTap, down = 0.98f)
                .neu(RR(22), fill = pal.cd.copy(alpha = 0.62f)).border(1.dp, Color(0x40FFFFFF), RR(22)).padding(14.dp, 10.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) { EmojiIcon(m.icon, 22.dp); textBlock(pal.tx, pal.mu) }
        "Snackbar" -> Row(
            Modifier.padding(start = 14.dp, end = 14.dp, bottom = bottomPad).fillMaxWidth().tap(onTap, down = 0.98f)
                .background(pal.tx, RR(12)).padding(14.dp, 10.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) { EmojiIcon(m.icon, 20.dp, pal.bg); textBlock(pal.bg, pal.bg.copy(alpha = 0.7f)) }
        "Bubble" -> Row(
            Modifier.padding(bottom = bottomPad).tap(onTap, down = 0.96f).neu(RoundedFull).padding(horizontal = 18.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) { EmojiIcon(m.icon, 18.dp); Head(m.title, size = 14.4f, maxLines = 1) }
        "Minimal" -> Row(
            Modifier.padding(bottom = bottomPad).tap(onTap).padding(4.dp), verticalAlignment = Alignment.CenterVertically
        ) { Txt(m.title, color = pal.mu, weight = FontWeight.Bold) }
        "Center" -> Column(
            Modifier.padding(24.dp).tap(onTap, down = 0.97f).neu(RR(28)).border(1.dp, pal.ac, RR(28)).padding(horizontal = 30.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            EmojiIcon(m.icon, 34.dp)
            Head(m.title, size = 16f, align = TextAlign.Center)
            if (sub.isNotEmpty()) Txt(sub, size = 13f, color = pal.mu, align = TextAlign.Center)
        }
        else -> Row(  // Banner
            Modifier.padding(horizontal = 12.dp, vertical = 10.dp).fillMaxWidth().tap(onTap, down = 0.98f)
                .neu(RR(20)).clip(RR(20)).height(IntrinsicSize.Min),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.width(5.dp).fillMaxHeight().background(pal.ac))
            Row(Modifier.padding(14.dp, 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                EmojiIcon(m.icon, 24.dp); textBlock(pal.tx, pal.mu)
            }
        }
    }
}

// ---------- Confetti ----------
@Composable
fun ConfettiHost() {
    val app = LocalApp.current
    BoxWithConstraints(Modifier.fillMaxSize()) {
        for (b in app.bursts) key(b.id) {
            b.emojis.forEachIndexed { k, e ->
                val dx = remember { (Math.random() * 160 - 80).toFloat() }
                val rot = remember { (Math.random() * 80 - 40).toFloat() }
                Box(Modifier.offset(maxWidth * b.x, maxHeight * b.y)) {
                    RiseEmoji(e, k * 50, dx, rot) { if (k == b.emojis.lastIndex) app.bursts.removeAll { it.id == b.id } }
                }
            }
        }
    }
}
