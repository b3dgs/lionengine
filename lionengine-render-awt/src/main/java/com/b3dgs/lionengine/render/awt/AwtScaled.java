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

import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;

import com.b3dgs.lionengine.render.BlendMode;
import com.b3dgs.lionengine.render.RenderCommand;

/**
 * Drawing of the entries of the AWT renderer that name a texture, by a loop over the pixels of the frame (ADR-0253,
 * ADR-0300, ADR-0302, REQ-DEPTH-005, REQ-PERF-001, REQ-RT-006).
 *
 * <p>
 * It draws the entries with a finite scale and a finite rotation in the {@link BlendMode#NORMAL} mode: at their own
 * size, scaled up or down, mirrored or flipped, rotated, with or without a tint and an opacity
 * ({@link #draw(RenderCommand, AffineTransform, AwtTextures, BufferedImage)}). It also copies the same entries of
 * another blend mode into the image of {@link AwtBlend}, as Java2D copied them there
 * ({@link #copy(RenderCommand, AffineTransform, AwtTextures, int[])}). Java2D allocated for each such entry at each
 * frame: about 350 bytes for a scaled or rotated one, and three rectangles of 96 bytes in all for one at its own size,
 * which only the escape analysis of the just-in-time compiler removes; this loop allocates nothing. Only an entry whose
 * scale or rotation is not finite stays with Java2D.
 * </p>
 *
 * <p>
 * Pixels: the ones the entry covers inside its viewport, those whose center maps into its source rectangle inside its
 * texture, each showing the texel that holds the inverse image of its center, as {@link AwtSampler} maps them. A center
 * exactly on the boundary of two texels shows the one that starts there in the source rectangle, and a center exactly
 * on an edge of the entry is covered on the edges where its source rectangle starts. These are the pixels Java2D draws,
 * except those centers exactly on a boundary, which the fixed-point steps of Java2D give to either side, and except an
 * entry whose scaled size is within 0.0001 pixel of its source size, which Java2D draws unscaled on the whole pixel
 * nearest to its position. A row of a rotated entry covers the pixels from the first to the last whose center maps
 * inside, as {@link AwtSampler#span(int)} finds them. An entry at its own size, a scale of exactly {@code 1} on both
 * axes, is placed as Java2D copies it: its translation on the frame rounded to the nearest whole pixel, a half rounded
 * up ({@code floor(t + 0.5)}), so that no pixel center is on a boundary and its pixels are those of Java2D.
 * </p>
 *
 * <p>
 * Colors: those of Java2D, by its integer formulas. The opacity of the entry, its alpha times the alpha of its tint
 * rounded to single precision, becomes {@code e = (int) (opacity * 255 + 0.5)}. A texel of alpha {@code a} and of color
 * channel {@code c}, first multiplied by the tint channel over 255 (the scale rounded to single precision) and
 * truncated, is laid over the frame channel {@code d} as {@code m(e, p) + m(255 - m(e, a), d)}, with
 * {@code p = m(a, c)} ({@code c} for an opaque texel) and {@code m(x, y)} the product {@code x * y / 255} rounded to
 * the nearest whole number; nothing is drawn where {@code m(e, a)} is {@code 0}. An entry at its own size, which Java2D
 * copies by another loop, is laid as {@code m(r, c) + m(255 - r, d)} with {@code r = m(e, a)}, and {@code c} where
 * {@code r} is 255. The highest byte of a pixel written is not defined, as for every pixel of the frame, whose image
 * has no alpha. A copy for {@link AwtBlend} writes each covered pixel as Java2D writes it with the source composite on
 * a premultiplied image: the alpha {@code a} and the channels {@code m(a, c)} of the tinted texel, {@code 0} for a
 * transparent one; the opacity is applied by {@link AwtBlend}.
 * </p>
 *
 * <p>
 * The pixels of the frame are those of its image, read and written directly: the array is taken from the image at the
 * first entry drawn, after which Java2D no longer accelerates that image as a source. The texel column of each pixel
 * column of an upright entry is computed once, into an array of the frame width created with the frame; an entry at
 * its own size reads the texels of a row one after the other and copies each run of opaque texels at once; a rotated
 * entry computes the texel of each pixel of a row into the same array, then lays the row as a scaled one. In an entry
 * with a tint or an opacity, a run of equal texels of a row, such as those of a veil, of a flat area or of a picture
 * scaled up, is tinted and multiplied once, then laid at once with the pixels it has one by one. The products of the
 * tints are kept in a table of 64 KiB created at the first tinted or faded entry, each of its rows filled at the first
 * use of its tint channel. A frame allocates nothing. Runtime thread only.
 * </p>
 */
final class AwtScaled
{
    /** Maximum value of a color channel. */
    private static final double CHANNEL_MAX = 255.0;
    /** Half a unit, to round the opacity half up. */
    private static final double HALF = 0.5;
    /** Mask of a color channel, and its maximum value. */
    private static final int CHANNEL = 0xFF;
    /** Bits of a color channel. */
    private static final int CHANNEL_BITS = 8;
    /** Values of a color channel. */
    private static final int CHANNEL_VALUES = 256;
    /** Half of the divisor of a product, added before it is divided, to round it. */
    private static final int ROUND = 128;
    /** Mask of the red and blue channels of a pixel, multiplied together. */
    private static final int PAIR = 0xFF00FF;
    /** Half of the divisor of each product of a pair of channels. */
    private static final int PAIR_ROUND = 0x800080;
    /** Shift of the green channel. */
    private static final int GREEN_SHIFT = 8;
    /** Shift of the red channel, the highest color channel. */
    private static final int RED_SHIFT = 16;
    /** Shift of the alpha channel. */
    private static final int ALPHA_SHIFT = 24;
    /** Mask of the color channels of a pixel. */
    private static final int RGB = 0xFFFFFF;
    /** Equal texels following each other in a row from which a tinted entry lays them together. */
    private static final int RUN = 4;
    /** Texels a tinted entry lays one by one before it looks for equal ones again. */
    private static final int STRETCH = 64;

    /**
     * Tells whether an entry is drawn here: in the {@link BlendMode#NORMAL} mode, with a finite scale on each axis,
     * {@code 1} included, and a finite rotation, {@code 0} included.
     *
     * @param command The entry.
     * @return {@code true} if it is, {@code false} if it is left to Java2D.
     */
    static boolean applies(RenderCommand command)
    {
        return isFinite(command) && command.getBlend() == BlendMode.NORMAL;
    }

    /**
     * Tells whether an entry is copied here into the image of {@link AwtBlend}: in another blend mode than
     * {@link BlendMode#NORMAL}, with a finite scale on each axis and a finite rotation.
     *
     * @param command The entry.
     * @return {@code true} if it is, {@code false} if it is left to Java2D.
     */
    static boolean copies(RenderCommand command)
    {
        return isFinite(command) && command.getBlend() != BlendMode.NORMAL;
    }

    /**
     * Tells whether the scale and the rotation of an entry are finite.
     *
     * @param command The entry.
     * @return {@code true} if they are.
     */
    private static boolean isFinite(RenderCommand command)
    {
        final boolean scaled = Float.isFinite(command.getScaleX()) && Float.isFinite(command.getScaleY());
        return scaled && Float.isFinite(command.getRotation());
    }

    /**
     * Tells whether an entry is drawn without rotation, the one of its view included.
     *
     * @param command The entry.
     * @return {@code true} if its rotation is zero.
     */
    private static boolean isUpright(RenderCommand command)
    {
        return Double.compare(Math.abs(command.getPlacedRotation()), 0.0) == 0;
    }

    /**
     * Tells whether an entry is upright at its own size: not rotated, with a scale of exactly {@code 1} on both axes
     * once multiplied by the zoom of its viewport (ADR-0351).
     *
     * @param command The entry.
     * @return {@code true} if it is.
     */
    private static boolean isUnit(RenderCommand command)
    {
        final double zoom = command.getViewportZoom();
        final boolean unit = Double.compare(command.getScaleX() * zoom, 1.0) == 0
                             && Double.compare(command.getScaleY() * zoom, 1.0) == 0;
        return unit && isUpright(command);
    }

    /**
     * Multiplies two values of a channel: their product over 255, rounded to the nearest whole number.
     *
     * @param first The first value, in {@code [0, 255]}.
     * @param second The second value, in {@code [0, 255]}.
     * @return The product, in {@code [0, 255]}.
     */
    static int multiply(int first, int second)
    {
        final int product = first * second + ROUND;
        return product + (product >> CHANNEL_BITS) >> CHANNEL_BITS;
    }

    /**
     * Multiplies the red and the blue channels of a pixel by a value, as {@link #multiply(int, int)} multiplies each.
     *
     * @param pair The red and blue channels, in their bits of a pixel.
     * @param value The value, in {@code [0, 255]}.
     * @return The two products, in the same bits.
     */
    static int multiplyPair(int pair, int value)
    {
        final int products = pair * value + PAIR_ROUND;
        return products + (products >> CHANNEL_BITS & PAIR) >> CHANNEL_BITS & PAIR;
    }

    /**
     * Lays a texel over a frame pixel, as Java2D does for a scaled image.
     *
     * @param target The frame pixel.
     * @param source The colors of the texel, tinted.
     * @param alpha The alpha of the texel, in {@code [1, 255]}.
     * @param extra The opacity of the entry, in {@code [1, 255]}.
     * @return The frame pixel, its highest byte not defined.
     */
    static int over(int target, int source, int alpha, int extra)
    {
        final int covered = multiply(extra, alpha);
        if (covered == 0)
        {
            return target;
        }
        int pair = source & PAIR;
        int green = source >> GREEN_SHIFT & CHANNEL;
        if (alpha < CHANNEL)
        {
            pair = multiplyPair(pair, alpha);
            green = multiply(green, alpha);
        }
        if (covered < CHANNEL)
        {
            final int kept = CHANNEL - covered;
            pair = multiplyPair(pair, extra) + multiplyPair(target & PAIR, kept);
            green = multiply(green, extra) + multiply(target >> GREEN_SHIFT & CHANNEL, kept);
        }
        return pair | green << GREEN_SHIFT;
    }

    /**
     * Mixes a color with a frame pixel by a coverage, each channel rounded as Java2D rounds it. Java2D lays a texel
     * of an image copied at its own size this way, its coverage the alpha of the texel times the opacity of the
     * entry, {@code m(e, a)}, where it multiplies the channels of a scaled image by each in turn
     * ({@link #over(int, int, int, int)}).
     *
     * @param target The frame pixel.
     * @param source The color, its highest byte not read.
     * @param covered The coverage of the color, in {@code [1, 254]}.
     * @return {@code m(covered, source) + m(255 - covered, target)} on each channel, its highest byte not defined.
     */
    static int mix(int target, int source, int covered)
    {
        final int kept = CHANNEL - covered;
        final int pair = multiplyPair(source & PAIR, covered) + multiplyPair(target & PAIR, kept);
        final int green = multiply(source >> GREEN_SHIFT & CHANNEL, covered)
                          + multiply(target >> GREEN_SHIFT & CHANNEL, kept);
        return pair | green << GREEN_SHIFT;
    }

    /**
     * Multiplies the color channels of a texel by its alpha, as Java2D does to write it on a premultiplied image.
     *
     * @param colors The color channels, its highest byte {@code 0}.
     * @param alpha The alpha, in {@code [1, 255]}.
     * @return The channels premultiplied, its highest byte {@code 0}.
     */
    static int premultiply(int colors, int alpha)
    {
        if (alpha == CHANNEL)
        {
            return colors;
        }
        return multiplyPair(colors & PAIR, alpha) | multiply(colors >> GREEN_SHIFT & CHANNEL, alpha) << GREEN_SHIFT;
    }

    /** Mapping of the pixels to the texels of the entry drawn. */
    private final AwtSampler sampler = new AwtSampler();
    /** Transform of an entry at its own size, its translation rounded to whole pixels as Java2D copies it. */
    private final AffineTransform placed = new AffineTransform();
    /**
     * Texel column of each pixel column of the upright entry drawn, from its first one; for a rotated entry, the
     * index in its texture of the texel of each pixel of the row drawn, from its first one.
     */
    private final int[] columns;
    /** Tint channels whose row of {@link #products} is filled. */
    private final boolean[] filled = new boolean[CHANNEL_VALUES];
    /** Logical frame width in pixels. */
    private final int width;
    /** Logical frame height in pixels. */
    private final int height;
    /** Pixels of the logical frame, {@code null} until the first entry drawn. */
    private int[] frame;
    /** Channel of a texel times a tint channel, by tint channel then by channel; {@code null} until the first tint. */
    private byte[] products;
    /** Pixels of the texture of the entry drawn. */
    private int[] texels;
    /** Opacity of the entry drawn, in {@code [0, 255]}. */
    private int extra;
    /** First pixel column of the entry drawn, its texel columns in {@link #columns}. */
    private int first;
    /** Number of pixel columns of the entry drawn. */
    private int count;
    /** Index of the row of the red tint of the entry drawn in {@link #products}. */
    private int red;
    /** Index of the row of the green tint of the entry drawn in {@link #products}. */
    private int green;
    /** Index of the row of the blue tint of the entry drawn in {@link #products}. */
    private int blue;

    /**
     * Creates the drawing of the scaled entries of a logical frame.
     *
     * @param width The logical frame width in pixels.
     * @param height The logical frame height in pixels.
     */
    AwtScaled(int width, int height)
    {
        this.width = width;
        this.height = height;
        columns = new int[width];
    }

    /**
     * Draws an entry in the normal blend mode, scaled or not, rotated or not.
     *
     * @param command The entry, its texture alive, one that {@link #applies(RenderCommand)}.
     * @param transform The transform of its colors, from its source rectangle to the frame.
     * @param textures The textures.
     * @param image The image of the logical frame, {@link BufferedImage#TYPE_INT_RGB}.
     */
    void draw(RenderCommand command, AffineTransform transform, AwtTextures textures, BufferedImage image)
    {
        if (frame == null)
        {
            frame = ((DataBufferInt) image.getRaster().getDataBuffer()).getData();
        }
        final int texture = command.getTexture();
        final int textureWidth = textures.getWidth(texture);
        final int argb = command.getTint();
        final float opacity = (float) (command.getAlpha() * ((argb >>> ALPHA_SHIFT) / CHANNEL_MAX));
        extra = (int) (opacity * CHANNEL_MAX + HALF);
        if (extra > 0 && prepare(command, transform, textures))
        {
            texels = textures.getPixels(texture);
            final boolean tinted = (argb & RGB) != RGB;
            final boolean changed = tinted || extra < CHANNEL;
            if (changed)
            {
                selectTint(argb);
            }
            if (isUnit(command))
            {
                copyRows(textureWidth, tinted);
            }
            else if (isUpright(command))
            {
                drawRows(textureWidth, changed);
            }
            else
            {
                drawRotated(textureWidth, changed);
            }
            texels = null;
        }
    }

    /**
     * Copies an entry, scaled or not, rotated or not, into the image of {@link AwtBlend}, as Java2D copies it there
     * with the source composite: each pixel it covers inside its viewport becomes its tinted texel, premultiplied by
     * its alpha.
     *
     * @param command The entry, its texture alive, one that {@link #copies(RenderCommand)}.
     * @param transform The transform of its colors, from its source rectangle to the frame.
     * @param textures The textures.
     * @param target The pixels of the image of {@link AwtBlend}, of the logical frame size, premultiplied.
     */
    void copy(RenderCommand command, AffineTransform transform, AwtTextures textures, int[] target)
    {
        if (prepare(command, transform, textures))
        {
            final int texture = command.getTexture();
            final int textureWidth = textures.getWidth(texture);
            final int argb = command.getTint();
            final boolean tinted = (argb & RGB) != RGB;
            if (tinted)
            {
                selectTint(argb);
            }
            texels = textures.getPixels(texture);
            if (isUpright(command))
            {
                copyUpright(textureWidth, target, tinted);
            }
            else
            {
                copyRotated(textureWidth, target, tinted);
            }
            texels = null;
        }
    }

    /**
     * Maps the entry to the frame and, when it is not rotated, computes the texel column of each pixel column it
     * covers: an entry at its own size placed on the whole pixel nearest to its translation, as Java2D copies it.
     *
     * @param command The entry.
     * @param transform The transform of its colors, from its source rectangle to the frame.
     * @param textures The textures.
     * @return {@code true} if it may cover a pixel, the columns of an upright one from {@link #first} in
     *         {@link #columns}.
     */
    private boolean prepare(RenderCommand command, AffineTransform transform, AwtTextures textures)
    {
        final AffineTransform mapped;
        if (isUnit(command))
        {
            placed.setToTranslation(Math.floor(transform.getTranslateX() + HALF),
                                    Math.floor(transform.getTranslateY() + HALF));
            mapped = placed;
        }
        else
        {
            mapped = transform;
        }
        final int texture = command.getTexture();
        final boolean prepared = sampler.prepare(command,
                                                 mapped,
                                                 textures.getWidth(texture),
                                                 textures.getHeight(texture),
                                                 width,
                                                 height);
        if (!prepared || !isUpright(command))
        {
            return prepared;
        }
        int start = sampler.getStartX();
        int end = sampler.getEndX();
        while (start < end && sampler.column(start) < 0)
        {
            start++;
        }
        while (end > start && sampler.column(end - 1) < 0)
        {
            end--;
        }
        first = start;
        count = end - start;
        for (int i = 0; i < count; i++)
        {
            columns[i] = sampler.column(start + i);
        }
        return count > 0;
    }

    /**
     * Draws the rows of the scaled entry prepared, its tint selected.
     *
     * @param textureWidth The width of its texture.
     * @param changed {@code true} if the entry has a tint or is not at full opacity.
     */
    private void drawRows(int textureWidth, boolean changed)
    {
        final int end = sampler.getEndY();
        for (int line = sampler.getStartY(); line < end; line++)
        {
            final int row = sampler.row(line);
            if (row >= 0 && changed)
            {
                drawChanged(row * textureWidth, line * width + first, count);
            }
            else if (row >= 0)
            {
                drawPlain(row * textureWidth, line * width + first, count);
            }
        }
    }

    /**
     * Draws the rows of the rotated entry prepared, its tint selected: the texels of the pixels each row covers are
     * computed into {@link #columns}, then laid as those of a scaled entry.
     *
     * @param textureWidth The width of its texture.
     * @param changed {@code true} if the entry has a tint or is not at full opacity.
     */
    private void drawRotated(int textureWidth, boolean changed)
    {
        final int end = sampler.getEndY();
        for (int line = sampler.getStartY(); line < end; line++)
        {
            if (sampler.span(line))
            {
                sampler.texels(line, columns, textureWidth);
                final int start = sampler.getSpanStart();
                final int length = sampler.getSpanEnd() - start;
                if (changed)
                {
                    drawChanged(0, line * width + start, length);
                }
                else
                {
                    drawPlain(0, line * width + start, length);
                }
            }
        }
    }

    /**
     * Copies the rows of the upright entry prepared into a premultiplied image, its tint selected.
     *
     * @param textureWidth The width of its texture.
     * @param target The pixels of the image.
     * @param tinted {@code true} if the entry has a tint.
     */
    private void copyUpright(int textureWidth, int[] target, boolean tinted)
    {
        final int end = sampler.getEndY();
        for (int line = sampler.getStartY(); line < end; line++)
        {
            final int row = sampler.row(line);
            if (row >= 0)
            {
                copyRow(row * textureWidth, line * width + first, count, target, tinted);
            }
        }
    }

    /**
     * Copies the rows of the rotated entry prepared into a premultiplied image, its tint selected: the texels of the
     * pixels each row covers are computed into {@link #columns} first.
     *
     * @param textureWidth The width of its texture.
     * @param target The pixels of the image.
     * @param tinted {@code true} if the entry has a tint.
     */
    private void copyRotated(int textureWidth, int[] target, boolean tinted)
    {
        final int end = sampler.getEndY();
        for (int line = sampler.getStartY(); line < end; line++)
        {
            if (sampler.span(line))
            {
                sampler.texels(line, columns, textureWidth);
                final int start = sampler.getSpanStart();
                copyRow(0, line * width + start, sampler.getSpanEnd() - start, target, tinted);
            }
        }
    }

    /**
     * Draws the rows of the entry at its own size prepared, its tint selected: its texel columns follow each other.
     *
     * @param textureWidth The width of its texture.
     * @param tinted {@code true} if the entry has a tint.
     */
    private void copyRows(int textureWidth, boolean tinted)
    {
        final int start = columns[0];
        final boolean changed = tinted || extra < CHANNEL;
        final int end = sampler.getEndY();
        for (int line = sampler.getStartY(); line < end; line++)
        {
            final int row = sampler.row(line);
            if (row >= 0 && changed)
            {
                copyChanged(row * textureWidth + start, line * width + first, tinted);
            }
            else if (row >= 0)
            {
                copyPlain(row * textureWidth + start, line * width + first);
            }
        }
    }

    /**
     * Draws a row of an entry at its own size without tint, at full opacity: an opaque texel is written, a transparent
     * one skipped and a translucent one laid over the frame.
     *
     * @param texel The index of the first texel in the texture.
     * @param target The index of the first pixel in the frame.
     */
    private void copyPlain(int texel, int target)
    {
        final int[] source = texels;
        final int[] pixels = frame;
        final int length = count;
        int i = 0;
        while (i < length)
        {
            final int color = source[texel + i];
            final int alpha = color >>> ALPHA_SHIFT;
            if (alpha == CHANNEL)
            {
                int run = i + 1;
                while (run < length && source[texel + run] >>> ALPHA_SHIFT == CHANNEL)
                {
                    run++;
                }
                System.arraycopy(source, texel + i, pixels, target + i, run - i);
                i = run;
            }
            else
            {
                if (alpha != 0)
                {
                    pixels[target + i] = mix(pixels[target + i], color, alpha);
                }
                i++;
            }
        }
    }

    /**
     * Draws a row of an entry at its own size with a tint or an opacity: a run of equal texels is laid at once, the
     * others one by one, by stretches, so that a row without run costs one look for them per stretch.
     *
     * @param texel The index of the first texel in the texture.
     * @param target The index of the first pixel in the frame.
     * @param tinted {@code true} if the entry has a tint.
     */
    private void copyChanged(int texel, int target, boolean tinted)
    {
        final int[] source = texels;
        final int length = count;
        int i = 0;
        while (i < length)
        {
            final int color = source[texel + i];
            final int last = i + RUN - 1;
            int end;
            if (last >= length || source[texel + last] != color)
            {
                end = Math.min(length, i + STRETCH);
                copyTexels(texel + i, target + i, end - i, tinted);
            }
            else
            {
                end = i + 1;
                while (end < length && source[texel + end] == color)
                {
                    end++;
                }
                layEqual(target + i, target + end, color, tinted);
            }
            i = end;
        }
    }

    /**
     * Lays a run of equal texels of a row of an entry at its own size: the texel is tinted when the entry is and
     * multiplied by the opacity once, then laid over each pixel; nothing is drawn for a transparent one.
     *
     * @param from The index of the first pixel in the frame.
     * @param to The index after the last pixel in the frame.
     * @param color The texel of the run.
     * @param tinted {@code true} if the entry has a tint.
     */
    private void layEqual(int from, int to, int color, boolean tinted)
    {
        final int covered = multiply(extra, color >>> ALPHA_SHIFT);
        if (covered != 0)
        {
            final int colors = tinted ? tint(color) : color;
            layRun(from,
                   to,
                   multiplyPair(colors & PAIR, covered),
                   multiply(colors >> GREEN_SHIFT & CHANNEL, covered),
                   CHANNEL - covered);
        }
    }

    /**
     * Draws texels of a row of an entry at its own size with a tint or an opacity: each one that is not transparent is
     * tinted when the entry is, then laid over the frame with the opacity of the entry.
     *
     * @param texel The index of the first texel in the texture.
     * @param target The index of the first pixel in the frame.
     * @param length The number of texels.
     * @param tinted {@code true} if the entry has a tint.
     */
    private void copyTexels(int texel, int target, int length, boolean tinted)
    {
        final int[] source = texels;
        final int[] pixels = frame;
        final int opacity = extra;
        for (int i = 0; i < length; i++)
        {
            final int color = source[texel + i];
            final int alpha = color >>> ALPHA_SHIFT;
            if (alpha != 0)
            {
                final int colors = tinted ? tint(color) : color;
                final int covered = alpha == CHANNEL ? opacity : multiply(opacity, alpha);
                if (covered == CHANNEL)
                {
                    pixels[target + i] = colors;
                }
                else if (covered != 0)
                {
                    pixels[target + i] = mix(pixels[target + i], colors, covered);
                }
            }
        }
    }

    /**
     * Lays one color over pixels of a row of the frame, its part of each pixel already multiplied: what is left for a
     * pixel is the part of the frame it keeps, in a loop the just-in-time compiler can vectorize.
     *
     * @param start The index of the first pixel in the frame.
     * @param end The index after the last pixel.
     * @param pair The red and blue channels to add to those kept, in their bits of a pixel.
     * @param level The green channel to add to the one kept.
     * @param kept The part of the frame kept, in {@code [0, 254]}.
     */
    private void layRun(int start, int end, int pair, int level, int kept)
    {
        final int[] pixels = frame;
        for (int i = start; i < end; i++)
        {
            final int color = pixels[i];
            pixels[i] = pair + multiplyPair(color & PAIR, kept)
                        | level + multiply(color >> GREEN_SHIFT & CHANNEL, kept) << GREEN_SHIFT;
        }
    }

    /**
     * Selects the rows of the products of the channels of a tint, filled at their first use.
     *
     * @param argb The tint.
     */
    private void selectTint(int argb)
    {
        red = row(argb >> RED_SHIFT & CHANNEL);
        green = row(argb >> GREEN_SHIFT & CHANNEL);
        blue = row(argb & CHANNEL);
    }

    /**
     * Returns the colors of a texel multiplied by the tint selected, each channel truncated.
     *
     * @param color The texel.
     * @return Its color channels tinted, its highest byte {@code 0}.
     */
    private int tint(int color)
    {
        final byte[] table = products;
        final int tintedRed = table[red + (color >> RED_SHIFT & CHANNEL)] & CHANNEL;
        final int tintedGreen = table[green + (color >> GREEN_SHIFT & CHANNEL)] & CHANNEL;
        final int tintedBlue = table[blue + (color & CHANNEL)] & CHANNEL;
        return tintedRed << RED_SHIFT | tintedGreen << GREEN_SHIFT | tintedBlue;
    }

    /**
     * Copies a row of an entry into a premultiplied image: each texel tinted when the entry is, premultiplied by its
     * alpha, a transparent one as {@code 0}.
     *
     * @param base The index of the first texel of the texel row in the texture, added to each index of
     *            {@link #columns}.
     * @param target The index of the first pixel in the image.
     * @param length The number of pixels of the row.
     * @param pixels The pixels of the image.
     * @param tinted {@code true} if the entry has a tint.
     */
    private void copyRow(int base, int target, int length, int[] pixels, boolean tinted)
    {
        final int[] source = texels;
        final int[] map = columns;
        for (int i = 0; i < length; i++)
        {
            final int color = source[base + map[i]];
            final int alpha = color >>> ALPHA_SHIFT;
            if (alpha == 0)
            {
                pixels[target + i] = 0;
            }
            else
            {
                final int colors = tinted ? tint(color) : color & RGB;
                pixels[target + i] = alpha << ALPHA_SHIFT | premultiply(colors, alpha);
            }
        }
    }

    /**
     * Returns the index of the row of a tint channel in the products, filled at its first use.
     *
     * @param tint The tint channel, in {@code [0, 255]}.
     * @return The index of its row: the product of a channel is at this index plus the channel.
     */
    private int row(int tint)
    {
        if (products == null)
        {
            products = new byte[CHANNEL_VALUES * CHANNEL_VALUES];
        }
        final int index = tint * CHANNEL_VALUES;
        if (!filled[tint])
        {
            final double scale = (float) (tint / CHANNEL_MAX);
            for (int channel = 0; channel < CHANNEL_VALUES; channel++)
            {
                products[index + channel] = (byte) (int) (channel * scale);
            }
            filled[tint] = true;
        }
        return index;
    }

    /**
     * Draws a row of an entry without tint, at full opacity: an opaque texel is written, a transparent one skipped
     * and a translucent one laid over the frame.
     *
     * @param base The index of the first texel of the texel row in the texture, added to each index of
     *            {@link #columns}.
     * @param target The index of the first pixel in the frame.
     * @param length The number of pixels of the row.
     */
    private void drawPlain(int base, int target, int length)
    {
        final int[] source = texels;
        final int[] map = columns;
        final int[] pixels = frame;
        for (int i = 0; i < length; i++)
        {
            final int color = source[base + map[i]];
            final int alpha = color >>> ALPHA_SHIFT;
            if (alpha == CHANNEL)
            {
                pixels[target + i] = color;
            }
            else if (alpha != 0)
            {
                pixels[target + i] = over(pixels[target + i], color, alpha, CHANNEL);
            }
        }
    }

    /**
     * Draws a row of an entry with a tint or an opacity: a run of equal texels, such as those of a picture scaled up,
     * is laid at once, the others one by one, by stretches, as {@link #copyChanged(int, int, boolean)} does.
     *
     * @param base The index of the first texel of the texel row in the texture, added to each index of
     *            {@link #columns}.
     * @param target The index of the first pixel in the frame.
     * @param length The number of pixels of the row.
     */
    private void drawChanged(int base, int target, int length)
    {
        final int[] source = texels;
        final int[] map = columns;
        int i = 0;
        while (i < length)
        {
            final int color = source[base + map[i]];
            final int last = i + RUN - 1;
            int end;
            if (last >= length || source[base + map[last]] != color)
            {
                end = Math.min(length, i + STRETCH);
                drawTexels(base, target, i, end);
            }
            else
            {
                end = i + 1;
                while (end < length && source[base + map[end]] == color)
                {
                    end++;
                }
                final int alpha = color >>> ALPHA_SHIFT;
                final int covered = multiply(extra, alpha);
                if (covered != 0)
                {
                    final int colors = premultiply(tint(color), alpha);
                    layRun(target + i,
                           target + end,
                           multiplyPair(colors & PAIR, extra),
                           multiply(colors >> GREEN_SHIFT & CHANNEL, extra),
                           CHANNEL - covered);
                }
            }
            i = end;
        }
    }

    /**
     * Draws pixels of a row of an entry with a tint or an opacity: each texel that is not transparent is tinted, then
     * laid over the frame with the opacity of the entry.
     *
     * @param base The index of the first texel of the texel row in the texture, added to each index of
     *            {@link #columns}.
     * @param target The index of the first pixel of the row in the frame.
     * @param start The first pixel drawn, from that one.
     * @param end The pixel after the last one drawn, from that one.
     */
    private void drawTexels(int base, int target, int start, int end)
    {
        final int[] source = texels;
        final int[] map = columns;
        final int[] pixels = frame;
        final boolean opaque = extra == CHANNEL;
        for (int i = start; i < end; i++)
        {
            final int color = source[base + map[i]];
            final int alpha = color >>> ALPHA_SHIFT;
            if (alpha != 0)
            {
                final int tinted = tint(color);
                if (opaque && alpha == CHANNEL)
                {
                    pixels[target + i] = tinted;
                }
                else
                {
                    pixels[target + i] = over(pixels[target + i], tinted, alpha, extra);
                }
            }
        }
    }
}
