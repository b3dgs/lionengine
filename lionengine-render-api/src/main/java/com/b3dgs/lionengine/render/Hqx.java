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
 * The {@code HQ2X} and {@code HQ3X} pixel-art scalers of hqx (Maxim Stepin), on the CPU: each source pixel becomes a
 * block of {@code scale} by {@code scale} target pixels, blended from the pixel and its eight neighbours (ADR-0025,
 * ADR-0168, ADR-0169, ADR-0567, REQ-FILTER-001, REQ-FILTER-004).
 *
 * <p>
 * The neighbours {@code w1} to {@code w9} are read row by row from the top-left, {@code w5} being the pixel; beyond an
 * edge of the source, a neighbour is the nearest pixel of the source (the coordinates are clamped). Each color is
 * turned into YUV: {@code Y = 0.299 R + 0.587 G + 0.114 B}, {@code U = -0.169 R - 0.331 G + 0.5 B + 128},
 * {@code V = 0.5 R - 0.419 G - 0.081 B + 128}, each computed in {@code double} and truncated toward zero. Two colors
 * are distant when their {@code Y} differ by more than {@value #THRESHOLD_Y}, their {@code U} by more than
 * {@value #THRESHOLD_U} or their {@code V} by more than {@value #THRESHOLD_V}: fixed thresholds of the reference, which
 * a game does not change. The pattern has the bit {@code i} (from {@code 0}) set when the {@code i}-th neighbour other
 * than {@code w5} differs from it and is distant from it. The edge state has the bit {@code 0} set when {@code w2} and
 * {@code w6} are distant, {@code 1} for {@code w6} and {@code w8}, {@code 2} for {@code w8} and {@code w4}, {@code 3}
 * for {@code w4} and {@code w2}. The pattern, the edge state and the target pixel select a rule, given by
 * {@link HqxRules}: up to three neighbours and their weights, in sixteenths, whose sum is {@code 16}. Each channel of
 * the target pixel, alpha included, is the weighted sum of the channels of the neighbours divided by {@code 16} and
 * rounded down, as the reference does.
 * </p>
 *
 * <p>
 * A rule, as {@link #getRule(int, int, int)} returns it, packs three slots in its bits {@code 0-7}, {@code 8-15} and
 * {@code 16-23}; a slot is {@code neighbour * 17 + weight}, {@code neighbour} from {@code 0} ({@code w1}) to {@code 8}
 * ({@code w9}); an unused slot is the center {@code 4} with a weight of {@code 0}. The GPU form of the scaler reads the
 * rules from a lookup texture of these values (ADR-0169).
 * </p>
 *
 * <p>
 * Buffers are packed {@code 0xAARRGGBB}, as {@link CpuFilter} states. The YUV values of the source are kept in a buffer
 * created at the first call and again when a larger source comes; a call allocates nothing otherwise. Thread: one
 * thread at a time, not thread-safe.
 * </p>
 *
 * @since 11.0.0
 */
public final class Hqx implements CpuFilter
{
    /** Number of patterns: one bit per neighbour. */
    public static final int PATTERNS = 256;
    /** Number of edge states: one bit per pair of side neighbours. */
    public static final int EDGE_STATES = 16;
    /** Base of a slot of a rule: {@code neighbour * SLOT_BASE + weight}. */
    public static final int SLOT_BASE = 17;
    /** Index of the center among the neighbours {@code 0} to {@code 8}. */
    public static final int CENTER = 4;
    /** Smallest scale: {@code HQ2X}. */
    public static final int MIN_SCALE = 2;
    /** Largest scale: {@code HQ3X}. */
    public static final int MAX_SCALE = 3;
    /** Largest difference of {@code Y} of two close colors (the reference {@code trY}). */
    static final int THRESHOLD_Y = 48;
    /** Largest difference of {@code U} of two close colors (the reference {@code trU}). */
    static final int THRESHOLD_U = 7;
    /** Largest difference of {@code V} of two close colors (the reference {@code trV}). */
    static final int THRESHOLD_V = 6;
    /** Weight of red in {@code Y}. */
    private static final double Y_RED = 0.299;
    /** Weight of green in {@code Y}. */
    private static final double Y_GREEN = 0.587;
    /** Weight of blue in {@code Y}. */
    private static final double Y_BLUE = 0.114;
    /** Weight of red in {@code U}. */
    private static final double U_RED = -0.169;
    /** Weight of green in {@code U}, subtracted. */
    private static final double U_GREEN = 0.331;
    /** Weight of blue in {@code U} and of red in {@code V}. */
    private static final double HALF = 0.5;
    /** Weight of green in {@code V}, subtracted. */
    private static final double V_GREEN = 0.419;
    /** Weight of blue in {@code V}, subtracted. */
    private static final double V_BLUE = 0.081;
    /** Offset of {@code U} and {@code V}. */
    private static final int CHROMA_OFFSET = 128;
    /** Shift of red, and of {@code Y} in a packed YUV value. */
    private static final int RED_SHIFT = 16;
    /** Shift of alpha. */
    private static final int ALPHA_SHIFT = 24;
    /** Red and blue channels. */
    private static final int RED_BLUE = 0x00FF00FF;
    /** Green channel. */
    private static final int GREEN = 0x0000FF00;
    /** Shift of the division by the sum of the weights, {@code 16}. */
    private static final int WEIGHT_SHIFT = 4;
    /** Number of neighbours, the center included. */
    private static final int NEIGHBOURS = 9;
    /** Number of slots of a rule. */
    private static final int SLOTS = 3;
    /** Neighbour of each slot value. */
    private static final int[] NEIGHBOUR = new int[PATTERNS];
    /** Weight of each slot value. */
    private static final int[] WEIGHT = new int[PATTERNS];
    /** Neighbours of each edge: {@code w2}, {@code w6}, {@code w8}, {@code w4}, then {@code w2} again. */
    private static final int[] EDGE_NEIGHBOURS =
    {
        1, 5, 7, 3, 1
    };

    static
    {
        for (int i = 0; i < PATTERNS; i++)
        {
            NEIGHBOUR[i] = i / SLOT_BASE;
            WEIGHT[i] = i % SLOT_BASE;
        }
    }

    /**
     * Converts a color into YUV, as the reference does.
     *
     * @param color The color, {@code 0xAARRGGBB}; the alpha is ignored.
     * @return {@code Y << 16 | U << 8 | V}.
     */
    static int toYuv(int color)
    {
        final int red = color >> RED_SHIFT & 0xFF;
        final int green = color >> Byte.SIZE & 0xFF;
        final int blue = color & 0xFF;
        final int y = (int) (Y_RED * red + Y_GREEN * green + Y_BLUE * blue);
        final int u = (int) (U_RED * red - U_GREEN * green + HALF * blue) + CHROMA_OFFSET;
        final int v = (int) (HALF * red - V_GREEN * green - V_BLUE * blue) + CHROMA_OFFSET;
        return y << RED_SHIFT | u << Byte.SIZE | v;
    }

    /**
     * Tells whether two YUV values are distant.
     *
     * @param first The first value, as {@link #toYuv(int)} gives it.
     * @param second The second value.
     * @return {@code true} if one of their components differs by more than its threshold.
     */
    static boolean isDistant(int first, int second)
    {
        final int y = Math.abs((first >> RED_SHIFT) - (second >> RED_SHIFT));
        final int u = Math.abs((first >> Byte.SIZE & 0xFF) - (second >> Byte.SIZE & 0xFF));
        final int v = Math.abs((first & 0xFF) - (second & 0xFF));
        return y > THRESHOLD_Y || u > THRESHOLD_U || v > THRESHOLD_V;
    }

    /**
     * Tells whether a value is in a range from {@code 0}.
     *
     * @param value The value.
     * @param count The size of the range.
     * @return {@code true} if {@code 0 <= value < count}.
     */
    private static boolean isIn(int value, int count)
    {
        return value >= 0 && value < count;
    }

    /**
     * Returns the scale of hqx a scaling filter is drawn with at a presentation scale (ADR-0169): {@code HQ3X} at a
     * scale of 3 or more on both axes is drawn by {@code HQ3X}, between 2 and 3 by {@code HQ2X}; {@code HQ2X} at 2 or
     * more by {@code HQ2X}; below 2, and for every other filter, the frame is drawn as {@link OutputFilter#NONE}.
     *
     * @param filter The scaling filter (never {@code null}).
     * @param scaleX The horizontal presentation scale.
     * @param scaleY The vertical presentation scale.
     * @return {@value #MAX_SCALE}, {@value #MIN_SCALE}, or {@code 0} when no hqx scaler applies.
     */
    public static int scaleOf(OutputFilter filter, double scaleX, double scaleY)
    {
        final double scale = Math.min(scaleX, scaleY);
        final int drawn;
        if (OutputFilter.HQ3X.equals(filter) && scale >= MAX_SCALE)
        {
            drawn = MAX_SCALE;
        }
        else if (isHqx(filter) && scale >= MIN_SCALE)
        {
            drawn = MIN_SCALE;
        }
        else
        {
            drawn = 0;
        }
        return drawn;
    }

    /**
     * Tells whether a filter is {@code HQ2X} or {@code HQ3X}.
     *
     * @param filter The filter.
     * @return {@code true} for {@link OutputFilter#HQ2X} and {@link OutputFilter#HQ3X}.
     */
    public static boolean isHqx(OutputFilter filter)
    {
        return OutputFilter.HQ2X.equals(filter) || OutputFilter.HQ3X.equals(filter);
    }

    /** Scale of the scaler. */
    private final int scale;
    /** Rules of the scale. */
    private final int[] rules;
    /** Colors of the neighbours of the current pixel. */
    private final int[] colors = new int[NEIGHBOURS];
    /** YUV values of the neighbours of the current pixel. */
    private final int[] yuv = new int[NEIGHBOURS];
    /** YUV values of the source, {@code null} before the first call. */
    private int[] sourceYuv;

    /**
     * Creates a scaler.
     *
     * @param scale The scale: {@value #MIN_SCALE} for {@code HQ2X}, {@value #MAX_SCALE} for {@code HQ3X}.
     * @param rules The rules, read here once (never {@code null}).
     * @throws IllegalArgumentException If the scale is neither, or {@code rules} is {@code null}.
     */
    public Hqx(int scale, HqxRules rules)
    {
        if (scale < MIN_SCALE || scale > MAX_SCALE)
        {
            throw new IllegalArgumentException("Invalid hqx scale: " + scale);
        }
        Checks.notNull(rules, "Hqx rules");
        this.scale = scale;
        final int pixels = scale * scale;
        this.rules = new int[PATTERNS * EDGE_STATES * pixels];
        for (int i = 0; i < this.rules.length; i++)
        {
            final int block = i / pixels;
            this.rules[i] = rules.getRule(scale, block / EDGE_STATES, block % EDGE_STATES, i % pixels);
        }
    }

    /**
     * Returns the scale.
     *
     * @return {@value #MIN_SCALE} or {@value #MAX_SCALE}.
     */
    public int getScale()
    {
        return scale;
    }

    /**
     * Returns a rule.
     *
     * @param pattern The pattern, from {@code 0} to {@value #PATTERNS} excluded.
     * @param edges The edge state, from {@code 0} to {@value #EDGE_STATES} excluded.
     * @param pixel The target pixel of the block, {@code row * scale + column}, from the top-left.
     * @return The rule, three slots packed as the class description states.
     * @throws IllegalArgumentException If an argument is out of its range.
     */
    public int getRule(int pattern, int edges, int pixel)
    {
        final int pixels = scale * scale;
        if (!isIn(pattern, PATTERNS) || !isIn(edges, EDGE_STATES) || !isIn(pixel, pixels))
        {
            throw new IllegalArgumentException("Invalid hqx rule: " + pattern + ' ' + edges + ' ' + pixel);
        }
        return rules[(pattern * EDGE_STATES + edges) * pixels + pixel];
    }

    /**
     * Computes the pattern of the current neighbours.
     *
     * @return The pattern.
     */
    int getPattern()
    {
        int pattern = 0;
        int bit = 1;
        for (int i = 0; i < NEIGHBOURS; i++)
        {
            if (i != CENTER)
            {
                if (colors[i] != colors[CENTER] && isDistant(yuv[CENTER], yuv[i]))
                {
                    pattern |= bit;
                }
                bit <<= 1;
            }
        }
        return pattern;
    }

    /**
     * Computes the edge state of the current neighbours.
     *
     * @return The edge state.
     */
    int getEdges()
    {
        int edges = 0;
        for (int i = 0; i < EDGE_NEIGHBOURS.length - 1; i++)
        {
            if (isDistant(yuv[EDGE_NEIGHBOURS[i]], yuv[EDGE_NEIGHBOURS[i + 1]]))
            {
                edges |= 1 << i;
            }
        }
        return edges;
    }

    /**
     * Sets the current neighbours, for a test.
     *
     * @param neighbours The nine colors, {@code w1} to {@code w9}.
     */
    void setNeighbours(int[] neighbours)
    {
        for (int i = 0; i < NEIGHBOURS; i++)
        {
            colors[i] = neighbours[i];
            yuv[i] = toYuv(neighbours[i]);
        }
    }

    /**
     * Reads the neighbours of a source pixel, clamped to the source.
     *
     * @param source The source pixels.
     * @param width The source width.
     * @param height The source height.
     * @param x The column.
     * @param y The row.
     */
    private void read(int[] source, int width, int height, int x, int y)
    {
        final int left = x > 0 ? x - 1 : x;
        final int right = x < width - 1 ? x + 1 : x;
        final int above = (y > 0 ? y - 1 : y) * width;
        final int below = (y < height - 1 ? y + 1 : y) * width;
        final int row = y * width;
        set(0, source, above + left);
        set(1, source, above + x);
        set(2, source, above + right);
        set(CENTER - 1, source, row + left);
        set(CENTER, source, row + x);
        set(CENTER + 1, source, row + right);
        set(NEIGHBOURS - MAX_SCALE, source, below + left);
        set(NEIGHBOURS - 2, source, below + x);
        set(NEIGHBOURS - 1, source, below + right);
    }

    /**
     * Sets a neighbour from the source.
     *
     * @param neighbour The neighbour index.
     * @param source The source pixels.
     * @param index The index of the source pixel.
     */
    private void set(int neighbour, int[] source, int index)
    {
        colors[neighbour] = source[index];
        yuv[neighbour] = sourceYuv[index];
    }

    /**
     * Blends the current neighbours with a rule.
     *
     * @param rule The rule.
     * @return The color.
     */
    private int blend(int rule)
    {
        int alpha = 0;
        int redBlue = 0;
        int green = 0;
        for (int slot = 0; slot < SLOTS; slot++)
        {
            final int value = rule >> slot * Byte.SIZE & 0xFF;
            final int weight = WEIGHT[value];
            final int color = colors[NEIGHBOUR[value]];
            alpha += (color >>> ALPHA_SHIFT) * weight;
            redBlue += (color & RED_BLUE) * weight;
            green += (color & GREEN) * weight;
        }
        final int opaque = alpha >> WEIGHT_SHIFT << ALPHA_SHIFT;
        final int sides = redBlue >> WEIGHT_SHIFT & RED_BLUE;
        return opaque | sides | green >> WEIGHT_SHIFT & GREEN;
    }

    /**
     * Writes the block of the current pixel.
     *
     * @param target The target pixels.
     * @param targetWidth The target width.
     * @param x The source column.
     * @param y The source row.
     */
    private void write(int[] target, int targetWidth, int x, int y)
    {
        final int pixels = scale * scale;
        final int base = (getPattern() * EDGE_STATES + getEdges()) * pixels;
        int index = y * scale * targetWidth + x * scale;
        int pixel = base;
        for (int row = 0; row < scale; row++)
        {
            for (int column = 0; column < scale; column++)
            {
                target[index + column] = blend(rules[pixel]);
                pixel++;
            }
            index += targetWidth;
        }
    }

    /**
     * Checks the arguments of {@link #apply(int[], int, int, int[], int, int)}.
     *
     * @param source The source pixels.
     * @param sourceWidth The source width.
     * @param sourceHeight The source height.
     * @param target The target pixels.
     * @param targetWidth The target width.
     * @param targetHeight The target height.
     * @throws IllegalArgumentException If the target is not {@link #getScale()} times the source on each axis, or a
     *             buffer is smaller than its size.
     */
    private void check(int[] source, int sourceWidth, int sourceHeight, int[] target, int targetWidth, int targetHeight)
    {
        final boolean scaled = targetWidth == scale * sourceWidth && targetHeight == scale * sourceHeight;
        final boolean fits = source.length >= sourceWidth * sourceHeight && target.length >= targetWidth * targetHeight;
        if (sourceWidth < 1 || sourceHeight < 1 || !scaled || !fits)
        {
            throw new IllegalArgumentException("Hqx needs a target " + scale + " times the source: " + sourceWidth
                                               + 'x' + sourceHeight + " to " + targetWidth + 'x' + targetHeight);
        }
    }

    /**
     * {@inheritDoc}
     *
     * @throws IllegalArgumentException If the target is not {@link #getScale()} times the source on each axis, or a
     *             buffer is smaller than its size.
     */
    @Override
    public void apply(int[] source, int sourceWidth, int sourceHeight, int[] target, int targetWidth, int targetHeight)
    {
        final int size = sourceWidth * sourceHeight;
        check(source, sourceWidth, sourceHeight, target, targetWidth, targetHeight);
        if (sourceYuv == null || sourceYuv.length < size)
        {
            sourceYuv = new int[size];
        }
        for (int i = 0; i < size; i++)
        {
            sourceYuv[i] = toYuv(source[i]);
        }
        for (int y = 0; y < sourceHeight; y++)
        {
            for (int x = 0; x < sourceWidth; x++)
            {
                read(source, sourceWidth, sourceHeight, x, y);
                write(target, targetWidth, x, y);
            }
        }
    }
}
