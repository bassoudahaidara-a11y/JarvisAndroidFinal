package com.bassouda.jarvis

import java.text.Normalizer
import java.util.Locale

/**
 * Étape 5 : moteur de compréhension du français, entièrement local.
 * Cette version développe le vocabulaire, les consignes scolaires,
 * les relations logiques, les notions grammaticales et la conjugaison.
 * Elle ne communique pas encore avec les quatre moteurs scientifiques.
 */
object FrenchEngine {
    data class LanguageUnderstanding(
        val normalized: String,
        val tokens: List<String>,
        val instruction: String?,
        val questionType: String?,
        val concepts: Set<String>,
        val logicalRelations: Set<String>,
        val exerciseMarkers: Set<String>
    )

    private fun norm(s: String): String =
        Normalizer.normalize(s.lowercase(Locale.ROOT), Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
            .replace('’', '\'')
            .replace(Regex("[^a-z0-9' -]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

    fun normalize(s: String) = norm(s)

    // Synonymes, variantes orales et formulations scolaires ramenés à une notion.
    private val lexicon = mapOf(
        "calculer" to setOf("calcul", "calcule", "evaluer", "estimer", "quantifier", "trouver la valeur"),
        "resoudre" to setOf("resous", "solutionner", "trouver la solution", "donner les solutions"),
        "demontrer" to setOf("demontre", "prouver", "etablir", "faire la preuve"),
        "justifier" to setOf("justifie", "donner les raisons", "argumenter", "expliquer pourquoi"),
        "expliquer" to setOf("explique", "expliciter", "eclaircir", "faire comprendre", "dire pourquoi"),
        "definir" to setOf("definis", "definition", "que signifie", "signification", "donner le sens"),
        "decrire" to setOf("decris", "description", "presenter", "caracteriser"),
        "comparer" to setOf("compare", "distinguer", "opposer", "mettre en comparaison"),
        "citer" to setOf("cite", "enumerer", "lister", "donner des exemples"),
        "identifier" to setOf("identifie", "reconnaitre", "reperer", "nommer"),
        "completer" to setOf("complete", "remplir", "achever"),
        "classer" to setOf("classe", "ranger", "ordonner", "categoriser"),
        "conclure" to setOf("conclus", "deduire", "tirer une conclusion", "bilan"),
        "tracer" to setOf("trace", "dessiner", "representer graphiquement"),
        "rediger" to setOf("redige", "ecrire", "formuler", "composer", "elaborer un texte"),
        "traduire" to setOf("traduis", "traduction", "transposer"),
        "corriger" to setOf("corrige", "rectifier", "revoir les fautes"),
        "analyser" to setOf("analyse", "etudier", "examiner", "decomposer"),
        "interpreter" to setOf("interprete", "donner une interpretation", "expliquer un resultat"),
        "resumer" to setOf("resume", "faire le resume", "synthese"),
        "cause" to setOf("car", "parce que", "puisque", "etant donne que", "du fait que"),
        "consequence" to setOf("donc", "ainsi", "par consequent", "c'est pourquoi", "de sorte que"),
        "opposition" to setOf("mais", "cependant", "pourtant", "neanmoins", "toutefois", "alors que", "tandis que"),
        "condition" to setOf("si", "a condition que", "pourvu que", "dans le cas ou"),
        "but" to setOf("afin de", "dans le but de", "de maniere a"),
        "addition" to setOf("de plus", "en outre", "egalement", "aussi"),
        "augmentation" to setOf("augmente", "croissance", "hausse", "s'accroit", "grandit"),
        "diminution" to setOf("diminue", "baisse", "reduction", "decroit", "chute"),
        "egalite" to setOf("egal", "identique", "meme valeur", "equivalent", "semblable"),
        "proportion" to setOf("proportionnel", "rapport", "ratio", "pourcentage", "part"),
        "total" to setOf("somme", "total", "ensemble", "au total", "en tout"),
        "difference" to setOf("ecart", "soustraction", "reste"),
        "moyenne" to setOf("moyenne", "valeur moyenne"),
        "maximum" to setOf("maximum", "plus grand", "plus eleve", "maximal"),
        "minimum" to setOf("minimum", "plus petit", "plus faible", "minimal"),
        "nom" to setOf("nom commun", "nom propre", "substantif"),
        "verbe" to setOf("action", "etat", "verbe conjugue"),
        "adjectif" to setOf("adjectif qualificatif", "qualificatif"),
        "adverbe" to setOf("mot invariable qui modifie"),
        "pronom" to setOf("pronom personnel", "pronom relatif", "pronom demonstratif"),
        "determinant" to setOf("article", "possessif", "demonstratif"),
        "sujet" to setOf("sujet grammatical"),
        "complement" to setOf("complement d'objet", "cod", "coi", "complement circonstanciel"),
        "proposition" to setOf("proposition subordonnee", "proposition principale", "subordonnee"),
        "phrase" to setOf("phrase simple", "phrase complexe", "enonce"),
        "conjugaison" to setOf("conjuguer", "conjugue", "temps verbal", "mode verbal"),
        "infinitif" to setOf("verbe a l'infinitif", "forme infinitive"),
        "participe passe" to setOf("participe present"),
        "accord" to setOf("accord du participe", "accord sujet verbe", "accord en genre et en nombre"),
        "genre" to setOf("masculin", "feminin"),
        "nombre grammatical" to setOf("singulier", "pluriel"),
        "indicatif" to setOf("mode indicatif"),
        "subjonctif" to setOf("mode subjonctif"),
        "conditionnel" to setOf("mode conditionnel"),
        "imperatif" to setOf("mode imperatif"),
        "introduction" to setOf("amorce", "entree en matiere"),
        "developpement" to setOf("arguments", "partie centrale"),
        "conclusion" to setOf("bilan", "ouverture"),
        "these" to setOf("idee defendue", "opinion principale"),
        "argument" to setOf("raison", "preuve avancee"),
        "exemple" to setOf("illustration", "cas concret"),
        "connecteur" to setOf("mot de liaison", "connecteur logique", "articulateur"),
        "dialogue" to setOf("conversation", "echange", "replique"),
        "narration" to setOf("recit", "histoire racontee"),
        "description" to setOf("portrait"),
        "probleme" to setOf("exercice", "question", "situation probleme", "cas pratique"),
        "donnee" to setOf("donnees", "information fournie", "valeur connue", "hypothese"),
        "inconnue" to setOf("variable inconnue", "valeur recherchee", "a determiner", "a trouver"),
        "resultat" to setOf("reponse", "solution finale", "valeur obtenue"),
        "unite" to setOf("unites", "unite de mesure", "dimension"),
        "formule" to setOf("relation", "expression mathematique", "equation"),
        "etape" to setOf("demarche", "procedure", "methode", "marche a suivre"),
        "erreur" to setOf("faute", "inexactitude", "incorrect"),
        "exact" to setOf("precis", "correct", "juste", "rigoureux"),
        "approximatif" to setOf("environ", "a peu pres", "approximativement"),
        "determiner" to setOf("determine", "trouver", "rechercher", "identifier la valeur", "quelle est la valeur"),
        "exprimer" to setOf("exprime", "ecrire sous forme", "mettre sous forme", "traduire en expression"),
        "verifier" to setOf("verifie", "controler", "s'assurer que", "confirmer"),
        "mesurer" to setOf("mesure", "prendre la mesure", "quantifier experimentalement"),
        "convertir" to setOf("convertis", "conversion", "transformer en", "changer d'unite"),
        "deduire" to setOf("en deduire", "deduis", "il en resulte", "tirer de ces informations"),
        "indiquer" to setOf("indique", "precise", "mentionner", "faire connaitre"),
        "construire" to setOf("construis", "elaborer", "former", "dresser"),
        "remplacer" to setOf("remplace", "substituer", "substitution", "mettre a la place"),
        "isoler" to setOf("isole", "faire apparaitre seul", "exprimer en fonction de"),
        "developper" to setOf("developpe", "developpement", "distribuer", "ouvrir les parentheses"),
        "factoriser" to setOf("factorise", "mettre en facteurs", "ecriture factorisee"),
        "simplifier" to setOf("simplifie", "reduire", "mettre sous forme simple"),
        "ordonner" to setOf("ordonner", "ranger dans l'ordre", "ordre croissant", "ordre decroissant"),
        "inferieur" to setOf("plus petit que", "en dessous de", "strictement inferieur", "inferieur ou egal"),
        "superieur" to setOf("plus grand que", "au dessus de", "strictement superieur", "superieur ou egal"),
        "egal" to setOf("egal a", "est egal", "vaut", "a la meme valeur"),
        "sachant" to setOf("sachant que", "etant donne que", "on sait que", "on donne"),
        "recherche" to setOf("on cherche", "il faut trouver", "la valeur inconnue", "ce qu'on demande"),
        "hypothese" to setOf("supposons que", "on suppose", "dans l'hypothese ou", "en admettant que"),
        "fonction" to setOf("en fonction de", "depend de", "selon la valeur de", "varie avec"),
        "variation" to setOf("varie", "variation", "evolue", "augmente ou diminue"),
        "unite" to setOf("en metre", "en kilogramme", "en seconde", "unite internationale", "unites du systeme international"),
        "tableau" to setOf("tableau de valeurs", "tableau recapitulatif", "ligne", "colonne"),
        "graphique" to setOf("courbe", "diagramme", "representation graphique", "axe des abscisses", "axe des ordonnees"),
        "texte" to setOf("enonce", "consigne", "passage", "extrait", "paragraphe"),
        "question" to setOf("question posee", "problematique", "ce qu'on demande", "interrogation"),
        "reponse" to setOf("repondre", "reponse attendue", "solution", "resultat final"),
        "exemple" to setOf("par exemple", "notamment", "cas particulier", "illustration"),
        "contraire" to setOf("contrairement", "inverse", "oppose", "a l'inverse"),
        "similaire" to setOf("semblable", "pareil", "de meme nature", "analogue"),
        "necessaire" to setOf("il faut", "obligatoire", "indispensable", "necessite"),
        "possible" to setOf("peut", "eventuellement", "faisable", "susceptible de"),
        "impossible" to setOf("ne peut pas", "irrealiste", "non realisable", "exclu")
    )

    private val instructions = listOf(
        "calculer" to Regex("\\b(calculer|calcule|calcul|evaluer|estimer|quantifier)\\b"),
        "resoudre" to Regex("\\b(resoudre|resous|solutionner)\\b"),
        "demontrer" to Regex("\\b(demontrer|demontre|prouver|etablir)\\b"),
        "justifier" to Regex("\\b(justifier|justifie|argumenter)\\b"),
        "expliquer" to Regex("\\b(expliquer|explique|expliciter|eclaircir)\\b"),
        "definir" to Regex("\\b(definir|definis|definition|signifie)\\b"),
        "comparer" to Regex("\\b(comparer|compare|distinguer|opposer)\\b"),
        "citer" to Regex("\\b(citer|cite|enumerer|lister)\\b"),
        "identifier" to Regex("\\b(identifier|identifie|reconnaitre|reperer|nommer)\\b"),
        "decrire" to Regex("\\b(decrire|decris|description|presenter)\\b"),
        "analyser" to Regex("\\b(analyser|analyse|etudier|examiner)\\b"),
        "interpreter" to Regex("\\b(interpreter|interprete|interpretation)\\b"),
        "tracer" to Regex("\\b(tracer|trace|dessiner)\\b"),
        "rediger" to Regex("\\b(rediger|redige|ecrire|composer)\\b"),
        "resumer" to Regex("\\b(resumer|resume|synthese)\\b"),
        "corriger" to Regex("\\b(corriger|corrige|rectifier)\\b"),
        "conclure" to Regex("\\b(conclure|conclus|conclusion|deduire)\\b"),
        "completer" to Regex("\\b(completer|complete|remplir)\\b"),
        "classer" to Regex("\\b(classer|classe|ranger|ordonner)\\b"),
        "determiner" to Regex("\\b(determiner|determine|trouver|rechercher)\\b"),
        "exprimer" to Regex("\\b(exprimer|exprime|mettre sous forme)\\b"),
        "verifier" to Regex("\\b(verifier|verifie|controler|confirmer)\\b"),
        "mesurer" to Regex("\\b(mesurer|mesure|quantifier)\\b"),
        "convertir" to Regex("\\b(convertir|convertis|conversion|transformer en)\\b"),
        "deduire" to Regex("\\b(deduire|deduis|en deduire)\\b"),
        "indiquer" to Regex("\\b(indiquer|indique|preciser|precise|mentionner)\\b"),
        "construire" to Regex("\\b(construire|construis|elaborer|dresser)\\b"),
        "remplacer" to Regex("\\b(remplacer|remplace|substituer)\\b"),
        "isoler" to Regex("\\b(isoler|isole|exprimer en fonction de)\\b"),
        "developper" to Regex("\\b(developper|developpe)\\b"),
        "factoriser" to Regex("\\b(factoriser|factorise)\\b"),
        "simplifier" to Regex("\\b(simplifier|simplifie|reduire)\\b")
    )

    private val instructionConcepts = setOf(
        "calculer", "resoudre", "demontrer", "justifier", "expliquer", "definir", "decrire",
        "comparer", "citer", "identifier", "completer", "classer", "conclure", "tracer",
        "rediger", "traduire", "corriger", "analyser", "interpreter", "resumer", "determiner",
        "exprimer", "verifier", "mesurer", "convertir", "deduire", "indiquer", "construire",
        "remplacer", "isoler", "developper", "factoriser", "simplifier", "ordonner"
    )

    private val relationPhrases = mapOf(
        "cause" to listOf("parce que", "puisque", "car", "en raison de", "du fait de", "a cause de"),
        "consequence" to listOf("donc", "ainsi", "par consequent", "c'est pourquoi", "il en resulte"),
        "opposition" to listOf("mais", "cependant", "pourtant", "neanmoins", "toutefois", "alors que", "tandis que"),
        "condition" to listOf("si", "a condition que", "dans le cas ou", "pourvu que"),
        "but" to listOf("afin de", "pour", "dans le but de", "de maniere a"),
        "addition" to listOf("de plus", "en outre", "egalement", "aussi", "par ailleurs"),
        "comparaison" to listOf("comme", "de meme que", "contrairement a", "plus que", "moins que", "autant que"),
        "ordre" to listOf("d'abord", "ensuite", "puis", "enfin", "premierement", "deuxiemement")
    )

    private val exercisePhrases = mapOf(
        "donnees" to listOf("on donne", "sachant que", "soit", "on considere", "les informations suivantes", "a partir des donnees"),
        "inconnue" to listOf("on cherche", "determiner", "calculer", "quelle est la valeur", "trouver"),
        "hypothese" to listOf("on suppose", "supposons que", "en admettant que", "hypothese"),
        "unite" to listOf("en metre", "en kilogramme", "en seconde", "unite si", "systeme international"),
        "approximation" to listOf("environ", "a peu pres", "approximativement", "arrondir", "valeur approchee"),
        "graphique" to listOf("sur le graphique", "a partir de la courbe", "lire le graphique", "dans le tableau", "representation graphique"),
        "verification" to listOf("verifier le resultat", "controler", "montrer que", "s'assurer que")
    )

    private fun containsPhrase(text: String, phrase: String): Boolean {
        val p = norm(phrase)
        return p.isNotBlank() && Regex("(^| )" + Regex.escape(p) + "( |$)").containsMatchIn(text)
    }

    /** Analyse réutilisable ultérieurement ; aucun moteur scientifique n'est appelé ici. */
    fun understand(raw: String): LanguageUnderstanding {
        val n = norm(raw)
        val tokens = n.split(Regex("\\s+")).filter(String::isNotBlank)
        val instruction = instructions.firstOrNull { it.second.containsMatchIn(n) }?.first
            ?: lexicon.entries.firstOrNull { (key, variants) ->
                key in instructionConcepts && variants.any { containsPhrase(n, it) }
            }?.key
        val questionType = when {
            Regex("\\b(pourquoi|pour quelle raison|quelle est la cause)\\b").containsMatchIn(n) -> "cause"
            Regex("\\b(comment|de quelle maniere|par quel moyen)\\b").containsMatchIn(n) -> "methode"
            Regex("\\b(qui|quelle personne)\\b").containsMatchIn(n) -> "personne"
            Regex("\\b(ou|dans quel lieu)\\b").containsMatchIn(n) -> "lieu"
            Regex("\\b(quand|a quelle date|a quel moment)\\b").containsMatchIn(n) -> "temps"
            Regex("\\b(combien|quelle quantite|quelle valeur)\\b").containsMatchIn(n) -> "quantite"
            Regex("\\b(quel|quelle|quels|quelles|qu'est ce que|que signifie)\\b").containsMatchIn(n) -> "definition_ou_identification"
            else -> null
        }
        val found = linkedSetOf<String>()
        lexicon.forEach { (key, variants) ->
            val keyFound = Regex("\\b" + Regex.escape(key) + "\\b").containsMatchIn(n)
            if (keyFound || variants.any { n.contains(it) }) found += key
        }
        found += FrenchVocabulary.concepts(n)
        found += FrenchAdvancedTools.concepts(n)
        found += FrenchPragmatics.concepts(raw)
        found += FrenchKnowledge.concepts(raw)
        val relations = relationPhrases.filterValues { phrases -> phrases.any { containsPhrase(n, it) } }.keys
        val markers = exercisePhrases.filterValues { phrases -> phrases.any { containsPhrase(n, it) } }.keys
        return LanguageUnderstanding(n, tokens, instruction, questionType, found, relations, markers)
    }

    /** Extraction structurée des données, consignes et inconnues d'un énoncé. */
    fun analyzeExercise(raw: String): FrenchAdvancedTools.ExerciseFrame =
        FrenchAdvancedTools.analyzeExercise(raw)

    fun canonicalWord(raw: String): String? {
        val w = norm(raw)
        return lexicon.entries.firstOrNull { it.key == w || it.value.contains(w) }?.key
            ?: irregular.entries.firstOrNull { (verb, forms) -> verb == w || forms.contains(w) }?.key
    }

    fun synonyms(raw: String): List<String> {
        val w = norm(raw)
        val entry = lexicon.entries.firstOrNull { it.key == w || it.value.contains(w) } ?: return emptyList()
        return (entry.value + entry.key).filter { it != w }.sorted()
    }

    private val pronouns = listOf("je", "tu", "il/elle/on", "nous", "vous", "ils/elles")
    private val irregular = mapOf(
        "etre" to listOf("suis", "es", "est", "sommes", "etes", "sont"),
        "avoir" to listOf("ai", "as", "a", "avons", "avez", "ont"),
        "aller" to listOf("vais", "vas", "va", "allons", "allez", "vont"),
        "faire" to listOf("fais", "fais", "fait", "faisons", "faites", "font"),
        "dire" to listOf("dis", "dis", "dit", "disons", "dites", "disent"),
        "venir" to listOf("viens", "viens", "vient", "venons", "venez", "viennent"),
        "prendre" to listOf("prends", "prends", "prend", "prenons", "prenez", "prennent"),
        "pouvoir" to listOf("peux", "peux", "peut", "pouvons", "pouvez", "peuvent"),
        "vouloir" to listOf("veux", "veux", "veut", "voulons", "voulez", "veulent"),
        "devoir" to listOf("dois", "dois", "doit", "devons", "devez", "doivent"),
        "savoir" to listOf("sais", "sais", "sait", "savons", "savez", "savent"),
        "voir" to listOf("vois", "vois", "voit", "voyons", "voyez", "voient"),
        "mettre" to listOf("mets", "mets", "met", "mettons", "mettez", "mettent"),
        "partir" to listOf("pars", "pars", "part", "partons", "partez", "partent"),
        "sortir" to listOf("sors", "sors", "sort", "sortons", "sortez", "sortent"),
        "lire" to listOf("lis", "lis", "lit", "lisons", "lisez", "lisent"),
        "ecrire" to listOf("ecris", "ecris", "ecrit", "ecrivons", "ecrivez", "ecrivent"),
        "boire" to listOf("bois", "bois", "boit", "buvons", "buvez", "boivent"),
        "tenir" to listOf("tiens", "tiens", "tient", "tenons", "tenez", "tiennent"),
        "courir" to listOf("cours", "cours", "court", "courons", "courez", "courent"),
        "recevoir" to listOf("reçois", "reçois", "reçoit", "recevons", "recevez", "reçoivent"),
        "ouvrir" to listOf("ouvre", "ouvres", "ouvre", "ouvrons", "ouvrez", "ouvrent"),
        "offrir" to listOf("offre", "offres", "offre", "offrons", "offrez", "offrent"),
        "croire" to listOf("crois", "crois", "croit", "croyons", "croyez", "croient"),
        "vivre" to listOf("vis", "vis", "vit", "vivons", "vivez", "vivent"),
        "suivre" to listOf("suis", "suis", "suit", "suivons", "suivez", "suivent")
    )

    private val futureStems = mapOf(
        "etre" to "ser", "avoir" to "aur", "aller" to "ir", "faire" to "fer",
        "venir" to "viendr", "tenir" to "tiendr", "voir" to "verr", "envoyer" to "enverr",
        "pouvoir" to "pourr", "vouloir" to "voudr", "devoir" to "devr", "savoir" to "saur",
        "recevoir" to "recevr", "courir" to "courr", "mourir" to "mourr"
    )

    private val imperfectStems = mapOf(
        "etre" to "et", "avoir" to "av", "aller" to "all", "faire" to "fais",
        "dire" to "dis", "venir" to "ven", "tenir" to "ten", "prendre" to "pren",
        "pouvoir" to "pouv", "vouloir" to "voul", "devoir" to "dev", "savoir" to "sav",
        "voir" to "voy", "mettre" to "mett", "partir" to "part", "sortir" to "sort",
        "lire" to "lis", "ecrire" to "ecriv", "boire" to "buv", "recevoir" to "recev",
        "ouvrir" to "ouvr", "offrir" to "offr", "courir" to "cour", "croire" to "croy",
        "vivre" to "viv", "suivre" to "suiv"
    )

    private fun present(verbRaw: String): List<String>? {
        val verb = norm(verbRaw)
        irregular[verb]?.let { return it }
        if (!verb.endsWith("er") && !verb.endsWith("ir") && !verb.endsWith("re")) return null
        val stem = verb.dropLast(2)
        return when {
            verb.endsWith("er") -> {
                val nous = when {
                    verb.endsWith("ger") -> stem + "eons"
                    verb.endsWith("cer") -> stem.dropLast(1) + "çons"
                    else -> stem + "ons"
                }
                listOf(stem + "e", stem + "es", stem + "e", nous, stem + "ez", stem + "ent")
            }
            verb.endsWith("ir") -> listOf(stem + "is", stem + "is", stem + "it", stem + "issons", stem + "issez", stem + "issent")
            else -> listOf(stem + "s", stem + "s", stem, stem + "ons", stem + "ez", stem + "ent")
        }
    }

    private fun conjugate(raw: String): String? {
        val n = norm(raw)
        val m = Regex("(?:conjugue|conjuguer|conjugaison de)\\s+(?:le verbe\\s+)?([a-z]+(?:er|ir|re))\\s+(?:au|a)\\s+(present|futur simple|imparfait)").find(n)
            ?: Regex("conjugue\\s+([a-z]+(?:er|ir|re))").find(n)
            ?: return null
        val verb = m.groupValues[1]
        val tense = m.groupValues.getOrNull(2).orEmpty().ifBlank { "present" }
        val forms = when (tense) {
            "present" -> present(verb)
            "futur simple" -> {
                val base = futureStems[verb] ?: if (verb.endsWith("re")) verb.dropLast(1) else verb
                listOf(base + "ai", base + "as", base + "a", base + "ons", base + "ez", base + "ont")
            }
            "imparfait" -> {
                val base = imperfectStems[verb] ?: present(verb)?.get(3)?.removeSuffix("ons") ?: return null
                listOf(base + "ais", base + "ais", base + "ait", base + "ions", base + "iez", base + "aient")
            }
            else -> null
        } ?: return null
        val label = when (tense) {
            "futur simple" -> "futur simple"
            "imparfait" -> "imparfait"
            else -> "présent de l'indicatif"
        }
        return "Conjugaison du verbe « $verb » au $label :\n" +
            pronouns.indices.joinToString("\n") { "${pronouns[it]} : ${forms[it]}" }
    }

    private fun grammar(raw: String): String? {
        val n = norm(raw)
        return when {
            Regex("\\b(qu'est ce qu|definition du)\\s+nom\\b|\\b(nom commun|nom propre)\\b").containsMatchIn(n) ->
                "Le nom désigne une personne, un animal, une chose, un lieu ou une idée. Le nom commun désigne une catégorie (élève, ville) ; le nom propre désigne un être ou un lieu particulier."
            Regex("\\b(qu'est ce qu|definition du)\\s+verbe\\b").containsMatchIn(n) ->
                "Le verbe exprime généralement une action (courir, écrire) ou un état (être, sembler). Il se conjugue selon la personne, le nombre, le mode et le temps."
            Regex("\\b(adjectif qualificatif|definition de l'adjectif)\\b").containsMatchIn(n) ->
                "L'adjectif qualificatif précise un nom : un grand arbre, une expérience intéressante. Il s'accorde généralement en genre et en nombre avec le nom."
            Regex("\\b(adverbe|definition de l'adverbe)\\b").containsMatchIn(n) ->
                "L'adverbe est un mot invariable qui précise le sens d'un verbe, d'un adjectif ou d'un autre adverbe : parler doucement, très grand."
            Regex("\\b(qu'est ce que le sujet|definition du sujet)\\b").containsMatchIn(n) ->
                "Le sujet indique de qui ou de quoi l'on parle. Pour le trouver, on pose « qui est-ce qui ? » ou « qu'est-ce qui ? » devant le verbe."
            Regex("\\b(cod|complement d'objet direct)\\b").containsMatchIn(n) ->
                "Le COD complète directement le verbe, sans préposition. On pose souvent « qui ? » ou « quoi ? » après le verbe : Elle lit un livre. Elle lit quoi ? Un livre."
            Regex("\\b(coi|complement d'objet indirect)\\b").containsMatchIn(n) ->
                "Le COI complète le verbe à l'aide d'une préposition : parler à quelqu'un, se souvenir de quelque chose."
            Regex("\\b(definition d'une phrase|qu'est ce qu'une phrase)\\b").containsMatchIn(n) ->
                "Une phrase est un ensemble de mots organisé qui exprime une idée complète. À l'écrit, elle commence généralement par une majuscule et se termine par un signe de ponctuation."
            Regex("\\bphrase declarative\\b").containsMatchIn(n) ->
                "La phrase déclarative donne une information ou exprime une opinion. Elle se termine généralement par un point."
            Regex("\\bphrase interrogative\\b").containsMatchIn(n) ->
                "La phrase interrogative pose une question. Elle peut se construire avec « est-ce que », l'inversion du sujet ou l'intonation, et se termine par un point d'interrogation."
            Regex("\\bphrase imperative\\b").containsMatchIn(n) ->
                "La phrase impérative exprime un ordre, un conseil, une interdiction ou une demande."
            Regex("\\bphrase exclamative\\b").containsMatchIn(n) ->
                "La phrase exclamative exprime une émotion ou une réaction forte et se termine par un point d'exclamation."
            Regex("\\bphrase simple\\b").containsMatchIn(n) ->
                "La phrase simple contient généralement une seule proposition organisée autour d'un seul verbe conjugué."
            Regex("\\bphrase complexe\\b").containsMatchIn(n) ->
                "La phrase complexe contient plusieurs propositions, généralement organisées autour de plusieurs verbes conjugués."
            Regex("\\bmode indicatif\\b|\\btemps de l'indicatif\\b").containsMatchIn(n) ->
                "L'indicatif présente un fait comme réel ou considéré comme certain. Ses temps comprennent le présent, l'imparfait, le passé simple, le futur simple et les temps composés."
            Regex("\\bsubjonctif\\b").containsMatchIn(n) ->
                "Le subjonctif est souvent employé après une expression de volonté, de doute, de nécessité, de sentiment ou de possibilité : il faut que tu viennes."
            Regex("\\bconditionnel\\b").containsMatchIn(n) ->
                "Le conditionnel exprime notamment une condition, une hypothèse, un souhait ou une demande polie : je voudrais, il viendrait."
            Regex("\\baccord du participe passe\\b").containsMatchIn(n) ->
                "Avec être, le participe passé s'accorde généralement avec le sujet. Avec avoir, il s'accorde avec le COD lorsque celui-ci est placé avant le verbe. Il existe des cas particuliers."
            Regex("\\baccord sujet verbe\\b").containsMatchIn(n) ->
                "Le verbe s'accorde avec son sujet en personne et en nombre : l'élève travaille ; les élèves travaillent."
            Regex("\\bmasculin et feminin\\b|\\bgenre grammatical\\b").containsMatchIn(n) ->
                "Les noms et les adjectifs peuvent être masculins ou féminins. Le féminin se forme souvent avec -e, mais il existe des formes particulières : acteur/actrice, beau/belle."
            Regex("\\bsingulier et pluriel\\b|\\bnombre grammatical\\b").containsMatchIn(n) ->
                "Le singulier désigne généralement un seul être ou objet ; le pluriel en désigne plusieurs. Le pluriel se marque souvent par -s ou -x, avec des exceptions."
            else -> null
        }
    }

    private fun vocabularyAnswer(raw: String): String? {
        val n = norm(raw)
        if (!Regex("\\b(que signifie|signification de|definition de|definis|definir|c'est quoi|qu'est ce que|explique|explique moi)\\b").containsMatchIn(n)) return null
        FrenchAdvancedTools.explain(raw)?.let { return it }
        FrenchVocabulary.explain(raw)?.let { return it }
        val m = Regex("(?:que signifie|signification de|definition de|definis|definir|c'est quoi|qu'est ce que)\\s+(?:le mot\\s+|l'expression\\s+)?([a-z][a-z -]{1,35})").find(n)
            ?: return null
        val term = m.groupValues[1].trim().trimEnd('?', '.', '!')
        val canonical = canonicalWord(term) ?: return null
        val variants = synonyms(term).take(6)
        return "« $term » est associé à la notion « $canonical »." +
            if (variants.isNotEmpty()) "\nExpressions proches reconnues : ${variants.joinToString(", ")}." else ""
    }

    private fun phraseType(raw: String): String? {
        val n = norm(raw)
        val m = Regex("(?:type|nature|forme)\\s+de\\s+phrase\\s*:?\\s*(.+)").find(n) ?: return null
        val p = m.groupValues[1].trim()
        if (p.isBlank()) return null
        val sample = raw.substringAfter(':', raw).trim()
        val kind = when {
            sample.endsWith("?") || Regex("^(est ce que|qui|que|quoi|quand|comment|pourquoi|ou|combien)\\b").containsMatchIn(p) -> "interrogative"
            sample.endsWith("!") -> "exclamative"
            Regex("^(va|viens|prends|fais|sois|ayez|faites|donne|regarde|ecoute)\\b").containsMatchIn(p) -> "impérative probable"
            else -> "déclarative probable"
        }
        return "La phrase semble être de type $kind. Cette reconnaissance repose sur sa ponctuation et sa forme ; le contexte peut modifier l'analyse."
    }

    private fun writingHelp(raw: String): String? {
        val n = norm(raw)
        val asksHow = Regex("\\b(comment|comment faire|comment rediger|methode|structure|plan)\\b").containsMatchIn(n)
        return when {
            asksHow && Regex("\\b(dissertation|composition)\\b").containsMatchIn(n) ->
                "Pour construire une dissertation :\n1. Introduction : présenter le sujet, expliquer les termes importants, poser la problématique et annoncer le plan.\n2. Développement : organiser les idées en parties ; chaque paragraphe contient une idée, une explication, un argument et un exemple précis.\n3. Transitions : montrer le lien logique entre les parties.\n4. Conclusion : résumer le raisonnement et répondre clairement à la problématique."
            asksHow && Regex("\\b(introduction)\\b").containsMatchIn(n) ->
                "Une introduction peut suivre quatre mouvements : présenter le thème, amener le sujet, formuler la problématique, puis annoncer les grandes parties du devoir. Elle doit conduire naturellement à la question centrale."
            asksHow && Regex("\\b(paragraphe|argument)\\b").containsMatchIn(n) ->
                "Un paragraphe argumentatif suit souvent cette démarche : annoncer l'idée principale, l'expliquer, donner une raison ou une preuve, illustrer par un exemple, puis relier l'idée à la problématique."
            asksHow && Regex("\\b(conclusion)\\b").containsMatchIn(n) ->
                "Une conclusion rappelle brièvement les idées essentielles, répond directement à la problématique et peut proposer une ouverture pertinente. Elle n'introduit pas un nouvel argument majeur."
            asksHow && Regex("\\b(resume|resume un texte|faire un resume)\\b").containsMatchIn(n) ->
                "Pour résumer un texte : lire l'ensemble, repérer le thème et les idées principales, supprimer les détails secondaires, reformuler avec ses propres mots et respecter le sens du texte sans ajouter son opinion."
            asksHow && Regex("\\b(analyser un texte|etude de texte|commentaire de texte)\\b").containsMatchIn(n) ->
                "Pour analyser un texte, repère d'abord le thème et la situation, puis la thèse ou l'idée principale, les arguments, les connecteurs logiques, le champ lexical et les procédés d'écriture. Appuie chaque interprétation sur un élément précis du texte."
            else -> null
        }
    }

    /** Répond seulement aux demandes reconnues ; sinon renvoie null sans inventer. */
    fun solve(raw: String): String? {
        val n = norm(raw)
        if (n.isBlank()) return null
        FrenchWritingCoach.solve(raw)?.let { return it }
        FrenchKnowledge.solve(raw)?.let { return it }
        FrenchPragmatics.solve(raw)?.let { return it }
        FrenchAdvancedTools.solve(raw)?.let { return it }
        conjugate(raw)?.let { return it }
        grammar(raw)?.let { return it }
        writingHelp(raw)?.let { return it }
        phraseType(raw)?.let { return it }
        vocabularyAnswer(raw)?.let { return it }

        if (Regex("\\b(synonyme|synonymes)\\b").containsMatchIn(n)) {
            val term = Regex("synonymes? de\\s+([a-z -]+)").find(n)?.groupValues?.get(1)?.trim()
            if (term != null) {
                val words = synonyms(term)
                if (words.isNotEmpty()) return "Mots ou expressions proches de « $term » : ${words.take(8).joinToString(", ")}."
            }
        }
        if (Regex("\\b(consigne|consignes scolaires|verbes de consigne)\\b").containsMatchIn(n)) {
            return "Les verbes de consigne indiquent le travail demandé : calculer (trouver une valeur), résoudre (trouver une solution), démontrer (prouver par un raisonnement), justifier (donner les raisons), comparer (relever ressemblances et différences), définir (donner le sens précis), citer (énumérer), décrire (présenter les caractéristiques), analyser (étudier les éléments), interpréter (expliquer le sens d'un résultat) et conclure (donner le résultat final)."
        }
        if (Regex("\\b(connecteurs logiques|mots de liaison)\\b").containsMatchIn(n)) {
            return "Les connecteurs organisent les idées : addition (et, de plus), opposition (mais, cependant), cause (car, parce que), conséquence (donc, ainsi), but (pour, afin de), condition (si, à condition que), concession (bien que, même si) et alternative (ou, ou bien)."
        }
        if (Regex("\\b(conjugaison|conjuguer un verbe)\\b").containsMatchIn(n)) {
            return "Pour conjuguer un verbe, il faut connaître son infinitif, son groupe, le mode, le temps et le sujet. Exemple : « conjugue finir au présent » ou « conjugue parler au futur simple »."
        }
        if (Regex("\\b(grammaire|orthographe|vocabulaire)\\b").containsMatchIn(n)) {
            return "Je peux aider en vocabulaire, synonymes, verbes de consigne, grammaire, types de phrases et conjugaison. Pose une question précise ou donne une phrase à analyser."
        }
        return null
    }
}
