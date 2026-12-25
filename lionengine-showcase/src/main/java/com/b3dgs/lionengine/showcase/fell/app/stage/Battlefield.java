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
package com.b3dgs.lionengine.showcase.fell.app.stage;

import com.b3dgs.lionengine.Angles;
import com.b3dgs.lionengine.camera.Projection;

/**
 * The ground of the far battle, between the standing stones and the forest: a row on two rises, two on the moor, and
 * the lane of the riders between these. Everything there is drawn at its own size: a man is not smaller when the camera
 * goes back, as the forest behind him.
 */
final class Battlefield
{
    /** Number of rows of companies, from the farthest. */
    static final int ROWS = 3;
    /** Lane of the riders. */
    static final int LANE = 3;

    /** Depth of each row, then of the lane, in meters. */
    private static final double[] DEPTHS =
    {
        32.0, 26.0, 20.0, 23.0
    };
    /** Middle of each rise from that of the arena, half its width and its height, in pixels, as in its picture. */
    private static final double[][] RISES =
    {
        {
            -92.0, 137.0, 14.0
        },
        {
            107.0, 122.0, 11.0
        }
    };
    /** Degrees from the top of a rise to its foot, for the square of a cosine. */
    private static final double FOOT = 90.0;

    /** The projection. */
    private final Projection projection;

    /**
     * Creates the ground.
     *
     * @param projection The projection.
     */
    Battlefield(Projection projection)
    {
        super();

        this.projection = projection;
    }

    /**
     * Returns the column of a place.
     *
     * @param row The row.
     * @param x The place along the arena, in meters.
     * @return The column, a whole one.
     */
    double getColumn(int row, double x)
    {
        return Math.rint(projection.toScreenX(x, DEPTHS[row]));
    }

    /**
     * Returns the line of the moor at a row, without its rises.
     *
     * @param row The row.
     * @return The line, a whole one.
     */
    double getFoot(int row)
    {
        return Math.rint(projection.toScreenY(0.0, DEPTHS[row]));
    }

    /**
     * Returns the line of the ground at a place.
     *
     * @param row The row.
     * @param x The place along the arena, in meters.
     * @return The line, a whole one.
     */
    double getLine(int row, double x)
    {
        final double line = getFoot(row);
        return row == 0 ? line - getRise(getColumn(row, x) - getColumn(row, 0.0)) : line;
    }

    /**
     * Returns the height of the rises.
     *
     * @param column The column from the middle of the arena.
     * @return The height, in whole pixels.
     */
    static double getRise(double column)
    {
        double height = 0.0;
        for (final double[] rise : RISES)
        {
            final double away = Math.min(1.0, Math.abs(column - rise[0]) / rise[1]);
            final double part = Angles.cos(FOOT * away);
            height = Math.max(height, rise[2] * part * part);
        }
        return Math.floor(height + 1.0 / 2.0);
    }
}
