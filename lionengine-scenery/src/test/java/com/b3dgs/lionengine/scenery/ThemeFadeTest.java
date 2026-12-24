/*
 * Copyright (C) 2013-2026 Byron 3D Games Studio (www.b3dgs.com) Pierre-Alexandre (contact@b3dgs.com)
 * 
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 * 
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 * 
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <https://www.gnu.org/licenses/>.
 */
package com.b3dgs.lionengine.scenery;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.graphics.ColorTransform;
import com.b3dgs.lionengine.graphics.LinePalette;
import com.b3dgs.lionengine.graphics.LineProgram;
import com.b3dgs.lionengine.graphics.RasterPalette;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.testsupport.RecordedCommand;

/**
 * Test {@link ThemeFade}: the frames at the weights 0, 0.5 and 1 (the colors of the sky, the rows of the line palette,
 * the opacities of two backgrounds), the fade by time and by position, its steps, the water and the tints of a step,
 * the refusals, and no allocation while it fades (REQ-RASTER-006, REQ-PERF-001, ADR-0439).
 */
final class ThemeFadeTest
{
    /** The first theme: black, the hills and the pond, 4 steps. */
    private static final String FIRST = """
        "steps": 4,
        "sky": {"band": 16, "stops": [{"line": 0, "color": "#000000"}]},
        "gradation": {"palette": "theme/palette.png", "band": 8,
                      "colors": [{"source": "#405060", "stops": [{"line": 0, "color": "#000000"}]}]},
        "tints": [{"group": "enemies", "color": "#000000", "amount": 0.0}],
        "background": "theme/hills.json",
        "water": "theme/pond.json"
        """;
    /** The second theme: white, the clouds and the lake, bands of the gradation of 16 lines. */
    private static final String SECOND = """
        "sky": {"band": 4, "stops": [{"line": 0, "color": "#FFFFFF"}]},
        "gradation": {"palette": "theme/palette.png", "band": 16,
                      "colors": [{"source": "#405060", "stops": [{"line": 0, "color": "#FFFFFF"}]},
                                 {"source": "#102030", "stops": [{"line": 0, "color": "#FFFFFF"}]}]},
        "tints": [{"group": "enemies", "color": "#FF0000", "amount": 1.0},
                  {"group": "boss", "color": "#0000FF", "amount": 0.5}],
        "background": "theme/clouds.json",
        "water": "theme/lake.json"
        """;
    /** A theme of a white sky alone, in bands of 4 lines. */
    private static final String SKY_ONLY = "\"sky\": {\"band\": 4, \"stops\": [{\"line\": 0, \"color\": \"#FFFFFF\"}]}";
    /** Opaque alpha. */
    private static final int OPAQUE = 0xFF000000;
    /** Allocation tolerated by the measure, in bytes. */
    private static final long ALLOCATION_TOLERANCE = 1024L;
    /** Rounds of the allocation measure. */
    private static final int ITERATIONS = 200;

    /** The files. */
    private final ThemeFixture files = new ThemeFixture();
    /** The first theme, closed after the test. */
    private Theme first;
    /** The second theme, closed after the test. */
    private Theme second;
    /** The fade, closed after the test. */
    private ThemeFade fade;

    /**
     * Creates the test.
     */
    ThemeFadeTest()
    {
        super();
    }

    /**
     * Closes the fade and the themes.
     */
    @AfterEach
    void release()
    {
        if (fade != null)
        {
            fade.close();
        }
        if (first != null)
        {
            first.close();
        }
        if (second != null)
        {
            second.close();
        }
    }

    /**
     * Creates the themes and the fade.
     *
     * @param firstMembers The members of the first theme.
     * @param secondMembers The members of the second theme.
     */
    private void create(String firstMembers, String secondMembers)
    {
        first = files.create(ThemeFixture.FIRST, firstMembers);
        second = files.create(ThemeFixture.SECOND, secondMembers);
        fade = new ThemeFade(first, second);
    }

    /**
     * Draws a frame of the fade.
     *
     * @return The entries, in presentation order.
     */
    private List<RecordedCommand> present()
    {
        files.commands.clear();
        fade.render(files.commands, 0.0, 0.0, ThemeFixture.WIDTH, ThemeFixture.HEIGHT);
        return files.present();
    }

    /**
     * Writes and resolves the gradation of the fade from the camera line {@code 0}.
     *
     * @return The line palette.
     */
    private LinePalette resolve()
    {
        final LineProgram program = new LineProgram(ThemeFixture.HEIGHT);
        fade.apply(program, 0);
        final LinePalette palette = fade.getLinePalette();
        palette.resolve(program);
        return palette;
    }

    /**
     * At the weight 0, the frame is the one of the first theme: its sky, its background opaque, its colors.
     */
    @Test
    void testFrameAtStart()
    {
        create(FIRST, SECOND);
        fade.follow(0.0, 100.0, 0.0);

        final List<RecordedCommand> frame = present();

        assertEquals(0.0, fade.getWeight());
        assertEquals(5, frame.size());
        ThemeTest.assertBand(frame.get(0), 0, 16, OPAQUE);
        ThemeTest.assertBand(frame.get(2), 32, 16, OPAQUE);
        assertEquals(1, frame.get(3).getLayer());
        assertEquals(1.0F, frame.get(3).getAlpha());
        final LinePalette palette = resolve();
        assertEquals(0x000000, palette.getColor(0, 1));
        assertEquals(ThemeFixture.DARK, palette.getColor(0, 0));
        assertEquals(ThemeFixture.LIGHT, palette.getColor(ThemeFixture.HEIGHT - 1, 2));
    }

    /**
     * At the weight 0.5, the sky and the colors are the half of both, and both backgrounds are drawn at half their
     * opacity, the first under the second.
     */
    @Test
    void testFrameAtHalf()
    {
        create(FIRST, SECOND);
        fade.follow(0.0, 100.0, 50.0);

        final List<RecordedCommand> frame = present();

        assertEquals(2, fade.getStep());
        assertEquals(0.5, fade.getWeight());
        assertEquals(6, frame.size());
        ThemeTest.assertBand(frame.get(0), 0, 16, OPAQUE | 0x808080);
        ThemeTest.assertBand(frame.get(2), 32, 16, OPAQUE | 0x808080);
        final RecordedCommand clouds = frame.get(3);
        assertEquals(0, clouds.getLayer());
        assertEquals(8, clouds.getSourceHeight());
        assertEquals(0.5F, clouds.getAlpha());
        assertEquals(1, frame.get(4).getLayer());
        assertEquals(16, frame.get(4).getSourceHeight());
        assertEquals(0.5F, frame.get(4).getAlpha());
        final LinePalette palette = resolve();
        assertEquals(0x808080, palette.getColor(0, 1));
        assertEquals(0x889098, palette.getColor(0, 0));
        assertEquals(ThemeFixture.LIGHT, palette.getColor(0, 2));
        assertEquals(0x808080, palette.getColor(ThemeFixture.HEIGHT - 1, 1));
    }

    /**
     * At the weight 1, the frame is the one of the second theme on the bands of the first: its colors, its background
     * opaque, the first not drawn.
     */
    @Test
    void testFrameAtEnd()
    {
        create(FIRST, SECOND);
        fade.follow(0.0, 100.0, 100.0);

        final List<RecordedCommand> frame = present();

        assertEquals(1.0, fade.getWeight());
        assertEquals(4, frame.size());
        ThemeTest.assertBand(frame.get(0), 0, 16, OPAQUE | 0xFFFFFF);
        assertEquals(0, frame.get(3).getLayer());
        assertEquals(1.0F, frame.get(3).getAlpha());
        final LinePalette palette = resolve();
        assertEquals(0xFFFFFF, palette.getColor(0, 1));
        assertEquals(0xFFFFFF, palette.getColor(0, 0));
        assertEquals(ThemeFixture.LIGHT, palette.getColor(0, 2));
    }

    /**
     * The line palette holds the source colors then the bands of every step, and a step only changes the rows the
     * program takes.
     */
    @Test
    void testRows()
    {
        create(FIRST, SECOND);
        final RasterPalette colors = fade.getLinePalette().getPalette();
        final LineProgram program = new LineProgram(ThemeFixture.HEIGHT);

        assertEquals(5, colors.getRowCount());
        assertEquals(0x404040, colors.getColor(2, 1));
        assertEquals(0xBFBFBF, colors.getColor(4, 1));
        fade.follow(0.0, 4.0, 3.0);
        fade.apply(program, 20);

        assertEquals(20, program.getCameraY());
        assertEquals(4, program.getRow(0));
        assertEquals(4, program.getRow(ThemeFixture.HEIGHT - 1));
    }

    /**
     * A fade from a theme in 4 bits has at the weight 0 the colors of that theme, and a source color neither theme
     * changes keeps its color on every step: a color that is not a color of 4 bits is not rounded.
     */
    @Test
    void testRowsInLowDepth()
    {
        final String colors = """
            "gradation": {"palette": "theme/palette.png",
                          "colors": [{"source": "%s", "stops": [{"line": 0, "color": "#FFFFFF"}]}]}
            """;
        create("\"steps\": 2, \"colorDepth\": 4, " + colors.formatted("#405060"), colors.formatted("#102030"));
        final RasterPalette rows = fade.getLinePalette().getPalette();

        assertEquals(3, rows.getRowCount());
        assertEquals(ThemeFixture.DARK, rows.getColor(1, 0));
        assertEquals(0x888899, rows.getColor(2, 0));
        assertEquals(0xFFFFFF, rows.getColor(3, 0));
        assertEquals(0xFFFFFF, rows.getColor(1, 1));
        assertEquals(0x445566, rows.getColor(3, 1));
        for (int row = 1; row < 4; row++)
        {
            assertEquals(ThemeFixture.LIGHT, rows.getColor(row, 2));
        }
    }

    /**
     * By time, the weight goes from 0 to 1 in the duration, by steps, then the fade stops.
     */
    @Test
    void testByTime()
    {
        create(FIRST, SECOND);
        fade.start(2.0);

        assertTrue(fade.isRunning());
        assertEquals(0, fade.getStep());
        fade.update(0.5);
        assertEquals(1, fade.getStep());
        fade.update(0.4);
        assertEquals(2, fade.getStep());
        fade.update(5.0);
        assertEquals(4, fade.getStep());
        assertFalse(fade.isRunning());
        assertEquals(5.9, first.getTime(), 1.0e-9);
        assertEquals(5.9, second.getTime(), 1.0e-9);
        fade.update(1.0);
        assertEquals(4, fade.getStep());
    }

    /**
     * By position, the weight follows the camera between two positions, clamped; walking back fades back; the other
     * order fades the other way; the weight is the nearest step.
     */
    @Test
    void testByPosition()
    {
        create(FIRST, SECOND);
        fade.start(1.0);

        fade.follow(100.0, 300.0, 400.0);
        assertFalse(fade.isRunning());
        assertEquals(4, fade.getStep());
        fade.follow(100.0, 300.0, 150.0);
        assertEquals(1, fade.getStep());
        fade.follow(100.0, 300.0, 50.0);
        assertEquals(0, fade.getStep());
        fade.follow(100.0, 300.0, 124.0);
        assertEquals(0, fade.getStep());
        fade.follow(100.0, 300.0, 126.0);
        assertEquals(1, fade.getStep());
        fade.follow(300.0, 100.0, 150.0);
        assertEquals(3, fade.getStep());
        assertEquals(4, fade.getSteps());
    }

    /**
     * The water is the one of the first theme up to the half, then the one of the second, with the time of its theme.
     */
    @Test
    void testWater()
    {
        create(FIRST, SECOND);
        fade.update(1.0);

        fade.follow(0.0, 4.0, 1.0);
        assertSame(first.getWater(), fade.getWater());
        assertEquals(200, fade.getWater().getSurface());
        fade.follow(0.0, 4.0, 2.0);
        assertSame(second.getWater(), fade.getWater());
        assertEquals(150, fade.getWater().getSurface());
        assertEquals(1.0, fade.getTime());
    }

    /**
     * The tints of a step: the color and the amount interpolated, a group of one theme only taking the color of that
     * theme with the amount 0 in the other.
     */
    @Test
    void testTints()
    {
        create(FIRST, SECOND);

        fade.follow(0.0, 4.0, 2.0);

        assertEquals(ColorTransform.NONE.withMask(0x800000, 0.5), fade.getTint("enemies"));
        assertEquals(ColorTransform.NONE.withMask(0x0000FF, 0.25), fade.getTint("boss"));
        assertSame(ColorTransform.NONE, fade.getTint("background"));
        fade.follow(0.0, 4.0, 4.0);
        assertEquals(ColorTransform.NONE.withMask(0xFF0000, 1.0), fade.getTint("enemies"));
        fade.follow(0.0, 4.0, 0.0);
        assertEquals(ColorTransform.NONE.withMask(0x0000FF, 0.0), fade.getTint("boss"));
    }

    /**
     * Two themes of the same background file draw its layers once, opaque, with the values of the first.
     */
    @Test
    void testSameBackground()
    {
        create("\"background\": \"theme/hills.json\"", "\"background\": \"theme/hills.json\"");
        fade.follow(0.0, 4.0, 2.0);

        final List<RecordedCommand> frame = present();

        assertEquals(2, frame.size());
        assertEquals(1.0F, frame.get(0).getAlpha());
        assertNull(fade.getLinePalette());
        final LineProgram program = new LineProgram(ThemeFixture.HEIGHT);
        fade.apply(program, 10);
        assertEquals(0, program.getCameraY());
    }

    /**
     * A sky of one theme only is drawn at the opacity of its theme; none at the opacity 0.
     */
    @Test
    void testSkyOfOneTheme()
    {
        create("", SKY_ONLY);

        assertTrue(present().stream().noneMatch(entry -> entry.getLayer() == Theme.SKY_LAYER));
        fade.follow(0.0, 4.0, 2.0);
        final List<RecordedCommand> frame = present();
        ThemeTest.assertBand(frame.get(0), 0, 4, 0x80FFFFFF);
        fade.close();
        fade = new ThemeFade(second, first);
        fade.follow(0.0, 4.0, 1.0);
        ThemeTest.assertBand(present().get(0), 0, 4, 0xBFFFFFFF);
    }

    /**
     * Themes of other source colors, of a gradation in one only, of other lines, or closed, are refused; a fade
     * refuses to be used once closed, and leaves its themes open.
     */
    @Test
    void testRefused()
    {
        first = files.create(ThemeFixture.FIRST, FIRST);
        second = files.create(ThemeFixture.SECOND, "\"gradation\": {\"palette\": \"theme/other.png\"}");
        final Theme plain = files.create(ThemeFixture.SECOND, "");
        final Theme other = new Theme(first.getDefinition(), files.cache, files.backend, ThemeFixture.HEIGHT + 1);

        assertThrows(IllegalArgumentException.class, () -> new ThemeFade(first, second));
        assertThrows(IllegalArgumentException.class, () -> new ThemeFade(first, plain));
        assertThrows(IllegalArgumentException.class, () -> new ThemeFade(plain, first));
        assertThrows(IllegalArgumentException.class, () -> new ThemeFade(first, other));
        assertThrows(IllegalArgumentException.class, () -> new ThemeFade(null, first));
        assertThrows(IllegalArgumentException.class, () -> new ThemeFade(first, null));
        other.close();
        assertThrows(IllegalStateException.class, () -> new ThemeFade(first, other));
        assertThrows(IllegalStateException.class, () -> new ThemeFade(other, first));

        fade = new ThemeFade(plain, plain);
        assertThrows(IllegalArgumentException.class, () -> fade.start(0.0));
        assertThrows(IllegalArgumentException.class, () -> fade.start(Double.POSITIVE_INFINITY));
        assertThrows(IllegalArgumentException.class, () -> fade.follow(1.0, 1.0, 0.0));
        assertThrows(IllegalArgumentException.class, () -> fade.follow(Double.NaN, 1.0, 0.0));
        assertThrows(IllegalArgumentException.class, () -> fade.follow(0.0, 1.0, Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> fade.update(-1.0));
        assertThrows(IllegalArgumentException.class, () -> fade.apply(null, 0));
        fade.close();
        fade.close();
        assertTrue(fade.isClosed());
        assertFalse(plain.isClosed());
        final CommandBuffer commands = files.commands;
        assertThrows(IllegalStateException.class, () -> fade.render(commands, 0.0, 0.0, 1, 1));
        assertThrows(IllegalStateException.class, () -> fade.getTint("a"));
        assertThrows(IllegalStateException.class, fade::getWater);
        plain.close();
    }

    /**
     * The close releases the line palette of the fade, not the themes.
     */
    @Test
    void testClose()
    {
        create(FIRST, SECOND);
        final int handle = fade.getLinePalette().getHandle();

        fade.close();

        assertNull(files.backend.getLinePalette(handle));
        assertNotNull(files.backend.getLinePalette(first.getLinePalette().getHandle()));
    }

    /**
     * Fading by position, advancing, drawing, writing and resolving the gradation and tinting allocate nothing.
     */
    @Test
    void testNoAllocation()
    {
        create(FIRST, SECOND);
        final LineProgram program = new LineProgram(ThemeFixture.HEIGHT);
        final LinePalette palette = fade.getLinePalette();
        final CommandBuffer commands = files.commands;

        final long allocated = AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < ITERATIONS; i++)
            {
                fade.follow(0.0, 100.0, i % 101);
                fade.update(0.01);
                commands.clear();
                fade.render(commands, i, 0.0, ThemeFixture.WIDTH, ThemeFixture.HEIGHT);
                fade.apply(program, i % 32);
                palette.resolve(program);
                fade.getTint("enemies");
                fade.getWater();
            }
        }, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, "Allocated " + allocated + " bytes");
    }

    /**
     * A game keeps one view, the fade then the second theme alone: the same calls draw, tint and advance both, and
     * closing the fade leaves the theme open.
     */
    @Test
    void testView()
    {
        final String sky = "\"sky\": {\"band\": 48, \"stops\": [{\"line\": 0, \"color\": \"#%s\"}]}";
        try (Theme from = files.create(ThemeFixture.FIRST, sky.formatted("000000"));
             Theme to = files.create(ThemeFixture.SECOND, sky.formatted("FFFFFF")))
        {
            final ThemeFade changing = new ThemeFade(from, to);
            changing.start(1.0);
            ThemeView view = changing;
            view.update(1.0);
            view.render(files.commands, 0.0, 0.0, ThemeFixture.WIDTH, ThemeFixture.HEIGHT);
            assertEquals(0xFFFFFFFF, files.present().get(0).getTint());
            assertEquals(1.0, view.getTime());
            assertSame(ColorTransform.NONE, view.getTint("any"));

            view.close();
            assertTrue(view.isClosed());
            view = to;
            assertFalse(view.isClosed());
            files.commands.clear();
            view.update(0.5);
            view.render(files.commands, 0.0, 0.0, ThemeFixture.WIDTH, ThemeFixture.HEIGHT);
            assertEquals(0xFFFFFFFF, files.present().get(0).getTint());
            assertEquals(1.5, view.getTime());
        }
    }
}
