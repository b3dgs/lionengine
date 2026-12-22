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
package com.b3dgs.lionengine.traits;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.ecs.StepHarness;
import com.b3dgs.lionengine.ecs.StepHarness.StepStatistics;
import com.b3dgs.lionengine.ecs.World;

/**
 * The wall-clock benchmark of the flocking (REQ-STD-020, REQ-STD-021, ADR-0079, ADR-0262, ADR-0279): the step of a
 * flock of 200 then 1,000 objects that separate, align, keep together, avoid the walls and the pillars and fly, with
 * the movement and the collision; each object reads, for each of its three behaviors of the neighbours, either the
 * whole flock through a {@link NeighbourGrid} of one cell, so the cost grows with the square of the size, or the cells
 * around it of a grid with cells of the radius of the alignment over the room; the grid is built each step. Reported
 * only, no document stating a budget.
 *
 * <p>
 * Tagged {@value #TAG}: the blocking build leaves it out; the {@code benchmark} profile runs it, in the non-blocking
 * trend job of the CI. The results are written to the build output and to {@value #REPORT}.
 * </p>
 */
@Tag(FlockBenchmarkTest.TAG)
final class FlockBenchmarkTest
{
    /** The JUnit tag of the benchmarks. */
    static final String TAG = "benchmark";
    /** The report file, relative to the module directory. */
    static final String REPORT = "target/benchmark-reports/flock.md";
    /** The step, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** The small flock. */
    private static final int SMALL = 200;
    /** The large flock. */
    private static final int LARGE = 1000;
    /** Columns of the flock at the start. */
    private static final int COLUMNS = 25;
    /** Spacing of the flock at the start, in meters. */
    private static final double SPACING = 0.8;
    /** Warm-up steps of each measure. */
    private static final int WARMUP = 300;
    /** Measured steps of each measure. */
    private static final int STEPS = 600;
    /** The neighbours read through a grid of one cell, the whole query. */
    private static final String WHOLE = "whole query";
    /** The neighbours read through a grid. */
    private static final String GRID = "grid";
    /** Nanoseconds per microsecond. */
    private static final double MICROS = 1000.0;

    /**
     * Measures and reports the step of both flocks.
     *
     * @throws IOException If the report cannot be written.
     */
    @Test
    void testStep() throws IOException
    {
        final StepStatistics small = measure(SMALL, false);
        final StepStatistics large = measure(LARGE, false);
        final StepStatistics smallGrid = measure(SMALL, true);
        final StepStatistics largeGrid = measure(LARGE, true);

        final StringBuilder report = new StringBuilder(1024);
        report.append("## Flock step benchmark (REQ-STD-020, REQ-STD-021, ADR-0262, ADR-0279)\n\n")
              .append("JVM ")
              .append(Runtime.version())
              .append(", ")
              .append(System.getProperty("os.name"))
              .append(' ')
              .append(System.getProperty("os.arch"))
              .append(", ")
              .append(Runtime.getRuntime().availableProcessors())
              .append(" processors; objects of 0.5 m flying right from a grid of ")
              .append(COLUMNS)
              .append(" columns, 0.8 m apart, in a room with pillars: separation, alignment, cohesion, avoidance and")
              .append(" a seek each step, then the movement and the collision; ")
              .append(WARMUP)
              .append(" warm-up steps, ")
              .append(STEPS)
              .append(" measured steps; the neighbours over the whole query (a grid of one cell) or a grid of cells of ")
              .append(FlockSystem.NEIGHBOUR_RADIUS)
              .append(" m over the room, built each step; reported, not asserted (ADR-0079).\n\n")
              .append("| Objects | Neighbours | Median (µs) | p90 (µs) | p99 (µs) | Max (µs) | Mean (µs) |\n")
              .append("|---|---|---|---|---|---|---|\n");
        row(report, SMALL, WHOLE, small);
        row(report, LARGE, WHOLE, large);
        row(report, SMALL, GRID, smallGrid);
        row(report, LARGE, GRID, largeGrid);
        report.append("\nMedian ratio 1,000 / 200: ")
              .append(format(large.median() / small.median()))
              .append(" over the whole query, ")
              .append(format(largeGrid.median() / smallGrid.median()))
              .append(" through the grid; whole query / grid at 1,000 objects: ")
              .append(format(large.median() / largeGrid.median()))
              .append(".\n");
        final String text = report.toString();
        final Path path = Path.of(REPORT);
        Files.createDirectories(path.getParent());
        Files.writeString(path, text, StandardCharsets.UTF_8);
        final Log log = new Log();
        log.setLevel(LogLevel.INFO);
        log.log(LogLevel.INFO, text);

        assertTrue(large.median() > small.median(), "A larger flock should cost more");
        assertTrue(largeGrid.median() > smallGrid.median(), "A larger flock should cost more through the grid");
    }

    /**
     * Builds a flock in its room and measures its step.
     *
     * @param objects The number of objects.
     * @param grid {@code true} to read the neighbours through a grid over the room, {@code false} through a grid of one
     *            cell, the whole query.
     * @return The statistics of the step.
     */
    private static StepStatistics measure(int objects, boolean grid)
    {
        final int rows = (objects + COLUMNS - 1) / COLUMNS;
        final double width = COLUMNS * SPACING + 30.0;
        final double height = rows * SPACING + 10.0;
        final World world = new World();
        final NeighbourGrid neighbours = grid
                ? new NeighbourGrid(0.0, 0.0, width, height, FlockSystem.NEIGHBOUR_RADIUS, objects)
                : FlockScene.createWhole(objects);
        final FlockScene scene = new FlockScene(world, FlockWalls.room(width, height), neighbours);
        for (double x = COLUMNS * SPACING + 6.0; x < width - 3.0; x += 6.0)
        {
            for (double y = 3.0; y < height - 2.0; y += 6.0)
            {
                scene.addPillar(x, y, 0.6);
            }
        }
        scene.addGrid(objects, COLUMNS, 1.0, 5.0, SPACING, SPACING);
        world.flush();
        return StepHarness.measure(world, STEP, WARMUP, STEPS);
    }

    /**
     * Appends a result row.
     *
     * @param report The report.
     * @param objects The number of objects.
     * @param neighbours How the neighbours are read.
     * @param statistics The statistics.
     */
    private static void row(StringBuilder report, int objects, String neighbours, StepStatistics statistics)
    {
        report.append("| ")
              .append(String.format(Locale.ROOT, "%,d", objects))
              .append(" | ")
              .append(neighbours)
              .append(" | ")
              .append(format(statistics.median() / MICROS))
              .append(" | ")
              .append(format(statistics.p90() / MICROS))
              .append(" | ")
              .append(format(statistics.p99() / MICROS))
              .append(" | ")
              .append(format(statistics.max() / MICROS))
              .append(" | ")
              .append(format(statistics.mean() / MICROS))
              .append(" |\n");
    }

    /**
     * Formats a value with one decimal.
     *
     * @param value The value.
     * @return The text.
     */
    private static String format(double value)
    {
        return String.format(Locale.ROOT, "%.1f", value);
    }
}
