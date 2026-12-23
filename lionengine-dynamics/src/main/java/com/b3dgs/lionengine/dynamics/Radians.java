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
package com.b3dgs.lionengine.dynamics;

/**
 * The angles and the angular speeds of the solver, in radians, from and to the degrees of the traits, with the same
 * bits on every platform (REQ-DET-003, ADR-0476).
 *
 * <p>
 * The conversions multiply by a constant, with the bits of {@link Math#toRadians(double)} and {@link
 * Math#toDegrees(double)} of the JDK since Java 9; those of an older library, as on Android API 26, divide by {@code
 * 180} first and round another way. Stateless; allocates nothing.
 * </p>
 */
final class Radians
{
    /** Degrees of a half turn. */
    private static final double HALF_TURN = 180.0;
    /** Radians per degree. */
    private static final double PER_DEGREE = Math.PI / HALF_TURN;
    /** Degrees per radian. */
    private static final double DEGREES = HALF_TURN / Math.PI;

    /**
     * Converts an angle or an angular speed from degrees.
     *
     * @param degrees The value, in degrees.
     * @return The value, in radians.
     */
    static double fromDegrees(double degrees)
    {
        return degrees * PER_DEGREE;
    }

    /**
     * Converts an angle or an angular speed to degrees.
     *
     * @param radians The value, in radians.
     * @return The value, in degrees.
     */
    static double toDegrees(double radians)
    {
        return radians * DEGREES;
    }

    /**
     * No instance.
     */
    private Radians()
    {
        throw new UnsupportedOperationException();
    }
}
