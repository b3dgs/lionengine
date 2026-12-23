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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.locks.LockSupport;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.PlatformRequirement;
import com.b3dgs.lionengine.composition.GameContext;
import com.b3dgs.lionengine.composition.GameWiring;
import com.b3dgs.lionengine.launcher.lwjgl.LwjglLauncher;
import com.b3dgs.lionengine.render.opengl.GlContext;
import com.b3dgs.lionengine.runtime.LoopState;
import com.b3dgs.lionengine.runtime.Scene;

/**
 * Runs {@link MovingRectangleLwjgl} in a real GLFW window on the test thread until the square has moved, then stops the
 * loop from another thread (platform test, REQ-DOC-001, REQ-PLATFORM-001, ADR-0124).
 *
 * <p>
 * The loop runs on the thread that starts the platform, here the test thread; a watcher thread stops it through its
 * thread-safe control once the square has crossed 30 pixels, half a second at 60 pixels per second, or after a
 * timeout. Closing the window by the window system is covered by the tests of {@code platform-lwjgl}.
 * </p>
 */
@Tag("platform")
@Tag("lwjgl")
final class MovingRectangleLwjglTest
{
    /** Distance the square moves before the loop is stopped, in pixels. */
    private static final double DISTANCE = 30.0;
    /** Longest run of the game, in nanoseconds. */
    private static final long TIMEOUT = TimeUnit.SECONDS.toNanos(10L);
    /** Wait between two reads of the square, in nanoseconds. */
    private static final long RETRY_NANOS = TimeUnit.MILLISECONDS.toNanos(20L);

    /** What the launcher gave the game. */
    private final AtomicReference<GameContext> context = new AtomicReference<>();
    /** The scene of the game. */
    private final AtomicReference<MovingRectangle> square = new AtomicReference<>();

    /**
     * Creates the scene of the game and starts the thread that stops its loop once the square has moved.
     *
     * @param given What the launcher gives the game.
     * @return The scene.
     */
    private Scene create(GameContext given)
    {
        final MovingRectangle scene = (MovingRectangle) MovingRectangleDesktop.createScene(given);
        context.set(given);
        square.set(scene);
        final Thread watcher = new Thread(() ->
        {
            final long end = System.nanoTime() + TIMEOUT;
            while (scene.getX() < DISTANCE && System.nanoTime() < end)
            {
                LockSupport.parkNanos(RETRY_NANOS);
            }
            given.getWiring().stop();
        });
        watcher.start();
        return scene;
    }

    /**
     * Launches the game, or skips the test where GLFW cannot start.
     */
    private void launch()
    {
        try
        {
            LwjglLauncher.launch(MovingRectangleDesktop.createOptions(), this::create);
        }
        catch (final IllegalStateException exception)
        {
            PlatformRequirement.require(false, "GLFW cannot start here: " + exception.getMessage());
        }
    }

    /**
     * The game runs in a window drawn with OpenGL, the square moves, and once the loop stops the window and its context
     * are gone and the texture is released.
     */
    @Test
    void testRun()
    {
        launch();

        final GameWiring wiring = context.get().getWiring();
        final GlContext gl = context.get().getPlatform().getCapability(GlContext.class);
        assertEquals(LoopState.STOPPED, wiring.getLoop().getState());
        assertTrue(square.get().getX() >= DISTANCE);
        assertNull(wiring.getScenes().getActive());
        assertEquals(0, gl.getGeneration());
        assertEquals(120, gl.getShadingLanguageVersion());
    }
}
