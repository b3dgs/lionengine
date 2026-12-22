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
 * An event of a {@link DeviceEvents} posted once for many values: it takes every later value until its delivery, where
 * it applies the last one (ADR-0161, ADR-0465). A pointer has one for its positions ({@link PointerMove}), an axis one
 * for its values ({@link AxisMove}).
 *
 * <p>
 * The event is closed when something that must be delivered before the next value is posted: a closed event keeps its
 * value and takes no other one until it is started again, once delivered. The platform thread writes the value and the
 * runtime thread reads it, both under the monitor of the event.
 * </p>
 */
abstract class MergedEvent implements InboxEvent
{
    /** First value. */
    private double x;
    /** Second value. */
    private double y;
    /** {@code true} from the post until the delivery reads the value. */
    private boolean pending;
    /** Whether the event may take a newer value while it waits. */
    private boolean open;

    /**
     * Creates the event, neither waiting nor open.
     */
    MergedEvent()
    {
        super();
    }

    /**
     * Applies the last value to the device route. Runtime thread.
     *
     * @param lastX The first value.
     * @param lastY The second value.
     */
    abstract void apply(double lastX, double lastY);

    /**
     * Replaces the value of the event if it still waits for its delivery and is open. Platform thread.
     *
     * @param newX The first value.
     * @param newY The second value.
     * @return {@code true} if replaced, {@code false} if the event does not wait or is closed.
     */
    final synchronized boolean merge(double newX, double newY)
    {
        final boolean merged = open && pending;
        if (merged)
        {
            x = newX;
            y = newY;
        }
        return merged;
    }

    /**
     * Marks the event as waiting and open with a value, before its post. Platform thread.
     *
     * @param newX The first value.
     * @param newY The second value.
     * @return {@code true} if marked, {@code false} if the event already waits.
     */
    final synchronized boolean start(double newX, double newY)
    {
        final boolean free = !pending;
        if (free)
        {
            x = newX;
            y = newY;
            pending = true;
            open = true;
        }
        return free;
    }

    /**
     * Frees the event after a post the inbox rejected. Platform thread.
     */
    final synchronized void cancel()
    {
        pending = false;
    }

    /**
     * Closes the event: the next value is delivered after what is posted from now on. Platform thread.
     */
    final synchronized void close()
    {
        open = false;
    }

    @Override
    public final void deliver()
    {
        final double lastX;
        final double lastY;
        synchronized (this)
        {
            lastX = x;
            lastY = y;
            pending = false;
        }
        apply(lastX, lastY);
    }
}
