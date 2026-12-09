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
 * Sines and cosines of large angles computed by {@link StrictMath} in a loop: the state of a process in which the
 * sine {@link StrictMath} computes for a small angle may allocate (ADR-0292).
 *
 * <p>
 * On the JDK, the code of {@link StrictMath#sin(double)} and {@link StrictMath#cos(double)} creates a small array at
 * its entry, which only the reduction of a large angle uses. Once the process has run that reduction many times, the
 * JIT compiler no longer removes the array from the callers it compiles afterwards, and each of their calls
 * allocates 32 bytes, even for a small angle. A test that proves a sine allocates nothing calls
 * {@link #compute()} first: the engine code must hold whatever a game, a library or an earlier test computed.
 * </p>
 */
public final class LargeAngles
{
    /** Angles computed. */
    private static final int ANGLES = 100_000;
    /** First angle, in radians: far beyond a quarter of pi. */
    private static final double FIRST = 1.0e6;

    /**
     * Computes the sines and the cosines of large angles with {@link StrictMath}.
     *
     * @return The sum of the values, so that the loop is not removed.
     */
    public static double compute()
    {
        double sum = 0.0;
        for (int i = 0; i < ANGLES; i++)
        {
            sum += StrictMath.sin(FIRST + i) + StrictMath.cos(FIRST + i);
        }
        return sum;
    }

    /**
     * Private constructor.
     */
    private LargeAngles()
    {
        throw new UnsupportedOperationException();
    }
}
