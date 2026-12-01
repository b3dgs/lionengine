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
 * Binds the {@link TraitFactoryContract} to {@link Movable#FACTORY} (REQ-RT-007, REQ-DEF-002, ADR-0137).
 */
final class MovableFactoryContractTest extends TraitFactoryContract<Movable>
{
    /** Tolerance of the checks of a {@code double}. */
    private static final double EPSILON = 1.0E-12;

    @Override
    protected TraitType<Movable> getType()
    {
        return Movable.TYPE;
    }

    @Override
    protected String getId()
    {
        return "lionengine:movable";
    }

    @Override
    protected TraitFactory<Movable> createFactory()
    {
        return Movable.FACTORY;
    }

    @Override
    protected String getParameters()
    {
        return "{\"velocityX\": 3.0, \"velocityY\": -4.0, \"maxSpeed\": 8.0}";
    }

    @Override
    protected void assertParameters(Movable trait)
    {
        assertEquals(3.0, trait.getVelocityX(), EPSILON);
        assertEquals(-4.0, trait.getVelocityY(), EPSILON);
        assertEquals(8.0, trait.getMaxSpeed(), EPSILON);
    }

    @Override
    protected String getRequiredParameters()
    {
        return "{}";
    }

    @Override
    protected void assertDefaults(Movable trait)
    {
        assertEquals(0.0, trait.getVelocityX(), EPSILON);
        assertEquals(0.0, trait.getVelocityY(), EPSILON);
        assertTrue(Double.isInfinite(trait.getMaxSpeed()));
    }

    @Override
    protected List<InvalidParameters> getInvalidParameters()
    {
        return List.of(
                       new InvalidParameters("{\"velocityX\": \"fast\"}", "velocityX"),
                       new InvalidParameters("{\"maxSpeed\": -1}", "maxSpeed"),
                       new InvalidParameters("{\"maxSpeed\": true}", "maxSpeed"));
    }
}
