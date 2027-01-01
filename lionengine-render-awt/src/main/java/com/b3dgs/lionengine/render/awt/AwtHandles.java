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
package com.b3dgs.lionengine.render.awt;

import java.util.Arrays;

/**
 * Handles of the textures, the index maps and the line palettes of the AWT renderer, each over a slot of the tables of
 * {@link AwtTextures} (ADR-0641).
 *
 * <p>
 * The slot of a released handle is given again, so that the tables stay as large as the most resources alive at once.
 * A handle is still never given twice: its low {@value #SLOT_BITS} bits are its slot, counted from {@code 1}, and its
 * high bits the number of times the slot was given before. A slot given as many times as those bits can count is
 * left out. The first handles are {@code 1}, {@code 2}, {@code 3} and so on.
 * </p>
 */
final class AwtHandles
{
    /** Number of bits of a slot: a million resources alive at once. */
    private static final int SLOT_BITS = 20;
    /** From a handle to the next one of the same slot. */
    private static final int STEP = 1 << SLOT_BITS;
    /** Mask of the slot of a handle. */
    private static final int SLOT = STEP - 1;
    /** Initial number of slots. */
    private static final int INITIAL = 16;

    /** Last handle given to each slot, negated once it is released; {@code 0} for a slot never given. */
    private int[] handles = new int[INITIAL];
    /** Slots to give again. */
    private int[] free = new int[INITIAL];
    /** Number of slots to give again. */
    private int freeCount;
    /** Last slot given for the first time. */
    private int last;

    /**
     * Creates the handles.
     */
    AwtHandles()
    {
        super();
    }

    /**
     * Gives a new handle.
     *
     * @return The handle, positive, never given before.
     * @throws IllegalStateException If a million resources are alive.
     */
    int take()
    {
        final int handle;
        if (freeCount > 0)
        {
            freeCount--;
            handle = STEP - handles[free[freeCount]];
        }
        else
        {
            if (last == SLOT)
            {
                throw new IllegalStateException("Too many textures alive: " + last);
            }
            last++;
            if (last == handles.length)
            {
                handles = Arrays.copyOf(handles, last * 2);
            }
            handle = last;
        }
        handles[handle & SLOT] = handle;
        return handle;
    }

    /**
     * Returns the slot of a handle.
     *
     * @param handle The handle, any value.
     * @return The slot, {@code 0} if the handle is not alive.
     */
    int find(int handle)
    {
        final int slot = handle & SLOT;
        return handle > 0 && slot <= last && handles[slot] == handle ? slot : 0;
    }

    /**
     * Releases a living handle: its slot may be given again.
     *
     * @param handle The handle, alive.
     */
    void release(int handle)
    {
        final int slot = handle & SLOT;
        handles[slot] = -handle;
        if (handle <= Integer.MAX_VALUE - STEP)
        {
            if (freeCount == free.length)
            {
                free = Arrays.copyOf(free, freeCount * 2);
            }
            free[freeCount] = slot;
            freeCount++;
        }
    }

    /**
     * Returns the size of a table that holds every slot given so far.
     *
     * @return The number of slots, the slot {@code 0}, which belongs to no handle, included.
     */
    int getCapacity()
    {
        return handles.length;
    }
}
