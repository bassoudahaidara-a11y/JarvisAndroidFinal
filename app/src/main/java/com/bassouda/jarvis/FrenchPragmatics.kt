package com.bassouda.jarvis

import java.text.Normalizer
import java.util.Locale

/**
 * Première grande amélioration du français :
 * compréhension des formulations naturelles, ellipses, demandes indirectes,
 * expressions idiomatiques et liens entre plusieurs petites phrases.
 *
 * Couche locale et prudente : elle explique ce qu'elle reconnaît et ne prétend
 * pas deviner un contexte qui n'a pas été donné.
 */
object FrenchPragmatics {
    data class Meaning(
        val expression: String,
        val meaning: String,
        val alternatives: List<String>,
        val register: String = "courant"
    )

    data class Utterance(
        val normalized: String,
        val intent: String?,
        val isIndirectRequest: Boolean,
        val isFragment: Boolean,
        val negated: Boolean,
        val connectors: Set<String>,
        val references: Set<String>,
        val idioms: List<Meaning>
    )

    private fun norm(raw: String): String =
        Normalizer.normalize(raw.lowercase(Locale.ROOT), Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
            .replace('’', '\'')
            .replace(Regex("[^a-z0-9' -]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

    private val idioms = listOf(
        Meaning("avoir l'air", "sembler, donner une certaine impression", listOf("sembler", "paraître", "donner l'impression"), "courant"),
        Meaning("donner l'air", "donner une impression ou faire paraître quelqu'un ou quelque chose d'une certaine manière ; le sens exact dépend de la phrase", listOf("donner l'impression", "faire paraître", "sembler"), "courant"),
        Meaning("donner l'air de", "faire penser que quelqu'un ou quelque chose possède une qualité ou se trouve dans un état", listOf("sembler", "avoir l'air de", "donner l'impression de"), "courant"),
        Meaning("avoir l'air de rien", "paraître insignifiant ou discret, alors que la situation peut être plus importante", listOf("sembler anodin", "paraître sans importance"), "familier"),
        Meaning("faire semblant", "agir comme si quelque chose était vrai alors que ce n'est pas le cas", listOf("simuler", "feindre"), "courant"),
        Meaning("mettre au clair", "rendre une situation ou une idée compréhensible", listOf("clarifier", "éclaircir", "expliquer"), "courant"),
        Meaning("faire le point", "examiner une situation pour savoir où l'on en est", listOf("dresser un bilan", "examiner la situation"), "courant"),
        Meaning("prendre en compte", "tenir compte d'un élément dans son raisonnement ou sa décision", listOf("considérer", "intégrer", "ne pas oublier"), "courant"),
        Meaning("mettre la main à la pâte", "participer concrètement à un travail", listOf("aider", "participer", "contribuer"), "familier"),
        Meaning("tenir au courant", "informer quelqu'un de l'évolution d'une situation", listOf("informer", "donner des nouvelles"), "courant"),
        Meaning("ça marche", "cela fonctionne ; ou bien, dans une conversation, j'accepte", listOf("cela fonctionne", "d'accord", "entendu"), "familier"),
        Meaning("ça ne tient pas debout", "cela paraît illogique ou impossible à justifier", listOf("ce n'est pas cohérent", "cela ne se justifie pas"), "familier"),
        Meaning("passer à côté de", "ne pas remarquer, comprendre ou saisir quelque chose", listOf("manquer", "ne pas saisir", "rater"), "courant"),
        Meaning("tourner autour du pot", "éviter de parler directement du sujet", listOf("ne pas aller droit au but", "éviter le sujet"), "familier"),
        Meaning("prendre la tête", "ennuyer, fatiguer ou préoccuper fortement selon le contexte", listOf("agacer", "préoccuper", "compliquer"), "familier"),
        Meaning("avoir du mal à", "éprouver une difficulté pour faire quelque chose", listOf("peiner à", "éprouver des difficultés à"), "courant"),
        Meaning("ne pas être dans son assiette", "ne pas se sentir dans son état habituel", listOf("ne pas se sentir bien", "être indisposé"), "familier"),
        Meaning("en avoir pour son compte", "recevoir une quantité importante de quelque chose, parfois plus que prévu", listOf("en recevoir beaucoup", "être servi"), "familier"),
        Meaning("faire exprès", "agir volontairement", listOf("intentionnellement", "volontairement"), "courant"),
        Meaning("à première vue", "selon ce que l'on remarque au premier examen", listOf("au premier regard", "apparemment"), "courant"),
        Meaning("au fur et à mesure", "progressivement, à mesure que les choses avancent", listOf("progressivement", "petit à petit"), "courant"),
        Meaning("tant bien que mal", "avec difficulté, mais en réussissant malgré tout", listOf("avec peine", "comme on peut"), "courant"),
        Meaning("quoi qu'il en soit", "dans tous les cas, indépendamment de ce qui précède", listOf("de toute façon", "dans tous les cas"), "courant"),
        Meaning("cela va de soi", "cela est évident ou n'a pas besoin d'être expliqué", listOf("c'est évident", "naturellement"), "courant")
    )

    private val indirectRequestPatterns = listOf(
        Regex("\\b(j'aimerais que|je voudrais que|je souhaite que|je veux que)\\b"),
        Regex("\\b(est ce que tu peux|peux tu|pourrais tu|voudrais tu|tu pourrais)\\b"),
        Regex("\\b(ce serait bien si|ca serait bien si|il serait possible de|est ce possible de)\\b"),
        Regex("\\b(je te demande de|je vous demande de|s'il te plait|s'il vous plait)\\b")
    )

    private val connectorMap = mapOf(
        "cause" to listOf("parce que", "puisque", "car", "comme", "en raison de"),
        "consequence" to listOf("donc", "alors", "du coup", "ainsi", "c'est pourquoi", "par consequent"),
        "opposition" to listOf("mais", "pourtant", "cependant", "alors que", "tandis que", "en revanche"),
        "concession" to listOf("meme si", "bien que", "malgre", "quoique"),
        "condition" to listOf("si", "a condition que", "pourvu que", "dans le cas ou"),
        "but" to listOf("pour", "afin de", "pour que", "dans le but de"),
        "addition" to listOf("et", "aussi", "de plus", "en outre", "par ailleurs"),
        "ordre" to listOf("d'abord", "premierement", "ensuite", "puis", "enfin"),
        "reformulation" to listOf("c'est a dire", "autrement dit", "en d'autres termes", "je veux dire"),
        "illustration" to listOf("par exemple", "notamment", "comme", "en particulier")
    )

    private val referencePatterns = mapOf(
        "demonstratifs" to Regex("\\b(ce|cet|cette|ces|cela|ca|celui|celle|ceux|celles)\\b"),
        "pronoms_personnels" to Regex("\\b(il|elle|ils|elles|le|la|les|lui|leur|eux|en|y)\\b"),
        "possessifs" to Regex("\\b(mon|ma|mes|ton|ta|tes|son|sa|ses|notre|nos|votre|vos|leurs?)\\b")
    )

    fun analyze(raw: String): Utterance {
        val n = norm(raw)
        val idiomMatches = idioms.filter { item ->
            val phrase = norm(item.expression)
            Regex("(^| )" + Regex.escape(phrase) + "( |$)").containsMatchIn(n)
        }
        val intent = when {
            indirectRequestPatterns.any { it.containsMatchIn(n) } -> "demande_indirecte"
            Regex("\\b(pourquoi|pour quelle raison)\\b").containsMatchIn(n) -> "demande_explication"
            Regex("\\b(comment|de quelle maniere)\\b").containsMatchIn(n) -> "demande_methode"
            Regex("\\b(que signifie|ca veut dire quoi|qu'est ce que ca veut dire)\\b").containsMatchIn(n) -> "demande_de_sens"
            Regex("\\b(je ne comprends pas|je comprends pas|ce n'est pas clair|c'est flou)\\b").containsMatchIn(n) -> "incomprehension"
            Regex("\\b(fais|fait|donne|dis|explique|regarde|continue|ajoute|enleve|arrete|commence)\\b").containsMatchIn(n) -> "instruction_directe"
            else -> null
        }
        val startsWithLink = Regex("^(et|mais|donc|alors|ensuite|puis|par contre|aussi|maintenant|pour ca|pour cela)\\b").containsMatchIn(n)
        val unfinished = n.endsWith(" et") || n.endsWith(" ou") || n.endsWith(" parce que") ||
            n.endsWith(" si") || n.endsWith(" pour") || n.endsWith(" avec") ||
            n.endsWith(" de") || n.endsWith(" a") || n.endsWith(" que")
        val fragment = n.split(" ").size <= 5 && (startsWithLink || unfinished || !n.endsWith(".") && !n.endsWith("?") && !n.endsWith("!"))
        val connectors = connectorMap.filterValues { phrases ->
            phrases.any { phrase ->
                val p = norm(phrase)
                Regex("(^| )" + Regex.escape(p) + "( |$)").containsMatchIn(n)
            }
        }.keys
        val refs = referencePatterns.filterValues { it.containsMatchIn(n) }.keys
        val negated = Regex("\\b(ne|n')\\b.*\\b(pas|plus|jamais|aucun|personne|rien)\\b|\\b(pas|plus|jamais)\\b").containsMatchIn(n)
        return Utterance(n, intent, indirectRequestPatterns.any { it.containsMatchIn(n) }, fragment, negated, connectors, refs, idiomMatches)
    }

    fun concepts(raw: String): Set<String> {
        val a = analyze(raw)
        return buildSet {
            addAll(a.connectors)
            if (a.isIndirectRequest) add("demande indirecte")
            if (a.isFragment) add("phrase elliptique ou fragment")
            a.idioms.forEach { add(it.expression) }
        }
    }

    private fun extractExpression(n: String): String? {
        val patterns = listOf(
            Regex("(?:que signifie|signification de|definition de|ca veut dire quoi|qu'est ce que ca veut dire|explique moi|explique)\\s+(?:l'expression |le sens de |le mot )?(.+)"),
            Regex("(?:que veux tu dire par|qu'entends tu par|que comprend on par)\\s+(.+)")
        )
        return patterns.firstNotNullOfOrNull { p -> p.find(n)?.groupValues?.get(1)?.trim()?.trimEnd('?', '.', '!') }
    }

    fun solve(raw: String): String? {
        val n = norm(raw)
        if (n.isBlank()) return null

        val asksMeaning = Regex("\\b(que signifie|signification de|definition de|ca veut dire quoi|qu'est ce que ca veut dire|que veux tu dire par|qu'entends tu par|explique moi l'expression|explique l'expression)\\b").containsMatchIn(n)
        if (asksMeaning) {
            val expression = extractExpression(n)
            if (expression != null) {
                val exact = idioms.firstOrNull { norm(it.expression) == expression }
                val match = exact ?: idioms.firstOrNull {
                    val key = norm(it.expression)
                    expression.contains(key) || key.contains(expression)
                }
                if (match != null) {
                    return "L'expression « ${match.expression} » signifie : ${match.meaning}.\n" +
                        "On peut aussi dire : ${match.alternatives.joinToString(", ")}.\n" +
                        "Registre : ${match.register}."
                }
                // Une expression inconnue n'est pas interprétée au hasard.
                return null
            }
        }

        val a = analyze(raw)
        if (a.isIndirectRequest) {
            val target = when {
                Regex("\\b(j'aimerais que|je voudrais que|je souhaite que|je veux que)\\b").containsMatchIn(n) ->
                    n.substringAfter(Regex("j'aimerais que|je voudrais que|je souhaite que|je veux que").find(n)?.value.orEmpty()).trim()
                else -> n
            }
            if (target.isNotBlank()) {
                return "J'interprète cette formulation comme une demande polie ou indirecte.\n" +
                    "Action demandée probable : « $target ».\n" +
                    "Je dois comprendre l'intention de la phrase, pas seulement chercher un ordre écrit à l'impératif."
            }
        }

        if (Regex("\\b(que veut dire|que signifie)\\b.*\\b(avoir l'air|donner l'air)\\b").containsMatchIn(n)) {
            return "« Avoir l'air » signifie « sembler » ou « paraître ». Exemple : « Il a l'air fatigué » signifie « Il semble fatigué ». « Donner l'air de » signifie « donner l'impression de »."
        }
        return null
    }

    fun describe(raw: String): String {
        val a = analyze(raw)
        val lines = mutableListOf<String>()
        a.intent?.let { lines += "Intention probable : ${it.replace('_', ' ')}." }
        if (a.isIndirectRequest) lines += "La demande est formulée indirectement, sous une forme polie."
        if (a.isFragment) lines += "La phrase est courte ou incomplète : son sens peut dépendre des phrases précédentes."
        if (a.negated) lines += "Une négation est présente ; elle peut changer le sens de toute la consigne."
        if (a.connectors.isNotEmpty()) lines += "Relations repérées : ${a.connectors.joinToString(", ")}."
        if (a.references.isNotEmpty()) lines += "Pronoms ou mots de reprise repérés : ${a.references.joinToString(", ")}. Leur référent doit être recherché dans le contexte."
        if (a.idioms.isNotEmpty()) lines += a.idioms.joinToString("\n") { "Expression « ${it.expression} » : ${it.meaning}." }
        return lines.joinToString("\n")
    }
}
