package com.bassouda.jarvis

import java.math.BigDecimal
import java.math.MathContext
import java.text.Normalizer
import kotlin.math.*

/** Calculatrice hors ligne : calculs, pourcentages, racines, puissances, équations du 1er et du 2nd degré. Affichage « cahier de maths ». */
object MathEngine {
    private sealed class T {
        class Num(val v: Double, val s: String) : T()
        class Id(val n: String) : T()
        class Op(val c: Char) : T()
        object LP : T()
        object RP : T()
        object Eq : T()
    }

    private val funcs = setOf("sqrt", "abs", "ln", "log", "sin", "cos", "tan", "asin", "acos", "atan", "exp")
    private val allowed = setOf("calcule", "calculer", "calcul", "combien", "font", "fait", "fais", "ca", "est", "le", "la", "l", "de", "d",
        "du", "des", "quel", "quelle", "quels", "resultat", "resous", "resoudre", "resolution", "equation", "donne", "dis", "moi", "svp",
        "stp", "s", "il", "te", "plait", "vaut", "valeur", "a", "et", "cent", "pour", "au", "carre", "cube", "puissance", "fois", "plus",
        "moins", "divise", "par", "multiplie", "sur", "racine", "jarvis", "hey", "ok", "que", "qu", "ce", "donc", "egal", "egale", "egaux")

    // ---------- Normalisation de la phrase (français parlé ou symboles) ----------
    private fun norm(raw: String): String {
        var s = Normalizer.normalize(raw.lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "")
        s = s.replace(Regex("\\bsinus\\b"), "sin").replace(Regex("\\bcosinus\\b"), "cos")
            .replace(Regex("\\btangente\\b"), "tan").replace(Regex("\\barcsinus\\b"), "asin")
            .replace(Regex("\\barccosinus\\b"), "acos").replace(Regex("\\barctangente\\b"), "atan")
            .replace(Regex("\\bexponentielle\\b"), "exp")
        s = s.replace("²", "^2").replace("³", "^3").replace("×", "*").replace("÷", "/").replace("−", "-")
            .replace("–", "-").replace("·", "*").replace("√", " sqrt ")
        s = s.replace(Regex("(\\d),(\\d)"), "\$1.\$2")
        s = s.replace(Regex("""(\d+(?:\.\d+)?)\s*(?:%|pour cent)\s*(?:de|d')\s*"""), "\$1%*")
        s = s.replace(Regex("""(\d+(?:\.\d+)?)\s*pour cent"""), "\$1%")
        s = s.replace("racine carree de", " sqrt ").replace("racine carree", " sqrt ").replace("racine de", " sqrt ").replace("racine", " sqrt ")
        s = s.replace("au carre", "^2").replace("au cube", "^3").replace("a la puissance", "^").replace("puissance", "^")
        s = s.replace("multiplie par", "*").replace("multiplie", "*").replace("divise par", "/").replace("divise", "/")
        s = s.replace(Regex("\\bfois\\b"), "*").replace(Regex("\\bplus\\b"), "+").replace(Regex("\\bmoins\\b"), "-").replace(Regex("\\bsur\\b"), "/")
        s = s.replace(Regex("\\b(?:est egal a|egale a|egal a|egale|egal|egaux)\\b"), "=")
        s = s.replace(Regex("""(\d)\s+x\s+(\d)"""), "\$1*\$2")
        return s
    }

    private fun tokenize(s: String): List<T>? {
        val out = ArrayList<T>(); var i = 0
        while (i < s.length) {
            val c = s[i]
            when {
                c.isDigit() || (c == '.' && i + 1 < s.length && s[i + 1].isDigit()) -> {
                    var j = i
                    while (j < s.length && (s[j].isDigit() || s[j] == '.')) j++
                    // Accepte aussi la notation scientifique, par exemple 6.67e-11.
                    if (j < s.length && (s[j] == 'e' || s[j] == 'E')) {
                        val exponentStart = j
                        j++
                        if (j < s.length && (s[j] == '+' || s[j] == '-')) j++
                        val digitsStart = j
                        while (j < s.length && s[j].isDigit()) j++
                        if (digitsStart == j) j = exponentStart
                    }
                    val txt = s.substring(i, j)
                    out.add(T.Num(txt.toDoubleOrNull() ?: return null, txt)); i = j
                }
                c.isLetter() -> {
                    var j = i
                    while (j < s.length && s[j].isLetter()) j++
                    val w = s.substring(i, j)
                    if (w == "x" || w == "pi" || w == "e" || w in funcs) out.add(T.Id(w)) else if (w !in allowed) return null
                    i = j
                }
                c == '(' -> { out.add(T.LP); i++ }
                c == ')' -> { out.add(T.RP); i++ }
                c == '=' -> { out.add(T.Eq); i++ }
                c == '+' || c == '-' || c == '*' || c == '/' || c == '^' || c == '%' -> { out.add(T.Op(c)); i++ }
                else -> i++
            }
        }
        return out
    }

    // ---------- Évaluation ----------
    private class P(val t: List<T>, val x: Double) {
        var i = 0
        fun peek(): T? = t.getOrNull(i)
        fun expr(): Double {
            var v = term()
            while (true) {
                val k = peek()
                if (k is T.Op && (k.c == '+' || k.c == '-')) { i++; val r = term(); v = if (k.c == '+') v + r else v - r } else return v
            }
        }
        fun term(): Double {
            var v = unary()
            while (true) {
                val k = peek()
                if (k is T.Op && (k.c == '*' || k.c == '/')) { i++; val r = unary(); v = if (k.c == '*') v * r else v / r }
                else if (k === T.LP || k is T.Id) { v *= power() }          // 5x, 2(3+4)
                else return v
            }
        }
        fun unary(): Double {
            val k = peek()
            if (k is T.Op && k.c == '-') { i++; return -unary() }
            if (k is T.Op && k.c == '+') { i++; return unary() }
            return power()
        }
        fun power(): Double {
            var b = postfix()
            val k = peek()
            if (k is T.Op && k.c == '^') { i++; b = b.pow(unary()) }
            return b
        }
        fun postfix(): Double {
            var v = primary()
            while (true) {
                val k = peek()
                if (k is T.Op && k.c == '%') { i++; v /= 100 } else break
            }
            return v
        }
        fun primary(): Double {
            val k = peek() ?: throw IllegalStateException("fin")
            i++
            return when (k) {
                is T.Num -> k.v
                is T.Id -> when (k.n) {
                    "x" -> x
                    "pi" -> PI
                    "e" -> E
                    else -> {
                        val arg = if (peek() === T.LP) { i++; val e = expr(); if (peek() === T.RP) i++; e } else power()
                        when (k.n) {
                            "sqrt" -> sqrt(arg); "abs" -> abs(arg); "ln" -> ln(arg); "log" -> log10(arg)
                            "sin" -> sin(arg); "cos" -> cos(arg); "tan" -> tan(arg)
                            "asin" -> asin(arg); "acos" -> acos(arg); "atan" -> atan(arg)
                            "exp" -> exp(arg)
                            else -> throw IllegalStateException("fonction")
                        }
                    }
                }
                T.LP -> { val e = expr(); if (peek() === T.RP) i++; e }
                else -> throw IllegalStateException("jeton")
            }
        }
    }

    private fun eval(t: List<T>, x: Double = 0.0): Double {
        val p = P(t, x)
        val v = p.expr()
        if (p.i != t.size) throw IllegalStateException("reste")
        return v
    }

    // ---------- Affichage ----------
    private val supMap = mapOf('0' to '⁰', '1' to '¹', '2' to '²', '3' to '³', '4' to '⁴', '5' to '⁵', '6' to '⁶', '7' to '⁷',
        '8' to '⁸', '9' to '⁹', '-' to '⁻')
    private fun sup(s: String) = s.map { supMap[it] ?: it }.joinToString("")

    /** Nombre à la française : virgule décimale, vrai signe moins, sans zéros inutiles. */
    fun fmt(d: Double): String {
        if (d.isNaN() || d.isInfinite()) return "indéfini"
        val a = abs(d)
        val neg = d < 0 && a >= 5e-10
        val body = if (abs(a - round(a)) < 1e-9 && a < 1e15) round(a).toLong().toString()
        else BigDecimal(a).round(MathContext(10)).stripTrailingZeros().toPlainString().replace('.', ',')
        return (if (neg) "−" else "") + body
    }

    private fun pretty(t: List<T>): String {
        val sb = StringBuilder(); var i = 0
        fun prevOperand(): Boolean {
            val p = t.getOrNull(i - 1)
            return p is T.Num || p === T.RP || (p is T.Id && (p.n == "x" || p.n == "pi")) || (p is T.Op && p.c == '%')
        }
        while (i < t.size) {
            when (val k = t[i]) {
                is T.Num -> sb.append(k.s.replace('.', ','))
                is T.Id -> sb.append(when (k.n) { "pi" -> "π"; "e" -> "e"; "sqrt" -> "√"; else -> k.n })
                is T.Op -> when (k.c) {
                    '+' -> sb.append(if (prevOperand()) " + " else "+")
                    '-' -> sb.append(if (prevOperand()) " − " else "−")
                    '*' -> sb.append(" × ")
                    '/' -> sb.append(" ÷ ")
                    '%' -> sb.append("%")
                    '^' -> {
                        val n1 = t.getOrNull(i + 1); val n2 = t.getOrNull(i + 2)
                        if (n1 is T.Num && n1.s.all { it.isDigit() }) { sb.append(sup(n1.s)); i++ }
                        else if (n1 is T.Op && n1.c == '-' && n2 is T.Num && n2.s.all { it.isDigit() }) { sb.append(sup("-" + n2.s)); i += 2 }
                        else sb.append("^")
                    }
                }
                T.LP -> sb.append("(")
                T.RP -> sb.append(")")
                T.Eq -> sb.append(" = ")
            }
            i++
        }
        return sb.toString()
    }

    private fun polyGen(terms: List<Pair<Double, String>>): String {
        val sb = StringBuilder()
        for ((coef, v) in terms) {
            if (abs(coef) < 1e-12) continue
            val neg = coef < 0; val m = abs(coef)
            val body = if (v.isNotEmpty() && abs(m - 1) < 1e-12) v else fmt(m) + v
            if (sb.isEmpty()) sb.append(if (neg) "−" else "").append(body)
            else sb.append(if (neg) " − " else " + ").append(body)
        }
        return if (sb.isEmpty()) "0" else sb.toString()
    }

    private fun poly(a: Double, b: Double, c: Double) = polyGen(listOf(a to "x²", b to "x", c to ""))

    private fun par(v: Double) = if (v < 0) "(${fmt(v)})" else fmt(v)

    /** Vérifie une racine par substitution dans l'équation initiale. */
    private fun verified(f: (Double) -> Double, x: Double): Boolean {
        if (!x.isFinite()) return false
        val y = try { f(x) } catch (_: Exception) { Double.NaN }
        // Vérification directe : ne pas accepter une valeur proche d'une asymptote.
        return y.isFinite() && abs(y) <= 1.0e-7
    }

    /** Équation bicarrée a x⁴ + b x² + c = 0 : on pose X = x². */
    private fun biquadratic(f: (Double) -> Double): String? {
        val c = f(0.0); val f1 = f(1.0); val f2 = f(2.0)
        if (listOf(c, f1, f2).any { it.isNaN() || it.isInfinite() }) return null
        val p = f1 - c; val q = f2 - c
        val a = (q - 4 * p) / 12; val b = p - a
        val tol = 1e-7 * max(1.0, abs(c) + abs(f1) + abs(f2))
        if (abs(a) < 1e-12) return null
        if (abs(f(-1.0) - f1) > tol || abs(f(-2.0) - f2) > tol * 16 || abs(f(3.0) - (81 * a + 9 * b + c)) > tol * 81) return null
        val lines = ArrayList<String>()
        lines.add(polyGen(listOf(a to "x⁴", b to "x²", c to "")) + " = 0")
        lines.add("Posons X = x² : " + polyGen(listOf(a to "X²", b to "X", c to "")) + " = 0")
        val d = b * b - 4 * a * c
        lines.add("Δ = b² − 4ac = ${par(b)}² − 4 × ${par(a)} × ${par(c)} = ${fmt(d)}")
        val xs = ArrayList<Double>()
        when {
            d > 1e-12 -> {
                val s = sqrt(d)
                val x1 = (-b + s) / (2 * a); val x2 = (-b - s) / (2 * a)
                lines.add("X₁ = (${fmt(-b)} + √${fmt(d)}) / ${fmt(2 * a)} = ${fmt(x1)}")
                lines.add("X₂ = (${fmt(-b)} − √${fmt(d)}) / ${fmt(2 * a)} = ${fmt(x2)}")
                xs.add(x1); xs.add(x2)
            }
            abs(d) <= 1e-12 -> {
                val x1 = -b / (2 * a)
                lines.add("Δ = 0 : X = ${fmt(-b)} / ${fmt(2 * a)} = ${fmt(x1)}")
                xs.add(x1)
            }
            else -> lines.add("Δ < 0 : pas de solution réelle pour X.")
        }
        val sols = ArrayList<Double>()
        for ((n, xv) in xs.withIndex()) {
            val label = if (xs.size == 1) "X" else "X" + (if (n == 0) "₁" else "₂")
            when {
                xv > 1e-12 -> {
                    val root = sqrt(xv)
                    if (!verified(f, root) || !verified(f, -root)) return null
                    lines.add("x² = ${fmt(xv)} : x = ±√${fmt(xv)} = ±${fmt(root)}")
                    sols.add(root); sols.add(-root)
                }
                abs(xv) <= 1e-12 -> {
                    if (!verified(f, 0.0)) return null
                    lines.add("x² = 0 : x = 0"); sols.add(0.0)
                }
                else -> lines.add("x² = ${fmt(xv)} < 0 : pas de solution réelle pour $label.")
            }
        }
        val uniq = sols.map { Math.round(it * 1e9) / 1e9 }.distinct().sorted()
        lines.add(if (uniq.isEmpty()) "S = ∅ (aucune solution réelle)" else "S = { " + uniq.joinToString(" ; ") { fmt(it) } + " }")
        return lines.joinToString("\n")
    }


    /**
     * Recherche numérique approchée. Les valeurs candidates sont toujours
     * substituées dans l'équation d'origine avant d'être acceptées.
     * Cette recherche ne prouve jamais qu'une équation n'a aucune solution.
     */
    private fun numericalRoots(f: (Double) -> Double): List<Double> {
        val roots = ArrayList<Double>()
        fun valid(x: Double): Boolean {
            if (!x.isFinite() || abs(x) > 1.0e6) return false
            val y = try { f(x) } catch (_: Exception) { Double.NaN }
            return y.isFinite() && abs(y) <= 1.0e-7
        }
        fun add(x: Double) {
            if (valid(x) && roots.none { abs(it - x) <= 1.0e-5 * max(1.0, abs(x)) }) roots.add(x)
        }

        // Changements de signe : dichotomie pour affiner les racines.
        val low = -100.0
        val high = 100.0
        val steps = 4000
        var x0 = low
        var y0 = f(x0)
        for (i in 1..steps) {
            val x1 = low + (high - low) * i / steps
            val y1 = f(x1)
            if (y0.isFinite() && y1.isFinite()) {
                if (abs(y0) < 1.0e-9) add(x0)
                if ((y0 < 0.0 && y1 > 0.0) || (y0 > 0.0 && y1 < 0.0)) {
                    var lo = x0
                    var hi = x1
                    var flo = y0
                    repeat(80) {
                        val mid = (lo + hi) / 2.0
                        val fm = f(mid)
                        if (!fm.isFinite()) return@repeat
                        if (abs(fm) < 1.0e-12) {
                            lo = mid
                            hi = mid
                        } else if ((flo < 0.0 && fm > 0.0) || (flo > 0.0 && fm < 0.0)) {
                            hi = mid
                        } else {
                            lo = mid
                            flo = fm
                        }
                    }
                    add((lo + hi) / 2.0)
                }
            }
            x0 = x1
            y0 = y1
        }
        if (y0.isFinite() && abs(y0) < 1.0e-9) add(high)

        // Départs multiples de Newton : utiles pour certaines racines tangentes.
        val starts = listOf(-1.0e6, -1.0e5, -1.0e4, -1.0e3, -100.0, -20.0, -5.0, -2.0, -1.0, -0.5, 0.0,
            0.5, 1.0, 2.0, 5.0, 20.0, 100.0, 1.0e3, 1.0e4, 1.0e5, 1.0e6)
        for (start in starts) {
            var x = start
            for (iteration in 0 until 80) {
                val y = f(x)
                if (!y.isFinite()) break
                if (abs(y) < 1.0e-10) {
                    add(x)
                    break
                }
                val h = max(1.0e-6, abs(x) * 1.0e-6)
                val left = f(x - h)
                val right = f(x + h)
                if (!left.isFinite() || !right.isFinite()) break
                val derivative = (right - left) / (2.0 * h)
                if (!derivative.isFinite() || abs(derivative) < 1.0e-12) break
                val next = x - y / derivative
                if (!next.isFinite() || abs(next) > 1.0e6) break
                if (abs(next - x) < 1.0e-10) {
                    x = next
                    add(x)
                    break
                }
                x = next
            }
        }
        return roots.sorted()
    }

    private fun numericalEquation(f: (Double) -> Double): String? {
        val roots = numericalRoots(f)
        if (roots.isEmpty()) return null
        val checks = roots.map { x ->
            val y = try { f(x) } catch (_: Exception) { Double.NaN }
            y.isFinite() && abs(y) <= 1.0e-7
        }
        if (checks.any { !it }) return null
        return buildString {
            append("Recherche numérique approchée. Chaque valeur a été vérifiée dans l'équation d'origine.\n")
            append("Solutions réelles approchées : ")
            append(roots.joinToString(" ; ") { "x ≈ " + fmt(it) })
            append("\nVérification : ")
            append(roots.joinToString(" ; ") { "f(" + fmt(it) + ") ≈ " + fmt(f(it)) })
        }
    }

    private fun equation(l: List<T>, r: List<T>): String? {
        fun f(x: Double): Double = try {
            eval(l, x) - (if (r.isEmpty()) 0.0 else eval(r, x))
        } catch (_: Exception) { Double.NaN }
        val f0 = f(0.0); val f1 = f(1.0); val fm = f(-1.0)
        // Une valeur interdite ne bloque pas la recherche sur les autres intervalles.
        if (listOf(f0, f1, fm).any { !it.isFinite() }) {
            return numericalEquation(::f)
                ?: "Je n'ai pas trouvé de solution vérifiable. Une méthode plus avancée peut être nécessaire."
        }
        val a = (f1 + fm) / 2 - f0; val b = (f1 - fm) / 2; val c = f0
        val tol = 1e-7 * max(1.0, abs(f0) + abs(f1) + abs(fm))
        if (abs(f(2.0) - (4 * a + 2 * b + c)) > tol * 4 || abs(f(-3.0) - (9 * a - 3 * b + c)) > tol * 9) {
            return biquadratic(::f) ?: numericalEquation(::f)
                ?: "Je ne peux pas résoudre cette équation de façon fiable pour le moment. Je préfère ne pas inventer de résultat."
        }
        val lines = ArrayList<String>()
        lines.add(poly(a, b, c) + " = 0")
        if (abs(a) < 1e-12) {
            if (abs(b) < 1e-12) { lines.add(if (abs(c) < 1e-9) "Une infinité de solutions." else "Aucune solution."); return lines.joinToString("\n") }
            val root = -c / b
            if (!verified(::f, root)) return numericalEquation(::f)
                ?: "Je ne peux pas résoudre cette équation de façon fiable pour le moment. Je préfère ne pas inventer de résultat."
            lines.add("x = ${fmt(-c)} / ${fmt(b)} = ${fmt(root)}")
            lines.add("Vérification : substitution de x dans l'équation, résultat nul.")
            return lines.joinToString("\n")
        }
        val d = b * b - 4 * a * c
        lines.add("Δ = b² − 4ac = ${par(b)}² − 4 × ${par(a)} × ${par(c)} = ${fmt(d)}")
        when {
            d > 1e-12 -> {
                val s = sqrt(d)
                val x1 = (-b + s) / (2 * a)
                val x2 = (-b - s) / (2 * a)
                if (!verified(::f, x1) || !verified(::f, x2)) return numericalEquation(::f)
                    ?: "Je ne peux pas résoudre cette équation de façon fiable pour le moment. Je préfère ne pas inventer de résultat."
                lines.add("x₁ = (${fmt(-b)} + √${fmt(d)}) / ${fmt(2 * a)} = ${fmt(x1)}")
                lines.add("x₂ = (${fmt(-b)} − √${fmt(d)}) / ${fmt(2 * a)} = ${fmt(x2)}")
                lines.add("Vérification : les deux valeurs donnent zéro (à la précision numérique près).")
            }
            abs(d) <= 1e-12 -> {
                val root = -b / (2 * a)
                if (!verified(::f, root)) return numericalEquation(::f)
                    ?: "Je ne peux pas résoudre cette équation de façon fiable pour le moment. Je préfère ne pas inventer de résultat."
                lines.add("Solution double : x = ${fmt(-b)} / ${fmt(2 * a)} = ${fmt(root)}")
                lines.add("Vérification : substitution de x dans l'équation, résultat nul.")
            }
            else -> lines.add("Δ < 0 : pas de solution réelle. Solutions complexes : x = ${fmt(-b / (2 * a))} ± ${fmt(sqrt(-d) / abs(2 * a))}i")
        }
        return lines.joinToString("\n")
    }

    /** Renvoie le calcul ou la résolution mis en forme, ou null si la phrase n'est pas un calcul. */
    fun solve(raw: String): String? {
        val toks = tokenize(norm(raw)) ?: return null
        val hasX = toks.any { it is T.Id && it.n == "x" }
        val nums = toks.count { it is T.Num }
        if (nums == 0 && !hasX) return null
        val eq = toks.indexOfFirst { it is T.Eq }
        return try {
            if (eq >= 0) {
                val left = toks.subList(0, eq); val right = toks.subList(eq + 1, toks.size)
                if (hasX) return equation(left, right)
                if (left.isEmpty()) return null
                val a = eval(left)
                if (right.isEmpty()) return pretty(left) + " = " + fmt(a)
                val b = eval(right)
                return pretty(toks) + (if (abs(a - b) < 1e-9) "   ✔ exact" else "   ✘ faux : le résultat est ${fmt(a)}")
            }
            if (hasX) return null
            val hasFn = toks.any { it is T.Id && it.n in funcs }
            val hasPct = toks.any { it is T.Op && it.c == '%' }
            val hasOp = toks.any { it is T.Op && it.c != '%' }
            if (!hasFn && !hasPct && (nums < 2 || !hasOp)) return null
            val v = eval(toks)
            if (v.isNaN() || v.isInfinite()) "Calcul impossible : division par zéro ou racine d'un nombre négatif."
            else pretty(toks) + " = " + fmt(v)
        } catch (e: Exception) { null }
    }
    /**
     * Évalue une expression numérique seule. PhysicsEngine utilise cette
     * fonction pour faire contrôler ses opérations par le moteur de maths.
     */
    fun evaluateExpression(raw: String): Double? {
        return try {
            val tokens = tokenize(norm(raw)) ?: return null
            if (tokens.isEmpty() || tokens.any { it is T.Eq }) return null
            val result = eval(tokens)
            if (result.isFinite()) result else null
        } catch (_: Exception) {
            null
        }
    }

}
