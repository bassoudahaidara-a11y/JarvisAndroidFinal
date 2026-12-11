package com.bassouda.jarvis

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.graphics.drawable.Icon
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale
import java.util.ArrayDeque
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * Le cerveau de Jarvis, qui tourne en arrière-plan comme Siri : écoute « Jarvis », répond à voix haute,
 * affiche une petite orbe en bas de l'écran, et continue même quand l'application est fermée.
 *
 * Modes d'écoute :
 *  - veille : on attend « Jarvis » ;
 *  - conversation : après « Jarvis » (ou une demande), on parle sans répéter Jarvis jusqu'à deux silences ;
 *  - mode vocal permanent : touché sur l'orbe dans l'app, on parle sans jamais dire Jarvis.
 * Pendant que Jarvis parle, le micro est coupé ; quand il a fini, le micro se rallume.
 */
class JarvisService : Service() {
    companion object {
        @Volatile var instance: JarvisService? = null
        const val ACTION_STOP = "com.bassouda.jarvis.STOP"
        const val ACTION_RELOAD = "com.bassouda.jarvis.RELOAD"
        fun start(ctx: Context) { ctx.startForegroundService(Intent(ctx, JarvisService::class.java)) }
        fun reload(ctx: Context) { ctx.startForegroundService(Intent(ctx, JarvisService::class.java).setAction(ACTION_RELOAD)) }
        fun stop(ctx: Context) { ctx.stopService(Intent(ctx, JarvisService::class.java)) }
    }

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var prefs: SharedPreferences
    private var tools: DeviceTools? = null
    private var client: LlmClient? = null
    private var tts: TextToSpeech? = null
    private var stt: SpeechRecognizer? = null
    private var overlay: SiriOverlay? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var running = false
    private var voiceMode = false
    private var convActive = false
    private var misses = 0
    private var speaking = false
    private val speechQueue = ArrayDeque<String>()
    private var awaitingConfirm = false
    private var confirmCb: ((Boolean) -> Unit)? = null
    private var cardsThisTurn = 0
    private val restart = Runnable { startRecognizer() }
    private val fenceRe = Regex("```([A-Za-z0-9+#_.-]*)[ \\t]*\\r?\\n(.*?)```", RegexOption.DOT_MATCHES_ALL)

    private val focusReq by lazy {
        AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANT)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()).build()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        instance = this
        prefs = Store.get(this)
        try { startAsForeground() } catch (e: Exception) { stopSelf(); return }
        running = true
        overlay = SiriOverlay(this) { handler.post { stopSpeaking() } }
        tts = TextToSpeech(this) { st ->
            if (st == TextToSpeech.SUCCESS) {
                tts?.language = Locale.FRANCE
                tts?.setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANT)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(id: String?) { handler.post { speaking = true; stt?.cancel() } }
                    override fun onDone(id: String?) { handler.post { speakNextChunk() } }
                    @Deprecated("API") override fun onError(id: String?) { handler.post { speakNextChunk() } }
                })
            }
        }
        buildBrain()
        applySettings()
        Bus.standby = true; Bus.state()
        handler.post { startRecognizer() }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!running) return START_NOT_STICKY
        when (intent?.action) {
            ACTION_STOP -> stopSelf()
            ACTION_RELOAD -> { buildBrain(); applySettings() }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        running = false
        instance = null
        handler.removeCallbacksAndMessages(null)
        try { stt?.destroy() } catch (e: Exception) { }
        try { tts?.shutdown() } catch (e: Exception) { }
        overlay?.hide()
        muteBeeps(false)
        wakeLock?.let { if (it.isHeld) it.release() }
        Bus.standby = false; Bus.listening = false; Bus.speaking = false; Bus.thinking = false; Bus.voiceMode = false
        Bus.state()
        super.onDestroy()
    }

    private fun startAsForeground() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(NotificationChannel("jarvis", "Jarvis à l'écoute", NotificationManager.IMPORTANCE_LOW))
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val stopI = PendingIntent.getService(this, 1, Intent(this, JarvisService::class.java).setAction(ACTION_STOP), PendingIntent.FLAG_IMMUTABLE)
        val n = Notification.Builder(this, "jarvis")
            .setSmallIcon(R.drawable.ic_stat_jarvis)
            .setContentTitle("Jarvis est à l'écoute")
            .setContentText("Dites « Jarvis » · touchez pour ouvrir")
            .setContentIntent(open).setOngoing(true)
            .addAction(Notification.Action.Builder(Icon.createWithResource(this, R.drawable.ic_stat_jarvis), "Arrêter", stopI).build())
            .build()
        startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
    }

    private fun buildBrain() {
        val t = DeviceTools(this).apply {
            onImages = { Bus.post(Ev.Pics(it)) }
            onVideo = { Bus.post(Ev.Video(it)) }
            onCode = { n, c, u -> Bus.post(Ev.Code(n, c, u)) }
            onCard = { ti, b, m -> cardsThisTurn++; Bus.post(Ev.Card(ti, b, m)) }
            confirm = { msg -> val ui = Bus.confirmUi; if (Bus.uiVisible && ui != null) ui(msg) else voiceConfirm(msg) }
            ensurePerm = { p -> val ui = Bus.permUi; if (Bus.uiVisible && ui != null) ui(p) else false }
        }
        tools = t
        val key = prefs.getString("groq_key", "") ?: ""
        client = if (key.isBlank() || prefs.getBoolean("offline_only", false)) null
                 else LlmClient(key, t, prefs.getString("groq_model", null)) { m -> prefs.edit().putString("groq_model", m).apply() }
    }

    private fun applySettings() {
        val want = prefs.getBoolean("wakelock", true)
        if (want && wakeLock == null) {
            val wl = (getSystemService(Context.POWER_SERVICE) as PowerManager).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "jarvis:listen")
            wl.acquire()
            wakeLock = wl
        }
        if (!want) { wakeLock?.let { if (it.isHeld) it.release() }; wakeLock = null }
        muteBeeps(prefs.getBoolean("mute_beeps", true))
    }

    private fun muteBeeps(on: Boolean) {
        val am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        for (st in intArrayOf(AudioManager.STREAM_NOTIFICATION, AudioManager.STREAM_SYSTEM)) {
            try { am.adjustStreamVolume(st, if (on) AudioManager.ADJUST_MUTE else AudioManager.ADJUST_UNMUTE, 0) } catch (e: Exception) { }
        }
    }

    private fun isOnline(): Boolean {
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val c = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        return c.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    // ---------- Interface avec l'application ----------
    fun submit(text: String) { if (text.isNotBlank()) Thread { process(text) }.start() }

    fun reloadSettings() { handler.post { buildBrain(); applySettings() } }

    fun diagnose() {
        val c = client
        Thread {
            if (c == null || !isOnline()) Bus.post(Ev.Msg("Test impossible : il faut une clé Groq et internet.", false))
            else { Bus.thinking = true; Bus.state(); c.diagnose { Bus.post(Ev.Msg(it, false)) }; Bus.thinking = false; Bus.state() }
        }.start()
    }

    /** Toucher l'orbe dans l'app : mode vocal permanent (on parle sans dire Jarvis), ou retour à la veille. */
    fun toggleVoiceMode() {
        handler.post {
            voiceMode = !voiceMode
            Bus.voiceMode = voiceMode
            convActive = false; misses = 0
            if (voiceMode) { tts?.stop(); speaking = false; handler.removeCallbacks(restart); startRecognizer() }
            Bus.state()
        }
    }

    // ---------- Écoute ----------
    private fun isAwaiting() = voiceMode || convActive || awaitingConfirm

    private val recIntent by lazy {
        Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "fr-FR")
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1200L)
        }
    }

    private val rl = object : RecognitionListener {
        override fun onResults(b: Bundle) {
            Bus.listening = false; Bus.state()
            val t = b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
            handleHeard(t); scheduleRestart(300)
        }
        override fun onError(e: Int) {
            Bus.listening = false; Bus.state()
            if (isAwaiting() && !voiceMode && !awaitingConfirm && (e == SpeechRecognizer.ERROR_NO_MATCH || e == SpeechRecognizer.ERROR_SPEECH_TIMEOUT)) {
                misses++
                if (misses >= 2) { convActive = false; misses = 0; endConversationUi() }     // deux silences : retour à la veille
            }
            val slow = e == SpeechRecognizer.ERROR_NETWORK || e == SpeechRecognizer.ERROR_NETWORK_TIMEOUT || e == SpeechRecognizer.ERROR_SERVER ||
                e == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS
            scheduleRestart(if (slow) 4000 else if (e == SpeechRecognizer.ERROR_RECOGNIZER_BUSY) 1200 else 350)
        }
        override fun onReadyForSpeech(p: Bundle?) { Bus.listening = isAwaiting(); Bus.state() }
        override fun onBeginningOfSpeech() {}
        override fun onRmsChanged(v: Float) {}
        override fun onBufferReceived(b: ByteArray?) {}
        override fun onEndOfSpeech() {}
        override fun onPartialResults(b: Bundle?) {}
        override fun onEvent(t: Int, b: Bundle?) {}
    }

    private fun scheduleRestart(ms: Int) { handler.removeCallbacks(restart); handler.postDelayed(restart, ms.toLong()) }

    private fun startRecognizer() {
        if (!running) return
        if (speaking) { if (tts?.isSpeaking == true) { scheduleRestart(500); return } else speaking = false }
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) { scheduleRestart(5000); return }
        if (!SpeechRecognizer.isRecognitionAvailable(this)) { scheduleRestart(8000); return }
        if (stt == null) stt = SpeechRecognizer.createSpeechRecognizer(this).also { it.setRecognitionListener(rl) }
        Bus.listening = isAwaiting(); Bus.state()
        try { stt?.startListening(recIntent) } catch (e: Exception) { scheduleRestart(1500) }
    }

    /** Ce que Jarvis vient d'entendre. */
    private fun handleHeard(t: String) {
        if (t.isBlank()) return
        if (awaitingConfirm) {
            val s = LocalBrain.normalize(t)
            val no = Regex("""\b(non|annule|annuler|refuse|pas du tout|stop|surtout pas)\b""").containsMatchIn(s)
            val yes = Regex("""\b(oui|ouais|yes|ok|d'accord|vas y|confirme|envoie|fais le|affirmatif|bien sur)\b""").containsMatchIn(s)
            if (yes || no) { val cb = confirmCb; confirmCb = null; awaitingConfirm = false; cb?.invoke(yes && !no) }
            return
        }
        val rest = LocalBrain.afterWake(t)
        if (rest != null && rest.isBlank()) { wake(); return }                       // « Jarvis » seul
        if (isAwaiting()) { misses = 0; submit(if (!rest.isNullOrBlank()) rest else t); return }
        if (rest == null) return                                                     // veille : sans « Jarvis », on ignore
        convActive = true; misses = 0                                                // « Jarvis + demande » : suite possible sans répéter
        submit(rest)
    }

    private fun wake() {
        convActive = true; misses = 0
        handler.post { if (overlayOk()) overlay?.show("J'écoute…", true, false) }
        Bus.state()
        speak("J'écoute.")
    }

    // ---------- Bulle façon Siri ----------
    private fun overlayOk() = !Bus.uiVisible && overlay?.canShow() == true
    private fun overlayShow(text: String?, listening: Boolean, thinking: Boolean) { if (overlayOk()) overlay?.show(text, listening, thinking) }
    private fun endConversationUi() { Bus.state(); if (overlayOk()) overlay?.hideLater(1200) }

    // ---------- Parole ----------
    private fun speak(sp: String, locale: Locale = Locale.FRANCE) {
        handler.post {
            speechQueue.clear()
            if (sp.isBlank()) { afterSpeech(); return@post }
            speechQueue.addAll(splitSpeech(sp, 2600))
            speaking = true; Bus.speaking = true; Bus.state()
            val engine = tts
            val languageStatus = engine?.isLanguageAvailable(locale) ?: TextToSpeech.LANG_NOT_SUPPORTED
            val selectedLocale = if (languageStatus >= TextToSpeech.LANG_AVAILABLE) locale else Locale.FRANCE
            if (locale.language == "bm" && selectedLocale.language != "bm") {
                Bus.post(Ev.Msg("La voix bambara n'est pas installée ou prise en charge par le moteur vocal de ce téléphone. Jarvis utilisera provisoirement la voix française.", false))
            }
            engine?.setLanguage(selectedLocale)
            engine?.setSpeechRate(prefs.getFloat("tts_rate", 1.0f).coerceIn(0.75f, if (selectedLocale.language == "bm") 0.78f else 0.90f))
            (getSystemService(Context.AUDIO_SERVICE) as AudioManager).requestAudioFocus(focusReq)
            speakNextChunk()
        }
    }

    /** Coupe uniquement aux limites de phrases ou de mots ; aucun caractère n'est abandonné. */
    private fun splitSpeech(value: String, limit: Int): List<String> {
        val text = value.trim()
        if (text.length <= limit) return listOf(text)
        val chunks = mutableListOf<String>()
        var start = 0
        while (start < text.length) {
            val endLimit = (start + limit).coerceAtMost(text.length)
            if (endLimit == text.length) {
                chunks += text.substring(start).trim()
                break
            }
            val sentenceEnd = text.lastIndexOfAny(charArrayOf('.', '!', '?', ';', ':', '\n'), endLimit - 1)
                .takeIf { it >= start + limit / 2 }
            val wordBoundary = text.lastIndexOf(' ', endLimit).takeIf { it > start }
            val boundary = sentenceEnd ?: wordBoundary
            if (boundary != null) {
                chunks += text.substring(start, boundary + if (sentenceEnd != null) 1 else 0).trim()
                start = boundary + 1
            } else {
                chunks += text.substring(start, endLimit).trim()
                start = endLimit
            }
            while (start < text.length && text[start].isWhitespace()) start++
        }
        return chunks.filter { it.isNotBlank() }
    }

    private fun speakNextChunk() {
        if (speechQueue.isEmpty()) {
            speaking = false
            afterSpeech()
            return
        }
        speaking = true
        Bus.speaking = true
        Bus.state()
        val next = speechQueue.removeFirst()
        val rc = tts?.speak(next, TextToSpeech.QUEUE_FLUSH, null, "jarvis_" + System.nanoTime())
        if (rc != TextToSpeech.SUCCESS) {
            speechQueue.clear()
            speaking = false
            afterSpeech()
        }
    }

    private fun afterSpeech() {
        try { (getSystemService(Context.AUDIO_SERVICE) as AudioManager).abandonAudioFocusRequest(focusReq) } catch (e: Exception) { }
        Bus.speaking = false; Bus.state()
        if (overlayOk()) { if (isAwaiting()) overlay?.state(true, false) else overlay?.hideLater(2200) }
        scheduleRestart(300)
    }

    private fun stopSpeaking() { speechQueue.clear(); tts?.stop(); speaking = false; afterSpeech() }

    private fun voiceConfirm(msg: String): Boolean {
        val latch = CountDownLatch(1)
        var result = false
        handler.post {
            confirmCb = { yes -> result = yes; latch.countDown() }
            awaitingConfirm = true
            speak(msg.replace("\n", " ") + " Dites oui ou non.")
        }
        latch.await(40, TimeUnit.SECONDS)
        handler.post { awaitingConfirm = false; confirmCb = null }
        return result
    }

    // ---------- Traitement d'une demande ----------
    private fun process(text: String) {
        cardsThisTurn = 0
        Bus.post(Ev.Msg(text, true))
        handler.post { overlayShow("« " + text.take(120) + " »", false, true) }
        val cmd = LocalBrain.afterWake(text)?.takeIf { it.isNotBlank() } ?: text
        if (LocalBrain.isStop(cmd)) { handler.post { stopSpeaking() }; return }
        Bus.thinking = true; Bus.state()
        val bye = LocalBrain.isGoodbye(cmd)
        val t = tools
        val storyRequest = StoryLibrary.request(cmd)
        val storyLocale = if (storyRequest?.language == StoryLibrary.BAMBARA) Locale.forLanguageTag("bm-ML") else Locale.FRANCE
        val onlineClient = client?.takeIf { isOnline() }
        val localAnswer: () -> String = {
            OfflineConversationEngine.respondMemory(cmd, this)
                ?: (if (t != null) LocalBrain.handle(cmd, t) else null)
                ?: OfflineConversationEngine.respond(cmd, this)
                ?: LocalBrain.HELP
        }
        val answer: String = when {
            bye -> "À bientôt."
            // Les commandes de mémoire restent locales : elles manipulent le stockage privé du téléphone.
            OfflineConversationEngine.respondMemory(cmd, this) != null ->
                OfflineConversationEngine.respondMemory(cmd, this)!!
            onlineClient != null -> {
                val prompt = storyRequest?.prompt ?: cmd
                val result = onlineClient.ask(prompt) { st -> Bus.post(Ev.Msg(st, false, true)) }
                if (result.startsWith("Erreur réseau")) localAnswer() else result
            }
            storyRequest != null -> StoryLibrary.offline(storyRequest)
            else -> localAnswer()
        }
        Bus.thinking = false; Bus.state()
        if (bye) handler.post { convActive = false; voiceMode = false; Bus.voiceMode = false; Bus.state() }

        // Le code n'est jamais écrit dans la conversation : fichier + carte copiable
        val blocks = fenceRe.findAll(answer).toList()
        var shown = answer
        for (b in blocks) shown = shown.replace(b.value, "")
        if (blocks.isNotEmpty() && shown.isBlank()) shown = "Voici le code, enregistré dans Téléchargements/Jarvis."
        reply(shown.trim(), if (storyRequest != null) storyLocale else Locale.FRANCE)
        for ((n, b) in blocks.withIndex()) {
            val code = b.groupValues[2].trimEnd()
            val fname = "code_${System.currentTimeMillis()}" + (if (blocks.size > 1) "_${n + 1}" else "") + "." + TextClean.extFor(b.groupValues[1])
            val uri = try { Services.saveToDownloads(this, fname, Services.mimeFor(fname), code.toByteArray()) } catch (e: Exception) { null }
            Bus.post(Ev.Code(fname, code, uri))
        }
    }

    private fun reply(t: String, locale: Locale = Locale.FRANCE) {
        val p = TextClean.plain(t)
        if (p.isBlank()) { handler.post { afterSpeech() }; return }
        if (TextClean.looksMath(p)) {
            if (cardsThisTurn == 0) { cardsThisTurn++; Bus.post(Ev.Card("CALCUL", p, true)) }
        } else Bus.post(Ev.Msg(t, false))
        handler.post { overlayShow(p, false, false) }
        speak(TextClean.speech(t), locale)
    }
}
