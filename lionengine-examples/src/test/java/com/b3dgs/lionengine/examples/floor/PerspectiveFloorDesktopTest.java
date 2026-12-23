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
package com.b3dgs.lionengine.examples.floor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.GraphicsEnvironment;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.locks.LockSupport;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.PlatformRequirement;
import com.b3dgs.lionengine.runtime.GameLoop;
import com.b3dgs.lionengine.runtime.LoopState;

/**
 * Runs the AWT launcher of the perspective floor example in a real window until the scene played some steps, then
 * stops the loop (platform test, REQ-FLOOR-001, REQ-FLOOR-003, REQ-DOC-001, ADR-0256, ADR-0289).
 *
 * <p>
 * The game runs on the test thread, as from {@code main}, so that a failure of the loop or of the release fails the
 * test. A watcher thread waits until the scene reached a step, each wait bounded, then stops the loop through its
 * thread-safe control. The step is read from the watcher while the loop writes it: a stale read only delays the end of
 * the wait.
 * </p>
 */
@Tag("platform")
final class PerspectiveFloorDesktopTest
{
    /** Steps the scene plays before the loop is stopped. */
    static final int STEPS = 30;
    /** Longest run of a test, in seconds. */
    static final long TIMEOUT_SECONDS = 30L;
    /** Longest wait of the watcher, in nanoseconds. */
    private static final long TIMEOUT = TimeUnit.SECONDS.toNanos(10L);
    /** Wait between two checks, in nanoseconds. */
    private static final long RETRY_NANOS = TimeUnit.MILLISECONDS.toNanos(20L);

    /**
     * Creates the test.
     */
    PerspectiveFloorDesktopTest()
    {
        super();
    }

    /**
     * Requires a display.
     */
    @BeforeAll
    static void requireDisplay()
    {
        PlatformRequirement.require(!GraphicsEnvironment.isHeadless(), "No display: headless graphics environment");
    }

    /**
     * Runs a game on the calling thread, stops its loop from a watcher thread once its scene played {@link #STEPS}
     * steps, and checks that the loop stopped after them and that the scene scrolled by itself.
     *
     * @param scene The scene of the game.
     * @param loop The loop of the game.
     * @param run The run of the game, on the calling thread.
     * @throws InterruptedException If interrupted.
     */
    static void run(PerspectiveFloorExample scene, GameLoop loop, Runnable run)
            throws InterruptedException
    {
        final AtomicReference<Throwable> failure = new AtomicReference<>();
        final Thread watcher = new Thread(() ->
        {
            try
            {
                final long end = System.nanoTime() + TIMEOUT;
                while (scene.getSteps() < STEPS)
                {
                    if (System.nanoTime() > end)
                    {
                        throw new AssertionError("Steps of the scene not seen in time");
                    }
                    LockSupport.parkNanos(RETRY_NANOS);
                }
            }
            catch (final AssertionError exception)
            {
                failure.set(exception);
            }
            finally
            {
                loop.stop();
            }
        }, "watcher");
        watcher.start();

        run.run();
        watcher.join();

        assertNull(failure.get(), () -> String.valueOf(failure.get()));
        assertEquals(LoopState.STOPPED, loop.getState());
        assertTrue(scene.getSteps() >= STEPS);
        assertTrue(scene.getScroll() > 0.0);
    }

    /**
     * The scene plays in an AWT window, and the game ends when its loop is stopped.
     *
     * @throws InterruptedException If interrupted.
     */
    @Test
    @Timeout(TIMEOUT_SECONDS)
    void testRun() throws InterruptedException
    {
        final PerspectiveFloorDesktop.Game game = PerspectiveFloorDesktop.create(new Log());

        run(game.scene(), game.wiring().getLoop(), game::run);
    }
}
