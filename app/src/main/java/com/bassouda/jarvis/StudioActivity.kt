package com.bassouda.jarvis

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.util.Base64
import android.webkit.WebView
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** Studio : créer en 3D ou en HTML, analyser une image, avec relais entre trois modèles Groq. */
class StudioActivity : Activity() {
    private lateinit var web: WebView
    private lateinit var input: EditText
    private var image: String? = null
    private var busy = false
    private lateinit var make: Button
    private var voice: android.speech.tts.TextToSpeech? = null
    private var request = ""
    private var plan = ""

    private fun round(color: String) = GradientDrawable(GradientDrawable.Orientation.TL_BR,
        intArrayOf(Color.parseColor(color), Color.parseColor("#10253F"))).apply {
        setCornerRadius(80f); setStroke(2, Color.parseColor("#3BC9E6"))
    }
    private fun button(label: String, action: (android.view.View) -> Unit) = Button(this).apply {
        text = label; setAllCaps(false); minWidth = 0; minHeight = 0; setPadding(36, 22, 36, 22); stateListAnimator = null; setTextColor(Color.WHITE); background = round("#0E3A4A")
        setOnClickListener { action(it) }
    }

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        web = WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.allowFileAccess = false
            settings.allowContentAccess = false
        }
        input = EditText(this).apply {
            hint = "Crée une maison en 3D, un jeu…"; setTextColor(Color.WHITE)
            setHintTextColor(Color.GRAY); background = round("#0B1620"); setPadding(40, 30, 40, 30)
        }
        make = button("✨ Créer maintenant") { create(true) }.apply { visibility = android.view.View.GONE }
        voice = android.speech.tts.TextToSpeech(this) { voice?.language = java.util.Locale.FRANCE }
        voice?.setOnUtteranceProgressListener(object : android.speech.tts.UtteranceProgressListener() {
            override fun onStart(id: String?) {}
            @Deprecated("Deprecated in Java") override fun onError(id: String?) {}
            override fun onDone(id: String?) {
                val done = id?.removePrefix("scene_")?.toIntOrNull() ?: return
                runOnUiThread { advance(done) }
            }
        })
        val title = TextView(this).apply {
            text = "J.A.R.V.I.S. · STUDIO"; textSize = 17f; typeface = android.graphics.Typeface.MONOSPACE; setTextColor(Color.parseColor("#2BE0E8")); setPadding(12, 0, 0, 0)
        }
        val top = LinearLayout(this).apply {
            setGravity(android.view.Gravity.CENTER_VERTICAL)
            addView(title, LinearLayout.LayoutParams(0, -2, 1f))
            addView(button("⋯") { menu(it, listOf(
                "Mes outils" to { tools() }, "Nouveau" to { reset() }, "Annuler" to { undo() }, "Écouter / rejouer" to { listen() },
                "Silence" to { voice?.stop(); Unit }, "Voir le code" to { showCode() }, "Copier le code" to { copy() },
                "Partager" to { share() }, "Mes créations" to { gallery() }, "Enregistrer le fichier" to { export() }, "Mes clés" to { keys() })) })
        }
        val bar = LinearLayout(this).apply {
            setGravity(android.view.Gravity.CENTER_VERTICAL)
            addView(button("＋") { v ->
                val kinds = listOf("Histoire", "Leçon animée", "Objet 3D", "Jeu", "Affiche", "Site web", "Logo", "Application", "Calculatrice", "Exposé", "Schéma", "Menu ou flyer", "CV")
                menu(v, listOf<Pair<String, () -> Unit>>("Mes créations" to { gallery() }, "Ajouter une image" to {
                    startActivityForResult(Intent(Intent.ACTION_GET_CONTENT).setType("image/*"), 1)
                }) + kinds.map { kind -> kind to { plan = ""; input.setText("Crée : $kind, "); input.setSelection(input.text.length) } })
            })
            addView(input, LinearLayout.LayoutParams(0, -2, 1f))
            addView(button("🎤") {
                voice?.stop(); scenes = null
                try { startActivityForResult(Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                    .putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE, "fr-FR"), 3) }
                catch (_: Exception) { toast("Micro indisponible.") }
            })
            addView(button("➤") { create(false) })
        }
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setBackgroundColor(Color.parseColor("#070B18"))
            fitsSystemWindows = true; setPadding(16, 16, 16, 16)
            addView(top); addView(web, LinearLayout.LayoutParams(-1, 0, 1f)); addView(make); addView(bar)
        })
        controls = listOf(top, bar)
        web.setOnTouchListener { _, _ -> if (scenes != null) peek(); false }
        val saved = File(filesDir, "studio.txt")
        show(if (saved.exists()) saved.readText() else "Que voulez-vous voir ? Écrivez votre idée, puis touchez ➤.")
        if (!saved.exists()) tools()
        intent.getStringExtra("demande")?.let { input.setText(it); create(false) }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(request: Int, result: Int, data: Intent?) {
        super.onActivityResult(request, result, data)
        if (request == 3) {
            data?.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let { input.setText(it); create(false) }
            return
        }
        val uri = data?.data ?: return
        if (request == 2) {
            try { contentResolver.openOutputStream(uri)?.use { it.write(code().orEmpty().toByteArray()) }; toast("Fichier enregistré.") }
            catch (_: Exception) { toast("Enregistrement impossible.") }
            return
        }
        try {
            val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, size) }
            val small = BitmapFactory.Options().apply { inSampleSize = maxOf(1, maxOf(size.outWidth, size.outHeight) / 1024) }
            val bmp = contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, small) } ?: return
            val out = ByteArrayOutputStream()
            bmp.compress(Bitmap.CompressFormat.JPEG, 80, out)
            image = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
            Toast.makeText(this, "Image prête. Écris ta question puis touche Créer.", Toast.LENGTH_LONG).show()
        } catch (_: Exception) {
            Toast.makeText(this, "Image illisible.", Toast.LENGTH_SHORT).show()
        }
    }

    /** Lit tout le texte affiché, en morceaux. */
    private fun listen() {
        if (scenes != null) return play()
        val text = saved().replace(Regex("```html[\\s\\S]*?```"), "").replace("**", "").replace("PIECE:", "")
        voice?.stop()
        text.chunked(3000).forEachIndexed { i, part ->
            voice?.speak(part, android.speech.tts.TextToSpeech.QUEUE_ADD, null, "studio$i")
        }
    }
    override fun onDestroy() {
        player?.release(); voice?.shutdown(); web.destroy(); super.onDestroy()
    }

    private var scenes: JSONArray? = null
    private var materials = JSONArray()
    private var building = false
    private var current = -1
    private var bambara = false
    private var controls = listOf<android.view.View>()
    private val hide = Runnable { controls.forEach { it.visibility = android.view.View.GONE } }
    private val faces = mapOf("lion" to "🦁", "lievre" to "🐇", "tortue" to "🐢", "singe" to "🐒", "elephant" to "🐘",
        "crocodile" to "🐊", "hyene" to "🐕", "oiseau" to "🐦", "garcon" to "👦🏾", "fille" to "👧🏾", "vieux" to "👴🏾", "femme" to "👩🏾")

    /** Lit les scènes, même si la réponse de Groq a été coupée. */
    private fun read(answer: String): Boolean {
        val block = Regex("```(story|demo)").find(answer) ?: return false
        val json = answer.substring(block.range.last + 1).substringBefore("```")
        fun list(key: String): JSONArray {
            val out = JSONArray()
            val start = Regex("\"$key\"\\s*:\\s*\\[").find(json) ?: return out
            val tokens = org.json.JSONTokener(json.substring(start.range.last + 1))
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
        building = block.groupValues[1] == "demo"
        materials = list("materiels")
        val found = list(if (building) "etapes" else "scenes")
        scenes = if (found.length() > 0) found else null
        return scenes != null
    }

    private fun peek() {
        web.removeCallbacks(hide)
        controls.forEach { it.visibility = android.view.View.VISIBLE }
        web.postDelayed(hide, 4000)
    }

    private fun play() {
        voice?.stop(); current = -1
        peek()
        val story = "<meta name=viewport content='width=device-width,initial-scale=1'><style>body{margin:0;background:#070B18;color:#fff;font:19px/1.5 sans-serif}" +
            "#s{height:62vh;position:relative;border-radius:24px;overflow:hidden;transition:background 1s}" +
            "#a{position:absolute;bottom:8%;width:100%;display:flex;justify-content:space-evenly;align-items:flex-end}" +
            "span{font-size:84px;transition:transform .4s;animation:m 2s ease-in-out infinite}.on{font-size:112px;animation-duration:.6s}" +
            "@keyframes m{50%{transform:translateY(-14px)}}#sky{font-size:60px;position:absolute;top:16px;right:24px}#t{padding:16px;text-align:center}</style>" +
            "<div id=s><div id=sky></div><div id=a></div></div><div id=t></div>"
        val data = JSONObject().put("m", materials).put("e", scenes).toString().replace("<", "\\u003c")
        val page = if (!building) story else """<meta name=viewport content='width=device-width,initial-scale=1'>
<style>body{margin:0;background:#070B18;color:#EAF8FF;font:17px/1.5 sans-serif}svg{width:100%;background:linear-gradient(#bfe6ff 88%,#8a6a45 88%);border-radius:22px}
.new{animation:d .8s ease-out}@keyframes d{from{opacity:0;transform:translateY(-60px)}}h3{color:#67E8F9;margin:10px 4px}
.m{display:inline-block;border:1px solid #2B6B85;border-radius:14px;padding:6px 10px;margin:4px;background:#0E2334}p{margin:4px}</style>
<svg id=v viewBox='0 0 400 300'></svg><h3 id=h></h3><p id=t></p><h3>Matériaux</h3><div id=m></div>
<script>const D=$data;const safe=x=>String(x||'').replace(/&/g,'&amp;').replace(/</g,'&lt;');
m.innerHTML=D.m.map(a=>"<span class=m><b>"+safe(a.nom)+"</b> × "+safe(a.quantite)+"<br>"+safe(a.role)+"</span>").join('');
function step(i){v.innerHTML=D.e.slice(0,i+1).map((e,k)=>"<g class='"+(k==i?'new':'')+"'>"+String(e.svg||'').replace(/<script|<foreignObject|<image|on\w+=/gi,'')+"</g>").join('');
h.textContent=(i+1)+' / '+D.e.length+' · '+(D.e[i].titre||'');t.textContent=D.e[i].texte||''}</script>"""
        web.setWebViewClient(object : android.webkit.WebViewClient() {
            override fun onPageFinished(v: WebView?, url: String?) { scene(0) }
        })
        web.loadDataWithBaseURL(null, page, "text/html", "utf-8", null)
    }

    private fun advance(done: Int) { if (done == current) scene(done + 1) }

    private fun scene(i: Int) {
        val o = scenes?.optJSONObject(i) ?: return
        current = i
        val text = o.optString("texte")
        if (building) web.evaluateJavascript("step($i)", null) else {
        val decor = when (o.optString("decor")) {
            "nuit" -> "linear-gradient(#0b1033 60%,#14301f 60%)"
            "fleuve" -> "linear-gradient(#8fd3ff 55%,#1d6fb8 55%)"
            "village" -> "linear-gradient(#ffd9a0 60%,#b5651d 60%)"
            else -> "linear-gradient(#7ecbff 60%,#4c9a3f 60%)"
        }
        val sky = if (o.optString("decor") == "nuit") "🌙" else "☀️"
        val persos = o.optJSONArray("persos") ?: JSONArray()
        val actors = (0 until persos.length()).joinToString("") {
            val n = persos.optString(it)
            "<span class='${if (n == o.optString("qui")) "on" else ""}'>${faces[n] ?: "🙂"}</span>"
        }
        web.evaluateJavascript("s.style.background='$decor';sky.textContent='$sky';a.innerHTML=${JSONObject.quote(actors)};t.textContent=${JSONObject.quote(text)}", null)
        }
        if (bambara && playBambara(text, i)) return
        voice?.speak(if (bambara) BambaraStories.forFrenchVoice(text) else text, android.speech.tts.TextToSpeech.QUEUE_FLUSH, null, "scene_$i")
        // Si la voix ne répond pas, on avance quand même.
        val list = scenes
        web.postDelayed(object : Runnable {
            override fun run() {
                if (current != i || scenes !== list) return
                if (voice?.isSpeaking == true || player?.let { try { it.isPlaying } catch (_: Exception) { false } } == true) web.postDelayed(this, 1500) else advance(i)
            }
        }, 4000L + text.length * 60L)
    }

    /** Transforme les tableaux et titres en vraie mise en page. */
    private fun rich(t: String): String {
        val out = StringBuilder(); var table = false
        for (line in t.split("\n")) {
            val l = line.trim()
            if (l.startsWith("|")) {
                if (!table) { out.append("<table>"); table = true }
                if (!l.matches(Regex("[|:\\- ]+"))) out.append("<tr><td>" + l.trim('|').split("|").joinToString("</td><td>") { it.trim() } + "</td></tr>")
            } else {
                if (table) { out.append("</table>"); table = false }
                out.append(if (l.startsWith("#")) "<h3>${l.trimStart('#').trim()}</h3>" else "$l<br>")
            }
        }
        return out.toString() + if (table) "</table>" else ""
    }

    private fun menu(anchor: android.view.View, items: List<Pair<String, () -> Unit>>) {
        android.app.AlertDialog.Builder(this)
            .setItems(items.map { it.first }.toTypedArray()) { _, i -> items[i].second() }.show()
    }

    private fun folder() = File(filesDir, "creations").apply { mkdirs() }
    private fun archive(question: String, answer: String) {
        val title = input.tag as? String ?: question
        val name = title.replace(Regex("[^\\p{L}\\p{N} ]"), " ").trim().take(40)
        File(folder(), "$name ${System.currentTimeMillis() % 100000}.txt").writeText(answer)
        val page = Regex("```html\\s*([\\s\\S]*?)```").find(answer)?.groupValues?.get(1)
        try {
            val values = android.content.ContentValues().apply {
                put("_display_name", "$name" + if (page != null) ".html" else ".txt")
                put("mime_type", if (page != null) "text/html" else "text/plain")
                put("relative_path", "Download/Jarvis")
            }
            contentResolver.insert(android.provider.MediaStore.Files.getContentUri("external_primary"), values)?.let { uri ->
                contentResolver.openOutputStream(uri)?.use { it.write((page ?: answer).toByteArray()) }
            }
        } catch (_: Exception) { toast("Copie dans le dossier Jarvis impossible.") }
    }
    private fun gallery() {
        val all = folder().listFiles()?.sortedByDescending { it.lastModified() }.orEmpty()
        if (all.isEmpty()) return toast("Aucune création pour le moment.")
        menu(web, all.take(30).map { f -> f.nameWithoutExtension.substringBeforeLast(' ') to {
            if (!busy) { plan = ""; f.copyTo(file(), true); show(saved()) }
        } })
    }
    private fun export() {
        if (code() == null) return toast("Aucune page à enregistrer.")
        startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
            .setType("text/html").putExtra(Intent.EXTRA_TITLE, "creation-jarvis.html"), 2)
    }

    private fun tools() {
        voice?.stop(); scenes = null
        web.setWebViewClient(android.webkit.WebViewClient())
        web.loadDataWithBaseURL("https://localhost/", assets.open("outils.html").bufferedReader().readText(), "text/html", "utf-8", null)
    }

    private var player: android.media.MediaPlayer? = null

    /** Vraie voix bambara fabriquée à la compilation ; sinon la voix du téléphone. */
    private fun playBambara(text: String, i: Int): Boolean {
        player?.release(); player = null
        val name = java.security.MessageDigest.getInstance("MD5").digest(text.toByteArray())
            .joinToString("") { "%02x".format(it) }
        return try {
            val sound = android.media.MediaPlayer()
            assets.openFd("bam/$name.wav").use { sound.setDataSource(it.fileDescriptor, it.startOffset, it.length) }
            sound.setOnCompletionListener { advance(i) }
            sound.prepare(); sound.start(); player = sound; true
        } catch (_: Exception) { false }
    }

    private fun file() = File(filesDir, "studio.txt")
    private fun old() = File(filesDir, "studio_old.txt")
    private fun saved() = if (file().exists()) file().readText() else "Rien à montrer pour le moment."
    private fun code() = Regex("```html\\s*([\\s\\S]*?)```").find(saved())?.groupValues?.get(1)
    private fun toast(t: String) = Toast.makeText(this, t, Toast.LENGTH_SHORT).show()

    private fun showCode() {
        val c = code() ?: return toast("Aucun code.")
        val safe = c.replace("&", "&amp;").replace("<", "&lt;")
        web.loadDataWithBaseURL(null, "<body style='background:#070B18;color:#7DF9C1'><pre style='white-space:pre-wrap;font-size:12px'>$safe</pre>", "text/html", "utf-8", null)
    }
    private fun copy() {
        val c = code() ?: return toast("Aucun code.")
        (getSystemService(CLIPBOARD_SERVICE) as android.content.ClipboardManager)
            .setPrimaryClip(android.content.ClipData.newPlainText("code", c))
        toast("Code copié.")
    }
    private fun share() {
        val c = code() ?: return toast("Aucun code.")
        startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, c), "Partager"))
    }
    private fun undo() {
        if (busy || !old().exists()) return toast("Pas de version précédente.")
        old().copyTo(file(), true); old().delete(); show(saved())
    }
    private fun reset() {
        if (busy) return
        plan = ""; request = ""; image = null; file().delete(); old().delete()
        input.setText(""); show("Nouvelle création. Que voulez-vous fabriquer ?")
    }
    private val names = listOf("groq_key", "groq_key2", "groq_key3")
    private fun keys() {
        val prefs = Store.get(this)
        val fields = names.mapIndexed { i, n -> EditText(this).apply {
            hint = "Clé ${i + 1} (gsk_…)"; setText(prefs.getString(n, ""))
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
        } }
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; fields.forEach { addView(it) } }
        android.app.AlertDialog.Builder(this).setTitle("Mes clés Groq").setView(box)
            .setPositiveButton("Enregistrer") { _, _ ->
                val edit = prefs.edit()
                fields.forEachIndexed { i, f -> edit.putString(names[i], f.text.toString().trim()) }
                edit.apply(); toast("Clés enregistrées. Redémarrez Jarvis.")
            }.setNegativeButton("Fermer", null).show()
    }

    /** Nouveau projet : plan puis validation. Création existante : l'avis la modifie directement. */
    private fun create(validate: Boolean) {
        val typed = input.text.toString().trim()
        if (busy) return
        if (typed.isNotEmpty()) input.tag = typed
        if (BambaraStories.wants(typed)) {
            input.setText(""); plan = ""; bambara = true; building = false
            scenes = BambaraStories.scenes(typed)
            return play()
        }
        val existing = code()
        val change = !validate && plan.isEmpty() && existing != null && typed.isNotEmpty() && !typed.startsWith("Crée")
        val story = Regex("(?i)\\b(histoire|conte)\\b").containsMatchIn(typed)
        val demo = !story && Regex("(?i)(construi|montre|explique|comment|fabrique|r[eé]par|installe|mur|maison|meuble)").containsMatchIn(typed) &&
            !Regex("(?i)\\b(jeu|site|affiche|logo|page|application|calculatrice|cv)\\b").containsMatchIn(typed)
        val previous = saved()
        val talk = !story && !demo && !validate && plan.isEmpty() && typed.isNotEmpty() && !typed.startsWith("Crée") && "```demo" in previous
        val build = validate || change || story || demo || talk
        if (story || demo) { plan = ""; request = typed }
        if (validate && plan.isEmpty()) return show("Prépare d'abord les composants.")
        if (!build && typed.isEmpty() && image == null) return
        if (!build) request = if (plan.isEmpty()) typed.ifEmpty { "Décris cette image." }
            else "$request\nPlan actuel :\n$plan\nMon avis : $typed"
        val question = if (demo) "$typed\nDémontre-le concrètement : réponds uniquement par le bloc ```demo."
            else if (talk) "Démonstration actuelle :\n$previous\nJe te dis : $typed\nRéponds-moi en phrases courtes. Seulement si je demande un changement, donne le bloc ```demo corrigé."
            else if (story) "$typed\nRaconte-la : réponds uniquement par le bloc ```story."
            else if (change) "Création actuelle :\n```html\n$existing```\nMon avis : $typed\nCONSTRUIS la version améliorée."
            else if (build) "$request\n$plan\n$typed\nPlan validé. CONSTRUIS maintenant."
            else "$request\nPRÉPARE seulement : aucune construction. Une ligne par composant : PIECE: nom | rôle et matériel. Puis les étapes."
        val keys = names.mapNotNull { Store.get(this).getString(it, "")?.takeIf { k -> k.isNotBlank() } }
        if (keys.isEmpty()) return show("Ajoute d'abord ta clé Groq dans Jarvis.")
        busy = true
        val picture = image
        show("Jarvis travaille…")
        Thread {
            val answer = ask(keys, question, picture)
            runOnUiThread {
                busy = false; image = null
                input.setText("")
                if (answer.first) {
                    if (build && file().exists()) file().copyTo(old(), true)
                    if ((build || existing == null) && (!talk || "```demo" in answer.second)) file().writeText(answer.second)
                    if (build) archive(question, answer.second)
                    plan = if (build) "" else answer.second
                }
                show(answer.second)
                if (talk && "```demo" !in answer.second) voice?.speak(answer.second.take(3000), android.speech.tts.TextToSpeech.QUEUE_FLUSH, null, "reponse")
            }
        }.start()
    }

    private fun ask(keys: List<String>, question: String, picture: String?): Pair<Boolean, String> {
        val system = "Réponds en français simple. Si on demande de créer quelque chose (3D, jeu, page, schéma) : " +
            "suis la consigne PRÉPARE ou CONSTRUIS. Bloc ```demo = JSON compact : {\"materiels\":[{\"nom\":\"\",\"quantite\":\"\",\"role\":\"\"}],\"etapes\":[{\"titre\":\"\",\"texte\":\"où je place quoi, comme un artisan\",\"svg\":\"<rect .../>\"}]}. svg = seulement les NOUVEAUX éléments de l'étape, dans un repère 400x300 (sol à y=270), apostrophes pour les attributs, objets réalistes (chaque brique, planche, outil), couleurs et ombres. 6 à 10 étapes. Choisis toi-même la meilleure forme pour la demande. Toute création doit être complète, fonctionnelle au doigt, animée quand utile, avec un design moderne (dégradés, ombres, coins arrondis) et des dessins détaillés en SVG ou canvas, jamais des traits en texte. Sois pratique : montre et fais essayer au lieu de seulement expliquer. Peu de texte, des tableaux simples. Pour une histoire, pas de HTML : un bloc ```story contenant ce JSON : {\"scenes\":[{\"decor\":\"jour|nuit|fleuve|village\",\"persos\":[\"lion\",\"tortue\"],\"qui\":\"lion\",\"texte\":\"...\"}]}, 6 à 10 scènes détaillées ; persos parmi lion, lievre, tortue, singe, elephant, crocodile, hyene, oiseau, garcon, fille, vieux, femme. Pour une leçon : une manipulation interactive. Termine PRÉPARE par une proposition concrète. Tu peux créer 3D, jeux, affiches, sites, logos SVG, schémas, outils et documents, avec un design soigné et responsive. Pour CONSTRUIS : explique, puis UN bloc ```html complet et court. " +
            "Pour la 3D, utilise https://cdnjs.cloudflare.com/ajax/libs/three.js/r128/three.min.js, " +
            "rotation au doigt et zoom à deux doigts codés par toi."
        val content: Any = if (picture == null) question else JSONArray()
            .put(JSONObject().put("type", "text").put("text", question))
            .put(JSONObject().put("type", "image_url").put("image_url", JSONObject().put("url", "data:image/jpeg;base64,$picture")))
        val models = if (picture != null) listOf("qwen/qwen3.8-27b")
            else listOf("openai/gpt-oss-120b", "openai/gpt-oss-20b", "qwen/qwen3.8-27b")
        var error = "Pas de connexion."
        for (key in keys) for (model in models) try {
            val body = JSONObject().put("model", model).put("max_tokens", 4500).put("messages", JSONArray()
                .put(JSONObject().put("role", "system").put("content", system))
                .put(JSONObject().put("role", "user").put("content", content)))
            if (model.contains("gpt-oss")) body.put("reasoning_effort", "low")
            val c = URL("https://api.groq.com/openai/v1/chat/completions").openConnection() as HttpURLConnection
            c.requestMethod = "POST"; c.doOutput = true; c.connectTimeout = 14500; c.readTimeout = 90000
            c.setRequestProperty("Authorization", "Bearer $key")
            c.setRequestProperty("Content-Type", "application/json")
            c.outputStream.use { it.write(body.toString().toByteArray()) }
            val status = c.responseCode
            if (status < 400) {
                val json = JSONObject(c.inputStream.bufferedReader().readText())
                return true to json.getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content")
            }
            val why = try { JSONObject(c.errorStream.bufferedReader().readText()).getJSONObject("error").getString("message") } catch (_: Exception) { "" }
            error = "Erreur Groq $status. ${why.take(200)}"
        } catch (_: Exception) {
            error = "Connexion impossible."
        }
        return false to error
    }

    private fun show(answer: String) {
        web.removeCallbacks(hide)
        controls.forEach { it.visibility = android.view.View.VISIBLE }
        bambara = false
        make.visibility = if (plan.isNotEmpty() && !busy) android.view.View.VISIBLE else android.view.View.GONE
        fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
        val answer = answer.replace(Regex("<think>[\\s\\S]*?</think>"), "").let {
            if (it.split("```").size % 2 == 0) it + "\n```" else it
        }
        if (!read(answer)) scenes = null
        if (scenes != null) return play()
        web.setWebViewClient(android.webkit.WebViewClient())
        val code = Regex("```html\\s*([\\s\\S]*?)```").find(answer)?.groupValues?.get(1)
        val text = answer.replace(Regex("```html[\\s\\S]*?```"), "").replace("**", "").trim()
        val frame = if (code == null) "" else "<iframe sandbox=\"allow-scripts\" srcdoc=\"${esc(code)}\"></iframe>"
        val page = "<meta name=viewport content='width=device-width,initial-scale=1'><style>" +
            "body{background:radial-gradient(circle at top,#0B2A3F,#070B18 60%) fixed;color:#E6F7FF;font:16px/1.6 sans-serif;margin:0}" +
            "iframe{width:100%;height:65vh;border:1px solid #22D3EE;border-radius:20px;background:#fff}" +
            "div{border:1px solid #1E4E66;box-shadow:0 6px 24px #0008;background:#0B1620;border-radius:20px;padding:16px;margin-top:12px;}table{width:100%;border-collapse:collapse;margin:10px 0}td{border:1px solid #2B6B85;padding:8px}tr:first-child{background:#0E3A4A;font-weight:bold}</style>" +
            frame + pieces(text, ::esc) + (if (code != null) "<details><summary>Voir l'explication</summary><div>" + rich(esc(text)) + "</div></details>" else "<div>" + rich(esc(text)) + "</div>")
        web.loadDataWithBaseURL(null, page, "text/html", "utf-8", null)
    }

    /** Chaque composant devient un cube 3D que l'on tourne avec le doigt. */
    private fun pieces(text: String, esc: (String) -> String): String {
        val found = Regex("PIECE\\s*:\\s*([^|\n]+)\\|?([^\n]*)").findAll(text).take(12).toList()
        if (found.isEmpty()) return ""
        val cubes = found.joinToString("") { m ->
            val name = esc(m.groupValues[1].trim())
            "<section><p class=s><p class=c>" + (1..6).joinToString("") { "<b class=f$it>$name</b>" } +
                "</p></p><small>" + esc(m.groupValues[2].trim()) + "</small></section>"
        }.replace("<p", "<span").replace("</p>", "</span>")
        return "<style>section{text-align:center;padding:20px}.s{display:block;perspective:600px;touch-action:none}" +
            ".c{display:block;width:120px;height:120px;margin:20px auto;position:relative;transform-style:preserve-3d;transform:rotateX(-20deg) rotateY(30deg)}" +
            "b{position:absolute;inset:0;display:flex;align-items:center;justify-content:center;border:2px solid #22D3EE;background:#0E3A4Add;border-radius:14px;font-size:14px}" +
            ".f1{transform:translateZ(60px)}.f2{transform:rotateY(180deg) translateZ(60px)}.f3{transform:rotateY(90deg) translateZ(60px)}" +
            ".f4{transform:rotateY(-90deg) translateZ(60px)}.f5{transform:rotateX(90deg) translateZ(60px)}.f6{transform:rotateX(-90deg) translateZ(60px)}</style>" +
            cubes + "<script>document.querySelectorAll('.s').forEach(s=>{let x=-20,y=30,a,b;s.onpointerdown=e=>{a=e.clientX;b=e.clientY;s.setPointerCapture(e.pointerId)};" +
            "s.onpointermove=e=>{if(!s.hasPointerCapture(e.pointerId))return;y+=e.clientX-a;x-=e.clientY-b;a=e.clientX;b=e.clientY;" +
            "s.firstChild.style.transform='rotateX('+x+'deg) rotateY('+y+'deg)'}})</script>"
    }
}
