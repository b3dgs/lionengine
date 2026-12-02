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
package com.b3dgs.lionengine.platform;

/**
 * Immutable platform event that hands itself to a {@link PlatformEventHandler} when the inbox delivers it: the event
 * every platform posts from its own threads (ADR-0018, ADR-0040, ADR-0153, REQ-PLATFORM-002).
 *
 * <p>
 * Created on the thread that sees the change (the window toolkit thread, the main thread of an application) and
 * delivered on the runtime thread. Immutable, so that a thread never changes an event another one reads.
 * </p>
 *
 * @since 11.0.0
 */
public final class PostedPlatformEvent implements PlatformEvent
{
    /** Handler that applies the event. */
    private final PlatformEventHandler handler;
    /** Kind of event. */
    private final Kind kind;
    /** Surface width after the event, in device pixels. */
    private final int surfaceWidth;
    /** Surface height after the event, in device pixels. */
    private final int surfaceHeight;

    /**
     * Creates an event.
     *
     * @param handler The handler that applies it (never {@code null}).
     * @param kind The kind of event (never {@code null}).
     * @param surfaceWidth The surface width after the event, in device pixels (not negative).
     * @param surfaceHeight The surface height after the event, in device pixels (not negative).
     * @throws IllegalArgumentException If {@code handler} or {@code kind} is {@code null}, or a size is negative.
     */
    public PostedPlatformEvent(PlatformEventHandler handler, Kind kind, int surfaceWidth, int surfaceHeight)
    {
        if (handler == null)
        {
            throw new IllegalArgumentException("Handler must not be null");
        }
        if (kind == null)
        {
            throw new IllegalArgumentException("Kind must not be null");
        }
        if (surfaceWidth < 0 || surfaceHeight < 0)
        {
            throw new IllegalArgumentException("Surface size must not be negative: " + surfaceWidth
                                               + " x "
                                               + surfaceHeight);
        }
        this.handler = handler;
        this.kind = kind;
        this.surfaceWidth = surfaceWidth;
        this.surfaceHeight = surfaceHeight;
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

    @Override
    public void deliver()
    {
        handler.onPlatformEvent(this);
    }
}
