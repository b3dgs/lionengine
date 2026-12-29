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

import com.b3dgs.lionengine.Alternatives;
import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.Unit;
import com.b3dgs.lionengine.ecs.TraitFactory;
import com.b3dgs.lionengine.ecs.TraitInitializer;
import com.b3dgs.lionengine.physics.ConvexPolygon;
import com.b3dgs.lionengine.traits.Collidable;

/**
 * Factory of {@link RigidBody}: its parameters, declared in its schema (REQ-RT-007, REQ-DEF-002, REQ-EDIT-002,
 * REQ-DYN-005, REQ-DYN-006, ADR-0137, ADR-0257, ADR-0331, ADR-0338,
 * ADR-0590).
 *
 * <p>
 * Declares its parameters in its schema, once: each is read, checked and documented through its declaration. Every
 * range is a check the factory made in code before its schema. The shape is one alternative at most (a circle, an
 * oriented box, a convex polygon of 3 to 8 vertices, an outline cut into convex parts or a list of parts declared by
 * {@link BodyPartSchema}); the checks that stay in {@link RigidBodyDefinition} are a
 * dynamic body of zero density (it crosses two parameters) and the polygon being strictly convex in counter-clockwise
 * order with an even number of coordinates (it crosses the elements of a list).
 * </p>
 *
 * @since 11.0.0
 */
final class RigidBodyFactory implements TraitFactory<RigidBody>
{
    /** The parameters. */
    static final Schema SCHEMA = new Schema();
    /** The type. */
    static final Parameter<String> TYPE = SCHEMA.choice("type", names())
                                                .description("Kind of body: static, kinematic or dynamic.")
                                                .basic()
                                                .defaultValue("dynamic");
    /** The radius of the circle. */
    static final Parameter<Double> RADIUS = SCHEMA.real("radius")
                                                  .unit(Unit.METERS)
                                                  .description("Radius of the circle, positive.")
                                                  .min(Double.MIN_VALUE)
                                                  .required();
    /** The half width of the box. */
    static final Parameter<Double> HALF_WIDTH = SCHEMA.real("halfWidth")
                                                      .unit(Unit.METERS)
                                                      .description("Half width of the box, positive.")
                                                      .min(Double.MIN_VALUE)
                                                      .required();
    /** The half height of the box. */
    static final Parameter<Double> HALF_HEIGHT = SCHEMA.real("halfHeight")
                                                       .unit(Unit.METERS)
                                                       .description("Half height of the box, positive.")
                                                       .min(Double.MIN_VALUE)
                                                       .required();
    /** The coordinates of the polygon. */
    static final Parameter<List<Double>> VERTICES = SCHEMA.real("vertices")
                                                          .unit(Unit.METERS)
                                                          .description("Coordinates x0, y0, x1, y1, ... of 3 to 8 "
                                                                       + "vertices, counter-clockwise, convex.")
                                                          .list()
                                                          .minCount(ConvexPolygon.MIN_VERTICES * 2)
                                                          .maxCount(ConvexPolygon.MAX_VERTICES * 2)
                                                          .required();
    /** The outline of a compound. */
    static final Parameter<List<Double>> OUTLINE = SCHEMA.real("outline")
                                                         .unit(Unit.METERS)
                                                         .description("Coordinates x0, y0, x1, y1, ... of 3 "
                                                                      + "vertices or more, counter-clockwise, convex "
                                                                      + "or not, cut into convex parts.")
                                                         .list()
                                                         .minCount(ConvexPolygon.MIN_VERTICES * 2)
                                                         .required();
    /** The parts of a compound. */
    static final Parameter<List<Configuration>> PARTS = SCHEMA.object("parts", BodyPartSchema.SCHEMA)
                                                              .description("Shapes that move as one body, each a "
                                                                           + "circle, a box or a polygon at its place.")
                                                              .list()
                                                              .minCount(1)
                                                              .required();
    /** The shape, a circle, a box or a polygon. */
    static final Alternatives SHAPE = SCHEMA.alternatives("shape")
                                            .description("Shape of the body: a circle, a box, a polygon, "
                                                         + "a concave outline or several parts, none "
                                                         + "leaving the body without shape.")
                                            .alternative("circle", RADIUS)
                                            .alternative("box", HALF_WIDTH, HALF_HEIGHT)
                                            .alternative("polygon", VERTICES)
                                            .alternative("concave", OUTLINE)
                                            .alternative("compound", PARTS)
                                            .optional();
    /** The density. */
    static final Parameter<Double> DENSITY = SCHEMA.real("density")
                                                   .description("Mass per area in kg/m^2, positive for a dynamic body.")
                                                   .min(0.0)
                                                   .defaultValue(RigidBody.DEFAULT_DENSITY);
    /** The friction. */
    static final Parameter<Double> FRICTION = SCHEMA.real("friction")
                                                    .description("Friction coefficient, zero or positive.")
                                                    .min(0.0)
                                                    .defaultValue(RigidBody.DEFAULT_FRICTION);
    /** The restitution. */
    static final Parameter<Double> RESTITUTION = SCHEMA.real("restitution")
                                                       .description("Bounce coefficient, zero or positive.")
                                                       .min(0.0)
                                                       .defaultValue(RigidBody.DEFAULT_RESTITUTION);
    /** The linear damping. */
    static final Parameter<Double> LINEAR_DAMPING = SCHEMA.real("linearDamping")
                                                          .description("Linear damping per second, zero or positive.")
                                                          .min(0.0)
                                                          .defaultValue(0.0);
    /** The angular damping. */
    static final Parameter<Double> ANGULAR_DAMPING = SCHEMA.real("angularDamping")
                                                           .description("Angular damping per second, zero or positive.")
                                                           .min(0.0)
                                                           .defaultValue(0.0);
    /** The gravity scale. */
    static final Parameter<Double> GRAVITY_SCALE = SCHEMA.real("gravityScale")
                                                         .description("Factor of the gravity of the system.")
                                                         .defaultValue(RigidBody.DEFAULT_GRAVITY_SCALE);
    /** The fixed rotation flag. */
    static final Parameter<Boolean> FIXED_ROTATION = SCHEMA.bool("fixedRotation")
                                                           .description("Whether the body never turns.")
                                                           .defaultValue(false);
    /** The trigger flag. */
    static final Parameter<Boolean> TRIGGER = SCHEMA.bool("trigger")
                                                   .description("Whether contacts are reported and never solved.")
                                                   .defaultValue(false);
    /** The swept flag. */
    static final Parameter<Boolean> SWEPT = SCHEMA.bool("swept")
                                                   .description("Whether the body is stopped at its first hit.")
                                                   .defaultValue(false);
    /** The sleeping flag. */
    static final Parameter<Boolean> SLEEPING = SCHEMA.bool("sleeping")
                                                     .description("Whether the body starts asleep.")
                                                     .defaultValue(false);
    /** The layer. */
    static final Parameter<Integer> LAYER = SCHEMA.integer("layer")
                                                  .description("Layers the body is in, one bit per layer.")
                                                  .defaultValue(Collidable.DEFAULT_LAYER);
    /** The mask. */
    static final Parameter<Integer> MASK = SCHEMA.integer("mask")
                                                 .description("Layers the body collides with, one bit per layer.")
                                                 .defaultValue(Collidable.ALL_LAYERS);
    /** The angle. */
    static final Parameter<Double> ANGLE = SCHEMA.real("angle")
                                                 .unit(Unit.DEGREES)
                                                 .description("Initial angle, counter-clockwise.")
                                                 .defaultValue(0.0);
    /** The horizontal velocity. */
    static final Parameter<Double> VELOCITY_X = SCHEMA.real("velocityX")
                                                      .unit(Unit.METERS_PER_SECOND)
                                                      .description("Initial horizontal velocity.")
                                                      .defaultValue(0.0);
    /** The vertical velocity. */
    static final Parameter<Double> VELOCITY_Y = SCHEMA.real("velocityY")
                                                      .unit(Unit.METERS_PER_SECOND)
                                                      .description("Initial vertical velocity, Y up.")
                                                      .defaultValue(0.0);
    /** The angular velocity. */
    static final Parameter<Double> ANGULAR_VELOCITY = SCHEMA.real("angularVelocity")
                                                            .description("Initial angular velocity in degrees per "
                                                                         + "second, counter-clockwise.")
                                                            .defaultValue(0.0);

    /**
     * Gives the names of the types, in lower case.
     *
     * @return The names, in the order of {@link BodyType}.
     */
    private static String[] names()
    {
        final BodyType[] types = BodyType.values();
        final String[] names = new String[types.length];
        for (int i = 0; i < types.length; i++)
        {
            names[i] = types[i].name().toLowerCase(Locale.ROOT);
        }
        return names;
    }

    /**
     * Creates the factory.
     */
    RigidBodyFactory()
    {
        super();
    }

    @Override
    public TraitInitializer<RigidBody> read(Configuration parameters)
    {
        return new RigidBodyDefinition(parameters);
    }

    @Override
    public Schema getSchema()
    {
        return SCHEMA;
    }
}
