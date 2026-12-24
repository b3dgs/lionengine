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

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.graphics.ColorTransform;
import com.b3dgs.lionengine.graphics.LinePalette;
import com.b3dgs.lionengine.graphics.LineProgram;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.testsupport.RecordedCommand;

/**
 * Test {@link ThemeCycle}: at the start, in a hold, in each fade and at the wrap, the frames, the rows of the line
 * palette, the tints and the water of the matching {@link Theme} or {@link ThemeFade}; any time wrapped into the
 * period, the speed, rings of one, two and four phases, the background shared or not, the refusals, and no allocation
 * (REQ-RASTER-009, REQ-PERF-001, ADR-0503).
 */
final class ThemeCycleTest
{
    /** Members of a theme: the steps, the depth, the color of the sky, of the tiles and of the tint, the files. */
    private static final String MEMBERS = """
        "steps": %d, "colorDepth": %d,
        "sky": {"band": %d, "stops": [{"line": 0, "color": "%s"}, {"line": 40, "color": "#FFFFFF"}]},
        "gradation": {"palette": "theme/palette.png", "band": %d,
                      "colors": [{"source": "#405060",
                                  "stops": [{"line": 0, "color": "%4$s"}, {"line": 32, "color": "#000000"}]}]},
        "tints": [{"group": "hills", "color": "%4$s", "amount": %s}],
        "background": "theme/%s.json",
        "water": "theme/%s.json"
        """;
    /** Phase of the night in the ring of four themes. */
    private static final int NIGHT = 3;
    /** Period of the ring of four themes: 2 + 4, 6 + 4, 0 + 2 and 4 + 2 seconds. */
    private static final double PERIOD = 24.0;
    /** Allocation tolerated by the measure, in bytes. */
    private static final long ALLOCATION_TOLERANCE = 1024L;
    /** Rounds of the allocation measure. */
    private static final int ITERATIONS = 10_000;

    /** The files. */
    private final ThemeFixture files = new ThemeFixture();
    /** The themes, closed after the test. */
    private final List<Theme> themes = new ArrayList<>();
    /** The cycle, closed after the test. */
    private ThemeCycle cycle;

    /**
     * Creates the test.
     */
    ThemeCycleTest()
    {
        super();
    }

    /**
     * Closes the cycle and the themes.
     */
    @AfterEach
    void release()
    {
        if (cycle != null)
        {
            cycle.close();
        }
        for (final Theme theme : themes)
        {
            theme.close();
        }
    }

    /**
     * Creates a theme.
     *
     * @param members The members of its file.
     * @return The theme, closed after the test.
     */
    private Theme theme(String members)
    {
        final Theme theme = files.create(ThemeFixture.FIRST, members);
        themes.add(theme);
        return theme;
    }

    /**
     * Creates the ring of four themes: a dawn, a day, a dusk without hold and a night in 4 bits, each with its colors,
     * its steps and its bands.
     *
     * @param nightBackground The name of the background file of the night; {@code hills} for one file in the ring.
     */
    private void createDay(String nightBackground)
    {
        final Theme dawn = theme(MEMBERS.formatted(4, 8, 16, "#C08040", 8, "0.5", "hills", "pond"));
        final Theme day = theme(MEMBERS.formatted(8, 8, 8, "#4080F0", 16, "0.0", "hills", "pond"));
        final Theme dusk = theme(MEMBERS.formatted(2, 8, 48, "#F06020", 8, "0.75", "hills", "lake"));
        final Theme night = theme(MEMBERS.formatted(4, 4, 12, "#102040", 8, "1.0", nightBackground, "lake"));
        cycle = new ThemeCycle(List.of(new ThemeCycle.Phase(dawn, 2.0, 4.0),
                                       new ThemeCycle.Phase(day, 6.0, 4.0),
                                       new ThemeCycle.Phase(dusk, 0.0, 2.0),
                                       new ThemeCycle.Phase(night, 4.0, 2.0)));
    }

    /**
     * Draws a frame of a view.
     *
     * @param view The view.
     * @return The place, the source, the size, the tint and the opacity of the entries, in presentation order.
     */
    private List<String> present(ThemeView view)
    {
        files.commands.clear();
        view.render(files.commands, 5.0, 0.0, ThemeFixture.WIDTH, ThemeFixture.HEIGHT);
        final List<String> entries = new ArrayList<>();
        for (final RecordedCommand entry : files.present())
        {
            entries.add(entry.getLayer()
                        + " at "
                        + entry.getX()
                        + ", "
                        + entry.getY()
                        + " scale "
                        + entry.getScaleY()
                        + " source "
                        + entry.getSourceHeight()
                        + " tint "
                        + Integer.toHexString(entry.getTint())
                        + " alpha "
                        + entry.getAlpha());
        }
        return entries;
    }

    /**
     * Writes and resolves the gradation of a view from the camera line 4.
     *
     * @param view The view.
     * @return The colors of every line of the frame.
     */
    private static List<Integer> resolve(ThemeView view)
    {
        final LineProgram program = new LineProgram(ThemeFixture.HEIGHT);
        view.apply(program, 4);
        final LinePalette palette = view.getLinePalette();
        palette.resolve(program);
        final List<Integer> colors = new ArrayList<>();
        for (int line = 0; line < ThemeFixture.HEIGHT; line++)
        {
            for (int column = 0; column < palette.getPalette().getColorCount(); column++)
            {
                colors.add(palette.getColor(line, column));
            }
        }
        return colors;
    }

    /**
     * Checks that the cycle shows what another view shows.
     *
     * @param expected The view.
     */
    private void assertShows(ThemeView expected)
    {
        assertEquals(present(expected), present(cycle));
        assertEquals(resolve(expected), resolve(cycle));
        assertEquals(expected.getTint("hills"), cycle.getTint("hills"));
        assertEquals(expected.getTintColor("hills"), cycle.getTintColor("hills"));
        assertSame(expected.getWater(), cycle.getWater());
        assertEquals(expected.getTime(), cycle.getTime());
    }

    /**
     * While a theme is alone, at its start and in its hold, the cycle shows the theme itself; the line palette stays
     * the same object.
     *
     * @param time The time in the cycle.
     * @param phase The phase.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "0.0, 0", "1.0, 0", "2.0, 0", "6.0, 1", "9.0, 1", "16.0, 2", "18.0, 3", "21.0, 3", "24.0, 0"
    })
    void testAlone(double time, int phase)
    {
        createDay("clouds");
        final LinePalette palette = cycle.getLinePalette();

        cycle.setCycleTime(time);

        assertShows(themes.get(phase));
        assertSame(palette, cycle.getLinePalette());
        assertEquals(phase, cycle.getIndex());
        assertEquals(0.0, cycle.getWeight());
        assertEquals(1.0, cycle.getPresence(phase));
        assertEquals(0.0, cycle.getPresence((phase + 1) % 4));
    }

    /**
     * In each fade, at a quarter, at the half and at its end, the cycle shows the fade between the two themes.
     *
     * @param time The time in the cycle.
     * @param phase The phase.
     * @param weight The weight of the next theme, before it is rounded to the steps of the phase.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "3.0, 0, 0.25", "4.0, 0, 0.5", "5.999, 0, 1.0", "13.0, 1, 0.25", "14.0, 1, 0.5", "17.0, 2, 0.5",
        "22.5, 3, 0.25", "23.0, 3, 0.5", "23.999, 3, 1.0"
    })
    void testFading(double time, int phase, double weight)
    {
        createDay("clouds");
        final int next = (phase + 1) % 4;

        cycle.setCycleTime(time);

        try (ThemeFade fade = new ThemeFade(themes.get(phase), themes.get(next)))
        {
            fade.follow(0.0, 1.0, weight);
            assertShows(fade);
            assertEquals(fade.getWeight(), cycle.getWeight());
        }
        assertEquals(phase, cycle.getIndex());
        assertEquals(next, cycle.getNextIndex());
        assertEquals(1.0 - weight, cycle.getPresence(phase));
        assertEquals(weight, cycle.getPresence(next));
        assertEquals(0.0, cycle.getPresence((phase + 2) % 4));
    }

    /**
     * Any time is wrapped into the period: beyond it, negative, and a time so small under zero that the period itself
     * would come out.
     */
    @Test
    void testTimeWrapped()
    {
        createDay("hills");

        assertEquals(PERIOD, cycle.getPeriod());
        assertEquals(0.0, cycle.getCycleTime());
        cycle.setCycleTime(PERIOD * 3.0 + 9.0);
        assertEquals(9.0, cycle.getCycleTime());
        assertEquals(1, cycle.getIndex());
        cycle.setCycleTime(-4.0);
        assertEquals(20.0, cycle.getCycleTime());
        assertEquals(NIGHT, cycle.getIndex());
        cycle.setCycleTime(-PERIOD);
        assertEquals(0.0, cycle.getCycleTime());
        cycle.setCycleTime(-Double.MIN_VALUE);
        assertEquals(0.0, cycle.getCycleTime());
        assertEquals(0, cycle.getIndex());
        cycle.setCycleTime(cycle.getStart(NIGHT));
        assertEquals(18.0, cycle.getCycleTime());
        assertEquals(NIGHT, cycle.getIndex());
    }

    /**
     * An update advances every theme once by the time given and the cycle by that time multiplied by the speed, past
     * the end of the ring; a speed of zero stops the hour.
     */
    @Test
    void testUpdate()
    {
        createDay("clouds");

        assertEquals(1.0, cycle.getSpeed());
        cycle.update(4.0);
        assertEquals(4.0, cycle.getCycleTime());
        cycle.setSpeed(8.0);
        cycle.update(2.0);
        assertEquals(20.0, cycle.getCycleTime());
        cycle.update(0.75);
        assertEquals(2.0, cycle.getCycleTime());
        assertEquals(0, cycle.getIndex());
        cycle.setSpeed(0.0);
        cycle.update(1.0);
        assertEquals(2.0, cycle.getCycleTime());
        assertEquals(0.0, cycle.getSpeed());
        for (final Theme theme : themes)
        {
            assertEquals(7.75, theme.getTime());
        }
        assertEquals(7.75, cycle.getTime());
    }

    /**
     * When every theme names the same background file, the one of the first theme is drawn for the whole cycle, opaque,
     * so that a tint given to its layers by the hour holds; when one names another file, there is no such background.
     */
    @Test
    void testBackground()
    {
        createDay("hills");
        final Background background = cycle.getBackground();
        assertSame(themes.get(0).getBackground(), background);

        for (int second = 0; second < (int) PERIOD; second++)
        {
            cycle.setCycleTime(second + 0.5);
            final int tint = cycle.getTintColor("hills");
            background.getParallax("hills").setTint(tint);
            final List<String> hills = present(cycle).stream().filter(entry -> entry.startsWith("1 ")).toList();
            final String end = " tint " + Integer.toHexString(tint) + " alpha 1.0";
            assertFalse(hills.isEmpty());
            assertTrue(hills.stream().allMatch(entry -> entry.endsWith(end)), () -> hills + end);
        }
        cycle.close();

        createDay("clouds");
        assertNull(cycle.getBackground());
    }

    /**
     * A cycle has no background when a theme has none, the first or another one.
     *
     * @param first The members of the first theme.
     */
    @ParameterizedTest
    @ValueSource(strings =
    {
        "", "\"background\": \"theme/hills.json\""
    })
    void testNoBackground(String first)
    {
        cycle = new ThemeCycle(List.of(new ThemeCycle.Phase(theme(first), 1.0, 1.0),
                                       new ThemeCycle.Phase(theme(""), 1.0, 1.0)));

        assertNull(cycle.getBackground());
        assertNull(cycle.getLinePalette());
        assertNull(cycle.getWater());
        final LineProgram program = new LineProgram(ThemeFixture.HEIGHT);
        cycle.apply(program, 10);
        assertEquals(0, program.getCameraY());
    }

    /**
     * A ring of one theme shows it at every time.
     */
    @Test
    void testOnePhase()
    {
        final Theme theme = theme(MEMBERS.formatted(4, 8, 16, "#C08040", 8, "0.5", "hills", "pond"));
        cycle = new ThemeCycle(List.of(new ThemeCycle.Phase(theme, 1.0, 1.0)));

        for (double time = 0.0; time < 2.0; time += 0.25)
        {
            cycle.setCycleTime(time);
            assertShows(theme);
            assertEquals(0, cycle.getIndex());
            assertEquals(0, cycle.getNextIndex());
            assertEquals(1.0, cycle.getPresence(0));
        }
        cycle.update(1.0);
        assertEquals(1.0, theme.getTime());
    }

    /**
     * In a ring of two phases, each fades to the other; a theme in two phases of a ring is advanced once.
     */
    @Test
    void testTwoPhases()
    {
        final String sky = "\"steps\": 2, \"sky\": {\"band\": 48, \"stops\": [{\"line\": 0, \"color\": \"%s\"}]}";
        final Theme black = theme(sky.formatted("#000000"));
        final Theme white = theme(sky.formatted("#FFFFFF"));
        final ThemeCycle.Phase twilight = new ThemeCycle.Phase(black, 0.0, 2.0);
        cycle = new ThemeCycle(List.of(twilight, new ThemeCycle.Phase(white, 0.0, 2.0)));
        final String opaque = " tint ff";
        final StringBuilder tints = new StringBuilder();
        for (int i = 0; i < 5; i++)
        {
            final String band = present(cycle).get(0);
            final int start = band.indexOf(opaque) + opaque.length();
            tints.append(band, start, start + 2).append(' ');
            cycle.update(1.0);
        }
        assertEquals("00 80 ff 80 00 ", tints.toString());
        assertEquals(5.0, black.getTime());
        cycle.close();

        cycle = new ThemeCycle(List.of(twilight, new ThemeCycle.Phase(white, 0.0, 2.0), twilight));
        cycle.update(1.0);
        assertEquals(6.0, black.getTime());
        assertEquals(6.0, white.getTime());
    }

    /**
     * The color to multiply with is white moved toward the color of the group by its amount; no tint for a group that
     * is not listed.
     */
    @Test
    void testTintColor()
    {
        createDay("hills");

        assertEquals(0xFFE0C0A0, cycle.getTintColor("hills"));
        assertEquals(CommandBuffer.NO_TINT, cycle.getTintColor("soldiers"));
        assertSame(ColorTransform.NONE, cycle.getTint("soldiers"));
        cycle.setCycleTime(cycle.getStart(1));
        assertEquals(CommandBuffer.NO_TINT, cycle.getTintColor("hills"));
        cycle.setCycleTime(cycle.getStart(NIGHT));
        assertEquals(0xFF112244, cycle.getTintColor("hills"));
        assertEquals(0xFF112244, themes.get(NIGHT).getTintColor("hills"));
    }

    /**
     * No phase, a missing phase or theme, times refused and neighbours that cannot fade, the last and the first
     * included, are refused.
     */
    @Test
    void testRefused()
    {
        final Theme plain = theme("");
        final Theme colored = theme("\"gradation\": {\"palette\": \"theme/palette.png\"}");
        final Theme other = theme("\"gradation\": {\"palette\": \"theme/other.png\"}");
        final Theme taller = new Theme(plain.getDefinition(), files.cache, files.backend, ThemeFixture.HEIGHT + 1);
        themes.add(taller);
        final ThemeCycle.Phase phase = new ThemeCycle.Phase(plain, 1.0, 1.0);
        final ThemeCycle.Phase huge = new ThemeCycle.Phase(plain, Double.MAX_VALUE, Double.MAX_VALUE);

        assertThrows(IllegalArgumentException.class, () -> new ThemeCycle.Phase(null, 1.0, 1.0));
        assertThrows(IllegalArgumentException.class, () -> new ThemeCycle.Phase(plain, -1.0, 1.0));
        assertThrows(IllegalArgumentException.class, () -> new ThemeCycle.Phase(plain, Double.NaN, 1.0));
        assertThrows(IllegalArgumentException.class, () -> new ThemeCycle.Phase(plain, 1.0, 0.0));
        assertThrows(IllegalArgumentException.class, () -> new ThemeCycle.Phase(plain, 1.0, Double.POSITIVE_INFINITY));
        assertRefused(null);
        assertRefused(List.of());
        assertRefused(Collections.singletonList(null));
        assertRefused(List.of(huge));
        assertRefused(List.of(phase, new ThemeCycle.Phase(colored, 1.0, 1.0)));
        assertRefused(List.of(phase, phase, new ThemeCycle.Phase(taller, 1.0, 1.0)));
        assertRefused(List.of(new ThemeCycle.Phase(colored, 1.0, 1.0), new ThemeCycle.Phase(other, 1.0, 1.0)));

        plain.close();
        final List<ThemeCycle.Phase> closed = List.of(phase);
        assertThrows(IllegalStateException.class, () -> new ThemeCycle(closed));
    }

    /**
     * Checks that phases are refused.
     *
     * @param phases The phases.
     */
    private static void assertRefused(List<ThemeCycle.Phase> phases)
    {
        assertThrows(IllegalArgumentException.class, () -> new ThemeCycle(phases));
    }

    /**
     * A time, a speed or a phase that does not exist is refused and changes nothing.
     */
    @Test
    void testRefusedValues()
    {
        createDay("hills");
        cycle.setCycleTime(5.0);

        assertThrows(IllegalArgumentException.class, () -> cycle.setCycleTime(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> cycle.setCycleTime(Double.NEGATIVE_INFINITY));
        assertThrows(IllegalArgumentException.class, () -> cycle.setSpeed(-1.0));
        assertThrows(IllegalArgumentException.class, () -> cycle.setSpeed(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> cycle.update(-1.0));
        cycle.setSpeed(Double.MAX_VALUE);
        assertThrows(IllegalArgumentException.class, () -> cycle.update(2.0));
        assertThrows(IllegalArgumentException.class, () -> cycle.apply(null, 0));
        assertThrows(IllegalArgumentException.class, () -> cycle.render(null, 0.0, 0.0, 1, 1));
        assertThrows(IndexOutOfBoundsException.class, () -> cycle.getStart(4));
        assertThrows(IndexOutOfBoundsException.class, () -> cycle.getStart(-1));
        assertThrows(IndexOutOfBoundsException.class, () -> cycle.getPresence(4));
        assertEquals(5.0, cycle.getCycleTime());
        assertEquals(0.0, cycle.getTime());
    }

    /**
     * The close releases the line palette of the cycle, not the themes, and the cycle then refuses to be used.
     */
    @Test
    void testClose()
    {
        createDay("hills");
        final int handle = cycle.getLinePalette().getHandle();
        final LineProgram program = new LineProgram(ThemeFixture.HEIGHT);
        final CommandBuffer commands = files.commands;
        assertFalse(cycle.isClosed());

        cycle.close();
        cycle.close();

        assertTrue(cycle.isClosed());
        assertNull(files.backend.getLinePalette(handle));
        assertFalse(themes.get(0).isClosed());
        assertNotNull(files.backend.getLinePalette(themes.get(0).getLinePalette().getHandle()));
        assertThrows(IllegalStateException.class, () -> cycle.update(1.0));
        assertThrows(IllegalStateException.class, () -> cycle.setCycleTime(1.0));
        assertThrows(IllegalStateException.class, () -> cycle.render(commands, 0.0, 0.0, 1, 1));
        assertThrows(IllegalStateException.class, () -> cycle.apply(program, 0));
        assertThrows(IllegalStateException.class, () -> cycle.getTint("hills"));
        assertThrows(IllegalStateException.class, () -> cycle.getTintColor("hills"));
        assertThrows(IllegalStateException.class, cycle::getLinePalette);
        assertThrows(IllegalStateException.class, cycle::getBackground);
        assertThrows(IllegalStateException.class, cycle::getWater);
    }

    /**
     * Advancing, setting the time, drawing, writing and resolving the gradation and tinting allocate nothing, over
     * many turns of the ring.
     */
    @Test
    void testNoAllocation()
    {
        createDay("clouds");
        final LineProgram program = new LineProgram(ThemeFixture.HEIGHT);
        final LinePalette palette = cycle.getLinePalette();
        final CommandBuffer commands = files.commands;

        final long allocated = AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < ITERATIONS; i++)
            {
                cycle.update(0.05);
                cycle.setCycleTime(cycle.getCycleTime() - 0.01);
                commands.clear();
                cycle.render(commands, i, 0.0, ThemeFixture.WIDTH, ThemeFixture.HEIGHT);
                cycle.apply(program, i % 32);
                palette.resolve(program);
                cycle.getTint("hills");
                cycle.getTintColor("hills");
                cycle.getWater();
                cycle.getPresence(NIGHT);
            }
        }, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, "Allocated " + allocated + " bytes");
    }
}
