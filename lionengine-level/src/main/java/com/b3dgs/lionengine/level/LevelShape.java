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
package com.b3dgs.lionengine.level;

import java.util.List;

import com.b3dgs.lionengine.Checks;

/**
 * A named shape of an object layer of a level: a point, a rectangle, a polygon or a polyline, for the triggers, the
 * areas and the patrols of a game (ADR-0380).
 *
 * <p>
 * The coordinates are the numbers of the shape in a row, in meters from the origin of the level, the bottom-left
 * corner of its cell {@code (0, 0)}, Y up: {@code [x, y]} for a point; {@code [x, y, width, height]} for a rectangle,
 * its bottom-left corner and its size, positive; {@code [x0, y0, x1, y1, ...]} for a polygon of three points or more,
 * closed, and for a polyline of two points or more, open.
 * </p>
 *
 * <p>
 * The points are read by {@link #getX(int)} and {@link #getY(int)}, a rectangle by {@link #getArea()}. Immutable: any
 * thread may read it.
 * </p>
 *
 * @param name The name of the shape, the name a game finds it by.
 * @param kind The kind of the shape.
 * @param coordinates The coordinates, in meters, in the order of the kind; unmodifiable.
 * @since 11.0.0
 */
public record LevelShape(String name, LevelShape.Kind kind, List<Double> coordinates)
{
    /** The index of the width of a rectangle. */
    private static final int WIDTH = 2;
    /** The index of the height of a rectangle. */
    private static final int HEIGHT = 3;
    /** The coordinates of a rectangle. */
    private static final int RECTANGLE_COUNT = 4;
    /** The fewest coordinates of a polygon: three points. */
    private static final int POLYGON_MIN = 6;
    /** The fewest coordinates of a polyline: two points. */
    private static final int POLYLINE_MIN = 4;

    /**
     * Creates a shape.
     *
     * @param name The name of the shape (never {@code null} or empty).
     * @param kind The kind of the shape (never {@code null}).
     * @param coordinates The coordinates, in meters, in the order of the kind (never {@code null}); copied.
     * @throws IllegalArgumentException If an argument is {@code null}, the name is empty, a coordinate is {@code null}
     *             or not finite, the number of coordinates does not fit the kind, or the size of a rectangle is not
     *             positive.
     */
    public LevelShape
    {
        LevelChecks.checkName(name, "Name");
        Checks.notNull(kind, "Kind");
        coordinates = LevelChecks.copy(coordinates, "Coordinates");
        final int count = coordinates.size();
        for (int i = 0; i < count; i++)
        {
            Checks.finite(coordinates.get(i).doubleValue(), "Coordinate");
        }
        if (!kind.fits(count))
        {
            throw new IllegalArgumentException("Coordinates of a " + kind + ": " + count);
        }
        if (kind == Kind.RECTANGLE
            && (coordinates.get(WIDTH).doubleValue() <= 0.0 || coordinates.get(HEIGHT).doubleValue() <= 0.0))
        {
            throw new IllegalArgumentException("Size of a rectangle not positive: " + coordinates);
        }
    }

    /**
     * Returns the number of points of the shape.
     *
     * @return The number of points: {@code 1} for a point and for a rectangle, whose point is its bottom-left corner.
     * @since 11.0.0
     */
    public int getPointCount()
    {
        return kind == Kind.RECTANGLE ? 1 : coordinates.size() / 2;
    }

    /**
     * Returns the horizontal position of a point of the shape.
     *
     * @param index The index of the point, in {@code [0, getPointCount())}.
     * @return The position, in meters; the left side of a rectangle.
     * @throws IndexOutOfBoundsException If the shape has no such point.
     * @since 11.0.0
     */
    public double getX(int index)
    {
        checkPoint(index);
        return coordinates.get(index * 2).doubleValue();
    }

    /**
     * Returns the vertical position of a point of the shape.
     *
     * @param index The index of the point, in {@code [0, getPointCount())}.
     * @return The position, in meters, Y up; the bottom side of a rectangle.
     * @throws IndexOutOfBoundsException If the shape has no such point.
     * @since 11.0.0
     */
    public double getY(int index)
    {
        checkPoint(index);
        return coordinates.get(index * 2 + 1).doubleValue();
    }

    /**
     * Returns the area of a rectangle.
     *
     * @return The area, the same as the one of a checkpoint or an exit.
     * @throws IllegalStateException If the shape is not a rectangle.
     * @since 11.0.0
     */
    public LevelArea getArea()
    {
        if (kind != Kind.RECTANGLE)
        {
            throw new IllegalStateException("Shape not a rectangle: " + name);
        }
        return new LevelArea(getX(0),
                             getY(0),
                             coordinates.get(WIDTH).doubleValue(),
                             coordinates.get(HEIGHT).doubleValue());
    }

    /**
     * Checks that the shape has a point.
     *
     * @param index The index of the point.
     * @throws IndexOutOfBoundsException If the shape has no such point.
     */
    private void checkPoint(int index)
    {
        if (index < 0 || index >= getPointCount())
        {
            throw new IndexOutOfBoundsException("Point " + index + " outside the shape " + name);
        }
    }

    /**
     * The kind of a shape: its member in a level file, {@code point}, {@code rectangle}, {@code polygon} or
     * {@code polyline}.
     *
     * @since 11.0.0
     */
    public enum Kind
    {
        /** A point: {@code [x, y]}. */
        POINT(2, 2),
        /** A rectangle: {@code [x, y, width, height]}, its bottom-left corner and its positive size. */
        RECTANGLE(RECTANGLE_COUNT, RECTANGLE_COUNT),
        /** A closed polygon of three points or more: {@code [x0, y0, x1, y1, x2, y2, ...]}. */
        POLYGON(POLYGON_MIN, Integer.MAX_VALUE),
        /** An open polyline of two points or more: {@code [x0, y0, x1, y1, ...]}. */
        POLYLINE(POLYLINE_MIN, Integer.MAX_VALUE);

        /** The fewest coordinates. */
        private final int min;
        /** The most coordinates. */
        private final int max;

        /**
         * Creates a kind.
         *
         * @param min The fewest coordinates.
         * @param max The most coordinates.
         */
        Kind(int min, int max)
        {
            this.min = min;
            this.max = max;
        }

        /**
         * Tells whether a number of coordinates fits the kind: within its range, and even.
         *
         * @param count The number of coordinates.
         * @return {@code true} if it fits.
         */
        boolean fits(int count)
        {
            return count >= min && count <= max && count % 2 == 0;
        }
    }
}
