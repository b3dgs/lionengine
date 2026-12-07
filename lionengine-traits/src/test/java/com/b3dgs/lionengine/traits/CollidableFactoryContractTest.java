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
 * Binds the {@link TraitFactoryContract} to {@link Collidable#FACTORY} (REQ-RT-007, REQ-DEF-002, ADR-0137).
 */
final class CollidableFactoryContractTest extends TraitFactoryContract<Collidable>
{
    /** Tolerance of the checks of a {@code double}. */
    private static final double EPSILON = 1.0E-12;

    @Override
    protected TraitType<Collidable> getType()
    {
        return Collidable.TYPE;
    }

    @Override
    protected String getId()
    {
        return "lionengine:collidable";
    }

    @Override
    protected TraitFactory<Collidable> createFactory()
    {
        return Collidable.FACTORY;
    }

    @Override
    protected String getParameters()
    {
        return "{\"width\": 1.0, \"height\": 2.0, \"offsetX\": 0.25, \"offsetY\": -0.5, \"layer\": 4, \"mask\": 10, \"trigger\": true, "
               + "\"swept\": true, \"role\": \"platform\"}";
    }

    @Override
    protected void assertParameters(Collidable trait)
    {
        assertEquals(1.0, trait.getWidth(), EPSILON);
        assertEquals(2.0, trait.getHeight(), EPSILON);
        assertEquals(0.25, trait.getOffsetX(), EPSILON);
        assertEquals(-0.5, trait.getOffsetY(), EPSILON);
        assertEquals(4, trait.getLayer());
        assertEquals(10, trait.getMask());
        assertTrue(trait.isTrigger());
        assertTrue(trait.isSwept());
        assertEquals(CollisionRole.PLATFORM, trait.getRole());
    }

    @Override
    protected String getRequiredParameters()
    {
        return "{\"width\": 1, \"height\": 1}";
    }

    @Override
    protected void assertDefaults(Collidable trait)
    {
        assertEquals(1.0, trait.getWidth(), EPSILON);
        assertEquals(1.0, trait.getHeight(), EPSILON);
        assertEquals(0.0, trait.getOffsetX(), EPSILON);
        assertEquals(0.0, trait.getOffsetY(), EPSILON);
        assertEquals(Collidable.DEFAULT_LAYER, trait.getLayer());
        assertEquals(Collidable.ALL_LAYERS, trait.getMask());
        assertFalse(trait.isTrigger());
        assertFalse(trait.isSwept());
        assertEquals(CollisionRole.NONE, trait.getRole());
    }

    @Override
    protected List<InvalidParameters> getInvalidParameters()
    {
        return List.of(
                       new InvalidParameters("{\"height\": 1}", "width"),
                       new InvalidParameters("{\"width\": 1}", "height"),
                       new InvalidParameters("{\"width\": -1, \"height\": 1}", "width"),
                       new InvalidParameters("{\"width\": 1, \"height\": -1}", "height"),
                       new InvalidParameters("{\"width\": 1, \"height\": 1, \"offsetX\": \"left\"}", "offsetX"),
                       new InvalidParameters("{\"width\": 1, \"height\": 1, \"layer\": 1.5}", "layer"),
                       new InvalidParameters("{\"width\": 1, \"height\": 1, \"mask\": 3000000000}", "mask"),
                       new InvalidParameters("{\"width\": 1, \"height\": 1, \"trigger\": \"yes\"}", "trigger"),
                       new InvalidParameters("{\"width\": 1, \"height\": 1, \"swept\": 1}", "swept"),
                       new InvalidParameters("{\"width\": 1, \"height\": 1, \"role\": \"wall\"}", "role"),
                       new InvalidParameters("{\"width\": 1, \"height\": 1, \"role\": \"SOLID\"}", "role"),
                       new InvalidParameters("{\"width\": 1, \"height\": 1, \"role\": 1}", "role"),
                       new InvalidParameters("{\"radius\": -0.5}", "radius"),
                       new InvalidParameters("{\"radius\": 0.5, \"width\": 1}", "radius"),
                       new InvalidParameters("{\"radius\": 0.5, \"height\": 1}", "radius"),
                       new InvalidParameters("{\"radius\": \"big\"}", "radius"));
    }
}
