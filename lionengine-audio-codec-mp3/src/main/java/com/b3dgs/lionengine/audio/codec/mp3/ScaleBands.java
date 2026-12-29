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

/**
 * Scale factor bands of a granule: groups of values that share a scale factor (ISO/IEC 11172-3, table B.8).
 *
 * <p>
 * The bands of short blocks come three by three, one per window, so {@code widths} holds one entry per band and window,
 * in the order of the stream. A mixed granule has long bands, then short ones.
 * </p>
 */
final class ScaleBands
{
    /** Windows of a short block. */
    static final int WINDOWS = 3;
    /** Most bands of a granule. */
    static final int MAX = 39;

    /** Sample rates of a version. */
    private static final int RATES = 3;
    /** Rate of the only MPEG-2.5 bands that differ from the others. */
    private static final int RATE_8000 = 8_000;
    /** Values below which a mixed granule has long bands. */
    private static final int MIXED = 36;
    /** The same at 8,000 Hz. */
    private static final int MIXED_8000 = 72;
    /** Rates of the rows, in Hz; 11,025 and 12,000 Hz use the row of 16,000 Hz. */
    private static final int[] ROW_RATES =
    {
        RATE_8000, 22_050, 24_000, 16_000, 44_100, 48_000, 32_000
    };
    /** Widths of the long bands of each row. */
    private static final int[][] LONG_WIDTHS =
    {
        {
            12, 12, 12, 12, 12, 12, 16, 20, 24, 28, 32, 40, 48, 56, 64, 76, 90, 2, 2, 2, 2, 2
        },
        {
            6, 6, 6, 6, 6, 6, 8, 10, 12, 14, 16, 20, 24, 28, 32, 38, 46, 52, 60, 68, 58, 54
        },
        {
            6, 6, 6, 6, 6, 6, 8, 10, 12, 14, 16, 18, 22, 26, 32, 38, 46, 54, 62, 70, 76, 36
        },
        {
            6, 6, 6, 6, 6, 6, 8, 10, 12, 14, 16, 20, 24, 28, 32, 38, 46, 52, 60, 68, 58, 54
        },
        {
            4, 4, 4, 4, 4, 4, 6, 6, 8, 8, 10, 12, 16, 20, 24, 28, 34, 42, 50, 54, 76, 158
        },
        {
            4, 4, 4, 4, 4, 4, 6, 6, 6, 8, 10, 12, 16, 18, 22, 28, 34, 40, 46, 54, 54, 192
        },
        {
            4, 4, 4, 4, 4, 4, 6, 6, 8, 10, 12, 16, 20, 24, 30, 38, 46, 56, 68, 84, 102, 26
        }
    };
    /** Widths of the short bands of each row, for one window. */
    private static final int[][] SHORT_WIDTHS =
    {
        {
            8, 8, 8, 12, 16, 20, 24, 28, 36, 2, 2, 2, 26
        },
        {
            4, 4, 4, 6, 6, 8, 10, 14, 18, 26, 32, 42, 18
        },
        {
            4, 4, 4, 6, 8, 10, 12, 14, 18, 24, 32, 44, 12
        },
        {
            4, 4, 4, 6, 8, 10, 12, 14, 18, 24, 30, 40, 18
        },
        {
            4, 4, 4, 4, 6, 8, 10, 12, 14, 18, 22, 30, 56
        },
        {
            4, 4, 4, 4, 6, 6, 10, 12, 14, 16, 20, 26, 66
        },
        {
            4, 4, 4, 4, 6, 8, 12, 16, 20, 26, 34, 42, 12
        }
    };

    /**
     * Returns the bands of long blocks.
     *
     * @param sampleRate The sample rate, in Hz.
     * @return The bands.
     */
    static ScaleBands ofLong(int sampleRate)
    {
        final int[] widths = LONG_WIDTHS[row(sampleRate)];
        return new ScaleBands(widths, widths.length, 0);
    }

    /**
     * Returns the bands of short blocks.
     *
     * @param sampleRate The sample rate, in Hz.
     * @return The bands.
     */
    static ScaleBands ofShort(int sampleRate)
    {
        return join(new int[0], SHORT_WIDTHS[row(sampleRate)], 0);
    }

    /**
     * Returns the bands of mixed blocks: long ones for the lowest values, then short ones.
     *
     * @param sampleRate The sample rate, in Hz.
     * @return The bands.
     */
    static ScaleBands ofMixed(int sampleRate)
    {
        final int[] widths = LONG_WIDTHS[row(sampleRate)];
        final int limit = mixedLimit(sampleRate);
        int bands = 0;
        int values = 0;
        while (values < limit)
        {
            values += widths[bands];
            bands++;
        }
        return join(Arrays.copyOf(widths, bands), SHORT_WIDTHS[row(sampleRate)], limit / WINDOWS);
    }

    /**
     * Returns the values below which a mixed granule has long blocks.
     *
     * @param sampleRate The sample rate, in Hz.
     * @return The number of values.
     */
    static int mixedLimit(int sampleRate)
    {
        return sampleRate == RATE_8000 ? MIXED_8000 : MIXED;
    }

    /**
     * Joins long bands and the short ones that follow them.
     *
     * @param longWidths The widths of the long bands.
     * @param shortWidths The widths of every short band, for one window.
     * @param skipped The values of a window that the long bands replace.
     * @return The bands.
     */
    private static ScaleBands join(int[] longWidths, int[] shortWidths, int skipped)
    {
        int first = 0;
        int values = 0;
        while (values < skipped)
        {
            values += shortWidths[first];
            first++;
        }
        final int shortBands = (shortWidths.length - first) * WINDOWS;
        final int[] widths = Arrays.copyOf(longWidths, longWidths.length + shortBands);
        for (int i = 0; i < shortBands; i++)
        {
            widths[longWidths.length + i] = shortWidths[first + i / WINDOWS];
        }
        return new ScaleBands(widths, longWidths.length, shortBands);
    }

    /**
     * Returns the row of a sample rate.
     *
     * @param sampleRate The sample rate, in Hz.
     * @return The index of the row.
     */
    private static int row(int sampleRate)
    {
        int row = RATES;
        for (int i = 0; i < ROW_RATES.length; i++)
        {
            if (ROW_RATES[i] == sampleRate)
            {
                row = i;
            }
        }
        return row;
    }

    /** The values of each band, 576 in all; read only. */
    private final int[] widths;
    /** The number of long bands, first. */
    private final int longBands;
    /** The number of short bands, three per band of the standard. */
    private final int shortBands;

    /**
     * Creates the bands.
     *
     * @param widths The values of each band, 576 in all.
     * @param longBands The number of long bands, first.
     * @param shortBands The number of short bands, three per band of the standard.
     */
    private ScaleBands(int[] widths, int longBands, int shortBands)
    {
        super();

        this.widths = widths;
        this.longBands = longBands;
        this.shortBands = shortBands;
    }

    /**
     * Returns the values of each band.
     *
     * @return The widths, 576 in all; read only.
     */
    int[] widths()
    {
        return widths;
    }

    /**
     * Returns the number of long bands.
     *
     * @return The bands, first.
     */
    int longBands()
    {
        return longBands;
    }

    /**
     * Returns the number of short bands.
     *
     * @return The bands, three per band of the standard.
     */
    int shortBands()
    {
        return shortBands;
    }
}
