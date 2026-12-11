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
package com.b3dgs.lionengine.graphics;

import java.util.List;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.SchemaContract;

/**
 * Binds the {@link SchemaContract} to the water definition format: a format read by a loader is not a registry, so
 * the binding names one id, the file, and creates it as the loader does: every declared member read, none undeclared,
 * every default in its range (REQ-EDIT-002, ADR-0331, ADR-0339, ADR-0357).
 */
final class WaterSchemaContractTest extends SchemaContract
{
    /** Id of the file. */
    private static final String WATER = "water";

    /**
     * Creates the test.
     */
    WaterSchemaContractTest()
    {
        super();
    }

    @Override
    protected List<String> getIds()
    {
        return List.of(WATER);
    }

    @Override
    protected Schema getSchema(String id)
    {
        return WaterSchema.SCHEMA;
    }

    @Override
    protected void create(String id, Configuration parameters)
    {
        WaterLoader.read(parameters);
    }
}
