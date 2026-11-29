package com.bassouda.jarvis

import java.text.Normalizer
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Moteur de physique hors ligne.
 * Les formules sont résolues dans les deux sens lorsque les données suffisent.
 * Les valeurs sont converties en unités SI avant le calcul.
 */
object PhysicsEngine {
    private data class Q(val value: Double, val unit: String)

    private const val G = 6.67430e-11       // constante gravitationnelle (SI)
    private const val K = 8.9875517923e9    // constante de Coulomb (SI)
    private const val C = 299792458.0       // vitesse de la lumière (m/s)
    private const val G0 = 9.80665          // pesanteur normale (m/s²)

    private fun norm(raw: String): String = Normalizer.normalize(raw.lowercase(), Normalizer.Form.NFD)
        .replace(Regex("\\p{Mn}+"), "")
        .replace(',', '.')
        .replace("²", "2").replace("³", "3")
        .replace("×", "*").replace("÷", "/").replace("−", "-")
        .replace("kilogrammes", "kg").replace("kilogramme", "kg")
        .replace("grammes", "g").replace("gramme", "g")
        .replace("secondes", "s").replace("seconde", "s")
        .replace("minutes", "min").replace("minute", "min")
        .replace("heures", "h").replace("heure", "h")
        .replace("joules", "j").replace("joule", "j")
        .replace("watts", "w").replace("watt", "w")
        .replace("volts", "v").replace("volt", "v")
        .replace("ampères", "a").replace("amperes", "a").replace("ampere", "a")
        .replace("ohms", "ohm")
        .replace("teslas", "t").replace("tesla", "t")

    private fun read(s: String, names: String, units: String = "(?:kg|g|m/s2|m/s|km/h|m|cm|mm|s|min|h|m3|cm3|l|n|j|w|v|a|ohm|pa|hz|c|t)?"): Q? {
        val re = Regex("(?:^|\\b)(?:$names)\\b\\s*(?:est|vaut|de|=|:)?\\s*(-?\\d+(?:\\.\\d+)?(?:e[+-]?\\d+)?)\\s*($units)", RegexOption.IGNORE_CASE)
        val m = re.find(s) ?: return null
        val v = m.groupValues[1].toDoubleOrNull() ?: return null
        return if (v.isFinite()) Q(v, m.groupValues[2]) else null
    }

    private fun value(s: String, names: String): Double? = read(s, names)?.value
    private fun meters(q: Q?): Double? = q?.let { when (it.unit) {
        "cm" -> it.value / 100.0
        "mm" -> it.value / 1000.0
        "km" -> it.value * 1000.0
        else -> it.value
    } }
    private fun seconds(q: Q?): Double? = q?.let { when (it.unit) {
        "min" -> it.value * 60.0
        "h" -> it.value * 3600.0
        else -> it.value
    } }
    private fun kilograms(q: Q?): Double? = q?.let { when (it.unit) {
        "g" -> it.value / 1000.0
        else -> it.value
    } }
    private fun speed(q: Q?): Double? = q?.let { if (it.unit == "km/h") it.value / 3.6 else it.value }

    private fun answer(name: String, formula: String, calc: String, result: Double, unit: String): String {
        if (!result.isFinite()) return "Calcul impossible : le résultat n'est pas défini avec ces valeurs."
        // Le moteur mathématique refait indépendamment l'opération numérique.
        val expression = calc.substringAfter("=", "").replace("|", "").trim()
        val checked = MathEngine.evaluateExpression(expression)
        if (checked != null) {
            val tolerance = 1.0e-9 * maxOf(1.0, abs(result), abs(checked))
            if (abs(checked - result) > tolerance) {
                return "Vérification refusée : les deux moteurs donnent des résultats différents. Je préfère ne pas annoncer de valeur incertaine."
            }
            return "$name\\nFormule : $formula\\nApplication : $calc\\nContrôle mathématique : confirmé\\nRésultat : ${MathEngine.fmt(checked)} $unit"
        }
        return "$name\\nFormule : $formula\\nApplication : $calc\\nContrôle mathématique : indisponible pour cette écriture\\nRésultat : ${MathEngine.fmt(result)} $unit"
    }

    private fun has(s: String, words: String) = Regex("\\b(?:$words)\\b").containsMatchIn(s)

    fun solve(raw: String): String? {
        val s = norm(raw)
        if (!has(s, "physique|force|poids|masse|acceleration|vitesse|distance|deplacement|temps|duree|hauteur|energie|travail|puissance|pression|densite|volume|tension|intensite|resistance|frequence|periode|gravite|gravitation|champ|newton|einstein|relativite|charge|coulomb|electrique|lumiere|inertie|action reaction|quantite de mouvement")) return null

        val m1 = kilograms(read(s, "masse 1|masse1|m1"))
        val m2 = kilograms(read(s, "masse 2|masse2|m2"))
        val m = if (m1 != null || m2 != null) kilograms(read(s, "masse totale|masse du corps")) else kilograms(read(s, "masse|m"))
        val a = value(s, "acceleration|acceler|a")
        val f = value(s, "force|resultante|f")
        val gField = value(s, "champ gravitationnel|intensite de pesanteur|g")
        val gLocal = value(s, "gravite|pesanteur").let { it ?: G0 }
        val v0 = speed(read(s, "vitesse initiale|vitesse de depart|v0"))
        val vf = speed(read(s, "vitesse finale|vitesse d arrivee|vf"))
        val v = speed(read(s, "vitesse|rapidite|v"))
        val d = meters(read(s, "distance|deplacement|longueur|rayon|r"))
        val t = seconds(read(s, "temps|duree|t"))
        val h = meters(read(s, "hauteur|altitude|h"))
        val area = value(s, "surface|aire|s")
        val volQ = read(s, "volume|v")
        val vol = volQ?.let { when (it.unit) { "l" -> it.value / 1000.0; "cm3" -> it.value / 1e6; else -> it.value } }
        val eEnergy = value(s, "energie|travail|e")
        val power = value(s, "puissance|p")
        val u = value(s, "tension|u")
        val i = value(s, "intensite|courant|i")
        val rOhm = value(s, "resistance|r")
        val period = seconds(read(s, "periode|t"))
        val freq = value(s, "frequence|f")
        val q = value(s, "charge|q")
        val q1 = value(s, "charge 1|charge1|q1")
        val q2 = value(s, "charge 2|charge2|q2")
        val electricField = value(s, "champ electrique|intensite du champ electrique|e")
        val radius = meters(read(s, "distance entre les corps|distance entre les masses|distance entre les charges|distance|rayon|separation|r"))
        val massTarget = has(s, "masse")
        val accelerationTarget = has(s, "acceleration")
        val forceTarget = has(s, "force|resultante")
        val weightTarget = has(s, "poids")
        val fieldTarget = has(s, "champ gravitationnel|intensite de pesanteur|gravite|pesanteur")
        val energyTarget = has(s, "energie|energie relativiste")
        val chargeTarget = has(s, "charge")
        val electricForceTarget = has(s, "force electrique|force de coulomb")
        val electricFieldTarget = has(s, "champ electrique")

        // 1re loi de Newton : principe d'inertie (explication, pas une valeur à calculer).
        if (has(s, "premiere loi de newton|1ere loi de newton|principe d inertie"))
            return "Première loi de Newton — principe d'inertie : dans un référentiel galiléen, si la résultante des forces est nulle (ΣF = 0), un corps reste au repos ou conserve un mouvement rectiligne uniforme."

        // 3e loi de Newton : action-réaction.
        if (has(s, "troisieme loi de newton|3e loi de newton|action reaction")) {
            if (f != null) return "Troisième loi de Newton — action-réaction : la force opposée a la même intensité, mais le sens contraire. Si F(A→B) = $f N, alors F(B→A) = ${-f} N."
            return "Troisième loi de Newton — action-réaction : si A exerce une force sur B, alors B exerce simultanément sur A une force de même direction et intensité, mais de sens opposé : F(A→B) = −F(B→A)."
        }

        // Deuxième loi de Newton : F = m a, avec inversion des trois inconnues.
        if (m != null && a != null && f == null && forceTarget)
            return answer("Résultante des forces", "ΣF = m × a", "ΣF = $m × $a", m * a, "N")
        if (m != null && f != null && a == null && accelerationTarget && m != 0.0)
            return answer("Accélération", "a = ΣF / m", "a = $f / $m", f / m, "m/s²")
        if (f != null && a != null && m == null && massTarget && a != 0.0)
            return answer("Masse", "m = ΣF / a", "m = $f / $a", f / a, "kg")

        // Poids et champ de pesanteur : P = m g ; g = P/m ; m = P/g.
        val pWeight = value(s, "poids|p")
        if (m != null && weightTarget && !fieldTarget)
            return answer("Poids", "P = m × g", "P = $m × $gLocal", m * gLocal, "N")
        if (pWeight != null && m != null && fieldTarget && m != 0.0)
            return answer("Champ de pesanteur", "g = P / m", "g = $pWeight / $m", pWeight / m, "N/kg")
        if (pWeight != null && gField != null && massTarget && gField != 0.0)
            return answer("Masse", "m = P / g", "m = $pWeight / $gField", pWeight / gField, "kg")

        // Gravitation universelle : F = G m1 m2 / r². Inversion de chaque inconnue.
        if (m1 != null && m2 != null && radius != null && radius > 0 && forceTarget)
            return answer("Force gravitationnelle", "F = G × m₁ × m₂ / r²", "F = $G × $m1 × $m2 / $radius²", G * m1 * m2 / (radius * radius), "N")
        if (f != null && m2 != null && radius != null && radius > 0 && massTarget && m1 == null)
            return answer("Première masse", "m₁ = F × r² / (G × m₂)", "m₁ = $f × $radius² / ($G × $m2)", f * radius * radius / (G * m2), "kg")
        if (f != null && m1 != null && radius != null && radius > 0 && massTarget && m2 == null)
            return answer("Deuxième masse", "m₂ = F × r² / (G × m₁)", "m₂ = $f × $radius² / ($G × $m1)", f * radius * radius / (G * m1), "kg")
        if (f != null && m1 != null && m2 != null && !massTarget && radius == null && has(s, "distance|rayon|separation"))
            return answer("Distance entre les masses", "r = √(G × m₁ × m₂ / F)", "r = √($G × $m1 × $m2 / $f)", sqrt(G * m1 * m2 / f), "m")
        val centralMass = m1 ?: m
        if (centralMass != null && radius != null && radius > 0 && fieldTarget && gField == null)
            return answer("Champ gravitationnel", "g = G × M / r²", "g = $G × $centralMass / $radius²", G * centralMass / (radius * radius), "N/kg")
        if (gField != null && radius != null && radius > 0 && massTarget && centralMass == null)
            return answer("Masse créant le champ gravitationnel", "M = g × r² / G", "M = $gField × $radius² / $G", gField * radius * radius / G, "kg")
        if (centralMass != null && gField != null && gField > 0 && radius == null && has(s, "distance|rayon"))
            return answer("Distance au centre de l'astre", "r = √(G × M / g)", "r = √($G × $centralMass / $gField)", sqrt(G * centralMass / gField), "m")
        if (f != null && m1 != null && m2 != null && radius == null && has(s, "distance|rayon") && f > 0)
            return answer("Distance entre les deux masses", "r = √(G × m₁ × m₂ / F)", "r = √($G × $m1 × $m2 / $f)", sqrt(G * m1 * m2 / f), "m")

        // Cinématique : vitesse, distance, durée et accélération constante.
        if (d != null && t != null && t > 0 && v == null && has(s, "vitesse"))
            return answer("Vitesse moyenne", "v = d / t", "v = $d / $t", d / t, "m/s")
        if (v != null && t != null && d == null && has(s, "distance|deplacement"))
            return answer("Distance parcourue", "d = v × t", "d = $v × $t", v * t, "m")
        if (d != null && v != null && t == null && has(s, "temps|duree") && v != 0.0)
            return answer("Durée", "t = d / v", "t = $d / $v", d / v, "s")
        if (v0 != null && vf != null && t != null && t > 0 && accelerationTarget)
            return answer("Accélération moyenne", "a = (v − v₀) / t", "a = ($vf − $v0) / $t", (vf - v0) / t, "m/s²")
        if (v0 != null && a != null && t != null && has(s, "vitesse finale") )
            return answer("Vitesse finale", "v = v₀ + a t", "v = $v0 + $a × $t", v0 + a * t, "m/s")
        if (vf != null && a != null && t != null && has(s, "vitesse initiale"))
            return answer("Vitesse initiale", "v₀ = v − a t", "v₀ = $vf − $a × $t", vf - a * t, "m/s")
        if (v0 != null && a != null && t != null && has(s, "distance|deplacement"))
            return answer("Déplacement", "d = v₀t + ½at²", "d = $v0 × $t + 0,5 × $a × $t²", v0 * t + 0.5 * a * t * t, "m")
        if (v0 != null && vf != null && a != null && a != 0.0 && has(s, "temps|duree"))
            return answer("Durée", "t = (v − v₀) / a", "t = ($vf − $v0) / $a", (vf - v0) / a, "s")

        // Énergie cinétique Ec = 1/2 m v² : inversion en m et v.
        if (m != null && v != null && energyTarget)
            return answer("Énergie cinétique", "Ec = ½ m v²", "Ec = 0,5 × $m × $v²", 0.5 * m * v * v, "J")
        if (eEnergy != null && v != null && massTarget && v != 0.0)
            return answer("Masse (énergie cinétique)", "m = 2Ec / v²", "m = 2 × $eEnergy / $v²", 2 * eEnergy / (v * v), "kg")
        if (eEnergy != null && m != null && has(s, "vitesse") && m > 0)
            return answer("Vitesse (énergie cinétique)", "v = √(2Ec / m)", "v = √(2 × $eEnergy / $m)", sqrt(2 * eEnergy / m), "m/s")

        // Énergie potentielle gravitationnelle Ep = m g h : inversion de m, g et h.
        if (m != null && h != null && energyTarget)
            return answer("Énergie potentielle", "Ep = m × g × h", "Ep = $m × $gLocal × $h", m * gLocal * h, "J")
        if (eEnergy != null && m != null && h != null && fieldTarget && m * h != 0.0)
            return answer("Champ de pesanteur", "g = Ep / (m × h)", "g = $eEnergy / ($m × $h)", eEnergy / (m * h), "N/kg")
        if (eEnergy != null && m != null && h != null && massTarget && gLocal * h != 0.0)
            return answer("Masse (énergie potentielle)", "m = Ep / (g × h)", "m = $eEnergy / ($gLocal × $h)", eEnergy / (gLocal * h), "kg")
        if (eEnergy != null && m != null && has(s, "hauteur|altitude") && m * gLocal != 0.0)
            return answer("Hauteur", "h = Ep / (m × g)", "h = $eEnergy / ($m × $gLocal)", eEnergy / (m * gLocal), "m")

        // Einstein : équivalence masse-énergie E = m c².
        if (has(s, "einstein|relativite|energie relativiste")) {
            if (m != null && energyTarget)
                return answer("Équivalence masse-énergie", "E = m × c²", "E = $m × $C²", m * C * C, "J")
            if (eEnergy != null && massTarget)
                return answer("Masse équivalente", "m = E / c²", "m = $eEnergy / $C²", eEnergy / (C * C), "kg")
        }

        // Loi de Coulomb : F = k |q1 q2| / r².
        if (q1 != null && q2 != null && radius != null && radius > 0 && electricForceTarget)
            return answer("Force électrique (Coulomb)", "F = k |q₁q₂| / r²", "F = $K × |$q1 × $q2| / $radius²", K * abs(q1 * q2) / (radius * radius), "N")
        if (f != null && q2 != null && radius != null && radius > 0 && chargeTarget && q1 == null)
            return answer("Première charge (valeur absolue)", "|q₁| = F r² / (k |q₂|)", "|q₁| = $f × $radius² / ($K × |$q2|)", f * radius * radius / (K * abs(q2)), "C")
        if (f != null && q1 != null && radius != null && radius > 0 && chargeTarget && q2 == null)
            return answer("Deuxième charge (valeur absolue)", "|q₂| = F r² / (k |q₁|)", "|q₂| = $f × $radius² / ($K × |$q1|)", f * radius * radius / (K * abs(q1)), "C")
        if (f != null && q1 != null && q2 != null && radius == null && has(s, "distance|separation") && f > 0)
            return answer("Distance entre les charges", "r = √(k |q₁q₂| / F)", "r = √($K × |$q1 × $q2| / $f)", sqrt(K * abs(q1 * q2) / f), "m")
        if (q != null && radius != null && radius > 0 && electricFieldTarget)
            return answer("Champ électrique d'une charge ponctuelle", "E = k |q| / r²", "E = $K × |$q| / $radius²", K * abs(q) / (radius * radius), "N/C")
        if (electricField != null && radius != null && radius > 0 && chargeTarget && q == null)
            return answer("Charge source (valeur absolue)", "|q| = E r² / k", "|q| = $electricField × $radius² / $K", electricField * radius * radius / K, "C")
        if (electricField != null && q != null && electricField > 0 && radius == null && has(s, "distance|rayon"))
            return answer("Distance à la charge source", "r = √(k |q| / E)", "r = √($K × |$q| / $electricField)", sqrt(K * abs(q) / electricField), "m")
        if (q != null && electricField != null && electricForceTarget)
            return answer("Force électrique", "F = q × E", "F = $q × $electricField", q * electricField, "N")
        if (f != null && q != null && q != 0.0 && electricFieldTarget)
            return answer("Champ électrique", "E = F / q", "E = $f / $q", f / q, "N/C")
        if (f != null && electricField != null && electricField != 0.0 && chargeTarget)
            return answer("Charge électrique", "q = F / E", "q = $f / $electricField", f / electricField, "C")

        // Loi de Hooke : force de rappel du ressort F = k x (valeur absolue).
        val springK = value(s, "raideur|constante de raideur|k")
        val extension = meters(read(s, "allongement|deformation|x"))
        if (springK != null && extension != null && has(s, "force|force elastique"))
            return answer("Force élastique (Hooke)", "F = k × x", "F = $springK × $extension", springK * extension, "N")
        if (f != null && extension != null && extension != 0.0 && has(s, "raideur|constante de raideur"))
            return answer("Raideur du ressort", "k = F / x", "k = $f / $extension", f / extension, "N/m")
        if (f != null && springK != null && springK != 0.0 && has(s, "allongement|deformation"))
            return answer("Allongement du ressort", "x = F / k", "x = $f / $springK", f / springK, "m")

        // Poussée d'Archimède : Fa = ρfluide × g × V immergé.
        val fluidDensity = value(s, "masse volumique du fluide|masse volumique du liquide|densite du fluide|rho")
        if (fluidDensity != null && vol != null && has(s, "poussee d archimede|archimede"))
            return answer("Poussée d'Archimède", "Fa = ρ × g × V", "Fa = $fluidDensity × $gLocal × $vol", fluidDensity * gLocal * vol, "N")
        if (f != null && vol != null && vol > 0 && has(s, "masse volumique du fluide|densite du fluide"))
            return answer("Masse volumique du fluide", "ρ = Fa / (g × V)", "ρ = $f / ($gLocal × $vol)", f / (gLocal * vol), "kg/m³")
        if (f != null && fluidDensity != null && fluidDensity > 0 && has(s, "volume immerge|volume"))
            return answer("Volume immergé", "V = Fa / (ρ × g)", "V = $f / ($fluidDensity × $gLocal)", f / (fluidDensity * gLocal), "m³")

        // Puissance électrique : P = U I.
        if (u != null && i != null && has(s, "puissance"))
            return answer("Puissance électrique", "P = U × I", "P = $u × $i", u * i, "W")
        if (power != null && u != null && u != 0.0 && has(s, "intensite|courant"))
            return answer("Intensité électrique", "I = P / U", "I = $power / $u", power / u, "A")
        if (power != null && i != null && i != 0.0 && has(s, "tension"))
            return answer("Tension électrique", "U = P / I", "U = $power / $i", power / i, "V")

        // Chaleur sensible : Q = m c ΔT.
        val heatCapacity = value(s, "capacite thermique massique|chaleur massique|c thermique")
        val deltaTemp = value(s, "variation de temperature|difference de temperature|delta t")
        val heat = value(s, "chaleur|energie thermique")
        if (mass != null && heatCapacity != null && deltaTemp != null && has(s, "chaleur|energie thermique"))
            return answer("Chaleur reçue ou cédée", "Q = m × c × ΔT", "Q = $mass × $heatCapacity × $deltaTemp", mass * heatCapacity * deltaTemp, "J")
        if (heat != null && mass != null && deltaTemp != null && mass * deltaTemp != 0.0 && has(s, "capacite thermique massique|chaleur massique"))
            return answer("Capacité thermique massique", "c = Q / (m × ΔT)", "c = $heat / ($mass × $deltaTemp)", heat / (mass * deltaTemp), "J/(kg·K)")

        // Loi d'Ohm, puissance électrique et pression.
        if (u != null && i != null && has(s, "resistance") && i != 0.0)
            return answer("Résistance électrique", "R = U / I", "R = $u / $i", u / i, "Ω")
        if (rOhm != null && i != null && has(s, "tension") )
            return answer("Tension électrique", "U = R × I", "U = $rOhm × $i", rOhm * i, "V")
        if (u != null && rOhm != null && rOhm != 0.0 && has(s, "intensite|courant"))
            return answer("Intensité électrique", "I = U / R", "I = $u / $rOhm", u / rOhm, "A")
        if (f != null && area != null && area > 0 && has(s, "pression"))
            return answer("Pression", "p = F / S", "p = $f / $area", f / area, "Pa")
        if (mass != null && vol != null && vol > 0 && has(s, "masse volumique|densite"))
            return answer("Masse volumique", "ρ = m / V", "ρ = $mass / $vol", mass / vol, "kg/m³")
        if (eEnergy != null && t != null && t > 0 && has(s, "puissance"))
            return answer("Puissance", "P = E / t", "P = $eEnergy / $t", eEnergy / t, "W")
        if (power != null && t != null && has(s, "energie|travail"))
            return answer("Énergie", "E = P × t", "E = $power × $t", power * t, "J")
        if (freq == null && period != null && period > 0 && has(s, "frequence"))
            return answer("Fréquence", "f = 1 / T", "f = 1 / $period", 1.0 / period, "Hz")
        if (period == null && freq != null && freq > 0 && has(s, "periode"))
            return answer("Période", "T = 1 / f", "T = 1 / $freq", 1.0 / freq, "s")

        return "J'ai reconnu une question de physique, mais je ne peux pas encore déterminer l'inconnue avec certitude. Vérifiez les noms des grandeurs et leurs unités, puis indiquez la grandeur à calculer."
    }
}
