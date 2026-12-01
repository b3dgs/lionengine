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
 * Binds the {@link TraitFactoryContract} to {@link Transformable#FACTORY} (REQ-RT-007, REQ-DEF-002, ADR-0135).
 */
final class TransformableFactoryContractTest extends TraitFactoryContract<Transformable>
{
    /** Tolerance of the checks of a {@code double}. */
    private static final double EPSILON = 1.0E-12;

    @Override
    protected TraitType<Transformable> getType()
    {
        return Transformable.TYPE;
    }

    @Override
    protected String getId()
    {
        return "lionengine:transformable";
    }

    @Override
    protected TraitFactory<Transformable> createFactory()
    {
        return Transformable.FACTORY;
    }

    @Override
    protected String getParameters()
    {
        return "{\"x\": 1.5, \"y\": -2.0, \"width\": 0.5, \"height\": 1.25}";
    }

    @Override
    protected void assertParameters(Transformable trait)
    {
        assertEquals(1.5, trait.getX(), EPSILON);
        assertEquals(-2.0, trait.getY(), EPSILON);
        assertEquals(1.5, trait.getPreviousX(), EPSILON);
        assertEquals(-2.0, trait.getPreviousY(), EPSILON);
        assertEquals(0.5, trait.getWidth(), EPSILON);
        assertEquals(1.25, trait.getHeight(), EPSILON);
    }

    @Override
    protected String getRequiredParameters()
    {
        return "{}";
    }

    @Override
    protected void assertDefaults(Transformable trait)
    {
        assertEquals(0.0, trait.getX(), EPSILON);
        assertEquals(0.0, trait.getY(), EPSILON);
        assertEquals(0.0, trait.getPreviousX(), EPSILON);
        assertEquals(0.0, trait.getPreviousY(), EPSILON);
        assertEquals(0.0, trait.getWidth(), EPSILON);
        assertEquals(0.0, trait.getHeight(), EPSILON);
    }

    @Override
    protected List<InvalidParameters> getInvalidParameters()
    {
        return List.of(
                       new InvalidParameters("{\"x\": \"left\"}", "x"),
                       new InvalidParameters("{\"y\": \"up\"}", "y"),
                       new InvalidParameters("{\"width\": -1}", "width"),
                       new InvalidParameters("{\"height\": -0.5}", "height"));
    }
}
