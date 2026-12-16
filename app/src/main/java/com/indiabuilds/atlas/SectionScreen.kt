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
import android.widget.TextView

/**
 * A drill-down inside the dashboard: the cards for one sector, state or programme,
 * with a map button pinned bottom-right that jumps to that slice on the map.
 */
class SectionScreen(
    private val act: MainActivity,
    private val title: String,
    private val subtitle: String,
    private val items: List<Item>,
    private val onMap: () -> Unit
) {

    private val ctx: Context get() = act

    fun build(): View {
        val p = Theme.p
        val root = FrameLayout(ctx)
        root.setBackgroundColor(p.bg)

        val col = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, act.topInset(), 0, ctx.dpi(96f))
        }

        // header
        val head = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(ctx.dpi(Sp.page), ctx.dpi(12f), ctx.dpi(Sp.page), ctx.dpi(8f))
        }
        val back = ctx.iconButton("arrow-left", 42f, 20f, p.ink) { act.closeSection() }
        head.addView(back)
        val titles = ctx.vbox()
        titles.setPadding(ctx.dpi(12f), 0, 0, 0)
        titles.addView(ctx.tv(title, 19f, p.ink, bold = true).apply { ellipsize(1) })
        titles.addView(ctx.tv(subtitle, 11.5f, p.mute))
        head.addView(titles, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        col.addView(head)

        // cards
        items.forEachIndexed { index, item ->
            val wrap = ctx.vbox()
            wrap.setPadding(ctx.dpi(Sp.page), 0, ctx.dpi(Sp.page), ctx.dpi(Sp.gap))
            wrap.addView(card(item))
            if (index < 8) wrap.animateIn(delay = 30L * index, fromY = 10f)
            col.addView(wrap)
        }
        if (items.isEmpty()) {
            val empty = ctx.tv("Nothing here yet.", 12.5f, p.mute)
            empty.setPadding(ctx.dpi(Sp.page), ctx.dpi(24f), 0, 0)
            col.addView(empty)
        }

        val scroll = ScrollView(ctx)
        scroll.isFillViewport = true
        scroll.addView(col)
        root.addView(scroll, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
        ))

        // map button, bottom right
        val fab = FrameLayout(ctx)
        fab.background = GradientDrawable(
            GradientDrawable.Orientation.TL_BR, intArrayOf(p.acc, p.acc2)
        ).apply { cornerRadius = ctx.dpi(999f).toFloat() }
        fab.lift(14f, 999f)
        fab.isClickable = true
        fab.pressable()
        fab.setOnClickListener { onMap() }
        fab.addView(ctx.iconView("map-2", 22f, Color.WHITE), FrameLayout.LayoutParams(
            ctx.dpi(22f), ctx.dpi(22f)
        ).apply { gravity = Gravity.CENTER })
        val fabLp = FrameLayout.LayoutParams(ctx.dpi(58f), ctx.dpi(58f)).apply {
            gravity = Gravity.BOTTOM or Gravity.END
            rightMargin = ctx.dpi(Sp.page); bottomMargin = ctx.dpi(26f)
        }
        root.addView(fab, fabLp)
        fab.pop()

        root.alpha = 0f
        root.translationX = ctx.dpi(26f).toFloat()
        root.animate().alpha(1f).translationX(0f).setDuration(280).setInterpolator(easeOut).start()
        return root
    }

    private fun card(item: Item): View {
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
}
