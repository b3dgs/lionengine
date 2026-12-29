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
package com.b3dgs.lionengine.render.opengl;

import java.nio.Buffer;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.IntBuffer;
import java.util.Arrays;

/**
 * Index maps and line palettes of the OpenGL renderer: the raster resources of {@link GlTextures}, in the handle space
 * of its textures (ADR-0245, ADR-0248, ADR-0479, REQ-RASTER-001, REQ-RASTER-005).
 *
 * <p>
 * An index map is an 8-bit {@code LUMINANCE} texture of its rectangle, clamped to its edge, with a border of one texel
 * of slot {@code 0} on each side where the texture of an entry may have texels beyond the rectangle: a texel outside
 * the rectangle thus reads the slot {@code 0}. No border is made at the left or at the top of a rectangle that starts
 * at {@code 0}, nor at the right or at the bottom of one that reaches the largest texture of the device, which no
 * drawable texture passes; the part of a rectangle beyond that size is left out. The byte of a slot is the horizontal
 * coordinate of its column in the texture of a line palette, so that the fragment stage selects the column without
 * arithmetic. A line palette is an {@code RGBA} texture whose sides are powers of two: its column {@code 0} is
 * transparent, the texel left as drawn, its columns {@code 1} to the number of colors hold the opaque colors of the
 * slots, and its rows after the last line repeat the last line, the line a frame line beyond the palette takes.
 * </p>
 *
 * <p>
 * The slots of an index map are shared read-only and the colors of a line palette stay the array of the caller: both
 * are kept to make the textures at the first frame that draws with them or when they are prepared, and again in a
 * new context (ADR-0047, ADR-0114). A line palette is uploaded once after its creation and after each
 * {@link com.b3dgs.lionengine.render.TextureStore#update(int)}, at the next frame that draws with it or when it is
 * prepared, and never otherwise. Nothing is allocated after the upload buffer reached the size of the largest
 * resource. Runtime thread only.
 * </p>
 */
final class GlRasters
{
    /** Initial number of handles. */
    private static final int INITIAL = 16;
    /** Bytes of a texel of a line palette. */
    private static final int PIXEL_BYTES = 4;
    /** Largest value of a byte. */
    private static final int BYTE_MAX = 255;
    /** Number of values of a byte, and the largest width of the texture of a line palette. */
    private static final int BYTE_VALUES = 256;
    /** Alpha of an opaque color. */
    private static final int OPAQUE = 0xFF000000;
    /** Half a unit, to round and to reach the center of a column. */
    private static final double HALF = 0.5;
    /** Row alignment of the default unpacking of OpenGL. */
    private static final int DEFAULT_ALIGNMENT = 4;
    /** Between the largest texture side and the size asked for, in a message. */
    private static final String ASKED = ": ";

    /**
     * Returns the side of the texture of a table: the smallest power of two that holds its values.
     *
     * @param values The number of values along the side (positive).
     * @return The side in texels.
     */
    static int side(int values)
    {
        int side = 1;
        while (side < values)
        {
            side *= 2;
        }
        return side;
    }

    /**
     * Returns the byte of a slot in the texture of an index map: the horizontal coordinate of the center of the
     * column of the slot in a line palette, over 255.
     *
     * @param slot The slot, {@code 0} to the number of colors.
     * @param paletteWidth The width of the texture of the line palette in texels.
     * @return The byte, in {@code [0, 255]}.
     */
    static int slotByte(int slot, int paletteWidth)
    {
        return (int) ((slot + HALF) * BYTE_MAX / paletteWidth + HALF);
    }

    /** Scratch for a texture name. */
    private final int[] names = new int[1];
    /** Slots of the index maps by handle, {@code null} for another handle. */
    private byte[][] slots = new byte[INITIAL][];
    /** Colors of the line palettes by handle, {@code null} for another handle. */
    private int[][] palettes = new int[INITIAL][];
    /** Left edges of the rectangles of the index maps by handle. */
    private int[] originsX = new int[INITIAL];
    /** Top edges of the rectangles of the index maps by handle. */
    private int[] originsY = new int[INITIAL];
    /** Widths of the rectangles of the index maps by handle. */
    private int[] widths = new int[INITIAL];
    /** Heights of the rectangles of the index maps, and numbers of lines of the line palettes, by handle. */
    private int[] heights = new int[INITIAL];
    /** Numbers of colors by handle. */
    private int[] colors = new int[INITIAL];
    /** Texture names by handle, valid in the generation of the same handle. */
    private int[] textures = new int[INITIAL];
    /** Context generations of the textures by handle, {@code 0} before the first upload. */
    private int[] generations = new int[INITIAL];
    /** Line palettes whose colors changed since their upload, by handle. */
    private boolean[] changed = new boolean[INITIAL];
    /** Bytes of the slots, by slot, of the index map being uploaded. */
    private final byte[] slotBytes = new byte[BYTE_VALUES];
    /** Texels of a row of the line palette being uploaded, as little-endian {@code RGBA} words. */
    private final int[] texels = new int[BYTE_VALUES];
    /** Bytes of a row of the index map being uploaded, grown to the widest one. */
    private byte[] row = new byte[INITIAL];
    /** Upload buffer, grown to the largest resource. */
    private ByteBuffer upload;
    /** Upload buffer as little-endian words. */
    private IntBuffer uploadWords;
    /** Largest texture side of the context of {@link #maxGeneration}. */
    private int maxSize;
    /** Context generation of {@link #maxSize}. */
    private int maxGeneration;
    /** Index map bound on the unit {@code 1} since the last {@link #forget()}, {@code 0} for none known. */
    private int boundMap;
    /** Line palette bound on the unit {@code 2} since the last {@link #forget()}, {@code 0} for none known. */
    private int boundPalette;

    /**
     * Creates the raster resources.
     */
    GlRasters()
    {
        super();
    }

    /**
     * Keeps an index map under a handle.
     *
     * @param handle The handle, taken from the textures.
     * @param x The left edge of its rectangle in texture pixels.
     * @param y The top edge of its rectangle in texture pixels.
     * @param width The width of its rectangle.
     * @param height The height of its rectangle.
     * @param colorCount The number of colors.
     * @param mapSlots The slots, checked, shared read-only.
     */
    void addIndexMap(int handle, int x, int y, int width, int height, int colorCount, byte[] mapSlots)
    {
        ensure(handle);
        slots[handle] = mapSlots;
        originsX[handle] = x;
        originsY[handle] = y;
        widths[handle] = width;
        heights[handle] = height;
        colors[handle] = colorCount;
    }

    /**
     * Keeps a line palette under a handle.
     *
     * @param handle The handle, taken from the textures.
     * @param colorCount The number of colors per line.
     * @param lines The number of lines.
     * @param rgb The colors, checked, the array of the caller.
     */
    void addLinePalette(int handle, int colorCount, int lines, int[] rgb)
    {
        ensure(handle);
        palettes[handle] = rgb;
        heights[handle] = lines;
        colors[handle] = colorCount;
        changed[handle] = true;
    }

    /**
     * Grows the arrays to hold a handle.
     *
     * @param handle The handle.
     */
    private void ensure(int handle)
    {
        if (handle >= slots.length)
        {
            final int capacity = Math.max(slots.length * 2, handle + 1);
            slots = Arrays.copyOf(slots, capacity);
            palettes = Arrays.copyOf(palettes, capacity);
            originsX = Arrays.copyOf(originsX, capacity);
            originsY = Arrays.copyOf(originsY, capacity);
            widths = Arrays.copyOf(widths, capacity);
            heights = Arrays.copyOf(heights, capacity);
            colors = Arrays.copyOf(colors, capacity);
            textures = Arrays.copyOf(textures, capacity);
            generations = Arrays.copyOf(generations, capacity);
            changed = Arrays.copyOf(changed, capacity);
        }
    }

    /**
     * Tells whether a handle is a living index map.
     *
     * @param handle The handle.
     * @return {@code true} if it is.
     */
    boolean isIndexMap(int handle)
    {
        return handle > 0 && handle < slots.length && slots[handle] != null;
    }

    /**
     * Tells whether a handle is a living line palette.
     *
     * @param handle The handle.
     * @return {@code true} if it is.
     */
    boolean isLinePalette(int handle)
    {
        return handle > 0 && handle < palettes.length && palettes[handle] != null;
    }

    /**
     * Tells whether a raster applies: a living index map and a living line palette of the same number of colors.
     *
     * @param indexMap The index-map handle of an entry.
     * @param linePalette The line-palette handle of an entry.
     * @return {@code true} if the entry is drawn with its raster.
     */
    boolean applies(int indexMap, int linePalette)
    {
        return isIndexMap(indexMap) && isLinePalette(linePalette) && colors[indexMap] == colors[linePalette];
    }

    /**
     * Tells whether a raster applies and its textures fit the device, so that {@link #bind(Gl, int, int, int)} binds
     * them.
     *
     * @param gl The OpenGL functions.
     * @param indexMap The index-map handle of an entry.
     * @param linePalette The line-palette handle of an entry.
     * @param generation The context generation (positive).
     * @return {@code true} if the entry is drawn with its raster in this context.
     */
    boolean isUsable(Gl gl, int indexMap, int linePalette, int generation)
    {
        boolean usable = applies(indexMap, linePalette);
        if (usable)
        {
            limit(gl, generation);
            usable = fits(indexMap) && fits(colors[linePalette], heights[linePalette]);
        }
        return usable;
    }

    /**
     * Marks a line palette as changed: it is uploaded at the next frame that draws with it.
     *
     * @param linePalette The line-palette handle.
     * @throws IllegalArgumentException If the handle is not a living line palette.
     */
    void update(int linePalette)
    {
        if (!isLinePalette(linePalette))
        {
            throw new IllegalArgumentException("Line palette not alive: " + linePalette);
        }
        changed[linePalette] = true;
    }

    /**
     * Releases an index map or a line palette and its texture; another handle is left alone.
     *
     * @param context The context.
     * @param handle The handle.
     */
    void release(GlContext context, int handle)
    {
        if (isIndexMap(handle) || isLinePalette(handle))
        {
            final int generation = context.getGeneration();
            if (generation > 0 && generations[handle] == generation)
            {
                names[0] = textures[handle];
                context.getGl().glDeleteTextures(1, names, 0);
            }
            slots[handle] = null;
            palettes[handle] = null;
            colors[handle] = 0;
            textures[handle] = 0;
            generations[handle] = 0;
            changed[handle] = false;
            forget();
        }
    }

    /**
     * Forgets which textures are bound on the units of a raster: at the start of a frame, and after another pass
     * used those units.
     */
    void forget()
    {
        boundMap = 0;
        boundPalette = 0;
    }

    /**
     * Makes the texture of an index map or of a line palette now, in the current context, instead of at the first
     * frame that draws with it. The texture stays bound on the active unit.
     *
     * @param gl The OpenGL functions.
     * @param handle The handle, a living index map or line palette.
     * @param generation The context generation (positive).
     * @throws IllegalArgumentException If the resource cannot be applied on the device, the case where {@link
     *             #bind(Gl, int, int, int)} answers {@code false} (ADR-0479); nothing is uploaded then.
     */
    void prepare(Gl gl, int handle, int generation)
    {
        limit(gl, generation);
        forget();
        if (isIndexMap(handle))
        {
            prepareIndexMap(gl, handle, generation);
        }
        else
        {
            prepareLinePalette(gl, handle, generation);
        }
    }

    /**
     * Makes the texture of an index map in the current context, unless it is made.
     *
     * @param gl The OpenGL functions.
     * @param indexMap The index-map handle, alive.
     * @param generation The context generation (positive).
     * @throws IllegalArgumentException If its rectangle starts beyond the largest texture side.
     */
    private void prepareIndexMap(Gl gl, int indexMap, int generation)
    {
        if (!fits(indexMap))
        {
            throw new IllegalArgumentException("Index map beyond the maximum texture size of the context, "
                                               + maxSize
                                               + ASKED
                                               + widths[indexMap]
                                               + 'x'
                                               + heights[indexMap]
                                               + " at "
                                               + originsX[indexMap]
                                               + ','
                                               + originsY[indexMap]);
        }
        if (generations[indexMap] != generation)
        {
            uploadIndexMap(gl, indexMap, side(colors[indexMap] + 1), generation);
        }
    }

    /**
     * Makes the texture of a line palette in the current context, or uploads it again when it changed.
     *
     * @param gl The OpenGL functions.
     * @param linePalette The line-palette handle, alive.
     * @param generation The context generation (positive).
     * @throws IllegalArgumentException If a side of its texture passes the largest texture side.
     */
    private void prepareLinePalette(Gl gl, int linePalette, int generation)
    {
        final int count = colors[linePalette];
        final int lines = heights[linePalette];
        if (!fits(count, lines))
        {
            throw new IllegalArgumentException("Line palette larger than the maximum texture size of the context, "
                                               + maxSize
                                               + ASKED
                                               + count
                                               + " colors, "
                                               + lines
                                               + " lines");
        }
        bindLinePalette(gl, linePalette, side(count + 1), generation);
    }

    /**
     * Reads the largest texture side of a context, once per context.
     *
     * @param gl The OpenGL functions.
     * @param generation The context generation.
     */
    private void limit(Gl gl, int generation)
    {
        if (maxGeneration != generation)
        {
            gl.glGetIntegerv(GlValues.MAX_TEXTURE_SIZE, names, 0);
            maxSize = names[0];
            maxGeneration = generation;
        }
    }

    /**
     * Tells whether an index map covers texels a texture of the device can have: its rectangle starts below the
     * largest texture side.
     *
     * @param indexMap The index-map handle, alive.
     * @return {@code true} if it can be applied.
     */
    private boolean fits(int indexMap)
    {
        return originsX[indexMap] < maxSize && originsY[indexMap] < maxSize;
    }

    /**
     * Tells whether the texture of a line palette fits the device.
     *
     * @param colorCount The number of colors of the palette.
     * @param lines The number of lines of the palette.
     * @return {@code true} if neither side passes the largest texture side.
     */
    private boolean fits(int colorCount, int lines)
    {
        return Math.max(side(colorCount + 1), side(lines)) <= maxSize;
    }

    /**
     * Returns the border of an index map before its rectangle on an axis: none when the rectangle starts at
     * {@code 0}, as no texel comes before it.
     *
     * @param origin The first texel of the rectangle on the axis.
     * @return {@code 1} or {@code 0}.
     */
    private static int before(int origin)
    {
        return origin > 0 ? 1 : 0;
    }

    /**
     * Returns the texels of an index map kept on an axis: its rectangle up to the largest texture of the device,
     * which no drawable texture passes.
     *
     * @param origin The first texel of the rectangle on the axis, below the largest texture side.
     * @param size The size of the rectangle on the axis.
     * @return The number of texels, positive.
     */
    private int kept(int origin, int size)
    {
        return Math.min(size, maxSize - origin);
    }

    /**
     * Returns the size of the texture of an index map on an axis: its border before the rectangle, the texels kept,
     * and a border after them unless the rectangle reaches the largest texture of the device.
     *
     * @param origin The first texel of the rectangle on the axis, below the largest texture side.
     * @param size The size of the rectangle on the axis.
     * @return The size of the texture, at most the largest texture side.
     */
    private int span(int origin, int size)
    {
        final int after = (long) origin + size < maxSize ? 1 : 0;
        return before(origin) + kept(origin, size) + after;
    }

    /**
     * Returns the width of the texture of an index map.
     *
     * @param indexMap The index-map handle, alive and bound in the current context.
     * @return The width in texels, its borders included.
     */
    int getMapWidth(int indexMap)
    {
        return span(originsX[indexMap], widths[indexMap]);
    }

    /**
     * Returns the height of the texture of an index map.
     *
     * @param indexMap The index-map handle, alive and bound in the current context.
     * @return The height in texels, its borders included.
     */
    int getMapHeight(int indexMap)
    {
        return span(originsY[indexMap], heights[indexMap]);
    }

    /**
     * Returns the column of the texture of an index map that holds the first column of the texture of an entry.
     *
     * @param indexMap The index-map handle, alive.
     * @return The border, minus the left edge of the rectangle: {@code 0} or less.
     */
    int getMapShiftX(int indexMap)
    {
        return before(originsX[indexMap]) - originsX[indexMap];
    }

    /**
     * Returns the row of the texture of an index map that holds the first row of the texture of an entry.
     *
     * @param indexMap The index-map handle, alive.
     * @return The border, minus the top edge of the rectangle: {@code 0} or less.
     */
    int getMapShiftY(int indexMap)
    {
        return before(originsY[indexMap]) - originsY[indexMap];
    }

    /**
     * Returns the height of the texture of a line palette.
     *
     * @param linePalette The line-palette handle, alive.
     * @return The height in texels, a power of two.
     */
    int getPaletteHeight(int linePalette)
    {
        return side(heights[linePalette]);
    }

    /**
     * Binds the textures of a raster that applies, the index map on the unit {@code 1} and the line palette on the
     * unit {@code 2}, making or uploading them when needed, and leaves the unit {@code 0} active. It makes no call
     * when both are the ones bound since the last {@link #forget()} and the line palette did not change.
     *
     * @param gl The OpenGL functions.
     * @param indexMap The index-map handle, alive.
     * @param linePalette The line-palette handle, alive, of the same number of colors.
     * @param generation The context generation.
     * @return {@code true} if the textures are bound, {@code false} if the entry is drawn without raster: the
     *         rectangle of the index map starts beyond the largest texture of the device, where no drawable texture
     *         has a texel, or the line palette has more lines or colors than that size.
     */
    boolean bind(Gl gl, int indexMap, int linePalette, int generation)
    {
        limit(gl, generation);
        final boolean fits = fits(indexMap) && fits(colors[linePalette], heights[linePalette]);
        final boolean bound = indexMap == boundMap && linePalette == boundPalette && !changed[linePalette];
        if (fits && !bound)
        {
            final int side = side(colors[linePalette] + 1);
            gl.glActiveTexture(GlValues.TEXTURE1);
            if (generations[indexMap] == generation)
            {
                gl.glBindTexture(GlValues.TEXTURE_2D, textures[indexMap]);
            }
            else
            {
                uploadIndexMap(gl, indexMap, side, generation);
            }
            gl.glActiveTexture(GlValues.TEXTURE2);
            bindLinePalette(gl, linePalette, side, generation);
            gl.glActiveTexture(GlValues.TEXTURE0);
            boundMap = indexMap;
            boundPalette = linePalette;
        }
        return fits;
    }

    /**
     * Binds the texture of a line palette on the active unit, uploading it when it changed or in a new context.
     *
     * @param gl The OpenGL functions.
     * @param linePalette The line-palette handle, alive.
     * @param side The width of its texture.
     * @param generation The context generation.
     */
    private void bindLinePalette(Gl gl, int linePalette, int side, int generation)
    {
        if (generations[linePalette] != generation)
        {
            gl.glGenTextures(1, names, 0);
            textures[linePalette] = names[0];
            generations[linePalette] = generation;
            gl.glBindTexture(GlValues.TEXTURE_2D, names[0]);
            GlTextures.setParameters(gl, GlValues.NEAREST);
            changed[linePalette] = true;
        }
        else
        {
            gl.glBindTexture(GlValues.TEXTURE_2D, textures[linePalette]);
        }
        if (changed[linePalette])
        {
            uploadLinePalette(gl, linePalette, side);
            changed[linePalette] = false;
        }
    }

    /**
     * Returns the upload buffer, cleared with its view as words, with room for a number of bytes. The buffers are
     * cleared through {@link Buffer} references: their own {@code clear} is an override of Java 9 that Android has
     * from API 34 only (ADR-0114).
     *
     * @param bytes The number of bytes.
     * @return The buffer.
     */
    private ByteBuffer buffer(int bytes)
    {
        if (upload == null || upload.capacity() < bytes)
        {
            upload = ByteBuffer.allocateDirect(bytes).order(ByteOrder.LITTLE_ENDIAN);
            uploadWords = upload.asIntBuffer();
        }
        final Buffer bytesView = upload;
        final Buffer wordsView = uploadWords;
        bytesView.clear();
        wordsView.clear();
        return upload;
    }

    /**
     * Makes the texture of an index map in the current context and leaves it bound on the active unit.
     *
     * @param gl The OpenGL functions.
     * @param indexMap The index-map handle, alive, its rectangle starting below the largest texture side.
     * @param side The width of the textures of the line palettes it is drawn with.
     * @param generation The context generation.
     */
    private void uploadIndexMap(Gl gl, int indexMap, int side, int generation)
    {
        final int left = before(originsX[indexMap]);
        final int columns = kept(originsX[indexMap], widths[indexMap]);
        final int rows = kept(originsY[indexMap], heights[indexMap]);
        final int width = span(originsX[indexMap], widths[indexMap]);
        final int height = span(originsY[indexMap], heights[indexMap]);
        final ByteBuffer pixels = buffer(width * height);
        if (row.length < width)
        {
            row = new byte[width];
        }
        for (int slot = 0; slot <= colors[indexMap]; slot++)
        {
            slotBytes[slot] = (byte) slotByte(slot, side);
        }
        final byte[] source = slots[indexMap];
        final int top = before(originsY[indexMap]);
        Arrays.fill(row, 0, width, slotBytes[0]);
        for (int line = 0; line < height; line++)
        {
            final int from = (line - top) * widths[indexMap];
            final boolean inside = line >= top && line < top + rows;
            for (int column = 0; column < columns; column++)
            {
                row[left + column] = inside ? slotBytes[source[from + column] & BYTE_MAX] : slotBytes[0];
            }
            pixels.put(row, 0, width);
        }
        final Buffer view = pixels;
        view.position(0);
        gl.glGenTextures(1, names, 0);
        textures[indexMap] = names[0];
        generations[indexMap] = generation;
        gl.glBindTexture(GlValues.TEXTURE_2D, names[0]);
        GlTextures.setParameters(gl, GlValues.NEAREST);
        gl.glPixelStorei(GlValues.UNPACK_ALIGNMENT, 1);
        gl.glTexImage2D(GlValues.TEXTURE_2D,
                        GlValues.LUMINANCE,
                        width,
                        height,
                        GlValues.LUMINANCE,
                        GlValues.UNSIGNED_BYTE,
                        pixels);
        gl.glPixelStorei(GlValues.UNPACK_ALIGNMENT, DEFAULT_ALIGNMENT);
    }

    /**
     * Uploads the colors of a line palette into its texture, bound on the active unit.
     *
     * @param gl The OpenGL functions.
     * @param linePalette The line-palette handle, alive.
     * @param side The width of its texture.
     */
    private void uploadLinePalette(Gl gl, int linePalette, int side)
    {
        final int count = colors[linePalette];
        final int lines = heights[linePalette];
        final int rows = side(lines);
        final int[] rgb = palettes[linePalette];
        final ByteBuffer pixels = buffer(side * rows * PIXEL_BYTES);
        Arrays.fill(texels, 0, side, 0);
        for (int line = 0; line < rows; line++)
        {
            final int from = line * count;
            for (int color = 0; line < lines && color < count; color++)
            {
                texels[color + 1] = GlTextures.toRgba(OPAQUE | rgb[from + color]);
            }
            uploadWords.put(texels, 0, side);
        }
        gl.glTexImage2D(GlValues.TEXTURE_2D, GlValues.RGBA, side, rows, GlValues.RGBA, GlValues.UNSIGNED_BYTE, pixels);
    }
}
