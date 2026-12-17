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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.FakeWorkerPool;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.platform.ThreadWorkerPool;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.memory.MemoryProvider;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests of {@link LevelStreamingExample}: the second level preloaded while the first is played, the change in one
 * step with the seamless offset, the old maps released, and the longest iteration of the loop under the budget of one
 * update step (REQ-SCENE-009, REQ-PERF-001, REQ-PERF-002, ADR-0443).
 */
final class LevelStreamingExampleTest
{
    /** The longest iteration allowed on the JVM: the budget of one update step at 60 steps per second. */
    private static final long BUDGET = LevelStreamingExample.FRAME_BUDGET_NANOS;

    /**
     * Creates the test.
     */
    LevelStreamingExampleTest()
    {
        super();
    }

    /**
     * With two loading workers, the second level is preloaded over several steps, the change places it so that its
     * entry lies on the exit of the first, its sixty objects are alive, and no iteration of the loop, from the first
     * play step to the last release, is longer than a step of the budget.
     */
    @Test
    void testRun()
    {
        final ThreadWorkerPool workers = new ThreadWorkerPool(2);
        try
        {
            final LevelStreamingExample.Result result = LevelStreamingExample.run(LevelStreamingExample.createResources(),
                                                                                  new RecordingBackend(),
                                                                                  workers,
                                                                                  new Log());

            assertTrue(result.preloadSteps() >= 4, "Preload steps: " + result.preloadSteps());
            assertEquals(LevelStreamingExample.OBJECTS, result.objects());
            assertEquals(203.0, result.offsetX());
            assertEquals(-1.0, result.offsetY());
            assertTrue(result.longestPlayNanos() > 0L);
            assertTrue(result.changeNanos() > 0L);
            assertTrue(result.longestReleaseNanos() > 0L);
            assertTrue(result.longestNanos() < BUDGET,
                       "Longest step: play " + result.longestPlayNanos() + ", preload "
                                                       + result.longestPreloadNanos() + ", change "
                                                       + result.changeNanos() + ", release "
                                                       + result.longestReleaseNanos());
        }
        finally
        {
            workers.close();
        }
    }

    /**
     * Without worker, the reading and the decoding happen inside the steps, but the scenario goes through the same
     * way: the level is changed to and its objects are alive.
     */
    @Test
    void testWithoutWorker()
    {
        final LevelStreamingExample.Result result = LevelStreamingExample.run(LevelStreamingExample.createResources(),
                                                                              new RecordingBackend(),
                                                                              new FakeWorkerPool(0),
                                                                              new Log());

        assertEquals(LevelStreamingExample.OBJECTS, result.objects());
        assertTrue(result.preloadSteps() >= 1);
        assertTrue(result.longestNanos() > 0L);
    }

    /**
     * A missing image of the second level fails the preload with the resource exception of the image, and the example
     * reports it.
     *
     * @throws IOException If the files cannot be written.
     */
    @Test
    void testFailure() throws IOException
    {
        final MemoryProvider memory = new MemoryProvider();
        StreamingData.write(memory);
        assertTrue(memory.delete(new ResourceKey("streaming/d.png")));
        final Resources resources = new Resources(memory);
        final RecordingBackend backend = new RecordingBackend();
        final FakeWorkerPool workers = new FakeWorkerPool(0);
        final Log log = new Log();

        assertThrows(ResourceException.class, () -> LevelStreamingExample.run(resources, backend, workers, log));
    }
}
