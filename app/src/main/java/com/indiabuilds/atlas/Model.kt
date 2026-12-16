package com.indiabuilds.atlas

import android.content.Context
import android.graphics.Color
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

data class Sector(val id: String, val label: String, val color: Int)

data class Group(val id: String, val label: String, val sectors: List<String>, val shape: String)

data class Item(
    val id: String,
    val n: String,
    val cat: String,
    val st: String,
    val lat: Double,
    val lon: Double,
    val state: String,
    val d: String,
    val f: List<String>
) {
    var mlat: Double = lat
    var mlon: Double = lon
    var hay: String = ""
}

data class Route(
    val id: String,
    val n: String,
    val cat: String,
    val st: String,
    val path: List<DoubleArray>,
    val region: String,
    val d: String,
    val f: List<String>
)

data class Place(val n: String, val k: String, val st: String, val lat: Double, val lon: Double)

data class Tech(val key: String, val label: String, val cats: List<String>?)

data class Programme(val n: String, val c: String, val d: String, val f: List<String>)

data class Partner(
    val co: String, val org: String, val area: String, val st: String,
    val d: String, val f: List<String>, val cat: String
)

data class StateShape(val name: String, val rings: List<List<DoubleArray>>)

object Atlas {

    var loaded = false
        private set

    var asOf: String = ""
    var version: String = ""

    val cats = LinkedHashMap<String, Sector>()
    var groups: List<Group> = emptyList()
    val st = LinkedHashMap<String, String>()
    val kind = LinkedHashMap<String, String>()
    val kc = LinkedHashMap<String, Int>()
    val sc = LinkedHashMap<String, Int>()

    var items: List<Item> = emptyList()
    var routes: List<Route> = emptyList()
    var places: List<Place> = emptyList()
    var tech: List<Tech> = emptyList()
    var programmes: List<Programme> = emptyList()
    var partners: List<Partner> = emptyList()
    var shapes: List<StateShape> = emptyList()

    val statusKeys = listOf("op", "part", "uc", "prop")
    val byId = HashMap<String, Item>()
    val stateNames = ArrayList<String>()

    fun load(ctx: Context) {
        if (loaded) return
        val data = JSONObject(ctx.assets.open("atlas.json").bufferedReader().use { it.readText() })
        val geo = JSONObject(ctx.assets.open("geo.json").bufferedReader().use { it.readText() })

        val meta = data.optJSONObject("meta")
        asOf = meta?.optString("asOf") ?: ""
        version = meta?.optString("version") ?: ""

        val c = data.getJSONObject("cats")
        c.keys().forEach { k ->
            val o = c.getJSONObject(k)
            cats[k] = Sector(k, o.optString("label"), parseColor(o.optString("color")))
        }

        val g = data.getJSONArray("groups")
        val gl = ArrayList<Group>(g.length())
        for (i in 0 until g.length()) {
            val o = g.getJSONObject(i)
            gl.add(Group(o.getString("id"), o.optString("label"), strList(o.optJSONArray("sectors")), o.optString("shape")))
        }
        groups = gl

        val s = data.getJSONObject("st")
        s.keys().forEach { k -> st[k] = s.optString(k) }
        val kd = data.getJSONObject("kind")
        kd.keys().forEach { k -> kind[k] = kd.optString(k) }
        val kcO = data.getJSONObject("kc")
        kcO.keys().forEach { k -> kc[k] = parseColor(kcO.optString(k)) }
        val scO = data.getJSONObject("sc")
        scO.keys().forEach { k -> sc[k] = parseColor(scO.optString(k)) }

        val arr = data.getJSONArray("items")
        val list = ArrayList<Item>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            list.add(
                Item(
                    o.getString("id"), o.getString("n"), o.getString("cat"), o.getString("st"),
                    o.getDouble("lat"), o.getDouble("lon"), o.optString("state"),
                    o.optString("d"), strList(o.optJSONArray("f"))
                )
            )
        }
        items = list
        items.forEach { byId[it.id] = it }
        separateMarkers()

        val ra = data.getJSONArray("lines")
        val rl = ArrayList<Route>(ra.length())
        for (i in 0 until ra.length()) {
            val o = ra.getJSONObject(i)
            val p = o.getJSONArray("path")
            val pts = ArrayList<DoubleArray>(p.length())
            for (j in 0 until p.length()) {
                val pt = p.getJSONArray(j)
                pts.add(doubleArrayOf(pt.getDouble(0), pt.getDouble(1)))
            }
            rl.add(
                Route(
                    o.getString("id"), o.getString("n"), o.getString("cat"), o.optString("st"),
                    pts, o.optString("region"), o.optString("d"), strList(o.optJSONArray("f"))
                )
            )
        }
        routes = rl

        val pa = data.getJSONArray("places")
        val pl = ArrayList<Place>(pa.length())
        for (i in 0 until pa.length()) {
            val o = pa.getJSONObject(i)
            pl.add(Place(o.getString("n"), o.optString("k"), o.optString("st"), o.getDouble("lat"), o.getDouble("lon")))
        }
        places = pl

        val ta = data.optJSONArray("tech")
        val tl = ArrayList<Tech>()
        if (ta != null) {
            for (i in 0 until ta.length()) {
                val t = ta.getJSONArray(i)
                val cats = if (t.isNull(2)) null else strList(t.optJSONArray(2))
                tl.add(Tech(t.getString(0), t.getString(1), cats))
            }
        }
        tech = tl

        val pra = data.optJSONArray("programmes")
        val prl = ArrayList<Programme>()
        if (pra != null) {
            for (i in 0 until pra.length()) {
                val o = pra.getJSONObject(i)
                prl.add(Programme(o.getString("n"), o.optString("c"), o.optString("d"), strList(o.optJSONArray("f"))))
            }
        }
        programmes = prl

        val pta = data.optJSONArray("partners")
        val ptl = ArrayList<Partner>()
        if (pta != null) {
            for (i in 0 until pta.length()) {
                val o = pta.getJSONObject(i)
                ptl.add(
                    Partner(
                        o.optString("co"), o.optString("org"), o.optString("area"), o.optString("st"),
                        o.optString("d"), strList(o.optJSONArray("f")), o.optString("cat")
                    )
                )
            }
        }
        partners = ptl

        // GeoJSON outlines
        val feats = geo.getJSONArray("features")
        val sl = ArrayList<StateShape>(feats.length())
        for (i in 0 until feats.length()) {
            val f = feats.getJSONObject(i)
            val props = f.getJSONObject("properties")
            val raw = if (props.has("n")) props.optString("n") else props.optString("name")
            val name = canon(raw)
            if (name == "India") continue
            val ge = f.getJSONObject("geometry")
            val type = ge.getString("type")
            val coords = ge.getJSONArray("coordinates")
            val rings = ArrayList<List<DoubleArray>>()
            if (type == "Polygon") {
                for (r in 0 until coords.length()) rings.add(ringOf(coords.getJSONArray(r)))
            } else if (type == "MultiPolygon") {
                for (p in 0 until coords.length()) {
                    val poly = coords.getJSONArray(p)
                    for (r in 0 until poly.length()) rings.add(ringOf(poly.getJSONArray(r)))
                }
            }
            sl.add(StateShape(name, rings))
        }
        shapes = sl

        val names = LinkedHashSet<String>()
        shapes.forEach { names.add(it.name) }
        stateNames.clear()
        stateNames.addAll(names.sorted())

        items.forEach { it ->
            it.hay = (it.n + " " + it.state + " " + catLabel(it.cat) + " " + it.d + " " +
                    it.f.joinToString(" ")).lowercase()
        }
        loaded = true
    }

    private fun ringOf(a: JSONArray): List<DoubleArray> {
        val out = ArrayList<DoubleArray>(a.length())
        for (i in 0 until a.length()) {
            val p = a.getJSONArray(i)
            out.add(doubleArrayOf(p.getDouble(0), p.getDouble(1)))
        }
        return out
    }

    private fun strList(a: JSONArray?): List<String> {
        if (a == null) return emptyList()
        val out = ArrayList<String>(a.length())
        for (i in 0 until a.length()) out.add(a.getString(i))
        return out
    }

    private fun parseColor(hex: String): Int = try {
        Color.parseColor(hex)
    } catch (e: Exception) {
        Color.GRAY
    }

    private fun separateMarkers() {
        val groups = HashMap<String, MutableList<Item>>()
        items.forEach { it ->
            val k = String.format("%.3f,%.3f", it.lat, it.lon)
            groups.getOrPut(k) { ArrayList() }.add(it)
        }
        groups.values.forEach { arr ->
            if (arr.size < 2) return@forEach
            arr.forEachIndexed { idx, it ->
                val ang = (idx.toDouble() / arr.size) * Math.PI * 2
                val r = 0.010 + 0.004 * floor(idx / 6.0)
                it.mlat = it.lat + sin(ang) * r
                it.mlon = it.lon + cos(ang) * r * 1.2
            }
        }
    }

    fun canon(n: String): String = when (n) {
        "Arunanchal Pradesh" -> "Arunachal Pradesh"
        "NCT of Delhi" -> "Delhi"
        "Dadara & Nagar Havelli", "Daman & Diu" -> "Dadra & Nagar Haveli and Daman & Diu"
        else -> n
    }

    fun catLabel(id: String): String = cats[id]?.label ?: id

    private val icons = mapOf(
        "city" to "building-skyscraper", "tech" to "cpu", "corr" to "route", "tex" to "shirt",
        "ev" to "car", "fin" to "coin", "logi" to "truck",
        "semi" to "cpu", "ai" to "network", "quantum" to "atom", "bio" to "flask",
        "digital" to "stack-2", "science" to "microscope", "tele" to "satellite",
        "nextgen" to "crystal-ball", "robot" to "tools-kitchen-2", "adv" to "building-factory-2",
        "cyber" to "shield-check", "geo" to "map-pin", "xr" to "device-gamepad", "health" to "microscope",
        "def" to "shield-check", "aero" to "plane", "space" to "rocket", "ship" to "ship",
        "ocean" to "ship", "air" to "plane", "port" to "ship",
        "hsr" to "train", "rrts" to "train", "rail" to "train", "metro" to "train", "road" to "road",
        "energy" to "bolt", "h2" to "droplet", "nuc" to "atom", "mine" to "tools-kitchen-2",
        "water" to "droplet", "climate" to "leaf", "agri" to "leaf",
        "civic" to "school", "tour" to "flag-3", "skills" to "school"
    )

    fun iconOf(cat: String): String = icons[cat] ?: "world"

    fun groupIcon(g: Group): String = iconOf(g.sectors.firstOrNull() ?: "city")

    fun colorOf(cat: String): Int = cats[cat]?.color ?: 0xFF6366F1.toInt()

    fun groupOf(cat: String): Group? = groups.firstOrNull { it.sectors.contains(cat) }

    fun shapeOf(cat: String): String = groupOf(cat)?.shape ?: "circle"

    fun statusColor(s: String): Int = sc[s] ?: Theme.p.mute

    fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6371.0
        val rad = Math.PI / 180
        val dLat = (lat2 - lat1) * rad
        val dLon = (lon2 - lon1) * rad
        val x = sin(dLat / 2) * sin(dLat / 2) +
                cos(lat1 * rad) * cos(lat2 * rad) * sin(dLon / 2) * sin(dLon / 2)
        return 2 * r * Math.asin(Math.min(1.0, Math.sqrt(x)))
    }
}
