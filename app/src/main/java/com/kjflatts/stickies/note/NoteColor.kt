package com.kjflatts.stickies.note

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/** A note's chosen color: one of the presets, or any custom color. */
sealed interface NoteColor {
    data class Preset(val preset: PresetColor) : NoteColor

    /** [rgb] is an opaque ARGB color (alpha is forced to 0xFF). */
    data class Custom(val rgb: Int) : NoteColor {
        init { require(rgb ushr 24 == 0xFF) { "custom colors are opaque" } }
    }

    companion object {
        val Default: NoteColor = Preset(PresetColor.Yellow)

        /** Stored form: a preset id such as `pink`, or `#RRGGBB` for a custom color. */
        fun encode(color: NoteColor): String = when (color) {
            is Preset -> color.preset.id
            is Custom -> toHex(color.rgb)
        }

        /** Reads the stored form back; anything unknown or missing means [Default]. */
        fun decode(stored: String?): NoteColor {
            if (stored.isNullOrBlank()) return Default
            PresetColor.entries.firstOrNull { it.id == stored }?.let { return Preset(it) }
            return parseHex(stored)?.let { Custom(it) } ?: Default
        }

        /** `#RRGGBB` (or `RRGGBB`) to an opaque ARGB int, or null if it isn't one. */
        fun parseHex(text: String): Int? {
            val hex = text.trim().removePrefix("#")
            if (hex.length != 6 || hex.any { it.digitToIntOrNull(16) == null }) return null
            return (0xFF000000 or hex.toLong(16)).toInt()
        }

        fun toHex(rgb: Int): String = "#%06X".format(rgb and 0xFFFFFF)
    }
}

/**
 * Sticky-note colors, each with a hand-picked dark-mode paper and ink.
 * Yellow is the original note: #FFE66D / #3D3510 paper, #2B2A1F / #FFF3B0 ink.
 */
enum class PresetColor(
    val id: String,
    val paperDay: Int,
    val paperNight: Int,
    val inkDay: Int,
    val inkNight: Int,
) {
    Yellow("yellow", 0xFFFFE66D.toInt(), 0xFF3D3510.toInt(), 0xFF2B2A1F.toInt(), 0xFFFFF3B0.toInt()),
    Pink("pink", 0xFFFFB8CB.toInt(), 0xFF4A1C2A.toInt(), 0xFF3A1822.toInt(), 0xFFFFD9E4.toInt()),
    Blue("blue", 0xFFA9D6FF.toInt(), 0xFF15304A.toInt(), 0xFF13253A.toInt(), 0xFFD5EBFF.toInt()),
    Green("green", 0xFFBDE8A5.toInt(), 0xFF1F3818.toInt(), 0xFF1B2D15.toInt(), 0xFFDDF5CF.toInt()),
    Orange("orange", 0xFFFFC58C.toInt(), 0xFF4A2A10.toInt(), 0xFF3A2210.toInt(), 0xFFFFE1C4.toInt()),
    Purple("purple", 0xFFD7C2FF.toInt(), 0xFF2D2047.toInt(), 0xFF241A38.toInt(), 0xFFE9DEFF.toInt()),
}

/** A color in light mode ([day]) and dark mode ([night]), as ARGB ints. */
data class Shade(val day: Int, val night: Int)

/** Every color the widget draws with, for one note. */
data class NotePalette(
    val paper: Shade,
    val ink: Shade,
    val inkFaint: Shade,
    val rule: Shade,
    val fold: Shade,
)

object NotePalettes {

    /** Minimum ink-on-paper contrast for custom colors (WCAG AA for normal text). */
    const val MIN_CONTRAST = 4.5

    fun of(color: NoteColor, appearance: NoteAppearance = NoteAppearance.System): NotePalette {
        val palette = when (color) {
            is NoteColor.Preset -> with(color.preset) { build(paperDay, paperNight, inkDay, inkNight) }
            is NoteColor.Custom -> custom(color.rgb)
        }
        if (appearance == NoteAppearance.System) return palette
        return NotePalette(
            paper = appearance.applyTo(palette.paper),
            ink = appearance.applyTo(palette.ink),
            inkFaint = appearance.applyTo(palette.inkFaint),
            rule = appearance.applyTo(palette.rule),
            fold = appearance.applyTo(palette.fold),
        )
    }

    /**
     * Works out a full palette from one picked color. Light mode uses the color as is with
     * whichever ink reads best. Dark mode uses a deep shade of the same hue, the way the
     * presets do, unless the picked color is already dark.
     */
    fun custom(rgb: Int): NotePalette {
        val paperDay = rgb or 0xFF000000.toInt()
        val (h, s, _) = ColorMath.toHsl(paperDay)
        val paperNight =
            if (ColorMath.luminance(paperDay) < 0.05) paperDay
            else ColorMath.fromHsl(h, min(s, 0.6f), 0.15f)
        return build(
            paperDay = paperDay,
            paperNight = paperNight,
            inkDay = readableInk(paperDay, h, s),
            inkNight = readableInk(paperNight, h, s),
        )
    }

    private fun readableInk(paper: Int, hue: Float, saturation: Float): Int {
        val darkInk = ColorMath.fromHsl(hue, min(saturation, 0.25f), 0.14f)
        val lightInk = ColorMath.fromHsl(hue, saturation, 0.87f)
        val best = listOf(darkInk, lightInk).maxBy { ColorMath.contrast(it, paper) }
        if (ColorMath.contrast(best, paper) >= MIN_CONTRAST) return best
        // Mid-tones: tinted inks can fall short; plain black or white always clears 4.5.
        val black = 0xFF000000.toInt()
        val white = 0xFFFFFFFF.toInt()
        return if (ColorMath.contrast(black, paper) >= ColorMath.contrast(white, paper)) black else white
    }

    private fun build(paperDay: Int, paperNight: Int, inkDay: Int, inkNight: Int) = NotePalette(
        paper = Shade(paperDay, paperNight),
        ink = Shade(inkDay, inkNight),
        inkFaint = Shade(mutedInk(paperDay, inkDay, 0x8C), mutedInk(paperNight, inkNight, 0x99)),
        rule = Shade(ColorMath.withAlpha(inkDay, 0x26), ColorMath.withAlpha(inkNight, 0x33)),
        fold = Shade(
            day = ColorMath.mix(paperDay, inkDay, 0.13f),
            night = ColorMath.mix(paperNight, inkNight, 0.12f),
        ),
    )

    // Blend toward the paper only as far as readable text permits.
    private fun mutedInk(paper: Int, ink: Int, preferredAlpha: Int): Int {
        var low = preferredAlpha
        var high = 255
        while (low < high) {
            val mid = (low + high) / 2
            val blended = ColorMath.mix(paper, ink, mid / 255f)
            if (ColorMath.contrast(blended, paper) >= MIN_CONTRAST) high = mid
            else low = mid + 1
        }
        return ColorMath.mix(paper, ink, low / 255f)
    }
}

/** Small color helpers on ARGB ints, free of Android classes so they run in unit tests. */
object ColorMath {

    fun red(c: Int) = (c shr 16) and 0xFF
    fun green(c: Int) = (c shr 8) and 0xFF
    fun blue(c: Int) = c and 0xFF
    fun alpha(c: Int) = (c ushr 24)

    fun argb(a: Int, r: Int, g: Int, b: Int) = (a shl 24) or (r shl 16) or (g shl 8) or b

    fun withAlpha(c: Int, a: Int) = (c and 0xFFFFFF) or (a shl 24)

    /** Blends two opaque colors: t = 0 gives [a], t = 1 gives [b]. */
    fun mix(a: Int, b: Int, t: Float): Int {
        fun ch(x: Int, y: Int) = (x + (y - x) * t).toInt().coerceIn(0, 255)
        return argb(0xFF, ch(red(a), red(b)), ch(green(a), green(b)), ch(blue(a), blue(b)))
    }

    /** WCAG relative luminance, 0 (black) to 1 (white). */
    fun luminance(c: Int): Double {
        fun lin(v: Int): Double {
            val s = v / 255.0
            return if (s <= 0.03928) s / 12.92 else ((s + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * lin(red(c)) + 0.7152 * lin(green(c)) + 0.0722 * lin(blue(c))
    }

    /** WCAG contrast ratio between two opaque colors, 1 to 21. */
    fun contrast(a: Int, b: Int): Double {
        val la = luminance(a)
        val lb = luminance(b)
        return (max(la, lb) + 0.05) / (min(la, lb) + 0.05)
    }

    /** Hue 0..360, saturation 0..1, lightness 0..1. */
    fun toHsl(c: Int): Triple<Float, Float, Float> {
        val r = red(c) / 255f
        val g = green(c) / 255f
        val b = blue(c) / 255f
        val mx = max(r, max(g, b))
        val mn = min(r, min(g, b))
        val l = (mx + mn) / 2f
        val d = mx - mn
        if (d == 0f) return Triple(0f, 0f, l)
        val s = d / (1f - abs(2f * l - 1f))
        val h = when (mx) {
            r -> 60f * (((g - b) / d) % 6f)
            g -> 60f * ((b - r) / d + 2f)
            else -> 60f * ((r - g) / d + 4f)
        }
        return Triple((h + 360f) % 360f, s.coerceIn(0f, 1f), l)
    }

    fun fromHsl(h: Float, s: Float, l: Float): Int {
        val c = (1f - abs(2f * l - 1f)) * s
        val hp = ((h % 360f) + 360f) % 360f / 60f
        val x = c * (1f - abs(hp % 2f - 1f))
        val (r1, g1, b1) = when (hp.toInt()) {
            0 -> Triple(c, x, 0f)
            1 -> Triple(x, c, 0f)
            2 -> Triple(0f, c, x)
            3 -> Triple(0f, x, c)
            4 -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }
        val m = l - c / 2f
        fun ch(v: Float) = ((v + m) * 255f + 0.5f).toInt().coerceIn(0, 255)
        return argb(0xFF, ch(r1), ch(g1), ch(b1))
    }
}
