package com.bassouda.jarvis

import java.text.Normalizer
import java.util.Locale
import kotlin.random.Random

/** Contes originaux embarqués : lecture hors ligne, en français et en bamanankan. */
object OfflineStoryLibrary {
    private data class Tale(
        val title: String,
        val keywords: List<String>,
        val french: String,
        val bambara: String,
        val moralFr: String,
        val moralBm: String
    )

    private enum class Language { FRENCH, BAMBARA, BOTH }

    private val tales = listOf(
        Tale(
            "Le baobab et la calebasse",
            listOf("baobab", "calebasse", "vieil arbre"),
            """
            Il y a longtemps, dans un village entouré de champs, vivait une jeune fille appelée Awa. Elle habitait avec sa grand-mère dans une petite maison. Chaque matin, Awa allait chercher de l'eau au puits. Un jour, elle trouva une vieille calebasse fendue près du chemin. Elle voulut la jeter, mais sa grand-mère lui demanda de la garder.

            « Une chose abîmée n'est pas toujours inutile », lui dit la vieille femme. Awa ne comprit pas. Elle posa la calebasse près du grand baobab qui se trouvait au milieu du village. Les jours passèrent. La pluie tomba, et l'eau entra dans la calebasse. Des graines apportées par le vent y tombèrent aussi. Bientôt, une jeune pousse apparut.

            Awa l'arrosa chaque matin. Pendant la saison sèche, elle protégea la petite plante du soleil avec des feuilles. Certains enfants se moquaient d'elle : « Pourquoi prends-tu soin d'une plante qui pousse dans une vieille calebasse ? » Awa continuait sans se fâcher. Sa grand-mère lui avait appris que les bonnes choses demandent du temps.

            Plusieurs mois plus tard, la pousse devint une plante solide. Un jardinier la remarqua et expliqua qu'elle donnerait de bons plants si on la transplantait dans la terre. Les habitants creusèrent ensemble un trou près du baobab et y installèrent la plante. Awa partagea les graines avec les familles. Chacun en planta une dans son champ ou dans sa cour.

            L'année suivante, le village possédait un petit jardin plein de légumes. Les familles s'aidaient pour arroser les plants et partager la récolte avec les personnes âgées. Awa conserva la vieille calebasse près de la porte. Elle ne la voyait plus comme un objet cassé, mais comme le début d'une belle aventure.

            Un soir, sa grand-mère lui dit : « Tu as compris ce que je voulais t'apprendre. La valeur d'une chose ne se voit pas toujours au premier regard. Avec de la patience et de l'attention, une petite occasion peut devenir un grand bien pour tout le monde. »
            """.trimIndent(),
            """
            A waati jan na, dugu dɔ la, denmuso dɔ tun bɛ yen. A tɔgɔ ko Awa. A ni a bamuso bɛ dugu kɔnɔ so fitini dɔ la. Sɔgɔma o sɔgɔma, Awa bɛ taa ji minɛ ji bɔn na. Don dɔ, a ye kalabasi fɛrɛlen dɔ ye sira la. A tun b'a fɛ ka a bila, nka a bamuso y'a fɔ ko: « A bila yan, a ka kɛ fɛn dɔ ye. »

            Awa ma kuma in faamu. A ye kalabasi bila yiri ba kɔrɔ, dugu cɛ la. Sanji nana, ji dɔ nana kalabasi kɔnɔ. Fini ni dugukolo den dɔw fana nana yen. Don caman kɔ, den fitini dɔ bɔra kalabasi kɔnɔ. Awa ye a ye, a dusu ka di kosɛbɛ.

            Awa bɛ den in ji di tile bɛɛ. Tile suman waati la, a bɛ yiri foli bila a kan walasa tile ka tɛgɛ a kan. Denmisɛn dɔw tun bɛ a yɛrɛ ko: « Mun na i bɛ baara kɛ ni fɛn fitini in ye? » Awa ma ɲɛnamaya. A bɛ a ka baara kɛ. A bamuso tun y'a kalan ko fɛn nafama caman bɛ se ka bɔ fɛn fitini la.

            Kalo caman kɔ, den in kɛra yiri fitini ye. Dugukolo baarakɛla dɔ ye a ye, a y'a fɔ ko a bɛ se ka yiri in bila dugukolo la. Dugu mɔgɔw lajɛra. U ye foro fitini dɔ dayɛlɛ yiri ba kɔrɔ, u y'a bila yen. Awa ye denw ni dugutigiw cɛ ka denw fara ɲɔgɔn kan. Mɔgɔ kelen kelen bɛɛ ye den dɔ ta ka a bila a ka foro la.

            San kura kɔ, dugu in kɛra foro fitini dɔ ye. Mɔgɔw bɛɛ bɛ ɲɔgɔn dɛmɛ ka ji di denw ma. U bɛ nafolo dɔw fara ɲɔgɔn kan, ka dɛmɛ kɛ ni mɔgɔ kɔrɔw ye. Awa ma kalabasi kɔrɔ in bila. A y'a sigi so da la, walasa a ka hakili to a la ko fɛn fitini fana bɛ se ka kɛ fɛn ba ye.

            Sufɛ, a bamuso y'a fɔ ko: « I ye n ka kuma faamu. Fɛn nafama tɛ jira a yɛrɛ la waati bɛɛ. Ni i ye sabali kɛ, ni i ye fɛn dɔ lajɛ ka ɲɛ, fɛn fitini bɛ se ka kɛ nafolo ye mɔgɔ caman ye. »
            """.trimIndent(),
            "Ne méprise pas les petites choses : la patience, le soin et le partage peuvent transformer une petite occasion en grand bien.",
            "Fɛn fitini tɛ fɛn nafaba ye waati bɛɛ. Sabali, hakili ni tilennenya bɛ se ka fɛn fitini kɛ nafolo ye."
        ),
        Tale(
            "Le lièvre, le puits et la vérité",
            listOf("lièvre", "lievre", "puits", "vérité", "verite"),
            """
            Dans un village où les animaux vivaient près des humains, un lièvre connu pour sa rapidité aimait gagner toutes les discussions. Il disait souvent : « Celui qui parle le plus vite a toujours raison. » Les autres animaux riaient, mais le lièvre ne voulait jamais écouter leurs conseils.

            Un jour, la saison sèche arriva. Le petit puits du village contenait encore un peu d'eau. Les animaux décidèrent de remplir une grande jarre pour que chacun puisse boire à son tour. Le lièvre fut chargé de surveiller la jarre pendant que les autres allaient chercher des feuilles et du bois.

            Quand ils revinrent, la jarre était presque vide. Le lièvre déclara aussitôt que la tortue avait bu toute l'eau. La tortue répondit calmement qu'elle n'avait pris qu'une petite gorgée et qu'elle avait vu le lièvre près de la jarre. Le lièvre se mit à parler très vite pour empêcher les autres de poser des questions.

            Le vieux hibou, qui observait la scène depuis une branche, demanda à chacun de raconter ce qu'il avait vu, sans interrompre les autres. Un petit oiseau expliqua qu'il avait aperçu une fissure au fond de la jarre. L'eau s'était écoulée lentement sur le sol pendant que tout le monde travaillait. Le lièvre n'avait donc pas vérifié la jarre et avait accusé la tortue sans preuve.

            Le lièvre baissa les oreilles. Il comprit que sa précipitation avait blessé une amie et créé une dispute inutile. Il demanda pardon à la tortue, puis aida les autres à réparer la jarre. Ensemble, ils placèrent un récipient solide sous la fuite et décidèrent de vérifier le puits chaque matin.

            Depuis ce jour, le lièvre continua à courir vite, mais il apprit à ralentir avant de juger. Il découvrit qu'écouter attentivement permet souvent de trouver la vérité plus rapidement que de parler sans arrêt.
            """.trimIndent(),
            """
            Dugu dɔ la, so ni nisɔn dɔw tun bɛ ɲɔgɔn fɛ. Soni dɔ tun bɛ yen. A ka teliya kosɛbɛ, nka a bɛ fɔ ko: « Mɔgɔ min bɛ kuma teli, o de bɛ tiɲɛ fɔ. » A tɛ mɔgɔ wɛrɛw lamɛn.

            Tile suman nana. Dugu ji bɔn kɔnɔ ji dɔ tun tɔ yen. Dugu mɔgɔw ni so wɛrɛw ye u jija ka ji lajɛ kalabasi ba kɔnɔ, walasa bɛɛ ka ji minɛ. U ye soni in bila kalabasi kɔrɔ ka a kɔlɔsi, ka taa yiri foli ni yiri saninw ɲini.

            U seginna, u ye kalabasi ye, ji tun banna dɔɔnin. Soni y'a fɔ joona ko: « Kɔnɔni de ye ji bɛɛ min! » Kɔnɔni y'a jaabi ni hakili ye: « N ye ji dɔɔnin dɔ min. N ye i fana ye kalabasi kɔrɔ. » Soni tun bɛ kuma teli, a ma sɔn mɔgɔ wɛrɛw ka kuma.

            Kɔnɔkɛba dɔ tun bɛ yiri kan. A y'a fɔ ko: « An ka bɛɛ lamɛn. Mɔgɔ si kana mɔgɔ wɛrɛ kɔrɔ kuma. » Kɔnɔ fitini dɔ y'a fɔ ko a ye kalabasi jukɔrɔ fɛrɛ ye. Ji tun bɛ bɔ yen dɔɔnin dɔɔnin. O la, ji banna ka bɔ kalabasi kɔnɔ. Soni ma ji ta bɛɛ, a ma kalabasi lajɛ, a ye kɔnɔni jalaki ni hakiri tɛ.

            Soni ye a yɛrɛ majigin. A y'a faamu ko a ka kuma teliya ye kɛlɛ ni ɲɔgɔn juguya dafa. A y'a fɔ kɔnɔni ye ko: « Hakɛto, n ma i lamɛn. » O kɔ, a ye ɲɔgɔn dɛmɛ ka kalabasi ɲɛsin. U ye kalabasi kura dɔ ta, ka ji lajɛ sɔgɔma o sɔgɔma.

            O don kɔ, soni tun bɛ teliya kɛ ka taa, nka ni a bɛ mɔgɔ jalaki, a bɛ a fɔlɔ lamɛn. A ye kalan dɔ sɔrɔ: mɔgɔ lamɛn ni tiɲɛ ɲini ka ɲɛ kosɛbɛ ni kuma teliya ye.
            """.trimIndent(),
            "Avant d'accuser quelqu'un, écoute les explications et vérifie les faits. La vérité demande de l'attention.",
            "Ni i b'a fɛ ka mɔgɔ jalaki, a lamɛn fɔlɔ. Tiɲɛ ɲini ka ɲɛ ni hakili ni sabali ye."
        ),
        Tale(
            "La petite lampe du village",
            listOf("lampe", "lumière", "lumiere", "école", "ecole"),
            """
            Dans un village au bord du fleuve, vivait un garçon appelé Moussa. Il aimait poser des questions sur les étoiles, les plantes et les machines. Son grand-père était forgeron et sa mère cultivait un jardin. Moussa voulait apprendre beaucoup de choses, mais l'école était loin et, le soir, la maison devenait sombre.

            Un jour, son grand-père lui donna une petite lampe à huile. « Elle n'éclaire pas toute la route, dit-il, mais elle peut éclairer le prochain pas. » Moussa utilisa la lampe pour relire ses leçons. Il fabriqua ensuite un petit support afin qu'elle reste stable et demanda à sa sœur de l'aider à protéger la flamme du vent.

            Un soir, une forte pluie tomba et le chemin qui menait à la maison d'une vieille voisine fut bloqué par des branches. Les habitants ne savaient pas comment lui apporter ses médicaments. Moussa prit sa lampe, appela deux amis et ils avancèrent prudemment jusqu'à la maison. La petite lumière leur permit de voir les pierres et les branches sur le chemin.

            Le lendemain, Moussa raconta l'aventure à son maître. Celui-ci lui expliqua que la connaissance ressemblait à une lampe : elle aide d'abord celui qui apprend, puis elle peut guider les autres lorsqu'on la partage. Le maître proposa aux enfants de créer un petit cercle d'étude. Chaque élève devait expliquer une chose qu'il avait comprise et poser une question sur ce qu'il ne comprenait pas encore.

            Peu à peu, les enfants s'entraidèrent. L'un savait lire une carte, une autre connaissait les plantes du jardin, un troisième savait réparer les outils. Ils réunirent leurs idées pour construire une lampe plus stable et organiser des séances de lecture pour les plus jeunes. Les adultes du village leur donnèrent du matériel et un endroit pour travailler.

            Moussa comprit alors que sa petite lampe n'était pas seulement un objet qui chassait l'obscurité. Elle était devenue le symbole d'une idée : apprendre avec sérieux, partager ce que l'on sait et unir les talents permet à toute une communauté d'avancer.
            """.trimIndent(),
            """
            Baa kɔrɔ dɔ la, dugu dɔ tun bɛ ji ba da la. Denmisɛn dɔ tun bɛ yen, a tɔgɔ ko Moussa. A bɛ ɲininkali kɛ tilew, forow, ni masinw kan. A fa kɔrɔ tun bɛ numan kɛ, a bamuso fana tun bɛ foroko kɛ. Moussa tun b'a fɛ ka kalan kosɛbɛ, nka kalan so tun ka jan, su fɛ fana so kɔnɔ tun bɛ dimi.

            Don dɔ, a fa kɔrɔ y'a di fitiri fitini dɔ ma. A y'a fɔ ko: « Fitiri in tɛ se ka sira bɛɛ ye, nka a bɛ se ka i ka taa fɔlɔ ye. » Moussa ye fitiri in ta ka a kalanw lajɛ. A ye a yɛrɛ ka fitiri sigilan dɔ dabɔ, walasa fitiri kana bin. A ka musokɔrɔ dɛmɛra a ma ka fitiri datugu ni fɔɲɔ ye.

            Su dɔ, sanji ba nana. Sira min bɛ taa musokɔrɔ dɔ ka so la, yiri saninw y'a datugu. Dugu mɔgɔw ma dɔn cogo min na u bɛ se ka fura ta ka taa a ma. Moussa ye a ka fitiri ta, a ye a teri fila wele, u ye taa sira kan ni hakili ye. Fitiri fitini in ye u dɛmɛ ka kabakuruw ni yiri saninw ye sira la.

            Sɔgɔma, Moussa ye o ko fɔ a karamɔgɔ ye. Karamɔgɔ y'a fɔ ko kalan bɛ i n'a fɔ fitiri: a bɛ kalan kɛla dɛmɛ fɔlɔ, nka ni a ye a kalan di mɔgɔ wɛrɛw ma, a bɛ u fana sira jira. Karamɔgɔ ye denw lajɛ ka kalan kɛlɛ dɔ daminɛ. Den kelen bɛ kalan dɔ fɔ, den wɛrɛ bɛ ɲininkali kɛ.

            Waati dɔ kɔ, denw bɛɛ bɛ ɲɔgɔn dɛmɛ. Kelen bɛ sɛbɛn kalan, kelen bɛ foroko dɔn, kelen bɛ baarakɛminɛn ɲɛsin. U ye u ka hakiliw lajɛ ka fitiri sigilan kura dɔ dabɔ. U fana ye kalan waati dɔw labɛn den fitiniw ye. Dugu mɔgɔ kɔrɔw ye minɛn dɔw di u ma, ka yɔrɔ dɔ di u ma ka kalan kɛ.

            Moussa y'a faamu ko a ka fitiri fitini tɛ dimi bɔli dɔrɔn ye. A kɛra hakili dɔ taamasiyɛn ye: kalan kɛ ni ɲɛtaa ye, i ka dɔnniya di mɔgɔ wɛrɛw ma, ani ka ɲɔgɔn dɛmɛ. O cogo la, dugu bɛɛ bɛ se ka ɲɛtaa.
            """.trimIndent(),
            "La connaissance devient plus utile quand on la partage. Chacun possède un talent qui peut aider toute la communauté.",
            "Dɔnniya ka di kosɛbɛ ni an ye a di ɲɔgɔn ma. Mɔgɔ kelen kelen bɛ se ka dɛmɛ kɛ dugu bɛɛ ye."
        )
    )

    /** Retourne une réponse uniquement si la demande concerne un conte. */
    fun respond(raw: String): String? {
        val q = normalize(raw)
        if (listOf("liste des contes", "quels contes", "montre les contes", "affiche les contes")
                .any { q.contains(it) }) {
            return "Voici les contes disponibles hors ligne :\\n" +
                tales.mapIndexed { i, tale -> "\${i + 1}. \${tale.title}" }.joinToString("\\n") +
                "\\n\\nDites par exemple : « Raconte le conte du baobab en bamanankan » ou « Raconte le deuxième conte en français »."
        }

        val asksStory = listOf("conte", "histoire").any { q.contains(it) } &&
            listOf("raconte", "raconter", "lis", "lire", "donne", "propose", "histoire", "conte", "numero")
                .any { q.contains(it) }
        if (!asksStory) return null

        val language = when {
            q.contains("bamanankan") || q.contains("bambara") -> Language.BAMBARA
            q.contains("francais") -> Language.FRENCH
            else -> Language.BOTH
        }
        val number = Regex("""\\b(?:conte\\s*)?(?:numero\\s*)?(1|2|3|premier|premiere|deuxieme|second|troisieme)\\b""")
            .find(q)?.groupValues?.get(1)
        val index = when (number) {
            "1", "premier", "premiere" -> 0
            "2", "deuxieme", "second" -> 1
            "3", "troisieme" -> 2
            else -> -1
        }
        val selected = if (index >= 0) tales[index] else {
            tales.firstOrNull { tale -> tale.keywords.any { normalize(it) in q } }
                ?: tales[Random.nextInt(tales.size)]
        }
        return render(selected, language)
    }

    private fun render(tale: Tale, language: Language): String = buildString {
        append("CONTE : ").append(tale.title).append("\\n\\n")
        when (language) {
            Language.FRENCH -> {
                append("FRANÇAIS\\n").append(tale.french)
                append("\\n\\nMorale : ").append(tale.moralFr)
            }
            Language.BAMBARA -> {
                append("BAMANANKAN\\n").append(tale.bambara)
                append("\\n\\nKalan / Morale : ").append(tale.moralBm)
            }
            Language.BOTH -> {
                append("FRANÇAIS\\n").append(tale.french)
                append("\\n\\nMorale : ").append(tale.moralFr)
                append("\\n\\n--------------------\\n\\n")
                append("BAMANANKAN\\n").append(tale.bambara)
                append("\\n\\nKalan / Morale : ").append(tale.moralBm)
            }
        }
    }

    private fun normalize(value: String): String =
        Normalizer.normalize(value.lowercase(Locale.ROOT), Normalizer.Form.NFD)
            .replace(Regex("\\\\p{Mn}+"), "")
            .replace('ɛ', 'e')
            .replace('ɔ', 'o')
            .replace(Regex("[^a-z0-9\\\\s]"), " ")
            .replace(Regex("\\\\s+"), " ")
            .trim()
}
