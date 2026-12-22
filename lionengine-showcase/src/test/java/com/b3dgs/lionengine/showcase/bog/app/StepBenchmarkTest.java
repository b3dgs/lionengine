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
package com.b3dgs.lionengine.showcase.bog.app;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Locale;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.showcase.bog.Faction;
import com.b3dgs.lionengine.showcase.bog.Fixtures;
import com.b3dgs.lionengine.showcase.bog.Fog;
import com.b3dgs.lionengine.showcase.bog.Level;
import com.b3dgs.lionengine.showcase.bog.MapChoice;
import com.b3dgs.lionengine.showcase.bog.Maps;
import com.b3dgs.lionengine.showcase.bog.Match;
import com.b3dgs.lionengine.showcase.bog.Side;
import com.b3dgs.lionengine.showcase.bog.Skill;

/**
 * Measures the time of a step of the rules over a hard demo of ten minutes (ADR-0272, "Performance", ADR-0287
 * decision 13): the map and the factions drawn as the demo of the game draws them, two hard computer players, the fog
 * off; each step timed, the median, the 99th percentile and the largest written to
 * {@value #REPORT} and logged, with the units and buildings of each side at the end. Recorded, not a gate (the page
 * names 2 ms as the median of a match of 80 units and 20 buildings a side): tagged {@value #TAG}, outside the default
 * build (ADR-0079).
 */
@Tag(StepBenchmarkTest.TAG)
final class StepBenchmarkTest
{
    /** Tag of the benchmarks. */
    static final String TAG = "benchmark";
    /** The report. */
    static final String REPORT = "target/benchmark-reports/bog-step.md";
    /** Steps of ten minutes. */
    private static final int STEPS = 10 * 60 * 60;
    /** The seed of the demo. */
    private static final long SEED = 4L;
    /** Nanoseconds in a millisecond. */
    private static final double MILLIS = 1_000_000.0;
    /** The 99th percentile. */
    private static final double PERCENTILE = 0.99;

    /**
     * Times each step of a hard demo of ten minutes.
     *
     * @throws IOException If the report cannot be written.
     */
    @Test
    void testStep() throws IOException
    {
        final long[] times = new long[STEPS];
        final String sides;
        try (Fixtures fixtures = new Fixtures())
        {
            final Demo demo = Demo.create();
            final MapChoice choice = demo.draw(SEED);
            final Maps maps = fixtures.getMaps();
            final Level level = switch (choice)
            {
                case BARROWS -> maps.play(maps.getBarrows());
                case RANDOM -> maps.createRandom(SEED);
                default -> maps.play(maps.getCrossing());
            };
            final Faction first = demo.getFirst();
            final Match match = new Match(level, first, first.getOther(), SEED, Fog.OFF);
            match.getRivals().add(1, Skill.HARD);
            match.getRivals().add(2, Skill.HARD);
            for (int step = 0; step < STEPS; step++)
            {
                final long start = System.nanoTime();
                match.update(Fixtures.STEP);
                times[step] = System.nanoTime() - start;
            }
            sides = describe(match, choice);
            match.close();
        }
        final long[] sorted = times.clone();
        Arrays.sort(sorted);
        final double median = sorted[STEPS / 2] / MILLIS;
        final double high = sorted[(int) (STEPS * PERCENTILE)] / MILLIS;
        final double largest = sorted[STEPS - 1] / MILLIS;
        final String text = String.format(Locale.ROOT,
                                          "## Bog and Bone, a step of the rules (ADR-0287)%n%nJVM %s; a hard demo of "
                                                       + "ten minutes, %d steps, the fog off, recorded, not asserted."
                                                       + "%n%n| Median (ms) | 99th percentile (ms) | Largest (ms) |%n"
                                                       + "|---|---|---|%n| %.3f | %.3f | %.3f |%n%n%s%n",
                                          Runtime.version(),
                                          Integer.valueOf(STEPS),
                                          Double.valueOf(median),
                                          Double.valueOf(high),
                                          Double.valueOf(largest),
                                          sides);
        final Path path = Path.of(REPORT);
        Files.createDirectories(path.getParent());
        Files.writeString(path, text, StandardCharsets.UTF_8);
        final Log log = new Log();
        log.setLevel(LogLevel.INFO);
        log.log(LogLevel.INFO, text);
        assertTrue(median > 0.0);
    }

    /**
     * Describes the end of the demo: its map, the result, the units and buildings of each side.
     *
     * @param match The match.
     * @param choice The map.
     * @return The text.
     */
    private static String describe(Match match, MapChoice choice)
    {
        final StringBuilder text = new StringBuilder(256);
        text.append("Map ").append(choice).append(", result ").append(match.getResult()).append(" at ");
        text.append(Math.round(match.getTime())).append(" s.");
        for (int side = 1; side <= Side.COUNT; side++)
        {
            int units = 0;
            int buildings = 0;
            final Query unitQuery = match.getBoard().getUnits();
            for (int i = 0; i < unitQuery.getCount(); i++)
            {
                units += match.getBoard().getUnit(unitQuery.getId(i)).getSide() == side ? 1 : 0;
            }
            final Query buildingQuery = match.getBoard().getBuildings();
            for (int i = 0; i < buildingQuery.getCount(); i++)
            {
                buildings += match.getBoard().getBuilding(buildingQuery.getId(i)).getSide() == side ? 1 : 0;
            }
            text.append(" Side ").append(side).append(": ").append(units).append(" units, ");
            text.append(buildings).append(" buildings.");
        }
        return text.toString();
    }
}
