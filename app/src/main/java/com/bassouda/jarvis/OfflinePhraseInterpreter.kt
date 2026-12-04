package com.bassouda.jarvis

import java.text.Normalizer

/**
 * Interprétation contextuelle locale : les mots inconnus ne bloquent pas la
 * compréhension si les autres mots de la phrase indiquent une matière, une
 * opération, une grandeur, une unité ou une consigne connue.
 */
object OfflinePhraseInterpreter {
    private fun normalize(value: String): String =
        Normalizer.normalize(value.lowercase(), Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
            .replace("’", "'")
            .replace('-', ' ')
            .replace("×", " x ")
            .replace("÷", " / ")
            .replace("−", "-")
            .replace(Regex("[^a-z0-9²³.+*/=,-]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

    private val common = setOf(
        "je","tu","il","elle","on","nous","vous","ils","elles","me","moi","te","toi",
        "le","la","les","un","une","des","du","de","d","a","au","aux","et","ou","mais",
        "donc","car","que","qui","quoi","comment","pourquoi","combien","quel","quelle",
        "quels","quelles","est","sont","etre","avoir","avec","sans","dans","sur","par",
        "pour","entre","si","alors","donne","donner","calcule","calculer","trouve","trouver",
        "cherche","chercher","resous","resoudre","explique","expliquer","determine",
        "determiner","montre","montrer","verifie","verifier","fais","faire","exercice",
        "question","reponse","resultat","valeur","valeurs","formule","formules","application",
        "utilise","utiliser","fait","fais","donnees","donnee","sachant","lorsque","lorsqu","on","aussi",
        "svp","stp","s'il","plait","voudrais","veux","peux","peut","pouvez","pourrais",
        "ouvre","ouvrir","ouvert","allume","allumer","eteins","eteindre","eteint","coupe","couper",
        "regle","regler","augmente","augmenter","baisse","baisser","lance","lancer","ferme","fermer",
        "ecris","ecrire","redige","rediger","ajoute","ajouter","enregistre","enregistrer","note","notes",
        "prends","prendre","lis","lire","montre","montrer","affiche","afficher","cherche","chercher",
        "appelle","appeler","envoie","envoyer","rappelle","rappeler","calcule","calculer","explique","expliquer",
        "lampe","flash","torche","volume","son","luminosite","ecran","application","appli","calculatrice",
        "alarme","reveil","minuteur","chrono","rappel","contact","sms","message","whatsapp","agenda",
        "fichier","photo","image","musique","gps","wifi","bluetooth","telephone","appareil",
        "blague","bonjour","salut","merci","meteo","date","heure","temps","batterie","stockage","signifie","signification","definition","sens","mot","expression","est-ce"
    )

    private val scientific = setOf(
        "math","mathematique","mathematiques","physique","chimie","chimique","biologie","biologique",
        "force","forces","poids","masse","acceleration","accelerer","vitesse","rapide","distance",
        "deplacement","temps","duree","hauteur","energie","travail","puissance","pression","densite",
        "volume","tension","intensite","resistance","frequence","periode","gravite","gravitation",
        "champ","newton","einstein","relativite","charge","coulomb","electrique","lumiere","inertie",
        "mouvement","mouvement","repos","reaction","action","mole","mol","molaire","concentration",
        "dilution","solute","solution","proportion","pourcentage","composition","entites","atomes",
        "molecules","avogadro","formule","brute","moleculaire","ph","poh","reaction","equation",
        "gaz","rendement","combustion","titrage","dosage","acide","base","metal","metaux",
        "cellule","cellules","cytoplasme","membrane","noyau","organite","mitochondrie","chloroplaste",
        "chlorophylle","vacuole","ribosome","adn","arn","gene","genes","genetique","chromosome",
        "heredite","allele","genotype","phenotype","mendel","mitose","meiose","reproduction",
        "fecondation","gamete","photosynthese","respiration","ecosysteme","ecologie","evolution",
        "bacterie","virus","plante","animal","tissu","sang","coeur","poumon","cerveau","digestion",
        "enzyme","proteine","nutrition","espece","fleur","graine","pollinisation","hormone",
        "muscle","squelette","neurone","anticorps","biodiversite","mutation","vaccin"
    )

    private val units = setOf(
        "kg","g","mg","m","km","cm","mm","s","sec","min","h","heure","heures","l","ml",
        "m3","cm3","n","j","w","v","a","ohm","pa","hz","c","mol","mol/l","g/mol","m/s",
        "km/h","m/s2","n/kg","n/c","coulomb","tesla","bar","atm","k","°c","celsius"
    )

    private val aliases = mapOf(
        "celerite" to "vitesse", "rapidite" to "vitesse", "force resultante" to "force",
        "pesanteur" to "gravite", "quantite de matiere" to "mole",
        "nombre de molecule" to "molecules", "organisme vivant" to "organisme",
        "energie cinetique" to "energie", "energie potentielle" to "energie"
    )

    private val studySignals = setOf(
        "equation","equations","fonction","fonctions","derivee","derivees","integrale","integrales",
        "primitive","primitives","logarithme","logarithmes","racine","racines","polynome","polynomes",
        "inequation","inequations","fraction","fractions","puissance","puissances","proportion",
        "probabilite","probabilites","statistique","statistiques","suite","suites","limite","limites",
        "triangle","cercle","aire","perimetre","vecteur","vecteurs","geometrie","algebre",
        "calculer","calcul","calculs","factoriser","factorisation","developper","simplifier",
        "force","forces","masse","poids","vitesse","acceleration","gravite","energie","pression",
        "tension","intensite","resistance","newton","gravitation","mouvement","molaire","atome",
        "molecule","reaction","cellule","adn","mitose","meiose","photosynthese","biologie","physique","chimie"
    )

    /** Un signal scolaire doit être reconnu avant de reconstruire une phrase incomplète. */
    fun hasStudySignal(raw: String): Boolean {
        val n = normalize(raw)
        val tokens = n.split(Regex("\\s+")).filter { it.isNotBlank() }
        return tokens.any { it in scientific || it in units || it in studySignals || it.any { ch -> ch.isDigit() } } ||
            Regex("""[+*/=×÷^]""").containsMatchIn(n)
    }

    /**
     * Retourne la phrase initiale puis, si nécessaire, une phrase reconstruite.
     * Les valeurs numériques, unités, noms scientifiques et mots de consigne
     * sont conservés ; les termes inconnus sont écartés sans inventer de données.
     */
    fun candidates(raw: String): List<String> {
        val original = raw.trim()
        if (original.isBlank()) return emptyList()
        val normalized = normalize(original)
        val result = linkedSetOf(original)
        val aliasExpanded = aliases.entries.fold(normalized) { text, entry ->
            text.replace(entry.key, entry.value)
        }
        if (aliasExpanded != normalized) result.add(aliasExpanded)

        // Ramène les variantes lexicales reconnues à leur notion canonique.
        // Exemple : « prouve » / « établir » deviennent « demontrer ».
        val canonicalTokens = normalized.split(" ").map { token ->
            val bare = token.trim('.', ',', ';', ':', '?', '!')
            FrenchEngine.canonicalWord(bare) ?: bare
        }
        val canonicalSentence = canonicalTokens.joinToString(" ").trim()
        if (canonicalSentence.isNotBlank() && canonicalSentence != normalized) {
            result.add(canonicalSentence)
        }

        val tokens = normalized.split(" ").filter { it.isNotBlank() }
        val kept = tokens.filter { token ->
            val bare = token.trim('.', ',', ';', ':', '?', '!')
            bare in common || bare in scientific || bare in units ||
                FrenchEngine.canonicalWord(bare) != null || FrenchKnowledge.knows(bare) ||
                bare.any { it.isDigit() } || bare in setOf("x","y","z","a","b","c","m","n","p","v","f","r","t","g","e","pi")
        }
        val recognized = kept.count { token ->
            val bare = token.trim('.', ',', ';', ':', '?', '!')
            bare in scientific || bare in units || FrenchEngine.canonicalWord(bare) != null ||
                FrenchKnowledge.knows(bare) || bare.any { it.isDigit() } ||
                bare in setOf("ouvre","ouvrir","allume","allumer","eteins","eteindre","coupe","regle","lance",
                    "ecris","redige","ajoute","enregistre","note","notes","prends","lis","lire","montre",
                    "affiche","cherche","appelle","envoie","rappelle","calcule","explique","lampe","flash",
                    "torche","volume","son","luminosite","ecran","application","calculatrice","alarme",
                    "reveil","minuteur","chrono","rappel","contact","sms","message","whatsapp","agenda",
                    "fichier","photo","image","musique","gps","wifi","bluetooth","telephone","batterie",
                    "stockage","blague","bonjour","salut","merci","meteo","date","heure")
        }
        if (kept.size >= 2 && recognized >= 1 && kept.size < tokens.size) {
            result.add(kept.joinToString(" "))
        }
        return result.toList()
    }
}
