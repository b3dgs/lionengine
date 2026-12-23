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
package com.b3dgs.lionengine.examples.graphics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Canvas;
import java.awt.Container;
import java.awt.EventQueue;
import java.awt.GraphicsEnvironment;
import java.awt.Window;
import java.awt.event.WindowEvent;
import java.lang.reflect.InvocationTargetException;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.PlatformRequirement;
import com.b3dgs.lionengine.platform.awt.AwtSurface;
import com.b3dgs.lionengine.runtime.LoopState;

/**
 * Runs {@link DesertRunDesktop} in a real window until the runner has moved, then closes the window (platform test,
 * REQ-DOC-001, REQ-SPRITE-009, ADR-0116, ADR-0119).
 *
 * <p>
 * A close listener vetoes the close requests until the runner has moved 24 pixels, half a second at 48 pixels per
 * second: the test closes the window repeatedly until the game accepts. The scene acquired its images on the runtime
 * thread; clearing the scenes on the calling thread, once the platform has joined the runtime thread, releases them.
 * </p>
 */
@Tag("platform")
final class DesertRunDesktopTest
{
    /** Distance the runner moves before the game accepts to close, in pixels. */
    private static final double DISTANCE = 24.0;
    /** Longest run of the test, in seconds. */
    private static final long TIMEOUT_SECONDS = 20L;
    /** Longest time to close the window, in nanoseconds. */
    private static final long TIMEOUT = TimeUnit.SECONDS.toNanos(10L);
    /** Wait before and between two close requests, in milliseconds. */
    private static final long RETRY_MILLIS = 50L;

    /**
     * Skips the test without display.
     */
    @BeforeAll
    static void requireDisplay()
    {
        PlatformRequirement.require(!GraphicsEnvironment.isHeadless(), "No display: headless graphics environment");
    }

    /**
     * Returns the window of a canvas, read on the AWT event thread.
     *
     * @param canvas The canvas.
     * @return The window, {@code null} until it is opened.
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
     * The game runs in a window, the runner moves, and closing the window stops the loop and closes the window; the
     * game then clears its scenes on the calling thread, which releases the images: the runtime thread has ended, so
     * the cache passes to the calling thread (ADR-0119). The game runs on the test thread, as from {@code main}, so that
     * a failed release fails the test, while another thread closes the window; the timeout interrupts the test thread,
     * which stops the loop.
     *
     * @throws InterruptedException If interrupted.
     * @throws InvocationTargetException If the window cannot be read.
     */
    @Test
    @Timeout(TIMEOUT_SECONDS)
    void testRunAndClose() throws InterruptedException, InvocationTargetException
    {
        final DesertRunDesktop.Game game = DesertRunDesktop.create(new Log());
        game.platform().addCloseListener(() -> game.desert().getX() >= DesertRun.START + DISTANCE);
        final Canvas canvas = game.platform().getCapability(AwtSurface.class).getCanvas();
        final CountDownLatch done = new CountDownLatch(1);
        final Thread closer = new Thread(() -> close(canvas, done));
        closer.setDaemon(true);
        closer.start();
        try
        {
            game.run();
        }
        finally
        {
            done.countDown();
            closer.join();
        }

        assertEquals(LoopState.STOPPED, game.wiring().getLoop().getState());
        assertTrue(game.desert().getX() >= DesertRun.START + DISTANCE);
        assertNull(game.wiring().getScenes().getActive());
        EventQueue.invokeAndWait(() -> assertFalse(canvas.isDisplayable()));
    }
}
