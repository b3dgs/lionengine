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
package com.b3dgs.lionengine.audio.codec.mp3;

import java.util.Arrays;

import com.b3dgs.lionengine.Angles;

/**
 * Hybrid synthesis of a channel: from the values of a granule, by frequency, to 18 samples of each of the 32 subbands
 * (ISO/IEC 11172-3, 2.4.3.4.8 to 2.4.3.4.10). It keeps the half of the last granule that overlaps the next one.
 */
final class HybridSynthesis
{
    /** Subbands of the filter bank. */
    static final int SUBBANDS = 32;
    /** Samples of a subband in a granule. */
    static final int SLOTS = 18;

    /** Samples of a long block, overlap included. */
    private static final int LONG_SIZE = 36;
    /** Samples of a short block, overlap included. */
    private static final int SHORT_SIZE = 12;
    /** Values of a short block. */
    private static final int SHORT_VALUES = 6;
    /** Block types. */
    private static final int TYPES = 4;
    /** Block type that ends short blocks: the reverse of the one that starts them. */
    private static final int STOP = 3;
    /** Degrees of half a turn. */
    private static final double HALF_TURN = 180.0;
    /** End of the flat part of the window of a start block. */
    private static final int FLAT_END = 24;
    /** End of the slope of the window of a start block. */
    private static final int SLOPE_END = 30;
    /** Coefficients of the alias reduction, from the standard (table B.9). */
    private static final double[] ALIAS =
    {
        -0.6, -0.535, -0.33, -0.185, -0.095, -0.041, -0.0142, -0.0037
    };
    /** The windowed transform of a long block of each type: 18 factors per sample. */
    private static final double[][] LONG = createLong();
    /** The windowed transform of a short block: 6 factors per sample. */
    private static final double[] SHORT = createShort();
    /** The cosine factors of the alias reduction. */
    private static final double[] ALIAS_COS = createAlias(false);
    /** The sine factors of the alias reduction. */
    private static final double[] ALIAS_SIN = createAlias(true);

    /**
     * Creates the transforms of the long blocks.
     *
     * @return The factors by block type, none for short blocks.
     */
    private static double[][] createLong()
    {
        final double[][] factors = new double[TYPES][];
        for (int type = 0; type < TYPES; type++)
        {
            final double[] matrix = new double[LONG_SIZE * SLOTS];
            for (int i = 0; i < LONG_SIZE; i++)
            {
                final double window = type == STOP ? longWindow(1, LONG_SIZE - 1 - i) : longWindow(type, i);
                fillRow(matrix, i, SLOTS, window);
            }
            factors[type] = matrix;
        }
        return factors;
    }

    /**
     * Creates the transform of the short blocks.
     *
     * @return The factors.
     */
    private static double[] createShort()
    {
        final double[] matrix = new double[SHORT_SIZE * SHORT_VALUES];
        for (int i = 0; i < SHORT_SIZE; i++)
        {
            fillRow(matrix, i, SHORT_VALUES, sineWindow(i, SHORT_SIZE));
        }
        return matrix;
    }

    /**
     * Sets the factors of a sample.
     *
     * @param matrix The factors.
     * @param sample The sample.
     * @param values The values of a block.
     * @param window The window at the sample.
     */
    private static void fillRow(double[] matrix, int sample, int values, double window)
    {
        for (int k = 0; k < values; k++)
        {
            final int angle = (2 * sample + 1 + values) * (2 * k + 1);
            matrix[sample * values + k] = window * Angles.cos(angle * HALF_TURN / (2 * 2 * values));
        }
    }

    /**
     * Returns the window of a long block.
     *
     * @param type The block type: 0 for normal, 1 for start.
     * @param sample The sample.
     * @return The window.
     */
    private static double longWindow(int type, int sample)
    {
        final double window;
        if (type != 1 || sample < SLOTS)
        {
            window = sineWindow(sample, LONG_SIZE);
        }
        else if (sample < FLAT_END)
        {
            window = 1.0;
        }
        else
        {
            window = sample < SLOPE_END ? sineWindow(sample - SLOTS, SHORT_SIZE) : 0.0;
        }
        return window;
    }

    /**
     * Returns the sine window.
     *
     * @param sample The sample.
     * @param size The samples of the block.
     * @return The window.
     */
    private static double sineWindow(int sample, int size)
    {
        return Angles.sin((2 * sample + 1) * HALF_TURN / (2 * size));
    }

    /**
     * Creates the factors of the alias reduction.
     *
     * @param sine {@code true} for the sines, {@code false} for the cosines.
     * @return The factors.
     */
    private static double[] createAlias(boolean sine)
    {
        final double[] factors = new double[ALIAS.length];
        for (int i = 0; i < factors.length; i++)
        {
            final double cosine = 1.0 / Math.sqrt(1.0 + ALIAS[i] * ALIAS[i]);
            factors[i] = sine ? ALIAS[i] * cosine : cosine;
        }
        return factors;
    }

    /** The second half of the last blocks. */
    private final double[] overlap = new double[FrameHeader.GRANULE];
    /** The samples of a block, both halves. */
    private final double[] block = new double[LONG_SIZE];
    /** The values of a granule of short blocks, by window. */
    private final double[] ordered = new double[FrameHeader.GRANULE];

    /**
     * Creates the synthesis, silent.
     */
    HybridSynthesis()
    {
        super();
    }

    /**
     * Turns the values of a granule into the samples of the subbands.
     *
     * @param granule The side information.
     * @param sampleRate The sample rate, in Hz.
     * @param values The values, changed.
     * @param samples The samples set: 18 of each subband, one subband after the other.
     */
    void process(Granule granule, int sampleRate, double[] values, double[] samples)
    {
        final boolean isShort = granule.getBlockType() == Granule.SHORT;
        final int mixedSubbands = granule.isMixed() ? ScaleBands.mixedLimit(sampleRate) / SLOTS : 0;
        if (isShort)
        {
            order(granule.getBands(), values);
        }
        reduceAlias(values, isShort ? mixedSubbands : SUBBANDS);
        for (int subband = 0; subband < SUBBANDS; subband++)
        {
            final int start = subband * SLOTS;
            Arrays.fill(block, 0.0);
            if (!isSilent(values, start))
            {
                transform(granule, subband < mixedSubbands, values, start);
            }
            overlap(start, samples, (subband & 1) != 0);
        }
    }

    /**
     * Orders the values of short blocks: from one window after the other in each band, to one frequency after the
     * other, each with its three windows.
     *
     * @param bands The bands.
     * @param values The values.
     */
    private void order(ScaleBands bands, double[] values)
    {
        int start = 0;
        for (int band = 0; band < bands.widths().length; band++)
        {
            final int width = bands.widths()[band];
            final int window = (band - bands.longBands()) % ScaleBands.WINDOWS;
            if (band >= bands.longBands())
            {
                final int first = start - window * width + window;
                for (int i = 0; i < width; i++)
                {
                    ordered[first + i * ScaleBands.WINDOWS] = values[start + i];
                }
            }
            else
            {
                System.arraycopy(values, start, ordered, start, width);
            }
            start += width;
        }
        System.arraycopy(ordered, 0, values, 0, values.length);
    }

    /**
     * Reduces the alias between the subbands of long blocks.
     *
     * @param values The values.
     * @param subbands The number of subbands of long blocks, the first ones.
     */
    private static void reduceAlias(double[] values, int subbands)
    {
        for (int subband = 1; subband < subbands; subband++)
        {
            final int start = subband * SLOTS;
            for (int i = 0; i < ALIAS_COS.length; i++)
            {
                final double below = values[start - 1 - i];
                final double above = values[start + i];
                values[start - 1 - i] = below * ALIAS_COS[i] - above * ALIAS_SIN[i];
                values[start + i] = above * ALIAS_COS[i] + below * ALIAS_SIN[i];
            }
        }
    }

    /**
     * Tells whether a subband has no value.
     *
     * @param values The values.
     * @param start The index of the first value of the subband.
     * @return {@code true} if they are all zero.
     */
    private static boolean isSilent(double[] values, int start)
    {
        boolean silent = true;
        for (int i = 0; silent && i < SLOTS; i++)
        {
            silent = Math.abs(values[start + i]) <= 0.0;
        }
        return silent;
    }

    /**
     * Transforms the block of a subband.
     *
     * @param granule The side information.
     * @param mixed {@code true} for a subband whose block is a normal long one whatever the block type.
     * @param values The values.
     * @param start The index of the first value.
     */
    private void transform(Granule granule, boolean mixed, double[] values, int start)
    {
        if (mixed)
        {
            transformLong(LONG[0], values, start);
        }
        else if (granule.getBlockType() == Granule.SHORT)
        {
            transformShort(values, start);
        }
        else
        {
            transformLong(LONG[granule.getBlockType()], values, start);
        }
    }

    /**
     * Transforms a long block.
     *
     * @param matrix The factors.
     * @param values The values.
     * @param start The index of the first value.
     */
    private void transformLong(double[] matrix, double[] values, int start)
    {
        int factor = 0;
        for (int i = 0; i < LONG_SIZE; i++)
        {
            double sum = 0.0;
            for (int k = 0; k < SLOTS; k++)
            {
                sum += matrix[factor] * values[start + k];
                factor++;
            }
            block[i] = sum;
        }
    }

    /**
     * Transforms the three short blocks of a subband, each half a block after the other, in the middle of a long one.
     *
     * @param values The values.
     * @param start The index of the first value.
     */
    private void transformShort(double[] values, int start)
    {
        for (int window = 0; window < ScaleBands.WINDOWS; window++)
        {
            final int first = SHORT_VALUES * (window + 1);
            for (int i = 0; i < SHORT_SIZE; i++)
            {
                block[first + i] += sumShort(i, values, start + window);
            }
        }
    }

    /**
     * Returns a sample of a short block.
     *
     * @param sample The sample.
     * @param values The values.
     * @param first The index of the first value of the window.
     * @return The sample, windowed.
     */
    private static double sumShort(int sample, double[] values, int first)
    {
        double sum = 0.0;
        for (int k = 0; k < SHORT_VALUES; k++)
        {
            sum += SHORT[sample * SHORT_VALUES + k] * values[first + k * ScaleBands.WINDOWS];
        }
        return sum;
    }

    /**
     * Adds the overlap of the last block to the first half of the block, and keeps its second half.
     *
     * @param start The index of the first sample of the subband.
     * @param samples The samples set.
     * @param inverted {@code true} for the subbands whose odd samples change sign.
     */
    private void overlap(int start, double[] samples, boolean inverted)
    {
        for (int i = 0; i < SLOTS; i++)
        {
            final double sample = block[i] + overlap[start + i];
            samples[start + i] = inverted && (i & 1) != 0 ? -sample : sample;
            overlap[start + i] = block[SLOTS + i];
        }
    }
}
