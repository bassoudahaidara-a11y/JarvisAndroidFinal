package com.bassouda.jarvis

import java.text.Normalizer

/**
 * Moteur de biologie pédagogique, entièrement local et indépendant des moteurs
 * de mathématiques et de physique.
 *
 * Il reconnaît des formulations variées en français et produit des explications
 * adaptées aux notions scolaires : définitions, rôles, structures, mécanismes,
 * comparaisons et exemples.
 */
object BiologyEngine {
    private fun norm(raw: String): String =
        Normalizer.normalize(raw.lowercase(), Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
            .replace("’", "'")
            .replace("œ", "oe")
            .replace("æ", "ae")
            .replace("×", "x")
            .replace(Regex("[!?.,;:]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

    private fun has(s: String, words: String): Boolean =
        words.split("|").any { word ->
            val w = word.trim()
            w.isNotEmpty() && Regex("(^|\\\\s)" + Regex.escape(w) + "($|\\\\s)").containsMatchIn(s)
        }

    private fun section(title: String, body: String): String = "$title\n$body"

    private fun genetics(raw: String): String? {
        val match = Regex("\\b([A-Za-z]{2})\\s*(?:x|×|/|\\*)\\s*([A-Za-z]{2})\\b").find(raw)
            ?: return null
        val p1 = match.groupValues[1]
        val p2 = match.groupValues[2]
        if (p1[0].uppercaseChar() != p2[0].uppercaseChar()) {
            return "Pour ce modèle de croisement à un seul gène, les deux parents doivent utiliser les mêmes symboles d'allèles, par exemple Aa x Aa ou Aa x aa."
        }
        val gametes1 = listOf(p1[0].toString(), p1[1].toString()).distinct()
        val gametes2 = listOf(p2[0].toString(), p2[1].toString()).distinct()
        val children = mutableListOf<String>()
        for (a in listOf(p1[0].toString(), p1[1].toString())) {
            for (b in listOf(p2[0].toString(), p2[1].toString())) {
                val pair = listOf(a, b).sortedWith(
                    compareBy<String> { if (it[0].isUpperCase()) 0 else 1 }.thenBy { it }
                )
                children.add(pair.joinToString(""))
            }
        }
        val counts = children.groupingBy { it }.eachCount().toSortedMap()
        val dominant = children.count { genotype -> genotype.any { it.isUpperCase() } }
        val recessive = children.size - dominant
        fun percent(n: Int) = (n * 25).toString() + " %"
        val genotypeText = counts.entries.joinToString(", ") { "${it.key} : ${it.value}/4" }
        return buildString {
            append("Croisement génétique : $p1 × $p2\n")
            append("Gamètes du parent 1 : ${gametes1.joinToString(" et ")}.\n")
            append("Gamètes du parent 2 : ${gametes2.joinToString(" et ")}.\n")
            append("Génotypes possibles : $genotypeText.\n")
            append("Phénotype dominant : ${percent(dominant)}.\n")
            append("Phénotype récessif : ${percent(recessive)}.\n")
            append("Hypothèses : un seul gène, deux allèles, dominance complète et transmission mendélienne classique.")
        }
    }

    fun solve(raw: String): String? {
        val s = norm(raw)
        val biologyWords = "biologie|biologique|vivant|etre vivant|organisme|organismes|croisement|cellule|cellules|cytoplasme|membrane|noyau|organite|organites|mitochondrie|mitochondries|chloroplaste|chloroplastes|chlorophylle|vacuole|vacuoles|ribosome|ribosomes|adn|arn|gene|genes|genetique|chromosome|chromosomes|heredite|allele|alleles|genotype|phenotype|mendel|mitose|meiose|division cellulaire|reproduction|fecondation|gamete|gametes|anatomie|organe|organes|appareil|systeme nerveux|photosynthese|respiration cellulaire|ecosysteme|ecosystemes|ecologie|evolution|bacterie|bacteries|virus|champignon|champignons|plante|vegetal|animal|tissu|tissus|sang|coeur|poumon|cerveau|digestion|immunitaire|enzyme|enzymes|proteine|proteines|nutrition|classification|espece|especes|racine|feuille|fleur|graine|pollinisation|hormone|hormones|rein|reins|muscle|squelette|os|neurone|anticorps|microbe|microorganisme|microorganismes|biodiversite|selection naturelle|fossile|fossiles|adaptation|respiration|respiratoire|digestif|cardiovasculaire|urinaire|endocrinien|osseux|immunite|circulation|reproduction|globule rouge|globules rouges|globule blanc|globules blancs|plaquette|plaquettes|xyleme|phloeme|seve|alveole|alveoles|mutation|mutations|vaccin|vaccination|sante|maladie|maladies|fermentation|animal|animaux|zoologie|botanique|fleur|pollinisation"
        if (!has(s, biologyWords)) return null

        genetics(raw)?.let { return it }

        if (has(s, "cellule|cellules|biologie cellulaire|structure cellulaire|organite|organites|membrane plasmique|cytoplasme|noyau")) {
            if (has(s, "difference|comparer|compare|vegetale|vegetal|animale|animal")) {
                return section("Cellule végétale et cellule animale", """
Points communs :
• Membrane plasmique : délimite la cellule et régule les échanges.
• Cytoplasme : milieu où se déroulent de nombreuses réactions.
• Noyau chez les cellules eucaryotes : contient l'essentiel de l'information génétique.
• Mitochondries et ribosomes : présents dans les deux types de cellules.

Cellule végétale :
• Paroi principalement constituée de cellulose.
• Grande vacuole centrale dans de nombreuses cellules.
• Chloroplastes dans les cellules des parties photosynthétiques.

Cellule animale :
• Pas de paroi de cellulose ni de chloroplastes.
• Vacuoles généralement petites.
Attention : toutes les cellules végétales ne possèdent pas de chloroplastes, par exemple de nombreuses cellules des racines.""".trim())
            }
            return section("La cellule", """
La cellule est l'unité structurale et fonctionnelle de base des êtres vivants.

Principales parties :
• Membrane plasmique : enveloppe qui contrôle les échanges avec le milieu.
• Cytoplasme : contenu cellulaire où se trouvent les organites.
• Noyau : compartiment contenant l'essentiel de l'ADN chez les eucaryotes.
• Mitochondries : participent à la respiration cellulaire et à la production d'ATP.
• Ribosomes : assurent la synthèse des protéines.
• Réticulum endoplasmique : intervient dans la fabrication et le transport de molécules.
• Appareil de Golgi : modifie, trie et expédie certaines molécules.
• Chloroplastes : réalisent la photosynthèse chez les végétaux et algues concernés.

Les bactéries sont des cellules procaryotes : elles n'ont pas de noyau délimité par une membrane.""".trim())
        }

        if (has(s, "virus|virale") && has(s, "bacterie|bacteries")) {
            return section("Différence entre une bactérie et un virus", """
Bactérie :
• Être vivant unicellulaire procaryote.
• Possède une membrane, du cytoplasme, des ribosomes et de l'ADN.
• Peut se reproduire par division cellulaire dans des conditions adaptées.
• Certaines bactéries sont utiles, d'autres peuvent provoquer des infections.

Virus :
• Agent infectieux acellulaire.
• Constitué d'un matériel génétique (ADN ou ARN) entouré d'une capside, parfois d'une enveloppe.
• Ne se multiplie qu'en utilisant une cellule hôte.
• Les antibiotiques n'agissent pas contre les virus.""".trim())
        }

        if (has(s, "adn") && has(s, "arn") && has(s, "difference|comparer|compare")) {
            return section("Différence entre ADN et ARN", """
ADN :
• Contient le sucre désoxyribose.
• Utilise les bases A, T, C et G.
• Est généralement constitué de deux brins complémentaires.
• Sert de support durable à l'information génétique.

ARN :
• Contient le sucre ribose.
• Utilise les bases A, U, C et G.
• Est généralement constitué d'un seul brin.
• Intervient notamment dans l'expression de l'information génétique.

L'ARN messager transporte une copie de l'information d'un gène vers les ribosomes, où les protéines sont assemblées.""".trim())
        }

        if (has(s, "procaryote|eucaryote|bacterie|bacteries")) {
            return section("Cellules procaryotes et eucaryotes", """
Procaryotes :
• Pas de noyau entouré d'une membrane.
• ADN localisé dans une région appelée nucléoïde.
• Organisation généralement plus simple.
• Les bactéries et les archées sont des procaryotes.

Eucaryotes :
• Possèdent un noyau contenant l'ADN.
• Possèdent des organites membranaires.
• Comprennent les animaux, les végétaux, les champignons et les protistes.""".trim())
        }

        if (has(s, "adn|arn|gene|genes|chromosome|chromosomes|heredite|genetique")) {
            return section("ADN, gène et chromosome", """
• ADN : molécule en double hélice qui porte l'information génétique. Elle est constituée de nucléotides contenant les bases A, T, C et G.
• ARN : molécule généralement simple brin, impliquée dans l'expression de l'information génétique. Dans l'ARN, l'uracile U remplace la thymine T.
• Gène : portion d'ADN qui contribue à produire un ARN fonctionnel ou un produit biologique.
• Chromosome : structure constituée d'ADN associé à des protéines.
• Allèle : version possible d'un même gène.
• Génotype : composition génétique d'un individu pour un ou plusieurs caractères.
• Phénotype : ensemble des caractères observables, influencés par les gènes et l'environnement.

Un chromosome contient de nombreux gènes. Un gène occupe une position appelée locus.""".trim())
        }

        if (has(s, "dominant|recessif|allele|alleles|genotype|phenotype|mendel")) {
            return section("Génétique mendélienne", """
Allèle dominant : dans un modèle de dominance complète, il peut déterminer le phénotype chez un individu hétérozygote.
Allèle récessif : dans ce même modèle, son effet est visible au phénotype lorsqu'il est présent en deux exemplaires.
Homozygote : possède deux allèles identiques pour un gène.
Hétérozygote : possède deux allèles différents.
Génotype : combinaison des allèles.
Phénotype : caractère observable.

Exemple : si A est dominant sur a :
• AA : homozygote dominant.
• Aa : hétérozygote, phénotype dominant.
• aa : homozygote récessif, phénotype récessif.

Il s'agit d'un modèle simplifié. De nombreux caractères dépendent de plusieurs gènes et de l'environnement.""".trim())
        }

        if (has(s, "mitose|meiose|division cellulaire")) {
            return section("Mitose et méiose", """
MITOSE :
• Une seule division cellulaire.
• Produit généralement deux cellules filles.
• Conserve le nombre de chromosomes de la cellule mère.
• Participe à la croissance, au renouvellement et à la réparation des tissus.

MÉIOSE :
• Deux divisions successives après une seule réplication de l'ADN.
• Produit généralement quatre cellules haploïdes.
• Réduit de moitié le nombre de chromosomes.
• Participe à la formation des gamètes chez les animaux et favorise la diversité génétique.

La mitose conserve le nombre de chromosomes ; la méiose le réduit de moitié.""".trim())
        }

        if (has(s, "photosynthese") && has(s, "respiration cellulaire") && has(s, "difference|comparer|compare")) {
            return section("Photosynthèse et respiration cellulaire", """
Photosynthèse :
• Utilise l'énergie lumineuse.
• Consomme du dioxyde de carbone et de l'eau.
• Fabrique de la matière organique et libère du dioxygène.
• Se déroule dans les chloroplastes chez les végétaux concernés.

Respiration cellulaire :
• Récupère l'énergie chimique de molécules organiques.
• Utilise généralement du dioxygène dans la respiration aérobie.
• Produit du dioxyde de carbone, de l'eau et de l'ATP.
• Se déroule en partie dans les mitochondries chez les cellules eucaryotes.

Les deux processus sont complémentaires dans les écosystèmes, mais ils ne sont pas simplement l'inverse l'un de l'autre dans tous leurs mécanismes.""".trim())
        }

        if (has(s, "photosynthese|chlorophylle|chloroplaste")) {
            return section("Photosynthèse", """
Définition : la photosynthèse est un processus par lequel les organismes photosynthétiques utilisent l'énergie lumineuse pour fabriquer de la matière organique à partir de matière minérale.

Bilan simplifié :
6 CO₂ + 6 H₂O + lumière → C₆H₁₂O₆ + 6 O₂

Chez les plantes, elle se déroule dans les chloroplastes. La chlorophylle absorbe une partie de l'énergie lumineuse. Le dioxyde de carbone entre principalement par les stomates des feuilles.

Importance :
• Produit de la matière organique.
• Libère du dioxygène.
• Constitue la base de nombreuses chaînes alimentaires.""".trim())
        }

        if (has(s, "respiration cellulaire")) {
            return section("Respiration cellulaire", """
La respiration cellulaire est un ensemble de réactions qui permet aux cellules de récupérer de l'énergie à partir de molécules organiques, notamment le glucose.

Bilan simplifié en présence de dioxygène :
Glucose + dioxygène → dioxyde de carbone + eau + énergie utilisable sous forme d'ATP.

Chez les cellules eucaryotes, plusieurs étapes ont lieu dans les mitochondries. L'ATP fournit de l'énergie utilisable pour les activités cellulaires.

La respiration cellulaire n'est pas la même chose que la respiration pulmonaire : la première se déroule dans les cellules, la seconde assure les échanges gazeux avec le milieu.""".trim())
        }

        if (has(s, "enzyme|enzymes")) {
            return section("Les enzymes", """
Une enzyme est un catalyseur biologique qui accélère une réaction chimique sans être consommé par cette réaction.

Notions essentielles :
• Substrat : molécule sur laquelle agit l'enzyme.
• Site actif : région où le substrat se fixe et où la réaction est facilitée.
• Spécificité : une enzyme agit sur un substrat ou un type de réaction particulier.
• Activité enzymatique : dépend notamment de la température, du pH et des concentrations en enzyme et en substrat.

Une température ou un pH trop éloigné des conditions adaptées peut modifier la structure de l'enzyme et réduire son activité.""".trim())
        }

        if (has(s, "globule rouge|globules rouges|globule blanc|globules blancs|plaquette|plaquettes")) {
            return section("Les éléments du sang", """
Le sang est un tissu liquide qui circule dans les vaisseaux.

• Plasma : partie liquide qui transporte notamment l'eau, les nutriments, les hormones et les déchets.
• Globules rouges (érythrocytes) : transportent principalement le dioxygène grâce à l'hémoglobine.
• Globules blancs (leucocytes) : participent à la défense immunitaire.
• Plaquettes : fragments cellulaires qui participent à la coagulation et à l'arrêt des saignements.

Les différents éléments du sang ont donc des rôles complémentaires.""".trim())
        }

        if (has(s, "coeur|sang|circulation|cardiovasculaire|vaisseau|artere|veine|capillaire")) {
            return section("Système cardiovasculaire", """
Le système cardiovasculaire transporte le sang et permet les échanges entre les organes.

• Cœur : pompe musculaire qui propulse le sang.
• Artères : conduisent le sang en partant du cœur.
• Veines : ramènent le sang vers le cœur.
• Capillaires : très petits vaisseaux où se font de nombreux échanges avec les tissus.
• Sang : transporte notamment les gaz respiratoires, les nutriments, les déchets et des cellules de défense.

Deux circuits :
• Circulation pulmonaire : cœur → poumons → cœur.
• Circulation systémique : cœur → organes → cœur.""".trim())
        }

        if (has(s, "poumon|respiratoire|alvéole|alveole|echange gazeux")) {
            return section("Appareil respiratoire", """
Fonction principale : apporter du dioxygène au sang et éliminer le dioxyde de carbone.

Trajet de l'air : nez ou bouche → pharynx → larynx → trachée → bronches → bronchioles → alvéoles pulmonaires.

Au niveau des alvéoles :
• Le dioxygène diffuse de l'air alvéolaire vers le sang.
• Le dioxyde de carbone diffuse du sang vers l'air alvéolaire.

Le diaphragme et les muscles intercostaux participent aux mouvements respiratoires.""".trim())
        }

        if (has(s, "digestion|digestif|intestin|estomac|nutriment|nutrition")) {
            return section("Appareil digestif et nutrition", """
La digestion transforme les aliments en molécules suffisamment petites pour être absorbées.

Étapes principales :
• Bouche : mastication et début de la digestion de certains glucides.
• Œsophage : conduit les aliments vers l'estomac.
• Estomac : brassage et digestion chimique, notamment des protéines.
• Intestin grêle : achève une grande partie de la digestion et absorbe la majorité des nutriments.
• Gros intestin : absorbe notamment de l'eau et participe à la formation des selles.

Les nutriments passent à travers la paroi intestinale et rejoignent le sang ou la lymphe.""".trim())
        }

        if (has(s, "immunitaire|immunite|defense|anticorps|lymphocyte|pathogene")) {
            return section("Système immunitaire", """
Le système immunitaire protège l'organisme contre les agents pathogènes et contribue à éliminer certaines cellules anormales.

Immunité innée :
• Réponse rapide et non spécifique.
• Comprend les barrières physiques et chimiques, l'inflammation et certaines cellules de défense.

Immunité adaptative :
• Réponse ciblée contre un antigène.
• Les lymphocytes B peuvent produire des anticorps.
• Les lymphocytes T participent à la coordination de la réponse ou à la destruction de cellules infectées.
• Une mémoire immunitaire peut rendre une réponse ultérieure plus rapide.""".trim())
        }

        if (has(s, "systeme nerveux|cerveau|neurone|moelle epiniere|nerf|nerfs")) {
            return section("Système nerveux", """
Le système nerveux reçoit des informations, les traite et coordonne les réponses de l'organisme.

Système nerveux central :
• Encéphale : comprend notamment le cerveau, le cervelet et le tronc cérébral.
• Moelle épinière : transmet des messages et intervient dans certains réflexes.

Système nerveux périphérique :
• Nerfs et ganglions qui relient le système central aux organes.

Le neurone est une cellule spécialisée dans la réception et la transmission de messages nerveux.""".trim())
        }

        if (has(s, "hormone|hormones|endocrinien|glande|glandes|insuline|glucagon|thyroide")) {
            return section("Système endocrinien", """
Le système endocrinien regroupe des glandes et des cellules qui libèrent des hormones. Les hormones circulent notamment dans le sang et agissent sur des cellules cibles qui possèdent les récepteurs adaptés.

Exemples :
• Pancréas : insuline et glucagon participent à la régulation de la glycémie.
• Thyroïde : produit des hormones qui influencent le métabolisme.
• Hypophyse : sécrète plusieurs hormones qui régulent d'autres fonctions endocrines.

Le système endocrinien communique par des messages chimiques, tandis que le système nerveux utilise principalement des messages nerveux.""".trim())
        }

        if (has(s, "rein|reins|urinaire|urine|nephron|nephron")) {
            return section("Appareil urinaire", """
Les reins filtrent le sang et participent à l'équilibre de l'eau, des ions et du pH. Ils contribuent aussi à éliminer certains déchets dans l'urine.

Trajet de l'urine :
reins → uretères → vessie → urètre.

Le néphron est l'unité fonctionnelle du rein. Il intervient dans la filtration, la réabsorption et la sécrétion de substances.""".trim())
        }

        if (has(s, "os|osseux|squelette|muscle|musculaire|articulation|tendon")) {
            return section("Système locomoteur", """
Le système locomoteur permet le soutien, la posture et les mouvements.

• Squelette : soutient le corps, protège certains organes et sert de support aux muscles.
• Articulations : relient les os et permettent différents mouvements.
• Muscles squelettiques : se contractent et tirent sur les os.
• Tendons : relient les muscles aux os.
• Ligaments : relient généralement des os entre eux et stabilisent les articulations.""".trim())
        }

        if (has(s, "reproduction|reproducteur|gamete|gametes|fecondation|ovule|spermatozoide|pollinisation")) {
            return section("Reproduction", """
Reproduction sexuée :
• Elle implique généralement la formation de gamètes haploïdes.
• La fécondation correspond à la fusion de deux gamètes.
• Elle rétablit le nombre diploïde de chromosomes et combine des informations génétiques parentales.

Reproduction asexuée :
• Elle ne nécessite pas de fusion de gamètes.
• Elle peut se faire par division, bourgeonnement, fragmentation ou multiplication végétative.
• Les descendants sont souvent génétiquement proches du parent, sauf mutations.

Chez les plantes à fleurs, la pollinisation est le transfert du pollen vers le stigmate ; elle précède la fécondation.""".trim())
        }

        if (has(s, "racine|tige|feuille|fleur|graine|plante|vegetal|xyleme|phloeme|seve")) {
            return section("Organisation et nutrition des plantes", """
• Racines : ancrent la plante et absorbent l'eau et les ions minéraux.
• Tige : soutient les organes aériens et participe au transport.
• Feuilles : principaux lieux de photosynthèse et d'échanges gazeux chez de nombreuses plantes.
• Fleurs : organes de reproduction chez les plantes à fleurs.
• Graines : contiennent un embryon et des réserves.

Transport :
• Xylème : transporte principalement l'eau et les sels minéraux des racines vers les parties aériennes.
• Phloème : distribue les substances organiques vers les organes qui en ont besoin.""".trim())
        }

        if (has(s, "glucide|glucides|lipide|lipides|proteine|proteines|vitamine|vitamines|sels mineraux|nutriment")) {
            return section("Les grandes familles de nutriments", """
• Glucides : source d'énergie ; certains servent aussi de réserve ou de structure.
• Lipides : réserve énergétique, constituants des membranes et molécules de signalisation.
• Protéines : rôles structuraux, enzymatiques, de transport et de défense.
• Vitamines : molécules nécessaires en petites quantités à de nombreuses fonctions.
• Sels minéraux : participent notamment à la structure, à l'équilibre hydrique et aux réactions biologiques.
• Eau : milieu des réactions et des échanges de l'organisme.

Une alimentation équilibrée apporte différents nutriments en quantités adaptées aux besoins.""".trim())
        }

        if (has(s, "ecosysteme|ecologie|chaine alimentaire|reseau trophique|biotope|biocenose|biodiversite")) {
            return section("Écologie et écosystèmes", """
Un écosystème comprend :
• Biotope : milieu physique et conditions de vie.
• Biocénose : ensemble des êtres vivants qui occupent ce milieu.
• Interactions : relations entre organismes et avec leur environnement.

Dans une chaîne alimentaire :
• Producteurs : fabriquent leur matière organique, souvent par photosynthèse.
• Consommateurs : se nourrissent d'autres organismes.
• Décomposeurs : transforment la matière organique morte et contribuent au recyclage des éléments.

La biodiversité désigne la diversité du vivant à plusieurs niveaux : diversité des écosystèmes, des espèces et diversité génétique.""".trim())
        }

        if (has(s, "evolution|selection naturelle|adaptation|fossile|fossiles")) {
            return section("Évolution biologique", """
L'évolution biologique correspond aux changements des caractéristiques héréditaires des populations au fil des générations.

Mécanismes importants :
• Mutations : créent de nouvelles variantes génétiques.
• Sélection naturelle : certaines variantes deviennent plus fréquentes lorsqu'elles favorisent le succès reproducteur dans un environnement donné.
• Dérive génétique : changements aléatoires des fréquences alléliques.
• Flux génétique : échanges d'allèles entre populations.

Les fossiles, les comparaisons anatomiques et les données moléculaires apportent des indices sur l'histoire évolutive du vivant.""".trim())
        }

        if (has(s, "classification|classer|espece|especes|regne|taxonomie")) {
            return section("Classification du vivant", """
La classification scientifique regroupe les organismes en fonction de leurs caractères et de leurs liens de parenté évolutive.

Niveaux classiques, du plus large au plus précis :
domaine → règne → embranchement → classe → ordre → famille → genre → espèce.

Le nom scientifique d'une espèce est binomial : nom du genre avec une majuscule, suivi de l'épithète spécifique en minuscule.""".trim())
        }

        if (has(s, "vaccin|vaccination")) {
            return section("Vaccination et mémoire immunitaire", """
Un vaccin entraîne le système immunitaire à reconnaître un agent infectieux ou une partie de celui-ci, sans provoquer la maladie visée dans les conditions normales d'utilisation.

Après vaccination, le système immunitaire peut développer une mémoire : lors d'une rencontre ultérieure avec l'agent ciblé, la réponse peut être plus rapide et plus efficace.

Les vaccins ne sont pas des antibiotiques. Les antibiotiques agissent contre certaines bactéries, pas contre les virus.""".trim())
        }

        if (has(s, "mutation|mutations")) {
            return section("Mutations génétiques", """
Une mutation est une modification de la séquence de l'ADN.

À retenir :
• Elle peut apparaître spontanément lors de la réplication de l'ADN ou être favorisée par certains agents mutagènes.
• Elle peut être sans effet, défavorable ou parfois avantageuse selon le contexte.
• Une mutation présente dans une cellule à l'origine des gamètes peut être transmise à la descendance ; une mutation limitée à une cellule du corps n'est généralement pas héréditaire.
• Les mutations contribuent à la diversité génétique.""".trim())
        }

        if (has(s, "fermentation")) {
            return section("Fermentation", """
La fermentation est une voie métabolique qui permet à certaines cellules de produire une quantité limitée d'ATP sans utiliser la chaîne respiratoire aérobie.

Exemples :
• Fermentation lactique : produit notamment du lactate ; elle intervient dans certaines bactéries et dans les muscles lorsque l'apport en dioxygène ne suffit pas aux besoins.
• Fermentation alcoolique : réalisée par certaines levures ; elle produit de l'éthanol et du dioxyde de carbone.

La fermentation est utilisée dans la fabrication de certains aliments, comme le pain et des produits laitiers fermentés.""".trim())
        }

        if (has(s, "animal|animaux|zoologie")) {
            return section("Les animaux", """
Les animaux sont des organismes eucaryotes pluricellulaires qui se nourrissent de matière organique et dont les cellules ne possèdent pas de paroi de cellulose.

Grandes caractéristiques :
• Les cellules sont organisées en tissus chez la plupart des animaux.
• Beaucoup d'animaux peuvent se déplacer au moins à un stade de leur vie.
• Ils possèdent des modes de reproduction variés, souvent sexués.
• Ils présentent une grande diversité de formes, de modes de vie et d'adaptations.

On distingue notamment les vertébrés (avec colonne vertébrale) et de nombreux groupes d'invertébrés.""".trim())
        }

        if (has(s, "botanique|fleur|pollinisation|graine|germination")) {
            return section("Reproduction des plantes à fleurs", """
La fleur est l'organe de reproduction des angiospermes.

• Étamines : parties reproductrices mâles qui produisent le pollen.
• Pistil : partie reproductrice femelle comprenant notamment le stigmate, le style et l'ovaire.
• Pollinisation : transfert du pollen vers le stigmate.
• Fécondation : fusion des cellules reproductrices.
• Après la fécondation, l'ovule devient généralement une graine et l'ovaire se transforme en fruit.

La germination commence lorsque la graine placée dans des conditions favorables reprend son développement.""".trim())
        }

        if (has(s, "virus|virale|microbe|microorganisme|microorganismes|champignon|champignons")) {
            return section("Microorganismes, virus et champignons", """
Bactéries :
• Organismes unicellulaires procaryotes.
• Certaines sont utiles, d'autres peuvent provoquer des maladies.

Champignons :
• Organismes eucaryotes.
• Peuvent être unicellulaires, comme les levures, ou pluricellulaires, comme les moisissures et les champignons visibles.

Virus :
• Agents infectieux constitués d'un matériel génétique entouré d'une capside, parfois d'une enveloppe.
• Ne possèdent pas de métabolisme autonome complet et se multiplient en utilisant une cellule hôte.
• Les antibiotiques n'agissent pas contre les virus.""".trim())
        }

        if (has(s, "organe|organes|anatomie|appareil|systeme|tissu|tissus")) {
            return section("Organisation du corps vivant", """
Niveaux d'organisation :
molécules → organites → cellules → tissus → organes → appareils ou systèmes → organisme.

Un tissu est un ensemble organisé de cellules qui contribuent à une fonction.
Un organe est une structure formée de plusieurs tissus qui coopèrent.
Un appareil ou système regroupe des organes qui participent à une grande fonction de l'organisme.""".trim())
        }

        if (has(s, "biologie|biologique|vivant|etre vivant|organisme|organismes")) {
            return section("La biologie", """
La biologie est la science qui étudie les êtres vivants, leur organisation, leur fonctionnement, leur reproduction, leur évolution et leurs relations avec l'environnement.

Principales branches :
• Biologie cellulaire : étude des cellules.
• Génétique : étude de l'hérédité et de la variation.
• Anatomie : étude des structures du corps.
• Physiologie : étude du fonctionnement des organes et organismes.
• Écologie : étude des relations entre les êtres vivants et leur milieu.
• Microbiologie : étude des microorganismes.
• Botanique : étude des végétaux.
• Zoologie : étude des animaux.

Organisation générale : cellule → tissu → organe → appareil/système → organisme.""".trim())
        }

        return "J'ai reconnu une question de biologie. Pour donner une réponse précise, indique le thème : cellule, génétique, reproduction, anatomie, physiologie, nutrition, microbiologie, botanique, écologie ou évolution. Tu peux aussi écrire « définis… », « explique… », « compare… » ou « quel est le rôle de… »."
    }
}
