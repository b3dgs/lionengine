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

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

/**
 * Binds the {@link TraitFactoryContract} to the test factory {@link HealthFactory}.
 */
final class HealthFactoryContractTest extends TraitFactoryContract<Health>
{
    /** Points of the full parameter object. */
    private static final int POINTS = 7;

    @Override
    protected TraitType<Health> getType()
    {
        return new HealthType();
    }

    @Override
    protected String getId()
    {
        return "test:health";
    }

    @Override
    protected TraitFactory<Health> createFactory()
    {
        return new HealthFactory();
    }

    @Override
    protected String getParameters()
    {
        return "{\"points\": " + POINTS + "}";
    }

    @Override
    protected void assertParameters(Health trait)
    {
        assertEquals(POINTS, trait.points);
    }

    @Override
    protected String getRequiredParameters()
    {
        return "{}";
    }

    @Override
    protected void assertDefaults(Health trait)
    {
        assertEquals(HealthFactory.DEFAULT_POINTS, trait.points);
    }

    @Override
    protected List<InvalidParameters> getInvalidParameters()
    {
        return List.of(new InvalidParameters("{\"points\": -1}", HealthFactory.POINTS),
                       new InvalidParameters("{\"points\": 1.5}", HealthFactory.POINTS),
                       new InvalidParameters("{\"points\": \"many\"}", HealthFactory.POINTS),
                       new InvalidParameters("{\"points\": 3000000000}", HealthFactory.POINTS));
    }
}
