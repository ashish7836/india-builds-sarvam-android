package com.indiabuilds.atlas

import android.animation.ValueAnimator
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

/** Spacing scale — every gap in the app comes from here. */
object Sp {
    const val page = 20f      // screen gutter
    const val card = 16f      // inside cards
    const val gap = 12f       // between cards
    const val gapL = 24f      // between sections
    const val radius = 18f
    const val radiusL = 24f
    const val row = 56f       // minimum list row height
}

fun Context.dpi(v: Float): Int = (v * resources.displayMetrics.density).toInt()

fun Context.round(color: Int, radius: Float, strokeW: Float = 0f, strokeColor: Int = 0): GradientDrawable =
    GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        setColor(color)
        cornerRadius = dpi(radius).toFloat()
        if (strokeW > 0f) setStroke(dpi(strokeW), strokeColor)
    }

/** Opaque card surface: fill, hairline border, bright top edge — no see-through mixing. */
class GlassDrawable(
    var radius: Float = Sp.radius,
    var fill: Int = Theme.p.glass,
    var border: Int = Theme.p.line,
    var borderWidth: Float = 1f
) : Drawable() {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()

    override fun draw(canvas: Canvas) {
        val b = bounds
        val d = ThemeDensity.density
        val r = radius * d
        rect.set(b.left.toFloat(), b.top.toFloat(), b.right.toFloat(), b.bottom.toFloat())
        paint.style = Paint.Style.FILL
        paint.color = fill
        canvas.drawRoundRect(rect, r, r, paint)
        if (borderWidth > 0f) {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = borderWidth * d
            paint.color = border
            rect.inset(paint.strokeWidth / 2f, paint.strokeWidth / 2f)
            canvas.drawRoundRect(rect, r, r, paint)
            paint.color = Theme.p.alpha(0xFFFFFFFF.toInt(), if (Theme.p.dark) 0.10f else 0.9f)
            canvas.drawLine(b.left + r * 0.6f, b.top + 1.1f, b.right - r * 0.6f, b.top + 1.1f, paint)
        }
    }

    override fun setAlpha(alpha: Int) {}
    override fun setColorFilter(colorFilter: android.graphics.ColorFilter?) {}
    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = android.graphics.PixelFormat.OPAQUE
}

object ThemeDensity {
    var density: Float = 2.75f
}

fun Context.glass(radius: Float = Sp.radius, fill: Int = Theme.p.glass, border: Int = Theme.p.line): GlassDrawable {
    ThemeDensity.density = resources.displayMetrics.density
    return GlassDrawable(radius, fill, border, 1f)
}

fun View.lift(dp: Float, radiusDp: Float) {
    elevation = context.dpi(dp).toFloat()
    outlineProvider = object : ViewOutlineProvider() {
        override fun getOutline(view: View, outline: android.graphics.Outline) {
            outline.setRoundRect(0, 0, view.width, view.height, view.context.dpi(radiusDp).toFloat())
        }
    }
}

fun Context.tv(
    text: CharSequence,
    size: Float = 13f,
    color: Int = Theme.p.ink,
    bold: Boolean = false,
    medium: Boolean = false
): TextView = TextView(this).apply {
    this.text = text
    setTextSize(TypedValue.COMPLEX_UNIT_SP, size)
    setTextColor(color)
    includeFontPadding = false
    letterSpacing = -0.012f
    if (bold || medium) typeface = Typeface.create(if (bold) "sans-serif" else "sans-serif-medium", Typeface.BOLD)
}

fun Context.vbox(): LinearLayout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

fun Context.hbox(): LinearLayout = LinearLayout(this).apply {
    orientation = LinearLayout.HORIZONTAL
    gravity = Gravity.CENTER_VERTICAL
}

fun Context.card(pad: Float = Sp.card, radius: Float = Sp.radius, strong: Boolean = false): LinearLayout = vbox().apply {
    background = glass(radius, fill = if (strong) Theme.p.glassHi else Theme.p.glass)
    setPadding(dpi(pad), dpi(pad), dpi(pad), dpi(pad))
    lift(if (strong) 10f else 7f, radius)
    clipToOutline = false
}

// ---------------------------------------------------------------- icons

/** Resolves a Tabler icon (bundled as a vector drawable) by name. */
fun Context.iconDrawable(name: String): Int {
    val id = resources.getIdentifier("ic_" + name.replace('-', '_'), "drawable", packageName)
    return if (id != 0) id else resources.getIdentifier("ic_world", "drawable", packageName)
}

fun Context.iconView(name: String, sizeDp: Float = 22f, tint: Int = Theme.p.ink): ImageView =
    ImageView(this).apply {
        setImageResource(iconDrawable(name))
        imageTintList = ColorStateList.valueOf(tint)
        scaleType = ImageView.ScaleType.FIT_CENTER
        layoutParams = LinearLayout.LayoutParams(dpi(sizeDp), dpi(sizeDp))
    }

/** Rounded gradient tile holding a large, colourful icon. */
fun Context.iconTile(name: String, color: Int, size: Float = 46f): FrameLayout {
    val tile = FrameLayout(this)
    tile.background = GradientDrawable(
        GradientDrawable.Orientation.TL_BR,
        intArrayOf(Theme.p.alpha(color, 0.22f), Theme.p.alpha(color, 0.06f))
    ).apply {
        cornerRadius = dpi(size / 3.0f).toFloat()
        setStroke(dpi(1.2f), Theme.p.alpha(color, 0.30f))
    }
    val iv = iconView(name, size * 0.5f, color)
    val lp = FrameLayout.LayoutParams(dpi(size * 0.5f), dpi(size * 0.5f)).apply { gravity = Gravity.CENTER }
    tile.addView(iv, lp)
    tile.layoutParams = LinearLayout.LayoutParams(dpi(size), dpi(size))
    return tile
}

/** Square glass button with an icon inside. */
fun Context.iconButton(name: String, sizeDp: Float = 44f, iconDp: Float = 20f, tint: Int = Theme.p.ink, onClick: () -> Unit): FrameLayout {
    val box = FrameLayout(this)
    box.background = glass(sizeDp / 2.4f, fill = Theme.p.glassHi)
    box.lift(7f, sizeDp / 2.4f)
    box.isClickable = true
    box.pressable()
    box.setOnClickListener { onClick() }
    box.addView(iconView(name, iconDp, tint), FrameLayout.LayoutParams(
        dpi(iconDp), dpi(iconDp)
    ).apply { gravity = Gravity.CENTER })
    box.layoutParams = LinearLayout.LayoutParams(dpi(sizeDp), dpi(sizeDp))
    return box
}

// ---------------------------------------------------------------- chips & pills

class ChipStrip(ctx: Context) : HorizontalScrollView(ctx) {
    val row: LinearLayout = LinearLayout(ctx).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(ctx.dpi(2f), ctx.dpi(2f), ctx.dpi(2f), ctx.dpi(2f))
    }

    init {
        isHorizontalScrollBarEnabled = false
        clipToPadding = false
        super.addView(row, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        )
    }

    override fun addView(child: View?) { if (child === row) super.addView(child) else row.addView(child) }
    override fun addView(child: View?, index: Int) {
        if (child === row) super.addView(child, index) else row.addView(child, index)
    }
    override fun addView(child: View?, params: ViewGroup.LayoutParams?) {
        if (child === row) super.addView(child, params) else row.addView(child, params)
    }
    override fun addView(child: View?, index: Int, params: ViewGroup.LayoutParams?) {
        if (child === row) super.addView(child, index, params) else row.addView(child, index, params)
    }
    override fun removeAllViews() { row.removeAllViews() }
}

fun Context.chipStrip(): ChipStrip = ChipStrip(this)

fun View.pressable() {
    setOnTouchListener { v, e ->
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> v.animate().scaleX(0.96f).scaleY(0.96f).setDuration(90).start()
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                v.animate().scaleX(1f).scaleY(1f).setDuration(180)
                    .setInterpolator(OvershootInterpolator(2f)).start()
        }
        false
    }
}

fun Context.chip(text: CharSequence, on: Boolean, onClick: () -> Unit): TextView {
    val p = Theme.p
    val t = tv(text, 12.5f, if (on) Color.WHITE else p.ink, medium = on)
    t.background = if (on) {
        GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(p.acc, p.acc2))
            .apply { cornerRadius = dpi(999f).toFloat() }
    } else glass(999f, fill = p.chip, border = p.line)
    t.setPadding(dpi(14f), dpi(8f), dpi(14f), dpi(8f))
    t.isClickable = true
    t.setOnClickListener { onClick() }
    t.pressable()
    t.layoutParams = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
    ).apply { rightMargin = dpi(8f) }
    return t
}

fun Context.pill(text: CharSequence, color: Int, filled: Boolean = false): TextView {
    val t = tv(text, 11f, if (filled) Color.WHITE else color, medium = true)
    t.background = if (filled) round(color, 999f)
    else round(Theme.p.alpha(color, 0.14f), 999f, 1f, Theme.p.alpha(color, 0.35f))
    t.setPadding(dpi(9f), dpi(4f), dpi(9f), dpi(4f))
    return t
}

fun Context.dot(color: Int, size: Float = 8f): View = View(this).apply {
    background = round(color, size)
    layoutParams = LinearLayout.LayoutParams(dpi(size), dpi(size)).apply { rightMargin = dpi(8f) }
}

fun Context.divider(): View = View(this).apply {
    setBackgroundColor(Theme.p.line)
    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dpi(1f)).apply {
        topMargin = dpi(12f); bottomMargin = dpi(12f)
    }
}

// ---------------------------------------------------------------- motion

fun View.animateIn(delay: Long = 0, fromY: Float = 16f, duration: Long = 400) {
    alpha = 0f
    translationY = context.dpi(fromY).toFloat()
    animate().alpha(1f).translationY(0f).setStartDelay(delay)
        .setDuration(duration).setInterpolator(DecelerateInterpolator(1.6f)).start()
}

fun View.pop() {
    scaleX = 0.92f; scaleY = 0.92f
    animate().scaleX(1f).scaleY(1f).setDuration(300).setInterpolator(OvershootInterpolator(1.6f)).start()
}

fun TextView.countUp(target: Int, duration: Long = 800, delay: Long = 0) {
    val anim = ValueAnimator.ofFloat(0f, 1f)
    anim.duration = duration
    anim.startDelay = delay
    anim.interpolator = DecelerateInterpolator(1.4f)
    anim.addUpdateListener { text = (target * (it.animatedValue as Float)).toInt().toString() }
    anim.start()
}

fun TextView.ellipsize(lines: Int) {
    maxLines = lines
    ellipsize = TextUtils.TruncateAt.END
}

fun TextView.gradientText(from: Int, to: Int) {
    paint.shader = LinearGradient(
        0f, 0f, paint.textSize * text.length * 0.58f, paint.textSize,
        from, to, Shader.TileMode.CLAMP
    )
    invalidate()
}

/** ScrollView that never grows past a height, so short sheets stay short. */
class CappedScrollView(ctx: Context, private val maxHeightPx: Int) : android.widget.ScrollView(ctx) {
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val cap = MeasureSpec.makeMeasureSpec(maxHeightPx, MeasureSpec.AT_MOST)
        super.onMeasure(widthMeasureSpec, cap)
    }
}

val easeOut = DecelerateInterpolator(1.6f)
