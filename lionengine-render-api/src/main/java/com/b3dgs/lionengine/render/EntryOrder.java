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
package com.b3dgs.lionengine.render;

/**
 * Drawing order of the entries of a {@link CommandBuffer}: by ascending layer, keeping the submission order within a
 * layer, computed into preallocated arrays without allocation, and kept until the layers or the entries change. Not
 * thread-safe: owned by its buffer.
 */
final class EntryOrder
{
    /** Width growth of the merge runs. */
    private static final int GROWTH = 2;

    /**
     * Sorts the entries by ascending layer, keeping the submission order within a layer: a bottom-up merge sort into
     * the scratch array, skipped when the layers are already in order.
     *
     * @param layers The layer of each entry.
     * @param size The number of entries.
     * @param order Receives the entries in drawing order, at least {@code size} long.
     * @param scratch Scratch array, at least {@code size} long.
     */
    private static void sort(int[] layers, int size, int[] order, int[] scratch)
    {
        boolean ordered = true;
        for (int i = 0; i < size; i++)
        {
            order[i] = i;
            if (i > 0 && layers[i] < layers[i - 1])
            {
                ordered = false;
            }
        }
        if (!ordered)
        {
            int[] source = order;
            int[] target = scratch;
            for (int width = 1; width < size; width *= GROWTH)
            {
                for (int start = 0; start < size; start += GROWTH * width)
                {
                    merge(layers,
                          source,
                          target,
                          start,
                          Math.min(start + width, size),
                          Math.min(start + GROWTH * width, size));
                }
                final int[] swap = source;
                source = target;
                target = swap;
            }
            if (source != order)
            {
                System.arraycopy(source, 0, order, 0, size);
            }
        }
    }

    /**
     * Merges two consecutive sorted runs, the left run first on equal layers.
     *
     * @param layers The layer of each entry.
     * @param source The runs.
     * @param target The merged run.
     * @param start The first index of the left run.
     * @param middle The first index of the right run.
     * @param end The index after the right run.
     */
    private static void merge(int[] layers, int[] source, int[] target, int start, int middle, int end)
    {
        int left = start;
        int right = middle;
        for (int i = start; i < end; i++)
        {
            if (left < middle && (right >= end || layers[source[left]] <= layers[source[right]]))
            {
                target[i] = source[left];
                left++;
            }
            else
            {
                target[i] = source[right];
                right++;
            }
        }
    }

    /** Entries in drawing order. */
    private int[] order = new int[0];
    /** Scratch array of the sort. */
    private int[] scratch = new int[0];
    /** {@code true} when {@link #order} is up to date. */
    private boolean sorted;

    /**
     * Creates an empty order.
     */
    EntryOrder()
    {
        super();
    }

    /**
     * Replaces the arrays by arrays of a capacity, the order to be computed again.
     *
     * @param capacity The capacity of the buffer.
     */
    void allocate(int capacity)
    {
        order = new int[capacity];
        scratch = new int[capacity];
        sorted = false;
    }

    /**
     * Marks the order to be computed again at the next read: an entry was added, a layer changed or the buffer was
     * cleared.
     */
    void invalidate()
    {
        sorted = false;
    }

    /**
     * Returns the entry drawn at a rank, the order computed first when it is not up to date.
     *
     * @param layers The layer of each entry.
     * @param size The number of entries.
     * @param rank The rank in drawing order, in {@code [0, size)}, checked by the caller.
     * @return The entry index.
     */
    int get(int[] layers, int size, int rank)
    {
        if (!sorted)
        {
            sort(layers, size, order, scratch);
            sorted = true;
        }
        return order[rank];
    }
}
