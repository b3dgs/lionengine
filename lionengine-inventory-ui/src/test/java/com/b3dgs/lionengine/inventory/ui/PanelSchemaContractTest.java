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
package com.b3dgs.lionengine.inventory.ui;

import java.util.List;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.SchemaContract;

/**
 * Binds the {@link SchemaContract} to the panel layout format: a format read by a loader is not a registry, so the
 * binding names the file ({@code panel}) and creates it as the loader does (REQ-EDIT-002, REQ-INV-011, ADR-0331,
 * ADR-0339).
 *
 * <p>
 * The ids of the areas are unique in a file, whatever their kind, so the binding writes the grid area itself and
 * leaves the buttons out; the slots take the id the suite writes.
 * </p>
 */
final class PanelSchemaContractTest extends SchemaContract
{
    /** Id of the file. */
    private static final String PANEL = "panel";

    @Override
    protected List<String> getIds()
    {
        return List.of(PANEL);
    }

    @Override
    protected Schema getSchema(String id)
    {
        return PanelSchema.SCHEMA;
    }

    @Override
    protected String getValues(String id)
    {
        return "{\"grids\": [{\"id\": \"grid\", \"x\": 0, \"y\": 0, \"cellWidth\": 1, \"cellHeight\": 1,"
               + " \"cell\": \"text\"}], \"buttons\": [{\"id\": \"button\", \"x\": 0, \"y\": 0, \"width\": 1,"
               + " \"height\": 1}]}";
    }

    @Override
    protected void create(String id, Configuration parameters)
    {
        PanelReader.read(parameters);
    }
}
