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
package com.b3dgs.lionengine.android.verification;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Locale;

import org.junit.Test;
import org.junit.runner.RunWith;

import android.os.Build;
import android.util.Log;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.b3dgs.lionengine.platform.ThreadWorkerPool;
import com.b3dgs.lionengine.render.TextureStore;

/**
 * Runs the level streaming on Android API 26 (REQ-SCENE-009, REQ-PERF-001, REQ-PERF-002, ADR-0443): the scenario of
 * {@code LevelStreamingExample}, which is desktop only, built again by {@code StreamingScenario} over the shared
 * modules: a level of 212 by 15 cells over two tilesets of 256 tiles with 60 runners is played while the second is
 * preloaded on two loading workers, then changed to in one step. The functional results are the ones of the JVM test
 * ({@code LevelStreamingExampleTest}): the sixty objects of the second level alive, its offset {@code 203.0, -1.0}, the
 * preload spread over at least four steps. The longest iteration of the loop in each phase is logged (tag
 * {@value #TAG}, the median of {@value #RUNS} runs) with the device; the budget of one update step, 16.7 ms, is
 * asserted only with the instrumentation argument {@value #ARGUMENT} set to {@code true}, which no CI build passes: a
 * software emulator is not the reference device of ADR-0117.
 */
@RunWith(AndroidJUnit4.class)
public final class StreamingTest
{
    /** Instrumentation argument asserting the budget of a step. */
    private static final String ARGUMENT = "benchmark";
    /** Log tag of the report. */
    private static final String TAG = "lionengine";
    /** The runs of the scenario: the first is cold, the others warm. */
    private static final int RUNS = 3;
    /** The conversion from nanoseconds to milliseconds. */
    private static final double NANOS_PER_MILLI = 1_000_000.0;

    /**
     * Creates the test.
     */
    public StreamingTest()
    {
        super();
    }

    /**
     * Runs the scenario, asserts its results and logs the longest step of each phase.
     */
    @Test
    public void testStreaming()
    {
        final boolean budget = Boolean.parseBoolean(InstrumentationRegistry.getArguments().getString(ARGUMENT));
        final long[][] runs = new long[StreamingScenario.PHASES.length][RUNS];
        final long[] longest = new long[RUNS];
        final ThreadWorkerPool workers = new ThreadWorkerPool(2);
        try
        {
            for (int run = 0; run < RUNS; run++)
            {
                final StreamingScenario.Result result = StreamingScenario.run(StreamingScenario.createResources(),
                                                                              new Textures(),
                                                                              workers);
                assertTrue("Preload steps: " + result.preloadSteps(), result.preloadSteps() >= 4);
                assertEquals(StreamingScenario.OBJECTS, result.objects());
                assertEquals(203.0, result.offsetX(), 0.0);
                assertEquals(-1.0, result.offsetY(), 0.0);
                assertTrue(result.longest()[0] > 0L);
                assertTrue(result.longest()[2] > 0L);
                for (int phase = 0; phase < runs.length; phase++)
                {
                    runs[phase][run] = result.longest()[phase];
                }
                longest[run] = result.longestNanos();
                Log.i(TAG, "Streaming run " + run + ", longest step (ms): " + describe(result.longest()));
            }
        }
        finally
        {
            workers.close();
        }
        final long[] median = new long[runs.length];
        for (int phase = 0; phase < runs.length; phase++)
        {
            Arrays.sort(runs[phase]);
            median[phase] = runs[phase][RUNS / 2];
        }
        Arrays.sort(longest);
        final String report = "Streaming median of " + RUNS + " runs, longest step (ms): " + describe(median)
                              + "; worst run " + String.format(Locale.ROOT, "%.2f", longest[RUNS - 1] / NANOS_PER_MILLI)
                              + "; " + Build.MODEL + ", API " + Build.VERSION.SDK_INT + ", "
                              + Runtime.getRuntime().availableProcessors() + " processors";
        Log.i(TAG, report);
        if (budget)
        {
            assertTrue(report, longest[RUNS / 2] < StreamingScenario.FRAME_BUDGET_NANOS);
        }
    }

    /**
     * Describes the longest step of each phase.
     *
     * @param durations The durations in nanoseconds, by phase.
     * @return The text, one value in milliseconds per phase.
     */
    private static String describe(long[] durations)
    {
        final StringBuilder text = new StringBuilder();
        for (int phase = 0; phase < durations.length - 1; phase++)
        {
            text.append(phase > 0 ? ", " : "")
                .append(StreamingScenario.PHASES[phase])
                .append(' ')
                .append(String.format(Locale.ROOT, "%.2f", durations[phase] / NANOS_PER_MILLI));
        }
        return text.toString();
    }

    /**
     * A texture store that numbers its textures and keeps nothing.
     */
    private static final class Textures implements TextureStore
    {
        /** Next texture handle. */
        private int next = 1;

        /**
         * Creates the store.
         */
        Textures()
        {
            super();
        }

        @Override
        public synchronized int create(int width, int height, int[] argb)
        {
            return next++;
        }

        @Override
        public void prepare(int texture)
        {
            // Nothing to upload.
        }

        @Override
        public void release(int texture)
        {
            // Nothing to release.
        }
    }
}
