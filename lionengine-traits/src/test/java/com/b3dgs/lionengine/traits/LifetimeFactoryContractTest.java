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

import java.util.List;

import com.b3dgs.lionengine.ecs.TraitFactory;
import com.b3dgs.lionengine.ecs.TraitFactoryContract;
import com.b3dgs.lionengine.ecs.TraitType;

/**
 * Binds the {@link TraitFactoryContract} to {@link Lifetime#FACTORY} (REQ-RT-007, REQ-DEF-002, ADR-0136).
 */
final class LifetimeFactoryContractTest extends TraitFactoryContract<Lifetime>
{
    /** Tolerance of the checks of a {@code double}. */
    private static final double EPSILON = 1.0E-12;

    @Override
    protected TraitType<Lifetime> getType()
    {
        return Lifetime.TYPE;
    }

    @Override
    protected String getId()
    {
        return "lionengine:lifetime";
    }

    @Override
    protected TraitFactory<Lifetime> createFactory()
    {
        return Lifetime.FACTORY;
    }

    @Override
    protected String getParameters()
    {
        return "{\"duration\": 0.25}";
    }

    @Override
    protected void assertParameters(Lifetime trait)
    {
        assertEquals(0.25, trait.getDuration(), EPSILON);
    }

    @Override
    protected String getRequiredParameters()
    {
        return "{\"duration\": 3}";
    }

    @Override
    protected void assertDefaults(Lifetime trait)
    {
        assertEquals(3.0, trait.getDuration(), EPSILON);
    }

    @Override
    protected List<InvalidParameters> getInvalidParameters()
    {
        return List.of(
                       new InvalidParameters("{}", "duration"),
                       new InvalidParameters("{\"duration\": -0.1}", "duration"),
                       new InvalidParameters("{\"duration\": \"soon\"}", "duration"));
    }
}
