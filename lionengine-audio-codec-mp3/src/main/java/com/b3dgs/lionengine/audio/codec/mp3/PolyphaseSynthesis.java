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

import com.b3dgs.lionengine.Angles;

/**
 * Polyphase synthesis of a channel: from a sample of each of the 32 subbands to 32 samples of the sound (ISO/IEC
 * 11172-3, 2.4.3.2.2). It keeps the last 16 results of its cosine transform.
 */
final class PolyphaseSynthesis
{
    /** Subbands. */
    private static final int SUBBANDS = HybridSynthesis.SUBBANDS;
    /** Values of a result of the transform. */
    private static final int RESULT = 2 * SUBBANDS;
    /** Values of the history: 16 results. */
    private static final int HISTORY = 16 * RESULT;
    /** Mask of an index of the history. */
    private static final int HISTORY_MASK = HISTORY - 1;
    /** Values of the window. */
    private static final int WINDOW = 512;
    /** Pairs of results that make a sample. */
    private static final int PAIRS = 8;
    /** Distance of the second result of a pair in the history. */
    private static final int SECOND = 96;
    /** First value of a result, in the cosine transform. */
    private static final int QUARTER = SUBBANDS / 2;
    /** Degrees between two cosines of the transform. */
    private static final double STEP = 180.0 / RESULT;
    /** Scale of the window to 16-bit samples: its values are in 65,536ths and a sample of 1 is 32,768. */
    private static final double SCALE = 0.5;
    /** First half of the window of the standard (table B.3) in 65,536ths, its middle included. */
    private static final int[] HALF_WINDOW =
    {
        0, -1, -1, -1, -1, -1, -1, -2, -2, -2, -2, -3, -3, -4, -4, -5, -5, -6, -7, -7, -8, -9, -10, -11,
        -13, -14, -16, -17, -19, -21, -24, -26, -29, -31, -35, -38, -41, -45, -49, -53, -58, -63, -68, -73,
        -79, -85, -91, -97, -104, -111, -117, -125, -132, -139, -147, -154, -161, -169, -176, -183, -190,
        -196, -202, -208, 213, 218, 222, 225, 227, 228, 228, 227, 224, 221, 215, 208, 200, 189, 177, 163,
        146, 127, 106, 83, 57, 29, -2, -36, -72, -111, -153, -197, -244, -294, -347, -401, -459, -519, -581,
        -645, -711, -779, -848, -919, -991, -1064, -1137, -1210, -1283, -1356, -1428, -1498, -1567, -1634,
        -1698, -1759, -1817, -1870, -1919, -1962, -2001, -2032, -2057, -2075, -2085, -2087, -2080, -2063,
        2037, 2000, 1952, 1893, 1822, 1739, 1644, 1535, 1414, 1280, 1131, 970, 794, 605, 402, 185, -45,
        -288, -545, -814, -1095, -1388, -1692, -2006, -2330, -2663, -3004, -3351, -3705, -4063, -4425,
        -4788, -5153, -5517, -5879, -6237, -6589, -6935, -7271, -7597, -7910, -8209, -8491, -8755, -8998,
        -9219, -9416, -9585, -9727, -9838, -9916, -9959, -9966, -9935, -9863, -9750, -9592, -9389, -9139,
        -8840, -8492, -8092, -7640, -7134, 6574, 5959, 5288, 4561, 3776, 2935, 2037, 1082, 70, -998, -2122,
        -3300, -4533, -5818, -7154, -8540, -9975, -11455, -12980, -14548, -16155, -17799, -19478, -21189,
        -22929, -24694, -26482, -28289, -30112, -31947, -33791, -35640, -37489, -39336, -41176, -43006,
        -44821, -46617, -48390, -50137, -51853, -53534, -55178, -56778, -58333, -59838, -61289, -62684,
        -64019, -65290, -66494, -67629, -68692, -69679, -70590, -71420, -72169, -72835, -73415, -73908,
        -74313, -74630, -74856, -74992, 75038
    };
    /** The window. */
    private static final double[] FACTORS = createWindow();
    /** The cosine transform, one half of its input folded on the other. */
    private static final double[] COSINES = createCosines();

    /**
     * Creates the window, whose second half mirrors the first one with the other sign, but every 64 values.
     *
     * @return The window, scaled.
     */
    private static double[] createWindow()
    {
        final double[] window = new double[WINDOW];
        for (int i = 0; i < HALF_WINDOW.length; i++)
        {
            window[i] = HALF_WINDOW[i] * SCALE;
            if (i > 0)
            {
                window[WINDOW - i] = i % RESULT == 0 ? window[i] : -window[i];
            }
        }
        return window;
    }

    /**
     * Creates the cosines.
     *
     * @return The factors, 16 per value.
     */
    private static double[] createCosines()
    {
        final double[] cosines = new double[SUBBANDS * QUARTER];
        for (int i = 0; i < SUBBANDS; i++)
        {
            for (int k = 0; k < QUARTER; k++)
            {
                cosines[i * QUARTER + k] = Angles.cos(i * (2 * k + 1) * STEP);
            }
        }
        return cosines;
    }

    /** The last results of the transform, the last one at the offset. */
    private final double[] results = new double[HISTORY];
    /** The sums and the differences of the folded input. */
    private final double[] folded = new double[SUBBANDS];
    /** The index of the last result. */
    private int offset;

    /**
     * Creates the synthesis, silent.
     */
    PolyphaseSynthesis()
    {
        super();
    }

    /**
     * Turns the samples of the subbands into 16-bit samples of the sound.
     *
     * @param subbands The samples: 18 of each subband, one subband after the other.
     * @param target The samples set, 576.
     * @param first The index of the first sample set.
     * @param step The distance between two samples: the channel count.
     */
    void process(double[] subbands, short[] target, int first, int step)
    {
        for (int slot = 0; slot < HybridSynthesis.SLOTS; slot++)
        {
            offset = offset - RESULT & HISTORY_MASK;
            transform(subbands, slot);
            for (int i = 0; i < SUBBANDS; i++)
            {
                target[first + (slot * SUBBANDS + i) * step] = toShort(sum(i));
            }
        }
    }

    /**
     * Converts a value to 16 bits, rounded and clipped.
     *
     * @param value The value.
     * @return The sample.
     */
    private static short toShort(double value)
    {
        return (short) Math.clamp(Math.round(value), Short.MIN_VALUE, Short.MAX_VALUE);
    }

    /**
     * Transforms a sample of each subband into 64 values of the history.
     *
     * @param subbands The samples of the subbands.
     * @param slot The index of the sample.
     */
    private void transform(double[] subbands, int slot)
    {
        for (int k = 0; k < QUARTER; k++)
        {
            final double low = subbands[k * HybridSynthesis.SLOTS + slot];
            final double high = subbands[(SUBBANDS - 1 - k) * HybridSynthesis.SLOTS + slot];
            folded[k] = low + high;
            folded[QUARTER + k] = low - high;
        }
        // The 64 values are 32 cosines, each used twice with its sign, but the first one and the middle, always zero.
        results[offset + QUARTER] = 0.0;
        for (int i = 0; i < SUBBANDS; i++)
        {
            final int half = (i & 1) * QUARTER;
            double sum = 0.0;
            for (int k = 0; k < QUARTER; k++)
            {
                sum += COSINES[i * QUARTER + k] * folded[half + k];
            }
            if (i < QUARTER)
            {
                results[offset + SUBBANDS + QUARTER + i] = -sum;
            }
            else
            {
                results[offset + i - QUARTER] = sum;
            }
            if (i > 0)
            {
                results[offset + SUBBANDS + QUARTER - i] = -sum;
            }
        }
    }

    /**
     * Sums the windowed history for a sample.
     *
     * @param sample The sample, from 0 to 31.
     * @return The sum.
     */
    private double sum(int sample)
    {
        double sum = 0.0;
        for (int i = 0; i < PAIRS; i++)
        {
            final int index = offset + i * 2 * RESULT + sample;
            final int factor = i * RESULT + sample;
            sum += results[index & HISTORY_MASK] * FACTORS[factor]
                   + results[index + SECOND & HISTORY_MASK] * FACTORS[factor + SUBBANDS];
        }
        return sum;
    }
}
