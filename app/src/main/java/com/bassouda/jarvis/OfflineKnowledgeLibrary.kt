package com.bassouda.jarvis

import java.text.Normalizer
import java.util.Locale

/** Bibliothèque de cours embarquée. Fonctionne sans réseau ni modèle distant. */
object OfflineKnowledgeLibrary {
    data class Entry(val title: String, val domain: String, val definition: String, val simple: String, val example: String, val keywords: List<String>)

    private fun norm(value: String): String =
        Normalizer.normalize(value.lowercase(Locale.FRENCH), Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "").replace("’", "'")
            .replace(Regex("[^a-z0-9+*/=.,? !'-]"), " ").replace(Regex("\\s+"), " ").trim()

    private val entries = listOf(
        Entry(
            title = "écosystème",
            domain = "SVT",
            definition = "Un écosystème réunit un milieu et les êtres vivants qui interagissent avec lui.",
            simple = "Il comprend les organismes, le sol, l'eau, l'air et leurs relations.",
            example = "Une mare réunit poissons, algues, insectes et eau.",
            keywords = listOf("écosystème", "milieu")
        ),
        Entry(
            title = "chaîne alimentaire",
            domain = "SVT",
            definition = "Une chaîne alimentaire représente une suite d'organismes où chacun peut servir de nourriture au suivant.",
            simple = "Elle montre le transfert de matière et d'énergie.",
            example = "Herbe, sauterelle, grenouille, serpent.",
            keywords = listOf("chaîne alimentaire", "prédateur")
        ),
        Entry(
            title = "biodiversité",
            domain = "SVT",
            definition = "La biodiversité désigne la diversité des écosystèmes, des espèces et des gènes.",
            simple = "Elle décrit la variété du vivant.",
            example = "Une forêt riche en espèces présente une biodiversité importante.",
            keywords = listOf("biodiversité", "diversité")
        ),
        Entry(
            title = "pollution",
            domain = "SVT",
            definition = "La pollution est l'introduction dans l'environnement de substances ou d'énergies pouvant nuire aux êtres vivants ou aux milieux.",
            simple = "Elle peut toucher l'air, l'eau et les sols.",
            example = "Les déchets plastiques peuvent polluer les cours d'eau.",
            keywords = listOf("pollution", "polluant")
        ),
        Entry(
            title = "recyclage",
            domain = "SVT",
            definition = "Le recyclage retraite des déchets pour produire de nouvelles matières ou de nouveaux objets.",
            simple = "Il réduit certains déchets et l'usage de matières premières.",
            example = "Le papier usagé peut être transformé en pâte à papier.",
            keywords = listOf("recyclage", "déchets")
        ),
        Entry(
            title = "cycle de l'eau",
            domain = "SVT",
            definition = "Le cycle de l'eau décrit la circulation de l'eau entre océans, atmosphère, continents et êtres vivants.",
            simple = "L'eau s'évapore, se condense, tombe en pluie puis ruisselle ou s'infiltre.",
            example = "La pluie qui rejoint une rivière participe au cycle de l'eau.",
            keywords = listOf("cycle de l'eau", "évaporation")
        ),
        Entry(
            title = "respiration cellulaire",
            domain = "SVT",
            definition = "La respiration cellulaire libère de l'énergie utilisable par la cellule à partir de molécules organiques.",
            simple = "Elle permet aux cellules de disposer d'énergie.",
            example = "Les cellules musculaires utilisent davantage d'énergie pendant un effort.",
            keywords = listOf("respiration cellulaire", "cellule")
        ),
        Entry(
            title = "digestion",
            domain = "SVT",
            definition = "La digestion transforme les aliments en nutriments que l'organisme peut absorber.",
            simple = "Elle associe des actions mécaniques et chimiques.",
            example = "La salive commence la digestion de l'amidon.",
            keywords = listOf("digestion", "nutriment")
        ),
        Entry(
            title = "sang",
            domain = "SVT",
            definition = "Le sang transporte notamment les gaz respiratoires, les nutriments, des déchets et des cellules immunitaires.",
            simple = "Il circule dans les vaisseaux grâce au cœur.",
            example = "Les globules rouges transportent principalement le dioxygène.",
            keywords = listOf("sang", "globule rouge")
        ),
        Entry(
            title = "cœur",
            domain = "SVT",
            definition = "Le cœur est un organe musculaire qui propulse le sang dans les circuits circulatoires.",
            simple = "Ses contractions assurent la circulation du sang.",
            example = "Le ventricule gauche envoie le sang vers les organes.",
            keywords = listOf("cœur", "circulation")
        ),
        Entry(
            title = "ADN",
            domain = "SVT",
            definition = "L'ADN est une molécule qui porte l'information génétique chez les êtres vivants.",
            simple = "Il contient des instructions biologiques organisées en séquences.",
            example = "Des segments d'ADN constituent les gènes.",
            keywords = listOf("ADN", "gène")
        ),
        Entry(
            title = "vaccination",
            domain = "SVT",
            definition = "La vaccination entraîne le système immunitaire à reconnaître un agent infectieux ou une partie de celui-ci.",
            simple = "Elle prépare une réponse immunitaire.",
            example = "Un vaccin aide l'organisme à reconnaître un agent infectieux.",
            keywords = listOf("vaccination", "vaccin")
        ),
        Entry(
            title = "gravité",
            domain = "Physique",
            definition = "La gravitation est une interaction attractive entre les corps qui possèdent une masse.",
            simple = "La Terre attire les objets vers son centre.",
            example = "Une pomme lâchée tombe vers le sol.",
            keywords = listOf("gravité", "gravitation")
        ),
        Entry(
            title = "masse",
            domain = "Physique",
            definition = "La masse mesure la quantité de matière et l'inertie d'un objet.",
            simple = "Elle se mesure en kilogrammes.",
            example = "Un sac de 2 kg a une masse de deux kilogrammes.",
            keywords = listOf("masse", "kilogramme")
        ),
        Entry(
            title = "poids",
            domain = "Physique",
            definition = "Le poids est la force gravitationnelle exercée sur un objet.",
            simple = "Près de la Terre, son intensité est approximativement P = m × g.",
            example = "Pour 2 kg et g ≈ 9,8 N/kg, le poids vaut environ 19,6 N.",
            keywords = listOf("poids", "newton")
        ),
        Entry(
            title = "vitesse",
            domain = "Physique",
            definition = "La vitesse moyenne est la distance parcourue divisée par la durée du trajet.",
            simple = "Elle indique la rapidité d'un déplacement.",
            example = "100 mètres en 20 secondes donnent 5 m/s.",
            keywords = listOf("vitesse", "distance")
        ),
        Entry(
            title = "accélération",
            domain = "Physique",
            definition = "L'accélération mesure la variation de la vitesse par unité de temps.",
            simple = "Elle peut augmenter ou diminuer la vitesse ou changer sa direction.",
            example = "Une voiture qui démarre accélère.",
            keywords = listOf("accélération", "mouvement")
        ),
        Entry(
            title = "énergie cinétique",
            domain = "Physique",
            definition = "L'énergie cinétique est l'énergie associée au mouvement d'un objet.",
            simple = "Elle dépend de la masse et du carré de la vitesse.",
            example = "Un vélo en mouvement possède une énergie cinétique.",
            keywords = listOf("énergie cinétique", "mouvement")
        ),
        Entry(
            title = "puissance",
            domain = "Physique",
            definition = "La puissance est le transfert d'énergie ou le travail effectué par unité de temps.",
            simple = "Elle se mesure en watts.",
            example = "Transférer 100 joules en 2 secondes correspond à 50 watts.",
            keywords = listOf("puissance", "watt")
        ),
        Entry(
            title = "tension électrique",
            domain = "Physique",
            definition = "La tension entre deux points correspond à une différence de potentiel électrique.",
            simple = "Elle se mesure en volts avec un voltmètre.",
            example = "Une pile fournit une tension entre ses bornes.",
            keywords = listOf("tension", "volt")
        ),
        Entry(
            title = "intensité électrique",
            domain = "Physique",
            definition = "L'intensité mesure le débit de charges électriques traversant une section par unité de temps.",
            simple = "Elle se mesure en ampères.",
            example = "0,5 A correspond à 0,5 coulomb par seconde.",
            keywords = listOf("intensité", "ampère")
        ),
        Entry(
            title = "résistance électrique",
            domain = "Physique",
            definition = "La résistance caractérise l'opposition d'un dipôle au passage du courant.",
            simple = "Pour un conducteur ohmique, U = R × I.",
            example = "10 ohms traversés par 2 ampères donnent 20 volts.",
            keywords = listOf("résistance", "ohm")
        ),
        Entry(
            title = "circuit en série",
            domain = "Physique",
            definition = "Dans un circuit en série, les dipôles sont placés les uns à la suite des autres dans une seule boucle.",
            simple = "Le même courant traverse successivement chaque dipôle.",
            example = "Si une lampe est retirée, la boucle est ouverte.",
            keywords = listOf("circuit en série", "série")
        ),
        Entry(
            title = "circuit en dérivation",
            domain = "Physique",
            definition = "Dans un circuit en dérivation, plusieurs branches relient les mêmes deux nœuds.",
            simple = "La tension est identique aux bornes des branches idéales en parallèle.",
            example = "Les appareils domestiques sont généralement branchés en dérivation.",
            keywords = listOf("dérivation", "parallèle")
        ),
        Entry(
            title = "pH",
            domain = "Chimie",
            definition = "Le pH caractérise l'acidité ou la basicité d'une solution aqueuse.",
            simple = "Un pH inférieur à 7 est acide, égal à 7 neutre et supérieur à 7 basique dans le cadre usuel.",
            example = "Le jus de citron est acide.",
            keywords = listOf("pH", "acide", "basique")
        ),
        Entry(
            title = "mélange homogène",
            domain = "Chimie",
            definition = "Un mélange homogène présente un aspect uniforme et une seule phase visible.",
            simple = "Ses constituants ne sont pas distinguables à l'œil nu.",
            example = "L'eau salée bien mélangée est homogène.",
            keywords = listOf("mélange homogène", "solution")
        ),
        Entry(
            title = "mélange hétérogène",
            domain = "Chimie",
            definition = "Un mélange hétérogène présente plusieurs phases ou des constituants distinguables.",
            simple = "Il n'est pas uniforme à l'échelle observable.",
            example = "L'eau et l'huile forment un mélange hétérogène.",
            keywords = listOf("mélange hétérogène")
        ),
        Entry(
            title = "changement d'état",
            domain = "Chimie",
            definition = "Un changement d'état est le passage entre solide, liquide et gaz sans changement de nature chimique.",
            simple = "La fusion, la solidification et la vaporisation sont des changements d'état.",
            example = "La glace fond et devient de l'eau liquide.",
            keywords = listOf("changement d'état", "fusion")
        ),
        Entry(
            title = "combustion",
            domain = "Chimie",
            definition = "Une combustion est une transformation où un combustible réagit avec un comburant en libérant de l'énergie.",
            simple = "Le dioxygène est un comburant fréquent.",
            example = "Le bois brûle en présence de dioxygène.",
            keywords = listOf("combustion", "combustible")
        ),
        Entry(
            title = "réaction chimique",
            domain = "Chimie",
            definition = "Une réaction chimique transforme des réactifs en produits par réorganisation des atomes.",
            simple = "Les atomes sont conservés même si les molécules changent.",
            example = "Le fer réagit avec le dioxygène et peut former de la rouille.",
            keywords = listOf("réaction chimique", "réactif")
        ),
        Entry(
            title = "tableau périodique",
            domain = "Chimie",
            definition = "Le tableau périodique classe les éléments selon leur numéro atomique et leurs propriétés périodiques.",
            simple = "Les lignes sont les périodes et les colonnes les groupes.",
            example = "Le sodium porte le symbole Na.",
            keywords = listOf("tableau périodique", "élément")
        ),
        Entry(
            title = "nombre premier",
            domain = "Mathématiques",
            definition = "Un nombre premier est un entier supérieur à 1 qui possède exactement deux diviseurs positifs.",
            simple = "Il n'est divisible que par 1 et lui-même.",
            example = "7 est premier ; 9 ne l'est pas car il est divisible par 3.",
            keywords = listOf("nombre premier", "nombres premiers")
        ),
        Entry(
            title = "multiple",
            domain = "Mathématiques",
            definition = "Un multiple d'un entier est le produit de cet entier par un autre entier.",
            simple = "On obtient les multiples par multiplication.",
            example = "12 est un multiple de 4 car 4 × 3 = 12.",
            keywords = listOf("multiple", "multiples")
        ),
        Entry(
            title = "diviseur",
            domain = "Mathématiques",
            definition = "Un entier d est un diviseur de n si n divisé par d donne un entier sans reste.",
            simple = "Les diviseurs aident à simplifier les fractions.",
            example = "3 divise 12 car 12 ÷ 3 = 4.",
            keywords = listOf("diviseur", "divisibilité")
        ),
        Entry(
            title = "proportionnalité",
            domain = "Mathématiques",
            definition = "Deux grandeurs sont proportionnelles si l'une s'obtient en multipliant l'autre par un coefficient constant.",
            simple = "Le rapport entre valeurs correspondantes reste constant.",
            example = "Trois cahiers à 500 F coûtent 1 500 F.",
            keywords = listOf("proportionnalité", "proportionnel")
        ),
        Entry(
            title = "moyenne",
            domain = "Mathématiques",
            definition = "La moyenne arithmétique est la somme des valeurs divisée par leur nombre.",
            simple = "On additionne les valeurs puis on divise par l'effectif.",
            example = "La moyenne de 10, 12 et 14 est 12.",
            keywords = listOf("moyenne", "moyenne arithmétique")
        ),
        Entry(
            title = "périmètre",
            domain = "Mathématiques",
            definition = "Le périmètre est la longueur totale du contour d'une figure plane.",
            simple = "Pour un rectangle, P = 2 × (longueur + largeur).",
            example = "Un rectangle de 5 cm sur 3 cm a un périmètre de 16 cm.",
            keywords = listOf("périmètre", "contour")
        ),
        Entry(
            title = "aire",
            domain = "Mathématiques",
            definition = "L'aire mesure la surface occupée par une figure plane.",
            simple = "Elle s'exprime en unités carrées.",
            example = "Un rectangle de 5 cm sur 3 cm a une aire de 15 cm².",
            keywords = listOf("aire", "surface")
        ),
        Entry(
            title = "volume",
            domain = "Mathématiques",
            definition = "Le volume mesure l'espace occupé par un solide.",
            simple = "Il s'exprime en unités cubes.",
            example = "Le volume d'un pavé droit vaut longueur × largeur × hauteur.",
            keywords = listOf("volume", "solide")
        ),
        Entry(
            title = "triangle",
            domain = "Mathématiques",
            definition = "Un triangle est un polygone à trois côtés et trois sommets.",
            simple = "La somme de ses angles intérieurs vaut 180 degrés en géométrie euclidienne.",
            example = "Un triangle rectangle possède un angle droit.",
            keywords = listOf("triangle", "triangle rectangle")
        ),
        Entry(
            title = "théorème de Pythagore",
            domain = "Mathématiques",
            definition = "Dans un triangle rectangle, le carré de l'hypoténuse est la somme des carrés des deux autres côtés.",
            simple = "Si c est l'hypoténuse, c² = a² + b².",
            example = "Avec des côtés de 3 cm et 4 cm, l'hypoténuse mesure 5 cm.",
            keywords = listOf("Pythagore", "hypoténuse")
        ),
        Entry(
            title = "équation du premier degré",
            domain = "Mathématiques",
            definition = "Une équation du premier degré à une inconnue peut se ramener à ax + b = 0 avec a non nul.",
            simple = "On effectue la même opération sur les deux membres pour isoler l'inconnue.",
            example = "2x + 6 = 10 donne x = 2.",
            keywords = listOf("équation du premier degré", "premier degré")
        ),
        Entry(
            title = "nombre relatif",
            domain = "Mathématiques",
            definition = "Un nombre relatif est un nombre muni d'un signe positif ou négatif, ou égal à zéro.",
            simple = "Il représente des positions opposées à une origine.",
            example = "−3 est inférieur à +2.",
            keywords = listOf("nombre relatif", "nombres relatifs")
        ),
        Entry(
            title = "fraction irréductible",
            domain = "Mathématiques",
            definition = "Une fraction est irréductible lorsque ses deux termes n'ont aucun diviseur commun supérieur à 1.",
            simple = "On divise les deux termes par leur plus grand diviseur commun.",
            example = "6/8 se simplifie en 3/4.",
            keywords = listOf("fraction irréductible", "simplifier")
        ),
        Entry(
            title = "adverbe",
            domain = "Français",
            definition = "Un adverbe est un mot invariable qui modifie un verbe, un adjectif, un autre adverbe ou une phrase.",
            simple = "Il précise parfois le temps, le lieu, la manière ou l'intensité.",
            example = "Dans « elle parle doucement », doucement est un adverbe.",
            keywords = listOf("adverbe", "adverbes")
        ),
        Entry(
            title = "pronom",
            domain = "Français",
            definition = "Un pronom peut remplacer un nom ou un groupe nominal.",
            simple = "Il évite les répétitions.",
            example = "Dans « Awa lit. Elle apprend », elle remplace Awa.",
            keywords = listOf("pronom", "pronoms")
        ),
        Entry(
            title = "sujet",
            domain = "Français",
            definition = "Le sujet commande généralement l'accord du verbe en personne et en nombre.",
            simple = "Il indique de qui ou de quoi on parle.",
            example = "Dans « Les enfants jouent », le sujet est « les enfants ».",
            keywords = listOf("sujet", "sujet du verbe")
        ),
        Entry(
            title = "complément d'objet direct",
            domain = "Français",
            definition = "Le COD complète directement un verbe transitif sans préposition.",
            simple = "On le repère souvent par la question qui ? ou quoi ? après le verbe.",
            example = "Dans « Awa mange une mangue », « une mangue » est COD.",
            keywords = listOf("COD", "complément d'objet direct")
        ),
        Entry(
            title = "complément d'objet indirect",
            domain = "Français",
            definition = "Le COI complète le verbe par l'intermédiaire d'une préposition.",
            simple = "On demande à qui, à quoi, de qui ou de quoi.",
            example = "Dans « Il parle à son ami », « à son ami » est COI.",
            keywords = listOf("COI", "complément d'objet indirect")
        ),
        Entry(
            title = "accord du participe passé",
            domain = "Français",
            definition = "L'accord du participe passé dépend de l'auxiliaire et de la place du complément selon les règles grammaticales.",
            simple = "Avec être, il s'accorde généralement avec le sujet ; avec avoir, avec le COD placé avant.",
            example = "« Elles sont parties » : parties s'accorde avec elles.",
            keywords = listOf("participe passé", "accord")
        ),
        Entry(
            title = "passé composé",
            domain = "Français",
            definition = "Le passé composé est formé avec avoir ou être au présent et un participe passé.",
            simple = "Il exprime souvent une action achevée dans le passé.",
            example = "« Nous avons travaillé » est au passé composé.",
            keywords = listOf("passé composé", "auxiliaire")
        ),
        Entry(
            title = "futur simple",
            domain = "Français",
            definition = "Le futur simple exprime notamment une action à venir.",
            simple = "On ajoute les terminaisons du futur au radical du verbe.",
            example = "Demain, nous partirons tôt.",
            keywords = listOf("futur simple", "futur")
        ),
        Entry(
            title = "phrase complexe",
            domain = "Français",
            definition = "Une phrase complexe contient plusieurs propositions, généralement organisées autour de plusieurs verbes conjugués.",
            simple = "Les propositions peuvent être juxtaposées, coordonnées ou subordonnées.",
            example = "« Je reste parce qu'il pleut » contient deux propositions.",
            keywords = listOf("phrase complexe", "subordonnée")
        ),
        Entry(
            title = "climat sahélien",
            domain = "Géographie",
            definition = "Le climat sahélien est semi-aride, avec une longue saison sèche et une saison des pluies plus courte.",
            simple = "Les pluies sont faibles et variables selon les lieux et les années.",
            example = "Dans le Sahel, les pluies se concentrent sur quelques mois.",
            keywords = listOf("climat sahélien", "Sahel")
        ),
        Entry(
            title = "latitude",
            domain = "Géographie",
            definition = "La latitude mesure la position angulaire au nord ou au sud de l'équateur.",
            simple = "Elle varie de 0 degré à l'équateur à 90 degrés aux pôles.",
            example = "Bamako se situe au nord de l'équateur.",
            keywords = listOf("latitude", "équateur")
        ),
        Entry(
            title = "longitude",
            domain = "Géographie",
            definition = "La longitude mesure la position angulaire à l'est ou à l'ouest du méridien de Greenwich.",
            simple = "Elle complète la latitude pour localiser un lieu.",
            example = "Deux villes peuvent avoir la même latitude et des longitudes différentes.",
            keywords = listOf("longitude", "Greenwich")
        ),
        Entry(
            title = "érosion",
            domain = "Géographie",
            definition = "L'érosion regroupe les processus qui usent et déplacent les matériaux de la surface terrestre.",
            simple = "L'eau, le vent, la glace et la gravité peuvent l'accélérer.",
            example = "Le ruissellement peut emporter la couche superficielle du sol.",
            keywords = listOf("érosion", "ruissellement")
        ),
        Entry(
            title = "désertification",
            domain = "Géographie",
            definition = "La désertification est la dégradation des terres dans les zones sèches sous l'effet de facteurs climatiques et humains.",
            simple = "Elle réduit la productivité des sols.",
            example = "La perte du couvert végétal peut accélérer l'érosion.",
            keywords = listOf("désertification", "terres")
        ),
        Entry(
            title = "démographie",
            domain = "Géographie",
            definition = "La démographie étudie les populations, leur taille, leur répartition et leur évolution.",
            simple = "Elle analyse notamment naissances, décès et migrations.",
            example = "Un recensement permet de décrire une population.",
            keywords = listOf("démographie", "population")
        ),
        Entry(
            title = "urbanisation",
            domain = "Géographie",
            definition = "L'urbanisation est l'augmentation de la part de la population vivant en ville et l'extension des espaces urbains.",
            simple = "Elle transforme les paysages et les besoins en services.",
            example = "L'extension d'un quartier participe à l'urbanisation.",
            keywords = listOf("urbanisation", "ville")
        ),
        Entry(
            title = "constitution",
            domain = "Éducation civique",
            definition = "Une constitution est l'ensemble des règles fondamentales qui organise les pouvoirs publics et garantit des principes essentiels.",
            simple = "Elle définit les institutions et leurs compétences.",
            example = "Elle peut préciser le rôle du président et du parlement.",
            keywords = listOf("constitution", "loi fondamentale")
        ),
        Entry(
            title = "citoyenneté",
            domain = "Éducation civique",
            definition = "La citoyenneté désigne l'appartenance à une communauté politique et les droits et devoirs associés.",
            simple = "Elle implique la participation à la vie collective.",
            example = "Voter lorsqu'on en a le droit est une forme de participation citoyenne.",
            keywords = listOf("citoyenneté", "citoyen")
        ),
        Entry(
            title = "droits humains",
            domain = "Éducation civique",
            definition = "Les droits humains sont des droits et libertés fondamentaux reconnus à toute personne.",
            simple = "Ils comprennent dignité, égalité et libertés fondamentales.",
            example = "Le droit à l'éducation est un droit humain.",
            keywords = listOf("droits humains", "droits")
        ),
        Entry(
            title = "budget",
            domain = "Économie",
            definition = "Un budget prévoit les recettes et les dépenses sur une période donnée.",
            simple = "Il aide à planifier les ressources.",
            example = "Un ménage peut prévoir nourriture, transport et épargne.",
            keywords = listOf("budget", "recettes")
        ),
        Entry(
            title = "inflation",
            domain = "Économie",
            definition = "L'inflation est une hausse générale et durable du niveau des prix.",
            simple = "Elle peut réduire le pouvoir d'achat si les revenus ne suivent pas.",
            example = "Un panier de 10 000 F augmente à 10 500 F avec une hausse de 5 %.",
            keywords = listOf("inflation", "prix")
        ),
        Entry(
            title = "épargne",
            domain = "Économie",
            definition = "L'épargne est la partie du revenu qui n'est pas consommée immédiatement.",
            simple = "Elle peut financer un projet ou couvrir un imprévu.",
            example = "Mettre de côté une somme chaque mois constitue une épargne.",
            keywords = listOf("épargne", "économiser")
        ),
        Entry(
            title = "système d'exploitation",
            domain = "Informatique",
            definition = "Un système d'exploitation gère les ressources matérielles et fournit des services aux applications.",
            simple = "Il organise processus, mémoire, fichiers et périphériques.",
            example = "Android et Linux sont des systèmes d'exploitation.",
            keywords = listOf("système d'exploitation", "Android", "Linux")
        ),
        Entry(
            title = "algorithme",
            domain = "Informatique",
            definition = "Un algorithme est une suite finie d'instructions ordonnées qui résout un problème ou effectue une tâche.",
            simple = "Il décrit une méthode avant sa programmation.",
            example = "Une recette peut être vue comme un algorithme simple.",
            keywords = listOf("algorithme", "algorithmes")
        ),
        Entry(
            title = "variable",
            domain = "Informatique",
            definition = "Une variable est un nom associé à une valeur manipulée par un programme.",
            simple = "Sa valeur peut changer pendant l'exécution.",
            example = "Dans x = 5, x désigne une variable contenant 5.",
            keywords = listOf("variable", "programmation")
        ),
        Entry(
            title = "boucle",
            domain = "Informatique",
            definition = "Une boucle est une structure de contrôle qui répète un bloc d'instructions selon une condition ou un nombre d'itérations.",
            simple = "Elle évite de recopier les mêmes instructions.",
            example = "Une boucle peut afficher les nombres de 1 à 10.",
            keywords = listOf("boucle", "itération")
        ),
        Entry(
            title = "fonction informatique",
            domain = "Informatique",
            definition = "Une fonction est un bloc de code réutilisable qui réalise une tâche et peut recevoir des paramètres et renvoyer un résultat.",
            simple = "Elle organise le programme en petites parties.",
            example = "addition(a, b) peut renvoyer a + b.",
            keywords = listOf("fonction", "paramètre")
        ),
        Entry(
            title = "base de données",
            domain = "Informatique",
            definition = "Une base de données est un ensemble structuré d'informations destiné à être consulté, modifié et géré.",
            simple = "Elle organise le stockage et les recherches.",
            example = "Une application de contacts conserve noms et numéros.",
            keywords = listOf("base de données", "données")
        ),
        Entry(
            title = "réseau informatique",
            domain = "Informatique",
            definition = "Un réseau informatique relie des appareils afin qu'ils échangent des données et partagent des ressources.",
            simple = "Ils communiquent grâce à des protocoles.",
            example = "Le Wi-Fi relie sans fil un téléphone à un point d'accès.",
            keywords = listOf("réseau informatique", "réseau")
        ),
        Entry(
            title = "Internet",
            domain = "Informatique",
            definition = "Internet est un réseau mondial de réseaux qui communiquent avec des protocoles communs.",
            simple = "Le Web est un service qui fonctionne sur Internet, mais Internet offre aussi d'autres services.",
            example = "Le courrier électronique utilise Internet sans être une page Web.",
            keywords = listOf("Internet", "Web")
        ),
        Entry(
            title = "cybersécurité",
            domain = "Informatique",
            definition = "La cybersécurité regroupe les pratiques qui protègent systèmes, réseaux et données contre les accès non autorisés.",
            simple = "Elle associe mises à jour, mots de passe robustes, sauvegardes et vigilance.",
            example = "Ne pas partager un code de vérification protège un compte.",
            keywords = listOf("cybersécurité", "sécurité informatique")
        ),
        Entry(
            title = "intelligence artificielle",
            domain = "Informatique",
            definition = "L'intelligence artificielle regroupe des techniques permettant à des systèmes d'effectuer des tâches comme reconnaître des formes ou traiter du langage.",
            simple = "Les résultats doivent être vérifiés et dépendent des données et méthodes utilisées.",
            example = "La reconnaissance vocale transforme la parole en texte.",
            keywords = listOf("intelligence artificielle", "IA")
        ),
        Entry(
            title = "apprentissage automatique",
            domain = "Informatique",
            definition = "L'apprentissage automatique ajuste un modèle à partir d'exemples de données.",
            simple = "Le modèle utilise des régularités apprises pour prédire ou classer.",
            example = "Un filtre anti-spam apprend à distinguer des messages indésirables.",
            keywords = listOf("apprentissage automatique", "machine learning")
        ),
        Entry(
            title = "énergie solaire",
            domain = "Technologie",
            definition = "L'énergie solaire utilise le rayonnement du Soleil sous forme de chaleur ou converti en électricité.",
            simple = "Les panneaux photovoltaïques convertissent une partie de la lumière en électricité.",
            example = "Un panneau solaire peut alimenter une lampe avec une batterie adaptée.",
            keywords = listOf("énergie solaire", "photovoltaïque")
        ),
        Entry(
            title = "énergie éolienne",
            domain = "Technologie",
            definition = "L'énergie éolienne exploite le vent pour produire notamment de l'électricité.",
            simple = "Le vent fait tourner les pales d'une éolienne reliée à un générateur.",
            example = "Un parc regroupe plusieurs éoliennes.",
            keywords = listOf("énergie éolienne", "éolienne")
        ),
        Entry(
            title = "synonyme",
            domain = "Français",
            definition = "Un synonyme est un mot qui a un sens proche d'un autre dans un contexte donné.",
            simple = "Les synonymes ne sont pas toujours interchangeables partout.",
            example = "Rapide peut être synonyme de véloce.",
            keywords = listOf("synonyme", "synonymes")
        ),
        Entry(
            title = "antonyme",
            domain = "Français",
            definition = "Un antonyme est un mot de sens contraire à un autre mot.",
            simple = "Le contraire dépend du contexte.",
            example = "Chaud et froid sont des antonymes.",
            keywords = listOf("antonyme", "antonymes")
        ),
        Entry(
            title = "métaphore",
            domain = "Français",
            definition = "Une métaphore rapproche deux réalités sans outil de comparaison explicite.",
            simple = "Elle crée une image pour enrichir le sens.",
            example = "« Cette personne est un lion » attribue symboliquement le courage du lion.",
            keywords = listOf("métaphore", "figure de style")
        ),
        Entry(
            title = "développement durable",
            domain = "Développement durable",
            definition = "Le développement durable répond aux besoins présents sans compromettre la capacité des générations futures à répondre aux leurs.",
            simple = "Il associe dimensions environnementale, sociale et économique.",
            example = "Économiser l'eau contribue à la durabilité.",
            keywords = listOf("développement durable", "durabilité")
        ),
        Entry(
            title = "agriculture durable",
            domain = "Développement durable",
            definition = "L'agriculture durable cherche à produire tout en préservant les ressources et les conditions économiques et sociales.",
            simple = "Elle peut associer gestion des sols, diversité des cultures et usage raisonné de l'eau.",
            example = "La rotation des cultures aide à préserver les sols.",
            keywords = listOf("agriculture durable", "agroécologie")
        ),
    )

    fun size(): Int = entries.size
    fun domains(): List<String> = entries.map { it.domain }.distinct().sorted()

    fun find(query: String): Entry? {
        val q = norm(query)
        if (q.isBlank()) return null
        return entries.sortedByDescending { it.title.length }.firstOrNull { entry ->
            val title = norm(entry.title)
            q.contains(title) || title.contains(q) || entry.keywords.any { key ->
                val normalized = norm(key)
                normalized.length >= 3 && q.contains(normalized)
            }
        }
    }

    fun search(query: String, limit: Int = 5): List<Entry> {
        val q = norm(query)
        if (q.isBlank() || limit <= 0) return emptyList()
        val scored: List<Pair<Entry, Int>> = entries.mapNotNull { entry ->
            val title = norm(entry.title)
            val keywordScore = entry.keywords.fold(0) { total, key ->
                total + if (norm(key).length >= 3 && q.contains(norm(key))) 3 else 0
            }
            val score: Int = (if (q.contains(title)) 8 else 0) +
                keywordScore + (if (q.contains(norm(entry.domain))) 1 else 0)
            if (score > 0) Pair(entry, score) else null
        }
        return scored.sortedWith(compareByDescending<Pair<Entry, Int>> { it.second }.thenBy { it.first.title })
            .take(limit).map { pair -> pair.first }
    }

    fun answer(raw: String): String? {
        val q = norm(raw)
        val asks = listOf("c'est quoi", "qu'est ce que", "definition de", "definis", "explique", "parle moi de", "que signifie", "donne le sens de")
            .any { q.contains(it) }
        val asksExample = q.contains("exemple")
        val asksSimple = q.contains("simple") || q.contains("facilement") || q.contains("plus clair")
        val entry = find(q) ?: return null
        if (!asks && !asksExample && !asksSimple) return null
        val heading = entry.title.replaceFirstChar { it.uppercase() } + " — " + entry.domain
        return when {
            asksExample -> heading + "\\n\\nExemple : " + entry.example
            asksSimple -> heading + "\\n\\nEn termes simples : " + entry.simple + "\\n\\nExemple : " + entry.example
            else -> heading + "\\n\\nDéfinition : " + entry.definition + "\\n\\nExplication simple : " + entry.simple + "\\n\\nExemple : " + entry.example
        }
    }

    fun related(query: String, limit: Int = 4): List<String> {
        val selected = find(query) ?: return emptyList()
        return entries.asSequence().filter { it.domain == selected.domain && it.title != selected.title }
            .map { it.title }.take(limit.coerceAtLeast(0)).toList()
    }

    fun help(): String {
        val grouped = entries.groupBy { it.domain }.toSortedMap()
        val lines = grouped.map { (domain, cards) -> domain + " : " + cards.take(6).joinToString(", ") { it.title } }
        return "Ma bibliothèque contient " + entries.size + " fiches hors ligne.\\n" + lines.joinToString("\\n")
    }
}
