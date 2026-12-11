package com.bassouda.jarvis

import android.content.Context
import java.text.Normalizer
import java.util.Locale
import kotlin.random.Random

/** Tuteur autonome : exercices, indices, corrections et suivi du score. */
object OfflineTutorEngine {
    data class Exercise(val topic: String, val domain: String, val prompt: String, val expected: String, val explanation: String)
    data class Session(val exercise: Exercise, val hintShown: Boolean = false)

    private fun norm(value: String): String =
        Normalizer.normalize(value.lowercase(Locale.FRENCH), Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "").replace("’", "'")
            .replace(Regex("[^a-z0-9+*/=.,? !'-]"), " ").replace(Regex("\\s+"), " ").trim()

    private val bank = listOf(
        Exercise(
            topic = "fractions",
            domain = "Mathématiques",
            prompt = "Quelle fraction représente trois parts sur quatre ?",
            expected = "3/4",
            explanation = "Le dénominateur indique quatre parts et le numérateur les trois parts prises."),
        Exercise(
            topic = "fractions",
            domain = "Mathématiques",
            prompt = "Simplifie 6/8.",
            expected = "3/4",
            explanation = "On divise le numérateur et le dénominateur par 2."),
        Exercise(
            topic = "fractions",
            domain = "Mathématiques",
            prompt = "Combien font 1/2 + 1/2 ?",
            expected = "1",
            explanation = "Deux moitiés forment une unité."),
        Exercise(
            topic = "pourcentages",
            domain = "Mathématiques",
            prompt = "Combien représentent 10 % de 200 ?",
            expected = "20",
            explanation = "200 × 10/100 = 20."),
        Exercise(
            topic = "pourcentages",
            domain = "Mathématiques",
            prompt = "Combien représentent 25 % de 80 ?",
            expected = "20",
            explanation = "25 % est le quart : 80 ÷ 4 = 20."),
        Exercise(
            topic = "équations",
            domain = "Mathématiques",
            prompt = "Résous x + 5 = 12.",
            expected = "7",
            explanation = "On soustrait 5 aux deux membres."),
        Exercise(
            topic = "équations",
            domain = "Mathématiques",
            prompt = "Résous 3x = 21.",
            expected = "7",
            explanation = "On divise les deux membres par 3."),
        Exercise(
            topic = "calcul",
            domain = "Mathématiques",
            prompt = "Combien font 8 × 7 ?",
            expected = "56",
            explanation = "Huit fois sept font cinquante-six."),
        Exercise(
            topic = "calcul",
            domain = "Mathématiques",
            prompt = "Combien font 125 + 75 ?",
            expected = "200",
            explanation = "125 + 75 = 200."),
        Exercise(
            topic = "calcul",
            domain = "Mathématiques",
            prompt = "Combien font 144 ÷ 12 ?",
            expected = "12",
            explanation = "12 × 12 = 144."),
        Exercise(
            topic = "physique",
            domain = "Physique",
            prompt = "Quelle est l'unité SI de la force ?",
            expected = "newton",
            explanation = "La force se mesure en newtons, symbole N."),
        Exercise(
            topic = "électricité",
            domain = "Physique",
            prompt = "Quelle relation relie U, R et I pour un conducteur ohmique ?",
            expected = "U = R × I",
            explanation = "C'est la loi d'Ohm."),
        Exercise(
            topic = "électricité",
            domain = "Physique",
            prompt = "Quel instrument mesure l'intensité ?",
            expected = "ampèremètre",
            explanation = "L'ampèremètre se branche en série dans un circuit simple."),
        Exercise(
            topic = "électricité",
            domain = "Physique",
            prompt = "Quel instrument mesure une tension ?",
            expected = "voltmètre",
            explanation = "Le voltmètre se branche en dérivation."),
        Exercise(
            topic = "puissance",
            domain = "Physique",
            prompt = "Quelle est l'unité SI de puissance ?",
            expected = "watt",
            explanation = "Le watt correspond à un joule par seconde."),
        Exercise(
            topic = "chimie",
            domain = "Chimie",
            prompt = "Quel est le symbole de l'oxygène ?",
            expected = "O",
            explanation = "Le symbole chimique de l'oxygène est O."),
        Exercise(
            topic = "chimie",
            domain = "Chimie",
            prompt = "Combien d'atomes d'hydrogène contient H2O ?",
            expected = "2",
            explanation = "Le chiffre 2 après H indique deux atomes."),
        Exercise(
            topic = "pH",
            domain = "Chimie",
            prompt = "Une solution de pH 3 est-elle acide, neutre ou basique ?",
            expected = "acide",
            explanation = "Un pH inférieur à 7 est acide dans les conditions usuelles."),
        Exercise(
            topic = "photosynthèse",
            domain = "SVT",
            prompt = "Quel gaz les plantes absorbent-elles pour la photosynthèse ?",
            expected = "dioxyde de carbone",
            explanation = "La plante utilise le dioxyde de carbone et l'eau grâce à la lumière."),
        Exercise(
            topic = "corps humain",
            domain = "SVT",
            prompt = "Quel organe propulse le sang ?",
            expected = "cœur",
            explanation = "Le cœur pompe le sang dans les vaisseaux."),
        Exercise(
            topic = "cellule",
            domain = "SVT",
            prompt = "Comment appelle-t-on l'unité de base du vivant ?",
            expected = "cellule",
            explanation = "La cellule est l'unité structurale et fonctionnelle du vivant."),
        Exercise(
            topic = "respiration",
            domain = "SVT",
            prompt = "Quel système permet les échanges gazeux avec l'air ?",
            expected = "système respiratoire",
            explanation = "Les poumons participent aux échanges gazeux."),
        Exercise(
            topic = "grammaire",
            domain = "Français",
            prompt = "Dans « Le petit garçon court », quel est le verbe ?",
            expected = "court",
            explanation = "Le verbe exprime l'action du sujet."),
        Exercise(
            topic = "grammaire",
            domain = "Français",
            prompt = "Dans « une grande maison », quel mot est l'adjectif ?",
            expected = "grande",
            explanation = "L'adjectif précise le nom maison."),
        Exercise(
            topic = "orthographe",
            domain = "Français",
            prompt = "Quel est le pluriel de cheval ?",
            expected = "chevaux",
            explanation = "Le pluriel de cheval est chevaux."),
        Exercise(
            topic = "grammaire",
            domain = "Français",
            prompt = "Dans « Awa mange une mangue », quel groupe est COD ?",
            expected = "une mangue",
            explanation = "On demande : Awa mange quoi ?"),
        Exercise(
            topic = "géographie",
            domain = "Géographie",
            prompt = "Quelle ligne sépare la Terre en hémisphère Nord et Sud ?",
            expected = "équateur",
            explanation = "L'équateur correspond à la latitude zéro."),
        Exercise(
            topic = "météo",
            domain = "Géographie",
            prompt = "Quel instrument mesure la température ?",
            expected = "thermomètre",
            explanation = "Le thermomètre mesure la température."),
        Exercise(
            topic = "environnement",
            domain = "Géographie",
            prompt = "Comment appelle-t-on l'usure et le déplacement des matériaux du sol ?",
            expected = "érosion",
            explanation = "L'eau et le vent peuvent provoquer l'érosion."),
        Exercise(
            topic = "institutions",
            domain = "Éducation civique",
            prompt = "Quel document fixe les règles fondamentales d'un État ?",
            expected = "constitution",
            explanation = "La constitution organise les pouvoirs publics."),
        Exercise(
            topic = "informatique",
            domain = "Informatique",
            prompt = "Que signifie CPU ?",
            expected = "unité centrale de traitement",
            explanation = "CPU signifie Central Processing Unit, le processeur."),
        Exercise(
            topic = "système",
            domain = "Informatique",
            prompt = "Quel est le rôle d'un système d'exploitation ?",
            expected = "gérer les ressources de l'appareil",
            explanation = "Il gère matériel, fichiers, mémoire et applications."),
        Exercise(
            topic = "programmation",
            domain = "Informatique",
            prompt = "Que représente une boucle en programmation ?",
            expected = "répétition d'instructions",
            explanation = "Une boucle répète un bloc selon une condition."),
        Exercise(
            topic = "économie",
            domain = "Économie",
            prompt = "Comment appelle-t-on la hausse générale et durable des prix ?",
            expected = "inflation",
            explanation = "L'inflation mesure la hausse générale du niveau des prix."),
        Exercise(
            topic = "économie",
            domain = "Économie",
            prompt = "Comment appelle-t-on la part du revenu non dépensée immédiatement ?",
            expected = "épargne",
            explanation = "L'épargne peut financer un projet ou un imprévu."),
        Exercise(
            topic = "méthode",
            domain = "Méthodologie",
            prompt = "Quelle est la première étape pour résoudre un problème ?",
            expected = "comprendre l'énoncé",
            explanation = "Il faut identifier les données et la question."),
        Exercise(
            topic = "méthode",
            domain = "Méthodologie",
            prompt = "Après un calcul, que faut-il faire ?",
            expected = "vérifier le résultat",
            explanation = "On contrôle la cohérence ou on remplace l'inconnue."),
        Exercise(
            topic = "méthode",
            domain = "Méthodologie",
            prompt = "Pourquoi écrire les unités en physique ?",
            expected = "préciser la grandeur mesurée",
            explanation = "Les unités permettent d'interpréter et contrôler le résultat.")
    )

    private var session: Session? = null
    private var previous: Set<Int> = emptySet()
    private var score = 0
    private var answered = 0

    fun exerciseCount(): Int = bank.size
    fun availableDomains(): List<String> = bank.map { it.domain }.distinct().sorted()
    @Synchronized fun currentScore(): Pair<Int, Int> = score to answered

    @Synchronized fun reset(context: Context? = null) {
        if (context != null) OfflineTutorProgressStore.clear(context)
        session = null
        previous = emptySet()
        score = 0
        answered = 0
    }

    private fun choose(topic: String?): Exercise {
        val q = norm(topic.orEmpty())
        val matching = bank.indices.filter { index ->
            val item = bank[index]
            q.isBlank() || norm(item.topic).contains(q) || q.contains(norm(item.topic)) || norm(item.domain).contains(q)
        }
        val candidates = matching.ifEmpty { bank.indices.toList() }
        val fresh = candidates.filterNot { it in previous }
        val pool = fresh.ifEmpty { candidates }
        val index = pool[Random.nextInt(pool.size)]
        previous = (previous + index).toList().takeLast(10).toSet()
        return bank[index]
    }

    @Synchronized fun start(topic: String? = null): String {
        val item = choose(topic)
        session = Session(item)
        return "Exercice — " + item.domain + " / " + item.topic + "\\n\\n" + item.prompt + "\\n\\nRéponds directement. Dis « indice » si tu bloques."
    }

    @Synchronized fun respond(raw: String, context: Context? = null): String? {
        if (context != null) OfflineTutorProgressStore.load(context).let { score = it.correct; answered = it.answered }
        val q = norm(raw)
        if (q.isBlank()) return null
        if (q in listOf("reinitialise mes resultats", "efface mes resultats", "recommence mon score")) {
            if (context == null) return "Acces au stockage indisponible."
            OfflineTutorProgressStore.clear(context)
            score = 0
            answered = 0
            return "Tes resultats et ton historique de progression ont ete reinitialises."
        }
        if (q.contains("mon score") || q == "score" || q.contains("mes resultats")) {
            val stats = context?.let { OfflineTutorProgressStore.load(it) }
            return "Ton score est de " + score + " bonne(s) réponse(s) sur " + answered + " question(s)." +
                (stats?.let { " Meilleure série : " + it.bestStreak + ". Série actuelle : " + it.currentStreak + "." } ?: "")
        }
        if (q.contains("arrete l exercice") || q.contains("stop exercice") || q.contains("termine le quiz")) {
            session = null
            return "Exercice arrêté. Score : " + score + "/" + answered
        }
        if (q.contains("par matiere") || q.contains("par theme") || q.contains("mes points faibles")) {
            val stats = context?.let { OfflineTutorProgressStore.topicSummary(it) }
                ?: return "Acces aux statistiques indisponible."
            return if (stats.isEmpty()) "Aucun resultat pour analyser tes matieres."
            else "Resultats par theme, du plus difficile au mieux reussi :\\n" + stats.joinToString("\\n")
        }
        if (q.contains("historique") || q.contains("mes progres") || q.contains("ma progression")) {
            val stats = context?.let { OfflineTutorProgressStore.load(it) }
                ?: return "Historique detaille indisponible sans acces a la memoire locale."
            return if (stats.history.isEmpty()) "Aucun resultat enregistre pour le moment."
            else "Tes derniers resultats :\\n" + stats.history.take(10).joinToString("\\n") +
                "\\n\\nScore general : " + stats.correct + "/" + stats.answered +
                ". Meilleure serie : " + stats.bestStreak + "."
        }
        if (q == "indice" || q.contains("donne un indice")) {
            val current = session ?: return "Aucun exercice en cours. Demande-moi un exercice."
            session = current.copy(hintShown = true)
            return hint(current.exercise)
        }
        if (q.contains("corrige") || q == "la correction") {
            val current = session ?: return "Aucune correction en attente."
            session = null
            if (context != null) {
                OfflineTutorProgressStore.record(context, current.exercise.topic, false).let { score = it.correct; answered = it.answered }
            } else answered++
            return correction(current.exercise)
        }
        if (q.contains("entraine moi sur mes points faibles") || q.contains("exercice recommande") || q.contains("exercice adapte")) {
            val weak = context?.let { OfflineTutorProgressStore.weakestTopic(it) }
            return if (weak == null) start() else start(weak)
        }
        if (q.contains("un autre exercice") || q.contains("question suivante")) return start(session?.exercise?.topic)
        if (q.contains("interroge moi") || q.contains("fais moi un exercice") || q.contains("donne moi un exercice") || q.contains("commence un quiz") || q.startsWith("exercice de ") || q.startsWith("exercice en ")) {
            val alias = when {
                q.contains("math") || q.contains("calcul") || q.contains("fraction") -> "Mathématiques"
                q.contains("svt") || q.contains("biologie") || q.contains("vivant") -> "SVT"
                q.contains("physique") || q.contains("electricite") -> "Physique"
                q.contains("chimie") || q.contains("atome") -> "Chimie"
                q.contains("francais") || q.contains("grammaire") || q.contains("orthographe") -> "Français"
                q.contains("geo") || q.contains("climat") -> "Géographie"
                q.contains("informatique") || q.contains("programmation") || q.contains("ordinateur") -> "Informatique"
                q.contains("economie") -> "Économie"
                else -> null
            }
            val topic = alias ?: bank.firstOrNull { q.contains(norm(it.topic)) || q.contains(norm(it.domain)) }?.topic
            return start(topic)
        }
        val current = session ?: return null
        if (!looksLikeAnswer(q)) return null
        return check(current.exercise, raw, context)
    }

    private fun looksLikeAnswer(q: String): Boolean {
        if (q.length > 100) return false
        if (q.matches(Regex("[-+]?\\d+(?:[.,/]\\d+)?"))) return true
        if (q.startsWith("la reponse est") || q.startsWith("je pense que") || q.startsWith("c est")) return true
        return q.split(" ").size <= 7 && q.length >= 2
    }

    private fun check(item: Exercise, raw: String, context: Context?): String {
        val actual = norm(raw).removePrefix("la reponse est ").trim()
        val expected = norm(item.expected)
        val a = actual.replace(",", ".").toDoubleOrNull()
        val b = expected.replace(",", ".").toDoubleOrNull()
        val correct = actual == expected || (a != null && b != null && kotlin.math.abs(a - b) < 1e-9) ||
            (expected == "coeur" && actual == "cœur")
        if (context != null) {
            OfflineTutorProgressStore.record(context, item.topic, correct).let { score = it.correct; answered = it.answered }
        } else {
            answered++
            if (correct) score++
        }
        session = null
        val opening = if (correct) "Bravo, c’est correct !" else "Pas tout à fait. La réponse attendue est : " + item.expected + "."
        return opening + "\\n\\n" + item.explanation + "\\n\\nScore : " + score + "/" + answered + ". Demande un autre exercice pour continuer."
    }

    private fun hint(item: Exercise): String {
        val clue = when {
            item.expected.contains("/") -> "Regarde le nombre de parts prises et le nombre total de parts."
            item.expected.matches(Regex("\\d+")) -> "Reprends les données et effectue l’opération étape par étape."
            item.expected.contains("=") -> "Rappelle-toi la formule qui relie les grandeurs."
            else -> "Repère le mot-clé de la question et rappelle-toi la définition du cours."
        }
        return "Indice : " + clue + " Tu peux réessayer ou demander la correction."
    }

    private fun correction(item: Exercise): String =
        "Réponse attendue : " + item.expected + "\\n\\nExplication : " + item.explanation

    fun help(): String = "Je propose " + bank.size + " exercices hors ligne : " + availableDomains().joinToString(", ") + ". Essaie : « Interroge-moi en physique » ou « Exercice de fractions »."

    fun countFor(topic: String): Int {
        val q = norm(topic)
        return bank.count { norm(it.topic).contains(q) || norm(it.domain).contains(q) }
    }
}
