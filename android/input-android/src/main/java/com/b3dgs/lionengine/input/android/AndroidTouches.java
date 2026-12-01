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
package com.b3dgs.lionengine.input.android;

import java.util.Arrays;

import com.b3dgs.lionengine.input.DeviceEvents;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.PointerButton;

/**
 * Touch pointers of the surface: each touch takes a pointer index of the engine for as long as it lasts (REQ-IN-002,
 * REQ-IN-004, ADR-0098, ADR-0122).
 *
 * <p>
 * A new touch, named by its Android pointer id, takes the lowest free index in {@code [0, }{@link InputState#POINTERS}
 * {@code )}, so the first touch is pointer {@code 0}, a second one while the first lasts pointer {@code 1}, and a
 * touch that starts while every index is taken is ignored until it ends. A touch posts its position in device pixels
 * of the surface when it starts and each time it moves (an unchanged position is not posted again), and its exit when
 * it ends, which keeps its last position flagged outside: {@link InputState#isPointerInside(int)} tells whether a
 * finger touches the presented frame. Pointer {@code 0} is also {@link PointerButton#LEFT}, pressed when its touch
 * starts and released when it ends, so a game reads a tap as a click. A canceled gesture ends every touch.
 * </p>
 *
 * <p>
 * Called from the main thread, the platform thread of the device; plain Java, allocation-free.
 * </p>
 */
final class AndroidTouches
{
    /** Free index. */
    private static final int FREE = -1;

    /** Events of the device. */
    private final DeviceEvents events;
    /** Android pointer id of each index, {@link #FREE} when free. */
    private final int[] ids = new int[InputState.POINTERS];
    /** Last horizontal position posted for each index, in device pixels. */
    private final double[] xs = new double[InputState.POINTERS];
    /** Last vertical position posted for each index, in device pixels. */
    private final double[] ys = new double[InputState.POINTERS];

    /**
     * Creates the touches of a device.
     *
     * @param events The events of the device.
     */
    AndroidTouches(DeviceEvents events)
    {
        this.events = events;
        Arrays.fill(ids, FREE);
    }

    /**
     * Starts a touch: takes the lowest free index, posts the position, and presses {@link PointerButton#LEFT} for
     * pointer {@code 0}. Ignored when every index is taken or the touch already has one.
     *
     * @param id The Android pointer id.
     * @param x The horizontal position, in device pixels of the surface.
     * @param y The vertical position, in device pixels of the surface, Y down.
     */
    void down(int id, double x, double y)
    {
        if (indexOf(id) == FREE)
        {
            final int index = indexOf(FREE);
            if (index != FREE)
            {
                ids[index] = id;
                post(index, x, y);
                if (index == 0)
                {
                    events.press(PointerButton.LEFT);
                }
            }
        }
    }

    /**
     * Moves a touch: posts its position unless unchanged. Ignored for a touch without index.
     *
     * @param id The Android pointer id.
     * @param x The horizontal position, in device pixels of the surface.
     * @param y The vertical position, in device pixels of the surface, Y down.
     */
    void move(int id, double x, double y)
    {
        final int index = indexOf(id);
        if (index != FREE && (Double.compare(xs[index], x) != 0 || Double.compare(ys[index], y) != 0))
        {
            post(index, x, y);
        }
    }

    /**
     * Ends a touch at its last position: moves it there, releases {@link PointerButton#LEFT} for pointer {@code 0},
     * posts its exit and frees its index. Ignored for a touch without index.
     *
     * @param id The Android pointer id.
     * @param x The horizontal position, in device pixels of the surface.
     * @param y The vertical position, in device pixels of the surface, Y down.
     */
    void up(int id, double x, double y)
    {
        move(id, x, y);
        final int index = indexOf(id);
        if (index != FREE)
        {
            end(index);
        }
    }

    /**
     * Ends every touch, when the gesture is canceled.
     */
    void cancel()
    {
        for (int index = 0; index < ids.length; index++)
        {
            if (ids[index] != FREE)
            {
                end(index);
            }
        }
    }

    /**
     * Returns the index of a touch.
     *
     * @param id The Android pointer id, or {@link #FREE} for the lowest free index.
     * @return The index, {@link #FREE} if none.
     */
    private int indexOf(int id)
    {
        int found = FREE;
        for (int index = 0; index < ids.length && found == FREE; index++)
        {
            if (ids[index] == id)
            {
                found = index;
            }
        }
        return found;
    }

    /**
     * Posts the position of an index.
     *
     * @param index The pointer index.
     * @param x The horizontal position, in device pixels.
     * @param y The vertical position, in device pixels.
     */
    private void post(int index, double x, double y)
    {
        xs[index] = x;
        ys[index] = y;
        events.move(index, x, y);
    }

    /**
     * Ends the touch of an index.
     *
     * @param index The pointer index.
     */
    private void end(int index)
    {
        if (index == 0)
        {
            events.release(PointerButton.LEFT);
        }
        events.exit(index);
        ids[index] = FREE;
    }
}
