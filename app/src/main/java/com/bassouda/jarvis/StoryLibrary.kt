package com.bassouda.jarvis

import java.text.Normalizer

/**
 * Catalogue de 100 thèmes de contes originaux.
 * Le texte complet est rédigé à la demande pour éviter des histoires répétitives.
 * La lecture bambara demande une voix bm-ML disponible dans le moteur TTS du téléphone.
 */
object StoryLibrary {
    const val FRENCH = "fr"
    const val BAMBARA = "bm"

    data class Request(val title: String, val language: String, val prompt: String)

    private val titles = listOf(
        "Le lièvre et le baobab",
        "La calebasse perdue",
        "Le petit cultivateur patient",
        "La hyène et le tambour",
        "La tortue qui voulait voler",
        "Le secret de la rivière",
        "L'enfant et la vieille femme",
        "Le marché des animaux",
        "Le griot et la parole donnée",
        "Le lion qui avait peur du noir",
        "La graine de mil",
        "Le forgeron généreux",
        "Le chien et la chèvre",
        "La fille aux trois souhaits",
        "Le village sans pluie",
        "Le singe et le miel",
        "Le pêcheur et le génie du fleuve",
        "La jarre de sagesse",
        "Le petit berger courageux",
        "Le baobab aux fruits d'or",
        "Le caméléon et la vérité",
        "La fourmi et le grain de riz",
        "Le chasseur qui écoutait",
        "La calebasse magique",
        "Le vieux baobab et l'orage",
        "La promesse du jeune roi",
        "Le secret de la termitière",
        "Le hibou et la lune",
        "La chèvre qui voulait être reine",
        "Le pont de l'amitié",
        "Le tambour qui parlait",
        "Le champ partagé",
        "La mare aux crocodiles",
        "Le lièvre et les étoiles",
        "La petite fille et le vent",
        "Le voyage du calao",
        "Le roi et le paysan",
        "La poule aux œufs de mil",
        "Le singe qui oubliait",
        "Le puits de la solidarité",
        "Le serpent et le forgeron",
        "La lanterne du voyageur",
        "La rivière qui chantait",
        "Le cadeau inattendu",
        "Le jeune apprenti griot",
        "La tortue et le scorpion",
        "Le grand arbre et les enfants",
        "La dernière mangue",
        "Le chacal et le mouton",
        "Le village des menteurs",
        "Le panier de patience",
        "La femme qui parlait aux oiseaux",
        "Le secret du vieux pêcheur",
        "Le baobab généreux",
        "Le petit tambour cassé",
        "La savane après la pluie",
        "Le lion et la souris",
        "Le lièvre partageur",
        "La calebasse de grand-mère",
        "Le chemin des lucioles",
        "Le roi qui voulait tout savoir",
        "La danse du caméléon",
        "Le champ de l'orphelin",
        "Le marchand honnête",
        "La source cachée",
        "Le garçon et le grand fromager",
        "La hyène et la pintade",
        "Le collier de coquillages",
        "La sagesse de la tortue",
        "Le feu et la pluie",
        "Le village qui avait oublié de rire",
        "Le petit cheval du Sahel",
        "La flûte du berger",
        "Le masque mystérieux",
        "La récolte miraculeuse",
        "La promesse du baobab",
        "Le vieux et le jeune lion",
        "La fourmi courageuse",
        "La rivière et le rocher",
        "Le panier de mangues",
        "Le singe et la calebasse",
        "Le griot sans mémoire",
        "Le grand marché de la savane",
        "Le petit oiseau blessé",
        "Le secret du fromager",
        "La jarre fissurée",
        "Le chasseur et l'antilope",
        "La nuit des étoiles filantes",
        "Le mil du voisin",
        "La tortue et le grand vent",
        "Le roi qui apprit à écouter",
        "La chèvre et le champ de mil",
        "Le pont construit ensemble",
        "La dernière goutte d'eau",
        "Le baobab et le jeune pousse",
        "La parole qui répare",
        "Le cadeau du fleuve",
        "Le lièvre et le vieux sage",
        "La savane en fête",
        "L'enfant qui partageait la lumière"
    )

    fun size(): Int = titles.size

    fun request(raw: String): Request? {
        val s = normalize(raw)
        if (!Regex("""\b(raconte|racontes|conte|histoire|histoires|fable|legende)\b""").containsMatchIn(s)) return null
        if (!Regex("""\b(moi|nous|une|un|des|histoire|conte|fable|legende)\b""").containsMatchIn(s)) return null
        val language = if (Regex("""\b(bambara|bamanankan|en bambara)\b""").containsMatchIn(s)) BAMBARA else FRENCH
        val requested = titles.firstOrNull { normalize(it).split(" ").any { word -> word.length > 4 && s.contains(word) } }
        val title = requested ?: titles.random()
        val langName = if (language == BAMBARA) "bambara (bamanankan), en alphabet latin standard" else "français"
        val prompt = if (language == BAMBARA) {
            "Raconte un conte original complet en bambara (bamanankan), en alphabet latin standard, sur le thème « $title ». " +
            "N'écris pas en français, sauf les noms propres. Utilise un bambara naturel et grammatical, adapté à un conte oral d'Afrique de l'Ouest. " +
            "Fais une histoire vivante avec début, problème, péripéties, résolution et morale. " +
            "Mets une ponctuation claire : virgules, points, questions et exclamations. " +
            "Phrases courtes et faciles à prononcer. Ne donne ni traduction française ni commentaire."
        } else {
            "Raconte un conte original complet en français sur le thème « $title ». " +
            "Fais une histoire vivante avec début, problème, péripéties, résolution et morale. " +
            "Utilise un français naturel, chaleureux et oral. Phrases de longueur raisonnable. " +
            "Respecte soigneusement la ponctuation : pauses aux virgules, fin de phrase aux points, intonation des questions et exclamations. " +
            "Le conte doit être assez long pour être agréable à écouter, sans listes ni titres techniques. Termine par une morale."
        }
        return Request(title, language, prompt)
    }

    fun offline(request: Request): String {
        if (request.language == BAMBARA) {
            return "Je peux préparer un conte en bambara, mais je ne veux pas vous donner une traduction approximative. " +
                "Connectez Jarvis à Internet pour obtenir un conte en bambara. La lecture vocale bambara dépend aussi de la présence d'une voix bambara sur votre téléphone."
        }
        return "Le conte du jour : ${request.title}.\n\n" +
            "Dans un village paisible, près d'un grand baobab, vivait une personne qui croyait que la sagesse venait seulement de la force. " +
            "Un matin, un petit événement changea sa journée. Elle rencontra un voisin qui avait besoin d'aide. " +
            "Au début, elle hésita : avait-elle vraiment le temps de s'arrêter ? Puis elle se souvint qu'un geste généreux peut éclairer une vie. " +
            "Elle partagea ce qu'elle possédait, écouta l'autre avec patience et chercha une solution avec lui. " +
            "Le soir venu, le village entier avait appris de cette rencontre. La personne comprit que la vraie richesse ne se mesure pas à ce que l'on garde, mais à ce que l'on partage. " +
            "Et depuis ce jour, chacun se rappela cette leçon : la bonté grandit lorsqu'on la transmet."
    }

    private fun normalize(value: String): String =
        Normalizer.normalize(value.lowercase(), Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
            .replace("’", "'")
            .replace(Regex("[^a-z0-9 ]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
}
