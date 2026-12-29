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

/**
 * Side information of a granule for a channel: how its values are coded (ISO/IEC 11172-3, 2.4.1.7).
 */
final class Granule
{
    /** Regions of the large values, each with its Huffman table. */
    static final int REGIONS = 3;
    /** Block type of short blocks. */
    static final int SHORT = 2;

    /** Bits of the size of the granule. */
    private static final int LENGTH_BITS = 12;
    /** Bits of the count of pairs. */
    private static final int PAIR_BITS = 9;
    /** Most pairs of a granule. */
    private static final int MAX_PAIRS = FrameHeader.GRANULE / 2;
    /** Bits of the gain. */
    private static final int GAIN_BITS = 8;
    /** Bits of the sizes of the scale factors of MPEG-1. */
    private static final int SCALE_BITS_1 = 4;
    /** Bits of the sizes of the scale factors of MPEG-2 and 2.5. */
    private static final int SCALE_BITS_2 = 9;
    /** First size field of MPEG-2 and 2.5 that raises the high frequencies. */
    private static final int PREEMPHASIS_2 = 500;
    /** Bits of a table number. */
    private static final int TABLE_BITS = 5;
    /** Bits of the gain of a window. */
    private static final int WINDOW_GAIN_BITS = 3;
    /** Bits of the band count of the first region. */
    private static final int REGION_0_BITS = 4;
    /** Bits of the band count of the second region. */
    private static final int REGION_1_BITS = 3;
    /** Bands of the first region of the long blocks that start or end short ones. */
    private static final int WINDOWED_BANDS = 8;
    /** Bands of the first region of short blocks, one per window. */
    private static final int SHORT_BANDS = 9;

    /** The bands of long blocks. */
    private final ScaleBands longBands;
    /** The bands of short blocks. */
    private final ScaleBands shortBands;
    /** The bands of mixed blocks. */
    private final ScaleBands mixedBands;
    /** The Huffman table of each region. */
    private final int[] tables = new int[REGIONS];
    /** The gain of each window of short blocks. */
    private final int[] windowGains = new int[ScaleBands.WINDOWS];
    /** The index after the last value of each region. */
    private final int[] regionEnds = new int[REGIONS];
    /** The bands of this granule. */
    private ScaleBands bands;
    /** The size of the scale factors and of the values, in bits. */
    private int length;
    /** The number of large values. */
    private int largeValues;
    /** The gain. */
    private int gain;
    /** The field of the sizes of the scale factors. */
    private int scaleSizes;
    /** The block type. */
    private int blockType;
    /** The mixed blocks. */
    private boolean mixed;
    /** The preemphasis. */
    private boolean preemphasis;
    /** The shift of the scale factors. */
    private int scaleShift;
    /** The table of the quadruples. */
    private int quadTable;

    /**
     * Creates a granule not read yet.
     *
     * @param sampleRate The sample rate, in Hz.
     */
    Granule(int sampleRate)
    {
        super();

        longBands = ScaleBands.ofLong(sampleRate);
        shortBands = ScaleBands.ofShort(sampleRate);
        mixedBands = ScaleBands.ofMixed(sampleRate);
        bands = longBands;
    }

    /**
     * Reads the side information.
     *
     * @param bits The bits of the frame.
     * @param mpeg1 {@code true} for MPEG-1.
     * @return {@code false} if it is not valid.
     */
    boolean read(BitReader bits, boolean mpeg1)
    {
        length = bits.read(LENGTH_BITS);
        final int pairs = bits.read(PAIR_BITS);
        largeValues = 2 * pairs;
        gain = bits.read(GAIN_BITS);
        scaleSizes = bits.read(mpeg1 ? SCALE_BITS_1 : SCALE_BITS_2);
        final boolean windowed = bits.readFlag();
        if (windowed)
        {
            readWindowed(bits);
        }
        else
        {
            readLong(bits);
        }
        preemphasis = mpeg1 ? bits.readFlag() : scaleSizes >= PREEMPHASIS_2;
        scaleShift = 1 + bits.read(1);
        quadTable = bits.read(1);
        return pairs <= MAX_PAIRS && (!windowed || blockType != 0);
    }

    /**
     * Reads the part of a granule whose blocks are not normal long ones.
     *
     * @param bits The bits of the frame.
     */
    private void readWindowed(BitReader bits)
    {
        blockType = bits.read(2);
        mixed = bits.readFlag();
        for (int i = 0; i < 2; i++)
        {
            tables[i] = bits.read(TABLE_BITS);
        }
        for (int i = 0; i < windowGains.length; i++)
        {
            windowGains[i] = bits.read(WINDOW_GAIN_BITS);
        }
        int first = WINDOWED_BANDS;
        if (blockType != SHORT)
        {
            bands = longBands;
        }
        else if (mixed)
        {
            bands = mixedBands;
            first = bands.longBands();
        }
        else
        {
            bands = shortBands;
            first = SHORT_BANDS;
        }
        setRegions(first, bands.widths().length);
    }

    /**
     * Reads the part of a granule of normal long blocks.
     *
     * @param bits The bits of the frame.
     */
    private void readLong(BitReader bits)
    {
        blockType = 0;
        mixed = false;
        bands = longBands;
        for (int i = 0; i < REGIONS; i++)
        {
            tables[i] = bits.read(TABLE_BITS);
        }
        final int first = bits.read(REGION_0_BITS) + 1;
        setRegions(first, first + bits.read(REGION_1_BITS) + 1);
    }

    /**
     * Sets the ends of the regions.
     *
     * @param first The bands of the first region.
     * @param second The bands of the first two regions.
     */
    private void setRegions(int first, int second)
    {
        final int[] widths = bands.widths();
        int end = 0;
        for (int i = 0; i < widths.length; i++)
        {
            if (i < first)
            {
                regionEnds[0] = end + widths[i];
            }
            end += widths[i];
            if (i < second)
            {
                regionEnds[1] = end;
            }
        }
        regionEnds[2] = end;
    }

    /**
     * Returns the bands.
     *
     * @return The bands.
     */
    ScaleBands getBands()
    {
        return bands;
    }

    /**
     * Returns the size of the scale factors and of the values.
     *
     * @return The size, in bits.
     */
    int getLength()
    {
        return length;
    }

    /**
     * Returns the number of large values, coded by pairs.
     *
     * @return The number of values.
     */
    int getLargeValues()
    {
        return largeValues;
    }

    /**
     * Returns the end of a region of the large values.
     *
     * @param region The region.
     * @return The index after its last value.
     */
    int getRegionEnd(int region)
    {
        return regionEnds[region];
    }

    /**
     * Returns the Huffman table of a region.
     *
     * @param region The region.
     * @return The table number.
     */
    int getTable(int region)
    {
        return tables[region];
    }

    /**
     * Returns the table of the quadruples.
     *
     * @return 0 or 1.
     */
    int getQuadTable()
    {
        return quadTable;
    }

    /**
     * Returns the gain.
     *
     * @return The gain, in quarters of a power of two.
     */
    int getGain()
    {
        return gain;
    }

    /**
     * Returns the gain of a window of short blocks.
     *
     * @param window The window.
     * @return The reduction, in powers of four.
     */
    int getWindowGain(int window)
    {
        return windowGains[window];
    }

    /**
     * Returns the field that gives the sizes of the scale factors.
     *
     * @return The field.
     */
    int getScaleSizes()
    {
        return scaleSizes;
    }

    /**
     * Returns the shift of the scale factors.
     *
     * @return The shift that brings them to quarters of a power of two.
     */
    int getScaleShift()
    {
        return scaleShift;
    }

    /**
     * Tells whether the scale factors of the high frequencies are raised.
     *
     * @return {@code true} if so.
     */
    boolean hasPreemphasis()
    {
        return preemphasis;
    }

    /**
     * Returns the block type.
     *
     * @return 0 for normal, 1 for start, {@link #SHORT}, 3 for stop.
     */
    int getBlockType()
    {
        return blockType;
    }

    /**
     * Tells whether the lowest frequencies are in normal long blocks whatever the block type.
     *
     * @return {@code true} if so.
     */
    boolean isMixed()
    {
        return mixed;
    }
}
