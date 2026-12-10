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
 * Factory of {@link TrackRider}: its parameters, declared in its schema (REQ-RT-007, REQ-DEF-002, REQ-EDIT-002,
 * ADR-0137, ADR-0312, ADR-0331).
 *
 * <p>
 * Declares its parameters in its schema, once: each is read, checked and documented through its declaration. Every
 * range is a check the factory made in code before its schema. The track ridden, the distance and the speed are
 * runtime state, not parameters.
 * </p>
 *
 * @since 11.0.0
 */
final class TrackRiderFactory implements TraitFactory<TrackRider>
{
    /** The parameters. */
    static final Schema SCHEMA = new Schema();
    /** Vertical acceleration along the track, negative down. */
    static final Parameter<Double> GRAVITY = SCHEMA.real("gravity")
                                              .unit(Unit.METERS_PER_SECOND_SQUARED)
                                              .description("Vertical acceleration along the track, negative down.")
                                              .defaultValue(0.0);
    /** Speed under which the rider falls off a place facing down, {@code 0} never falls off. */
    static final Parameter<Double> GRIP_SPEED = SCHEMA.real("gripSpeed")
                                              .unit(Unit.METERS_PER_SECOND)
                                              .description("Speed under which the rider falls off a place facing down.")
                                              .min(0.0)
                                              .defaultValue(0.0);

    /**
     * Creates the factory.
     */
    TrackRiderFactory()
    {
        super();
    }

    @Override
    public TraitInitializer<TrackRider> read(Configuration parameters)
    {
        final double readGravity = GRAVITY.readDouble(parameters);
        final double readGripSpeed = GRIP_SPEED.readDouble(parameters);
        return trait ->
        {
            trait.setGravity(readGravity);
            trait.setGripSpeed(readGripSpeed);
        };
    }

    @Override
    public Schema getSchema()
    {
        return SCHEMA;
    }
}
