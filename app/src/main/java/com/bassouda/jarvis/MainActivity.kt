package com.bassouda.jarvis

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.app.Dialog
import android.app.role.RoleManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.PowerManager
import android.provider.Settings
import android.text.InputType
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.method.LinkMovementMethod
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import android.text.util.Linkify
import android.view.Gravity
import android.view.View
import android.view.ViewOutlineProvider
import android.view.WindowInsets
import android.widget.*
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * L'écran de Bassouda. Le cerveau tourne dans JarvisService (arrière-plan) ; cet écran affiche la conversation,
 * les réglages, et le cœur de l'orbe qui active le mode vocal permanent.
 */
class MainActivity : Activity() {
    private val bg = Color.rgb(7, 11, 24)
    private lateinit var prefs: SharedPreferences
    private lateinit var feed: LinearLayout
    private lateinit var scroll: ScrollView
    private lateinit var orb: OrbView
    private lateinit var input: EditText
    private lateinit var mode: TextView
    private var screen = 0                       // 0 clé, 1 principal, 2 réglages, 3 apprentissage
    private val learningExportRequest = 42
    private val learningConceptExportRequest = 43

    private val permLatches = HashMap<Int, CountDownLatch>()
    private var permCounter = 100

    override fun onCreate(s: Bundle?) {
        super.onCreate(s)
        prefs = Store.get(this)
        // Activation initiale demandée : veille vocale en arrière-plan activée une seule fois.
        // L'utilisateur peut ensuite la désactiver depuis les réglages sans qu'elle se réactive.
        if (!prefs.getBoolean("bg_default_v1_applied", false)) {
            prefs.edit().putBoolean("bg_enabled", true).putBoolean("bg_default_v1_applied", true).apply()
        }
        prefs.edit().remove("api_key").remove("or_key").apply()
        val ask = ArrayList<String>()
        ask.add(Manifest.permission.RECORD_AUDIO)
        if (Build.VERSION.SDK_INT >= 33) ask.add(Manifest.permission.POST_NOTIFICATIONS)
        ask.add(Manifest.permission.CALL_PHONE); ask.add(Manifest.permission.READ_CONTACTS)
        requestPermissions(ask.toTypedArray(), 1)
        val g = prefs.getString("groq_key", "") ?: ""
        if (g.isBlank() && !prefs.getBoolean("offline_only", false)) showKeyScreen()
        else if (!prefs.getBoolean("setup_done", false)) showSettings() else showMain()
    }

    override fun onStart() {
        super.onStart()
        Bus.uiVisible = true
        prefs.edit().putBoolean("ui_voice_enabled",
            screen == 1 && prefs.getBoolean("assistant_enabled", true)).apply()
        Bus.ui = { ev -> runOnUiThread { if (screen == 1) render(ev, false) } }
        Bus.onState = { runOnUiThread { applyState() } }
        Bus.confirmUi = { confirmAction(it) }
        Bus.permUi = { ensurePermission(it) }
        if (screen == 1) { renderAll(); applyState() }
        ensureService()
    }

    override fun onResume() {
        super.onResume()
        if (screen == 2) showSettings() else if (screen == 1) applyState()
    }

    override fun onStop() {
        Bus.uiVisible = false; Bus.ui = null; Bus.onState = null; Bus.confirmUi = null; Bus.permUi = null
        prefs.edit().putBoolean("ui_voice_enabled", false).apply()
        if (!prefs.getBoolean("assistant_enabled", true) || !prefs.getBoolean("bg_enabled", false)) {
            JarvisService.stop(this)
        }
        super.onStop()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        permLatches.remove(requestCode)?.countDown()
        if (requestCode == 1 || requestCode == 7) { ensureService(); if (screen == 2) showSettings() }
    }

    private fun ensureService() {
        val assistantEnabled = prefs.getBoolean("assistant_enabled", true)
        val shouldListen = assistantEnabled && (screen == 1 || prefs.getBoolean("bg_enabled", false))
        if (shouldListen && checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            try { JarvisService.start(this) } catch (e: Exception) { }
        } else {
            JarvisService.stop(this)
        }
    }

    /** Appelé depuis un thread d'action : demande une autorisation Android et attend la réponse. */
    private fun ensurePermission(p: String): Boolean {
        if (checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED) return true
        val code = permCounter++
        val latch = CountDownLatch(1)
        permLatches[code] = latch
        runOnUiThread { requestPermissions(arrayOf(p), code) }
        latch.await(45, TimeUnit.SECONDS)
        return checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED
    }

    /** Fenêtre « Autoriser / Refuser » pour les actions sensibles. Appelée depuis un thread d'action. */
    private fun confirmAction(msg: String): Boolean {
        val latch = CountDownLatch(1)
        var ok = false
        runOnUiThread {
            AlertDialog.Builder(this).setTitle("Autorisation").setMessage(msg)
                .setPositiveButton("Autoriser") { _, _ -> ok = true; latch.countDown() }
                .setNegativeButton("Refuser") { _, _ -> latch.countDown() }
                .setOnCancelListener { latch.countDown() }
                .show()
        }
        latch.await(60, TimeUnit.SECONDS)
        return ok
    }

    // ---------- Outils d'interface (tout est arrondi : capsules et cercles) ----------
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun isOnline(): Boolean {
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val c = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        return c.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    private fun root(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(Color.rgb(16, 32, 68), bg, Color.rgb(24, 12, 48)))
        setOnApplyWindowInsetsListener { v, i ->
            val b = i.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.ime())
            v.setPadding(b.left, b.top, b.right, b.bottom); i
        }
    }

    private fun capsule(fill: Int, stroke: Int, sw: Float = 1.2f) = GradientDrawable().apply {
        cornerRadius = dp(200).toFloat()
        orientation = GradientDrawable.Orientation.TL_BR
        colors = intArrayOf(fill, if (Color.alpha(fill) == 255) Color.rgb(99, 102, 241) else Color.argb(Color.alpha(fill), 30, 27, 75))
        setStroke((sw * resources.displayMetrics.density).toInt().coerceAtLeast(1), stroke)
    }

    private fun bubbleShape(fill: Int, stroke: Int) = GradientDrawable().apply {
        cornerRadius = dp(26).toFloat(); orientation = GradientDrawable.Orientation.TL_BR
        colors = intArrayOf(fill, Color.argb(Color.alpha(fill), 30, 27, 75)); setStroke(dp(1), stroke)
    }

    private fun clipCapsule(v: View) {
        v.outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, o: Outline) { o.setRoundRect(0, 0, view.width, view.height, view.height / 2f) }
        }
        v.clipToOutline = true
    }

    private fun field(hint: String, password: Boolean = false) = EditText(this).apply {
        this.hint = hint; setHintTextColor(Color.argb(140, 150, 200, 205)); setTextColor(Color.WHITE)
        background = capsule(Color.argb(215, 4, 26, 30), Color.argb(190, 43, 224, 232), 1.5f)
        setPadding(dp(22), dp(13), dp(22), dp(13)); textSize = 15f
        if (password) inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        clipCapsule(this)
    }

    private fun chip(t: String, selected: Boolean = false, f: () -> Unit) = TextView(this).apply {
        text = t; textSize = 11f; typeface = Typeface.MONOSPACE
        letterSpacing = 0.08f; gravity = Gravity.CENTER
        setPadding(dp(14), dp(7), dp(14), dp(7))
        if (selected) { setTextColor(Color.rgb(2, 20, 24)); background = capsule(CYAN, CYAN, 1f) }
        else { setTextColor(Color.argb(220, 130, 215, 225)); background = capsule(Color.argb(120, 4, 26, 30), Color.argb(110, 43, 224, 232), 1f) }
        setOnClickListener { f() }
        layoutParams = LinearLayout.LayoutParams(-2, -2).apply { marginStart = dp(4); marginEnd = dp(4) }
    }

    private fun launch(i: Intent) {
        try { startActivity(i) } catch (e: Exception) { Toast.makeText(this, "Réglage indisponible sur ce téléphone", Toast.LENGTH_SHORT).show() }
    }

    private fun requestDefaultAssistant() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            Toast.makeText(this, "Cette fonction nécessite Android 10 ou plus récent", Toast.LENGTH_LONG).show()
            return
        }
        val roles = getSystemService(RoleManager::class.java)
        if (roles == null || !roles.isRoleAvailable(RoleManager.ROLE_ASSISTANT)) {
            Toast.makeText(this, "Le rôle Assistant n'est pas disponible sur cette version Android", Toast.LENGTH_LONG).show()
            return
        }
        if (roles.isRoleHeld(RoleManager.ROLE_ASSISTANT)) {
            Toast.makeText(this, "Bassouda est déjà l'assistant par défaut", Toast.LENGTH_SHORT).show()
            return
        }
        try {
            startActivityForResult(roles.createRequestRoleIntent(RoleManager.ROLE_ASSISTANT), 42)
        } catch (_: Exception) {
            Toast.makeText(this, "Impossible d'ouvrir le choix de l'assistant Android", Toast.LENGTH_LONG).show()
        }
    }

    // ---------- Écran de la clé Groq ----------
    private fun showKeyScreen() {
        screen = 0
        val r = root()
        r.addView(HudHeaderView(this), LinearLayout.LayoutParams(-1, dp(96)))
        r.addView(OrbView(this), LinearLayout.LayoutParams(-1, 0, 1f))
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(24), 0, dp(24), dp(16)) }
        box.addView(TextView(this).apply {
            text = "CLÉ API GROQ"; setTextColor(CYAN); textSize = 16f; letterSpacing = 0.2f
            typeface = Typeface.MONOSPACE; gravity = Gravity.CENTER; setPadding(0, 0, 0, dp(6))
        })
        box.addView(TextView(this).apply {
            text = "Collez votre clé pour activer Bassouda."; setTextColor(Color.argb(200, 170, 205, 210))
            gravity = Gravity.CENTER; textSize = 13f; setPadding(0, 0, 0, dp(12))
        })
        val et = field("gsk_...", true).apply { setText(prefs.getString("groq_key", "") ?: "") }
        box.addView(et)
        val more = listOf("groq_key2", "groq_key3").mapIndexed { i, n ->
            field("Clé ${i + 2} (facultative)", true).apply { setText(prefs.getString(n, "") ?: "") }.also { box.addView(it) }
        }
        box.addView(TextView(this).apply {
            text = "ACTIVER"; gravity = Gravity.CENTER; setTextColor(Color.rgb(2, 20, 24)); textSize = 15f
            typeface = Typeface.DEFAULT_BOLD; letterSpacing = 0.2f; background = capsule(CYAN, CYAN)
            setOnClickListener {
                val k = et.text.toString().trim()
                if (!k.startsWith("gsk_") || k.length < 20) Toast.makeText(this@MainActivity, "Clé Groq invalide (elle commence par gsk_)", Toast.LENGTH_LONG).show()
                else {
                    prefs.edit().putString("groq_key2", more[0].text.toString().trim()).putString("groq_key3", more[1].text.toString().trim()).putString("groq_key", k).putBoolean("offline_only", false).remove("groq_model").apply()
                    JarvisService.instance?.reloadSettings()
                    if (!prefs.getBoolean("setup_done", false)) showSettings() else showMain()
                }
            }
            layoutParams = LinearLayout.LayoutParams(-1, dp(52)).apply { topMargin = dp(14) }
        })
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER; setPadding(0, dp(12), 0, 0) }
        row.addView(chip("OBTENIR UNE CLÉ") { launch(Intent(Intent.ACTION_VIEW, Uri.parse("https://console.groq.com/keys"))) })
        row.addView(chip("SANS CLÉ (HORS LIGNE)") {
            prefs.edit().putBoolean("offline_only", true).apply()
            JarvisService.instance?.reloadSettings()
            if (!prefs.getBoolean("setup_done", false)) showSettings() else showMain()
        })
        box.addView(row)
        r.addView(ScrollView(this).apply { addView(box) }, LinearLayout.LayoutParams(-1, 0, 1.4f))
        setContentView(r)
    }

    // ---------- Réglages : tout ce qu'il faut pour que Bassouda réponde partout, comme Siri ----------
    private fun granted(vararg p: String) = p.all { checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }
    private fun reqPerms(vararg p: String) { requestPermissions(p.toList().toTypedArray(), 7) }

    private fun settingRow(title: String, desc: String, ok: Boolean, action: String, okLabel: String = "✔ OK", onClick: () -> Unit): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(18), dp(10), dp(10), dp(10))
            background = capsule(Color.argb(150, 4, 26, 30), if (ok) Color.argb(160, 43, 224, 232) else Color.argb(200, 255, 170, 60), 1.2f)
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) }
        }
        val txt = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        txt.addView(TextView(this).apply { text = title; setTextColor(Color.WHITE); textSize = 14f; typeface = Typeface.DEFAULT_BOLD })
        txt.addView(TextView(this).apply { text = desc; setTextColor(Color.argb(190, 150, 200, 205)); textSize = 11f })
        row.addView(txt, LinearLayout.LayoutParams(0, -2, 1f))
        row.addView(TextView(this).apply {
            text = if (ok) okLabel else action
            setTextColor(if (ok) CYAN else Color.rgb(2, 20, 24)); textSize = 11f; typeface = Typeface.MONOSPACE; letterSpacing = 0.08f
            gravity = Gravity.CENTER; setPadding(dp(14), dp(8), dp(14), dp(8))
            background = if (ok) capsule(Color.argb(60, 43, 224, 232), Color.argb(120, 43, 224, 232), 1f) else capsule(CYAN, CYAN, 1f)
            setOnClickListener { onClick() }
        })
        return row
    }

    private fun toggleRow(title: String, desc: String, key: String, def: Boolean): View {
        val on = prefs.getBoolean(key, def)
        return settingRow(title, desc, on, "OFF", "✔ ON") {
            prefs.edit().putBoolean(key, !on).apply()
            JarvisService.instance?.reloadSettings()
            ensureService()
            showSettings()
        }
    }

    private fun showSettings() {
        screen = 2
        prefs.edit().putBoolean("ui_voice_enabled", false).apply()
        ensureService()
        val r = root()
        r.addView(HudHeaderView(this), LinearLayout.LayoutParams(-1, dp(96)))
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(10), dp(16), dp(20)) }
        box.addView(TextView(this).apply {
            text = "RÉGLAGES"; setTextColor(CYAN); textSize = 15f; letterSpacing = 0.2f; typeface = Typeface.MONOSPACE; setPadding(dp(6), 0, 0, dp(2))
        })
        box.addView(TextView(this).apply {
            text = "L'écoute en arrière-plan reste active avec l'écran verrouillé tant que l'option est activée et que Android autorise le service."
            setTextColor(Color.argb(200, 170, 205, 210)); textSize = 12f; setPadding(dp(6), 0, dp(6), dp(10))
        })
        box.addView(settingRow("Micro", "Pour vous entendre", granted(Manifest.permission.RECORD_AUDIO), "ACTIVER") { reqPerms(Manifest.permission.RECORD_AUDIO) })
        box.addView(settingRow("Reconnaissance vocale française", "Ouvre les paramètres du moteur vocal Android. Ce bouton ne télécharge pas lui-même un modèle français.", false, "PARAMÈTRES") {
            try {
                startActivity(Intent(Settings.ACTION_VOICE_INPUT_SETTINGS))
            } catch (_: Exception) {
                try { startActivity(Intent(Settings.ACTION_SETTINGS)) }
                catch (_: Exception) { Toast.makeText(this, "Réglages vocaux indisponibles sur cet appareil", Toast.LENGTH_LONG).show() }
            }
        })
        box.addView(settingRow("Bassouda comme assistant par défaut", "Permet de lancer Bassouda avec le geste ou le bouton Assistant Android. Cela n'active pas à lui seul l'écoute permanente du mot de réveil.", false, "CHOISIR") {
            requestDefaultAssistant()
        })
        if (Build.VERSION.SDK_INT >= 33)
            box.addView(settingRow("Notifications", "Affiche que Bassouda est à l'écoute", granted(Manifest.permission.POST_NOTIFICATIONS), "ACTIVER") { reqPerms(Manifest.permission.POST_NOTIFICATIONS) })
        box.addView(settingRow("Bulle Bassouda par-dessus les apps", "Petite orbe en bas de l'écran, comme Siri", Settings.canDrawOverlays(this), "ACTIVER") {
            launch(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
        })
        box.addView(settingRow("Batterie sans restriction", "Garde l'écoute en arrière-plan",
            (getSystemService(Context.POWER_SERVICE) as PowerManager).isIgnoringBatteryOptimizations(packageName), "ACTIVER") {
            launch(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName")))
        })
        box.addView(settingRow("Accessibilité", "Lire l'écran, toucher, écrire à votre place", JarvisAccessibilityService.instance != null, "ACTIVER") {
            launch(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        })
        box.addView(settingRow("Tous les fichiers", "Chercher PDF, photos, documents", Environment.isExternalStorageManager(), "ACTIVER") {
            try { startActivity(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:$packageName"))) }
            catch (e: Exception) { launch(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)) }
        })
        val bundle = arrayOf(Manifest.permission.READ_CONTACTS, Manifest.permission.CALL_PHONE, Manifest.permission.SEND_SMS,
            Manifest.permission.READ_SMS, Manifest.permission.READ_CALENDAR, Manifest.permission.ACCESS_FINE_LOCATION)
        box.addView(settingRow("Contacts, appels, SMS, agenda, position", "Pour appeler, écrire, lire l'agenda, la météo ici",
            granted(*bundle), "ACTIVER") { reqPerms(*bundle) })
        box.addView(settingRow("Modifier les réglages système", "Luminosité", Settings.System.canWrite(this), "ACTIVER") {
            launch(Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:$packageName")))
        })
        box.addView(toggleRow("Écoute en arrière-plan", "Activée par défaut : dites « Jarvis » ou « Bassouda » même lorsque l'écran est éteint et le téléphone verrouillé. Le voyant vert Android reste visible pendant l'accès au micro. Désactivez cette option pour arrêter la veille vocale.", "bg_enabled", true))
        box.addView(toggleRow("Collecte pour entraîner mon IA", "Enregistre localement les échanges Groq ET hors ligne. Jarvis repère les notions explicites, mais aucune donnée ne devient connaissance validée ou entraînement sans relecture.", "learning_capture_enabled", false))
        val learningActions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER; setPadding(0, dp(5), 0, dp(8)) }
        learningActions.addView(chip("MON APPRENTISSAGE") { showLearningDashboard() })
        box.addView(learningActions)
        box.addView(toggleRow("Maintenir le processeur actif", "Option avancée ; l'écoute est suspendue lorsque l'écran s'éteint.", "wakelock", false))
        box.addView(TextView(this).apply {
            text = "Les sons et notifications normaux du téléphone restent inchangés."
            setTextColor(Color.argb(165, 170, 205, 210)); textSize = 11f
            setPadding(dp(8), dp(4), dp(8), dp(8))
        })

        val rate = prefs.getFloat("tts_rate", 1.0f)
        box.addView(TextView(this).apply {
            text = "VITESSE DE LA VOIX"; setTextColor(Color.argb(200, 130, 215, 225)); textSize = 11f; typeface = Typeface.MONOSPACE
            letterSpacing = 0.15f; setPadding(dp(8), dp(8), 0, dp(4))
        })
        val speed = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        for ((label, v) in listOf("LENTE" to 0.85f, "NORMALE" to 1.0f, "RAPIDE" to 1.2f)) {
            speed.addView(chip(label, Math.abs(rate - v) < 0.01f) { prefs.edit().putFloat("tts_rate", v).apply(); showSettings() })
        }
        box.addView(speed)

        // Volume de synthèse vocale : indépendant du réglage de vitesse.
        val savedVolume = (prefs.getFloat("tts_volume", 1.0f) * 100f).toInt().coerceIn(0, 100)
        val volumeHeader = TextView(this).apply {
            text = "VOLUME DE LA VOIX : $savedVolume %"
            setTextColor(Color.argb(200, 130, 215, 225)); textSize = 11f
            typeface = Typeface.MONOSPACE; letterSpacing = 0.15f
            setPadding(dp(8), dp(14), 0, dp(4))
        }
        box.addView(volumeHeader)
        val volumeSeek = SeekBar(this).apply {
            max = 100
            progress = savedVolume
            contentDescription = "Volume de la voix de Bassouda"
            setPadding(dp(8), 0, dp(8), 0)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    prefs.edit().putFloat("tts_volume", progress / 100f).apply()
                    volumeHeader.text = "VOLUME DE LA VOIX : $progress %"
                }
                override fun onStartTrackingTouch(seekBar: SeekBar?) {}
                override fun onStopTrackingTouch(seekBar: SeekBar?) {}
            })
        }
        box.addView(volumeSeek, LinearLayout.LayoutParams(-1, dp(48)))
        box.addView(TextView(this).apply {
            text = "Diminuez pour une voix plus douce ; augmentez pour une voix plus forte. Le volume général du téléphone reste aussi actif."
            setTextColor(Color.argb(165, 170, 205, 210)); textSize = 11f
            setPadding(dp(8), 0, dp(8), dp(4))
        })

        val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER; setPadding(0, dp(14), 0, dp(6)) }
        actions.addView(chip("✦ STUDIO", true) { launch(Intent(this, StudioActivity::class.java)) })
        actions.addView(chip("CLÉ API") { showKeyScreen() })
        actions.addView(chip("TEST") { prefs.edit().putBoolean("setup_done", true).apply(); showMain(); JarvisService.instance?.diagnose() })
        box.addView(actions)
        box.addView(TextView(this).apply {
            text = "TERMINER"; gravity = Gravity.CENTER; setTextColor(Color.rgb(2, 20, 24)); textSize = 15f
            typeface = Typeface.DEFAULT_BOLD; letterSpacing = 0.2f; background = capsule(CYAN, CYAN)
            setOnClickListener { prefs.edit().putBoolean("setup_done", true).apply(); showMain() }
            layoutParams = LinearLayout.LayoutParams(-1, dp(52)).apply { topMargin = dp(6) }
        })
        r.addView(ScrollView(this).apply { addView(box) }, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(r)
    }

    // ---------- Tableau de bord d'apprentissage ----------
    private fun addLearningProgress(parent: LinearLayout, title: String, value: Int, total: Int, detail: String) {
        val percent = if (total <= 0) 0 else ((value * 100f) / total).toInt().coerceIn(0, 100)
        parent.addView(TextView(this).apply {
            text = "$title : $percent %  ($value / $total)"
            setTextColor(Color.rgb(185, 235, 238)); textSize = 12f
            typeface = Typeface.MONOSPACE; setPadding(0, dp(10), 0, dp(4))
        })
        val bar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100; progress = percent
            progressTintList = android.content.res.ColorStateList.valueOf(CYAN)
            progressBackgroundTintList = android.content.res.ColorStateList.valueOf(Color.argb(70, 130, 180, 190))
        }
        parent.addView(bar, LinearLayout.LayoutParams(-1, dp(10)).apply { bottomMargin = dp(4) })
        parent.addView(TextView(this).apply {
            text = detail; setTextColor(Color.argb(175, 170, 205, 210)); textSize = 11f
            setPadding(0, 0, 0, dp(3))
        })
    }

    private fun showLearningDashboard() {
        screen = 3
        prefs.edit().putBoolean("ui_voice_enabled", false).apply()
        val store = ConversationLearningStore(this)
        val stats = store.stats()
        val bySubject = store.validatedConceptsBySubject()
        val domains = listOf(
            "langues" to "LANGUES / VOCABULAIRE",
            "mathématiques" to "MATHÉMATIQUES",
            "physique" to "PHYSIQUE",
            "chimie" to "CHIMIE",
            "biologie" to "BIOLOGIE",
            "informatique" to "INFORMATIQUE",
            "général" to "CONNAISSANCES GÉNÉRALES"
        )
        val targetPerDomain = 50
        val targetTotal = targetPerDomain * domains.size
        val covered = domains.sumOf { minOf(bySubject[it.first] ?: 0, targetPerDomain) }
        val r = root()
        r.addView(HudHeaderView(this), LinearLayout.LayoutParams(-1, dp(96)))
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(12), dp(16), dp(22))
        }
        content.addView(TextView(this).apply {
            text = "CARTE GLOBALE DES CONNAISSANCES"
            setTextColor(CYAN); textSize = 15f; typeface = Typeface.MONOSPACE
            setPadding(dp(4), 0, 0, dp(8))
        })
        content.addView(TextView(this).apply {
            text = "Le pourcentage représente la couverture des notions explicites, relues et validées dans un programme de départ. Il ne mesure pas toutes les connaissances humaines ni la compétence réelle du modèle."
            setTextColor(Color.argb(205, 180, 215, 220)); textSize = 12f
            setPadding(dp(4), 0, dp(4), dp(12))
        })
        val summary = cardBox("ÉCHANGES CONSERVÉS")
        summary.addView(TextView(this).apply {
            text = "Total enregistré : ${stats.total}\nDepuis Groq : ${stats.groq}\nDepuis le mode hors ligne : ${stats.offline}\nAnalysés : ${stats.analyzed}\nÀ vérifier : ${stats.pending}\nValidés : ${stats.approved}\nRejetés : ${stats.rejected}\nNotions repérées : ${stats.conceptCandidates}\nNotions validées : ${stats.validatedConcepts}\nDoublons repérés : ${stats.duplicates}"
            setTextColor(Color.WHITE); textSize = 12f; setLineSpacing(dp(3).toFloat(), 1f)
        })
        content.addView(summary, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) })

        val progress = cardBox("COUVERTURE DU PROGRAMME INITIAL")
        addLearningProgress(progress, "COUVERTURE GLOBALE", covered, targetTotal,
            "Objectif de départ : $targetPerDomain notions validées dans chacun des ${domains.size} domaines ($targetTotal au total).")
        for ((key, label) in domains) {
            addLearningProgress(progress, label, minOf(bySubject[key] ?: 0, targetPerDomain), targetPerDomain,
                "${bySubject[key] ?: 0} notion(s) distincte(s) validée(s) dans ce domaine.")
        }
        content.addView(progress, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) })

        val status = cardBox("ÉTAT DU CERVEAU ORIGINAL")
        status.addView(TextView(this).apply {
            text = if (stats.trained > 0) "Des exemples sont marqués comme utilisés dans un entraînement. Vérifie le checkpoint correspondant." else "PAS ENCORE ENTRAÎNÉ AVEC CES CONVERSATIONS"
            setTextColor(if (stats.trained > 0) CYAN else Color.rgb(255, 190, 105))
            textSize = 13f; typeface = Typeface.MONOSPACE
        })
        status.addView(TextView(this).apply {
            text = "La collecte et l'extraction de notions ne modifient pas les poids du réseau. Les notions validées peuvent être exportées pour préparer un corpus. Le modèle de 1,3 milliard de paramètres doit ensuite être entraîné sur une machine avec un GPU adapté, puis évalué avant son utilisation."
            setTextColor(Color.argb(190, 180, 205, 210)); textSize = 11f
            setPadding(0, dp(7), 0, 0)
        })
        content.addView(status, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) })

        val reviewRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER; setPadding(0, dp(4), 0, dp(4))
        }
        reviewRow.addView(chip("VÉRIFIER UN ÉCHANGE") {
            val item = store.nextPending()
            if (item == null) {
                Toast.makeText(this, "Aucun échange en attente de vérification.", Toast.LENGTH_SHORT).show()
            } else {
                val sourceId = item.optString("source_id")
                val message = "MODE : ${item.optString("mode")}\nQUESTION\n${item.optString("instruction")}\n\nRÉPONSE\n${item.optString("response")}\n\nNotions candidates : ${item.optJSONArray("concepts")?.toString() ?: "aucune"}\n\nValide seulement si le contenu est correct."
                AlertDialog.Builder(this)
                    .setTitle("Vérification d'un échange")
                    .setMessage(message)
                    .setPositiveButton("VALIDER") { _, _ ->
                        store.review(sourceId, true)
                        showLearningDashboard()
                    }
                    .setNegativeButton("REJETER") { _, _ ->
                        store.review(sourceId, false)
                        showLearningDashboard()
                    }
                    .setNeutralButton("PLUS TARD", null)
                    .show()
            }
        })
        reviewRow.addView(chip("EXPORTER LES ÉCHANGES") {
            val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "application/x-ndjson"
                putExtra(Intent.EXTRA_TITLE, "jarvis-conversations.jsonl")
            }
            try { startActivityForResult(intent, learningExportRequest) }
            catch (_: Exception) { Toast.makeText(this, "Export de fichier indisponible.", Toast.LENGTH_LONG).show() }
        })
        content.addView(reviewRow)
        content.addView(chip("EXPORTER LES NOTIONS VALIDÉES") {
            val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "application/x-ndjson"
                putExtra(Intent.EXTRA_TITLE, "jarvis-notions-validees.jsonl")
            }
            try { startActivityForResult(intent, learningConceptExportRequest) }
            catch (_: Exception) { Toast.makeText(this, "Export de fichier indisponible.", Toast.LENGTH_LONG).show() }
        })
        content.addView(chip("RETOUR AUX RÉGLAGES") { showSettings() })
        r.addView(ScrollView(this).apply { addView(content) }, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(r)
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if ((requestCode == learningExportRequest || requestCode == learningConceptExportRequest) && resultCode == RESULT_OK) {
            val uri = data?.data ?: return
            try {
                val store = ConversationLearningStore(this)
                val exported = if (requestCode == learningConceptExportRequest) store.exportValidatedConceptsJsonl() else store.exportJsonl()
                contentResolver.openOutputStream(uri)?.use { it.write(exported.toByteArray(Charsets.UTF_8)) }
                val label = if (requestCode == learningConceptExportRequest) "Notions validées exportées." else "Conversations exportées."
                Toast.makeText(this, label, Toast.LENGTH_LONG).show()
            } catch (e: Exception) {
                Toast.makeText(this, "Échec de l'export des données.", Toast.LENGTH_LONG).show()
            }
        }
    }

    // ---------- Écran principal ----------
    private fun showMain() {
        screen = 1
        prefs.edit().putBoolean("ui_voice_enabled", prefs.getBoolean("assistant_enabled", true)).apply()
        ensureService()
        val r = root()
        r.addView(HudHeaderView(this), LinearLayout.LayoutParams(-1, dp(96)))
        mode = TextView(this).apply {
            gravity = Gravity.CENTER; textSize = 11f; typeface = Typeface.MONOSPACE; letterSpacing = 0.06f
            setPadding(dp(12), dp(6), dp(12), 0)
        }
        r.addView(mode)
        orb = OrbView(this).apply { onCore = { toggleVoice() } }
        r.addView(orb, LinearLayout.LayoutParams(-1, 0, 2.2f))
        feed = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(14), dp(14), dp(14), dp(4)) }
        scroll = ScrollView(this).apply {
            addView(feed); isVerticalFadingEdgeEnabled = true; setFadingEdgeLength(dp(24)); isVerticalScrollBarEnabled = false
        }
        r.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))

        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(8), dp(14), dp(2))
        }
        input = field("Écrivez une commande…").apply { maxLines = 3 }
        row.addView(input, LinearLayout.LayoutParams(0, -2, 1f))
        row.addView(SendButton(this).apply { setOnClickListener { sendTyped() } },
            LinearLayout.LayoutParams(dp(52), dp(52)).apply { marginStart = dp(8) })
        r.addView(row)

        val bar = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER; setPadding(0, dp(6), 0, dp(4)) }
        bar.addView(chip("RÉGLAGES") { showSettings() })
        bar.addView(chip(
            if (prefs.getBoolean("assistant_enabled", true)) "ARRÊTER" else "DÉMARRER"
        ) {
            setAssistantEnabled(!prefs.getBoolean("assistant_enabled", true))
        })
        bar.addView(chip("TEST") {
            val s = JarvisService.instance
            if (s == null) Toast.makeText(this, "Bassouda démarre, réessayez dans un instant", Toast.LENGTH_SHORT).show() else s.diagnose()
        })
        r.addView(bar)
        setContentView(r)
        if (Bus.history().isEmpty()) Bus.post(Ev.Msg("Systèmes en ligne. Dites « Bassouda » quand vous voulez, même application fermée. Touchez le cœur de l'orbe pour parler sans dire Bassouda.", false))
        renderAll(); applyState(); ensureService()
    }

    private fun setAssistantEnabled(enabled: Boolean) {
        prefs.edit()
            .putBoolean("assistant_enabled", enabled)
            .putBoolean("bg_enabled", if (enabled) prefs.getBoolean("bg_enabled", false) else false)
            .putBoolean("ui_voice_enabled", enabled && screen == 1)
            .apply()
        if (enabled) {
            ensureService()
            Toast.makeText(this, "Bassouda est activé", Toast.LENGTH_SHORT).show()
        } else {
            JarvisService.stop(this)
            Bus.standby = false
            Bus.listening = false
            Bus.speaking = false
            Bus.voiceMode = false
            Bus.state()
            Toast.makeText(this, "Bassouda est arrêté. Touchez DÉMARRER pour le relancer.", Toast.LENGTH_LONG).show()
        }
        applyState()
        showMain()
    }

    private fun sendTyped() {
        if (!prefs.getBoolean("assistant_enabled", true)) {
            Toast.makeText(this, "Touchez DÉMARRER pour activer Bassouda.", Toast.LENGTH_SHORT).show()
            return
        }
        val t = input.text.toString()
        if (t.isBlank()) return
        val s = JarvisService.instance
        if (s == null) { ensureService(); Toast.makeText(this, "Bassouda démarre, réessayez dans un instant", Toast.LENGTH_SHORT).show(); return }
        input.setText(""); s.submit(t)
    }

    private fun toggleVoice() {
        val s = JarvisService.instance
        if (s == null) { ensureService(); Toast.makeText(this, "Bassouda démarre, touchez de nouveau dans un instant", Toast.LENGTH_SHORT).show() }
        else s.toggleVoiceMode()
    }

    private fun applyState() {
        if (screen != 1 || !::orb.isInitialized) return
        orb.thinking = Bus.thinking; orb.listening = Bus.listening; orb.standby = Bus.standby && !Bus.voiceMode
        val assistantEnabled = prefs.getBoolean("assistant_enabled", true)
        val on = assistantEnabled && isOnline() && !(prefs.getString("groq_key", "") ?: "").isBlank() && !prefs.getBoolean("offline_only", false)
        val l1 = when {
            !assistantEnabled -> "● BASSOUDA ARRÊTÉ"
            Bus.thinking -> "● JE RÉFLÉCHIS…"
            Bus.speaking -> "● BASSOUDA PARLE"
            on -> "● EN LIGNE · GROQ"
            else -> "● HORS LIGNE · COMMANDES DU TÉLÉPHONE"
        }
        val l2 = when {
            !assistantEnabled -> "ASSISTANT ARRÊTÉ · touchez DÉMARRER pour le relancer"
            Bus.voiceMode -> "MODE VOCAL · parlez sans dire Bassouda (touchez le cœur pour arrêter)"
            Bus.standby -> "À L'ÉCOUTE · dites « Bassouda », même application fermée"
            else -> "écoute arrêtée · touchez le cœur de l'orbe"
        }
        val micLine = when {
            !assistantEnabled -> "MICRO : arrêté"
            checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED -> "MICRO : autorisation manquante"
            Bus.micLastAt > 0L && android.os.SystemClock.elapsedRealtime() - Bus.micLastAt < 5000L ->
                "MICRO : ${Bus.micStatus} · ${"%.1f".format(java.util.Locale.FRANCE, Bus.micRmsDb)} dB"
            else -> "MICRO : ${Bus.micStatus}"
        }
        mode.text = l1 + "\n" + l2 + "\n" + micLine
        mode.setTextColor(if (on || Bus.standby) CYAN else Color.rgb(255, 170, 60))
    }

    // ---------- Conversation ----------
    private fun renderAll() { feed.removeAllViews(); for (e in Bus.history()) render(e, true) }

    private fun render(ev: Ev, replay: Boolean) {
        when (ev) {
            is Ev.Msg -> if (ev.status) addStatus(ev.text) else addRow(bubble(if (ev.user) ev.text else TextClean.plain(ev.text), ev.user), ev.user)
            is Ev.Card -> addCard(ev.title, ev.body, ev.math)
            is Ev.Code -> addCodeCard(ev.name, ev.code, ev.uri)
            is Ev.Pics -> addImages(ev.srcs)
            is Ev.Video -> if (!replay) showVideo(ev.src)
        }
    }

    private fun addRow(v: View, user: Boolean) {
        v.layoutParams = LinearLayout.LayoutParams(-2, -2).apply {
            gravity = if (user) Gravity.END else Gravity.START
            bottomMargin = dp(8); if (user) marginStart = dp(56) else marginEnd = dp(56)
        }
        feed.addView(v); scroll.post { scroll.fullScroll(View.FOCUS_DOWN) }
    }

    private fun addStatus(t: String) = addRow(TextView(this).apply {
        text = t; textSize = 11f; typeface = Typeface.MONOSPACE; setTextColor(Color.argb(190, 120, 200, 210))
    }, false)

    private fun bubble(t: String, user: Boolean) = TextView(this).apply {
        text = t; textSize = 14.5f; setTextIsSelectable(true)
        setTextColor(if (user) Color.WHITE else Color.rgb(195, 246, 250))
        setPadding(dp(16), dp(10), dp(16), dp(10))
        background = if (user) bubbleShape(Color.argb(150, 14, 110, 130), CYAN)
                     else bubbleShape(Color.argb(215, 5, 26, 30), Color.argb(110, 43, 224, 232))
    }

    private fun copyText(t: String) {
        (getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("jarvis", t))
        Toast.makeText(this, "Copié", Toast.LENGTH_SHORT).show()
    }

    private fun cardBox(title: String): LinearLayout {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(14), dp(10), dp(14), dp(8))
            background = bubbleShape(Color.argb(225, 4, 22, 27), Color.argb(170, 43, 224, 232))
        }
        box.addView(TextView(this).apply {
            text = title; setTextColor(CYAN); textSize = 10.5f; typeface = Typeface.MONOSPACE
            letterSpacing = 0.18f; setPadding(0, 0, 0, dp(6))
        })
        return box
    }

    private fun addFull(v: View) {
        v.layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) }
        feed.addView(v); scroll.post { scroll.fullScroll(View.FOCUS_DOWN) }
    }

    /** Carte de résultat : calculs (lignes de résultat en gras), météo, devises, agenda, recherche web (liens cliquables). */
    private fun addCard(title: String, body: String, math: Boolean) {
        val box = cardBox(title)
        val tv = TextView(this).apply {
            typeface = Typeface.MONOSPACE; textSize = if (math) 16f else 13f
            setTextColor(Color.rgb(205, 245, 250)); setLineSpacing(0f, 1.15f)
        }
        if (math) {
            val sb = SpannableStringBuilder()
            val lines = body.split("\n")
            val key = Regex("^(x₁|x₂|x =|S =|X₁|X₂)")
            lines.forEachIndexed { n, l ->
                val st = sb.length
                sb.append(l)
                if (n == lines.lastIndex || key.containsMatchIn(l)) {
                    sb.setSpan(StyleSpan(Typeface.BOLD), st, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    sb.setSpan(ForegroundColorSpan(Color.WHITE), st, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
                if (n < lines.lastIndex) sb.append("\n")
            }
            tv.text = sb
        } else {
            tv.text = body
            Linkify.addLinks(tv, Linkify.WEB_URLS)
            tv.setLinkTextColor(CYAN); tv.movementMethod = LinkMovementMethod.getInstance()
        }
        box.addView(tv)
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.END; setPadding(0, dp(6), 0, 0) }
        row.addView(chip("COPIER") { copyText(body) })
        box.addView(row)
        addFull(box)
    }

    /** Carte de code : petit champ défilant avec COPIER et PARTAGER. Le fichier est déjà enregistré. */
    private fun addCodeCard(name: String, code: String, uri: Uri?) {
        val box = cardBox("CODE · $name")
        val codeTv = TextView(this).apply {
            text = code; typeface = Typeface.MONOSPACE; textSize = 12f
            setTextColor(Color.rgb(190, 245, 215)); setTextIsSelectable(true); setPadding(dp(12), dp(10), dp(12), dp(10))
        }
        val sv = ScrollView(this).apply {
            addView(HorizontalScrollView(this@MainActivity).apply { addView(codeTv) })
            background = GradientDrawable().apply { cornerRadius = dp(14).toFloat(); setColor(Color.rgb(1, 9, 11)); setStroke(dp(1), Color.argb(90, 43, 224, 232)) }
        }
        box.addView(sv, LinearLayout.LayoutParams(-1, minOf(dp(210), dp(28 + 17 * code.lines().size))))
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.END; setPadding(0, dp(8), 0, 0) }
        row.addView(chip("COPIER") { copyText(code) })
        if (uri != null) row.addView(chip("PARTAGER") {
            launch(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_STREAM, uri)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), null))
        })
        box.addView(row)
        addFull(box)
    }

    // ---------- Images : affichage, plein écran, enregistrement ----------
    private fun addImages(srcs: List<String>) {
        val strip = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val hs = HorizontalScrollView(this).apply { addView(strip) }
        addRow(hs, false)
        for (src in srcs) {
            val iv = ImageView(this).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
                outlineProvider = object : ViewOutlineProvider() {
                    override fun getOutline(v: View, o: Outline) { o.setRoundRect(0, 0, v.width, v.height, dp(22).toFloat()) }
                }
                clipToOutline = true
            }
            strip.addView(iv, LinearLayout.LayoutParams(dp(150), dp(150)).apply { marginEnd = dp(8) })
            Thread {
                try {
                    val bmp = Services.loadBitmap(src, if (src.startsWith("http")) 1 else 4)
                    if (bmp != null) runOnUiThread { iv.setImageBitmap(bmp); iv.setOnClickListener { showImage(bmp) } }
                    else runOnUiThread { markImageFailed(strip, iv) }
                } catch (e: Exception) { runOnUiThread { markImageFailed(strip, iv) } }
            }.start()
        }
    }

    private fun markImageFailed(strip: LinearLayout, iv: ImageView) {
        val i = strip.indexOfChild(iv)
        if (i < 0) return
        strip.removeViewAt(i)
        strip.addView(TextView(this).apply {
            text = "Image indisponible.\nRéessayez dans quelques secondes."; textSize = 12f
            setTextColor(Color.argb(200, 255, 170, 60)); setPadding(dp(8), dp(8), dp(8), dp(8))
        }, i)
    }

    private fun showImage(bmp: Bitmap) {
        val d = Dialog(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
        val fl = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }
        fl.addView(ImageView(this).apply { setImageBitmap(bmp); scaleType = ImageView.ScaleType.FIT_CENTER }, FrameLayout.LayoutParams(-1, -1))
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        row.addView(chip("ENREGISTRER") {
            Thread {
                val u = try { Services.saveImage(this@MainActivity, bmp, "jarvis_${System.currentTimeMillis()}.jpg") } catch (e: Exception) { null }
                runOnUiThread { Toast.makeText(this@MainActivity, if (u != null) "Enregistrée dans Galerie > Bassouda" else "Échec de l'enregistrement", Toast.LENGTH_LONG).show() }
            }.start()
        })
        row.addView(chip("FERMER") { d.dismiss() })
        fl.addView(row, FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply { bottomMargin = dp(48) })
        d.setContentView(fl); d.show()
    }

    // ---------- Vidéo ----------
    private fun showVideo(src: String) {
        if (src.contains("youtube.com") || src.contains("youtu.be")) { launch(Intent(Intent.ACTION_VIEW, Uri.parse(src))); return }
        val d = Dialog(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
        val vv = VideoView(this)
        val mc = MediaController(this); mc.setAnchorView(vv); vv.setMediaController(mc)
        vv.setVideoURI(Uri.parse(if (src.startsWith("/")) "file://$src" else src))
        vv.setOnPreparedListener { it.start() }
        vv.setOnErrorListener { _, _, _ -> Toast.makeText(this, "Lecture de la vidéo impossible", Toast.LENGTH_LONG).show(); true }
        val fl = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }
        fl.addView(vv, FrameLayout.LayoutParams(-1, -1, Gravity.CENTER))
        fl.addView(chip("FERMER") { vv.stopPlayback(); d.dismiss() },
            FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.END).apply { topMargin = dp(40); marginEnd = dp(16) })
        d.setContentView(fl); d.setOnDismissListener { vv.stopPlayback() }
        d.show()
    }
}
