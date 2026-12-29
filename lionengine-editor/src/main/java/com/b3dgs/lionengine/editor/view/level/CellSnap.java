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
package com.b3dgs.lionengine.editor.view.level;

import java.util.List;

import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelCells;

/**
 * The positions the object tools snap to in a level (level-format.md, "Level tab", REQ-MAP-028): half a tile on a
 * square grid; on another one, half the distance between the centers of the cells on each axis, from a center, so that
 * every center is one of them, and every corner and middle of a side of a diamond.
 */
final class CellSnap
{
    /** Half. */
    private static final double HALF = 0.5;

    /**
     * Returns a value on a regular scale.
     *
     * @param value The value.
     * @param origin A value of the scale.
     * @param step The step of the scale, positive.
     * @return The nearest value of the scale.
     */
    private static double round(double value, double origin, double step)
    {
        return origin + Math.rint((value - origin) / step) * step;
    }

    /** The horizontal position of a point of the scale. */
    private final double originX;
    /** The vertical position of a point of the scale. */
    private final double originY;
    /** The horizontal step, in meters. */
    private final double stepX;
    /** The vertical step, in meters. */
    private final double stepY;

    /**
     * Creates the positions of a level.
     *
     * @param level The level.
     */
    CellSnap(Level level)
    {
        super();

        // The first cells of a flat ground: the heights of the level and its size do not change the scale.
        final LevelCells cells = new LevelCells(new Level(2, 2, level.tileSize(), List.of(), null, null, level.grid()));
        if (cells.getLayout() == null)
        {
            originX = 0.0;
            originY = 0.0;
            stepX = level.tileSize() * HALF;
            stepY = stepX;
        }
        else
        {
            originX = cells.getCenterX(0, 0);
            originY = cells.getCenterY(0, 0);
            stepX = Math.abs(cells.getCenterX(1, 0) - originX) * HALF;
            stepY = Math.abs(cells.getCenterY(0, 1) - originY) * HALF;
        }
    }

    /**
     * Returns a horizontal position snapped.
     *
     * @param x The position, in meters.
     * @return The nearest position of the scale, in meters.
     */
    double toX(double x)
    {
        return round(x, originX, stepX);
    }

    /**
     * Returns a vertical position snapped.
     *
     * @param y The position, in meters.
     * @return The nearest position of the scale, in meters.
     */
    double toY(double y)
    {
        return round(y, originY, stepY);
    }

    /**
     * Returns a horizontal distance snapped.
     *
     * @param dx The distance, in meters.
     * @return The nearest number of steps, in meters.
     */
    double toDistanceX(double dx)
    {
        return round(dx, 0.0, stepX);
    }

    /**
     * Returns a vertical distance snapped.
     *
     * @param dy The distance, in meters.
     * @return The nearest number of steps, in meters.
     */
    double toDistanceY(double dy)
    {
        return round(dy, 0.0, stepY);
    }
}
