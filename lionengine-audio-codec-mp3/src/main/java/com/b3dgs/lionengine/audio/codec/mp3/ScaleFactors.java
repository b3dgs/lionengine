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
 * Scale factors of a channel: the gain of each band, and for the right channel of an intensity stereo the direction of
 * each band (ISO/IEC 11172-3, 2.4.3.4 and 13818-3, 2.4.3.2). They are kept from a granule to the next one, which may
 * reuse some.
 */
final class ScaleFactors
{
    /** Direction of a band that has none. */
    static final int NO_POSITION = 255;

    /** Parts of the scale factors, each with its size. */
    private static final int PARTS = 4;
    /** Bits of the size of the first two parts, for each field of MPEG-1. */
    private static final int[] FIRST_SIZES =
    {
        0, 0, 0, 0, 3, 1, 1, 1, 2, 2, 2, 3, 3, 3, 4, 4
    };
    /** Bits of the size of the last two parts, for each field of MPEG-1. */
    private static final int[] LAST_SIZES =
    {
        0, 1, 2, 3, 0, 1, 2, 3, 1, 2, 3, 1, 2, 3, 2, 3
    };
    /** Scale factors of each part of MPEG-1: long, mixed and short blocks. */
    private static final int[][] COUNTS_1 =
    {
        {
            6, 5, 5, 5
        },
        {
            8, 9, 6, 12
        },
        {
            9, 9, 6, 12
        }
    };
    /** Factors of the size field of MPEG-2: three ranges, then three for an intensity channel. */
    private static final int[][] FACTORS_2 =
    {
        {
            5, 5, 4, 4
        },
        {
            5, 5, 4, 1
        },
        {
            4, 3, 1, 1
        },
        {
            5, 6, 6, 1
        },
        {
            4, 4, 4, 1
        },
        {
            4, 3, 1, 1
        }
    };
    /** First range of an intensity channel. */
    private static final int INTENSITY_RANGE = 3;
    /** Scale factors of each part of MPEG-2, for each range: long, mixed and short blocks. */
    private static final int[][][] COUNTS_2 =
    {
        {
            {
                6, 5, 5, 5
            },
            {
                6, 5, 7, 3
            },
            {
                11, 10, 0, 0
            },
            {
                7, 7, 7, 0
            },
            {
                6, 6, 6, 3
            },
            {
                8, 8, 5, 0
            }
        },
        {
            {
                6, 9, 9, 9
            },
            {
                6, 9, 12, 6
            },
            {
                15, 18, 0, 0
            },
            {
                6, 15, 12, 0
            },
            {
                6, 12, 9, 6
            },
            {
                6, 18, 9, 0
            }
        },
        {
            {
                9, 9, 9, 9
            },
            {
                9, 9, 12, 6
            },
            {
                18, 18, 0, 0
            },
            {
                12, 12, 12, 0
            },
            {
                12, 9, 9, 6
            },
            {
                15, 12, 9, 0
            }
        }
    };
    /** Raise of the high bands of the preemphasis. */
    private static final int[] PREEMPHASIS =
    {
        1, 1, 1, 1, 2, 2, 3, 3, 3, 2
    };
    /** First band of the preemphasis. */
    private static final int PREEMPHASIS_BAND = 11;
    /** Gain field of a gain of 1. */
    private static final int UNIT_GAIN = 210;
    /** Gain removed with the middle and side stereo: the square root of 2 divides both. */
    private static final int MIDDLE_SIDE_GAIN = 2;
    /** Quarters of a power of two of a step of the gain of a window. */
    private static final int WINDOW_GAIN = 8;

    /** The scale factors, as read. */
    private final int[] factors = new int[ScaleBands.MAX];
    /** The directions of an intensity channel. */
    private final int[] positions = new int[ScaleBands.MAX];
    /** The gain of each band. */
    private final double[] gains = new double[ScaleBands.MAX];
    /** The size of each part, in bits. */
    private final int[] sizes = new int[PARTS];

    /**
     * Creates the scale factors.
     */
    ScaleFactors()
    {
        super();
    }

    /**
     * Forgets the scale factors of the previous frame.
     */
    void reset()
    {
        Arrays.fill(factors, 0);
        Arrays.fill(positions, 0);
    }

    /**
     * Reads the scale factors of a granule of MPEG-1 and sets the gains.
     *
     * @param bits The main data.
     * @param granule The side information.
     * @param reused The parts kept from the previous granule, the first one in bit 3.
     * @param middleSide {@code true} for a middle and side stereo.
     */
    void read1(BitReader bits, Granule granule, int reused, boolean middleSide)
    {
        final int field = granule.getScaleSizes();
        for (int part = 0; part < PARTS; part++)
        {
            sizes[part] = (part < 2 ? FIRST_SIZES : LAST_SIZES)[field];
        }
        read(bits, COUNTS_1[blocks(granule)], granule.getBlockType() == Granule.SHORT ? 0 : reused, false);
        setGains(granule, middleSide);
    }

    /**
     * Reads the scale factors of a granule of MPEG-2 and 2.5 and sets the gains.
     *
     * @param bits The main data.
     * @param granule The side information.
     * @param intensity {@code true} for the right channel of an intensity stereo.
     * @param middleSide {@code true} for a middle and side stereo.
     */
    void read2(BitReader bits, Granule granule, boolean intensity, boolean middleSide)
    {
        int range = intensity ? INTENSITY_RANGE : 0;
        int field = intensity ? granule.getScaleSizes() >> 1 : granule.getScaleSizes();
        int values = product(FACTORS_2[range]);
        while (field >= values)
        {
            field -= values;
            range++;
            values = product(FACTORS_2[range]);
        }
        for (int part = PARTS - 1; part >= 0; part--)
        {
            sizes[part] = field % FACTORS_2[range][part];
            field /= FACTORS_2[range][part];
        }
        read(bits, COUNTS_2[blocks(granule)][range], 0, true);
        setGains(granule, middleSide);
    }

    /**
     * Returns the gain of a band.
     *
     * @param band The band.
     * @return The gain of its values.
     */
    double getGain(int band)
    {
        return gains[band];
    }

    /**
     * Returns the direction of a band of an intensity channel.
     *
     * @param band The band.
     * @return The direction, {@link #NO_POSITION} for none.
     */
    int getPosition(int band)
    {
        return positions[band];
    }

    /**
     * Sets the direction of a band, for the last bands, which have no scale factor.
     *
     * @param band The band.
     * @param position The direction.
     */
    void setPosition(int band, int position)
    {
        positions[band] = position;
    }

    /**
     * Returns the product of factors.
     *
     * @param values The factors.
     * @return The product.
     */
    private static int product(int[] values)
    {
        int product = 1;
        for (final int value : values)
        {
            product *= value;
        }
        return product;
    }

    /**
     * Returns the kind of blocks of a granule.
     *
     * @param granule The side information.
     * @return 0 for long blocks, 1 for mixed ones, 2 for short ones.
     */
    private static int blocks(Granule granule)
    {
        final int blocks;
        if (granule.getBands().shortBands() == 0)
        {
            blocks = 0;
        }
        else
        {
            blocks = granule.getBands().longBands() > 0 ? 1 : 2;
        }
        return blocks;
    }

    /**
     * Reads scale factors.
     *
     * @param bits The main data.
     * @param counts The scale factors of each part.
     * @param reused The parts kept from the previous granule, the first one in bit 3.
     * @param last {@code true} if the last value of a size is no direction.
     */
    private void read(BitReader bits, int[] counts, int reused, boolean last)
    {
        int band = 0;
        for (int part = 0; part < PARTS; part++)
        {
            final int end = band + counts[part];
            if ((reused >> PARTS - 1 - part & 1) == 0)
            {
                final int size = sizes[part];
                final int none = last && size > 0 ? (1 << size) - 1 : -1;
                for (int i = band; i < end; i++)
                {
                    final int value = bits.read(size);
                    factors[i] = value;
                    positions[i] = value == none ? NO_POSITION : value;
                }
            }
            band = end;
        }
        Arrays.fill(factors, band, factors.length, 0);
        Arrays.fill(positions, band, positions.length, 0);
    }

    /**
     * Sets the gain of each band.
     *
     * @param granule The side information.
     * @param middleSide {@code true} for a middle and side stereo.
     */
    private void setGains(Granule granule, boolean middleSide)
    {
        final ScaleBands bands = granule.getBands();
        final int base = granule.getGain() - UNIT_GAIN - (middleSide ? MIDDLE_SIDE_GAIN : 0);
        final int count = bands.longBands() + bands.shortBands();
        for (int band = 0; band < count; band++)
        {
            int factor = factors[band];
            int windowGain = 0;
            if (band >= bands.longBands())
            {
                windowGain = WINDOW_GAIN * granule.getWindowGain((band - bands.longBands()) % ScaleBands.WINDOWS);
            }
            else if (granule.hasPreemphasis() && bands.shortBands() == 0 && band >= PREEMPHASIS_BAND
                     && band < PREEMPHASIS_BAND + PREEMPHASIS.length)
            {
                factor += PREEMPHASIS[band - PREEMPHASIS_BAND];
            }
            gains[band] = Powers.quarter(base - windowGain - (factor << granule.getScaleShift()));
        }
    }
}
