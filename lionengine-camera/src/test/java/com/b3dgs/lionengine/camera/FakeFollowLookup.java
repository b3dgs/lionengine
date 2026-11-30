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
package com.b3dgs.lionengine.camera;

import java.util.Arrays;

/**
 * A fake {@link FollowLookup} for tests: a fixed set of objects placed by hand, moved, removed, and its calls counted
 * (REQ-CAM-004, ADR-0045, ADR-0092).
 *
 * <p>
 * Published in the {@code camera} test JAR. A removed key is reported absent, as the world adapter reports a stale ID.
 * {@link #locate(long, double[])} allocates nothing.
 * </p>
 *
 * @since 11.0.0
 */
public final class FakeFollowLookup implements FollowLookup
{
    /** Default number of objects. */
    public static final int DEFAULT_CAPACITY = 8;

    /** Keys of the placed objects, {@link Camera#NO_TARGET} for a free entry. */
    private final long[] keys;
    /** Horizontal positions, in meters. */
    private final double[] xs;
    /** Vertical positions, in meters. */
    private final double[] ys;
    /** Number of calls of {@link #locate(long, double[])}. */
    private int calls;

    /**
     * Creates a lookup of {@link #DEFAULT_CAPACITY} objects, none placed.
     */
    public FakeFollowLookup()
    {
        this(DEFAULT_CAPACITY);
    }

    /**
     * Creates a lookup, none placed.
     *
     * @param capacity The number of objects, at least {@code 1}.
     */
    public FakeFollowLookup(int capacity)
    {
        super();
        keys = new long[capacity];
        xs = new double[capacity];
        ys = new double[capacity];
        Arrays.fill(keys, CameraFollow.NO_TARGET);
    }

    /**
     * Places an object, or moves it if it is placed.
     *
     * @param key The key, not {@link Camera#NO_TARGET}.
     * @param x The horizontal coordinate of its center, in meters.
     * @param y The vertical coordinate of its center, in meters.
     * @throws IllegalStateException If the lookup is full.
     */
    public void place(long key, double x, double y)
    {
        int index = indexOf(key);
        if (index < 0)
        {
            index = indexOf(CameraFollow.NO_TARGET);
            if (index < 0)
            {
                throw new IllegalStateException("Fake follow lookup full");
            }
            keys[index] = key;
        }
        xs[index] = x;
        ys[index] = y;
    }

    /**
     * Removes an object: its key is reported absent from now on. Does nothing for a key not placed.
     *
     * @param key The key.
     */
    public void remove(long key)
    {
        final int index = indexOf(key);
        if (index >= 0)
        {
            keys[index] = CameraFollow.NO_TARGET;
        }
    }

    /**
     * Returns the number of calls of {@link #locate(long, double[])}.
     *
     * @return The number of calls.
     */
    public int getCalls()
    {
        return calls;
    }

    @Override
    public boolean locate(long key, double[] position)
    {
        calls++;
        final int index = key == CameraFollow.NO_TARGET ? -1 : indexOf(key);
        if (index >= 0)
        {
            position[0] = xs[index];
            position[1] = ys[index];
        }
        return index >= 0;
    }

    /**
     * Finds the entry of a key.
     *
     * @param key The key.
     * @return The index, {@code -1} if absent.
     */
    private int indexOf(long key)
    {
        for (int i = 0; i < keys.length; i++)
        {
            if (keys[i] == key)
            {
                return i;
            }
        }
        return -1;
    }
}
