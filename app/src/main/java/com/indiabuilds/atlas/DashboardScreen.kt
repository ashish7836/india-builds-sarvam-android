package com.indiabuilds.atlas

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView

/** The dashboard sheet: hero, live stats and nine sections, built from the atlas data. */
class DashboardScreen(private val act: MainActivity, private val topInset: Int = 0) {

    private val ctx: Context get() = act
    private var section = "over"
    private lateinit var content: LinearLayout
    private lateinit var chips: ChipStrip

    private val sections = listOf(
        "over" to "Overview",
        "sect" to "All sectors",
        "def" to "Defence",
        "tech" to "Tech radar",
        "pipe" to "Pipeline",
        "city" to "Cities",
        "energy" to "Energy",
        "prog" to "Programmes",
        "global" to "Global"
    )

    private val defCats = listOf("def", "aero", "ship", "space")
    private val deepCats = listOf("semi", "ai", "quantum", "bio", "digital", "science", "tele", "nextgen", "robot", "adv", "cyber", "geo", "xr", "health")
    private val pipeCats = listOf("air", "port", "hsr", "rrts", "rail", "metro", "road")
    private val cityCats = listOf("city", "tech", "corr", "tex", "ev", "fin", "logi")
    private val energyCats = listOf("energy", "h2", "nuc", "mine", "water", "climate", "agri")

    fun build(): View {
        val p = Theme.p
        val root = FrameLayout(ctx)
        root.setBackgroundColor(p.bg)
        root.addView(AuroraView(ctx).apply { intensity = if (p.dark) 1f else 0.55f },
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))

        // everything scrolls together, hero included
        val col = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, ctx.dpi(10f), 0, 0)
        }
        col.addView(header())
        col.addView(hero())

        chips = ctx.chipStrip()
        chips.setPadding(ctx.dpi(Sp.page), ctx.dpi(16f), ctx.dpi(Sp.page), ctx.dpi(8f))
        col.addView(chips)

        content = ctx.vbox()
        col.addView(content)

        val scroll = ScrollView(ctx)
        scroll.isFillViewport = true
        scroll.addView(col)
        root.addView(scroll, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
        ))
        paintChips()
        render()
        return root
    }

    /** The app bar lives inside the scroll, so it moves with the content. */
    private fun header(): View {
        val p = Theme.p
        val row = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(ctx.dpi(Sp.page), ctx.dpi(4f), ctx.dpi(Sp.page), ctx.dpi(12f))
        }
        row.addView(act.logoMark(40f), LinearLayout.LayoutParams(ctx.dpi(40f), ctx.dpi(40f)))
        row.addView(View(ctx), LinearLayout.LayoutParams(0, 1, 1f))

        val mapBtn = ctx.iconButton("map-2", 44f, 20f, p.ink) { act.toggleView() }
        row.addView(mapBtn, LinearLayout.LayoutParams(ctx.dpi(44f), ctx.dpi(44f)))
        val themeBtn = ctx.iconButton(if (p.dark) "sun-high" else "moon", 44f, 20f, p.ink) {
            act.toggleTheme()
        }
        row.addView(themeBtn, LinearLayout.LayoutParams(ctx.dpi(44f), ctx.dpi(44f)).apply {
            leftMargin = ctx.dpi(8f)
        })
        return row
    }

    private fun hero(): View {
        val p = Theme.p
        val card = FrameLayout(ctx)
        card.background = GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(p.alpha(p.acc, if (p.dark) 0.26f else 0.16f), p.alpha(p.acc2, if (p.dark) 0.16f else 0.10f), p.alpha(p.ink, 0.02f))
        ).apply {
            cornerRadius = ctx.dpi(Sp.radiusL).toFloat()
            setStroke(ctx.dpi(1f), p.alpha(p.acc, 0.30f))
        }
        card.lift(14f, Sp.radiusL)
        card.clipToOutline = true
        card.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { leftMargin = ctx.dpi(Sp.page); rightMargin = ctx.dpi(Sp.page) }

        val inner = ctx.vbox()
        inner.setPadding(ctx.dpi(20f), ctx.dpi(18f), ctx.dpi(20f), ctx.dpi(18f))

        val kicker = ctx.hbox()
        kicker.addView(ctx.iconView("world", 14f, p.mute).apply {
            (layoutParams as LinearLayout.LayoutParams).rightMargin = ctx.dpi(7f)
        })
        kicker.addView(ctx.tv(
            "${Atlas.items.size} PROJECTS \u00B7 ${Atlas.asOf.uppercase()}", 9.5f, p.mute, medium = true
        ).apply { letterSpacing = 0.1f })
        inner.addView(kicker)

        inner.addView(ctx.tv("India, by\nthe numbers", 30f, p.ink, bold = true).apply {
            setPadding(0, ctx.dpi(10f), 0, 0)
            setLineSpacing(ctx.dpi(1f).toFloat(), 1f)
            gradientText(p.ink, p.mix(p.ink, p.acc2, 0.7f))
        })

        val stats = ctx.hbox()
        stats.setPadding(0, ctx.dpi(16f), 0, 0)
        val defs = listOf(
            Atlas.items.size.toString() to "projects",
            Atlas.items.count { it.st == "op" }.toString() to "operational",
            Atlas.routes.size.toString() to "corridors",
            Atlas.cats.size.toString() to "sectors"
        )
        defs.forEachIndexed { i, (v, l) ->
            val cell = ctx.vbox()
            val num = ctx.tv(v, 18f, p.ink, bold = true)
            num.countUp(v.toIntOrNull() ?: 0, delay = 120L + i * 70L)
            cell.addView(num)
            cell.addView(ctx.tv(l, 9.5f, p.mute))
            stats.addView(cell, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        }
        inner.addView(stats)
        card.addView(inner)

        return card
    }

    private fun paintChips() {
        chips.removeAllViews()
        sections.forEach { (key, label) ->
            chips.addView(ctx.chip(label, key == section) { section = key; paintChips(); render() })
        }
    }

    private fun render() {
        content.removeAllViews()
        content.setPadding(0, 0, 0, ctx.dpi(30f))
        when (section) {
            "over" -> overview()
            "sect" -> sectorGrid()
            "def" -> cardList(defCats, "Defence, aerospace, space & shipbuilding",
                "Procurement, platforms and yards \u2014 the strategic core of the atlas.")
            "tech" -> radar(deepCats, "Deep tech", "Semiconductors to quantum, by how far each has got.")
            "pipe" -> radar(pipeCats, "Infrastructure pipeline", "Airports, ports, rail, metro and roads by stage.")
            "city" -> cardList(cityCats, "Cities, industry & corridors",
                "Greenfield cities, corridors, textile parks and industrial clusters.")
            "energy" -> cardList(energyCats, "Energy & resources", "Power, hydrogen, nuclear, minerals and water.")
            "prog" -> programmes()
            "global" -> partners()
        }
        content.animateIn(delay = 30, fromY = 12f)
    }

    private fun block(v: View): View {
        val wrap = ctx.vbox()
        wrap.setPadding(ctx.dpi(Sp.page), 0, ctx.dpi(Sp.page), ctx.dpi(Sp.gap))
        wrap.addView(v)
        return wrap
    }

    private fun sectionTitle(title: String, sub: String) {
        val box = ctx.vbox()
        box.setPadding(ctx.dpi(Sp.page), ctx.dpi(Sp.gapL), ctx.dpi(Sp.page), ctx.dpi(Sp.gap))
        box.addView(ctx.tv(title, 19f, Theme.p.ink, bold = true))
        box.addView(ctx.tv(sub, 12f, Theme.p.mute).apply { setPadding(0, ctx.dpi(5f), 0, 0) })
        content.addView(box)
    }

    // ------------------------------------------------------------ overview

    private fun overview() {
        val p = Theme.p
        val items = Atlas.items
        sectionTitle("Overview", "Every entry in the atlas \u00B7 data as of ${Atlas.asOf}")

        val kpiRow = ctx.hbox()
        kpiRow.setPadding(ctx.dpi(Sp.page), 0, ctx.dpi(Sp.page), ctx.dpi(Sp.gap))
        val kpis = listOf(
            Triple(items.size.toString(), "Projects", p.acc),
            Triple(items.count { it.st == "op" }.toString(), "Operational", p.op),
            Triple(items.count { it.st == "uc" }.toString(), "Building", p.uc)
        )
        kpis.forEachIndexed { i, (v, l, c) ->
            val card = ctx.card(14f, 18f)
            card.addView(ctx.iconTile(
                if (i == 0) "world" else if (i == 1) "stack-2" else "crane", c, 40f
            ))
            val num = ctx.tv(v, 24f, c, bold = true)
            num.countUp(v.toIntOrNull() ?: 0, delay = 60L * i)
            num.setPadding(0, ctx.dpi(10f), 0, 0)
            card.addView(num)
            card.addView(ctx.tv(l, 11f, p.mute))
            val lp = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            if (i > 0) lp.leftMargin = ctx.dpi(Sp.gap)
            kpiRow.addView(card, lp)
        }
        content.addView(kpiRow)

        val statusCard = ctx.card(16f, 20f)
        statusCard.addView(ctx.tv("Status mix", 14f, p.ink, bold = true))
        val row = ctx.hbox()
        row.setPadding(0, ctx.dpi(12f), 0, 0)
        val donut = DonutView(ctx)
        donut.segments = Atlas.statusKeys.map { k -> items.count { it.st == k } to p.status(k) }
        donut.centerTop = items.size.toString()
        donut.centerBottom = "projects"
        row.addView(donut, LinearLayout.LayoutParams(ctx.dpi(124f), ctx.dpi(124f)))
        val legend = ctx.vbox()
        legend.setPadding(ctx.dpi(16f), 0, 0, 0)
        Atlas.statusKeys.forEach { k ->
            val line = ctx.hbox()
            line.setPadding(0, ctx.dpi(6f), 0, ctx.dpi(6f))
            line.addView(ctx.dot(p.status(k), 9f))
            line.addView(ctx.tv(Atlas.st[k] ?: k, 11f, p.mute), LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
            ))
            line.addView(ctx.tv(items.count { it.st == k }.toString(), 12.5f, p.ink, bold = true))
            legend.addView(line)
        }
        row.addView(legend, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        statusCard.addView(row)
        content.addView(block(statusCard))

        // biggest sectors
        val secCard = ctx.card(16f, 20f)
        secCard.addView(ctx.tv("Biggest sectors", 14f, p.ink, bold = true))
        val counts = items.groupingBy { it.cat }.eachCount().entries.sortedByDescending { it.value }.take(6)
        val max = counts.firstOrNull()?.value ?: 1
        counts.forEach { e ->
            val line = ctx.hbox()
            line.setPadding(0, ctx.dpi(8f), 0, ctx.dpi(8f))
            line.addView(ctx.iconTile(Atlas.iconOf(e.key), Atlas.colorOf(e.key), 32f))
            val col = ctx.vbox()
            col.setPadding(ctx.dpi(10f), 0, 0, 0)
            col.addView(ctx.tv(Atlas.catLabel(e.key), 12f, p.ink, medium = true))
            val bar = BarTrack(ctx)
            bar.color = Atlas.colorOf(e.key)
            bar.target = e.value.toFloat() / max
            col.addView(bar, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ctx.dpi(5f)
            ).apply { topMargin = ctx.dpi(6f) })
            line.addView(col, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            line.addView(ctx.tv(" ${e.value}", 12f, p.ink, bold = true))
            line.isClickable = true
            line.pressable()
            line.setOnClickListener {
                act.showSectorSheet(e.key)
            }
            secCard.addView(line)
        }
        content.addView(block(secCard))

        // states
        val stCard = ctx.card(16f, 20f)
        stCard.addView(ctx.tv("Where it is happening", 14f, p.ink, bold = true))
        val states = items.filter { it.state != "Multi-state" }
            .groupingBy { it.state }.eachCount().entries.sortedByDescending { it.value }.take(8)
        val smax = states.firstOrNull()?.value ?: 1
        states.forEach { e ->
            val line = ctx.hbox()
            line.setPadding(0, ctx.dpi(7f), 0, ctx.dpi(7f))
            line.addView(ctx.tv(e.key, 12f, p.mute), LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
            ))
            val bar = BarTrack(ctx)
            bar.color = p.acc
            bar.target = e.value.toFloat() / smax
            line.addView(bar, LinearLayout.LayoutParams(ctx.dpi(64f), ctx.dpi(6f)))
            line.addView(ctx.tv(" ${e.value}", 12f, p.ink, bold = true))
            line.isClickable = true
            line.pressable()
            line.setOnClickListener {
                act.showStateSheet(e.key)
            }
            stCard.addView(line)
        }
        content.addView(block(stCard))
    }

    // ------------------------------------------------------------ sectors

    private fun sectorGrid() {
        val p = Theme.p
        sectionTitle("All ${Atlas.cats.size} sectors", "Tap a sector to open it on the map.")
        Atlas.groups.forEach { g ->
            val head = ctx.hbox()
            head.setPadding(ctx.dpi(Sp.page), ctx.dpi(Sp.gapL), ctx.dpi(Sp.page), ctx.dpi(Sp.gap))
            head.addView(ctx.iconView(Atlas.groupIcon(g), 16f, Atlas.colorOf(g.sectors.first())))
            head.addView(ctx.tv(g.label, 13f, p.ink, bold = true).apply { setPadding(ctx.dpi(8f), 0, 0, 0) })
            content.addView(head)

            val grid = ctx.vbox()
            grid.setPadding(ctx.dpi(Sp.page), 0, ctx.dpi(Sp.page), 0)
            var i = 0
            val list = g.sectors
            while (i < list.size) {
                val row = ctx.hbox()
                row.gravity = Gravity.TOP
                for (k in 0 until 2) {
                    if (i + k >= list.size) break
                    val tile = sectorTile(list[i + k])
                    val lp = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    if (k == 0) lp.rightMargin = ctx.dpi(Sp.gap / 2) else lp.leftMargin = ctx.dpi(Sp.gap / 2)
                    row.addView(tile, lp)
                }
                if (list.size - i == 1) {
                    row.addView(View(ctx), LinearLayout.LayoutParams(0, 1, 1f).apply { leftMargin = ctx.dpi(Sp.gap / 2) })
                }
                row.setPadding(0, 0, 0, ctx.dpi(Sp.gap))
                grid.addView(row)
                i += 2
            }
            content.addView(grid)
        }
    }

    private fun sectorTile(cat: String): View {
        val p = Theme.p
        val list = Atlas.items.filter { it.cat == cat }
        val color = Atlas.colorOf(cat)
        val tile = ctx.card(12f, 18f)
        tile.background = ctx.glass(18f, fill = p.alpha(color, if (p.dark) 0.10f else 0.07f), border = p.alpha(color, 0.26f))
        tile.isClickable = true
        tile.pressable()
        tile.setOnClickListener { act.showSectorSheet(cat) }
        val top = ctx.hbox()
        top.addView(ctx.iconTile(Atlas.iconOf(cat), color, 34f))
        val name = ctx.tv(Atlas.catLabel(cat), 11.5f, p.ink, bold = true)
        name.ellipsize(2)
        top.addView(name, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            .apply { leftMargin = ctx.dpi(9f) })
        tile.addView(top)
        tile.addView(ctx.tv("${list.size} projects", 10f, p.mute).apply { setPadding(0, ctx.dpi(8f), 0, 0) })
        val bar = MixBar(ctx)
        bar.parts = Atlas.statusKeys.map { k -> list.count { it.st == k } to p.status(k) }
        tile.addView(bar, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ctx.dpi(5f)
        ).apply { topMargin = ctx.dpi(7f) })
        return tile
    }

    // ------------------------------------------------------------ lists

    private fun cardList(cats: List<String>, title: String, sub: String) {
        val list = Atlas.items.filter { it.cat in cats }
        sectionTitle(title, "$sub  ${list.size} entries.")
        list.forEach { item -> content.addView(block(itemCard(item))) }
    }

    private fun itemCard(item: Item): View {
        val p = Theme.p
        val color = Atlas.colorOf(item.cat)
        val card = ctx.card(14f, 20f)
        card.isClickable = true
        card.pressable()
        card.setOnClickListener { act.showItemSheet(item) }

        val head = ctx.hbox()
        head.addView(ctx.iconTile(Atlas.iconOf(item.cat), color, 44f))
        val t = ctx.vbox()
        t.setPadding(ctx.dpi(12f), 0, 0, 0)
        t.addView(ctx.tv(item.n, 13.5f, p.ink, bold = true).apply { ellipsize(2) })
        t.addView(ctx.tv("${Atlas.catLabel(item.cat)} \u00B7 ${item.state}", 10.5f, p.mute).apply {
            setPadding(0, ctx.dpi(3f), 0, 0)
        })
        head.addView(t, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        card.addView(head)

        card.addView(ctx.tv(item.d, 11.5f, p.mute).apply {
            setPadding(0, ctx.dpi(10f), 0, 0)
            ellipsize(3)
            setLineSpacing(ctx.dpi(3f).toFloat(), 1f)
        })
        item.f.take(2).forEach {
            card.addView(ctx.tv("\u00B7 $it", 10.5f, p.ink).apply { setPadding(0, ctx.dpi(6f), 0, 0) })
        }
        val foot = ctx.hbox()
        foot.setPadding(0, ctx.dpi(10f), 0, 0)
        foot.addView(ctx.pill(act.shortStatusLabel(item.st), p.status(item.st)))
        card.addView(foot)
        return card
    }

    // ------------------------------------------------------------ programmes & partners

    private fun programmes() {
        val p = Theme.p
        sectionTitle("National programmes", "Schemes with no single site \u00B7 ${Atlas.programmes.size} entries.")
        Atlas.programmes.forEach { prog ->
            val card = ctx.card(14f, 20f)
            val head = ctx.hbox()
            head.addView(ctx.iconTile("flag-3", p.acc2, 40f))
            head.addView(ctx.tv(prog.n, 13f, p.ink, bold = true), LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
            ).apply { leftMargin = ctx.dpi(11f) })
            card.addView(head)
            card.addView(ctx.tv(prog.d, 11.5f, p.mute).apply {
                setPadding(0, ctx.dpi(9f), 0, 0)
                setLineSpacing(ctx.dpi(3f).toFloat(), 1f)
            })
            prog.f.take(3).forEach {
                card.addView(ctx.tv("\u00B7 $it", 10.5f, p.ink).apply { setPadding(0, ctx.dpi(5f), 0, 0) })
            }
            content.addView(block(card))
        }
    }

    private fun partners() {
        val p = Theme.p
        sectionTitle("Global offers", "Co-development and technology transfer \u00B7 ${Atlas.partners.size} offers.")
        Atlas.partners.forEach { pt ->
            val color = Atlas.colorOf(pt.cat)
            val card = ctx.card(14f, 20f)
            val head = ctx.hbox()
            head.addView(ctx.iconTile("world", color, 44f))
            val t = ctx.vbox()
            t.setPadding(ctx.dpi(12f), 0, 0, 0)
            t.addView(ctx.tv(pt.org, 13f, p.ink, bold = true).apply { ellipsize(2) })
            t.addView(ctx.tv("${pt.co} \u00B7 ${pt.area}", 10.5f, p.mute))
            head.addView(t, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            card.addView(head)
            card.addView(ctx.tv(pt.d, 11.5f, p.mute).apply {
                setPadding(0, ctx.dpi(9f), 0, 0)
                ellipsize(3)
                setLineSpacing(ctx.dpi(3f).toFloat(), 1f)
            })
            val foot = ctx.hbox()
            foot.setPadding(0, ctx.dpi(10f), 0, 0)
            foot.addView(ctx.pill(act.shortStatusLabel(pt.st), p.status(pt.st)))
            card.addView(foot)
            content.addView(block(card))
        }
    }

    // ------------------------------------------------------------ radar / pipeline

    private fun radar(cats: List<String>, title: String, sub: String) {
        val p = Theme.p
        val list = Atlas.items.filter { it.cat in cats }
        sectionTitle(title, "$sub  ${list.size} entries.")
        val cols = listOf(
            Triple("op", "Present", list.filter { it.st == "op" }),
            Triple("uc", "Being built", list.filter { it.st == "uc" || it.st == "part" }),
            Triple("prop", "Proposed", list.filter { it.st == "prop" })
        )
        cols.forEach { (key, label, arr) ->
            val head = ctx.hbox()
            head.setPadding(ctx.dpi(Sp.page), ctx.dpi(Sp.gapL), ctx.dpi(Sp.page), ctx.dpi(Sp.gap))
            head.addView(ctx.dot(p.status(key), 9f))
            head.addView(ctx.tv(label, 13f, p.ink, bold = true))
            head.addView(ctx.tv("  ${arr.size}", 11f, p.mute))
            content.addView(head)
            if (arr.isEmpty()) {
                content.addView(block(ctx.tv("Nothing here yet.", 11.5f, p.mute)))
            } else {
                arr.forEach { item ->
                    val row = ctx.hbox()
                    row.setPadding(ctx.dpi(12f), ctx.dpi(11f), ctx.dpi(12f), ctx.dpi(11f))
                    row.background = ctx.glass(16f)
                    row.addView(ctx.iconTile(Atlas.iconOf(item.cat), Atlas.colorOf(item.cat), 34f))
                    val t = ctx.vbox()
                    t.setPadding(ctx.dpi(10f), 0, 0, 0)
                    t.addView(ctx.tv(item.n, 12f, p.ink, medium = true).apply { ellipsize(1) })
                    t.addView(ctx.tv("${Atlas.catLabel(item.cat)} \u00B7 ${item.state}", 10f, p.mute))
                    row.addView(t, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
                    row.isClickable = true
                    row.pressable()
                    row.setOnClickListener { act.showItemSheet(item) }
                    content.addView(block(row))
                }
            }
        }
    }
}
