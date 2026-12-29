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
    /** Line tables of the entries drawn through one. */
    final CommandLines lines = new CommandLines();
    /** Meshes of the entries drawn through one. */
    final CommandMeshes meshes = new CommandMeshes();
    /** Materials of the entries drawn with one. */
    final CommandMaterials materials = new CommandMaterials();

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
        lines.allocate(capacity);
        meshes.allocate(capacity);
        materials.allocate(capacity);
    }

    /**
     * Lets go of the line tables, the meshes and the materials.
     */
    void clear()
    {
        lines.clear();
        meshes.clear();
        materials.clear();
    }

    /**
     * Gives a new entry the default values, but its texture, its source rectangle and its viewport.
     *
     * @param entry The entry.
     */
    void reset(int entry)
    {
        positionX[entry] = 0.0F;
        positionY[entry] = 0.0F;
        scaleX[entry] = 1.0F;
        scaleY[entry] = 1.0F;
        rotations[entry] = 0.0F;
        pivotX[entry] = 0.0F;
        pivotY[entry] = 0.0F;
        tints[entry] = CommandBuffer.NO_TINT;
        alphas[entry] = 1.0F;
        layers[entry] = 0;
        blends[entry] = (byte) BlendMode.NORMAL.ordinal();
        normalMaps[entry] = CommandBuffer.NO_NORMAL_MAP;
        rasters[entry] = CommandBuffer.NO_RASTER;
        lines.reset(entry);
        meshes.reset(entry);
        materials.reset(entry);
    }

    /**
     * Reads every value of an entry into a holder.
     *
     * @param entry The entry.
     * @param viewports The viewports of the buffer.
     * @param guard The columns of the guard band.
     * @param target The holder.
     */
    void read(int entry, CommandViewports viewports, int guard, RenderCommand target)
    {
        target.texture = textures[entry];
        target.sourceX = sourceX[entry];
        target.sourceY = sourceY[entry];
        target.sourceWidth = sourceWidth[entry];
        target.sourceHeight = sourceHeight[entry];
        target.x = positionX[entry];
        target.y = positionY[entry];
        target.scaleX = scaleX[entry];
        target.scaleY = scaleY[entry];
        target.rotation = rotations[entry];
        target.pivotX = pivotX[entry];
        target.pivotY = pivotY[entry];
        target.tint = tints[entry];
        target.alpha = alphas[entry];
        target.layer = layers[entry];
        target.blend = BlendMode.of(blends[entry]);
        target.normalMap = normalMaps[entry];
        target.raster = rasters[entry];
        target.viewport.read(viewports, entryViewports[entry], guard);
        lines.read(entry, target);
        meshes.read(entry, target);
        materials.read(entry, target);
    }
}
