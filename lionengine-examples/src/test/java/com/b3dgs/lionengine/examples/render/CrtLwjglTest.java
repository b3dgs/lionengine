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
package com.b3dgs.lionengine.examples.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.platform.EffectiveResult;
import com.b3dgs.lionengine.render.OutputFilter;
import com.b3dgs.lionengine.runtime.LoopState;

/**
 * Runs {@link CrtLwjgl} in a real GLFW window on the test thread until the square has moved, then stops the loop from
 * another thread: the shaders of the interlace, its vertex stage included, and the tuned CRT compile and run on the
 * OpenGL 2.1 context (platform test, REQ-DOC-001, REQ-FILTER-005, REQ-FILTER-006, ADR-0131).
 */
@Tag("platform")
@Tag("lwjgl")
final class CrtLwjglTest
{
    /** Distance the square moves before the loop is stopped, in pixels. */
    private static final double DISTANCE = 30.0;
    /** Longest run of the game, in nanoseconds. */
    private static final long TIMEOUT = TimeUnit.SECONDS.toNanos(10L);
    /** Wait between two reads of the square, in nanoseconds. */
    private static final long RETRY_NANOS = TimeUnit.MILLISECONDS.toNanos(20L);

    /**
     * Creates the game, or skips the test where GLFW cannot start.
     *
     * @return The game.
     */
    private static MovingRectangleLwjgl.Game create()
    {
        try
        {
            return CrtLwjgl.create(new Log());
        }
        catch (final IllegalStateException exception)
        {
            return Assumptions.abort("GLFW cannot start here: " + exception.getMessage());
        }
    }

    /**
     * The game runs with the interlace and the CRT in the effective chain, not degraded, until it is stopped.
     *
     * @throws InterruptedException If interrupted.
     */
    @Test
    void testRun() throws InterruptedException
    {
        final MovingRectangleLwjgl.Game game = create();
        final Thread watcher = new Thread(() ->
        {
            final long end = System.nanoTime() + TIMEOUT;
            while (game.square().getX() < DISTANCE && System.nanoTime() < end)
            {
                LockSupport.parkNanos(RETRY_NANOS);
            }
            game.loop().stop();
        });
        watcher.start();

        game.run();
        watcher.join();

        final EffectiveResult result = game.platform().getEffectiveResult();
        assertEquals(LoopState.STOPPED, game.loop().getState());
        assertTrue(game.square().getX() >= DISTANCE);
        assertEquals(List.of(CrtExample.INTERLACE, OutputFilter.CRT), result.effective().filters());
        assertFalse(result.degraded(), result::reason);
    }
}
