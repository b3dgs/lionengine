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
package com.b3dgs.lionengine.platform.lwjgl;

import com.b3dgs.lionengine.platform.PlatformEvent;

/**
 * Lifecycle event of the LWJGL platform, created during the handling of the window events and delivered by the inbox
 * at the start of the next iteration, on the same thread. Immutable.
 */
final class LwjglEvent implements PlatformEvent
{
    /** Platform that applies the event. */
    private final LwjglPlatform platform;
    /** Kind of event. */
    private final Kind kind;
    /** Surface width after the event, in device pixels. */
    private final int surfaceWidth;
    /** Surface height after the event, in device pixels. */
    private final int surfaceHeight;

    /**
     * Creates an event.
     *
     * @param platform The platform that applies it.
     * @param kind The kind of event.
     * @param surfaceWidth The surface width after the event, in device pixels.
     * @param surfaceHeight The surface height after the event, in device pixels.
     */
    LwjglEvent(LwjglPlatform platform, Kind kind, int surfaceWidth, int surfaceHeight)
    {
        this.platform = platform;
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
        platform.deliver(kind, surfaceWidth, surfaceHeight);
    }
}
