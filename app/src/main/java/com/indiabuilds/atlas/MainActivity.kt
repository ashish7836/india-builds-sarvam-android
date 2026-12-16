package com.indiabuilds.atlas

import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView

/** Shared filter state. */
object App {
    val statuses = HashSet(Atlas.statusKeys)
    val cats = HashSet<String>()
    var stateFilter: String? = null
    var query = ""
    var view = "dash"

    fun reset() {
        statuses.clear(); statuses.addAll(Atlas.statusKeys)
        cats.clear(); stateFilter = null; query = ""
    }

    fun filtered(): List<Item> {
        val q = query.trim().lowercase()
        return Atlas.items.filter { i ->
            (statuses.isEmpty() || i.st in statuses) &&
                    (cats.isEmpty() || i.cat in cats) &&
                    (stateFilter == null || i.state == stateFilter) &&
                    (q.isEmpty() || i.hay.contains(q))
        }
    }

    fun stateCounts(list: List<Item>): Map<String, Int> {
        val m = HashMap<String, Int>()
        list.forEach { m[it.state] = (m[it.state] ?: 0) + 1 }
        return m
    }
}

class MainActivity : Activity(), MapView.Listener {

    private lateinit var container: FrameLayout
    private lateinit var map: MapView
    private lateinit var panel: LinearLayout
    private lateinit var panelList: ListView
    private lateinit var panelAdapter: RowAdapter
    private lateinit var statusRow: LinearLayout
    private lateinit var scopeRow: LinearLayout
    private lateinit var actionRow: LinearLayout
    private lateinit var countView: TextView
    private lateinit var search: EditText
    private lateinit var overlay: FrameLayout
    private lateinit var dash: FrameLayout
    private lateinit var bottomBar: LinearLayout
    private lateinit var chrome: View
    private lateinit var section: FrameLayout
    private var splash: SplashView? = null
    private var splashDone = false
    private var built = false
    private var results: List<Item> = emptyList()
    private var lastSignature = ""
    private var chromeHeight = 0
    private var panelOpen = false
    private var panelFull = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Theme.init(this)
        applySystemBars()

        window.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(0xFFF6F9FE.toInt()))
        container = FrameLayout(this)
        container.setBackgroundColor(0xFFF6F9FE.toInt())

        splash = SplashView(this).apply {
            elevation = dpi(140f).toFloat()
            setBackgroundColor(0xFFF6F9FE.toInt())
            onDone = { splashDone = true; finishSplash() }
        }
        container.addView(splash, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
        ))
        setContentView(container)
        splash?.start()

        Thread {
            Atlas.load(this)
            runOnUiThread {
                splash?.rebuild()
                if (splashDone) finishSplash() else ensureBuilt()
            }
        }.start()
    }

    private fun applySystemBars() {
        val p = Theme.p
        window.statusBarColor = p.bg
        window.navigationBarColor = p.bg
        if (Build.VERSION.SDK_INT >= 23) {
            var flags = window.decorView.systemUiVisibility
            flags = if (p.dark) flags and View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR.inv()
            else flags or View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
            window.decorView.systemUiVisibility = flags
        }
    }

    private fun ensureBuilt() {
        if (built || !Atlas.loaded) return
        built = true
        container.addView(buildShell(), 0)
        splash?.bringToFront()
    }

    private fun finishSplash() {
        ensureBuilt()
        val s = splash ?: return
        s.animate().alpha(0f).scaleX(1.04f).scaleY(1.04f).setDuration(450).withEndAction {
            container.removeView(s)
            splash = null
        }.start()
    }

    // ---------------------------------------------------------------- shell

    private fun buildShell(): View {
        val p = Theme.p
        val root = FrameLayout(this)
        root.setBackgroundColor(p.bg)

        map = MapView(this)
        map.listener = this
        root.addView(map, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
        ))

        bottomBar = buildBottomBar()
        root.addView(bottomBar, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL; bottomMargin = dpi(22f) })

        root.addView(buildPanel(), FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0
        ).apply {
            gravity = Gravity.BOTTOM
            leftMargin = dpi(8f); rightMargin = dpi(8f); bottomMargin = dpi(8f)
        })
        panel.visibility = View.GONE

        section = FrameLayout(this)
        section.elevation = dpi(34f).toFloat()
        section.visibility = View.GONE
        root.addView(section, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
        ))

        overlay = FrameLayout(this)
        overlay.elevation = dpi(26f).toFloat()
        overlay.visibility = View.GONE
        root.addView(overlay, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
        ))

        dash = FrameLayout(this)
        dash.elevation = dpi(30f).toFloat()
        root.addView(dash, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
        ))

        chrome = buildChrome()
        chrome.elevation = dpi(40f).toFloat()
        root.addView(chrome, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { gravity = Gravity.TOP })

        root.post {
            chromeHeight = chrome.height
            map.topInset = chromeHeight.toFloat() + dpi(8f)
            refresh(true)
            setView(App.view, animate = false)
        }
        refresh(false)
        return root
    }

    private fun buildChrome(): View {
        val p = Theme.p
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dpi(Sp.page), dpi(12f), dpi(Sp.page), 0)
        }
        row.addView(logoMark(40f), LinearLayout.LayoutParams(dpi(40f), dpi(40f)))
        row.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))

        val mapBtn = iconButton("map-2", 44f, 20f, p.ink) { toggleView() }
        mapBtn.tag = "mapBtn"
        row.addView(mapBtn, LinearLayout.LayoutParams(dpi(44f), dpi(44f)).apply { leftMargin = dpi(8f) })

        val routesBtn = iconButton("route", 44f, 20f, p.ink) { map.showRoutes = !map.showRoutes }
        row.addView(routesBtn, LinearLayout.LayoutParams(dpi(44f), dpi(44f)).apply { leftMargin = dpi(8f) })

        val densBtn = iconButton("layers", 44f, 20f, p.ink) {
            map.showShade = !map.showShade
            refresh(false)
        }
        row.addView(densBtn, LinearLayout.LayoutParams(dpi(44f), dpi(44f)).apply { leftMargin = dpi(8f) })

        val homeBtn = iconButton("focus-2", 44f, 20f, p.ink) { map.fitItems(results) }
        row.addView(homeBtn, LinearLayout.LayoutParams(dpi(44f), dpi(44f)).apply { leftMargin = dpi(8f) })

        val themeBtn = iconButton(if (p.dark) "sun-high" else "moon", 44f, 20f, p.ink) {
            Theme.set(this, !Theme.isDark)
            rebuild()
        }
        themeBtn.tag = "themeBtn"
        row.addView(themeBtn, LinearLayout.LayoutParams(dpi(44f), dpi(44f)).apply { leftMargin = dpi(8f) })
        return row
    }

    fun toggleTheme() {
        Theme.set(this, !Theme.isDark)
        rebuild()
    }

    fun topInset(): Int = if (chromeHeight > 0) chromeHeight + dpi(8f) else dpi(76f)

    fun toggleView() {
        setView(if (App.view == "map") "dash" else "map")
    }

    private fun paintMapButton() {
        val btn = (window.decorView.findViewWithTag<View>("mapBtn")) as? FrameLayout ?: return
        btn.removeAllViews()
        val name = if (App.view == "map") "layout-dashboard" else "map-2"
        btn.addView(iconView(name, 20f, Theme.p.ink), FrameLayout.LayoutParams(
            dpi(20f), dpi(20f)
        ).apply { gravity = Gravity.CENTER })
    }

    /** Same artwork as the launcher icon, so home and app agree. */
    fun logoMark(size: Float): View = ImageView(this).apply {
        setImageResource(R.mipmap.ic_launcher)
        scaleType = ImageView.ScaleType.FIT_CENTER
        layoutParams = LinearLayout.LayoutParams(dpi(size), dpi(size))
    }

    // ---------------------------------------------------------------- bottom bar

    private fun buildBottomBar(): LinearLayout {
        val p = Theme.p
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = glass(999f, fill = p.glassHi)
            lift(16f, 999f)
            setPadding(dpi(6f), dpi(6f), dpi(6f), dpi(6f))
        }
        val filters = hbox()
        filters.setPadding(dpi(14f), dpi(10f), dpi(16f), dpi(10f))
        filters.addView(iconView("adjustments", 17f, p.ink).apply {
            (layoutParams as LinearLayout.LayoutParams).rightMargin = dpi(8f)
        })
        filters.addView(tv("Filters", 13f, p.ink, medium = true))
        filters.isClickable = true
        filters.pressable()
        filters.setOnClickListener { openPanel() }
        bar.addView(filters)

        val listBtn = hbox()
        listBtn.setPadding(dpi(14f), dpi(10f), dpi(16f), dpi(10f))
        listBtn.background = GradientDrawable(
            GradientDrawable.Orientation.TL_BR, intArrayOf(p.acc, p.acc2)
        ).apply { cornerRadius = dpi(999f).toFloat() }
        listBtn.addView(iconView("list", 17f, Color.WHITE).apply {
            (layoutParams as LinearLayout.LayoutParams).rightMargin = dpi(8f)
        })
        val label = tv("${App.filtered().size}", 13f, Color.WHITE, bold = true)
        label.tag = "count"
        listBtn.addView(label)
        listBtn.isClickable = true
        listBtn.pressable()
        listBtn.setOnClickListener { openPanel(); expandPanel(true) }
        bar.addView(listBtn, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { leftMargin = dpi(8f) })
        return bar
    }

    // ---------------------------------------------------------------- panel

    private fun buildPanel(): View {
        val p = Theme.p
        panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = glass(Sp.radiusL, fill = p.solid)
            lift(20f, Sp.radiusL)
            setPadding(0, dpi(8f), 0, 0)
        }

        val handleRow = vbox().apply {
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(0, dpi(4f), 0, dpi(8f))
            isClickable = true
            setOnClickListener { expandPanel(!panelFull) }
        }
        handleRow.addView(View(this).apply { background = round(p.alpha(p.mute, 0.4f), 999f) },
            LinearLayout.LayoutParams(dpi(40f), dpi(4f)))
        panel.addView(handleRow)

        scopeRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dpi(Sp.page), 0, dpi(12f), 0)
        }
        panel.addView(scopeRow)

        statusRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dpi(16f), dpi(12f), dpi(16f), 0)
        }
        panel.addView(statusRow)

        actionRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dpi(16f), dpi(12f), dpi(16f), 0)
        }
        panel.addView(actionRow)

        countView = tv("", 11.5f, p.mute, medium = true)
        val countWrap = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dpi(Sp.page), dpi(12f), dpi(Sp.page), dpi(4f))
        }
        countWrap.addView(countView, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        panel.addView(countWrap)

        panelList = ListView(this)
        panelList.divider = null
        panelList.dividerHeight = 0
        panelList.setBackgroundColor(Color.TRANSPARENT)
        panelList.setPadding(0, 0, 0, dpi(10f))
        panelList.clipToPadding = false
        panelAdapter = RowAdapter(this)
        panelList.adapter = panelAdapter
        panel.addView(panelList, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
        ))
        return panel
    }

    private fun panelTarget(full: Boolean): Int {
        val avail = container.height - chromeHeight - dpi(16f)
        return (avail * if (full) 0.94f else 0.52f).toInt()
    }

    private fun animatePanelHeight(target: Int) {
        val lp = panel.layoutParams as FrameLayout.LayoutParams
        val start = if (lp.height > 0) lp.height else 0
        android.animation.ValueAnimator.ofInt(start, target).apply {
            duration = 300
            interpolator = easeOut
            addUpdateListener {
                lp.height = it.animatedValue as Int
                panel.layoutParams = lp
            }
            start()
        }
        map.bottomInset = target.toFloat() + dpi(24f)
        map.postDelayed({ map.fitItems(results) }, 320)
    }

    private fun openPanel() {
        if (panelOpen) return
        panelOpen = true
        panelFull = false
        panel.visibility = View.VISIBLE
        panel.translationY = dpi(40f).toFloat()
        panel.alpha = 0f
        panel.animate().translationY(0f).alpha(1f).setDuration(240).setInterpolator(easeOut).start()
        animatePanelHeight(panelTarget(false))
        bottomBar.visibility = View.GONE
    }

    private fun closePanel() {
        if (!panelOpen) return
        panelOpen = false
        panelFull = false
        panel.animate().translationY(dpi(40f).toFloat()).alpha(0f).setDuration(200)
            .withEndAction { panel.visibility = View.GONE }.start()
        map.bottomInset = 0f
        map.fitItems(results)
        bottomBar.visibility = if (App.view == "map") View.VISIBLE else View.GONE
    }

    private fun expandPanel(full: Boolean) {
        panelFull = full
        animatePanelHeight(panelTarget(full))
    }

    private fun buildStatusSeg() {
        val p = Theme.p
        statusRow.removeAllViews()
        Atlas.statusKeys.forEach { k ->
            val on = App.statuses.contains(k)
            val n = results.count { it.st == k }
            val cell = vbox().apply {
                background = if (on) round(p.alpha(p.status(k), 0.10f), 14f, 1.4f, p.alpha(p.status(k), 0.42f))
                else round(p.chip, 14f, 1f, p.line)
                setPadding(dpi(10f), dpi(9f), dpi(9f), dpi(9f))
                isClickable = true
                pressable()
                setOnClickListener {
                    if (App.statuses.contains(k)) { if (App.statuses.size > 1) App.statuses.remove(k) }
                    else App.statuses.add(k)
                    refresh(false)
                }
            }
            cell.addView(tv(n.toString(), 18f, if (on) p.status(k) else p.mute, bold = true))
            val label = hbox()
            label.setPadding(0, dpi(2f), 0, 0)
            label.addView(dot(if (on) p.status(k) else p.mute, 5f))
            label.addView(tv(shortStatus(k), 9f, p.mute).apply { isSingleLine = true })
            cell.addView(label)
            val lp = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            lp.rightMargin = dpi(8f)
            statusRow.addView(cell, lp)
        }
    }

    private fun shortStatus(k: String) = when (k) {
        "op" -> "Operational"
        "part" -> "Partly"
        "uc" -> "Building"
        else -> "Proposed"
    }

    fun shortStatusLabel(k: String) = shortStatus(k)

    private fun buildScopeRow() {
        val p = Theme.p
        scopeRow.removeAllViews()
        val stateChip = hbox()
        stateChip.setPadding(dpi(12f), dpi(8f), dpi(12f), dpi(8f))
        stateChip.background = round(
            if (App.stateFilter == null) p.chip else p.alpha(p.acc, 0.12f), 999f, 1f,
            if (App.stateFilter == null) p.line else p.alpha(p.acc, 0.4f)
        )
        stateChip.addView(iconView("map-pin", 15f, if (App.stateFilter == null) p.mute else p.acc).apply {
            (layoutParams as LinearLayout.LayoutParams).rightMargin = dpi(6f)
        })
        stateChip.addView(tv(App.stateFilter ?: "All India", 12.5f,
            if (App.stateFilter == null) p.ink else p.acc, medium = true))
        stateChip.isClickable = true
        stateChip.pressable()
        stateChip.setOnClickListener {
            if (App.stateFilter != null) { App.stateFilter = null; refresh(false) } else openStatePicker()
        }
        scopeRow.addView(stateChip)

        val reset = tv("Reset", 12.5f, p.mute, medium = true)
        reset.setPadding(dpi(12f), dpi(8f), dpi(8f), dpi(8f))
        reset.pressable()
        reset.isClickable = true
        reset.setOnClickListener {
            App.reset()
            if (::search.isInitialized) search.setText("")
            refresh(true)
        }
        scopeRow.addView(reset, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))

        val close = iconView("x", 18f, p.mute)
        close.isClickable = true
        close.pressable()
        close.setOnClickListener { closePanel() }
        scopeRow.addView(close)
    }

    private fun buildActionRow() {
        val p = Theme.p
        actionRow.removeAllViews()
        val sectors = hbox()
        sectors.setPadding(dpi(12f), dpi(9f), dpi(14f), dpi(9f))
        sectors.background = if (App.cats.isEmpty()) glass(999f, fill = p.chip, border = p.line)
        else round(p.alpha(p.acc, 0.12f), 999f, 1f, p.alpha(p.acc, 0.4f))
        sectors.addView(iconView("adjustments", 16f, if (App.cats.isEmpty()) p.ink else p.acc).apply {
            (layoutParams as LinearLayout.LayoutParams).rightMargin = dpi(8f)
        })
        sectors.addView(tv(if (App.cats.isEmpty()) "All sectors" else "${App.cats.size} sectors",
            12.5f, if (App.cats.isEmpty()) p.ink else p.acc, medium = true))
        sectors.isClickable = true
        sectors.pressable()
        sectors.setOnClickListener { openSectorSheet() }
        actionRow.addView(sectors)

        actionRow.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))

        val fit = hbox()
        fit.setPadding(dpi(12f), dpi(9f), dpi(14f), dpi(9f))
        fit.background = glass(999f, fill = p.chip, border = p.line)
        fit.addView(iconView("focus-2", 16f, p.ink).apply {
            (layoutParams as LinearLayout.LayoutParams).rightMargin = dpi(8f)
        })
        fit.addView(tv("Fit", 12.5f, p.ink, medium = true))
        fit.isClickable = true
        fit.pressable()
        fit.setOnClickListener { map.fitItems(results) }
        actionRow.addView(fit)
    }

    // ---------------------------------------------------------------- sheets

    private fun sheetContent(title: String, sub: String): LinearLayout {
        val p = Theme.p
        val sheet = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = glass(Sp.radiusL, fill = p.solid)
            lift(20f, Sp.radiusL)
            setPadding(dpi(Sp.page), dpi(16f), dpi(Sp.page), dpi(18f))
        }
        val head = hbox()
        head.addView(tv(title, 19f, p.ink, bold = true), LinearLayout.LayoutParams(
            0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
        ))
        val close = iconView("x", 18f, p.mute)
        close.isClickable = true
        close.pressable()
        close.setOnClickListener { hideOverlay() }
        head.addView(close)
        sheet.addView(head)
        sheet.addView(tv(sub, 12f, p.mute).apply { setPadding(0, dpi(6f), 0, dpi(10f)) })
        return sheet
    }

    private fun openStatePicker() {
        val p = Theme.p
        val sheet = sheetContent("Choose a state", "All India shows every project")
        val body = vbox()
        val counts = results.groupingBy { it.state }.eachCount().entries.sortedByDescending { it.value }
        counts.forEach { e ->
            val row = hbox()
            row.setPadding(dpi(2f), dpi(12f), dpi(2f), dpi(12f))
            row.addView(tv(e.key, 14f, p.ink), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            row.addView(pill(e.value.toString(), p.acc))
            row.isClickable = true
            row.pressable()
            row.setOnClickListener {
                App.stateFilter = e.key
                hideOverlay()
                refresh(true)
            }
            body.addView(row)
            body.addView(divider())
        }
        val scroll = android.widget.ScrollView(this)
        scroll.addView(body)
        sheet.addView(scroll, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dpi(420f)
        ))
        showOverlay(sheet)
    }

    private fun openSectorSheet() {
        val p = Theme.p
        val sheet = sheetContent("Sectors", "Pick one or more \u00B7 ${Atlas.cats.size} in the atlas")
        val body = vbox()
        Atlas.groups.forEach { g ->
            val head = hbox()
            head.setPadding(dpi(2f), dpi(16f), 0, dpi(8f))
            head.addView(iconView(Atlas.groupIcon(g), 17f, Atlas.colorOf(g.sectors.first())))
            head.addView(tv(g.label, 13.5f, p.ink, bold = true).apply { setPadding(dpi(8f), 0, 0, 0) })
            body.addView(head)

            var i = 0
            val list = g.sectors
            while (i < list.size) {
                val row = hbox()
                row.gravity = Gravity.TOP
                for (k in 0 until 2) {
                    if (i + k >= list.size) break
                    val tile = sectorTile(list[i + k])
                    val lp = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    if (k == 0) lp.rightMargin = dpi(8f) else lp.leftMargin = dpi(8f)
                    row.addView(tile, lp)
                }
                if (list.size - i == 1) {
                    row.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f).apply { leftMargin = dpi(8f) })
                }
                row.setPadding(0, 0, 0, dpi(8f))
                body.addView(row)
                i += 2
            }
        }
        val scroll = android.widget.ScrollView(this)
        scroll.addView(body)
        sheet.addView(scroll, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dpi(460f)
        ))
        showOverlay(sheet)
    }

    private fun sectorTile(cat: String): View {
        val p = Theme.p
        val on = App.cats.contains(cat)
        val color = Atlas.colorOf(cat)
        val tile = hbox()
        tile.setPadding(dpi(10f), dpi(10f), dpi(10f), dpi(10f))
        tile.background = if (on) round(p.alpha(color, 0.16f), 16f, 1.4f, p.alpha(color, 0.55f))
        else glass(16f, fill = p.chip, border = p.line)
        tile.addView(iconTile(Atlas.iconOf(cat), color, 36f))
        val text = vbox()
        text.setPadding(dpi(9f), 0, 0, 0)
        text.addView(tv(Atlas.catLabel(cat), 11.5f, if (on) color else p.ink, medium = true).apply {
            ellipsize(2)
        })
        text.addView(tv("${Atlas.items.count { it.cat == cat }}", 10f, p.mute))
        tile.addView(text, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        tile.isClickable = true
        tile.pressable()
        tile.setOnClickListener {
            if (App.cats.contains(cat)) App.cats.remove(cat) else App.cats.add(cat)
            hideOverlay()
            refresh(false)
        }
        return tile
    }

    /** Opens a drill-down inside the dashboard, with a map button for that slice. */
    fun showSectorSheet(cat: String) {
        val items = Atlas.items.filter { it.cat == cat }
        showSection(
            Atlas.catLabel(cat),
            "${items.size} projects \u00B7 ${Atlas.groupOf(cat)?.label ?: ""}",
            items
        ) {
            App.cats.clear(); App.cats.add(cat)
            App.stateFilter = null
            setView("map")
            refresh(true)
        }
    }

    fun showStateSheet(state: String) {
        val items = Atlas.items.filter { it.state == state }
        showSection(state, "${items.size} projects in this state", items) {
            App.cats.clear()
            App.stateFilter = state
            setView("map")
            refresh(true)
        }
    }

    private fun showSection(title: String, subtitle: String, items: List<Item>, onMap: () -> Unit) {
        section.removeAllViews()
        section.addView(SectionScreen(this, title, subtitle, items, onMap).build(),
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
            ))
        section.visibility = View.VISIBLE
    }

    fun closeSection() {
        section.animate().alpha(0f).setDuration(160).withEndAction {
            section.visibility = View.GONE
            section.alpha = 1f
            section.removeAllViews()
        }.start()
    }

    fun showItemSheet(item: Item) = showDetail(item, false)

    private fun showListSheet(title: String, sub: String, items: List<Item>) {
        val p = Theme.p
        val sheet = sheetContent(title, sub)
        val body = vbox()
        items.take(60).forEach { item ->
            val row = hbox()
            row.setPadding(dpi(2f), dpi(10f), dpi(2f), dpi(10f))
            row.minimumHeight = dpi(Sp.row)
            row.addView(iconTile(Atlas.iconOf(item.cat), Atlas.colorOf(item.cat), 38f))
            val col = vbox()
            col.setPadding(dpi(12f), 0, 0, 0)
            col.addView(tv(item.n, 13f, p.ink, medium = true).apply { ellipsize(1) })
            col.addView(tv(shortStatus(item.st) + " \u00B7 " + item.state, 10.5f, p.mute)
                .apply { setPadding(0, dpi(3f), 0, 0) })
            row.addView(col, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            row.isClickable = true
            row.pressable()
            row.setOnClickListener { showDetail(item, false) }
            body.addView(row)
        }
        val scroll = CappedScrollView(this, (container.height * 0.66f).toInt())
        scroll.addView(body)
        sheet.addView(scroll, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ))
        showOverlay(sheet)
    }

    private fun showOverlay(sheet: View) {
        overlay.removeAllViews()
        overlay.visibility = View.VISIBLE
        val scrim = View(this).apply {
            setBackgroundColor(Color.argb(if (Theme.p.dark) 170 else 105, 8, 12, 22))
            alpha = 0f
            isClickable = true
            setOnClickListener { hideOverlay() }
        }
        overlay.addView(scrim, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
        ))
        overlay.addView(sheet, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply {
            gravity = Gravity.BOTTOM
            leftMargin = dpi(8f); rightMargin = dpi(8f); bottomMargin = dpi(8f)
        })
        scrim.animate().alpha(1f).setDuration(200).start()
        sheet.translationY = dpi(40f).toFloat()
        sheet.alpha = 0f
        sheet.animate().translationY(0f).alpha(1f).setDuration(260).setInterpolator(easeOut).start()
    }

    private fun hideOverlay() {
        if (overlay.visibility != View.VISIBLE) return
        overlay.animate().alpha(0f).setDuration(160).withEndAction {
            overlay.visibility = View.GONE
            overlay.alpha = 1f
            overlay.removeAllViews()
        }.start()
    }

    // ---------------------------------------------------------------- data

    private fun refresh(fit: Boolean) {
        results = App.filtered()
        val signature = App.statuses.sorted().joinToString(",") + "|" + App.cats.sorted().joinToString(",") +
                "|" + (App.stateFilter ?: "") + "|" + App.query
        val changed = signature != lastSignature
        lastSignature = signature

        panelAdapter.items = results
        panelAdapter.notifyDataSetChanged()
        countView.text = "${results.size} of ${Atlas.items.size} projects"
        map.setData(results, App.stateCounts(results), animate = changed && lastSignature.isEmpty().not())
        buildStatusSeg()
        buildScopeRow()
        buildActionRow()
        (bottomBar.getChildAt(1) as? LinearLayout)?.findViewWithTag<TextView>("count")?.text = results.size.toString()
        if (fit) map.post { map.fitItems(results) }
    }

    // ---------------------------------------------------------------- detail

    private fun showDetail(item: Item, full: Boolean = false) {
        val p = Theme.p
        val sheet = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = glass(Sp.radiusL, fill = p.solid)
            lift(22f, Sp.radiusL)
            setPadding(dpi(Sp.page), dpi(16f), dpi(Sp.page), dpi(20f))
        }

        val head = hbox()
        head.addView(iconTile(Atlas.iconOf(item.cat), Atlas.colorOf(item.cat), 44f))
        val t = vbox()
        t.setPadding(dpi(12f), 0, 0, 0)
        t.addView(tv(item.n, 15.5f, p.ink, bold = true).apply { ellipsize(if (full) 3 else 2) })
        t.addView(tv("${Atlas.catLabel(item.cat)} \u00B7 ${item.state}", 11f, p.mute).apply {
            setPadding(0, dpi(3f), 0, 0)
        })
        head.addView(t, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        val close = iconView("x", 18f, p.mute)
        close.isClickable = true
        close.pressable()
        close.setOnClickListener { hideOverlay() }
        head.addView(close)
        head.isClickable = true
        head.setOnClickListener { showDetail(item, !full) }
        sheet.addView(head)

        val body = vbox()
        val tags = hbox()
        tags.setPadding(0, dpi(14f), 0, 0)
        tags.addView(pill(shortStatus(item.st), p.status(item.st)))
        val catPill = pill(Atlas.catLabel(item.cat), Atlas.colorOf(item.cat))
        val klp = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )
        klp.leftMargin = dpi(8f)
        tags.addView(catPill, klp)
        body.addView(tags)

        body.addView(tv(item.d, 13f, p.mute).apply {
            setPadding(0, dpi(14f), 0, 0)
            if (!full) ellipsize(4)
            setLineSpacing(dpi(4f).toFloat(), 1f)
        })
        item.f.take(if (full) 6 else 3).forEach { fact ->
            body.addView(tv("\u00B7 $fact", 11.5f, p.ink).apply { setPadding(0, dpi(8f), 0, 0) })
        }

        if (full) {
            body.addView(divider())
            body.addView(tv("Location", 11f, p.mute, medium = true))
            body.addView(tv("%.2f\u00B0 N, %.2f\u00B0 E".format(item.lat, item.lon), 12.5f, p.ink).apply {
                setPadding(0, dpi(6f), 0, 0)
            })
            body.addView(divider())
            body.addView(tv("Nearby", 11f, p.mute, medium = true))
            Atlas.items.filter { it.id != item.id }
                .map { it to Atlas.haversineKm(item.lat, item.lon, it.lat, it.lon) }
                .filter { it.second <= 150 }.sortedBy { it.second }.take(5)
                .forEach { (other, km) ->
                    val row = hbox()
                    row.setPadding(0, dpi(10f), 0, dpi(10f))
                    row.addView(iconTile(Atlas.iconOf(other.cat), Atlas.colorOf(other.cat), 30f))
                    val tt = vbox()
                    tt.setPadding(dpi(9f), 0, 0, 0)
                    tt.addView(tv(other.n, 12.5f, p.ink, medium = true).apply { ellipsize(1) })
                    tt.addView(tv("${Atlas.catLabel(other.cat)} \u00B7 ${km.toInt()} km", 10f, p.mute))
                    row.addView(tt, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
                    row.isClickable = true
                    row.pressable()
                    row.setOnClickListener { showDetail(other, false) }
                    body.addView(row)
                }
        }

        val focus = hbox()
        focus.setPadding(0, dpi(16f), 0, 0)
        focus.addView(iconView("arrow-up-right", 15f, p.acc).apply {
            (layoutParams as LinearLayout.LayoutParams).rightMargin = dpi(8f)
        })
        focus.addView(tv("Centre on the map", 13f, p.acc, medium = true))
        focus.isClickable = true
        focus.pressable()
        focus.setOnClickListener { map.focus(item, 16000.0); hideOverlay() }
        if (!full) body.addView(focus)

        if (full) {
            val scroll = android.widget.ScrollView(this)
            scroll.addView(body)
            sheet.addView(scroll, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
            ))
        } else {
            sheet.addView(body)
        }

        val scrim = View(this).apply {
            setBackgroundColor(Color.argb(if (Theme.p.dark) 170 else 105, 8, 12, 22))
            alpha = 0f
            isClickable = true
            setOnClickListener { hideOverlay() }
        }
        overlay.removeAllViews()
        overlay.visibility = View.VISIBLE
        overlay.addView(scrim, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
        ))
        if (full) {
            val cta = tv("Centre on the map", 13.5f, Color.WHITE, bold = true)
            cta.gravity = Gravity.CENTER
            cta.background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR, intArrayOf(p.acc, p.acc2)
            ).apply { cornerRadius = dpi(999f).toFloat() }
            cta.setPadding(0, dpi(15f), 0, dpi(15f))
            cta.isClickable = true
            cta.pressable()
            cta.lift(10f, 999f)
            cta.setOnClickListener { map.focus(item, 16000.0); hideOverlay() }
            sheet.addView(cta, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dpi(12f) })
        }

        overlay.addView(sheet, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            if (full) (container.height * 0.9f).toInt() else ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply {
            gravity = Gravity.BOTTOM
            leftMargin = dpi(if (full) 0f else 8f); rightMargin = dpi(if (full) 0f else 8f)
            bottomMargin = dpi(if (full) 0f else 8f)
        })
        scrim.animate().alpha(1f).setDuration(200).start()
        sheet.translationY = dpi(if (full) 80f else 40f).toFloat()
        sheet.alpha = 0f
        sheet.animate().translationY(0f).alpha(1f).setDuration(280).setInterpolator(easeOut).start()
        map.setSelected(item.id)
    }

    override fun onMarkerTap(item: Item) = showDetail(item)

    override fun onStateTap(name: String) {
        App.stateFilter = if (App.stateFilter == name) null else name
        refresh(false)
    }

    fun openItem(item: Item) {
        setView("map")
        map.post {
            map.focus(item, 16000.0)
            showDetail(item)
        }
    }

    fun openFromList(item: Item) {
        map.focus(item, 16000.0)
        showDetail(item)
    }

    fun setView(v: String, animate: Boolean = true) {
        App.view = v
        paintMapButton()
        if (v == "dash") {
            dash.removeAllViews()
            dash.addView(DashboardScreen(this, 0).build(), FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
            ))
            dash.visibility = View.VISIBLE
            if (animate) {
                dash.alpha = 0f
                dash.animate().alpha(1f).setDuration(220).start()
            }
            bottomBar.visibility = View.GONE
            chrome.visibility = View.GONE
            if (panelOpen) closePanel()
        } else {
            dash.visibility = View.GONE
            dash.removeAllViews()
            chrome.visibility = View.VISIBLE
            bottomBar.visibility = if (panelOpen) View.GONE else View.VISIBLE
        }
    }

    // test hooks
    fun openFiltersForTest() = openPanel()
    fun expandFiltersForTest() = expandPanel(true)
    fun closeFiltersForTest() = closePanel()
    fun openDetailForTest(item: Item) = showDetail(item, false)
    fun openDetailFullForTest(item: Item) = showDetail(item, true)
    fun hideOverlayForTest() = hideOverlay()

    private fun rebuild() {
        applySystemBars()
        val old = container.getChildAt(0)
        container.addView(buildShell(), 0)
        splash?.bringToFront()
        val fresh = container.getChildAt(0)
        fresh.alpha = 0f
        fresh.animate().alpha(1f).setDuration(240).start()
        container.removeView(old)
    }

    override fun onBackPressed() {
        if (section.visibility == View.VISIBLE) { closeSection(); return }
        if (overlay.visibility == View.VISIBLE) { hideOverlay(); return }
        if (panelOpen) { closePanel(); return }
        if (App.view == "dash") { super.onBackPressed(); return }
        setView("dash")
    }
}

/** List row used by the panel. */
class RowAdapter(private val act: MainActivity) : BaseAdapter() {

    var items: List<Item> = emptyList()

    override fun getCount(): Int = items.size
    override fun getItem(position: Int): Any = items[position]
    override fun getItemId(position: Int): Long = position.toLong()

    override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
        val p = Theme.p
        val item = items[position]
        val row = act.hbox()
        row.setPadding(act.dpi(Sp.page), act.dpi(10f), act.dpi(Sp.page), act.dpi(10f))
        row.minimumHeight = act.dpi(Sp.row)
        row.addView(act.iconTile(Atlas.iconOf(item.cat), Atlas.colorOf(item.cat), 38f))
        val col = act.vbox()
        col.setPadding(act.dpi(12f), 0, 0, 0)
        col.addView(act.tv(item.n, 13f, p.ink, medium = true).apply { ellipsize(1) })
        col.addView(act.tv("${Atlas.catLabel(item.cat)} \u00B7 ${item.state}", 10.5f, p.mute)
            .apply { setPadding(0, act.dpi(3f), 0, 0) })
        row.addView(col, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        row.addView(act.pill(act.shortStatusLabel(item.st), Atlas.statusColor(item.st)))
        row.isClickable = true
        row.setOnClickListener { act.openFromList(item) }
        return row
    }
}
