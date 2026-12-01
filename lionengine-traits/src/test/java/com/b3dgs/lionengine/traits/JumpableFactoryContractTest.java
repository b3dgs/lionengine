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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import com.b3dgs.lionengine.ecs.TraitFactory;
import com.b3dgs.lionengine.ecs.TraitFactoryContract;
import com.b3dgs.lionengine.ecs.TraitType;

/**
 * Binds the {@link TraitFactoryContract} to {@link Jumpable#FACTORY} (REQ-RT-007, REQ-DEF-002, ADR-0137).
 */
final class JumpableFactoryContractTest extends TraitFactoryContract<Jumpable>
{
    /** Tolerance of the checks of a {@code double}. */
    private static final double EPSILON = 1.0E-12;

    @Override
    protected TraitType<Jumpable> getType()
    {
        return Jumpable.TYPE;
    }

    @Override
    protected String getId()
    {
        return "lionengine:jumpable";
    }

    @Override
    protected TraitFactory<Jumpable> createFactory()
    {
        return Jumpable.FACTORY;
    }

    @Override
    protected String getParameters()
    {
        return "{\"impulse\": 9.5, \"coyoteTime\": 0.2, \"jumpBuffer\": 0.15, \"cutFactor\": 0.25, \"variableHeight\": true}";
    }

    @Override
    protected void assertParameters(Jumpable trait)
    {
        assertEquals(9.5, trait.getImpulse(), EPSILON);
        assertEquals(0.2, trait.getCoyoteTime(), EPSILON);
        assertEquals(0.15, trait.getJumpBuffer(), EPSILON);
        assertEquals(0.25, trait.getCutFactor(), EPSILON);
        assertTrue(trait.isVariableHeight());
    }

    @Override
    protected String getRequiredParameters()
    {
        return "{\"impulse\": 8}";
    }

    @Override
    protected void assertDefaults(Jumpable trait)
    {
        assertEquals(8.0, trait.getImpulse(), EPSILON);
        assertEquals(Jumpable.DEFAULT_COYOTE_TIME, trait.getCoyoteTime(), EPSILON);
        assertEquals(Jumpable.DEFAULT_JUMP_BUFFER, trait.getJumpBuffer(), EPSILON);
        assertEquals(Jumpable.DEFAULT_CUT_FACTOR, trait.getCutFactor(), EPSILON);
        assertFalse(trait.isVariableHeight());
    }

    @Override
    protected List<InvalidParameters> getInvalidParameters()
    {
        return List.of(
                       new InvalidParameters("{}", "impulse"),
                       new InvalidParameters("{\"impulse\": -1}", "impulse"),
                       new InvalidParameters("{\"impulse\": 5, \"coyoteTime\": -0.1}", "coyoteTime"),
                       new InvalidParameters("{\"impulse\": 5, \"jumpBuffer\": \"long\"}", "jumpBuffer"),
                       new InvalidParameters("{\"impulse\": 5, \"cutFactor\": 1.5}", "cutFactor"),
                       new InvalidParameters("{\"impulse\": 5, \"cutFactor\": -0.5}", "cutFactor"),
                       new InvalidParameters("{\"impulse\": 5, \"variableHeight\": 1}", "variableHeight"),
                       new InvalidParameters("{\"impulse\": 5, \"grounded\": true}", "grounded"));
    }
}
