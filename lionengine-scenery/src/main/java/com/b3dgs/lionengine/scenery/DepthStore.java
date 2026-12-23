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
import com.b3dgs.lionengine.render.CommandBuffer;

/**
 * The objects of a {@link DepthLayer}: their values in parallel arrays read by the layer, one place per handle, and the
 * life of the handles (ADR-0252). A removed handle is given again before a new one, the one removed last first; a full
 * store doubles its arrays, its only allocation.
 */
final class DepthStore
{
    /** Growth factor of a full store. */
    private static final int GROWTH = 2;

    /** Sprites by handle, {@code null} for a handle without object. */
    Sprite[] sprites;
    /** Horizontal positions by handle, in meters. */
    double[] xs;
    /** Vertical positions by handle, in meters. */
    double[] ys;
    /** Depths by handle, in meters. */
    double[] zs;
    /** Horizontal scales by handle. */
    double[] scalesX;
    /** Vertical scales by handle. */
    double[] scalesY;
    /** Horizontal anchors by handle, as fractions of the frame. */
    double[] anchorsX;
    /** Vertical anchors by handle, as fractions of the frame. */
    double[] anchorsY;
    /** Tints by handle. */
    int[] tints;
    /** Alphas by handle. */
    double[] alphas;
    /** Visibility flags by handle. */
    boolean[] visibles;
    /** Order of addition by handle. */
    long[] serials;
    /** Handles free to be given again. */
    private int[] free;
    /** Number of free handles. */
    private int freeCount;
    /** First handle never given. */
    private int next;
    /** Number of objects. */
    private int count;
    /** Order of addition of the next object. */
    private long serial;

    /**
     * Creates an empty store.
     *
     * @param capacity The number of objects it holds before growing, at least {@code 1}.
     */
    DepthStore(int capacity)
    {
        super();

        sprites = new Sprite[capacity];
        xs = new double[capacity];
        ys = new double[capacity];
        zs = new double[capacity];
        scalesX = new double[capacity];
        scalesY = new double[capacity];
        anchorsX = new double[capacity];
        anchorsY = new double[capacity];
        tints = new int[capacity];
        alphas = new double[capacity];
        visibles = new boolean[capacity];
        serials = new long[capacity];
        free = new int[capacity];
    }

    /**
     * Adds an object with the default values, growing first when the store is full.
     *
     * @param sprite The sprite.
     * @param x The horizontal position, in meters.
     * @param y The vertical position, in meters.
     * @param z The depth, in meters.
     * @return The handle of the object.
     */
    int add(Sprite sprite, double x, double y, double z)
    {
        final int handle = take();
        sprites[handle] = sprite;
        xs[handle] = x;
        ys[handle] = y;
        zs[handle] = z;
        scalesX[handle] = 1.0;
        scalesY[handle] = 1.0;
        anchorsX[handle] = DepthLayer.DEFAULT_ANCHOR_X;
        anchorsY[handle] = DepthLayer.DEFAULT_ANCHOR_Y;
        tints[handle] = CommandBuffer.NO_TINT;
        alphas[handle] = 1.0;
        visibles[handle] = true;
        serials[handle] = serial;
        serial++;
        count++;
        return handle;
    }

    /**
     * Removes an object, whose handle becomes free.
     *
     * @param handle The handle, checked.
     */
    void remove(int handle)
    {
        sprites[handle] = null;
        free[freeCount] = handle;
        freeCount++;
        count--;
    }

    /**
     * Removes every object; the handles are given from {@code 0} again.
     */
    void clear()
    {
        Arrays.fill(sprites, 0, next, null);
        freeCount = 0;
        next = 0;
        count = 0;
        serial = 0L;
    }

    /**
     * Returns the number of objects.
     *
     * @return The number of objects.
     */
    int size()
    {
        return count;
    }

    /**
     * Returns the capacity.
     *
     * @return The number of objects held before growing.
     */
    int getCapacity()
    {
        return sprites.length;
    }

    /**
     * Checks a handle.
     *
     * @param handle The handle.
     * @throws IllegalArgumentException If the handle is not that of an object of the layer.
     */
    void check(int handle)
    {
        if (handle < 0 || handle >= next || sprites[handle] == null)
        {
            throw new IllegalArgumentException("Handle not of an object of the layer: " + handle);
        }
    }

    /**
     * Takes a handle: the one freed last, else a new one.
     *
     * @return The handle.
     */
    private int take()
    {
        final int handle;
        if (freeCount > 0)
        {
            freeCount--;
            handle = free[freeCount];
        }
        else
        {
            if (next == sprites.length)
            {
                grow();
            }
            handle = next;
            next++;
        }
        return handle;
    }

    /**
     * Doubles the capacity.
     */
    private void grow()
    {
        final int capacity = sprites.length * GROWTH;
        sprites = Arrays.copyOf(sprites, capacity);
        xs = Arrays.copyOf(xs, capacity);
        ys = Arrays.copyOf(ys, capacity);
        zs = Arrays.copyOf(zs, capacity);
        scalesX = Arrays.copyOf(scalesX, capacity);
        scalesY = Arrays.copyOf(scalesY, capacity);
        anchorsX = Arrays.copyOf(anchorsX, capacity);
        anchorsY = Arrays.copyOf(anchorsY, capacity);
        tints = Arrays.copyOf(tints, capacity);
        alphas = Arrays.copyOf(alphas, capacity);
        visibles = Arrays.copyOf(visibles, capacity);
        serials = Arrays.copyOf(serials, capacity);
        free = Arrays.copyOf(free, capacity);
    }
}
