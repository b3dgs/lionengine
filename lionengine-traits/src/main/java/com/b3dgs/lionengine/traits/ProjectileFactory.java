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
 * Factory of {@link Projectile}: its parameters, declared in its schema (REQ-STD-025, REQ-RT-007, REQ-DEF-002,
 * REQ-EDIT-002, ADR-0137, ADR-0331, ADR-0428).
 *
 * <p>
 * Declares its parameters in its schema, once: each is read, checked and documented through its declaration. The
 * hits and contacts of a step are runtime state, not parameters.
 * </p>
 *
 * @since 11.0.0
 */
final class ProjectileFactory implements TraitFactory<Projectile>
{
    /** The parameters. */
    static final Schema SCHEMA = new Schema();
    /** The speed a fire gives. */
    static final Parameter<Double> SPEED = SCHEMA.real("speed")
                                                 .unit(Unit.METERS_PER_SECOND)
                                                 .description("Speed a fire gives, above 0.")
                                                 .min(Double.MIN_VALUE)
                                                 .required();
    /** Aimed under gravity. */
    static final Parameter<Boolean> AIMED = SCHEMA.bool("aimed")
                                                  .description("Aimed at a point: the lower arc through it under"
                                                               + " its gravity.")
                                                  .defaultValue(Boolean.FALSE);
    /** A solid tile ends it. */
    static final Parameter<Boolean> HITS_TILES = SCHEMA.bool("hitsTiles")
                                                       .description("A contact with a solid tile ends it.")
                                                       .defaultValue(Boolean.TRUE);
    /** The id of the effect. */
    static final Parameter<String> EFFECT = SCHEMA.text("effect")
                                                  .description("Id of the effect the game creates where it ends.")
                                                  .minLength(1)
                                                  .optional();

    /**
     * Creates the factory.
     */
    ProjectileFactory()
    {
        super();
    }

    @Override
    public TraitInitializer<Projectile> read(Configuration parameters)
    {
        final double readSpeed = SPEED.readDouble(parameters);
        final boolean readAimed = AIMED.readBoolean(parameters);
        final boolean readHitsTiles = HITS_TILES.readBoolean(parameters);
        final String readEffect = EFFECT.read(parameters);
        return trait ->
        {
            trait.setSpeed(readSpeed);
            trait.setAimed(readAimed);
            trait.setHittingTiles(readHitsTiles);
            trait.setEffect(readEffect);
        };
    }

    @Override
    public Schema getSchema()
    {
        return SCHEMA;
    }
}
