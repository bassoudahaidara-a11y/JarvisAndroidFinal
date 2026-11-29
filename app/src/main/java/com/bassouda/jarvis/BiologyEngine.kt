package com.bassouda.jarvis

import java.text.Normalizer
import kotlin.math.abs

/**
 * Moteur pédagogique de biologie hors ligne.
 * Il fournit des explications structurées et quelques calculs simples de génétique.
 * Les pourcentages calculés sont recoupés avec MathEngine lorsqu'il peut les évaluer.
 */
object BiologyEngine {
    private fun norm(raw: String): String =
        Normalizer.normalize(raw.lowercase(), Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
            .replace("’", "'")
            .replace("×", "x")

    private fun has(s: String, words: String): Boolean =
        Regex("\\b(?:" + words + ")\\b").containsMatchIn(s)

    private fun checkedPercent(part: Int, total: Int): String {
        if (total <= 0) return "Calcul non disponible."
        val expression = "$part * 100 / $total"
        val result = part.toDouble() * 100.0 / total.toDouble()
        val checked = MathEngine.evaluateExpression(expression)
        if (checked != null && abs(checked - result) < 1e-9) {
            return MathEngine.fmt(checked) + " % (contrôle mathématique confirmé)"
        }
        return MathEngine.fmt(result) + " % (contrôle mathématique indisponible)"
    }

    private fun genetics(raw: String): String? {
        val match = Regex("\\b([A-Za-z]{2})\\s*(?:x|×|/|\\*)\\s*([A-Za-z]{2})\\b").find(raw)
            ?: return null
        val parent1 = match.groupValues[1]
        val parent2 = match.groupValues[2]
        val gene1 = parent1[0].uppercaseChar()
        val gene2 = parent2[0].uppercaseChar()
        if (gene1 != gene2) return "Pour ce calcul simple, utilisez deux allèles du même gène (par exemple Aa x Aa)."
        val gametes1 = listOf(parent1[0].toString(), parent1[1].toString())
        val gametes2 = listOf(parent2[0].toString(), parent2[1].toString())
        val offspring = mutableListOf<String>()
        for (a in gametes1) for (b in gametes2) {
            val pair = listOf(a, b).sortedWith(compareBy<String> { if (it[0].isUpperCase()) 0 else 1 }.thenBy { it })
            offspring.add(pair.joinToString(""))
        }
        val counts = offspring.groupingBy { it }.eachCount().toSortedMap()
        val dominant = offspring.count { it.any { allele -> allele[0].isUpperCase() } }
        val recessive = offspring.size - dominant
        val genotype = counts.entries.joinToString(", ") { it.key + " : " + it.value + "/4" }
        return "Croisement génétique ${parent1} × ${parent2}\n" +
            "Gamètes possibles : ${gametes1.distinct().joinToString(" et ")} pour le parent 1 ; " +
            "${gametes2.distinct().joinToString(" et ")} pour le parent 2.\n" +
            "Génotypes possibles : $genotype.\n" +
            "Phénotype dominant : ${checkedPercent(dominant, 4)}.\n" +
            "Phénotype récessif : ${checkedPercent(recessive, 4)}.\n" +
            "Hypothèse : un seul gène, dominance complète, ségrégation mendélienne classique."
    }

    fun solve(raw: String): String? {
        val s = norm(raw)
        if (!has(s, "biologie|biologique|cellule|cellules|organisme|organismes|vivant|adn|arn|gene|genes|genetique|chromosome|chromosomes|mitose|meiose|heredite|reproduction|anatomie|organe|organes|appareil|systeme nerveux|photosynthese|respiration cellulaire|ecosysteme|ecosystemes|evolution|bacterie|bacteries|plante|vegetal|animal|tissu|tissus|sang|coeur|poumon|cerveau|digestion|immunitaire|enzyme|enzymes|protein|proteine|nutrition|ecologie|classification|espece|especes")) return null

        genetics(raw)?.let { return it }

        if (has(s, "cellule|cellules|biologie cellulaire")) {
            if (has(s, "vegetale|plante|animal|animale|difference|comparer")) {
                return "Cellule végétale et cellule animale\n" +
                    "Points communs : membrane plasmique, cytoplasme, noyau (chez les eucaryotes), mitochondries, ribosomes et ADN.\n" +
                    "Cellule végétale : possède généralement une paroi de cellulose, une grande vacuole centrale et des chloroplastes dans les parties photosynthétiques.\n" +
                    "Cellule animale : ne possède ni paroi de cellulose ni chloroplastes ; ses vacuoles sont généralement petites.\n" +
                    "Attention : toutes les cellules végétales ne possèdent pas de chloroplastes."
            }
            return "La cellule est l'unité structurale et fonctionnelle de base des êtres vivants.\n" +
                "Principales structures :\n" +
                "• Membrane plasmique : délimite la cellule et contrôle les échanges.\n" +
                "• Cytoplasme : milieu où se déroulent de nombreuses réactions.\n" +
                "• Noyau : contient l'essentiel de l'ADN des cellules eucaryotes.\n" +
                "• Mitochondries : participent à la production d'ATP par respiration cellulaire.\n" +
                "• Ribosomes : fabriquent les protéines.\n" +
                "• Réticulum endoplasmique et appareil de Golgi : fabriquent, modifient et transportent certaines molécules.\n" +
                "• Chloroplastes : réalisent la photosynthèse chez les végétaux et algues concernés."
        }

        if (has(s, "procaryote|eucaryote|bacterie|bacteries")) {
            return "Cellules procaryotes et eucaryotes\n" +
                "Procaryote : pas de noyau délimité par une membrane ; l'ADN se trouve dans une région appelée nucléoïde. Les bactéries en sont des exemples.\n" +
                "Eucaryote : possède un noyau et des organites membranaires ; animaux, végétaux, champignons et protistes en sont des exemples."
        }

        if (has(s, "adn|arn|gene|genes|chromosome|chromosomes|heredite|genetique")) {
            return "ADN, gène et chromosome\n" +
                "• ADN : molécule qui porte l'information génétique, formée de nucléotides.\n" +
                "• Gène : portion d'ADN qui contribue à la production d'un ARN fonctionnel ou d'un produit biologique.\n" +
                "• Chromosome : structure constituée d'une longue molécule d'ADN associée à des protéines.\n" +
                "Un chromosome contient de nombreux gènes. Un gène occupe une position précise appelée locus."
        }

        if (has(s, "dominant|recessif|allele|alleles|genotype|phenotype|mendel")) {
            return "Notions fondamentales de génétique mendélienne\\n" +
                "Allèle : version d'un gène. Génotype : combinaison d'allèles d'un individu pour un caractère. Phénotype : caractère observable, influencé par le génotype et l'environnement.\\n" +
                "Dans un modèle de dominance complète, un allèle dominant peut déterminer le phénotype chez un hétérozygote ; l'allèle récessif ne s'exprime alors au phénotype que lorsqu'il est présent en deux exemplaires.\\n" +
                "Cette règle est un modèle simplifié : de nombreux caractères réels dépendent de plusieurs gènes et de l'environnement."
        }

        if (has(s, "enzyme|enzymes")) {
            return "Les enzymes sont des catalyseurs biologiques, généralement des protéines, qui accélèrent des réactions chimiques sans être consommés au cours de la réaction.\\n" +
                "Leur activité dépend notamment de la température, du pH, de la concentration en substrat et de la structure de l'enzyme. Une température ou un pH extrême peut modifier sa forme et diminuer son activité."
        }

        if (has(s, "endocrinien|hormone|hormones|glande|glandes")) {
            return "Système endocrinien\\n" +
                "Il comprend des glandes et des cellules qui libèrent des hormones dans le sang. Les hormones agissent sur des cellules cibles possédant les récepteurs adaptés.\\n" +
                "Exemples : le pancréas participe à la régulation de la glycémie avec l'insuline et le glucagon ; la thyroïde produit notamment des hormones qui influencent le métabolisme."
        }

        if (has(s, "os|osseux|squelette|muscle|musculaire|articulation")) {
            return "Système locomoteur\\n" +
                "Le squelette soutient le corps, protège certains organes et sert de point d'attache aux muscles. Les articulations relient les os.\\n" +
                "Les muscles squelettiques se contractent et tirent sur les os par l'intermédiaire des tendons, ce qui produit le mouvement."
        }

        if (has(s, "rein|reins|urinaire|urine|excretion")) {
            return "Appareil urinaire\\n" +
                "Les reins filtrent le sang, participent à l'équilibre de l'eau et des ions et contribuent à l'élimination de déchets sous forme d'urine.\\n" +
                "L'urine passe des reins aux uretères, est stockée dans la vessie puis évacuée par l'urètre."
        }

        if (has(s, "reproduction|reproducteur|gamete|gametes|fecondation")) {
            return "Reproduction et transmission génétique\\n" +
                "La reproduction sexuée implique généralement la formation de gamètes haploïdes par méiose puis leur fusion lors de la fécondation, qui rétablit le nombre diploïde de chromosomes.\\n" +
                "La reproduction asexuée se fait sans fusion de gamètes et produit souvent des descendants génétiquement très proches du parent, sauf mutations."
        }

        if (has(s, "xyleme|phloeme|sève|seve|racine|tige|feuille|transpiration vegetale")) {
            return "Transport chez les plantes\\n" +
                "Le xylème transporte principalement l'eau et les sels minéraux des racines vers les parties aériennes. Le phloème distribue les substances organiques produites ou mobilisées par la plante vers les organes qui en ont besoin.\\n" +
                "Les racines absorbent l'eau et les ions minéraux ; les feuilles sont des lieux majeurs de photosynthèse et d'échanges gazeux."
        }

        if (has(s, "glucide|glucides|lipide|lipides|proteine|proteines|vitamine|vitamines|sels mineraux")) {
            return "Grandes familles de nutriments\\n" +
                "Glucides : source d'énergie et parfois réserve ou structure. Lipides : réserve énergétique, membranes et signalisation. Protéines : enzymes, structures, transport et défense.\\n" +
                "Vitamines et sels minéraux : substances nécessaires en petites quantités à de nombreuses fonctions. L'eau est indispensable aux réactions et aux échanges de l'organisme."
        }

        if (has(s, "mitose|meiose")) {
            return "Mitose et méiose\n" +
                "Mitose : une division cellulaire qui produit généralement deux cellules filles génétiquement très proches de la cellule mère, avec le même nombre de chromosomes. Elle intervient dans la croissance et le renouvellement des tissus.\n" +
                "Méiose : deux divisions successives qui produisent généralement quatre cellules haploïdes à partir d'une cellule diploïde. Elle réduit de moitié le nombre de chromosomes et contribue à la diversité génétique."
        }

        if (has(s, "photosynthese")) {
            return "Photosynthèse\n" +
                "Définition : processus par lequel les organismes photosynthétiques convertissent l'énergie lumineuse en énergie chimique.\n" +
                "Bilan simplifié : 6 CO₂ + 6 H₂O + lumière → C₆H₁₂O₆ + 6 O₂.\n" +
                "Elle se déroule dans les chloroplastes chez les plantes et les algues. La chlorophylle absorbe une partie de l'énergie lumineuse."
        }

        if (has(s, "respiration cellulaire")) {
            return "Respiration cellulaire\n" +
                "Processus qui libère l'énergie chimique des nutriments et permet notamment de produire de l'ATP.\n" +
                "Bilan simplifié aérobie : C₆H₁₂O₆ + 6 O₂ → 6 CO₂ + 6 H₂O + énergie (ATP et chaleur).\n" +
                "Chez les cellules eucaryotes, les principales étapes de la respiration aérobie se déroulent en partie dans les mitochondries."
        }

        if (has(s, "systeme nerveux|cerveau|neurone")) {
            return "Système nerveux\n" +
                "Il reçoit des informations, les traite et coordonne les réponses de l'organisme.\n" +
                "Système nerveux central : encéphale et moelle épinière.\n" +
                "Système nerveux périphérique : nerfs et ganglions qui relient le système central au reste du corps.\n" +
                "Le neurone est une cellule spécialisée dans la transmission de messages nerveux."
        }

        if (has(s, "coeur|sang|circulation|cardiovasculaire")) {
            return "Système cardiovasculaire\n" +
                "Le cœur est une pompe musculaire qui propulse le sang. Les artères conduisent le sang en partant du cœur, les veines le ramènent vers le cœur et les capillaires permettent les échanges avec les tissus.\n" +
                "La circulation pulmonaire relie le cœur aux poumons ; la circulation systémique relie le cœur aux autres organes."
        }

        if (has(s, "poumon|respiratoire|respiration")) {
            return "Appareil respiratoire\n" +
                "Il assure les échanges gazeux entre l'air et le sang. L'air circule notamment par les voies respiratoires jusqu'aux alvéoles pulmonaires.\n" +
                "Au niveau des alvéoles, l'oxygène diffuse vers le sang et le dioxyde de carbone diffuse du sang vers l'air alvéolaire."
        }

        if (has(s, "digestion|digestif|nutrition")) {
            return "Appareil digestif\n" +
                "Il transforme les aliments en molécules absorbables. La digestion commence dans la bouche, se poursuit dans l'estomac et surtout dans l'intestin grêle.\n" +
                "Les nutriments traversent la paroi intestinale et rejoignent la circulation. Le gros intestin participe notamment à l'absorption de l'eau."
        }

        if (has(s, "immunitaire|immunite|defense|anticorps")) {
            return "Système immunitaire\n" +
                "Il protège l'organisme contre les agents pathogènes.\n" +
                "Immunité innée : réponse rapide et non spécifique, comprenant notamment les barrières et certaines cellules de défense.\n" +
                "Immunité adaptative : réponse spécifique faisant intervenir les lymphocytes B et T ; elle peut laisser une mémoire immunitaire."
        }

        if (has(s, "ecosysteme|ecologie|chaine alimentaire|reseau trophique")) {
            return "Écosystème\n" +
                "Un écosystème comprend un milieu physique (biotope) et les êtres vivants qui y interagissent (biocénose).\n" +
                "Dans une chaîne alimentaire, la matière et l'énergie passent entre producteurs, consommateurs et décomposeurs. L'énergie disponible diminue généralement à chaque transfert trophique."
        }

        if (has(s, "classification|classer|espece|especes|regne")) {
            return "Classification du vivant\n" +
                "La classification scientifique regroupe les organismes selon leurs caractères et leurs liens de parenté évolutive. Les niveaux classiques sont : domaine, règne, embranchement, classe, ordre, famille, genre et espèce.\n" +
                "Le nom scientifique d'une espèce est binomial : genre (majuscule) + épithète spécifique (minuscule)."
        }

        if (has(s, "evolution|selection naturelle")) {
            return "Évolution biologique\n" +
                "L'évolution correspond aux changements des caractéristiques héréditaires des populations au fil des générations.\n" +
                "La sélection naturelle, les mutations, la dérive génétique et les migrations peuvent modifier la fréquence des allèles dans une population."
        }

        if (has(s, "organe|organes|anatomie|appareil|systeme")) {
            return "En anatomie, un organe est une structure constituée de plusieurs tissus qui coopèrent pour assurer une ou plusieurs fonctions. Plusieurs organes coordonnés forment un appareil ou un système. Exemples : le cœur appartient au système cardiovasculaire ; les poumons à l'appareil respiratoire."
        }

        if (has(s, "biologie|biologique|vivant|organisme|organismes|tissu|tissus")) {
            return "La biologie est la science qui étudie les êtres vivants et leurs interactions. Elle comprend notamment la biologie cellulaire, la génétique, l'anatomie, la physiologie, l'écologie et l'évolution.\n" +
                "Organisation générale : molécules → organites → cellules → tissus → organes → appareils/systèmes → organisme."
        }

        return "J'ai reconnu une question de biologie, mais il me manque le sujet précis. Indiquez si vous voulez étudier la cellule, la génétique, l'anatomie, la physiologie, l'écologie ou l'évolution."
    }
}
