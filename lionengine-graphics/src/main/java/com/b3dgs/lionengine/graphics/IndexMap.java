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
 * One acquisition of an index map baked by an {@link ImageCache}: the slots of an image for the source colors of a
 * {@link RasterPalette}, as a resource of the texture store that an entry of a command buffer names with a line
 * palette to be drawn with a palette per line (ADR-0245, ADR-0249, REQ-RASTER-004).
 *
 * <p>
 * {@link ImageCache#bakeIndexMap(Image, RasterPalette)} computes the slots once per image and palette and shares them:
 * every handle of one index map names the same resource, {@link #getHandle()}, given to
 * {@link CommandBuffer#raster(int, int)} by the drawers of the engine ({@link Sprite#setRaster(IndexMap,
 * LinePalette)}). The slot of a pixel is {@code 0} when its color is not a source color of the palette, and it then
 * keeps its color; otherwise it is the rank of its source color, from {@code 1}. The index map lies at the place of
 * its image in its texture ({@link #getTextureX()}, {@link #getTextureY()}) and has its size. A development reload of
 * the image leaves it unchanged.
 * </p>
 *
 * <p>
 * The code that baked a handle releases it; the index map leaves the cache, and its resource is released, when its
 * last handle is released. Releasing is idempotent. It holds one byte per pixel, counted in the memory of the cache.
 * Threads: runtime thread only (ADR-0018); {@link #release()} throws an {@link IllegalStateException} on another
 * thread than the owner of the cache.
 * </p>
 *
 * @since 11.0.0
 */
public final class IndexMap
{
    /** Error message of a released handle. */
    private static final String ERROR_RELEASED = "Index map released: ";

    /** The shared index map. */
    private final IndexMapEntry entry;
    /** {@code true} once released. */
    private boolean released;

    /**
     * Creates a handle, for {@link IndexMapEntry} only.
     *
     * @param entry The shared index map, whose reference count includes this handle.
     */
    IndexMap(IndexMapEntry entry)
    {
        super();

        this.entry = entry;
    }

    /**
     * Returns the handle of the index map in the texture store, for {@link CommandBuffer#raster(int, int)}.
     *
     * @return The handle.
     * @throws IllegalStateException If the handle is released.
     */
    public int getHandle()
    {
        checkAlive();
        return entry.getHandle();
    }

    /**
     * Returns the number of colors of the palette the slots were computed for.
     *
     * @return The number of source colors: a line palette drawn with this index map has as many colors per line.
     * @throws IllegalStateException If the handle is released.
     */
    public int getColorCount()
    {
        checkAlive();
        return entry.getColorCount();
    }

    /**
     * Returns the width of the index map.
     *
     * @return The width of its image in pixels.
     * @throws IllegalStateException If the handle is released.
     */
    public int getWidth()
    {
        checkAlive();
        return entry.getWidth();
    }

    /**
     * Returns the height of the index map.
     *
     * @return The height of its image in pixels.
     * @throws IllegalStateException If the handle is released.
     */
    public int getHeight()
    {
        checkAlive();
        return entry.getHeight();
    }

    /**
     * Returns the left edge of the index map in the texture of its image.
     *
     * @return The left edge in texture pixels, {@code 0} for an image with its own texture.
     * @throws IllegalStateException If the handle is released.
     */
    public int getTextureX()
    {
        checkAlive();
        return entry.getTextureX();
    }

    /**
     * Returns the top edge of the index map in the texture of its image.
     *
     * @return The top edge in texture pixels, {@code 0} for an image with its own texture.
     * @throws IllegalStateException If the handle is released.
     */
    public int getTextureY()
    {
        checkAlive();
        return entry.getTextureY();
    }

    /**
     * Returns the slot of a pixel of the image.
     *
     * @param x The column of the pixel, in {@code [0, getWidth())}.
     * @param y The row of the pixel, in {@code [0, getHeight())}.
     * @return The slot: {@code 0} for a pixel that keeps its color, otherwise the rank of its source color in the
     *         palette, from {@code 1}.
     * @throws IndexOutOfBoundsException If the pixel is outside the image.
     * @throws IllegalStateException If the handle is released.
     */
    public int getSlot(int x, int y)
    {
        checkAlive();
        return entry.getSlot(x, y);
    }

    /**
     * Tells whether the handle is released.
     *
     * @return {@code true} once {@link #release()} was called.
     */
    public boolean isReleased()
    {
        return released;
    }

    /**
     * Releases this acquisition. Idempotent: a second call has no effect. The last release of an index map removes
     * it from the cache and releases its resource of the texture store.
     *
     * @throws IllegalStateException If called on another thread than the owner of the cache; the handle stays
     *             acquired then.
     */
    public void release()
    {
        if (!released)
        {
            entry.release();
            released = true;
        }
    }

    /**
     * Checks that the handle is not released.
     *
     * @throws IllegalStateException If the handle is released.
     */
    private void checkAlive()
    {
        if (released)
        {
            throw new IllegalStateException(ERROR_RELEASED + entry.getKey());
        }
    }
}
