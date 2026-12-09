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

/**
 * Sine and cosine of an angle within an eighth of a turn, with the same bits on every platform and without
 * allocation (REQ-DET-003, REQ-PERF-001, ADR-0292).
 *
 * <p>
 * Both methods return exactly what {@link StrictMath#sin(double)} and {@link StrictMath#cos(double)} return for the
 * same angle, bit for bit: they are the two polynomials {@link StrictMath} itself uses on this range. They exist
 * because {@link StrictMath} also holds the reduction of a larger angle, which needs a small array: on the JDK that
 * array may be allocated at every call, even for a small angle, depending on what the process computed before
 * (ADR-0292). These methods hold no reduction, so they never allocate, whatever ran before.
 * </p>
 *
 * <p>
 * The angle is in radians and its magnitude is at most a quarter of pi: the caller reduces a larger angle first, by
 * the symmetries of the circle, which is exact (a quarter turn swaps the sine and the cosine, a half turn changes
 * their signs). An angle up to {@code 0x1.921fbffffffffp-1}, slightly over a quarter of pi, is accepted, so that a
 * quarter of pi computed with a rounding error is: it is the limit up to which {@link StrictMath} reduces nothing.
 * Stateless and thread safe.
 * </p>
 *
 * <p>
 * The two polynomials are ported from the kernels of fdlibm 5.3 ({@code k_sin.c} and {@code k_cos.c}), called with a
 * tail of zero, under their notice:
 * </p>
 *
 * <pre>
 * Copyright (C) 1993 by Sun Microsystems, Inc. All rights reserved.
 *
 * Developed at SunSoft, a Sun Microsystems, Inc. business.
 * Permission to use, copy, modify, and distribute this
 * software is freely granted, provided that this notice
 * is preserved.
 * </pre>
 *
 * @since 11.0.0
 */
public final class EighthTurn
{
    /** Largest high word of the magnitude of an accepted angle: the last one {@link StrictMath} does not reduce. */
    private static final int LIMIT = 0x3FE9_21FB;
    /** High word of {@code 2^-27}: below it the sine is the angle and the cosine is one. */
    private static final int TINY = 0x3E40_0000;
    /** High word from which the cosine is computed around a quarter of the angle: about {@code 0.3}. */
    private static final int SPLIT = 0x3FD3_3333;
    /** High word over which the quarter of the angle is taken as {@link #LAST_QUARTER}: {@code 0.78125}. */
    private static final int LAST = 0x3FE9_0000;
    /** Quarter of the angle taken for the largest angles. */
    private static final double LAST_QUARTER = 0.28125;
    /** Difference between the high word of a number and the one of its quarter. */
    private static final int QUARTER = 0x0020_0000;
    /** Mask of the high word of a number without its sign. */
    private static final int MAGNITUDE = 0x7FFF_FFFF;
    /** Bits of a high word in the bits of a number. */
    private static final int HIGH = 32;
    /** One half. */
    private static final double HALF = 0.5;

    // The twelve coefficients are read by the test of the class, which checks their bits against the words of fdlibm.

    /** Coefficient of the third power of the sine. */
    static final double S1 = -1.66666666666666324348e-01;
    /** Coefficient of the fifth power of the sine. */
    static final double S2 = 8.33333333332248946124e-03;
    /** Coefficient of the seventh power of the sine. */
    static final double S3 = -1.98412698298579493134e-04;
    /** Coefficient of the ninth power of the sine. */
    static final double S4 = 2.75573137070700676789e-06;
    /** Coefficient of the eleventh power of the sine. */
    static final double S5 = -2.50507602534068634195e-08;
    /** Coefficient of the thirteenth power of the sine. */
    static final double S6 = 1.58969099521155010221e-10;

    /** Coefficient of the fourth power of the cosine. */
    static final double C1 = 4.16666666666666019037e-02;
    /** Coefficient of the sixth power of the cosine. */
    static final double C2 = -1.38888888888741095749e-03;
    /** Coefficient of the eighth power of the cosine. */
    static final double C3 = 2.48015872894767294178e-05;
    /** Coefficient of the tenth power of the cosine. */
    static final double C4 = -2.75573143513906633035e-07;
    /** Coefficient of the twelfth power of the cosine. */
    static final double C5 = 2.08757232129817482790e-09;
    /** Coefficient of the fourteenth power of the cosine. */
    static final double C6 = -1.13596475577881948265e-11;

    /**
     * Returns the sine of an angle within an eighth of a turn: the bits of {@link StrictMath#sin(double)}, without
     * allocation.
     *
     * @param radians The angle, in radians, of a magnitude of at most a quarter of pi (up to
     *            {@code 0x1.921fbffffffffp-1}).
     * @return The sine, of the sign of the angle (a zero keeps its sign).
     * @throws IllegalArgumentException If the angle is larger, infinite or not a number.
     */
    public static double sin(double radians)
    {
        final int high = high(radians);
        if (high < TINY)
        {
            return radians;
        }
        final double z = radians * radians;
        final double v = z * radians;
        final double r = S2 + z * (S3 + z * (S4 + z * (S5 + z * S6)));
        return radians + v * (S1 + z * r);
    }

    /**
     * Returns the cosine of an angle within an eighth of a turn: the bits of {@link StrictMath#cos(double)}, without
     * allocation.
     *
     * @param radians The angle, in radians, of a magnitude of at most a quarter of pi (up to
     *            {@code 0x1.921fbffffffffp-1}).
     * @return The cosine, from about {@code 0.7071} to {@code 1}.
     * @throws IllegalArgumentException If the angle is larger, infinite or not a number.
     */
    public static double cos(double radians)
    {
        final int high = high(radians);
        final double cos;
        if (high < TINY)
        {
            cos = 1.0;
        }
        else
        {
            final double z = radians * radians;
            final double r = z * (C1 + z * (C2 + z * (C3 + z * (C4 + z * (C5 + z * C6)))));
            if (high < SPLIT)
            {
                cos = 1.0 - (HALF * z - z * r);
            }
            else
            {
                final double quarter = high > LAST ? LAST_QUARTER
                                                   : Double.longBitsToDouble((long) (high - QUARTER) << HIGH);
                final double half = HALF * z - quarter;
                final double rest = 1.0 - quarter;
                cos = rest - (half - z * r);
            }
        }
        return cos;
    }

    /**
     * Returns the high word of the magnitude of an angle, checked against the limit.
     *
     * @param radians The angle, in radians.
     * @return The high 32 bits of the angle without its sign.
     * @throws IllegalArgumentException If the angle is over the limit, infinite or not a number.
     */
    private static int high(double radians)
    {
        final int high = (int) (Double.doubleToRawLongBits(radians) >>> HIGH) & MAGNITUDE;
        if (high > LIMIT)
        {
            throw new IllegalArgumentException("Angle beyond an eighth of a turn: " + radians);
        }
        return high;
    }

    /**
     * Private constructor.
     */
    private EighthTurn()
    {
        throw new UnsupportedOperationException();
    }
}
