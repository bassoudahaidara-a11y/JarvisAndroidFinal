package com.bassouda.jarvis

import org.junit.Assert.*
import org.junit.Test

class MathProblemsTest {
    private fun ok(q: String, fin: String) = assertTrue(q, MathProblems.solve(q)?.endsWith(fin) == true)
    @Test fun problemes() {
        ok("une remise de 20 % sur 5000", "= 4000")
        ok("15% de 200", "= 30")
        ok("si 3 cahiers coûtent 1500, combien coûtent 7 cahiers ?", "= 3500")
        ok("moyenne de 12, 15 et 18", "= 15")
        ok("pgcd de 48 et 18", "PGCD = 6")
        ok("résous 2x + 3y = 12 et x - y = 1", "y = 2")
        assertNull(MathProblems.solve("allume la lampe"))
    }
}
