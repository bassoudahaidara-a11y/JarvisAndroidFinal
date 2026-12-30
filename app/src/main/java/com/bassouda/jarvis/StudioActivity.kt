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
    private fun button(label: String, action: () -> Unit) = Button(this).apply {
        text = label; setAllCaps(false); minWidth = 0; minHeight = 0; setPadding(36, 22, 36, 22); stateListAnimator = null; setTextColor(Color.WHITE); background = round("#0E3A4A")
        setOnClickListener { action() }
    }

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        web = WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.allowFileAccess = false
            settings.allowContentAccess = false
        }
        input = EditText(this).apply {
            hint = "Crée une maison en 3D, un jeu…"; setTextColor(Color.WHITE)
            setHintTextColor(Color.GRAY); background = round("#0B1620"); setPadding(40, 30, 40, 30)
        }
        fun strip(items: List<Pair<String, () -> Unit>>) = HorizontalScrollView(this).apply {
            addView(LinearLayout(context).apply { items.forEach { addView(button(it.first, it.second)) } })
        }
        val types = strip(listOf("Histoire dessinée", "Leçon animée", "Objet 3D", "Jeu", "Affiche", "Site web", "Schéma animé", "Calculatrice", "Document", "Logo").map { kind ->
            kind to { plan = ""; input.setText("Crée : $kind, "); input.setSelection(input.text.length) }
        })
        val tools = strip(listOf<Pair<String, () -> Unit>>(
            "Écouter" to { listen() }, "Silence" to { voice?.stop(); Unit }, "Code" to { showCode() }, "Aperçu" to { show(saved()) }, "Annuler" to { undo() },
            "Copier" to { copy() }, "Partager" to { share() }, "Nouveau" to { reset() }, "3 clés" to { keys() }))
        make = button("✨ Créer maintenant") { create(true) }.apply {
            background = round("#0891B2"); visibility = android.view.View.GONE
        }
        voice = android.speech.tts.TextToSpeech(this) { voice?.language = java.util.Locale.FRANCE }
        val title = TextView(this).apply {
            text = "J.A.R.V.I.S.  STUDIO"; textSize = 20f; letterSpacing = 0.15f
            setTextColor(Color.parseColor("#67E8F9")); gravity = android.view.Gravity.CENTER; setPadding(0, 12, 0, 12)
        }
        val bar = LinearLayout(this).apply {
            addView(button("Image") {
                startActivityForResult(Intent(Intent.ACTION_GET_CONTENT).setType("image/*"), 1)
            }, LinearLayout.LayoutParams(0, -2, 1f))
            addView(button("Préparer") { create(false) }, LinearLayout.LayoutParams(0, -2, 1.4f))
        }
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setBackgroundColor(Color.parseColor("#050B12"))
            fitsSystemWindows = true; setPadding(16, 16, 16, 16)
            addView(title); addView(tools); addView(web, LinearLayout.LayoutParams(-1, 0, 1f)); addView(make); addView(types); addView(input); addView(bar)
        })
        val saved = File(filesDir, "studio.txt")
        show(if (saved.exists()) saved.readText() else "Que voulez-vous fabriquer ?\n\n1. Choisissez un type ou décrivez votre idée.\n2. Touchez Préparer et discutons.\n3. Quand c'est bon, touchez Créer maintenant.")
        intent.getStringExtra("demande")?.let { input.setText(it); create(false) }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(request: Int, result: Int, data: Intent?) {
        super.onActivityResult(request, result, data)
        val uri = data?.data ?: return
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
        val text = saved().replace(Regex("```html[\\s\\S]*?```"), "").replace("**", "").replace("PIECE:", "")
        voice?.stop()
        text.chunked(3000).forEachIndexed { i, part ->
            voice?.speak(part, android.speech.tts.TextToSpeech.QUEUE_ADD, null, "studio$i")
        }
    }
    override fun onDestroy() {
        voice?.shutdown(); web.destroy(); super.onDestroy()
    }

    private fun file() = File(filesDir, "studio.txt")
    private fun old() = File(filesDir, "studio_old.txt")
    private fun saved() = if (file().exists()) file().readText() else "Rien à montrer pour le moment."
    private fun code() = Regex("```html\\s*([\\s\\S]*?)```").find(saved())?.groupValues?.get(1)
    private fun toast(t: String) = Toast.makeText(this, t, Toast.LENGTH_SHORT).show()

    private fun showCode() {
        val c = code() ?: return toast("Aucun code.")
        val safe = c.replace("&", "&amp;").replace("<", "&lt;")
        web.loadDataWithBaseURL(null, "<body style='background:#050B12;color:#7DF9C1'><pre style='white-space:pre-wrap;font-size:12px'>$safe</pre>", "text/html", "utf-8", null)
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
        val existing = code()
        val change = !validate && plan.isEmpty() && existing != null && typed.isNotEmpty() && !typed.startsWith("Crée")
        val build = validate || change
        if (validate && plan.isEmpty()) return show("Prépare d'abord les composants.")
        if (!build && typed.isEmpty() && image == null) return
        if (!build) request = if (plan.isEmpty()) typed.ifEmpty { "Décris cette image." }
            else "$request\nPlan actuel :\n$plan\nMon avis : $typed"
        val question = if (change) "Création actuelle :\n```html\n$existing```\nMon avis : $typed\nCONSTRUIS la version améliorée."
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
                    if (build || existing == null) file().writeText(answer.second)
                    plan = if (build) "" else answer.second
                }
                show(answer.second)
            }
        }.start()
    }

    private fun ask(keys: List<String>, question: String, picture: String?): Pair<Boolean, String> {
        val system = "Réponds en français simple. Si on demande de créer quelque chose (3D, jeu, page, schéma) : " +
            "suis la consigne PRÉPARE ou CONSTRUIS. Sois pratique : montre et fais essayer au lieu de seulement expliquer. Pour une histoire : scènes dessinées en SVG animé, texte sous chaque scène, boutons Précédent et Suivant. Pour une leçon : une manipulation interactive. Termine PRÉPARE par une proposition concrète. Tu peux créer 3D, jeux, affiches, sites, logos SVG, schémas, outils et documents, avec un design soigné et responsive. Pour CONSTRUIS : explique, puis UN bloc ```html complet et court. " +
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
            error = "Erreur Groq $status. Si c'est 429, attends un peu."
        } catch (_: Exception) {
            error = "Connexion impossible."
        }
        return false to error
    }

    private fun show(answer: String) {
        make.visibility = if (plan.isNotEmpty() && !busy) android.view.View.VISIBLE else android.view.View.GONE
        fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
        val code = Regex("```html\\s*([\\s\\S]*?)```").find(answer)?.groupValues?.get(1)
        val text = answer.replace(Regex("```html[\\s\\S]*?```"), "").replace("**", "").trim()
        val frame = if (code == null) "" else "<iframe sandbox=\"allow-scripts\" srcdoc=\"${esc(code)}\"></iframe>"
        val page = "<meta name=viewport content='width=device-width,initial-scale=1'><style>" +
            "body{background:radial-gradient(circle at top,#0B2A3F,#050B12 60%) fixed;color:#E6F7FF;font:16px/1.6 sans-serif;margin:0}" +
            "iframe{width:100%;height:65vh;border:1px solid #22D3EE;border-radius:20px;background:#fff}" +
            "div{border:1px solid #1E4E66;box-shadow:0 6px 24px #0008;background:#0B1620;border-radius:20px;padding:16px;margin-top:12px;white-space:pre-wrap}</style>" +
            frame + pieces(text, ::esc) + "<div>" + esc(text) + "</div>"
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
