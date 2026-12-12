package com.bassouda.jarvis

import android.Manifest
import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.IntentFilter
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.graphics.drawable.Icon
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.audiofx.LoudnessEnhancer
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
import java.io.File
import java.util.Locale
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * Le cerveau de Bassouda, qui tourne en arrière-plan comme Siri : écoute « Bassouda », répond à voix haute,
 * affiche une petite orbe en bas de l'écran, et continue même quand l'application est fermée.
 *
 * Modes d'écoute :
 *  - veille : on attend « Bassouda » ;
 *  - conversation : après « Bassouda », six secondes sans nouvelle parole ramènent à la veille ;
 *  - mode vocal permanent : touché sur l'orbe dans l'app, on parle sans jamais dire Bassouda.
 * Pendant que Bassouda parle, le micro est coupé ; quand il a fini, le micro se rallume.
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
    private var voicePlayer: MediaPlayer? = null
    private var voiceEnhancer: LoudnessEnhancer? = null
    private var ttsReady = false
    private var ttsUnavailable = false
    private var pendingSpeech: String? = null
    private var stt: SpeechRecognizer? = null
    // Sur Android 13+, un seul AudioRecord garde le microphone ouvert jusqu'à ARRÊTER.
    private var continuousMic: ContinuousMicInput? = null
    private var overlay: SiriOverlay? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var running = false
    // Verrouille les sessions pour empêcher deux startListening() simultanés.
    private var recognizerSessionActive = false
    private var voiceMode = false
    private var convActive = false
    private var speechStarted = false
    // Empêche de traiter deux fois le même mot de réveil (résultat partiel + final).
    private var wakeTriggeredForSegment = false
    private var lastMicUiUpdate = 0L
    private var speaking = false
    private var awaitingConfirm = false
    private var confirmCb: ((Boolean) -> Unit)? = null
    private var cardsThisTurn = 0
    private val restart = Runnable { startRecognizer() }

    /**
     * L'écran peut être verrouillé : la veille vocale continue dans le service de premier plan.
     * À l'extinction de l'écran, on conserve le recognizer et le verrou CPU partiel.
     * Au déverrouillage, on vérifie simplement que l'écoute est toujours active.
     */
    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> handler.post {
                    if (isListeningAllowed()) {
                        Bus.standby = !isAwaiting() && !speaking
                        applySettings()
                        Bus.state()
                        if (stt == null) startRecognizer()
                    }
                }
                Intent.ACTION_USER_PRESENT -> handler.post {
                    if (isListeningAllowed()) {
                        Bus.standby = !isAwaiting() && !speaking
                        applySettings()
                        if (stt == null) startRecognizer()
                    }
                }
            }
        }
    }

    private fun isScreenInteractive(): Boolean =
        (getSystemService(Context.POWER_SERVICE) as PowerManager).isInteractive

    private fun isDeviceUnlocked(): Boolean =
        !(getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager).isKeyguardLocked

    private fun isListeningAllowed(): Boolean =
        prefs.getBoolean("assistant_enabled", true) &&
            (prefs.getBoolean("bg_enabled", false) ||
                (Bus.uiVisible && prefs.getBoolean("ui_voice_enabled", true)))

    private fun releaseWakeLock() {
        wakeLock?.let { if (it.isHeld) it.release() }
        wakeLock = null
    }
    private val conversationTimeout = Runnable {
        if (running && convActive && !voiceMode && !awaitingConfirm && !speaking) {
            convActive = false
            speechStarted = false
            Bus.standby = true
            Bus.listening = false
            endConversationUi()
            // La session de reconnaissance en cours se termine seule ; on évite
            // de rappeler startListening() sur un recognizer encore occupé.
        }
    }
    private fun cancelConversationTimeout() { handler.removeCallbacks(conversationTimeout) }
    private fun scheduleConversationTimeout() {
        cancelConversationTimeout()
        if (running && convActive && !voiceMode && !awaitingConfirm && !speaking) {
            handler.postDelayed(conversationTimeout, 3000L)
        }
    }
    private val fenceRe = Regex("```([A-Za-z0-9+#_.-]*)[ \\t]*\\r?\\n(.*?)```", RegexOption.DOT_MATCHES_ALL)

    private val focusReq by lazy {
        AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()).build()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        instance = this
        prefs = Store.get(this)
        try { startAsForeground() } catch (e: Exception) { stopSelf(); return }
        running = true
        try {
            registerReceiver(screenReceiver, IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(Intent.ACTION_USER_PRESENT)
            }, Context.RECEIVER_NOT_EXPORTED)
        } catch (_: Exception) { }
        overlay = SiriOverlay(this) { handler.post { stopSpeaking() } }
        tts = TextToSpeech(this) { status ->
            handler.post {
                val engine = tts
                if (status == TextToSpeech.SUCCESS && engine != null) {
                    var languageStatus = engine.setLanguage(Locale.FRANCE)
                    if (languageStatus < TextToSpeech.LANG_AVAILABLE) {
                        languageStatus = engine.setLanguage(Locale.FRENCH)
                    }
                    engine.setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
                    engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(id: String?) {
                            handler.post {
                                speaking = true
                                Bus.listening = false
                                Bus.state()
                                if (android.os.Build.VERSION.SDK_INT >= 33) {
                                    // Garder AudioRecord ouvert, mais envoyer du silence pendant la voix TTS
                                    // pour éviter que Bassouda ne se réentende.
                                    continuousMic?.setMuted(true)
                                } else {
                                    recognizerSessionActive = false
                                    try { stt?.cancel() } catch (_: Exception) { }
                                }
                            }
                        }
                        override fun onDone(id: String?) {
                            handler.post {
                                speaking = false
                                continuousMic?.setMuted(false)
                                afterSpeech()
                            }
                        }
                        @Deprecated("API") override fun onError(id: String?) {
                            handler.post {
                                speaking = false
                                Bus.speaking = false
                                continuousMic?.setMuted(false)
                                Bus.post(Ev.Msg("La lecture vocale a échoué. Vérifiez le volume média et le moteur vocal Android.", false))
                                afterSpeech()
                            }
                        }
                        override fun onError(id: String?, errorCode: Int) {
                            handler.post {
                                speaking = false
                                Bus.speaking = false
                                continuousMic?.setMuted(false)
                                Bus.post(Ev.Msg("Erreur de synthèse vocale Android (code $errorCode).", false))
                                afterSpeech()
                            }
                        }
                    })
                    ttsReady = languageStatus >= TextToSpeech.LANG_AVAILABLE
                    ttsUnavailable = !ttsReady
                    if (ttsReady) {
                        pendingSpeech?.let { queued -> pendingSpeech = null; speak(queued) }
                    } else if (pendingSpeech != null) {
                        pendingSpeech = null
                        speaking = false
                        Bus.speaking = false
                        Bus.post(Ev.Msg("La voix française n'est pas disponible. Vérifiez ou installez les données vocales françaises dans les paramètres Android.", false))
                        afterSpeech()
                    }
                } else {
                    ttsUnavailable = true
                    if (pendingSpeech != null) {
                        pendingSpeech = null
                        speaking = false
                        Bus.speaking = false
                        Bus.post(Ev.Msg("Le moteur de synthèse vocale Android n'a pas démarré. Vérifiez ses paramètres.", false))
                        afterSpeech()
                    }
                }
            }
        }
        buildBrain()
        applySettings()
        Bus.standby = true; Bus.state()
        if (isListeningAllowed()) handler.post { startRecognizer() }
        else stopSelf()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!running) return START_NOT_STICKY
        when (intent?.action) {
            ACTION_STOP -> {
                // Arrêt général explicite : aucune relance depuis l'écran ou la notification.
                prefs.edit()
                    .putBoolean("assistant_enabled", false)
                    .putBoolean("bg_enabled", false)
                    .putBoolean("ui_voice_enabled", false)
                    .apply()
                handler.removeCallbacks(restart)
                recognizerSessionActive = false
                try { stt?.cancel() } catch (_: Exception) { }
                continuousMic?.stop()
                continuousMic = null
                try { tts?.stop() } catch (_: Exception) { }
                try { stopForeground(STOP_FOREGROUND_REMOVE) } catch (_: Exception) { }
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_RELOAD -> { buildBrain(); applySettings(); if (isListeningAllowed()) startRecognizer() }
        }
        if (!isListeningAllowed()) { stopSelf(); return START_NOT_STICKY }
        return START_STICKY
    }

    override fun onDestroy() {
        running = false
        try { unregisterReceiver(screenReceiver) } catch (_: Exception) { }
        instance = null
        handler.removeCallbacksAndMessages(null)
        recognizerSessionActive = false
        try { stt?.cancel() } catch (_: Exception) { }
        try { stt?.destroy() } catch (e: Exception) { }
        continuousMic?.stop()
        continuousMic = null
        try { stopForeground(STOP_FOREGROUND_REMOVE) } catch (_: Exception) { }
        try { tts?.shutdown() } catch (e: Exception) { }
        try { voicePlayer?.release() } catch (_: Exception) { }
        voicePlayer = null
        try { voiceEnhancer?.release() } catch (_: Exception) { }
        voiceEnhancer = null
        overlay?.hide()
        releaseWakeLock()
        Bus.standby = false; Bus.listening = false; Bus.speaking = false; Bus.thinking = false; Bus.voiceMode = false
        Bus.state()
        super.onDestroy()
    }

    private fun startAsForeground() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(NotificationChannel("jarvis", "Bassouda à l'écoute", NotificationManager.IMPORTANCE_LOW))
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val stopI = PendingIntent.getService(this, 1, Intent(this, JarvisService::class.java).setAction(ACTION_STOP), PendingIntent.FLAG_IMMUTABLE)
        val n = Notification.Builder(this, "jarvis")
            .setSmallIcon(R.drawable.ic_stat_jarvis)
            .setContentTitle("Bassouda est à l'écoute")
            .setContentText("Dites « Bassouda » · touchez pour ouvrir")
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
        client = if (key.isBlank()) null
                 else LlmClient(key, t, prefs.getString("groq_model", null)) { m -> prefs.edit().putString("groq_model", m).apply() }
    }

    private fun applySettings() {
        // Une veille en arrière-plan doit garder le CPU disponible même écran verrouillé.
        // Le verrou partiel est libéré dès que l'utilisateur désactive la veille.
        val want = isListeningAllowed() && (prefs.getBoolean("bg_enabled", false) || prefs.getBoolean("wakelock", false))
        if (want && wakeLock == null) {
            val wl = (getSystemService(Context.POWER_SERVICE) as PowerManager).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "jarvis:listen")
            wl.acquire()
            wakeLock = wl
        }
        if (!want) releaseWakeLock()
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
        handler.post {
            val am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val micGranted = checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
            val recognizerAvailable = SpeechRecognizer.isRecognitionAvailable(this)
            val mediaMax = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
            val mediaNow = am.getStreamVolume(AudioManager.STREAM_MUSIC)
            val micAge = if (Bus.micLastAt > 0L)
                android.os.SystemClock.elapsedRealtime() - Bus.micLastAt else Long.MAX_VALUE
            val micDetail = when {
                !micGranted -> "Permission refusée"
                !recognizerAvailable -> "Service de reconnaissance indisponible"
                micAge < 5000L -> "${Bus.micStatus} (${"%.1f".format(Locale.FRANCE, Bus.micRmsDb)} dB indicatifs)"
                else -> "Permission accordée ; en attente d'une parole pour mesurer le signal"
            }
            val report = buildString {
                append("DIAGNOSTIC DE BASSOUDA\n")
                append("Microphone : ").append(micDetail).append("\n")
                append("Reconnaissance française : ").append(if (recognizerAvailable) "disponible" else "indisponible").append("\n")
                append("Permission micro : ").append(if (micGranted) "accordée" else "refusée").append("\n")
                append("Synthèse vocale française : ").append(if (ttsReady) "prête" else if (ttsUnavailable) "indisponible" else "initialisation en cours").append("\n")
                append("Volume média : ").append(mediaNow).append("/").append(mediaMax).append("\n")
                append("Volume vocal Bassouda : ").append((prefs.getFloat("tts_volume", 1f) * 100).toInt()).append("%\n")
                append("Amplification audio : ").append(if (voiceEnhancer != null) "active" else "sera vérifiée à la lecture").append("\n")
                append("Écoute active : ").append(if (Bus.listening || Bus.standby || voiceMode) "oui" else "non")
            }
            Bus.post(Ev.Msg(report, false))
            val c = client
            if (c != null && isOnline()) {
                Bus.thinking = true
                Bus.state()
                Thread {
                    c.diagnose { Bus.post(Ev.Msg(it, false)) }
                    handler.post { Bus.thinking = false; Bus.state() }
                }.start()
            }
        }
    }

    /** Toucher l'orbe dans l'app : mode vocal permanent (on parle sans dire Bassouda), ou retour à la veille. */
    fun toggleVoiceMode() {
        handler.post {
            voiceMode = !voiceMode
            Bus.voiceMode = voiceMode
            convActive = false
            speechStarted = false
            cancelConversationTimeout()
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
            // Laisse Android choisir le moteur disponible : forcer le mode hors ligne
            // bloque la reconnaissance si aucun modèle français hors ligne n’est installé.
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
            // Android 13+ : le flux audio continu sera fourni par AudioRecord (EXTRA_AUDIO_SOURCE).
            // Sur les versions plus anciennes, SpeechRecognizer garde son fonctionnement classique.
            if (android.os.Build.VERSION.SDK_INT < 33) {
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 3000L)
            }
        }
    }

    private val rl = object : RecognitionListener {
        override fun onResults(b: Bundle) {
            // Résultat final d'une session classique (ou d'un moteur sans mode segmenté).
            processRecognitionSegment(b, sessionEnded = true)
        }
        @android.annotation.TargetApi(33)
        override fun onSegmentResults(segmentResults: Bundle) {
            // Android 13+ : chaque phrase est traitée sans fermer la session microphone.
            processRecognitionSegment(segmentResults, sessionEnded = false)
        }
        @android.annotation.TargetApi(33)
        override fun onEndOfSegmentedSession() {
            // Le moteur a réellement terminé la session continue : on peut alors la relancer.
            recognizerSessionActive = false
            Bus.listening = isAwaiting() && !speaking
            Bus.state()
            scheduleRestart(300)
        }
        override fun onError(e: Int) {
            recognizerSessionActive = false
            // Une session Android peut se terminer entre deux segments ; ne pas faire clignoter l'interface.
            Bus.listening = isAwaiting() && !speaking; Bus.state()
            if (speechStarted) {
                speechStarted = false
                scheduleConversationTimeout()
            }
            Bus.micStatus = when (e) {
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Permission microphone refusée"
                SpeechRecognizer.ERROR_AUDIO -> "Erreur du système audio"
                SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Micro occupé, nouvelle tentative"
                SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT, SpeechRecognizer.ERROR_SERVER ->
                    "Reconnaissance vocale indisponible (réseau Android)"
                SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Aucune parole reconnue"
                else -> "Écoute relancée après une erreur ($e)"
            }
            Bus.state()
            val slow = e == SpeechRecognizer.ERROR_NETWORK || e == SpeechRecognizer.ERROR_NETWORK_TIMEOUT || e == SpeechRecognizer.ERROR_SERVER ||
                e == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS
            scheduleRestart(if (slow) 4000 else if (e == SpeechRecognizer.ERROR_RECOGNIZER_BUSY) 1200 else 350)
        }
        override fun onReadyForSpeech(p: Bundle?) {
            wakeTriggeredForSegment = false
            Bus.micRmsDb = -99f
            Bus.micLastAt = 0L
            Bus.micStatus = "Microphone actif · en attente de parole"
            Bus.listening = isAwaiting()
            Bus.state()
        }
        override fun onBeginningOfSpeech() {
            if (isAwaiting()) {
                speechStarted = true
                cancelConversationTimeout()
            }
        }
        override fun onRmsChanged(v: Float) {
            if (!v.isFinite()) return
            val now = android.os.SystemClock.elapsedRealtime()
            // Lissage léger : évite que l'indicateur saute à chaque mesure.
            val previous = Bus.micRmsDb
            val smoothed = if (Bus.micLastAt > 0L && now - Bus.micLastAt < 1500L && previous.isFinite() && previous > -90f)
                previous * 0.65f + v * 0.35f else v
            Bus.micRmsDb = smoothed
            Bus.micLastAt = now
            Bus.micStatus = when {
                !speechStarted && smoothed < 3.0f -> "Microphone actif · silence"
                smoothed < 1.5f -> "Signal faible pendant la parole"
                smoothed < 6.0f -> "Signal moyen pendant la parole"
                else -> "Voix bien captée"
            }
            if (now - lastMicUiUpdate >= 500L) {
                lastMicUiUpdate = now
                Bus.state()
            }
        }
        override fun onBufferReceived(b: ByteArray?) {}
        override fun onEndOfSpeech() {}
        override fun onPartialResults(b: Bundle?) {
            val candidates = b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
            if (candidates.isNotEmpty()) cancelConversationTimeout()

            // Déclenche le réveil dès que le mot seul est reconnu, sans attendre
            // la fin du délai de silence du moteur Android.
            if (!wakeTriggeredForSegment && !isAwaiting() && !speaking &&
                candidates.any { candidate ->
                    val rest = LocalBrain.afterWake(candidate)
                    rest != null && rest.isBlank()
                }) {
                wakeTriggeredForSegment = true
                wake()
            }
        }
        override fun onEvent(t: Int, b: Bundle?) {}
    }

    /**
     * Traite un résultat vocal. Dans une session segmentée, sessionEnded=false :
     * le micro reste confié au même recognizer après chaque phrase.
     */
    private fun processRecognitionSegment(b: Bundle, sessionEnded: Boolean) {
        if (sessionEnded) recognizerSessionActive = false
        Bus.listening = isAwaiting() && !speaking
        Bus.state()
        val t = b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
        val hadSpeech = speechStarted
        val wakeAlreadyHandled = wakeTriggeredForSegment
        wakeTriggeredForSegment = false
        speechStarted = false
        if (t.isNotBlank()) cancelConversationTimeout()
        else if (hadSpeech) scheduleConversationTimeout()
        // Évite de traiter deux fois le mot de réveil déjà reconnu en résultat partiel.
        if (!wakeAlreadyHandled) handleHeard(t)
        if (sessionEnded) scheduleRestart(300)
    }

    private fun scheduleRestart(ms: Int) {
        handler.removeCallbacks(restart)
        if (running && isListeningAllowed() && !speaking) {
            handler.postDelayed(restart, ms.toLong())
        }
    }

    private fun startRecognizer() {
        if (!running || !isListeningAllowed()) {
            Bus.listening = false
            Bus.state()
            return
        }
        if (speaking) {
            if (tts?.isSpeaking == true || pendingSpeech != null || (!ttsReady && !ttsUnavailable)) {
                return
            } else speaking = false
        }
        if (recognizerSessionActive) return
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            Bus.micStatus = "Autorisation du microphone manquante"
            Bus.state()
            scheduleRestart(5000)
            return
        }
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            Bus.micStatus = "Reconnaissance vocale indisponible sur cet appareil"
            Bus.state()
            scheduleRestart(8000)
            return
        }
        if (stt == null) stt = SpeechRecognizer.createSpeechRecognizer(this).also { it.setRecognitionListener(rl) }
        Bus.listening = isAwaiting(); Bus.state()
        try {
            val request = Intent(recIntent)
            if (android.os.Build.VERSION.SDK_INT >= 33) {
                val mic = continuousMic ?: ContinuousMicInput().also { continuousMic = it }
                request.putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE, mic.openRecognitionSource())
                request.putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_CHANNEL_COUNT, 1)
                request.putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_ENCODING, android.media.AudioFormat.ENCODING_PCM_16BIT)
                request.putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_SAMPLING_RATE, ContinuousMicInput.SAMPLE_RATE)
                request.putExtra(RecognizerIntent.EXTRA_SEGMENTED_SESSION, RecognizerIntent.EXTRA_AUDIO_SOURCE)
                Bus.micStatus = "Microphone actif · flux continu"
            }
            recognizerSessionActive = true
            stt?.startListening(request)
        } catch (e: Exception) {
            recognizerSessionActive = false
            Bus.micStatus = "Impossible de démarrer l'écoute continue : ${e.message ?: "erreur audio"}"
            Bus.state()
            scheduleRestart(2000)
        }
    }

    /** Ce que Bassouda vient d'entendre. */
    private fun handleHeard(t: String) {
        if (t.isBlank()) return
        cancelConversationTimeout()
        speechStarted = false
        if (awaitingConfirm) {
            val s = LocalBrain.normalize(t)
            val no = Regex("""\b(non|annule|annuler|refuse|pas du tout|stop|surtout pas)\b""").containsMatchIn(s)
            val yes = Regex("""\b(oui|ouais|yes|ok|d'accord|vas y|confirme|envoie|fais le|affirmatif|bien sur)\b""").containsMatchIn(s)
            if (yes || no) { val cb = confirmCb; confirmCb = null; awaitingConfirm = false; cb?.invoke(yes && !no) }
            return
        }
        val rest = LocalBrain.afterWake(t)
        if (rest != null && rest.isBlank()) { wake(); return }                       // « Bassouda » seul
        if (isAwaiting()) { submit(if (!rest.isNullOrBlank()) rest else t); return }
        if (rest == null) return                                                     // veille : sans « Bassouda », on ignore
        convActive = true                                                           // « Bassouda + demande » : suite possible sans répéter
        Bus.standby = false
        submit(rest)
    }

    private fun wake() {
        cancelConversationTimeout()
        speechStarted = false
        convActive = true
        Bus.standby = false
        Bus.listening = false
        handler.post { if (overlayOk()) overlay?.show("J'écoute…", true, false) }
        Bus.state()
        speak("J'écoute.")
    }

    // ---------- Bulle façon Siri ----------
    private fun overlayOk() = !Bus.uiVisible && overlay?.canShow() == true
    private fun overlayShow(text: String?, listening: Boolean, thinking: Boolean) { if (overlayOk()) overlay?.show(text, listening, thinking) }
    private fun endConversationUi() { Bus.state(); if (overlayOk()) overlay?.hideLater(1200) }

    // ---------- Parole ----------
    private fun speak(sp: String) {
        handler.post {
            if (sp.isBlank()) { afterSpeech(); return@post }
            if (!ttsReady) {
                if (ttsUnavailable) {
                    Bus.post(Ev.Msg("La synthèse vocale n'est pas disponible. Vérifiez la voix française dans les paramètres Android.", false))
                    speaking = false; Bus.speaking = false; afterSpeech()
                } else {
                    pendingSpeech = sp
                    speaking = true; Bus.speaking = true; Bus.state()
                }
                return@post
            }
            val engine = tts
            if (engine == null) {
                ttsUnavailable = true
                Bus.post(Ev.Msg("Le moteur vocal Android est indisponible.", false))
                speaking = false; Bus.speaking = false; afterSpeech()
                return@post
            }

            // La parole est diffusée directement par Android : pas de fichier WAV intermédiaire.
            // Le niveau du microphone ne participe jamais au contrôle de cette lecture.
            speaking = true
            Bus.speaking = true
            Bus.state()
            engine.setSpeechRate(prefs.getFloat("tts_rate", 1.0f).coerceIn(0.75f, 1.35f))
            val voiceVolume = prefs.getFloat("tts_volume", 1.0f).coerceIn(0.0f, 1.0f)
            val speechParams = Bundle().apply {
                putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, voiceVolume)
            }
            (getSystemService(Context.AUDIO_SERVICE) as AudioManager).requestAudioFocus(focusReq)
            val utteranceId = "bassouda_speech_${System.currentTimeMillis()}"
            val rc = engine.speak(sp, TextToSpeech.QUEUE_FLUSH, speechParams, utteranceId)
            if (rc != TextToSpeech.SUCCESS) {
                speaking = false
                Bus.speaking = false
                Bus.post(Ev.Msg("Android n'a pas pu démarrer la lecture vocale (code $rc).", false))
                afterSpeech()
            }
        }
    }

    /**
     * Amplifie la voix synthétisée avant lecture sans modifier le volume général.
     */
    private fun startAmplifiedPlayback(file: File) {
        try {
            voicePlayer?.release()
            voiceEnhancer?.release()
            val player = MediaPlayer()
            voicePlayer = player
            player.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            player.setDataSource(file.absolutePath)
            player.setOnPreparedListener { readyPlayer ->
                try {
                    voiceEnhancer = LoudnessEnhancer(readyPlayer.audioSessionId).apply {
                        setTargetGain(1200)
                        enabled = true
                    }
                } catch (_: Exception) { }
                try { readyPlayer.start() } catch (_: Exception) {
                    speaking = false
                    afterSpeech()
                }
            }
            player.setOnCompletionListener {
                try { voiceEnhancer?.release() } catch (_: Exception) { }
                voiceEnhancer = null
                try { it.release() } catch (_: Exception) { }
                voicePlayer = null
                file.delete()
                speaking = false
                afterSpeech()
            }
            player.setOnErrorListener { mp, _, _ ->
                try { voiceEnhancer?.release() } catch (_: Exception) { }
                voiceEnhancer = null
                try { mp.release() } catch (_: Exception) { }
                voicePlayer = null
                file.delete()
                speaking = false
                Bus.post(Ev.Msg("La lecture audio amplifiée a échoué. Vérifiez le moteur vocal Android.", false))
                afterSpeech()
                true
            }
            player.prepareAsync()
        } catch (_: Exception) {
            try { voicePlayer?.release() } catch (_: Exception) { }
            voicePlayer = null
            file.delete()
            speaking = false
            Bus.post(Ev.Msg("Impossible de préparer la voix amplifiée. Vérifiez le moteur vocal Android.", false))
            afterSpeech()
        }
    }

    private fun afterSpeech() {
        try { (getSystemService(Context.AUDIO_SERVICE) as AudioManager).abandonAudioFocusRequest(focusReq) } catch (e: Exception) { }
        Bus.speaking = false
        Bus.listening = isAwaiting()
        Bus.state()
        if (overlayOk()) { if (isAwaiting()) overlay?.state(true, false) else overlay?.hideLater(2200) }
        if (convActive && !voiceMode && !awaitingConfirm) scheduleConversationTimeout()
        else cancelConversationTimeout()
        scheduleRestart(300)
    }

    private fun stopSpeaking() {
        continuousMic?.setMuted(false)
        tts?.stop()
        try { voicePlayer?.stop() } catch (_: Exception) { }
        try { voicePlayer?.release() } catch (_: Exception) { }
        voicePlayer = null
        try { voiceEnhancer?.release() } catch (_: Exception) { }
        voiceEnhancer = null
        cacheDir.listFiles()?.filter { it.name.startsWith("bassouda_file_") && it.extension == "wav" }?.forEach { it.delete() }
        speaking = false
        afterSpeech()
    }

    private fun voiceConfirm(msg: String): Boolean {
        val latch = CountDownLatch(1)
        var result = false
        handler.post {
            confirmCb = { yes -> result = yes; latch.countDown() }
            awaitingConfirm = true
            speak(msg.replace("\n", " ") + " Dites oui ou non.")
        }
        latch.await(40, TimeUnit.SECONDS)
        handler.post {
            awaitingConfirm = false
            confirmCb = null
            scheduleConversationTimeout()
        }
        return result
    }

    private fun handlePersonalMemoryCommand(command: String): String? {
        val text = command.trim()
        val store = try { PersonalMemoryStore(this) } catch (_: Exception) {
            return if (Regex("(?iu)^(?:retiens|mémorise|memorise)\\b").containsMatchIn(text))
                "Je ne peux pas accéder à la mémoire chiffrée sur cet appareil. Rien n'a été enregistré."
            else null
        }

        val remember = Regex("(?iu)^(?:retiens|mémorise|memorise)(?:-moi)?\\s+(?:que\\s+)?(.+)$").matchEntire(text)
        if (remember != null) {
            val value = remember.groupValues[1].trim().trimEnd('.', '!')
            if (value.isBlank()) return "Dis-moi précisément ce que tu veux que je retienne."
            return try {
                if (store.remember(value)) "C'est retenu dans ma mémoire privée : $value"
                else "Cette information est déjà dans ma mémoire, ou elle est vide."
            } catch (_: Exception) { "Je n'ai pas pu enregistrer cette information dans la mémoire chiffrée." }
        }

        if (Regex("(?iu)^(?:qu'as-tu retenu|que sais-tu de ce que j'ai mémorisé|montre ma mémoire|liste ma mémoire)$").matches(text)) {
            return try {
                val items = store.entries()
                if (items.isEmpty()) "Ma mémoire personnelle est vide."
                else "Voici ce que tu m'as demandé de retenir :\\n" + items.mapIndexed { i, item -> "${i + 1}. ${item.text}" }.joinToString("\\n")
            } catch (_: Exception) { "Je n'ai pas pu lire la mémoire chiffrée." }
        }

        if (Regex("(?iu)^(?:oublie tout|efface toute ma mémoire|oublie tout ce que tu as mémorisé)$").matches(text)) {
            return try {
                if (store.clear()) "Toutes les informations de ma mémoire personnelle ont été effacées."
                else "Je n'ai pas pu effacer la mémoire."
            } catch (_: Exception) { "Je n'ai pas pu effacer la mémoire chiffrée." }
        }

        val forget = Regex("(?iu)^oublie\\s+(.+)$").matchEntire(text)
        if (forget != null) {
            val query = forget.groupValues[1].trim().trimEnd('.', '!')
            return try {
                val count = store.forget(query)
                if (count == 0) "Je n'ai trouvé aucune information correspondante dans ma mémoire."
                else "J'ai effacé $count information(s) correspondante(s) de ma mémoire."
            } catch (_: Exception) { "Je n'ai pas pu modifier la mémoire chiffrée." }
        }
        return null
    }

    // ---------- Traitement d'une demande ----------
    private fun process(text: String) {
        cardsThisTurn = 0
        Bus.post(Ev.Msg(text, true))
        handler.post { overlayShow("« " + text.take(120) + " »", false, true) }
        val cmd = LocalBrain.afterWake(text)?.takeIf { it.isNotBlank() } ?: text
        val memoryAnswer = handlePersonalMemoryCommand(cmd)
        if (LocalBrain.isStop(cmd)) { handler.post { stopSpeaking() }; return }
        Bus.thinking = true; Bus.state()
        val bye = LocalBrain.isGoodbye(cmd)
        val storyAnswer = OfflineStoryLibrary.respond(cmd)
        val t = tools
        var learningMode = "offline"
        val answer: String = memoryAnswer ?: when {
            bye -> "À bientôt."
            storyAnswer != null -> storyAnswer
            t == null -> LocalBrain.handleStudyOnly(cmd) ?: LocalBrain.unknownReply(cmd)
            else -> {
                val c = client
                if (c != null && isOnline()) {
                    // L'heure et la date réelles du téléphone sont des fonctions locales déterministes.
                    val deviceAnswer = LocalBrain.quickDevice(cmd, t)
                    if (deviceAnswer != null) deviceAnswer else {
                        // Toutes les autres questions passent à Groq ; pas de filtrage par mots-clés.
                        val onlineAnswer = c.ask(cmd) { st -> Bus.post(Ev.Msg(st, false, true)) }
                        if (onlineAnswer.startsWith("Erreur réseau") || onlineAnswer.startsWith("Erreur Groq")) {
                            LocalBrain.handle(cmd, t) ?: LocalBrain.unknownReply(cmd)
                        } else {
                            learningMode = "groq"
                            onlineAnswer
                        }
                    }
                } else {
                    // Hors ligne : réutiliser le dernier sujet connu pour comprendre les relances.
                    val previousTopic = prefs.getString("offline_dialogue_topic", null)
                    val offlineInput = OfflineDialogueEngine.prepare(cmd, previousTopic)
                    val offlineAnswer = LocalBrain.handle(offlineInput, t)
                        ?: LocalBrain.unknownReply(offlineInput)
                    val nextTopic = OfflineDialogueEngine.topicAfter(offlineInput, offlineAnswer, previousTopic)
                    if (!nextTopic.isNullOrBlank() && nextTopic != previousTopic) {
                        prefs.edit().putString("offline_dialogue_topic", nextTopic).apply()
                    }
                    offlineAnswer
                }
            }
        }
        // Collecte facultative des échanges des deux moteurs. Les phrases restent privées
        // et ne deviennent jamais des notions validées sans relecture humaine.
        if (memoryAnswer == null && prefs.getBoolean("learning_capture_enabled", false) &&
            answer.isNotBlank() && !answer.startsWith("Erreur réseau") && !answer.startsWith("Erreur Groq")) {
            try { ConversationLearningStore(this).record(cmd, answer, learningMode) }
            catch (_: Exception) { Bus.post(Ev.Msg("Impossible d’enregistrer cet échange pour l’apprentissage.", false, true)) }
        }
        Bus.thinking = false; Bus.state()
        if (bye) handler.post {
            convActive = false; voiceMode = false; speechStarted = false
            Bus.voiceMode = false
            cancelConversationTimeout()
            Bus.state()
        }

        // Le code n'est jamais écrit dans la conversation : fichier + carte copiable
        val blocks = fenceRe.findAll(answer).toList()
        var shown = answer
        for (b in blocks) shown = shown.replace(b.value, "")
        if (blocks.isNotEmpty() && shown.isBlank()) shown = "Voici le code, enregistré dans Téléchargements/Bassouda."
        reply(shown.trim())
        for ((n, b) in blocks.withIndex()) {
            val code = b.groupValues[2].trimEnd()
            val fname = "code_${System.currentTimeMillis()}" + (if (blocks.size > 1) "_${n + 1}" else "") + "." + TextClean.extFor(b.groupValues[1])
            val uri = try { Services.saveToDownloads(this, fname, Services.mimeFor(fname), code.toByteArray()) } catch (e: Exception) { null }
            Bus.post(Ev.Code(fname, code, uri))
        }
    }

    private fun reply(t: String) {
        val p = TextClean.plain(t)
        if (p.isBlank()) { handler.post { afterSpeech() }; return }
        if (TextClean.looksMath(p)) {
            if (cardsThisTurn == 0) { cardsThisTurn++; Bus.post(Ev.Card("CALCUL", p, true)) }
        } else Bus.post(Ev.Msg(t, false))
        handler.post { overlayShow(p, false, false) }
        speak(TextClean.speech(t).take(900))
    }
}
