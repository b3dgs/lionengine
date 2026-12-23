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
package com.b3dgs.lionengine.examples.depth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.locks.LockSupport;
import java.util.function.Function;
import java.util.function.Predicate;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.render.opengl.GlContext;
import com.b3dgs.lionengine.runtime.LoopState;

/**
 * Runs the three LWJGL launchers of the depth examples in a real GLFW window drawn with OpenGL, holds a key until the
 * scene shows that it moved, then stops the loop (platform test, REQ-DEPTH-002, REQ-DEPTH-003, REQ-DEPTH-004,
 * REQ-DOC-001, ADR-0124, ADR-0250, ADR-0254).
 *
 * <p>
 * The loop runs on the thread that starts the platform, here the test thread. A watcher thread presses the key by
 * posting it to the inbox of the loop, the path the GLFW keyboard takes once it has mapped a key, waits until the scene
 * reached the expected state, releases the key the same way and stops the loop through its thread-safe control, each
 * wait bounded. No AWT robot types the key: AWT and a GLFW window cannot share a JVM on macOS (ADR-0167), and the
 * robot path to a GLFW window is covered by {@code InputLwjglTest}. The state is read from the watcher while the loop
 * writes it: a stale read only delays the end of the wait. Without GLFW the test is skipped, as the other LWJGL
 * examples are.
 * </p>
 */
@Tag("platform")
@Tag("lwjgl")
final class DepthLwjglTest
{
    /** Distance the camera or the player moves before the loop is stopped, in meters. */
    private static final double DISTANCE = 1.0;
    /** Rise of the camera of the corridor before the loop is stopped, in meters. */
    private static final double RISE = 0.5;
    /** Longest run of a test, in seconds. */
    private static final long TIMEOUT_SECONDS = 30L;
    /** Longest wait of the watcher, in nanoseconds. */
    private static final long TIMEOUT = TimeUnit.SECONDS.toNanos(10L);
    /** Wait between two checks, in nanoseconds. */
    private static final long RETRY_NANOS = TimeUnit.MILLISECONDS.toNanos(20L);

    /**
     * Creates the game, or skips the test where GLFW cannot start.
     *
     * @param launcher The creation of the game.
     * @return The game.
     */
    private static DepthLwjgl.Game create(Function<Log, DepthLwjgl.Game> launcher)
    {
        try
        {
            return launcher.apply(new Log());
        }
        catch (final IllegalStateException exception)
        {
            return Assumptions.abort("GLFW cannot start here: " + exception.getMessage());
        }
    }

    /**
     * Holds a key until the scene reached a state, or the time is out.
     *
     * @param game The game.
     * @param code The engine key code held.
     * @param reached The state the scene reaches while the key is held.
     */
    private static void hold(DepthLwjgl.Game game, int code, Predicate<DepthPlay> reached)
    {
        final Inbox inbox = game.wiring().getLoop().getInbox();
        final InputState input = game.input();
        inbox.post(() -> input.press(code));
        try
        {
            final long end = System.nanoTime() + TIMEOUT;
            while (!reached.test(game.play()))
            {
                if (System.nanoTime() > end)
                {
                    throw new AssertionError("State of the scene not seen in time");
                }
                LockSupport.parkNanos(RETRY_NANOS);
            }
        }
        finally
        {
            inbox.post(() -> input.release(code));
        }
    }

    /**
     * Runs a launcher on the test thread, holds a key from a watcher thread until the scene reached a state, stops the
     * loop, and checks that it stopped and that the window and its context are gone.
     *
     * @param launcher The creation of the game.
     * @param code The engine key code held.
     * @param reached The state the scene reaches while the key is held.
     * @throws InterruptedException If interrupted.
     */
    private static void run(Function<Log, DepthLwjgl.Game> launcher, int code, Predicate<DepthPlay> reached)
            throws InterruptedException
    {
        final DepthLwjgl.Game game = create(launcher);
        final GlContext context = game.platform().getCapability(GlContext.class);
        final AtomicReference<Throwable> failure = new AtomicReference<>();
        final Thread watcher = new Thread(() ->
        {
            try
            {
                hold(game, code, reached);
            }
            catch (final AssertionError | RuntimeException exception)
            {
                failure.set(exception);
            }
            finally
            {
                game.wiring().getLoop().stop();
            }
        }, "watcher");
        watcher.start();

        game.run();
        watcher.join();

        assertNull(failure.get(), () -> String.valueOf(failure.get()));
        assertEquals(LoopState.STOPPED, game.wiring().getLoop().getState());
        assertTrue(reached.test(game.play()));
        assertEquals(0, context.getGeneration());
    }

    /**
     * The walk of the scene: {@code D} moves the camera to the right.
     *
     * @throws InterruptedException If interrupted.
     */
    @Test
    @Timeout(TIMEOUT_SECONDS)
    void testScene() throws InterruptedException
    {
        run(DepthSceneLwjgl::create, Key.D, play -> ((DepthSceneWalk) play).getX() >= DISTANCE);
    }

    /**
     * The corridor: {@code E} raises the camera.
     *
     * @throws InterruptedException If interrupted.
     */
    @Test
    @Timeout(TIMEOUT_SECONDS)
    void testCorridor() throws InterruptedException
    {
        run(DepthCorridorLwjgl::create,
            Key.E,
            play -> ((DepthCorridorExample) play).getCameraHeight() >= DepthCorridorExample.CAMERA_HEIGHT + RISE);
    }

    /**
     * The flight: {@code D} moves the player to the right.
     *
     * @throws InterruptedException If interrupted.
     */
    @Test
    @Timeout(TIMEOUT_SECONDS)
    void testFlight() throws InterruptedException
    {
        run(DepthFlightLwjgl::create, Key.D, play -> ((DepthFlightExample) play).getX() >= DISTANCE);
    }
}
