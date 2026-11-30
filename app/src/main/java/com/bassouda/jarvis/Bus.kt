package com.bassouda.jarvis

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/** Événements affichés dans la conversation (le service les émet, l'écran les dessine). */
sealed class Ev {
    class Msg(val text: String, val user: Boolean, val status: Boolean = false) : Ev()
    class Card(val title: String, val body: String, val math: Boolean) : Ev()
    class Code(val name: String, val code: String, val uri: Uri?) : Ev()
    class Pics(val srcs: List<String>) : Ev()
    class Video(val src: String) : Ev()
}

/** Pont entre le service Jarvis (qui tourne en arrière-plan) et l'écran de l'application. */
object Bus {
    private val log = ArrayList<Ev>()
    @Volatile var ui: ((Ev) -> Unit)? = null
    @Volatile var onState: (() -> Unit)? = null
    @Volatile var confirmUi: ((String) -> Boolean)? = null
    @Volatile var permUi: ((String) -> Boolean)? = null
    @Volatile var uiVisible = false
    @Volatile var thinking = false
    @Volatile var listening = false
    /** Niveau RMS indicatif fourni par Android SpeechRecognizer, non calibré en laboratoire. */
    @Volatile var micRmsDb: Float = -99f
    @Volatile var micLastAt: Long = 0L
    @Volatile var micStatus: String = "En attente du microphone"
    @Volatile var speaking = false
    @Volatile var standby = false          // le service écoute (veille « Jarvis »)
    @Volatile var voiceMode = false        // mode vocal permanent : on parle sans dire Jarvis

    fun post(e: Ev) {
        synchronized(log) { log.add(e); if (log.size > 300) log.removeAt(0) }
        ui?.invoke(e)
    }
    fun history(): List<Ev> = synchronized(log) { ArrayList(log) }
    fun state() { onState?.invoke() }
}

/** Réglages et clé API, chiffrés. */
object Store {
    private var p: SharedPreferences? = null
    @Synchronized fun get(ctx: Context): SharedPreferences {
        p?.let { return it }
        val c = ctx.applicationContext
        val mk = MasterKey.Builder(c).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build()
        val sp = EncryptedSharedPreferences.create(c, "jarvis_secure", mk,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM)
        p = sp
        return sp
    }
}
