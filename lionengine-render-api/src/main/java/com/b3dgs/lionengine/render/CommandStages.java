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

import java.util.Arrays;

/**
 * Stages of a {@link CommandBuffer}, in preallocated parallel arrays grown like its entries (ADR-0209, REQ-FILTER-009).
 *
 * <p>
 * Each stage holds its layer, its filter and the index of its viewport in the viewports of the buffer. The stages are
 * read in running order, by ascending layer then in the order added, computed once after each change by a stable
 * insertion sort, without allocation; a frame holds few stages. Thread: the thread of its buffer.
 * </p>
 */
final class CommandStages
{
    /** Initial number of stages. */
    private static final int CAPACITY = 4;
    /** Capacity growth factor. */
    private static final int GROWTH = 2;

    /** Layers. */
    private int[] layers = new int[CAPACITY];
    /** Filters of the effects. */
    private OutputFilter[] filters = new OutputFilter[CAPACITY];
    /** Viewport index of each stage, in the viewports of the buffer. */
    private int[] viewports = new int[CAPACITY];
    /** Stages in running order. */
    private int[] order = new int[CAPACITY];
    /** Number of stages. */
    private int size;
    /** {@code true} when {@link #order} is up to date. */
    private boolean sorted;

    /**
     * Creates an empty storage.
     */
    CommandStages()
    {
        super();
    }

    /**
     * Removes every stage; the capacity is kept. The filters stay referenced until replaced, as the textures of the
     * entries do.
     */
    void clear()
    {
        size = 0;
        sorted = false;
    }

    /**
     * Adds an effect stage.
     *
     * @param layer The layer after which it runs.
     * @param filter The filter, checked by the buffer.
     * @param viewport The index of its viewport in the buffer.
     */
    void addEffect(int layer, OutputFilter filter, int viewport)
    {
        if (size == layers.length)
        {
            final int capacity = size * GROWTH;
            layers = Arrays.copyOf(layers, capacity);
            filters = Arrays.copyOf(filters, capacity);
            viewports = Arrays.copyOf(viewports, capacity);
            order = new int[capacity];
        }
        layers[size] = layer;
        filters[size] = filter;
        viewports[size] = viewport;
        size++;
        sorted = false;
    }

    /**
     * Returns the number of stages.
     *
     * @return The number of stages since the last clear.
     */
    int size()
    {
        return size;
    }

    /**
     * Returns the stage running at a rank.
     *
     * @param rank The rank in running order, in {@code [0, size())}.
     * @return The stage index.
     * @throws IndexOutOfBoundsException If {@code rank} is outside {@code [0, size())}.
     */
    int get(int rank)
    {
        if (rank < 0 || rank >= size)
        {
            throw new IndexOutOfBoundsException("Stage " + rank + " outside [0, " + size + ')');
        }
        if (!sorted)
        {
            sort();
        }
        return order[rank];
    }

    /**
     * Returns the layer of a stage.
     *
     * @param stage The stage index.
     * @return The layer.
     */
    int getLayer(int stage)
    {
        return layers[stage];
    }

    /**
     * Returns the filter of a stage.
     *
     * @param stage The stage index.
     * @return The filter.
     */
    OutputFilter getFilter(int stage)
    {
        return filters[stage];
    }

    /**
     * Returns the viewport index of a stage.
     *
     * @param stage The stage index.
     * @return The index of its viewport in the buffer.
     */
    int getViewport(int stage)
    {
        return viewports[stage];
    }

    /**
     * Sorts the stages by ascending layer, keeping the order added within a layer.
     */
    private void sort()
    {
        for (int i = 0; i < size; i++)
        {
            final int stage = i;
            int j = i;
            while (j > 0 && layers[order[j - 1]] > layers[stage])
            {
                order[j] = order[j - 1];
                j--;
            }
            order[j] = stage;
        }
        sorted = true;
    }
}
