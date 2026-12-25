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

import java.util.List;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.Unit;
import com.b3dgs.lionengine.ecs.TraitFactory;
import com.b3dgs.lionengine.ecs.TraitInitializer;

/**
 * Factory of {@link Hanger}: its parameters, declared in its schema (REQ-STD-024, REQ-RT-007, REQ-DEF-002,
 * REQ-EDIT-002, ADR-0137, ADR-0331, ADR-0426).
 *
 * <p>
 * Declares its parameters in its schema, once: each is read, checked and documented through its declaration. The
 * state (the line held, the times left) is runtime state, not a parameter.
 * </p>
 *
 * @since 11.0.0
 */
final class HangerFactory implements TraitFactory<Hanger>
{
    /** The highest index of a kind. */
    static final int MAX_KIND = Integer.SIZE - 1;

    /** The parameters. */
    static final Schema SCHEMA = new Schema();
    /** Horizontal place of the hands from the middle of the top of the box. */
    static final Parameter<Double> HANDS_X = SCHEMA.real("handsX")
                                                   .unit(Unit.METERS)
                                                   .description("Hands from the middle of the box top, right.")
                                                   .defaultValue(0.0);
    /** Vertical place of the hands from the middle of the top of the box. */
    static final Parameter<Double> HANDS_Y = SCHEMA.real("handsY")
                                                   .unit(Unit.METERS)
                                                   .description("Hands from the middle of the box top, up.")
                                                   .defaultValue(0.0);
    /** Distance under the hands a line is still caught. */
    static final Parameter<Double> CATCH_DISTANCE = SCHEMA.real("catchDistance")
                                                          .unit(Unit.METERS)
                                                          .description("Distance under the hands a line is caught.")
                                                          .min(0.0)
                                                          .defaultValue(0.0);
    /** Delay before catching again. */
    static final Parameter<Double> DELAY = SCHEMA.real("delay")
                                                 .unit(Unit.SECONDS)
                                                 .description("Delay after letting go before catching again.")
                                                 .min(0.0)
                                                 .defaultValue(Hanger.DEFAULT_DELAY);
    /** Duration of a climb. */
    static final Parameter<Double> CLIMB_DURATION = SCHEMA.real("climbDuration")
                                                          .unit(Unit.SECONDS)
                                                          .description("Duration of a climb up onto a line, "
                                                                       + "or down from it.")
                                                          .min(0.0)
                                                          .defaultValue(0.0);
    /** Distance between the two hands. */
    static final Parameter<Double> GRIP = SCHEMA.real("grip")
                                                .unit(Unit.METERS)
                                                .description("Distance between the two hands.")
                                                .min(0.0)
                                                .defaultValue(0.0);
    /** Distance past an end of the line before letting go. */
    static final Parameter<Double> END_MARGIN = SCHEMA.real("endMargin")
                                                      .unit(Unit.METERS)
                                                      .description("Distance past an end of the line before letting "
                                                                   + "go, stopped at the ends when absent.")
                                                      .min(0.0)
                                                      .optional();
    /** Indexes of the kinds caught. */
    static final Parameter<List<Integer>> KINDS = SCHEMA.integer("kinds")
                                                        .min(0)
                                                        .max(MAX_KIND)
                                                        .description("Indexes of the kinds caught, all when absent.")
                                                        .list()
                                                        .optional();

    /**
     * Creates the factory.
     */
    HangerFactory()
    {
        super();
    }

    /**
     * Returns the mask of a list of kind indexes.
     *
     * @param indexes The indexes, each in {@code [0, 31]}.
     * @return The mask, the kind {@code i} the bit {@code 1 << i}.
     */
    static int toMask(List<Integer> indexes)
    {
        int mask = 0;
        for (int i = 0; i < indexes.size(); i++)
        {
            mask |= 1 << indexes.get(i).intValue();
        }
        return mask;
    }

    @Override
    public TraitInitializer<Hanger> read(Configuration parameters)
    {
        final double readHandsX = HANDS_X.readDouble(parameters);
        final double readHandsY = HANDS_Y.readDouble(parameters);
        final double readCatchDistance = CATCH_DISTANCE.readDouble(parameters);
        final double readDelay = DELAY.readDouble(parameters);
        final double readClimbDuration = CLIMB_DURATION.readDouble(parameters);
        final double readGrip = GRIP.readDouble(parameters);
        final double readEndMargin = END_MARGIN.isPresent(parameters) ? END_MARGIN.readDouble(parameters)
                                                                      : Hanger.NO_END_MARGIN;
        final int readKinds = KINDS.isPresent(parameters) ? toMask(KINDS.read(parameters)) : Hanger.ALL_KINDS;
        return trait ->
        {
            trait.setHands(readHandsX, readHandsY);
            trait.setCatchDistance(readCatchDistance);
            trait.setDelay(readDelay);
            trait.setClimbDuration(readClimbDuration);
            trait.setGrip(readGrip);
            trait.setEndMargin(readEndMargin);
            trait.setKinds(readKinds);
        };
    }

    @Override
    public Schema getSchema()
    {
        return SCHEMA;
    }
}
