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

import java.util.Locale;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonArray;
import com.b3dgs.lionengine.ecs.TraitInitializer;
import com.b3dgs.lionengine.physics.Circle;
import com.b3dgs.lionengine.physics.ConvexPolygon;
import com.b3dgs.lionengine.physics.ConvexShape;
import com.b3dgs.lionengine.physics.OrientedBox;
import com.b3dgs.lionengine.traits.Collidable;

/**
 * The values of the parameter object of {@code lionengine:rigid-body} in an object definition file, read once by
 * {@link RigidBody#FACTORY}, and the initializer of the bodies of the objects created from it (REQ-RT-007,
 * REQ-DEF-002, REQ-DYN-005, ADR-0137, ADR-0256). Every check reports its error with
 * {@link Configuration#createError(String, String)}; the shape is copied by each body it initializes.
 */
final class RigidBodyDefinition implements TraitInitializer<RigidBody>
{
    /** The types, by ordinal. */
    private static final BodyType[] TYPES = BodyType.values();
    /** The type parameter. */
    private static final String TYPE_KEY = "type";
    /** The radius parameter. */
    private static final String RADIUS_KEY = "radius";
    /** The half width parameter. */
    private static final String HALF_WIDTH_KEY = "halfWidth";
    /** The half height parameter. */
    private static final String HALF_HEIGHT_KEY = "halfHeight";
    /** The vertices parameter. */
    private static final String VERTICES_KEY = "vertices";
    /** The density parameter. */
    private static final String DENSITY_KEY = "density";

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
        circle = readCircle(parameters);
        convex = readConvex(parameters, circle != null);
        density = positive(parameters, DENSITY_KEY, RigidBody.DEFAULT_DENSITY);
        if (type == BodyType.DYNAMIC && Double.compare(density, 0.0) == 0)
        {
            throw parameters.createError(DENSITY_KEY, "A dynamic body of zero density");
        }
        friction = positive(parameters, "friction", RigidBody.DEFAULT_FRICTION);
        restitution = positive(parameters, "restitution", RigidBody.DEFAULT_RESTITUTION);
        linearDamping = positive(parameters, "linearDamping", 0.0);
        angularDamping = positive(parameters, "angularDamping", 0.0);
        gravityScale = parameters.getDouble("gravityScale", RigidBody.DEFAULT_GRAVITY_SCALE);
        fixedRotation = parameters.getBoolean("fixedRotation", false);
        sensor = parameters.getBoolean("sensor", false);
        bullet = parameters.getBoolean("bullet", false);
        sleeping = parameters.getBoolean("sleeping", false);
        layer = parameters.getInt("layer", Collidable.DEFAULT_LAYER);
        mask = parameters.getInt("mask", Collidable.ALL_LAYERS);
        angle = parameters.getDouble("angle", 0.0);
        velocityX = parameters.getDouble("velocityX", 0.0);
        velocityY = parameters.getDouble("velocityY", 0.0);
        angularVelocity = parameters.getDouble("angularVelocity", 0.0);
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
        final String name = parameters.getString(TYPE_KEY, "dynamic");
        for (final BodyType value : TYPES)
        {
            if (value.name().toLowerCase(Locale.ROOT).equals(name))
            {
                return value;
            }
        }
        throw parameters.createError(TYPE_KEY, "Unknown body type: " + name);
    }

    /**
     * Reads a circle.
     *
     * @param parameters The parameter object.
     * @return The circle of the radius, {@code null} without a radius.
     */
    private static Circle readCircle(Configuration parameters)
    {
        final double radius = parameters.getDouble(RADIUS_KEY, Double.NaN);
        if (Double.isNaN(radius))
        {
            return null;
        }
        if (radius <= 0.0)
        {
            throw parameters.createError(RADIUS_KEY, "Radius not positive: " + radius);
        }
        return new Circle(0.0, 0.0, radius);
    }

    /**
     * Reads a box or a polygon, refused with a circle or with each other.
     *
     * @param parameters The parameter object.
     * @param round {@code true} if a radius was read.
     * @return The box or the polygon, {@code null} for none.
     */
    private static ConvexShape readConvex(Configuration parameters, boolean round)
    {
        final double halfWidth = parameters.getDouble(HALF_WIDTH_KEY, Double.NaN);
        final double halfHeight = parameters.getDouble(HALF_HEIGHT_KEY, Double.NaN);
        final JsonArray vertices = parameters.getArray(VERTICES_KEY, null);
        final boolean box = !Double.isNaN(halfWidth) || !Double.isNaN(halfHeight);
        final int shapes = (round ? 1 : 0) + (box ? 1 : 0) + (vertices != null ? 1 : 0);
        if (shapes > 1)
        {
            throw parameters.createError(RADIUS_KEY, "More than one shape: radius, half extents and vertices");
        }
        final ConvexShape shape;
        if (box)
        {
            shape = readBox(parameters, halfWidth, halfHeight);
        }
        else if (vertices != null)
        {
            shape = readPolygon(parameters, vertices);
        }
        else
        {
            shape = null;
        }
        return shape;
    }

    /**
     * Reads a box.
     *
     * @param parameters The parameter object.
     * @param halfWidth The half width read, {@link Double#NaN} if missing.
     * @param halfHeight The half height read, {@link Double#NaN} if missing.
     * @return The box.
     */
    private static OrientedBox readBox(Configuration parameters, double halfWidth, double halfHeight)
    {
        if (Double.isNaN(halfWidth) || halfWidth <= 0.0)
        {
            throw parameters.createError(HALF_WIDTH_KEY, "Half width missing or not positive: " + halfWidth);
        }
        if (Double.isNaN(halfHeight) || halfHeight <= 0.0)
        {
            throw parameters.createError(HALF_HEIGHT_KEY, "Half height missing or not positive: " + halfHeight);
        }
        return new OrientedBox(0.0, 0.0, halfWidth, halfHeight, 0.0);
    }

    /**
     * Reads a polygon.
     *
     * @param parameters The parameter object.
     * @param vertices The coordinates, {@code x} then {@code y} of each vertex.
     * @return The polygon.
     */
    private static ConvexPolygon readPolygon(Configuration parameters, JsonArray vertices)
    {
        final double[] coordinates = new double[vertices.size()];
        for (int i = 0; i < coordinates.length; i++)
        {
            coordinates[i] = vertices.get(i).asDouble();
        }
        try
        {
            return new ConvexPolygon(coordinates);
        }
        catch (final IllegalArgumentException exception)
        {
            final DefinitionException error = parameters.createError(VERTICES_KEY, exception.getMessage());
            error.initCause(exception);
            throw error;
        }
    }

    /**
     * Reads an optional number, positive or zero.
     *
     * @param parameters The parameter object.
     * @param name The parameter name.
     * @param defaultValue The value when missing.
     * @return The value.
     */
    private static double positive(Configuration parameters, String name, double defaultValue)
    {
        final double value = parameters.getDouble(name, defaultValue);
        if (value < 0.0)
        {
            throw parameters.createError(name, "Negative value: " + value);
        }
        return value;
    }
}
