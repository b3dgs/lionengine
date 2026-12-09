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
package com.b3dgs.lionengine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Tests of {@link EighthTurn}: the bits of {@link StrictMath} over its whole range, its coefficients and its limits
 * (REQ-DET-003, ADR-0292). {@link EighthTurnAllocationTest} measures its allocation.
 */
final class EighthTurnTest
{
    /** Largest angle accepted: the last one {@link StrictMath} does not reduce. */
    private static final double LIMIT = 0x1.921fbffffffffp-1;
    /** High word of the largest angle accepted. */
    private static final int LIMIT_HIGH = 0x3FE9_21FB;
    /** Angles of a regular walk over the range, on each side of zero. */
    private static final int WALK = 1_000_000;
    /** Angles drawn at random of each kind. */
    private static final int DRAWN = 1_000_000;
    /** High word of {@code 2^-28}: the exponents from it to the limit reach the polynomials, but the first. */
    private static final int POLYNOMIAL_HIGH = 0x3E30_0000;
    /** Seed of the angles drawn. */
    private static final long SEED = 236L;
    /** Neighbors checked on each side of a limit of the method. */
    private static final int NEIGHBORS = 2_000;
    /** High words where the method changes its way: 2^-27, about 0.3, 0.78125 and the limit. */
    private static final int[] EDGES =
    {
        0x3E40_0000, 0x3FD3_3333, 0x3FE9_0000, LIMIT_HIGH
    };
    /** Angles of the reference values, the same as in the device test of {@code android/verification}. */
    private static final double[] ANGLES =
    {
        1.0e-9, 0.1, 0.25, 0.3, 0.5, 0.75, 0.78125, Math.PI / 4.0, LIMIT
    };
    /** Bits of the sines of the angles. */
    private static final long[] SINES =
    {
        0x3E11_2E0B_E826_D695L, 0x3FB9_8EAE_CB8B_CB2CL, 0x3FCF_AAEE_D4F3_1577L, 0x3FD2_E9CD_95BA_BA33L,
        0x3FDE_AEE8_744B_05F0L, 0x3FE5_CFFC_16BF_8F0DL, 0x3FE6_888A_4E13_4B2FL, 0x3FE6_A09E_667F_3BCCL,
        0x3FE6_A09E_DFEE_58BAL
    };
    /** Bits of the cosines of the angles. */
    private static final long[] COSINES =
    {
        0x3FF0_0000_0000_0000L, 0x3FEF_D712_F9A8_17C0L, 0x3FEF_0154_9F7D_EEA1L, 0x3FEE_921D_D42F_09BAL,
        0x3FEC_1528_065B_7D50L, 0x3FE7_69FE_C655_211FL, 0x3FE6_B898_FA9E_FB5DL, 0x3FE6_A09E_667F_3BCDL,
        0x3FE6_A09D_ED10_1C54L
    };
    /** Bits of the six coefficients of the sine: the words of {@code k_sin.c} of fdlibm, from the third power. */
    private static final long[] SINE_WORDS =
    {
        0xBFC5_5555_5555_5549L, 0x3F81_1111_1110_F8A6L, 0xBF2A_01A0_19C1_61D5L, 0x3EC7_1DE3_57B1_FE7DL,
        0xBE5A_E5E6_8A2B_9CEBL, 0x3DE5_D93A_5ACF_D57CL
    };
    /** Bits of the six coefficients of the cosine: the words of {@code k_cos.c} of fdlibm, from the fourth power. */
    private static final long[] COSINE_WORDS =
    {
        0x3FA5_5555_5555_554CL, 0xBF56_C16C_16C1_5177L, 0x3EFA_01A0_19CB_1590L, 0xBE92_7E4F_809C_52ADL,
        0x3E21_EE9E_BDB4_B1C4L, 0xBDA8_FAE9_BE88_38D4L
    };
    /** Angles of the walk of the checksum, on each side of zero. */
    private static final int CHECKSUM_WALK = 100_000;
    /** Factor of the checksum. */
    private static final long CHECKSUM_FACTOR = 31L;
    /** Checksum of the bits of the sines and cosines of the walk, the same as in the device test. */
    private static final long CHECKSUM = 0xA9BD_97AB_8E1F_D1BEL;
    /** Radians per degree, as the callers of the engine compute them. */
    private static final double RADIANS = Math.PI / 180.0;
    /** Half of pi, as the easing computes it. */
    private static final double HALF_PI = Math.PI * 0.5;
    /** Parts of the range of each caller. */
    private static final int PARTS = 45_000;

    /**
     * Counts the angles of which the sine or the cosine has not the bits of {@link StrictMath}, an angle and its
     * opposite.
     *
     * @param radians The angle.
     * @return The number of differences, from {@code 0} to {@code 4}.
     */
    private static int differences(double radians)
    {
        return different(EighthTurn.sin(radians), StrictMath.sin(radians))
               + different(EighthTurn.cos(radians), StrictMath.cos(radians))
               + different(EighthTurn.sin(-radians), StrictMath.sin(-radians))
               + different(EighthTurn.cos(-radians), StrictMath.cos(-radians));
    }

    /**
     * Tells whether two numbers have different bits.
     *
     * @param value The value.
     * @param expected The expected one.
     * @return {@code 1} if their bits differ, {@code 0} otherwise.
     */
    private static int different(double value, double expected)
    {
        return Double.doubleToRawLongBits(value) == Double.doubleToRawLongBits(expected) ? 0 : 1;
    }

    /**
     * Creates the test.
     */
    EighthTurnTest()
    {
        super();
    }

    /**
     * The twelve coefficients have the bits fdlibm gives for them: a coefficient wrong by its last bit changes the
     * last bit of very few sines, too few for a test on values to see it.
     */
    @Test
    void testCoefficients()
    {
        final double[] sine =
        {
            EighthTurn.S1, EighthTurn.S2, EighthTurn.S3, EighthTurn.S4, EighthTurn.S5, EighthTurn.S6
        };
        final double[] cosine =
        {
            EighthTurn.C1, EighthTurn.C2, EighthTurn.C3, EighthTurn.C4, EighthTurn.C5, EighthTurn.C6
        };
        int different = 0;
        for (int i = 0; i < SINE_WORDS.length; i++)
        {
            different += Double.doubleToRawLongBits(sine[i]) == SINE_WORDS[i] ? 0 : 1;
            different += Double.doubleToRawLongBits(cosine[i]) == COSINE_WORDS[i] ? 0 : 1;
        }

        assertEquals(0, different);
    }

    /**
     * A regular walk over the whole range, both signs, gives the bits of {@link StrictMath}.
     */
    @Test
    void testWalk()
    {
        int different = 0;
        for (int i = 0; i <= WALK; i++)
        {
            different += differences(LIMIT * i / WALK);
        }

        assertEquals(0, different);
    }

    /**
     * Angles drawn by the seeded generator of the engine give the bits of {@link StrictMath}: drawn evenly over the
     * range, drawn evenly over the exponents the polynomials compute (from {@code 2^-28} to the limit), and drawn
     * evenly over the smaller ones, down to the subnormal numbers.
     */
    @Test
    void testDrawn()
    {
        final RandomSource random = new RandomSource(SEED);
        int different = 0;
        for (int i = 0; i < DRAWN; i++)
        {
            different += differences(random.nextDouble() * LIMIT);
            final long high = POLYNOMIAL_HIGH + random.nextInt(LIMIT_HIGH - POLYNOMIAL_HIGH + 1);
            different += differences(Double.longBitsToDouble(high << 32 | random.nextLong() & 0xFFFF_FFFFL));
            final long small = random.nextInt(POLYNOMIAL_HIGH);
            different += differences(Double.longBitsToDouble(small << 32 | random.nextLong() & 0xFFFF_FFFFL));
        }

        assertEquals(0, different);
    }

    /**
     * The angles around each limit of the method give the bits of {@link StrictMath}: the first and the last numbers
     * of the high words where it changes its way, and their neighbors.
     */
    @Test
    void testEdges()
    {
        int different = 0;
        for (final int edge : EDGES)
        {
            final long first = (long) edge << 32;
            for (long bits = first - NEIGHBORS; bits <= first + NEIGHBORS; bits++)
            {
                different += differences(Double.longBitsToDouble(bits));
            }
            final long last = first | 0xFFFF_FFFFL;
            for (long bits = last - NEIGHBORS; bits <= Math.min(last + NEIGHBORS, Double.doubleToRawLongBits(LIMIT));
                 bits++)
            {
                different += differences(Double.longBitsToDouble(bits));
            }
        }

        assertEquals(0, different);
    }

    /**
     * Zero keeps its sign, the smallest numbers are their own sine, and the largest angle is accepted.
     */
    @Test
    void testEnds()
    {
        assertEquals(Double.doubleToRawLongBits(0.0), Double.doubleToRawLongBits(EighthTurn.sin(0.0)));
        assertEquals(Double.doubleToRawLongBits(-0.0), Double.doubleToRawLongBits(EighthTurn.sin(-0.0)));
        assertEquals(1.0, EighthTurn.cos(0.0));
        assertEquals(1.0, EighthTurn.cos(-0.0));
        assertEquals(Double.MIN_VALUE, EighthTurn.sin(Double.MIN_VALUE));
        assertEquals(-Double.MIN_VALUE, EighthTurn.sin(-Double.MIN_VALUE));
        assertEquals(1.0, EighthTurn.cos(Double.MIN_VALUE));
        assertEquals(0, differences(LIMIT));
        assertEquals(0, differences(Math.PI / 4.0));
        assertEquals(StrictMath.sin(Math.PI / 4.0), EighthTurn.sin(Math.PI / 4.0));
        assertEquals(StrictMath.cos(Math.PI / 4.0), EighthTurn.cos(Math.PI / 4.0));
    }

    /**
     * Reference angles give their reference bits, on both sides of zero: the values the device test of
     * {@code android/verification} expects too.
     */
    @Test
    void testReference()
    {
        int different = 0;
        for (int i = 0; i < ANGLES.length; i++)
        {
            different += Double.doubleToRawLongBits(EighthTurn.sin(ANGLES[i])) == SINES[i] ? 0 : 1;
            different += Double.doubleToRawLongBits(EighthTurn.cos(ANGLES[i])) == COSINES[i] ? 0 : 1;
            different += Double.doubleToRawLongBits(EighthTurn.sin(-ANGLES[i])) == (SINES[i] ^ Long.MIN_VALUE) ? 0 : 1;
            different += Double.doubleToRawLongBits(EighthTurn.cos(-ANGLES[i])) == COSINES[i] ? 0 : 1;
            different += differences(ANGLES[i]);
        }

        assertEquals(0, different);
    }

    /**
     * The sines and the cosines of a walk of the range, both signs, have the checksum the device test of
     * {@code android/verification} expects: the same bits on the JVM and on Android, without the {@link StrictMath}
     * of the device. The checksum of the values of {@link StrictMath} is the same.
     */
    @Test
    void testChecksum()
    {
        long checksum = 0L;
        long strict = 0L;
        for (int i = -CHECKSUM_WALK; i <= CHECKSUM_WALK; i++)
        {
            final double radians = LIMIT * i / CHECKSUM_WALK;
            checksum = checksum * CHECKSUM_FACTOR + Double.doubleToRawLongBits(EighthTurn.sin(radians));
            checksum = checksum * CHECKSUM_FACTOR + Double.doubleToRawLongBits(EighthTurn.cos(radians));
            strict = strict * CHECKSUM_FACTOR + Double.doubleToRawLongBits(StrictMath.sin(radians));
            strict = strict * CHECKSUM_FACTOR + Double.doubleToRawLongBits(StrictMath.cos(radians));
        }

        assertEquals(CHECKSUM, checksum);
        assertEquals(CHECKSUM, strict);
    }

    /**
     * The angles the engine computes give the bits of {@link StrictMath}: the degrees of an eighth of a turn times
     * the radians of a degree, and the fractions of half of pi of the easing.
     */
    @Test
    void testCallers()
    {
        int different = 0;
        for (int i = 0; i <= PARTS; i++)
        {
            different += differences(45.0 * i / PARTS * RADIANS);
            different += differences(HALF_PI * (0.5 * i / PARTS));
            different += differences(HALF_PI * (1.0 - (0.5 + 0.5 * i / PARTS)));
        }

        assertEquals(0, different);
        assertTrue(45.0 * RADIANS <= LIMIT);
        assertTrue(HALF_PI * 0.5 <= LIMIT);
    }

    /**
     * An angle over the limit, infinite or not a number is refused by the sine.
     *
     * @param radians The angle.
     */
    @ParameterizedTest
    @ValueSource(doubles =
    {
        0x1.921fcp-1, -0x1.921fcp-1, 0.79, 1.0, -1.0, Math.PI, 1.0e300, Double.POSITIVE_INFINITY,
        Double.NEGATIVE_INFINITY, Double.NaN
    })
    void testSinRefused(double radians)
    {
        assertThrows(IllegalArgumentException.class, () -> EighthTurn.sin(radians));
    }

    /**
     * An angle over the limit, infinite or not a number is refused by the cosine.
     *
     * @param radians The angle.
     */
    @ParameterizedTest
    @ValueSource(doubles =
    {
        0x1.921fcp-1, -0x1.921fcp-1, 0.79, 1.0, -1.0, Math.PI, 1.0e300, Double.POSITIVE_INFINITY,
        Double.NEGATIVE_INFINITY, Double.NaN
    })
    void testCosRefused(double radians)
    {
        assertThrows(IllegalArgumentException.class, () -> EighthTurn.cos(radians));
    }
}
