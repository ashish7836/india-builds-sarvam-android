package com.indiabuilds.atlas

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.view.animation.LinearInterpolator
import kotlin.math.sin

/** Soft aurora wash behind the dashboard, like the design's .aur layer. */
class AuroraView(ctx: Context) : View(ctx) {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var phase = 0f
    private var animator: ValueAnimator? = null
    var intensity: Float = 1f

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        animator = ValueAnimator.ofFloat(0f, (Math.PI * 2).toFloat()).apply {
            duration = 16000
            repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
            addUpdateListener { phase = it.animatedValue as Float; invalidate() }
            start()
        }
    }

    override fun onDetachedFromWindow() {
        animator?.cancel(); animator = null
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        val p = Theme.p
        val w = width.toFloat(); val h = height.toFloat()
        if (w <= 0 || h <= 0) return
        blob(canvas, w * (0.2f + 0.05f * sin(phase)), h * 0.1f, w * 0.9f, p.alpha(p.acc, 0.10f * intensity))
        blob(canvas, w * (0.9f + 0.04f * sin(phase + 2f)), h * 0.35f, w * 0.8f, p.alpha(p.acc2, 0.09f * intensity))
        blob(canvas, w * (0.5f + 0.06f * sin(phase + 4f)), h * 0.95f, w * 0.9f, p.alpha(p.op, 0.05f * intensity))
    }

    private fun blob(canvas: Canvas, cx: Float, cy: Float, r: Float, color: Int) {
        if (r <= 0f) return
        paint.shader = RadialGradient(cx, cy, r, intArrayOf(color, Theme.p.alpha(color, 0f)),
            floatArrayOf(0f, 1f), Shader.TileMode.CLAMP)
        canvas.drawCircle(cx, cy, r, paint)
        paint.shader = null
    }
}

/** Ring chart of the four statuses with the total in the middle. */
class DonutView(ctx: Context) : View(ctx) {

    var segments: List<Pair<Int, Int>> = emptyList()
    var centerTop: String = ""
    var centerBottom: String = ""

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val oval = RectF()
    private var progress = 0f

    private fun dpi(v: Float): Float = v * resources.displayMetrics.density

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 1000
            startDelay = 100
            interpolator = DecelerateInterpolator(1.6f)
            addUpdateListener { progress = it.animatedValue as Float; invalidate() }
            start()
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val p = Theme.p
        val size = minOf(width, height).toFloat()
        val stroke = dpi(14f)
        val r = (size - stroke) / 2f - dpi(2f)
        val cx = width / 2f
        val cy = height / 2f
        oval.set(cx - r, cy - r, cx + r, cy + r)

        paint.strokeWidth = stroke
        paint.color = p.chip
        canvas.drawArc(oval, 0f, 360f, false, paint)

        val total = segments.sumOf { it.first }.coerceAtLeast(1)
        var start = -90f
        segments.forEach { (value, color) ->
            val sweep = value.toFloat() / total * 360f * progress
            if (sweep > 0.4f) {
                paint.color = color
                canvas.drawArc(oval, start + 1f, (sweep - 2f).coerceAtLeast(0.6f), false, paint)
            }
            start += value.toFloat() / total * 360f * progress
        }

        text.color = p.ink
        text.typeface = Typeface.create("sans-serif", Typeface.BOLD)
        text.textSize = dpi(24f)
        canvas.drawText(centerTop, cx, cy + dpi(6f), text)
        text.typeface = Typeface.create("sans-serif", Typeface.NORMAL)
        text.textSize = dpi(9.5f)
        text.color = p.mute
        canvas.drawText(centerBottom, cx, cy + dpi(21f), text)
    }
}

/** Segmented status bar used inside sector tiles. */
class MixBar(ctx: Context) : View(ctx) {
    var parts: List<Pair<Int, Int>> = emptyList()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()
    private val clip = android.graphics.Path()

    private fun dpi(v: Float): Float = v * resources.displayMetrics.density

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val total = parts.sumOf { it.first }
        val h = height.toFloat()
        rect.set(0f, 0f, width.toFloat(), h)
        if (total <= 0) {
            paint.color = Theme.p.chip
            canvas.drawRoundRect(rect, h / 2f, h / 2f, paint)
            return
        }
        clip.reset()
        clip.addRoundRect(rect, h / 2f, h / 2f, android.graphics.Path.Direction.CW)
        canvas.save()
        canvas.clipPath(clip)
        var x = 0f
        parts.forEach { (value, color) ->
            val w = width.toFloat() * value / total
            paint.color = color
            canvas.drawRect(x, 0f, x + w, h, paint)
            x += w
        }
        canvas.restore()
    }
}

/** Rounded meter that grows in, used on tiles and KPI rows. */
class BarTrack(ctx: Context) : View(ctx) {
    var target: Float = 0f
        set(v) { field = v; animateTo(v) }
    var color: Int = Theme.p.acc
        set(v) { field = v; invalidate() }

    private var frac = 0f
    private var animator: ValueAnimator? = null
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()

    private fun animateTo(v: Float) {
        animator?.cancel()
        if (!isAttachedToWindow) { frac = v; invalidate(); return }
        animator = ValueAnimator.ofFloat(0f, v).apply {
            duration = 650
            interpolator = DecelerateInterpolator(1.6f)
            addUpdateListener { frac = it.animatedValue as Float; invalidate() }
            start()
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val h = height.toFloat()
        val r = h / 2f
        rect.set(0f, 0f, width.toFloat(), h)
        paint.color = Theme.p.chip
        canvas.drawRoundRect(rect, r, r, paint)
        val f = if (frac > 0f) frac else target
        if (f > 0f) {
            val w = width.toFloat() * f
            rect.set(0f, 0f, w, h)
            paint.color = color
            canvas.drawRoundRect(rect, r, r, paint)
        }
    }
}
