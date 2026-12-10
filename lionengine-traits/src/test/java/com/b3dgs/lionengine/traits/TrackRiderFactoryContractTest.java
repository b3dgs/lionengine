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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.util.List;

import com.b3dgs.lionengine.ecs.TraitFactory;
import com.b3dgs.lionengine.ecs.TraitFactoryContract;
import com.b3dgs.lionengine.ecs.TraitType;

/**
 * Binds the {@link TraitFactoryContract} to {@link TrackRider#FACTORY} (REQ-STD-022, REQ-RT-007, REQ-DEF-002,
 * ADR-0137, ADR-0312).
 */
final class TrackRiderFactoryContractTest extends TraitFactoryContract<TrackRider>
{
    /** Tolerance of the checks of a {@code double}. */
    private static final double EPSILON = 1.0E-12;
    /** Name of the grip speed parameter. */
    private static final String GRIP_SPEED = "gripSpeed";

    @Override
    protected TraitType<TrackRider> getType()
    {
        return TrackRider.TYPE;
    }

    @Override
    protected String getId()
    {
        return "lionengine:track-rider";
    }

    @Override
    protected TraitFactory<TrackRider> createFactory()
    {
        return TrackRider.FACTORY;
    }

    @Override
    protected String getParameters()
    {
        return "{\"gravity\": -5.25, \"gripSpeed\": 3}";
    }

    @Override
    protected void assertParameters(TrackRider trait)
    {
        assertEquals(-5.25, trait.getGravity(), EPSILON);
        assertEquals(3.0, trait.getGripSpeed(), EPSILON);
        assertFalse(trait.isRiding());
    }

    @Override
    protected String getRequiredParameters()
    {
        return "{}";
    }

    @Override
    protected void assertDefaults(TrackRider trait)
    {
        assertEquals(0.0, trait.getGravity(), EPSILON);
        assertEquals(0.0, trait.getGripSpeed(), EPSILON);
        assertFalse(trait.isRiding());
        assertEquals(0.0, trait.getDistance(), EPSILON);
        assertEquals(0.0, trait.getSpeed(), EPSILON);
    }

    @Override
    protected List<InvalidParameters> getInvalidParameters()
    {
        return List.of(new InvalidParameters("{\"gravity\": \"down\"}", "gravity"),
                       new InvalidParameters("{\"gripSpeed\": -1}", GRIP_SPEED),
                       new InvalidParameters("{\"gripSpeed\": \"fast\"}", GRIP_SPEED),
                       new InvalidParameters("{\"distance\": 1}", "distance"),
                       new InvalidParameters("{\"speed\": 1}", "speed"));
    }
}
