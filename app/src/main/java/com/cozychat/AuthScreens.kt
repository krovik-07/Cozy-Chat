@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.cozychat

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Opens the system photo picker and stores the chosen picture as the profile photo. */
@Composable
fun rememberPhotoPicker(): () -> Unit {
    val app = LocalApp.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) app.setPhotoFromUri(uri)
    }
    return { launcher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
}

private fun strength(p: String): Pair<List<Boolean>, Int> {
    val r = listOf(p.length >= 8, p.any { it.isDigit() }, p.any { it.isUpperCase() }, p.any { !it.isLetterOrDigit() })
    return r to r.count { it }
}

private val StrengthColors = listOf(Color.Transparent, Color(0xFFEF4B57), Color(0xFFFF9B3D), Color(0xFFB4D437), Color(0xFF2FB872))
private val RuleLabels = listOf("8+ characters", "A number", "An uppercase letter", "A symbol (!@#)")

private fun pwOk(pw: String, cf: String) = strength(pw).second >= 3 && pw.length >= 8 && pw == cf

private fun stampNow(): String = SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date()).lowercase()

private fun mmss(sec: Int): String = "${sec / 60}:${(sec % 60).toString().padStart(2, '0')}"

private fun newCode(): String = (100000 + (Math.random() * 900000).toInt()).toString()

// ---------- Layout helpers ----------
@Composable
private fun AuthPage(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxSize().statusBarsPadding().imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp).padding(top = 10.dp, bottom = 22.dp)
            .navigationBarsPadding(),
        content = content
    )
}

/** Password + confirm + strength bar + rule checklist. */
@Composable
private fun PasswordBlock(
    pw: String, cf: String, onPw: (String) -> Unit, onCf: (String) -> Unit,
    circles: Boolean, onDone: () -> Unit = {}
) {
    val (rules, score) = strength(pw)
    GField("Password", pw, onPw, "Create a password", icon = "lock", password = true)
    Row(Modifier.fillMaxWidth().padding(top = 2.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (i in 0 until 4) {
            val on = pw.isNotEmpty() && i < score
            Box(
                Modifier.weight(1f).height(7.dp)
                    .background(if (on) StrengthColors[score] else Color(0x33715F9E), RoundedFull)
            )
        }
    }
    Column(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 2.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for (r in 0 until 2) {
            Row(Modifier.fillMaxWidth()) {
                for (c in 0 until 2) {
                    val i = r * 2 + c
                    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (circles) {
                            Box(
                                Modifier.size(20.dp)
                                    .background(if (rules[i]) Glass.BtnBrush else SolidColor(Color.Transparent), CircleShape)
                                    .border(1.5.dp, if (rules[i]) Color(0xB3FFFFFF) else Glass.Line, CircleShape),
                                contentAlignment = Alignment.Center
                            ) { if (rules[i]) ZIcon("check", size = 12.dp, tint = Color.White, sw = 3.4f) }
                        } else {
                            ZIcon("check", size = 16.dp, tint = if (rules[i]) Glass.Ok else Color(0xFFB9B0CF), sw = 3f)
                        }
                        Txt(RuleLabels[i], size = 13.5f, color = if (rules[i] || circles) Glass.Ink else Glass.Mu, maxLines = 1)
                    }
                }
            }
        }
    }
    GField(
        "Confirm password", cf, onCf, "Repeat password", icon = "lock", password = true, ime = ImeAction.Done, onAction = onDone,
        error = if (cf.isNotEmpty() && cf != pw) "Passwords don’t match" else ""
    )
}

/** Big animated ring + tick / cross used by the email check screen. */
@Composable
private fun StatusMark(state: String) {
    val prog = remember { Animatable(0f) }
    LaunchedEffect(state) {
        prog.snapTo(0f)
        if (state != "chk") prog.animateTo(1f, tween(if (state == "yes") 900 else 700, easing = LinearEasing))
    }
    val t = rememberInfiniteTransition(label = "spin")
    val rot by t.animateFloat(0f, 360f, infiniteRepeatable(tween(800, easing = LinearEasing)), label = "rot")
    Canvas(Modifier.size(92.dp)) {
        val s = size.width / 52f
        val sw = 3.2f * s
        if (state == "chk") {
            drawCircle(Color(0x33715F9E), size.width * 0.33f, center, style = Stroke(6f * density))
            rotate(rot) {
                drawArc(
                    Color(0xFFFFA64D), 0f, 90f, false,
                    Offset(size.width * 0.17f, size.height * 0.17f), Size(size.width * 0.66f, size.height * 0.66f),
                    style = Stroke(6f * density, cap = StrokeCap.Round)
                )
            }
        } else {
            val col = if (state == "yes") Glass.Ok else Glass.Bad
            val p = prog.value
            val circleP = (p / 0.6f).coerceIn(0f, 1f)
            drawArc(col, -90f, 360f * circleP, false, Offset(2f * s, 2f * s), Size(48f * s, 48f * s), style = Stroke(sw, cap = StrokeCap.Round))
            val lp = ((p - 0.5f) / 0.5f).coerceIn(0f, 1f)
            if (lp > 0f) {
                if (state == "yes") {
                    val path = Path()
                    val a = Offset(14f * s, 27f * s); val b = Offset(22f * s, 35f * s); val c = Offset(38f * s, 18f * s)
                    path.moveTo(a.x, a.y)
                    if (lp <= 0.33f) {
                        val q = lp / 0.33f
                        path.lineTo(a.x + (b.x - a.x) * q, a.y + (b.y - a.y) * q)
                    } else {
                        path.lineTo(b.x, b.y)
                        val q = (lp - 0.33f) / 0.67f
                        path.lineTo(b.x + (c.x - b.x) * q, b.y + (c.y - b.y) * q)
                    }
                    drawPath(path, col, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
                } else {
                    val q1 = (lp / 0.5f).coerceIn(0f, 1f)
                    val q2 = ((lp - 0.5f) / 0.5f).coerceIn(0f, 1f)
                    drawLine(col, Offset(17f * s, 17f * s), Offset((17f + 18f * q1) * s, (17f + 18f * q1) * s), sw, StrokeCap.Round)
                    if (q2 > 0f) drawLine(col, Offset(35f * s, 17f * s), Offset((35f - 18f * q2) * s, (17f + 18f * q2) * s), sw, StrokeCap.Round)
                }
            }
        }
    }
}

// ---------- The flow ----------
@Composable
fun AuthFlow() {
    val app = LocalApp.current
    val key = app.authKey
    var step by remember(key) { mutableStateOf(if (key == 0) "splash" else "login") }
    var goingBack by remember(key) { mutableStateOf(false) }
    val hist = remember(key) { mutableStateListOf<String>() }
    var email by remember(key) { mutableStateOf("") }
    var uname by remember(key) { mutableStateOf("") }
    var emoIdx by remember(key) { mutableStateOf(0) }
    var gradIdx by remember(key) { mutableStateOf(1) }
    var pName by remember(key) { mutableStateOf("") }
    var pAbout by remember(key) { mutableStateOf("") }
    var verified by remember(key) { mutableStateOf(false) }
    var npw by remember(key) { mutableStateOf("") }
    var ncf by remember(key) { mutableStateOf("") }
    var otp by remember(key) { mutableStateOf(newCode()) }

    fun show(s: String, back: Boolean = false) { goingBack = back; step = s }
    fun go(n: String) {
        if (step != "login" && step != "splash") hist.add(step)
        show(n)
        if (n == "login") hist.clear()
    }
    fun back() {
        val p = if (hist.isNotEmpty()) hist.removeAt(hist.lastIndex) else "login"
        show(p, true)
    }

    LaunchedEffect(key) {
        if (step == "splash") {
            delay(2200)
            if (step == "splash") show("login")
        }
    }
    BackHandler(enabled = step != "splash" && step != "login" && step != "user" && step != "done") { back() }

    CompositionLocalProvider(LocalPal provides GlassPal) {
        GlassBackground {
            AnimatedContent(
                targetState = step,
                modifier = Modifier.fillMaxSize(),
                transitionSpec = {
                    (slideInHorizontally(tween(420)) { w -> if (goingBack) -w / 8 else w / 8 } + fadeIn(tween(300))) togetherWith
                        (slideOutHorizontally(tween(240)) { w -> if (goingBack) w / 8 else -w / 8 } + fadeOut(tween(180)))
                },
                label = "auth"
            ) { s ->
                when (s) {
                    "splash" -> SplashStep()
                    "login" -> LoginStep(
                        onForgot = { go("fp1") },
                        onCreate = { go("reg") },
                        onLoggedIn = { mail ->
                            if (mail.isNotEmpty()) app.saveMe(app.me.copy(email = mail))
                            app.login()
                        }
                    )
                    "fp1" -> ForgotStep(
                        email, onBack = { back() },
                        onSend = { m -> email = m; otp = newCode(); go("otp") },
                        onLogin = { hist.clear(); show("login", true) }
                    )
                    "otp" -> OtpStep(
                        email, otp, onBack = { back() },
                        onResend = { otp = newCode() },
                        onVerified = { npw = ""; ncf = ""; hist.clear(); show("fp3") }
                    )
                    "fp3" -> NewPasswordStep(npw, ncf, { npw = it }, { ncf = it }, onDone = { hist.clear(); show("fpok") })
                    "fpok" -> FpOkStep(onLogin = { hist.clear(); show("login", true) })
                    "reg" -> RegisterStep(
                        email, { email = it }, onBack = { back() },
                        onCreate = { m -> email = m; verified = false; go("ver") },
                        onLogin = { hist.clear(); show("login", true) }
                    )
                    "ver" -> VerifyStep(
                        email = email, verified = verified, onVerified = { verified = it },
                        onBack = { back() },
                        onContinue = { hist.clear(); show("user") }
                    )
                    "user" -> UsernameStep(uname, { uname = it }, onContinue = { hist.clear(); hist.add("user"); show("prof") })
                    "prof" -> ProfileSetupStep(
                        emoIdx, gradIdx, pName, pAbout, { emoIdx = it }, { gradIdx = it }, { pName = it }, { pAbout = it },
                        onBack = { back() },
                        onFinish = { show("done") }
                    )
                    else -> DoneStep(
                        name = pName, uname = uname, about = pAbout, emoji = AvatarEmojis[emoIdx], grad = gradIdx,
                        onGo = {
                            app.saveMe(
                                Me(
                                    pName.trim(), uname, pAbout.trim().ifEmpty { "Hey there! I’m using Cozy Chat 🌸" },
                                    AvatarEmojis[emoIdx], gradIdx, email.ifEmpty { app.me.email }, "online"
                                )
                            )
                            app.login()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun SplashStep() {
    val t = rememberInfiniteTransition(label = "splash")
    val y by t.animateFloat(0f, -10f, infiniteRepeatable(tween(1500, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "sy")
    val spin by t.animateFloat(0f, 360f, infiniteRepeatable(tween(1400, easing = LinearEasing)), label = "ss")
    val enter = remember { Animatable(0f) }
    LaunchedEffect(Unit) { enter.animateTo(1f, spring(0.55f, Spring.StiffnessLow)) }
    Column(Modifier.fillMaxSize().padding(bottom = 60.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        GLogo(132.dp, Modifier.graphicsLayer { translationY = y * density; scaleX = enter.value; scaleY = enter.value })
        Head("Cozy Chat", Modifier.padding(top = 22.dp, bottom = 2.dp).alpha(enter.value), size = 36f, color = Glass.Ink)
        Txt("Soft, cozy conversations", color = Glass.Mu, modifier = Modifier.alpha(enter.value))
        Box(Modifier.padding(top = 34.dp).size(58.dp).rotate(spin)) {
            Box(Modifier.offset(22.dp, 0.dp).size(13.dp).background(Glass.Orange, CircleShape))
            Box(Modifier.offset(3.dp, 41.dp).size(13.dp).background(Color(0xFFFF8F9C), CircleShape))
            Box(Modifier.offset(42.dp, 41.dp).size(13.dp).background(Color(0xFF9D8CF5), CircleShape))
        }
    }
}

@Composable
private fun LoginStep(onForgot: () -> Unit, onCreate: () -> Unit, onLoggedIn: (String) -> Unit) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    var em by remember { mutableStateOf("") }
    var pw by remember { mutableStateOf("") }
    var emErr by remember { mutableStateOf("") }
    var pwErr by remember { mutableStateOf("") }
    var shakeE by remember { mutableStateOf(0) }
    var shakeP by remember { mutableStateOf(0) }
    var phase by remember { mutableStateOf(0) } // 0 idle, 1 busy, 2 welcome
    fun submit() {
        if (phase != 0) return
        var ok = true
        if (!EmailRe.matches(em.trim())) { emErr = "Enter a valid email address"; shakeE++; ok = false }
        if (pw.length < 6) { pwErr = "Password must be at least 6 characters"; shakeP++; ok = false }
        if (!ok) { app.hapPattern(longArrayOf(0, 20, 40, 20)); return }
        phase = 1
        scope.launch {
            delay(1000); phase = 2; app.hap(30)
            delay(600); onLoggedIn(em.trim())
        }
    }
    AuthPage {
        GEncryptedPill(Modifier.align(Alignment.CenterHorizontally).padding(top = 6.dp))
        GLogo(96.dp, Modifier.align(Alignment.CenterHorizontally).padding(top = 22.dp))
        Spacer(Modifier.height(10.dp))
        GTitle("Welcome back", "Log in to keep chatting", fredoka = true)
        GField("Email", em, { em = it; emErr = "" }, "you@example.com", icon = "mail", keyboard = KeyboardType.Email, error = emErr, shake = shakeE)
        GField(
            "Password", pw, { pw = it; pwErr = "" }, "Your password", icon = "lock", password = true,
            ime = ImeAction.Done, onAction = { submit() }, error = pwErr, shake = shakeP
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { GLink("Forgot password?", onForgot) }
        Box(Modifier.padding(top = 8.dp)) {
            if (phase == 2) GButton("Welcome back!", {}, icon = "check")
            else GButton("Log in", { submit() }, busy = phase == 1)
        }
        Row(Modifier.fillMaxWidth().padding(top = 20.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.weight(1f).height(1.dp).background(Color(0x55715F9E)))
            Txt("or continue with", size = 13.5f, color = Glass.Mu)
            Box(Modifier.weight(1f).height(1.dp).background(Color(0x55715F9E)))
        }
        Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            GSocial("Continue with Apple", { app.toast("Apple sign-in is coming soon", "", "🍎") }, Modifier.weight(1f), apple = true)
            GSocial("Continue with Google", { app.toast("Google sign-in is coming soon", "", "✨") }, Modifier.weight(1f), apple = false)
        }
        Row(Modifier.fillMaxWidth().padding(top = 22.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            Txt("New here? ", color = Glass.Ink, size = 16f, weight = FontWeight.SemiBold)
            GLink("Create account", onCreate)
        }
        Txt(
            "By continuing, you agree to our Terms of Service & Privacy Policy",
            Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 4.dp), size = 12.5f, color = Glass.Mu, align = TextAlign.Center, lineHeight = 17f
        )
        Txt(
            "Prototype: any valid email and a 6+ character password works",
            Modifier.fillMaxWidth().padding(bottom = 6.dp), size = 11.5f, color = Glass.Mu.copy(alpha = 0.8f), align = TextAlign.Center
        )
    }
}

@Composable
private fun ForgotStep(initial: String, onBack: () -> Unit, onSend: (String) -> Unit, onLogin: () -> Unit) {
    val scope = rememberCoroutineScope()
    var em by remember { mutableStateOf(initial) }
    var err by remember { mutableStateOf("") }
    var shake by remember { mutableStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    fun submit() {
        if (busy) return
        if (!EmailRe.matches(em.trim())) { err = "Enter a valid email address"; shake++; return }
        busy = true
        scope.launch { delay(900); busy = false; onSend(em.trim()) }
    }
    AuthPage {
        GTop(onBack, 4, 0)
        GHero("🔑", Modifier.align(Alignment.CenterHorizontally))
        GTitle("Forgot password?", "Enter your email and we’ll send you an OTP code to reset it.")
        GField("Email", em, { em = it; err = "" }, "you@example.com", icon = "mail", keyboard = KeyboardType.Email, ime = ImeAction.Done, onAction = { submit() }, error = err, shake = shake)
        Box(Modifier.padding(top = 10.dp)) { GButton("Send code", { submit() }, busy = busy) }
        Row(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalArrangement = Arrangement.Center) { GLink("Back to login", onLogin) }
    }
}

@Composable
private fun OtpStep(email: String, code: String, onBack: () -> Unit, onResend: () -> Unit, onVerified: () -> Unit) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    var v by remember { mutableStateOf("") }
    var err by remember { mutableStateOf("") }
    var shake by remember { mutableStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var cdKey by remember { mutableStateOf(0) }
    var cd by remember { mutableStateOf(45) }
    LaunchedEffect(cdKey) { cd = 45; while (cd > 0) { delay(1000); cd-- } }
    fun verify() {
        if (busy) return
        if (v.length < 6) { err = "Enter the 6-digit code"; shake++; return }
        busy = true
        scope.launch {
            delay(800)
            busy = false
            if (v == code) { app.hap(30); onVerified() }
            else { err = "That code doesn’t match. Try again."; shake++; v = ""; app.hapPattern(longArrayOf(0, 20, 40, 20)) }
        }
    }
    AuthPage {
        GTop(onBack, 4, 1)
        GHero("📨", Modifier.align(Alignment.CenterHorizontally))
        GTitle("Email verification")
        Txt("Enter the 6-digit code sent to", Modifier.fillMaxWidth().padding(top = 6.dp), size = 15.5f, color = Glass.Mu, align = TextAlign.Center)
        Txt(email, Modifier.fillMaxWidth().padding(bottom = 22.dp), size = 15.5f, weight = FontWeight.ExtraBold, color = Glass.Ink, align = TextAlign.Center)
        GOtp(v, { v = it; err = "" }, shake = shake, onComplete = { verify() })
        Txt(err, Modifier.fillMaxWidth().padding(top = 8.dp).heightIn(min = 20.dp), size = 12.8f, color = Glass.Bad, weight = FontWeight.ExtraBold, align = TextAlign.Center)
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            Txt("Didn’t receive code? ", size = 14f, color = Glass.Ink, weight = FontWeight.SemiBold)
            if (cd > 0) Txt("Resend in ${mmss(cd)}", size = 14f, weight = FontWeight.ExtraBold, color = Color(0xFFE8590C))
            else GLink("Resend", { cdKey++; onResend(); v = ""; err = ""; app.toast("New code sent", "", "✉") }, color = Color(0xFFE8590C))
        }
        Box(Modifier.padding(top = 26.dp)) { GButton("Verify code", { verify() }, busy = busy, enabled = v.length == 6) }
        Txt(
            "🧪 Demo: your code is $code (tap to fill)",
            Modifier.align(Alignment.CenterHorizontally).padding(top = 14.dp).tap({ v = code }).glass(RoundedFull, Color(0x99FFFFFF)).padding(horizontal = 16.dp, vertical = 8.dp),
            size = 12.5f, weight = FontWeight.ExtraBold, color = Glass.Mu
        )
    }
}

@Composable
private fun VerifyStep(email: String, verified: Boolean, onVerified: (Boolean) -> Unit, onBack: () -> Unit, onContinue: () -> Unit) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    var vs by remember { mutableStateOf("chk") }
    var stamp by remember { mutableStateOf("") }
    var cdKey by remember { mutableStateOf(0) }
    var cd by remember { mutableStateOf(30) }
    var verifiedNow by remember { mutableStateOf(verified) }

    fun setV(s: String) {
        vs = s
        stamp = stampNow()
        if (s == "yes") { app.burst(0.5f, 0.5f); app.hapPattern(longArrayOf(0, 30, 50, 30)) }
    }
    fun check(manual: Boolean) {
        if (vs == "yes") return
        if (manual || vs != "no") vs = "chk"
        scope.launch { delay(if (manual) 950 else 700); setV(if (verifiedNow) "yes" else "no") }
    }
    LaunchedEffect(Unit) { delay(400); if (vs == "chk") check(false) }
    LaunchedEffect(Unit) { while (vs != "yes") { delay(6000); check(false) } }
    LaunchedEffect(cdKey) { cd = 30; while (cd > 0) { delay(1000); cd-- } }

    val t = rememberInfiniteTransition(label = "env")
    val spinRf by t.animateFloat(0f, 360f, infiniteRepeatable(tween(800, easing = LinearEasing)), label = "rf")

    AuthPage {
        GTop(onBack, 4, 0)
        Box(
            Modifier.align(Alignment.CenterHorizontally).padding(top = 6.dp, bottom = 10.dp).size(92.dp)
                .background(Brush.linearGradient(listOf(Color(0xFFFFD27A), Color(0xFFFF9FB0), Color(0xFFB9A7FF))), RR(30))
                .border(2.dp, Color(0xB3FFFFFF), RR(30)),
            contentAlignment = Alignment.Center
        ) {
            ZIcon("mail", size = 44.dp, tint = Color.White, sw = 1.9f)
            Txt("✨", Modifier.align(Alignment.TopEnd).offset(8.dp, (-8).dp), size = 22f)
        }
        GTitle("Verify your email")
        Txt(
            "We sent a verification link to $email. Tap it, then come back here and refresh.",
            Modifier.fillMaxWidth().padding(bottom = 12.dp), size = 14.5f, color = Glass.Mu, align = TextAlign.Center, lineHeight = 20f
        )
        Column(
            Modifier.fillMaxWidth().glass(RR(28), Color(0xB3FFFFFF)).padding(horizontal = 16.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            StatusMark(vs)
            Txt(
                if (vs == "chk") "Checking…" else if (vs == "no") "Not verified yet" else "Email verified!",
                Modifier.padding(top = 6.dp), size = 19f, weight = FontWeight.ExtraBold,
                color = if (vs == "yes") Glass.Ok else if (vs == "no") Glass.Bad else Glass.Ink
            )
            Txt(
                when (vs) {
                    "chk" -> "Looking for your verification"
                    "no" -> "Open the email, tap the link, then refresh · checked $stamp"
                    else -> "You’re good to go · checked $stamp"
                }, color = Glass.Mu, size = 13f, align = TextAlign.Center
            )
        }
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.End) {
            Row(
                Modifier.tap({ check(true) }).glass(RR(14), Color(0x99FFFFFF)).padding(horizontal = 14.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ZIcon("refresh", Modifier.rotate(if (vs == "chk") spinRf else 0f), size = 17.dp, tint = Glass.Mu)
                Txt("Refresh", size = 14f, weight = FontWeight.Bold, color = Glass.Mu)
            }
        }
        Box(Modifier.padding(top = 12.dp)) { GButton("Continue", onContinue, enabled = vs == "yes") }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            if (cd > 0) Txt("Resend in ${cd}s", Modifier.padding(start = 4.dp), size = 14.5f, color = Glass.Mu)
            else GLink("Resend email", {
                cdKey++
                app.toast("Email sent again", "", "✉")
                if (vs != "yes") { vs = "chk"; scope.launch { delay(800); if (vs == "chk") setV(if (verifiedNow) "yes" else "no") } }
            })
            GLink("Change email", onBack)
        }
        Txt(
            "🧪 Demo: pretend I tapped the link in my email",
            Modifier.align(Alignment.CenterHorizontally).padding(top = 12.dp).tap({
                verifiedNow = true; onVerified(true)
                app.toast("Link tapped in your inbox", "now refresh", "✉")
            }).glass(RoundedFull, Color(0x99FFFFFF)).padding(horizontal = 16.dp, vertical = 8.dp),
            size = 12.5f, weight = FontWeight.ExtraBold, color = Glass.Mu
        )
    }
}

@Composable
private fun NewPasswordStep(pw: String, cf: String, onPw: (String) -> Unit, onCf: (String) -> Unit, onDone: () -> Unit) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    fun submit() {
        if (busy || !pwOk(pw, cf)) return
        busy = true
        scope.launch { delay(1000); busy = false; onDone(); app.burst(); app.hapPattern(longArrayOf(0, 30, 50, 30)) }
    }
    AuthPage {
        GTop(null, 4, 2)
        GHero("🔒", Modifier.align(Alignment.CenterHorizontally))
        GTitle("Set a new password", "Pick something strong you’ll remember.")
        PasswordBlock(pw, cf, onPw, onCf, circles = false, onDone = { submit() })
        Box(Modifier.padding(top = 10.dp)) { GButton("Reset password", { submit() }, enabled = pwOk(pw, cf), busy = busy) }
    }
}

@Composable
private fun FpOkStep(onLogin: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        StatusMark("yes")
        Txt("Password updated", Modifier.padding(top = 16.dp), size = 28f, weight = FontWeight.ExtraBold, color = Glass.Ink)
        Txt("You can now log in with your new password.", Modifier.padding(top = 6.dp, bottom = 18.dp), color = Glass.Mu, align = TextAlign.Center)
        Box(Modifier.widthIn(max = 340.dp)) { GButton("Back to login", onLogin) }
    }
}

@Composable
private fun RegisterStep(email: String, onEmail: (String) -> Unit, onBack: () -> Unit, onCreate: (String) -> Unit, onLogin: () -> Unit) {
    val scope = rememberCoroutineScope()
    var pw by remember { mutableStateOf("") }
    var cf by remember { mutableStateOf("") }
    var tc by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf("") }
    var shake by remember { mutableStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    val ok = pwOk(pw, cf) && tc
    fun submit() {
        if (!ok || busy) return
        if (!EmailRe.matches(email.trim())) { err = "Enter a valid email address"; shake++; return }
        busy = true
        scope.launch { delay(1000); busy = false; onCreate(email.trim()) }
    }
    AuthPage {
        GTop(onBack, 4, 0)
        GLogo(72.dp, Modifier.align(Alignment.CenterHorizontally))
        Spacer(Modifier.height(6.dp))
        GTitle("Create account", "Join in a minute. We’ll verify your email first.", fredoka = true)
        GField("Email", email, { onEmail(it); err = "" }, "you@example.com", icon = "mail", keyboard = KeyboardType.Email, error = err, shake = shake)
        PasswordBlock(pw, cf, { pw = it }, { cf = it }, circles = true, onDone = { submit() })
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            GCheckBox(tc) { tc = it }
            Text(
                buildAnnotatedString {
                    append("I agree to the ")
                    withStyle(SpanStyle(textDecoration = TextDecoration.Underline)) { append("Terms") }
                    append(" and ")
                    withStyle(SpanStyle(textDecoration = TextDecoration.Underline)) { append("Privacy Policy") }
                },
                color = Glass.Ink, fontSize = 14.sp, fontFamily = Nunito, fontWeight = FontWeight.SemiBold
            )
        }
        Box(Modifier.padding(top = 16.dp)) { GButton("Create account", { submit() }, enabled = ok, busy = busy) }
        Row(Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 4.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            Txt("Already have an account? ", color = Glass.Ink, weight = FontWeight.SemiBold)
            GLink("Log in", onLogin)
        }
    }
}

@Composable
private fun UsernameStep(uname: String, onUname: (String) -> Unit, onContinue: () -> Unit) {
    val hint = "3-20 letters, numbers, dots or underscores"
    var status by remember { mutableStateOf("idle") } // idle chk ok no
    var msg by remember { mutableStateOf(hint) }
    var sugg by remember { mutableStateOf(listOf<String>()) }
    var input by remember { mutableStateOf(uname) }
    LaunchedEffect(input) {
        sugg = emptyList()
        if (input.isEmpty()) { status = "idle"; msg = hint; return@LaunchedEffect }
        status = "chk"; msg = "Checking availability…"
        delay(650)
        if (input.length < 3) { status = "no"; msg = "At least 3 characters" }
        else if (input in TakenNames) {
            status = "no"; msg = "@$input is already taken"
            val r = { (Math.random() * 90 + 10).toInt() }
            sugg = listOf(input + r(), input + "_" + r(), "the.$input").filter { it.length <= 20 && it !in TakenNames }
        } else { status = "ok"; msg = "@$input is available"; onUname(input) }
    }
    AuthPage {
        GTop(null, 4, 0)
        Box(Modifier.align(Alignment.CenterHorizontally).padding(top = 6.dp, bottom = 8.dp).size(width = 128.dp, height = 104.dp), contentAlignment = Alignment.Center) {
            Box(
                Modifier.size(width = 104.dp, height = 78.dp).rotate(-6f)
                    .background(Brush.linearGradient(listOf(Color(0xE6FFFFFF), Color(0x99D8CCFF))), RR(20))
                    .border(1.5.dp, Color(0xCCFFFFFF), RR(20))
            ) {
                Txt("@", Modifier.align(Alignment.CenterStart).padding(start = 14.dp), size = 44f, weight = FontWeight.ExtraBold, color = Color(0xFF9D8CF5), family = Fredoka)
                Box(
                    Modifier.align(Alignment.CenterEnd).padding(end = 12.dp).size(34.dp).background(Color(0x66FFFFFF), RR(10)),
                    contentAlignment = Alignment.Center
                ) { ZIcon("user", size = 22.dp, tint = Color(0xFF7B6BD8)) }
            }
            Txt("✨", Modifier.align(Alignment.TopEnd), size = 20f)
            Txt("✦", Modifier.align(Alignment.BottomStart).padding(start = 4.dp), size = 15f, color = Color(0xFFFF8F9C))
        }
        GTitle("Pick a username", "This is how friends will find you.")
        GCard {
            Row(Modifier.fillMaxWidth().padding(start = 2.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Txt("Username", Modifier.weight(1f), size = 14.5f, weight = FontWeight.ExtraBold, color = Glass.Ink)
                Txt("${input.length}/20", size = 13.5f, color = Glass.Mu)
            }
            GInputRow(
                input, { v -> input = v.lowercase().filter { (it.isLetterOrDigit() && it.code < 128) || it == '.' || it == '_' } },
                "username", prefix = "@", maxLen = 20, ime = ImeAction.Done, onAction = { if (status == "ok") onContinue() },
                trailing = {
                    Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
                        when (status) {
                            "chk" -> BounceDots(Glass.Orange, 4.dp, 2.dp)
                            "ok" -> ZIcon("check", size = 21.dp, tint = Glass.Ok, sw = 2.8f)
                            "no" -> ZIcon("x", size = 20.dp, tint = Glass.Bad, sw = 2.8f)
                        }
                    }
                }
            )
            Row(Modifier.fillMaxWidth().padding(start = 4.dp, top = 8.dp).heightIn(min = 18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                if (status == "ok") ZIcon("check", size = 14.dp, tint = Glass.Ok, sw = 3f)
                Txt(
                    msg, size = 12.8f, weight = if (status == "idle") FontWeight.SemiBold else FontWeight.ExtraBold,
                    color = if (status == "ok") Glass.Ok else if (status == "no") Glass.Bad else Glass.Mu
                )
            }
        }
        if (sugg.isNotEmpty()) {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                sugg.forEach { s ->
                    Txt("@$s", Modifier.tap({ input = s }).glass(RoundedFull, Color(0x99FFFFFF)).padding(horizontal = 14.dp, vertical = 7.dp), weight = FontWeight.ExtraBold, maxLines = 1, color = Glass.Ink)
                }
            }
        }
        Box(Modifier.padding(top = 18.dp)) { GButton("Continue", onContinue, enabled = status == "ok") }
    }
}

@Composable
private fun ProfileSetupStep(
    emoIdx: Int, gradIdx: Int, name: String, about: String,
    onEmo: (Int) -> Unit, onGrad: (Int) -> Unit, onName: (String) -> Unit, onAbout: (String) -> Unit,
    onBack: () -> Unit, onFinish: () -> Unit
) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    val pick = rememberPhotoPicker()
    var busy by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf("") }
    var shake by remember { mutableStateOf(0) }
    val pop = remember { Animatable(1f) }
    LaunchedEffect(emoIdx, gradIdx) { pop.snapTo(0.8f); pop.animateTo(1f, spring(0.45f, Spring.StiffnessMedium)) }
    fun finish() {
        if (busy) return
        if (name.trim().length < 2) { err = "Please enter your name"; shake++; return }
        busy = true
        scope.launch { delay(900); busy = false; onFinish() }
    }
    AuthPage {
        GTop(onBack, 4, 3)
        Txt("Set up your profile", Modifier.padding(top = 4.dp), size = 28f, weight = FontWeight.ExtraBold, color = Glass.Ink)
        Txt("Choose how you look in chats.", Modifier.padding(top = 4.dp, bottom = 8.dp), size = 15.5f, color = Glass.Mu)
        Box(Modifier.align(Alignment.CenterHorizontally).padding(vertical = 8.dp).size(176.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.size(176.dp).background(Color(0x55FFFFFF), CircleShape).border(1.dp, Color(0xAAFFFFFF), CircleShape))
            Box(Modifier.graphicsLayer { scaleX = pop.value; scaleY = pop.value }.size(138.dp).background(Color(0xCCFFFFFF), CircleShape).padding(6.dp)) {
                Avatar(AvatarEmojis[emoIdx], gradIdx, size = 126.dp, photo = app.photo, brush = avatarBrush(gradIdx))
            }
            Box(
                Modifier.align(Alignment.BottomEnd).offset((-30).dp, (-24).dp).size(38.dp).tap(pick).glass(CircleShape, Color(0xE6FFFFFF)),
                contentAlignment = Alignment.Center
            ) { ZIcon("camera", size = 19.dp, tint = Glass.Ink) }
            Txt("✨", Modifier.align(Alignment.TopEnd).offset((-4).dp, 6.dp), size = 22f)
            Txt("✦", Modifier.align(Alignment.BottomStart).offset(14.dp, (-10).dp), size = 15f, color = Color(0xFFFF8F9C))
        }
        for (row in 0 until 2) {
            Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (col in 0 until 6) {
                    val i = row * 6 + col
                    Box(
                        Modifier.weight(1f).aspectRatio(1f).tap({ onEmo(i); app.hap(8) })
                            .glass(CircleShape, Color(0xCCFFFFFF))
                            .then(if (i == emoIdx) Modifier.border(3.dp, Color(0xFFFF8F7C), CircleShape) else Modifier),
                        contentAlignment = Alignment.Center
                    ) { Txt(AvatarEmojis[i], size = 22f) }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            for (i in 0 until 6) {
                Box(
                    Modifier.size(38.dp).tap({ onGrad(i); app.hap(8) })
                        .background(avatarBrush(i), CircleShape)
                        .border(2.dp, Color(0xCCFFFFFF), CircleShape)
                        .then(if (i == gradIdx) Modifier.border(3.dp, Glass.Ink.copy(alpha = 0.55f), CircleShape) else Modifier)
                )
            }
        }
        Row(
            Modifier.fillMaxWidth().height(54.dp).tap(pick).glass(RoundedFull, Color(0xB3FFFFFF)),
            horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically
        ) {
            ZIcon("camera", size = 20.dp, tint = Glass.Ink)
            Spacer(Modifier.width(9.dp))
            Txt("Upload a photo instead", size = 16f, weight = FontWeight.ExtraBold, color = Glass.Ink)
        }
        GField("Display name", name, { onName(it); err = "" }, "Your name", maxLen = 24, error = err, shake = shake, caps = KeyboardCapitalization.Words)
        GField("About", about, onAbout, "Hey there! I’m using Cozy Chat", maxLen = 60, labelExtra = "${about.length}/60", ime = ImeAction.Done, onAction = { finish() })
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 2.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AboutChips.forEach { a ->
                Txt(a, Modifier.tap({ onAbout(a) }).glass(RoundedFull, Color(0xB3FFFFFF)).padding(horizontal = 14.dp, vertical = 9.dp), size = 13.5f, weight = FontWeight.Bold, maxLines = 1, color = Glass.Ink)
            }
        }
        Box(Modifier.padding(top = 18.dp)) { GButton("Finish", { finish() }, enabled = name.trim().length >= 2, busy = busy, lightText = true) }
    }
}

@Composable
private fun DoneStep(name: String, uname: String, about: String, emoji: String, grad: Int, onGo: () -> Unit) {
    val app = LocalApp.current
    val first = name.trim().split(" ").firstOrNull().orEmpty()
    val about2 = about.trim().ifEmpty { "Hey there! I’m using Cozy Chat 🌸" }
    LaunchedEffect(Unit) {
        delay(350)
        app.burst(0.5f, 0.3f)
        app.hapPattern(longArrayOf(0, 30, 50, 30))
    }
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 24.dp, vertical = 10.dp)) {
        GTop(null, 4, 3, done = true)
        Column(Modifier.weight(1f).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Box(Modifier.size(210.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.size(210.dp).background(Color(0x44FFFFFF), CircleShape).border(1.dp, Color(0xAAFFFFFF), CircleShape))
                Box(Modifier.size(172.dp).background(Color(0xCCFFFFFF), CircleShape).padding(8.dp)) {
                    Avatar(emoji, grad, size = 156.dp, photo = app.photo, brush = avatarBrush(grad))
                }
                Txt("✨", Modifier.align(Alignment.TopEnd).offset((-8).dp, 18.dp), size = 28f)
                Txt("✦", Modifier.align(Alignment.TopStart).offset(14.dp, 30.dp), size = 20f, color = Color(0xFFFF8F9C))
                Txt("🌸", Modifier.align(Alignment.BottomStart).offset(6.dp, (-26).dp), size = 18f)
                Txt("🎊", Modifier.align(Alignment.BottomEnd).offset((-4).dp, (-30).dp), size = 18f)
            }
            Txt(
                "You’re all set, $first!", Modifier.padding(top = 22.dp), size = 28f, weight = FontWeight.ExtraBold,
                color = Glass.Ink, align = TextAlign.Center
            )
            Txt("@$uname", Modifier.padding(top = 10.dp).glass(RoundedFull, Color(0x99FFFFFF)).padding(horizontal = 16.dp, vertical = 6.dp), size = 15f, weight = FontWeight.Bold, color = Glass.Mu)
            Txt("Your account is ready. Time to start chatting!", Modifier.padding(top = 12.dp, bottom = 22.dp), size = 15f, color = Glass.Mu, align = TextAlign.Center)
            Row(
                Modifier.fillMaxWidth().glass(RR(24), Color(0xB3FFFFFF)).padding(14.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Avatar(emoji, grad, size = 56.dp, photo = app.photo, brush = avatarBrush(grad))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Txt(first.ifEmpty { name }, size = 17f, weight = FontWeight.ExtraBold, color = Glass.Ink, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                        Txt("•  @$uname", size = 13.5f, color = Glass.Mu, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    }
                    Txt(about2, size = 14f, color = Glass.Ink, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                }
            }
        }
        GButton("Start chatting", onGo, lightText = true)
    }
}
