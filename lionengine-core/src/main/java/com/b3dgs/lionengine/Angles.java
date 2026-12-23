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
 * Sine, cosine and reduction of angles in degrees, the unit of the angles of the engine, with the same bits on every
 * platform and without allocation (REQ-DET-003, REQ-PERF-001, ADR-0292, ADR-0461).
 *
 * <p>
 * The angle, of any finite magnitude, is brought into one turn, then into {@code [0, 45]} degrees by the symmetries of
 * the circle, before {@link EighthTurn} computes the sine or the cosine: the bits of {@link StrictMath} on that range,
 * without its own reduction of a larger angle, which may allocate at each call. The quarter turns are exact: the sine
 * of {@code 90} is {@code 1} and the one of {@code 180} is zero. The rules of a game and everything that must be the
 * same on every platform use it in place of {@link Math#sin(double)} and {@link StrictMath#sin(double)}.
 * </p>
 *
 * <p>
 * Stateless and thread-safe.
 * </p>
 *
 * @since 11.0.0
 */
public final class Angles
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
     * Returns the sine of an angle. Allocates nothing.
     *
     * @param degrees The angle, in degrees, finite.
     * @return The sine, in {@code [-1, 1]}.
     * @throws IllegalArgumentException If the angle is infinite or not a number.
     */
    public static double sin(double degrees)
    {
        final double angle = reduce(degrees);
        final int quadrant = quadrant(angle);
        final double rest = angle - quadrant * QUARTER;
        return switch (quadrant)
        {
            case 0 -> sinQuarter(rest);
            case 1 -> cosQuarter(rest);
            case 2 -> -sinQuarter(rest);
            default -> -cosQuarter(rest);
        };
    }

    /**
     * Returns the cosine of an angle. Allocates nothing.
     *
     * @param degrees The angle, in degrees, finite.
     * @return The cosine, in {@code [-1, 1]}.
     * @throws IllegalArgumentException If the angle is infinite or not a number.
     */
    public static double cos(double degrees)
    {
        final double angle = reduce(degrees);
        final int quadrant = quadrant(angle);
        final double rest = angle - quadrant * QUARTER;
        return switch (quadrant)
        {
            case 0 -> cosQuarter(rest);
            case 1 -> -sinQuarter(rest);
            case 2 -> -cosQuarter(rest);
            default -> sinQuarter(rest);
        };
    }

    /**
     * Returns the angle of the same direction in one turn. Allocates nothing.
     *
     * @param degrees The angle, in degrees, finite.
     * @return The angle, in degrees, in {@code [0, 360)}.
     * @throws IllegalArgumentException If the angle is infinite or not a number.
     */
    public static double normalize(double degrees)
    {
        Checks.finite(degrees, "Angle");
        final double angle = reduce(degrees);
        // An angle just under zero, a tiny negative one, rounds to the whole turn; a negative zero is zero.
        return angle > 0.0 && angle < TURN ? angle : 0.0;
    }

    /**
     * Returns the angle of the same direction in one turn, its end included.
     *
     * @param degrees The angle, in degrees.
     * @return The angle, in {@code [0, 360]}, a zero keeping its sign; not a number for an angle that is not finite.
     */
    private static double reduce(double degrees)
    {
        // An angle already in one turn is its own remainder, bit for bit: the division is spared (ADR-0488).
        if (degrees >= 0.0 && degrees < TURN)
        {
            return degrees;
        }
        final double angle = degrees % TURN;
        return angle < 0.0 ? angle + TURN : angle;
    }

    /**
     * Returns the quadrant of an angle.
     *
     * @param angle The angle, in degrees, in {@code [0, 360]}, or not a number.
     * @return The quadrant, from {@code 0} to {@code 3}, {@code 0} for an angle that is not a number.
     */
    private static int quadrant(double angle)
    {
        return Math.min(LAST_QUADRANT, (int) (angle / QUARTER));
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
     * Returns the cosine of an angle of the first quadrant.
     *
     * @param degrees The angle, in degrees, in {@code [0, 90]}.
     * @return The cosine.
     */
    private static double cosQuarter(double degrees)
    {
        if (degrees <= EIGHTH)
        {
            return EighthTurn.cos(degrees * RADIANS);
        }
        return EighthTurn.sin((QUARTER - degrees) * RADIANS);
    }

    /**
     * Private constructor.
     */
    private Angles()
    {
        throw new UnsupportedOperationException();
    }
}
