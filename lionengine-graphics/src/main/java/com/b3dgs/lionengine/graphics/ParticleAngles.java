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

/**
 * Sines and cosines of angles in degrees, the same bits on every platform and without allocation (REQ-DET-003,
 * ADR-0209).
 *
 * <p>
 * The angle is reduced to {@code [0, 45]} degrees in its octant, exactly, before {@link StrictMath} computes the sine
 * or the cosine: on that range neither reduces its argument, which would allocate (the same rule as
 * {@link com.b3dgs.lionengine.Easing#SINE_IN_OUT}).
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
            return StrictMath.sin(degrees * RADIANS);
        }
        return StrictMath.cos((QUARTER - degrees) * RADIANS);
    }

    /**
     * Private constructor.
     */
    private ParticleAngles()
    {
        throw new UnsupportedOperationException();
    }
}
