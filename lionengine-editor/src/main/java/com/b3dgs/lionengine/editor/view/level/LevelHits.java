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

import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.util.List;
import java.util.function.Predicate;

import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelObject;
import com.b3dgs.lionengine.level.LevelShape;
import com.b3dgs.lionengine.level.ObjectLayer;

/**
 * What lies under a point of a level (level-format.md "The level tab", decision 22, ADR-0391): the object or the shape
 * a click of the select tool picks, and the point of a shape a drag moves. Positions in meters from the origin of the
 * level, Y up.
 *
 * <p>
 * An object is under a point within half a tile, or within the tolerance when it is larger, on each axis of its
 * position; a point shape within the tolerance of its point; a rectangle inside it or within the tolerance of its
 * sides; a polygon inside it or within the tolerance of its sides; a polyline within the tolerance of a segment. The
 * points of a shape are those of its coordinates, a rectangle having two: its bottom-left corner, then its top-right
 * corner, as {@code LevelEdits.movePoint} names them.
 * </p>
 *
 * @since 11.0.0
 */
public final class LevelHits
{
    /** No point. */
    static final int NO_POINT = -1;
    /** Half. */
    private static final double HALF = 0.5;
    /** The index of the width of a rectangle. */
    private static final int WIDTH = 2;
    /** The index of the height of a rectangle. */
    private static final int HEIGHT = 3;

    /**
     * Returns the object or the shape under a point: the object layers from the top one shown, in each its objects
     * from the last, then its shapes from the last.
     *
     * @param level The level, {@code null} for none.
     * @param shown Tells whether a layer of a name is shown.
     * @param x The horizontal position, in meters.
     * @param y The vertical position, in meters.
     * @param tolerance The distance a point may be from a shape, in meters.
     * @return The item, {@code null} if none.
     */
    static LevelItem find(Level level, Predicate<String> shown, double x, double y, double tolerance)
    {
        LevelItem found = null;
        if (level != null)
        {
            final double radius = Math.max(tolerance, level.tileSize() * HALF);
            for (int layer = level.layers().size() - 1; layer >= 0 && found == null; layer--)
            {
                if (level.layers().get(layer) instanceof final ObjectLayer objects && shown.test(objects.name()))
                {
                    found = find(objects, layer, x, y, radius, tolerance);
                }
            }
        }
        return found;
    }

    /**
     * Tells whether an object is under a point.
     *
     * @param object The object.
     * @param x The horizontal position, in meters.
     * @param y The vertical position, in meters.
     * @param radius The half side of the square of the object, in meters.
     * @return {@code true} if the point is in the square of the object.
     */
    static boolean hits(LevelObject object, double x, double y, double radius)
    {
        return Math.abs(x - object.x()) <= radius && Math.abs(y - object.y()) <= radius;
    }

    /**
     * Tells whether a shape is under a point.
     *
     * @param shape The shape.
     * @param x The horizontal position, in meters.
     * @param y The vertical position, in meters.
     * @param tolerance The distance a point may be from the shape, in meters.
     * @return {@code true} if the shape is under the point.
     */
    static boolean hits(LevelShape shape, double x, double y, double tolerance)
    {
        final List<Double> c = shape.coordinates();
        return switch (shape.kind())
        {
            case POINT -> Math.hypot(x - c.get(0).doubleValue(), y - c.get(1).doubleValue()) <= tolerance;
            case RECTANGLE -> isInRectangle(c, x, y, tolerance);
            case POLYGON -> toPath(c).contains(x, y) || isNear(c, true, x, y, tolerance);
            default -> isNear(c, false, x, y, tolerance);
        };
    }

    /**
     * Returns the point of a shape under a point.
     *
     * @param shape The shape.
     * @param x The horizontal position, in meters.
     * @param y The vertical position, in meters.
     * @param tolerance The distance a point may be from the point of the shape, in meters.
     * @return The index of the nearest point of the shape within the tolerance, {@link #NO_POINT} if none.
     */
    static int findPoint(LevelShape shape, double x, double y, double tolerance)
    {
        final double[] points = getPoints(shape);
        int found = NO_POINT;
        double nearest = tolerance;
        for (int i = 0; i < points.length / 2; i++)
        {
            final double distance = Math.hypot(x - points[2 * i], y - points[2 * i + 1]);
            if (distance <= nearest)
            {
                nearest = distance;
                found = i;
            }
        }
        return found;
    }

    /**
     * Returns the points of a shape.
     *
     * @param shape The shape.
     * @return The positions of its points, in meters, {@code x} then {@code y} of each: its coordinates, or the
     *         bottom-left then the top-right corner of a rectangle; a new array.
     */
    public static double[] getPoints(LevelShape shape)
    {
        final List<Double> c = shape.coordinates();
        final double[] points;
        if (shape.kind() == LevelShape.Kind.RECTANGLE)
        {
            final double left = c.get(0).doubleValue();
            final double bottom = c.get(1).doubleValue();
            points = new double[]
            {
                left, bottom, left + c.get(WIDTH).doubleValue(), bottom + c.get(HEIGHT).doubleValue()
            };
        }
        else
        {
            points = new double[c.size()];
            for (int i = 0; i < points.length; i++)
            {
                points[i] = c.get(i).doubleValue();
            }
        }
        return points;
    }

    /**
     * Returns the item of an object layer under a point.
     *
     * @param objects The layer.
     * @param layer The index of the layer.
     * @param x The horizontal position, in meters.
     * @param y The vertical position, in meters.
     * @param radius The half side of the square of an object, in meters.
     * @param tolerance The distance a point may be from a shape, in meters.
     * @return The item, {@code null} if none.
     */
    private static LevelItem find(ObjectLayer objects, int layer, double x, double y, double radius, double tolerance)
    {
        LevelItem found = null;
        for (int i = objects.objects().size() - 1; i >= 0 && found == null; i--)
        {
            if (hits(objects.objects().get(i), x, y, radius))
            {
                found = new LevelItem(layer, false, i);
            }
        }
        for (int i = objects.shapes().size() - 1; i >= 0 && found == null; i--)
        {
            if (hits(objects.shapes().get(i), x, y, tolerance))
            {
                found = new LevelItem(layer, true, i);
            }
        }
        return found;
    }

    /**
     * Tells whether a point is in a rectangle grown by a tolerance.
     *
     * @param c The coordinates of the rectangle.
     * @param x The horizontal position, in meters.
     * @param y The vertical position, in meters.
     * @param tolerance The growth, in meters.
     * @return {@code true} if inside.
     */
    private static boolean isInRectangle(List<Double> c, double x, double y, double tolerance)
    {
        final double left = c.get(0).doubleValue() - tolerance;
        final double bottom = c.get(1).doubleValue() - tolerance;
        final double right = c.get(0).doubleValue() + c.get(WIDTH).doubleValue() + tolerance;
        final double top = c.get(1).doubleValue() + c.get(HEIGHT).doubleValue() + tolerance;
        final boolean horizontal = x >= left && x <= right;
        return horizontal && y >= bottom && y <= top;
    }

    /**
     * Tells whether a point is near a segment of a path.
     *
     * @param c The coordinates of the points of the path.
     * @param closed {@code true} for a closed path, the last point joined to the first.
     * @param x The horizontal position, in meters.
     * @param y The vertical position, in meters.
     * @param tolerance The distance, in meters.
     * @return {@code true} if a segment is within the distance.
     */
    private static boolean isNear(List<Double> c, boolean closed, double x, double y, double tolerance)
    {
        final int count = c.size() / 2;
        final int segments = closed ? count : count - 1;
        boolean near = false;
        for (int i = 0; i < segments && !near; i++)
        {
            final int next = (i + 1) % count;
            near = Line2D.ptSegDist(c.get(2 * i).doubleValue(),
                                    c.get(2 * i + 1).doubleValue(),
                                    c.get(2 * next).doubleValue(),
                                    c.get(2 * next + 1).doubleValue(),
                                    x,
                                    y) <= tolerance;
        }
        return near;
    }

    /**
     * Returns the closed path of the points of a polygon.
     *
     * @param c The coordinates of its points.
     * @return The path.
     */
    private static Path2D toPath(List<Double> c)
    {
        final Path2D.Double path = new Path2D.Double();
        path.moveTo(c.get(0).doubleValue(), c.get(1).doubleValue());
        for (int i = 2; i < c.size(); i += 2)
        {
            path.lineTo(c.get(i).doubleValue(), c.get(i + 1).doubleValue());
        }
        path.closePath();
        return path;
    }

    /**
     * Private constructor.
     */
    private LevelHits()
    {
        throw new UnsupportedOperationException();
    }
}
