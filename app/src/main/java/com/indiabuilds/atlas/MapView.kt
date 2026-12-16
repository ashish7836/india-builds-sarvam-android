package com.indiabuilds.atlas

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.tan

/**
 * The map of the design: sea gradient, graticule, state outlines, density shading,
 * route corridors and sector-shaped markers with status badges. Fully offline.
 */
class MapView(ctx: Context) : View(ctx) {

    interface Listener {
        fun onMarkerTap(item: Item)
        fun onStateTap(name: String)
    }

    var listener: Listener? = null
    var showRoutes = true
        set(v) { field = v; invalidate() }
    var showShade = true
        set(v) { field = v; invalidate() }
    var showLabels = true
        set(v) { field = v; invalidate() }

    var bottomInset: Float = 0f
        set(v) { field = v; invalidate() }
    var topInset: Float = 0f
        set(v) { field = v; invalidate() }

    private var markers: List<Item> = emptyList()
    private var stateCounts: Map<String, Int> = emptyMap()
    private var selectedId: String? = null

    private var centerLat = 22.8
    private var centerLon = 79.5
    private var scale = 0.0
    private var minScale = 0.0
    private var maxScale = 0.0
    private var ready = false

    private var markerAnim = 1f
    private var markerAnimator: ValueAnimator? = null

    private val pxPerRadFit: Double
        get() {
            if (width == 0) return 2000.0
            val lonSpan = Math.toRadians(97.4 - 68.1)
            return (width * 0.92) / lonSpan
        }

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val seaPaint = Paint()
    private var seaShader: Shader? = null
    private var seaKey = ""
    private val unitPaths = HashMap<String, Path>()
    private val clusterBuckets = HashMap<Int, MutableList<Item>>()

    private var lastX = 0f
    private var lastY = 0f
    private var downX = 0f
    private var downY = 0f
    private var moved = false
    private val touchSlop by lazy { android.view.ViewConfiguration.get(context).scaledTouchSlop.toFloat() }

    private val majorCities: List<Place> by lazy {
        val names = listOf(
            "Delhi", "Mumbai", "Kolkata", "Chennai", "Bengaluru", "Hyderabad", "Ahmedabad",
            "Pune", "Jaipur", "Lucknow", "Nagpur", "Surat", "Bhopal", "Patna", "Guwahati",
            "Kochi", "Visakhapatnam", "Chandigarh", "Dehradun", "Srinagar", "Leh", "Raipur",
            "Bhubaneswar", "Panaji", "Amaravati", "Varanasi", "Indore", "Coimbatore"
        )
        Atlas.places.filter { it.n in names }
    }

    private val gesture: GestureDetector
    private lateinit var scaler: ScaleGestureDetector

    init {
        textPaint.textAlign = Paint.Align.CENTER
        gesture = GestureDetector(ctx, object : GestureDetector.SimpleOnGestureListener() {
            override fun onDown(e: MotionEvent): Boolean {
                parent?.requestDisallowInterceptTouchEvent(true)
                return true
            }

            override fun onSingleTapUp(e: MotionEvent): Boolean {
                if (moved) return false
                handleTap(e.x, e.y)
                return true
            }

            override fun onDoubleTap(e: MotionEvent): Boolean {
                zoomAt(2.0f, e.x, e.y)
                return true
            }
        })
        scaler = ScaleGestureDetector(ctx, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScale(detector: ScaleGestureDetector): Boolean {
                zoomAt(detector.scaleFactor, detector.focusX, detector.focusY)
                return true
            }
        })
        isClickable = true
    }

    fun setData(list: List<Item>, counts: Map<String, Int>, animate: Boolean = false) {
        markers = list
        stateCounts = counts
        if (animate) startMarkerPop() else { markerAnimator?.cancel(); markerAnim = 1f }
        invalidate()
    }

    private fun startMarkerPop() {
        markerAnimator?.cancel()
        markerAnim = 0f
        markerAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 600
            interpolator = android.view.animation.DecelerateInterpolator(1.4f)
            addUpdateListener { markerAnim = it.animatedValue as Float; invalidate() }
            start()
        }
    }

    fun setSelected(id: String?) {
        selectedId = id
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        super.onSizeChanged(w, h, ow, oh)
        if (!ready) {
            fitIndia()
            ready = true
        } else {
            minScale = pxPerRadFit * 0.55
            maxScale = pxPerRadFit * 24
            scale = scale.coerceIn(minScale, maxScale)
        }
    }

    fun fitIndia() {
        scale = pxPerRadFit
        minScale = scale * 0.55
        maxScale = scale * 24
        centerLat = 22.9
        centerLon = 79.6
        invalidate()
    }

    fun fitItems(list: List<Item>) {
        if (list.isEmpty() || width == 0) { fitIndia(); return }
        var minLat = 90.0; var maxLat = -90.0; var minLon = 180.0; var maxLon = -180.0
        list.forEach {
            minLat = min(minLat, it.mlat); maxLat = max(maxLat, it.mlat)
            minLon = min(minLon, it.mlon); maxLon = max(maxLon, it.mlon)
        }
        fitBox(minLat, maxLat, minLon, maxLon)
    }

    private fun fitBox(minLat: Double, maxLat: Double, minLon: Double, maxLon: Double) {
        val y1 = mercY(minLat); val y2 = mercY(maxLat)
        val x1 = Math.toRadians(minLon); val x2 = Math.toRadians(maxLon)
        val wRad = max(1e-4, abs(x2 - x1))
        val hRad = max(1e-4, abs(y2 - y1))
        val availH = (height - bottomInset - topInset).coerceAtLeast(height * 0.35f)
        val s = min((width * 0.96) / wRad, (availH * 0.88) / hRad)
        scale = s.coerceIn(minScale.coerceAtLeast(1.0), maxScale.coerceAtLeast(1.0))
        centerLat = (minLat + maxLat) / 2
        centerLon = (minLon + maxLon) / 2
        if (scale > 0 && (bottomInset > 0f || topInset > 0f)) {
            val shift = (bottomInset - topInset) / 2f
            centerLat = invMerc(mercY(centerLat) - shift / scale).coerceIn(-5.0, 45.0)
        }
        invalidate()
    }

    fun zoomIn() = zoomAt(1.6f, width / 2f, height / 2f)
    fun zoomOut() = zoomAt(1 / 1.6f, width / 2f, height / 2f)

    fun focus(item: Item, zoom: Double = 0.0) {
        if (width == 0) return
        if (zoom > 0) scale = zoom.coerceIn(minScale, maxScale)
        centerLat = item.mlat
        centerLon = item.mlon
        invalidate()
    }

    private fun zoomAt(factor: Float, fx: Float, fy: Float) {
        if (scale <= 0) return
        val newScale = (scale * factor).coerceIn(minScale, maxScale)
        if (newScale == scale) return
        val lonBefore = xToLon(fx)
        val latBefore = yToLat(fy)
        val mercBefore = mercY(centerLat)
        scale = newScale
        centerLon += (lonBefore - xToLon(fx))
        centerLat = invMerc(mercBefore + (mercY(latBefore) - mercY(yToLat(fy)))).coerceIn(-5.0, 45.0)
        invalidate()
    }

    private fun dpi(v: Float): Int = (v * resources.displayMetrics.density).toInt()

    private fun mercY(lat: Double): Double = ln(tan(Math.PI / 4 + Math.toRadians(lat) / 2))
    private fun invMerc(y: Double): Double = Math.toDegrees(2 * Math.atan(Math.exp(y)) - Math.PI / 2)

    private fun lonToX(lon: Double): Float = (width / 2f + (Math.toRadians(lon) - Math.toRadians(centerLon)) * scale).toFloat()
    private fun latToY(lat: Double): Float = (height / 2f - (mercY(lat) - mercY(centerLat)) * scale).toFloat()
    private fun xToLon(x: Float): Double = Math.toDegrees(Math.toRadians(centerLon) + (x - width / 2f) / scale)
    private fun yToLat(y: Float): Double = invMerc(mercY(centerLat) + (height / 2f - y) / scale)

    override fun onDraw(canvas: Canvas) {
        val p = Theme.p
        val key = width.toString() + "x" + height + (if (p.dark) "d" else "l")
        if (seaShader == null || seaKey != key) {
            seaKey = key
            seaShader = RadialGradient(
                width * 0.7f, height * 0.6f, max(width, height) * 1.25f,
                p.sea1, p.sea2, Shader.TileMode.CLAMP
            )
        }
        seaPaint.shader = seaShader
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), seaPaint)
        if (scale <= 0) return

        drawGraticule(canvas)
        drawStates(canvas)
        if (showRoutes) drawRoutes(canvas)
        if (clusterOn()) drawClusters(canvas) else drawMarkers(canvas)
        if (showLabels) drawLabels(canvas)
    }

    private fun drawGraticule(canvas: Canvas) {
        val p = Theme.p
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = dpi(0.7f).toFloat()
        paint.color = p.grat
        val top = yToLat(0f)
        val bottom = yToLat(height.toFloat())
        val left = xToLon(0f)
        val right = xToLon(width.toFloat())
        var lon = Math.ceil(left / 2.0) * 2.0
        while (lon <= right) {
            val x = lonToX(lon)
            canvas.drawLine(x, 0f, x, height.toFloat(), paint)
            lon += 2.0
        }
        var lat = Math.ceil(bottom / 2.0) * 2.0
        while (lat <= top) {
            val y = latToY(lat)
            canvas.drawLine(0f, y, width.toFloat(), y, paint)
            lat += 2.0
        }
    }

    private fun drawStates(canvas: Canvas) {
        val p = Theme.p
        val maxCount = stateCounts.values.maxOrNull() ?: 0
        Atlas.shapes.forEach { st ->
            path.reset()
            st.rings.forEach { ring ->
                var started = false
                ring.forEach { pt ->
                    val x = lonToX(pt[0])
                    val y = latToY(pt[1])
                    if (!started) { path.moveTo(x, y); started = true } else path.lineTo(x, y)
                }
                path.close()
            }
            paint.style = Paint.Style.FILL
            val c = stateCounts[st.name] ?: 0
            paint.color = if (showShade && c > 0 && maxCount > 0) {
                val f = 0.10f + 0.55f * (c.toFloat() / maxCount)
                p.mix(p.land, p.acc, f * 0.45f)
            } else p.land
            canvas.drawPath(path, paint)

            paint.style = Paint.Style.STROKE
            paint.strokeWidth = dpi(0.9f).toFloat()
            paint.color = p.stroke
            canvas.drawPath(path, paint)
        }
    }

    private fun drawRoutes(canvas: Canvas) {
        val p = Theme.p
        paint.style = Paint.Style.STROKE
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeJoin = Paint.Join.ROUND
        Atlas.routes.forEach { r ->
            path.reset()
            r.path.forEachIndexed { i, pt ->
                val x = lonToX(pt[1])
                val y = latToY(pt[0])
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            paint.color = p.alpha(Atlas.colorOf(r.cat), 0.85f)
            paint.strokeWidth = dpi(2.2f).toFloat()
            paint.pathEffect = if (r.st == "prop") DashPathEffect(floatArrayOf(dpi(7f).toFloat(), dpi(5f).toFloat()), 0f) else null
            canvas.drawPath(path, paint)
            paint.pathEffect = null
        }
    }

    private fun unitPath(shape: String): Path {
        unitPaths[shape]?.let { return it }
        val pt = Path()
        when (shape) {
            "rsq" -> pt.addRoundRect(RectF(-0.9f, -0.9f, 0.9f, 0.9f), 0.34f, 0.34f, Path.Direction.CW)
            "dia" -> { pt.moveTo(0f, -1.2f); pt.lineTo(1.1f, 0f); pt.lineTo(0f, 1.2f); pt.lineTo(-1.1f, 0f); pt.close() }
            "pent" -> polygon(pt, 5, -90.0, 1.2f)
            "oct" -> polygon(pt, 8, 22.5, 1.12f)
            "hex" -> polygon(pt, 6, 30.0, 1.15f)
            else -> pt.addCircle(0f, 0f, 1f, Path.Direction.CW)
        }
        unitPaths[shape] = pt
        return pt
    }

    private fun polygon(pt: Path, sides: Int, startDeg: Double, r: Float) {
        for (i in 0 until sides) {
            val a = Math.toRadians(startDeg + i * 360.0 / sides)
            val x = (r * kotlin.math.cos(a)).toFloat()
            val y = (r * kotlin.math.sin(a)).toFloat()
            if (i == 0) pt.moveTo(x, y) else pt.lineTo(x, y)
        }
        pt.close()
    }

    private fun clusterOn(): Boolean = scale > 0 && scale < pxPerRadFit * 2.0

    private fun drawClusters(canvas: Canvas) {
        clusterBuckets.clear()
        val cell = dpi(46f).toFloat()
        markers.forEach { it ->
            val x = lonToX(it.mlon)
            val y = latToY(it.mlat)
            if (x < 0 || y < 0 || x > width || y > height) return@forEach
            val key = (x / cell).toInt() * 1000 + (y / cell).toInt()
            clusterBuckets.getOrPut(key) { ArrayList() }.add(it)
        }
        textPaint.typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        textPaint.textSize = dpi(10.5f).toFloat()
        textPaint.textAlign = Paint.Align.CENTER
        clusterBuckets.values.forEach { members ->
            if (members.size == 1) { drawOneMarker(canvas, members[0], 0); return@forEach }
            var sx = 0f; var sy = 0f
            members.forEach { sx += lonToX(it.mlon); sy += latToY(it.mlat) }
            val cx = sx / members.size
            val cy = sy / members.size
            val n = members.size
            val r = dpi((if (n > 60) 16f else if (n > 20) 13.5f else if (n > 6) 11.5f else 10f)).toFloat()
            val dominant = members.groupingBy { it.cat }.eachCount().maxByOrNull { it.value }?.key
            val color = Atlas.colorOf(dominant ?: members.first().cat)
            paint.style = Paint.Style.FILL
            paint.color = Theme.p.alpha(color, 0.18f)
            canvas.drawCircle(cx, cy, r * 1.35f, paint)
            paint.color = Theme.p.alpha(color, 0.92f)
            canvas.drawCircle(cx, cy, r, paint)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = dpi(1.4f).toFloat()
            paint.color = Color.WHITE
            canvas.drawCircle(cx, cy, r, paint)
            textPaint.color = Color.WHITE
            canvas.drawText(n.toString(), cx, cy + dpi(3.6f), textPaint)
        }
        textPaint.textAlign = Paint.Align.CENTER
    }

    private fun drawMarkers(canvas: Canvas) {
        markers.forEachIndexed { index, item -> drawOneMarker(canvas, item, index) }
    }

    private fun drawOneMarker(canvas: Canvas, item: Item, index: Int) {
        val base = dpi(5.2f).toFloat()
        run {
            val appear = ((markerAnim * 1.5f) - (index % 40) * 0.012f).coerceIn(0f, 1f)
            if (appear <= 0f) return
            val x = lonToX(item.mlon)
            val y = latToY(item.mlat)
            if (x < -40 || y < -40 || x > width + 40 || y > height + 40) return
            val selected = item.id == selectedId
            val r = base * (0.5f + 0.5f * appear) * (if (selected) 1.7f else 1f)
            val shape = Atlas.shapeOf(item.cat)
            val color = Atlas.colorOf(item.cat)

            canvas.save()
            canvas.translate(x, y)
            if (selected) {
                paint.style = Paint.Style.FILL
                paint.color = Theme.p.alpha(color, 0.18f)
                canvas.drawCircle(0f, 0f, r * 2.6f, paint)
            }
            canvas.scale(r, r)
            paint.style = Paint.Style.FILL
            paint.color = if (item.st == "prop") Theme.p.alpha(color, 0.35f) else color
            canvas.drawPath(unitPath(shape), paint)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 2.0f / r * 1.6f
            paint.color = if (item.st == "prop") color else Color.WHITE
            canvas.drawPath(unitPath(shape), paint)
            canvas.restore()

            // status badge
            val br = dpi(2.4f).toFloat() * (0.6f + 0.4f * appear)
            val bx = x + r * 0.78f
            val by = y + r * 0.78f
            paint.style = Paint.Style.FILL
            paint.color = Color.WHITE
            canvas.drawCircle(bx, by, br + dpi(0.9f), paint)
            paint.color = Atlas.statusColor(item.st)
            canvas.drawCircle(bx, by, br, paint)
        }
    }

    private fun drawLabels(canvas: Canvas) {
        val p = Theme.p
        if (scale > pxPerRadFit * 2.2) {
            textPaint.typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            textPaint.textSize = dpi(10f).toFloat()
            majorCities.forEach { c ->
                val x = lonToX(c.lon)
                val y = latToY(c.lat)
                if (x < 24 || y < 24 || x > width - 24 || y > height - 12) return@forEach
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = dpi(3f).toFloat()
                paint.color = p.alpha(p.land, 0.9f)
                canvas.drawText(c.n, x, y - dpi(7f), paint)
                paint.style = Paint.Style.FILL
                paint.color = p.mute
                canvas.drawText(c.n, x, y - dpi(7f), paint)
            }
        }
        // state names, only once there is room for them
        if (scale < pxPerRadFit * 1.7) return
        textPaint.typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        textPaint.textSize = dpi(8.5f).toFloat()
        textPaint.color = p.sealbl
        paint.style = Paint.Style.FILL
        paint.color = p.sealbl
        paint.typeface = textPaint.typeface
        paint.textSize = textPaint.textSize
        paint.textAlign = Paint.Align.CENTER
        Atlas.shapes.forEach { st ->
            if (st.rings.isEmpty()) return@forEach
            var sumLon = 0.0; var sumLat = 0.0; var n = 0
            var minLon = 180.0; var maxLon = -180.0
            st.rings.first().forEach {
                sumLon += it[0]; sumLat += it[1]; n++
                if (it[0] < minLon) minLon = it[0]
                if (it[0] > maxLon) maxLon = it[0]
            }
            if (n == 0) return@forEach
            val spanPx = (maxLon - minLon) * scale
            if (spanPx < dpi(56f)) return@forEach
            val x = lonToX(sumLon / n)
            val y = latToY(sumLat / n)
            if (x < 0 || y < 0 || x > width || y > height) return@forEach
            canvas.drawText(st.name.uppercase(), x, y, paint)
        }
        paint.textAlign = Paint.Align.LEFT
    }

    private fun handleTap(x: Float, y: Float) {
        if (scale <= 0) return
        if (clusterOn()) {
            val cell = dpi(46f).toFloat()
            val key = (x / cell).toInt() * 1000 + (y / cell).toInt()
            val members = clusterBuckets[key]
            if (members != null && members.size > 1) { fitItems(members); return }
        }
        var best: Item? = null
        var bestD = Float.MAX_VALUE
        val lim = dpi(22f).toFloat()
        markers.forEach { it ->
            val dx = lonToX(it.mlon) - x
            val dy = latToY(it.mlat) - y
            val d = dx * dx + dy * dy
            if (d < lim * lim && d < bestD) { bestD = d; best = it }
        }
        val hit = best
        if (hit != null) { listener?.onMarkerTap(hit); return }
        val lon = xToLon(x)
        val lat = yToLat(y)
        Atlas.shapes.forEach { st ->
            if (pointInShape(st, lon, lat)) { listener?.onStateTap(st.name); return }
        }
    }

    private fun pointInShape(st: StateShape, lon: Double, lat: Double): Boolean {
        var inside = false
        st.rings.forEach { ring ->
            if (ring.size < 3) return@forEach
            var j = ring.size - 1
            for (i in ring.indices) {
                val xi = ring[i][0]; val yi = ring[i][1]
                val xj = ring[j][0]; val yj = ring[j][1]
                if (((yi > lat) != (yj > lat)) &&
                    (lon < (xj - xi) * (lat - yi) / (yj - yi + 1e-12) + xi)
                ) inside = !inside
                j = i
            }
        }
        return inside
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        scaler.onTouchEvent(event)
        gesture.onTouchEvent(event)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                lastX = event.x; lastY = event.y
                downX = event.x; downY = event.y
                moved = false
            }
            MotionEvent.ACTION_POINTER_DOWN -> moved = true
            MotionEvent.ACTION_MOVE -> {
                if (!scaler.isInProgress && event.pointerCount == 1) {
                    if (abs(event.x - downX) > touchSlop || abs(event.y - downY) > touchSlop) moved = true
                    if (moved && scale > 0) {
                        val dx = event.x - lastX
                        val dy = event.y - lastY
                        centerLon -= Math.toDegrees((dx / scale).toDouble())
                        centerLat += Math.toDegrees((dy / scale).toDouble()) * kotlin.math.cos(Math.toRadians(centerLat))
                        centerLat = centerLat.coerceIn(-5.0, 45.0)
                        invalidate()
                    }
                }
                lastX = event.x; lastY = event.y
            }
        }
        return true
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }
}
