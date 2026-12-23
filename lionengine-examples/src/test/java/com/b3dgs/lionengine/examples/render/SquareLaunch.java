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

import com.b3dgs.lionengine.PlatformRequirement;
import com.b3dgs.lionengine.composition.GameContext;
import com.b3dgs.lionengine.composition.GameFactory;
import com.b3dgs.lionengine.composition.LaunchOptions;
import com.b3dgs.lionengine.launcher.lwjgl.LwjglLauncher;
import com.b3dgs.lionengine.platform.EffectiveResult;
import com.b3dgs.lionengine.render.OutputFilter;
import com.b3dgs.lionengine.runtime.LoopState;
import com.b3dgs.lionengine.runtime.Scene;

/**
 * Launches a game of {@link MovingRectangle} by {@link LwjglLauncher} on the test thread, in a real GLFW window, and
 * stops its loop from another thread once the square has moved, for the platform tests of the examples with filters.
 */
final class SquareLaunch
{
    /** Distance the square moves before the loop is stopped, in pixels. */
    private static final double DISTANCE = 30.0;
    /** Longest run of the game, in nanoseconds. */
    private static final long TIMEOUT = TimeUnit.SECONDS.toNanos(10L);
    /** Wait between two reads of the square, in nanoseconds. */
    private static final long RETRY_NANOS = TimeUnit.MILLISECONDS.toNanos(20L);

    /** The factory of the game. */
    private final GameFactory factory;
    /** What the launcher gave the game, {@code null} before. */
    private GameContext context;
    /** The scene of the game, {@code null} before its creation. */
    private MovingRectangle square;

    /**
     * Creates the launch.
     *
     * @param factory The factory of the game, whose scene is a {@link MovingRectangle}.
     */
    SquareLaunch(GameFactory factory)
    {
        this.factory = factory;
    }

    /**
     * Creates the game and starts the thread that stops its loop once the square has moved.
     *
     * @param given What the launcher gives the game.
     * @return The scene.
     */
    private Scene create(GameContext given)
    {
        final MovingRectangle scene = (MovingRectangle) factory.create(given);
        context = given;
        square = scene;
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
     * Runs the game until it is stopped, or skips the test where GLFW cannot start, then checks that the square moved
     * and that the chain was in effect, not degraded.
     *
     * @param options The options of the game.
     * @param chain The expected effective chain.
     */
    void check(LaunchOptions options, List<OutputFilter> chain)
    {
        try
        {
            LwjglLauncher.launch(options, this::create);
        }
        catch (final IllegalStateException exception)
        {
            PlatformRequirement.require(false, "GLFW cannot start here: " + exception.getMessage());
        }

        final EffectiveResult result = context.getPlatform().getEffectiveResult();
        assertEquals(LoopState.STOPPED, context.getWiring().getLoop().getState());
        assertTrue(square.getX() >= DISTANCE);
        assertEquals(chain, result.effective().filters());
        assertFalse(result.degraded(), result::reason);
    }
}
