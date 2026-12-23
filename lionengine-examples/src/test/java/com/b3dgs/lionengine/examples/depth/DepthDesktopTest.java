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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.AWTException;
import java.awt.Canvas;
import java.awt.Container;
import java.awt.EventQueue;
import java.awt.GraphicsEnvironment;
import java.awt.Robot;
import java.awt.Window;
import java.awt.event.KeyEvent;
import java.awt.event.WindowEvent;
import java.lang.reflect.InvocationTargetException;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.locks.LockSupport;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.function.Predicate;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.PlatformRequirement;
import com.b3dgs.lionengine.platform.awt.AwtSurface;
import com.b3dgs.lionengine.runtime.LoopState;

/**
 * Runs the three AWT launchers of the depth examples in a real window, holds a key with a robot until the scene shows
 * that it moved, then closes the window (platform test, REQ-DEPTH-002, REQ-DEPTH-003, REQ-DEPTH-004, REQ-DOC-001,
 * ADR-0250, ADR-0254).
 *
 * <p>
 * The game runs on the test thread, as from {@code main}, so that a failure of the loop or of the release fails the
 * test. A watcher thread waits until the canvas has the keyboard focus, holds the key with a {@link Robot}, which goes
 * through the window system, the AWT keyboard of the game and its inbox, waits until the scene reached the expected
 * state, releases the key and closes the window, each wait bounded. The state is read from the watcher while the loop
 * writes it: a stale read only delays the end of the wait.
 * </p>
 */
@Tag("platform")
final class DepthDesktopTest
{
    /** Distance the camera or the player moves before the window is closed, in meters. */
    private static final double DISTANCE = 1.0;
    /** Rise of the camera of the corridor before the window is closed, in meters. */
    private static final double RISE = 0.5;
    /** Longest run of a test, in seconds. */
    private static final long TIMEOUT_SECONDS = 30L;
    /** Longest wait of the watcher, in nanoseconds. */
    private static final long TIMEOUT = TimeUnit.SECONDS.toNanos(10L);
    /** Wait between two checks, in nanoseconds. */
    private static final long RETRY_NANOS = TimeUnit.MILLISECONDS.toNanos(20L);
    /** Wait before and between two close requests, in milliseconds. */
    private static final long RETRY_MILLIS = 50L;

    /**
     * Skips the tests without display.
     */
    @BeforeAll
    static void requireDisplay()
    {
        PlatformRequirement.require(!GraphicsEnvironment.isHeadless(), "No display: headless graphics environment");
    }

    /**
     * Waits until a condition holds.
     *
     * @param condition The condition.
     * @param description What is waited for, for the failure.
     * @throws AssertionError If the condition does not hold in time.
     */
    private static void await(BooleanSupplier condition, String description)
    {
        final long end = System.nanoTime() + TIMEOUT;
        while (!condition.getAsBoolean())
        {
            if (System.nanoTime() > end)
            {
                throw new AssertionError("Not seen in time: " + description);
            }
            LockSupport.parkNanos(RETRY_NANOS);
        }
    }

    /**
     * Tells whether the canvas is shown and has the keyboard focus, asking for it otherwise.
     *
     * @param canvas The canvas.
     * @return {@code true} if it has the focus.
     */
    private static boolean focused(Canvas canvas)
    {
        final AtomicBoolean focused = new AtomicBoolean();
        try
        {
            EventQueue.invokeAndWait(() ->
            {
                focused.set(canvas.isFocusOwner());
                if (!focused.get() && canvas.isShowing())
                {
                    canvas.requestFocus();
                }
            });
        }
        catch (final InterruptedException exception)
        {
            Thread.currentThread().interrupt();
        }
        catch (final InvocationTargetException exception)
        {
            throw new IllegalStateException(exception);
        }
        return focused.get();
    }

    /**
     * Returns the window of a canvas, read on the AWT event thread.
     *
     * @param canvas The canvas.
     * @return The window, {@code null} while it is not shown.
     * @throws InterruptedException If interrupted.
     * @throws InvocationTargetException If the read fails.
     */
    private static Window window(Canvas canvas) throws InterruptedException, InvocationTargetException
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
        return window.get();
    }

    /**
     * Sends close requests to the window of a canvas until the game is done or the time is out.
     *
     * @param canvas The canvas of the game.
     * @param done Counted down once the game returned.
     */
    private static void close(Canvas canvas, CountDownLatch done)
    {
        final long end = System.nanoTime() + TIMEOUT;
        try
        {
            while (!done.await(RETRY_MILLIS, TimeUnit.MILLISECONDS) && System.nanoTime() < end)
            {
                final Window window = window(canvas);
                if (window != null)
                {
                    EventQueue.invokeAndWait(() -> window.dispatchEvent(new WindowEvent(window,
                                                                                        WindowEvent.WINDOW_CLOSING)));
                }
            }
        }
        catch (final InterruptedException exception)
        {
            Thread.currentThread().interrupt();
        }
        catch (final InvocationTargetException exception)
        {
            throw new IllegalStateException(exception);
        }
    }

    /**
     * Holds a key with a robot until the scene reached a state.
     *
     * @param canvas The canvas of the game.
     * @param play The scene.
     * @param keyCode The AWT key code held.
     * @param reached The state the scene reaches while the key is held.
     * @throws AWTException If the robot cannot be created.
     */
    private static void hold(Canvas canvas, DepthPlay play, int keyCode, Predicate<DepthPlay> reached)
            throws AWTException
    {
        await(() -> focused(canvas), "focus of the canvas");
        final Robot robot = new Robot();
        robot.keyPress(keyCode);
        try
        {
            await(() -> reached.test(play), "state of the scene");
        }
        finally
        {
            robot.keyRelease(keyCode);
        }
    }

    /**
     * Runs a launcher on the test thread, holds a key from a watcher thread until the scene reached a state, closes the
     * window, and checks that the loop stopped and the window is gone.
     *
     * @param launcher The creation of the game.
     * @param keyCode The AWT key code held.
     * @param reached The state the scene reaches while the key is held.
     * @throws InterruptedException If interrupted.
     * @throws InvocationTargetException If the window cannot be read.
     */
    private static void run(Function<Log, DepthDesktop.Game> launcher, int keyCode, Predicate<DepthPlay> reached)
            throws InterruptedException, InvocationTargetException
    {
        final DepthDesktop.Game game = launcher.apply(new Log());
        final Canvas canvas = game.platform().getCapability(AwtSurface.class).getCanvas();
        final CountDownLatch done = new CountDownLatch(1);
        final AtomicReference<Throwable> failure = new AtomicReference<>();
        final Thread watcher = new Thread(() ->
        {
            try
            {
                hold(canvas, game.play(), keyCode, reached);
            }
            catch (final AWTException | AssertionError | RuntimeException exception)
            {
                failure.set(exception);
            }
            finally
            {
                close(canvas, done);
            }
        }, "watcher");
        watcher.setDaemon(true);
        watcher.start();
        try
        {
            game.run();
        }
        finally
        {
            done.countDown();
            watcher.join();
        }

        assertNull(failure.get(), () -> String.valueOf(failure.get()));
        assertEquals(LoopState.STOPPED, game.wiring().getLoop().getState());
        assertTrue(reached.test(game.play()));
        EventQueue.invokeAndWait(() -> assertFalse(canvas.isDisplayable()));
    }

    /**
     * The walk of the scene: {@code D} moves the camera to the right.
     *
     * @throws InterruptedException If interrupted.
     * @throws InvocationTargetException If the window cannot be read.
     */
    @Test
    @Timeout(TIMEOUT_SECONDS)
    void testScene() throws InterruptedException, InvocationTargetException
    {
        run(DepthSceneDesktop::create, KeyEvent.VK_D, play -> ((DepthSceneWalk) play).getX() >= DISTANCE);
    }

    /**
     * The corridor: {@code E} raises the camera.
     *
     * @throws InterruptedException If interrupted.
     * @throws InvocationTargetException If the window cannot be read.
     */
    @Test
    @Timeout(TIMEOUT_SECONDS)
    void testCorridor() throws InterruptedException, InvocationTargetException
    {
        run(DepthCorridorDesktop::create,
            KeyEvent.VK_E,
            play -> ((DepthCorridorExample) play).getCameraHeight() >= DepthCorridorExample.CAMERA_HEIGHT + RISE);
    }

    /**
     * The flight: {@code D} moves the player to the right.
     *
     * @throws InterruptedException If interrupted.
     * @throws InvocationTargetException If the window cannot be read.
     */
    @Test
    @Timeout(TIMEOUT_SECONDS)
    void testFlight() throws InterruptedException, InvocationTargetException
    {
        run(DepthFlightDesktop::create, KeyEvent.VK_D, play -> ((DepthFlightExample) play).getX() >= DISTANCE);
    }
}
