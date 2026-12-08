package io.github.ranjandas.halftone.core

enum class WallpaperPattern(
    val id: String,
    val label: String,
    val defaultRotationDeg: Float,
) {
    DOTS("dots", "Halftone", 15f),
    LINES("lines", "Engraved", -30f),
    HATCH("hatch", "Crosshatch", 45f),
    DITHER("dither", "Dither", 0f),
    STIPPLE("stipple", "Stipple", 0f),
    RIPPLE("ripple", "Ripples", 0f),
    NONE("none", "Smooth", 0f),
    WEATHER("weather", "Weather", 0f);

    companion object {
        val ALL_IDS: List<String> = entries.map { it.id }
        fun byId(id: String): WallpaperPattern = entries.firstOrNull { it.id == id } ?: DOTS
    }
}

enum class MotionMode(val id: String, val label: String) {
    STILL("still", "Still"),
    CALM("calm", "Flowing"),
    EINK("eink", "E-ink steps");

    companion object {
        val ALL_IDS: List<String> = entries.map { it.id }
        fun byId(id: String): MotionMode = entries.firstOrNull { it.id == id } ?: CALM
    }
}

enum class PatternSize(val id: String, val label: String, val stepPx: Float) {
    FINE("fine", "Fine", 8f),
    COARSE("coarse", "Coarse", 14f);

    companion object {
        fun byId(id: String): PatternSize = entries.firstOrNull { it.id == id } ?: FINE
    }
}

enum class FallMotion(val id: String) {
    NONE("none"),
    RAIN("rain"),
    STORM("storm"),
    SNOW("snow"),
}

data class ResolvedPattern(
    val pattern: WallpaperPattern,
    val rotationDeg: Float,
    val fall: FallMotion,
)

object PatternResolver {
    val WEATHER_PATTERN: Map<String, ResolvedPattern> = mapOf(
        "sun" to ResolvedPattern(WallpaperPattern.DOTS, 15f, FallMotion.NONE),
        "pc" to ResolvedPattern(WallpaperPattern.HATCH, 45f, FallMotion.NONE),
        "cloud" to ResolvedPattern(WallpaperPattern.STIPPLE, 0f, FallMotion.NONE),
        "fog" to ResolvedPattern(WallpaperPattern.STIPPLE, 0f, FallMotion.NONE),
        "rain" to ResolvedPattern(WallpaperPattern.LINES, 72f, FallMotion.RAIN),
        "storm" to ResolvedPattern(WallpaperPattern.LINES, 60f, FallMotion.STORM),
        "snow" to ResolvedPattern(WallpaperPattern.DITHER, 0f, FallMotion.SNOW),
    )

    val WEATHER_PATTERN_NIGHT: Map<String, ResolvedPattern> = WEATHER_PATTERN + mapOf(
        "sun" to ResolvedPattern(WallpaperPattern.RIPPLE, 0f, FallMotion.NONE),
        "pc" to ResolvedPattern(WallpaperPattern.HATCH, 0f, FallMotion.NONE),
    )

    fun resolvePattern(
        choice: WallpaperPattern,
        weatherIcon: String,
        baseRotationDeg: Float = choice.defaultRotationDeg,
        isDay: Boolean = true,
    ): ResolvedPattern {
        if (choice != WallpaperPattern.WEATHER) {
            return ResolvedPattern(choice, baseRotationDeg, FallMotion.NONE)
        }
        val table = if (!isDay) WEATHER_PATTERN_NIGHT else WEATHER_PATTERN
        return table[weatherIcon] ?: table.getValue("sun")
    }
}
