package com.bassouda.jarvis

import android.app.AlarmManager
import android.app.PendingIntent
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.provider.Settings
import org.json.JSONArray
import org.json.JSONObject

/** Programmation ponctuelle de routines simples. Les alarmes sont perdues au redémarrage. */
object DeviceRoutineScheduler {
    private const val KEY = "jarvis_scheduled_routines_v1"
    private const val ACTION_RUN = "com.bassouda.jarvis.RUN_SCHEDULED_ROUTINE"
    private const val HISTORY_KEY = "jarvis_routine_execution_history_v1"
    private const val MAX_DELAY_MINUTES = 7 * 24 * 60
    private val scheduledActions = setOf("set_volume", "adjust_volume", "flashlight")

    data class Entry(val id: Int, val routineName: String, val triggerAt: Long, val bootCount: Int)

    @Synchronized
    fun list(context: Context): List<Entry> {
        val raw = Store.get(context).getString(KEY, null) ?: return emptyList()
        val array = try { JSONArray(raw) } catch (_: Exception) { return emptyList() }
        return (0 until array.length()).mapNotNull { i ->
            val o = array.optJSONObject(i) ?: return@mapNotNull null
            val id = o.optInt("id", -1)
            val name = o.optString("name").trim()
            val at = o.optLong("at", 0L)
            val boot = o.optInt("boot", -1)
            if (id < 0 || name.isBlank() || at <= 0L || boot != bootCount(context)) null
            else Entry(id, name, at, boot)
        }.also { valid ->
            if (valid.size != array.length()) save(context, valid)
        }
    }

    @Synchronized
    fun schedule(context: Context, routineName: String, delayMinutes: Int): String {
        if (delayMinutes !in 1..MAX_DELAY_MINUTES) return "Le délai doit être compris entre 1 minute et 7 jours."
        val routine = DeviceRoutineStore.find(context, routineName)
            ?: return "Routine introuvable."
        if (routine.steps.any { it.optString("action") !in scheduledActions }) {
            return "Pour une programmation en arrière-plan, cette routine contient une action non prise en charge. Utilise uniquement le volume et la lampe torche."
        }
        if (routine.steps.any { it.optString("action") in setOf("if_battery_below", "if_charging") }) {
            return "Les conditions de routine ne sont pas encore prises en charge dans une programmation."
        }
        val entries = list(context)
        if (entries.size >= 20) return "Limite de 20 programmations atteinte."
        val id = ((System.currentTimeMillis() xor SystemClock.elapsedRealtime()) and 0x7fffffff).toInt()
        val triggerAt = SystemClock.elapsedRealtime() + delayMinutes * 60_000L
        val boot = bootCount(context)
        if (boot < 0) return "Android ne permet pas de vérifier le numéro de démarrage. Programmation indisponible."
        val manager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pending = pendingIntent(context, id)
        manager.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, triggerAt, pending)
        val out = JSONArray()
        (entries + Entry(id, routine.name, triggerAt, boot)).forEach {
            out.put(JSONObject().put("id", it.id).put("name", it.routineName).put("at", it.triggerAt).put("boot", it.bootCount))
        }
        Store.get(context).edit().putString(KEY, out.toString()).apply()
        return "Routine « ${routine.name} » programmée dans ${delayMinutes} minute(s). Cette programmation ponctuelle sera annulée si le téléphone redémarre."
    }

    @Synchronized
    fun cancel(context: Context, id: Int): String {
        val entries = list(context)
        if (entries.none { it.id == id }) return "Programmation introuvable."
        val manager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        manager.cancel(pendingIntent(context, id))
        save(context, entries.filterNot { it.id == id })
        return "Programmation annulée."
    }

    @Synchronized
    fun cancelForRoutine(context: Context, routineName: String): Int {
        val entries = list(context)
        val removed = entries.filter { it.routineName.equals(routineName, true) }
        if (removed.isEmpty()) return 0
        val manager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        removed.forEach { manager.cancel(pendingIntent(context, it.id)) }
        save(context, entries.filterNot { it.routineName.equals(routineName, true) })
        return removed.size
    }

    @Synchronized
    internal fun consume(context: Context, id: Int): String? {
        val entry = list(context).firstOrNull { it.id == id } ?: return null
        save(context, list(context).filterNot { it.id == id })
        return entry.routineName
    }

    @Synchronized
    fun recordExecution(context: Context, routineName: String, result: String) {
        val raw = Store.get(context).getString(HISTORY_KEY, null)
        val history = try { JSONArray(raw ?: "[]") } catch (_: Exception) { JSONArray() }
        val item = JSONObject()
            .put("name", routineName)
            .put("result", result.take(700))
            .put("at", System.currentTimeMillis())
        val next = JSONArray().put(item)
        for (i in 0 until minOf(history.length(), 49)) {
            history.optJSONObject(i)?.let { next.put(it) }
        }
        Store.get(context).edit().putString(HISTORY_KEY, next.toString()).apply()
    }

    fun history(context: Context): List<String> {
        val raw = Store.get(context).getString(HISTORY_KEY, null) ?: return emptyList()
        val array = try { JSONArray(raw) } catch (_: Exception) { return emptyList() }
        return (0 until array.length()).mapNotNull { i ->
            val item = array.optJSONObject(i) ?: return@mapNotNull null
            val name = item.optString("name")
            val result = item.optString("result")
            val at = item.optLong("at", 0L)
            if (name.isBlank() || at <= 0L) null
            else java.text.SimpleDateFormat("dd/MM HH:mm", java.util.Locale.getDefault())
                .format(java.util.Date(at)) + " — $name : $result"
        }
    }

    @Synchronized
    private fun save(context: Context, entries: List<Entry>) {
        val out = JSONArray()
        entries.forEach { out.put(JSONObject().put("id", it.id).put("name", it.routineName).put("at", it.triggerAt).put("boot", it.bootCount)) }
        Store.get(context).edit().putString(KEY, out.toString()).apply()
    }

    private fun bootCount(context: Context): Int = try {
        Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, -1)
    } catch (_: Exception) { -1 }

    private fun pendingIntent(context: Context, id: Int): PendingIntent {
        val intent = Intent(context, ScheduledRoutineReceiver::class.java)
            .setAction(ACTION_RUN).putExtra("schedule_id", id)
        return PendingIntent.getBroadcast(
            context, id, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}

class ScheduledRoutineReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val id = intent?.getIntExtra("schedule_id", -1) ?: return
        if (id < 0) return
        val name = DeviceRoutineScheduler.consume(context, id) ?: return
        val routine = DeviceRoutineStore.find(context, name)
        if (routine == null) {
            DeviceRoutineScheduler.recordExecution(context, name, "Échec : routine supprimée ou introuvable.")
            notifyResult(context, name, "Échec : routine introuvable.")
            return
        }
        val tools = DeviceTools(context.applicationContext)
        val results = mutableListOf<String>()
        try {
            for (step in routine.steps) {
                val action = step.optString("action")
                if (action !in setOf("set_volume", "adjust_volume", "flashlight")) {
                    results += "Action non autorisée : $action"
                    break
                }
                val args = step.optJSONObject("args") ?: JSONObject()
                val result = tools.run(action, args)
                results += "$action : $result"
                if (result.startsWith("Échec", true) || result.startsWith("Erreur", true) ||
                    result.startsWith("Autorisation", true)) break
            }
        } catch (e: Exception) {
            results += "Erreur : ${e.message ?: "inconnue"}"
        }
        val summary = results.joinToString(" ; ").ifBlank { "Aucune action exécutée." }
        DeviceRoutineScheduler.recordExecution(context, name, summary)
        notifyResult(context, name, summary)
    }

    private fun notifyResult(context: Context, name: String, result: String) {
        if (android.os.Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channelId = "jarvis_routine_results"
        if (android.os.Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(
                NotificationChannel(channelId, "Résultats des routines", NotificationManager.IMPORTANCE_DEFAULT)
            )
        }
        val openApp = PendingIntent.getActivity(
            context, 9201,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = if (android.os.Build.VERSION.SDK_INT >= 26) {
            Notification.Builder(context, channelId)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle("Jarvis — Routine terminée")
                .setContentText("$name : $result".take(180))
                .setStyle(Notification.BigTextStyle().bigText("$name : $result"))
                .setAutoCancel(true)
                .setContentIntent(openApp)
                .build()
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(context)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle("Jarvis — Routine terminée")
                .setContentText("$name : $result".take(180))
                .setAutoCancel(true)
                .setContentIntent(openApp)
                .build()
        }
        manager.notify(9201, notification)
    }
}
