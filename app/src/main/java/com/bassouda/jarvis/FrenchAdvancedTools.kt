package com.bassouda.jarvis

import java.text.Normalizer
import java.util.Locale

/**
 * Dernière couche d'amélioration linguistique de l'étape 5.
 * Analyse locale et déterministe : elle extrait les éléments d'un énoncé,
 * repère les structures de phrase et apporte un vocabulaire complémentaire.
 * Elle ne remplace pas un analyseur grammatical complet ni un modèle génératif.
 */
object FrenchAdvancedTools {
    data class ExerciseFrame(
        val instructions: List<String>,
        val givens: List<String>,
        val unknowns: List<String>,
        val quantities: List<String>,
        val units: List<String>,
        val clauses: List<String>,
        val hasQuestion: Boolean
    )

    private fun norm(s: String): String =
        Normalizer.normalize(s.lowercase(Locale.ROOT), Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
            .replace('’', '\'')
            .replace(Regex("[^a-z0-9,.;:?/°%+\\- =]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

    private val instructionPatterns = linkedMapOf(
        "calculer" to Regex("\\b(calculer|calcule|calculez|calcul|evaluer|evalue|estimer)\\b"),
        "résoudre" to Regex("\\b(resoudre|resous|resolvez|solutionner)\\b"),
        "déterminer" to Regex("\\b(determiner|determine|determinez|trouver|rechercher)\\b"),
        "démontrer" to Regex("\\b(demontrer|demontre|demontrez|prouver|etablir)\\b"),
        "justifier" to Regex("\\b(justifier|justifie|justifiez|argumenter)\\b"),
        "expliquer" to Regex("\\b(expliquer|explique|expliquez|preciser pourquoi)\\b"),
        "représenter" to Regex("\\b(representer|represente|dessiner|schematiser)\\b"),
        "tracer" to Regex("\\b(tracer|trace|tracez|construire la courbe)\\b"),
        "comparer" to Regex("\\b(comparer|compare|comparez|distinguer)\\b"),
        "interpréter" to Regex("\\b(interpreter|interprete|interpretez)\\b"),
        "conclure" to Regex("\\b(conclure|conclus|concluez|en deduire)\\b"),
        "convertir" to Regex("\\b(convertir|convertis|convertissez|changer d unite)\\b"),
        "factoriser" to Regex("\\b(factoriser|factorise|factorisez)\\b"),
        "développer" to Regex("\\b(developper|developpe|developpez)\\b"),
        "simplifier" to Regex("\\b(simplifier|simplifie|simplifiez|reduire)\\b"),
        "classer" to Regex("\\b(classer|classe|classez|ordonner)\\b"),
        "compléter" to Regex("\\b(completer|complete|completez|remplir)\\b"),
        "identifier" to Regex("\\b(identifier|identifie|identifiez|reperer)\\b"),
        "décrire" to Regex("\\b(decrire|decris|decrivez|caracteriser)\\b"),
        "citer" to Regex("\\b(citer|cite|citez|enumerer)\\b"),
        "calculer une moyenne" to Regex("\\b(moyenne|valeur moyenne)\\b")
    )

    private val unitPattern = Regex(
        "\\b(?:km/?h|m/s|m\\^?2|m\\^?3|kg|g|mg|t|s|min|h|A|V|ohm|N|J|W|Pa|bar|mol|mol/L|g/L|L|mL|K|°C|Hz|C)\\b",
        RegexOption.IGNORE_CASE
    )
    private val quantityPattern = Regex(
        "(?<![a-z])[-+]?(?:\\d+(?:[.,]\\d+)?|[.,]\\d+)(?:\\s*[×x*]\\s*10\\s*\\^?\\s*[-+]?\\d+)?\\s*(?:km/?h|m/s|m\\^?2|m\\^?3|kg|g|mg|s|min|h|A|V|ohm|N|J|W|Pa|bar|mol|mol/L|g/L|L|mL|K|°C|Hz|C|%)?",
        RegexOption.IGNORE_CASE
    )

    private val unknownPatterns = listOf(
        Regex("\\b(?:on cherche|il faut trouver|determiner|calculer|quelle est|quel est|quelle valeur|combien vaut)\\s+([^,.;?]{2,70})"),
        Regex("\\b(?:exprimer|isoler)\\s+([a-z])\\s+(?:en fonction de|par rapport a)\\s+([a-z])")
    )
    private val givenPatterns = listOf(
        Regex("\\b(?:on donne|sachant que|on sait que|soit|on considere|on dispose de|les donnees sont)\\s+([^.;?]+)"),
        Regex("\\b(?:avec|pour)\\s+([a-z]\\s*=\\s*[-+]?\\d[^,.;]*)")
    )

    fun analyzeExercise(raw: String): ExerciseFrame {
        val n = norm(raw)
        val instructions = instructionPatterns.filterValues { it.containsMatchIn(n) }.keys.toList()
        val givens = givenPatterns.flatMap { pattern ->
            pattern.findAll(n).map { it.groupValues.drop(1).filter(String::isNotBlank).joinToString(" ; ") }.toList()
        }.distinct()
        val unknowns = unknownPatterns.flatMap { pattern ->
            pattern.findAll(n).map { match -> match.groupValues.drop(1).joinToString(" en fonction de ").trim() }.toList()
        }.distinct()
        val quantities = quantityPattern.findAll(n).map { it.value.trim() }.filter(String::isNotBlank).distinct().toList()
        val units = unitPattern.findAll(n).map { it.value }.distinct().toList()
        val clauses = raw.split(Regex("[.!?;]+|\\b(?:puis|ensuite|alors que|tandis que)\\b", RegexOption.IGNORE_CASE))
            .map { it.trim() }.filter { it.length > 2 }
        return ExerciseFrame(instructions, givens, unknowns, quantities, units, clauses, raw.contains("?"))
    }

    fun exerciseSummary(raw: String): String {
        val f = analyzeExercise(raw)
        val out = mutableListOf<String>()
        out += "Analyse de l'énoncé :"
        out += "• Consignes reconnues : " + (f.instructions.joinToString(", ").ifBlank { "aucune consigne explicite reconnue" })
        out += "• Données repérées : " + (f.givens.joinToString(" ; ").ifBlank { "à préciser ou à relire dans l'énoncé" })
        out += "• Valeurs numériques : " + (f.quantities.joinToString(", ").ifBlank { "aucune valeur numérique reconnue" })
        out += "• Unités : " + (f.units.joinToString(", ").ifBlank { "aucune unité reconnue" })
        out += "• Ce qu'il faut trouver : " + (f.unknowns.joinToString(" ; ").ifBlank { "la question finale doit être identifiée" })
        out += "• Nombre de parties repérées : ${f.clauses.size}"
        out += "Méthode : distinguer les données, l'inconnue, la formule ou la règle utile, les étapes du raisonnement et la vérification finale."
        return out.joinToString("\\n")
    }

    data class SentenceAnalysis(
        val words: Int,
        val sentences: Int,
        val clauses: Int,
        val sentenceType: String,
        val polarity: String,
        val connectors: List<String>,
        val repeatedWords: List<String>,
        val beginsWithCapital: Boolean,
        val endsWithPunctuation: Boolean
    )

    private val connectorGroups = linkedMapOf(
        "cause" to listOf("parce que", "puisque", "car", "en raison de", "grâce à"),
        "conséquence" to listOf("donc", "ainsi", "par conséquent", "c'est pourquoi"),
        "opposition" to listOf("mais", "cependant", "pourtant", "néanmoins", "toutefois"),
        "addition" to listOf("de plus", "en outre", "également", "par ailleurs"),
        "condition" to listOf("si", "à condition que", "dans le cas où"),
        "but" to listOf("afin de", "pour que", "dans le but de"),
        "concession" to listOf("bien que", "quoique", "même si", "malgré")
    )

    fun analyzeSentence(raw: String): SentenceAnalysis {
        val n = norm(raw)
        val words = Regex("[a-z]+(?:'[a-z]+)?").findAll(n).map { it.value }.toList()
        val counts = words.groupingBy { it }.eachCount()
        val repeated = counts.filter { (word, count) -> count > 1 && word.length > 3 &&
            word !in setOf("dans", "pour", "avec", "être", "avoir", "elle", "elles", "nous", "vous") }
            .entries.sortedByDescending { it.value }.take(5).map { it.key }
        val type = when {
            raw.trim().endsWith("?") -> "interrogative"
            raw.trim().endsWith("!") -> "exclamative"
            Regex("^(?:[a-z]+\\s+)?(?:ne|n')?\\s*(?:va|viens|prends|faites|donnez|regardez|écoutez)\\b", RegexOption.IGNORE_CASE).containsMatchIn(raw.trim()) -> "injonctive probable"
            else -> "déclarative probable"
        }
        val polarity = if (Regex("\\b(ne|n|pas|plus|jamais|rien|personne|aucun)\\b").containsMatchIn(n)) "négative probable" else "affirmative probable"
        val connectors = connectorGroups.filterValues { values ->
            values.any { Regex("(^| )" + Regex.escape(norm(it)) + "( |$)").containsMatchIn(n) }
        }.keys.toList()
        val sentenceCount = raw.split(Regex("[.!?]+")).count { it.isNotBlank() }
        val clauseCount = raw.split(Regex("[,;:]+|\\b(?:mais|car|donc|puisque|parce que|lorsque|quand|si|bien que)\\b", RegexOption.IGNORE_CASE))
            .count { it.isNotBlank() }
        return SentenceAnalysis(
            words.size, sentenceCount, clauseCount, type, polarity, connectors, repeated,
            raw.trim().firstOrNull()?.isUpperCase() == true,
            raw.trim().lastOrNull()?.let { it in setOf('.', '?', '!', ';', ':') } == true
        )
    }

    fun sentenceFeedback(raw: String): String {
        val a = analyzeSentence(raw)
        val lines = mutableListOf<String>()
        lines += "Repérage linguistique (automatique, indicatif) :"
        lines += "• Nombre de mots : ${a.words}"
        lines += "• Nombre de phrases : ${a.sentences}"
        lines += "• Type probable : ${a.sentenceType}"
        lines += "• Forme : ${a.polarity}"
        lines += "• Connecteurs repérés : ${a.connectors.joinToString(", ").ifBlank { "aucun" }}"
        lines += "• Répétitions possibles : ${a.repeatedWords.joinToString(", ").ifBlank { "aucune répétition notable" }}"
        lines += "• Majuscule initiale : ${if (a.beginsWithCapital) "oui" else "à vérifier"}"
        lines += "• Ponctuation finale : ${if (a.endsWithPunctuation) "présente" else "à ajouter"}"
        lines += "Attention : cette analyse automatique ne remplace pas une correction grammaticale complète."
        return lines.joinToString("\\n")
    }

    private val extraDefinitions = linkedMapOf(
        "méthode" to "Une méthode est une démarche organisée qui permet d'atteindre un objectif.",
        "raisonnement" to "Un raisonnement est un enchaînement logique d'idées, de propriétés ou de calculs qui conduit à une conclusion.",
        "propriété" to "Une propriété est une relation ou une règle admise ou démontrée dans un domaine donné.",
        "théorème" to "Un théorème est une proposition mathématique démontrée à partir de définitions, d'axiomes et de résultats antérieurs.",
        "axiome" to "Un axiome est un énoncé de départ accepté sans démonstration dans un système donné.",
        "corollaire" to "Un corollaire est une conséquence directe d'un théorème.",
        "condition nécessaire" to "Une condition nécessaire doit être satisfaite pour que le résultat soit possible.",
        "condition suffisante" to "Une condition suffisante garantit le résultat lorsqu'elle est satisfaite.",
        "ensemble de définition" to "L'ensemble de définition regroupe les valeurs pour lesquelles une expression ou une fonction est définie.",
        "image" to "L'image d'un nombre par une fonction est la valeur obtenue en appliquant cette fonction à ce nombre.",
        "antécédent" to "Un antécédent d'un nombre est une valeur qui a cette image par la fonction.",
        "vecteur" to "Un vecteur est un objet mathématique caractérisé par une direction, un sens et une norme.",
        "dérivée" to "La dérivée mesure le taux de variation instantané d'une fonction lorsque les conditions de dérivabilité sont réunies.",
        "intégrale" to "Une intégrale permet notamment de calculer une accumulation ou une aire algébrique sous certaines conditions.",
        "probabilité" to "Une probabilité mesure la possibilité qu'un événement se produise, entre zéro et un.",
        "statistique" to "La statistique recueille, organise, résume et analyse des données.",
        "force" to "Une force est une action mécanique pouvant modifier le mouvement ou déformer un objet.",
        "masse" to "La masse caractérise l'inertie d'un corps et s'exprime dans le système international en kilogrammes.",
        "poids" to "Le poids est la force gravitationnelle exercée sur un corps près d'un astre.",
        "accélération" to "L'accélération décrit la variation du vecteur vitesse au cours du temps.",
        "énergie" to "L'énergie est une grandeur qui caractérise la capacité d'un système à produire une transformation.",
        "puissance" to "La puissance est l'énergie transférée ou le travail effectué par unité de temps.",
        "tension électrique" to "La tension électrique est une différence de potentiel entre deux points d'un circuit.",
        "intensité électrique" to "L'intensité du courant mesure le débit de charges électriques traversant une section par unité de temps.",
        "résistance électrique" to "La résistance caractérise l'opposition d'un dipôle au passage du courant électrique.",
        "pression" to "La pression est la force pressante exercée par unité de surface.",
        "vitesse" to "La vitesse décrit l'évolution de la position d'un objet au cours du temps.",
        "atome" to "Un atome est constitué d'un noyau et d'électrons ; il constitue une unité de base d'un élément chimique.",
        "molécule" to "Une molécule est un assemblage électriquement neutre d'atomes liés entre eux.",
        "ion" to "Un ion est un atome ou un groupe d'atomes qui porte une charge électrique.",
        "mole" to "La mole est l'unité de quantité de matière du système international.",
        "concentration molaire" to "La concentration molaire est la quantité de matière de soluté par volume de solution.",
        "solution" to "Une solution est un mélange homogène constitué d'un solvant et d'un ou plusieurs solutés.",
        "réaction chimique" to "Une réaction chimique transforme des réactifs en produits par réorganisation des atomes.",
        "oxydation" to "L'oxydation correspond à une perte d'électrons dans le modèle des transferts électroniques.",
        "réduction" to "La réduction correspond à un gain d'électrons dans le modèle des transferts électroniques.",
        "cellule" to "La cellule est l'unité structurale et fonctionnelle de base des êtres vivants.",
        "membrane plasmique" to "La membrane plasmique délimite la cellule et contrôle les échanges avec son environnement.",
        "cytoplasme" to "Le cytoplasme est le contenu cellulaire situé entre la membrane et le noyau chez les cellules qui en possèdent un.",
        "mitochondrie" to "La mitochondrie participe notamment à la respiration cellulaire et à la production d'ATP.",
        "chloroplaste" to "Le chloroplaste est un organite des cellules végétales où se déroule la photosynthèse.",
        "photosynthèse" to "La photosynthèse utilise l'énergie lumineuse pour fabriquer de la matière organique à partir notamment de dioxyde de carbone et d'eau.",
        "respiration cellulaire" to "La respiration cellulaire libère de l'énergie utilisable à partir de molécules organiques, généralement en présence de dioxygène.",
        "adn" to "L'ADN est une molécule qui porte l'information génétique chez les organismes cellulaires.",
        "arn" to "L'ARN est une molécule impliquée dans l'expression et la régulation de l'information génétique.",
        "écosystème" to "Un écosystème associe un milieu, les êtres vivants qui l'occupent et leurs interactions.",
        "biodiversité" to "La biodiversité désigne la diversité des êtres vivants, de leurs gènes et des écosystèmes.",
        "argumentation" to "L'argumentation consiste à défendre une idée par des raisons, des explications et des exemples.",
        "concession" to "La concession reconnaît un élément contraire tout en maintenant l'idée défendue.",
        "registre de langue" to "Le registre de langue correspond au niveau de langue employé selon la situation de communication.",
        "figure de style" to "Une figure de style est un procédé d'expression qui produit un effet particulier sur le lecteur.",
        "champ sémantique" to "Le champ sémantique regroupe les différents sens possibles d'un mot.",
        "discours narratif" to "Le discours narratif rapporte une suite d'événements réels ou imaginaires.",
        "discours descriptif" to "Le discours descriptif présente les caractéristiques d'un être, d'un lieu, d'un objet ou d'une situation."
    )

    private val aliases = mapOf(
        "vitesse" to listOf("rapidité", "allure"),
        "poids" to listOf("force de pesanteur", "force gravitationnelle locale"),
        "masse" to listOf("quantité de matière (usage courant)", "inertie"),
        "tension électrique" to listOf("différence de potentiel", "voltage"),
        "intensité électrique" to listOf("courant électrique", "ampérage"),
        "concentration molaire" to listOf("molarité", "concentration en mol par litre"),
        "cellule" to listOf("unité du vivant", "unité structurale du vivant"),
        "adn" to listOf("acide désoxyribonucléique"),
        "arn" to listOf("acide ribonucléique"),
        "raisonnement" to listOf("démarche logique", "enchaînement logique"),
        "théorème" to listOf("résultat démontré", "proposition démontrée")
    )

    fun concepts(raw: String): Set<String> {
        val n = norm(raw)
        return extraDefinitions.keys.filterTo(linkedSetOf()) { key ->
            Regex("(^| )" + Regex.escape(norm(key)) + "( |$)").containsMatchIn(n) ||
                (aliases[key] ?: emptyList()).any { Regex("(^| )" + Regex.escape(norm(it)) + "( |$)").containsMatchIn(n) }
        }
    }

    fun explain(raw: String): String? {
        val n = norm(raw).trim()
        val key = extraDefinitions.keys.firstOrNull { norm(it) == n }
            ?: extraDefinitions.keys.firstOrNull { Regex("(^| )" + Regex.escape(norm(it)) + "( |$)").containsMatchIn(n) }
            ?: aliases.entries.firstOrNull { (_, values) -> values.any { norm(it) == n } }?.key
            ?: return null
        val synonyms = aliases[key].orEmpty()
        return "« $key » : ${extraDefinitions.getValue(key)}" +
            if (synonyms.isNotEmpty()) "\\nExpressions proches : ${synonyms.joinToString(", ")}." else ""
    }

    fun solve(raw: String): String? {
        val n = norm(raw)
        if (n.isBlank()) return null
        if (Regex("\\b(analyse|analyser|comprendre|decomposer)\\b").containsMatchIn(n) &&
            Regex("\\b(enonce|exercice|consigne|probleme)\\b").containsMatchIn(n)) {
            return exerciseSummary(raw)
        }
        if (Regex("\\b(donnees et inconnues|reperer les donnees|identifier les donnees|que cherche t on|qu est ce qu on cherche)\\b").containsMatchIn(n)) {
            val f = analyzeExercise(raw)
            return "Données reconnues : ${f.givens.joinToString(" ; ").ifBlank { "aucune donnée explicitement repérée" }}. " +
                "Valeurs : ${f.quantities.joinToString(", ").ifBlank { "aucune" }}. " +
                "Inconnues possibles : ${f.unknowns.joinToString(" ; ").ifBlank { "formule la question recherchée plus précisément" }}."
        }
        if (Regex("\\b(connecteur de concession|concession)\\b").containsMatchIn(n)) {
            return "La concession reconnaît une objection avant de défendre son idée : bien que, quoique, même si, certes… mais, malgré, en dépit de."
        }
        if (Regex("\\b(connecteurs d opposition|opposition)\\b").containsMatchIn(n)) {
            return "Pour marquer l'opposition : mais, cependant, pourtant, néanmoins, toutefois, en revanche, au contraire, tandis que, alors que."
        }
        if (Regex("\\b(connecteurs de cause|cause)\\b").containsMatchIn(n)) {
            return "Pour exprimer la cause : parce que, puisque, car, étant donné que, en raison de, à cause de, grâce à."
        }
        if (Regex("\\b(connecteurs de consequence|consequence)\\b").containsMatchIn(n)) {
            return "Pour exprimer la conséquence : donc, ainsi, par conséquent, c'est pourquoi, dès lors, si bien que."
        }
        if (Regex("\\b(connecteurs de but|but)\\b").containsMatchIn(n)) {
            return "Pour exprimer le but : pour, afin de, afin que, dans le but de, de manière à, de peur que."
        }
        if (Regex("\\b(connecteurs d addition|addition)\\b").containsMatchIn(n)) {
            return "Pour ajouter une idée : et, de plus, en outre, également, par ailleurs, de surcroît."
        }
        if (Regex("\\b(analyse de phrase|analyser une phrase|nature et fonction)\\b").containsMatchIn(n)) {
            return "Pour analyser une phrase : 1) repérer les verbes conjugués ; 2) délimiter les propositions ; 3) trouver le sujet de chaque verbe ; 4) identifier les compléments ; 5) distinguer la nature grammaticale et la fonction des mots. Donne-moi ensuite la phrase pour une analyse ciblée."
        }
        if (Regex("\\b(analyse cette phrase|analyse ma phrase|analyse linguistique|etudie cette phrase)\\b").containsMatchIn(n)) {
            val sample = raw.substringAfter(':', "").trim()
            return if (sample.isNotBlank()) sentenceFeedback(sample)
            else "Envoie la phrase après deux-points pour que je repère sa structure, ses connecteurs, sa ponctuation et ses répétitions."
        }
        if (Regex("\\b(ponctuation|signes de ponctuation)\\b").containsMatchIn(n)) {
            return "Le point termine une phrase déclarative ; le point d'interrogation marque une question ; le point d'exclamation exprime une émotion ou une injonction ; la virgule sépare des éléments ; le deux-points annonce souvent une explication ou une liste ; le point-virgule sépare des propositions liées."
        }
        if (Regex("\\b(accord du participe passe avec avoir)\\b").containsMatchIn(n)) {
            return "Avec l'auxiliaire avoir, le participe passé ne s'accorde généralement pas avec le sujet. Il s'accorde avec le COD si celui-ci est placé avant le verbe : les lettres que j'ai écrites."
        }
        if (Regex("\\b(accord du participe passe avec etre)\\b").containsMatchIn(n)) {
            return "Avec l'auxiliaire être, le participe passé s'accorde généralement en genre et en nombre avec le sujet : elles sont parties."
        }
        if (Regex("\\b(phrase affirmative et negative|negation)\\b").containsMatchIn(n)) {
            return "La négation encadre généralement le verbe avec ne… pas. Il existe aussi ne… plus, ne… jamais, ne… rien, ne… personne, ne… aucun et ne… que (restriction)."
        }
        if (Regex("\\b(types de phrases|formes de phrases)\\b").containsMatchIn(n)) {
            return "Les quatre types sont déclaratif, interrogatif, injonctif (ou impératif) et exclamatif. Les formes peuvent être affirmative ou négative, active ou passive, personnelle ou impersonnelle, emphatique ou neutre."
        }
        if (Regex("\\b(temps composes|passe compose)\\b").containsMatchIn(n)) {
            return "Un temps composé se forme avec un auxiliaire (avoir ou être) conjugué et un participe passé. Au passé composé : présent de l'auxiliaire + participe passé (j'ai fini, elle est partie)."
        }
        if (Regex("\\b(mots invariables)\\b").containsMatchIn(n)) {
            return "Les mots invariables ne changent pas de forme : adverbes (rapidement), prépositions (dans, avec), conjonctions (mais, parce que) et certaines interjections."
        }
        return null
    }
}
