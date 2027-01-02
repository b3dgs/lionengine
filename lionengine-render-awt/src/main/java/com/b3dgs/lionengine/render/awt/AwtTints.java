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

/**
 * Texels of an entry with a tint or an opacity, gathered from its rows and laid over the frame together, for
 * {@link AwtScaled}.
 *
 * <p>
 * The texels and the frame pixels under them are copied one after the other into one array, whatever row they are on,
 * changed there by a few short loops, then the pixels are copied back to the frame. Each loop does one step for every
 * texel, without a branch, on arrays the just-in-time compiler sees as one: it makes vector instructions of them, which
 * it does not of a loop that reads a texture and writes the frame. A transparent texel goes through the same steps,
 * that leave its pixel as it was. The pixels are those the formulas of {@link AwtScaled} give one by one.
 * </p>
 *
 * <p>
 * The texels of one entry cover different pixels, so that they can be laid in any order. The arrays are created at the
 * first entry, {@value #CAPACITY} texels at most at a time; nothing is allocated after it. Runtime thread only.
 * </p>
 */
final class AwtTints
{
    /** Texels laid together at most. */
    static final int CAPACITY = 1024;
    /** Pieces of rows laid together at most. */
    private static final int MAX_PIECES = 128;
    /** Index of the frame pixels in the array. */
    private static final int PIXELS = CAPACITY;
    /** Index of the coverages in the array. */
    private static final int COVERAGES = 2 * CAPACITY;
    /** Length of the array. */
    private static final int LENGTH = 3 * CAPACITY;
    /** Maximum value of a color channel. */
    private static final int CHANNEL = 0xFF;
    /** Maximum value of a color channel. */
    private static final double CHANNEL_MAX = 255.0;
    /** Mask of the red and blue channels of a pixel. */
    private static final int PAIR = 0xFF00FF;
    /** Mask of the alpha channel. */
    private static final int ALPHA = 0xFF000000;
    /** Mask of the color channels of a pixel. */
    private static final int RGB = 0xFFFFFF;
    /** Shift of the green channel. */
    private static final int GREEN_SHIFT = 8;
    /** Shift of the red channel. */
    private static final int RED_SHIFT = 16;
    /** Shift of the alpha channel. */
    private static final int ALPHA_SHIFT = 24;
    /** Bits of the fraction of a factor. */
    private static final int FACTOR_BITS = 24;
    /** One, as a factor. */
    private static final double FACTOR_ONE = 1 << FACTOR_BITS;

    /**
     * Returns the factor of a tint channel: a channel times this factor, without its {@value #FACTOR_BITS} lowest bits,
     * is the channel times the tint over 255, this scale rounded to single precision, truncated as Java2D does.
     *
     * @param tint The tint channel, in {@code [0, 255]}.
     * @return The factor.
     */
    static int factor(int tint)
    {
        final double scale = (float) (tint / CHANNEL_MAX);
        final double factor = scale * FACTOR_ONE;
        // A whole product stays whole, or just under, as the rounded scale leaves it
        return (int) (scale * CHANNEL_MAX < tint ? Math.floor(factor) : Math.ceil(factor));
    }

    /**
     * Multiplies the color channels of a texel by the factors of a tint, each one truncated.
     *
     * @param color The texel.
     * @param red The factor of the red channel.
     * @param green The factor of the green channel.
     * @param blue The factor of the blue channel.
     * @return Its color channels tinted, its alpha unchanged.
     */
    static int tint(int color, int red, int green, int blue)
    {
        final int tintedRed = (color >> RED_SHIFT & CHANNEL) * red >>> FACTOR_BITS << RED_SHIFT;
        final int tintedGreen = (color >> GREEN_SHIFT & CHANNEL) * green >>> FACTOR_BITS << GREEN_SHIFT;
        final int tintedBlue = (color & CHANNEL) * blue >>> FACTOR_BITS;
        return (color & ALPHA) + tintedRed + tintedGreen + tintedBlue;
    }

    /**
     * Multiplies the color channels of a pixel by a value, each product over 255 rounded.
     *
     * @param color The pixel, its highest byte not read.
     * @param value The value, in {@code [0, 255]}.
     * @return The products, the highest byte {@code 0}.
     */
    private static int multiply(int color, int value)
    {
        return AwtScaled.multiplyPair(color & PAIR, value)
               | AwtScaled.multiply(color >> GREEN_SHIFT & CHANNEL, value) << GREEN_SHIFT;
    }

    /**
     * Tints the texels.
     *
     * @param values The array.
     * @param length The number of texels.
     * @param red The factor of the red channel.
     * @param green The factor of the green channel.
     * @param blue The factor of the blue channel.
     */
    private static void tintAll(int[] values, int length, int red, int green, int blue)
    {
        for (int i = 0; i < length; i++)
        {
            values[i] = tint(values[i], red, green, blue);
        }
    }

    /**
     * Computes the coverage of each texel: its alpha times the opacity of the entry.
     *
     * @param values The array.
     * @param length The number of texels.
     * @param opacity The opacity of the entry, in {@code [1, 255]}.
     */
    private static void cover(int[] values, int length, int opacity)
    {
        for (int i = 0; i < length; i++)
        {
            values[i + COVERAGES] = AwtScaled.multiply(opacity, values[i] >>> ALPHA_SHIFT);
        }
    }

    /**
     * Multiplies the channels of each texel by its coverage, as Java2D does for an image copied at its own size.
     *
     * @param values The array.
     * @param length The number of texels.
     */
    private static void multiplyCoverage(int[] values, int length)
    {
        for (int i = 0; i < length; i++)
        {
            values[i] = multiply(values[i], values[i + COVERAGES]);
        }
    }

    /**
     * Multiplies the channels of each texel by its alpha, the first step of Java2D for a scaled image.
     *
     * @param values The array.
     * @param length The number of texels.
     */
    private static void multiplyAlpha(int[] values, int length)
    {
        for (int i = 0; i < length; i++)
        {
            values[i] = multiply(values[i], values[i] >>> ALPHA_SHIFT);
        }
    }

    /**
     * Multiplies the channels of each texel by the opacity of the entry, the second step of Java2D for a scaled image.
     *
     * @param values The array.
     * @param length The number of texels.
     * @param opacity The opacity of the entry, in {@code [1, 255]}.
     */
    private static void multiplyOpacity(int[] values, int length, int opacity)
    {
        for (int i = 0; i < length; i++)
        {
            values[i] = multiply(values[i], opacity);
        }
    }

    /**
     * Adds to each multiplied texel the part of the frame pixel that its coverage leaves.
     *
     * @param values The array.
     * @param length The number of texels.
     */
    private static void lay(int[] values, int length)
    {
        for (int i = 0; i < length; i++)
        {
            values[i + PIXELS] = values[i] + multiply(values[i + PIXELS], CHANNEL - values[i + COVERAGES]);
        }
    }

    /** The texels, then the frame pixels under them, then their coverages; {@code null} until the first entry. */
    private int[] values;
    /** Index in the frame of the first pixel of each piece of a row. */
    private int[] starts;
    /** Number of pixels of each piece of a row. */
    private int[] lengths;
    /** Number of pieces gathered. */
    private int pieces;
    /** Number of texels gathered. */
    private int count;
    /** Pixels of the frame. */
    private int[] frame;
    /** Opacity of the entry, in {@code [1, 255]}. */
    private int opacity;
    /** Color channels of the tint selected, whose factors are known; negative before the first one. */
    private int selected = -1;
    /** Factor of the red channel. */
    private int red;
    /** Factor of the green channel. */
    private int green;
    /** Factor of the blue channel. */
    private int blue;

    /**
     * Creates the gathering of the texels.
     */
    AwtTints()
    {
        super();
    }

    /**
     * Starts an entry.
     *
     * @param pixels The pixels of the frame.
     * @param argb The tint of the entry, its alpha not read.
     * @param extra The opacity of the entry, that of its tint included, in {@code [1, 255]}.
     */
    void start(int[] pixels, int argb, int extra)
    {
        if (values == null)
        {
            values = new int[LENGTH];
            starts = new int[MAX_PIECES];
            lengths = new int[MAX_PIECES];
        }
        frame = pixels;
        opacity = extra;
        select(argb);
    }

    /**
     * Selects a tint for {@link #tint(int)}.
     *
     * @param argb The tint, its alpha not read.
     */
    void select(int argb)
    {
        final int colors = argb & RGB;
        if (colors != selected)
        {
            selected = colors;
            red = factor(colors >> RED_SHIFT);
            green = factor(colors >> GREEN_SHIFT & CHANNEL);
            blue = factor(colors & CHANNEL);
        }
    }

    /**
     * Returns the colors of a texel multiplied by the tint selected.
     *
     * @param color The texel.
     * @return Its color channels tinted, its alpha unchanged.
     */
    int tint(int color)
    {
        return tint(color, red, green, blue);
    }

    /**
     * Adds texels that follow each other, laid as those of an entry at its own size.
     *
     * @param texels The pixels of the texture.
     * @param texel The index of the first texel.
     * @param target The index in the frame of the pixel of the first one.
     * @param length The number of texels, in {@code [1, CAPACITY]}.
     */
    void addUnit(int[] texels, int texel, int target, int length)
    {
        if (!fits(length))
        {
            finishUnit();
        }
        System.arraycopy(texels, texel, values, count, length);
        addPixels(target, length);
    }

    /**
     * Adds texels found by their index, laid as those of a scaled entry.
     *
     * @param texels The pixels of the texture.
     * @param base The index added to each index of a texel.
     * @param map The indices of the texels.
     * @param start The position of the first index.
     * @param target The index in the frame of the pixel of the first texel.
     * @param length The number of texels, in {@code [1, CAPACITY]}.
     */
    void addScaled(int[] texels, int base, int[] map, int start, int target, int length)
    {
        if (!fits(length))
        {
            finishScaled();
        }
        final int[] gathered = values;
        final int index = count;
        for (int i = 0; i < length; i++)
        {
            gathered[index + i] = texels[base + map[start + i]];
        }
        addPixels(target, length);
    }

    /**
     * Lays the texels added and not laid yet, those of an entry at its own size.
     */
    void finishUnit()
    {
        if (count > 0)
        {
            change();
            multiplyCoverage(values, count);
            write();
        }
    }

    /**
     * Lays the texels added and not laid yet, those of a scaled entry.
     */
    void finishScaled()
    {
        if (count > 0)
        {
            change();
            multiplyAlpha(values, count);
            multiplyOpacity(values, count, opacity);
            write();
        }
    }

    /**
     * Tells whether a piece of a row can be added to those gathered.
     *
     * @param length The number of its texels.
     * @return {@code true} if it can.
     */
    private boolean fits(int length)
    {
        return count + length <= CAPACITY && pieces < MAX_PIECES;
    }

    /**
     * Copies the frame pixels under the texels just added, and records their piece of a row: the one before, continued,
     * when they follow it.
     *
     * @param target The index of the first pixel in the frame.
     * @param length The number of pixels.
     */
    private void addPixels(int target, int length)
    {
        System.arraycopy(frame, target, values, PIXELS + count, length);
        count += length;
        final int last = pieces - 1;
        if (last >= 0 && starts[last] + lengths[last] == target)
        {
            lengths[last] += length;
        }
        else
        {
            starts[pieces] = target;
            lengths[pieces] = length;
            pieces++;
        }
    }

    /**
     * Computes the coverage of the texels gathered, and tints them if the entry has a tint.
     */
    private void change()
    {
        cover(values, count, opacity);
        if (selected != RGB)
        {
            tintAll(values, count, red, green, blue);
        }
    }

    /**
     * Lays the texels gathered, multiplied, over their pixels, copies these to the frame and forgets them.
     */
    private void write()
    {
        lay(values, count);
        int index = PIXELS;
        for (int i = 0; i < pieces; i++)
        {
            System.arraycopy(values, index, frame, starts[i], lengths[i]);
            index += lengths[i];
        }
        pieces = 0;
        count = 0;
    }
}
