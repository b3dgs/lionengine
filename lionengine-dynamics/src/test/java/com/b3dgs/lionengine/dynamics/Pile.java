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

import com.b3dgs.lionengine.physics.ConvexPolygon;

/**
 * A pile of boxes, circles and polygons in rows, each row shifted, for the scenes of many contacts.
 */
final class Pile
{
    /** Columns of the pile. */
    static final int COLUMNS = 8;
    /** Rows of the pile. */
    static final int ROWS = 6;

    /**
     * Adds the bodies of the pile to a scene, above the ground at {@code y = 0}.
     *
     * @param scene The scene.
     * @return The body IDs.
     */
    static long[] create(Scene scene)
    {
        final long[] ids = new long[COLUMNS * ROWS];
        for (int row = 0; row < ROWS; row++)
        {
            final double shift = row % 2 * 0.25;
            for (int column = 0; column < COLUMNS; column++)
            {
                final double x = column * 1.1 - COLUMNS / 2.0 + shift;
                final double y = 0.5 + row * 1.2;
                final int kind = (row + column) % 3;
                final long id;
                if (kind == 0)
                {
                    id = scene.addBox(BodyType.DYNAMIC, x, y, 0.5, 0.4);
                }
                else if (kind == 1)
                {
                    id = scene.addCircle(BodyType.DYNAMIC, x, y, 0.45);
                }
                else
                {
                    id = scene.add(BodyType.DYNAMIC, x, y, 10.0 * row, new ConvexPolygon(new double[]
                    {
                        -0.5, -0.4, 0.5, -0.4, 0.3, 0.4, -0.3, 0.4
                    }));
                }
                ids[row * COLUMNS + column] = id;
            }
        }
        return ids;
    }

    /**
     * No instance.
     */
    private Pile()
    {
        throw new UnsupportedOperationException();
    }
}
