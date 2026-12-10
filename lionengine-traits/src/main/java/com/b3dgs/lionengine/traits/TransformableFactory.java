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
 * Factory of {@link Transformable}: its parameters, declared in its schema (REQ-RT-007, REQ-DEF-002, REQ-EDIT-002,
 * ADR-0137, ADR-0331).
 *
 * <p>
 * Declares its parameters in its schema, once: each is read, checked and documented through its declaration. Every
 * range is a check the factory made in code before its schema.
 * </p>
 *
 * @since 11.0.0
 */
final class TransformableFactory implements TraitFactory<Transformable>
{
    /** The parameters. */
    static final Schema SCHEMA = new Schema();
    /** Center horizontal position. */
    static final Parameter<Double> X = SCHEMA.real("x")
                                              .unit(Unit.METERS)
                                              .description("Center horizontal position.")
                                              .defaultValue(0.0);
    /** Center vertical position, Y up. */
    static final Parameter<Double> Y = SCHEMA.real("y")
                                              .unit(Unit.METERS)
                                              .description("Center vertical position, Y up.")
                                              .defaultValue(0.0);
    /** Full width. */
    static final Parameter<Double> WIDTH = SCHEMA.real("width")
                                              .unit(Unit.METERS)
                                              .description("Full width.")
                                              .min(0.0)
                                              .defaultValue(0.0);
    /** Full height. */
    static final Parameter<Double> HEIGHT = SCHEMA.real("height")
                                              .unit(Unit.METERS)
                                              .description("Full height.")
                                              .min(0.0)
                                              .defaultValue(0.0);

    /**
     * Creates the factory.
     */
    TransformableFactory()
    {
        super();
    }

    @Override
    public TraitInitializer<Transformable> read(Configuration parameters)
    {
        final double readX = X.readDouble(parameters);
        final double readY = Y.readDouble(parameters);
        final double readWidth = WIDTH.readDouble(parameters);
        final double readHeight = HEIGHT.readDouble(parameters);
        return trait ->
        {
            trait.setPosition(readX, readY);
            trait.setPreviousPosition(readX, readY);
            trait.setSize(readWidth, readHeight);
        };
    }

    @Override
    public Schema getSchema()
    {
        return SCHEMA;
    }
}
