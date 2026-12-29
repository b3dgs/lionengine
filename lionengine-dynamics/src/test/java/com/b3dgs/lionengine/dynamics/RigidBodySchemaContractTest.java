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
package com.b3dgs.lionengine.dynamics;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.ecs.TraitFactory;
import com.b3dgs.lionengine.ecs.TraitFactoryRegistry;
import com.b3dgs.lionengine.ecs.TraitInitializer;
import com.b3dgs.lionengine.ecs.TraitSchemaContract;
import com.b3dgs.lionengine.ecs.World;

/**
 * Binds the {@link TraitSchemaContract} to the registry of the trait factories of {@code dynamics}: the rigid body
 * declares its schema, reads every declared parameter and nothing else, and each range holds its default
 * (REQ-EDIT-002, REQ-DEF-002, ADR-0331, ADR-0338, ADR-0339).
 *
 * <p>
 * The suite writes the coordinates of the polygon as a list of the minimum count of numbers of the same value, which
 * is no strictly convex polygon: that check crosses the elements of the list and stays in code, so the factory is
 * registered through {@link PolygonTolerant}, which accepts exactly that refusal (the polygon of a valid file is
 * checked by {@link RigidBodyFactoryContractTest}). The shape is the last member the factory reads, so every parameter is read
 * when the polygon is refused.
 * </p>
 */
final class RigidBodySchemaContractTest extends TraitSchemaContract
{
    @Override
    protected TraitFactoryRegistry createRegistry()
    {
        final World world = new World();
        final TraitFactoryRegistry registry = new TraitFactoryRegistry(world);
        registry.register("lionengine:rigid-body", world.register(RigidBody.TYPE), new PolygonTolerant());
        return registry;
    }

    /**
     * The factory of the rigid body, without the refusal of a polygon that is not strictly convex and of an outline that
     * crosses itself.
     */
    private static final class PolygonTolerant implements TraitFactory<RigidBody>
    {
        @Override
        public TraitInitializer<RigidBody> read(Configuration parameters)
        {
            try
            {
                return RigidBody.FACTORY.read(parameters);
            }
            catch (final DefinitionException exception)
            {
                final String name = exception.getParameter();
                final boolean corners = name.endsWith(RigidBodyFactory.VERTICES.getName())
                                        || name.equals(RigidBodyFactory.OUTLINE.getName());
                if (exception.getCause() == null || !corners)
                {
                    throw exception;
                }
                return trait ->
                {
                    // Nothing to initialize: the shape was refused after every parameter was read
                };
            }
        }

        @Override
        public Schema getSchema()
        {
            return RigidBody.FACTORY.getSchema();
        }
    }
}
