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
package com.b3dgs.lionengine.graphics;

import com.b3dgs.lionengine.EighthTurn;

/**
 * Sines and cosines of angles in degrees, the same bits on every platform and without allocation (REQ-DET-003,
 * ADR-0211, ADR-0292).
 *
 * <p>
 * The angle is reduced to {@code [0, 45]} degrees in its octant, exactly, before {@link EighthTurn} computes the sine
 * or the cosine: the bits of {@link StrictMath} on that range, without its reduction of a larger angle, which may
 * allocate (the same rule as {@link com.b3dgs.lionengine.Easing#SINE_IN_OUT}).
 * </p>
 */
final class ParticleAngles
{
    /** Degrees of a turn. */
    private static final double TURN = 360.0;
    /** Degrees of a quarter turn. */
    private static final double QUARTER = 90.0;
    /** Degrees of an eighth of a turn. */
    private static final double EIGHTH = 45.0;
    /** Radians per degree. */
    private static final double RADIANS = Math.PI / 180.0;
    /** Last quadrant of a turn. */
    private static final int LAST_QUADRANT = 3;

    /**
     * Returns the sine of an angle.
     *
     * @param degrees The angle, in degrees, finite.
     * @return The sine.
     * @throws IllegalArgumentException If the angle is infinite or not a number.
     */
    static double sin(double degrees)
    {
        double angle = degrees % TURN;
        if (angle < 0.0)
        {
            angle += TURN;
        }
        final int quadrant = Math.min(LAST_QUADRANT, (int) (angle / QUARTER));
        final double rest = angle - quadrant * QUARTER;
        return switch (quadrant)
        {
            case 0 -> sinQuarter(rest);
            case 1 -> sinQuarter(QUARTER - rest);
            case 2 -> -sinQuarter(rest);
            default -> -sinQuarter(QUARTER - rest);
        };
    }

    /**
     * Returns the cosine of an angle.
     *
     * @param degrees The angle, in degrees, finite.
     * @return The cosine.
     * @throws IllegalArgumentException If the angle is infinite or not a number.
     */
    static double cos(double degrees)
    {
        return sin(degrees + QUARTER);
    }

    /**
     * Returns the sine of an angle of the first quadrant.
     *
     * @param degrees The angle, in degrees, in {@code [0, 90]}.
     * @return The sine.
     */
    private static double sinQuarter(double degrees)
    {
        if (degrees <= EIGHTH)
        {
            return EighthTurn.sin(degrees * RADIANS);
        }
        return EighthTurn.cos((QUARTER - degrees) * RADIANS);
    }

    /**
     * Private constructor.
     */
    private ParticleAngles()
    {
        throw new UnsupportedOperationException();
    }
}
