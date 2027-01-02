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
package com.b3dgs.lionengine.render.awt;

import java.awt.image.BufferedImage;
import java.awt.image.ColorModel;
import java.awt.image.DataBufferInt;
import java.awt.image.Raster;
import java.awt.image.WritableRaster;
import java.util.Arrays;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.render.RasterResources;
import com.b3dgs.lionengine.render.TextureSampling;
import com.b3dgs.lionengine.render.TextureStore;

/**
 * Textures of the AWT renderer (ADR-0026, ADR-0047, ADR-0245, REQ-SPRITE-010, REQ-RASTER-001).
 *
 * <p>
 * Each texture keeps the shared pixel array until it is released; its image is created at its first use or at
 * {@link #prepare(int)}, on the runtime thread, which is the render thread. The image wraps the shared array without
 * copying it, so a texture is held once in memory (ADR-0047, decision 2). Handles are
 * never given twice, so a released handle never draws another texture; their slots are, so that the tables do not grow
 * with the number of textures created ({@link AwtHandles}, ADR-0641). Runtime thread only.
 * </p>
 *
 * <p>
 * The index maps and the line palettes of the rasters (ADR-0245) share the handles of the textures: an index map
 * keeps its shared slots, its rectangle and its number of colors; a line palette keeps the array of its owner, read at
 * each frame that draws with it, so that an update costs nothing here. Neither is a texture: an entry cannot draw one.
 * </p>
 */
final class AwtTextures implements TextureStore
{
    /** State of a texture made to be drawn into, before the first drawing. */
    private static final byte EMPTY = 1;
    /** State of a texture drawn into. */
    private static final byte DRAWN = 2;
    /** Name of the sampling in the messages. */
    private static final String SAMPLING = "Sampling";
    /** Initial number of texture slots. */
    private static final int INITIAL_SLOTS = 16;
    /** Masks of the alpha, red, green and blue channels of a packed {@code 0xAARRGGBB} pixel. */
    private static final int[] MASKS =
    {
        0x00FF0000, 0x0000FF00, 0x000000FF, 0xFF000000
    };

    /** Pixels by slot, {@code null} for a free slot. */
    private int[][] pixels = new int[INITIAL_SLOTS][];
    /** Widths by slot. */
    private int[] widths = new int[INITIAL_SLOTS];
    /** Heights by slot. */
    private int[] heights = new int[INITIAL_SLOTS];
    /** Images by slot, {@code null} until uploaded. */
    private BufferedImage[] images = new BufferedImage[INITIAL_SLOTS];
    /** Slots of the index maps by slot, {@code null} for another resource. */
    private byte[][] slots = new byte[INITIAL_SLOTS][];
    /** Left edges of the rectangles of the index maps by slot, in texture pixels. */
    private int[] originsX = new int[INITIAL_SLOTS];
    /** Top edges of the rectangles of the index maps by slot, in texture pixels. */
    private int[] originsY = new int[INITIAL_SLOTS];
    /** Numbers of colors of the index maps and of the line palettes by slot, {@code 0} for a texture. */
    private int[] colors = new int[INITIAL_SLOTS];
    /** State of the textures made to be drawn into, by slot. */
    private byte[] targets = new byte[INITIAL_SLOTS];
    /** Reading of the smooth textures by slot, {@code null} for another resource. */
    private AwtSmooth[] smooths = new AwtSmooth[INITIAL_SLOTS];
    /** Handles and their slots, the index of every table. */
    private final AwtHandles handles = new AwtHandles();

    /**
     * Creates an empty store.
     */
    AwtTextures()
    {
        super();
    }

    /**
     * Returns the image of a texture, created from its pixels at the first call.
     *
     * @param texture The texture handle.
     * @return The image, {@code null} if the texture is not alive.
     */
    BufferedImage getImage(int texture)
    {
        if (!isAlive(texture))
        {
            return null;
        }
        final int slot = handles.find(texture);
        if (images[slot] == null)
        {
            final int width = widths[slot];
            final int height = heights[slot];
            final DataBufferInt buffer = new DataBufferInt(pixels[slot], width * height);
            final WritableRaster raster = Raster.createPackedRaster(buffer, width, height, width, MASKS, null);
            images[slot] = new BufferedImage(ColorModel.getRGBdefault(), raster, false, null);
        }
        return images[slot];
    }

    /**
     * Returns the pixels of a texture alive.
     *
     * @param texture The texture handle, alive.
     * @return The pixels, {@code 0xAARRGGBB} straight alpha, row-major, shared read-only.
     */
    int[] getPixels(int texture)
    {
        return pixels[handles.find(texture)];
    }

    /**
     * Returns the width of a texture alive.
     *
     * @param texture The texture handle, alive.
     * @return The width in pixels.
     */
    int getWidth(int texture)
    {
        return widths[handles.find(texture)];
    }

    /**
     * Returns the height of a texture alive.
     *
     * @param texture The texture handle, alive.
     * @return The height in pixels.
     */
    int getHeight(int texture)
    {
        return heights[handles.find(texture)];
    }

    /**
     * Tells whether a texture is created and not released.
     *
     * @param texture The texture handle.
     * @return {@code true} if the handle is a living texture, not an index map nor a line palette.
     */
    boolean isAlive(int texture)
    {
        final int slot = handles.find(texture);
        return pixels[slot] != null && colors[slot] == 0;
    }

    /**
     * Tells whether a handle is a living index map.
     *
     * @param handle The handle.
     * @return {@code true} if it is.
     */
    boolean isIndexMap(int handle)
    {
        return slots[handles.find(handle)] != null;
    }

    /**
     * Tells whether a handle is a living line palette.
     *
     * @param handle The handle.
     * @return {@code true} if it is.
     */
    boolean isLinePalette(int handle)
    {
        final int slot = handles.find(handle);
        return pixels[slot] != null && colors[slot] != 0;
    }

    /**
     * Tells whether a raster applies: a living index map and a living line palette of the same number of colors.
     *
     * @param indexMap The index-map handle of an entry.
     * @param linePalette The line-palette handle of an entry.
     * @return {@code true} if the entry is drawn with its raster.
     */
    boolean isRaster(int indexMap, int linePalette)
    {
        return isIndexMap(indexMap) && isLinePalette(linePalette) && getColors(indexMap) == getColors(linePalette);
    }

    /**
     * Returns the slots of a living index map.
     *
     * @param indexMap The index-map handle, alive.
     * @return The slots, row-major over its rectangle ({@link #getWidth(int)} by {@link #getHeight(int)}), shared
     *         read-only.
     */
    byte[] getSlots(int indexMap)
    {
        return slots[handles.find(indexMap)];
    }

    /**
     * Returns the left edge of the rectangle of a living index map.
     *
     * @param indexMap The index-map handle, alive.
     * @return The left edge in texture pixels.
     */
    int getOriginX(int indexMap)
    {
        return originsX[handles.find(indexMap)];
    }

    /**
     * Returns the top edge of the rectangle of a living index map.
     *
     * @param indexMap The index-map handle, alive.
     * @return The top edge in texture pixels.
     */
    int getOriginY(int indexMap)
    {
        return originsY[handles.find(indexMap)];
    }

    /**
     * Returns the number of colors of a living index map or line palette.
     *
     * @param handle The handle, alive.
     * @return The number of colors, {@code 0} for a texture.
     */
    int getColors(int handle)
    {
        return colors[handles.find(handle)];
    }

    /**
     * Takes the next handle, growing the tables when full.
     *
     * @return The handle.
     */
    private int next()
    {
        final int handle = handles.take();
        final int capacity = handles.getCapacity();
        if (capacity > pixels.length)
        {
            pixels = Arrays.copyOf(pixels, capacity);
            widths = Arrays.copyOf(widths, capacity);
            heights = Arrays.copyOf(heights, capacity);
            images = Arrays.copyOf(images, capacity);
            slots = Arrays.copyOf(slots, capacity);
            originsX = Arrays.copyOf(originsX, capacity);
            originsY = Arrays.copyOf(originsY, capacity);
            colors = Arrays.copyOf(colors, capacity);
            targets = Arrays.copyOf(targets, capacity);
            smooths = Arrays.copyOf(smooths, capacity);
        }
        return handle;
    }

    @Override
    public int create(int width, int height, int[] argb)
    {
        if (width <= 0 || height <= 0 || argb == null || argb.length < (long) width * height)
        {
            throw new IllegalArgumentException("Invalid texture: " + width + 'x' + height);
        }
        final int texture = next();
        final int slot = handles.find(texture);
        pixels[slot] = argb;
        widths[slot] = width;
        heights[slot] = height;
        return texture;
    }

    @Override
    public int createTarget(int width, int height)
    {
        Checks.positive(width, height, "Texture");
        final int texture = create(width, height, new int[width * height]);
        targets[handles.find(texture)] = EMPTY;
        return texture;
    }

    /**
     * Tells whether a handle is the one of a living texture made to be drawn into (ADR-0583).
     *
     * @param texture The handle.
     * @return {@code true} if commands can be drawn into it.
     */
    boolean isTarget(int texture)
    {
        return isAlive(texture) && targets[handles.find(texture)] != 0;
    }

    /**
     * Tells a texture that commands were drawn into it.
     *
     * @param texture The handle.
     */
    void setDrawn(int texture)
    {
        final int slot = handles.find(texture);
        targets[slot] = DRAWN;
        if (smooths[slot] != null)
        {
            smooths[slot].forget();
        }
    }

    /**
     * Tells whether a texture holds pixels drawn into it.
     *
     * @param texture The handle.
     * @return {@code true} if commands were drawn into it.
     */
    boolean isDrawn(int texture)
    {
        return isAlive(texture) && targets[handles.find(texture)] == DRAWN;
    }

    @Override
    public int create(int width, int height, int[] argb, TextureSampling sampling)
    {
        Checks.notNull(sampling, SAMPLING);
        return setSampling(create(width, height, argb), sampling);
    }

    @Override
    public int createTarget(int width, int height, TextureSampling sampling)
    {
        Checks.notNull(sampling, SAMPLING);
        return setSampling(createTarget(width, height), sampling);
    }

    /**
     * Gives its sampling to a texture just created.
     *
     * @param texture The handle.
     * @param sampling The sampling.
     * @return The handle.
     */
    private int setSampling(int texture, TextureSampling sampling)
    {
        if (sampling == TextureSampling.SMOOTH)
        {
            final int slot = handles.find(texture);
            smooths[slot] = new AwtSmooth(pixels[slot], widths[slot], heights[slot]);
        }
        return texture;
    }

    /**
     * Returns the reading of a smooth texture (ADR-0643).
     *
     * @param texture The handle.
     * @return The reading, {@code null} for a sharp texture or another resource.
     */
    AwtSmooth getSmooth(int texture)
    {
        return smooths[handles.find(texture)];
    }

    @Override
    public int createIndexMap(int x, int y, int width, int height, int colorCount, byte[] mapSlots)
    {
        RasterResources.checkIndexMap(x, y, width, height, colorCount, mapSlots);
        final int indexMap = next();
        final int slot = handles.find(indexMap);
        slots[slot] = mapSlots;
        originsX[slot] = x;
        originsY[slot] = y;
        widths[slot] = width;
        heights[slot] = height;
        colors[slot] = colorCount;
        return indexMap;
    }

    /**
     * {@inheritDoc}
     *
     * <p>
     * A CPU backend: the array is read at each frame that draws with the palette, never copied.
     * </p>
     */
    @Override
    public int createLinePalette(int colorCount, int lines, int[] rgb)
    {
        RasterResources.checkLinePalette(colorCount, lines, rgb);
        final int linePalette = next();
        final int slot = handles.find(linePalette);
        pixels[slot] = rgb;
        widths[slot] = colorCount;
        heights[slot] = lines;
        colors[slot] = colorCount;
        return linePalette;
    }

    /**
     * {@inheritDoc}
     *
     * <p>
     * A CPU backend: nothing to do, the array being read at each frame.
     * </p>
     */
    @Override
    public void update(int linePalette)
    {
        if (!isLinePalette(linePalette))
        {
            throw new IllegalArgumentException("Line palette not alive: " + linePalette);
        }
    }

    @Override
    public void prepare(int texture)
    {
        final boolean raster = isIndexMap(texture) || isLinePalette(texture);
        if (!raster && getImage(texture) == null)
        {
            throw new IllegalArgumentException("Texture not alive: " + texture);
        }
    }

    @Override
    public void release(int texture)
    {
        final int slot = handles.find(texture);
        if (slot > 0)
        {
            pixels[slot] = null;
            images[slot] = null;
            slots[slot] = null;
            colors[slot] = 0;
            targets[slot] = 0;
            smooths[slot] = null;
            handles.release(texture);
        }
    }
}
