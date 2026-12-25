package com.kjflatts.stickies.note

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class NoteColorTest {

    // ---- stored form ----

    @Test fun `presets and custom colors round trip`() {
        val colors = PresetColor.entries.map { NoteColor.Preset(it) } +
            NoteColor.Custom(0xFF12AB9C.toInt()) + NoteColor.Custom(0xFF000000.toInt())
        for (c in colors) assertEquals(c, NoteColor.decode(NoteColor.encode(c)))
    }

    @Test fun `missing or unknown stored color means yellow`() {
        assertEquals(NoteColor.Default, NoteColor.decode(null))
        assertEquals(NoteColor.Default, NoteColor.decode(""))
        assertEquals(NoteColor.Default, NoteColor.decode("chartreuse"))
        assertEquals(NoteColor.Default, NoteColor.decode("#12345"))
        assertEquals(NoteColor.Preset(PresetColor.Yellow), NoteColor.Default)
    }

    @Test fun `hex parsing`() {
        assertEquals(0xFF7FD1C7.toInt(), NoteColor.parseHex("#7fd1c7"))
        assertEquals(0xFF7FD1C7.toInt(), NoteColor.parseHex(" 7FD1C7 "))
        assertNull(NoteColor.parseHex("#7FD1C"))
        assertNull(NoteColor.parseHex("#7FD1CZ"))
        assertEquals("#7FD1C7", NoteColor.toHex(0xFF7FD1C7.toInt()))
    }

    // ---- palettes ----

    @Test fun `yellow keeps the original note colors`() {
        val p = NotePalettes.of(NoteColor.Default)
        assertEquals(Shade(0xFFFFE66D.toInt(), 0xFF3D3510.toInt()), p.paper)
        assertEquals(Shade(0xFF2B2A1F.toInt(), 0xFFFFF3B0.toInt()), p.ink)
    }

    @Test fun `a fixed appearance uses the same palette in both system modes`() {
        for (color in listOf(NoteColor.Default, NoteColor.Custom(0xFF7FD1C7.toInt()))) {
            val system = NotePalettes.of(color)
            val light = NotePalettes.of(color, NoteAppearance.Light)
            val dark = NotePalettes.of(color, NoteAppearance.Dark)
            assertEquals(system.paper.day, light.paper.day)
            assertEquals(system.paper.night, dark.paper.night)
            for (palette in listOf(light, dark)) {
                for (shade in listOf(palette.paper, palette.ink, palette.inkFaint, palette.rule, palette.fold)) {
                    assertEquals(shade.day, shade.night)
                }
            }
        }
    }

    @Test fun `every preset is readable in light and dark mode`() {
        for (preset in PresetColor.entries) {
            val p = NotePalettes.of(NoteColor.Preset(preset))
            assertReadable("$preset day", p.ink.day, p.paper.day)
            assertReadable("$preset night", p.ink.night, p.paper.night)
            assertReadable("$preset muted day", p.inkFaint.day, p.paper.day)
            assertReadable("$preset muted night", p.inkFaint.night, p.paper.night)
        }
    }

    @Test fun `custom colors are always readable in both modes`() {
        val tricky = listOf(
            0xFF808080, 0xFF777777, 0xFFFF0000, 0xFF00FF00, 0xFF0000FF, 0xFFFFFF00,
            0xFF000000, 0xFFFFFFFF, 0xFF1A1A40, 0xFF7FD1C7, 0xFFE91E63, 0xFF8BC34A,
        ).map { it.toInt() }
        val random = Random(42).let { r -> List(500) { r.nextInt() or 0xFF000000.toInt() } }
        for (rgb in tricky + random) {
            val p = NotePalettes.custom(rgb)
            assertEquals(rgb, p.paper.day)
            assertReadable("custom ${NoteColor.toHex(rgb)} day", p.ink.day, p.paper.day)
            assertReadable("custom ${NoteColor.toHex(rgb)} night", p.ink.night, p.paper.night)
            assertReadable("custom ${NoteColor.toHex(rgb)} muted day", p.inkFaint.day, p.paper.day)
            assertReadable("custom ${NoteColor.toHex(rgb)} muted night", p.inkFaint.night, p.paper.night)
        }
    }

    @Test fun `custom dark mode is a deep shade unless the color is already dark`() {
        val light = NotePalettes.custom(0xFF7FD1C7.toInt())
        assertTrue(ColorMath.luminance(light.paper.night) < 0.05)
        val (h, _, _) = ColorMath.toHsl(light.paper.night)
        assertEquals(ColorMath.toHsl(0xFF7FD1C7.toInt()).first, h, 3f) // same hue

        val navy = 0xFF101830.toInt()
        assertEquals(navy, NotePalettes.custom(navy).paper.night)
    }

    @Test fun `hsl conversion round trips`() {
        val r = Random(7)
        repeat(300) {
            val c = r.nextInt() or 0xFF000000.toInt()
            val (h, s, l) = ColorMath.toHsl(c)
            val back = ColorMath.fromHsl(h, s, l)
            for (shift in listOf(16, 8, 0)) {
                val d = ((c shr shift) and 0xFF) - ((back shr shift) and 0xFF)
                assertTrue("channel drift for ${NoteColor.toHex(c)}", d in -1..1)
            }
        }
    }

    private fun assertReadable(what: String, ink: Int, paper: Int) {
        val ratio = ColorMath.contrast(ink, paper)
        assertTrue("$what contrast $ratio", ratio >= NotePalettes.MIN_CONTRAST)
    }
}
