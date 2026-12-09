package io.github.ranjandas.halftone.core

import kotlin.math.roundToInt

/**
 * A colour e-paper theme: one paper stock, one ink, five muted process inks, and one accent.
 */
data class HalftoneTheme(
    val id: String,
    val name: String,
    val paperHex: String,
    val inkHex: String,
    val processHexes: List<String>,
    val accentHex: String,
    val isDark: Boolean = false,
    val isSeasonal: Boolean = false,
) {
    val paperArgb: Int = parseHexColor(paperHex)
    val inkArgb: Int = parseHexColor(inkHex)
    val processArgbs: List<Int> = processHexes.map(::parseHexColor)
    val accentArgb: Int = parseHexColor(accentHex)

    fun processArgb(index: Int): Int = processArgbs[((index % processArgbs.size) + processArgbs.size) % processArgbs.size]

    fun derivePalette(): DerivedPalette {
        val soft = colorMix(inkArgb, paperArgb, if (isDark) 0.68f else 0.66f)
        val rule = colorMix(inkArgb, paperArgb, if (isDark) 0.30f else 0.22f)
        val line = colorMix(inkArgb, paperArgb, 0.18f)
        val card = withAlpha(paperArgb, 0.82f)
        val dim = withAlpha(paperArgb, 0.55f)
        return DerivedPalette(
            theme = this,
            paper = paperArgb,
            ink = inkArgb,
            accent = accentArgb,
            c = processArgbs,
            soft = soft,
            rule = rule,
            line = line,
            card = card,
            dim = dim,
            blobOpacity = if (isDark) 0.55f else 0.80f,
            fibreOpacity = if (isDark) 0.25f else 0.55f,
            isDark = isDark,
        )
    }
}

data class DerivedPalette(
    val theme: HalftoneTheme,
    val paper: Int,
    val ink: Int,
    val accent: Int,
    val c: List<Int>,
    val soft: Int,
    val rule: Int,
    val line: Int,
    val card: Int,
    val dim: Int,
    val blobOpacity: Float,
    val fibreOpacity: Float,
    val isDark: Boolean,
)

object HalftoneThemes {
    val NEWSPRINT = HalftoneTheme(
        id = "newsprint",
        name = "Newsprint",
        paperHex = "#efe9dc",
        inkHex = "#1f1d1a",
        processHexes = listOf("#c8604e", "#4f6f9a", "#d6a54a", "#5f8f86", "#8a6a8f"),
        accentHex = "#c8604e",
    )

    val SEAGLASS = HalftoneTheme(
        id = "seaglass",
        name = "Sea glass",
        paperHex = "#e4eae2",
        inkHex = "#1d2a2a",
        processHexes = listOf("#6fa3a0", "#93bfa0", "#d9c487", "#7f97b8", "#c98f7a"),
        accentHex = "#3f7f7b",
    )

    val RISO = HalftoneTheme(
        id = "riso",
        name = "Riso",
        paperHex = "#f4e8e1",
        inkHex = "#2a1f2b",
        processHexes = listOf("#e0708a", "#f2a65a", "#6b8ec7", "#f0bfae", "#8fbfa0"),
        accentHex = "#d24f72",
    )

    val KRAFT = HalftoneTheme(
        id = "kraft",
        name = "Kraft",
        paperHex = "#dcc8a8",
        inkHex = "#2b2117",
        processHexes = listOf("#a4553a", "#3f5f6e", "#c99645", "#6e7b4f", "#8c5c3f"),
        accentHex = "#8a3f26",
    )

    val MOSS = HalftoneTheme(
        id = "moss",
        name = "Moss",
        paperHex = "#e8e6d5",
        inkHex = "#22281f",
        processHexes = listOf("#7d9566", "#b9a35a", "#5d7e7a", "#c97b5a", "#a7b78c"),
        accentHex = "#55703f",
    )

    val NIGHT_PAPER = HalftoneTheme(
        id = "nightpaper",
        name = "Night paper",
        paperHex = "#25272b",
        inkHex = "#ebe5d8",
        processHexes = listOf("#5d7fa3", "#b07b5b", "#7da08f", "#c9a55c", "#8b6f99"),
        accentHex = "#d9b56a",
        isDark = true,
    )

    val EINK = HalftoneTheme(
        id = "eink",
        name = "E-Ink",
        paperHex = "#e6e6e4",
        inkHex = "#141414",
        processHexes = listOf("#4a4a4a", "#666666", "#808080", "#595959", "#737373"),
        accentHex = "#4a4a4a",
    )

    val CHRISTMAS = HalftoneTheme(
        id = "christmas",
        name = "Christmas",
        paperHex = "#f2ede4",
        inkHex = "#1d261e",
        processHexes = listOf("#b84038", "#35684e", "#cf9a3c", "#5b7a91", "#8e5548"),
        accentHex = "#b84038",
        isSeasonal = true,
    )

    /** Deep midnight-navy night variant of the seasonal Christmas theme. */
    val CHRISTMAS_NIGHT = HalftoneTheme(
        id = "christmas",
        name = "Christmas",
        paperHex = "#141c2c",
        inkHex = "#f0ebe0",
        processHexes = listOf("#d95b52", "#4e946e", "#e6b856", "#7aa0bd", "#b37464"),
        accentHex = "#e6b856",
        isDark = true,
        isSeasonal = true,
    )

    val ALL: List<HalftoneTheme> = listOf(
        NEWSPRINT,
        SEAGLASS,
        RISO,
        KRAFT,
        MOSS,
        NIGHT_PAPER,
        EINK,
        CHRISTMAS,
    )
    val DAY_PART_THEMES: List<HalftoneTheme> = ALL.filter { !it.isSeasonal }
    val BY_ID: Map<String, HalftoneTheme> = ALL.associateBy { it.id }
    val IDS: List<String> = ALL.map { it.id }

    fun get(id: String): HalftoneTheme = BY_ID[id] ?: NEWSPRINT

    /**
     * Christmas supports smooth Flowing and Still modes only; if a user has E-ink steps
     * selected globally, Christmas automatically runs in Flowing.
     */
    fun resolveEffectiveMotionMode(themeId: String, requested: MotionMode): MotionMode =
        if (themeId == CHRISTMAS.id && requested == MotionMode.EINK) MotionMode.CALM else requested
}

fun parseHexColor(hex: String): Int {
    val clean = hex.removePrefix("#")
    require(clean.length == 6 || clean.length == 8) { "Invalid hex color: $hex" }
    val rgb = clean.toLong(16).toInt()
    return if (clean.length == 6) (0xFF shl 24) or rgb else rgb
}

fun withAlpha(argb: Int, alpha: Float): Int {
    val a = (alpha.coerceIn(0f, 1f) * 255f).roundToInt().coerceIn(0, 255)
    return (a shl 24) or (argb and 0x00FFFFFF)
}

/**
 * CSS Color 4 `color-mix(in srgb, colorA (fractionA * 100)%, colorB)` using premultiplied sRGB mixing.
 */
fun colorMix(argbA: Int, argbB: Int, fractionA: Float): Int {
    val p = fractionA.coerceIn(0f, 1f)
    val q = 1f - p

    val aA = ((argbA ushr 24) and 0xFF) / 255f
    val rA = ((argbA ushr 16) and 0xFF) / 255f
    val gA = ((argbA ushr 8) and 0xFF) / 255f
    val bA = (argbA and 0xFF) / 255f

    val aB = ((argbB ushr 24) and 0xFF) / 255f
    val rB = ((argbB ushr 16) and 0xFF) / 255f
    val gB = ((argbB ushr 8) and 0xFF) / 255f
    val bB = (argbB and 0xFF) / 255f

    val outA = (aA * p + aB * q).coerceIn(0f, 1f)
    if (outA <= 0f) return 0

    val outR = ((rA * aA * p + rB * aB * q) / outA).coerceIn(0f, 1f)
    val outG = ((gA * aA * p + gB * aB * q) / outA).coerceIn(0f, 1f)
    val outB = ((bA * aA * p + bB * aB * q) / outA).coerceIn(0f, 1f)

    val ia = (outA * 255f).roundToInt().coerceIn(0, 255)
    val ir = (outR * 255f).roundToInt().coerceIn(0, 255)
    val ig = (outG * 255f).roundToInt().coerceIn(0, 255)
    val ib = (outB * 255f).roundToInt().coerceIn(0, 255)
    return (ia shl 24) or (ir shl 16) or (ig shl 8) or ib
}
