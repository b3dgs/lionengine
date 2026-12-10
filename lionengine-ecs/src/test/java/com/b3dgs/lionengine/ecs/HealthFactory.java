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
package com.b3dgs.lionengine.ecs;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.Schema;

/**
 * Factory of the test trait {@link Health}: {@code points}, an {@code int} from 0, {@value #DEFAULT_POINTS} by
 * default, declared in its schema.
 */
final class HealthFactory implements TraitFactory<Health>
{
    /** Parameter of the points. */
    static final String POINTS = "points";
    /** Default points. */
    static final int DEFAULT_POINTS = 10;
    /** The parameters. */
    static final Schema SCHEMA = new Schema();
    /** The points. */
    static final Parameter<Integer> POINTS_VALUE = SCHEMA.integer(POINTS)
                                                         .description("Health points.")
                                                         .min(0)
                                                         .defaultValue(DEFAULT_POINTS);

    /** Number of reads. */
    private int reads;

    /**
     * Creates the factory.
     */
    HealthFactory()
    {
        super();
    }

    @Override
    public TraitInitializer<Health> read(Configuration parameters)
    {
        reads++;
        final int points = POINTS_VALUE.readInt(parameters);
        return trait -> trait.points = points;
    }

    @Override
    public Schema getSchema()
    {
        return SCHEMA;
    }

    /**
     * Returns the number of reads.
     *
     * @return The number of calls to {@link #read(Configuration)}.
     */
    int getReads()
    {
        return reads;
    }
}
