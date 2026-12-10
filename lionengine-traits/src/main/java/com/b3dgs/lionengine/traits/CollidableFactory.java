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
package com.b3dgs.lionengine.traits;

import java.util.Locale;

import com.b3dgs.lionengine.Alternatives;
import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.Unit;
import com.b3dgs.lionengine.ecs.TraitFactory;
import com.b3dgs.lionengine.ecs.TraitInitializer;

/**
 * Factory of {@link Collidable}: its parameters, declared in its schema (REQ-RT-007, REQ-DEF-002, REQ-EDIT-002,
 * ADR-0137, ADR-0331).
 *
 * <p>
 * Declares its parameters in its schema, once: each is read, checked and documented through its declaration. Every
 * range is a check the factory made in code before its schema.
 * </p>
 *
 * @since 11.0.0
 */
final class CollidableFactory implements TraitFactory<Collidable>
{
    /** The parameters. */
    static final Schema SCHEMA = new Schema();
    /** Full width of the box. */
    static final Parameter<Double> WIDTH = SCHEMA.real("width")
                                              .unit(Unit.METERS)
                                              .description("Full width of the box.")
                                              .min(0.0)
                                              .required();
    /** Full height of the box. */
    static final Parameter<Double> HEIGHT = SCHEMA.real("height")
                                              .unit(Unit.METERS)
                                              .description("Full height of the box.")
                                              .min(0.0)
                                              .required();
    /** Radius of the circle. */
    static final Parameter<Double> RADIUS = SCHEMA.real("radius")
                                              .unit(Unit.METERS)
                                              .description("Radius of the circle.")
                                              .min(0.0)
                                              .required();
    /** The shape, a box or a circle. */
    static final Alternatives SHAPE = SCHEMA.alternatives("shape")
                                            .description("Shape of the collision area: a box or a circle.")
                                            .alternative("box", WIDTH, HEIGHT)
                                            .alternative("circle", RADIUS)
                                            .required();
    /** Horizontal offset of the shape center from the position. */
    static final Parameter<Double> OFFSET_X = SCHEMA.real("offsetX")
                                              .unit(Unit.METERS)
                                              .description("Horizontal offset of the shape center from the position.")
                                              .defaultValue(0.0);
    /** Vertical offset of the shape center, Y up. */
    static final Parameter<Double> OFFSET_Y = SCHEMA.real("offsetY")
                                              .unit(Unit.METERS)
                                              .description("Vertical offset of the shape center, Y up.")
                                              .defaultValue(0.0);
    /** The layers of the object. */
    static final Parameter<Integer> LAYER = SCHEMA.integer("layer")
                                                  .description("Layers the object is in, one bit per layer.")
                                                  .defaultValue(Collidable.DEFAULT_LAYER);
    /** The layers the object collides with. */
    static final Parameter<Integer> MASK = SCHEMA.integer("mask")
                                                 .description("Layers the object collides with, one bit per layer.")
                                                 .defaultValue(Collidable.ALL_LAYERS);
    /** The trigger flag. */
    static final Parameter<Boolean> TRIGGER = SCHEMA.bool("trigger")
                                                    .description("Whether the area reports contacts and never blocks.")
                                                    .defaultValue(false);
    /** The swept flag. */
    static final Parameter<Boolean> SWEPT = SCHEMA.bool("swept")
                                                  .description("Whether the object is tested along its path.")
                                                  .defaultValue(false);
    /** The role. */
    static final Parameter<String> ROLE = SCHEMA.choice("role", names())
                                                .description("What the object does to the movers.")
                                                .defaultValue("none");

    /**
     * Refuses a radius with a width or a height, naming the radius as the definition files of the engine always have
     * (the group {@link #SHAPE} refuses it too, naming the group). Reads the three members by name, all declared.
     *
     * @param parameters The parameter object.
     * @throws com.b3dgs.lionengine.DefinitionException If a radius comes with a width or a height.
     */
    private static void checkExclusive(Configuration parameters)
    {
        final boolean box = !Double.isNaN(parameters.getDouble(WIDTH.getName(), Double.NaN))
                            || !Double.isNaN(parameters.getDouble(HEIGHT.getName(), Double.NaN));
        if (box && !Double.isNaN(parameters.getDouble(RADIUS.getName(), Double.NaN)))
        {
            throw parameters.createError(RADIUS.getName(), "A radius with a width or a height");
        }
    }

    /**
     * Gives the names of the roles, in lower case.
     *
     * @return The names, in the order of {@link CollisionRole}.
     */
    private static String[] names()
    {
        final CollisionRole[] roles = CollisionRole.values();
        final String[] names = new String[roles.length];
        for (int i = 0; i < roles.length; i++)
        {
            names[i] = roles[i].name().toLowerCase(Locale.ROOT);
        }
        return names;
    }

    /**
     * Creates the factory.
     */
    CollidableFactory()
    {
        super();
    }

    @Override
    public TraitInitializer<Collidable> read(Configuration parameters)
    {
        checkExclusive(parameters);
        final boolean box = SHAPE.read(parameters) == 0;
        final double readWidth = box ? WIDTH.readDouble(parameters) : 0.0;
        final double readHeight = box ? HEIGHT.readDouble(parameters) : 0.0;
        final double readRadius = box ? 0.0 : RADIUS.readDouble(parameters);
        final double readOffsetX = OFFSET_X.readDouble(parameters);
        final double readOffsetY = OFFSET_Y.readDouble(parameters);
        final int readLayer = LAYER.readInt(parameters);
        final int readMask = MASK.readInt(parameters);
        final boolean readTrigger = TRIGGER.readBoolean(parameters);
        final boolean readSwept = SWEPT.readBoolean(parameters);
        final CollisionRole readRole = CollisionRole.valueOf(ROLE.read(parameters).toUpperCase(Locale.ROOT));
        return trait ->
        {
            if (box)
            {
                trait.setSize(readWidth, readHeight);
            }
            else
            {
                trait.setRadius(readRadius);
            }
            trait.setOffset(readOffsetX, readOffsetY);
            trait.setLayer(readLayer);
            trait.setMask(readMask);
            trait.setTrigger(readTrigger);
            trait.setSwept(readSwept);
            trait.setRole(readRole);
        };
    }

    @Override
    public Schema getSchema()
    {
        return SCHEMA;
    }
}
