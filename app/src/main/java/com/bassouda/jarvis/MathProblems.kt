package com.bassouda.jarvis

import kotlin.math.abs
import kotlin.math.sqrt

/** Problèmes en phrases, résolus étape par étape. Null si les données ne sont pas claires. */
object MathProblems {
    private const val N = """(\d+(?:\.\d+)?)"""
    private fun f(d: Double) = if (abs(d - Math.rint(d)) < 1e-9) Math.rint(d).toLong().toString()
        else String.format(java.util.Locale.ROOT, "%.2f", d)
    private fun d(s: String) = s.toDouble()

    fun solve(raw: String): String? {
        val s = LocalBrain.normalize(raw).replace(Regex("""(\d),(\d)"""), "$1.$2").replace("−", "-").trimEnd('?', '.', ' ')
        fun find(r: String) = Regex(r).find(s)?.groupValues?.drop(1)

        find("""(reduction|remise|baisse|augmentation|hausse) de $N ?% (?:sur|de) $N""")?.let { (kind, p, v) ->
            val part = d(v) * d(p) / 100
            val up = kind == "augmentation" || kind == "hausse"
            return "1) $p % de $v = $v × $p ÷ 100 = ${f(part)}\n2) $v ${if (up) "+" else "-"} ${f(part)} = ${f(if (up) d(v) + part else d(v) - part)}"
        }
        find("""$N ?(?:%|pour ?cent) (?:de|sur) $N""")?.let { (p, v) ->
            return "$p % de $v = $v × $p ÷ 100 = ${f(d(v) * d(p) / 100)}"
        }
        find("""si $N .{0,30}?(?:coutent?|valent?) $N.{0,30}?combien (?:coutent?|valent?) $N""")?.let { (q, price, wanted) ->
            if (d(q) == 0.0) return null
            val one = d(price) / d(q)
            return "1) Pour une unité : $price ÷ $q = ${f(one)}\n2) Pour $wanted : ${f(one)} × $wanted = ${f(one * d(wanted))}"
        }
        find("""moyenne (?:de |des notes )?((?:$N(?:, | et | ; | )?){2,})""")?.let { g ->
            val v = Regex(N).findAll(g[0]).map { d(it.value) }.toList()
            return "1) Somme : ${v.joinToString(" + ") { f(it) }} = ${f(v.sum())}\n2) Moyenne : ${f(v.sum())} ÷ ${v.size} = ${f(v.average())}"
        }
        find("""(pgcd|ppcm) (?:de |entre )?(\d{1,9}) et (\d{1,9})""")?.let { (kind, x, y) ->
            var a = x.toLong(); var b = y.toLong()
            if (a == 0L || b == 0L) return null
            val steps = mutableListOf<String>()
            while (b != 0L) { steps += "$a = $b × ${a / b} + ${a % b}"; a = b.also { b = a % b } }
            val result = if (kind == "pgcd") "PGCD = $a" else "PPCM = $x × $y ÷ $a = ${x.toLong() / a * y.toLong()}"
            return steps.joinToString("\n") + "\n" + result
        }
        find("""hypotenuse.{0,40}?$N.{0,15}?et $N""")?.let { (a, b) ->
            val sq = d(a) * d(a) + d(b) * d(b)
            return "Pythagore : c² = $a² + $b² = ${f(sq)}\nc = √${f(sq)} = ${f(sqrt(sq))}"
        }
        return system(s)
    }

    /** Système de deux équations du type ax + by = c. */
    private fun system(s: String): String? {
        val eq = Regex("""([+-]? ?\d*(?:\.\d+)?) ?x ?([+-] ?\d*(?:\.\d+)?) ?y ?= ?(-? ?\d+(?:\.\d+)?)""").findAll(s).toList()
        if (eq.size != 2) return null
        fun c(t: String) = t.replace(" ", "").let { when (it) { "", "+" -> 1.0; "-" -> -1.0; else -> it.toDouble() } }
        val (a, b, e) = eq[0].groupValues.drop(1).map(::c)
        val (g, h, k) = eq[1].groupValues.drop(1).map(::c)
        val det = a * h - b * g
        if (abs(det) < 1e-9) return "Déterminant nul : pas de solution unique."
        val x = (e * h - b * k) / det
        val y = (a * k - e * g) / det
        return "1) Déterminant : ${f(a)}×${f(h)} - (${f(b)})×${f(g)} = ${f(det)}\n2) x = ${f(x)}\n3) y = ${f(y)}"
    }
}
