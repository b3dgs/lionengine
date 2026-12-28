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
package com.b3dgs.lionengine.graphics.effect;

import java.util.List;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.FormatHeader;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.Unit;

/**
 * The parameters of a particle effect file, declared once: names, types, units, ranges and defaults, read through them
 * by {@link ParticleEffectFile} (REQ-PART-015, REQ-EDIT-002).
 */
final class ParticleEffectSchema
{
    /** Particles alive at once of a part that does not say it. */
    static final int DEFAULT_CAPACITY = 64;

    /** The members of a part. */
    static final Schema PART = new Schema();
    /** The particle file. */
    static final Parameter<String> PARTICLES = PART.resourceKey("particles")
                                                   .description("Resource key of the particle file"
                                                                + " (lionengine.particles).")
                                                   .required();
    /** The sheet of the images. */
    static final Parameter<String> SHEET = PART.resourceKey("sheet")
                                               .description("Id of the sprite sheet of the particles, the key of its"
                                                            + " file (lionengine.sheet); squares of their color"
                                                            + " without it.")
                                               .optional();
    /** The capacity of the pool. */
    static final Parameter<Integer> CAPACITY = PART.integer("capacity")
                                                   .description("Most particles of this part alive at once, over every"
                                                                + " play of the effect.")
                                                   .min(1)
                                                   .defaultValue(DEFAULT_CAPACITY);
    /** The burst. */
    static final Parameter<Integer> BURST = PART.integer("burst")
                                                .description("Particles thrown at once, at the end of the delay.")
                                                .basic()
                                                .min(0)
                                                .defaultValue(0);
    /** The delay. */
    static final Parameter<Double> DELAY = PART.real("delay")
                                               .unit(Unit.SECONDS)
                                               .description("Time from the start of the effect to the first particles.")
                                               .basic()
                                               .min(0.0)
                                               .defaultValue(0.0);
    /** The duration. */
    static final Parameter<Double> DURATION = PART.real("duration")
                                                  .unit(Unit.SECONDS)
                                                  .description("Time the rate of the particle file is emitted for,"
                                                               + " after the delay.")
                                                  .basic()
                                                  .min(0.0)
                                                  .defaultValue(0.0);
    /** The emission until the stop. */
    static final Parameter<Boolean> ENDLESS = PART.bool("endless")
                                                  .description("Emit until the game stops the effect, instead of for a"
                                                               + " duration.")
                                                  .defaultValue(Boolean.FALSE);
    /** The offset. */
    static final Parameter<List<Double>> OFFSET = PART.real("offset")
                                                      .unit(Unit.METERS)
                                                      .list()
                                                      .minCount(2)
                                                      .maxCount(2)
                                                      .description("Place of the emitter from the place of the effect,"
                                                                   + " two numbers x and y, Y up.")
                                                      .defaultValue(List.of(0.0, 0.0));
    /** The layer. */
    static final Parameter<Integer> LAYER = PART.integer("layer")
                                                .description("Render layer, added to the layer of the effect.")
                                                .defaultValue(0);

    /** The members of the file. */
    static final Schema SCHEMA = new Schema();
    /** The header of the file. */
    static final FormatHeader HEADER = SCHEMA.header(ParticleEffectLoader.FORMAT, ParticleEffectLoader.VERSION);
    /** The parts. */
    static final Parameter<List<Configuration>> PARTS = SCHEMA.object("parts", PART)
                                                              .list()
                                                              .minCount(1)
                                                              .description("Parts of the effect, one emitter each, in"
                                                                           + " the order they are drawn.")
                                                              .required();

    static
    {
        SCHEMA.close();
    }

    /**
     * Private constructor.
     */
    private ParticleEffectSchema()
    {
        throw new UnsupportedOperationException();
    }
}
