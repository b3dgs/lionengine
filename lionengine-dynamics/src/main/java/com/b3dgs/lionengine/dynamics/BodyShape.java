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

import com.b3dgs.lionengine.Angles;
import com.b3dgs.lionengine.physics.Circle;
import com.b3dgs.lionengine.physics.ConvexPolygon;
import com.b3dgs.lionengine.physics.ConvexShape;
import com.b3dgs.lionengine.physics.MassData;
import com.b3dgs.lionengine.physics.OrientedBox;

/**
 * The shape of a {@link RigidBody} and its mass properties (REQ-DYN-001, ADR-0227).
 *
 * <p>
 * A circle, an oriented box or a convex polygon in body coordinates around the center of mass: a circle and a box are
 * centered on it, a polygon keeps its vertices relative to its pose, turned back by its angle and shifted so that their
 * centroid is the center of mass. Each step places the shape at the pose of the body. The circle and the box are kept
 * for the life of the body, the polygon from the first polygon set; a cleared shape keeps them. Runtime thread only.
 * </p>
 */
final class BodyShape
{
    /**
     * Checks that a dynamic body has a positive density, which gives its shape a mass.
     *
     * @param type The type of the body.
     * @param density The density, in kilograms per square meter.
     * @throws IllegalArgumentException If the type is dynamic and the density {@code 0}.
     */
    static void checkDensity(BodyType type, double density)
    {
        if (type == BodyType.DYNAMIC && density <= 0.0)
        {
            throw new IllegalArgumentException("Dynamic body of zero density");
        }
    }

    /** The circle, placed at the pose of the body. */
    private final Circle circle = new Circle();
    /** The box, placed at the pose of the body. */
    private final OrientedBox box = new OrientedBox(0.0, 0.0, 1.0, 1.0, 0.0);
    /** The mass properties of the last shape or density set. */
    private final MassData massData = new MassData();
    /** The polygon, placed at the pose of the body, created at the first polygon set. */
    private ConvexPolygon polygon;
    /** The box or the polygon in use, {@code null} for a circle or no shape. */
    private ConvexShape convex;
    /** Whether the shape is the circle. */
    private boolean round;
    /** Whether the shape is at the pose of the body, placed since it was set. */
    private boolean placed;
    /** The mass, in kilograms. */
    private double mass;
    /** The moment of inertia about the center of mass, in kilogram square meters. */
    private double inertia;

    /**
     * Creates an empty shape.
     */
    BodyShape()
    {
        super();
    }

    /**
     * Sets a circle centered on the center of mass.
     *
     * @param radius The radius, in meters, positive.
     */
    void setCircle(double radius)
    {
        circle.set(0.0, 0.0, radius);
        round = true;
        convex = null;
        placed = false;
    }

    /**
     * Sets a box centered on the center of mass, or a polygon recentered on its centroid.
     *
     * @param shape The box or the polygon; copied, its pose ignored.
     * @throws IllegalArgumentException If the shape is {@code null}; the shape is left unchanged.
     */
    void setConvex(ConvexShape shape)
    {
        switch (shape)
        {
            case final OrientedBox other ->
            {
                box.set(0.0, 0.0, other.getHalfWidth(), other.getHalfHeight(), 0.0);
                convex = box;
            }
            case final ConvexPolygon other ->
            {
                setPolygon(other);
                convex = polygon;
            }
            case null, default -> throw new IllegalArgumentException("Convex shape is null");
        }
        round = false;
        placed = false;
    }

    /**
     * Removes the shape: no shape, no mass.
     */
    void clear()
    {
        round = false;
        convex = null;
        placed = false;
        mass = 0.0;
        inertia = 0.0;
    }

    /**
     * Tells whether a shape is set.
     *
     * @return {@code true} once a shape was set.
     */
    boolean isSet()
    {
        return round || convex != null;
    }

    /**
     * Tells whether the shape is a circle.
     *
     * @return {@code true} for a circle.
     */
    boolean isCircle()
    {
        return round;
    }

    /**
     * Tells whether the shape is at the pose a step gave it.
     *
     * @return {@code true} once placed, {@code false} for a shape set or cleared since.
     */
    boolean isPlaced()
    {
        return placed;
    }

    /**
     * Returns the circle.
     *
     * @return The circle, owned by the shape.
     * @throws IllegalStateException If the shape is not a circle.
     */
    Circle getCircle()
    {
        if (!round)
        {
            throw new IllegalStateException("Body shape is not a circle");
        }
        return circle;
    }

    /**
     * Returns the box or the polygon.
     *
     * @return The shape, owned by the shape.
     * @throws IllegalStateException If the shape is not a box or a polygon.
     */
    ConvexShape getConvex()
    {
        if (convex == null)
        {
            throw new IllegalStateException("Body shape is not a box or a polygon");
        }
        return convex;
    }

    /**
     * Returns the mass computed by the last {@link #compute(double)}.
     *
     * @return The mass, in kilograms, {@code 0} without shape.
     */
    double getMass()
    {
        return mass;
    }

    /**
     * Returns the moment of inertia computed by the last {@link #compute(double)}.
     *
     * @return The moment of inertia, in kilogram square meters, {@code 0} without shape.
     */
    double getInertia()
    {
        return inertia;
    }

    /**
     * Computes the mass and the inertia of the shape at the origin, then puts it back at its pose.
     *
     * @param density The density, in kilograms per square meter.
     */
    void compute(double density)
    {
        if (round)
        {
            final double x = circle.getX();
            final double y = circle.getY();
            circle.set(0.0, 0.0, circle.getRadius());
            massData.compute(circle, density);
            circle.set(x, y, circle.getRadius());
        }
        else if (convex != null)
        {
            final double x = convex.getX();
            final double y = convex.getY();
            final double degrees = convex.getAngle();
            convex.setPose(0.0, 0.0, 0.0);
            computeConvex(density);
            convex.setPose(x, y, degrees);
        }
        mass = isSet() ? massData.getMass() : 0.0;
        inertia = isSet() ? massData.getInertia() : 0.0;
    }

    /**
     * Computes the mass properties of the box or the polygon at its pose.
     *
     * @param density The density, in kilograms per square meter.
     */
    private void computeConvex(double density)
    {
        if (convex == box)
        {
            massData.compute(box, density);
        }
        else
        {
            massData.compute(polygon, density);
        }
    }

    /**
     * Places the shape at a pose.
     *
     * @param x The center of mass horizontal coordinate, in meters.
     * @param y The center of mass vertical coordinate, in meters.
     * @param degrees The angle, in degrees.
     */
    void place(double x, double y, double degrees)
    {
        if (round)
        {
            circle.set(x, y, circle.getRadius());
        }
        else
        {
            convex.setPose(x, y, degrees);
        }
        placed = true;
    }

    /**
     * Copies a polygon recentered on its centroid into the polygon of the shape.
     *
     * @param other The polygon.
     */
    private void setPolygon(ConvexPolygon other)
    {
        final int count = other.getVertexCount();
        final double[] coordinates = new double[count * 2];
        final double cos = Angles.cos(other.getAngle());
        final double sin = Angles.sin(other.getAngle());
        for (int i = 0; i < count; i++)
        {
            final double dx = other.getVertexX(i) - other.getX();
            final double dy = other.getVertexY(i) - other.getY();
            coordinates[i * 2] = cos * dx + sin * dy;
            coordinates[i * 2 + 1] = cos * dy - sin * dx;
        }
        if (polygon == null)
        {
            polygon = new ConvexPolygon(coordinates);
        }
        else
        {
            polygon.setVertices(coordinates);
        }
        polygon.setPose(0.0, 0.0, 0.0);
        massData.compute(polygon, 0.0);
        final double centerX = massData.getCenterX();
        final double centerY = massData.getCenterY();
        for (int i = 0; i < count; i++)
        {
            coordinates[i * 2] -= centerX;
            coordinates[i * 2 + 1] -= centerY;
        }
        polygon.setVertices(coordinates);
    }
}
