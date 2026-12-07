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
package com.b3dgs.lionengine.testsupport;

import java.util.HashMap;
import java.util.Map;

import com.b3dgs.lionengine.render.RasterResources;

/**
 * Raster resources of the {@link RecordingBackend}: the index maps and the line palettes created in it, kept as given
 * (ADR-0245, REQ-RASTER-001). Not thread-safe: the test drives it from one thread.
 */
final class RecordingRasters
{
    /** Descriptions of the live index maps by handle. */
    private final Map<Integer, RecordedIndexMap> indexMaps = new HashMap<>();
    /** Slots of the live index maps by handle. */
    private final Map<Integer, byte[]> slots = new HashMap<>();
    /** Colors of the live line palettes by handle. */
    private final Map<Integer, int[]> colors = new HashMap<>();
    /** Sizes and update counts of the live line palettes by handle: colors, lines, updates. */
    private final Map<Integer, int[]> palettes = new HashMap<>();

    /**
     * Creates an empty storage.
     */
    RecordingRasters()
    {
        super();
    }

    /**
     * Keeps an index map under a handle, after checking it.
     *
     * @param handle The handle.
     * @param map Its description.
     * @param mapSlots Its slots, shared.
     * @throws IllegalArgumentException If the arguments are refused by {@link RasterResources}.
     */
    void addIndexMap(int handle, RecordedIndexMap map, byte[] mapSlots)
    {
        RasterResources.checkIndexMap(map.x(), map.y(), map.width(), map.height(), map.colors(), mapSlots);
        final Integer key = Integer.valueOf(handle);
        indexMaps.put(key, map);
        slots.put(key, mapSlots);
    }

    /**
     * Keeps a line palette under a handle, after checking it.
     *
     * @param handle The handle.
     * @param colorCount The number of colors per line.
     * @param lines The number of lines.
     * @param rgb Its colors, shared.
     * @throws IllegalArgumentException If the arguments are refused by {@link RasterResources}.
     */
    void addLinePalette(int handle, int colorCount, int lines, int[] rgb)
    {
        RasterResources.checkLinePalette(colorCount, lines, rgb);
        final Integer key = Integer.valueOf(handle);
        colors.put(key, rgb);
        palettes.put(key, new int[]
        {
            colorCount, lines, 0
        });
    }

    /**
     * Counts an update of a line palette.
     *
     * @param handle The handle.
     * @throws IllegalArgumentException If the handle is not a living line palette.
     */
    void update(int handle)
    {
        final int[] palette = palettes.get(Integer.valueOf(handle));
        if (palette == null)
        {
            throw new IllegalArgumentException("Line palette not alive: " + handle);
        }
        palette[2]++;
    }

    /**
     * Forgets a resource, if the handle is one.
     *
     * @param handle The handle.
     */
    void release(int handle)
    {
        final Integer key = Integer.valueOf(handle);
        indexMaps.remove(key);
        slots.remove(key);
        colors.remove(key);
        palettes.remove(key);
    }

    /**
     * Tells whether a handle is a living index map or line palette.
     *
     * @param handle The handle.
     * @return {@code true} if it is.
     */
    boolean has(int handle)
    {
        final Integer key = Integer.valueOf(handle);
        return indexMaps.containsKey(key) || palettes.containsKey(key);
    }

    /**
     * Returns the description of an index map.
     *
     * @param handle The handle.
     * @return The description, {@code null} if the handle is not a living index map.
     */
    RecordedIndexMap getIndexMap(int handle)
    {
        return indexMaps.get(Integer.valueOf(handle));
    }

    /**
     * Returns the slots of an index map.
     *
     * @param handle The handle.
     * @return The shared slots, {@code null} if the handle is not a living index map.
     */
    byte[] getSlots(int handle)
    {
        return slots.get(Integer.valueOf(handle));
    }

    /**
     * Returns the description of a line palette.
     *
     * @param handle The handle.
     * @return The description, {@code null} if the handle is not a living line palette.
     */
    RecordedLinePalette getLinePalette(int handle)
    {
        final int[] palette = palettes.get(Integer.valueOf(handle));
        final RecordedLinePalette recorded;
        if (palette == null)
        {
            recorded = null;
        }
        else
        {
            recorded = new RecordedLinePalette(palette[0], palette[1], palette[2]);
        }
        return recorded;
    }

    /**
     * Returns the colors of a line palette.
     *
     * @param handle The handle.
     * @return The shared colors, {@code null} if the handle is not a living line palette.
     */
    int[] getColors(int handle)
    {
        return colors.get(Integer.valueOf(handle));
    }
}
