package com.indiabuilds.atlas

import android.content.Context
import android.graphics.Color

class Palette(
    val dark: Boolean,
    val bg: Int,
    val bg2: Int,
    val land: Int,
    val stroke: Int,
    val glass: Int,
    val glassHi: Int,
    val solid: Int,
    val ink: Int,
    val mute: Int,
    val line: Int,
    val chip: Int,
    val acc: Int,
    val acc2: Int,
    val sea1: Int,
    val sea2: Int,
    val grat: Int,
    val sealbl: Int,
    val shadow: Int,
    val op: Int,
    val part: Int,
    val uc: Int,
    val prop: Int
) {
    fun status(st: String): Int = when (st) {
        "op" -> op
        "part" -> part
        "uc" -> uc
        "prop" -> prop
        else -> mute
    }

    fun alpha(color: Int, a: Float): Int =
        Color.argb((a * 255).toInt().coerceIn(0, 255), Color.red(color), Color.green(color), Color.blue(color))

    fun mix(a: Int, b: Int, t: Float): Int = Color.rgb(
        (Color.red(a) * (1 - t) + Color.red(b) * t).toInt().coerceIn(0, 255),
        (Color.green(a) * (1 - t) + Color.green(b) * t).toInt().coerceIn(0, 255),
        (Color.blue(a) * (1 - t) + Color.blue(b) * t).toInt().coerceIn(0, 255)
    )

    fun lighten(color: Int, f: Float): Int = mix(color, Color.WHITE, f)
}

object Theme {

    private val lightPalette = Palette(
        dark = false,
        bg = 0xFFEEF1F7.toInt(),
        bg2 = 0xFFFFFFFF.toInt(),
        land = 0xFFFDFDFB.toInt(),
        stroke = 0xFFCFD4DE.toInt(),
        glass = 0xF7FFFFFF.toInt(),
        glassHi = 0xFFFFFFFF.toInt(),
        solid = 0xFFFFFFFF.toInt(),
        ink = 0xFF0F1420.toInt(),
        mute = 0xFF5A6478.toInt(),
        line = 0x1A121A2E,
        chip = 0x0F121A2E,
        acc = 0xFF2F5BFF.toInt(),
        acc2 = 0xFF7C3AED.toInt(),
        sea1 = 0xFFDCEAF4.toInt(),
        sea2 = 0xFFC3DAEA.toInt(),
        grat = 0x241E5078,
        sealbl = 0x8C1E5A82.toInt(),
        shadow = 0xFF142846.toInt(),
        op = 0xFF16A34A.toInt(),
        part = 0xFF0D9488.toInt(),
        uc = 0xFFF59E0B.toInt(),
        prop = 0xFF8B5CF6.toInt()
    )

    private val darkPalette = Palette(
        dark = true,
        bg = 0xFF070A12.toInt(),
        bg2 = 0xFF0C111C.toInt(),
        land = 0xFF131A28.toInt(),
        stroke = 0xFF2A3448.toInt(),
        glass = 0xFA101827.toInt(),
        glassHi = 0xFF141D2E.toInt(),
        solid = 0xFF101827.toInt(),
        ink = 0xFFF4F7FF.toInt(),
        mute = 0xFF94A0BC.toInt(),
        line = 0x26FFFFFF,
        chip = 0x16FFFFFF,
        acc = 0xFF7C9BFF.toInt(),
        acc2 = 0xFFA78BFA.toInt(),
        sea1 = 0xFF060C18.toInt(),
        sea2 = 0xFF0B1424.toInt(),
        grat = 0x1A78B4E6,
        sealbl = 0x808CBEE6.toInt(),
        shadow = 0xFF000000.toInt(),
        op = 0xFF22C55E.toInt(),
        part = 0xFF2DD4BF.toInt(),
        uc = 0xFFFBBF24.toInt(),
        prop = 0xFFA78BFA.toInt()
    )

    var p: Palette = lightPalette
        private set

    var isDark: Boolean = false
        private set

    private const val PREF = "indiabuilds"
    private const val KEY = "theme_dark"

    fun init(ctx: Context) {
        val sp = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        isDark = sp.getBoolean(KEY, false)
        p = if (isDark) darkPalette else lightPalette
    }

    fun set(ctx: Context, on: Boolean) {
        isDark = on
        p = if (on) darkPalette else lightPalette
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putBoolean(KEY, on).apply()
    }
}
