package com.bassouda.jarvis

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Routines locales chiffrées. Une routine ne contient que des actions non destructives. */
object DeviceRoutineStore {
    data class Routine(val name: String, val steps: List<JSONObject>)

    private const val KEY = "jarvis_device_routines_v1"
    private val allowed = setOf(
        "open_app", "open_settings", "set_volume", "adjust_volume",
        "set_brightness", "adjust_brightness", "set_ringer", "flashlight"
    )
    private val conditions = setOf("if_battery_below", "if_charging")

    @Synchronized
    fun list(context: Context): List<Routine> {
        val raw = Store.get(context).getString(KEY, null) ?: return emptyList()
        val array = try { JSONArray(raw) } catch (_: Exception) { return emptyList() }
        return (0 until array.length()).mapNotNull { index ->
            val obj = array.optJSONObject(index) ?: return@mapNotNull null
            val name = obj.optString("name").trim()
            val stepsJson = obj.optJSONArray("steps") ?: return@mapNotNull null
            val steps = (0 until stepsJson.length()).mapNotNull { stepsJson.optJSONObject(it) }
            if (name.isBlank() || steps.isEmpty()) null else Routine(name, steps)
        }
    }

    @Synchronized
    fun save(context: Context, name: String, steps: JSONArray): String {
        val clean = name.trim().replace(Regex("\\s+"), " ").take(40)
        if (clean.length < 2) return "Donne un nom de routine valide."
        if (steps.length() !in 1..8) return "Une routine doit contenir de 1 à 8 étapes."
        val safeSteps = JSONArray()
        for (i in 0 until steps.length()) {
            val step = steps.optJSONObject(i) ?: return "Étape ${i + 1} invalide."
            val action = step.optString("action")
            if (action in conditions && i != 0) return "Une condition doit être placée au début de la routine."
            if (action !in allowed && action !in conditions) return "Action non autorisée dans une routine : $action."
            val args = step.optJSONObject("args") ?: JSONObject()
            when (action) {
                "if_battery_below" -> {
                    val percent = args.optInt("percent", -1)
                    if (percent !in 1..99) return "Le seuil de batterie doit être compris entre 1 et 99."
                }
                "if_charging" -> Unit
                "set_volume", "set_brightness" -> {
                    val percent = args.optInt("percent", -1)
                    if (percent !in 0..100) return "Le pourcentage doit être compris entre 0 et 100."
                }
                "adjust_brightness" -> {
                    if (args.optInt("delta", 0) !in -100..100) return "Variation de luminosité invalide."
                }
                "set_ringer" -> {
                    if (args.optString("mode") !in setOf("normal", "silent", "vibrate")) return "Mode de sonnerie invalide."
                }
                "flashlight" -> {
                    if (!args.has("on")) return "Précise si la lampe doit être allumée ou éteinte."
                }
                "open_app" -> if (args.optString("name").isBlank()) return "Nom d'application manquant."
            }
            safeSteps.put(JSONObject().put("action", action).put("args", args))
        }
        val routines = list(context).filterNot { it.name.equals(clean, true) }
        if (routines.size >= 20) return "Limite de 20 routines atteinte. Supprime-en une avant d'en ajouter."
        val out = JSONArray()
        (routines + Routine(clean, (0 until safeSteps.length()).map { safeSteps.getJSONObject(it) })).forEach { routine ->
            val arr = JSONArray()
            routine.steps.forEach { arr.put(it) }
            out.put(JSONObject().put("name", routine.name).put("steps", arr))
        }
        Store.get(context).edit().putString(KEY, out.toString()).apply()
        return "Routine « $clean » enregistrée avec ${safeSteps.length()} étape(s)."
    }

    @Synchronized
    fun find(context: Context, name: String): Routine? =
        list(context).firstOrNull { it.name.equals(name.trim(), true) }

    @Synchronized
    fun delete(context: Context, name: String): Boolean {
        val old = list(context)
        val next = old.filterNot { it.name.equals(name.trim(), true) }
        if (next.size == old.size) return false
        val out = JSONArray()
        next.forEach { routine ->
            val arr = JSONArray()
            routine.steps.forEach { arr.put(it) }
            out.put(JSONObject().put("name", routine.name).put("steps", arr))
        }
        Store.get(context).edit().putString(KEY, out.toString()).apply()
        return true
    }
}
