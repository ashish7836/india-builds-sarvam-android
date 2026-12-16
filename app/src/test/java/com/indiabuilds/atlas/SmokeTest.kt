package com.indiabuilds.atlas

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SmokeTest {

    private fun boot(): MainActivity {
        App.view = "dash"
        App.reset()
        val activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        val deadline = System.currentTimeMillis() + 90_000
        while (!Atlas.loaded && System.currentTimeMillis() < deadline) {
            Thread.sleep(80)
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(50))
        }
        assertTrue("atlas data did not load", Atlas.loaded)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(4000))
        return activity
    }

    private fun settle(v: View) {
        v.alpha = 1f
        v.translationX = 0f
        v.translationY = 0f
        v.scaleX = 1f
        v.scaleY = 1f
        if (v is ViewGroup) for (i in 0 until v.childCount) settle(v.getChildAt(i))
    }

    private fun render(v: View, w: Int, h: Int, name: String) {
        v.measure(
            View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY)
        )
        v.layout(0, 0, w, h)
        settle(v)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(900))
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        v.draw(Canvas(bmp))
        val out = File("/scratch/work/shots").apply { mkdirs() }
        FileOutputStream(File(out, name)).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun dataLoads() {
        boot()
        assertEquals(824, Atlas.items.size)
        assertEquals(23, Atlas.routes.size)
        assertEquals(43, Atlas.cats.size)
        assertEquals(6, Atlas.groups.size)
        assertEquals(36, Atlas.shapes.size)
        assertEquals(258, Atlas.places.size)
        assertEquals(4, Atlas.st.size)
        assertEquals(34, Atlas.programmes.size)
        assertEquals(33, Atlas.partners.size)
        Atlas.items.forEach {
            assertTrue("unknown sector " + it.cat, Atlas.cats.containsKey(it.cat))
            assertTrue("unknown status " + it.st, Atlas.st.containsKey(it.st))
            assertTrue(Atlas.groupOf(it.cat) != null)
        }
    }

    @Test
    fun filtersWork() {
        boot()
        App.reset()
        assertEquals(824, App.filtered().size)

        App.statuses.clear(); App.statuses.add("op")
        assertTrue(App.filtered().all { it.st == "op" })

        App.reset()
        App.cats.add("semi")
        assertTrue(App.filtered().all { it.cat == "semi" })

        App.reset()
        App.stateFilter = "Gujarat"
        assertTrue(App.filtered().all { it.state == "Gujarat" })

        App.reset()
        App.query = "metro"
        assertTrue(App.filtered().isNotEmpty())

        App.reset()
        assertEquals(824, App.filtered().size)
    }

    @Test
    fun splashRenders() {
        boot()
        val activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        val splash = SplashView(activity)
        splash.measure(
            View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(2200, View.MeasureSpec.EXACTLY)
        )
        splash.layout(0, 0, 1080, 2200)
        splash.start()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(1600))
        val bmp = Bitmap.createBitmap(1080, 2200, Bitmap.Config.ARGB_8888)
        splash.draw(Canvas(bmp))
        val out = File("/scratch/work/shots").apply { mkdirs() }
        FileOutputStream(File(out, "splash.png")).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        splash.cancel()
    }

    @Test
    fun screensRender() {
        val activity = boot()
        val dm = activity.resources.displayMetrics
        val w = dm.widthPixels
        val h = dm.heightPixels

        render(activity.window.decorView, w, h, "dash_light.png")

        activity.setView("map")
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(700))
        render(activity.window.decorView, w, h, "map_light.png")

        Theme.set(activity, true)
        App.view = "dash"
        val dark = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(4000))
        render(dark.window.decorView, w, h, "dash_dark.png")
        dark.setView("map")
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(700))
        render(dark.window.decorView, w, h, "map_dark.png")
        Theme.set(activity, false)
    }

    @Test
    fun panelsOpenAndExpand() {
        val activity = boot()
        activity.setView("map")
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(500))
        activity.openFiltersForTest()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(600))
        render(activity.window.decorView, 822, 1782, "filters.png")
        activity.expandFiltersForTest()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(600))
        render(activity.window.decorView, 822, 1782, "filters_full.png")
        activity.closeFiltersForTest()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(400))
        activity.showSectorSheet("semi")
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(600))
        render(activity.window.decorView, 822, 1782, "section.png")
        activity.closeSection()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(400))
        activity.openDetailForTest(Atlas.items.first())
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(600))
        render(activity.window.decorView, 822, 1782, "detail_small.png")
        activity.openDetailFullForTest(Atlas.items.first())
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(600))
        render(activity.window.decorView, 822, 1782, "detail_full.png")
        activity.hideOverlayForTest()
    }

    @Test
    fun mapAndDetail() {
        val activity = boot()
        val map = MapView(activity)
        map.setData(Atlas.items, App.stateCounts(Atlas.items))
        map.measure(
            View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(1600, View.MeasureSpec.EXACTLY)
        )
        map.layout(0, 0, 1080, 1600)
        val bmp = Bitmap.createBitmap(1080, 1600, Bitmap.Config.ARGB_8888)
        map.draw(Canvas(bmp))
        map.zoomIn(); map.zoomIn(); map.zoomIn()
        map.draw(Canvas(bmp))
        map.fitItems(Atlas.items.filter { it.state == "Kerala" })
        map.draw(Canvas(bmp))
        FileOutputStream(File("/scratch/work/shots").apply { mkdirs() }.let { File(it, "map_zoom.png") })
            .use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }

        val item = Atlas.items.first()
        activity.openItem(item)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(600))
        render(activity.window.decorView, 1080, 2200, "detail.png")
        activity.onBackPressed()
    }
}
