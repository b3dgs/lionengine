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

import java.util.List;

import com.b3dgs.lionengine.ecs.TraitFactory;
import com.b3dgs.lionengine.ecs.TraitFactoryContract;
import com.b3dgs.lionengine.ecs.TraitType;

/**
 * Binds the {@link TraitFactoryContract} to {@link Depth#FACTORY} (REQ-DEPTH-004, REQ-RT-007, REQ-DEF-002, ADR-0137,
 * ADR-0254).
 */
final class DepthFactoryContractTest extends TraitFactoryContract<Depth>
{
    /**
     * Creates the test.
     */
    DepthFactoryContractTest()
    {
        super();
    }

    @Override
    protected TraitType<Depth> getType()
    {
        return Depth.TYPE;
    }

    @Override
    protected String getId()
    {
        return "lionengine:depth";
    }

    @Override
    protected TraitFactory<Depth> createFactory()
    {
        return Depth.FACTORY;
    }

    @Override
    protected String getParameters()
    {
        return "{\"z\": 120.5, \"anchorX\": 0.25, \"anchorY\": 1.0}";
    }

    @Override
    protected void assertParameters(Depth trait)
    {
        DepthTest.assertState(trait, 120.5, 120.5, 0.25, 1.0);
    }

    @Override
    protected String getRequiredParameters()
    {
        return "{}";
    }

    @Override
    protected void assertDefaults(Depth trait)
    {
        DepthTest.assertState(trait, 0.0, 0.0, 0.5, 0.5);
    }

    @Override
    protected List<InvalidParameters> getInvalidParameters()
    {
        return List.of(
                       new InvalidParameters("{\"z\": \"far\"}", "z"),
                       new InvalidParameters("{\"anchorX\": \"left\"}", "anchorX"),
                       new InvalidParameters("{\"anchorY\": true}", "anchorY"));
    }
}
