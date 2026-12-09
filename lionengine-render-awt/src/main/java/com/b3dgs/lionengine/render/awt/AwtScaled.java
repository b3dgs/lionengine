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
 * Drawing of the upright entries of the AWT renderer, scaled or not, by a loop over the pixels of the frame (ADR-0253,
 * ADR-0300, REQ-DEPTH-005, REQ-PERF-001, REQ-RT-006).
 *
 * <p>
 * It draws the entries that are not rotated, in the {@link BlendMode#NORMAL} mode, with a finite scale: at their own
 * size, scaled up or down, mirrored or flipped, with or without a tint and an opacity
 * ({@link #draw(RenderCommand, AffineTransform, AwtTextures, BufferedImage)}). It also copies the entries that are not
 * rotated nor scaled in another blend mode into the image of {@link AwtBlend}, as Java2D copied them there
 * ({@link #copy(RenderCommand, AffineTransform, AwtTextures, int[])}). Java2D allocated for each such entry at each
 * frame: about 350 bytes for a scaled one, and three rectangles of 96 bytes in all for one at its own size, which only
 * the escape analysis of the just-in-time compiler removes; this loop allocates nothing. The other entries stay with
 * Java2D: the rotated ones and the scaled ones of another blend mode.
 * </p>
 *
 * <p>
 * Pixels: the ones the entry covers inside its viewport, those whose center maps into its source rectangle inside its
 * texture, each showing the texel that holds the inverse image of its center, as {@link AwtSampler} maps them. A
 * center exactly on the boundary of two texels shows the one that starts there in the source rectangle, and a center
 * exactly on an edge of the entry is covered on the edges where its source rectangle starts. These are the pixels
 * Java2D draws, except those centers exactly on a boundary, which the fixed-point steps of Java2D give to either
 * side, and except an entry whose scaled size is within 0.0001 pixel of its source size, which Java2D draws unscaled
 * on the whole pixel nearest to its position. An entry at its own size, a scale of exactly {@code 1} on both axes, is
 * placed as Java2D copies it: its translation on the frame rounded to the nearest whole pixel, a half rounded up
 * ({@code floor(t + 0.5)}), so that no pixel center is on a boundary and its pixels are those of Java2D.
 * </p>
 *
 * <p>
 * Colors: those of Java2D, by its integer formulas. The opacity of the entry, its alpha times the alpha of its tint
 * rounded to single precision, becomes {@code e = (int) (opacity * 255 + 0.5)}. A texel of alpha {@code a} and of
 * color channel {@code c}, first multiplied by the tint channel over 255 (the scale rounded to single precision) and
 * truncated, is laid over the frame channel {@code d} as {@code m(e, p) + m(255 - m(e, a), d)}, with
 * {@code p = m(a, c)} ({@code c} for an opaque texel) and {@code m(x, y)} the product {@code x * y / 255} rounded to
 * the nearest whole number; nothing is drawn where {@code m(e, a)} is {@code 0}. An entry at its own size, which
 * Java2D copies by another loop, is laid as {@code m(r, c) + m(255 - r, d)} with {@code r = m(e, a)}, and {@code c}
 * where {@code r} is 255. The highest byte of a pixel written is not defined, as for every pixel of the frame, whose
 * image has no alpha. A copy for {@link AwtBlend} writes each
 * covered pixel as Java2D writes it with the source composite on a premultiplied image: the alpha {@code a} and the
 * channels {@code m(a, c)} of the tinted texel, {@code 0} for a transparent one; the opacity is applied by
 * {@link AwtBlend}.
 * </p>
 *
 * <p>
 * The pixels of the frame are those of its image, read and written directly: the array is taken from the image at the
 * first entry drawn, after which Java2D no longer accelerates that image as a source. The texel column of each
 * pixel column of an entry is computed once, into an array of the frame width created with the frame; an entry at its
 * own size reads the texels of a row one after the other and copies each run of opaque texels at once. The products
 * of the tints are kept in a table of 64 KiB created at the first tinted or faded entry, each of its rows filled at
 * the first use of its tint channel. A frame allocates nothing. Runtime thread only.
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

    /**
     * Tells whether an entry is drawn here: not rotated, in the {@link BlendMode#NORMAL} mode, with a finite scale on
     * each axis, {@code 1} included.
     *
     * @param command The entry.
     * @return {@code true} if it is, {@code false} if it is left to Java2D.
     */
    static boolean applies(RenderCommand command)
    {
        final boolean finite = Float.isFinite(command.getScaleX()) && Float.isFinite(command.getScaleY());
        return finite && isUpright(command) && command.getBlend() == BlendMode.NORMAL;
    }

    /**
     * Tells whether an entry is copied here into the image of {@link AwtBlend}: not rotated, at its own size (a scale
     * of exactly {@code 1} on both axes), in another blend mode than {@link BlendMode#NORMAL}.
     *
     * @param command The entry.
     * @return {@code true} if it is, {@code false} if it is left to Java2D.
     */
    static boolean copies(RenderCommand command)
    {
        return isUnit(command) && isUpright(command) && command.getBlend() != BlendMode.NORMAL;
    }

    /**
     * Tells whether an entry is not rotated.
     *
     * @param command The entry.
     * @return {@code true} if its rotation is zero.
     */
    private static boolean isUpright(RenderCommand command)
    {
        return Float.compare(Math.abs(command.getRotation()), 0.0F) == 0;
    }

    /**
     * Tells whether an entry is at its own size: a scale of exactly {@code 1} on both axes.
     *
     * @param command The entry.
     * @return {@code true} if it is.
     */
    private static boolean isUnit(RenderCommand command)
    {
        return Float.compare(command.getScaleX(), 1.0F) == 0 && Float.compare(command.getScaleY(), 1.0F) == 0;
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
    /** Texel column of each pixel column of the entry drawn, from its first one. */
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
     * Draws an upright entry in the normal blend mode, scaled or not.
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
            if (tinted || extra < CHANNEL)
            {
                selectTint(argb);
            }
            if (isUnit(command))
            {
                copyRows(textureWidth, tinted);
            }
            else
            {
                drawRows(textureWidth, tinted || extra < CHANNEL);
            }
            texels = null;
        }
    }

    /**
     * Copies an entry at its own size into the image of {@link AwtBlend}, as Java2D copies it there with the source
     * composite: each pixel it covers inside its viewport becomes its tinted texel, premultiplied by its alpha.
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
            final int end = sampler.getEndY();
            for (int line = sampler.getStartY(); line < end; line++)
            {
                final int row = sampler.row(line);
                if (row >= 0)
                {
                    copyRow(row * textureWidth, line * width + first, target, tinted);
                }
            }
            texels = null;
        }
    }

    /**
     * Maps the entry to the frame and computes the texel column of each pixel column it covers: an entry at its own
     * size placed on the whole pixel nearest to its translation, as Java2D copies it.
     *
     * @param command The entry.
     * @param transform The transform of its colors, from its source rectangle to the frame.
     * @param textures The textures.
     * @return {@code true} if it may cover a pixel, its columns from {@link #first} in {@link #columns}.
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
        if (!sampler.prepare(command,
                             mapped,
                             textures.getWidth(texture),
                             textures.getHeight(texture),
                             width,
                             height))
        {
            return false;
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
                drawChanged(row * textureWidth, line * width + first);
            }
            else if (row >= 0)
            {
                drawPlain(row * textureWidth, line * width + first);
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
     * Draws a row of an entry at its own size with a tint or an opacity: each texel that is not transparent is tinted
     * when the entry is, then laid over the frame with the opacity of the entry.
     *
     * @param texel The index of the first texel in the texture.
     * @param target The index of the first pixel in the frame.
     * @param tinted {@code true} if the entry has a tint.
     */
    private void copyChanged(int texel, int target, boolean tinted)
    {
        final int[] source = texels;
        final int[] pixels = frame;
        final int opacity = extra;
        for (int i = 0; i < count; i++)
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
     * @param base The index of the first texel of the texel row in the texture.
     * @param target The index of the first pixel in the image.
     * @param pixels The pixels of the image.
     * @param tinted {@code true} if the entry has a tint.
     */
    private void copyRow(int base, int target, int[] pixels, boolean tinted)
    {
        final int[] source = texels;
        final int[] map = columns;
        for (int i = 0; i < count; i++)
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
     * @param base The index of the first texel of the texel row in the texture.
     * @param target The index of the first pixel in the frame.
     */
    private void drawPlain(int base, int target)
    {
        final int[] source = texels;
        final int[] map = columns;
        final int[] pixels = frame;
        for (int i = 0; i < count; i++)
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
     * Draws a row of an entry with a tint or an opacity: each texel that is not transparent is tinted, then laid over
     * the frame with the opacity of the entry.
     *
     * @param base The index of the first texel of the texel row in the texture.
     * @param target The index of the first pixel in the frame.
     */
    private void drawChanged(int base, int target)
    {
        final int[] source = texels;
        final int[] map = columns;
        final int[] pixels = frame;
        final boolean opaque = extra == CHANNEL;
        for (int i = 0; i < count; i++)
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
