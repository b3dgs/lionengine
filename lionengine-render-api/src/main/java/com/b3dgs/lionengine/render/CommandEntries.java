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
 * Values of the entries of a {@link CommandBuffer}, one array per field, indexed by entry, grown together (ADR-0019);
 * kept out of the buffer, which reads and writes them, to keep it within the method limit of Sonar (S1448, ADR-0452).
 */
final class CommandEntries
{
    /** Texture handles. */
    int[] textures;
    /** Source rectangle left edges. */
    int[] sourceX;
    /** Source rectangle top edges. */
    int[] sourceY;
    /** Source rectangle widths. */
    int[] sourceWidth;
    /** Source rectangle heights. */
    int[] sourceHeight;
    /** Horizontal positions. */
    float[] positionX;
    /** Vertical positions. */
    float[] positionY;
    /** Horizontal scales. */
    float[] scaleX;
    /** Vertical scales. */
    float[] scaleY;
    /** Rotations in degrees. */
    float[] rotations;
    /** Horizontal pivots. */
    float[] pivotX;
    /** Vertical pivots. */
    float[] pivotY;
    /** Tints. */
    int[] tints;
    /** Alphas. */
    float[] alphas;
    /** Layers. */
    int[] layers;
    /** Ordinals of the blend modes. */
    byte[] blends;
    /** Normal-map texture handles, {@link #NO_NORMAL_MAP} for none. */
    int[] normalMaps;
    /** Rasters: the index-map handle in the high half, the line-palette handle in the low half, {@code 0} for none. */
    long[] rasters;
    /** Viewport index of each entry in {@link #viewports}. */
    int[] entryViewports;

    /**
     * Creates the empty arrays; {@link #allocate(int)} gives them their capacity.
     */
    CommandEntries()
    {
        super();
    }

    /**
     * Grows the arrays to a capacity, keeping the entries.
     *
     * @param capacity The new capacity.
     */
    void allocate(int capacity)
    {
        textures = ArrayGrowth.grow(textures, capacity);
        sourceX = ArrayGrowth.grow(sourceX, capacity);
        sourceY = ArrayGrowth.grow(sourceY, capacity);
        sourceWidth = ArrayGrowth.grow(sourceWidth, capacity);
        sourceHeight = ArrayGrowth.grow(sourceHeight, capacity);
        positionX = ArrayGrowth.grow(positionX, capacity);
        positionY = ArrayGrowth.grow(positionY, capacity);
        scaleX = ArrayGrowth.grow(scaleX, capacity);
        scaleY = ArrayGrowth.grow(scaleY, capacity);
        rotations = ArrayGrowth.grow(rotations, capacity);
        pivotX = ArrayGrowth.grow(pivotX, capacity);
        pivotY = ArrayGrowth.grow(pivotY, capacity);
        tints = ArrayGrowth.grow(tints, capacity);
        alphas = ArrayGrowth.grow(alphas, capacity);
        layers = ArrayGrowth.grow(layers, capacity);
        blends = ArrayGrowth.grow(blends, capacity);
        normalMaps = ArrayGrowth.grow(normalMaps, capacity);
        rasters = ArrayGrowth.grow(rasters, capacity);
        entryViewports = ArrayGrowth.grow(entryViewports, capacity);
    }
}
