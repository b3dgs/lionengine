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
package com.b3dgs.lionengine.examples.core;

import com.b3dgs.lionengine.Sorts;

/**
 * Orders the targets of a tower from the nearest to the farthest at each step, without allocating (REQ-PERF-001,
 * REQ-DOC-001, ADR-0463).
 *
 * <p>
 * {@link Sorts#sort(long[], int)} orders the first values of an array the game keeps. To order something else than
 * numbers, a game puts the key in the high bits of each value and what it orders in the low ones: here the distance in
 * millimeters, then the index of the target, so that two targets at the same distance keep the order of their indices,
 * the same on every platform. Headless.
 * </p>
 *
 * @since 11.0.0
 */
public final class SortsExample
{
    /** Millimeters per meter. */
    private static final double MILLIMETERS = 1000.0;
    /** The bits of the index of a target, below its distance. */
    private static final int INDEX_BITS = Integer.SIZE;

    /** The distance then the index of each target, sorted. */
    private final long[] order;

    /**
     * Creates the order of a number of targets.
     *
     * @param capacity The largest number of targets.
     */
    public SortsExample(int capacity)
    {
        order = new long[capacity];
    }

    /**
     * Orders the targets of a step.
     *
     * @param distances The distance of each target, in meters, from {@code 0} to a million.
     * @param count The number of targets, at most the capacity.
     */
    public void sort(double[] distances, int count)
    {
        for (int i = 0; i < count; i++)
        {
            order[i] = Math.round(distances[i] * MILLIMETERS) << INDEX_BITS | i;
        }
        Sorts.sort(order, count);
    }

    /**
     * Returns a target by its rank in the last order.
     *
     * @param rank The rank, {@code 0} for the nearest target, below the number of targets sorted.
     * @return The index of the target.
     */
    public int getTarget(int rank)
    {
        return (int) order[rank];
    }
}
