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

import java.util.List;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.SchemaContract;

/**
 * Binds the completeness suite {@link SchemaContract} of the {@code core} test JAR to a {@link TraitFactoryRegistry}
 * (ADR-0331 decision 6, ADR-0045, REQ-EDIT-002).
 *
 * <p>
 * Published in the {@code ecs} test JAR: a module that registers trait factories binds it with a registry holding
 * them, of a fresh {@link World}. The suite checks each registered id: its factory declares a schema
 * ({@link TraitFactory#getSchema()}), reads every declared parameter and nothing else, and each range holds its
 * default. Each parameter object is read as an {@link ObjectDefinition} reads it: through the factory, then the check
 * of the unread members. Reading changes nothing in the world.
 * </p>
 *
 * @since 11.0.0
 */
public abstract class TraitSchemaContract extends SchemaContract
{
    /** The registry under test, created at its first use. */
    private TraitFactoryRegistry registry;

    /**
     * Creates the suite.
     */
    protected TraitSchemaContract()
    {
        super();
    }

    /**
     * Creates the registry under test, with every factory of the module registered.
     *
     * @return The registry, of a fresh world.
     */
    protected abstract TraitFactoryRegistry createRegistry();

    @Override
    protected final List<String> getIds()
    {
        return getRegistry().getIds();
    }

    @Override
    protected final Schema getSchema(String id)
    {
        return getRegistry().getSchema(id);
    }

    @Override
    protected final void create(String id, Configuration parameters)
    {
        getRegistry().read(id, parameters);
    }

    /**
     * Returns the registry under test.
     *
     * @return The registry, created at the first call.
     */
    private TraitFactoryRegistry getRegistry()
    {
        if (registry == null)
        {
            registry = createRegistry();
        }
        return registry;
    }
}
