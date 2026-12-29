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

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.physics.Circle;
import com.b3dgs.lionengine.physics.CompoundShape;
import com.b3dgs.lionengine.physics.ConvexPolygon;
import com.b3dgs.lionengine.physics.ConvexShape;
import com.b3dgs.lionengine.physics.OrientedBox;

/**
 * Reads the shapes made of coordinates of the parameter object of {@code lionengine:rigid-body}: a polygon, a compound
 * given by its outline and a compound given by its parts (REQ-DYN-005, REQ-DYN-006, REQ-DEF-002, ADR-0331, ADR-0590).
 * Every parameter is read before the first shape is made.
 */
final class CompoundReader
{
    /** The index of the circle alternative of a part. */
    private static final int PART_CIRCLE = 0;
    /** The index of the box alternative of a part. */
    private static final int PART_BOX = 1;

    /**
     * Reads the outline of a compound.
     *
     * @param parameters The parameters of the body.
     * @return The compound.
     * @throws DefinitionException If the outline cannot be cut into convex parts.
     */
    static CompoundShape readOutline(Configuration parameters)
    {
        final double[] coordinates = toArray(RigidBodyFactory.OUTLINE.read(parameters));
        final CompoundShape compound = new CompoundShape();
        try
        {
            compound.addOutline(coordinates);
        }
        catch (final IllegalArgumentException exception)
        {
            throw refuse(parameters, RigidBodyFactory.OUTLINE.getName(), exception);
        }
        return compound;
    }

    /**
     * Reads the parts of a compound.
     *
     * @param parameters The parameters of the body.
     * @return The compound.
     * @throws DefinitionException If a part is wrong.
     */
    static CompoundShape readParts(Configuration parameters)
    {
        final List<CompoundReader> parts = new ArrayList<>();
        for (final Configuration part : RigidBodyFactory.PARTS.read(parameters))
        {
            parts.add(new CompoundReader(part));
        }
        final CompoundShape compound = new CompoundShape();
        for (final CompoundReader part : parts)
        {
            part.addTo(compound);
        }
        return compound;
    }

    /**
     * Makes a polygon from its vertices.
     *
     * @param parameters The parameters holding the vertices.
     * @param name The name of the parameter of the vertices.
     * @param vertices The coordinates.
     * @return The polygon.
     * @throws DefinitionException If the polygon is not strictly convex in counter-clockwise order.
     */
    static ConvexPolygon createPolygon(Configuration parameters, String name, List<Double> vertices)
    {
        try
        {
            return new ConvexPolygon(toArray(vertices));
        }
        catch (final IllegalArgumentException exception)
        {
            throw refuse(parameters, name, exception);
        }
    }

    /**
     * Creates the error of a refused shape.
     *
     * @param parameters The parameters.
     * @param name The name of the refused parameter.
     * @param cause The refusal.
     * @return The error.
     */
    private static DefinitionException refuse(Configuration parameters, String name, IllegalArgumentException cause)
    {
        final DefinitionException error = parameters.createError(name, cause.getMessage());
        error.initCause(cause);
        return error;
    }

    /**
     * Copies coordinates to an array.
     *
     * @param values The coordinates.
     * @return The array.
     */
    private static double[] toArray(List<Double> values)
    {
        final double[] coordinates = new double[values.size()];
        for (int i = 0; i < coordinates.length; i++)
        {
            coordinates[i] = values.get(i).doubleValue();
        }
        return coordinates;
    }

    /** The parameters of the part. */
    private final Configuration part;
    /** The index of the shape. */
    private final int shape;
    /** The radius, or the half width, in meters. */
    private double width;
    /** The half height, in meters. */
    private double height;
    /** The vertices, {@code null} without polygon. */
    private List<Double> vertices;
    /** The horizontal place, in meters. */
    private final double x;
    /** The vertical place, in meters. */
    private final double y;
    /** The angle, in degrees. */
    private final double angle;

    /**
     * Reads a part.
     *
     * @param part The parameters of the part.
     * @throws DefinitionException If a parameter is wrong.
     */
    private CompoundReader(Configuration part)
    {
        super();
        this.part = part;
        x = BodyPartSchema.X.readDouble(part);
        y = BodyPartSchema.Y.readDouble(part);
        angle = BodyPartSchema.ANGLE.readDouble(part);
        shape = BodyPartSchema.SHAPE.read(part);
        switch (shape)
        {
            case PART_CIRCLE -> width = BodyPartSchema.RADIUS.readDouble(part);
            case PART_BOX ->
            {
                width = BodyPartSchema.HALF_WIDTH.readDouble(part);
                height = BodyPartSchema.HALF_HEIGHT.readDouble(part);
            }
            default -> vertices = BodyPartSchema.VERTICES.read(part);
        }
    }

    /**
     * Adds the part to a compound.
     *
     * @param compound The compound.
     * @throws DefinitionException If the polygon is not strictly convex in counter-clockwise order.
     */
    private void addTo(CompoundShape compound)
    {
        if (shape == PART_CIRCLE)
        {
            compound.add(new Circle(x, y, width));
        }
        else
        {
            compound.add(createHull());
        }
    }

    /**
     * Makes the box or the polygon of the part, at its place.
     *
     * @return The shape.
     * @throws DefinitionException If the polygon is not strictly convex in counter-clockwise order.
     */
    private ConvexShape createHull()
    {
        if (shape == PART_BOX)
        {
            return new OrientedBox(x, y, width, height, angle);
        }
        final ConvexPolygon polygon = createPolygon(part, BodyPartSchema.VERTICES.getName(), vertices);
        polygon.setPose(x, y, angle);
        return polygon;
    }
}
