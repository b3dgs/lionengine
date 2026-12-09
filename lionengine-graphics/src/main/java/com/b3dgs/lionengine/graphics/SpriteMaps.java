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
package com.b3dgs.lionengine.graphics;

import com.b3dgs.lionengine.render.CommandBuffer;

/**
 * Second textures of the entries of a {@link Sprite}: its normal map (ADR-0226) and its raster, an index map with a
 * line palette (ADR-0249). A sprite creates it at the first one it is given and keeps it, so that a sprite that takes
 * none holds one reference and no more.
 *
 * <p>
 * Owns nothing: the normal map, the index map and the line palette stay owned by the code that acquired, baked and
 * created them. Not thread-safe: runtime thread only, with its sprite.
 * </p>
 */
final class SpriteMaps
{
    /** The normal map, {@code null} for none. */
    private Image normalMap;
    /** The index map of the raster, {@code null} for none. */
    private IndexMap indexMap;
    /** The line palette of the raster, {@code null} for none. */
    private LinePalette linePalette;

    /**
     * Creates the second textures of a sprite: none.
     */
    SpriteMaps()
    {
        super();
    }

    /**
     * Returns the normal map.
     *
     * @return The image of the normals, {@code null} for none.
     */
    Image getNormalMap()
    {
        return normalMap;
    }

    /**
     * Sets the normal map.
     *
     * @param normalMap The image of the normals, checked by the sprite, {@code null} for none.
     */
    void setNormalMap(Image normalMap)
    {
        this.normalMap = normalMap;
    }

    /**
     * Returns the index map of the raster.
     *
     * @return The index map, {@code null} for none.
     */
    IndexMap getIndexMap()
    {
        return indexMap;
    }

    /**
     * Returns the line palette of the raster.
     *
     * @return The line palette, {@code null} for none.
     */
    LinePalette getLinePalette()
    {
        return linePalette;
    }

    /**
     * Sets the raster.
     *
     * @param indexMap The index map, checked by the sprite, {@code null} for none.
     * @param linePalette The line palette, checked by the sprite, {@code null} for none.
     */
    void setRaster(IndexMap indexMap, LinePalette linePalette)
    {
        this.indexMap = indexMap;
        this.linePalette = linePalette;
    }

    /**
     * Returns the normal map of an entry.
     *
     * @return The texture of the normal map, {@link CommandBuffer#NO_NORMAL_MAP} for none.
     * @throws IllegalStateException If the normal map is released.
     */
    int normal()
    {
        return normalMap == null ? CommandBuffer.NO_NORMAL_MAP : normalMap.getTexture();
    }

    /**
     * Returns the index map of an entry.
     *
     * @return The handle of the index map, {@link CommandBuffer#NO_RASTER} for none.
     * @throws IllegalStateException If the index map is released.
     */
    int slots()
    {
        return indexMap == null ? CommandBuffer.NO_RASTER : indexMap.getHandle();
    }

    /**
     * Returns the line palette of an entry.
     *
     * @return The handle of the line palette, {@link CommandBuffer#NO_RASTER} for none.
     * @throws IllegalStateException If the line palette is closed.
     */
    int colors()
    {
        return linePalette == null ? CommandBuffer.NO_RASTER : linePalette.getHandle();
    }
}
