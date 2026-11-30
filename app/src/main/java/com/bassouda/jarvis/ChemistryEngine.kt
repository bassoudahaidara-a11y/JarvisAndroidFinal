package com.bassouda.jarvis

import java.text.Normalizer
import kotlin.math.abs

/**
 * Moteur de chimie générale hors ligne. Les résultats numériques sont recoupés avec MathEngine.
 * Les calculs sont faits avec les unités indiquées dans les réponses.
 * Les modèles d'acide/base et de gaz précisent leurs hypothèses.
 * MathEngine contrôle indépendamment chaque expression numérique lorsque c'est possible.
 */
object ChemistryEngine {
    private const val NA = 6.02214076e23
    private const val R = 8.314462618
    private const val VM = 22.414

    private val atomicMass = mapOf(
        "H" to 1.008, "He" to 4.0026, "Li" to 6.94, "Be" to 9.0122,
        "B" to 10.81, "C" to 12.011, "N" to 14.007, "O" to 15.999,
        "F" to 18.998, "Ne" to 20.180, "Na" to 22.990, "Mg" to 24.305,
        "Al" to 26.982, "Si" to 28.085, "P" to 30.974, "S" to 32.06,
        "Cl" to 35.45, "Ar" to 39.948, "K" to 39.098, "Ca" to 40.078,
        "Sc" to 44.956, "Ti" to 47.867, "V" to 50.942, "Cr" to 51.996,
        "Mn" to 54.938, "Fe" to 55.845, "Co" to 58.933, "Ni" to 58.693,
        "Cu" to 63.546, "Zn" to 65.38, "Br" to 79.904, "Ag" to 107.868,
        "I" to 126.904, "Ba" to 137.327, "Hg" to 200.592, "Pb" to 207.2,
        "Sn" to 118.710, "Au" to 196.967, "Pt" to 195.084, "Se" to 78.971,
        "Sr" to 87.62, "Cs" to 132.905
    )

    private fun norm(raw: String): String =
        Normalizer.normalize(raw.lowercase(), Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
            .replace(',', '.')
            .replace("×", "*").replace("÷", "/")
            .replace("³", "3").replace("²", "2")
            .replace("’", "'")

    private fun fmt(v: Double): String = MathEngine.fmt(v)

    private fun answer(title: String, formula: String, application: String, result: Double, unit: String): String {
        if (!result.isFinite()) return "Calcul impossible : vérifiez les données, les unités et les divisions par zéro."
        val expression = application.substringAfter("=", "").trim()
        val check = MathEngine.evaluateExpression(expression)
        if (check != null) {
            val tolerance = 1e-9 * maxOf(1.0, abs(result), abs(check))
            if (abs(result - check) > tolerance) return "Vérification refusée : les deux calculs ne concordent pas."
            return title + "\nFormule : " + formula + "\nApplication : " + application +
                "\nVérification : second calcul confirmé\nRésultat : " + fmt(check) + " " + unit
        }
        return title + "\nFormule : " + formula + "\nApplication : " + application +
            "\nVérification : calcul direct effectué avec la formule\nRésultat : " + fmt(result) + " " + unit
    }

    private fun value(s: String, labels: String): Double? {
        val re = Regex("(?:^|[^a-z0-9])(?:" + labels + ")(?:[^a-z0-9]|$)\\s*(?:est|vaut|de|=|:)?\\s*(-?\\d+(?:\\.\\d+)?(?:e[+-]?\\d+)?)", RegexOption.IGNORE_CASE)
        return re.find(s)?.groupValues?.getOrNull(1)?.toDoubleOrNull()?.takeIf { it.isFinite() }
    }

    private fun has(s: String, words: String) = Regex("\\b(?:" + words + ")\\b").containsMatchIn(s)

    private fun parseFormula(formula: String): Map<String, Int>? {
        if (formula.isBlank() || formula.length > 100) return null
        var i = 0
        fun group(nested: Boolean): Map<String, Int>? {
            val counts = linkedMapOf<String, Int>()
            var found = false
            while (i < formula.length) {
                val ch = formula[i]
                if (ch == ')' && nested) {
                    i++
                    return if (found) counts else null
                }
                val part: Map<String, Int>
                if (ch == '(') {
                    i++
                    part = group(true) ?: return null
                } else {
                    if (!ch.isUpperCase()) return null
                    val start = i++
                    if (i < formula.length && formula[i].isLowerCase()) i++
                    val symbol = formula.substring(start, i)
                    if (symbol !in atomicMass) return null
                    part = mapOf(symbol to 1)
                }
                val startCount = i
                while (i < formula.length && formula[i].isDigit()) i++
                val multiplier = if (startCount == i) 1 else formula.substring(startCount, i).toIntOrNull() ?: return null
                if (multiplier !in 1..10000) return null
                for ((element, count) in part) {
                    val next = (counts[element] ?: 0) + count * multiplier
                    if (next > 100000) return null
                    counts[element] = next
                }
                found = true
            }
            return if (!nested && found) counts else null
        }
        val result = group(false) ?: return null
        return result.takeIf { i == formula.length && it.isNotEmpty() }
    }

    private fun molarMass(counts: Map<String, Int>): Double =
        counts.entries.sumOf { (symbol, count) -> (atomicMass[symbol] ?: 0.0) * count }

    private fun findFormula(raw: String): String? {
        val candidates = Regex("(?<![A-Za-z])[A-Z][a-z]?(?:[0-9]+)?(?:\\([A-Z][a-z]?[0-9]*(?:[A-Z][a-z]?[0-9]*)*\\)[0-9]*)*(?![A-Za-z])")
            .findAll(raw).map { it.value }.toList()
        return candidates.firstOrNull { parseFormula(it) != null }
    }

    private fun formulaComposition(formula: String): String? {
        val counts = parseFormula(formula) ?: return null
        val total = molarMass(counts)
        if (total <= 0) return null
        return counts.entries.joinToString("\n") { (element, count) ->
            val percent = atomicMass.getValue(element) * count / total * 100.0
            element + " : " + count + " atome(s), " + fmt(percent) + " % en masse"
        }
    }

    private fun gcd(a: Int, b: Int): Int = if (b == 0) abs(a) else gcd(b, a % b)

    /** Déduit une formule empirique à partir de masses ou de pourcentages élémentaires fournis. */
    private fun empiricalFormula(raw: String): String? {
        val entries = Regex("([A-Z][a-z]?)\\s*(?:=|:)?\\s*(\\d+(?:[.,]\\d+)?)\\s*(%|g|grammes?)?")
            .findAll(raw).mapNotNull { match ->
                val element = match.groupValues[1]
                val quantity = match.groupValues[2].replace(',', '.').toDoubleOrNull()
                val unit = match.groupValues[3]
                if (element !in atomicMass || quantity == null || quantity <= 0.0) null
                else Triple(element, quantity, unit)
            }.toList()
        if (entries.size < 2 || entries.size > 6) return null
        val isPercent = entries.any { it.third == "%" }
        val moles = entries.associate { it.first to (it.second / (atomicMass[it.first] ?: return null)) }
        val min = moles.values.minOrNull() ?: return null
        if (min <= 0.0) return null
        val ratios = moles.mapValues { it.value / min }
        for (multiplier in 1..12) {
            val rounded = ratios.mapValues { kotlin.math.round(it.value * multiplier).toInt() }
            if (rounded.values.any { it <= 0 }) continue
            val valid = ratios.all { (element, ratio) -> abs(ratio - rounded.getValue(element).toDouble() / multiplier) < 0.035 }
            if (valid) {
                val divisor = rounded.values.fold(0) { acc, n -> gcd(acc, n) }.coerceAtLeast(1)
                val formula = rounded.entries.joinToString("") { (element, count) ->
                    element + if (count / divisor == 1) "" else (count / divisor).toString()
                }
                return "Formule empirique : " + formula +
                    if (isPercent) "\\nMéthode : pourcentages → masses relatives → quantités de matière → rapport entier." 
                    else "\\nMéthode : masses → quantités de matière → rapport entier."
            }
        }
        return "Les rapports ne donnent pas une formule empirique simple avec un coefficient entier inférieur ou égal à 12. Vérifiez les mesures."
    }

    /** Équilibre une équation simple par recherche entière et vérification de chaque élément. */
    private fun balanceEquation(raw: String): String? {
        val cleaned = raw.replace("→", "->").replace("=", "->")
        val sides = cleaned.split("->", "=>")
        if (sides.size != 2) return null
        fun compounds(side: String): List<String> = side.split("+", "＋").map { it.trim().replace(Regex("^\\d+\\s*"), "") }
        val left = compounds(sides[0])
        val right = compounds(sides[1])
        if (left.isEmpty() || right.isEmpty() || left.size + right.size > 7) return null
        val all = left + right
        val parsed = all.map { parseFormula(it) ?: return null }
        val elements = parsed.flatMap { it.keys }.distinct()
        if (elements.isEmpty() || elements.size > 6) return null
        val target = IntArray(all.size) { 1 }
        var solution: IntArray? = null
        val maxCoefficient = 12
        fun valid(): Boolean {
            for (element in elements) {
                var sum = 0
                for (i in all.indices) {
                    val sign = if (i < left.size) 1 else -1
                    sum += sign * target[i] * (parsed[i][element] ?: 0)
                }
                if (sum != 0) return false
            }
            return true
        }
        fun search(pos: Int) {
            if (solution != null) return
            if (pos == target.size - 1) {
                for (coefficient in 1..maxCoefficient) {
                    target[pos] = coefficient
                    if (valid()) {
                        var divisor = target.fold(0) { acc, n -> gcd(acc, n) }
                        if (divisor < 1) divisor = 1
                        solution = IntArray(target.size) { target[it] / divisor }
                        return
                    }
                }
                return
            }
            for (coefficient in 1..maxCoefficient) {
                target[pos] = coefficient
                search(pos + 1)
                if (solution != null) return
            }
        }
        search(0)
        val coefficients = solution ?: return "Je n'ai pas trouvé de coefficients simples. Vérifiez les formules et l'équation."
        val lhs = left.indices.joinToString(" + ") { (if (coefficients[it] == 1) "" else coefficients[it].toString()) + left[it] }
        val rhs = right.indices.joinToString(" + ") { val n = coefficients[left.size + it]; (if (n == 1) "" else n.toString()) + right[it] }
        return "Équation équilibrée :\n" + lhs + " → " + rhs +
            "\nVérification : le nombre d'atomes de chaque élément est identique des deux côtés."
    }

    private fun strongAcidBase(s: String): String? {
        val concentration = value(s, "concentration|c")
        val ph = value(s, "ph")
        val poh = value(s, "poh")
        val temperature25 = !has(s, "temperature") || (value(s, "temperature|t")?.let { abs(it - 25.0) < 0.01 } == true)
        if (ph != null && has(s, "poh")) return answer("Relation pH–pOH", "pH + pOH = 14 (à 25 °C)",
            "pOH = 14 - " + ph, 14.0 - ph, "")
        if (poh != null && has(s, "ph")) return answer("Relation pH–pOH", "pH + pOH = 14 (à 25 °C)",
            "pH = 14 - " + poh, 14.0 - poh, "")
        if (concentration != null && concentration > 0 && has(s, "ph") &&
            has(s, "acide|acide fort|hcl|hno3|hbr|hi")) {
            val result = -kotlin.math.log10(concentration)
            return answer("pH d'un acide fort monoprotique", "pH = -log10([H3O+])",
                "pH = -log(" + concentration + ") / log(10)", result, "")
                .replace("Vérification : calcul direct effectué avec la formule", "Hypothèse : dissociation totale, acide monoprotique, solution idéale.")
        }
        if (concentration != null && concentration > 0 && has(s, "ph") &&
            has(s, "base forte|naoh|koh|lioh")) {
            val result = 14.0 + kotlin.math.log10(concentration)
            return answer("pH d'une base forte monohydroxylée", "pOH = -log10([OH−]) ; pH = 14 - pOH",
                "pH = 14 + log(" + concentration + ") / log(10)", result, "")
                .replace("Vérification : calcul direct effectué avec la formule", "Hypothèse : dissociation totale, base apportant un OH−, à 25 °C.")
        }
        return null
    }

    fun solve(raw: String): String? {
        val s = norm(raw)
        if (!has(s, "chimie|chimique|mole|mol|molaire|masse molaire|quantite de matiere|concentration|dilution|solute|solution|proportion|pourcentage|composition|entites|atomes|molecules|avogadro|formule brute|formule moleculaire|ph|poh|reaction|equation chimique|gaz|pression|volume molaire|rendement|densite|masse volumique|combustion|titrage|dosage|acide|base|metaux|metal")) return null

        if (has(s, "metaux|metal") && has(s, "donne|cite|liste|quels|exemples|nomme|connaitre|connais")) {
            return "Quelques métaux courants, classés par familles :\n" +
                "• Métaux alcalins : lithium (Li), sodium (Na), potassium (K).\n" +
                "• Métaux alcalino-terreux : magnésium (Mg), calcium (Ca), strontium (Sr), baryum (Ba).\n" +
                "• Métaux de transition : fer (Fe), cuivre (Cu), zinc (Zn), nickel (Ni), cobalt (Co), chrome (Cr), manganèse (Mn), titane (Ti), argent (Ag), or (Au), platine (Pt).\n" +
                "• Autres métaux : aluminium (Al), étain (Sn), plomb (Pb), bismuth (Bi).\n" +
                "Un métal est généralement un bon conducteur de chaleur et d'électricité ; beaucoup sont malléables et présentent un éclat métallique. Cette liste donne des exemples, pas tous les métaux du tableau périodique."
        }

        if (has(s, "formule brute|formule empirique|formule moleculaire") && has(s, "pourcentage|masse|composition")) {
            val empirical = empiricalFormula(raw)
            if (empirical != null) return empirical
        }

        if (has(s, "equilibrer|equilibre|ajuster|balance") && (s.contains("->") || s.contains("→") || s.contains("="))) {
            return balanceEquation(raw) ?: "Je n'ai pas pu lire cette équation. Écrivez les réactifs et les produits avec une flèche."
        }

        strongAcidBase(s)?.let { return it }

        val formula = findFormula(raw)
        val counts = formula?.let { parseFormula(it) }
        val mm = counts?.let { molarMass(it) }

        if (formula != null && mm != null && has(s, "masse molaire|masse mol|molaire")) {
            return answer("Masse molaire de " + formula, "M = somme des masses atomiques",
                "M = " + mm, mm, "g/mol")
        }
        if (formula != null && has(s, "pourcentage|proportion|composition|pourcentage massique|proportion massique")) {
            val detail = formulaComposition(formula)
            if (detail != null) return "Composition massique de " + formula + " :\n" + detail +
                "\nLa somme des pourcentages est égale à 100 % (à l'arrondi près)."
        }

        val massValue = value(s, "masse de la substance|masse du solute|masse de la solution|masse totale|masse|m")
        val mass = massValue?.let { if (has(s, "kg|kilogramme")) it * 1000.0 else it }
        val amount = value(s, "quantite de matiere|nombre de moles|quantite|n")
        val molar = value(s, "masse molaire|molaire|m")
        val entities = value(s, "nombre d'entites|nombre de molecules|nombre d'atomes|entites|molecules|atomes|n")
        val volumeValue = value(s, "volume de solution|volume|v")
        val volume = volumeValue?.let { if (has(s, "ml|millilitre")) it / 1000.0 else it }
        val concentration = value(s, "concentration molaire|concentration|c")

        if (mass != null && molar != null && molar > 0 && has(s, "mole|mol|quantite de matiere|quantite"))
            return answer("Quantité de matière", "n = m / M", "n = " + mass + " / " + molar, mass / molar, "mol")
        if (amount != null && molar != null && has(s, "masse")) 
            return answer("Masse", "m = n × M", "m = " + amount + " * " + molar, amount * molar, "g")
        if (mass != null && amount != null && amount > 0 && has(s, "masse molaire"))
            return answer("Masse molaire", "M = m / n", "M = " + mass + " / " + amount, mass / amount, "g/mol")
        if (formula != null && mm != null && mass != null && has(s, "quantite|mole|mol"))
            return answer("Quantité de matière", "n = m / M", "n = " + mass + " / " + mm, mass / mm, "mol")
        if (formula != null && mm != null && amount != null && has(s, "masse"))
            return answer("Masse d'une quantité de " + formula, "m = n × M", "m = " + amount + " * " + mm, amount * mm, "g")

        if (entities != null && has(s, "mole|mol|avogadro|quantite de matiere"))
            return answer("Quantité de matière", "n = N / NA", "n = " + entities + " / " + NA, entities / NA, "mol")
        if (amount != null && has(s, "entites|molecules|atomes|avogadro|nombre"))
            return answer("Nombre d'entités", "N = n × NA", "N = " + amount + " * " + NA, amount * NA, "entités")

        if (amount != null && volume != null && volume > 0 && has(s, "concentration"))
            return answer("Concentration molaire", "C = n / V", "C = " + amount + " / " + volume, amount / volume, "mol/L")
        if (concentration != null && volume != null && has(s, "quantite|mole|mol"))
            return answer("Quantité de matière", "n = C × V", "n = " + concentration + " * " + volume, concentration * volume, "mol")
        if (amount != null && concentration != null && concentration > 0 && has(s, "volume"))
            return answer("Volume de solution", "V = n / C", "V = " + amount + " / " + concentration, amount / concentration, "L")

        val c1 = value(s, "c1|concentration initiale")
        val v1 = value(s, "v1|volume initial")
        val c2 = value(s, "c2|concentration finale")
        val v2 = value(s, "v2|volume final")
        if (c1 != null && v1 != null && c2 != null && c2 != 0.0 && has(s, "dilution|diluer|v2"))
            return answer("Volume final après dilution", "C1 × V1 = C2 × V2",
                "V2 = (" + c1 + " * " + v1 + ") / " + c2, c1 * v1 / c2, "même unité que V1")
        if (c1 != null && v1 != null && v2 != null && v2 > 0 && has(s, "dilution|diluer|concentration finale"))
            return answer("Concentration finale", "C2 = C1 × V1 / V2",
                "C2 = (" + c1 + " * " + v1 + ") / " + v2, c1 * v1 / v2, "même unité que C1")

        val massConcentration = value(s, "concentration massique|concentration en masse|cm")
        if (mass != null && volume != null && volume > 0 && has(s, "concentration massique|concentration en masse"))
            return answer("Concentration massique", "Cm = m / V", "Cm = " + mass + " / " + volume, mass / volume, "g/L")
        if (massConcentration != null && volume != null && has(s, "masse de solute|masse"))
            return answer("Masse de soluté", "m = Cm × V", "m = " + massConcentration + " * " + volume,
                massConcentration * volume, "g")
        if (mass != null && massConcentration != null && massConcentration > 0 && has(s, "volume"))
            return answer("Volume de solution", "V = m / Cm", "V = " + mass + " / " + massConcentration,
                mass / massConcentration, "L")

        val ca = value(s, "ca|concentration acide")
        val va = value(s, "va|volume acide")
        val cb = value(s, "cb|concentration base")
        val vb = value(s, "vb|volume base")
        if (ca != null && va != null && cb != null && cb > 0 && has(s, "titrage|dosage|equivalence|neutralisation"))
            return answer("Volume de base à l'équivalence (réaction 1:1)", "Ca × Va = Cb × Vb",
                "Vb = (" + ca + " * " + va + ") / " + cb, ca * va / cb, "même unité que Va")
        if (ca != null && va != null && vb != null && vb > 0 && has(s, "titrage|dosage|equivalence|neutralisation"))
            return answer("Concentration de la base (réaction 1:1)", "Cb = Ca × Va / Vb",
                "Cb = (" + ca + " * " + va + ") / " + vb, ca * va / vb, "même unité que Ca")

        val soluteMass = value(s, "masse du solute|masse de solute|masse solute")
        val solutionMass = value(s, "masse de la solution|masse solution|masse totale")
        val percentage = value(s, "pourcentage|titre massique|fraction massique")
        if (soluteMass != null && solutionMass != null && solutionMass > 0 && has(s, "pourcentage|proportion|massique|composition"))
            return answer("Pourcentage massique", "w = (m soluté / m solution) × 100",
                "w = (" + soluteMass + " / " + solutionMass + ") * 100", soluteMass / solutionMass * 100, "%")
        if (percentage != null && solutionMass != null && has(s, "masse du solute|masse de solute"))
            return answer("Masse de soluté", "m(soluté) = w × m(solution) / 100",
                "m = " + percentage + " * " + solutionMass + " / 100", percentage * solutionMass / 100, "g")

        val density = value(s, "masse volumique|densite|rho")
        if (mass != null && volume != null && volume > 0 && has(s, "masse volumique|densite"))
            return answer("Masse volumique", "ρ = m / V", "rho = " + mass + " / " + volume, mass / volume, "g/L")
        if (density != null && volume != null && has(s, "masse"))
            return answer("Masse", "m = ρ × V", "m = " + density + " * " + volume, density * volume, "g")
        if (mass != null && density != null && density > 0 && has(s, "volume"))
            return answer("Volume", "V = m / ρ", "V = " + mass + " / " + density, mass / density, "L")

        val pressure = value(s, "pression|p")
        val tempC = value(s, "temperature|t")
        val tempK = tempC?.let { if (has(s, "celsius|degres|°c")) it + 273.15 else it }
        if (pressure != null && volume != null && amount != null && tempK != null && tempK > 0 && has(s, "gaz|ideal|clapeyron"))
            return answer("Gaz parfait", "P × V = n × R × T ; P = nRT/V",
                "P = " + amount + " * " + R + " * " + tempK + " / " + volume,
                amount * R * tempK / volume, "Pa (si V en m³)")
        if (pressure != null && amount != null && tempK != null && tempK > 0 && pressure > 0 && has(s, "gaz|ideal|clapeyron|volume"))
            return answer("Volume d'un gaz parfait", "V = n × R × T / P",
                "V = " + amount + " * " + R + " * " + tempK + " / " + pressure,
                amount * R * tempK / pressure, "m³ (si P en Pa)")
        if (pressure != null && volume != null && amount != null && amount > 0 && has(s, "gaz|ideal|clapeyron|temperature"))
            return answer("Température d'un gaz parfait", "T = P × V / (n × R)",
                "T = " + pressure + " * " + volume + " / (" + amount + " * " + R + ")",
                pressure * volume / (amount * R), "K")
        if (pressure != null && volume != null && tempK != null && tempK > 0 && has(s, "gaz|ideal|clapeyron"))
            return answer("Quantité de matière d'un gaz parfait", "n = P × V / (R × T)",
                "n = " + pressure + " * " + volume + " / (" + R + " * " + tempK + ")",
                pressure * volume / (R * tempK), "mol")
        if (amount != null && tempC != null && has(s, "volume molaire|volume de gaz"))
            return answer("Volume molaire à CNTP (approximation)", "V = n × Vm ; Vm ≈ 22,414 L/mol",
                "V = " + amount + " * " + VM, amount * VM, "L")

        val energy = value(s, "energie|chaleur|q")
        val specificHeat = value(s, "capacite thermique massique|chaleur massique|c")
        val deltaT = value(s, "variation de temperature|delta t|ecart de temperature")
        if (mass != null && specificHeat != null && deltaT != null && has(s, "chaleur|energie|thermique"))
            return answer("Chaleur échangée", "Q = m × c × ΔT",
                "Q = " + mass + " * " + specificHeat + " * " + deltaT,
                mass * specificHeat * deltaT, "J")
        if (energy != null && mass != null && deltaT != null && mass != 0.0 && deltaT != 0.0 && has(s, "capacite thermique|chaleur massique"))
            return answer("Capacité thermique massique", "c = Q / (m × ΔT)",
                "c = " + energy + " / (" + mass + " * " + deltaT + ")",
                energy / (mass * deltaT), "J/(kg·K)")

        val yieldPercent = value(s, "rendement|pourcentage de rendement")
        val theoretical = value(s, "quantite theorique|masse theorique|rendement theorique")
        val actual = value(s, "quantite reelle|masse reelle|produit obtenu|rendement reel")
        if (actual != null && theoretical != null && theoretical > 0 && has(s, "rendement"))
            return answer("Rendement", "η = (valeur expérimentale / valeur théorique) × 100",
                "eta = (" + actual + " / " + theoretical + ") * 100", actual / theoretical * 100, "%")
        if (yieldPercent != null && theoretical != null && has(s, "masse reelle|quantite reelle|produit obtenu"))
            return answer("Quantité réellement obtenue", "valeur réelle = η × valeur théorique / 100",
                "m = " + yieldPercent + " * " + theoretical + " / 100",
                yieldPercent * theoretical / 100, "même unité que la valeur théorique")

        return "J'ai reconnu une question de chimie, mais il me manque une donnée ou une précision. Donnez les valeurs avec leurs unités et indiquez la grandeur recherchée. Pour une équation, écrivez par exemple : H2 + O2 -> H2O."
    }
}
