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
 * Factory of {@link Lifetime}: its parameters, declared in its schema (REQ-RT-007, REQ-DEF-002, REQ-EDIT-002,
 * ADR-0137, ADR-0331).
 *
 * <p>
 * Declares its parameters in its schema, once: each is read, checked and documented through its declaration. Every
 * range is a check the factory made in code before its schema.
 * </p>
 *
 * @since 11.0.0
 */
final class LifetimeFactory implements TraitFactory<Lifetime>
{
    /** The parameters. */
    static final Schema SCHEMA = new Schema();
    /** Time the object has left to live. */
    static final Parameter<Double> DURATION = SCHEMA.real("duration")
                                              .unit(Unit.SECONDS)
                                              .description("Time the object has left to live.")
                                              .min(0.0)
                                              .required();

    /**
     * Creates the factory.
     */
    LifetimeFactory()
    {
        super();
    }

    @Override
    public TraitInitializer<Lifetime> read(Configuration parameters)
    {
        final double readDuration = DURATION.readDouble(parameters);
        return trait -> trait.setDuration(readDuration);
    }

    @Override
    public Schema getSchema()
    {
        return SCHEMA;
    }
}
