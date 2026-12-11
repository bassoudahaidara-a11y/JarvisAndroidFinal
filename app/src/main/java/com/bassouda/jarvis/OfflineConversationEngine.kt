package com.bassouda.jarvis

import android.content.Context
import java.text.Normalizer
import java.util.Locale
import kotlin.random.Random

/**
 * Moteur de conversation local de Jarvis.
 *
 * Ce moteur complète LocalBrain : il ne remplace ni les commandes du téléphone,
 * ni le client Groq. Il fournit des explications et un petit contexte de dialogue
 * sans réseau, sans clé API et sans modèle téléchargé.
 *
 * Limite volontaire : les réponses viennent d'une base de connaissances embarquée
 * et de règles explicites. Ce n'est pas un grand modèle de langage génératif.
 */
object OfflineConversationEngine {
    private data class Lesson(
        val title: String,
        val definition: String,
        val simple: String,
        val example: String,
        val keywords: List<String>,
        val domain: String
    )

    private var lastLesson: Lesson? = null
    private var lastAnswer: String = ""
    private var waitingForAnswer: Boolean = false
    private var quiz: Quiz? = null

    private data class Quiz(
        val question: String,
        val expected: Double,
        val explanation: String
    )

    private val lessons = listOf(
        Lesson("écologie", "L'écologie est la science qui étudie les relations entre les êtres vivants et leur environnement.",
            "Elle cherche à comprendre comment les plantes, les animaux, les humains, l'eau, l'air et le sol interagissent.",
            "Une forêt est un écosystème : les arbres, les oiseaux, les insectes, le sol et l'eau y dépendent les uns des autres.",
            listOf("ecologie", "écologie", "ecosysteme", "environnement"), "Sciences"),
        Lesson("photosynthèse", "La photosynthèse est le processus par lequel les plantes vertes utilisent la lumière pour fabriquer de la matière organique à partir d'eau et de dioxyde de carbone.",
            "La plante utilise la lumière du Soleil pour fabriquer sa nourriture. Elle absorbe de l'eau par ses racines et du dioxyde de carbone dans l'air.",
            "La photosynthèse produit notamment du glucose et libère du dioxygène.",
            listOf("photosynthese", "chlorophylle"), "Biologie"),
        Lesson("cellule", "La cellule est l'unité structurale et fonctionnelle de base des êtres vivants.",
            "Un être vivant est constitué d'une ou de plusieurs petites unités appelées cellules.",
            "La peau humaine contient de nombreuses cellules qui se renouvellent.",
            listOf("cellule", "cellules"), "Biologie"),
        Lesson("force", "En physique, une force est une action mécanique capable de modifier le mouvement d'un objet ou de le déformer.",
            "Pousser une porte ou tirer un chariot, c'est exercer une force.",
            "Le poids est une force d'attraction exercée par un astre sur un objet.",
            listOf("force", "forces", "mecanique"), "Physique"),
        Lesson("électricité", "L'électricité regroupe les phénomènes liés aux charges électriques et à leurs interactions.",
            "Le courant électrique correspond au déplacement ordonné de charges dans un circuit.",
            "Une pile reliée à une ampoule par des fils dans un circuit fermé peut allumer l'ampoule.",
            listOf("electricite", "courant", "circuit electrique"), "Physique"),
        Lesson("atome", "Un atome est constitué d'un noyau contenant des protons et généralement des neutrons, autour duquel se trouvent des électrons.",
            "La matière est faite d'atomes, qui sont extrêmement petits.",
            "L'atome d'hydrogène le plus courant possède un proton et un électron.",
            listOf("atome", "atomes"), "Chimie"),
        Lesson("molécule", "Une molécule est un assemblage électriquement neutre d'atomes liés entre eux.",
            "Plusieurs atomes peuvent s'attacher pour former une molécule.",
            "Une molécule d'eau, H₂O, contient deux atomes d'hydrogène et un atome d'oxygène.",
            listOf("molecule", "molecules"), "Chimie"),
        Lesson("adjectif", "Un adjectif qualificatif est un mot qui précise une caractéristique du nom auquel il se rapporte.",
            "Il donne une information sur une personne, un animal ou une chose.",
            "Dans « une grande maison », le mot « grande » est un adjectif.",
            listOf("adjectif", "adjectifs"), "Français"),
        Lesson("verbe", "Le verbe est un mot qui exprime généralement une action ou un état et qui se conjugue.",
            "Dans une phrase, le verbe indique souvent ce que fait le sujet ou dans quel état il se trouve.",
            "Dans « Awa écrit », « écrit » est le verbe.",
            listOf("verbe", "verbes"), "Français"),
        Lesson("nom", "Le nom est un mot qui désigne une personne, un animal, un objet, un lieu ou une idée.",
            "Il sert à nommer quelque chose.",
            "Dans « Le chien aboie », « chien » est un nom commun.",
            listOf("nom commun", "nom propre", "nature du nom"), "Français"),
        Lesson("fraction", "Une fraction représente une ou plusieurs parts d'un tout partagé en parts égales. Le numérateur indique le nombre de parts prises et le dénominateur le nombre total de parts.",
            "Dans 3/4, on partage en quatre parts égales et on en prend trois.",
            "1/2 = 0,5 ; c'est la moitié.",
            listOf("fraction", "fractions", "numerateur", "denominateur"), "Mathématiques"),
        Lesson("équation", "Une équation est une égalité mathématique qui contient une ou plusieurs inconnues.",
            "Résoudre une équation, c'est trouver la valeur de l'inconnue qui rend l'égalité vraie.",
            "Pour x + 3 = 7, on soustrait 3 des deux côtés : x = 4.",
            listOf("equation", "equations", "inconnue"), "Mathématiques"),
        Lesson("pourcentage", "Un pourcentage est une proportion exprimée sur 100.",
            "25 % signifie 25 sur 100, soit un quart.",
            "10 % de 200 = 20.",
            listOf("pourcentage", "pourcentages", "pour cent"), "Mathématiques"),
        Lesson("énergie", "L'énergie est une grandeur physique qui caractérise la capacité d'un système à produire un changement ou un travail.",
            "L'énergie permet par exemple de mettre un objet en mouvement, de chauffer ou d'éclairer.",
            "Une lampe transforme de l'énergie électrique en énergie lumineuse et thermique.",
            listOf("energie", "énergie"), "Sciences"),
        Lesson("climat", "Le climat décrit les conditions météorologiques moyennes d'une région sur une longue période.",
            "La météo parle du temps qu'il fait maintenant ou dans quelques jours ; le climat décrit les tendances sur de nombreuses années.",
            "Le climat sahélien se caractérise notamment par une longue saison sèche et une saison des pluies.",
            listOf("climat", "climatique"), "Géographie"),
        Lesson("démocratie", "La démocratie est un régime politique dans lequel le pouvoir appartient au peuple, directement ou par l'intermédiaire de représentants élus.",
            "Les citoyens participent aux décisions politiques, notamment en choisissant leurs représentants.",
            "Une élection pluraliste est un mécanisme de participation démocratique.",
            listOf("democratie", "démocratie"), "Éducation civique"),
        Lesson("ordinateur", "Un ordinateur est une machine électronique programmable qui traite, stocke et restitue des informations.",
            "Il reçoit des données, exécute des instructions et produit un résultat.",
            "Un téléphone intelligent est aussi un ordinateur spécialisé et miniaturisé.",
            listOf("ordinateur", "informatique", "ordinateur"), "Informatique"),
        Lesson("intelligence artificielle", "L'intelligence artificielle désigne des méthodes informatiques permettant à des systèmes d'effectuer des tâches qui nécessitent habituellement certaines capacités humaines.",
            "Un programme d'IA peut reconnaître des images, traiter du langage ou aider à prendre une décision.",
            "Un assistant vocal qui transforme la parole en texte utilise une technique d'IA ou de reconnaissance automatique.",
            listOf("intelligence artificielle", "ia", "intelligence artificielle"), "Informatique")
    )

    private fun normalize(value: String): String =
        Normalizer.normalize(value.lowercase(Locale.FRENCH), Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
            .replace("’", "'")
            .replace(Regex("[^a-z0-9+*/=.,? !'-]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

    private fun remember(answer: String): String {
        lastAnswer = answer
        return answer
    }

    /** Renvoie null si la phrase ne relève pas de ce moteur, afin de laisser les autres moteurs agir. */
    @Synchronized
    fun respond(raw: String, context: Context? = null): String? {
        val text = normalize(LocalBrain.afterWake(raw) ?: raw)
        if (text.isBlank()) return null

        if (context != null) memoryResponse(text, context)?.let { return remember(it) }

        OfflineTutorEngine.respond(text, context)?.let { return remember(it) }

        if (isGreeting(text)) return remember("Bonjour ! Je suis disponible, même hors ligne. Que souhaitez-vous apprendre ou faire ?")
        if (isThanks(text)) return remember("Avec plaisir. Je suis là pour vous aider.")

        if (isRepeatRequest(text)) {
            val lesson = lastLesson
            if (lesson != null) return remember(explain(lesson, true))
            if (lastAnswer.isNotBlank()) return remember(lastAnswer)
        }

        if (isSimplifyRequest(text)) {
            val lesson = lastLesson ?: return remember("Dites-moi le sujet que vous souhaitez que j'explique plus simplement.")
            return remember(explain(lesson, true))
        }

        if (text.contains("donne un exemple") || text.contains("un autre exemple")) {
            val lesson = lastLesson ?: return remember("Indiquez-moi le sujet, et je chercherai un exemple dans ma bibliothèque locale.")
            return remember("Exemple sur ${lesson.title} : ${lesson.example}")
        }

        if (text.contains("c'est quoi") || text.contains("qu'est ce que") || text.startsWith("definition de") ||
            text.startsWith("explique") || text.startsWith("explique moi") || text.startsWith("parle moi de") ||
            text.startsWith("que signifie") || text.startsWith("definis")) {
            val lesson = findLesson(text)
            if (lesson != null) {
                lastLesson = lesson
                return remember(explain(lesson, false))
            }
            OfflineKnowledgeLibrary.answer(text)?.let { return remember(it) }
            return null
        }

        if (text.contains("fais moi un exercice") || text.contains("donne moi un exercice") ||
            text.contains("interroge moi") || text.contains("pose moi une question")) {
            val lesson = findLesson(text) ?: lastLesson
            if (lesson != null && lesson.domain == "Mathématiques") return startMathQuiz()
            if (lesson != null) {
                lastLesson = lesson
                waitingForAnswer = true
                quiz = null
                return remember("Petite question sur ${lesson.title} : ${lesson.definition} Peux-tu reformuler cette définition avec tes propres mots ?")
            }
            return remember("Je peux proposer un exercice sur les fractions, les équations ou les pourcentages. Quel sujet choisis-tu ?")
        }

        if (text.startsWith("corrige") || text.startsWith("ma reponse") || text.startsWith("j'ai repondu") ||
            text.startsWith("voici ma reponse")) {
            return checkAnswer(text)
        }

        if (quiz != null && looksLikeAnswer(text)) return checkAnswer(text)

        if (text == "aide hors ligne" || text == "que sais tu faire hors ligne" || text == "que peux tu faire hors ligne") {
            return remember("Hors ligne, je peux expliquer plusieurs notions de sciences, de français, de géographie, d'informatique et de mathématiques, donner des exemples et proposer quelques exercices. Ma bibliothèque est limitée aux connaissances installées dans l'application.")
        }

        OfflineKnowledgeLibrary.answer(text)?.let { return remember(it) }

        if (text == "quels sujets connais tu" || text == "liste les sujets hors ligne") {
            return remember("Je connais " + OfflineKnowledgeLibrary.size() + " fiches réparties dans : " + OfflineKnowledgeLibrary.domains().joinToString(", ") + ".")
        }
        if (text == "aide tuteur" || text == "aide exercices") return remember(OfflineTutorEngine.help())

        return null
    }


    /** Traite les commandes mémoire avant l'appel éventuel au service en ligne. */
    @Synchronized
    fun respondMemory(raw: String, context: Context): String? {
        val text = normalize(LocalBrain.afterWake(raw) ?: raw)
        if (text.isBlank()) return null
        return memoryResponse(text, context)?.let { remember(it) }
    }

    /** Commandes explicites de gestion de la mémoire personnelle locale. */
    private fun memoryResponse(text: String, context: Context): String? {
        val save = Regex("^(?:souviens[- ]toi que|retiens que|memorise que|garde en memoire que|note dans ta memoire que|rappelle[- ]toi que)\\s+(.+)$").find(text)
        if (save != null) {
            val value = save.groupValues[1].trim().trimEnd('.', '!')
            if (value.length < 3) return "Que souhaites-tu exactement que je retienne ?"
            val category = when {
                value.contains("aime") || value.contains("prefere") || value.contains("favori") -> "Préférences"
                value.contains("objectif") || value.contains("projet") -> "Objectifs et projets"
                value.contains("etude") || value.contains("apprends") || value.contains("cours") -> "Études"
                value.contains("travaille") || value.contains("travail") -> "Travail"
                else -> "Personnel"
            }
            val saved = OfflineMemoryStore.add(context, value, category)
                ?: return "Je n'ai pas pu enregistrer ce souvenir. Reformule-le en une phrase courte."
            return "C'est retenu dans ma mémoire privée sur cet appareil : « ${saved.text} ». Tu pourras me demander de le retrouver ou de l'oublier."
        }

        if (text in listOf("qu as tu memorise", "qu as tu retenu", "mes souvenirs", "liste mes souvenirs",
                "montre ma memoire", "affiche ma memoire", "que sais tu sur moi", "qu est ce que tu sais de moi")) {
            val items = OfflineMemoryStore.all(context, 20)
            if (items.isEmpty()) return "Ma mémoire personnelle est encore vide. Tu peux dire : « Souviens-toi que… »"
            return "Voici les ${items.size} souvenirs les plus récents :\n" +
                items.mapIndexed { index, item -> "${index + 1}. [${item.id}] ${item.text} (${item.category})" }.joinToString("\n")
        }

        val search = Regex("^(?:cherche|recherche|retrouve) dans (?:ta|ma) memoire\\s+(.+)$").find(text)
        if (search != null) {
            val found = OfflineMemoryStore.search(context, search.groupValues[1])
            return if (found.isEmpty()) "Je n'ai trouvé aucun souvenir correspondant à « ${search.groupValues[1]} »."
            else "J'ai retrouvé :\n" + found.joinToString("\n") { "[${it.id}] ${it.text}" }
        }

        val update = Regex("^modifie le souvenir\\s+(\\d+)\\s*[:,-]\\s*(.+)$").find(text)
        if (update != null) {
            val changed = OfflineMemoryStore.update(context, update.groupValues[1].toLong(), update.groupValues[2])
            return if (changed == null) "Je ne trouve pas ce souvenir ou le nouveau texte est trop court."
            else "Souvenir modifié : « ${changed.text} »."
        }

        if (text in listOf("efface toute ma memoire", "supprime toute ma memoire", "oublie tous mes souvenirs")) {
            OfflineMemoryStore.clear(context)
            return "Toute ma mémoire personnelle locale a été effacée."
        }

        val forget = Regex("^(?:oublie le souvenir|supprime de ta memoire|efface de ta memoire)\\s+(.+)$").find(text)
        if (forget != null) {
            val query = forget.groupValues[1].trim()
            val id = query.toLongOrNull()
            val removed = if (id != null) {
                if (OfflineMemoryStore.delete(context, id)) 1 else 0
            } else OfflineMemoryStore.deleteMatching(context, query)
            return if (removed == 0) "Je n'ai trouvé aucun souvenir à supprimer pour « $query »."
            else "$removed souvenir(s) supprimé(s) de ma mémoire locale."
        }

        if (text in listOf("combien de souvenirs as tu", "combien de souvenirs as-tu", "nombre de souvenirs")) {
            return "Ma mémoire personnelle contient ${OfflineMemoryStore.count(context)} souvenir(s) sur cet appareil."
        }
        return null
    }

    private fun findLesson(text: String): Lesson? =
        lessons.sortedByDescending { it.title.length }.firstOrNull { lesson ->
            lesson.keywords.any { key -> text.contains(normalize(key)) }
        }

    private fun explain(lesson: Lesson, simple: Boolean): String {
        val opening = if (simple) "Reprenons plus simplement." else "Voici une explication hors ligne."
        return "$opening\n\n${lesson.title.replaceFirstChar { it.uppercase() }} — ${lesson.domain}\n\n" +
            (if (simple) lesson.simple else lesson.definition) +
            "\n\nExemple : ${lesson.example}" +
            "\n\nSi tu veux, je peux aussi te poser une question pour vérifier que tu as compris."
    }

    private fun startMathQuiz(): String {
        val a = Random.nextInt(2, 13)
        val b = Random.nextInt(2, 13)
        val add = Random.nextBoolean()
        val expected = if (add) (a + b).toDouble() else (a * b).toDouble()
        val expression = if (add) "$a + $b" else "$a × $b"
        quiz = Quiz(expression, expected, "$expression = ${MathEngine.fmt(expected)}.")
        lastLesson = lessons.first { it.title == "équation" }
        return remember("Petit exercice de calcul : combien font $expression ? Réponds simplement avec le résultat.")
    }

    private fun checkAnswer(text: String): String {
        val current = quiz ?: return remember("Je n'ai pas de correction en attente. Demande-moi d'abord un exercice.")
        val value = Regex("-?\\d+(?:[.,]\\d+)?").find(text)?.value?.replace(',', '.')?.toDoubleOrNull()
            ?: return remember("Je n'arrive pas à repérer le résultat dans ta réponse. Donne simplement un nombre.")
        quiz = null
        return if (kotlin.math.abs(value - current.expected) < 1e-9) {
            remember("Bravo, c'est correct ! ${current.explanation}")
        } else {
            remember("Ce n'est pas encore cela. La bonne réponse est ${MathEngine.fmt(current.expected)}.\n\nCorrection : ${current.explanation} Essaie un autre exercice pour t'entraîner.")
        }
    }

    private fun isGreeting(s: String) = s in listOf("bonjour", "salut", "bonsoir", "coucou", "hello", "hey")
    private fun isThanks(s: String) = s in listOf("merci", "merci beaucoup", "je te remercie")
    private fun isRepeatRequest(s: String) =
        s.contains("repete") || s.contains("redis") || s.contains("reprends") || s.contains("rappelle moi ce que tu viens de dire")
    private fun isSimplifyRequest(s: String) =
        s.contains("plus simplement") || s.contains("plus simple") || s.contains("je n'ai pas compris") ||
            s.contains("je comprends pas") || s.contains("explique autrement") || s.contains("explique encore")
    private fun looksLikeAnswer(s: String) =
        s.matches(Regex("^(la reponse est )?-?\\d+(?:[.,]\\d+)?[.! ]*$")) ||
            s.startsWith("la reponse est") || s.startsWith("je pense que")

    /** Réinitialise le contexte temporaire lorsqu'une nouvelle conversation est explicitement commencée. */
    @Synchronized
    fun reset() {
        lastLesson = null
        lastAnswer = ""
        waitingForAnswer = false
        quiz = null
    }
}
