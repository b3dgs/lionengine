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
import static org.junit.jupiter.api.Assertions.assertNull;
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
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;
import java.awt.event.WindowEvent;
import java.lang.reflect.InvocationTargetException;
import java.util.Collections;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.locks.LockSupport;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Log;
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
 * Test {@link TouchTargetsDesktop}: the wiring on a headless platform carrying a canvas, with AWT events sent to its
 * listeners, and the desktop window driven by a {@link Robot} (platform test) (REQ-IN-002, REQ-IN-004, REQ-DOC-001,
 * ADR-0122).
 */
final class TouchTargetsDesktopTest
{
    /** Steps per second of the default loop configuration. */
    private static final int RATE = 60;
    /** Nanoseconds per step. */
    private static final long STEP_NANOS = 1_000_000_000L / RATE;
    /** Longest wait of the window test, in nanoseconds. */
    private static final long TIMEOUT = TimeUnit.SECONDS.toNanos(10L);
    /** Wait between two checks, in nanoseconds. */
    private static final long RETRY_NANOS = TimeUnit.MILLISECONDS.toNanos(20L);

    /**
     * Creates a headless platform of the frame of the scene, presented at the scale 1.
     *
     * @param log The log.
     * @return The platform.
     */
    private static HeadlessPlatform platform(Log log)
    {
        return new HeadlessPlatform(TouchTargets.WIDTH,
                                    TouchTargets.HEIGHT,
                                    new DisplayRequest(ScreenMode.WINDOWED,
                                                       null,
                                                       null,
                                                       ScalingPolicy.FIT,
                                                       Collections.emptyList()),
                                    log.getSink());
    }

    /**
     * Sends a mouse event of the left button to the listeners of a canvas, as the AWT event thread would.
     *
     * @param canvas The canvas.
     * @param id {@link MouseEvent#MOUSE_PRESSED} or {@link MouseEvent#MOUSE_RELEASED}.
     * @param x The horizontal position on the canvas.
     * @param y The vertical position on the canvas.
     */
    private static void button(Canvas canvas, int id, int x, int y)
    {
        final MouseEvent event = new MouseEvent(canvas, id, 0L, 0, x, y, 1, false, MouseEvent.BUTTON1);
        final MouseListener[] listeners = canvas.getMouseListeners();
        for (int i = 0; i < listeners.length; i++)
        {
            if (id == MouseEvent.MOUSE_PRESSED)
            {
                listeners[i].mousePressed(event);
            }
            else
            {
                listeners[i].mouseReleased(event);
            }
        }
    }

    /**
     * A click of the mouse on the target, through the listeners of the canvas, scores once; the scene releases its
     * textures when the scenes are cleared.
     */
    @Test
    void testHeadless()
    {
        final Canvas canvas = new Canvas();
        final Log log = new Log();
        final HeadlessPlatform platform = platform(log);
        platform.setCapability(AwtSurface.class, () -> canvas);
        final RecordingBackend backend = new RecordingBackend();
        platform.attach(backend);
        final ControllableClock clock = new ControllableClock();
        final TouchTargetsDesktop.Game game = TouchTargetsDesktop.Game.wire(platform, backend, clock, log);
        assertTrue(game.input().isAttached());
        game.wiring().start(game.targets());
        game.wiring().getLoop().iterate();

        canvas.getMouseMotionListeners()[0].mouseMoved(new MouseEvent(canvas,
                                                                      MouseEvent.MOUSE_MOVED,
                                                                      0L,
                                                                      0,
                                                                      40,
                                                                      50,
                                                                      0,
                                                                      false));
        button(canvas, MouseEvent.MOUSE_PRESSED, 40, 50);
        button(canvas, MouseEvent.MOUSE_RELEASED, 40, 50);
        clock.advance(STEP_NANOS);
        game.wiring().getLoop().iterate();

        assertEquals(1, game.targets().getScore());
        assertEquals(40.0, game.targets().getCursorX());
        assertEquals(50.0, game.targets().getCursorY());
        final int texture = backend.getLastFrame().get(0).getTexture();
        game.wiring().getScenes().clear();
        assertFalse(backend.isAlive(texture));
    }

    /**
     * Without the AWT surface the game cannot be wired.
     */
    @Test
    void testNoSurface()
    {
        final Log log = new Log();
        final HeadlessPlatform platform = platform(log);
        final RecordingBackend backend = new RecordingBackend();
        final ControllableClock clock = new ControllableClock();

        assertThrows(IllegalArgumentException.class,
                     () -> TouchTargetsDesktop.Game.wire(platform, backend, clock, log));
    }

    /**
     * In a real window, the left arrow held by the robot moves the cursor left; closing the window stops the game and
     * releases the textures.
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
        final TouchTargetsDesktop.Game game = TouchTargetsDesktop.create(new Log());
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
            robot.keyPress(KeyEvent.VK_LEFT);
            while (game.targets().getCursorX() > TouchTargets.WIDTH / 4.0)
            {
                assertTrue(System.nanoTime() < end, "Cursor not moved in time");
                LockSupport.parkNanos(RETRY_NANOS);
            }
            robot.keyRelease(KeyEvent.VK_LEFT);
        }
        finally
        {
            close(canvas);
            thread.join(TimeUnit.NANOSECONDS.toMillis(TIMEOUT));
        }

        assertFalse(thread.isAlive());
        assertEquals(LoopState.STOPPED, game.wiring().getLoop().getState());
        assertNull(game.wiring().getScenes().getActive());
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
