package com.bassouda.jarvis

import java.text.Normalizer
import kotlin.math.abs

/**
 * Moteur de chimie générale hors ligne.
 * Les calculs utilisent les unités SI (g, mol, L convertis selon les besoins).
 * Il refuse les formules chimiques inconnues ou mal formées.
 */
object ChemistryEngine {
    private const val NA = 6.02214076e23

    private val atomicMass = mapOf(
        "H" to 1.008, "He" to 4.0026, "Li" to 6.94, "Be" to 9.0122,
        "B" to 10.81, "C" to 12.011, "N" to 14.007, "O" to 15.999,
        "F" to 18.998, "Ne" to 20.180, "Na" to 22.990, "Mg" to 24.305,
        "Al" to 26.982, "Si" to 28.085, "P" to 30.974, "S" to 32.06,
        "Cl" to 35.45, "Ar" to 39.948, "K" to 39.098, "Ca" to 40.078,
        "Sc" to 44.956, "Ti" to 47.867, "V" to 50.942, "Cr" to 51.996,
        "Mn" to 54.938, "Fe" to 55.845, "Co" to 58.933, "Ni" to 58.693,
        "Cu" to 63.546, "Zn" to 65.38, "Br" to 79.904, "Ag" to 107.868,
        "I" to 126.904, "Ba" to 137.327, "Hg" to 200.592, "Pb" to 207.2
    )

    private fun norm(raw: String): String = Normalizer.normalize(raw.lowercase(), Normalizer.Form.NFD)
        .replace(Regex("\\p{Mn}+"), "").replace(',', '.')
        .replace("×", "*").replace("÷", "/").replace("³", "3").replace("²", "2")

    private fun number(s: String, names: String): Double? {
        val m = Regex("(?:^|\\\\b)(?:" + names + ")\\\\b\\\\s*(?:est|vaut|de|=|:)?\\\\s*(-?\\\\d+(?:\\\\.\\\\d+)?(?:e[+-]?\\\\d+)?)", RegexOption.IGNORE_CASE).find(s) ?: return null
        return m.groupValues[1].toDoubleOrNull()?.takeIf { it.isFinite() }
    }

    private fun formulaMass(formula: String): Double? {
        if (formula.isBlank() || formula.length > 80) return null
        var index = 0
        fun group(nested: Boolean): Double? {
            var sum = 0.0
            var found = false
            while (index < formula.length) {
                val ch = formula[index]
                if (ch == ')' && nested) {
                    index++
                    return if (found) sum else null
                }
                if (ch == '(') {
                    index++
                    val sub = group(true) ?: return null
                    val start = index
                    while (index < formula.length && formula[index].isDigit()) index++
                    val mult = if (start == index) 1.0 else formula.substring(start, index).toDoubleOrNull() ?: return null
                    sum += sub * mult
                    found = true
                    continue
                }
                if (!ch.isUpperCase()) return null
                val start = index++
                if (index < formula.length && formula[index].isLowerCase()) index++
                val symbol = formula.substring(start, index)
                val mass = atomicMass[symbol] ?: return null
                val countStart = index
                while (index < formula.length && formula[index].isDigit()) index++
                val count = if (countStart == index) 1.0 else formula.substring(countStart, index).toDoubleOrNull() ?: return null
                if (count <= 0 || count > 10000) return null
                sum += mass * count
                found = true
            }
            return if (!nested && found) sum else null
        }
        val result = group(false) ?: return null
        return result.takeIf { index == formula.length && it.isFinite() && it > 0 }
    }

    private fun findFormula(raw: String): String? {
        val matches = Regex("\\b(?:[A-Z][a-z]?\\d*)+(?:\\([A-Z][a-z]?\\d*\\)\\d*)*\\b").findAll(raw)
            .map { it.value }.toList()
        return matches.firstOrNull { formulaMass(it) != null }
    }

    private fun answer(title: String, formula: String, substitution: String, result: Double, unit: String): String {
        if (!result.isFinite()) return "Calcul impossible : vérifiez les données et les unités."
        val checked = MathEngine.evaluateExpression(substitution.substringAfter("=", "").trim())
        if (checked != null) {
            val tol = 1.0e-9 * maxOf(1.0, abs(result), abs(checked))
            if (abs(result - checked) > tol) return "Vérification refusée : les deux calculs ne concordent pas."
            return title + "\nFormule : " + formula + "\nApplication : " + substitution +
                "\nContrôle mathématique : confirmé\nRésultat : " + MathEngine.fmt(checked) + " " + unit
        }
        return title + "\nFormule : " + formula + "\nApplication : " + substitution +
            "\nContrôle mathématique : indisponible\nRésultat : " + MathEngine.fmt(result) + " " + unit
    }

    fun solve(raw: String): String? {
        val s = norm(raw)
        if (!Regex("\\b(chimie|chimique|mole|mol|molaire|masse molaire|quantite de matiere|concentration|dilution|solute|solution|proportion|pourcentage massique|composition|entites|atomes|molecules|avogadro|formule brute|formule moleculaire|ph)\\b").containsMatchIn(s)) return null

        val formula = findFormula(raw)
        val molarMass = formula?.let { formulaMass(it) }
        if (molarMass != null && Regex("\\b(masse molaire|masse mol|molaire|calculer m)\\b").containsMatchIn(s)) {
            return answer("Masse molaire de " + formula, "M = somme des masses atomiques",
                "M = " + formula + " = " + molarMass, molarMass, "g/mol")
        }

        val massRaw = number(s, "masse de la substance|masse du solute|masse|m")
        val mass = massRaw?.let {
            if (Regex("\\bkg\\b|kilogramme").containsMatchIn(s)) it * 1000.0 else it
        }
        val amount = number(s, "quantite de matiere|nombre de moles|quantite|n")
        val molar = number(s, "masse molaire|molaire|m")
        val entities = number(s, "nombre d entites|nombre de molecules|nombre d atomes|entites|molecules|atomes|n")
        val volumeRaw = number(s, "volume|v")
        val volume = volumeRaw?.let {
            if (Regex("\\bml\\b|millilitre").containsMatchIn(s)) it / 1000.0 else it
        }
        val concentration = number(s, "concentration molaire|concentration|c")

        if (mass != null && molar != null && molar > 0 && Regex("\\b(mole|mol|quantite de matiere|quantite)\\b").containsMatchIn(s))
            return answer("Quantité de matière", "n = m / M", "n = " + mass + " / " + molar, mass / molar, "mol")
        if (amount != null && molar != null && Regex("\\bmasse\\b").containsMatchIn(s))
            return answer("Masse", "m = n × M", "m = " + amount + " * " + molar, amount * molar, "g")
        if (mass != null && amount != null && amount > 0 && Regex("\\bmasse molaire\\b").containsMatchIn(s))
            return answer("Masse molaire", "M = m / n", "M = " + mass + " / " + amount, mass / amount, "g/mol")

        if (entities != null && Regex("\\b(mole|mol|avogadro|quantite de matiere)\\b").containsMatchIn(s))
            return answer("Quantité de matière", "n = N / NA", "n = " + entities + " / " + NA, entities / NA, "mol")
        if (amount != null && Regex("\\b(entites|molecules|atomes|avogadro|nombre)\\b").containsMatchIn(s))
            return answer("Nombre d'entités", "N = n × NA", "N = " + amount + " * " + NA, amount * NA, "entités")

        if (amount != null && volume != null && volume > 0 && Regex("\\bconcentration\\b").containsMatchIn(s))
            return answer("Concentration molaire", "C = n / V", "C = " + amount + " / " + volume, amount / volume, "mol/L")
        if (concentration != null && volume != null && Regex("\\bquantite|\\bmole|\\bmol\\b").containsMatchIn(s))
            return answer("Quantité de matière", "n = C × V", "n = " + concentration + " * " + volume, concentration * volume, "mol")
        if (amount != null && concentration != null && concentration > 0 && Regex("\\bvolume\\b").containsMatchIn(s))
            return answer("Volume de solution", "V = n / C", "V = " + amount + " / " + concentration, amount / concentration, "L")

        val c1 = number(s, "c1|concentration initiale")
        val v1 = number(s, "v1|volume initial")
        val c2 = number(s, "c2|concentration finale")
        val v2 = number(s, "v2|volume final")
        if (c1 != null && v1 != null && c2 != null && Regex("\\b(dilution|diluer)\\b").containsMatchIn(s))
            return answer("Volume final après dilution", "C1 × V1 = C2 × V2", "V2 = (" + c1 + " * " + v1 + ") / " + c2,
                if (c2 == 0.0) Double.NaN else c1 * v1 / c2, "même unité que V1")
        if (c1 != null && v1 != null && v2 != null && v2 > 0 && Regex("\\b(dilution|diluer|concentration finale)\\b").containsMatchIn(s))
            return answer("Concentration finale", "C2 = C1 × V1 / V2", "C2 = (" + c1 + " * " + v1 + ") / " + v2,
                c1 * v1 / v2, "même unité que C1")

        val soluteMass = number(s, "masse du solute|masse de solute|masse solute")
        val solutionMass = number(s, "masse de la solution|masse solution|masse totale")
        if (soluteMass != null && solutionMass != null && solutionMass > 0 && Regex("\\b(pourcentage|proportion|massique|composition)\\b").containsMatchIn(s))
            return answer("Pourcentage massique", "w = (m soluté / m solution) × 100",
                "w = (" + soluteMass + " / " + solutionMass + ") * 100", soluteMass / solutionMass * 100, "%")

        if (formula != null && molarMass != null && Regex("\\b(formule brute|formule moleculaire|composition)\\b").containsMatchIn(s))
            return answer("Masse molaire de la formule " + formula, "M = somme des masses atomiques",
                "M = " + molarMass, molarMass, "g/mol")

        return "J'ai reconnu une question de chimie, mais il me manque une donnée ou une précision. Indiquez les valeurs avec leurs unités et la grandeur à calculer."
    }
}
