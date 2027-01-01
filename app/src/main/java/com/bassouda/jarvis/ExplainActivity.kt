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
    private var yes: Button? = null
    private var disk: Button? = null
    private var creation = ""
    private var repairs = 0

    /** Affiche la création ; si son code plante, Groq le corrige (deux essais au plus). */
    private fun showCreation(html: String) {
        // Un « const » modifié par erreur fait planter la page : « let » évite cette panne.
        creation = html.replace(Regex("\\bconst(?=\\s)"), "let")
        disk?.visibility = android.view.View.VISIBLE
        web.setWebChromeClient(object : android.webkit.WebChromeClient() {
            override fun onReceivedTitle(view: WebView?, title: String?) {
                if (title?.startsWith("ERR:") == true && repairs < 2 && !busy) { repairs++; repair(title) }
            }
        })
        web.loadDataWithBaseURL("https://localhost/", guard + creation, "text/html", "utf-8", null)
    }

    private fun htmlOf(answer: String?) =
        answer?.let { Regex("```html\\s*([\\s\\S]*?)(```|$)").find(it)?.groupValues?.get(1) }

    private fun repair(problem: String) {
        busy = true
        val code = creation
        message("Je corrige une erreur…")
        Thread {
            val fixed = htmlOf(ask("Cette page a l'erreur suivante : $problem\nCorrige-la et renvoie le bloc ```html complet.\n```html\n$code\n```", false))
            runOnUiThread { busy = false; showCreation(fixed ?: code) }
        }.start()
    }

    /** Vidéo : passe à l'élément suivant quand la voix a fini. */
    private fun next(done: Int) {
        if (done == index && !busy && done + 1 < steps.length()) web.evaluateJavascript("show(${done + 1})", null)
    }

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        web = WebView(this).apply { settings.javaScriptEnabled = true; settings.allowFileAccess = false }
        fun round(label: String, action: () -> Unit) = Button(this).apply {
            text = label; textSize = 20f; setOnClickListener { action() }
            background = android.graphics.drawable.GradientDrawable().apply { setColor(0xCC0E7490.toInt()); setCornerRadius(100f) }
        }
        val bar = LinearLayout(this).apply {
            setGravity(android.view.Gravity.CENTER)
            listOf(round("✕") { finish() }, round("🔊") { say() }, round("🎤") { listen() }, round("✅") { send("créer", true) }.also { yes = it; it.visibility = android.view.View.GONE },
                round("💾") { chooseFormat() }.also { disk = it; it.visibility = android.view.View.GONE })
                .forEach { addView(it, LinearLayout.LayoutParams(0, 130, 1f).apply { setMargins(8, 8, 8, 16) }) }
        }
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setBackgroundColor(0xFF070B18.toInt()); fitsSystemWindows = true
            addView(web, LinearLayout.LayoutParams(-1, 0, 1f)); addView(bar)
        })
        voice = TextToSpeech(this) {
            voice?.language = java.util.Locale.FRANCE
            voice?.setOnUtteranceProgressListener(object : android.speech.tts.UtteranceProgressListener() {
                override fun onStart(id: String?) {}
                @Deprecated("Deprecated in Java") override fun onError(id: String?) {}
                override fun onDone(id: String?) {
                    val done = id?.toIntOrNull() ?: return
                    web.postDelayed({ next(done) }, 700)
                }
            })
            runOnUiThread { send(intent.getStringExtra("demande") ?: "Explique ce que tu sais faire.", false) }
        }
    }

    override fun onDestroy() { voice?.shutdown(); web.destroy(); super.onDestroy() }

    private fun say() {
        val step = steps.optJSONObject(index) ?: return
        voice?.speak(step.optString("nom") + ". " + step.optString("texte"), TextToSpeech.QUEUE_FLUSH, null, index.toString())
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
        val wanted = Regex("""^(?:enregistre|sauvegarde)\b.*?\b(pdf|html|texte|txt|markdown)\b""").find(s)?.groupValues?.get(1)
        when {
            wanted != null -> save(if (wanted == "texte") "txt" else if (wanted == "markdown") "md" else wanted)
            s.startsWith("enregistre") || s.startsWith("sauvegarde") -> chooseFormat()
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
        val making = Regex("\\b(cree|creer|fabrique|fabriquer|construis|construire|dessine|dessiner|modelise|modeliser|bricole|comment faire)\\b")
        if (!create && making.containsMatchIn(FrenchRepair.plain(said))) yes?.visibility = android.view.View.VISIBLE
        val news = !create && Regex("actualit|internet|dernieres|nouvelles|recherche").containsMatchIn(FrenchRepair.plain(said))
        if (!create) request = if (request.isEmpty()) said else "$request\nJe dis : $said"
        // Après une création, la voix sert à la modifier.
        val change = !create && creation.isNotEmpty() && !news
        repairs = 0
        val prompt = if (change) "Voici la page actuelle :\n```html\n$creation\n```\nModifie-la ainsi : $said\nRenvoie le bloc ```html complet."
            else if (create) "$request\nÉléments validés : $steps\nCRÉE maintenant : un seul bloc ```html complet et court (moins de 250 lignes), sans aucune bibliothèque externe, dessins en canvas, fond sombre, jouable au doigt, design moderne."
            else if (steps.length() > 0) "$request\nÉléments actuels : $steps\nModifie ou rassemble selon ma dernière phrase. Réponds en JSON."
            else "$request\nMontre-moi en JSON."
        message(if (create) "Je crée…" else if (news) "Je cherche sur Internet…" else "Je prépare…")
        Thread {
            val answer = ask(prompt, news)
            val found = if (create || change || answer == null) JSONArray() else parse(answer)
            for (i in 0 until found.length()) found.optJSONObject(i)?.let { photo(it) }
            runOnUiThread {
                busy = false
                val html = htmlOf(answer)
                when {
                    (create || change) && html != null -> showCreation(html)
                    found.length() > 0 -> { steps = found; index = 0; creation = ""; disk?.visibility = android.view.View.VISIBLE; draw() }
                    else -> message("Je n'ai pas réussi. $error<br>Attends un peu puis touche 🎤.")
                }
            }
        }.start()
    }

    private var error = ""

    private fun ask(prompt: String, news: Boolean): String? {
        error = "Ajoute ta clé Groq."
        val prefs = Store.get(this)
        val keys = listOf("groq_key", "groq_key2", "groq_key3").mapNotNull { prefs.getString(it, "")?.takeIf { k -> k.isNotBlank() } }
        val system = "Français courant. Pour montrer : JSON seul {\"etapes\":[{\"nom\":\"\",\"texte\":\"explication orale courte\",\"personne\":\"nom complet si une personne publique parle, sinon vide\",\"anim\":\"tourne|monte|bat|aucune\",\"formes\":[{\"f\":\"box|sphere|cylinder|cone|torus\",\"t\":[1,1,1],\"p\":[0,1,0],\"r\":[0,0,0],\"c\":\"#38bdf8\"}]}]}. " +
            "Pour une histoire ou un conte, ne dessine PAS les personnages avec des formes : chaque étape a \"persos\" (1 à 3 parmi lion, lievre, tortue, singe, elephant, crocodile, hyene, souris, oiseau, homme, femme, enfant, fille, vieux, arbre, maison), \"decor\" (village, foret, fleuve, brousse ou nuit, selon l'endroit de la scène), \"qui\" (celui qui parle) et \"formes\":[] ; 6 à 10 scènes, avec une morale. " +
            "Pour expliquer pourquoi ou comment, ou raconter : des scènes qui se suivent comme une vidéo, avec du mouvement (anim). Chaque étape est UN élément, personnage ou outil reconnaissable, fait de 3 à 10 formes assemblées, tenant dans 6 unités. 4 à 7 étapes. Pour des actualités : une étape par déclaration, avec qui l'a dite, quand et la source ; n'invente rien."
        val models = if (news) listOf("openai/gpt-oss-120b", "openai/gpt-oss-20b") else listOf("openai/gpt-oss-120b", "openai/gpt-oss-20b", "qwen/qwen3.8-27b")
        for (key in keys) for (model in models) try {
            val body = JSONObject().put("model", model).put("max_tokens", 4500).put("messages", JSONArray()
                .put(JSONObject().put("role", "system").put("content", system))
                .put(JSONObject().put("role", "user").put("content", prompt.take(24000))))
            if (model.contains("gpt-oss")) body.put("reasoning_effort", "low")
            if (news) body.put("tools", JSONArray().put(JSONObject().put("type", "browser_search"))).put("tool_choice", "required")
            val c = URL("https://api.groq.com/openai/v1/chat/completions").openConnection() as HttpURLConnection
            c.requestMethod = "POST"; c.doOutput = true; c.connectTimeout = 15000; c.readTimeout = 90000
            c.setRequestProperty("Authorization", "Bearer $key"); c.setRequestProperty("Content-Type", "application/json")
            c.outputStream.use { it.write(body.toString().toByteArray()) }
            val status = c.responseCode
            if (status >= 400) error = "Erreur Groq $status."
            if (status < 400) return JSONObject(c.inputStream.bufferedReader().readText())
                .getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content")
        } catch (_: Exception) { error = "Connexion impossible." }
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

    /** Au lieu d'un écran vide, montre l'erreur de la page. */
    private val guard = "<script>window.onerror=function(m,u,l){var d=document.createElement('div');" +
        "d.style.cssText='position:fixed;left:8px;right:8px;top:50px;z-index:99999;background:#7f1d1d;color:#fff;padding:12px;border-radius:12px;font:15px sans-serif';" +
        "document.title='ERR:'+m+' (ligne '+l+')';d.textContent='Erreur : '+m+' (ligne '+l+'). Touche le micro et dis : recommence.';document.documentElement.appendChild(d)}</script>"

    private fun demoPage(): String {
        val three = assets.open("three.min.js").bufferedReader().readText()
        return assets.open("demo3d.html").bufferedReader().readText()
            .replace("__DATA__", steps.toString().replace("<", "\\u003c"))
            .replace("<script src=\"https://cdnjs.cloudflare.com/ajax/libs/three.js/r128/three.min.js\"></script>", guard + "<script>" + three + "</script>")
    }

    private fun draw() {
        val page = demoPage()
        web.setWebChromeClient(object : android.webkit.WebChromeClient() {
            // La page signale l'élément affiché par son titre.
            override fun onReceivedTitle(view: WebView?, title: String?) {
                index = title?.toIntOrNull() ?: return; say()
            }
        })
        web.loadDataWithBaseURL("https://localhost/", page, "text/html", "utf-8", null)
    }

    private fun chooseFormat() {
        if (creation.isEmpty() && steps.length() == 0) return
        val formats = arrayOf("HTML (à ouvrir et manipuler)", "PDF (à lire ou imprimer)", "Texte (.txt)", "Markdown (.md)")
        android.app.AlertDialog.Builder(this).setTitle("Enregistrer en quel format ?")
            .setItems(formats) { _, i -> save(listOf("html", "pdf", "txt", "md")[i]) }.show()
    }

    private fun content(): String {
        if (creation.isNotEmpty()) return creation
        return (0 until steps.length()).mapNotNull { steps.optJSONObject(it) }
            .joinToString("\n\n") { "## ${it.optString("nom")}\n${it.optString("texte")}" }
    }

    private fun pdf(out: java.io.OutputStream) {
        val doc = android.graphics.pdf.PdfDocument()
        val paint = android.text.TextPaint().apply { textSize = 11f; isAntiAlias = true }
        val layout = android.text.StaticLayout.Builder.obtain(content(), 0, content().length, paint, 515).build()
        var line = 0
        var number = 1
        while (line < layout.lineCount) {
            val page = doc.startPage(android.graphics.pdf.PdfDocument.PageInfo.Builder(595, 842, number++).create())
            val top = layout.getLineTop(line)
            var end = line
            while (end < layout.lineCount && layout.getLineBottom(end) - top <= 762) end++
            if (end == line) end++
            page.canvas.translate(40f, 40f)
            page.canvas.clipRect(0, 0, 515, layout.getLineBottom(end - 1) - top)
            page.canvas.translate(0f, -top.toFloat())
            layout.draw(page.canvas)
            doc.finishPage(page)
            line = end
        }
        doc.writeTo(out)
        doc.close()
    }

    /** N'enregistre que sur demande, dans Téléchargements/Jarvis. */
    private fun save(format: String) {
        if (creation.isEmpty() && steps.length() == 0) return
        val name = request.lineSequence().first().replace(Regex("[^\\p{L}\\p{N} ]"), " ").trim().take(40).ifEmpty { "jarvis" }
        val mime = mapOf("html" to "text/html", "pdf" to "application/pdf", "txt" to "text/plain", "md" to "text/markdown")
        val done = try {
            val values = android.content.ContentValues().apply {
                put("_display_name", "$name.$format"); put("mime_type", mime[format]); put("relative_path", "Download/Jarvis")
            }
            val uri = contentResolver.insert(android.provider.MediaStore.Files.getContentUri("external_primary"), values)
            uri != null && contentResolver.openOutputStream(uri)?.use { out ->
                when (format) {
                    "pdf" -> pdf(out)
                    "html" -> out.write((if (creation.isNotEmpty()) creation else demoPage()).toByteArray())
                    else -> out.write(content().toByteArray())
                }
                true
            } == true
        } catch (_: Exception) { false }
        Toast.makeText(this, if (done) "Enregistré dans Téléchargements/Jarvis." else "Enregistrement impossible.", Toast.LENGTH_LONG).show()
    }
}
