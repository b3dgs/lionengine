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
package com.b3dgs.lionengine.examples.composition;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.platform.ThreadWorkerPool;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Measures the longest step of {@link LevelStreamingExample} on the JVM: a level played while the next is preloaded,
 * then changed to, with two loading workers (ADR-0443).
 * <p>
 * Tagged {@value #TAG}: the blocking build leaves it out; the {@code benchmark} profile runs it on demand
 * ({@code mvn -B -pl lionengine-examples -am verify -Pbenchmark}). The longest step of each phase is printed; the budget
 * of one update step ({@link LevelStreamingExample#FRAME_BUDGET_NANOS}) is asserted only when the system property
 * {@value #BUDGET_PROPERTY} is {@code true}, which the {@code benchmark} profile sets.
 * </p>
 */
@Tag(LevelStreamingBenchmarkTest.TAG)
final class LevelStreamingBenchmarkTest
{
    /** The tag of the benchmarks (ADR-0079). */
    static final String TAG = "benchmark";
    /** The system property enabling the budget assertion. */
    static final String BUDGET_PROPERTY = "lionengine.benchmark.budget";
    /** The runs of the scenario: the first is cold, the others warm. */
    private static final int RUNS = 5;

    /**
     * Creates the test.
     */
    LevelStreamingBenchmarkTest()
    {
        super();
    }

    /**
     * Runs the scenario several times, prints the longest step of each phase, and asserts that no iteration of the loop,
     * from the first play step to the last release, is longer than one update step when {@value #BUDGET_PROPERTY} is
     * set.
     */
    @Test
    void testLongestStep()
    {
        final boolean budget = Boolean.getBoolean(BUDGET_PROPERTY);
        final ThreadWorkerPool workers = new ThreadWorkerPool(2);
        try
        {
            for (int i = 0; i < RUNS; i++)
            {
                final LevelStreamingExample.Result result = LevelStreamingExample.run(LevelStreamingExample.createResources(),
                                                                                      new RecordingBackend(),
                                                                                      workers,
                                                                                      new Log());
                final String measure = "Run " + i + ", longest step (ns): play " + result.longestPlayNanos()
                                       + ", preload " + result.longestPreloadNanos() + ", change "
                                       + result.changeNanos() + ", release " + result.longestReleaseNanos();
                System.out.println(measure);

                assertEquals(LevelStreamingExample.OBJECTS, result.objects());
                if (budget)
                {
                    assertTrue(result.longestNanos() < LevelStreamingExample.FRAME_BUDGET_NANOS, measure);
                }
            }
        }
        finally
        {
            workers.close();
        }
    }
}
