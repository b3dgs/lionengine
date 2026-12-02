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
package com.b3dgs.lionengine.input;

import com.b3dgs.lionengine.InboxEvent;

/**
 * The move event of one pointer of a {@link DeviceEvents}: posted once, it takes the position of every later move
 * until its delivery, where it applies the last one (ADR-0161). The platform thread writes the position and the
 * runtime thread reads it under the monitor of the event.
 */
final class PointerMove implements InboxEvent
{
    /** Runtime side of the device. */
    private final DeviceRoute route;
    /** Conversion of the pointer positions. */
    private final PointerConversion conversion;
    /** Pointer index. */
    private final int pointer;
    /** Horizontal device position, under the monitor of the event. */
    private double x;
    /** Vertical device position, under the monitor of the event. */
    private double y;
    /** {@code true} from the post until the delivery reads the position, under the monitor of the event. */
    private boolean pending;

    /**
     * Creates the event.
     *
     * @param route The runtime side of the device.
     * @param conversion The conversion of the pointer positions.
     * @param pointer The pointer index.
     */
    PointerMove(DeviceRoute route, PointerConversion conversion, int pointer)
    {
        this.route = route;
        this.conversion = conversion;
        this.pointer = pointer;
    }

    /**
     * Replaces the position of the event if it still waits for its delivery. Platform thread.
     *
     * @param newX The horizontal device position.
     * @param newY The vertical device position.
     * @return {@code true} if replaced, {@code false} if the event does not wait.
     */
    synchronized boolean replace(double newX, double newY)
    {
        if (pending)
        {
            x = newX;
            y = newY;
        }
        return pending;
    }

    /**
     * Marks the event as waiting with a position, before its post. Platform thread.
     *
     * @param newX The horizontal device position.
     * @param newY The vertical device position.
     * @return {@code true} if marked, {@code false} if the event already waits.
     */
    synchronized boolean start(double newX, double newY)
    {
        final boolean free = !pending;
        if (free)
        {
            x = newX;
            y = newY;
            pending = true;
        }
        return free;
    }

    /**
     * Frees the event after a post the inbox rejected. Platform thread.
     */
    synchronized void cancel()
    {
        pending = false;
    }

    @Override
    public void deliver()
    {
        final double deviceX;
        final double deviceY;
        synchronized (this)
        {
            deviceX = x;
            deviceY = y;
            pending = false;
        }
        route.applyMove(pointer,
                        conversion.toLogicalX(deviceX),
                        conversion.toLogicalY(deviceY),
                        conversion.contains(deviceX, deviceY));
    }
}
