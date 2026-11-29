package com.bassouda.jarvis

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView

/** Petite orbe + bulle de texte affichées en bas de l'écran, par-dessus les autres applications, comme Siri. Appels sur le thread principal. */
class SiriOverlay(private val ctx: Context, private val onTap: () -> Unit) {
    private val wm = ctx.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val handler = Handler(Looper.getMainLooper())
    private var root: LinearLayout? = null
    private var bubble: TextView? = null
    private var orb: OrbView? = null
    private val hideRun = Runnable { hide() }

    private fun dp(v: Int) = (v * ctx.resources.displayMetrics.density).toInt()

    fun canShow(): Boolean = Settings.canDrawOverlays(ctx)

    private fun ensure(): Boolean {
        if (root != null) return true
        if (!canShow()) return false
        val b = TextView(ctx).apply {
            textSize = 15f; setTextColor(Color.WHITE); maxLines = 5; ellipsize = TextUtils.TruncateAt.END
            gravity = Gravity.CENTER; maxWidth = dp(320); setPadding(dp(18), dp(10), dp(18), dp(10))
            background = GradientDrawable().apply {
                cornerRadius = dp(22).toFloat(); setColor(Color.argb(230, 4, 22, 27)); setStroke(dp(1), Color.argb(160, 43, 224, 232))
            }
            visibility = View.GONE
        }
        val o = OrbView(ctx).apply { onCore = { onTap() } }
        val r = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL }
        r.addView(b, LinearLayout.LayoutParams(-2, -2).apply { bottomMargin = dp(4) })
        r.addView(o, LinearLayout.LayoutParams(dp(110), dp(110)))
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL; y = dp(36) }
        return try { wm.addView(r, lp); root = r; bubble = b; orb = o; true } catch (e: Exception) { false }
    }

    fun show(text: String?, listening: Boolean, thinking: Boolean) {
        handler.removeCallbacks(hideRun)
        if (!ensure()) return
        orb?.listening = listening; orb?.thinking = thinking
        val b = bubble ?: return
        if (text.isNullOrBlank()) b.visibility = View.GONE else { b.text = text.take(240); b.visibility = View.VISIBLE }
    }

    /** Change seulement l'état de l'orbe (écoute / réflexion), sans toucher au texte. */
    fun state(listening: Boolean, thinking: Boolean) {
        if (root == null) return
        handler.removeCallbacks(hideRun)
        orb?.listening = listening; orb?.thinking = thinking
    }

    fun hideLater(ms: Long) { handler.removeCallbacks(hideRun); handler.postDelayed(hideRun, ms) }

    fun hide() {
        handler.removeCallbacks(hideRun)
        root?.let { try { wm.removeView(it) } catch (e: Exception) { } }
        root = null; bubble = null; orb = null
    }
}
