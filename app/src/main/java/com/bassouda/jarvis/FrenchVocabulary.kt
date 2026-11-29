package com.bassouda.jarvis

import java.text.Normalizer
import java.util.Locale

/**
 * Dictionnaire pédagogique local de l'étape 5.
 * Il explique les mots fréquents des énoncés de lycée et prépare la future
 * passerelle vers les quatre matières, sans résoudre leurs exercices.
 */
object FrenchVocabulary {
    data class Entry(val word: String, val definition: String, val variants: List<String>, val domain: String)

    private fun norm(value: String): String =
        Normalizer.normalize(value.lowercase(Locale.ROOT), Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
            .replace('’', '\'')
            .replace(Regex("[^a-z0-9' -]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

    private val entries = listOf(
        Entry("abscisse", "L'abscisse est la coordonnée horizontale d'un point dans un repère.", listOf("coordonnée horizontale", "axe horizontal"), "mathématiques"),
        Entry("ordonnée", "L'ordonnée est la coordonnée verticale d'un point dans un repère.", listOf("coordonnée verticale", "axe vertical"), "mathématiques"),
        Entry("équation", "Une équation est une égalité contenant une ou plusieurs inconnues.", listOf("égalité à résoudre", "relation avec inconnue"), "mathématiques"),
        Entry("inéquation", "Une inéquation est une comparaison contenant une inconnue.", listOf("inégalité à résoudre", "comparaison avec inconnue"), "mathématiques"),
        Entry("inconnue", "Une inconnue est une valeur que l'on cherche dans un problème ou une équation.", listOf("valeur recherchée", "valeur à déterminer", "variable inconnue"), "mathématiques"),
        Entry("variable", "Une variable est une quantité représentée par un symbole et qui peut prendre différentes valeurs.", listOf("grandeur variable", "lettre représentant une valeur"), "mathématiques"),
        Entry("fonction", "Une fonction associe à chaque valeur autorisée d'une variable une valeur déterminée.", listOf("application", "correspondance entre valeurs", "dépendance"), "mathématiques"),
        Entry("domaine de définition", "Le domaine de définition est l'ensemble des valeurs pour lesquelles une expression ou une fonction existe.", listOf("ensemble de définition", "valeurs autorisées"), "mathématiques"),
        Entry("racine carrée", "La racine carrée d'un nombre positif est le nombre positif dont le carré donne ce nombre.", listOf("racine", "sqrt"), "mathématiques"),
        Entry("puissance", "Une puissance représente une multiplication répétée d'un même facteur lorsque l'exposant est entier positif.", listOf("exposant", "élever à une puissance"), "mathématiques"),
        Entry("fraction", "Une fraction représente un quotient entre un numérateur et un dénominateur non nul.", listOf("quotient", "rapport de deux nombres"), "mathématiques"),
        Entry("numérateur", "Le numérateur est le nombre placé au-dessus de la barre d'une fraction.", listOf("terme du haut de la fraction"), "mathématiques"),
        Entry("dénominateur", "Le dénominateur est le nombre placé sous la barre d'une fraction ; il ne peut pas être nul.", listOf("terme du bas de la fraction"), "mathématiques"),
        Entry("proportionnalité", "Deux grandeurs sont proportionnelles lorsque l'une s'obtient en multipliant l'autre par une constante.", listOf("grandeurs proportionnelles", "coefficient de proportionnalité"), "mathématiques"),
        Entry("pourcentage", "Un pourcentage exprime une proportion sur cent.", listOf("taux pour cent", "part sur cent"), "mathématiques"),
        Entry("moyenne", "La moyenne arithmétique s'obtient en additionnant les valeurs puis en divisant par leur nombre.", listOf("moyenne arithmétique", "valeur moyenne"), "mathématiques"),
        Entry("médiane", "La médiane est la valeur qui partage une série ordonnée en deux groupes de même effectif.", listOf("valeur centrale d'une série"), "mathématiques"),
        Entry("étendue", "L'étendue d'une série est la différence entre sa plus grande et sa plus petite valeur.", listOf("écart maximal-minimal"), "mathématiques"),
        Entry("vecteur", "Un vecteur est un objet mathématique caractérisé par une direction, un sens et une norme.", listOf("direction et sens", "segment orienté"), "mathématiques"),
        Entry("dérivée", "La dérivée mesure le taux de variation instantané d'une fonction en un point.", listOf("taux de variation instantané", "nombre dérivé"), "mathématiques"),
        Entry("limite", "La limite décrit la valeur vers laquelle tend une fonction ou une suite.", listOf("valeur limite", "comportement à l'approche"), "mathématiques"),
        Entry("intégrale", "Une intégrale permet notamment de calculer une accumulation ou l'aire algébrique sous une courbe.", listOf("intégration", "aire sous une courbe"), "mathématiques"),
        Entry("probabilité", "Une probabilité mesure la possibilité qu'un événement se produise, entre zéro et un.", listOf("chance", "possibilité d'un événement"), "mathématiques"),
        Entry("statistique", "La statistique consiste à recueillir, organiser, représenter et analyser des données.", listOf("étude de données", "analyse statistique"), "mathématiques"),

        Entry("force", "Une force est une action mécanique capable de modifier le mouvement d'un objet ou de le déformer.", listOf("action mécanique", "poussée", "traction"), "physique"),
        Entry("masse", "La masse mesure l'inertie d'un corps et s'exprime en kilogrammes dans le système international.", listOf("quantité de matière", "masse d'un objet"), "physique"),
        Entry("poids", "Le poids est la force gravitationnelle exercée par un astre sur un corps.", listOf("force de pesanteur", "attraction gravitationnelle"), "physique"),
        Entry("vitesse", "La vitesse décrit la distance parcourue par unité de temps ; elle peut être moyenne ou instantanée.", listOf("rapidité du mouvement", "distance par temps"), "physique"),
        Entry("accélération", "L'accélération mesure la variation de la vitesse par unité de temps.", listOf("variation de vitesse", "taux de variation de la vitesse"), "physique"),
        Entry("déplacement", "Le déplacement est le changement de position entre un point initial et un point final.", listOf("variation de position", "trajet orienté"), "physique"),
        Entry("trajectoire", "La trajectoire est l'ensemble des positions successives occupées par un mobile.", listOf("chemin suivi", "chemin du mobile"), "physique"),
        Entry("énergie cinétique", "L'énergie cinétique est l'énergie qu'un corps possède en raison de son mouvement.", listOf("énergie du mouvement"), "physique"),
        Entry("énergie potentielle", "L'énergie potentielle est une énergie liée à la position ou à la configuration d'un système.", listOf("énergie de position"), "physique"),
        Entry("énergie mécanique", "L'énergie mécanique est la somme de l'énergie cinétique et de l'énergie potentielle dans un système défini.", listOf("somme des énergies cinétique et potentielle"), "physique"),
        Entry("puissance", "La puissance est l'énergie transférée ou le travail effectué par unité de temps.", listOf("énergie par seconde", "débit d'énergie"), "physique"),
        Entry("travail mécanique", "Le travail d'une force mesure le transfert d'énergie dû à cette force pendant un déplacement.", listOf("travail d'une force", "transfert d'énergie mécanique"), "physique"),
        Entry("pression", "La pression est la force exercée perpendiculairement par unité de surface.", listOf("force par surface", "pression d'un fluide"), "physique"),
        Entry("masse volumique", "La masse volumique est la masse d'un matériau divisée par le volume qu'il occupe.", listOf("masse par volume", "densité de masse"), "physique"),
        Entry("intensité électrique", "L'intensité électrique mesure le débit de charges électriques traversant une section d'un conducteur.", listOf("courant électrique", "débit de charges"), "physique"),
        Entry("tension électrique", "La tension électrique est la différence de potentiel électrique entre deux points.", listOf("différence de potentiel", "voltage"), "physique"),
        Entry("résistance électrique", "La résistance électrique caractérise l'opposition d'un dipôle au passage du courant.", listOf("opposition au courant", "résistance d'un conducteur"), "physique"),
        Entry("fréquence", "La fréquence est le nombre de répétitions d'un phénomène périodique par seconde.", listOf("nombre de cycles par seconde", "cadence périodique"), "physique"),
        Entry("période", "La période est la durée nécessaire pour effectuer un cycle complet d'un phénomène périodique.", listOf("durée d'un cycle"), "physique"),
        Entry("longueur d'onde", "La longueur d'onde est la distance parcourue par une onde pendant une période.", listOf("distance entre deux points en phase"), "physique"),
        Entry("chaleur", "La chaleur est un transfert d'énergie thermique entre des systèmes à températures différentes.", listOf("transfert thermique", "énergie thermique transférée"), "physique"),
        Entry("température", "La température caractérise l'état thermique d'un corps.", listOf("état thermique", "degré de chaleur"), "physique"),
        Entry("réfraction", "La réfraction est le changement de direction d'une onde lorsqu'elle passe d'un milieu à un autre.", listOf("déviation de la lumière", "changement de milieu"), "physique"),
        Entry("réflexion", "La réflexion est le renvoi d'une onde par une surface ou une interface.", listOf("renvoi d'une onde", "rebond de la lumière"), "physique"),

        Entry("atome", "Un atome est une entité constituée d'un noyau entouré d'électrons.", listOf("unité de base d'un élément", "structure atomique"), "chimie"),
        Entry("molécule", "Une molécule est un assemblage électriquement neutre d'atomes liés entre eux.", listOf("assemblage d'atomes", "entité moléculaire"), "chimie"),
        Entry("ion", "Un ion est un atome ou un groupe d'atomes qui porte une charge électrique.", listOf("particule chargée", "cation ou anion"), "chimie"),
        Entry("cation", "Un cation est un ion chargé positivement.", listOf("ion positif"), "chimie"),
        Entry("anion", "Un anion est un ion chargé négativement.", listOf("ion négatif"), "chimie"),
        Entry("élément chimique", "Un élément chimique regroupe les atomes qui possèdent le même nombre de protons.", listOf("élément", "même numéro atomique"), "chimie"),
        Entry("numéro atomique", "Le numéro atomique est le nombre de protons présents dans le noyau d'un atome.", listOf("nombre de protons", "z"), "chimie"),
        Entry("nombre de masse", "Le nombre de masse est le nombre total de protons et de neutrons dans un noyau.", listOf("protons plus neutrons", "a"), "chimie"),
        Entry("isotope", "Des isotopes sont des atomes d'un même élément ayant des nombres de neutrons différents.", listOf("atomes de même élément", "noyaux isotopiques"), "chimie"),
        Entry("liaison chimique", "Une liaison chimique est une interaction qui maintient des atomes associés dans une entité chimique.", listOf("liaison entre atomes", "liaison covalente ou ionique"), "chimie"),
        Entry("réaction chimique", "Une réaction chimique transforme des réactifs en produits par réorganisation des atomes.", listOf("transformation chimique", "réactifs et produits"), "chimie"),
        Entry("réactif", "Un réactif est une espèce chimique présente au départ et consommée ou transformée au cours d'une réaction.", listOf("substance de départ", "espèce réagissante"), "chimie"),
        Entry("produit", "Un produit est une espèce chimique formée au cours d'une réaction chimique.", listOf("substance formée", "espèce produite"), "chimie"),
        Entry("équation chimique", "Une équation chimique représente symboliquement les réactifs et les produits d'une réaction.", listOf("écriture d'une réaction", "bilan chimique"), "chimie"),
        Entry("mole", "La mole est l'unité de quantité de matière ; une mole contient le nombre d'Avogadro d'entités.", listOf("quantité de matière", "unité mol"), "chimie"),
        Entry("masse molaire", "La masse molaire est la masse d'une mole d'une espèce chimique.", listOf("masse d'une mole"), "chimie"),
        Entry("concentration molaire", "La concentration molaire est la quantité de matière de soluté par volume de solution.", listOf("molarité", "moles par litre"), "chimie"),
        Entry("solution", "Une solution est un mélange homogène constitué d'un solvant et d'un ou plusieurs solutés.", listOf("mélange homogène", "mélange soluté-solvant"), "chimie"),
        Entry("soluté", "Le soluté est l'espèce dissoute dans un solvant pour former une solution.", listOf("substance dissoute"), "chimie"),
        Entry("solvant", "Le solvant est le constituant qui dissout le soluté dans une solution.", listOf("liquide dissolvant", "milieu de dissolution"), "chimie"),
        Entry("dilution", "La dilution consiste à diminuer la concentration d'une solution en ajoutant du solvant.", listOf("diminution de concentration", "ajout de solvant"), "chimie"),
        Entry("ph", "Le pH est une grandeur qui caractérise l'acidité ou la basicité d'une solution aqueuse.", listOf("potentiel hydrogène", "mesure acidité basicité"), "chimie"),
        Entry("acide", "Un acide est une espèce chimique capable notamment de céder un proton dans le modèle de Brønsted.", listOf("donneur de proton", "solution acide"), "chimie"),
        Entry("base", "Une base est une espèce chimique capable notamment de capter un proton dans le modèle de Brønsted.", listOf("accepteur de proton", "solution basique"), "chimie"),
        Entry("oxydation", "L'oxydation est une transformation au cours de laquelle une espèce perd des électrons.", listOf("perte d'électrons"), "chimie"),
        Entry("réduction", "La réduction est une transformation au cours de laquelle une espèce gagne des électrons.", listOf("gain d'électrons"), "chimie"),
        Entry("catalyseur", "Un catalyseur accélère une réaction chimique sans être consommé globalement par celle-ci.", listOf("accélérateur de réaction", "catalyse"), "chimie"),
        Entry("précipité", "Un précipité est un solide qui apparaît dans une solution lors d'une réaction ou d'un changement de conditions.", listOf("solide formé en solution"), "chimie"),

        Entry("cellule", "La cellule est l'unité structurale et fonctionnelle de base des êtres vivants.", listOf("unité du vivant", "unité fondamentale de la vie"), "biologie"),
        Entry("membrane plasmique", "La membrane plasmique délimite la cellule et contrôle les échanges avec son environnement.", listOf("membrane cellulaire", "enveloppe de la cellule"), "biologie"),
        Entry("cytoplasme", "Le cytoplasme est le contenu cellulaire situé entre la membrane plasmique et le noyau chez les cellules qui en possèdent un.", listOf("milieu intérieur de la cellule"), "biologie"),
        Entry("noyau", "Le noyau des cellules eucaryotes contient l'essentiel de leur ADN et participe au contrôle des activités cellulaires.", listOf("noyau cellulaire", "centre génétique"), "biologie"),
        Entry("mitochondrie", "La mitochondrie est un organite impliqué dans la production d'ATP lors de la respiration cellulaire.", listOf("organite énergétique", "centrale énergétique de la cellule"), "biologie"),
        Entry("chloroplaste", "Le chloroplaste est un organite des végétaux et de certaines algues où se déroule la photosynthèse.", listOf("organite photosynthétique"), "biologie"),
        Entry("photosynthèse", "La photosynthèse utilise l'énergie lumineuse pour fabriquer de la matière organique à partir notamment d'eau et de dioxyde de carbone.", listOf("fabrication de matière organique par la lumière", "activité chlorophyllienne"), "biologie"),
        Entry("respiration cellulaire", "La respiration cellulaire libère de l'énergie utilisable par la cellule à partir de molécules organiques, généralement avec consommation de dioxygène.", listOf("production d'atp", "respiration des cellules"), "biologie"),
        Entry("adn", "L'ADN est la molécule qui porte l'information génétique chez les êtres vivants cellulaires.", listOf("acide désoxyribonucléique", "support de l'information génétique"), "biologie"),
        Entry("arn", "L'ARN est une molécule impliquée notamment dans l'expression de l'information génétique.", listOf("acide ribonucléique"), "biologie"),
        Entry("gène", "Un gène est une portion d'ADN qui contribue à la production d'un ARN fonctionnel ou d'un produit participant à un caractère.", listOf("unité d'information génétique", "portion d'adn"), "biologie"),
        Entry("chromosome", "Un chromosome est une structure formée d'ADN associé à des protéines et portant des gènes.", listOf("support organisé des gènes"), "biologie"),
        Entry("allèle", "Un allèle est une version d'un même gène.", listOf("variante d'un gène", "version génétique"), "biologie"),
        Entry("mitose", "La mitose est une division cellulaire qui produit généralement deux cellules filles génétiquement semblables à la cellule mère.", listOf("division cellulaire conforme"), "biologie"),
        Entry("méiose", "La méiose est une succession de divisions cellulaires qui produit des cellules haploïdes impliquées dans la reproduction sexuée.", listOf("division de formation des gamètes"), "biologie"),
        Entry("fécondation", "La fécondation est la fusion de deux gamètes qui forme une cellule-œuf.", listOf("fusion des gamètes", "union des cellules reproductrices"), "biologie"),
        Entry("gamète", "Un gamète est une cellule reproductrice qui participe à la fécondation.", listOf("cellule sexuelle", "cellule reproductrice"), "biologie"),
        Entry("enzyme", "Une enzyme est un catalyseur biologique qui accélère une réaction chimique dans un organisme.", listOf("catalyseur biologique", "protéine enzymatique"), "biologie"),
        Entry("écosystème", "Un écosystème comprend un milieu de vie et les êtres vivants qui interagissent entre eux et avec ce milieu.", listOf("milieu et êtres vivants", "système écologique"), "biologie"),
        Entry("biodiversité", "La biodiversité désigne la diversité du vivant à plusieurs niveaux, notamment les écosystèmes, les espèces et les gènes.", listOf("diversité biologique", "variété du vivant"), "biologie"),
        Entry("mutation", "Une mutation est une modification durable de la séquence de l'ADN.", listOf("modification génétique", "changement de séquence d'adn"), "biologie"),
        Entry("sélection naturelle", "La sélection naturelle est un mécanisme de l'évolution où certains caractères héréditaires deviennent plus fréquents parce qu'ils favorisent la reproduction dans un environnement donné.", listOf("tri naturel des caractères", "mécanisme évolutif"), "biologie"),
        Entry("vaccination", "La vaccination prépare le système immunitaire à reconnaître un agent infectieux ou un antigène et à mieux réagir lors d'une exposition ultérieure.", listOf("immunisation par vaccin", "prévention immunitaire"), "biologie"),
        Entry("anticorps", "Un anticorps est une protéine produite par certaines cellules immunitaires et capable de reconnaître spécifiquement un antigène.", listOf("immunoglobuline", "protéine de défense"), "biologie"),
        Entry("bactérie", "Une bactérie est un micro-organisme unicellulaire procaryote.", listOf("microbe bactérien", "organisme procaryote"), "biologie"),
        Entry("virus", "Un virus est un agent infectieux qui ne peut se multiplier qu'en utilisant une cellule hôte.", listOf("agent infectieux viral", "particule virale"), "biologie"),
        Entry("organe", "Un organe est une partie d'un organisme constituée de plusieurs tissus qui assurent une ou plusieurs fonctions.", listOf("partie du corps", "structure fonctionnelle"), "biologie"),
        Entry("tissu", "Un tissu est un ensemble organisé de cellules et de leur environnement qui participent à une fonction.", listOf("ensemble de cellules"), "biologie"),
        Entry("système nerveux", "Le système nerveux reçoit, traite et transmet des informations afin de coordonner les activités de l'organisme.", listOf("réseau nerveux", "cerveau moelle nerfs"), "biologie"),
        Entry("circulation sanguine", "La circulation sanguine est le déplacement du sang dans les vaisseaux sous l'action du cœur.", listOf("circulation du sang", "transport sanguin"), "biologie"),
        Entry("alvéole pulmonaire", "Une alvéole pulmonaire est une petite structure du poumon où se déroulent les échanges gazeux entre l'air et le sang.", listOf("lieu des échanges gazeux", "alvéoles des poumons"), "biologie"),
        Entry("digestion", "La digestion transforme les aliments en nutriments absorbables par l'organisme.", listOf("transformation des aliments", "dégradation des aliments"), "biologie"),
        Entry("nutriment", "Un nutriment est une substance simple pouvant être absorbée et utilisée par l'organisme.", listOf("substance nutritive absorbable"), "biologie"),
        Entry("pollinisation", "La pollinisation est le transfert du pollen vers le stigmate d'une fleur, étape importante de la reproduction de nombreuses plantes.", listOf("transport du pollen", "transfert du pollen"), "biologie"),

        Entry("hypothèse", "Une hypothèse est une explication provisoire ou une proposition que l'on peut confronter à des observations ou à des expériences.", listOf("supposition à vérifier", "proposition provisoire"), "méthode scientifique"),
        Entry("expérience", "Une expérience est une démarche organisée qui permet d'observer un phénomène ou de tester une hypothèse.", listOf("essai scientifique", "protocole expérimental"), "méthode scientifique"),
        Entry("observation", "Une observation est une information recueillie en examinant un phénomène avec les sens ou des instruments.", listOf("constat", "donnée observée"), "méthode scientifique"),
        Entry("résultat", "Un résultat est une information obtenue après un calcul, une observation ou une expérience.", listOf("valeur obtenue", "constat final"), "méthode scientifique"),
        Entry("conclusion", "Une conclusion répond à la question posée en s'appuyant sur les résultats et le raisonnement.", listOf("bilan raisonné", "réponse finale justifiée"), "méthode scientifique"),
        Entry("protocole", "Un protocole est une suite organisée d'étapes et de consignes pour réaliser une expérience ou une procédure.", listOf("procédure expérimentale", "marche à suivre"), "méthode scientifique"),
        Entry("variable indépendante", "La variable indépendante est le facteur que l'on choisit de modifier dans une expérience.", listOf("facteur manipulé", "paramètre modifié"), "méthode scientifique"),
        Entry("variable dépendante", "La variable dépendante est le facteur mesuré pour observer l'effet d'une modification.", listOf("grandeur mesurée", "réponse observée"), "méthode scientifique"),
        Entry("unité internationale", "Une unité internationale est une unité appartenant au système international d'unités.", listOf("unité si", "unité du système international"), "méthode scientifique"),
        Entry("incertitude", "Une incertitude exprime la marge de doute associée à une mesure ou à un résultat.", listOf("marge d'erreur", "doute de mesure"), "méthode scientifique"),
        Entry("polynôme", "Un polynôme est une somme finie de termes constitués de coefficients et de puissances entières positives ou nulles d'une variable.", listOf("expression polynomiale", "somme de monômes"), "mathématiques"),
        Entry("discriminant", "Le discriminant d'une équation du second degré permet notamment de connaître le nombre de ses solutions réelles.", listOf("delta", "quantité b carré moins quatre ac"), "mathématiques"),
        Entry("logarithme", "Le logarithme d'un nombre dans une base donnée est l'exposant auquel il faut élever cette base pour obtenir ce nombre.", listOf("log", "logarithme décimal", "logarithme népérien"), "mathématiques"),
        Entry("suite numérique", "Une suite numérique est une liste ordonnée de nombres définis selon un rang entier.", listOf("suite de nombres", "termes successifs"), "mathématiques"),
        Entry("suite arithmétique", "Une suite arithmétique est une suite où la différence entre deux termes consécutifs est constante.", listOf("suite à raison constante"), "mathématiques"),
        Entry("suite géométrique", "Une suite géométrique est une suite où le quotient de deux termes consécutifs est constant lorsque ce quotient est défini.", listOf("suite à raison multiplicative"), "mathématiques"),
        Entry("intervalle", "Un intervalle est un ensemble de nombres réels compris entre deux bornes, avec des bornes éventuellement incluses ou exclues.", listOf("ensemble entre deux bornes"), "mathématiques"),
        Entry("asymptote", "Une asymptote est une droite dont une courbe se rapproche de plus en plus dans certaines conditions.", listOf("droite asymptotique"), "mathématiques"),

        Entry("champ gravitationnel", "Le champ gravitationnel décrit la force gravitationnelle exercée par unité de masse en un point de l'espace.", listOf("champ de gravité", "intensité de pesanteur locale"), "physique"),
        Entry("champ électrique", "Le champ électrique décrit la force électrique exercée par unité de charge positive en un point.", listOf("champ électrostatique"), "physique"),
        Entry("charge électrique", "La charge électrique est une propriété de la matière responsable des interactions électriques.", listOf("quantité d'électricité", "charge positive ou négative"), "physique"),
        Entry("conducteur", "Un conducteur est un matériau dans lequel des charges électriques peuvent se déplacer relativement facilement.", listOf("matériau conducteur", "bon conducteur"), "physique"),
        Entry("isolant", "Un isolant est un matériau qui s'oppose fortement au déplacement des charges électriques.", listOf("matériau isolant", "mauvais conducteur"), "physique"),
        Entry("circuit électrique", "Un circuit électrique est un ensemble de composants reliés permettant la circulation du courant lorsqu'il est fermé.", listOf("boucle électrique", "montage électrique"), "physique"),
        Entry("résultante", "La résultante est la force unique équivalente à l'ensemble de plusieurs forces appliquées à un système.", listOf("somme vectorielle des forces", "force résultante"), "physique"),
        Entry("poussée d'archimède", "La poussée d'Archimède est la force verticale dirigée vers le haut exercée par un fluide sur un corps immergé.", listOf("force de flottabilité", "poussée du fluide"), "physique"),
        Entry("oscillation", "Une oscillation est une variation répétée d'un système autour d'une position ou d'un état d'équilibre.", listOf("mouvement oscillatoire", "variation périodique"), "physique"),

        Entry("électron", "L'électron est une particule élémentaire portant une charge électrique négative.", listOf("particule négative", "électron atomique"), "chimie"),
        Entry("proton", "Le proton est une particule portant une charge électrique positive et présente dans le noyau atomique.", listOf("particule positive du noyau"), "chimie"),
        Entry("neutron", "Le neutron est une particule électriquement neutre présente dans le noyau atomique.", listOf("particule neutre du noyau"), "chimie"),
        Entry("tableau périodique", "Le tableau périodique classe les éléments chimiques selon leur numéro atomique et leurs propriétés.", listOf("classification périodique", "tableau de Mendeleïev"), "chimie"),
        Entry("réactif limitant", "Le réactif limitant est le réactif entièrement consommé en premier et qui fixe l'avancement maximal d'une réaction.", listOf("réactif consommé en premier", "réactif en défaut"), "chimie"),
        Entry("rendement", "Le rendement d'une transformation compare la quantité réellement obtenue à la quantité théorique attendue.", listOf("rendement chimique", "rapport réel sur théorique"), "chimie"),
        Entry("combustion", "Une combustion est une réaction chimique d'oxydation rapide qui libère généralement de l'énergie.", listOf("réaction de combustion", "brûlage"), "chimie"),
        Entry("mélange homogène", "Un mélange homogène présente un aspect uniforme et ne permet pas de distinguer ses constituants à l'œil nu.", listOf("mélange uniforme", "solution homogène"), "chimie"),
        Entry("mélange hétérogène", "Un mélange hétérogène présente plusieurs constituants ou phases que l'on peut distinguer.", listOf("mélange non uniforme", "plusieurs phases"), "chimie"),

        Entry("protéine", "Une protéine est une molécule constituée d'une ou plusieurs chaînes d'acides aminés et assurant de nombreuses fonctions biologiques.", listOf("chaîne d'acides aminés", "protide"), "biologie"),
        Entry("glucide", "Un glucide est une famille de molécules organiques comprenant notamment les sucres et l'amidon.", listOf("sucre", "hydrate de carbone"), "biologie"),
        Entry("lipide", "Un lipide est une molécule organique généralement peu soluble dans l'eau, jouant notamment un rôle énergétique et structural.", listOf("matière grasse", "graisse"), "biologie"),
        Entry("hormone", "Une hormone est un messager chimique produit par des cellules ou des organes et agissant sur des cellules cibles.", listOf("messager chimique", "signal hormonal"), "biologie"),
        Entry("neurone", "Un neurone est une cellule spécialisée dans la réception, le traitement et la transmission de signaux nerveux.", listOf("cellule nerveuse"), "biologie"),
        Entry("synapse", "Une synapse est une zone de communication entre un neurone et une autre cellule.", listOf("jonction neuronale", "zone de transmission nerveuse"), "biologie"),
        Entry("chaîne alimentaire", "Une chaîne alimentaire représente les relations alimentaires successives entre des organismes d'un écosystème.", listOf("chaîne trophique", "relations alimentaires"), "biologie"),
        Entry("producteur primaire", "Un producteur primaire fabrique sa matière organique à partir de matière minérale, généralement grâce à une source d'énergie.", listOf("organisme autotrophe", "producteur de matière organique"), "biologie"),
        Entry("décomposeur", "Un décomposeur transforme la matière organique morte et contribue au recyclage des éléments dans l'écosystème.", listOf("organisme décomposeur", "recycleur de matière"), "biologie"),
        Entry("homéostasie", "L'homéostasie est la capacité d'un organisme à maintenir relativement stables certaines caractéristiques de son milieu intérieur.", listOf("équilibre du milieu intérieur", "régulation interne"), "biologie")

,
        Entry("dissertation", "Une dissertation est un texte argumentatif organisé qui répond à une problématique au moyen d'un raisonnement structuré.", listOf("devoir argumentatif", "composition"), "expression écrite"),
        Entry("problématique", "La problématique est la question centrale à laquelle le devoir ou le texte doit répondre.", listOf("question centrale", "problème directeur"), "expression écrite"),
        Entry("thèse", "La thèse est l'idée ou la position principale défendue par un auteur ou dans un raisonnement.", listOf("opinion défendue", "position principale"), "expression écrite"),
        Entry("antithèse", "L'antithèse présente une idée opposée à une thèse dans une argumentation.", listOf("position contraire", "idée opposée"), "expression écrite"),
        Entry("synthèse", "La synthèse rassemble les idées essentielles et peut dépasser leur simple opposition.", listOf("mise en relation des idées", "bilan organisé"), "expression écrite"),
        Entry("argument", "Un argument est une raison organisée pour soutenir ou défendre une idée.", listOf("raison avancée", "preuve argumentative"), "expression écrite"),
        Entry("exemple argumentatif", "Un exemple argumentatif est un cas concret qui sert à illustrer ou à appuyer un argument.", listOf("illustration d'un argument", "cas concret"), "expression écrite"),
        Entry("introduction", "L'introduction présente le sujet, précise la question centrale et annonce l'organisation du développement.", listOf("entrée en matière", "présentation du sujet"), "expression écrite"),
        Entry("développement", "Le développement expose les arguments et leurs explications dans un ordre logique, avec des exemples et des transitions.", listOf("partie argumentative", "corps du devoir"), "expression écrite"),
        Entry("conclusion", "La conclusion récapitule le raisonnement et apporte une réponse claire à la problématique.", listOf("bilan final", "réponse à la problématique"), "expression écrite"),
        Entry("transition", "Une transition relie deux parties ou deux idées en montrant le rapport logique entre elles.", listOf("liaison entre parties", "phrase de transition"), "expression écrite"),
        Entry("paragraphe", "Un paragraphe développe une idée principale à l'aide d'explications, de précisions et parfois d'exemples.", listOf("unité de texte", "bloc d'idées"), "expression écrite"),
        Entry("champ lexical", "Un champ lexical regroupe des mots qui se rapportent à un même thème ou à une même idée.", listOf("ensemble de mots d'un thème", "vocabulaire thématique"), "expression écrite"),
        Entry("métaphore", "Une métaphore rapproche deux réalités sans outil de comparaison explicite.", listOf("image sans comme", "comparaison implicite"), "expression écrite"),
        Entry("comparaison littéraire", "Une comparaison rapproche deux éléments à l'aide d'un outil de comparaison comme « comme » ou « semblable à ».", listOf("figure de comparaison", "rapprochement avec outil"), "expression écrite"),
        Entry("personnification", "La personnification attribue des caractéristiques humaines à un animal, un objet ou une idée.", listOf("objet rendu humain", "figure d'humanisation"), "expression écrite"),
        Entry("hyperbole", "L'hyperbole est une figure de style qui exagère volontairement une idée ou une réalité.", listOf("exagération expressive"), "expression écrite"),
        Entry("narrateur", "Le narrateur est la voix qui raconte les événements dans un récit ; il ne se confond pas nécessairement avec l'auteur.", listOf("voix du récit", "instance narrative"), "expression écrite"),
        Entry("discours direct", "Le discours direct rapporte les paroles telles qu'elles sont présentées, souvent avec des guillemets ou des tirets.", listOf("paroles rapportées directement"), "expression écrite"),
        Entry("discours indirect", "Le discours indirect intègre les paroles dans la phrase du narrateur en adaptant notamment les pronoms et les temps.", listOf("paroles rapportées indirectement"), "expression écrite")

    )

    private val orderedEntries = entries.sortedByDescending { it.word.length }

    fun find(raw: String): Entry? {
        val text = norm(raw)
        if (text.isBlank()) return null
        return orderedEntries.firstOrNull { entry ->
            (listOf(entry.word) + entry.variants).any { candidate ->
                val c = norm(candidate)
                Regex("(^| )" + Regex.escape(c) + "( |$)").containsMatchIn(text)
            }
        }
    }

    fun concepts(raw: String): Set<String> {
        val text = norm(raw)
        return orderedEntries.filter { entry ->
            (listOf(entry.word) + entry.variants).any { candidate ->
                val c = norm(candidate)
                Regex("(^| )" + Regex.escape(c) + "( |$)").containsMatchIn(text)
            }
        }.mapTo(linkedSetOf()) { it.word }
    }

    fun explain(raw: String): String? {
        val entry = find(raw) ?: return null
        return "« " + entry.word + " » (" + entry.domain + ") : " + entry.definition
    }

    fun entriesCount(): Int = entries.size
}
