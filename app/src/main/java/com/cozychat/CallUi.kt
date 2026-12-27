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
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import kotlin.math.sin

// ---------- Full-screen call (glass look: calling / busy / failed / connected / video / ended / not answered) ----------

@Composable
fun CallOverlay() {
    val app = LocalApp.current
    val call = app.call
    var shown by remember { mutableStateOf<ActiveCall?>(null) }
    if (call != null) shown = call
    AnimatedVisibility(visible = call != null, enter = fadeIn(tween(300)), exit = fadeOut(tween(250))) {
        val c = shown
        if (c != null) CallScreen(c)
    }
}

private fun topLabel(c: ActiveCall): String = when (c.phase) {
    "incoming" -> if (c.video) "Incoming video call…" else "Incoming call…"
    "calling" -> if (c.ringing) "Ringing…" else "Calling…"
    "connected" -> if (c.hold) "On hold" else "Connected"
    "ended" -> "Call ended"
    "noanswer" -> "Not answered"
    "busy" -> "User busy"
    else -> "Call failed"
}

private fun subLabel(c: ActiveCall): String = when (c.phase) {
    "incoming" -> if (c.video) "Cozy Chat video call" else "Cozy Chat voice call"
    "calling" -> if (c.video) "Outgoing video call" else "Outgoing voice call"
    "connected" -> fmtDur(c.secs)
    "ended" -> "Total talk time: ${fmtDur(c.secs)}"
    "noanswer" -> "No answer"
    "busy" -> "On another line"
    else -> "You are offline • Check connection"
}

@Composable
private fun CallScreen(c: ActiveCall) {
    val app = LocalApp.current
    BackHandler(enabled = app.sheetEntry == null) { app.hangup() }
    CompositionLocalProvider(LocalPal provides GlassPal) {
        GlassBackground(Modifier.plainTap({})) {
            if (c.video && c.phase == "connected") VideoBody(c) else AudioBody(c)
        }
    }
}

@Composable
private fun AudioBody(c: ActiveCall) {
    val app = LocalApp.current
    val t = rememberInfiniteTransition(label = "call")
    Column(
        Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 22.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        GEncryptedPill()
        if (c.phase == "connected" && c.poor) PoorPill(Modifier.padding(top = 8.dp))
        Spacer(Modifier.weight(0.8f))
        CallAvatar(c, t)
        Txt(topLabel(c), Modifier.padding(top = 10.dp), size = 17f, color = Glass.Mu, weight = FontWeight.SemiBold)
        Head(c.name, Modifier.padding(top = 2.dp), size = 36f, color = Glass.Ink, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        Txt(subLabel(c), Modifier.padding(top = 2.dp), size = 17f, color = Glass.Mu, align = androidx.compose.ui.text.style.TextAlign.Center)
        if (c.phase == "connected") Waveform(t, !c.hold, Modifier.padding(top = 26.dp))
        Spacer(Modifier.weight(1f))
        CallControls(c)
        Spacer(Modifier.height(6.dp))
    }
}

@Composable
private fun VideoBody(c: ActiveCall) {
    val app = LocalApp.current
    val t = rememberInfiniteTransition(label = "vid")
    val bob by t.animateFloat(0f, -10f, infiniteRepeatable(tween(1400, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "bob")
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().background(avatarBrush(c.grad)))
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0x55FFFFFF), Color(0x11FFFFFF), Color(0x66FFFFFF)))))
        Txt(c.emoji, Modifier.align(Alignment.Center).offset(y = (-70).dp + bob.dp), size = 190f)
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 22.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            GEncryptedPill()
            Row(Modifier.fillMaxWidth().padding(top = 14.dp), verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f).padding(top = 10.dp, start = 30.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Head(c.name, size = 32f, color = Glass.Ink, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Txt(if (c.hold) "On hold" else fmtDur(c.secs), size = 16f, color = Glass.Mu, weight = FontWeight.Bold)
                        Box(Modifier.size(9.dp).background(if (c.poor) Glass.Orange else Glass.Ok, CircleShape))
                    }
                    if (c.poor) PoorPill(Modifier.padding(top = 8.dp))
                }
                Box(
                    Modifier.size(width = 104.dp, height = 142.dp).clip(RR(20))
                        .background(avatarBrush(app.me.grad)).border(2.dp, Color.White, RR(20)),
                    contentAlignment = Alignment.Center
                ) {
                    if (c.camOff) {
                        Box(Modifier.fillMaxSize().background(Color(0xCC2B1B54)), contentAlignment = Alignment.Center) {
                            ZIcon("video-off", size = 30.dp, tint = Color.White)
                        }
                    } else Avatar(app.me.emoji, app.me.grad, size = 64.dp, photo = app.photo)
                }
            }
            Spacer(Modifier.weight(1f))
            CallControls(c)
            Spacer(Modifier.height(6.dp))
        }
    }
}

@Composable
private fun CallAvatar(c: ActiveCall, t: InfiniteTransition) {
    val ringing = c.phase == "calling" || c.phase == "incoming"
    val wig by t.animateFloat(-12f, 12f, infiniteRepeatable(tween(300), RepeatMode.Reverse), label = "wig")
    Box(Modifier.size(220.dp), contentAlignment = Alignment.Center) {
        if (ringing) {
            for (i in 0 until 3) {
                val p by t.animateFloat(
                    0f, 1f,
                    infiniteRepeatable(tween(2400, easing = LinearOutSlowInEasing), initialStartOffset = StartOffset(800 * i)),
                    label = "ring$i"
                )
                Box(
                    Modifier.size(150.dp)
                        .graphicsLayer { val s = 0.8f + 0.6f * p; scaleX = s; scaleY = s; alpha = 0.8f * (1f - p) }
                        .border(2.dp, Color.White, CircleShape)
                )
            }
        }
        Box(Modifier.size(158.dp).background(Color(0x55FFFFFF), CircleShape).border(1.dp, Color(0xAAFFFFFF), CircleShape))
        Box(
            Modifier.graphicsLayer { if (c.phase == "incoming") rotationZ = wig }
                .size(136.dp).background(Color(0xCCFFFFFF), CircleShape).padding(6.dp)
        ) { Avatar(c.emoji, c.grad, size = 124.dp) }
        if (c.phase == "connected" && !c.hold) {
            Box(
                Modifier.align(Alignment.Center).offset(52.dp, 52.dp).size(22.dp)
                    .background(Glass.Ok, CircleShape).border(3.dp, Color.White, CircleShape)
            )
        }
        if (c.phase == "failed") {
            Box(
                Modifier.align(Alignment.Center).offset(52.dp, (-52).dp).size(34.dp)
                    .background(Color(0xFFB87878), CircleShape).border(2.dp, Color.White, CircleShape),
                contentAlignment = Alignment.Center
            ) { ZIcon("warning", size = 18.dp, tint = Color.White, sw = 2.4f) }
        }
    }
}

@Composable
private fun PoorPill(modifier: Modifier = Modifier) {
    Row(
        modifier.glass(RoundedFull, Color(0x99FFFFFF)).padding(horizontal = 14.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Canvas(Modifier.size(16.dp)) {
            val w = size.width / 4f
            for (i in 0 until 4) {
                val h = size.height * (0.3f + 0.2f * i)
                drawRoundRect(
                    if (i < 2) Color(0xFFFF7A3D) else Color(0x44715F9E),
                    Offset(i * w + w * 0.15f, size.height - h), Size(w * 0.7f, h), CornerRadius(w * 0.25f)
                )
            }
        }
        Txt("Poor connection", size = 13.5f, weight = FontWeight.Bold, color = Glass.Mu)
    }
}

@Composable
private fun Waveform(t: InfiniteTransition, active: Boolean, modifier: Modifier = Modifier) {
    val ph by t.animateFloat(0f, 6.2832f, infiniteRepeatable(tween(1400, easing = LinearEasing)), label = "wave")
    val base = listOf(0.3f, 0.5f, 0.75f, 0.4f, 0.65f, 0.9f, 0.5f, 0.8f, 1f, 0.6f, 0.85f, 0.45f, 0.7f, 0.5f, 0.35f, 0.3f, 0.22f)
    Row(modifier.height(76.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (j in base.indices) {
            Box(
                Modifier.width(5.dp).height(76.dp)
                    .graphicsLayer { scaleY = if (active) base[j] * (0.55f + 0.45f * sin(ph + j * 0.7f)) else 0.12f }
                    .background(Color(0xE62B1B54), RoundedFull)
            )
        }
    }
}

// ---------- Buttons ----------
@Composable
private fun CallCtl(icon: String, label: String, onClick: () -> Unit, on: Boolean = false, onVideo: Boolean = false) {
    val bg: Brush = if (on) Glass.BtnBrush else SolidColor(if (onVideo) Color(0x73FFFFFF) else Color(0xB3FFFFFF))
    Column(Modifier.width(92.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(66.dp).tap(onClick).background(bg, CircleShape).border(1.dp, Color(0xCCFFFFFF), CircleShape),
            contentAlignment = Alignment.Center
        ) { ZIcon(icon, size = 27.dp, tint = if (on) Glass.BtnText else Color(0xFF3A2A66), sw = 2f) }
        Txt(label, Modifier.padding(top = 7.dp), size = 14f, weight = FontWeight.SemiBold, color = Glass.Ink, maxLines = 1)
    }
}

@Composable
private fun RoundCall(icon: String, label: String, color: Color, rotate: Float, onClick: () -> Unit, size: Dp = 72.dp) {
    Column(Modifier.width(92.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(size).tap(onClick).background(color, CircleShape).border(1.dp, Color(0x66FFFFFF), CircleShape),
            contentAlignment = Alignment.Center
        ) { ZIcon(icon, Modifier.rotate(rotate), size = 30.dp, tint = Color.White, sw = 2f) }
        Txt(label, Modifier.padding(top = 7.dp), size = 14f, weight = FontWeight.SemiBold, color = Glass.Ink, maxLines = 1)
    }
}

private val EndRed = Color(0xFFF5565F)

@Composable
private fun CallControls(c: ActiveCall) {
    val app = LocalApp.current
    val video = c.video && c.phase == "connected"
    when (c.phase) {
        "incoming" -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.Bottom) {
            RoundCall("phone", "Decline", EndRed, 135f, { app.endCall("declined") })
            CallCtl("chat", "Message", {
                app.sheet { dismiss ->
                    SheetTitle("Reply with a message")
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        listOf("Can’t talk now, text me 💬", "I’ll call you back in 5 ⏰", "In a meeting, sorry 🙏").forEach { r ->
                            SheetBtn(r, {
                                dismiss()
                                val target = app.chats.firstOrNull { it.name == c.name }
                                app.endCall("declined")
                                if (target != null) app.addMessage(target.id, Msg(0, "me", "text", r))
                                app.toast("Reply sent", "", "💬")
                            })
                        }
                    }
                }
            })
            RoundCall("phone", "Accept", Glass.Ok, 0f, { app.connectCall() })
        }
        "calling" -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.Bottom) {
            CallCtl(if (c.mu) "mic-off" else "mic", "Mute", { c.mu = !c.mu }, on = c.mu)
            RoundCall("phone", "End", EndRed, 135f, { app.endCall("declined") })
            CallCtl("volume", "Speaker", { c.sp = !c.sp }, on = c.sp)
        }
        "connected" -> Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                CallCtl(if (c.mu) "mic-off" else "mic", "Mute", { c.mu = !c.mu }, on = c.mu, onVideo = video)
                if (video) CallCtl("refresh", "Flip", { app.toast("Switched camera", "", "🔄") }, onVideo = true)
                else CallCtl("record", "Record", { app.toast("Recording isn’t available yet", "", "⏺️") })
                if (video) CallCtl(if (c.camOff) "video-off" else "video", "Hide Camera", { c.camOff = !c.camOff }, on = c.camOff, onVideo = true)
                else CallCtl("volume", "Speaker", { c.sp = !c.sp }, on = c.sp)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                if (video) CallCtl("volume", "Speaker", { c.sp = !c.sp }, on = c.sp, onVideo = true)
                else CallCtl("user-plus", "Add", { app.toast("Add people", "Group calls are coming soon", "👥") })
                if (video) CallCtl("wave", "Audio", { c.video = false; c.camOff = false }, onVideo = true)
                else CallCtl("video", "Video", { c.video = true; c.camOff = false })
                if (video) CallCtl("user-plus", "Add", { app.toast("Add people", "Group calls are coming soon", "👥") }, onVideo = true)
                else CallCtl("pause", "Hold", { c.hold = !c.hold }, on = c.hold)
            }
            RoundCall("phone", "End Call", EndRed, 135f, { app.endCall("declined") })
        }
        else -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.Bottom) {
            when (c.phase) {
                "ended" -> CallCtl("phone", "Call back", { app.redial() })
                "failed" -> CallCtl("refresh", "Try again", { app.redial() })
                else -> CallCtl("phone", "Call again", { app.redial() })
            }
            CallCtl("chat", "Message", { app.messageFromCall() })
            CallCtl("x", "Done", { app.closeCall() })
        }
    }
}
