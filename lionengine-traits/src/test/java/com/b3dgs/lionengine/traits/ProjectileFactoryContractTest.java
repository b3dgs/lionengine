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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import com.b3dgs.lionengine.ecs.TraitFactory;
import com.b3dgs.lionengine.ecs.TraitFactoryContract;
import com.b3dgs.lionengine.ecs.TraitType;

/**
 * Binds the {@link TraitFactoryContract} to {@link Projectile#FACTORY} (REQ-STD-025, REQ-RT-007, REQ-DEF-002,
 * ADR-0137, ADR-0428).
 */
final class ProjectileFactoryContractTest extends TraitFactoryContract<Projectile>
{
    /** Tolerance of the checks of a {@code double}. */
    private static final double EPSILON = 1.0E-12;
    /** Name of the speed parameter. */
    private static final String SPEED = "speed";

    @Override
    protected TraitType<Projectile> getType()
    {
        return Projectile.TYPE;
    }

    @Override
    protected String getId()
    {
        return "lionengine:projectile";
    }

    @Override
    protected TraitFactory<Projectile> createFactory()
    {
        return Projectile.FACTORY;
    }

    @Override
    protected String getParameters()
    {
        return "{\"speed\": 12.5, \"aimed\": true, \"hitsTiles\": false, \"effect\": \"spark\"}";
    }

    @Override
    protected void assertParameters(Projectile trait)
    {
        assertEquals(12.5, trait.getSpeed(), EPSILON);
        assertTrue(trait.isAimed());
        assertEquals(Boolean.FALSE, Boolean.valueOf(trait.isHittingTiles()));
        assertEquals("spark", trait.getEffect());
    }

    @Override
    protected String getRequiredParameters()
    {
        return "{\"speed\": 3}";
    }

    @Override
    protected void assertDefaults(Projectile trait)
    {
        assertEquals(3.0, trait.getSpeed(), EPSILON);
        assertEquals(Boolean.FALSE, Boolean.valueOf(trait.isAimed()));
        assertTrue(trait.isHittingTiles());
        assertNull(trait.getEffect());
    }

    @Override
    protected List<InvalidParameters> getInvalidParameters()
    {
        return List.of(new InvalidParameters("{}", SPEED),
                       new InvalidParameters("{\"speed\": 0}", SPEED),
                       new InvalidParameters("{\"speed\": -2}", SPEED),
                       new InvalidParameters("{\"speed\": \"fast\"}", SPEED),
                       new InvalidParameters("{\"speed\": 2, \"aimed\": 1}", "aimed"),
                       new InvalidParameters("{\"speed\": 2, \"hitsTiles\": \"no\"}", "hitsTiles"),
                       new InvalidParameters("{\"speed\": 2, \"effect\": \"\"}", "effect"),
                       new InvalidParameters("{\"speed\": 2, \"hit\": 1}", "hit"));
    }
}
