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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import com.b3dgs.lionengine.ecs.TraitFactory;
import com.b3dgs.lionengine.ecs.TraitFactoryContract;
import com.b3dgs.lionengine.ecs.TraitType;

/**
 * Binds the {@link TraitFactoryContract} to {@link Steerer#FACTORY} (REQ-STD-019, REQ-RT-007, REQ-DEF-002, ADR-0137,
 * ADR-0240).
 */
final class SteererFactoryContractTest extends TraitFactoryContract<Steerer>
{
    /** Tolerance of the checks of a {@code double}. */
    private static final double EPSILON = 1.0E-12;

    @Override
    protected TraitType<Steerer> getType()
    {
        return Steerer.TYPE;
    }

    @Override
    protected String getId()
    {
        return "lionengine:steerer";
    }

    @Override
    protected TraitFactory<Steerer> createFactory()
    {
        return Steerer.FACTORY;
    }

    @Override
    protected String getParameters()
    {
        return "{\"maxAcceleration\": 12.5}";
    }

    @Override
    protected void assertParameters(Steerer trait)
    {
        assertEquals(12.5, trait.getMaxAcceleration(), EPSILON);
        assertEquals(0.0, trait.getWanderAngle(), EPSILON);
        assertEquals(0, trait.getPathIndex());
    }

    @Override
    protected String getRequiredParameters()
    {
        return "{}";
    }

    @Override
    protected void assertDefaults(Steerer trait)
    {
        assertTrue(Double.isInfinite(trait.getMaxAcceleration()));
        assertEquals(0.0, trait.getWanderAngle(), EPSILON);
        assertEquals(0, trait.getPathIndex());
    }

    @Override
    protected List<InvalidParameters> getInvalidParameters()
    {
        return List.of(new InvalidParameters("{\"maxAcceleration\": 0}", "maxAcceleration"),
                       new InvalidParameters("{\"maxAcceleration\": -1}", "maxAcceleration"),
                       new InvalidParameters("{\"maxAcceleration\": \"fast\"}", "maxAcceleration"),
                       new InvalidParameters("{\"wanderAngle\": 10}", "wanderAngle"),
                       new InvalidParameters("{\"pathIndex\": 1}", "pathIndex"));
    }
}
