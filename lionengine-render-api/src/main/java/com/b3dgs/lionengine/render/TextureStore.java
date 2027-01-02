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

import com.b3dgs.lionengine.Checks;

/**
 * Textures of a render backend, created from primitive pixel data (ADR-0026, ADR-0033, ADR-0047, ADR-0245,
 * REQ-SPRITE-010, REQ-RASTER-001).
 *
 * <p>
 * Pixel data is an {@code int[]} of packed {@code 0xAARRGGBB} values, row-major, origin at the top-left, stride equal
 * to the width, with straight (non-premultiplied) alpha; a backend may premultiply at upload. The array is shared
 * read-only: neither the caller nor the backend modifies it after {@link #create(int, int, int[])}, and the backend may
 * keep it as its copy for recovering a lost context until {@link #release(int)}. The {@code graphics} cache hands the
 * array of its immutable cached source and releases the texture when it releases the source.
 * </p>
 *
 * <p>
 * Raster resources (ADR-0245): the store also holds the index maps and the line palettes that the raster of an entry
 * names ({@link CommandBuffer#raster(int, int)}), in the handle space of its textures, so that {@link #prepare(int)}
 * and {@link #release(int)} apply to them. An index map gives each texel of a rectangle of a texture a slot in one
 * byte, a quarter of the memory of its pixels; a line palette gives the colors of each line of the logical frame, and
 * is the one resource whose array stays the caller's: it rewrites it, then calls {@link #update(int)}. The backends of
 * the engine implement them; a store that holds none keeps the default methods, which refuse.
 * </p>
 *
 * <p>
 * Sampling (ADR-0643, REQ-SPRITE-025): a texture is {@link TextureSampling#SHARP} unless its creation says
 * {@link TextureSampling#SMOOTH}. The colors of a smooth texture are mixed in proportion to their opacity, so that the
 * color of a transparent texel never shows. An entry mixes only the texels of its source rectangle, but the reduced
 * copies mix the neighbors of a page: leave a transparent or repeated border around the pictures of a smooth page drawn
 * small. The sampling also holds for a texture read as a normal map or as the second texture of a material. An entry
 * with a raster that applies, or with a line table, reads the nearest texel of any texture. On OpenGL ES 2.0 and WebGL
 * 1, a texture whose width or height is not a power of two may have no reduced copies: it is then only mixed.
 * </p>
 *
 * <p>
 * Threads: every method is called on the runtime thread (cache rule, ADR-0018); the GPU upload itself happens on the
 * render thread, at first use or at {@link #prepare(int)}, never on a loading worker.
 * </p>
 *
 * @since 11.0.0
 */
public interface TextureStore
{
    /**
     * Creates a texture. No GPU work happens here, so the size is not checked against the largest texture a GPU can
     * hold, which depends on the device and is known once its context is current: a texture wider or higher than it
     * draws nothing, and {@link #prepare(int)} refuses it (ADR-0460).
     *
     * @param width The width in pixels (positive).
     * @param height The height in pixels (positive).
     * @param argb The pixels, at least {@code width * height} values, shared read-only from now on (never
     *            {@code null}).
     * @return The texture handle, positive ({@link CommandBuffer#NO_NORMAL_MAP} is never a handle), valid until
     *         {@link #release(int)}.
     * @throws IllegalArgumentException If a size is not positive or {@code argb} is {@code null} or too short.
     */
    int create(int width, int height, int[] argb);

    /**
     * Creates a texture with a sampling (ADR-0643, REQ-SPRITE-025), otherwise as {@link #create(int, int, int[])}. This
     * default, the one of a store without smooth sampling, creates a sharp texture.
     *
     * @param width The width in pixels (positive).
     * @param height The height in pixels (positive).
     * @param argb The pixels, at least {@code width * height} values, shared read-only from now on (never
     *            {@code null}).
     * @param sampling The sampling (never {@code null}).
     * @return The texture handle, as the one of {@link #create(int, int, int[])}.
     * @throws IllegalArgumentException If a size is not positive, {@code argb} is {@code null} or too short, or
     *             {@code sampling} is {@code null}.
     */
    default int create(int width, int height, int[] argb, TextureSampling sampling)
    {
        Checks.notNull(sampling, "Sampling");
        return create(width, height, argb);
    }

    /**
     * Creates a texture whose pixels can be given again, so that a backend which holds them in the graphics card does
     * not keep them (ADR-0641, REQ-SPRITE-024). Such a backend asks for them at each upload, the first one and the one
     * that follows a lost context, and calls {@link PixelSource#dropPixels()} once the upload is done. This default,
     * the one of a backend that draws from the pixels themselves, asks for them now and keeps them.
     *
     * @param width The width in pixels (positive).
     * @param height The height in pixels (positive).
     * @param source The source of the pixels, which gives at least {@code width * height} values (never
     *            {@code null}). A failure of the source is thrown by the call that needs the pixels: this one,
     *            {@link #prepare(int)} or the draw of a frame.
     * @return The texture handle, as the one of {@link #create(int, int, int[])}.
     * @throws IllegalArgumentException If a size is not positive, {@code source} is {@code null}, or the pixels are
     *             asked for now and are too short.
     */
    default int createFrom(int width, int height, PixelSource source)
    {
        Checks.notNull(source, "Source");
        return create(width, height, source.getPixels());
    }

    /**
     * Creates a texture whose pixels can be given again, with a sampling (ADR-0643, REQ-SPRITE-025), otherwise as
     * {@link #createFrom(int, int, PixelSource)}. This default gives a sharp texture to that method, and asks for the
     * pixels of a smooth one now, as a backend that draws from the pixels themselves.
     *
     * @param width The width in pixels (positive).
     * @param height The height in pixels (positive).
     * @param source The source of the pixels, which gives at least {@code width * height} values (never
     *            {@code null}).
     * @param sampling The sampling (never {@code null}).
     * @return The texture handle, as the one of {@link #create(int, int, int[])}.
     * @throws IllegalArgumentException If a size is not positive, {@code source} or {@code sampling} is {@code null},
     *             or the pixels are asked for now and are too short.
     */
    default int createFrom(int width, int height, PixelSource source, TextureSampling sampling)
    {
        Checks.notNull(source, "Source of the pixels");
        return sampling == TextureSampling.SHARP
                ? createFrom(width, height, source)
                : create(width, height, source.getPixels(), sampling);
    }

    /**
     * Creates a texture that commands are drawn into with {@link RenderBackend#draw(int, CommandBuffer)} and
     * {@link RenderBackend#drawOver(int, CommandBuffer)} (ADR-0583, REQ-SPRITE-022). Its handle is the one of a
     * texture: an entry draws it, whole or in part, with a material or a mesh. It is transparent until it is drawn, and
     * after a graphics context was lost, since its pixels exist nowhere else ({@link RenderBackend#isDrawn(int)}). No
     * GPU work happens here.
     *
     * @param width The width in pixels (positive).
     * @param height The height in pixels (positive).
     * @return The texture handle, positive, valid until {@link #release(int)}.
     * @throws IllegalArgumentException If a size is not positive.
     * @throws UnsupportedOperationException If the store holds no such texture (this default).
     */
    default int createTarget(int width, int height)
    {
        throw new UnsupportedOperationException(TargetCommands.ERROR_UNSUPPORTED + this);
    }

    /**
     * Creates a texture that commands are drawn into, with a sampling (ADR-0643, REQ-SPRITE-025), otherwise as
     * {@link #createTarget(int, int)}. The reduced copies of a smooth one are made again after each drawing into it.
     * This default, the one of a store without smooth sampling, creates a sharp texture.
     *
     * @param width The width in pixels (positive).
     * @param height The height in pixels (positive).
     * @param sampling The sampling (never {@code null}).
     * @return The texture handle, positive, valid until {@link #release(int)}.
     * @throws IllegalArgumentException If a size is not positive or {@code sampling} is {@code null}.
     * @throws UnsupportedOperationException If the store holds no such texture.
     */
    default int createTarget(int width, int height, TextureSampling sampling)
    {
        Checks.notNull(sampling, "Sampling of the target");
        return createTarget(width, height);
    }

    /**
     * Creates an index map (ADR-0245, REQ-RASTER-001): the slot of each texel of a rectangle of a texture, for the
     * raster of the entries drawn from that texture ({@link CommandBuffer#raster(int, int)}). A slot is {@code 0} for
     * a texel left as drawn, or {@code 1} to {@code colors} for a texel that takes the color {@code slot - 1} of a line
     * palette of {@code colors} colors. The rectangle is the place of an image in its texture: {@code (0, 0)} and its
     * size for an image with its own texture, its offset for an image packed in a page; a texel of the texture outside
     * the rectangle has the slot {@code 0}. No GPU work happens here.
     *
     * @param x The left edge of the rectangle in texture pixels (zero or positive).
     * @param y The top edge of the rectangle in texture pixels (zero or positive).
     * @param width The width of the rectangle in pixels (positive).
     * @param height The height of the rectangle in pixels (positive).
     * @param colors The number of colors of the line palettes it is drawn with, in
     *            {@code [1, RasterResources.MAX_COLORS]}.
     * @param slots The slots, at least {@code width * height} values read as unsigned bytes, row-major from the
     *            top-left corner of the rectangle, each at most {@code colors}; shared read-only from now on (never
     *            {@code null}).
     * @return The index-map handle, positive and different from every texture handle, valid until
     *         {@link #release(int)}.
     * @throws IllegalArgumentException If a value is out of range, {@code slots} is {@code null} or too short, or a
     *             slot is above {@code colors}; nothing is created.
     * @throws UnsupportedOperationException If the store holds no raster resource (this default).
     */
    default int createIndexMap(int x, int y, int width, int height, int colors, byte[] slots)
    {
        throw new UnsupportedOperationException(RasterResources.ERROR_UNSUPPORTED + this);
    }

    /**
     * Creates a line palette (ADR-0245, REQ-RASTER-001): {@code colors} colors for each line of the logical frame,
     * line {@code 0} at its top, for the raster of the entries ({@link CommandBuffer#raster(int, int)}). The color
     * {@code c} of the line {@code y} is {@code rgb[y * colors + c]}, {@code 0xRRGGBB}, its highest byte ignored; a
     * frame line at or beyond {@code lines} reads the last line. The array stays the caller's: it rewrites it at any
     * time on the runtime thread, then calls {@link #update(int)}; the backend keeps it to read it at each present, or
     * to upload it when it was updated and after a lost context. No GPU work happens here.
     *
     * @param colors The number of colors per line, in {@code [1, RasterResources.MAX_COLORS]}.
     * @param lines The number of lines (positive): the height of the logical frame.
     * @param rgb The colors, at least {@code colors * lines} values, line by line (never {@code null}).
     * @return The line-palette handle, positive and different from every texture handle, valid until
     *         {@link #release(int)}.
     * @throws IllegalArgumentException If a count is out of range or {@code rgb} is {@code null} or too short; nothing
     *             is created.
     * @throws UnsupportedOperationException If the store holds no raster resource (this default).
     */
    default int createLinePalette(int colors, int lines, int[] rgb)
    {
        throw new UnsupportedOperationException(RasterResources.ERROR_UNSUPPORTED + this);
    }

    /**
     * Tells the store that the caller changed the colors of a line palette: the backend draws the new colors from the
     * next present. A change of the array without this call may or may not be drawn. Costs nothing by itself; a GPU
     * backend uploads the palette once, at the next frame that draws with it.
     *
     * @param linePalette The line-palette handle.
     * @throws IllegalArgumentException If the handle is not a living line palette.
     * @throws UnsupportedOperationException If the store holds no raster resource (this default).
     */
    default void update(int linePalette)
    {
        throw new UnsupportedOperationException(RasterResources.ERROR_UNSUPPORTED + this);
    }

    /**
     * Uploads the texture, the index map or the line palette ahead of its first use, to avoid a hitch at first render.
     * On a GPU backend whose context is current, it also tells a resource the context cannot hold: a texture, which
     * would otherwise draw nothing without a message (ADR-0460), and an index map or a line palette, whose entries
     * would be drawn without their raster (ADR-0479). Prepare the largest images of a game while it loads. A CPU
     * backend, and a GPU backend without a current context, accept every size.
     *
     * @param texture The handle.
     * @throws IllegalArgumentException If the handle is unknown or released, the texture is wider or higher than the
     *             largest texture of the current context, the rectangle of the index map starts beyond that size, or
     *             the line palette has more lines, or more colors, than it can hold; the resource stays alive then, and
     *             is released as any other.
     */
    void prepare(int texture);

    /**
     * Releases the texture, the index map or the line palette and its GPU memory. Idempotent: releasing a released
     * handle has no effect.
     *
     * @param texture The handle.
     */
    void release(int texture);
}
