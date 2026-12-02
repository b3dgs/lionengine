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
package com.b3dgs.lionengine.platform.android;

import java.util.concurrent.CountDownLatch;

import com.b3dgs.lionengine.platform.PlatformEvent;

/**
 * Lifecycle event of the Android platform, created on the main thread or the GL thread and delivered on the runtime
 * thread, which is the GL thread. Immutable, so that a thread never changes an event another one reads; the background
 * event releases a latch once delivered, which the main thread awaits before it parks the GL thread (ADR-0146).
 */
final class AndroidEvent implements PlatformEvent
{
    /** Platform that applies the event. */
    private final AndroidPlatform platform;
    /** Kind of event. */
    private final Kind kind;
    /** Surface width after the event, in device pixels. */
    private final int surfaceWidth;
    /** Surface height after the event, in device pixels. */
    private final int surfaceHeight;
    /** Released once the event is delivered, {@code null} if nobody waits for it. */
    private final CountDownLatch delivered;

    /**
     * Creates an event.
     *
     * @param platform The platform that applies it.
     * @param kind The kind of event.
     * @param surfaceWidth The surface width after the event, in device pixels.
     * @param surfaceHeight The surface height after the event, in device pixels.
     */
    AndroidEvent(AndroidPlatform platform, Kind kind, int surfaceWidth, int surfaceHeight)
    {
        this(platform, kind, surfaceWidth, surfaceHeight, null);
    }

    /**
     * Creates an event that releases a latch once delivered.
     *
     * @param platform The platform that applies it.
     * @param kind The kind of event.
     * @param surfaceWidth The surface width after the event, in device pixels.
     * @param surfaceHeight The surface height after the event, in device pixels.
     * @param delivered Released once the event is delivered, whether its delivery succeeded or failed; {@code null} if
     *            nobody waits for it.
     */
    AndroidEvent(AndroidPlatform platform, Kind kind, int surfaceWidth, int surfaceHeight, CountDownLatch delivered)
    {
        this.platform = platform;
        this.kind = kind;
        this.surfaceWidth = surfaceWidth;
        this.surfaceHeight = surfaceHeight;
        this.delivered = delivered;
    }

    @Override
    public Kind getKind()
    {
        return kind;
    }

    @Override
    public int getSurfaceWidth()
    {
        return surfaceWidth;
    }

    @Override
    public int getSurfaceHeight()
    {
        return surfaceHeight;
    }

    /**
     * {@inheritDoc}
     *
     * <p>
     * Then releases the latch of the event, if any, even when the delivery fails.
     * </p>
     */
    @Override
    public void deliver()
    {
        try
        {
            platform.deliver(this);
        }
        finally
        {
            if (delivered != null)
            {
                delivered.countDown();
            }
        }
    }
}
