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
package com.b3dgs.lionengine.traits;

import com.b3dgs.lionengine.physics.Box;
import com.b3dgs.lionengine.physics.ShapeQuery;

/**
 * The solid shapes of a room for the flock tests: boxes found by the strict overlap of the queried area, in their
 * order, without allocation (REQ-STD-020, ADR-0262).
 */
final class FlockWalls implements ShapeQuery
{
    /** The boxes. */
    private final Box[] boxes;

    /**
     * Creates the shapes.
     *
     * @param boxes The boxes, copied.
     */
    FlockWalls(Box... boxes)
    {
        this.boxes = new Box[boxes.length];
        for (int i = 0; i < boxes.length; i++)
        {
            this.boxes[i] = new Box(boxes[i].getX(), boxes[i].getY(), boxes[i].getWidth(), boxes[i].getHeight());
        }
    }

    /**
     * Creates the four walls of a room, one meter thick, around its inside.
     *
     * @param width The width of the inside, from {@code x = 0}, in meters.
     * @param height The height of the inside, from {@code y = 0}, in meters.
     * @return The walls.
     */
    static FlockWalls room(double width, double height)
    {
        return new FlockWalls(new Box(width * 0.5, -0.5, width + 2.0, 1.0),
                              new Box(width * 0.5, height + 0.5, width + 2.0, 1.0),
                              new Box(-0.5, height * 0.5, 1.0, height + 2.0),
                              new Box(width + 0.5, height * 0.5, 1.0, height + 2.0));
    }

    /**
     * Tells if a box overlaps a wall.
     *
     * @param box The box.
     * @return {@code true} if a wall overlaps the box.
     */
    boolean overlaps(Box box)
    {
        boolean overlaps = false;
        for (final Box wall : boxes)
        {
            overlaps |= wall.overlaps(box);
        }
        return overlaps;
    }

    @Override
    public int query(Box area, Box[] results)
    {
        int count = 0;
        for (final Box box : boxes)
        {
            if (box.overlaps(area))
            {
                if (count < results.length)
                {
                    results[count].set(box);
                }
                count++;
            }
        }
        return count;
    }
}
