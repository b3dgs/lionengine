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
package com.b3dgs.lionengine.examples.input;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.locks.LockSupport;
import java.util.function.BooleanSupplier;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.input.GamepadAxis;
import com.b3dgs.lionengine.input.sdl.LwjglNatives;
import com.b3dgs.lionengine.input.sdl.VirtualGamepad;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.PlatformEvent;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.runtime.ControllableClock;
import com.b3dgs.lionengine.runtime.LoopState;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Plays {@link GamepadLwjgl} with an SDL virtual gamepad: headless with the platform and renderer of the tests, and in
 * a real GLFW window drawn with OpenGL (REQ-DOC-001, REQ-IN-002, REQ-IN-005, ADR-0121, ADR-0124).
 */
final class GamepadLwjglTest
{
    /** Steps per second of the loop. */
    private static final int RATE = 60;
    /** Duration of a step, in nanoseconds. */
    private static final long STEP_NANOS = 1_000_000_000L / RATE;
    /** Longest wait, in nanoseconds. */
    private static final long TIMEOUT = TimeUnit.SECONDS.toNanos(10L);
    /** Pause between two checks, in nanoseconds. */
    private static final long PAUSE_NANOS = TimeUnit.MILLISECONDS.toNanos(1L);
    /** Name of the virtual gamepad. */
    private static final String NAME = "Example gamepad";
    /** Log line of a gamepad connected in the first slot. */
    private static final String CONNECTED = "Gamepad connected in slot: 1";

    /**
     * Creates a log keeping its lines, the gamepad hot-plug included.
     *
     * @param lines The lines.
     * @return The log.
     */
    private static Log log(List<String> lines)
    {
        final Log log = new Log((level, message, error) -> lines.add(message.toString()));
        log.setLevel(LogLevel.INFO);
        return log;
    }

    /**
     * Runs steps until a condition holds or the timeout.
     *
     * @param game The game.
     * @param clock The clock of the loop.
     * @param condition The condition.
     * @return {@code true} if it holds.
     */
    private static boolean await(GamepadLwjgl.Game game, ControllableClock clock, BooleanSupplier condition)
    {
        final long end = System.nanoTime() + TIMEOUT;
        boolean holds = false;
        while (!holds && System.nanoTime() < end)
        {
            clock.advance(STEP_NANOS);
            game.wiring().getLoop().iterate();
            holds = condition.getAsBoolean();
            LockSupport.parkNanos(PAUSE_NANOS);
        }
        return holds;
    }

    /**
     * Headless: a virtual gamepad takes the first slot, its stick moves the square, and a focus loss of the platform
     * stops it. Skipped on a system LWJGL ships no natives for, Linux x86 (ADR-0395).
     */
    @Test
    void testHeadless()
    {
        LwjglNatives.assume();
        final List<String> lines = new CopyOnWriteArrayList<>();
        final Log log = log(lines);
        final HeadlessPlatform platform = new HeadlessPlatform(GamepadLwjgl.WIDTH,
                                                               GamepadLwjgl.HEIGHT,
                                                               new DisplayRequest(ScreenMode.WINDOWED,
                                                                                  null,
                                                                                  null,
                                                                                  ScalingPolicy.FIT,
                                                                                  List.of()),
                                                               log.getSink());
        final RecordingBackend backend = new RecordingBackend();
        platform.attach(backend);
        final ControllableClock clock = new ControllableClock();
        try (GamepadLwjgl.Game game = GamepadLwjgl.Game.wire(platform, backend, clock, log))
        {
            game.wiring().start(game.square());
            assertEquals(4, game.gamepads().getGamepadCount());
            final GamepadSquare square = game.square();
            try (VirtualGamepad pad = new VirtualGamepad(NAME))
            {
                assertTrue(await(game, clock, () -> lines.contains(CONNECTED)));
                final double startX = square.getX();
                pad.axis(GamepadAxis.LEFT_X, 1.0);
                assertTrue(await(game, clock, () -> square.getX() > startX + 1.0));

                platform.post(PlatformEvent.Kind.FOCUS_LOST);
                final double[] last = new double[1];
                assertTrue(await(game, clock, () ->
                {
                    final boolean still = Double.compare(last[0], square.getX()) == 0;
                    last[0] = square.getX();
                    return still;
                }));
            }
        }
    }

    /**
     * In a real window: the game runs on the test thread while a watcher thread plugs a virtual gamepad and pushes its
     * stick, then stops the loop once the square moved; the gamepad was connected beside the GLFW window.
     *
     * @throws InterruptedException If interrupted.
     */
    @Tag("platform")
    @Tag("lwjgl")
    @Test
    void testWindow() throws InterruptedException
    {
        final List<String> lines = new CopyOnWriteArrayList<>();
        final GamepadLwjgl.Game game;
        try
        {
            game = GamepadLwjgl.create(log(lines));
        }
        catch (final IllegalStateException exception)
        {
            Assumptions.abort("GLFW or SDL cannot start here: " + exception.getMessage());
            return;
        }
        final AtomicReference<Double> moved = new AtomicReference<>();
        try (game)
        {
            final Thread watcher = new Thread(() -> play(game, lines, moved));
            watcher.start();
            game.run();
            watcher.join();
        }
        assertEquals(LoopState.STOPPED, game.wiring().getLoop().getState());
        assertTrue(lines.contains(CONNECTED), lines::toString);
        assertTrue(moved.get() != null && moved.get().doubleValue() > 1.0, String.valueOf(moved.get()));
    }

    /**
     * Body of the watcher thread: plugs a virtual gamepad, pushes its stick right until the square moved or the
     * timeout, records the distance, then stops the loop.
     *
     * @param game The running game.
     * @param lines The log lines.
     * @param moved The distance the square moved, set at the end.
     */
    private static void play(GamepadLwjgl.Game game, List<String> lines, AtomicReference<Double> moved)
    {
        final long end = System.nanoTime() + TIMEOUT;
        try (VirtualGamepad pad = new VirtualGamepad(NAME))
        {
            while (!lines.contains(CONNECTED) && System.nanoTime() < end)
            {
                LockSupport.parkNanos(PAUSE_NANOS);
            }
            final double startX = game.square().getX();
            pad.axis(GamepadAxis.LEFT_X, 1.0);
            while (game.square().getX() <= startX + 1.0 && System.nanoTime() < end)
            {
                LockSupport.parkNanos(PAUSE_NANOS);
            }
            moved.set(Double.valueOf(game.square().getX() - startX));
        }
        finally
        {
            game.wiring().getLoop().stop();
        }
    }
}
