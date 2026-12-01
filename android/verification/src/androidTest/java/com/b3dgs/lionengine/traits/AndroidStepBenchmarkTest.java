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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeTrue;

import java.util.Locale;

import org.junit.Test;
import org.junit.runner.RunWith;

import android.os.Build;
import android.os.Debug;
import android.util.Log;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.b3dgs.lionengine.ecs.StepHarness;
import com.b3dgs.lionengine.ecs.StepHarness.StepStatistics;

/**
 * The step benchmark of REQ-ECS-009 on an Android device, for the Android tier of REQ-PERF-002: the scene of the JVM
 * benchmark {@code StepBenchmarkTest} (1,000 and 10,000 objects with the 4 standard traits and their five systems,
 * {@link BenchmarkWorld}), its sources copied by the task {@code sharedBenchmark} (ADR-0079, ADR-0081, ADR-0117,
 * ADR-0145).
 *
 * <p>
 * It runs only when the instrumentation argument {@value #ARGUMENT} is {@code true}, which no CI build passes:
 * {@code ./gradlew :verification:connectedDebugAndroidTest
 * -Pandroid.testInstrumentationRunnerArguments.benchmark=true} on the reference device of ADR-0117; otherwise it is
 * skipped. In the package of the scene, which is package-private. For each population: {@value #WARMUP} warm-up steps,
 * {@value #STEPS} measured steps (median, 90th and 99th percentiles, maximum, mean), then the bytes the test thread
 * allocates over {@value #STEPS} more steps ({@link Debug#getThreadAllocSize()}, the per-thread counter of the runtime;
 * the report says when the runtime does not count). The report is in the log (tag {@value #TAG}) and in the messages of
 * the assertions: the median step of 1,000 objects within the frame budget of 16.6 ms (REQ-PERF-002), and no byte
 * allocated per step at 1,000 objects in steady state (REQ-ECS-009, REQ-RT-006) when the runtime counts. The owner
 * records it in {@code docs/testing.md}.
 * </p>
 */
@RunWith(AndroidJUnit4.class)
public final class AndroidStepBenchmarkTest
{
    /** Instrumentation argument running the benchmark. */
    private static final String ARGUMENT = "benchmark";
    /** Log tag of the report. */
    private static final String TAG = "lionengine";
    /** The benchmark population. */
    private static final int OBJECTS = 1000;
    /** The scaling population. */
    private static final int SCALING_OBJECTS = 10_000;
    /** Warm-up steps. */
    private static final int WARMUP = 5000;
    /** Measured steps. */
    private static final int STEPS = 10_000;
    /** Frame budget, in nanoseconds (REQ-PERF-002). */
    private static final double BUDGET = 16_600_000.0;
    /** Bytes allocated to check that the runtime counts. */
    private static final int PROBE = 4096;
    /** Nanoseconds per microsecond. */
    private static final double MICROS = 1000.0;

    /** Sink of the probe allocation, so that it is not removed. */
    private static volatile Object sink;

    /**
     * Creates the test.
     */
    public AndroidStepBenchmarkTest()
    {
        super();
    }

    /**
     * Returns the bytes the test thread allocates while running steps, or {@code -1} if the runtime does not count.
     *
     * @param scene The scene, warmed up.
     * @param steps The steps.
     * @return The bytes, {@code -1} if not counted.
     */
    @SuppressWarnings("deprecation")
    private static long allocated(BenchmarkWorld scene, int steps)
    {
        Debug.resetThreadAllocCount();
        Debug.resetThreadAllocSize();
        Debug.startAllocCounting();
        sink = new byte[PROBE];
        final long probe = Debug.getThreadAllocSize();
        Debug.resetThreadAllocSize();
        scene.run(steps);
        final long bytes = Debug.getThreadAllocSize();
        Debug.stopAllocCounting();
        return probe < PROBE ? -1L : bytes;
    }

    /**
     * Formats a duration in microseconds.
     *
     * @param nanos The duration, in nanoseconds.
     * @return The text, one decimal.
     */
    private static String micros(double nanos)
    {
        return String.format(Locale.ROOT, "%.1f", nanos / MICROS);
    }

    /**
     * Appends the row of a population.
     *
     * @param report The report.
     * @param objects The population.
     * @param statistics The step statistics.
     * @param bytes The bytes allocated over {@value #STEPS} steps, {@code -1} if not counted.
     */
    private static void row(StringBuilder report, int objects, StepStatistics statistics, long bytes)
    {
        report.append("| ")
              .append(objects)
              .append(" × 4 | ")
              .append(micros(statistics.median()))
              .append(" | ")
              .append(micros(statistics.p90()))
              .append(" | ")
              .append(micros(statistics.p99()))
              .append(" | ")
              .append(micros(statistics.max()))
              .append(" | ")
              .append(micros(statistics.mean()))
              .append(" | ")
              .append(bytes < 0L ? "not counted" : String.valueOf(bytes / (double) STEPS))
              .append(" |\n");
    }

    /**
     * Measures and reports the step at both populations, and asserts the frame budget and the allocation.
     */
    @Test
    public void testStep()
    {
        assumeTrue(Boolean.parseBoolean(InstrumentationRegistry.getArguments().getString(ARGUMENT)));
        final BenchmarkWorld scene = new BenchmarkWorld(OBJECTS);
        scene.populate();
        final StepStatistics benchmark = StepHarness.measure(scene.getWorld(), BenchmarkWorld.STEP, WARMUP, STEPS);
        final long bytes = allocated(scene, STEPS);
        final BenchmarkWorld large = new BenchmarkWorld(SCALING_OBJECTS);
        large.populate();
        final StepStatistics scaling = StepHarness.measure(large.getWorld(), BenchmarkWorld.STEP, WARMUP, STEPS);
        final long largeBytes = allocated(large, STEPS);

        final StringBuilder report = new StringBuilder(512);
        report.append("ECS step benchmark (REQ-ECS-009, REQ-PERF-002): ")
              .append(Build.MODEL)
              .append(", API ")
              .append(Build.VERSION.SDK_INT)
              .append(", ")
              .append(Build.SUPPORTED_ABIS[0])
              .append(", ")
              .append(Runtime.getRuntime().availableProcessors())
              .append(" processors; ")
              .append(WARMUP)
              .append(" warm-up steps, ")
              .append(STEPS)
              .append(" measured steps\n| Objects × traits | Median (µs) | p90 (µs) | p99 (µs) | Max (µs) | Mean (µs) |")
              .append(" Bytes per step |\n|---|---|---|---|---|---|---|\n");
        row(report, OBJECTS, benchmark, bytes);
        row(report, SCALING_OBJECTS, scaling, largeBytes);
        final String text = report.toString();
        Log.i(TAG, text);

        assertTrue(text, benchmark.median() <= BUDGET);
        if (bytes >= 0L)
        {
            assertEquals(text, 0L, bytes);
        }
    }
}
