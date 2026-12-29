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
package com.b3dgs.lionengine.showcase.ridge;

/**
 * The top of each column of the ground, read once for many arcs: a move over it meets no ground, without a look at the
 * tiles.
 */
final class Skyline
{
    /** The top of each column, in meters. */
    private final double[] tops = new double[Tuning.COLUMNS];

    /**
     * Creates the skyline, flat; {@link #refresh(Ground)} reads it.
     */
    Skyline()
    {
        super();
    }

    /**
     * Reads the ground.
     *
     * @param ground The ground.
     */
    void refresh(Ground ground)
    {
        for (int column = 0; column < tops.length; column++)
        {
            tops[column] = ground.getSurface(column);
        }
    }

    /**
     * Tells whether a small square stays over the ground along a move.
     *
     * @param x The start, horizontal center, in meters.
     * @param y The start, vertical center, in meters.
     * @param dx The horizontal move, in meters.
     * @param dy The vertical move, in meters.
     * @param half Half of the side of the square, in meters.
     * @return {@code true} if every column it passes is lower.
     */
    boolean isUnder(double x, double y, double dx, double dy, double half)
    {
        final double bottom = Math.min(y, y + dy) - half;
        final int first = Math.max(0, (int) Math.floor((Math.min(x, x + dx) - half) / Tuning.TILE));
        final int last = Math.min(tops.length - 1, (int) Math.floor((Math.max(x, x + dx) + half) / Tuning.TILE));
        boolean under = true;
        for (int column = first; column <= last && under; column++)
        {
            under = tops[column] <= bottom;
        }
        return under;
    }
}
