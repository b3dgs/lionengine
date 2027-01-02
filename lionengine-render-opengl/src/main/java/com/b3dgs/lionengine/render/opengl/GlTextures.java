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

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.render.PixelSource;
import com.b3dgs.lionengine.render.RasterResources;
import com.b3dgs.lionengine.render.TextureSampling;
import com.b3dgs.lionengine.render.TextureStore;

/**
 * Textures of the OpenGL renderer (ADR-0026, ADR-0047, ADR-0114, REQ-SPRITE-010, REQ-PLATFORM-002).
 *
 * <p>
 * Each texture keeps the shared pixel array until it is released, as its copy for a context loss (ADR-0047, decision
 * 2), or only the source that gives it again, asked at each upload (ADR-0641). It is uploaded at its first use or at
 * {@link #prepare(int)} when a context is current, and uploaded again at its first use in a new context. The upload
 * converts the straight-alpha {@code 0xAARRGGBB} pixels into RGBA words in a reused array, copies them into the upload
 * buffer with one bulk write, and gives them to the context as RGBA bytes, sampled with nearest-neighbor and clamped
 * to the edges (REQ-PERF-002). A texture of more than {@value #BAND_PIXELS} pixels is uploaded by bands of rows, so
 * that the array and the buffer never grow beyond that size (ADR-0641). A texture wider or higher than the maximum
 * size of the context is not uploaded and draws nothing; {@link #prepare(int)} refuses it. Handles count from
 * {@code 1} and are never reused, so a released handle never draws another texture. Thread: the runtime thread, where
 * the context is current.
 * </p>
 *
 * <p>
 * A smooth texture (ADR-0643, REQ-SPRITE-025) holds colors premultiplied by their alpha, so that the mix of its texels
 * ignores the color of the transparent ones: a shader that reads it divides or skips the multiplication
 * ({@link #isSmooth(int)}). Its reduced images are made after each upload and each drawing into it, where the context
 * makes them for its size. OpenGL ES 2.0 keeps the filter in the texture, so each bind sets the one its reader wants
 * when it changes.
 * </p>
 */
final class GlTextures implements TextureStore
{
    /** Largest number of pixels given to the context at once, 1 MiB, unless a row is longer. */
    static final int BAND_PIXELS = 262_144;
    /** Initial number of texture slots. */
    private static final int INITIAL_SLOTS = 16;
    /** Filter of a texture read at its nearest texel. */
    private static final byte NEAREST = 0;
    /** Filter of a texture whose texels are mixed. */
    private static final byte MIXED = 1;
    /** Filter of a texture whose texels are mixed, in its reduced images when it is drawn smaller. */
    private static final byte REDUCED = 2;
    /** Bytes of a pixel. */
    private static final int PIXEL_BYTES = 4;
    /** Shift of the red channel in an ARGB pixel, and of the blue channel in a little-endian RGBA word. */
    private static final int HIGH_SHIFT = 16;
    /** Shift of the green channel in an ARGB pixel. */
    private static final int GREEN_SHIFT = 8;
    /** Shift of the alpha channel in an ARGB pixel. */
    private static final int ALPHA_SHIFT = 24;
    /** Mask of the alpha channel. */
    private static final int ALPHA = 0xFF000000;
    /** Mask of the green channel. */
    private static final int GREEN = 0x0000FF00;
    /** Mask of a channel. */
    private static final int CHANNEL = 0xFF;
    /** Pixels of the textures that commands are drawn into: held by the context only (ADR-0583). */
    private static final int[] DRAWN = new int[0];
    /** Pixels of the textures that have a source: asked at each upload (ADR-0641). */
    private static final int[] SOURCED = new int[0];
    /** Name of a texture in the messages. */
    private static final String TEXTURE = "Texture";
    /** Name of the sampling in the messages. */
    private static final String SAMPLING = "Sampling";
    /** Message of a texture that is not alive. */
    private static final String ERROR_NOT_ALIVE = "Texture not alive: ";

    /**
     * Sets the sampling and wrapping parameters of the bound texture.
     *
     * @param gl The binding.
     * @param filter The minification and magnification filter.
     */
    static void setParameters(Gl gl, int filter)
    {
        gl.glTexParameteri(GlValues.TEXTURE_2D, GlValues.TEXTURE_MIN_FILTER, filter);
        gl.glTexParameteri(GlValues.TEXTURE_2D, GlValues.TEXTURE_MAG_FILTER, filter);
        gl.glTexParameteri(GlValues.TEXTURE_2D, GlValues.TEXTURE_WRAP_S, GlValues.CLAMP_TO_EDGE);
        gl.glTexParameteri(GlValues.TEXTURE_2D, GlValues.TEXTURE_WRAP_T, GlValues.CLAMP_TO_EDGE);
    }

    /**
     * Returns the RGBA bytes of an ARGB pixel as a little-endian word: red in the lowest byte.
     *
     * @param argb The pixel.
     * @return The word.
     */
    static int toRgba(int argb)
    {
        final int red = (argb >>> HIGH_SHIFT) & CHANNEL;
        final int blue = (argb & CHANNEL) << HIGH_SHIFT;
        return (argb & (ALPHA | GREEN)) + red + blue;
    }

    /**
     * Multiplies the channels of a pixel by its alpha, each rounded half up.
     *
     * @param argb The pixel, straight alpha.
     * @return The pixel, premultiplied.
     */
    static int premultiply(int argb)
    {
        final int alpha = argb >>> ALPHA_SHIFT;
        final int red = multiply(argb >> HIGH_SHIFT & CHANNEL, alpha) << HIGH_SHIFT;
        final int green = multiply(argb >> GREEN_SHIFT & CHANNEL, alpha) << GREEN_SHIFT;
        return (argb & ALPHA) + red + green + multiply(argb & CHANNEL, alpha);
    }

    /**
     * Multiplies a channel by an alpha.
     *
     * @param channel The channel, in {@code [0, 255]}.
     * @param alpha The alpha, in {@code [0, 255]}.
     * @return Their product over 255, rounded half up.
     */
    private static int multiply(int channel, int alpha)
    {
        return (channel * alpha + CHANNEL / 2) / CHANNEL;
    }

    /**
     * Tells whether a size is a power of two.
     *
     * @param size The size (positive).
     * @return {@code true} if it is.
     */
    private static boolean isPowerOfTwo(int size)
    {
        return Integer.bitCount(size) == 1;
    }

    /** Context of the platform. */
    private final GlContext context;
    /** Index maps and line palettes, in the handle space of the textures. */
    private final GlRasters rasters = new GlRasters();
    /** Scratch array of names. */
    private final int[] names = new int[1];
    /** Pixels by handle, {@code null} for a free slot. */
    private int[][] pixels = new int[INITIAL_SLOTS][];
    /** Sources of the pixels by handle, {@code null} for a texture that keeps them. */
    private PixelSource[] sources = new PixelSource[INITIAL_SLOTS];
    /** Widths by handle. */
    private int[] widths = new int[INITIAL_SLOTS];
    /** Heights by handle. */
    private int[] heights = new int[INITIAL_SLOTS];
    /** GL names by handle, {@code 0} until uploaded. */
    private int[] textures = new int[INITIAL_SLOTS];
    /** Generation of the context of each upload, {@code 0} until uploaded. */
    private int[] generations = new int[INITIAL_SLOTS];
    /** Generation of the context that holds the pixels drawn into each texture, by handle, {@code 0} for none. */
    private int[] drawnIn = new int[INITIAL_SLOTS];
    /** Best filter of each texture by handle, {@link #NEAREST} for a sharp one; chosen at each upload. */
    private byte[] bestFilters = new byte[INITIAL_SLOTS];
    /** Filter each texture has in the context, by handle. */
    private byte[] filters = new byte[INITIAL_SLOTS];
    /** Last handle given. */
    private int last;
    /** Bytes of the last band uploaded, grown when needed, {@code null} until the first upload. */
    private ByteBuffer upload;
    /** The same bytes as little-endian words, written in bulk from the start so that the bytes keep position 0. */
    private IntBuffer uploadWords;
    /** The same words through the {@link Buffer} methods only (ADR-0044: the covariant overrides need API 34). */
    private Buffer uploadView;
    /** RGBA words of the last band uploaded, as many as the pixels of the largest one. */
    private int[] converted = new int[0];
    /** Maximum texture size of {@link #maxGeneration}. */
    private int maxSize;
    /** Generation of the context {@link #maxSize} was read in, {@code 0} before. */
    private int maxGeneration;

    /**
     * Creates an empty store.
     *
     * @param context The context of the platform.
     */
    GlTextures(GlContext context)
    {
        this.context = context;
    }

    /**
     * Returns the index maps and the line palettes of the store.
     *
     * @return The raster resources, in the handle space of the textures.
     */
    GlRasters getRasters()
    {
        return rasters;
    }

    /**
     * Tells whether a texture is created and not released.
     *
     * @param texture The texture handle.
     * @return {@code true} if the handle is a living texture, not an index map nor a line palette.
     */
    boolean isAlive(int texture)
    {
        return texture > 0 && texture <= last && pixels[texture] != null;
    }

    /**
     * Returns the width of a living texture.
     *
     * @param texture The texture handle.
     * @return The width in pixels.
     */
    int getWidth(int texture)
    {
        return widths[texture];
    }

    /**
     * Returns the height of a living texture.
     *
     * @param texture The texture handle.
     * @return The height in pixels.
     */
    int getHeight(int texture)
    {
        return heights[texture];
    }

    /**
     * Returns the GL name of a texture bound on the current context.
     *
     * @param texture The handle.
     * @return The name.
     */
    int getName(int texture)
    {
        return textures[texture];
    }

    /**
     * Tells whether a handle is the one of a living texture made to be drawn into (ADR-0583).
     *
     * @param texture The handle.
     * @return {@code true} if commands can be drawn into it.
     */
    boolean isTarget(int texture)
    {
        return isAlive(texture) && pixels[texture] == DRAWN;
    }

    /**
     * Tells a texture that commands were drawn into it.
     *
     * @param texture The handle.
     * @param generation The generation of the context that holds its pixels.
     */
    void setDrawn(int texture, int generation)
    {
        drawnIn[texture] = generation;
    }

    /**
     * Tells whether the current context holds the pixels drawn into a texture.
     *
     * @param texture The handle.
     * @return {@code true} if they were drawn since the context was made.
     */
    boolean isDrawn(int texture)
    {
        final int generation = context.getGeneration();
        return generation > 0 && isTarget(texture) && drawnIn[texture] == generation;
    }

    /**
     * Binds a texture to the active unit, uploaded first if it is not in the current context.
     *
     * @param gl The binding.
     * @param texture The texture handle.
     * @param generation The generation of the current context (positive).
     * @return {@code true} if bound; {@code false} if the texture is not alive or larger than the maximum size.
     */
    boolean bind(Gl gl, int texture, int generation)
    {
        return bind(gl, texture, generation, REDUCED);
    }

    /**
     * Binds a texture as {@link #bind(Gl, int, int)} does, to be read at its nearest texel whatever its sampling.
     *
     * @param gl The binding.
     * @param texture The texture handle.
     * @param generation The generation of the current context (positive).
     * @return {@code true} if bound.
     */
    boolean bindNearest(Gl gl, int texture, int generation)
    {
        return bind(gl, texture, generation, NEAREST);
    }

    /**
     * Binds a texture as {@link #bind(Gl, int, int)} does, to be read without its reduced images: for a picture that
     * repeats, whose point jumps from a side to the other between two pixels, which the device would take for a
     * picture drawn very small.
     *
     * @param gl The binding.
     * @param texture The texture handle.
     * @param generation The generation of the current context (positive).
     * @return {@code true} if bound.
     */
    boolean bindRepeated(Gl gl, int texture, int generation)
    {
        return bind(gl, texture, generation, MIXED);
    }

    /**
     * Tells whether a texture is smooth: its colors are premultiplied in the context.
     *
     * @param texture The texture handle.
     * @return {@code true} if it is a living smooth texture.
     */
    boolean isSmooth(int texture)
    {
        return isAlive(texture) && bestFilters[texture] != NEAREST;
    }

    /**
     * Makes the reduced images of a texture whose pixels changed, when it has some. Leaves it bound then.
     *
     * @param gl The binding.
     * @param texture The handle of a texture uploaded in the current context.
     */
    void reduce(Gl gl, int texture)
    {
        if (bestFilters[texture] == REDUCED)
        {
            gl.glBindTexture(GlValues.TEXTURE_2D, textures[texture]);
            gl.glGenerateMipmap(GlValues.TEXTURE_2D);
        }
    }

    /**
     * Binds a texture to the active unit, uploaded first if it is not in the current context, with a filter.
     *
     * @param gl The binding.
     * @param texture The texture handle.
     * @param generation The generation of the current context.
     * @param wanted The best filter wanted, used up to the best one of the texture.
     * @return {@code true} if bound.
     */
    private boolean bind(Gl gl, int texture, int generation, byte wanted)
    {
        final boolean drawable = isAlive(texture) && fits(gl, texture, generation);
        if (drawable)
        {
            if (generations[texture] == generation)
            {
                gl.glBindTexture(GlValues.TEXTURE_2D, textures[texture]);
            }
            else
            {
                upload(gl, texture, generation);
            }
            final byte filter = (byte) Math.min(wanted, bestFilters[texture]);
            if (filter != filters[texture])
            {
                setFilter(gl, filter);
                filters[texture] = filter;
            }
        }
        return drawable;
    }

    /**
     * Sets the filter of the bound texture.
     *
     * @param gl The binding.
     * @param filter The filter.
     */
    private static void setFilter(Gl gl, byte filter)
    {
        final int enlarged = filter == NEAREST ? GlValues.NEAREST : GlValues.LINEAR;
        final int reduced = filter == REDUCED ? GlValues.LINEAR_MIPMAP_LINEAR : enlarged;
        gl.glTexParameteri(GlValues.TEXTURE_2D, GlValues.TEXTURE_MIN_FILTER, reduced);
        gl.glTexParameteri(GlValues.TEXTURE_2D, GlValues.TEXTURE_MAG_FILTER, enlarged);
    }

    /**
     * Tells whether a texture fits in the maximum size of the current context.
     *
     * @param gl The binding.
     * @param texture The texture handle.
     * @param generation The generation of the current context.
     * @return {@code true} if both sides are at most the maximum size.
     */
    private boolean fits(Gl gl, int texture, int generation)
    {
        if (maxGeneration != generation)
        {
            gl.glGetIntegerv(GlValues.MAX_TEXTURE_SIZE, names, 0);
            maxSize = names[0];
            maxGeneration = generation;
        }
        return widths[texture] <= maxSize && heights[texture] <= maxSize;
    }

    /**
     * Uploads a texture in the current context and leaves it bound. Nothing is made in the context when the source of
     * the pixels fails.
     *
     * @param gl The binding.
     * @param texture The texture handle.
     * @param generation The generation of the current context.
     */
    private void upload(Gl gl, int texture, int generation)
    {
        final PixelSource source = sources[texture];
        final int[] argb = source == null ? pixels[texture] : read(texture, source);
        gl.glGenTextures(1, names, 0);
        textures[texture] = names[0];
        generations[texture] = generation;
        gl.glBindTexture(GlValues.TEXTURE_2D, names[0]);
        setParameters(gl, GlValues.NEAREST);
        filters[texture] = NEAREST;
        final int width = widths[texture];
        final int height = heights[texture];
        final boolean smooth = bestFilters[texture] != NEAREST;
        final int rows = Math.clamp(BAND_PIXELS / width, 1, height);
        ensureBand(width * rows);
        if (rows == height)
        {
            convert(argb, 0, width * height, smooth);
            setImage(gl, width, height, upload);
        }
        else
        {
            setImage(gl, width, height, null);
            uploadBands(gl, argb, width, height, rows, smooth);
        }
        if (smooth)
        {
            final boolean reducible = context.hasMipmapsOfAnySize() || isPowerOfTwo(width) && isPowerOfTwo(height);
            bestFilters[texture] = reducible ? REDUCED : MIXED;
            reduce(gl, texture);
        }
        if (source != null)
        {
            source.dropPixels();
        }
    }

    /**
     * Asks a source for the pixels of a texture.
     *
     * @param texture The texture handle.
     * @param source The source of its pixels.
     * @return The pixels.
     * @throws IllegalStateException If the source gives fewer pixels than the texture has.
     */
    private int[] read(int texture, PixelSource source)
    {
        final int[] argb = source.getPixels();
        final int count = widths[texture] * heights[texture];
        if (argb.length < count)
        {
            throw new IllegalStateException("Source of " + argb.length + " pixels for a texture of " + count);
        }
        return argb;
    }

    /**
     * Grows the reused array and the upload buffer to hold a band.
     *
     * @param count The number of pixels of the band.
     */
    private void ensureBand(int count)
    {
        if (converted.length < count)
        {
            upload = ByteBuffer.allocateDirect(count * PIXEL_BYTES).order(ByteOrder.LITTLE_ENDIAN);
            uploadWords = upload.asIntBuffer();
            uploadView = uploadWords;
            converted = new int[count];
        }
    }

    /**
     * Converts pixels into the upload buffer, from its start.
     *
     * @param argb The pixels of the texture, {@link #DRAWN} for transparent ones.
     * @param from The index of the first pixel.
     * @param count The number of pixels.
     * @param smooth {@code true} to multiply the colors by their alpha.
     */
    private void convert(int[] argb, int from, int count, boolean smooth)
    {
        if (argb == DRAWN)
        {
            Arrays.fill(converted, 0, count, 0);
        }
        else if (smooth)
        {
            for (int i = 0; i < count; i++)
            {
                converted[i] = toRgba(premultiply(argb[from + i]));
            }
        }
        else
        {
            for (int i = 0; i < count; i++)
            {
                converted[i] = toRgba(argb[from + i]);
            }
        }
        uploadView.clear();
        uploadWords.put(converted, 0, count);
    }

    /**
     * Makes the image of the bound texture.
     *
     * @param gl The binding.
     * @param width The width in pixels.
     * @param height The height in pixels.
     * @param data The RGBA bytes, {@code null} for an image filled later.
     */
    private static void setImage(Gl gl, int width, int height, Buffer data)
    {
        gl.glTexImage2D(GlValues.TEXTURE_2D,
                        GlValues.RGBA,
                        width,
                        height,
                        GlValues.RGBA,
                        GlValues.UNSIGNED_BYTE,
                        data);
    }

    /**
     * Fills the image of the bound texture by bands of rows, from the top.
     *
     * @param gl The binding.
     * @param argb The pixels of the texture.
     * @param width The width in pixels.
     * @param height The height in pixels.
     * @param rows The number of rows of a band, the last one having the rows left.
     * @param smooth {@code true} to multiply the colors by their alpha.
     */
    private void uploadBands(Gl gl, int[] argb, int width, int height, int rows, boolean smooth)
    {
        for (int top = 0; top < height; top += rows)
        {
            final int count = Math.min(rows, height - top);
            convert(argb, top * width, count * width, smooth);
            gl.glTexSubImage2D(GlValues.TEXTURE_2D,
                               top,
                               width,
                               count,
                               GlValues.RGBA,
                               GlValues.UNSIGNED_BYTE,
                               upload);
        }
    }

    @Override
    public int create(int width, int height, int[] argb)
    {
        if (width <= 0 || height <= 0 || argb == null || argb.length < (long) width * height)
        {
            throw new IllegalArgumentException("Invalid texture: " + width + 'x' + height);
        }
        final int texture = next();
        pixels[texture] = argb;
        widths[texture] = width;
        heights[texture] = height;
        return texture;
    }

    @Override
    public int createFrom(int width, int height, PixelSource source)
    {
        Checks.positive(width, height, TEXTURE);
        Checks.notNull(source, "Source");
        final int texture = next();
        pixels[texture] = SOURCED;
        sources[texture] = source;
        widths[texture] = width;
        heights[texture] = height;
        return texture;
    }

    @Override
    public int createTarget(int width, int height)
    {
        Checks.positive(width, height, TEXTURE);
        final int texture = next();
        pixels[texture] = DRAWN;
        widths[texture] = width;
        heights[texture] = height;
        return texture;
    }

    @Override
    public int create(int width, int height, int[] argb, TextureSampling sampling)
    {
        Checks.notNull(sampling, SAMPLING);
        return setSampling(create(width, height, argb), sampling);
    }

    @Override
    public int createFrom(int width, int height, PixelSource source, TextureSampling sampling)
    {
        Checks.notNull(sampling, SAMPLING);
        return setSampling(createFrom(width, height, source), sampling);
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
        bestFilters[texture] = sampling == TextureSampling.SMOOTH ? MIXED : NEAREST;
        return texture;
    }

    /**
     * Takes the next handle, growing the arrays when full.
     *
     * @return The handle.
     */
    private int next()
    {
        last++;
        if (last == pixels.length)
        {
            final int slots = pixels.length * 2;
            pixels = Arrays.copyOf(pixels, slots);
            // Arrays.copyOf fails in WebAssembly for an array of an interface the game implements nowhere.
            final PixelSource[] grown = new PixelSource[slots];
            System.arraycopy(sources, 0, grown, 0, sources.length);
            sources = grown;
            widths = Arrays.copyOf(widths, slots);
            heights = Arrays.copyOf(heights, slots);
            textures = Arrays.copyOf(textures, slots);
            generations = Arrays.copyOf(generations, slots);
            drawnIn = Arrays.copyOf(drawnIn, slots);
            bestFilters = Arrays.copyOf(bestFilters, slots);
            filters = Arrays.copyOf(filters, slots);
        }
        return last;
    }

    @Override
    public int createIndexMap(int x, int y, int width, int height, int colors, byte[] slots)
    {
        RasterResources.checkIndexMap(x, y, width, height, colors, slots);
        final int indexMap = next();
        rasters.addIndexMap(indexMap, x, y, width, height, colors, slots);
        return indexMap;
    }

    @Override
    public int createLinePalette(int colors, int lines, int[] rgb)
    {
        RasterResources.checkLinePalette(colors, lines, rgb);
        final int linePalette = next();
        rasters.addLinePalette(linePalette, colors, lines, rgb);
        return linePalette;
    }

    @Override
    public void update(int linePalette)
    {
        rasters.update(linePalette);
    }

    /**
     * {@inheritDoc}
     *
     * <p>
     * Without a context current on the calling thread, the upload waits for the first use and a resource too large for
     * the context is not told: such a texture draws nothing, such an index map or line palette leaves the entries
     * without their raster. The texture of an index map or of a line palette is made and refused the same way, on the
     * active texture unit (ADR-0479); an index map is refused when its rectangle starts beyond the largest texture, its
     * part beyond it being left out otherwise (ADR-0248).
     * </p>
     */
    @Override
    public void prepare(int texture)
    {
        final boolean raster = rasters.isIndexMap(texture) || rasters.isLinePalette(texture);
        if (!raster && !isAlive(texture))
        {
            throw new IllegalArgumentException(ERROR_NOT_ALIVE + texture);
        }
        final int generation = context.getGeneration();
        if (raster && generation > 0)
        {
            rasters.prepare(context.getGl(), texture, generation);
        }
        else if (generation > 0 && !bind(context.getGl(), texture, generation))
        {
            throw new IllegalArgumentException("Texture larger than the maximum size of the context, "
                                               + maxSize
                                               + ": "
                                               + widths[texture]
                                               + 'x'
                                               + heights[texture]);
        }
    }

    /**
     * {@inheritDoc}
     *
     * <p>
     * The GL texture is deleted when it was uploaded in the context current on the calling thread; a texture of a lost
     * context, or released without a current context, is only forgotten, since its context took it.
     * </p>
     */
    @Override
    public void release(int texture)
    {
        rasters.release(context, texture);
        if (isAlive(texture))
        {
            final int generation = context.getGeneration();
            if (generation > 0 && generations[texture] == generation)
            {
                names[0] = textures[texture];
                context.getGl().glDeleteTextures(1, names, 0);
            }
            pixels[texture] = null;
            sources[texture] = null;
            textures[texture] = 0;
            generations[texture] = 0;
        }
    }
}
