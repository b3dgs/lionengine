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
 * Stages of a {@link CommandBuffer}, in preallocated parallel arrays grown like its entries (ADR-0209, REQ-FILTER-009,
 * REQ-SPRITE-016).
 *
 * <p>
 * Each stage holds its kind, its layer, the index of its viewport in the viewports of the buffer, and its filter (an
 * effect) or its ambient color and the range of its lights in {@link CommandLights} (a lighting). The stages are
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
    /** Kinds. */
    private StageKind[] kinds = new StageKind[CAPACITY];
    /** Filters of the effects, {@code null} for another stage. */
    private OutputFilter[] filters = new OutputFilter[CAPACITY];
    /** Line tables of the line scrolls, {@code null} for another stage. */
    private LineTable[] tables = new LineTable[CAPACITY];
    /** Ambient colors of the lightings, {@code 0xRRGGBB}. */
    private int[] ambients = new int[CAPACITY];
    /** Index of the first light of each lighting in {@link #lights}. */
    private int[] firstLights = new int[CAPACITY];
    /** Number of lights of each lighting. */
    private int[] lightCounts = new int[CAPACITY];
    /** Lights of the lightings. */
    private final CommandLights lights = new CommandLights();
    /** Index of the first occluder of each lighting in {@link #occluders}. */
    private int[] firstOccluders = new int[CAPACITY];
    /** Number of occluders of each lighting. */
    private int[] occluderCounts = new int[CAPACITY];
    /** Occluders of the lightings. */
    private final CommandOccluders occluders = new CommandOccluders();
    /** Index of the last lighting added since the last clear, {@code -1} for none. */
    private int lastLighting = -1;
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
     * Removes every stage and lets go of the line tables; the capacity is kept. The filters stay referenced until
     * replaced, as the textures of the entries do.
     */
    void clear()
    {
        Arrays.fill(tables, 0, size, null);
        size = 0;
        sorted = false;
        lights.clear();
        occluders.clear();
        lastLighting = -1;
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
        final int stage = add(StageKind.EFFECT, layer, viewport);
        filters[stage] = filter;
    }

    /**
     * Adds a line-scroll stage.
     *
     * @param layer The layer after which it runs.
     * @param table The line table, checked by the buffer.
     * @param viewport The index of its viewport in the buffer.
     */
    void addLineScroll(int layer, LineTable table, int viewport)
    {
        final int stage = add(StageKind.LINE_SCROLL, layer, viewport);
        tables[stage] = table;
    }

    /**
     * Adds a lighting stage, the stage the next lights are added to.
     *
     * @param layer The layer after which it runs.
     * @param ambient The ambient color, {@code 0xRRGGBB}.
     * @param viewport The index of its viewport in the buffer.
     */
    void addLighting(int layer, int ambient, int viewport)
    {
        final int stage = add(StageKind.LIGHTING, layer, viewport);
        ambients[stage] = ambient;
        firstLights[stage] = lights.size();
        firstOccluders[stage] = occluders.size();
        lastLighting = stage;
    }

    /**
     * Adds a light to the last lighting stage.
     *
     * @param x The horizontal position, relative to the viewport of the stage.
     * @param y The vertical position, relative to the viewport of the stage.
     * @param radius The radius, checked by the buffer.
     * @param color The color, {@code 0xRRGGBB}.
     * @param intensity The intensity, checked by the buffer.
     * @throws IllegalStateException If no lighting stage was added since the last clear.
     */
    void addLight(float x, float y, float radius, int color, float intensity)
    {
        checkLighting();
        lights.add(x, y, radius, color, intensity);
        lightCounts[lastLighting]++;
    }

    /**
     * Adds an occluder to the last lighting stage.
     *
     * @param shape The shape, checked by the buffer.
     * @param x The horizontal position, relative to the viewport of the stage.
     * @param y The vertical position, relative to the viewport of the stage.
     * @param rotation The rotation in degrees, counter-clockwise.
     * @throws IllegalStateException If no lighting stage was added since the last clear.
     */
    void addOccluder(Occluder shape, float x, float y, float rotation)
    {
        checkLighting();
        occluders.add(shape, x, y, rotation);
        occluderCounts[lastLighting]++;
    }

    /**
     * Checks that a lighting stage was added.
     *
     * @throws IllegalStateException If no lighting stage was added since the last clear.
     */
    private void checkLighting()
    {
        if (lastLighting < 0)
        {
            throw new IllegalStateException("No lighting stage added since the last clear");
        }
    }

    /**
     * Returns the lights, to change the last one.
     *
     * @return The lights of the lightings.
     */
    CommandLights getLights()
    {
        return lights;
    }

    /**
     * Sets the height of the last light added.
     *
     * @param height The height in pixels above the frame plane.
     * @throws IllegalStateException If no light was added since the last clear.
     */
    void setLightHeight(float height)
    {
        lights.setHeight(height);
    }

    /**
     * Adds a stage of a kind, growing the arrays when full.
     *
     * @param kind The kind.
     * @param layer The layer after which it runs.
     * @param viewport The index of its viewport in the buffer.
     * @return The index of the stage.
     */
    private int add(StageKind kind, int layer, int viewport)
    {
        if (size == layers.length)
        {
            final int capacity = size * GROWTH;
            layers = Arrays.copyOf(layers, capacity);
            kinds = Arrays.copyOf(kinds, capacity);
            filters = Arrays.copyOf(filters, capacity);
            tables = Arrays.copyOf(tables, capacity);
            ambients = Arrays.copyOf(ambients, capacity);
            firstLights = Arrays.copyOf(firstLights, capacity);
            lightCounts = Arrays.copyOf(lightCounts, capacity);
            firstOccluders = Arrays.copyOf(firstOccluders, capacity);
            occluderCounts = Arrays.copyOf(occluderCounts, capacity);
            viewports = Arrays.copyOf(viewports, capacity);
            order = new int[capacity];
        }
        final int stage = size;
        layers[stage] = layer;
        kinds[stage] = kind;
        viewports[stage] = viewport;
        filters[stage] = null;
        tables[stage] = null;
        ambients[stage] = 0;
        firstLights[stage] = 0;
        lightCounts[stage] = 0;
        firstOccluders[stage] = 0;
        occluderCounts[stage] = 0;
        size++;
        sorted = false;
        return stage;
    }

    /**
     * Reads a stage into a holder, all but its viewport.
     *
     * @param stage The stage index.
     * @param target The holder.
     */
    void read(int stage, RenderStage target)
    {
        target.layer = layers[stage];
        target.kind = kinds[stage];
        target.filter = filters[stage];
        target.lineTable = tables[stage];
        target.ambient = ambients[stage];
        target.lights = lights;
        target.firstLight = firstLights[stage];
        target.lightCount = lightCounts[stage];
        target.occluders = occluders;
        target.firstOccluder = firstOccluders[stage];
        target.occluderCount = occluderCounts[stage];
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
