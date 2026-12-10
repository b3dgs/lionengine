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
 * ADR-0339).
 *
 * <p>
 * The suite writes the quality and the item with the text {@code text}, so the file declares a quality of that id for
 * the item to name.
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
        return "{\"qualities\": [{\"id\": \"text\", \"name\": \"text\", \"color\": \"#FFFFFF\"}]}";
    }

    @Override
    protected void create(String id, Configuration parameters)
    {
        CatalogReader.read(parameters);
    }
}
