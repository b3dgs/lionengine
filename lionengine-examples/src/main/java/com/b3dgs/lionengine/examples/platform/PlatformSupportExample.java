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
package com.b3dgs.lionengine.examples.platform;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.platform.PlatformEvent;
import com.b3dgs.lionengine.platform.PlatformEventHandler;
import com.b3dgs.lionengine.platform.PlatformListeners;
import com.b3dgs.lionengine.platform.PostedPlatformEvent;
import com.b3dgs.lionengine.platform.ThreadWorkerPool;

/**
 * Shows the three pieces every platform implementation shares (ADR-0154): the listener lists, the event a platform
 * posts to the inbox, and the loading worker pool.
 *
 * <p>
 * A game never uses these types: it receives its platform ready-made. They are for the author of a platform, who
 * keeps one {@link PlatformListeners}, posts a {@link PostedPlatformEvent} from the thread that sees a change of the
 * window, applies it in a {@link PlatformEventHandler} on the runtime thread, and gives loading tasks to a
 * {@link ThreadWorkerPool}. Headless; {@link #main(String[])} logs what happened.
 * </p>
 *
 * @since 11.0.0
 */
public final class PlatformSupportExample
{
    /** Surface width of the example, in device pixels. */
    public static final int WIDTH = 320;
    /** Surface height of the example, in device pixels. */
    public static final int HEIGHT = 240;

    /** Longest wait for the worker, in seconds. */
    private static final long TIMEOUT = 10L;

    /**
     * Private constructor.
     */
    private PlatformSupportExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Applies events as a platform does: a focus loss is told to the focus listeners, and a close request is asked to
     * the close listeners, the first of which vetoes it once.
     *
     * @return What the listeners and the platform saw, in order.
     */
    public static List<String> deliverEvents()
    {
        final List<String> seen = new CopyOnWriteArrayList<>();
        final PlatformListeners listeners = new PlatformListeners();
        listeners.addFocus(focused -> seen.add("focus " + focused));
        listeners.addClose(() -> seen.add("close asked") && seen.size() > 2);

        final PlatformEventHandler handler = event ->
        {
            if (event.getKind() == PlatformEvent.Kind.FOCUS_LOST)
            {
                listeners.focusChanged(false);
            }
            else if (event.getKind() == PlatformEvent.Kind.CLOSE_REQUESTED)
            {
                seen.add(listeners.isCloseAccepted() ? "closed" : "close vetoed");
            }
        };

        // The platform posts these to the inbox from its own thread; the inbox delivers them on the runtime thread.
        new PostedPlatformEvent(handler, PlatformEvent.Kind.FOCUS_LOST, WIDTH, HEIGHT).deliver();
        new PostedPlatformEvent(handler, PlatformEvent.Kind.CLOSE_REQUESTED, WIDTH, HEIGHT).deliver();
        new PostedPlatformEvent(handler, PlatformEvent.Kind.CLOSE_REQUESTED, WIDTH, HEIGHT).deliver();
        return seen;
    }

    /**
     * Runs a loading task on a worker of the pool, then closes the pool as a platform does when its loop ends.
     *
     * @return The name of the worker thread that ran the task, empty if it did not run in time.
     */
    public static String loadOnWorker()
    {
        final ThreadWorkerPool pool = new ThreadWorkerPool(1);
        final List<String> names = new CopyOnWriteArrayList<>();
        final CountDownLatch done = new CountDownLatch(1);
        pool.submit(() ->
        {
            names.add(Thread.currentThread().getName());
            done.countDown();
        });
        String name = "";
        try
        {
            if (done.await(TIMEOUT, TimeUnit.SECONDS))
            {
                name = names.get(0);
            }
        }
        catch (final InterruptedException exception)
        {
            Thread.currentThread().interrupt();
        }
        finally
        {
            pool.close();
        }
        return name;
    }

    /**
     * Runs the example: logs the events and the worker.
     *
     * @param args Unused.
     */
    // CHECKSTYLE IGNORE LINE: UncommentedMain
    public static void main(String[] args)
    {
        final Log log = new Log();
        log.setLevel(LogLevel.INFO);

        for (final String line : deliverEvents())
        {
            log.log(LogLevel.INFO, "Event: " + line);
        }
        log.log(LogLevel.INFO, "Worker: " + loadOnWorker());
    }
}
