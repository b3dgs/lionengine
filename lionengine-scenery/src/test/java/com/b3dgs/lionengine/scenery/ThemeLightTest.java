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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.graphics.ColorTransform;
import com.b3dgs.lionengine.graphics.LinePalette;
import com.b3dgs.lionengine.graphics.LineProgram;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.testsupport.RecordedCommand;

/**
 * Test the light of a {@link ThemeView}: the sky, the lines and the tints of a {@link Theme}, of a {@link ThemeFade}
 * at a weight and of a {@link ThemeCycle} in a hold and in a fade under a light, against colors computed by hand; the
 * light set, changed and removed, in 4 bits, over each view alone; the updates of the texture store, none while
 * nothing changes; no allocation with a light that changes at each frame (REQ-RASTER-011, REQ-PERF-001, ADR-0511).
 */
final class ThemeLightTest
{
    /** The first theme: black, 4 steps. */
    private static final String FIRST = """
        "steps": 4,
        "sky": {"band": 16, "stops": [{"line": 0, "color": "#000000"}]},
        "gradation": {"palette": "theme/palette.png", "band": 8,
                      "colors": [{"source": "#405060", "stops": [{"line": 0, "color": "#000000"}]}]},
        "tints": [{"group": "ground", "color": "#000000", "amount": 0.5}],
        "background": "theme/hills.json", "water": "theme/pond.json"
        """;
    /** The second theme: white, bands of the gradation of 16 lines down to the line 47. */
    private static final String SECOND = """
        "steps": 4,
        "sky": {"band": 16, "stops": [{"line": 0, "color": "#FFFFFF"}]},
        "gradation": {"palette": "theme/palette.png", "band": 16,
                      "colors": [{"source": "#405060", "stops": [{"line": 0, "color": "#FFFFFF"},
                                                                 {"line": 47, "color": "#FFFFFF"}]},
                                 {"source": "#102030", "stops": [{"line": 0, "color": "#FFFFFF"}]}]},
        "tints": [{"group": "ground", "color": "#000000", "amount": 0.5}],
        "background": "theme/hills.json", "water": "theme/pond.json"
        """;
    /** The light: a half, a quarter and an eighth of the red, green and blue. */
    private static final int LIGHT = 0xFF804020;
    /** The first source color under the light: 16, 32 and 48 out of 255 of its components, rounded. */
    private static final int DARK = 0x080806;
    /** The second source color under the light. */
    private static final int MIDDLE = 0x20140C;
    /** The third source color under the light. */
    private static final int BRIGHT = 0x382012;
    /** A value no color has: the mark of a line that is not written. */
    private static final int UNTOUCHED = -1;
    /** Opaque alpha. */
    private static final int OPAQUE = 0xFF000000;
    /** Allocation tolerated by the measure, in bytes. */
    private static final long ALLOCATION_TOLERANCE = 1024L;
    /** Rounds of the allocation measure. */
    private static final int ITERATIONS = 2_000;

    /** The files. */
    private final ThemeFixture files = new ThemeFixture();
    /** The line program. */
    private final LineProgram program = new LineProgram(ThemeFixture.HEIGHT);
    /** The first theme. */
    private Theme first;
    /** The second theme. */
    private Theme second;
    /** The view under the light. */
    private ThemeView view;

    /**
     * Creates the test.
     */
    ThemeLightTest()
    {
        super();
    }

    /**
     * Creates the themes.
     */
    @BeforeEach
    void create()
    {
        first = files.create(ThemeFixture.FIRST, FIRST);
        second = files.create(ThemeFixture.SECOND, SECOND);
        view = second;
    }

    /**
     * Closes the view, then the themes.
     */
    @AfterEach
    void release()
    {
        view.close();
        first.close();
        second.close();
    }

    /**
     * Shows a frame of the view: draws it, writes and resolves its gradation.
     *
     * @param cameraY The camera line.
     * @return The color of the first band of the sky.
     */
    private int show(int cameraY)
    {
        files.commands.clear();
        view.render(files.commands, 0.0, 0.0, ThemeFixture.WIDTH, ThemeFixture.HEIGHT);
        program.clear();
        view.apply(program, cameraY);
        view.getLinePalette().resolve(program);
        return files.present().get(0).getTint();
    }

    /**
     * Checks the colors of a line, those of the line palette and those the backend reads.
     *
     * @param line The line.
     * @param expected The colors, in the order of the source colors.
     */
    private void assertLine(int line, int... expected)
    {
        final LinePalette palette = view.getLinePalette();
        final int[] drawn = files.backend.getLineColors(palette.getHandle());
        for (int i = 0; i < expected.length; i++)
        {
            assertEquals(Integer.toHexString(expected[i]), Integer.toHexString(palette.getColor(line, i)));
            assertEquals(expected[i], drawn[line * expected.length + i]);
        }
    }

    /**
     * Returns the number of times the texture store was told of new colors.
     *
     * @return The updates of the line palette.
     */
    private int updates()
    {
        return files.backend.getLinePalette(view.getLinePalette().getHandle()).updates();
    }

    /**
     * Without light, white: the colors of the theme. Under a light, every color of the frame is the product, the lines
     * without row included, and the tint of a group that is not listed is the light; the light removed gives the first
     * colors back. The mask, the water, the raster palette and the tint of a layer are left as they are.
     */
    @Test
    void testTheme()
    {
        assertEquals(CommandBuffer.NO_TINT, view.getLight());
        assertEquals(0xFFFFFFFF, show(-8));
        assertLine(0, ThemeFixture.DARK, ThemeFixture.MIDDLE, ThemeFixture.LIGHT);
        assertLine(8, 0xFFFFFF, 0xFFFFFF, ThemeFixture.LIGHT);

        view.setLight(0x804020);

        assertEquals(LIGHT, view.getLight());
        assertEquals(LIGHT, show(-8));
        assertLine(0, DARK, MIDDLE, BRIGHT);
        assertLine(8, 0x804020, 0x804020, BRIGHT);
        assertLine(ThemeFixture.HEIGHT - 1, 0x804020, 0x804020, BRIGHT);
        assertEquals(0xFF402010, view.getTintColor("ground"));
        assertEquals(LIGHT, view.getTintColor("soldiers"));
        assertEquals(ColorTransform.NONE.withMask(0x000000, 0.5), view.getTint("ground"));
        assertEquals(0xFFFFFF, view.getLinePalette().getPalette().getColor(1, 1));
        final List<RecordedCommand> frame = files.backend.getLastFrame();
        assertEquals(CommandBuffer.NO_TINT, frame.get(frame.size() - 1).getTint());

        view.setLight(CommandBuffer.NO_TINT);

        assertEquals(0xFFFFFFFF, show(-8));
        assertLine(0, ThemeFixture.DARK, ThemeFixture.MIDDLE, ThemeFixture.LIGHT);
        assertLine(8, 0xFFFFFF, 0xFFFFFF, ThemeFixture.LIGHT);
        assertEquals(0xFF808080, view.getTintColor("ground"));
        assertEquals(CommandBuffer.NO_TINT, view.getTintColor("soldiers"));
    }

    /**
     * The light is taken by a rendering alone, for a program resolved once, and by a program applied alone.
     */
    @Test
    void testRenderOrApply()
    {
        show(0);

        view.setLight(LIGHT);
        assertLine(0, 0xFFFFFF, 0xFFFFFF, ThemeFixture.LIGHT);
        view.render(files.commands, 0.0, 0.0, ThemeFixture.WIDTH, ThemeFixture.HEIGHT);
        assertLine(0, 0x804020, 0x804020, BRIGHT);

        view.setLight(OPAQUE);
        view.apply(program, 0);
        assertLine(0, 0, 0, 0);
    }

    /**
     * The colors of a step of a fade, without light, are multiplied, on each step; the lights of the themes do not
     * count, and the fade leaves them.
     */
    @Test
    void testFade()
    {
        final ThemeFade fade = new ThemeFade(first, second);
        view = fade;
        first.setLight(0xFF0000);
        second.setLight(0x00FF00);
        fade.follow(0.0, 4.0, 2.0);
        assertEquals(0xFF808080, show(0));
        assertLine(0, 0x889098, 0x808080, ThemeFixture.LIGHT);

        fade.setLight(LIGHT);

        assertEquals(0xFF402010, show(0));
        assertLine(0, 0x442413, 0x402010, BRIGHT);
        assertEquals(0xFF402010, fade.getTintColor("ground"));
        fade.follow(0.0, 4.0, 4.0);
        assertEquals(LIGHT, show(0));
        assertLine(0, 0x804020, 0x804020, BRIGHT);
        fade.follow(0.0, 4.0, 0.0);
        assertEquals(OPAQUE, show(0));
        assertLine(0, DARK, 0x000000, BRIGHT);
        assertEquals(0xFFFF0000, first.getLight());
        fade.setLight(0xFFFFFF);
        assertEquals(OPAQUE, show(0));
        assertLine(0, ThemeFixture.DARK, 0x000000, ThemeFixture.LIGHT);
    }

    /**
     * A sky of one theme only keeps the opacity of its theme under a light.
     */
    @Test
    void testOpacityOfSky()
    {
        final Theme plain = files.create(ThemeFixture.FIRST, "\"steps\": 2");
        final Theme sky = files.create(ThemeFixture.SECOND,
                                       "\"sky\": {\"band\": 48, \"stops\": [{\"line\": 0, \"color\": \"#FFFFFF\"}]}");
        try (ThemeFade fade = new ThemeFade(plain, sky))
        {
            fade.setLight(LIGHT);
            fade.follow(0.0, 1.0, 0.5);
            fade.render(files.commands, 0.0, 0.0, ThemeFixture.WIDTH, ThemeFixture.HEIGHT);
            assertEquals(0x80804020, files.present().get(0).getTint());
            assertNull(fade.getLinePalette());
        }
        plain.close();
        sky.close();
    }

    /**
     * A cycle shows the colors of its hold, then those of each step of its fades, under the light of the moment, in a
     * line palette whose bands keep their rows.
     */
    @Test
    void testCycle()
    {
        final ThemeCycle cycle = new ThemeCycle(List.of(new ThemeCycle.Phase(first, 2.0, 4.0),
                                                        new ThemeCycle.Phase(second, 2.0, 4.0)));
        view = cycle;
        cycle.setLight(LIGHT);

        assertEquals(OPAQUE, show(0));
        assertLine(0, DARK, 0x000000, BRIGHT);
        assertEquals(1, program.getRow(0));
        cycle.setCycleTime(4.0);
        assertEquals(0xFF402010, show(0));
        assertLine(0, 0x442413, 0x402010, BRIGHT);
        assertEquals(1, program.getRow(0));
        cycle.setLight(0x202020);
        assertEquals(0xFF101010, show(0));
        assertLine(0, 0x111213, 0x101010, 0x0E1012);
        cycle.setCycleTime(7.0);
        assertEquals(0xFF202020, show(0));
        assertLine(0, 0x202020, 0x202020, 0x0E1012);
        assertLine(ThemeFixture.HEIGHT - 1, 0x202020, 0x202020, 0x0E1012);
        assertEquals(3, program.getRow(ThemeFixture.HEIGHT - 1));
        cycle.setLight(0xFFFFFF);
        assertEquals(0xFFFFFFFF, show(0));
        assertLine(0, 0xFFFFFF, 0xFFFFFF, ThemeFixture.LIGHT);
        assertEquals(ThemeFixture.MIDDLE, cycle.getLinePalette().getPalette().getColor(3, 1));
    }

    /**
     * In 4 bits, the product is rounded to 4 bits, a source color the theme keeps included; without light, that color
     * is not rounded.
     */
    @Test
    void testLowDepth()
    {
        view = files.create(ThemeFixture.FIRST, "\"colorDepth\": 4, " + SECOND);

        assertEquals(0xFFFFFFFF, show(0));
        assertLine(0, 0xFFFFFF, 0xFFFFFF, ThemeFixture.LIGHT);
        view.setLight(LIGHT);
        assertEquals(0xFF884422, show(0));
        assertLine(0, 0x884422, 0x884422, 0x332211);
        assertEquals(0xFF402010, view.getTintColor("ground"));
    }

    /**
     * The texture store is told once of a light, once of a step, and not of a frame that changes neither, nor of a
     * light set to the color it has.
     */
    @Test
    void testUpdates()
    {
        view = new ThemeCycle(List.of(new ThemeCycle.Phase(first, 2.0, 4.0), new ThemeCycle.Phase(second, 2.0, 4.0)));
        show(0);
        final int start = updates();

        view.setLight(CommandBuffer.NO_TINT);
        view.update(0.5);
        show(0);
        assertEquals(start, updates());
        view.setLight(LIGHT);
        show(0);
        assertEquals(start + 1, updates());
        view.setLight(0x804020);
        show(0);
        assertEquals(start + 1, updates());
        view.update(2.5);
        show(0);
        assertEquals(start + 2, updates());
        view.setLight(OPAQUE);
        view.setLight(LIGHT);
        show(0);
        assertEquals(start + 2, updates());
    }

    /**
     * A scroll under a light writes the lines whose row changed only, whether the rows are those of a theme or those of
     * a cycle, and the frame then has the colors a whole table would have.
     *
     * @param cycling {@code true} for a cycle, {@code false} for a theme.
     */
    @ParameterizedTest
    @ValueSource(booleans =
    {
        false, true
    })
    void testScroll(boolean cycling)
    {
        if (cycling)
        {
            view = new ThemeCycle(List.of(new ThemeCycle.Phase(second, 2.0, 4.0),
                                          new ThemeCycle.Phase(first, 2.0, 4.0)));
        }
        view.setLight(LIGHT);
        show(-8);
        final int[] rows = new int[ThemeFixture.HEIGHT];
        for (int line = 0; line < rows.length; line++)
        {
            rows[line] = program.getRow(line);
        }
        final int[] drawn = files.backend.getLineColors(view.getLinePalette().getHandle());
        final int[] before = drawn.clone();
        final int colors = drawn.length / rows.length;
        Arrays.fill(drawn, UNTOUCHED);

        show(-7);

        int written = 0;
        for (int line = 0; line < rows.length; line++)
        {
            final boolean changed = program.getRow(line) != rows[line];
            assertEquals(changed, drawn[line * colors] != UNTOUCHED, "Line " + line);
            written += changed ? 1 : 0;
        }
        assertTrue(written > 0 && written < rows.length / 2, "Lines written: " + written);

        System.arraycopy(before, 0, drawn, 0, before.length);
        show(-8);
        show(-7);
        final int[] scrolled = drawn.clone();
        view.setLight(OPAQUE);
        show(-7);
        view.setLight(LIGHT);
        show(-7);
        assertArrayEquals(drawn, scrolled);
    }

    /**
     * A light set on a closed view is refused, and the light can still be read.
     */
    @Test
    void testClosed()
    {
        final ThemeFade fade = new ThemeFade(first, second);
        final ThemeCycle cycle = new ThemeCycle(List.of(new ThemeCycle.Phase(first, 1.0, 1.0)));
        for (final ThemeView closed : List.of(fade, cycle, second))
        {
            closed.setLight(LIGHT);
            closed.close();
            assertThrows(IllegalStateException.class, () -> closed.setLight(0));
            assertEquals(LIGHT, closed.getLight());
        }
    }

    /**
     * The store a view puts before the one of the backend gives it everything else as it is.
     */
    @Test
    void testStore()
    {
        final ThemeLines lines = new ThemeBlend(first, second).createLines();
        final int texture = lines.create(1, 1, new int[1]);

        lines.prepare(texture);
        assertTrue(files.backend.isAlive(texture));
        lines.release(texture);
        assertFalse(files.backend.isAlive(texture));
        lines.getPalette().close();
    }

    /**
     * Frames under a light that changes each time, over the steps of the fades of a cycle, allocate nothing.
     */
    @Test
    void testNoAllocation()
    {
        final ThemeCycle cycle = new ThemeCycle(List.of(new ThemeCycle.Phase(first, 2.0, 4.0),
                                                        new ThemeCycle.Phase(second, 2.0, 4.0)));
        view = cycle;
        final LinePalette palette = cycle.getLinePalette();
        final CommandBuffer commands = files.commands;

        final long allocated = AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < ITERATIONS; i++)
            {
                cycle.update(0.05);
                cycle.setLight(i * 0x010305);
                commands.clear();
                cycle.render(commands, i, 0.0, ThemeFixture.WIDTH, ThemeFixture.HEIGHT);
                cycle.apply(program, i % 32);
                palette.resolve(program);
                cycle.getTintColor("ground");
            }
        }, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, "Allocated " + allocated + " bytes");
    }
}
