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

import java.util.List;
import java.util.Locale;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.ecs.TraitInitializer;
import com.b3dgs.lionengine.physics.Circle;
import com.b3dgs.lionengine.physics.ConvexPolygon;
import com.b3dgs.lionengine.physics.ConvexShape;
import com.b3dgs.lionengine.physics.OrientedBox;

/**
 * The values of the parameter object of {@code lionengine:rigid-body} in an object definition file, read once by
 * {@link RigidBody#FACTORY}, and the initializer of the bodies of the objects created from it (REQ-RT-007,
 * REQ-DEF-002, REQ-EDIT-002, REQ-DYN-005, ADR-0137, ADR-0257, ADR-0331). Every value is read through its
 * parameter in {@link RigidBodyFactory}; the checks that cross values stay here, reported with
 * {@link Configuration#createError(String, String)}; the shape is copied by each body it initializes.
 */
final class RigidBodyDefinition implements TraitInitializer<RigidBody>
{
    /** The index of the circle alternative of the shape. */
    private static final int SHAPE_CIRCLE = 0;
    /** The index of the box alternative of the shape. */
    private static final int SHAPE_BOX = 1;
    /** The index of the polygon alternative of the shape. */
    private static final int SHAPE_POLYGON = 2;

    /** The type. */
    private final BodyType type;
    /** The shape, {@code null} for none. */
    private final Circle circle;
    /** The convex shape, {@code null} for none. */
    private final ConvexShape convex;
    /** The density, in kilograms per square meter. */
    private final double density;
    /** The friction. */
    private final double friction;
    /** The restitution. */
    private final double restitution;
    /** The linear damping, per second. */
    private final double linearDamping;
    /** The angular damping, per second. */
    private final double angularDamping;
    /** The gravity scale. */
    private final double gravityScale;
    /** The fixed rotation flag. */
    private final boolean fixedRotation;
    /** The sensor flag. */
    private final boolean sensor;
    /** The bullet flag. */
    private final boolean bullet;
    /** The sleeping flag. */
    private final boolean sleeping;
    /** The layer. */
    private final int layer;
    /** The mask. */
    private final int mask;
    /** The angle, in degrees. */
    private final double angle;
    /** The horizontal velocity, in meters per second. */
    private final double velocityX;
    /** The vertical velocity, in meters per second. */
    private final double velocityY;
    /** The angular velocity, in degrees per second. */
    private final double angularVelocity;

    /**
     * Reads the parameters.
     *
     * @param parameters The parameter object, valid during the call only.
     * @throws DefinitionException If a parameter is of the wrong type or invalid.
     */
    RigidBodyDefinition(Configuration parameters)
    {
        type = readType(parameters);
        density = RigidBodyFactory.DENSITY.readDouble(parameters);
        if (type == BodyType.DYNAMIC && Double.compare(density, 0.0) == 0)
        {
            throw parameters.createError(RigidBodyFactory.DENSITY.getName(), "A dynamic body of zero density");
        }
        friction = RigidBodyFactory.FRICTION.readDouble(parameters);
        restitution = RigidBodyFactory.RESTITUTION.readDouble(parameters);
        linearDamping = RigidBodyFactory.LINEAR_DAMPING.readDouble(parameters);
        angularDamping = RigidBodyFactory.ANGULAR_DAMPING.readDouble(parameters);
        gravityScale = RigidBodyFactory.GRAVITY_SCALE.readDouble(parameters);
        fixedRotation = RigidBodyFactory.FIXED_ROTATION.readBoolean(parameters);
        sensor = RigidBodyFactory.SENSOR.readBoolean(parameters);
        bullet = RigidBodyFactory.BULLET.readBoolean(parameters);
        sleeping = RigidBodyFactory.SLEEPING.readBoolean(parameters);
        layer = RigidBodyFactory.LAYER.readInt(parameters);
        mask = RigidBodyFactory.MASK.readInt(parameters);
        angle = RigidBodyFactory.ANGLE.readDouble(parameters);
        velocityX = RigidBodyFactory.VELOCITY_X.readDouble(parameters);
        velocityY = RigidBodyFactory.VELOCITY_Y.readDouble(parameters);
        angularVelocity = RigidBodyFactory.ANGULAR_VELOCITY.readDouble(parameters);
        // The shape is read last: its polygon is the one check that crosses the elements of a list
        final int shape = RigidBodyFactory.SHAPE.read(parameters);
        circle = readCircle(parameters, shape);
        convex = readConvex(parameters, shape);
    }

    @Override
    public void initialize(RigidBody trait)
    {
        if (circle != null)
        {
            trait.setShape(circle);
        }
        else if (convex != null)
        {
            trait.setShape(convex);
        }
        if (type == BodyType.DYNAMIC)
        {
            trait.setDensity(density);
            trait.setType(type);
        }
        else
        {
            trait.setType(type);
            trait.setDensity(density);
        }
        trait.setFriction(friction);
        trait.setRestitution(restitution);
        trait.setDamping(linearDamping, angularDamping);
        trait.setGravityScale(gravityScale);
        trait.setFixedRotation(fixedRotation);
        trait.setSensor(sensor);
        trait.setBullet(bullet);
        trait.setLayer(layer);
        trait.setMask(mask);
        trait.setAngle(angle);
        trait.setVelocity(velocityX, velocityY);
        trait.setAngularVelocity(angularVelocity);
        trait.setSleeping(sleeping);
    }

    /**
     * Reads the type.
     *
     * @param parameters The parameter object.
     * @return The type, {@link BodyType#DYNAMIC} by default.
     */
    private static BodyType readType(Configuration parameters)
    {
        return BodyType.valueOf(RigidBodyFactory.TYPE.read(parameters).toUpperCase(Locale.ROOT));
    }

    /**
     * Reads a circle.
     *
     * @param parameters The parameter object.
     * @param shape The index of the shape alternative present, {@code -1} for none.
     * @return The circle of the radius, {@code null} without a radius.
     */
    private static Circle readCircle(Configuration parameters, int shape)
    {
        if (shape != SHAPE_CIRCLE)
        {
            return null;
        }
        return new Circle(0.0, 0.0, RigidBodyFactory.RADIUS.readDouble(parameters));
    }

    /**
     * Reads a box or a polygon.
     *
     * @param parameters The parameter object.
     * @param shape The index of the shape alternative present, {@code -1} for none.
     * @return The box or the polygon, {@code null} for none.
     */
    private static ConvexShape readConvex(Configuration parameters, int shape)
    {
        final ConvexShape result;
        if (shape == SHAPE_BOX)
        {
            result = new OrientedBox(0.0,
                                     0.0,
                                     RigidBodyFactory.HALF_WIDTH.readDouble(parameters),
                                     RigidBodyFactory.HALF_HEIGHT.readDouble(parameters),
                                     0.0);
        }
        else if (shape == SHAPE_POLYGON)
        {
            result = readPolygon(parameters, RigidBodyFactory.VERTICES.read(parameters));
        }
        else
        {
            result = null;
        }
        return result;
    }

    /**
     * Reads a polygon: the count of coordinates is within the declared bounds, the pairs, the convexity and the order
     * are checked by the polygon.
     *
     * @param parameters The parameter object.
     * @param vertices The coordinates, {@code x} then {@code y} of each vertex.
     * @return The polygon.
     */
    private static ConvexPolygon readPolygon(Configuration parameters, List<Double> vertices)
    {
        final double[] coordinates = new double[vertices.size()];
        for (int i = 0; i < coordinates.length; i++)
        {
            coordinates[i] = vertices.get(i).doubleValue();
        }
        try
        {
            return new ConvexPolygon(coordinates);
        }
        catch (final IllegalArgumentException exception)
        {
            final DefinitionException error = parameters.createError(RigidBodyFactory.VERTICES.getName(),
                                                                     exception.getMessage());
            error.initCause(exception);
            throw error;
        }
    }
}
