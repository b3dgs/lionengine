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
package com.b3dgs.lionengine.inventory;

import java.util.List;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.SchemaContract;

/**
 * Binds the {@link SchemaContract} to the item catalog format: a format read by a loader is not a registry, so the
 * binding names the file ({@code catalog}) and creates it as the loader does (REQ-EDIT-002, REQ-INV-001, ADR-0331,
 * ADR-0339, ADR-0340).
 *
 * <p>
 * The suite writes the quality of an item at its minimum length, {@code t}, and the attribute values of an item with
 * the key {@code text}, in each form of their union, so the file declares a quality and an attribute of these ids.
 * </p>
 */
final class CatalogSchemaContractTest extends SchemaContract
{
    /** Id of the file. */
    private static final String CATALOG = "catalog";

    @Override
    protected List<String> getIds()
    {
        return List.of(CATALOG);
    }

    @Override
    protected Schema getSchema(String id)
    {
        return CatalogSchema.SCHEMA;
    }

    @Override
    protected String getValues(String id)
    {
        return "{\"qualities\": [{\"id\": \"t\", \"name\": \"t\", \"color\": \"#FFFFFF\"}], "
               + "\"attributes\": [{\"id\": \"text\", \"label\": \"t\", \"color\": \"#FFFFFF\"}]}";
    }

    @Override
    protected void create(String id, Configuration parameters)
    {
        CatalogReader.read(parameters);
    }
}
