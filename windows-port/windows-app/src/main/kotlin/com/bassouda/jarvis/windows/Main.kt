package com.bassouda.jarvis.windows

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import com.sun.jna.platform.win32.Crypt32Util
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Base64
import java.util.prefs.Preferences

private val BG = Color(0xFF020A0C)
private val PANEL = Color(0xD9041A1E)
private val CYAN = Color(0xFF2BE0E8)
private val PALE = Color(0xFFC3F6FA)
private val MUTED = Color(0xFF96C8CD)
private val prefs = Preferences.userRoot().node("com/bassouda/jarvis/windows")

private object Vault {
    fun read(): String = try {
        val s = prefs.get("groq_key_dpapi", "")
        if (s.isBlank()) "" else String(Crypt32Util.cryptUnprotectData(Base64.getDecoder().decode(s)), StandardCharsets.UTF_8)
    } catch (_: Throwable) { "" }
    fun write(s: String) {
        require(System.getProperty("os.name").startsWith("Windows", true))
        val b = Crypt32Util.cryptProtectData(s.toByteArray(StandardCharsets.UTF_8))
        prefs.put("groq_key_dpapi", Base64.getEncoder().encodeToString(b)); prefs.flush()
    }
}

private data class Message(val text: String, val user: Boolean)
private enum class Page { KEY, HOME, SETTINGS, LEARNING }

private object Learning {
    private val file: Path by lazy {
        val root = System.getenv("APPDATA") ?: System.getProperty("user.home")
        val dir = Path.of(root, "Bassouda", "Jarvis", "learning")
        Files.createDirectories(dir); dir.resolve("pending.jsonl")
    }
    fun add(q: String, a: String) {
        val row = JSONObject().put("instruction", q).put("response", a).put("mode", "groq")
            .put("review_status", "pending").put("training_status", "not_trained")
            .put("created_at", System.currentTimeMillis())
        Files.writeString(file, row.toString() + System.lineSeparator(), StandardCharsets.UTF_8,
            java.nio.file.StandardOpenOption.CREATE, java.nio.file.StandardOpenOption.APPEND)
    }
    fun count() = try { Files.readAllLines(file).count { it.isNotBlank() } } catch (_: Throwable) { 0 }
}

private object Groq {
    fun ask(key: String, model: String, history: List<Message>, q: String): String {
        val msgs = JSONArray()
        msgs.put(JSONObject().put("role", "system").put("content",
            "Tu es Bassouda, assistant personnel créé par Bassouda Haïdara. Réponds en français clair. " +
            "Explique les matières scolaires étape par étape. Cette version Windows ne contrôle pas encore les applications du PC."))
        history.takeLast(12).forEach {
            msgs.put(JSONObject().put("role", if (it.user) "user" else "assistant").put("content", it.text))
        }
        msgs.put(JSONObject().put("role", "user").put("content", q))
        val payload = JSONObject().put("model", model).put("messages", msgs).put("temperature", 0.4).put("max_tokens", 1200)
        val c = URL("https://api.groq.com/openai/v1/chat/completions").openConnection() as HttpURLConnection
        try {
            c.requestMethod = "POST"; c.connectTimeout = 15000; c.readTimeout = 60000; c.doOutput = true
            c.setRequestProperty("Authorization", "Bearer " + key)
            c.setRequestProperty("Content-Type", "application/json")
            c.outputStream.use { it.write(payload.toString().toByteArray(StandardCharsets.UTF_8)) }
            val code = c.responseCode
            val stream = if (code in 200..299) c.inputStream else c.errorStream
            val raw = stream.bufferedReader(StandardCharsets.UTF_8).use { it.readText() }
            if (code !in 200..299) throw IllegalStateException("Groq HTTP " + code + ": " + raw.take(240))
            return JSONObject(raw).getJSONArray("choices").getJSONObject(0)
                .getJSONObject("message").getString("content").trim()
        } finally { c.disconnect() }
    }
}

private fun localAnswer(q: String): String? {
    WindowsControl.handle(q)?.let { return it }
    val s = q.lowercase()
    if (s.contains("heure") && (s.contains("quelle") || s.contains("combien") || s.contains("donne"))) {
        return "Il est " + LocalDateTime.now().format(DateTimeFormatter.ofPattern("HH:mm")) + "."
    }
    if (s.contains("date") || s.contains("quel jour")) {
        return "Nous sommes le " + LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy")) + "."
    }
    if (s.trim() in listOf("bonjour", "salut", "bonsoir", "hello")) return "Bonjour ! Je t'écoute."
    return null
}

@Composable
private fun App() {
    var key by remember { mutableStateOf(Vault.read()) }
    var model by remember { mutableStateOf(prefs.get("model", "llama-3.3-70b-versatile")) }
    var offline by remember { mutableStateOf(prefs.getBoolean("offline", false)) }
    var training by remember { mutableStateOf(prefs.getBoolean("training", false)) }
    var enabled by remember { mutableStateOf(true) }
    var page by remember { mutableStateOf(if (key.isBlank() && !offline) Page.KEY else Page.HOME) }
    var input by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("● HORS LIGNE · COMMANDES LOCALES") }
    val chat = remember { mutableStateListOf<Message>() }
    val scope = rememberCoroutineScope()

    MaterialTheme(colorScheme = darkColorScheme(primary = CYAN, background = BG, surface = PANEL, onSurface = PALE)) {
        when (page) {
            Page.KEY -> KeyPage(key, { key = it }, {
                try { Vault.write(key.trim()); offline = false; prefs.putBoolean("offline", false); page = Page.HOME; error = "" }
                catch (e: Throwable) { error = e.message ?: "Enregistrement impossible." }
            }, { offline = true; prefs.putBoolean("offline", true); page = Page.HOME }, error)
            Page.HOME -> HomePage(chat, input, { input = it }, busy, status, enabled, {
                val q = input.trim()
                if (q.isNotEmpty() && !busy && enabled) {
                    input = ""; chat.add(Message(q, true)); busy = true
                    scope.launch {
                        val answer = try {
                            val local = localAnswer(q)
                            when {
                                local != null -> local
                                offline || key.isBlank() -> "Mode hors ligne : le cerveau local Android complet n'est pas encore porté dans cette version Windows."
                                model.isBlank() -> "Configure un identifiant de modèle dans Réglages."
                                else -> withContext(Dispatchers.IO) { Groq.ask(key, model, chat.dropLast(1).toList(), q) }
                            }
                        } catch (e: Throwable) { "Erreur : " + (e.message ?: "connexion impossible") }
                        chat.add(Message(answer, false))
                        if (training && !offline && key.isNotBlank() && !answer.startsWith("Erreur :")) {
                            try { withContext(Dispatchers.IO) { Learning.add(q, answer) } } catch (_: Throwable) { }
                        }
                        status = if (offline || key.isBlank()) "● HORS LIGNE · COMMANDES LOCALES" else "● EN LIGNE · GROQ"
                        busy = false
                    }
                }
            }, { page = Page.SETTINGS }, {
                enabled = !enabled; status = if (enabled) "● ASSISTANT ACTIVÉ" else "● ASSISTANT ARRÊTÉ"
            }, { chat.add(Message("Interface Windows opérationnelle. Les fonctions Android restent à porter.", false)) },
                { /* L'orbe reste un élément visuel tant que la commande vocale n'est pas portée. */ })
            Page.SETTINGS -> SettingsPage(model, { model = it; prefs.put("model", it) },
                offline, { offline = it; prefs.putBoolean("offline", it) },
                training, { training = it; prefs.putBoolean("training", it) },
                key.isNotBlank(), { page = Page.KEY }, { page = Page.LEARNING }, { page = Page.HOME })
            Page.LEARNING -> LearningPage(Learning.count()) { page = Page.SETTINGS }
        }
    }
}

@Composable
private fun Header() {
    Column {
        Row(Modifier.fillMaxWidth().height(76.dp).padding(horizontal = 22.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("B A S S O U D A", color = CYAN, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Text("J.A.R.V.I.S.  //  PERSONAL ASSISTANT", color = MUTED, fontFamily = FontFamily.Monospace, fontSize = 9.sp)
            }
            Text("● ONLINE", color = CYAN, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
        }
        HorizontalDivider(color = CYAN.copy(alpha = .22f))
    }
}

@Composable
private fun Orb(onClick: () -> Unit = {}) {
    val transition = rememberInfiniteTransition()
    val pulse by transition.animateFloat(.82f, 1.08f, infiniteRepeatable(tween(1800), RepeatMode.Reverse))
    Box(Modifier.fillMaxWidth().clickable { onClick() }, contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(230.dp)) {
            val p = Offset(size.width / 2, size.height / 2)
            drawCircle(Brush.radialGradient(listOf(CYAN.copy(alpha = .25f * pulse), Color.Transparent)), size.minDimension * .49f, p)
            drawCircle(Brush.radialGradient(listOf(Color(0xFF1B9DA8), Color(0xFF05262D), BG)), size.minDimension * .31f, p)
            drawCircle(CYAN.copy(alpha = .72f), size.minDimension * .31f, p, style = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx()))
            drawCircle(CYAN.copy(alpha = .16f), size.minDimension * .38f, p, style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))
            drawCircle(Color.White, size.minDimension * .025f, p)
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("J", color = Color.White, fontSize = 36.sp, fontWeight = FontWeight.Light)
            Text("TOUCHER POUR PARLER", color = MUTED, fontSize = 9.sp, fontFamily = FontFamily.Monospace)
        }
    }
}

@Composable
private fun Chip(label: String, action: () -> Unit) {
    OutlinedButton(onClick = action, shape = CircleShape,
        colors = ButtonDefaults.outlinedButtonColors(containerColor = PANEL, contentColor = MUTED),
        border = BorderStroke(1.dp, CYAN.copy(alpha = .6f)),
        contentPadding = PaddingValues(horizontal = 13.dp, vertical = 5.dp)) {
        Text(label, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
    }
}

@Composable
private fun HomePage(
    chat: List<Message>, input: String, setInput: (String) -> Unit, busy: Boolean,
    status: String, enabled: Boolean, send: () -> Unit, settings: () -> Unit,
    toggle: () -> Unit, test: () -> Unit, orbClick: () -> Unit
) {
    Column(Modifier.fillMaxSize().background(BG)) {
        Header()
        Text(status + "\n" + (if (enabled) "● ASSISTANT ACTIF" else "● ASSISTANT ARRÊTÉ") +
            "\nMICRO : non configuré sur cette version",
            Modifier.fillMaxWidth().padding(top = 8.dp), color = CYAN, fontFamily = FontFamily.Monospace,
            fontSize = 10.sp, lineHeight = 16.sp, textAlign = TextAlign.Center)
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) { Orb(orbClick) }
        LazyColumn(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(chat) { msg ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = if (msg.user) Arrangement.End else Arrangement.Start) {
                    Surface(color = if (msg.user) Color(0x96206F82) else PANEL, shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.dp, CYAN.copy(alpha = .38f))) {
                        Text(msg.text, Modifier.widthIn(max = 520.dp).padding(15.dp), color = PALE, fontSize = 14.sp)
                    }
                }
            }
            if (busy) item { Text("● JE RÉFLÉCHIS…", color = CYAN, fontFamily = FontFamily.Monospace, fontSize = 11.sp) }
        }
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(input, setInput, Modifier.weight(1f), placeholder = { Text("Écrivez une commande…") },
                maxLines = 3, shape = CircleShape)
            Spacer(Modifier.width(8.dp))
            Button(send, enabled = !busy && enabled, shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = CYAN, contentColor = BG)) { Text("➤") }
        }
        Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.Center) {
            Chip("RÉGLAGES", settings); Chip(if (enabled) "ARRÊTER" else "DÉMARRER", toggle); Chip("TEST", test)
        }
    }
}

@Composable
private fun KeyPage(key: String, setKey: (String) -> Unit, activate: () -> Unit, offline: () -> Unit, error: String) {
    Column(Modifier.fillMaxSize().background(BG).padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Header()
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) { Orb() }
        Text("CLÉ API GROQ", color = CYAN, fontSize = 16.sp, fontFamily = FontFamily.Monospace)
        Text("Collez votre clé pour activer Bassouda.", color = MUTED, fontSize = 13.sp)
        OutlinedTextField(key, setKey, Modifier.fillMaxWidth().padding(top = 10.dp),
            placeholder = { Text("gsk_...") }, singleLine = true, visualTransformation = PasswordVisualTransformation())
        if (error.isNotBlank()) Text(error, color = Color(0xFFFFAA3C), fontSize = 12.sp)
        Button(activate, Modifier.fillMaxWidth().padding(top = 12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = CYAN, contentColor = BG)) { Text("ACTIVER") }
        Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Chip("OBTENIR UNE CLÉ") {
                try { java.awt.Desktop.getDesktop().browse(java.net.URI("https://console.groq.com/keys")) } catch (_: Throwable) { }
            }
            Chip("SANS CLÉ (HORS LIGNE)", offline)
        }
    }
}

@Composable
private fun Setting(title: String, detail: String, value: String, action: () -> Unit) {
    Surface(Modifier.fillMaxWidth().padding(bottom = 8.dp).clickable { action() }, color = PANEL,
        shape = CircleShape, border = BorderStroke(1.dp, CYAN.copy(alpha = .42f))) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Text(detail, color = MUTED, fontSize = 10.sp)
            }
            Text(value, color = CYAN, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
        }
    }
}

@Composable
private fun SettingsPage(
    model: String, setModel: (String) -> Unit, offline: Boolean, setOffline: (Boolean) -> Unit,
    training: Boolean, setTraining: (Boolean) -> Unit, hasKey: Boolean,
    key: () -> Unit, learning: () -> Unit, back: () -> Unit
) {
    Column(Modifier.fillMaxSize().background(BG).verticalScroll(rememberScrollState()).padding(18.dp)) {
        Header()
        Text("RÉGLAGES", color = CYAN, fontFamily = FontFamily.Monospace, modifier = Modifier.padding(vertical = 12.dp))
        Setting("Clé API Groq", if (hasKey) "Clé protégée par Windows" else "Aucune clé enregistrée", "CONFIGURER", key)
        Setting("Mode hors ligne", "Désactive Groq", if (offline) "ON" else "OFF") { setOffline(!offline) }
        Setting("Apprentissage", "Archive les conversations Groq pour vérification", if (training) "ON" else "OFF") { setTraining(!training) }
        Text("MODÈLE IA", color = CYAN, fontFamily = FontFamily.Monospace, modifier = Modifier.padding(top = 12.dp))
        OutlinedTextField(model, setModel, Modifier.fillMaxWidth(), label = { Text("Identifiant du modèle Groq") }, singleLine = true)
        Text("Saisis l'identifiant exact d'un modèle disponible dans ton compte Groq.", color = MUTED, fontSize = 11.sp)
        Setting("Tableau d'apprentissage", "Voir les échanges enregistrés", "OUVRIR", learning)
        Chip("RETOUR", back)
    }
}

@Composable
private fun LearningPage(count: Int, back: () -> Unit) {
    Column(Modifier.fillMaxSize().background(BG).padding(18.dp)) {
        Header()
        Text("APPRENTISSAGE ÉVOLUTIF", color = CYAN, fontFamily = FontFamily.Monospace, modifier = Modifier.padding(vertical = 16.dp))
        Text("Échanges enregistrés : " + count, color = PALE, fontSize = 16.sp)
        Text("Les échanges sont conservés localement en attente de vérification. Ils ne modifient pas automatiquement le modèle IA.",
            color = MUTED, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
        Spacer(Modifier.height(20.dp))
        Chip("RETOUR AUX RÉGLAGES", back)
    }
}

fun main() = application {
    Window(onCloseRequest = ::exitApplication, title = "Bassouda — J.A.R.V.I.S.",
        state = rememberWindowState(width = 480.dp, height = 860.dp)) {
        App()
    }
}
