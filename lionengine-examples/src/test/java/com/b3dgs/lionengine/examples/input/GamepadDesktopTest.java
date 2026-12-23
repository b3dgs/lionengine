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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Canvas;
import java.awt.Container;
import java.awt.EventQueue;
import java.awt.GraphicsEnvironment;
import java.awt.Window;
import java.awt.event.KeyEvent;
import java.awt.event.KeyListener;
import java.awt.event.WindowEvent;
import java.lang.reflect.InvocationTargetException;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.locks.LockSupport;
import java.util.function.BooleanSupplier;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.PlatformRequirement;
import com.b3dgs.lionengine.input.GamepadAxis;
import com.b3dgs.lionengine.input.GamepadButton;
import com.b3dgs.lionengine.input.sdl.LwjglNatives;
import com.b3dgs.lionengine.input.sdl.VirtualGamepad;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.PlatformEvent;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.awt.AwtSurface;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.runtime.ControllableClock;
import com.b3dgs.lionengine.runtime.LoopState;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.b3dgs.lionengine.testsupport.RecordedCommand;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Test {@link GamepadDesktop} headless, with the real SDL natives and a virtual gamepad, and in a real window
 * (REQ-IN-002, REQ-IN-005, REQ-DOC-001, ADR-0121).
 */
final class GamepadDesktopTest
{
    /** Steps per second. */
    private static final int RATE = 60;
    /** Duration of one step in nanoseconds. */
    private static final long STEP_NANOS = 1_000_000_000L / RATE;
    /** Steps the right arrow is held. */
    private static final int WALK_STEPS = 30;
    /** Tolerance of a position: a step lasts a whole number of nanoseconds. */
    private static final double EPSILON = 1.0E-4;
    /** Longest wait for the gamepad thread or the window, in nanoseconds. */
    private static final long TIMEOUT = TimeUnit.SECONDS.toNanos(10L);
    /** Pause between two checks of the window, in nanoseconds. */
    private static final long RETRY_NANOS = TimeUnit.MILLISECONDS.toNanos(20L);
    /** Pause between two headless steps, letting the gamepad thread work, in nanoseconds. */
    private static final long PAUSE_NANOS = TimeUnit.MILLISECONDS.toNanos(1L);
    /** Stick value of the headless test: slow, so the square is far from the border when the focus is lost. */
    private static final double STICK = 0.25;
    /** Name of the virtual gamepad. */
    private static final String NAME = "Example gamepad";
    /** Heavy motor of the rumble of the example, as the 16-bit value SDL gives a virtual gamepad. */
    private static final int FULL_RUMBLE = 0xFFFF;

    /**
     * Sends a key to the listeners of the canvas, as AWT would.
     *
     * @param canvas The canvas.
     * @param id The event id, pressed or released.
     * @param keyCode The AWT key code.
     */
    private static void key(Canvas canvas, int id, int keyCode)
    {
        final KeyEvent event = new KeyEvent(canvas,
                                            id,
                                            0L,
                                            0,
                                            keyCode,
                                            KeyEvent.CHAR_UNDEFINED,
                                            KeyEvent.KEY_LOCATION_STANDARD);
        final KeyListener[] listeners = canvas.getKeyListeners();
        for (int i = 0; i < listeners.length; i++)
        {
            if (id == KeyEvent.KEY_PRESSED)
            {
                listeners[i].keyPressed(event);
            }
            else
            {
                listeners[i].keyReleased(event);
            }
        }
    }

    /**
     * Runs one step.
     *
     * @param game The game.
     * @param clock The clock of the loop.
     */
    private static void step(GamepadDesktop.Game game, ControllableClock clock)
    {
        clock.advance(STEP_NANOS);
        game.wiring().getLoop().iterate();
    }

    /**
     * Runs steps until a condition holds, letting the gamepad thread work between them.
     *
     * @param game The game.
     * @param clock The clock of the loop.
     * @param condition The condition, checked after each step.
     * @return {@code true} if it held in time.
     */
    private static boolean await(GamepadDesktop.Game game, ControllableClock clock, BooleanSupplier condition)
    {
        final long end = System.nanoTime() + TIMEOUT;
        boolean holds = false;
        while (!holds && System.nanoTime() < end)
        {
            step(game, clock);
            holds = condition.getAsBoolean();
            LockSupport.parkNanos(PAUSE_NANOS);
        }
        return holds;
    }

    /**
     * Counts the lit marks of the last frame: the devices drawn as connected.
     *
     * @param backend The renderer.
     * @return The number of lit marks.
     */
    private static int countLit(RecordingBackend backend)
    {
        int lit = 0;
        final List<RecordedCommand> frame = backend.getLastFrame();
        for (int i = 1; i < frame.size(); i++)
        {
            lit += backend.getPixels(frame.get(i).getTexture())[0] == GamepadSquare.CONNECTED ? 1 : 0;
        }
        return lit;
    }

    /**
     * Creates the headless platform of the example, with a fake AWT surface.
     *
     * @param canvas The canvas of the surface, {@code null} for none.
     * @param log The log.
     * @return The platform.
     */
    private static HeadlessPlatform platform(Canvas canvas, Log log)
    {
        final HeadlessPlatform platform = new HeadlessPlatform(GamepadDesktop.WIDTH,
                                                               GamepadDesktop.HEIGHT,
                                                               new DisplayRequest(ScreenMode.WINDOWED,
                                                                                  null,
                                                                                  null,
                                                                                  ScalingPolicy.FIT,
                                                                                  Collections.emptyList()),
                                                               log.getSink());
        if (canvas != null)
        {
            platform.setCapability(AwtSurface.class, () -> canvas);
        }
        return platform;
    }

    /**
     * The arrow keys move the square; a virtual gamepad plugged in lights slot 1 and is logged, its button {@code A}
     * rumbles it, its stick moves the square until the focus is lost; unplugging it is logged and darkens slot 1.
     * Skipped on a system LWJGL ships no natives for, Linux x86 (ADR-0395).
     */
    @Test
    void testHeadless()
    {
        LwjglNatives.assume();
        final Canvas canvas = new Canvas();
        final List<String> lines = new CopyOnWriteArrayList<>();
        final Log log = new Log((level, message, error) -> lines.add(message.toString()));
        log.setLevel(LogLevel.INFO);
        final HeadlessPlatform platform = platform(canvas, log);
        final RecordingBackend backend = new RecordingBackend();
        platform.attach(backend);
        final ControllableClock clock = new ControllableClock();
        try (GamepadDesktop.Game game = GamepadDesktop.Game.wire(platform, backend, clock, log))
        {
            game.wiring().start(game.square());
            final GamepadSquare square = game.square();
            assertTrue(game.keyboard().isAttached());
            assertEquals(4, game.gamepads().getGamepadCount());
            step(game, clock);
            final double startX = square.getX();
            final double startY = square.getY();
            assertEquals(1, countLit(backend));

            key(canvas, KeyEvent.KEY_PRESSED, KeyEvent.VK_RIGHT);
            for (int i = 0; i < WALK_STEPS; i++)
            {
                step(game, clock);
            }
            key(canvas, KeyEvent.KEY_RELEASED, KeyEvent.VK_RIGHT);
            step(game, clock);
            assertEquals(startX + WALK_STEPS * GamepadSquare.SPEED / RATE, square.getX(), EPSILON);

            try (VirtualGamepad pad = new VirtualGamepad(NAME))
            {
                assertTrue(await(game, clock, () -> lines.contains("Gamepad connected in slot: 1")));
                step(game, clock);
                assertEquals(2, countLit(backend));
                assertTrue(game.gamepads().getGamepad(0).canRumble());
                pad.press(GamepadButton.A);
                assertTrue(await(game, clock, () -> pad.getLow() == FULL_RUMBLE));
                pad.release(GamepadButton.A);
                pad.axis(GamepadAxis.LEFT_Y, STICK);
                assertTrue(await(game, clock, () -> square.getY() > startY + 1.0));

                platform.post(PlatformEvent.Kind.FOCUS_LOST);
                final double[] last = new double[1];
                assertTrue(await(game, clock, () ->
                {
                    final boolean still = Double.compare(last[0], square.getY()) == 0;
                    last[0] = square.getY();
                    return still;
                }));
                assertTrue(square.getY() < GamepadDesktop.HEIGHT - GamepadSquare.SIZE);
            }
            assertTrue(await(game, clock, () -> lines.contains("Gamepad disconnected from slot: 1")));
            step(game, clock);
            assertEquals(1, countLit(backend));
            assertEquals(0L, game.gamepads().getDroppedCount());
        }
    }

    /**
     * Without an AWT surface the wiring fails before the gamepads are opened.
     */
    @Test
    void testNoSurface()
    {
        final Log log = new Log();
        final HeadlessPlatform platform = platform(null, log);
        final RecordingBackend backend = new RecordingBackend();
        final ControllableClock clock = new ControllableClock();

        assertThrows(IllegalArgumentException.class, () -> GamepadDesktop.Game.wire(platform, backend, clock, log));
    }

    /**
     * In a real window, a virtual gamepad moves the square, then closing the window stops the game, whose gamepads are
     * closed after (tag {@code platform}: needs a display).
     *
     * @throws InterruptedException If interrupted.
     * @throws InvocationTargetException If an AWT call fails.
     */
    @Tag("platform")
    @Test
    void testWindow() throws InterruptedException, InvocationTargetException
    {
        PlatformRequirement.require(!GraphicsEnvironment.isHeadless(), "No display: headless graphics environment");
        final Log log = new Log();
        try (GamepadDesktop.Game game = GamepadDesktop.create(log))
        {
            final Canvas canvas = game.platform().getCapability(AwtSurface.class).getCanvas();
            final Thread thread = new Thread(game::run);
            final long end = System.nanoTime() + TIMEOUT;
            thread.start();
            try (VirtualGamepad pad = new VirtualGamepad(NAME))
            {
                while (!focused(canvas))
                {
                    assertTrue(System.nanoTime() < end, "Window not focused in time");
                    LockSupport.parkNanos(RETRY_NANOS);
                }
                final double startX = game.square().getX();
                pad.axis(GamepadAxis.LEFT_X, 1.0);
                while (game.square().getX() <= startX)
                {
                    assertTrue(System.nanoTime() < end, "Square not moved in time");
                    LockSupport.parkNanos(RETRY_NANOS);
                }
            }
            finally
            {
                close(canvas);
                thread.join(TimeUnit.NANOSECONDS.toMillis(TIMEOUT));
            }
            assertFalse(thread.isAlive());
            assertEquals(LoopState.STOPPED, game.wiring().getLoop().getState());
        }
    }

    /**
     * Tells whether the canvas is shown and has the keyboard focus, asking for it otherwise.
     *
     * @param canvas The canvas.
     * @return {@code true} if it has the focus.
     * @throws InterruptedException If interrupted.
     * @throws InvocationTargetException If the check fails.
     */
    private static boolean focused(Canvas canvas) throws InterruptedException, InvocationTargetException
    {
        final AtomicBoolean focused = new AtomicBoolean();
        EventQueue.invokeAndWait(() ->
        {
            focused.set(canvas.isFocusOwner());
            if (!focused.get() && canvas.isShowing())
            {
                canvas.requestFocus();
            }
        });
        return focused.get();
    }

    /**
     * Closes the window of the canvas if it is shown.
     *
     * @param canvas The canvas.
     * @throws InterruptedException If interrupted.
     * @throws InvocationTargetException If the close fails.
     */
    private static void close(Canvas canvas) throws InterruptedException, InvocationTargetException
    {
        final AtomicReference<Window> window = new AtomicReference<>();
        EventQueue.invokeAndWait(() ->
        {
            final Container parent = canvas.getParent();
            if (parent instanceof final Window opened && opened.isShowing())
            {
                window.set(opened);
            }
        });
        final Window opened = window.get();
        if (opened != null)
        {
            EventQueue.invokeAndWait(() -> opened.dispatchEvent(new WindowEvent(opened, WindowEvent.WINDOW_CLOSING)));
        }
    }
}
