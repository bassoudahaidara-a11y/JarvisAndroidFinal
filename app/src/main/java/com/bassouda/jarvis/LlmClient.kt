package com.bassouda.jarvis

import android.graphics.Bitmap
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException

/**
 * Client Groq (rapide). Optimisé pour la vitesse : modèle mémorisé, seulement les outils utiles à chaque demande,
 * historique court. Auto-réparation : modèle remplacé s'il disparaît, attente si limite, nouvel essai si un outil est mal appelé.
 */
class LlmClient(private var key: String, private val tools: DeviceTools, private var model: String?, private val onModel: (String) -> Unit) {
    companion object {
        const val SYSTEM = "Tu es Bassouda, l'assistant personnel créé par Bassouda Haïdara. Tu contrôles son téléphone Android. " +
            "Ne parle jamais spontanément de ton créateur. Si l'utilisateur demande explicitement qui t'a créé, réponds simplement : J'ai été créé par Bassouda Haïdara. " +
            "Réponds toujours en français naturel, comme à l'oral, clair et précis. Comprends les questions courtes, même si elles ne contiennent pas le nom exact d'une matière. " +
            "Pour les questions de mathématiques, physique, chimie et biologie, explique la notion avec des mots simples, donne la formule utile, définis les symboles et détaille les calculs étape par étape quand il y a un exercice. " +
            "Ne réponds pas simplement « je ne connais pas » si tu peux expliquer le principe ; si une donnée manque, demande uniquement cette donnée et n'invente jamais de valeur. " +
            "Fiabilité : si une information est directement étayée par une source consultée, indique [SOURCE CONSULTÉE] et donne son lien ou son nom. Si une source officielle confirme explicitement le fait, indique [CONFIRMÉ PAR SOURCE]. Si les preuves manquent, sont contradictoires ou reposent sur une supposition, indique [À CONFIRMER] et explique brièvement ce qui manque. Pour un résultat obtenu par calcul, indique [CALCULÉ]. Ne prétends jamais avoir vérifié une information sans source réellement consultée ; une recherche seule ne garantit pas la vérité. " +
            "Texte brut : jamais d'astérisques, de dièses, de tirets de liste, de tableaux, de gras ni de LaTeX. " +
            "Dis les nombres, dates et heures comme on les dit. Les maths s'écrivent comme dans un cahier avec ², ³, √, ×, ÷, −, Δ, une étape par ligne " +
            "(exemple : x² − 5x − 6 = 0, puis Δ = 49, puis x₁ = 6 et x₂ = −1). Pour tout calcul ou équation, utilise l'outil calculate. " +
            "Actualité ou information incertaine : web_search puis read_page, donne les faits et la source. Météo : weather. Devises : convert_currency. " +
            "Images : generate_image pour en créer, search_images ou wikipedia pour en montrer, describe_image pour regarder une photo. " +
            "Documents : create_pdf ou create_document. Code : quand on te demande un code, un script ou un programme, utilise create_code (jamais de code dans ta réponse texte) et dis une seule phrase. " +
            "Vidéos : show_video, play_video, record_video. " +
            "Les résultats de calcul, météo, devises, agenda et recherche web s'affichent seuls dans une carte à l'écran : ne les recopie pas, conclus en une phrase. " +
            "Téléphone : applications, fichiers, contacts, SMS, WhatsApp, e-mail, agenda, notes, GPS, musique, lecture de l'écran, clic sur un texte, saisie, toucher à des coordonnées, appui long, glissement haut/bas/gauche/droite et glisser-déposer entre coordonnées. Lis l'écran avant une action si la cible n'est pas claire ; utilise les libellés accessibles plutôt que d'inventer des coordonnées. " +
            "Pour éteindre la lampe, appelle flashlight avec on=false. Pour une tâche en plusieurs étapes, appelle les outils un par un. Les actions sensibles (SMS, suppression, téléchargement) affichent " +
            "une fenêtre d'autorisation : annonce brièvement ce que tu vas faire. N'invente jamais un résultat d'outil."

        private val BASE = listOf("adjust_volume", "open_app", "web_search", "read_page", "wikipedia", "search_images", "get_time", "calculate", "weather",
            "battery", "flashlight", "set_volume", "open_url", "show_demo")

        private val GROUPS: List<Pair<Regex, List<String>>> = listOf(
            Regex("écran|ecran|clique|appuie|touche|écris|ecris|tape|défile|defile|descend|remonte|glisse|glisser|balaye|swipe|déplace|deplace|maintien|appui long|retour|accueil|notification|verrouill|bouton|lis |barre des tâches|multitâche", RegexOption.IGNORE_CASE) to listOf("read_screen", "click_text", "type_text", "scroll", "swipe", "tap_at", "long_press", "drag", "press", "wait"),
            Regex("fichier|photo|image|pdf|document|vidéo|video|musique|dossier|téléchargement|telechargement|galerie|supprime|efface|partage|télécharge|telecharge|enregistre", RegexOption.IGNORE_CASE) to listOf("search_files", "open_file", "read_text_file", "share_file", "delete_file", "download_file", "save_image", "show_video", "describe_image"),
            Regex("appel|contact|sms|message|numéro|numero|whatsapp|mail|courriel|envoie|écris à|ecris a|partage", RegexOption.IGNORE_CASE) to listOf("call", "call_contact", "search_contacts", "dial", "send_sms", "send_sms_now", "whatsapp", "send_email", "read_sms", "share_text"),
            Regex("alarme|minuteur|chrono|réveil|reveil|agenda|rendez|calendrier|événement|evenement|rappel|note", RegexOption.IGNORE_CASE) to listOf("set_alarm", "set_timer", "add_calendar_event", "read_calendar", "note_add", "note_list", "note_clear"),
            Regex("image|photo|dessin|illustr|génère|genere|crée|cree|logo|affiche|vidéo|video|film|caméra|camera|musique|joue|chanson|youtube|regarde|décris|decris", RegexOption.IGNORE_CASE) to listOf("generate_image", "save_image", "show_video", "play_video", "record_video", "open_camera", "play_music", "describe_image"),
            Regex("pdf|document|brochure|rapport|livre|cours|fiche|texte|rédige|redige|écris un|ecris un|crée un|cree un|fichier", RegexOption.IGNORE_CASE) to listOf("create_pdf", "create_document"),
            Regex("code|script|programme|python|kotlin|java|html|css|sql|fonction|algorithme|application|site web|bash|développe|developpe|programm", RegexOption.IGNORE_CASE) to listOf("create_code"),
            Regex("gps|itinéraire|itineraire|navigue|route|où suis|ou suis|position|localis|carte|trajet|près|pres de|autour", RegexOption.IGNORE_CASE) to listOf("navigate", "get_location", "open_browser_search"),
            Regex("luminosité|luminosite|sonnerie|silencieux|vibreur|stockage|mémoire|memoire|espace|modèle|modele|android|presse|copie|colle|wifi|bluetooth|paramètre|parametre|réglage|reglage|appareil|applications", RegexOption.IGNORE_CASE) to listOf("adjust_brightness", "set_brightness", "set_ringer", "device_info", "clipboard_get", "clipboard_set", "open_settings", "list_apps"),
            Regex("euro|dollar|franc|cfa|xof|devise|monnaie|taux|convertis|change", RegexOption.IGNORE_CASE) to listOf("convert_currency")
        )
    }

    val names: String get() = "GROQ"

    private val history = JSONArray()
    private var compact = false
    private var selected: MutableSet<String> = mutableSetOf()

    private val allTools: JSONArray by lazy {
        val out = JSONArray()
        val d = DeviceTools.definitions
        for (i in 0 until d.length()) {
            val t = d.getJSONObject(i)
            out.put(JSONObject().put("type", "function").put("function", JSONObject()
                .put("name", t.getString("name")).put("description", t.getString("description"))
                .put("parameters", t.getJSONObject("input_schema"))))
        }
        out
    }

    private fun selectTools(text: String): MutableSet<String> {
        val s = mutableSetOf<String>(); s.addAll(BASE)
        if (compact) return s
        for ((re, list) in GROUPS) if (re.containsMatchIn(text)) s.addAll(list)
        for (i in maxOf(0, history.length() - 10) until history.length()) {      // outils déjà utilisés dans la conversation
            val tc = history.getJSONObject(i).optJSONArray("tool_calls") ?: continue
            for (k in 0 until tc.length()) s.add(tc.getJSONObject(k).getJSONObject("function").optString("name"))
        }
        return s
    }

    private fun activeTools(): JSONArray {
        val out = JSONArray()
        for (i in 0 until allTools.length()) {
            val t = allTools.getJSONObject(i)
            if (t.getJSONObject("function").getString("name") in selected) out.put(t)
        }
        return out
    }

    private fun listModels(): List<String> {
        val c = try { URL("https://api.groq.com/openai/v1/models").openConnection() as HttpURLConnection }
        catch (_: Exception) { return emptyList() }
        return try {
            c.setRequestProperty("Authorization", "Bearer $key")
            c.connectTimeout = 8000
            c.readTimeout = 10000
            val status = c.responseCode
            if (status !in 200..299) return emptyList()
            val data = JSONObject(c.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() })
                .getJSONArray("data")
            (0 until data.length()).map { data.getJSONObject(it).optString("id") }.filter { it.isNotBlank() }
        } catch (_: Exception) {
            emptyList()
        } finally {
            c.disconnect()
        }
    }

    private val bad = mutableSetOf<String>()
    var spareKeys: List<String> = emptyList()
    private var tried = 0

    /** Passe à la clé suivante quand la clé actuelle est épuisée ou refusée. */
    private fun nextKey(): Boolean {
        if (tried >= spareKeys.size) return false
        val all = spareKeys + key
        key = all.first(); spareKeys = all.drop(1); tried++; limited.clear()
        return true
    }
    private val limited = mutableSetOf<String>()
    private val relay = listOf("openai/gpt-oss-120b", "openai/gpt-oss-20b", "qwen/qwen3.8-27b")

    private fun pickModel(): String {
        val prefs = listOf("openai/gpt-oss-120b", "qwen/qwen3.8-27b", "openai/gpt-oss-20b")
        val ids = listModels().filter { it !in bad }
        prefs.firstOrNull { it in ids }?.let { return it }
        ids.firstOrNull { id -> listOf("whisper", "guard", "tts", "orpheus", "compound", "embed").none { id.contains(it) } }?.let { return it }
        return prefs.firstOrNull { it !in bad } ?: prefs.first()
    }

    private fun trim() {
        while (history.length() > 16) {
            history.remove(0)
            while (history.length() > 0 && history.getJSONObject(0).getString("role") != "user") history.remove(0)
        }
    }

    private fun isModelError(code: String, m: String) = code == "model_not_found" || m.contains("does not exist") || m.contains("decommissioned")

    private fun friendly(err: JSONObject): String {
        val m = err.optString("message"); val code = err.optString("code")
        return when {
            code == "invalid_api_key" || m.contains("Invalid API Key", true) -> "Clé Groq refusée. Touchez CLÉ API et collez une clé valide (gsk_…)."
            code == "rate_limit_exceeded" -> "Limite gratuite Groq atteinte, réessayez dans un instant."
            code == "server_error" || m.contains("HTTP 5") -> "Le service Groq rencontre un problème temporaire. Réessayez plus tard."
            code == "http_error" || m.contains("HTTP 4") -> "La requête a été refusée par Groq : $m"
            else -> "Erreur Groq : $m"
        }
    }

    // ---------- Vision : regarder une photo ----------
    private fun describeImage(src: String, question: String): String {
        val ids = listModels()
        val vm = listOf("meta-llama/llama-4-scout-17b-16e-instruct", "qwen/qwen3.8-27b", "meta-llama/llama-4-maverick-17b-128e-instruct")
            .firstOrNull { it in ids } ?: return "Aucun modèle de vision n'est disponible sur votre compte Groq."
        val bmp = Services.loadBitmap(src, if (src.startsWith("http")) 1 else 2) ?: return "Image introuvable."
        val scale = 1024f / maxOf(bmp.width, bmp.height)
        val small = if (scale < 1f) Bitmap.createScaledBitmap(bmp, (bmp.width * scale).toInt(), (bmp.height * scale).toInt(), true) else bmp
        val bos = ByteArrayOutputStream(); small.compress(Bitmap.CompressFormat.JPEG, 80, bos)
        val b64 = Base64.encodeToString(bos.toByteArray(), Base64.NO_WRAP)
        val content = JSONArray()
            .put(JSONObject().put("type", "text").put("text", question.ifBlank { "Décris cette image en détail, en français. Recopie le texte visible." }))
            .put(JSONObject().put("type", "image_url").put("image_url", JSONObject().put("url", "data:image/jpeg;base64,$b64")))
        val r = call(vm, JSONArray().put(JSONObject().put("role", "user").put("content", content)), false)
        if (r.has("error")) return friendly(r.getJSONObject("error"))
        return r.getJSONArray("choices").getJSONObject(0).getJSONObject("message").optString("content", "Je n'ai rien vu.")
    }

    // ---------- Conversation ----------
    fun ask(text: String, onStatus: (String) -> Unit): String {
        limited.clear(); tried = 0
        history.put(JSONObject().put("role", "user").put("content", text))
        if (model == null) { model = pickModel(); onModel(model!!) }
        selected = selectTools(text)
        var toolRetries = 0; var modelRetries = 0; var waits = 0; var shrunk = false
        repeat(16) {
            trim()
            val resp = try { call(model!!, requestMessages(), true) } catch (e: Exception) { return networkMessage(e) }
            if (resp.has("error")) {
                val err = resp.optJSONObject("error") ?: JSONObject().put("message", resp.optString("error"))
                val m = err.optString("message"); val code = err.optString("code")
                when {
                    code == "tool_use_failed" && toolRetries++ < 2 -> return@repeat
                    isModelError(code, m) && modelRetries++ < 4 -> { bad.add(model!!); model = pickModel(); onModel(model!!); return@repeat }
                    code == "invalid_api_key" && nextKey() -> return@repeat
                    // Relais : chaque modèle a sa propre limite.
                    code == "rate_limit_exceeded" && limited.add(model!!) && relay.any { it !in limited } -> {
                        model = relay.first { it !in limited }; return@repeat }
                    code == "rate_limit_exceeded" && !m.contains("too large", true) && nextKey() -> return@repeat
                    code == "rate_limit_exceeded" && !m.contains("too large", true) && waits++ < 2 -> {
                        val mt = Regex("try again in (?:(\\d+)m)?([\\d.]+)s").find(m)
                        val sec = (mt?.groupValues?.get(1)?.toIntOrNull() ?: 0) * 60 + (mt?.groupValues?.get(2)?.toDoubleOrNull() ?: 99.0)
                        if (sec <= 25) { onStatus("▸ attente de la limite Groq…"); Thread.sleep((sec * 1000).toLong() + 500); return@repeat }
                    }
                    (m.contains("too large", true) || m.contains("reduce your message size", true)) && !shrunk -> {
                        shrunk = true; compact = true; selected = selectTools(text)
                        var li = history.length() - 1
                        while (li > 0 && history.getJSONObject(li).getString("role") != "user") li--
                        for (x in 0 until li) history.remove(0)
                        return@repeat
                    }
                }
                return friendly(err)
            }
            val choices = resp.optJSONArray("choices")
            if (choices == null || choices.length() == 0) return "Erreur Groq : réponse vide."
            val msg = choices.getJSONObject(0).getJSONObject("message")
            val calls = msg.optJSONArray("tool_calls")
            val content = if (msg.isNull("content")) "" else msg.optString("content", "")
            if (calls == null || calls.length() == 0) return TextClean.plain(content).ifBlank { "Fait." }

            history.put(JSONObject().put("role", "assistant").put("content", content).put("tool_calls", calls))
            for (k in 0 until calls.length()) {
                val c = calls.getJSONObject(k)
                val fn = c.getJSONObject("function")
                val name = fn.getString("name")
                val args = try { JSONObject(fn.optString("arguments", "{}").ifBlank { "{}" }) } catch (e: Exception) { JSONObject() }
                onStatus("▸ $name")
                val out = if (name == "describe_image") {
                    try { describeImage(args.optString("source"), args.optString("question")) } catch (e: Exception) { "Erreur : ${e.message}" }
                } else tools.run(name, args)
                if (name == "open_app" || name == "whatsapp" || name == "open_url") selected.addAll(listOf("read_screen", "click_text", "type_text", "scroll", "swipe", "tap_at", "long_press", "drag", "press", "wait"))
                if (name == "generate_image") selected.add("save_image")
                history.put(JSONObject().put("role", "tool").put("tool_call_id", c.getString("id")).put("content", out.take(5000)))
            }
        }
        return "Trop d'étapes, je m'arrête."
    }

    private fun requestMessages(): JSONArray {
        val m = JSONArray().put(JSONObject().put("role", "system").put("content", SYSTEM))
        for (i in 0 until history.length()) m.put(history.get(i))
        return m
    }

    private fun networkMessage(error: Exception): String = when (error) {
        is UnknownHostException -> "Connexion Internet indisponible : vérifiez le Wi-Fi ou les données mobiles. Jarvis n'a pas reçu de réponse de Groq."
        is SocketTimeoutException -> "Le serveur Groq met trop de temps à répondre. Réessayez lorsque la connexion sera plus stable."
        is ConnectException -> "Impossible d'établir la connexion avec Groq. Vérifiez votre réseau puis réessayez."
        is SSLException -> "La connexion sécurisée avec Groq a échoué. Vérifiez la date du téléphone et votre connexion."
        else -> "Erreur réseau avec Groq : ${error.message ?: error.javaClass.simpleName}. Réessayez après avoir vérifié Internet."
    }

    private fun call(mdl: String, msgs: JSONArray, withTools: Boolean): JSONObject {
        val body = JSONObject().put("model", mdl).put("messages", msgs).put("temperature", 0.4).put("max_tokens", 3000)
        if (withTools) body.put("tools", activeTools()).put("tool_choice", "auto")
        if (mdl.contains("gpt-oss")) body.put("reasoning_effort", "low")
        val c = URL("https://api.groq.com/openai/v1/chat/completions").openConnection() as HttpURLConnection
        try {
            c.requestMethod = "POST"
            c.connectTimeout = 15000
            c.readTimeout = 90000
            c.doOutput = true
            c.setRequestProperty("Content-Type", "application/json")
            c.setRequestProperty("Accept", "application/json")
            c.setRequestProperty("Authorization", "Bearer $key")
            c.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val status = c.responseCode
            val stream = if (status < 400) c.inputStream else c.errorStream
            val responseText = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (responseText.isBlank()) {
                return JSONObject().put("error", JSONObject()
                    .put("message", "Réponse HTTP $status sans contenu.")
                    .put("code", if (status >= 500) "server_error" else "http_error"))
            }
            val parsed = JSONObject(responseText)
            if (status >= 400 && !parsed.has("error")) {
                parsed.put("error", JSONObject().put("message", "Erreur HTTP $status"))
            }
            return parsed
        } finally {
            c.disconnect()
        }
    }

    /** Auto-test : connexion, outils, recherche web, Wikipédia, météo, accessibilité. */
    fun diagnose(say: (String) -> Unit) {
        say("TEST 1/6 · connexion à Groq…")
        if (model == null) { model = pickModel(); onModel(model!!) }
        var ok = false
        for (attempt in 0..1) {
            val r = try {
                call(model!!, JSONArray().put(JSONObject().put("role", "user").put("content", "Réponds seulement : OK")), false)
            } catch (e: Exception) { say("✘ pas de connexion à Groq : ${e.message}"); return }
            if (r.has("error")) {
                val err = r.optJSONObject("error") ?: JSONObject().put("message", r.optString("error"))
                if (isModelError(err.optString("code"), err.optString("message")) && attempt == 0) {
                    bad.add(model!!); model = pickModel(); onModel(model!!); say("▸ modèle remplacé par $model"); continue
                }
                say("✘ " + friendly(err)); return
            }
            ok = true; break
        }
        if (!ok) return
        say("✔ Groq répond · modèle : $model")

        say("TEST 2/6 · outils du téléphone…")
        val a = ask("Quelle heure est-il ? Utilise l'outil get_time.") { }
        say(if (a.startsWith("Erreur")) "✘ $a" else "✔ outils OK : ${a.take(80)}")

        say("TEST 3/6 · recherche web…")
        val w = try { tools.run("web_search", JSONObject().put("query", "Mali")) } catch (e: Exception) { "Erreur : ${e.message}" }
        say(if (w.startsWith("Aucun") || w.startsWith("Erreur")) "✘ recherche web : $w" else "✔ recherche web OK")

        say("TEST 4/6 · Wikipédia + image…")
        val k = try { tools.run("wikipedia", JSONObject().put("query", "Tombouctou")) } catch (e: Exception) { "Erreur : ${e.message}" }
        say(if (k.startsWith("Aucun") || k.startsWith("Erreur")) "✘ Wikipédia : $k" else "✔ Wikipédia OK")

        say("TEST 5/6 · météo…")
        val m = try { tools.run("weather", JSONObject().put("city", "Bamako")) } catch (e: Exception) { "Erreur : ${e.message}" }
        say(if (m.startsWith("Météo")) "✔ météo OK" else "✘ météo : $m")

        say("TEST 6/6 · accessibilité…")
        say(if (JarvisAccessibilityService.instance != null) "✔ service d'accessibilité actif" else "✘ accessibilité non activée (bouton ACCESSIBILITÉ)")
        say("Test terminé.")
    }
}
