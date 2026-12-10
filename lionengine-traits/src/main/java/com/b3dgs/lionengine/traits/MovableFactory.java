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

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.Unit;
import com.b3dgs.lionengine.ecs.TraitFactory;
import com.b3dgs.lionengine.ecs.TraitInitializer;

/**
 * Factory of {@link Movable}: its parameters, declared in its schema (REQ-RT-007, REQ-DEF-002, REQ-EDIT-002,
 * ADR-0137, ADR-0331).
 *
 * <p>
 * Declares its parameters in its schema, once: each is read, checked and documented through its declaration. Every
 * range is a check the factory made in code before its schema.
 * </p>
 *
 * @since 11.0.0
 */
final class MovableFactory implements TraitFactory<Movable>
{
    /** The parameters. */
    static final Schema SCHEMA = new Schema();
    /** Horizontal velocity. */
    static final Parameter<Double> VELOCITY_X = SCHEMA.real("velocityX")
                                              .unit(Unit.METERS_PER_SECOND)
                                              .description("Horizontal velocity.")
                                              .defaultValue(0.0);
    /** Vertical velocity, Y up. */
    static final Parameter<Double> VELOCITY_Y = SCHEMA.real("velocityY")
                                              .unit(Unit.METERS_PER_SECOND)
                                              .description("Vertical velocity, Y up.")
                                              .defaultValue(0.0);
    /** Maximum magnitude of the velocity, no limit by default. */
    static final Parameter<Double> MAX_SPEED = SCHEMA.real("maxSpeed")
                                              .unit(Unit.METERS_PER_SECOND)
                                              .description("Maximum magnitude of the velocity, no limit by default.")
                                              .min(0.0)
                                              .defaultValue(Double.POSITIVE_INFINITY);

    /**
     * Creates the factory.
     */
    MovableFactory()
    {
        super();
    }

    @Override
    public TraitInitializer<Movable> read(Configuration parameters)
    {
        final double readVelocityX = VELOCITY_X.readDouble(parameters);
        final double readVelocityY = VELOCITY_Y.readDouble(parameters);
        final double readMaxSpeed = MAX_SPEED.readDouble(parameters);
        return trait ->
        {
            trait.setVelocity(readVelocityX, readVelocityY);
            trait.setMaxSpeed(readMaxSpeed);
        };
    }

    @Override
    public Schema getSchema()
    {
        return SCHEMA;
    }
}
