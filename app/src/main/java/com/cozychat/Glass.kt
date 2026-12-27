@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.cozychat

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.*
import kotlinx.coroutines.delay

/**
 * "Glass" look used by the sign-in flow and the call screens
 * (pastel lavender / peach gradient, frosted white cards, yellow→coral buttons).
 */
object Glass {
    val Ink = Color(0xFF2B1B54)
    val Mu = Color(0xFF6F6488)
    val Link = Color(0xFFB4602B)
    val Line = Color(0xFFC6BCDD)
    val Orange = Color(0xFFFFA64D)
    val BtnA = Color(0xFFFFC24A)
    val BtnB = Color(0xFFFF8F7C)
    val Ok = Color(0xFF2FB872)
    val Bad = Color(0xFFEF4B57)
    val Fill = Color(0xB3FFFFFF)
    val FillSoft = Color(0x80FFFFFF)
    val Edge = Color(0xCCFFFFFF)
    val Bg = listOf(Color(0xFFE6E0FF), Color(0xFFFFE2D4), Color(0xFFD3C9F6))
    val BtnBrush: Brush = Brush.horizontalGradient(listOf(BtnA, BtnB))
    val BtnText = Color(0xFF4A2410)
}

/** Light palette forced on every widget inside the glass screens, whatever the app theme is. */
val GlassPal: Pal = makePal("light", Color(0xFFFFB400))

fun Modifier.glass(
    shape: Shape,
    fill: Color = Glass.Fill,
    edge: Color = Glass.Edge
): Modifier = this.background(fill, shape).border(1.dp, edge, shape)

private fun DrawScope.drawStar(cx: Float, cy: Float, r: Float, color: Color) {
    val k = r * 0.2f
    val p = Path()
    p.moveTo(cx, cy - r); p.lineTo(cx + k, cy - k); p.lineTo(cx + r, cy); p.lineTo(cx + k, cy + k)
    p.lineTo(cx, cy + r); p.lineTo(cx - k, cy + k); p.lineTo(cx - r, cy); p.lineTo(cx - k, cy - k)
    p.close()
    drawPath(p, color)
}

@Composable
fun GlassBackground(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit = {}) {
    Box(
        modifier.fillMaxSize()
            .background(Brush.linearGradient(Glass.Bg))
            .drawBehind {
                val d = density
                val w = size.width
                val h = size.height
                val c = Color(0xDDFFFFFF)
                drawStar(w * 0.16f, h * 0.075f, 15f * d, c)
                drawStar(w * 0.25f, h * 0.105f, 8f * d, c)
                drawStar(w * 0.86f, h * 0.19f, 14f * d, Color(0xAAFFFFFF))
                drawStar(w * 0.90f, h * 0.93f, 17f * d, c)
                drawStar(w * 0.78f, h * 0.965f, 8f * d, c)
                drawStar(w * 0.08f, h * 0.62f, 9f * d, Color(0x99FFFFFF))
            }
    ) { content() }
}

// ---------- Bits & pieces ----------

@Composable
fun GBack(onClick: () -> Unit) {
    Box(
        Modifier.size(42.dp).tap(onClick, down = 0.88f).glass(CircleShape),
        contentAlignment = Alignment.Center
    ) { ZIcon("back", size = 20.dp, tint = Glass.Ink) }
}

/** The 4-segment progress bar of the sign-up / reset flows. `done` shows the checked finish state. */
@Composable
fun GSteps(n: Int, i: Int, modifier: Modifier = Modifier, done: Boolean = false) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        for (j in 0 until n) {
            val active = !done && j == i
            val filled = done || j < i
            val seg: Brush = if (active || filled) Glass.BtnBrush else SolidColor(Color(0x33715F9E))
            Box(Modifier.weight(if (active) 2f else 1f).height(22.dp), contentAlignment = Alignment.CenterEnd) {
                Box(Modifier.fillMaxWidth().height(8.dp).background(seg, RoundedFull))
                if (done) {
                    Box(
                        Modifier.size(22.dp).background(Glass.BtnBrush, CircleShape).border(1.5.dp, Color(0xCCFFFFFF), CircleShape),
                        contentAlignment = Alignment.Center
                    ) { ZIcon("check", size = 13.dp, tint = Color.White, sw = 3.2f) }
                }
            }
        }
    }
}

@Composable
fun GTop(onBack: (() -> Unit)?, n: Int, i: Int, done: Boolean = false) {
    Row(
        Modifier.fillMaxWidth().padding(bottom = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically
    ) {
        if (onBack != null) GBack(onBack) else Spacer(Modifier.size(42.dp))
        GSteps(n, i, Modifier.weight(1f), done)
    }
}

/** App logo: peach disc with a white ring and the blossom. */
@Composable
fun GLogo(size: Dp, modifier: Modifier = Modifier) {
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Box(Modifier.fillMaxSize().background(Color(0x66FFFFFF), CircleShape).border(1.dp, Color(0xAAFFFFFF), CircleShape))
        Box(
            Modifier.size(size * 0.82f).background(Color(0xCCFFFFFF), CircleShape).padding(size * 0.05f)
                .background(Brush.linearGradient(listOf(Color(0xFFFFD27A), Color(0xFFFF9D6C))), CircleShape),
            contentAlignment = Alignment.Center
        ) { Txt("🌸", size = size.value * 0.4f) }
    }
}

@Composable
fun GHero(emoji: String, modifier: Modifier = Modifier) {
    val t = rememberInfiniteTransition(label = "ghero")
    val y by t.animateFloat(0f, -8f, infiniteRepeatable(tween(1500, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "gy")
    Box(modifier.size(104.dp), contentAlignment = Alignment.Center) {
        Txt(emoji, Modifier.graphicsLayer { translationY = y * density }, size = 62f)
        Txt("✨", Modifier.align(Alignment.TopEnd).offset((-6).dp, 2.dp), size = 20f)
        Txt("✦", Modifier.align(Alignment.BottomStart).offset(6.dp, (-8).dp), size = 14f, color = Color(0xFFFFB27A))
    }
}

@Composable
fun GTitle(title: String, sub: String = "", center: Boolean = true, fredoka: Boolean = false) {
    val al = if (center) androidx.compose.ui.text.style.TextAlign.Center else null
    if (fredoka) Head(title, Modifier.fillMaxWidth().padding(top = 6.dp), size = 34f, color = Glass.Ink, align = al)
    else Txt(title, Modifier.fillMaxWidth().padding(top = 6.dp), size = 28f, weight = FontWeight.ExtraBold, color = Glass.Ink, align = al)
    if (sub.isNotEmpty()) Txt(sub, Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 10.dp), size = 15.5f, color = Glass.Mu, align = al, lineHeight = 21f)
}

@Composable
fun GLink(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, color: Color = Glass.Link) {
    Txt(
        text, modifier.tap(onClick, enabled = enabled).padding(horizontal = 4.dp, vertical = 6.dp).alpha(if (enabled) 1f else 0.55f),
        size = 15f, weight = FontWeight.ExtraBold, color = color
    )
}

@Composable
fun GButton(
    text: String, onClick: () -> Unit, modifier: Modifier = Modifier,
    enabled: Boolean = true, busy: Boolean = false, lightText: Boolean = false, icon: String? = null
) {
    val shape = RR(28)
    val ok = enabled && !busy
    val brush: Brush = if (enabled) Glass.BtnBrush else SolidColor(Color(0x33706A8C))
    Box(
        modifier.fillMaxWidth().height(56.dp).tap(onClick, enabled = ok)
            .then(
                if (enabled) Modifier.shadow(9.dp, shape, clip = false, ambientColor = Color(0x66FF8F4A), spotColor = Color(0x66FF8F4A))
                else Modifier
            )
            .background(brush, shape)
            .border(1.5.dp, if (enabled) Color(0xB3FFFFFF) else Color(0x66FFFFFF), shape),
        contentAlignment = Alignment.Center
    ) {
        if (busy) BounceDots(if (lightText) Color.White else Glass.BtnText)
        else Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val col = if (!enabled) Color(0xFF857E99) else if (lightText) Color.White else Glass.BtnText
            if (icon != null) ZIcon(icon, size = 20.dp, tint = col, sw = 2.4f)
            Txt(text, size = 17.5f, weight = FontWeight.ExtraBold, color = col, maxLines = 1)
        }
    }
}

/** Frosted text field row (icon, prefix, text, eye, trailing). */
@Composable
fun GInputRow(
    value: String,
    onChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    icon: String? = null,
    prefix: String? = null,
    password: Boolean = false,
    keyboard: KeyboardType = KeyboardType.Text,
    ime: ImeAction = ImeAction.Next,
    onAction: (() -> Unit)? = null,
    maxLen: Int = Int.MAX_VALUE,
    caps: KeyboardCapitalization = KeyboardCapitalization.None,
    shake: Int = 0,
    trailing: (@Composable () -> Unit)? = null
) {
    var focused by remember { mutableStateOf(false) }
    var reveal by remember { mutableStateOf(false) }
    val off = remember { Animatable(0f) }
    LaunchedEffect(shake) {
        if (shake > 0) {
            for (v in listOf(-8f, 8f, -8f, 8f, 0f)) off.animateTo(v, tween(70))
        }
    }
    val shape = RR(18)
    Row(
        modifier.fillMaxWidth()
            .offset { IntOffset(off.value.dp.roundToPx(), 0) }
            .glass(shape, Color(0x99FFFFFF), if (focused) Glass.Orange else Glass.Line)
            .then(if (focused) Modifier.border(2.dp, Glass.Orange, shape) else Modifier)
            .padding(horizontal = 16.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) { ZIcon(icon, size = 21.dp, tint = Glass.Mu); Spacer(Modifier.width(10.dp)) }
        if (prefix != null) Txt(prefix, Modifier.padding(end = 3.dp), size = 16f, color = Glass.Mu, weight = FontWeight.ExtraBold)
        CInput(
            value, onChange, Modifier.weight(1f).onFocusChanged { focused = it.isFocused },
            placeholder = placeholder, password = password && !reveal,
            keyboard = if (password) KeyboardType.Password else keyboard,
            ime = ime, onAction = onAction, maxLen = maxLen, caps = caps, size = 16f, textColor = Glass.Ink
        )
        if (password) {
            Box(Modifier.size(30.dp).tap({ reveal = !reveal }), contentAlignment = Alignment.Center) {
                ZIcon(if (reveal) "eye-off" else "eye", size = 21.dp, tint = Glass.Mu)
            }
        }
        if (trailing != null) trailing()
    }
}

@Composable
fun GField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    icon: String? = null,
    password: Boolean = false,
    keyboard: KeyboardType = KeyboardType.Text,
    ime: ImeAction = ImeAction.Next,
    onAction: (() -> Unit)? = null,
    maxLen: Int = Int.MAX_VALUE,
    caps: KeyboardCapitalization = KeyboardCapitalization.None,
    error: String = "",
    shake: Int = 0,
    labelExtra: String = ""
) {
    Column(modifier.padding(top = 12.dp)) {
        Row(Modifier.fillMaxWidth().padding(start = 4.dp, bottom = 7.dp), verticalAlignment = Alignment.CenterVertically) {
            Txt(label, Modifier.weight(1f), size = 15f, weight = FontWeight.ExtraBold, color = Glass.Ink)
            if (labelExtra.isNotEmpty()) Txt(labelExtra, Modifier.padding(end = 4.dp), size = 13.5f, color = Glass.Mu)
        }
        GInputRow(value, onChange, placeholder, icon = icon, password = password, keyboard = keyboard, ime = ime, onAction = onAction, maxLen = maxLen, caps = caps, shake = shake)
        Txt(error, Modifier.padding(start = 6.dp, top = 3.dp).heightIn(min = 18.dp), size = 12.8f, color = Glass.Bad, weight = FontWeight.ExtraBold)
    }
}

/** Six single-digit boxes backed by one hidden text field. */
@Composable
fun GOtp(value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier, shake: Int = 0, onComplete: () -> Unit = {}) {
    val fr = remember { FocusRequester() }
    val off = remember { Animatable(0f) }
    LaunchedEffect(shake) {
        if (shake > 0) {
            for (v in listOf(-9f, 9f, -9f, 9f, 0f)) off.animateTo(v, tween(70))
        }
    }
    LaunchedEffect(Unit) { delay(450); try { fr.requestFocus() } catch (e: Exception) {} }
    BasicTextField(
        value = value,
        onValueChange = { v ->
            val d = v.filter { it.isDigit() }.take(6)
            onChange(d)
            if (d.length == 6) onComplete()
        },
        modifier = modifier.focusRequester(fr).offset { IntOffset(off.value.dp.roundToPx(), 0) },
        textStyle = TextStyle(color = Color.Transparent),
        cursorBrush = SolidColor(Color.Transparent),
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
        decorationBox = { inner ->
            Box(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (i in 0 until 6) {
                        val ch = value.getOrNull(i)
                        val current = i == minOf(value.length, 5)
                        val shape = RR(16)
                        Box(
                            Modifier.weight(1f).height(62.dp).glass(shape, if (ch != null) Color(0xCCFFFFFF) else Color(0x99FFFFFF), Glass.Line)
                                .then(if (ch != null || current) Modifier.border(2.dp, Glass.Orange, shape) else Modifier),
                            contentAlignment = Alignment.Center
                        ) { if (ch != null) Txt(ch.toString(), size = 25f, weight = FontWeight.ExtraBold, color = Glass.Ink) }
                    }
                }
                Box(Modifier.size(1.dp).alpha(0f)) { inner() }
            }
        }
    )
}

@Composable
fun GCheckBox(checked: Boolean, onChange: (Boolean) -> Unit) {
    val shape = RR(8)
    Box(
        Modifier.size(26.dp).tap({ onChange(!checked) }, down = 0.85f)
            .background(if (checked) Glass.BtnBrush else SolidColor(Color(0x99FFFFFF)), shape)
            .border(1.5.dp, if (checked) Color(0xB3FFFFFF) else Glass.Line, shape),
        contentAlignment = Alignment.Center
    ) { if (checked) ZIcon("check", size = 16.dp, tint = Glass.BtnText, sw = 3f) }
}

@Composable
fun GCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().glass(RR(26), Color(0xB3FFFFFF)).padding(16.dp), content = content)
}

@Composable
fun GEncryptedPill(modifier: Modifier = Modifier) {
    Row(
        modifier.glass(RoundedFull, Color(0x99FFFFFF)).padding(horizontal = 14.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        ZIcon("lock", size = 14.dp, tint = Glass.Mu, sw = 2.2f)
        Txt("End-to-end encrypted", size = 12.5f, weight = FontWeight.Bold, color = Glass.Mu)
    }
}

// ---------- Brand icons (Apple / Google) ----------
private const val APPLE_PATH =
    "M12.152 6.896c-.948 0-2.415-1.078-3.96-1.04-2.04.027-3.91 1.183-4.961 3.014-2.117 3.675-.546 9.103 1.519 12.09 1.013 1.454 2.208 3.09 3.792 3.039 1.52-.065 2.09-.987 3.935-.987 1.831 0 2.35.987 3.96.948 1.637-.026 2.676-1.48 3.676-2.948 1.156-1.688 1.636-3.325 1.662-3.415-.039-.013-3.182-1.221-3.22-4.857-.026-3.04 2.48-4.494 2.597-4.559-1.429-2.09-3.623-2.324-4.39-2.376-2-.156-3.675 1.09-4.61 1.09zM15.53 3.83c.843-1.012 1.4-2.427 1.245-3.83-1.207.052-2.662.805-3.532 1.818-.78.896-1.454 2.338-1.273 3.714 1.338.104 2.715-.688 3.559-1.701"

@Composable
fun AppleLogo(size: Dp) {
    val path = remember { PathParser().parsePathString(APPLE_PATH).toPath() }
    Canvas(Modifier.size(size)) {
        val s = this.size.width / 24f
        scale(s, s, pivot = Offset.Zero) { drawPath(path, Color.Black) }
    }
}

@Composable
fun GoogleLogo(size: Dp) {
    Canvas(Modifier.size(size)) {
        val w = this.size.width
        val sw = w * 0.2f
        val r = w * 0.5f - sw / 2f
        val tl = Offset(w / 2f - r, w / 2f - r)
        val sz = Size(r * 2f, r * 2f)
        val st = Stroke(width = sw)
        drawArc(Color(0xFFEA4335), 205f, 100f, false, tl, sz, style = st)
        drawArc(Color(0xFFFBBC05), 135f, 72f, false, tl, sz, style = st)
        drawArc(Color(0xFF34A853), 45f, 92f, false, tl, sz, style = st)
        drawArc(Color(0xFF4285F4), -8f, 55f, false, tl, sz, style = st)
        drawRect(Color(0xFF4285F4), Offset(w / 2f, w / 2f - sw / 2f), Size(r + sw / 2f, sw))
    }
}

@Composable
fun GSocial(label: String, onClick: () -> Unit, modifier: Modifier = Modifier, apple: Boolean) {
    val shape = RR(16)
    Row(
        modifier.height(48.dp).tap(onClick).background(Color(0xF2FFFFFF), shape).border(1.dp, Color(0xFFE8E2F5), shape),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically
    ) {
        if (apple) AppleLogo(19.dp) else GoogleLogo(18.dp)
        Spacer(Modifier.width(7.dp))
        Txt(label, size = 13.2f, weight = FontWeight.Bold, color = Color(0xFF1F1B2E), maxLines = 1)
    }
}
