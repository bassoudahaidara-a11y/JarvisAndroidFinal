package com.bassouda.jarvis

import android.Manifest
import android.app.Activity
import android.app.ActivityManager
import android.app.SearchManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.camera2.CameraManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.media.AudioManager
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.ContactsContract
import android.provider.MediaStore
import android.provider.Settings
import android.provider.Telephony
import android.telephony.SmsManager
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.Normalizer
import java.text.SimpleDateFormat
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** Toutes les actions que J.A.R.V.I.S. peut faire sur le téléphone. Les actions sensibles demandent votre autorisation. */
class DeviceTools(private val a: Context) {

    var onImages: ((List<String>) -> Unit)? = null
    var onVideo: ((String) -> Unit)? = null
    var onCode: ((String, String, Uri?) -> Unit)? = null          // carte de code copiable
    var onCard: ((String, String, Boolean) -> Unit)? = null       // carte de résultat (titre, texte, calcul ?)
    var confirm: ((String) -> Boolean)? = null          // fenêtre « Autoriser / Refuser »
    var ensurePerm: ((String) -> Boolean)? = null       // demande d'autorisation Android

    private fun ask(msg: String): Boolean = confirm?.invoke(msg) ?: true
    private fun has(p: String) = a.checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED
    private fun perm(p: String): Boolean = if (has(p)) true else (ensurePerm?.invoke(p) ?: false)

    private fun go(i: Intent): String {
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try { a.startActivity(i); "OK" } catch (e: Exception) { "Échec : ${e.message}" }
    }

    private fun safe(n: String) = n.replace(Regex("[^A-Za-z0-9À-ÿ _.-]"), "_").trim().take(60).ifBlank { "document" }

    fun run(name: String, i: JSONObject): String = try {
        when (name) {
            // ---------- Applications & système ----------
            "open_app" -> openApp(i.getString("name"))
            "list_apps" -> launchers().joinToString(", ") { it.first }
            "open_url" -> go(Intent(Intent.ACTION_VIEW, Uri.parse(i.getString("url"))))
            "open_browser_search" -> go(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=" + Uri.encode(i.getString("query")))))
            "flashlight" -> {
                val cm = a.getSystemService(Context.CAMERA_SERVICE) as CameraManager
                cm.setTorchMode(cm.cameraIdList[0], i.getBoolean("on")); "OK"
            }
            "set_volume" -> {
                val am = a.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                am.setStreamVolume(AudioManager.STREAM_MUSIC, max * i.getInt("percent") / 100, AudioManager.FLAG_SHOW_UI); "OK"
            }
            "set_brightness" -> setBrightness(i.getInt("percent"))
            "adjust_brightness" -> adjustBrightness(i.getInt("delta"))
            "adjust_volume" -> {
                val am = a.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                val dir = if (i.optString("direction", "up") == "down") AudioManager.ADJUST_LOWER else AudioManager.ADJUST_RAISE
                repeat(2) { n -> am.adjustStreamVolume(AudioManager.STREAM_MUSIC, dir, if (n == 0) AudioManager.FLAG_SHOW_UI else 0) }
                "OK"
            }
            "set_ringer" -> setRinger(i.getString("mode"))
            "battery" -> {
                val b = a.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))!!
                val lvl = b.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) * 100 / b.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
                val st = b.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                "Batterie $lvl pour cent" + if (st == BatteryManager.BATTERY_STATUS_CHARGING) ", en charge" else ""
            }
            "device_info" -> card("APPAREIL", deviceInfo())
            "get_time" -> LocalDateTime.now().format(DateTimeFormatter.ofPattern("EEEE d MMMM yyyy, HH:mm", Locale.FRENCH))
            "calculate" -> card("CALCUL", MathEngine.solve(i.getString("expression")) ?: "Je n'ai pas compris ce calcul.", true)
            "open_settings" -> go(Intent(when (i.optString("page")) {
                "wifi" -> Settings.ACTION_WIFI_SETTINGS
                "bluetooth" -> Settings.ACTION_BLUETOOTH_SETTINGS
                "display" -> Settings.ACTION_DISPLAY_SETTINGS
                "sound" -> Settings.ACTION_SOUND_SETTINGS
                "apps" -> Settings.ACTION_APPLICATION_SETTINGS
                "location" -> Settings.ACTION_LOCATION_SOURCE_SETTINGS
                "battery" -> Settings.ACTION_BATTERY_SAVER_SETTINGS
                "airplane" -> Settings.ACTION_AIRPLANE_MODE_SETTINGS
                "hotspot" -> Settings.ACTION_WIRELESS_SETTINGS
                "nfc" -> Settings.ACTION_NFC_SETTINGS
                else -> Settings.ACTION_SETTINGS
            }))
            "clipboard_get" -> {
                val cm = a.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.primaryClip?.getItemAt(0)?.text?.toString() ?: "Presse-papiers vide"
            }
            "clipboard_set" -> {
                val cm = a.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("jarvis", i.getString("text"))); "OK"
            }

            // ---------- Communication & agenda ----------
            "dial" -> go(Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + i.getString("number"))))
            "call" -> call(i.getString("number"))
            "call_contact" -> {
                val r = findContacts(i.getString("name"))
                if (r.isEmpty()) "Aucun contact « ${i.getString("name")} »"
                else call(r[0].second).let { if (it == "OK") "Appel de ${r[0].first}" else it }
            }
            "search_contacts" -> {
                val r = findContacts(i.getString("name"))
                if (r.isEmpty()) "Aucun contact trouvé" else r.joinToString("\n") { "${it.first} : ${it.second}" }
            }
            "send_sms" -> go(Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + i.getString("number"))).putExtra("sms_body", i.getString("message")))
            "send_sms_now" -> sendSms(i.getString("number"), i.getString("message"))
            "read_sms" -> readSms(i.optInt("count", 5))
            "whatsapp" -> whatsapp(i.getString("number"), i.optString("message", ""))
            "send_email" -> go(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:" + i.optString("to", "")))
                .putExtra(Intent.EXTRA_SUBJECT, i.optString("subject", "")).putExtra(Intent.EXTRA_TEXT, i.optString("body", "")))
            "share_text" -> go(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, i.getString("text")), null))
            "set_alarm" -> go(Intent(AlarmClock.ACTION_SET_ALARM)
                .putExtra(AlarmClock.EXTRA_HOUR, i.getInt("hour")).putExtra(AlarmClock.EXTRA_MINUTES, i.optInt("minute", 0))
                .putExtra(AlarmClock.EXTRA_MESSAGE, i.optString("label", "J.A.R.V.I.S.")).putExtra(AlarmClock.EXTRA_SKIP_UI, true))
            "set_timer" -> go(Intent(AlarmClock.ACTION_SET_TIMER).putExtra(AlarmClock.EXTRA_LENGTH, i.getInt("seconds"))
                .putExtra(AlarmClock.EXTRA_MESSAGE, i.optString("label", "Minuteur")).putExtra(AlarmClock.EXTRA_SKIP_UI, true))
            "add_calendar_event" -> {
                val start = LocalDateTime.parse(i.getString("start")).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
                go(Intent(Intent.ACTION_INSERT).setData(CalendarContract.Events.CONTENT_URI)
                    .putExtra(CalendarContract.Events.TITLE, i.getString("title"))
                    .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, start)
                    .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, start + i.optLong("minutes", 60) * 60000))
            }
            "read_calendar" -> card("AGENDA", readCalendar(i.optInt("days", 7)))
            "note_add" -> noteAdd(i.getString("text"))
            "note_list" -> card("NOTES", noteList())
            "note_clear" -> if (ask("Effacer toutes vos notes ?")) { File(a.filesDir, "notes.txt").delete(); "Notes effacées." } else "Annulé."

            // ---------- Lieu, météo, devises ----------
            "get_location" -> locationText()
            "weather" -> card("MÉTÉO", weatherFor(i.optString("city", "")))
            "convert_currency" -> card("DEVISES", Services.currency(i.getDouble("amount"), i.getString("from"), i.getString("to")))
            "navigate" -> go(Intent(Intent.ACTION_VIEW, Uri.parse("google.navigation:q=" + Uri.encode(i.getString("destination")))))

            // ---------- Médias ----------
            "play_music" -> {
                val q = i.getString("query")
                val r = go(Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH)
                    .putExtra(SearchManager.QUERY, q).putExtra(MediaStore.EXTRA_MEDIA_FOCUS, "vnd.android.cursor.item/*"))
                if (r == "OK") r else go(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/results?search_query=" + Uri.encode(q))))
            }
            "play_video" -> go(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/results?search_query=" + Uri.encode(i.getString("query")))))
            "show_video" -> { onVideo?.invoke(i.getString("source")); "Vidéo ouverte dans l'app." }
            "record_video" -> go(Intent(MediaStore.ACTION_VIDEO_CAPTURE))
            "open_camera" -> go(Intent(MediaStore.ACTION_IMAGE_CAPTURE))
            "generate_image" -> genImage(i.getString("prompt"), i.optString("orientation", "square"))
            "save_image" -> saveImageTool(i.getString("source"))
            "search_images" -> searchImages(i.getString("query"))
            "wikipedia" -> wiki(i.getString("query"), i.optString("lang", "fr"))

            // ---------- Internet ----------
            "web_search" -> card("RÉSULTATS WEB", webSearch(i.getString("query")))
            "read_page" -> readPage(i.getString("url"))
            "download_file" -> downloadFile(i.getString("url"), i.optString("name", ""))

            // ---------- Fichiers et documents ----------
            "search_files" -> searchFiles(i.optString("query", ""), i.optString("kind", ""))
            "open_file" -> openFile(i.getString("path"))
            "share_file" -> shareFile(i.getString("path"))
            "delete_file" -> deleteFile(i.getString("path"))
            "read_text_file" -> {
                val f = File(i.getString("path"))
                if (!f.exists()) "Fichier introuvable" else f.readText().take(4000)
            }
            "create_pdf" -> createPdf(i.getString("title"), i.getString("content"))
            "create_code" -> createCode(i.getString("filename"), i.getString("code"))
            "create_document" -> createDoc(i.getString("name"), i.getString("content"))

            // ---------- Contrôle de l'écran (accessibilité) ----------
            "read_screen" -> svc { it.dumpScreen() }
            "click_text" -> svc { if (it.clickText(i.getString("text"))) "OK" else "Texte introuvable à l'écran" }
            "type_text" -> svc { if (it.typeText(i.getString("text"))) "OK" else "Aucun champ de saisie actif" }
            "scroll" -> svc { if (it.scroll(i.optString("direction", "down") == "down")) "OK" else "Rien à défiler" }
            "press" -> svc { if (it.global(i.getString("button"))) "OK" else "Bouton inconnu" }
            "wait" -> { Thread.sleep(i.optLong("ms", 1000).coerceIn(200, 5000)); "OK" }
            "routine_save" -> DeviceRoutineStore.save(a, i.getString("name"), i.optJSONArray("steps") ?: JSONArray(i.getString("steps")) )
            "routine_list" -> {
                val routines = DeviceRoutineStore.list(a)
                if (routines.isEmpty()) "Aucune routine enregistrée."
                else routines.joinToString("\n") { routine -> routine.name + " : " + routine.steps.size + " étape(s)" }
            }
            "routine_delete" -> {
                val name = i.getString("name")
                if (!ask("Supprimer la routine « $name » ?")) "Suppression annulée."
                else if (DeviceRoutineStore.delete(a, name)) {
                    val cancelled = DeviceRoutineScheduler.cancelForRoutine(a, name)
                    "Routine supprimée." + if (cancelled > 0) " $cancelled programmation(s) annulée(s)." else ""
                } else "Routine introuvable."
            }
            "routine_schedule" -> {
                val name = i.getString("name")
                val delay = i.getInt("delay_minutes")
                if (!ask("Programmer la routine « $name » dans $delay minute(s) ? Elle pourra modifier le volume ou la lampe torche sans nouvelle confirmation à l'heure prévue.")) "Programmation annulée."
                else DeviceRoutineScheduler.schedule(a, name, delay)
            }
            "routine_history" -> {
                val history = DeviceRoutineScheduler.history(a)
                if (history.isEmpty()) "Aucune exécution programmée enregistrée."
                else history.joinToString("\n")
            }
            "routine_schedules" -> {
                val entries = DeviceRoutineScheduler.list(a)
                if (entries.isEmpty()) "Aucune routine programmée."
                else entries.joinToString("\n") { entry ->
                    val remaining = ((entry.triggerAt - android.os.SystemClock.elapsedRealtime()).coerceAtLeast(0L) / 60000L)
                    "ID ${entry.id} — ${entry.routineName} — dans environ ${remaining} min"
                }
            }
            "routine_schedule_cancel" -> {
                val id = i.getInt("id")
                if (!ask("Annuler la programmation numéro $id ?")) "Annulation refusée."
                else DeviceRoutineScheduler.cancel(a, id)
            }
            "routine_run" -> {
                val routine = DeviceRoutineStore.find(a, i.getString("name"))
                if (routine == null) "Routine introuvable."
                else if (!ask("Exécuter la routine « ${routine.name} » avec ${routine.steps.size} étape(s) ?")) "Exécution annulée."
                else {
                    val first = routine.steps.first()
                    val condition = first.optString("action")
                    val conditionArgs = first.optJSONObject("args") ?: JSONObject()
                    val batteryIntent = a.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
                    val batteryLevel = batteryIntent?.let {
                        it.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) * 100 /
                            it.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
                    } ?: -1
                    val chargingStatus = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
                    val charging = chargingStatus in
                        listOf(BatteryManager.BATTERY_STATUS_CHARGING, BatteryManager.BATTERY_STATUS_FULL)
                    val conditionOk = when (condition) {
                        "if_battery_below" -> batteryLevel >= 0 && batteryLevel < conditionArgs.optInt("percent", 0)
                        "if_charging" -> charging
                        else -> true
                    }
                    if (!conditionOk) "Condition non remplie : aucune action exécutée."
                    else {
                        val startIndex = if (condition in setOf("if_battery_below", "if_charging")) 1 else 0
                        val results = mutableListOf<String>()
                        for ((index, step) in routine.steps.drop(startIndex).withIndex()) {
                            val action = step.optString("action")
                            val args = step.optJSONObject("args") ?: JSONObject()
                            val result = run(action, args)
                            results += "${index + startIndex + 1}. $action : $result"
                            val failed = result.startsWith("Échec", true) ||
                                result.startsWith("Erreur", true) ||
                                result.startsWith("Autorisation Android refusée", true) ||
                                result.startsWith("Application introuvable", true)
                            if (failed) {
                                results += "Routine interrompue pour éviter d'enchaîner les actions après un échec."
                                break
                            }
                        }
                        if (results.isEmpty()) "Condition remplie. Aucune action supplémentaire."
                        else results.joinToString("\n")
                    }
                }
            }
            else -> "Outil inconnu : $name"
        }
    } catch (e: SecurityException) { "Autorisation Android refusée pour cette action."
    } catch (e: Exception) { "Erreur : ${e.message}" }

    private fun svc(f: (JarvisAccessibilityService) -> String): String {
        val s = JarvisAccessibilityService.instance
            ?: return "Le service d'accessibilité n'est pas activé. Activez-le : bouton Accessibilité en bas de l'app."
        return f(s)
    }

    // ---------- Applications ----------
    private fun launchers(): List<Pair<String, String>> {
        val pm = a.packageManager
        val q = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return pm.queryIntentActivities(q, 0).map { it.loadLabel(pm).toString() to it.activityInfo.packageName }
    }

    private fun openApp(name: String): String {
        val n = name.lowercase()
        val all = launchers()
        val m = all.firstOrNull { it.first.lowercase() == n }
            ?: all.firstOrNull { it.first.lowercase().contains(n) }
            ?: all.firstOrNull { n.contains(it.first.lowercase()) }
            ?: return "Application « $name » introuvable"
        val i = a.packageManager.getLaunchIntentForPackage(m.second) ?: return "Impossible de lancer ${m.first}"
        return go(i).let { if (it == "OK") "Ouverte : ${m.first}" else it }
    }

    // ---------- Réglages ----------
    private fun setBrightness(p: Int): String {
        if (!Settings.System.canWrite(a)) {
            go(Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${a.packageName}")))
            return "Autorisez la modification des réglages système pour J.A.R.V.I.S., puis redemandez."
        }
        Settings.System.putInt(a.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
        Settings.System.putInt(a.contentResolver, Settings.System.SCREEN_BRIGHTNESS, (255 * p / 100).coerceIn(1, 255))
        return "Luminosité réglée à $p pour cent."
    }

    private fun adjustBrightness(delta: Int): String {
        val cur = Settings.System.getInt(a.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128) * 100 / 255
        return setBrightness((cur + delta).coerceIn(1, 100))
    }

    private fun setRinger(mode: String): String {
        val am = a.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        am.ringerMode = when (mode) {
            "silent" -> AudioManager.RINGER_MODE_SILENT
            "vibrate" -> AudioManager.RINGER_MODE_VIBRATE
            else -> AudioManager.RINGER_MODE_NORMAL
        }
        return "Sonnerie : $mode."
    }

    private fun r1(d: Double) = Math.round(d * 10) / 10.0

    private fun deviceInfo(): String {
        val st = StatFs(Environment.getDataDirectory().path)
        val free = st.availableBytes / 1e9; val total = st.totalBytes / 1e9
        val mi = ActivityManager.MemoryInfo()
        (a.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).getMemoryInfo(mi)
        return "${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE}. " +
            "Stockage libre : ${MathEngine.fmt(r1(free))} Go sur ${MathEngine.fmt(r1(total))} Go. " +
            "Mémoire vive libre : ${mi.availMem / 1_000_000} Mo sur ${mi.totalMem / 1_000_000} Mo."
    }

    // ---------- Contacts, SMS, agenda, notes ----------
    private fun call(number: String): String {
        val granted = has(Manifest.permission.CALL_PHONE)
        return go(Intent(if (granted) Intent.ACTION_CALL else Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(number))))
    }

    private fun findContacts(q: String): List<Pair<String, String>> {
        if (!perm(Manifest.permission.READ_CONTACTS)) return emptyList()
        val out = ArrayList<Pair<String, String>>()
        val c = a.contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            arrayOf(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME, ContactsContract.CommonDataKinds.Phone.NUMBER),
            "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ?", arrayOf("%$q%"), null
        ) ?: return out
        c.use { while (it.moveToNext() && out.size < 8) out.add(it.getString(0) to it.getString(1)) }
        return out
    }

    @Suppress("DEPRECATION")
    private fun sendSms(number: String, msg: String): String {
        if (!ask("Envoyer ce SMS à $number ?\n\n$msg")) return "Envoi annulé."
        if (!perm(Manifest.permission.SEND_SMS)) return "Autorisation SMS refusée."
        val sms: SmsManager = if (Build.VERSION.SDK_INT >= 31) a.getSystemService(SmsManager::class.java) else SmsManager.getDefault()
        sms.sendMultipartTextMessage(number, null, sms.divideMessage(msg), null, null)
        return "SMS envoyé à $number."
    }

    private fun readSms(count: Int): String {
        if (!ask("Autoriser J.A.R.V.I.S. à lire vos derniers SMS ?")) return "Lecture annulée."
        if (!perm(Manifest.permission.READ_SMS)) return "Autorisation de lecture des SMS refusée."
        val c = a.contentResolver.query(Telephony.Sms.Inbox.CONTENT_URI,
            arrayOf(Telephony.Sms.ADDRESS, Telephony.Sms.BODY, Telephony.Sms.DATE), null, null, "${Telephony.Sms.DATE} DESC") ?: return "Aucun SMS."
        val fmt = SimpleDateFormat("dd/MM HH:mm", Locale.FRENCH)
        val sb = StringBuilder(); var n = 0
        c.use { while (it.moveToNext() && n < count.coerceIn(1, 15)) {
            sb.append(it.getString(0)).append(" (").append(fmt.format(Date(it.getLong(2)))).append(") : ")
                .append((it.getString(1) ?: "").take(200)).append("\n"); n++
        } }
        return if (sb.isEmpty()) "Aucun SMS." else sb.toString()
    }

    private fun readCalendar(days: Int): String {
        if (!perm(Manifest.permission.READ_CALENDAR)) return "Autorisation de l'agenda refusée."
        val now = System.currentTimeMillis(); val end = now + days.coerceIn(1, 60) * 86400000L
        val b = CalendarContract.Instances.CONTENT_URI.buildUpon()
        ContentUris.appendId(b, now); ContentUris.appendId(b, end)
        val c = a.contentResolver.query(b.build(), arrayOf(CalendarContract.Instances.TITLE, CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.EVENT_LOCATION), null, null, "${CalendarContract.Instances.BEGIN} ASC") ?: return "Agenda vide."
        val fmt = SimpleDateFormat("EEEE d MMMM HH:mm", Locale.FRENCH)
        val sb = StringBuilder()
        c.use { while (it.moveToNext() && sb.length < 3000) {
            sb.append(fmt.format(Date(it.getLong(1)))).append(" : ").append(it.getString(0) ?: "(sans titre)")
            val loc = it.getString(2); if (!loc.isNullOrBlank()) sb.append(" à ").append(loc)
            sb.append("\n")
        } }
        return if (sb.isEmpty()) "Rien de prévu dans les $days prochains jours." else sb.toString()
    }

    private fun whatsapp(number: String, message: String): String {
        val digits = number.filter { it.isDigit() }
        val url = "https://wa.me/$digits" + (if (message.isNotBlank()) "?text=" + Uri.encode(message) else "")
        val r = go(Intent(Intent.ACTION_VIEW, Uri.parse(url)).setPackage("com.whatsapp"))
        if (r != "OK") return go(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        return "WhatsApp est ouvert avec le message prêt. Il reste à toucher Envoyer."
    }

    private fun noteAdd(text: String): String {
        val f = File(a.filesDir, "notes.txt")
        f.appendText(LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd/MM HH:mm")) + " : " + text.replace("\n", " ") + "\n")
        return "Note enregistrée."
    }

    private fun noteList(): String {
        val f = File(a.filesDir, "notes.txt")
        if (!f.exists() || f.readText().isBlank()) return "Aucune note."
        return f.readLines().mapIndexed { n, l -> "${n + 1}. $l" }.joinToString("\n").take(3000)
    }

    // ---------- Position & météo ----------
    private fun lastLocation(): Location? {
        if (!perm(Manifest.permission.ACCESS_FINE_LOCATION)) return null
        val lm = a.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER).filter {
            try { lm.isProviderEnabled(it) } catch (e: Exception) { false }
        }
        for (p in providers) {
            val latch = CountDownLatch(1); var found: Location? = null
            try {
                lm.getCurrentLocation(p, null, a.mainExecutor) { l -> found = l; latch.countDown() }
                latch.await(12, TimeUnit.SECONDS)
            } catch (e: Exception) { }
            if (found != null) return found
        }
        for (p in providers) { try { lm.getLastKnownLocation(p)?.let { return it } } catch (e: Exception) { } }
        return null
    }

    private fun locationText(): String {
        val loc = lastLocation() ?: return "Position indisponible : activez la localisation et autorisez-la."
        var addr = ""
        try {
            if (Geocoder.isPresent()) {
                @Suppress("DEPRECATION")
                val l = Geocoder(a, Locale.FRENCH).getFromLocation(loc.latitude, loc.longitude, 1)
                if (!l.isNullOrEmpty()) addr = l[0].getAddressLine(0) ?: ""
            }
        } catch (e: Exception) { }
        return "Position : ${loc.latitude}, ${loc.longitude}" + (if (addr.isNotBlank()) ". Adresse : $addr" else "")
    }

    private fun weatherFor(city: String): String {
        if (city.isBlank()) {
            val loc = lastLocation() ?: return "Position introuvable. Dites-moi une ville."
            return Services.weather(loc.latitude, loc.longitude, "votre position")
        }
        val g = Services.geocode(city) ?: return "Ville introuvable : $city"
        return Services.weather(g.first, g.second, g.third)
    }

    // ---------- Fichiers et documents ----------
    private fun norm(s: String) = Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "")

    private fun exts(kind: String): Set<String>? = when (norm(kind)) {
        "photo", "image", "photos", "images" -> setOf("jpg", "jpeg", "png", "webp", "gif", "heic")
        "video", "videos" -> setOf("mp4", "mkv", "3gp", "mov", "webm")
        "musique", "audio", "music" -> setOf("mp3", "m4a", "wav", "ogg", "flac", "aac")
        "pdf" -> setOf("pdf")
        "document", "documents" -> setOf("pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "odt", "csv", "epub", "md")
        else -> null
    }

    private fun searchFiles(query: String, kind: String): String {
        if (!Environment.isExternalStorageManager())
            return "Accès aux fichiers non autorisé. Appuyez sur le bouton FICHIERS en bas de l'app et activez l'autorisation."
        val q = norm(query).trim()
        val ex = exts(kind)
        val found = ArrayList<File>()
        val stack = ArrayDeque<File>().apply { add(Environment.getExternalStorageDirectory()) }
        var visited = 0
        while (stack.isNotEmpty() && visited < 80000) {
            val d = stack.removeLast()
            val list = d.listFiles() ?: continue
            for (f in list) {
                visited++
                if (f.isDirectory) { if (f.name != "Android" && !f.name.startsWith(".")) stack.add(f); continue }
                val ext = f.extension.lowercase()
                if (ex != null && ext !in ex) continue
                if (q.isNotEmpty() && !norm(f.name).contains(q)) continue
                found.add(f)
            }
        }
        if (found.isEmpty()) return "Aucun fichier trouvé"
        found.sortByDescending { it.lastModified() }
        val top = found.take(15)
        val imgs = top.filter { it.extension.lowercase() in setOf("jpg", "jpeg", "png", "webp", "gif") }.take(4)
        if (imgs.isNotEmpty()) onImages?.invoke(imgs.map { it.absolutePath })
        return "${found.size} résultat(s), les plus récents :\n" + top.joinToString("\n") { "${it.absolutePath} (${it.length() / 1024} Ko)" }
    }

    private fun mimeOf(f: File) = MimeTypeMap.getSingleton().getMimeTypeFromExtension(f.extension.lowercase()) ?: "*/*"

    private fun openFile(path: String): String {
        val f = File(path)
        if (!f.exists()) return "Fichier introuvable"
        val uri = FileProvider.getUriForFile(a, "com.bassouda.jarvis.fileprovider", f)
        return go(Intent(Intent.ACTION_VIEW).setDataAndType(uri, mimeOf(f)).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
    }

    private fun shareFile(path: String): String {
        val f = File(path)
        if (!f.exists()) return "Fichier introuvable"
        val uri = FileProvider.getUriForFile(a, "com.bassouda.jarvis.fileprovider", f)
        val send = Intent(Intent.ACTION_SEND).setType(mimeOf(f)).putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        return go(Intent.createChooser(send, null))
    }

    private fun deleteFile(path: String): String {
        val f = File(path)
        if (!f.exists()) return "Fichier introuvable"
        if (!path.startsWith(Environment.getExternalStorageDirectory().path)) return "Je ne supprime que les fichiers du stockage."
        if (!Environment.isExternalStorageManager()) return "Accès aux fichiers non autorisé (bouton FICHIERS)."
        if (!ask("Supprimer définitivement ce fichier ?\n\n${f.name}")) return "Suppression annulée."
        return if (f.delete()) "Fichier supprimé : ${f.name}" else "Impossible de supprimer ${f.name}"
    }

    private fun createPdf(title: String, content: String): String {
        val bytes = Services.makePdf(title, content)
        val name = safe(title) + ".pdf"
        val uri = Services.saveToDownloads(a, name, "application/pdf", bytes) ?: return "Impossible d'enregistrer le PDF."
        go(Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/pdf").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
        return "PDF créé et ouvert : Téléchargements/Jarvis/$name (${bytes.size / 1024} Ko)."
    }

    private fun card(title: String, body: String, math: Boolean = false): String {
        if (body.isNotBlank()) onCard?.invoke(title, body, math)
        return body
    }

    private fun createCode(filename: String, code: String): String {
        var name = safe(filename.ifBlank { "code.txt" })
        if (!name.contains('.')) name += ".txt"
        val ext = name.substringAfterLast('.').lowercase()
        val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "application/octet-stream"
        val uri = try { Services.saveToDownloads(a, name, mime, code.toByteArray()) } catch (e: Exception) { null }
        onCode?.invoke(name, code, uri)
        return "Code enregistré dans Téléchargements/Jarvis/$name et affiché dans une carte avec les boutons Copier et Partager. Ne recopie pas le code dans ta réponse."
    }

    private fun createDoc(name: String, content: String): String {
        val ext = if (name.contains('.')) name.substringAfterLast('.').lowercase() else "txt"
        val base = safe(if (name.contains('.')) name.substringBeforeLast('.') else name)
        val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "text/plain"
        val uri = Services.saveToDownloads(a, "$base.$ext", mime, content.toByteArray()) ?: return "Impossible d'enregistrer le fichier."
        go(Intent(Intent.ACTION_VIEW).setDataAndType(uri, mime).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
        return "Fichier créé : Téléchargements/Jarvis/$base.$ext"
    }

    private fun downloadFile(url: String, name: String): String {
        if (!ask("Télécharger ce fichier ?\n\n$url")) return "Téléchargement annulé."
        val bytes = Services.downloadBytes(url)
        val fn = safe(name.ifBlank { Uri.parse(url).lastPathSegment ?: "telechargement" })
        val ext = fn.substringAfterLast('.', "")
        val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext.lowercase()) ?: "application/octet-stream"
        Services.saveToDownloads(a, fn, mime, bytes) ?: return "Impossible d'enregistrer le fichier."
        return "Téléchargé : Téléchargements/Jarvis/$fn (${bytes.size / 1024} Ko)."
    }

    // ---------- Images ----------
    private fun genImage(prompt: String, orientation: String): String {
        val (w, h) = when (orientation) { "landscape" -> 1344 to 768; "portrait" -> 768 to 1344; else -> 1024 to 1024 }
        val url = Services.imageUrl(prompt, w, h)
        onImages?.invoke(listOf(url))
        return "Image en cours de création, elle s'affiche à l'écran (10 à 20 secondes). Touchez-la pour l'agrandir ou l'enregistrer. Adresse : $url"
    }

    private fun saveImageTool(src: String): String {
        val bmp = Services.loadBitmap(src) ?: return "Image introuvable."
        Services.saveImage(a, bmp, "jarvis_${System.currentTimeMillis()}.jpg") ?: return "Échec de l'enregistrement."
        return "Image enregistrée dans la Galerie, dossier Jarvis."
    }

    private fun wiki(q: String, lang: String): String {
        val url = "https://$lang.wikipedia.org/w/api.php?action=query&generator=search&gsrsearch=${Uri.encode(q)}" +
            "&gsrlimit=1&prop=extracts%7Cpageimages&exintro=1&explaintext=1&piprop=thumbnail&pithumbsize=600&format=json"
        val pages = JSONObject(Services.httpGet(url)).optJSONObject("query")?.optJSONObject("pages") ?: return "Aucun résultat Wikipédia"
        val p = pages.getJSONObject(pages.keys().next())
        p.optJSONObject("thumbnail")?.optString("source")?.takeIf { it.isNotBlank() }?.let { onImages?.invoke(listOf(it)) }
        return "${p.optString("title")} : ${p.optString("extract").take(1800)}"
    }

    private fun searchImages(q: String): String {
        val url = "https://commons.wikimedia.org/w/api.php?action=query&generator=search&gsrnamespace=6" +
            "&gsrsearch=${Uri.encode(q)}&gsrlimit=8&prop=imageinfo&iiprop=url%7Cmime&iiurlwidth=600&format=json"
        val pages = JSONObject(Services.httpGet(url)).optJSONObject("query")?.optJSONObject("pages") ?: return "Aucune image trouvée"
        val urls = ArrayList<String>()
        for (k in pages.keys()) {
            val ii = pages.getJSONObject(k).optJSONArray("imageinfo")?.optJSONObject(0) ?: continue
            if (ii.optString("mime") in setOf("image/jpeg", "image/png", "image/webp")) urls.add(ii.getString("thumburl"))
            if (urls.size == 4) break
        }
        if (urls.isEmpty()) return "Aucune image trouvée"
        onImages?.invoke(urls)
        return "${urls.size} image(s) affichées à l'écran."
    }

    private fun strip(s: String) = android.text.Html.fromHtml(s, android.text.Html.FROM_HTML_MODE_LEGACY).toString().trim()

    private fun webSearch(q: String): String {
        val html = Services.httpGet("https://html.duckduckgo.com/html/?q=" + Uri.encode(q) + "&kl=fr-fr")
        val links = Regex("class=\"result__a\" href=\"([^\"]+)\"[^>]*>(.*?)</a>", RegexOption.DOT_MATCHES_ALL).findAll(html).toList()
        val snips = Regex("class=\"result__snippet\"[^>]*>(.*?)</a>", RegexOption.DOT_MATCHES_ALL).findAll(html).toList()
        if (links.isEmpty()) return "Aucun résultat web"
        val sb = StringBuilder()
        for (n in 0 until minOf(6, links.size)) {
            var href = links[n].groupValues[1].replace("&amp;", "&")
            Regex("uddg=([^&]+)").find(href)?.let { href = Uri.decode(it.groupValues[1]) }
            sb.append("${n + 1}. ").append(strip(links[n].groupValues[2])).append(" : ")
                .append(strip(snips.getOrNull(n)?.groupValues?.get(1) ?: "")).append("\n   ").append(href).append("\n")
        }
        return sb.toString()
    }

    private fun readPage(url: String): String {
        val html = Services.httpGet(url).replace(Regex("(?is)<(script|style|nav|footer|header)[^>]*>.*?</\\1>"), " ")
        return strip(html.replace(Regex("(?s)<[^>]+>"), " ")).replace(Regex("\\s+"), " ").take(4500)
    }

    companion object {
        private fun t(name: String, desc: String, props: Map<String, String> = emptyMap(), req: List<String> = props.keys.toList()): JSONObject {
            val p = JSONObject()
            props.forEach { (k, v) ->
                val type = when { v.startsWith("int:") -> "integer"; v.startsWith("bool:") -> "boolean"; else -> "string" }
                p.put(k, JSONObject().put("type", type).put("description", v.substringAfter(":", v)))
            }
            return JSONObject().put("name", name).put("description", desc).put("input_schema",
                JSONObject().put("type", "object").put("properties", p).put("required", JSONArray(req)))
        }

        val definitions: JSONArray = JSONArray().apply {
            put(t("open_app", "Ouvre une application par son nom.", mapOf("name" to "Nom de l'app")))
            put(t("list_apps", "Liste les applications installées."))
            put(t("open_url", "Ouvre un lien.", mapOf("url" to "URL complète")))
            put(t("open_browser_search", "Recherche Google dans le navigateur.", mapOf("query" to "Requête")))
            put(t("web_search", "Recherche internet (actualité, faits). Renvoie titres, extraits, liens.", mapOf("query" to "Requête")))
            put(t("read_page", "Lit le texte d'une page web.", mapOf("url" to "URL complète")))
            put(t("wikipedia", "Résumé Wikipédia avec image.", mapOf("query" to "Sujet", "lang" to "fr ou en"), listOf("query")))
            put(t("search_images", "Cherche et affiche des images.", mapOf("query" to "Sujet")))
            put(t("generate_image", "CRÉE une image par IA à partir d'une description (en anglais de préférence) et l'affiche.",
                mapOf("prompt" to "Description détaillée", "orientation" to "square, landscape ou portrait"), listOf("prompt")))
            put(t("save_image", "Enregistre une image (URL ou chemin) dans la Galerie.", mapOf("source" to "URL ou chemin")))
            put(t("describe_image", "Regarde et décrit une photo (URL ou chemin), lit le texte visible.", mapOf("source" to "URL ou chemin", "question" to "Question"), listOf("source")))
            put(t("show_video", "Lit une vidéo (fichier ou lien mp4) dans l'app.", mapOf("source" to "Chemin ou URL")))
            put(t("play_video", "Cherche une vidéo sur YouTube.", mapOf("query" to "Sujet")))
            put(t("record_video", "Ouvre la caméra pour filmer."))
            put(t("open_camera", "Ouvre l'appareil photo."))
            put(t("play_music", "Joue de la musique.", mapOf("query" to "Titre ou artiste")))
            put(t("search_files", "Cherche des fichiers dans le téléphone (hors ligne).", mapOf("query" to "Partie du nom", "kind" to "photo, video, musique, pdf, document"), emptyList()))
            put(t("open_file", "Ouvre un fichier.", mapOf("path" to "Chemin")))
            put(t("share_file", "Partage un fichier.", mapOf("path" to "Chemin")))
            put(t("delete_file", "Supprime un fichier (demande l'autorisation).", mapOf("path" to "Chemin")))
            put(t("read_text_file", "Lit un fichier texte.", mapOf("path" to "Chemin")))
            put(t("create_pdf", "Crée un PDF (titre + texte, # pour les titres) enregistré dans Téléchargements/Jarvis et l'ouvre.",
                mapOf("title" to "Titre", "content" to "Texte complet")))
            put(t("create_code", "Crée un fichier de code : le code s'affiche dans une carte copiable. N'écris JAMAIS le code dans ta réponse.", mapOf("filename" to "Nom avec extension, ex tri.py", "code" to "Code complet")))
            put(t("create_document", "Crée un fichier texte (txt, md, html, csv).", mapOf("name" to "Nom avec extension", "content" to "Contenu")))
            put(t("download_file", "Télécharge un fichier depuis internet (demande l'autorisation).", mapOf("url" to "URL", "name" to "Nom du fichier"), listOf("url")))
            put(t("search_contacts", "Cherche un contact.", mapOf("name" to "Nom")))
            put(t("call_contact", "Appelle un contact.", mapOf("name" to "Nom")))
            put(t("call", "Appelle un numéro.", mapOf("number" to "Numéro")))
            put(t("dial", "Ouvre le composeur.", mapOf("number" to "Numéro")))
            put(t("send_sms", "Prépare un SMS à valider.", mapOf("number" to "Numéro", "message" to "Texte")))
            put(t("send_sms_now", "Envoie un SMS (demande l'autorisation).", mapOf("number" to "Numéro", "message" to "Texte")))
            put(t("read_sms", "Lit les derniers SMS (demande l'autorisation).", mapOf("count" to "int:Nombre"), emptyList()))
            put(t("whatsapp", "Ouvre WhatsApp avec un message prêt (numéro avec indicatif pays).", mapOf("number" to "Numéro", "message" to "Texte"), listOf("number")))
            put(t("send_email", "Prépare un e-mail.", mapOf("to" to "Adresse", "subject" to "Objet", "body" to "Texte"), listOf("to")))
            put(t("share_text", "Partage un texte.", mapOf("text" to "Texte")))
            put(t("set_alarm", "Crée une alarme.", mapOf("hour" to "int:Heure 0-23", "minute" to "int:Minute", "label" to "Nom"), listOf("hour")))
            put(t("set_timer", "Lance un minuteur.", mapOf("seconds" to "int:Secondes", "label" to "Nom"), listOf("seconds")))
            put(t("add_calendar_event", "Ajoute un événement à l'agenda.", mapOf("title" to "Titre", "start" to "ISO ex 2026-11-20T14:30:00", "minutes" to "int:Durée"), listOf("title", "start")))
            put(t("read_calendar", "Lit les événements à venir.", mapOf("days" to "int:Jours"), emptyList()))
            put(t("note_add", "Enregistre une note.", mapOf("text" to "Texte")))
            put(t("note_list", "Liste les notes."))
            put(t("note_clear", "Efface les notes (demande l'autorisation)."))
            put(t("get_location", "Donne la position et l'adresse."))
            put(t("weather", "Météo actuelle et 3 jours (ville, ou position si vide).", mapOf("city" to "Ville"), emptyList()))
            put(t("convert_currency", "Convertit une somme (codes ISO : EUR, USD, XOF…).", mapOf("amount" to "Montant", "from" to "Devise source", "to" to "Devise cible")))
            put(t("navigate", "Lance le GPS.", mapOf("destination" to "Lieu")))
            put(t("flashlight", "Allume (on=true) ou ÉTEINT (on=false) la lampe torche.", mapOf("on" to "bool:true pour allumer, false pour éteindre")))
            put(t("set_volume", "Règle le volume.", mapOf("percent" to "int:0-100")))
            put(t("adjust_volume", "Monte ou baisse le volume.", mapOf("direction" to "up ou down")))
            put(t("adjust_brightness", "Augmente (+) ou baisse (−) la luminosité de N pour cent.", mapOf("delta" to "int:Ex 20 ou -20")))
            put(t("set_brightness", "Règle la luminosité.", mapOf("percent" to "int:0-100")))
            put(t("set_ringer", "Mode sonnerie.", mapOf("mode" to "normal, vibrate ou silent")))
            put(t("battery", "Niveau de batterie."))
            put(t("device_info", "Modèle, Android, stockage et mémoire."))
            put(t("get_time", "Date et heure."))
            put(t("calculate", "Calcule exactement une expression ou résout une équation (jusqu'au 2e degré et bicarrée).", mapOf("expression" to "Ex: 345*12 ou x²-5x-6=0")))
            put(t("clipboard_get", "Lit le presse-papiers."))
            put(t("clipboard_set", "Copie un texte.", mapOf("text" to "Texte")))
            put(t("open_settings", "Ouvre un réglage.", mapOf("page" to "wifi, bluetooth, display, sound, apps, location, battery, airplane, hotspot, nfc, main"), emptyList()))
            put(t("read_screen", "Lit les textes de l'écran (accessibilité)."))
            put(t("click_text", "Touche l'élément portant ce texte.", mapOf("text" to "Texte")))
            put(t("type_text", "Écrit dans le champ actif.", mapOf("text" to "Texte")))
            put(t("scroll", "Fait défiler.", mapOf("direction" to "down ou up"), emptyList()))
            put(t("press", "Bouton système.", mapOf("button" to "back, home, recents, notifications, quick_settings, lock, screenshot, power")))
            put(t("wait", "Attend un instant.", mapOf("ms" to "int:Millisecondes"), emptyList()))
            put(t("routine_save", "Enregistre une routine locale de 1 à 8 étapes non destructives. Une première étape conditionnelle facultative peut être if_battery_below avec args.percent (1 à 99), ou if_charging. Les actions suivantes : open_app, open_settings, set_volume, adjust_volume, set_brightness, adjust_brightness, set_ringer, flashlight.", mapOf("name" to "Nom de routine", "steps" to "Étapes : action + args")))
            put(t("routine_list", "Liste les routines enregistrées sur cet appareil."))
            put(t("routine_run", "Exécute une routine enregistrée après confirmation explicite.", mapOf("name" to "Nom de routine")))
            put(t("routine_schedule", "Programme une routine pour une seule exécution dans 1 à 10080 minutes. En arrière-plan, seules les actions volume et lampe torche sont autorisées. La programmation est perdue au redémarrage.", mapOf("name" to "Nom de routine", "delay_minutes" to "int:Délai en minutes")))
            put(t("routine_schedules", "Liste les routines programmées et leur délai approximatif."))
            put(t("routine_history", "Affiche les 50 dernières exécutions automatiques et leurs résultats."))
            put(t("routine_schedule_cancel", "Annule une routine programmée par son identifiant.", mapOf("id" to "int:Identifiant de programmation")))
            put(t("routine_delete", "Supprime une routine enregistrée.", mapOf("name" to "Nom de routine")))
        }
    }
}
