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

import com.b3dgs.lionengine.physics.Circle;
import com.b3dgs.lionengine.physics.CompoundShape;
import com.b3dgs.lionengine.physics.ConvexPolygon;
import com.b3dgs.lionengine.physics.ConvexShape;

/**
 * Reads the {@link ShapeParts} of a polygon or a compound, and makes these shapes again from them (ADR-0624). Its
 * instances are used again: once each kind of part was met, building allocates nothing.
 */
final class PartsBuilder
{
    /** The coordinates of a polygon, by number of vertices, {@code null} before the first of this number. */
    private final double[][] coordinates = new double[ConvexPolygon.MAX_VERTICES + 1][];
    /** The values of a circle. */
    private final double[] round = new double[ShapeParts.valueCount(0)];
    /** The circle being added. */
    private final Circle circle = new Circle();
    /** The polygon being added, {@code null} before the first. */
    private ConvexPolygon polygon;

    /**
     * Creates a builder.
     */
    PartsBuilder()
    {
        super();
    }

    /**
     * Reads a polygon at a pose of {@code 0}.
     *
     * @param shape The polygon.
     * @param parts The parts filled.
     */
    static void read(ConvexShape shape, ShapeParts parts)
    {
        parts.clear(false);
        readHull(shape, parts);
    }

    /**
     * Reads a compound at a pose of {@code 0}.
     *
     * @param shape The compound.
     * @param parts The parts filled.
     */
    static void read(CompoundShape shape, ShapeParts parts)
    {
        parts.clear(true);
        for (int part = 0; part < shape.getPartCount(); part++)
        {
            if (shape.isCircle(part))
            {
                final Circle source = shape.getCircle(part);
                parts.addPart(0);
                parts.addValue(source.getX());
                parts.addValue(source.getY());
                parts.addValue(source.getRadius());
            }
            else
            {
                readHull(shape.getPolygon(part), parts);
            }
        }
    }

    /**
     * Reads the vertices of a polygon at a pose of {@code 0}.
     *
     * @param shape The polygon.
     * @param parts The parts it is added to.
     */
    private static void readHull(ConvexShape shape, ShapeParts parts)
    {
        final int count = shape.getVertexCount();
        parts.addPart(count);
        for (int i = 0; i < count; i++)
        {
            parts.addValue(shape.getVertexX(i));
            parts.addValue(shape.getVertexY(i));
        }
    }

    /**
     * Builds a polygon.
     *
     * @param parts The parts, complete, of a polygon.
     * @param target The polygon set, its pose kept, or {@code null} for a new one.
     * @return The polygon set or created.
     * @throws IllegalArgumentException If the vertices are refused; the polygon is left unchanged.
     */
    ConvexPolygon build(ShapeParts parts, ConvexPolygon target)
    {
        return set(target, vertices(parts, 0, 0));
    }

    /**
     * Builds a compound.
     *
     * @param parts The parts, complete, of a compound.
     * @param target The compound filled, at a pose of {@code 0}.
     * @throws IllegalArgumentException If a part is refused; the compound then holds those before it.
     */
    void build(ShapeParts parts, CompoundShape target)
    {
        target.clear();
        target.setPose(0.0, 0.0, 0.0);
        int start = 0;
        for (int part = 0; part < parts.getPartCount(); part++)
        {
            final int count = parts.getVertexCount(part);
            if (count == 0)
            {
                parts.copy(start, round);
                circle.set(round[0], round[1], round[2]);
                target.add(circle);
            }
            else
            {
                polygon = set(polygon, vertices(parts, part, start));
                target.add(polygon);
            }
            start += ShapeParts.valueCount(count);
        }
    }

    /**
     * Sets the vertices of a polygon.
     *
     * @param target The polygon, or {@code null} for a new one.
     * @param values The coordinates.
     * @return The polygon set or created.
     */
    private static ConvexPolygon set(ConvexPolygon target, double[] values)
    {
        final ConvexPolygon result;
        if (target == null)
        {
            result = new ConvexPolygon(values);
        }
        else
        {
            target.setVertices(values);
            result = target;
        }
        return result;
    }

    /**
     * Copies the coordinates of a polygon.
     *
     * @param parts The parts.
     * @param part The part index.
     * @param start The index of its first value.
     * @return The coordinates, used again by the next polygon of as many vertices.
     */
    private double[] vertices(ShapeParts parts, int part, int start)
    {
        final int count = parts.getVertexCount(part);
        if (coordinates[count] == null)
        {
            coordinates[count] = new double[ShapeParts.valueCount(count)];
        }
        parts.copy(start, coordinates[count]);
        return coordinates[count];
    }
}
