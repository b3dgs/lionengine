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
package com.b3dgs.lionengine.dynamics;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
import com.b3dgs.lionengine.physics.ConvexPolygon;

/**
 * The wall-clock benchmark of the rigid bodies (REQ-DYN-003, ADR-0079, ADR-0231): the step of 1,000 boxes, circles and
 * polygons piled in a bin of tiles, settled, measured with the sleeping off (every contact solved at each step), then
 * on; reported only, no document stating a budget.
 *
 * <p>
 * Tagged {@value #TAG}: the blocking build leaves it out; the {@code benchmark} profile runs it, in the non-blocking
 * trend job of the CI. The results are written to the build output and to {@value #REPORT}.
 * </p>
 */
@Tag(DynamicsBenchmarkTest.TAG)
final class DynamicsBenchmarkTest
{
    /** The JUnit tag of the benchmarks. */
    static final String TAG = "benchmark";
    /** The report file, relative to the module directory. */
    static final String REPORT = "target/benchmark-reports/dynamics.md";
    /** Step, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** Bodies. */
    private static final int BODIES = 1000;
    /** Columns of bodies. */
    private static final int COLUMNS = 40;
    /** Columns of the bin, walls included. */
    private static final int BIN_COLUMNS = 46;
    /** Rows of the bin, floor included. */
    private static final int BIN_ROWS = 40;
    /** Steps run to settle the pile before the first measure. */
    private static final int SETTLE = 1200;
    /** Warm-up steps of each measure. */
    private static final int WARMUP = 600;
    /** Measured steps of each measure. */
    private static final int STEPS = 2000;
    /** Nanoseconds per microsecond. */
    private static final double MICROS = 1000.0;

    /**
     * Measures and reports the step of the settled pile, sleeping off then on.
     *
     * @throws IOException If the report cannot be written.
     */
    @Test
    void testStep() throws IOException
    {
        final Scene scene = new Scene();
        scene.system.setShapeQuery(new TileBin(BIN_COLUMNS, BIN_ROWS));
        final long[] ids = pile(scene);
        scene.world.flush();
        scene.system.getSettings().setSleepEnabled(false);
        scene.run(SETTLE, STEP);

        final StepStatistics awake = StepHarness.measure(scene.world, STEP, WARMUP, STEPS);
        final int awakeSolved = scene.system.getSolvedCount();
        final int awakeSleeping = sleeping(scene, ids);
        scene.system.getSettings().setSleepEnabled(true);
        final StepStatistics asleep = StepHarness.measure(scene.world, STEP, WARMUP, STEPS);
        final int asleepSolved = scene.system.getSolvedCount();
        final int asleepSleeping = sleeping(scene, ids);

        final StringBuilder report = new StringBuilder(1024);
        report.append("## Rigid bodies step benchmark (REQ-DYN-003, ADR-0231)\n\n")
              .append("JVM ")
              .append(Runtime.version())
              .append(", ")
              .append(System.getProperty("os.name"))
              .append(' ')
              .append(System.getProperty("os.arch"))
              .append(", ")
              .append(Runtime.getRuntime().availableProcessors())
              .append(" processors; ")
              .append(String.format(Locale.ROOT, "%,d", BODIES))
              .append(" boxes, circles and polygons of 0.8 m to 0.9 m piled in a bin of 1 m tiles, settled ")
              .append(SETTLE)
              .append(" steps of 1/60 s; ")
              .append(WARMUP)
              .append(" warm-up steps, ")
              .append(STEPS)
              .append(" measured steps; default settings; reported, not asserted (ADR-0079).\n\n")
              .append("| Sleeping | Median (µs) | p90 (µs) | p99 (µs) | Max (µs) | Mean (µs) | Solved contacts |")
              .append(" Sleeping bodies |\n")
              .append("|---|---|---|---|---|---|---|---|\n");
        row(report, "off", awake, awakeSolved, awakeSleeping);
        row(report, "on", asleep, asleepSolved, asleepSleeping);
        report.append("\nMedian ratio on / off: ").append(format(asleep.median() / awake.median())).append(".\n");
        final String text = report.toString();
        final Path path = Path.of(REPORT);
        Files.createDirectories(path.getParent());
        Files.writeString(path, text, StandardCharsets.UTF_8);
        final Log log = new Log();
        log.setLevel(LogLevel.INFO);
        log.log(LogLevel.INFO, text);

        assertTrue(awakeSolved > BODIES / 2, "Too few contacts in the pile");
        assertEquals(0, awakeSleeping, "A body slept with the sleeping off");
    }

    /**
     * Adds the bodies, in rows above the floor of the bin.
     *
     * @param scene The scene.
     * @return The body IDs.
     */
    private static long[] pile(Scene scene)
    {
        final long[] ids = new long[BODIES];
        for (int i = 0; i < BODIES; i++)
        {
            final int row = i / COLUMNS;
            final int column = i % COLUMNS;
            final double x = column - COLUMNS / 2.0 + 0.5 + row % 2 * 0.2;
            final double y = 0.5 + row * 1.05;
            final int kind = (row + column) % 3;
            if (kind == 0)
            {
                ids[i] = scene.addBox(BodyType.DYNAMIC, x, y, 0.4, 0.4);
            }
            else if (kind == 1)
            {
                ids[i] = scene.addCircle(BodyType.DYNAMIC, x, y, 0.45);
            }
            else
            {
                ids[i] = scene.add(BodyType.DYNAMIC, x, y, 10.0 * row, new ConvexPolygon(new double[]
                {
                    -0.45, -0.4, 0.45, -0.4, 0.3, 0.4, -0.3, 0.4
                }));
            }
        }
        return ids;
    }

    /**
     * Returns the number of sleeping bodies.
     *
     * @param scene The scene.
     * @param ids The body IDs.
     * @return The number of sleeping bodies.
     */
    private static int sleeping(Scene scene, long[] ids)
    {
        int count = 0;
        for (final long id : ids)
        {
            if (scene.body(id).isSleeping())
            {
                count++;
            }
        }
        return count;
    }

    /**
     * Appends a result row.
     *
     * @param report The report.
     * @param sleeping The state of the sleeping.
     * @param statistics The statistics.
     * @param solved The contacts solved at the last step.
     * @param asleep The sleeping bodies at the last step.
     */
    private static void row(StringBuilder report, String sleeping, StepStatistics statistics, int solved, int asleep)
    {
        report.append("| ")
              .append(sleeping)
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
              .append(" | ")
              .append(solved)
              .append(" | ")
              .append(asleep)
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
