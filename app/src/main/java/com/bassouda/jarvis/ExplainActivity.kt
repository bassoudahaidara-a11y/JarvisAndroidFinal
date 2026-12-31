package com.bassouda.jarvis

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.webkit.WebView
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** Démonstration 3D intégrée à Jarvis : on montre, on raconte, on discute, puis on crée. */
class ExplainActivity : Activity() {
    private lateinit var web: WebView
    private var voice: TextToSpeech? = null
    private var request = ""
    private var steps = JSONArray()
    private var index = 0
    private var busy = false

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        web = WebView(this).apply { settings.javaScriptEnabled = true; settings.allowFileAccess = false }
        fun round(label: String, action: () -> Unit) = Button(this).apply {
            text = label; textSize = 20f; setOnClickListener { action() }
            background = android.graphics.drawable.GradientDrawable().apply { setColor(0xCC0E7490.toInt()); setCornerRadius(100f) }
        }
        val bar = LinearLayout(this).apply {
            setGravity(android.view.Gravity.CENTER)
            listOf(round("✕") { finish() }, round("🔊") { say() }, round("🎤") { listen() }, round("✅") { send("créer", true) })
                .forEach { addView(it, LinearLayout.LayoutParams(150, 130).apply { setMargins(16, 8, 16, 16) }) }
        }
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setBackgroundColor(0xFF070B18.toInt()); fitsSystemWindows = true
            addView(web, LinearLayout.LayoutParams(-1, 0, 1f)); addView(bar)
        })
        voice = TextToSpeech(this) {
            voice?.language = java.util.Locale.FRANCE
            runOnUiThread { send(intent.getStringExtra("demande") ?: "Explique ce que tu sais faire.", false) }
        }
    }

    override fun onDestroy() { voice?.shutdown(); web.destroy(); super.onDestroy() }

    private fun say() {
        val step = steps.optJSONObject(index) ?: return
        voice?.speak(step.optString("nom") + ". " + step.optString("texte"), TextToSpeech.QUEUE_FLUSH, null, "e")
    }

    private fun listen() {
        voice?.stop()
        try {
            startActivityForResult(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "fr-FR"), 1)
        } catch (_: Exception) { Toast.makeText(this, "Micro indisponible.", Toast.LENGTH_SHORT).show() }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(code: Int, result: Int, data: Intent?) {
        super.onActivityResult(code, result, data)
        val said = data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull() ?: return
        val s = FrenchRepair.plain(said)
        when {
            s in listOf("ferme", "merci", "retour", "quitte") -> finish()
            Regex("""^(cree|creer|vas y cree|d'accord cree)\b( le| la| ca)?$""").matches(s) -> send(said, true)
            else -> send(said, false)
        }
    }

    private fun message(t: String) = web.loadDataWithBaseURL(null,
        "<body style='background:#070B18;color:#67E8F9;font:20px sans-serif;display:flex;height:95vh;align-items:center;justify-content:center;text-align:center'>$t", "text/html", "utf-8", null)

    private fun send(said: String, create: Boolean) {
        if (busy) return
        if (create && steps.length() == 0) return
        busy = true; voice?.stop()
        val news = !create && Regex("actualit|internet|dernieres|nouvelles|recherche").containsMatchIn(FrenchRepair.plain(said))
        if (!create) request = if (request.isEmpty()) said else "$request\nJe dis : $said"
        val prompt = if (create) "$request\nÉléments validés : $steps\nCRÉE maintenant : un seul bloc ```html complet, jouable au doigt, design moderne."
            else if (steps.length() > 0) "$request\nÉléments actuels : $steps\nModifie ou rassemble selon ma dernière phrase. Réponds en JSON."
            else "$request\nMontre-moi en JSON."
        message(if (create) "Je crée…" else if (news) "Je cherche sur Internet…" else "Je prépare…")
        Thread {
            val answer = ask(prompt, news)
            val found = if (create || answer == null) JSONArray() else parse(answer)
            for (i in 0 until found.length()) found.optJSONObject(i)?.let { photo(it) }
            runOnUiThread {
                busy = false
                val html = answer?.let { Regex("```html\\s*([\\s\\S]*?)(```|$)").find(it)?.groupValues?.get(1) }
                when {
                    create && html != null -> { save(html); web.loadDataWithBaseURL("https://localhost/", html, "text/html", "utf-8", null) }
                    found.length() > 0 -> { steps = found; index = 0; draw() }
                    else -> message("Je n'ai pas réussi. Attends un peu puis touche 🎤.")
                }
            }
        }.start()
    }

    private fun ask(prompt: String, news: Boolean): String? {
        val prefs = Store.get(this)
        val keys = listOf("groq_key", "groq_key2", "groq_key3").mapNotNull { prefs.getString(it, "")?.takeIf { k -> k.isNotBlank() } }
        val system = "Français courant. Pour montrer : JSON seul {\"etapes\":[{\"nom\":\"\",\"texte\":\"explication orale courte\",\"personne\":\"nom complet si une personne publique parle, sinon vide\",\"anim\":\"tourne|monte|bat|aucune\",\"formes\":[{\"f\":\"box|sphere|cylinder|cone|torus\",\"t\":[1,1,1],\"p\":[0,1,0],\"r\":[0,0,0],\"c\":\"#38bdf8\"}]}]}. " +
            "Chaque étape est UN élément ou outil reconnaissable, fait de 3 à 10 formes assemblées, tenant dans 6 unités. 4 à 7 étapes. Pour des actualités : une étape par déclaration, avec qui l'a dite, quand et la source ; n'invente rien."
        val models = if (news) listOf("openai/gpt-oss-120b", "openai/gpt-oss-20b") else listOf("openai/gpt-oss-120b", "openai/gpt-oss-20b", "qwen/qwen3.8-27b")
        for (key in keys) for (model in models) try {
            val body = JSONObject().put("model", model).put("max_tokens", 4500).put("messages", JSONArray()
                .put(JSONObject().put("role", "system").put("content", system))
                .put(JSONObject().put("role", "user").put("content", prompt.take(9000))))
            if (model.contains("gpt-oss")) body.put("reasoning_effort", "low")
            if (news) body.put("tools", JSONArray().put(JSONObject().put("type", "browser_search"))).put("tool_choice", "required")
            val c = URL("https://api.groq.com/openai/v1/chat/completions").openConnection() as HttpURLConnection
            c.requestMethod = "POST"; c.doOutput = true; c.connectTimeout = 15000; c.readTimeout = 90000
            c.setRequestProperty("Authorization", "Bearer $key"); c.setRequestProperty("Content-Type", "application/json")
            c.outputStream.use { it.write(body.toString().toByteArray()) }
            if (c.responseCode < 400) return JSONObject(c.inputStream.bufferedReader().readText())
                .getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content")
        } catch (_: Exception) { }
        return null
    }

    /** Lit les étapes, même si la réponse a été coupée. */
    private fun parse(answer: String): JSONArray {
        val out = JSONArray()
        val start = Regex("\"etapes\"\\s*:\\s*\\[").find(answer) ?: return out
        val tokens = org.json.JSONTokener(answer.substring(start.range.last + 1))
        try {
            while (true) {
                val c = tokens.nextClean()
                if (c == ',') continue
                if (c != '{') break
                tokens.back(); out.put(tokens.nextValue())
            }
        } catch (_: Exception) { }
        return out
    }

    /** Photo de la personne citée, prise sur Wikipédia. */
    private fun photo(step: JSONObject) {
        val name = step.optString("personne")
        if (name.isBlank()) return
        try {
            val page = URLEncoder.encode(name.replace(' ', '_'), "UTF-8")
            val c = URL("https://fr.wikipedia.org/api/rest_v1/page/summary/$page").openConnection() as HttpURLConnection
            c.setRequestProperty("User-Agent", "JarvisAndroid"); c.connectTimeout = 8000; c.readTimeout = 8000
            val url = JSONObject(c.inputStream.bufferedReader().readText()).optJSONObject("thumbnail")?.optString("source")
            if (url != null) step.put("photo", url)
        } catch (_: Exception) { }
    }

    private fun draw() {
        val page = assets.open("demo3d.html").bufferedReader().readText()
            .replace("__DATA__", steps.toString().replace("<", "\\u003c"))
        web.setWebChromeClient(object : android.webkit.WebChromeClient() {
            // La page signale l'élément affiché par son titre.
            override fun onReceivedTitle(view: WebView?, title: String?) {
                index = title?.toIntOrNull() ?: return; say()
            }
        })
        web.loadDataWithBaseURL("https://localhost/", page, "text/html", "utf-8", null)
    }

    private fun save(html: String) {
        val name = request.lineSequence().first().replace(Regex("[^\\p{L}\\p{N} ]"), " ").trim().take(40)
        File(filesDir, "creations").apply { mkdirs() }.resolve("$name ${System.currentTimeMillis() % 100000}.txt").writeText("```html\n$html\n```")
        try {
            val values = android.content.ContentValues().apply {
                put("_display_name", "$name.html"); put("mime_type", "text/html"); put("relative_path", "Download/Jarvis")
            }
            contentResolver.insert(android.provider.MediaStore.Files.getContentUri("external_primary"), values)
                ?.let { uri -> contentResolver.openOutputStream(uri)?.use { it.write(html.toByteArray()) } }
        } catch (_: Exception) { }
    }
}
