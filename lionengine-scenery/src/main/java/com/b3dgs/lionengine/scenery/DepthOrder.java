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
package com.b3dgs.lionengine.scenery;

import java.util.Arrays;

import com.b3dgs.lionengine.graphics.Sprite;

/**
 * Draw order of the objects of a {@link DepthLayer}: their handles from the farthest to the nearest, objects at the
 * same depth in order of addition (ADR-0250 decision 11, ADR-0252).
 *
 * <p>
 * The order depends on the objects alone, never on the camera: it is kept between frames and sorted again only after
 * an object was added or moved in depth. An insertion sort does it, linear on an order that is already right or
 * nearly; when it would shift more than {@link #INSERTION_SHIFTS} entries per object, a merge sort into a scratch
 * array kept for it takes over, so that any order costs at most {@code n log n} steps. The key of an object, its depth
 * then its order of addition, is unique: both sorts give the same order. Nothing allocates outside
 * {@link #grow(int)}.
 * </p>
 *
 * <p>
 * A removed object leaves the order at the next {@link #update(Sprite[], double[], long[])}, in one pass for all of
 * them; a handle given again before that takes back its entry.
 * </p>
 */
final class DepthOrder
{
    /** Shifts per object the insertion sort may do before the merge sort takes over. */
    private static final int INSERTION_SHIFTS = 4;

    /** Handles in draw order, the farthest first. */
    private int[] handles;
    /** Scratch of the merge sort. */
    private int[] scratch;
    /** Tells, by handle, whether the handle has an entry in the order. */
    private boolean[] listed;
    /** Number of entries. */
    private int size;
    /** Number of entries whose object was removed. */
    private int stale;
    /** Tells whether the entries may be out of order. */
    private boolean unsorted;

    /**
     * Creates an empty order.
     *
     * @param capacity The number of handles it holds before growing, positive.
     */
    DepthOrder(int capacity)
    {
        super();

        handles = new int[capacity];
        scratch = new int[capacity];
        listed = new boolean[capacity];
    }

    /**
     * Grows the order.
     *
     * @param capacity The new number of handles it holds, above the current one.
     */
    void grow(int capacity)
    {
        handles = Arrays.copyOf(handles, capacity);
        scratch = new int[capacity];
        listed = Arrays.copyOf(listed, capacity);
    }

    /**
     * Adds an object.
     *
     * @param handle The handle of the object, below the capacity.
     */
    void add(int handle)
    {
        if (listed[handle])
        {
            stale--;
        }
        else
        {
            handles[size] = handle;
            size++;
            listed[handle] = true;
        }
        unsorted = true;
    }

    /**
     * Removes an object: its entry leaves at the next update.
     */
    void remove()
    {
        stale++;
    }

    /**
     * Tells that an object moved in depth.
     */
    void moved()
    {
        unsorted = true;
    }

    /**
     * Removes every object.
     */
    void clear()
    {
        for (int i = 0; i < size; i++)
        {
            listed[handles[i]] = false;
        }
        size = 0;
        stale = 0;
        unsorted = false;
    }

    /**
     * Brings the order up to date: drops the entries of the removed objects, then sorts if an object was added or
     * moved in depth.
     *
     * @param sprites The sprites by handle, {@code null} for a removed object.
     * @param depths The depths by handle, finite.
     * @param serials The order of addition by handle, unique.
     */
    void update(Sprite[] sprites, double[] depths, long[] serials)
    {
        if (stale > 0)
        {
            compact(sprites);
        }
        if (unsorted)
        {
            if (!insertion(depths, serials))
            {
                merge(depths, serials);
            }
            unsorted = false;
        }
    }

    /**
     * Returns the number of objects in the order, exact after an update.
     *
     * @return The number of entries.
     */
    int size()
    {
        return size;
    }

    /**
     * Returns the handle at a rank of the order.
     *
     * @param rank The rank, from {@code 0} for the farthest object, below the size.
     * @return The handle.
     */
    int get(int rank)
    {
        return handles[rank];
    }

    /**
     * Drops the entries of the removed objects, keeping the order of the others.
     *
     * @param sprites The sprites by handle, {@code null} for a removed object.
     */
    private void compact(Sprite[] sprites)
    {
        int kept = 0;
        for (int i = 0; i < size; i++)
        {
            final int handle = handles[i];
            if (sprites[handle] == null)
            {
                listed[handle] = false;
            }
            else
            {
                handles[kept] = handle;
                kept++;
            }
        }
        size = kept;
        stale = 0;
    }

    /**
     * Sorts by insertion, while the order is nearly right.
     *
     * @param depths The depths by handle.
     * @param serials The order of addition by handle.
     * @return {@code true} if the order is sorted, {@code false} if the sort gave up: the entries are then the same in
     *         another order.
     */
    private boolean insertion(double[] depths, long[] serials)
    {
        long budget = (long) size * INSERTION_SHIFTS;
        for (int i = 1; i < size && budget >= 0L; i++)
        {
            final int handle = handles[i];
            int j = i - 1;
            while (j >= 0 && isBefore(handle, handles[j], depths, serials))
            {
                handles[j + 1] = handles[j];
                j--;
                budget--;
            }
            handles[j + 1] = handle;
        }
        return budget >= 0L;
    }

    /**
     * Sorts by merging runs of doubling length between the order and the scratch.
     *
     * @param depths The depths by handle.
     * @param serials The order of addition by handle.
     */
    private void merge(double[] depths, long[] serials)
    {
        int[] from = handles;
        int[] into = scratch;
        for (int run = 1; run < size; run += run)
        {
            for (int start = 0; start < size; start += run + run)
            {
                final int middle = Math.min(start + run, size);
                final int end = Math.min(middle + run, size);
                mergeRuns(from, into, start, middle, end, depths, serials);
            }
            final int[] swap = from;
            from = into;
            into = swap;
        }
        if (from != handles)
        {
            System.arraycopy(from, 0, handles, 0, size);
        }
    }

    /**
     * Merges two sorted runs that follow each other.
     *
     * @param from The source, holding the run {@code [start, middle)} then the run {@code [middle, end)}.
     * @param into The target, written over {@code [start, end)}.
     * @param start The start of the first run.
     * @param middle The start of the second run.
     * @param end The end of the second run.
     * @param depths The depths by handle.
     * @param serials The order of addition by handle.
     */
    private static void mergeRuns(int[] from,
                                  int[] into,
                                  int start,
                                  int middle,
                                  int end,
                                  double[] depths,
                                  long[] serials)
    {
        int left = start;
        int right = middle;
        for (int i = start; i < end; i++)
        {
            if (left < middle && (right >= end || !isBefore(from[right], from[left], depths, serials)))
            {
                into[i] = from[left];
                left++;
            }
            else
            {
                into[i] = from[right];
                right++;
            }
        }
    }

    /**
     * Tells whether an object is drawn before another: farther, or at the same depth and added earlier.
     *
     * @param first The handle of the first object.
     * @param second The handle of the second object.
     * @param depths The depths by handle, finite.
     * @param serials The order of addition by handle.
     * @return {@code true} if the first object is drawn before the second.
     */
    private static boolean isBefore(int first, int second, double[] depths, long[] serials)
    {
        final double depth = depths[first];
        final double other = depths[second];
        // Finite depths: once the first is not farther, "not nearer" means the same depth.
        return depth > other || depth >= other && serials[first] < serials[second];
    }
}
