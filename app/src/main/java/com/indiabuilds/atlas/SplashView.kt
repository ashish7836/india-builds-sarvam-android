package com.indiabuilds.atlas

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.view.View
import android.view.animation.DecelerateInterpolator
import kotlin.math.min
import kotlin.math.sin

/** Splash: India draws itself in, state by state, then the wordmark rises. */
class SplashView(ctx: Context) : View(ctx) {

    var onDone: (() -> Unit)? = null

    private var t = 0f
    private var animator: ValueAnimator? = null

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val glow = Paint(Paint.ANTI_ALIAS_FLAG)
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val path = Path()
    private val rect = RectF()

    private var paths: List<Path> = emptyList()
    private var colors: List<Int> = emptyList()
    private var order: List<Int> = emptyList()
    private var markerPts: List<FloatArray> = emptyList()

    private var minLon = 68.0; private var maxLon = 97.5
    private var minLat = 6.0; private var maxLat = 37.0

    private fun dpi(v: Float): Float = v * resources.displayMetrics.density

    fun rebuild() {
        paths = emptyList()
        buildGeometry()
        invalidate()
    }

    private fun buildGeometry() {
        if (Atlas.shapes.isEmpty() || width == 0) return
        minLon = 180.0; maxLon = -180.0; minLat = 90.0; maxLat = -90.0
        Atlas.shapes.forEach { st ->
            st.rings.forEach { ring ->
                ring.forEach { pt ->
                    if (pt[0] < minLon) minLon = pt[0]
                    if (pt[0] > maxLon) maxLon = pt[0]
                    if (pt[1] < minLat) minLat = pt[1]
                    if (pt[1] > maxLat) maxLat = pt[1]
                }
            }
        }
        val w = width.toFloat()
        val h = height.toFloat()
        val mapH = h * 0.34f
        val mapW = w * 0.70f
        val s = min(mapW / (maxLon - minLon), mapH / (maxLat - minLat))
        val cx = w / 2f
        val cy = h * 0.40f
        val midLon = (minLon + maxLon) / 2
        val midLat = (minLat + maxLat) / 2

        paths = Atlas.shapes.map { st ->
            val p = Path()
            st.rings.forEach { ring ->
                var started = false
                ring.forEach { pt ->
                    val x = (cx + (pt[0] - midLon) * s).toFloat()
                    val y = (cy - (pt[1] - midLat) * s).toFloat()
                    if (!started) { p.moveTo(x, y); started = true } else p.lineTo(x, y)
                }
                p.close()
            }
            p
        }
        val n = paths.size
        // reveal south to north
        val centroids = Atlas.shapes.map { st ->
            var sum = 0.0; var c = 0
            st.rings.firstOrNull()?.forEach { sum += it[1]; c++ }
            if (c > 0) sum / c else 0.0
        }
        order = (0 until n).sortedBy { centroids[it] }
        // rank states by project count so the map always spans a full blue -> violet -> pink ramp
        val counts = Atlas.items.groupingBy { it.state }.eachCount()
        val ranked = Atlas.shapes.map { it.name }.sortedBy { counts[it] ?: 0 }
        val rankOf = ranked.withIndex().associate { (i, n) -> n to i }
        val total = (ranked.size - 1).coerceAtLeast(1)
        colors = Atlas.shapes.map { st ->
            val f = ((rankOf[st.name] ?: 0).toFloat() / total).coerceIn(0f, 1f)
            if (f < 0.5f) Theme.p.mix(0xFF38BDF8.toInt(), 0xFF6366F1.toInt(), f / 0.5f)
            else Theme.p.mix(0xFF6366F1.toInt(), 0xFFEC4899.toInt(), (f - 0.5f) / 0.5f)
        }
        markerPts = Atlas.items.map { item ->
            floatArrayOf(
                (cx + (item.lon - midLon) * s).toFloat(),
                (cy - (item.lat - midLat) * s).toFloat()
            )
        }
    }

    fun start() {
        buildGeometry()
        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 4900
            interpolator = DecelerateInterpolator(1.1f)
            addUpdateListener { t = it.animatedValue as Float; invalidate() }
            addListener(object : android.animation.AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: android.animation.Animator) {
                    postDelayed({ onDone?.invoke() }, 100)
                }
            })
            start()
        }
    }

    fun cancel() { animator?.cancel(); animator = null }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        super.onSizeChanged(w, h, ow, oh)
        if (paths.isEmpty()) buildGeometry()
    }

    private fun clamp01(v: Float) = v.coerceIn(0f, 1f)

    override fun onDraw(canvas: Canvas) {
        val p = Theme.p
        val w = width.toFloat()
        val h = height.toFloat()

        // opaque backdrop: nothing behind the splash should ever show through
        fill.shader = LinearGradient(0f, 0f, 0f, h, 0xFFF8FBFF.toInt(), 0xFFE8EEF7.toInt(), Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, w, h, fill)
        fill.shader = null

        val breathe = 1f + 0.05f * sin(t * 6f)
        glow.shader = RadialGradient(
            w / 2f, h * 0.36f, w * 0.8f * breathe,
            intArrayOf(p.alpha(p.acc, 0.16f * clamp01(t * 3f)), p.alpha(p.acc2, 0.10f * clamp01(t * 2f)), Color.TRANSPARENT),
            floatArrayOf(0f, 0.6f, 1f), Shader.TileMode.CLAMP
        )
        canvas.drawCircle(w / 2f, h * 0.36f, w * 0.8f * breathe, glow)
        glow.shader = null

        val n = paths.size
        val seq = if (order.size == n) order else (0 until n).toList()
        seq.forEachIndexed { rank, i ->
            val startAt = 0.04f + (rank.toFloat() / n.coerceAtLeast(1)) * 0.50f
            val local = clamp01((t - startAt) / 0.20f)
            if (local <= 0f) return@forEachIndexed
            fill.color = p.alpha(colors[i], 0.95f * local)
            canvas.drawPath(paths[i], fill)
            stroke.color = p.alpha(Color.WHITE, 0.9f * local)
            stroke.strokeWidth = dpi(1.2f)
            canvas.drawPath(paths[i], stroke)
        }

        if (markerPts.isNotEmpty() && t > 0.55f) {
            val mt = clamp01((t - 0.55f) / 0.35f)
            markerPts.forEachIndexed { i, pt ->
                val local = clamp01((mt * 1.6f) - (i % 40) * 0.01f)
                if (local <= 0f) return@forEachIndexed
                val color = if (Atlas.loaded) Atlas.colorOf(Atlas.items[i].cat) else p.acc
                fill.color = p.alpha(color, 0.9f * local)
                canvas.drawCircle(pt[0], pt[1], dpi(2.2f) * local, fill)
            }
        }

        val lt = clamp01((t - 0.3f) / 0.3f)
        if (lt > 0f) {
            val rise = (1f - lt) * dpi(14f)
            val markSize = dpi(54f)
            val top = h * 0.66f + rise
            rect.set(w / 2f - markSize / 2f, top, w / 2f + markSize / 2f, top + markSize)
            fill.shader = LinearGradient(
                rect.left, rect.top, rect.right, rect.bottom,
                0xFF7C3AED.toInt(), 0xFF0891B2.toInt(), Shader.TileMode.CLAMP
            )
            fill.color = Color.WHITE
            canvas.drawRoundRect(rect, dpi(16f), dpi(16f), fill)
            fill.shader = null
            text.typeface = Typeface.create("sans-serif", Typeface.BOLD)
            text.textSize = dpi(19f)
            text.color = Color.WHITE
            canvas.drawText("IB", w / 2f, top + markSize * 0.63f, text)

            text.textSize = dpi(26f)
            text.color = p.alpha(p.ink, lt)
            canvas.drawText("India Builds", w / 2f, top + markSize + dpi(38f), text)

            text.typeface = Typeface.create("sans-serif", Typeface.NORMAL)
            text.textSize = dpi(11f)
            text.color = p.alpha(p.mute, lt)
            canvas.drawText("Infrastructure & strategic projects atlas", w / 2f,
                top + markSize + dpi(57f), text)
        }

        val pt2 = clamp01((t - 0.12f) / 0.8f)
        if (pt2 > 0f) {
            val barW = w * 0.26f
            val y = h * 0.9f
            rect.set(w / 2f - barW / 2f, y, w / 2f + barW / 2f, y + dpi(2.5f))
            fill.color = p.alpha(p.ink, 0.10f)
            canvas.drawRoundRect(rect, dpi(2f), dpi(2f), fill)
            rect.right = rect.left + barW * pt2
            fill.shader = LinearGradient(rect.left, y, rect.right.coerceAtLeast(rect.left + 1f), y,
                p.acc, p.acc2, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(rect, dpi(2f), dpi(2f), fill)
            fill.shader = null
            fill.color = p.alpha(p.acc2, 0.35f)
            canvas.drawCircle(rect.right, y + dpi(1.2f), dpi(5f), fill)
        }
    }
}
