package com.bassouda.jarvis

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.*
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.animation.LinearInterpolator
import kotlin.math.*
import kotlin.random.Random

val CYAN = Color.rgb(43, 224, 232)

/** Vue animée de base : `deg` boucle de 0 à 360 (tout est périodique, donc sans saccade). */
abstract class AnimView(c: Context, ms: Long) : View(c) {
    protected var deg = 0f
    private val an = ValueAnimator.ofFloat(0f, 360f).apply {
        duration = ms; repeatCount = ValueAnimator.INFINITE; interpolator = LinearInterpolator()
        addUpdateListener { deg = it.animatedValue as Float; invalidate() }
    }
    override fun onAttachedToWindow() { super.onAttachedToWindow(); an.start() }
    override fun onDetachedFromWindow() { an.cancel(); super.onDetachedFromWindow() }
    protected fun dp(v: Float) = v * resources.displayMetrics.density
    protected fun rad(d: Float) = Math.toRadians(d.toDouble()).toFloat()
}

/** Grand orbe central. Le CŒUR (la sphère) est le micro : touchez-le pour parler. */
class OrbView(c: Context) : AnimView(c, 12000) {
    var thinking = false
    var listening = false
    var standby = false                    // écoute permanente « Hey Jarvis » active
    var convo = false                      // micro continu activé
    var centerFrac = 0.5f                 // position verticale du centre dans la vue
    var onCore: (() -> Unit)? = null
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val n = 260
    private val rnd = Random(7)
    private val pa = FloatArray(n) { rnd.nextFloat() * 360f }
    private val pj = FloatArray(n) { rnd.nextFloat() }
    private val ps = FloatArray(n) { 0.8f + rnd.nextFloat() * 1.8f }

    private fun baseR(): Float {
        val cy = height * centerFrac
        return min(width / 2f, min(cy, height - cy)) * 0.86f
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        val dx = e.x - width / 2f; val dy = e.y - height * centerFrac
        val inside = sqrt(dx * dx + dy * dy) < baseR() * 0.46f * 1.3f
        return when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> inside
            MotionEvent.ACTION_UP -> { if (inside) { performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY); onCore?.invoke() }; true }
            else -> false
        }
    }

    override fun onDraw(cv: Canvas) {
        val cx = width / 2f; val cy = height * centerFrac
        val boost = if (thinking) 3 else if (listening) 2 else 1
        val pulse = if (thinking) 1f + 0.035f * sin(rad(deg * 12)) else 1f
        val r = baseR() * pulse

        // halo
        p.style = Paint.Style.FILL
        p.shader = RadialGradient(cx, cy, r * 1.16f, intArrayOf(Color.argb(95, 20, 160, 170), Color.argb(32, 10, 90, 100), Color.TRANSPARENT),
            floatArrayOf(0.5f, 0.82f, 1f), Shader.TileMode.CLAMP)
        cv.drawCircle(cx, cy, r * 1.16f, p); p.shader = null

        // particules ondulantes
        p.color = CYAN
        for (i in 0 until n) {
            val a = pa[i]
            val wob = 1f + 0.05f * sin(rad(a * 5 + deg * boost)) + 0.035f * sin(rad(a * 9 - deg * 2 * boost)) + (pj[i] - 0.5f) * 0.06f
            val rr = r * wob
            p.alpha = (90 + 120 * pj[i]).toInt()
            cv.drawCircle(cx + rr * cos(rad(a)), cy + rr * sin(rad(a)), ps[i], p)
        }

        // contours ondulants
        p.style = Paint.Style.STROKE; p.strokeWidth = dp(1f)
        for (k in 0..1) {
            val path = Path()
            for (a in 0..360 step 4) {
                val rr = r * (1f + 0.045f * sin(rad(a * 5f + deg * boost * (1 + k))) + 0.03f * sin(rad(a * 9f - deg * 2 * boost)))
                val x = cx + rr * cos(rad(a.toFloat())); val y = cy + rr * sin(rad(a.toFloat()))
                if (a == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close(); p.color = CYAN; p.alpha = 150 - k * 60; cv.drawPath(path, p)
        }

        // anneau de segments bleus
        val rs = r * 0.76f
        p.strokeWidth = r * 0.13f
        val rect = RectF(cx - rs, cy - rs, cx + rs, cy + rs)
        cv.save(); cv.rotate(-deg * boost, cx, cy)
        for (i in 0 until 40) {
            val glow = 0.5f + 0.5f * sin(rad(i * 36f + deg * 3 * boost))
            p.color = Color.rgb(20, (110 + 70 * glow).toInt(), (170 + 60 * glow).toInt()); p.alpha = (110 + 120 * glow).toInt()
            cv.drawArc(rect, i * 9f, 6.2f, false, p)
        }
        cv.restore()

        p.strokeWidth = dp(1.2f); p.color = CYAN
        p.alpha = 170; cv.drawCircle(cx, cy, r * 0.62f, p)
        p.alpha = 90; cv.drawCircle(cx, cy, r * 0.88f, p)

        // cœur : sphère filaire (= bouton micro)
        val s = r * 0.46f
        if (listening) {                                   // ondes qui sortent du cœur
            p.strokeWidth = dp(2f)
            for (k in 0..2) {
                val f = ((deg * 5f + k * 120f) % 360f) / 360f
                p.color = CYAN; p.alpha = (210 * (1 - f)).toInt()
                cv.drawCircle(cx, cy, s * (1.05f + 0.95f * f), p)
            }
        } else if (standby) {                               // veille : une onde lente
            val f = ((deg * 2f) % 360f) / 360f
            p.strokeWidth = dp(1.5f); p.color = CYAN; p.alpha = (120 * (1 - f)).toInt()
            cv.drawCircle(cx, cy, s * (1.05f + 0.6f * f), p)
        }
        p.style = Paint.Style.FILL
        val ga = if (listening) 200 else 120
        p.shader = RadialGradient(cx - s * 0.3f, cy - s * 0.3f, s * 1.2f, Color.argb(ga, 40, 170, 180), Color.argb(45, 5, 40, 50), Shader.TileMode.CLAMP)
        cv.drawCircle(cx, cy, s, p); p.shader = null
        p.style = Paint.Style.STROKE; p.color = Color.rgb(150, 235, 240)
        p.alpha = 235; p.strokeWidth = dp(1.6f); cv.drawCircle(cx, cy, s, p)
        p.strokeWidth = dp(0.9f); p.alpha = 150
        for (i in -3..3) {
            val y = s * i / 4f; val w = sqrt(max(0f, s * s - y * y))
            cv.drawOval(RectF(cx - w, cy + y - w * 0.18f, cx + w, cy + y + w * 0.18f), p)
        }
        for (i in 0 until 6) {
            val w = abs(s * cos(rad(i * 30f + deg * boost)))
            cv.drawOval(RectF(cx - w, cy - s, cx + w, cy + s), p)
        }

        if (convo && !listening) {                          // anneau fixe : le micro reste activé
            p.style = Paint.Style.STROKE; p.strokeWidth = dp(2f); p.color = CYAN
            p.alpha = (120 + 90 * sin(rad(deg * 6))).toInt()
            cv.drawCircle(cx, cy, s * 1.14f, p)
        }
        // petite icône micro, discrète, au centre du cœur
        if (!thinking) {
            val m = s * 0.42f
            p.color = Color.WHITE; p.alpha = if (listening || convo) 230 else 130; p.strokeWidth = dp(1.8f); p.strokeCap = Paint.Cap.ROUND
            cv.drawRoundRect(RectF(cx - m * 0.35f, cy - m * 0.8f, cx + m * 0.35f, cy + m * 0.12f), m * 0.35f, m * 0.35f, p)
            cv.drawArc(RectF(cx - m * 0.7f, cy - m * 0.55f, cx + m * 0.7f, cy + m * 0.45f), 0f, 180f, false, p)
            cv.drawLine(cx, cy + m * 0.45f, cx, cy + m * 0.8f, p)
            cv.drawLine(cx - m * 0.35f, cy + m * 0.8f, cx + m * 0.35f, cy + m * 0.8f, p)
            p.strokeCap = Paint.Cap.BUTT
        }
    }
}

/** Bandeau du haut : chiffres façon Matrix, titre, rosace HUD animée. */
class HudHeaderView(c: Context) : AnimView(c, 24000) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rows = List(10) { String(CharArray(110) { if (Random.nextInt(3) == 0) '1' else if (Random.nextBoolean()) '0' else ' ' }) }

    override fun onDraw(cv: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        p.style = Paint.Style.FILL
        p.shader = LinearGradient(0f, 0f, 0f, h, Color.rgb(2, 26, 30), Color.rgb(1, 9, 11), Shader.TileMode.CLAMP)
        cv.drawRect(0f, 0f, w, h, p); p.shader = null

        p.typeface = Typeface.MONOSPACE; p.textSize = dp(7f); p.color = CYAN; p.alpha = 40
        rows.forEachIndexed { i, s -> cv.drawText(s, dp(2f), dp(11f) + i * dp(9f), p) }

        p.style = Paint.Style.STROKE; p.strokeWidth = dp(2f); p.color = CYAN; p.alpha = 255
        cv.drawLine(0f, dp(1f), w, dp(1f), p); cv.drawLine(0f, h - dp(1f), w, h - dp(1f), p)

        // titre
        p.style = Paint.Style.FILL; p.typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
        p.textSize = dp(28f); p.letterSpacing = 0.14f; p.color = Color.rgb(165, 200, 206); p.alpha = 255
        cv.drawText("J.A.R.V.I.S.", dp(22f), h * 0.60f, p); p.letterSpacing = 0f

        // traits de circuit sous le titre
        p.style = Paint.Style.STROKE; p.strokeWidth = dp(1f); p.color = CYAN; p.alpha = 150
        val y = h * 0.78f
        cv.drawLine(dp(22f), y, w * 0.55f, y, p); cv.drawLine(w * 0.55f, y, w * 0.58f, y - dp(5f), p)
        cv.drawLine(w * 0.58f, y - dp(5f), w * 0.66f, y - dp(5f), p)
        p.style = Paint.Style.FILL; cv.drawRect(dp(22f), y + dp(4f), dp(40f), y + dp(7f), p)

        // rosace HUD à droite
        val cx = w - dp(58f); val cy = h / 2f
        p.style = Paint.Style.STROKE; p.color = CYAN
        for (k in 0..3) {
            val r = dp(46f) - k * dp(10f)
            p.strokeWidth = dp(if (k % 2 == 0) 3f else 1.6f); p.alpha = 230 - k * 30
            val rect = RectF(cx - r, cy - r, cx + r, cy + r)
            cv.save(); cv.rotate(if (k % 2 == 0) deg * (k + 1) else -deg * (k + 1), cx, cy)
            cv.drawArc(rect, 0f, 210f, false, p); cv.drawArc(rect, 235f, 70f, false, p)
            cv.restore()
        }
        p.style = Paint.Style.FILL; p.alpha = 255; cv.drawCircle(cx, cy, dp(5f), p)
        p.style = Paint.Style.STROKE; p.strokeWidth = dp(1.4f); cv.drawCircle(cx, cy, dp(9f), p)
    }
}

/** Bouton d'envoi : cercle lumineux avec avion en papier. */
class SendButton(c: Context) : View(c) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    init { isClickable = true }
    override fun onDraw(cv: Canvas) {
        val cx = width / 2f; val cy = height / 2f
        val R = min(width, height) / 2f * (if (isPressed) 0.84f else 0.92f)
        p.style = Paint.Style.FILL
        p.shader = RadialGradient(cx, cy, R * 1.15f, Color.argb(120, 43, 224, 232), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        cv.drawCircle(cx, cy, R * 1.15f, p)
        p.shader = LinearGradient(cx - R, cy - R, cx + R, cy + R, Color.rgb(70, 240, 245), Color.rgb(20, 140, 200), Shader.TileMode.CLAMP)
        cv.drawCircle(cx, cy, R * 0.86f, p); p.shader = null
        val path = Path().apply {
            moveTo(cx - R * 0.30f, cy - R * 0.34f); lineTo(cx + R * 0.40f, cy)
            lineTo(cx - R * 0.30f, cy + R * 0.34f); lineTo(cx - R * 0.14f, cy); close()
        }
        p.color = Color.rgb(2, 22, 28); cv.drawPath(path, p)
    }
}
