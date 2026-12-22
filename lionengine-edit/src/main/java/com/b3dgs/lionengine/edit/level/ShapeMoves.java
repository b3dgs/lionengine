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
package com.b3dgs.lionengine.edit.level;

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.level.LevelShape;

/**
 * The shapes of a level moved (ADR-0382): a shape translated, or one of its points moved. In meters, Y up. The points
 * of a shape are those of its coordinates: one for a point, those of a polygon or a polyline in order; a rectangle has
 * two, {@code 0} its bottom-left corner and {@code 1} its top-right corner, the other corner staying in place when one
 * moves.
 */
final class ShapeMoves
{
    /** The index of the width of a rectangle. */
    private static final int WIDTH = 2;
    /** The index of the height of a rectangle. */
    private static final int HEIGHT = 3;
    /** Error start: a point the shape does not have. */
    private static final String ERROR_POINT = "Invalid point of the shape: ";

    /**
     * Returns a shape translated.
     *
     * @param shape The shape.
     * @param dx The horizontal translation, in meters.
     * @param dy The vertical translation, in meters, Y up.
     * @return The shape translated, of the same size.
     * @throws IllegalArgumentException If a coordinate is no longer finite.
     */
    static LevelShape translate(LevelShape shape, double dx, double dy)
    {
        final List<Double> moved = new ArrayList<>(shape.coordinates());
        int count = moved.size();
        if (shape.kind() == LevelShape.Kind.RECTANGLE)
        {
            count = WIDTH;
        }
        for (int i = 0; i < count; i += 2)
        {
            moved.set(i, Double.valueOf(moved.get(i).doubleValue() + dx));
            moved.set(i + 1, Double.valueOf(moved.get(i + 1).doubleValue() + dy));
        }
        return new LevelShape(shape.name(), shape.kind(), moved);
    }

    /**
     * Returns a shape with one of its points moved.
     *
     * @param shape The shape.
     * @param point The index of the point, from {@code 0}.
     * @param x The horizontal position of the point, in meters.
     * @param y The vertical position of the point, in meters, Y up.
     * @return The shape with the point moved.
     * @throws IllegalArgumentException If the shape has no such point, a coordinate is not finite, or a rectangle would
     *             not have a positive size.
     */
    static LevelShape movePoint(LevelShape shape, int point, double x, double y)
    {
        final List<Double> moved = new ArrayList<>(shape.coordinates());
        if (shape.kind() == LevelShape.Kind.RECTANGLE)
        {
            moveCorner(moved, point, x, y);
        }
        else if (point >= 0 && point < moved.size() / 2)
        {
            moved.set(point * 2, Double.valueOf(x));
            moved.set(point * 2 + 1, Double.valueOf(y));
        }
        else
        {
            throw new IllegalArgumentException(ERROR_POINT + point);
        }
        return new LevelShape(shape.name(), shape.kind(), moved);
    }

    /**
     * Moves a corner of a rectangle, the other corner in place.
     *
     * @param coordinates The coordinates of the rectangle, changed.
     * @param point The corner: {@code 0} the bottom-left one, {@code 1} the top-right one.
     * @param x The horizontal position of the corner, in meters.
     * @param y The vertical position of the corner, in meters.
     * @throws IllegalArgumentException If the corner is neither {@code 0} nor {@code 1}.
     */
    private static void moveCorner(List<Double> coordinates, int point, double x, double y)
    {
        final double left = coordinates.get(0).doubleValue();
        final double bottom = coordinates.get(1).doubleValue();
        final double right = left + coordinates.get(WIDTH).doubleValue();
        final double top = bottom + coordinates.get(HEIGHT).doubleValue();
        switch (point)
        {
            case 0 -> setRectangle(coordinates, x, y, right - x, top - y);
            case 1 -> setRectangle(coordinates, left, bottom, x - left, y - bottom);
            default -> throw new IllegalArgumentException(ERROR_POINT + point);
        }
    }

    /**
     * Sets the coordinates of a rectangle.
     *
     * @param coordinates The coordinates of the rectangle, changed.
     * @param left The horizontal position of its bottom-left corner, in meters.
     * @param bottom The vertical position of its bottom-left corner, in meters.
     * @param width The width, in meters.
     * @param height The height, in meters.
     */
    private static void setRectangle(List<Double> coordinates, double left, double bottom, double width, double height)
    {
        coordinates.set(0, Double.valueOf(left));
        coordinates.set(1, Double.valueOf(bottom));
        coordinates.set(WIDTH, Double.valueOf(width));
        coordinates.set(HEIGHT, Double.valueOf(height));
    }

    /**
     * Private constructor.
     */
    private ShapeMoves()
    {
        throw new UnsupportedOperationException();
    }
}
