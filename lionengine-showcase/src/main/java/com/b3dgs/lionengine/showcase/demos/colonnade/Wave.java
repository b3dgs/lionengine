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
package com.b3dgs.lionengine.showcase.demos.colonnade;

/**
 * A smooth wave for the slow motions of the demo, the sway of the walker and the drift of the fireflies: two arcs of
 * parabola per turn, close to a sine (ADR-0304).
 *
 * <p>
 * Additions and multiplications only: the same bits on every platform, and nothing allocated, whatever the process
 * computed before.
 * </p>
 */
final class Wave
{
    /** Half a turn. */
    private static final double HALF = 0.5;
    /** Factor that brings the top of an arc to {@code 1}. */
    private static final double TOP = 16.0;

    /**
     * Returns the wave at a number of turns.
     *
     * @param turns The angle, in turns, finite: {@code 0} and each whole number give {@code 0}, a quarter of a turn
     *            {@code 1}, half a turn {@code 0} and three quarters {@code -1}.
     * @return The value, in [-1, 1].
     */
    static double at(double turns)
    {
        final double turn = turns - Math.floor(turns);
        final double half = turn < HALF ? turn : turn - HALF;
        final double arc = TOP * half * (HALF - half);
        return turn < HALF ? arc : -arc;
    }

    /**
     * Private constructor.
     */
    private Wave()
    {
        throw new UnsupportedOperationException();
    }
}
