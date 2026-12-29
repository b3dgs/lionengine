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
 * Powers of the requantization, the same on every platform.
 */
final class Powers
{
    /** Quarters of a power of two in a power of two, as a shift. */
    private static final int QUARTER_SHIFT = 2;
    /** Mask of the quarters. */
    private static final int QUARTER_MASK = 3;
    /** Largest quantized value: 15 and 13 extra bits. */
    private static final int MAX_VALUE = 15 + (1 << 13) - 1;
    /** The powers of two of 0, 1, 2 and 3 quarters. */
    private static final double[] QUARTERS =
    {
        1.0, Math.sqrt(Math.sqrt(2.0)), Math.sqrt(2.0),
        Math.sqrt(2.0) * Math.sqrt(Math.sqrt(2.0))
    };
    /** The quantized values to the power of 4/3. */
    private static final double[] VALUES = createValues();

    /**
     * Creates the powers of the quantized values.
     *
     * @return The powers.
     */
    private static double[] createValues()
    {
        final double[] values = new double[MAX_VALUE + 1];
        for (int i = 0; i < values.length; i++)
        {
            values[i] = i * StrictMath.cbrt(i);
        }
        return values;
    }

    /**
     * Returns a power of two.
     *
     * @param quarters The exponent, in quarters.
     * @return The power.
     */
    static double quarter(int quarters)
    {
        return Math.scalb(QUARTERS[quarters & QUARTER_MASK], quarters >> QUARTER_SHIFT);
    }

    /**
     * Returns a quantized value to the power of 4/3, with its sign.
     *
     * @param value The quantized value.
     * @return The power.
     */
    static double value(int value)
    {
        return value < 0 ? -VALUES[-value] : VALUES[value];
    }

    /**
     * Private constructor.
     */
    private Powers()
    {
        throw new UnsupportedOperationException();
    }
}
