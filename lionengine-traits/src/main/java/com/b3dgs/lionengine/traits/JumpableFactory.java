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
 * Factory of {@link Jumpable}: its parameters, declared in its schema (REQ-RT-007, REQ-DEF-002, REQ-EDIT-002,
 * ADR-0137, ADR-0331).
 *
 * <p>
 * Declares its parameters in its schema, once: each is read, checked and documented through its declaration. Every
 * range is a check the factory made in code before its schema.
 * </p>
 *
 * @since 11.0.0
 */
final class JumpableFactory implements TraitFactory<Jumpable>
{
    /** The parameters. */
    static final Schema SCHEMA = new Schema();
    /** Upward velocity of a jump. */
    static final Parameter<Double> IMPULSE = SCHEMA.real("impulse")
                                              .unit(Unit.METERS_PER_SECOND)
                                              .description("Upward velocity of a jump.")
                                              .min(0.0)
                                              .required();
    /** Time a jump is accepted after leaving the ground. */
    static final Parameter<Double> COYOTE_TIME = SCHEMA.real("coyoteTime")
                                              .unit(Unit.SECONDS)
                                              .description("Time a jump is accepted after leaving the ground.")
                                              .min(0.0)
                                              .defaultValue(Jumpable.DEFAULT_COYOTE_TIME);
    /** Time a jump request is kept in the air. */
    static final Parameter<Double> JUMP_BUFFER = SCHEMA.real("jumpBuffer")
                                              .unit(Unit.SECONDS)
                                              .description("Time a jump request is kept in the air.")
                                              .min(0.0)
                                              .defaultValue(Jumpable.DEFAULT_JUMP_BUFFER);
    /** Factor of the upward velocity on an early release. */
    static final Parameter<Double> CUT_FACTOR = SCHEMA.real("cutFactor")
                                              .unit(Unit.NONE)
                                              .description("Factor of the upward velocity on an early release.")
                                              .min(0.0)
                                              .max(1.0)
                                              .defaultValue(Jumpable.DEFAULT_CUT_FACTOR);
    /** Variable height switch. */
    static final Parameter<Boolean> VARIABLE_HEIGHT = SCHEMA.bool("variableHeight")
                                                            .description("Whether releasing the jump early cuts it.")
                                                            .defaultValue(false);

    /**
     * Creates the factory.
     */
    JumpableFactory()
    {
        super();
    }

    @Override
    public TraitInitializer<Jumpable> read(Configuration parameters)
    {
        final double readImpulse = IMPULSE.readDouble(parameters);
        final double readCoyoteTime = COYOTE_TIME.readDouble(parameters);
        final double readJumpBuffer = JUMP_BUFFER.readDouble(parameters);
        final double readCutFactor = CUT_FACTOR.readDouble(parameters);
        final boolean readVariableHeight = VARIABLE_HEIGHT.readBoolean(parameters);
        return trait ->
        {
            trait.setImpulse(readImpulse);
            trait.setCoyoteTime(readCoyoteTime);
            trait.setJumpBuffer(readJumpBuffer);
            trait.setCutFactor(readCutFactor);
            trait.setVariableHeight(readVariableHeight);
        };
    }

    @Override
    public Schema getSchema()
    {
        return SCHEMA;
    }
}
