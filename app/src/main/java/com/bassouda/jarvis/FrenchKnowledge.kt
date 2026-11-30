package com.bassouda.jarvis

import java.text.Normalizer
import java.util.Locale

/**
 * Dernière extension des connaissances françaises hors ligne :
 * vocabulaire contemporain, expressions usuelles, notions de langue,
 * homophones et registres de communication.
 */
object FrenchKnowledge {
    data class Entry(val word: String, val definition: String, val domain: String, val variants: List<String> = emptyList())

    private fun norm(raw: String): String =
        Normalizer.normalize(raw.lowercase(Locale.ROOT), Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
            .replace('’', '\'')
            .replace(Regex("[^a-z0-9' -]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

    private val entries = listOf(
        // Numérique, sciences et société contemporaine
        Entry("intelligence artificielle", "Ensemble de méthodes informatiques permettant à un système d'accomplir des tâches qui demandent habituellement certaines capacités humaines, comme reconnaître, classer, traduire ou générer du contenu.", "technologie", listOf("ia")),
        Entry("intelligence artificielle générative", "IA capable de produire de nouveaux contenus, par exemple du texte, des images, du son ou du code, à partir d'une consigne.", "technologie", listOf("ia generative")),
        Entry("algorithme", "Suite finie d'instructions organisées pour résoudre un problème ou effectuer une tâche.", "informatique", listOf("procedure informatique")),
        Entry("donnée", "Information représentée sous une forme qui peut être stockée, traitée ou transmise par un système.", "numérique", listOf("donnee numerique", "data")),
        Entry("base de données", "Ensemble organisé d'informations que l'on peut consulter, ajouter, modifier ou rechercher.", "informatique", listOf("base de donnees")),
        Entry("apprentissage automatique", "Méthode d'intelligence artificielle dans laquelle un programme apprend des régularités à partir d'exemples ou de données.", "informatique", listOf("machine learning")),
        Entry("réseau neuronal artificiel", "Modèle informatique composé d'unités de calcul reliées, inspiré de manière simplifiée de certains mécanismes du cerveau.", "informatique", listOf("reseau de neurones")),
        Entry("robotique", "Domaine qui conçoit, programme et utilise des robots capables d'effectuer des tâches.", "technologie"),
        Entry("robot", "Machine programmable pouvant accomplir automatiquement ou semi-automatiquement des actions dans un environnement.", "technologie"),
        Entry("drone", "Aéronef sans pilote à bord, commandé à distance ou guidé automatiquement.", "technologie"),
        Entry("capteur", "Dispositif qui détecte une grandeur physique ou un changement et fournit une information exploitable.", "technologie", listOf("sensor")),
        Entry("microcontrôleur", "Petit circuit intégré programmable qui commande des fonctions électroniques dans un appareil.", "électronique"),
        Entry("impression 3d", "Fabrication d'un objet en ajoutant successivement des couches de matière à partir d'un modèle numérique.", "technologie", listOf("fabrication additive")),
        Entry("réalité virtuelle", "Technologie qui place l'utilisateur dans un environnement numérique immersif.", "technologie", listOf("vr")),
        Entry("réalité augmentée", "Technologie qui superpose des éléments numériques à la perception du monde réel.", "technologie", listOf("ar")),
        Entry("informatique en nuage", "Utilisation de serveurs distants accessibles par réseau pour stocker des données ou exécuter des services.", "numérique", listOf("cloud")),
        Entry("stockage en ligne", "Conservation de fichiers sur des serveurs accessibles par Internet.", "numérique", listOf("cloud storage")),
        Entry("application", "Programme conçu pour réaliser une ou plusieurs tâches sur un appareil ou une plateforme.", "numérique", listOf("appli", "app")),
        Entry("interface utilisateur", "Partie d'un logiciel ou d'un appareil qui permet à une personne de communiquer avec le système.", "numérique", listOf("interface", "ui")),
        Entry("système d'exploitation", "Logiciel principal qui gère les ressources d'un appareil et permet aux autres programmes de fonctionner.", "informatique", listOf("os")),
        Entry("mise à jour", "Modification d'un logiciel ou d'un système destinée à corriger des problèmes, améliorer des fonctions ou renforcer la sécurité.", "numérique", listOf("update")),
        Entry("bogue", "Défaut de conception ou de programmation qui provoque un fonctionnement incorrect d'un logiciel.", "informatique", listOf("bug")),
        Entry("code source", "Texte d'un programme écrit dans un langage de programmation et destiné à être traduit ou exécuté par un système.", "informatique"),
        Entry("logiciel libre", "Logiciel dont la licence garantit des libertés d'utilisation, d'étude, de modification et de redistribution.", "informatique", listOf("open source")),
        Entry("cybersécurité", "Ensemble des pratiques et moyens destinés à protéger les systèmes, les réseaux et les données contre les incidents et les attaques numériques.", "numérique", listOf("securite informatique")),
        Entry("mot de passe", "Secret utilisé pour vérifier l'accès d'une personne à un compte ou à un système.", "numérique"),
        Entry("hameçonnage", "Tentative de tromper une personne pour lui faire révéler des informations confidentielles, souvent au moyen d'un faux message ou d'un faux site.", "cybersécurité", listOf("phishing")),
        Entry("authentification", "Procédure qui permet de vérifier l'identité annoncée d'un utilisateur ou d'un appareil.", "numérique"),
        Entry("chiffrement", "Transformation de données en une forme illisible sans la clé nécessaire pour les déchiffrer.", "numérique", listOf("cryptage")),
        Entry("empreinte numérique", "Ensemble des traces laissées par une personne lors de ses activités sur les services numériques.", "société numérique"),
        Entry("vie privée", "Domaine personnel d'une personne qu'elle peut légitimement vouloir garder à l'abri de l'observation ou de la diffusion.", "société"),
        Entry("réseau social", "Service numérique qui permet de créer un profil, de publier du contenu et d'échanger avec d'autres personnes.", "numérique"),
        Entry("influenceur", "Personne qui publie du contenu et peut influencer les opinions ou les choix d'une partie de son public.", "médias"),
        Entry("publication", "Contenu rendu accessible à un public, notamment sur un site ou un réseau social.", "médias", listOf("post", "publication en ligne")),
        Entry("fil d'actualité", "Liste de contenus présentés à un utilisateur sur une plateforme, souvent selon un classement automatique.", "numérique", listOf("feed")),
        Entry("hashtag", "Mot ou expression précédé du symbole #, utilisé pour regrouper des publications autour d'un thème.", "numérique", listOf("mot-dièse")),
        Entry("tendance", "Sujet, pratique ou contenu qui devient particulièrement visible ou populaire pendant une période.", "médias", listOf("trend")),
        Entry("viral", "Se dit d'un contenu qui se diffuse très rapidement et largement, notamment sur Internet.", "médias"),
        Entry("contenu sponsorisé", "Publication ou contenu financé par une marque ou un annonceur afin de promouvoir un produit, un service ou une idée.", "médias", listOf("publication sponsorisee")),
        Entry("podcast", "Émission audio, parfois vidéo, publiée en épisodes et généralement écoutable à la demande.", "médias"),
        Entry("diffusion en continu", "Transmission d'un contenu audio ou vidéo que l'on peut écouter ou regarder pendant son transfert.", "numérique", listOf("streaming")),
        Entry("infox", "Information fausse ou trompeuse présentée comme vraie et susceptible d'induire le public en erreur.", "médias", listOf("fausse information", "fake news")),
        Entry("désinformation", "Diffusion volontaire d'informations fausses ou trompeuses dans le but d'induire en erreur.", "médias"),
        Entry("mésinformation", "Information fausse ou inexacte diffusée sans intention nécessaire de tromper.", "médias"),
        Entry("cyberharcèlement", "Harcèlement réalisé au moyen de services numériques, par des messages, publications ou autres comportements répétés.", "société numérique"),
        Entry("intox", "Information mensongère ou récit trompeur ; dans le langage courant, le mot peut aussi désigner une plaisanterie destinée à tromper.", "langage courant"),
        Entry("mème", "Image, vidéo, phrase ou idée humoristique reprise et adaptée par les internautes.", "culture numérique", listOf("meme")),
        Entry("émoticône", "Représentation graphique d'une émotion ou d'une expression, souvent formée avec des caractères.", "communication", listOf("emoji")),
        Entry("lien hypertexte", "Élément cliquable qui mène vers une autre page, un fichier ou une ressource.", "numérique", listOf("lien")),
        Entry("QR code", "Code graphique pouvant être lu par un appareil pour accéder rapidement à une information ou à un service.", "numérique", listOf("code qr")),
        Entry("télétravail", "Organisation dans laquelle une activité professionnelle est effectuée à distance, en dehors des locaux habituels.", "société"),
        Entry("collaboration", "Action de travailler avec d'autres personnes pour atteindre un objectif commun.", "vie quotidienne"),
        Entry("innovation", "Introduction d'une idée, d'une méthode ou d'un produit nouveau ou sensiblement amélioré.", "société"),
        Entry("durabilité", "Capacité à durer dans le temps ; le mot désigne aussi une approche qui prend en compte les effets à long terme.", "société"),
        Entry("transition énergétique", "Évolution du système énergétique vers des sources et des usages moins polluants et plus durables.", "environnement"),
        Entry("énergie renouvelable", "Énergie provenant de sources naturelles qui se reconstituent à l'échelle humaine, comme le soleil, le vent ou l'eau.", "environnement"),
        Entry("empreinte carbone", "Mesure des émissions de gaz à effet de serre associées à une activité, un produit ou une organisation.", "environnement"),
        Entry("biodiversité", "Variété des êtres vivants, de leurs gènes et des écosystèmes dans lesquels ils vivent.", "environnement"),

        Entry("chaîne de blocs", "Technologie de registre numérique partagé dans laquelle des informations sont regroupées en blocs liés les uns aux autres et protégés par des mécanismes cryptographiques.", "informatique", listOf("blockchain")),
        Entry("cryptomonnaie", "Actif numérique dont les transactions reposent généralement sur des techniques cryptographiques et un réseau informatique.", "numérique"),
        Entry("commerce électronique", "Achat et vente de biens ou de services au moyen d'Internet.", "économie", listOf("e-commerce")),
        Entry("géolocalisation", "Détermination approximative ou précise de la position géographique d'un appareil ou d'une personne à partir de données disponibles.", "numérique"),
        Entry("biométrie", "Reconnaissance ou vérification d'une personne à partir de caractéristiques physiques ou comportementales, comme une empreinte digitale.", "technologie"),
        Entry("reconnaissance vocale", "Technique permettant à un système informatique d'identifier les mots prononcés.", "technologie"),
        Entry("synthèse vocale", "Technique qui transforme un texte en parole produite par un système informatique.", "technologie"),
        Entry("assistant virtuel", "Programme qui répond à des demandes ou aide à effectuer des tâches par texte ou par la voix.", "numérique"),
        Entry("navigateur", "Logiciel utilisé pour consulter des pages et des services sur le Web.", "informatique", listOf("navigateur web")),
        Entry("moteur de recherche", "Service qui aide à trouver des pages ou des informations sur le Web à partir de mots-clés ou de questions.", "numérique"),
        Entry("serveur", "Ordinateur ou programme qui fournit des données ou des services à d'autres appareils ou programmes.", "informatique"),
        Entry("réseau local", "Réseau qui relie des appareils dans un espace limité, par exemple une maison, une école ou un bureau.", "informatique", listOf("lan")),
        Entry("connexion sans fil", "Connexion qui transmet des données sans câble, par exemple par Wi-Fi ou Bluetooth.", "technologie"),
        Entry("bande passante", "Capacité d'une liaison de communication à transporter des données pendant un temps donné.", "informatique"),
        Entry("latence", "Délai entre l'envoi d'une information et la réception de la réponse correspondante.", "informatique"),
        Entry("interface de programmation", "Ensemble de règles qui permet à des logiciels de communiquer entre eux.", "informatique", listOf("api")),
        Entry("open data", "Données rendues accessibles et réutilisables selon des conditions de licence définies.", "numérique", listOf("donnees ouvertes")),
        Entry("licence logicielle", "Texte juridique qui précise les conditions d'utilisation, de copie, de modification et de partage d'un logiciel.", "informatique"),
        Entry("modèle de langage", "Système entraîné sur des textes pour traiter ou produire du langage, par exemple pour compléter ou résumer des phrases.", "intelligence artificielle", listOf("llm")),
        Entry("hallucination d'une ia", "Réponse générée par un système d'IA qui paraît plausible mais contient une information inventée ou incorrecte.", "intelligence artificielle"),
        Entry("biais algorithmique", "Résultat systématiquement défavorable ou déséquilibré produit par un algorithme en raison de ses données ou de sa conception.", "intelligence artificielle"),
        Entry("vérification des faits", "Démarche qui consiste à contrôler une affirmation en la comparant à des sources et à des éléments fiables.", "médias", listOf("fact checking")),
        Entry("source fiable", "Source dont l'origine, les compétences, les méthodes et les éléments de preuve peuvent être examinés.", "information"),
        Entry("procrastination", "Tendance à remettre à plus tard une tâche qui pourrait être réalisée maintenant.", "vie quotidienne"),
        Entry("multitâche", "Capacité apparente ou organisation consistant à gérer plusieurs tâches ; passer rapidement de l'une à l'autre peut toutefois réduire l'attention.", "vie quotidienne"),
        Entry("autonomie", "Capacité à agir, apprendre ou prendre des décisions par soi-même dans un cadre donné.", "vie quotidienne"),
        Entry("compétence", "Capacité à mobiliser des connaissances et des savoir-faire pour réaliser une tâche.", "éducation"),
        Entry("esprit critique", "Capacité à examiner une information, vérifier les raisons et les preuves, et éviter de conclure trop vite.", "éducation"),
        Entry("créativité", "Capacité à imaginer des idées ou des réalisations nouvelles et pertinentes.", "éducation"),
        Entry("résilience", "Capacité à s'adapter et à se reconstruire après une difficulté ou un changement.", "vie quotidienne"),
        Entry("c'est carré", "Expression familière qui signifie qu'une chose est bien organisée, claire ou correctement réalisée.", "argot contemporain"),
        Entry("c'est une masterclass", "Expression familière qui désigne une prestation, une explication ou une réalisation jugée excellente.", "argot contemporain"),
        Entry("c'est gênant", "Peut décrire une situation embarrassante ; dans certains usages familiers, « cringe » exprime une gêne ou un malaise devant quelque chose.", "argot contemporain", listOf("cringe")),
        Entry("force à toi", "Formule familière d'encouragement qui signifie « bon courage » ou « je te soutiens ». ", "argot contemporain"),
        Entry("ça régale", "Expression familière qui signifie qu'une chose fait très plaisir ou est particulièrement appréciée.", "argot contemporain"),
        Entry("c'est abusé", "Expression familière qui indique qu'une situation paraît excessive, injuste ou difficile à accepter.", "argot contemporain"),
        Entry("j'avoue", "Dans la conversation familière, peut signifier « je le reconnais » ou marquer un accord avec ce qui vient d'être dit.", "argot contemporain"),
        Entry("t'inquiète", "Forme familière de « ne t'inquiète pas », utilisée pour rassurer ou dire qu'une situation est sous contrôle.", "argot contemporain"),
        Entry("wesh", "Interjection très familière qui peut servir de salutation, d'interpellation ou exprimer la surprise ; son sens dépend fortement du contexte.", "argot contemporain"),
        Entry("c'est lourd", "Selon le contexte, signifie qu'un objet est pesant ou, familièrement, qu'une chose est impressionnante ou excellente.", "argot contemporain"),
        Entry("être chaud", "Selon le contexte, signifie avoir chaud, être motivé ou être prêt à faire quelque chose ; le sens dépend de la phrase.", "argot contemporain"),

        // Vie quotidienne, communication et société
        Entry("budget", "Prévision des recettes et des dépenses pour une période donnée.", "vie quotidienne"),
        Entry("économie", "Étude de la production, de la répartition et de l'utilisation des ressources et des biens.", "société"),
        Entry("inflation", "Hausse générale et durable du niveau des prix, qui réduit le pouvoir d'achat d'une même somme.", "économie"),
        Entry("pouvoir d'achat", "Quantité de biens et de services qu'un revenu permet d'acheter.", "économie"),
        Entry("démocratie", "Système politique dans lequel le pouvoir appartient au peuple, directement ou par l'intermédiaire de représentants.", "société"),
        Entry("citoyenneté", "Statut et participation d'une personne à la vie politique et civique d'une communauté.", "société"),
        Entry("égalité", "Principe selon lequel des personnes placées dans une même situation doivent bénéficier des mêmes droits et d'un traitement équitable.", "société"),
        Entry("équité", "Recherche d'un traitement juste qui tient compte des situations et des besoins différents.", "société"),
        Entry("responsabilité", "Obligation de répondre de ses actes et d'assumer leurs conséquences.", "vie quotidienne"),
        Entry("respect", "Considération accordée à une personne, à ses droits, à ses idées ou aux règles communes.", "vie quotidienne"),
        Entry("préjugé", "Jugement formé à l'avance, sans connaissance suffisante des faits ou de la personne.", "société"),
        Entry("stéréotype", "Représentation simplifiée et souvent généralisée d'un groupe ou d'une situation.", "société"),
        Entry("solidarité", "Soutien mutuel entre des personnes ou des groupes confrontés à des besoins ou à des difficultés.", "société"),
        Entry("bénévolat", "Activité accomplie librement sans rémunération, généralement au service d'une cause ou d'une organisation.", "société"),
        Entry("débat", "Échange organisé d'idées et d'arguments autour d'une question sur laquelle des opinions peuvent diverger.", "communication"),
        Entry("compromis", "Accord obtenu lorsque plusieurs parties acceptent chacune certaines concessions.", "communication"),
        Entry("nuance", "Différence légère mais importante qui permet de préciser le sens d'une idée ou d'une opinion.", "langue"),
        Entry("contexte", "Ensemble des circonstances et des informations qui aident à comprendre un mot, une phrase ou un événement.", "langue"),
        Entry("implicite", "Ce qui est suggéré ou compris sans être exprimé directement.", "langue"),
        Entry("sous-entendu", "Idée que l'on laisse comprendre sans la dire explicitement.", "communication"),
        Entry("ironie", "Manière d'exprimer une idée en laissant entendre un sens différent, parfois opposé, souvent pour critiquer ou faire sourire.", "langue"),
        Entry("sarcasme", "Forme d'ironie mordante qui vise à se moquer ou à blesser.", "langue"),
        Entry("registre de langue", "Niveau de langue choisi selon la situation, le destinataire et le but de la communication.", "français"),
        Entry("langage familier", "Registre utilisé dans des échanges informels, avec des mots et des tournures moins soutenus.", "français"),
        Entry("langage courant", "Registre neutre adapté à la plupart des échanges de la vie quotidienne.", "français"),
        Entry("langage soutenu", "Registre soigné, souvent employé dans des contextes formels ou littéraires.", "français"),
        Entry("reformulation", "Action d'exprimer une même idée avec d'autres mots pour la rendre plus claire ou adaptée.", "français"),
        Entry("paraphrase", "Reformulation d'un texte ou d'une idée en conservant son sens général.", "français"),
        Entry("ambiguïté", "Caractère d'un mot ou d'un énoncé qui peut recevoir plusieurs interprétations.", "français"),
        Entry("polysémie", "Propriété d'un mot qui possède plusieurs sens liés entre eux.", "français"),
        Entry("homonyme", "Mot qui se prononce ou s'écrit comme un autre mot, tout en ayant un sens différent.", "français"),
        Entry("synonyme", "Mot ou expression dont le sens est proche de celui d'un autre dans un contexte donné.", "français"),
        Entry("antonyme", "Mot dont le sens s'oppose à celui d'un autre.", "français"),
        Entry("paronyme", "Mot proche d'un autre par sa forme ou sa prononciation, mais de sens différent.", "français"),
        Entry("néologisme", "Mot ou expression nouvellement créé, ou emploi nouveau d'un mot existant.", "français"),
        Entry("anglicisme", "Mot ou tournure emprunté à l'anglais ou calqué sur l'anglais.", "français"),
        Entry("abréviation", "Forme raccourcie d'un mot ou d'une expression.", "français"),
        Entry("acronyme", "Sigle qui se prononce comme un mot, par exemple ONU.", "français"),
        Entry("sigle", "Groupe de lettres formé à partir des initiales de plusieurs mots.", "français"),

        // Expressions courantes et sens figuré
        Entry("avoir le cœur sur la main", "Être généreux et aimer aider les autres.", "expression courante"),
        Entry("avoir un coup de cœur", "Éprouver une attirance ou un enthousiasme immédiat pour quelqu'un ou quelque chose.", "expression courante"),
        Entry("avoir la tête dans les nuages", "Être distrait ou perdu dans ses pensées.", "expression courante"),
        Entry("donner un coup de main", "Aider quelqu'un dans une tâche.", "expression courante"),
        Entry("prendre son temps", "Agir sans se presser.", "expression courante"),
        Entry("perdre son temps", "Consacrer du temps à une activité qui n'apporte pas le résultat attendu.", "expression courante"),
        Entry("être au courant", "Être informé d'une situation.", "expression courante"),
        Entry("mettre les choses au point", "Clarifier une situation ou régler un malentendu.", "expression courante"),
        Entry("faire attention", "Être vigilant et prendre garde.", "expression courante"),
        Entry("faire de son mieux", "Agir avec tous les efforts dont on est capable.", "expression courante"),
        Entry("ne pas perdre de vue", "Garder un objectif ou une information à l'esprit.", "expression courante"),
        Entry("prendre une décision", "Choisir une solution après réflexion.", "expression courante"),
        Entry("être à la hauteur", "Avoir les capacités nécessaires pour répondre à une attente ou à une difficulté.", "expression courante"),
        Entry("avoir raison", "Être dans le vrai ou présenter un raisonnement correct.", "expression courante"),
        Entry("avoir tort", "Se tromper ou défendre une idée incorrecte.", "expression courante"),
        Entry("faire fausse route", "Suivre une mauvaise piste ou adopter un raisonnement erroné.", "expression courante"),
        Entry("mettre en évidence", "Faire ressortir clairement un fait ou une caractéristique.", "expression courante"),
        Entry("prendre du recul", "Examiner une situation avec davantage de distance et de réflexion.", "expression courante"),
        Entry("aller droit au but", "Exprimer directement l'essentiel sans détour.", "expression courante"),
        Entry("être dans le doute", "Ne pas savoir quelle idée ou quelle décision choisir.", "expression courante"),
        Entry("ça vaut le coup", "Cela mérite l'effort, le temps ou la dépense nécessaires.", "familier"),
        Entry("c'est pas grave", "Formulation familière de « ce n'est pas grave », pour dire qu'un problème est peu important ou pardonné.", "familier"),
        Entry("j'en ai marre", "Expression familière qui signifie être lassé ou fortement agacé par une situation.", "familier"),
        Entry("ça me dit quelque chose", "Avoir une impression de reconnaissance sans se souvenir exactement.", "familier"),
        Entry("je vois ce que tu veux dire", "Indiquer que l'on comprend l'idée exprimée.", "courant"),
        Entry("ça dépend", "La réponse varie selon les circonstances ou les conditions.", "courant"),
        Entry("pas du tout", "Négation qui signifie absolument non.", "courant"),
        Entry("sans doute", "Probablement ; selon le contexte, peut aussi exprimer une forte conviction.", "courant"),
        Entry("à vrai dire", "Expression utilisée pour introduire une précision ou une opinion sincère.", "courant"),
        Entry("en gros", "De manière résumée ou approximative ; registre familier.", "familier"),
        Entry("bref", "Mot qui annonce un résumé ou permet de terminer une explication.", "courant"),
        Entry("du coup", "Expression familière souvent employée pour introduire une conséquence ; à éviter en répétition dans un écrit formel.", "familier"),
        Entry("grave", "Dans le langage familier, peut renforcer une affirmation (« c'est grave intéressant ») ; le sens courant est sérieux ou important.", "familier"),
        Entry("carrément", "Dans le langage familier, signifie complètement, franchement ou tout à fait.", "familier"),
        Entry("nickel", "Dans le langage familier, signifie très bien, propre ou en parfait état selon le contexte.", "familier"),
        Entry("bof", "Interjection exprimant un enthousiasme faible, une hésitation ou une indifférence.", "familier"),
        Entry("la galère", "Situation difficile ou pénible ; registre familier.", "familier"),
        Entry("assurer", "Dans le langage familier, réussir, être fiable ou bien faire quelque chose selon le contexte.", "familier"),
        Entry("gérer", "Organiser ou maîtriser une situation ; familièrement, réussir à faire face.", "courant"),
        Entry("se débrouiller", "Trouver par soi-même une manière de faire face à une difficulté.", "courant"),
        Entry("être motivé", "Avoir l'envie et l'énergie nécessaires pour agir ou atteindre un objectif.", "courant"),
        Entry("être concentré", "Diriger son attention vers une tâche ou un sujet.", "courant")
    )

    private val orderedEntries = entries.sortedByDescending { it.word.length }

    fun concepts(raw: String): Set<String> {
        val n = norm(raw)
        return orderedEntries.filter { entry ->
            (listOf(entry.word) + entry.variants).any { candidate ->
                val c = norm(candidate)
                c.isNotBlank() && Regex("(^| )" + Regex.escape(c) + "( |$)").containsMatchIn(n)
            }
        }.mapTo(linkedSetOf()) { it.word }
    }

    private fun findAskedTerm(n: String): String? {
        val patterns = listOf(
            Regex("(?:que signifie|que veut dire|ca veut dire quoi|c'est quoi|qu'est ce que|definition de|definis|explique moi|explique)\\s+(?:le mot |l'expression |le terme )?(.+)"),
            Regex("(?:sens de|signification de)\\s+(.+)")
        )
        return patterns.firstNotNullOfOrNull { p ->
            p.find(n)?.groupValues?.getOrNull(1)?.trim()?.trimEnd('?', '.', '!')
        }?.removePrefix("le mot ")?.removePrefix("l'expression ")?.removePrefix("le terme ")
            ?.removePrefix("le ")?.removePrefix("la ")?.removePrefix("les ")?.removePrefix("l'")?.trim()
    }

    private val spellingTips = mapOf(
        "a / à" to "« a » est le verbe avoir au présent : il a un livre. « à » est une préposition : il va à l'école. Astuce : remplace « a » par « avait » ; si la phrase reste correcte, écris a sans accent.",
        "et / est" to "« et » relie des mots ou des idées : Paul et Awa. « est » est le verbe être : il est prêt. Astuce : remplace « est » par « était » ; si cela fonctionne, écris est.",
        "son / sont" to "« son » est un déterminant possessif : son cahier. « sont » est le verbe être au pluriel : ils sont là. Astuce : remplace sont par étaient.",
        "on / ont" to "« on » est un pronom : on travaille. « ont » est le verbe avoir au pluriel : ils ont un cours. Astuce : remplace ont par avaient.",
        "ce / se" to "« ce » est un déterminant ou un pronom démonstratif : ce livre, ce sera utile. « se » accompagne un verbe pronominal : il se lave.",
        "ces / ses" to "« ces » montre ou désigne : ces livres. « ses » indique la possession : ses livres. Astuce : remplace par « mes » ; si cela garde le sens de possession, écris ses.",
        "c'est / s'est" to "« c'est » signifie « cela est » : c'est intéressant. « s'est » accompagne un verbe pronominal au passé composé : elle s'est levée.",
        "ou / où" to "« ou » exprime un choix : thé ou café. « où » indique un lieu ou un moment : où vas-tu ? Astuce : si tu peux remplacer par « ou bien », il n'y a pas d'accent.",
        "la / là" to "« la » peut être un article ou un pronom : la maison, je la vois. « là » indique souvent un lieu : pose-le là.",
        "leur / leurs" to "« leur » devant un verbe est un pronom invariable : je leur parle. Devant un nom, leur ou leurs est un déterminant possessif qui s'accorde avec le nom : leur maison, leurs maisons.",
        "quel / qu'elle" to "« quel » accompagne un nom ou s'emploie dans une question : quel jour ? « qu'elle » correspond à « que elle » : je pense qu'elle viendra.",
        "davantage / d'avantage" to "« davantage » signifie « plus » : travaille davantage. « d'avantage » signifie « de bénéfice » ou « de profit » : tirer un avantage.",
        "peut-être / peut être" to "« peut-être » signifie probablement : il viendra peut-être. « peut être » est le verbe pouvoir suivi du verbe être : cela peut être vrai.",
        "quelque / quel que" to "« quelque » peut signifier un certain ou environ : quelques jours. « quel que » s'accorde avec le nom ou le sujet dans une tournure comme « quel que soit ton choix ».",
        "quoique / quoi que" to "« quoique » signifie « bien que » : quoique fatigué, il continue. « quoi que » signifie « quelle que soit la chose que » : quoi que tu choisisses.",
        "plutôt / plus tôt" to "« plutôt » signifie de préférence ou assez : viens plutôt demain. « plus tôt » indique un moment antérieur : arrive plus tôt.",
        "près / prêt" to "« près » indique la proximité : près de l'école. « prêt » signifie préparé ou disposé : je suis prêt.",
        "sans / s'en" to "« sans » signifie en l'absence de : sans bruit. « s'en » associe le pronom se et en : il s'en va.",
        "leur / leurs" to "Devant un verbe, « leur » est un pronom invariable : je leur écris. Devant un nom, il s'accorde : leur idée, leurs idées."
    )

    private fun spellingAnswer(n: String): String? {
        val asks = Regex("\\b(difference entre|quand utiliser|comment choisir entre|ne pas confondre|explique la difference entre)\\b").find(n)
        if (asks != null) {
            val tail = n.substring(asks.range.last + 1).trim()
            val pair = spellingTips.entries.firstOrNull { (k, _) ->
                val parts = k.split("/").map { norm(it).trim() }.filter { it.isNotBlank() }
                parts.size == 2 && parts.all { part ->
                    Regex("(^| )" + Regex.escape(part) + "( |$)").containsMatchIn(tail)
                }
            }
            if (pair != null) return pair.value
        }
        if (Regex("\\b(homophones|homophone grammatical|pieges orthographiques|erreurs d'orthographe)\\b").containsMatchIn(n)) {
            return "Quelques homophones à distinguer : a/à, et/est, son/sont, on/ont, ce/se, ces/ses, c'est/s'est, ou/où, la/là, leur/leurs. Demande-moi une paire précise pour avoir la règle et une astuce de vérification."
        }
        return null
    }

    private fun grammarAnswer(n: String): String? = when {
        Regex("\\b(registres? de langue|langage familier|langage courant|langage soutenu)\\b").containsMatchIn(n) ->
            "On distingue généralement trois registres : familier (entre proches, tournures relâchées), courant (neutre et adapté à la plupart des situations) et soutenu (plus soigné, notamment à l'écrit formel). Le choix dépend du destinataire et du contexte."
        Regex("\\b(figure de style|metaphore|comparaison|personnification|hyperbole|antithese|anaphore|oxymore)\\b").containsMatchIn(n) ->
            "Les figures de style renforcent ou nuancent l'expression : la comparaison rapproche deux éléments avec un outil (« comme ») ; la métaphore les rapproche sans outil ; la personnification donne des traits humains ; l'hyperbole exagère ; l'anaphore répète un mot au début de plusieurs groupes ; l'oxymore associe deux termes opposés."
        Regex("\\b(phrase active et passive|voix active|voix passive)\\b").containsMatchIn(n) ->
            "À la voix active, le sujet fait l'action : « Le chercheur observe l'étoile. » À la voix passive, le sujet subit l'action : « L'étoile est observée par le chercheur. » Le complément d'agent peut être introduit par « par » ou parfois « de »."
        Regex("\\b(proposition principale|proposition subordonnee|proposition independante|subordination)\\b").containsMatchIn(n) ->
            "Une proposition contient généralement un verbe conjugué. Une indépendante ne dépend pas d'une autre ; une principale commande une subordonnée ; une subordonnée dépend d'une autre proposition et peut être introduite par un pronom relatif ou une conjonction."
        Regex("\\b(accord du participe passe|participe passe)\\b").containsMatchIn(n) ->
            "Règle générale : avec être, le participe passé s'accorde avec le sujet (« elles sont arrivées »). Avec avoir, il ne s'accorde généralement pas avec le sujet ; il s'accorde avec le COD si celui-ci est placé avant (« les lettres que j'ai écrites »). Il existe des cas particuliers."
        Regex("\\b(ponctuation|virgule|point virgule|deux points)\\b").containsMatchIn(n) ->
            "Le point termine une phrase ; la virgule sépare des éléments ou marque une pause ; le point-virgule sépare des propositions liées ; les deux-points annoncent souvent une explication, une citation ou une liste. La ponctuation aide à organiser le sens."
        Regex("\\b(accord sujet verbe|sujet et verbe)\\b").containsMatchIn(n) ->
            "Le verbe s'accorde avec son sujet en personne et en nombre : « l'élève écrit », « les élèves écrivent ». Pour trouver le sujet, demande « qui est-ce qui ? » ou « qu'est-ce qui ? » avant le verbe."
        Regex("\\b(nature et fonction|classe grammaticale)\\b").containsMatchIn(n) ->
            "La nature (ou classe grammaticale) indique ce qu'est un mot : nom, verbe, adjectif, pronom, déterminant, adverbe, préposition ou conjonction. La fonction indique son rôle dans la phrase : sujet, COD, COI, attribut, complément circonstanciel, etc."
        Regex("\\b(champ lexical|champ semantique)\\b").containsMatchIn(n) ->
            "Un champ lexical regroupe des mots liés à un même thème (mer : vague, bateau, plage). Le champ sémantique désigne l'ensemble des sens qu'un même mot peut prendre selon le contexte."
        else -> null
    }

    fun solve(raw: String): String? {
        val n = norm(raw)
        if (n.isBlank()) return null

        spellingAnswer(n)?.let { return it }
        grammarAnswer(n)?.let { return it }

        val asksDefinition = Regex("\\b(que signifie|que veut dire|ca veut dire quoi|c'est quoi|qu'est ce que|definition de|definis|explique moi|explique)\\b").containsMatchIn(n)
        if (asksDefinition) {
            val term = findAskedTerm(n)
            if (term != null) {
                val entry = orderedEntries.firstOrNull { e ->
                    (listOf(e.word) + e.variants).any { norm(it) == term || norm(it).trim() == term }
                } ?: orderedEntries.firstOrNull { e ->
                    (listOf(e.word) + e.variants).any { norm(it).length >= 4 && term.contains(norm(it)) }
                }
                if (entry != null) return "« ${entry.word} » (${entry.domain}) : ${entry.definition}"
            }
        }

        if (Regex("\\b(mots modernes|vocabulaire moderne|mots du numerique|vocabulaire du numerique|mots actuels)\\b").containsMatchIn(n)) {
            return "Voici des mots contemporains : intelligence artificielle (IA), algorithme, données, robotique, drone, capteur, cybersécurité, hameçonnage, réseau social, influenceur, podcast, diffusion en continu (streaming), infox, empreinte numérique, réalité virtuelle et impression 3D. Demande-moi le sens d'un mot pour obtenir sa définition."
        }
        if (Regex("\\b(expressions courantes|expressions francaises|expressions familieres|langage courant)\\b").containsMatchIn(n)) {
            return "Quelques expressions : « donner un coup de main » (aider), « être au courant » (être informé), « faire fausse route » (se tromper de piste), « prendre du recul » (examiner avec distance), « aller droit au but » (parler directement), « ça vaut le coup » (cela mérite l'effort), « j'en ai marre » (je suis lassé, familier)."
        }
        if (Regex("\\b(synonyme|synonymes)\\b").containsMatchIn(n)) {
            val term = Regex("synonymes? de\\s+([a-z -]+)").find(n)?.groupValues?.get(1)?.trim()
            if (term != null) {
                val e = orderedEntries.firstOrNull { norm(it.word) == term }
                if (e != null) return "Mots ou expressions proches de « ${e.word} » : ${(e.variants + listOfNotNull(e.word)).joinToString(", ")}. Le meilleur synonyme dépend de la phrase."
            }
        }
        if (Regex("\\b(registre familier|en langage soutenu|en langage courant|reformule en)\\b").containsMatchIn(n)) {
            return "Je peux reformuler une phrase dans un registre familier, courant ou soutenu. Envoie la phrase à transformer et précise le registre souhaité."
        }
        return null
    }

    /** Indique si un mot ou une expression appartient au vocabulaire local connu. */
    fun knows(raw: String): Boolean {
        val q = norm(raw)
        if (q.isBlank()) return false
        return entries.any { entry ->
            norm(entry.word) == q || entry.variants.any { norm(it) == q }
        }
    }

    fun entriesCount(): Int = entries.size
}
