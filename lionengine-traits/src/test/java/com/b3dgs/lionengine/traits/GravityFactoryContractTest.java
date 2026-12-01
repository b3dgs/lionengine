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
 * Binds the {@link TraitFactoryContract} to {@link Gravity#FACTORY} (REQ-RT-007, REQ-DEF-002, ADR-0137).
 */
final class GravityFactoryContractTest extends TraitFactoryContract<Gravity>
{
    /** Tolerance of the checks of a {@code double}. */
    private static final double EPSILON = 1.0E-12;

    @Override
    protected TraitType<Gravity> getType()
    {
        return Gravity.TYPE;
    }

    @Override
    protected String getId()
    {
        return "lionengine:gravity";
    }

    @Override
    protected TraitFactory<Gravity> createFactory()
    {
        return Gravity.FACTORY;
    }

    @Override
    protected String getParameters()
    {
        return "{\"acceleration\": -25.0, \"terminalVelocity\": 12.0}";
    }

    @Override
    protected void assertParameters(Gravity trait)
    {
        assertEquals(-25.0, trait.getAcceleration(), EPSILON);
        assertEquals(12.0, trait.getTerminalVelocity(), EPSILON);
    }

    @Override
    protected String getRequiredParameters()
    {
        return "{\"acceleration\": -9.8}";
    }

    @Override
    protected void assertDefaults(Gravity trait)
    {
        assertEquals(-9.8, trait.getAcceleration(), EPSILON);
        assertTrue(Double.isInfinite(trait.getTerminalVelocity()));
    }

    @Override
    protected List<InvalidParameters> getInvalidParameters()
    {
        return List.of(
                       new InvalidParameters("{}", "acceleration"),
                       new InvalidParameters("{\"acceleration\": \"down\"}", "acceleration"),
                       new InvalidParameters("{\"acceleration\": -1, \"terminalVelocity\": -2}", "terminalVelocity"));
    }
}
