package com.bassouda.jarvis

import java.text.Normalizer

/** Moteur de calculs de physique hors ligne, avec formules et unités SI. */
object PhysicsEngine {
    private data class Q(val value: Double, val unit: String)

    private fun norm(raw: String): String = Normalizer.normalize(raw.lowercase(), Normalizer.Form.NFD)
        .replace(Regex("\\p{Mn}+"), "").replace(',', '.')
        .replace("²", "2").replace("³", "3").replace("×", "*").replace("÷", "/").replace("−", "-")
        .replace("kilogrammes", "kg").replace("kilogramme", "kg")
        .replace("secondes", "s").replace("seconde", "s")
        .replace("newtons", "n").replace("newton", "n")
        .replace("joules", "j").replace("joule", "j")
        .replace("watts", "w").replace("watt", "w")
        .replace("volts", "v").replace("volt", "v")
        .replace("ampères", "a").replace("amperes", "a").replace("ampere", "a")
        .replace("ohms", "ohm")

    private fun read(s: String, names: String): Q? {
        val re = Regex("(?:$names)\\s*(?:est|vaut|de|=|:)?\\s*(-?\\d+(?:\\.\\d+)?)\\s*(kg|g|m/s2|m/s|km/h|m|cm|mm|s|min|h|m3|cm3|l|n|j|w|v|a|ohm|pa|hz)?")
        val m = re.find(s) ?: return null
        val v = m.groupValues[1].toDoubleOrNull() ?: return null
        return if (v.isFinite()) Q(v, m.groupValues[2]) else null
    }
    private fun meters(q: Q?): Double? = q?.let { when(it.unit) { "cm" -> it.value/100; "mm" -> it.value/1000; else -> it.value } }
    private fun seconds(q: Q?): Double? = q?.let { when(it.unit) { "min" -> it.value*60; "h" -> it.value*3600; else -> it.value } }
    private fun answer(name: String, formula: String, calc: String, value: Double, unit: String): String {
        if (!value.isFinite()) return "Calcul impossible : le résultat n'est pas défini."
        return name + "\nFormule : " + formula + "\nApplication : " + calc + "\nRésultat : " + MathEngine.fmt(value) + " " + unit
    }

    fun solve(raw: String): String? {
        val s = norm(raw)
        if (!Regex("\\b(physique|force|poids|masse|acceleration|vitesse|distance|deplacement|temps|duree|hauteur|energie|travail|puissance|pression|densite|masse volumique|volume|tension|intensite|resistance|frequence|periode)\\b").containsMatchIn(s)) return null

        val massQ = read(s, "masse")
        val mass = massQ?.let { if (it.unit == "g") it.value/1000 else it.value }
        val acc = read(s, "acceleration")?.value
        val initialSpeed = read(s, "vitesse initiale|vitesse de depart")?.value
        val finalSpeed = read(s, "vitesse finale|vitesse a l'arrivee")?.value
        val force = read(s, "force|resultante")?.value
        val speedQ = read(s, "vitesse|rapidite")
        val speed = speedQ?.let { if (it.unit == "km/h") it.value/3.6 else it.value }
        val distance = meters(read(s, "distance|deplacement|longueur"))
        val height = meters(read(s, "hauteur|altitude"))
        val duration = seconds(read(s, "temps|duree"))
        val gravity = read(s, "gravite|pesanteur")?.value ?: 9.81
        val area = read(s, "surface|aire")?.value
        val volumeQ = read(s, "volume")
        val volume = volumeQ?.let { when(it.unit) { "l" -> it.value/1000; "cm3" -> it.value/1_000_000; else -> it.value } }
        val energy = read(s, "energie|travail")?.value
        val voltage = read(s, "tension")?.value
        val current = read(s, "intensite|courant")?.value
        val resistance = read(s, "resistance")?.value
        val period = seconds(read(s, "periode"))
        val frequency = read(s, "frequence")?.value

        if (Regex("\\b(tension|intensite|courant|resistance)\\b").containsMatchIn(s)) {
            if (voltage == null && resistance != null && current != null)
                return answer("Tension électrique", "U = R × I", "U = " + resistance + " × " + current, resistance*current, "V")
            if (current == null && voltage != null && resistance != null && resistance != 0.0)
                return answer("Intensité électrique", "I = U / R", "I = " + voltage + " / " + resistance, voltage/resistance, "A")
            if (resistance == null && voltage != null && current != null && current != 0.0)
                return answer("Résistance électrique", "R = U / I", "R = " + voltage + " / " + current, voltage/current, "Ω")
        }
        if (frequency == null && period != null && period > 0)
            return answer("Fréquence", "f = 1 / T", "f = 1 / " + period, 1/period, "Hz")
        if (period == null && frequency != null && frequency > 0)
            return answer("Période", "T = 1 / f", "T = 1 / " + frequency, 1/frequency, "s")

        if (Regex("\\b(poids|force de pesanteur)\\b").containsMatchIn(s) && mass != null)
            return answer("Poids", "P = m × g", "P = " + mass + " × " + gravity, mass*gravity, "N")
        if (Regex("\\b(force|resultante)\\b").containsMatchIn(s) && mass != null && acc != null)
            return answer("Deuxième loi de Newton", "F = m × a", "F = " + mass + " × " + acc, mass*acc, "N")
        if (Regex("\\b(acceleration)\\b").containsMatchIn(s) && force != null && mass != null && mass != 0.0)
            return answer("Accélération", "a = F / m", "a = " + force + " / " + mass, force/mass, "m/s²")
        if (Regex("\\b(masse)\\b").containsMatchIn(s) && force != null && acc != null && acc != 0.0)
            return answer("Masse", "m = F / a", "m = " + force + " / " + acc, force/acc, "kg")

        if (Regex("\\b(acceleration)\\b").containsMatchIn(s) && initialSpeed != null && finalSpeed != null && duration != null && duration > 0)
            return answer("Accélération moyenne", "a = (v - v₀) / t", "a = (" + finalSpeed + " - " + initialSpeed + ") / " + duration, (finalSpeed-initialSpeed)/duration, "m/s²")
        if (Regex("\\b(vitesse finale)\\b").containsMatchIn(s) && initialSpeed != null && acc != null && duration != null)
            return answer("Vitesse finale", "v = v₀ + a × t", "v = " + initialSpeed + " + " + acc + " × " + duration, initialSpeed+acc*duration, "m/s")
        if (Regex("\\b(distance|deplacement)\\b").containsMatchIn(s) && initialSpeed != null && acc != null && duration != null)
            return answer("Déplacement à accélération constante", "d = v₀ × t + ½ × a × t²", "d = " + initialSpeed + " × " + duration + " + 0,5 × " + acc + " × " + duration + "²", initialSpeed*duration+0.5*acc*duration*duration, "m")
        if (Regex("\\b(temps|duree)\\b").containsMatchIn(s) && initialSpeed != null && finalSpeed != null && acc != null && acc != 0.0)
            return answer("Durée du mouvement", "t = (v - v₀) / a", "t = (" + finalSpeed + " - " + initialSpeed + ") / " + acc, (finalSpeed-initialSpeed)/acc, "s")
        if (Regex("\\b(vitesse moyenne|vitesse)\\b").containsMatchIn(s) && distance != null && duration != null && duration > 0)
            return answer("Vitesse moyenne", "v = d / t", "v = " + distance + " / " + duration, distance/duration, "m/s")
        if (Regex("\\b(distance|deplacement)\\b").containsMatchIn(s) && speed != null && duration != null)
            return answer("Distance à vitesse constante", "d = v × t", "d = " + speed + " × " + duration, speed*duration, "m")
        if (Regex("\\b(temps|duree)\\b").containsMatchIn(s) && distance != null && speed != null && speed != 0.0)
            return answer("Durée", "t = d / v", "t = " + distance + " / " + speed, distance/speed, "s")

        if (Regex("\\b(energie cinetique|energie de mouvement)\\b").containsMatchIn(s) && mass != null && speed != null)
            return answer("Énergie cinétique", "Ec = ½ × m × v²", "Ec = 0,5 × " + mass + " × " + speed + "²", 0.5*mass*speed*speed, "J")
        if (Regex("\\b(energie potentielle|energie de position)\\b").containsMatchIn(s) && mass != null && height != null)
            return answer("Énergie potentielle de pesanteur", "Ep = m × g × h", "Ep = " + mass + " × " + gravity + " × " + height, mass*gravity*height, "J")
        if (Regex("\\b(puissance)\\b").containsMatchIn(s) && energy != null && duration != null && duration > 0)
            return answer("Puissance moyenne", "P = E / t", "P = " + energy + " / " + duration, energy/duration, "W")
        if (Regex("\\b(travail)\\b").containsMatchIn(s) && force != null && distance != null)
            return answer("Travail d'une force parallèle au déplacement", "W = F × d", "W = " + force + " × " + distance, force*distance, "J")
        if (Regex("\\b(pression)\\b").containsMatchIn(s) && force != null && area != null && area > 0)
            return answer("Pression", "p = F / S", "p = " + force + " / " + area, force/area, "Pa")
        if (Regex("\\b(masse volumique|densite)\\b").containsMatchIn(s) && mass != null && volume != null && volume > 0)
            return answer("Masse volumique", "ρ = m / V", "ρ = " + mass + " / " + volume, mass/volume, "kg/m³")

        return "J'ai reconnu une question de physique, mais il me manque une grandeur ou une unité. Exemple : masse 2 kg et accélération 3 m/s²."
    }
}
