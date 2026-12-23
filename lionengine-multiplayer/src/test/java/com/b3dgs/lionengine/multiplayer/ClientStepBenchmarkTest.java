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
package com.b3dgs.lionengine.multiplayer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Locale;
import java.util.function.IntSupplier;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.network.ServerConfig;
import com.b3dgs.lionengine.traits.MovementSystem;

/**
 * The wall-clock benchmark of the step of a {@link ClientWorld} (ADR-0474): every object replicated moves, so that
 * each snapshot holds them all and the interpolation presents them all at each step; beside it, the part of that step
 * which reads the format of the two snapshots interpolated again (two {@link SnapshotCursor}s walked over every
 * object), and the check of a snapshot, once per snapshot. Reported only, no document stating a budget.
 *
 * <p>
 * Tagged {@value #TAG}: the blocking build leaves it out; the {@code benchmark} profile runs it. The results are
 * written to the build output and to {@value #REPORT}.
 * </p>
 */
@Tag(ClientStepBenchmarkTest.TAG)
final class ClientStepBenchmarkTest
{
    /** The JUnit tag of the benchmarks. */
    static final String TAG = "benchmark";
    /** The report file, relative to the module directory. */
    static final String REPORT = "target/benchmark-reports/client-step.md";
    /** Objects replicated, by measure. */
    private static final int[] OBJECTS =
    {
        50, 200, 500
    };
    /** Warm-up steps. */
    private static final int WARMUP = 6000;
    /** Measured steps. */
    private static final int STEPS = 6000;
    /** The 99th percentile. */
    private static final double HIGH = 0.99;
    /** Nanoseconds per microsecond. */
    private static final double MICROS = 1000.0;

    /** Keeps the results of the reads, so that they are not optimized away. */
    private int sink;

    /**
     * Measures and reports the step of a client world for each number of objects.
     *
     * @throws IOException If the report cannot be written.
     */
    @Test
    void testStep() throws IOException
    {
        final StringBuilder report = new StringBuilder(1024);
        report.append(String.format(Locale.ROOT,
                                    "## Client step benchmark (ADR-0474)%n%nJVM %s, %s %s, %d processors; balls that "
                                                 + "all move, a snapshot every %d steps, %d warm-up and %d measured "
                                                 + "steps; reported, not asserted (ADR-0079).%n%n| Objects | Bytes of a "
                                                 + "snapshot | Client step, median (µs) | p99 (µs) | Two cursors, "
                                                 + "median (µs) | Share of the step | Check of a snapshot, median (µs) "
                                                 + "|%n|---|---|---|---|---|---|---|%n",
                                    Runtime.version(),
                                    System.getProperty("os.name"),
                                    System.getProperty("os.arch"),
                                    Integer.valueOf(Runtime.getRuntime().availableProcessors()),
                                    Integer.valueOf(ServerConfig.DEFAULT_SNAPSHOT_INTERVAL),
                                    Integer.valueOf(WARMUP),
                                    Integer.valueOf(STEPS)));
        for (final int objects : OBJECTS)
        {
            measure(objects, report);
        }
        final String text = report.toString();
        final Path path = Path.of(REPORT);
        Files.createDirectories(path.getParent());
        Files.writeString(path, text, StandardCharsets.UTF_8);
        final Log log = new Log();
        log.setLevel(LogLevel.INFO);
        log.log(LogLevel.INFO, text);
        assertNotEquals(0, sink);
    }

    /**
     * Measures the step of a client world and the reads of its snapshots.
     *
     * @param objects The number of objects.
     * @param report The report, to which a row is added.
     */
    private void measure(int objects, StringBuilder report)
    {
        try (ReplicationRig rig = new ReplicationRig())
        {
            final ReplicationRig.ServerSide server = rig.getServer();
            server.world.addSystem(new MovementSystem(server.world));
            for (int i = 0; i < objects; i++)
            {
                server.ball(0, i, 1.0 + i);
            }
            final ReplicationRig.ClientSide client = rig.join("Ann");
            rig.run(ServerConfig.DEFAULT_SNAPSHOT_INTERVAL);
            final SnapshotMessage snapshot = client.kinds.getLastComplete();

            final long[] steps = new long[STEPS];
            for (int i = -WARMUP; i < STEPS; i++)
            {
                rig.getTime().advance(ReplicationRig.STEP_NANOS);
                server.replica.update(ReplicationRig.STEP);
                final long start = System.nanoTime();
                client.replica.update(ReplicationRig.STEP);
                steps[Math.max(0, i)] = System.nanoTime() - start;
            }
            assertEquals(objects, client.state().size());

            final int traits = client.schema.getTraitCount();
            final SnapshotCursor older = new SnapshotCursor(traits);
            final SnapshotCursor newer = new SnapshotCursor(traits);
            final long[] walks = time(() -> walk(older, snapshot) + walk(newer, snapshot));
            final SnapshotDecoder decoder = new SnapshotDecoder(client.schema);
            final long[] checks = time(() -> decoder.decode(snapshot) ? 1 : 0);
            final double step = quantile(steps, 0.5);
            final double walked = quantile(walks, 0.5);
            report.append(String.format(Locale.ROOT,
                                        "| %d | %,d | %.1f | %.1f | %.1f | %.0f %% | %.1f |%n",
                                        Integer.valueOf(objects),
                                        Integer.valueOf(snapshot.getLength()),
                                        Double.valueOf(step),
                                        Double.valueOf(quantile(steps, HIGH)),
                                        Double.valueOf(walked),
                                        Double.valueOf(walked / step * 100.0),
                                        Double.valueOf(quantile(checks, 0.5))));
        }
    }

    /**
     * Times a read, once warm.
     *
     * @param read The read.
     * @return The times, in nanoseconds.
     */
    private long[] time(IntSupplier read)
    {
        final long[] times = new long[STEPS];
        for (int i = -WARMUP; i < STEPS; i++)
        {
            final long start = System.nanoTime();
            sink += read.getAsInt();
            times[Math.max(0, i)] = System.nanoTime() - start;
        }
        return times;
    }

    /**
     * Walks a cursor over every object of a snapshot.
     *
     * @param cursor The cursor.
     * @param snapshot The snapshot, complete.
     * @return {@code 1} once past the last object.
     */
    private static int walk(SnapshotCursor cursor, SnapshotMessage snapshot)
    {
        cursor.start(snapshot);
        cursor.seek(SnapshotCursor.END);
        int past = 0;
        if (!cursor.holds(1, 0))
        {
            past = 1;
        }
        return past;
    }

    /**
     * Returns a quantile of times, in microseconds.
     *
     * @param times The times, in nanoseconds.
     * @param quantile The quantile, in {@code [0, 1[}.
     * @return The time under which this part of them is.
     */
    private static double quantile(long[] times, double quantile)
    {
        final long[] sorted = times.clone();
        Arrays.sort(sorted);
        return sorted[(int) (sorted.length * quantile)] / MICROS;
    }
}
