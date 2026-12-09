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
 * Drawing of the scaled entries of the AWT renderer, by a loop over the pixels of the frame (ADR-0253, REQ-DEPTH-005,
 * REQ-RT-006).
 *
 * <p>
 * It draws the entries that are not rotated, in the {@link BlendMode#NORMAL} mode, with a scale other than {@code 1}
 * on an axis: scaled up or down, mirrored or flipped, with or without a tint and an opacity. Such an entry was drawn
 * by Java2D, which allocates about 350 bytes for each one, at each frame; this loop allocates nothing. The other
 * entries stay with Java2D: the unscaled ones, which it draws without allocating, the rotated ones and those of
 * another blend mode.
 * </p>
 *
 * <p>
 * Pixels: the ones the entry covers inside its viewport, those whose center maps into its source rectangle inside its
 * texture, each showing the texel that holds the inverse image of its center, as {@link AwtSampler} maps them. A
 * center exactly on the boundary of two texels shows the one that starts there in the source rectangle, and a center
 * exactly on an edge of the entry is covered on the edges where its source rectangle starts. These are the pixels
 * Java2D draws, except those centers exactly on a boundary, which the fixed-point steps of Java2D give to either
 * side, and except an entry whose scaled size is within 0.0001 pixel of its source size, which Java2D draws unscaled
 * on the whole pixel nearest to its position.
 * </p>
 *
 * <p>
 * Colors: those of Java2D, by its integer formulas. The opacity of the entry, its alpha times the alpha of its tint
 * rounded to single precision, becomes {@code e = (int) (opacity * 255 + 0.5)}. A texel of alpha {@code a} and of
 * color channel {@code c}, first multiplied by the tint channel over 255 (the scale rounded to single precision) and
 * truncated, is laid over the frame channel {@code d} as {@code m(e, p) + m(255 - m(e, a), d)}, with
 * {@code p = m(a, c)} ({@code c} for an opaque texel) and {@code m(x, y)} the product {@code x * y / 255} rounded to
 * the nearest whole number; nothing is drawn where {@code m(e, a)} is {@code 0}. The highest byte of a pixel written
 * is not defined, as for every pixel of the frame, whose image has no alpha.
 * </p>
 *
 * <p>
 * The pixels of the frame are those of its image, read and written directly: the array is taken from the image at the
 * first scaled entry, after which Java2D no longer accelerates that image as a source. The texel column of each
 * pixel column of an entry is computed once, into an array of the frame width created with the frame; the products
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
     * Tells whether an entry is drawn here: not rotated, in the {@link BlendMode#NORMAL} mode, with a scale other than
     * {@code 1} on an axis, each a finite number.
     *
     * @param command The entry.
     * @return {@code true} if it is, {@code false} if it is left to Java2D.
     */
    static boolean applies(RenderCommand command)
    {
        final float scaleX = command.getScaleX();
        final float scaleY = command.getScaleY();
        final boolean unit = Float.compare(scaleX, 1.0F) == 0 && Float.compare(scaleY, 1.0F) == 0;
        final boolean finite = Float.isFinite(scaleX) && Float.isFinite(scaleY);
        final boolean upright = Float.compare(Math.abs(command.getRotation()), 0.0F) == 0;
        return !unit && finite && upright && command.getBlend() == BlendMode.NORMAL;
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

    /** Mapping of the pixels to the texels of the entry drawn. */
    private final AwtSampler sampler = new AwtSampler();
    /** Texel column of each pixel column of the entry drawn, from its first one. */
    private final int[] columns;
    /** Tint channels whose row of {@link #products} is filled. */
    private final boolean[] filled = new boolean[CHANNEL_VALUES];
    /** Logical frame width in pixels. */
    private final int width;
    /** Logical frame height in pixels. */
    private final int height;
    /** Pixels of the logical frame, {@code null} until the first scaled entry. */
    private int[] frame;
    /** Channel of a texel times a tint channel, by tint channel then by channel; {@code null} until the first tint. */
    private byte[] products;
    /** Pixels of the texture of the entry drawn. */
    private int[] texels;
    /** Opacity of the entry drawn, in {@code [0, 255]}. */
    private int extra;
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
     * Draws a scaled entry.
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
        if (extra > 0 && sampler.prepare(command, transform, textureWidth, textures.getHeight(texture), width, height))
        {
            int first = sampler.getStartX();
            int end = sampler.getEndX();
            while (first < end && sampler.column(first) < 0)
            {
                first++;
            }
            while (end > first && sampler.column(end - 1) < 0)
            {
                end--;
            }
            final int count = end - first;
            for (int i = 0; i < count; i++)
            {
                columns[i] = sampler.column(first + i);
            }
            texels = textures.getPixels(texture);
            drawRows(first, count, textureWidth, (argb & RGB) != RGB || extra < CHANNEL, argb);
            texels = null;
        }
    }

    /**
     * Draws the rows of the entry prepared.
     *
     * @param first The first pixel column.
     * @param count The number of pixel columns, their texel columns in {@link #columns}.
     * @param textureWidth The width of its texture.
     * @param changed {@code true} if the entry has a tint or is not at full opacity.
     * @param argb The tint of the entry.
     */
    private void drawRows(int first, int count, int textureWidth, boolean changed, int argb)
    {
        if (changed)
        {
            red = row(argb >> RED_SHIFT & CHANNEL);
            green = row(argb >> GREEN_SHIFT & CHANNEL);
            blue = row(argb & CHANNEL);
        }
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
     * @param count The number of pixels.
     */
    private void drawPlain(int base, int target, int count)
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
     * @param count The number of pixels.
     */
    private void drawChanged(int base, int target, int count)
    {
        final int[] source = texels;
        final int[] map = columns;
        final int[] pixels = frame;
        final byte[] table = products;
        final boolean opaque = extra == CHANNEL;
        for (int i = 0; i < count; i++)
        {
            final int color = source[base + map[i]];
            final int alpha = color >>> ALPHA_SHIFT;
            if (alpha != 0)
            {
                final int tintedRed = table[red + (color >> RED_SHIFT & CHANNEL)] & CHANNEL;
                final int tintedGreen = table[green + (color >> GREEN_SHIFT & CHANNEL)] & CHANNEL;
                final int tintedBlue = table[blue + (color & CHANNEL)] & CHANNEL;
                final int tinted = tintedRed << RED_SHIFT | tintedGreen << GREEN_SHIFT | tintedBlue;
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
