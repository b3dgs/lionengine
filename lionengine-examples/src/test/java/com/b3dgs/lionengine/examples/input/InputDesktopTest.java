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

import java.awt.AWTException;
import java.awt.Canvas;
import java.awt.Container;
import java.awt.EventQueue;
import java.awt.GraphicsEnvironment;
import java.awt.Robot;
import java.awt.Window;
import java.awt.event.KeyEvent;
import java.awt.event.KeyListener;
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;
import java.awt.event.MouseMotionListener;
import java.awt.event.WindowEvent;
import java.lang.reflect.InvocationTargetException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.locks.LockSupport;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.PlatformRequirement;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.awt.AwtSurface;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.runtime.ControllableClock;
import com.b3dgs.lionengine.runtime.LoopState;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Test {@link InputDesktop}: the wiring on a headless platform carrying a canvas, with AWT events sent to its
 * listeners, and the desktop window driven by a {@link Robot} (platform test).
 */
final class InputDesktopTest
{
    /** Steps per second of the default loop configuration. */
    private static final int RATE = 60;
    /** Nanoseconds per step. */
    private static final long STEP_NANOS = 1_000_000_000L / RATE;
    /** Steps with the walk key held. */
    private static final int WALK_STEPS = 30;
    /** Tolerance on positions, in meters. */
    private static final double EPSILON = 1.0E-6;
    /** Longest wait of the window test, in nanoseconds. */
    private static final long TIMEOUT = TimeUnit.SECONDS.toNanos(10L);
    /** Wait between two checks, in nanoseconds. */
    private static final long RETRY_NANOS = TimeUnit.MILLISECONDS.toNanos(20L);

    /**
     * Sends a key event to the listeners of a canvas, as the AWT event thread would.
     *
     * @param canvas The canvas.
     * @param id {@link KeyEvent#KEY_PRESSED} or {@link KeyEvent#KEY_RELEASED}.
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
     * Sends a click of the left mouse button to the listeners of a canvas, as the AWT event thread would.
     *
     * @param canvas The canvas.
     */
    private static void click(Canvas canvas)
    {
        final MouseListener[] listeners = canvas.getMouseListeners();
        for (int i = 0; i < listeners.length; i++)
        {
            listeners[i].mousePressed(new MouseEvent(canvas,
                                                     MouseEvent.MOUSE_PRESSED,
                                                     0L,
                                                     0,
                                                     1,
                                                     1,
                                                     1,
                                                     false,
                                                     MouseEvent.BUTTON1));
            listeners[i].mouseReleased(new MouseEvent(canvas,
                                                      MouseEvent.MOUSE_RELEASED,
                                                      0L,
                                                      0,
                                                      1,
                                                      1,
                                                      1,
                                                      false,
                                                      MouseEvent.BUTTON1));
        }
    }

    /**
     * Runs one iteration of one step.
     *
     * @param game The game.
     * @param clock The clock of its loop.
     */
    private static void step(InputDesktop.Game game, ControllableClock clock)
    {
        clock.advance(STEP_NANOS);
        game.wiring().getLoop().iterate();
    }

    /**
     * The keys and the mouse of the canvas play the hero through the loop, the shot aims at the mouse position, and
     * the hero is logged.
     */
    @Test
    void testHeadless()
    {
        final Canvas canvas = new Canvas();
        final List<String> lines = new ArrayList<>();
        final Log log = new Log((level, message, error) -> lines.add(message.toString()));
        log.setLevel(LogLevel.INFO);
        final HeadlessPlatform platform = new HeadlessPlatform(InputDesktop.WIDTH,
                                                               InputDesktop.HEIGHT,
                                                               new DisplayRequest(ScreenMode.WINDOWED,
                                                                                  null,
                                                                                  null,
                                                                                  ScalingPolicy.FIT,
                                                                                  Collections.emptyList()),
                                                               log.getSink());
        platform.setCapability(AwtSurface.class, () -> canvas);
        final ControllableClock clock = new ControllableClock();
        final InputDesktop.Game game = InputDesktop.Game.wire(platform,
                                                              new RecordingBackend(),
                                                              clock,
                                                              log);
        assertTrue(game.input().isAttached());
        game.wiring().start(game.scene());
        game.wiring().getLoop().iterate();

        key(canvas, KeyEvent.KEY_PRESSED, KeyEvent.VK_D);
        for (int i = 0; i < WALK_STEPS; i++)
        {
            step(game, clock);
            key(canvas, KeyEvent.KEY_PRESSED, KeyEvent.VK_D);
        }
        key(canvas, KeyEvent.KEY_RELEASED, KeyEvent.VK_D);
        key(canvas, KeyEvent.KEY_PRESSED, KeyEvent.VK_SPACE);
        key(canvas, KeyEvent.KEY_RELEASED, KeyEvent.VK_SPACE);
        final MouseMotionListener motion = canvas.getMouseMotionListeners()[0];
        motion.mouseMoved(new MouseEvent(canvas, MouseEvent.MOUSE_MOVED, 0L, 0, 100, 50, 0, false));
        click(canvas);
        step(game, clock);
        step(game, clock);

        assertEquals(1, game.hero().getJumps());
        assertEquals(1, game.hero().getShots());
        assertEquals(WALK_STEPS * InputExample.SPEED / RATE, game.hero().getX(), EPSILON);
        assertEquals(100.0, game.hero().getAimX(), EPSILON);
        assertEquals(50.0, game.hero().getAimY(), EPSILON);
        assertEquals(List.of("Hero jumps: 1",
                             "Hero shots: 1",
                             "Hero aim in pixels: 100 50",
                             "Hero x in centimeters: 200"),
                     lines);
    }

    /**
     * Without the AWT surface the game cannot be wired.
     */
    @Test
    void testNoSurface()
    {
        final Log log = new Log();
        final HeadlessPlatform platform = new HeadlessPlatform(InputDesktop.WIDTH,
                                                               InputDesktop.HEIGHT,
                                                               new DisplayRequest(ScreenMode.WINDOWED,
                                                                                  null,
                                                                                  null,
                                                                                  ScalingPolicy.FIT,
                                                                                  Collections.emptyList()),
                                                               log.getSink());
        final ControllableClock clock = new ControllableClock();

        final RecordingBackend backend = new RecordingBackend();
        assertThrows(IllegalArgumentException.class, () -> InputDesktop.Game.wire(platform, backend, clock, log));
    }

    /**
     * In a real window, a key pressed by the robot makes the hero jump once; closing the window stops the game.
     *
     * @throws AWTException If the robot cannot be created.
     * @throws InterruptedException If interrupted.
     * @throws InvocationTargetException If an AWT task fails.
     */
    @Tag("platform")
    @Test
    void testWindow() throws AWTException, InterruptedException, InvocationTargetException
    {
        PlatformRequirement.require(!GraphicsEnvironment.isHeadless(), "No display: headless graphics environment");
        final InputDesktop.Game game = InputDesktop.create(new Log());
        final Canvas canvas = game.platform().getCapability(AwtSurface.class).getCanvas();
        final Thread thread = new Thread(game::run);
        final long end = System.nanoTime() + TIMEOUT;
        thread.start();
        try
        {
            while (!focused(canvas))
            {
                assertTrue(System.nanoTime() < end, "Window not focused in time");
                LockSupport.parkNanos(RETRY_NANOS);
            }
            final Robot robot = new Robot();
            robot.keyPress(KeyEvent.VK_SPACE);
            robot.keyRelease(KeyEvent.VK_SPACE);
            while (game.hero().getJumps() == 0)
            {
                assertTrue(System.nanoTime() < end, "Jump not seen in time");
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
        assertEquals(1, game.hero().getJumps());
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
