package com.bassouda.jarvis

import org.json.JSONObject
import java.text.Normalizer
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.random.Random

/** Cerveau local : comprend le français courant sans internet ni clé (téléphone, heure, date, calculs, notes, SMS, rappels, conversions…). */
object LocalBrain {
    // Accepte les deux mots de réveil et les variantes phonétiques courantes produites
    // par la reconnaissance vocale française (ex. « Basouda », « Jervis »).
    private val wakeRe = Regex("""(?i)(?:\b(?:hey|he|hé|hei|ok|okay|salut|dis|ohé)\s+)?\b(?:bassouda|basouda|bassuda|basuda|bassoda|jarvis|jervis|jarvise|jarviss)\b[\s,.!?:;-]*(.*)""",
        RegexOption.DOT_MATCHES_ALL)

    /** Retire le mot de réveil reconnu ; null si aucun des deux mots n'est présent. */
    fun afterWake(text: String): String? = wakeRe.find(norm(text))?.groupValues?.get(1)?.trim()

    private fun norm(s: String) = Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD)
        .replace(Regex("\\p{Mn}+"), "").replace("’", "'").trim()
    fun normalize(s: String) = norm(s)

    private val stopRe = Regex("""^(stop|tais[- ]toi|taisez[- ]vous|silence|chut|ca suffit|arrete|arrete[- ]toi)(?: bassouda)?[ .!]*$""")
    private val byeRe = Regex("""^(au revoir|a bientot|bonne nuit|merci c'est tout|c'est bon merci|ca sera tout|a plus tard|a plus|bye|salut a plus)(?: bassouda)?[ .!]*$""")
    fun isStop(raw: String) = stopRe.containsMatchIn(norm(afterWake(raw) ?: raw))
    fun isGoodbye(raw: String) = byeRe.containsMatchIn(norm(afterWake(raw) ?: raw))

    private const val LEAD = """(?:(?:s'il te plait|s'il vous plait|stp|svp|peux[- ]tu|pouvez[- ]vous|tu peux|vous pouvez|veux[- ]tu|je veux|je voudrais|j'aimerais|bassouda|alors|maintenant|et|puis)\s+)*"""
    private val filler = Regex("""\b(l'application|l'appli|l'app|application|appli|app|le|la|les|l'|mon|ma|mes|moi|s'il te plait|stp|svp|de|des|du|un|une|sur|telephone)\b""")
    private fun clean(s: String) = s.replace(filler, " ").replace(Regex("\\s+"), " ").trim()

    const val HELP = "Même sans internet, je peux : ouvrir une application, allumer ou éteindre la lampe, régler le volume et la luminosité, " +
        "passer en silencieux ou en vibreur, créer une alarme, un minuteur ou un rappel, donner l'heure (même dans une autre ville) et la date, " +
        "faire des calculs, résoudre des équations et des exercices de physique (mouvement, lois de Newton, gravitation, champs électriques, énergie, relativité et électricité), convertir des unités, appeler un contact, envoyer un SMS, lire vos SMS et votre agenda, " +
        "prendre des notes, chercher un fichier ou une photo, lancer le GPS, la musique, l'appareil photo, lire l'écran. Pour le reste, il me faut internet."

    /** Version rapide quand on est en ligne : seulement les phrases courtes et sûres, sans appeler l'IA. */
    fun quick(raw: String, t: DeviceTools): String? {
        val body = afterWake(raw)?.takeIf { it.isNotBlank() } ?: raw
        if (body.trim().split(Regex("\\s+")).size > 12) return null
        val r = handle(raw, t, online = true) ?: return null
        return if (r.startsWith("Application «") || r.startsWith("Aucun contact") || r.startsWith("Je ne trouve pas")) null else r
    }

    /** Les informations de l'horloge du téléphone restent locales, même avec Internet. */
    fun quickDevice(raw: String, t: DeviceTools): String? {
        val body = afterWake(raw)?.takeIf { it.isNotBlank() } ?: raw
        val s = norm(FrenchCommandLanguage.toCommand(body))
        if ((s.split(" ").size <= 14 && NegationGuard.isNegated(norm(body)) && !s.startsWith("pourquoi")) ||
            GestureCommands.parse(s) != null) return handleSingle(body, t, online = true)
        val asksTime = FrenchCommandLanguage.isTimeQuestion(s) ||
            s.contains("la date") || s.contains("quelle date")
        val asksDate = Regex("""\b(quel jour|quelle date|on est quel jour|on est le combien|date d aujourd hui)\b""").containsMatchIn(s)
        if (!asksTime && !asksDate) return null
        return handleSingle(body, t, online = true)
    }

    private val zones = mapOf("paris" to "Europe/Paris", "france" to "Europe/Paris", "londres" to "Europe/London", "new york" to "America/New_York",
        "tokyo" to "Asia/Tokyo", "dubai" to "Asia/Dubai", "bamako" to "Africa/Bamako", "mali" to "Africa/Bamako", "dakar" to "Africa/Dakar",
        "abidjan" to "Africa/Abidjan", "alger" to "Africa/Algiers", "casablanca" to "Africa/Casablanca", "maroc" to "Africa/Casablanca",
        "le caire" to "Africa/Cairo", "pekin" to "Asia/Shanghai", "chine" to "Asia/Shanghai", "moscou" to "Europe/Moscow",
        "los angeles" to "America/Los_Angeles", "montreal" to "America/Toronto", "sydney" to "Australia/Sydney", "delhi" to "Asia/Kolkata",
        "lagos" to "Africa/Lagos", "nairobi" to "Africa/Nairobi", "johannesburg" to "Africa/Johannesburg", "berlin" to "Europe/Berlin",
        "madrid" to "Europe/Madrid", "rome" to "Europe/Rome", "istanbul" to "Europe/Istanbul", "riyad" to "Asia/Riyadh", "la mecque" to "Asia/Riyadh",
        "washington" to "America/New_York", "sao paulo" to "America/Sao_Paulo", "ouagadougou" to "Africa/Ouagadougou", "conakry" to "Africa/Conakry")

    private val monthNames = listOf("janvier", "fevrier", "mars", "avril", "mai", "juin", "juillet", "aout", "septembre", "octobre", "novembre", "decembre")
    private val monthDisp = listOf("janvier", "février", "mars", "avril", "mai", "juin", "juillet", "août", "septembre", "octobre", "novembre", "décembre")

    private val jokes = listOf(
        "Pourquoi les plongeurs plongent-ils toujours en arrière ? Parce que sinon ils tombent dans le bateau.",
        "Que dit un escargot quand il croise une limace ? Regarde, un nudiste !",
        "Pourquoi les poissons détestent l'ordinateur ? Parce qu'ils ont peur du net.",
        "Quel est le comble pour un électricien ? De ne pas être au courant.",
        "Pourquoi le livre de maths est-il triste ? Parce qu'il a trop de problèmes.",
        "Comment appelle-t-on un crocodile qui surveille la pharmacie ? Un Lacoste garde.",
        "Pourquoi les mathématiciens aiment-ils la nature ? Parce qu'elle a plein de racines.",
        "Que fait une fraise sur un cheval ? Tagada, tagada.")

    private fun unit(u: String): Pair<String, Double>? = when (u) {
        "km", "kilometre", "kilometres" -> "len" to 1000.0
        "m", "metre", "metres" -> "len" to 1.0
        "cm", "centimetre", "centimetres" -> "len" to 0.01
        "mm", "millimetre", "millimetres" -> "len" to 0.001
        "kg", "kilo", "kilos", "kilogramme", "kilogrammes" -> "mass" to 1000.0
        "g", "gramme", "grammes" -> "mass" to 1.0
        "l", "litre", "litres" -> "vol" to 1.0
        "ml", "millilitre", "millilitres" -> "vol" to 0.001
        "h", "heure", "heures" -> "time" to 3600.0
        "min", "minute", "minutes" -> "time" to 60.0
        "s", "sec", "seconde", "secondes" -> "time" to 1.0
        "jour", "jours" -> "time" to 86400.0
        "celsius", "c" -> "temp" to 1.0
        "fahrenheit", "f" -> "temp" to 2.0
        else -> null
    }

    private fun convert(s: String): String? {
        val m = Regex("""(\d+(?:[.,]\d+)?)\s*([a-z]+)\s+(?:en|vers)\s+([a-z]+)""").find(s.replace(Regex("degres?|°"), "")) ?: return null
        val v = m.groupValues[1].replace(',', '.').toDoubleOrNull() ?: return null
        val a = unit(m.groupValues[2]) ?: return null
        val b = unit(m.groupValues[3]) ?: return null
        if (a.first != b.first) return null
        val out = if (a.first == "temp") when {
            a.second == b.second -> v
            a.second == 1.0 -> v * 9 / 5 + 32
            else -> (v - 32) * 5 / 9
        } else v * a.second / b.second
        return "${m.groupValues[1]} ${m.groupValues[2]} = ${MathEngine.fmt(out)} ${m.groupValues[3]}"
    }

    private fun countdown(s: String): String? {
        try {
            val m = Regex("""combien de jours (?:avant|jusqu'au|jusqu'a|restent[- ]il avant|reste[- ]t[- ]il avant)\s+(?:le\s+|l')?(.+)$""").find(s) ?: return null
            val what = m.groupValues[1].trim()
            val today = LocalDate.now()
            var target: LocalDate? = null
            var label = what
            when {
                what.contains("noel") -> { target = LocalDate.of(today.year, 12, 25); label = "Noël" }
                what.contains("nouvel an") || what.contains("jour de l'an") -> { target = LocalDate.of(today.year, 1, 1); label = "le Nouvel An" }
                else -> Regex("""(\d{1,2})\s+([a-z]+)""").find(what)?.let { dm ->
                    val mi = monthNames.indexOf(dm.groupValues[2])
                    if (mi >= 0) { target = LocalDate.of(today.year, mi + 1, dm.groupValues[1].toInt()); label = "le ${dm.groupValues[1]} ${monthDisp[mi]}" }
                }
            }
            var tg = target ?: return null
            if (tg.isBefore(today)) tg = tg.plusYears(1)
            val n = ChronoUnit.DAYS.between(today, tg)
            return if (n == 0L) "C'est aujourd'hui !" else "Il reste $n jour${if (n > 1) "s" else ""} avant $label."
        } catch (e: Exception) { return null }
    }

    private fun numberFor(who: String, t: DeviceTools): String? {
        val digits = who.filter { it.isDigit() || it == '+' }
        if (digits.length >= 6) return digits
        val r = t.run("search_contacts", JSONObject().put("name", who.trim()))
        val m = Regex(""":\s*([+\d][\d\s().-]{5,})""").find(r) ?: return null
        return m.groupValues[1].filter { it.isDigit() || it == '+' }
    }

    /** La phrase filtrée ne peut fournir que des réponses scolaires, jamais lancer une action du téléphone. */
    fun handle(raw: String, t: DeviceTools, online: Boolean = false): String? {
        CodeKnowledge.solve(raw)?.let { return it }
        StoryMaker.solve(raw)?.let { return it }
        MathProblems.solve(raw)?.let { return it }
        ProjectUnderstanding.solve(raw)?.let { return it }
        MultiCommand.split(raw)?.let { parts ->
            return parts.joinToString("\n") { handle(it, t, online) ?: "Je n'ai pas compris : $it" }
        }
        handleSingle(raw, t, online)?.let { return it }
        for (candidate in OfflinePhraseInterpreter.candidates(raw).drop(1)) {
            if (normalize(candidate) == normalize(raw)) continue
            if (!OfflinePhraseInterpreter.hasStudySignal(candidate)) continue
            // Priorité aux moteurs spécialisés avant la biologie, pour éviter qu'un mot
            // courant comme « vitesse » ou « masse » soit capté par un moteur trop large.
            ChemistryEngine.solve(candidate)?.let { return StudyResponseFormatter.format(addStudyExplanation(it, "chimie"), "chimie") }
            PhysicsEngine.solve(candidate)?.let { return StudyResponseFormatter.format(addStudyExplanation(it, "physique"), "physique") }
            MathEngine.solve(candidate)?.let { return StudyResponseFormatter.format(addStudyExplanation(it, "mathématiques"), "mathématiques") }
            BiologyEngine.solve(candidate)?.let { return StudyResponseFormatter.format(it, "biologie") }
            OfflineStudyKnowledge.solve(candidate)?.let { return StudyResponseFormatter.format(it, "sciences") }
            FrenchEngine.solve(candidate)?.let { return it }
        }
        return null
    }

    /**
     * Répond aux questions scolaires même lorsque les outils du téléphone ne sont pas initialisés.
     * Cette voie ne déclenche aucune action sur l'appareil.
     */
    fun handleStudyOnly(raw: String): String? {
        CodeKnowledge.solve(raw)?.let { return it }
        StoryMaker.solve(raw)?.let { return it }
        MathProblems.solve(raw)?.let { return it }
        ProjectUnderstanding.solve(raw)?.let { return it }
        // Une demande explicite d'exemple ou de formule doit être traitée par
        // la bibliothèque pédagogique avant les moteurs de calcul. Ceux-ci peuvent
        // reconnaître le mot « vitesse » sans disposer des données d'un exercice.
        OfflineStudyKnowledge.solve(raw)?.let {
            return StudyResponseFormatter.format(it, "sciences")
        }

        for (candidate in OfflinePhraseInterpreter.candidates(raw)) {
            ChemistryEngine.solve(candidate)?.let { return StudyResponseFormatter.format(addStudyExplanation(it, "chimie"), "chimie") }
            PhysicsEngine.solve(candidate)?.let { return StudyResponseFormatter.format(addStudyExplanation(it, "physique"), "physique") }
            MathEngine.solve(candidate)?.let { return StudyResponseFormatter.format(addStudyExplanation(it, "mathématiques"), "mathématiques") }
            BiologyEngine.solve(candidate)?.let { return StudyResponseFormatter.format(it, "biologie") }
            OfflineStudyKnowledge.solve(candidate)?.let { return StudyResponseFormatter.format(it, "sciences") }
            FrenchEngine.solve(candidate)?.let { return it }
        }
        return null
    }

    /** Réponse de secours courte : ne prétend pas connaître une demande non comprise. */
    fun unknownReply(raw: String): String {
        val n = normalize(raw)
        return when {
            n.endsWith(" et") || n.endsWith(" avec") || n.endsWith(" parce que") ->
                "J'ai compris le début de ta phrase. Continue ton idée pour que je puisse répondre correctement."
            Regex("""\b(que signifie|que veut dire|definition de|c'est quoi)\b""").containsMatchIn(n) ->
                "Je n'ai pas reconnu le mot à définir. Essaie de le prononcer ou de l'écrire autrement."
            else ->
                "Je n'ai pas encore identifié précisément ta demande. Reformule-la avec le sujet et l'action principale."
        }
    }

    private fun handleSingle(raw: String, t: DeviceTools, online: Boolean = false): String? {
        val wake = afterWake(raw)
        val spoken = FollowUp.resolve(FrenchRepair.repair(wake ?: raw))
        val s0 = FrenchCommandLanguage.toCommand(spoken)
        val s = norm(s0)
        val words = s.split(Regex("\\s+")).count { it.isNotBlank() }
        val short = words <= 8
        fun has(vararg w: String) = w.any { s.contains(it) }
        fun after(vararg verbs: String): String? {
            for (v in verbs) Regex("^$LEAD$v\\b\\s+(.+)").find(s)?.let { return it.groupValues[1].trim() }
            return null
        }
        fun run(n: String, vararg p: Pair<String, Any>): String {
            val j = JSONObject(); p.forEach { j.put(it.first, it.second) }
            val r = t.run(n, j)
            return if (r == "OK") "C'est fait." else r
        }
        fun done(r: String, msg: String) = if (r == "C'est fait.") msg else r
        val question = has("pourquoi", "comment ", "c'est quoi", "qu'est", "explique", "definition")
        val off = Regex("""\b(eteins|eteindre|eteint|coupe|couper|arrete|arreter|desactive|desactiver|desactivez|ferme|fermer|stop|enleve|enlever|annule)\b""").containsMatchIn(s)

        if (words <= 14 && !question && NegationGuard.isNegated(norm(spoken))) return "D'accord, je ne fais rien. Si vous voulez une autre action, dites-la seule."
        GestureCommands.parse(s)?.let { steps ->
            var last = ""
            for ((index, step) in steps.withIndex()) {
                if (index > 0) run("wait", "ms" to 900)
                last = run(step.tool, *step.args.map { it.key to it.value }.toTypedArray())
                if (last != "C'est fait." && !last.endsWith("accepté.")) return last
            }
            return "C'est fait."
        }

        // --- Conversation courte ---
        if (s.isBlank()) return "J'écoute."
        if (short && Regex("^(bonjour|salut|bonsoir|coucou|hello)\\b").containsMatchIn(s)) return "Bonjour ! Que puis-je faire pour vous ?"
        if (short && has("merci")) return "Avec plaisir."
        if (short && has("comment vas", "ca va", "comment allez")) return "Tous les systèmes fonctionnent parfaitement."
        if (short && has("qui est votre createur", "qui est ton createur", "qui est votre concepteur", "qui est ton concepteur",
            "qui t'a cree", "qui vous a cree", "qui t'a fabrique", "qui vous a fabrique", "qui t'a concu", "qui vous a concu",
            "qui est a l'origine de toi", "qui est a l'origine de vous")) return "J'ai été créé par Bassouda Haïdara."
        if (short && has("qui es-tu", "qui es tu", "tu es qui", "ton nom", "votre nom", "comment tu t'appelles", "comment vous appelez-vous")) return "Je suis Bassouda, votre assistant personnel."
        if (short && has("tu m'entends", "tu es la", "es-tu la")) return "Oui, je vous entends parfaitement."
        val asksOfflineCapabilities =
            Regex("""\b(hors ligne|en hors|sans internet|sans connexion|sans reseau|offline)\b""").containsMatchIn(s) &&
            Regex("""\b(que|quoi|quels?|quelles|peux|pouvez|sais|faire|capable|fonctions?|commandes?|possible)\b""").containsMatchIn(s)
        if (asksOfflineCapabilities) return HELP
        if (short && has("aide-moi", "aide moi", "help")) return "Bien sûr. Posez votre question ou dites-moi ce que vous voulez faire."
        if (short && has("blague")) return jokes[Random.nextInt(jokes.size)]
        if (short && has("pile ou face")) return if (Random.nextBoolean()) "Pile." else "Face."
        if (short && Regex("""\b(lance|jette|lancer)\s+(?:un|1)\s+de\b""").containsMatchIn(s)) return "Le dé donne ${Random.nextInt(1, 7)}."
        Regex("""nombre (?:aleatoire )?entre (\d+) et (\d+)""").find(s)?.let {
            val a = it.groupValues[1].toInt(); val b = it.groupValues[2].toInt()
            if (a < b) return "Je choisis ${Random.nextInt(a, b + 1)}."
        }

        // --- Position ---
        if (short && has("ou suis", "ma position", "localise moi", "localise-moi")) return run("get_location")

        // --- Heure et date (seulement si la phrase ne parle de rien d'autre) ---
        val askTime = FrenchCommandLanguage.isTimeQuestion(s) ||
            has("quelle heure", "quel heure", "l'heure", "heure est", "heure actuelle", "heure qu'il est", "il fait quelle heure")
        val askDate = has("quel jour", "la date", "quelle date", "on est le combien", "on est quel jour", "jour sommes", "jour on est", "le jour", "date d'aujourd'hui")
        if (askTime && words <= 9) {
            zones.entries.firstOrNull { Regex("\\b${it.key}\\b").containsMatchIn(s) }?.let { z ->
                val d = ZonedDateTime.now(ZoneId.of(z.value))
                val tt = "${d.hour} heures" + (if (d.minute == 0) "" else " ${d.minute}")
                return "À ${z.key.replaceFirstChar { c -> c.uppercase() }}, il est $tt."
            }
        }
        if ((askTime || askDate) && words <= 9) {
            val rest = s.replace(Regex("""\b(quelle|quel|quels|est|l'heure|heure|la|le|date|jour|il|fait|tu|peux|peut|dire|sais|connais|connait|sommes|c|on|aujourd'hui|d'aujourd'hui|actuellement|maintenant|et|dis|donne|moi|s'il|te|vous|plait|svp|stp|combien|dans|\d+|jours?|semaines?|mois|sera|serons|a|quoi|heures?)\b"""), " ")
                .replace(Regex("[\\s?!.,'-]+"), " ").trim()
            if (rest.isBlank()) {
                var d = LocalDateTime.now(); var prefix = "Nous sommes"
                Regex("""dans (\d+) (jours?|semaines?|mois)""").find(s)?.let { rel ->
                    val n = rel.groupValues[1].toLong()
                    d = when { rel.groupValues[2].startsWith("jour") -> d.plusDays(n); rel.groupValues[2].startsWith("semaine") -> d.plusWeeks(n); else -> d.plusMonths(n) }
                    prefix = "Ce sera"
                }
                val day = if (d.dayOfMonth == 1) "1er" else d.dayOfMonth.toString()
                val dateTxt = "${d.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.FRENCH)} $day ${d.month.getDisplayName(TextStyle.FULL, Locale.FRENCH)} ${d.year}"
                val timeTxt = "${d.hour} heures" + (if (d.minute == 0) "" else " ${d.minute}")
                return when {
                    askTime && askDate -> "Il est $timeTxt, et nous sommes $dateTxt."
                    askTime -> "Il est $timeTxt."
                    else -> "$prefix $dateTxt."
                }
            }
        }
        countdown(s)?.let { return it }

        if (Regex("""^(fais moi des calculs|fais des calculs|donne moi des calculs|effectue des calculs|tu sais calculer|sais tu calculer)\\??$""").containsMatchIn(s)) {
            return "Bien sûr. Donne-moi une opération ou un énoncé, par exemple : « 245 × 18 », « résous 3x + 5 = 20 » ou « calcule la vitesse avec la distance et le temps ». Je détaillerai les étapes."
        }

        // --- Notes : traiter avant les moteurs généraux pour ne pas perdre l'intention ---
        if (has("note") && has("efface", "supprime", "vide")) return run("note_clear")
        if (has("mes notes", "liste des notes", "mes memos") && has("lis", "lire", "montre", "affiche", "liste", "quelles", "donne")) {
            return run("note_list")
        }
        val notePatterns = listOf(
            Regex("""^(?:s'il te plait\s+)?(?:ecris|écris|redige|rédige|mets|ajoute|enregistre)\s+(?:(?:aussi|ça|ca|cela|ceci)\s+)?(?:dans|sur)\s+(?:une|un|la|ma|mon|mes)\s+notes?(?:\s+(?:que|sur))?\s*[:,-]?\s*(.+)$""", RegexOption.IGNORE_CASE),
            Regex("""^(?:prends?\s+en\s+note|note(?:\s+que)?)\s*[:,-]?\s*(.+)$""", RegexOption.IGNORE_CASE),
            Regex("""^(?:ecris|écris|redige|rédige|ajoute|enregistre)\s+(?:une\s+)?note(?:\s+(?:que|sur))?\s*[:,-]?\s*(.+)$""", RegexOption.IGNORE_CASE),
            Regex("""^(?:ajoute|enregistre)\s+(.+?)\s+(?:a|à|dans)\s+(?:mes|une|la)\s+notes?$""", RegexOption.IGNORE_CASE)
        )
        val noteText = notePatterns.firstNotNullOfOrNull { it.find(spoken.trim())?.groupValues?.get(1)?.trim() }
            ?.replace(Regex("""^(?:que\s+|[:,-]\s*)""", RegexOption.IGNORE_CASE), "")
        if (!noteText.isNullOrBlank()) {
            return done(run("note_add", "text" to noteText), "Note enregistrée dans les notes de Bassouda.")
        }

    // --- Compréhension contextuelle hors ligne ---
        // On essaie d'abord la phrase originale, puis une version nettoyée qui
        // conserve les mots connus, les données numériques et les unités.
        val scienceCandidates = OfflinePhraseInterpreter.candidates(s0)
        for (candidate in scienceCandidates) {
            // Priorité aux moteurs spécialisés avant la biologie, pour éviter qu'un mot
            // courant comme « vitesse » ou « masse » soit capté par un moteur trop large.
            ChemistryEngine.solve(candidate)?.let { return StudyResponseFormatter.format(addStudyExplanation(it, "chimie"), "chimie") }
            PhysicsEngine.solve(candidate)?.let { return StudyResponseFormatter.format(addStudyExplanation(it, "physique"), "physique") }
            MathEngine.solve(candidate)?.let { return StudyResponseFormatter.format(addStudyExplanation(it, "mathématiques"), "mathématiques") }
            BiologyEngine.solve(candidate)?.let { return StudyResponseFormatter.format(it, "biologie") }
        }

        // Questions courtes de notions : réponses pédagogiques préchargées, sans Internet.
        OfflineStudyKnowledge.solve(s0)?.let { return StudyResponseFormatter.format(it, "sciences") }

        // Le moteur français complète les moteurs scientifiques : grammaire, vocabulaire,
        // consignes, compréhension d'énoncés et expression écrite.
        FrenchEngine.solve(s0)?.let { return it }

        convert(s)?.let { return it }

        // --- Envoyer un SMS ou un message WhatsApp ---
        Regex("""(?i)^(?:s'il (?:te|vous) pla[iî]t\s+)?(?:envoie|envoyer|[eé]cris|[eé]crire|r[eé]dige)\s+(?:moi\s+)?(?:un\s+)?(whatsapp|sms|texto|message)\s+(?:whatsapp\s+)?[aà]\s+(\p{L}+|\+?[\d ]{6,})\s*(?::|,)?\s*(?:que\s+|qui dit\s+|disant\s+|pour dire\s+)?(.+)$""")
            .find(s0.trim())?.let { m ->
                val num = numberFor(m.groupValues[2], t) ?: return "Je ne trouve pas ${m.groupValues[2]} dans vos contacts."
                val msg = m.groupValues[3].trim()
                return if (m.groupValues[1].lowercase() == "whatsapp") run("whatsapp", "number" to num, "message" to msg)
                       else done(run("send_sms_now", "number" to num, "message" to msg), "SMS envoyé.")
            }

        // --- Rappels, alarmes, minuteurs ---
        Regex("""rappelle[- ]moi dans (\d+) (minutes?|min|heures?|secondes?)\s*(?:de |d')?(.*)""").find(s)?.let { m ->
            val n = m.groupValues[1].toInt()
            val sec = when { m.groupValues[2].startsWith("h") -> n * 3600; m.groupValues[2].startsWith("m") -> n * 60; else -> n }
            val label = m.groupValues[3].trim().ifBlank { "Rappel" }
            return done(run("set_timer", "seconds" to sec, "label" to label), "C'est noté : je vous rappelle $label dans $n ${m.groupValues[2]}.")
        }
        Regex("""rappelle[- ]moi a (\d{1,2})\s*(?:h|heures?|:)\s*(\d{2})?\s*(?:de |d')?(.*)""").find(s)?.let { m ->
            return done(run("set_alarm", "hour" to m.groupValues[1].toInt(), "minute" to (m.groupValues[2].toIntOrNull() ?: 0),
                "label" to m.groupValues[3].trim().ifBlank { "Rappel" }), "C'est noté, rappel à ${m.groupValues[1]} heures.")
        }

        // --- SMS reçus, agenda ---
        if (short && has("sms", "messages") && has("lis", "lire", "derniers", "recus")) return run("read_sms", "count" to 5)
        if (has("agenda", "rendez-vous", "rendez vous", "calendrier") && has("quoi", "lis", "quels", "ai-je", "j'ai", "prevu", "demain", "aujourd'hui", "semaine")) {
            return run("read_calendar", "days" to (if (has("aujourd'hui")) 1 else if (has("demain")) 2 else 7))
        }

        // --- Réglages rapides ---
        if (short && !question) {
            if (has("lampe", "torche")) return done(run("flashlight", "on" to !off), if (off) "Lampe éteinte." else "Lampe allumée.")
            Regex("volume\\D*(\\d{1,3})").find(s)?.let { return run("set_volume", "percent" to it.groupValues[1].toInt().coerceIn(0, 100)) }
            if (has("coupe le son", "mute", "muet")) return done(run("set_volume", "percent" to 0), "Son coupé.")
            if (has("remets le son", "remet le son")) return done(run("set_volume", "percent" to 50), "Son remis.")
            if (has("volume") || has("plus fort", "moins fort")) {
                return when {
                    has("max") -> done(run("set_volume", "percent" to 100), "Volume au maximum.")
                    has("minimum", "zero") -> done(run("set_volume", "percent" to 0), "Volume au minimum.")
                    has("baisse", "diminue", "reduis", "moins fort", "descend") -> done(run("adjust_volume", "direction" to "down"), "Volume baissé.")
                    else -> done(run("adjust_volume", "direction" to "up"), "Volume augmenté.")
                }
            }
            if (has("silencieux", "mode silence")) return done(run("set_ringer", "mode" to "silent"), "Mode silencieux activé.")
            if (has("vibreur", "vibration", "vibrer")) return done(run("set_ringer", "mode" to "vibrate"), "Mode vibreur activé.")
            if (has("mode normal", "sonnerie normale", "remets la sonnerie")) return done(run("set_ringer", "mode" to "normal"), "Sonnerie rétablie.")
            Regex("luminosite\\D*(\\d{1,3})").find(s)?.let { return run("set_brightness", "percent" to it.groupValues[1].toInt().coerceIn(1, 100)) }
            if (has("luminosite", "eclaire l'ecran")) {
                return when {
                    has("max") -> run("set_brightness", "percent" to 100)
                    has("minimum") -> run("set_brightness", "percent" to 5)
                    has("baisse", "diminue", "reduis", "moins") -> run("adjust_brightness", "delta" to -20)
                    else -> run("adjust_brightness", "delta" to 20)
                }
            }
            if (has("alarme", "reveille")) {
                Regex("(\\d{1,2})\\s*(?:h|heures?|:)\\s*(\\d{2})?").find(s)?.let {
                    return run("set_alarm", "hour" to it.groupValues[1].toInt(), "minute" to (it.groupValues[2].toIntOrNull() ?: 0))
                }
            }
            if (has("minuteur", "chrono", "timer", "compte a rebours")) {
                Regex("(\\d+)\\s*(heures?|minutes?|min|secondes?|sec|s)\\b").find(s)?.let {
                    val n = it.groupValues[1].toInt()
                    val sec = when { it.groupValues[2].startsWith("h") -> n * 3600; it.groupValues[2].startsWith("m") -> n * 60; else -> n }
                    return run("set_timer", "seconds" to sec)
                }
            }
            if (has("batterie")) return run("battery")
            if (has("stockage", "espace libre", "memoire du telephone", "quel telephone", "quel modele")) return run("device_info")
            if (has("wifi", "wi-fi")) return done(run("open_settings", "page" to "wifi"), "J'ouvre les réglages Wi-Fi : touchez l'interrupteur.")
            if (has("bluetooth")) return done(run("open_settings", "page" to "bluetooth"), "J'ouvre les réglages Bluetooth : touchez l'interrupteur.")
            if (has("mode avion")) return done(run("open_settings", "page" to "airplane"), "J'ouvre les réglages du mode avion.")
            if (has("partage de connexion", "point d'acces", "hotspot")) return done(run("open_settings", "page" to "hotspot"), "J'ouvre les réglages du partage de connexion.")
            if (has("nfc")) return done(run("open_settings", "page" to "nfc"), "J'ouvre les réglages NFC.")
            if (has("parametres rapides")) return run("press", "button" to "quick_settings")
            if (has("parametres", "reglages")) return run("open_settings", "page" to "main")
        }

        // --- Boutons système et écran (phrases très courtes) ---
        if (short && has("capture d'ecran", "capture ecran", "screenshot")) return done(run("press", "button" to "screenshot"), "Capture d'écran faite.")
        if (words <= 5) {
            if (has("retour", "en arriere")) return run("press", "button" to "back")
            if (has("accueil")) return run("press", "button" to "home")
            if (has("recents", "multitache", "barre des taches", "barre de taches", "applications recentes")) return run("press", "button" to "recents")
            if (has("notifications", "barre de notification")) return run("press", "button" to "notifications")
            if (has("verrouille")) return run("press", "button" to "lock")
            if (has("parametres rapides")) return run("press", "button" to "quick_settings")
            if (has("defile vers le bas", "descends la page")) return run("scroll", "direction" to "down")
            if (has("defile vers le haut", "remonte la page")) return run("scroll", "direction" to "up")
            if (has("glisse vers le haut", "glisse en haut", "balaye vers le haut", "fais glisser vers le haut")) return run("swipe", "direction" to "up")
            if (has("glisse vers le bas", "glisse en bas", "balaye vers le bas", "fais glisser vers le bas")) return run("swipe", "direction" to "down")
            if (has("glisse vers la gauche", "glisse a gauche", "balaye a gauche")) return run("swipe", "direction" to "left")
            if (has("glisse vers la droite", "glisse a droite", "balaye a droite")) return run("swipe", "direction" to "right")
        }
        if (short && has("lis l'ecran", "lire l'ecran", "a l'ecran")) return run("read_screen")
        Regex("""(?:touche|clique) (?:a |aux coordonnees )?x (\d+) y (\d+)""").find(s)?.let {
            return run("tap_at", "x" to it.groupValues[1].toDouble(), "y" to it.groupValues[2].toDouble())
        }
        Regex("""appui long x (\d+) y (\d+)""").find(s)?.let {
            return run("long_press", "x" to it.groupValues[1].toDouble(), "y" to it.groupValues[2].toDouble())
        }
        Regex("""glisse de x (\d+) y (\d+) vers x (\d+) y (\d+)""").find(s)?.let {
            return run("drag", "start_x" to it.groupValues[1].toDouble(), "start_y" to it.groupValues[2].toDouble(),
                "end_x" to it.groupValues[3].toDouble(), "end_y" to it.groupValues[4].toDouble())
        }
        after("glisse vers le haut", "glisse en haut", "balaye vers le haut")?.let { return run("swipe", "direction" to "up") }
        after("glisse vers le bas", "glisse en bas", "balaye vers le bas")?.let { return run("swipe", "direction" to "down") }
        after("glisse vers la gauche", "balaye a gauche")?.let { return run("swipe", "direction" to "left") }
        after("glisse vers la droite", "balaye a droite")?.let { return run("swipe", "direction" to "right") }
        if (short && has("lis l'ecran", "lire l'ecran", "a l'ecran")) return run("read_screen")
        after("clique sur", "appuie sur", "touche")?.let { return run("click_text", "text" to clean(it)) }
        after("ecris", "tape")?.let { return run("type_text", "text" to it) }

        // --- Appels, navigation, photo, vidéo, musique ---
        after("appelle", "appeler", "telephone a")?.let { who ->
            val digits = who.filter { c -> c.isDigit() || c == '+' }
            return if (digits.length >= 6) run("call", "number" to digits) else run("call_contact", "name" to clean(who))
        }
        Regex("^$LEAD(?:navigue vers|emmene[- ]moi (?:a|au|aux|chez)|itineraire (?:vers|pour))\\s+(.+)").find(s)?.let {
            return run("navigate", "destination" to it.groupValues[1].trim())
        }
        if (has("photo") && has("prends", "prend ", "prendre", "selfie") && !has("cherche", "trouve")) return run("open_camera")
        if (has("video") && has("filme", "enregistre", "tourne", "prends")) return run("record_video")
        if (short && has("joue", "jouer", "ecoute", "musique", "chanson")) {
            Regex("^$LEAD(?:joue|jouer|ecouter|ecoute|mets|met)\\s+(?:de la |du |le |la |l')?(?:musique |chanson |titre )?(.+)").find(s)?.let {
                return run("play_music", "query" to it.groupValues[1].trim())
            }
        }

        // --- Recherches dans le téléphone (hors ligne seulement : en ligne, l'IA s'en occupe) ---
        if (!online) {
            after("numero de", "contact de", "contact")?.let { return run("search_contacts", "name" to clean(it)) }
            if (has("cherche", "trouve", "recherche", "montre", "ou est") && has("fichier", "photo", "document", "pdf", "video", "musique", "image")) {
                val kind = listOf("pdf", "photo", "image", "video", "musique", "document").firstOrNull { s.contains(it) } ?: ""
                val q = (Regex("(?:cherche|trouve|recherche|montre|est)\\s+(.+)").find(s)?.groupValues?.get(1) ?: "")
                    .replace(Regex("\\b(fichiers?|documents?|photos?|images?|videos?|pdf|musiques?|nommes?|appeles?|qui|s'appelle|contenant|avec|dans|memoire)\\b"), " ")
                return run("search_files", "query" to clean(q), "kind" to kind)
            }
        }
        if (short && has("liste") && has("application", "apps")) return run("list_apps")
        after("ouvre", "ouvrir", "lance", "lancer", "demarre", "demarrer", "va sur")?.let { return run("open_app", "name" to clean(it)) }
        return null
    }

/** Ajoute une explication courte aux calculs simples sans répéter les étapes déjà détaillées. */
    private fun addStudyExplanation(answer: String, subject: String): String {
    if (answer.contains("Explication :", ignoreCase = true)) return answer
    val explanation = when (subject) {
        "mathématiques" -> {
            if (answer.contains("\n") || !Regex("""=\s*[-−]?\d""").containsMatchIn(answer)) return answer
            "On respecte les priorités opératoires : parenthèses, puissances, multiplications et divisions, puis additions et soustractions."
        }
        "physique" ->
            "La formule relie les grandeurs physiques. On remplace les lettres par les données, on calcule et on exprime le résultat dans l'unité indiquée."
        else ->
            "On choisit la relation chimique adaptée, on remplace les grandeurs par les données de l'énoncé et on vérifie l'unité du résultat."
    }
    return answer.trimEnd() + "\nExplication : " + explanation
    }

}
