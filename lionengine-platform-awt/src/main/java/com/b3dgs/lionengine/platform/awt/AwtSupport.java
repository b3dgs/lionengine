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
package com.b3dgs.lionengine.platform.awt;

import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.platform.PlatformEvent;
import com.b3dgs.lionengine.platform.PlatformEventHandler;
import com.b3dgs.lionengine.platform.PlatformListeners;
import com.b3dgs.lionengine.platform.PostedPlatformEvent;
import com.b3dgs.lionengine.platform.ThreadWorkerPool;

/**
 * Shared platform support of the AWT platform: its listeners, its worker pool and the events it posts, on the types
 * every platform uses (ADR-0153).
 */
final class AwtSupport
{
    /** Close, focus and lifecycle listeners, told on the runtime thread. */
    private final PlatformListeners listeners = new PlatformListeners();
    /** Worker pool. */
    private final ThreadWorkerPool workerPool;
    /** Applies the delivered events. */
    private final PlatformEventHandler handler;

    /**
     * Creates the support of a platform.
     *
     * @param workers The number of loading workers (positive).
     * @param handler The handler that applies the delivered events.
     */
    AwtSupport(int workers, PlatformEventHandler handler)
    {
        workerPool = new ThreadWorkerPool(workers);
        this.handler = handler;
    }

    /**
     * Returns the listeners.
     *
     * @return The close, focus and lifecycle listeners.
     */
    PlatformListeners getListeners()
    {
        return listeners;
    }

    /**
     * Returns the worker pool.
     *
     * @return The worker pool.
     */
    ThreadWorkerPool getWorkerPool()
    {
        return workerPool;
    }

    /**
     * Posts an event to an inbox, as the AWT event thread does.
     *
     * @param inbox The inbox of the loop.
     * @param kind The kind of event.
     * @param surfaceWidth The surface width after the event, in device pixels.
     * @param surfaceHeight The surface height after the event, in device pixels.
     */
    void post(Inbox inbox, PlatformEvent.Kind kind, int surfaceWidth, int surfaceHeight)
    {
        inbox.post(new PostedPlatformEvent(handler, kind, surfaceWidth, surfaceHeight));
    }
}
