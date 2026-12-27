package com.cozychat

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.AudioManager
import android.media.ToneGenerator
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.runtime.*
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

val LocalApp = staticCompositionLocalOf<AppState> { error("AppState missing") }

// ---------- Persistent settings (same keys as the HTML Settings page) ----------
object Defaults {
    val all: Map<String, Any> = linkedMapOf(
        "status" to "Active",
        "pPhoto" to "My contacts", "pAbout" to "Everyone", "pSeen" to "My contacts", "pPhone" to "Nobody",
        "pStatus" to "Contacts", "pGroup" to "My contacts", "pMsg" to "Everyone", "pCall" to "My contacts", "pFind" to "Everyone",
        "fwd" to true, "timer" to "Off", "rr" to true, "typ" to true, "act" to true,
        "silence" to false, "ip" to false, "nolp" to false,
        "alock" to false, "clock" to false, "bio" to true, "lockAfter" to "1 minute",
        "twofa" to false, "salert" to true, "bunk" to false, "nosc" to false,
        "prev" to true, "enter" to false, "sg" to false, "keepArch" to true,
        "folders" to listOf("Unread", "Groups", "Work"), "hidw" to emptyList<String>(),
        "na" to true, "ga" to true, "ra" to true, "fa" to true, "gi" to true, "banner" to true,
        "tone" to "Chime", "ring" to "Classic", "vib" to "Short",
        "quiet" to false, "qs" to "18:00", "qe" to "06:00",
        "theme" to "System", "ac" to "#ffb400", "bub" to "Gradient", "rad" to 22, "mf" to 15,
        "wall" to "Cozy", "ti" to "Dots", "fz" to 100, "logo" to "💬",
        "nst" to "cozy", "nlab" to true, "nhide" to false,
        "pop" to "Banner", "pdur" to "3 s",
        "hc" to false, "rm" to false, "rt" to false, "hap" to true,
        "saver" to false, "psm" to false, "lowcall" to false,
        "dlMob" to listOf("Photos"), "dlWifi" to listOf("Photos", "Video", "Audio", "Docs"), "dlRoam" to emptyList<String>(),
        "autoplay" to "Wi-Fi only", "autodel" to "Off", "lang" to "English", "limit" to 120,
        "bfreq" to "Weekly", "bvid" to false, "bwifi" to true, "keyb" to false, "last" to "Never",
        "blk" to listOf("Spam Sam", "+91 90•••• 1234", "Promo Bot"),
        "devs" to listOf("📱|This phone|Active now", "💻|Chrome · Windows|2 days ago", "📟|Tablet|Last week")
    )
}

class SettingsStore(private val prefs: SharedPreferences) {
    val map = mutableStateMapOf<String, Any>()

    init {
        for ((k, v) in Defaults.all) map[k] = read(k, v)
    }

    private fun read(k: String, d: Any): Any = when (d) {
        is Boolean -> prefs.getBoolean("s_$k", d)
        is Int -> prefs.getInt("s_$k", d)
        is String -> prefs.getString("s_$k", d) ?: d
        is List<*> -> {
            val raw = prefs.getString("s_$k", null)
            if (raw == null) d else if (raw.isEmpty()) emptyList<String>() else raw.split('\u001f')
        }
        else -> d
    }

    operator fun set(k: String, v: Any) {
        map[k] = v
        val e = prefs.edit()
        when (v) {
            is Boolean -> e.putBoolean("s_$k", v)
            is Int -> e.putInt("s_$k", v)
            is String -> e.putString("s_$k", v)
            is List<*> -> e.putString("s_$k", v.joinToString("\u001f"))
        }
        e.apply()
    }

    fun b(k: String): Boolean = map[k] as? Boolean ?: false
    fun s(k: String): String = map[k] as? String ?: ""
    fun i(k: String): Int = map[k] as? Int ?: 0

    @Suppress("UNCHECKED_CAST")
    fun l(k: String): List<String> = map[k] as? List<String> ?: emptyList()
    fun toggle(k: String) { set(k, !b(k)) }
}

// ---------- UI plumbing ----------
class SheetEntry(val id: Int, val content: @Composable (dismiss: () -> Unit) -> Unit)
class PopupMsg(val id: Int, val title: String, val sub: String, val icon: String, val onClick: (() -> Unit)?)
class BurstSpec(val id: Int, val emojis: List<String>, val x: Float, val y: Float)

class ActiveCall(val contactId: Int, val name: String, val emoji: String, val grad: Int, video: Boolean, val incoming: Boolean) {
    var video by mutableStateOf(video)
    /** incoming | calling | connected | ended | noanswer | busy | failed */
    var phase by mutableStateOf(if (incoming) "incoming" else "calling")
    var ringing by mutableStateOf(false)
    var secs by mutableStateOf(0)
    var mu by mutableStateOf(false)
    var sp by mutableStateOf(false)
    var camOff by mutableStateOf(false)
    var rec by mutableStateOf(false)
    var hold by mutableStateOf(false)
    var poor by mutableStateOf(false)
    var logged = false
    val ok: Boolean get() = phase == "connected"
    val terminal: Boolean get() = phase == "ended" || phase == "noanswer" || phase == "busy" || phase == "failed"
}

class AppState(val ctx: Context) {
    private val prefs: SharedPreferences = ctx.getSharedPreferences("cozy_chat", Context.MODE_PRIVATE)
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    val S = SettingsStore(prefs)

    // ----- auth / profile -----
    var loggedIn by mutableStateOf(prefs.getBoolean("loggedIn", false))
    var me by mutableStateOf(loadMe())
    var photo by mutableStateOf<ImageBitmap?>(loadPhoto())
    var authKey by mutableStateOf(0) // bump to reset the auth flow

    private fun loadMe() = Me(
        prefs.getString("me_name", "Alex") ?: "Alex",
        prefs.getString("me_user", "alex.cozy") ?: "alex.cozy",
        prefs.getString("me_about", "Hey there! I’m using Cozy Chat 🌸") ?: "",
        prefs.getString("me_emoji", "🌸") ?: "🌸",
        prefs.getInt("me_grad", 0),
        prefs.getString("me_email", "you@example.com") ?: "",
        prefs.getString("me_presence", "online") ?: "online"
    )

    fun saveMe(m: Me) {
        me = m
        prefs.edit().putString("me_name", m.name).putString("me_user", m.username).putString("me_about", m.about)
            .putString("me_emoji", m.emoji).putInt("me_grad", m.grad).putString("me_email", m.email)
            .putString("me_presence", m.presence).apply()
    }

    fun setPresence(p: String) {
        saveMe(me.copy(presence = p))
        S["status"] = when (p) { "away" -> "Away"; "dnd" -> "Do not disturb"; else -> "Active" }
    }

    private fun photoFile() = File(ctx.filesDir, "avatar.jpg")
    private fun loadPhoto(): ImageBitmap? = try {
        val f = photoFile()
        if (f.exists()) BitmapFactory.decodeFile(f.path)?.asImageBitmap() else null
    } catch (e: Exception) { null }

    fun setPhotoFromUri(uri: Uri) {
        try {
            val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
            val bmp = ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) } ?: return
            val side = minOf(bmp.width, bmp.height)
            val sq = Bitmap.createBitmap(bmp, (bmp.width - side) / 2, (bmp.height - side) / 2, side, side)
            val out = Bitmap.createScaledBitmap(sq, 512, 512, true)
            photoFile().outputStream().use { out.compress(Bitmap.CompressFormat.JPEG, 90, it) }
            photo = out.asImageBitmap()
            toast("Photo updated", "", "📷")
        } catch (e: Exception) {
            toast("Couldn’t load that photo", "", "⚠️")
        }
    }

    fun removePhoto() { photoFile().delete(); photo = null }

    fun login() { loggedIn = true; prefs.edit().putBoolean("loggedIn", true).apply(); tab = 0; startSimulations() }
    fun logout() {
        loggedIn = false
        prefs.edit().putBoolean("loggedIn", false).apply()
        closeCall(); popup = null; closeSheet(); chatId = null; settingsOpen = false; settingsStack.clear(); contactProfile = false; tab = 0
        authKey++
    }

    // ----- navigation -----
    var tab by mutableStateOf(0) // 0 chats 1 calls 2 discover 3 profile
    var chatId by mutableStateOf<Int?>(null)
    var contactProfile by mutableStateOf(false)
    var settingsOpen by mutableStateOf(false)
    val settingsStack = mutableStateListOf<String>()
    var navHidden by mutableStateOf(false)

    fun openSettings() { settingsStack.clear(); settingsOpen = true }
    fun settingsBack() {
        if (settingsStack.isNotEmpty()) {
            val par = mapOf("navbar" to "look", "popups" to "look")[settingsStack.last()]
            settingsStack.clear()
            if (par != null) settingsStack.add(par)
        } else settingsOpen = false
    }

    // ----- loading flags (skeletons, like the HTML pages) -----
    var ldChats by mutableStateOf(true)
    var ldCalls by mutableStateOf(true)
    var ldDisc by mutableStateOf(true)

    // ----- discover -----
    val joined = mutableStateListOf<Int>()
    val joining = mutableStateListOf<Int>()
    val added = mutableStateListOf<Int>()
    var peopleRot by mutableStateOf(0)
    var discCat by mutableStateOf("all")

    // ----- chats -----
    val chats = mutableStateListOf<Chat>().apply { addAll(seedChats()) }
    val threads = mutableStateMapOf<Int, SnapshotStateList<Msg>>()
    val blocked = mutableStateListOf<Int>()
    val olderLoaded = mutableSetOf<Int>()
    var msgCounter = 100
    var chatFilter by mutableStateOf("all")
    var chatQuery by mutableStateOf("")
    var chatArchiveView by mutableStateOf(false)
    var bump by mutableStateOf(0) // chat id to flash after incoming

    fun chat(id: Int): Chat? = chats.firstOrNull { it.id == id }
    fun updateChat(id: Int, f: (Chat) -> Chat) {
        val i = chats.indexOfFirst { it.id == id }
        if (i >= 0) chats[i] = f(chats[i])
    }

    fun thread(id: Int): SnapshotStateList<Msg> = threads.getOrPut(id) {
        mutableStateListOf<Msg>().also { it.addAll(seedThread(chat(id))) }
    }

    fun openChat(id: Int) {
        updateChat(id) { it.copy(unread = 0) }
        thread(id)
        contactProfile = false
        chatId = id
    }

    fun closeChat() { chatId = null; contactProfile = false }

    val unreadTotal: Int get() = chats.filter { !it.archived && !it.muted }.sumOf { it.unread }
    val missedTotal: Int get() = calls.count { it.unread }

    fun isQuiet(): Boolean {
        if (!S.b("quiet")) return false
        fun mins(s: String): Int { val p = s.split(":"); return (p.getOrNull(0)?.toIntOrNull() ?: 0) * 60 + (p.getOrNull(1)?.toIntOrNull() ?: 0) }
        val c = java.util.Calendar.getInstance()
        val now = c.get(java.util.Calendar.HOUR_OF_DAY) * 60 + c.get(java.util.Calendar.MINUTE)
        val a = mins(S.s("qs")); val b = mins(S.s("qe"))
        return if (a <= b) now in a until b else (now >= a || now < b)
    }

    fun addMessage(chatId: Int, m: Msg): Int {
        val id = ++msgCounter
        val msg = m.copy(id = id, time = if (m.time.isEmpty()) nowTime() else m.time)
        thread(chatId).add(msg)
        if (m.from == "me") {
            updateChat(chatId) { it.copy(preview = previewOf(msg), sender = "", mine = true, ticks = 1, time = "now", ts = 0, draft = "", unread = 0) }
            if (msg.status == 0 && !msg.uploading) {
                val t = thread(chatId)
                scope.launch {
                    delay(800)
                    val i = t.indexOfFirst { it.id == id }
                    if (i >= 0 && t[i].status == 0) t[i] = t[i].copy(status = 1)
                }
            }
        }
        return id
    }

    fun clearAllChats() {
        for (c in chats.toList()) {
            thread(c.id).clear()
            updateChat(c.id) { it.copy(preview = "", unread = 0, draft = "", typing = false, mine = false, sender = "") }
        }
    }

    fun editMessage(chatId: Int, id: Int, f: (Msg) -> Msg) {
        val t = thread(chatId)
        val i = t.indexOfFirst { it.id == id }
        if (i >= 0) t[i] = f(t[i])
    }

    private val replyJobs = HashMap<Int, Job>()

    fun simulateReply(chatId: Int) {
        if (chatId in blocked) return
        // one pending reply per chat: sending several messages quickly no longer makes the typing indicator flicker
        replyJobs[chatId]?.cancel()
        replyJobs[chatId] = scope.launch {
            try {
                delay(1000)
                if (chat(chatId) == null) return@launch
                updateChat(chatId) { it.copy(typing = true) }
                val t = thread(chatId)
                for (i in t.indices) if (t[i].from == "me" && t[i].status in 1..1) t[i] = t[i].copy(status = 2)
                delay(1600)
                updateChat(chatId) { it.copy(typing = false, ticks = 3) }
                for (i in t.indices) if (t[i].from == "me" && !t[i].uploading) t[i] = t[i].copy(status = 3)
                val sticker = Math.random() > 0.82
                val txt = if (sticker) "🥰" else ReplyTexts.random()
                addMessage(chatId, Msg(0, "her", if (sticker) "stk" else "text", txt))
                updateChat(chatId) { it.copy(preview = txt, sender = "", mine = false, ticks = 0, time = "now", ts = 0, unread = if (this@AppState.chatId == chatId) 0 else it.unread + 1) }
                if (this@AppState.chatId != chatId) notifyIncoming(chat(chatId))
            } finally {
                updateChat(chatId) { if (it.typing) it.copy(typing = false) else it }
            }
        }
    }

    fun notifyIncoming(c: Chat?) {
        if (c == null || c.muted) return
        if (!S.b("na") || isQuiet()) return
        if (S.s("tone") != "Silent") beep(1)
        if (S.s("vib") != "Off") hap(if (S.s("vib") == "Long") 60 else 20)
        if (S.b("banner")) {
            val txt = (if (c.sender.isNotEmpty()) c.sender + ": " else "") + c.preview
            toast(c.name, txt, c.emoji) { openChat(c.id) }
        }
    }

    fun incomingMessage(chatId: Int, text: String) {
        val c = chat(chatId) ?: return
        val hidden = S.l("hidw").any { it.isNotBlank() && text.contains(it, ignoreCase = true) }
        val shown = if (hidden) "Hidden message" else text
        val open = this.chatId == chatId
        updateChat(chatId) {
            it.copy(preview = shown, mine = false, ticks = 0, typing = false, time = "now", ts = 0, unread = if (open) 0 else it.unread + 1)
        }
        addMessage(chatId, Msg(0, "her", "text", shown))
        bump = chatId
        if (!open) notifyIncoming(chat(chatId))
    }

    private var simStarted = false
    fun startSimulations() {
        if (simStarted) return
        simStarted = true
        scope.launch {
            delay(7000)
            updateChat(4) { it.copy(typing = false) }
            incomingMessage(4, "sent you a voice note 🎤")
        }
        scope.launch {
            delay(12000)
            while (true) {
                val pool = chats.filter { !it.archived && !it.typing && it.id != chatId && it.id !in blocked }
                if (pool.isNotEmpty()) incomingMessage(pool.random().id, IncomingTexts.random())
                delay(16000)
            }
        }
    }

    // ----- calls -----
    val calls = mutableStateListOf<CallLog>().apply { addAll(seedCalls()) }
    var callId = 20
    var call by mutableStateOf<ActiveCall?>(null)
    private var callJob: Job? = null
    private var tickJob: Job? = null
    private val extraContacts = HashMap<Int, Contact>()

    fun contact(id: Int): Contact = Contacts.firstOrNull { it.id == id } ?: extraContacts[id] ?: Contact(id, "Unknown", "👤")

    private fun netCaps(): NetworkCapabilities? = try {
        val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        cm.getNetworkCapabilities(cm.activeNetwork)
    } catch (e: Exception) { null }

    private fun isOnline(): Boolean {
        val caps = netCaps()
        return caps == null || caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun isPoorLink(): Boolean {
        val kbps = netCaps()?.linkDownstreamBandwidthKbps ?: return false
        return kbps in 1..1200
    }

    /** Simulated far end: some contacts are always busy / never pick up so every call state can be seen. */
    private fun outcomeFor(id: Int): String = when {
        id % 4 == 0 -> "busy"
        id % 5 == 0 -> "noanswer"
        else -> "answer"
    }

    fun startCall(contactId: Int, video: Boolean, incoming: Boolean = false) {
        if (call != null) return
        val c = contact(contactId)
        beginCall(ActiveCall(c.id, c.name, c.emoji, c.id, video, incoming))
    }

    fun startCallWith(name: String, emoji: String, grad: Int, video: Boolean) {
        if (call != null) return
        val known = Contacts.firstOrNull { it.name == name }
        val cid = known?.id ?: (1000 + grad)
        if (known == null && !extraContacts.containsKey(cid)) extraContacts[cid] = Contact(cid, name, emoji)
        beginCall(ActiveCall(cid, name, emoji, grad, video, false))
    }

    private fun beginCall(c: ActiveCall) {
        callJob?.cancel(); tickJob?.cancel()
        call = c
        callJob = scope.launch { runCall(c) }
    }

    private suspend fun runCall(c: ActiveCall) {
        if (c.incoming) {
            hapPattern(longArrayOf(0, 300, 200, 300, 200, 300))
            delay(22000)
            if (call === c && c.phase == "incoming") endCall("missed")
            return
        }
        if (!isOnline()) { delay(1400); finishOutgoing(c, "failed"); return }
        delay(1800)
        if (call !== c) return
        c.ringing = true
        when (outcomeFor(c.contactId)) {
            "busy" -> { delay(2200); finishOutgoing(c, "busy") }
            "noanswer" -> { delay(8000); finishOutgoing(c, "noanswer") }
            else -> { delay(2400); connectCall() }
        }
    }

    private fun finishOutgoing(c: ActiveCall, phase: String) {
        if (call !== c || c.terminal) return
        c.phase = phase
        logCall(c, "out", 0, false)
        hapPattern(longArrayOf(0, 60, 60, 60))
    }

    private fun logCall(c: ActiveCall, dir: String, dur: Int, unread: Boolean) {
        if (c.logged) return
        c.logged = true
        calls.add(0, CallLog(++callId, c.contactId, dir, c.video, nowTime(), dur, 0, unread))
    }

    fun connectCall() {
        val c = call ?: return
        if (c.phase == "connected" || c.terminal) return
        c.phase = "connected"; c.secs = 0; hap(60)
        c.poor = isPoorLink()
        tickJob?.cancel()
        tickJob = scope.launch {
            var n = 0
            while (call === c && c.phase == "connected") {
                delay(1000)
                if (call !== c || c.phase != "connected") break
                c.secs++
                n++
                if (n % 4 == 0) c.poor = isPoorLink()
            }
        }
    }

    fun endCall(why: String) {
        val c = call ?: return
        if (c.terminal) { closeCall(); return }
        callJob?.cancel(); tickJob?.cancel()
        if (c.phase == "connected") {
            c.phase = "ended"; c.rec = false
            logCall(c, if (c.incoming) "in" else "out", c.secs, false)
            val cid = chatId
            if (cid != null && chat(cid)?.name == c.name) {
                addMessage(cid, Msg(0, "sys", "sys", "📞 Call ended · ${fmtDur(c.secs).let { if (it.length < 5) "0$it" else it }}"))
            }
        } else if (c.incoming) {
            val missed = why == "missed"
            logCall(c, "miss", 0, missed)
            toast(if (missed) "Missed call from ${c.name}" else "Call declined", "", "📞")
            call = null
        } else {
            logCall(c, "out", 0, false)
            toast("Call cancelled", "", "📞")
            call = null
        }
    }

    /** Back button / Done: closes a finished call screen, otherwise hangs up. */
    fun hangup() {
        val c = call ?: return
        if (c.terminal) closeCall() else endCall("declined")
    }

    fun closeCall() { callJob?.cancel(); tickJob?.cancel(); call = null }

    fun redial() {
        val c = call ?: return
        beginCall(ActiveCall(c.contactId, c.name, c.emoji, c.grad, c.video, false))
    }

    /** "Message" button on a call screen: leaves the call and opens (or offers) a chat with that person. */
    fun messageFromCall() {
        val c = call ?: return
        val target = chats.firstOrNull { it.name == c.name }
        if (c.terminal) closeCall() else { endCall("declined"); if (call === c) closeCall() }
        if (target != null) openChat(target.id) else toast("No chat with ${c.name} yet", "", "💬")
    }

    // ----- shared UI: sheets, popups, confetti -----
    var sheetEntry by mutableStateOf<SheetEntry?>(null)
    private var sheetSeq = 0
    fun sheet(content: @Composable (dismiss: () -> Unit) -> Unit) { sheetEntry = SheetEntry(++sheetSeq, content) }
    fun closeSheet() { sheetEntry = null }

    var popup by mutableStateOf<PopupMsg?>(null)
    private var popSeq = 0
    fun toast(title: String, sub: String = "", icon: String = "✅", onClick: (() -> Unit)? = null) {
        popup = PopupMsg(++popSeq, title, sub, icon, onClick)
    }
    fun dismissPopup() { popup = null }

    val bursts = mutableStateListOf<BurstSpec>()
    private var burstSeq = 0
    fun burst(x: Float = 0.5f, y: Float = 0.45f, emojis: List<String> = listOf("🎉", "✨", "💖", "🥳", "🌸", "⭐", "🎊", "💛")) {
        bursts.add(BurstSpec(++burstSeq, emojis, x, y))
    }

    // ----- device helpers -----
    @Suppress("DEPRECATION")
    private val vib: Vibrator? = try {
        if (Build.VERSION.SDK_INT >= 31) ctx.getSystemService(VibratorManager::class.java)?.defaultVibrator
        else ctx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    } catch (e: Exception) { null }

    fun hap(ms: Long = 10) {
        if (!S.b("hap")) return
        try { vib?.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE)) } catch (e: Exception) {}
    }

    fun hapPattern(p: LongArray) {
        if (!S.b("hap")) return
        try { vib?.vibrate(VibrationEffect.createWaveform(p, -1)) } catch (e: Exception) {}
    }

    fun beep(i: Int) {
        try {
            val tones = intArrayOf(ToneGenerator.TONE_PROP_BEEP, ToneGenerator.TONE_PROP_ACK, ToneGenerator.TONE_PROP_PROMPT, ToneGenerator.TONE_SUP_PIP, ToneGenerator.TONE_CDMA_PIP)
            val tg = ToneGenerator(AudioManager.STREAM_MUSIC, 55)
            tg.startTone(tones[Math.floorMod(i, tones.size)], 220)
            scope.launch { delay(500); tg.release() }
        } catch (e: Exception) {}
    }

    fun copy(text: String, msg: String) {
        try {
            val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("cozy", text))
        } catch (e: Exception) {}
        toast(msg, "", "📋")
    }

    fun share(text: String) {
        try {
            val i = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, text) }
            ctx.startActivity(Intent.createChooser(i, "Share").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: Exception) { copy(text, "Link copied · share it anywhere") }
    }

    // ----- theme -----
    fun palMode(systemDark: Boolean): String = when (S.s("theme")) {
        "Light" -> "light"
        "Dark" -> "dark"
        "AMOLED" -> "amoled"
        else -> if (systemDark) "dark" else "light"
    }

    /** Light/dark flip used by the "Switch light / dark" menu entries. */
    fun flipTheme(currentDark: Boolean) { S["theme"] = if (currentDark) "Light" else "Dark" }
}
