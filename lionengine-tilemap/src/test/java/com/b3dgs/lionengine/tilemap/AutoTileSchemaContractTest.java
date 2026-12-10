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
package com.b3dgs.lionengine.tilemap;

import java.util.List;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.SchemaContract;

/**
 * Binds the {@link SchemaContract} to the auto-tiling rules format: a format read by a loader is not a registry, so
 * the binding names the file ({@code autotile}) and creates it as the loader does, for a tileset big enough for every
 * tile the suite writes (REQ-EDIT-002, REQ-MAP-006, ADR-0331, ADR-0339).
 *
 * <p>
 * The suite writes the newest version, {@code 2}, so that the terrains and the variants are read (its value for a
 * version is the minimum, {@code 1}, which refuses them), and two tiles in its terrain, for variants that differ from their
 * tile and are of its terrain.
 * </p>
 */
final class AutoTileSchemaContractTest extends SchemaContract
{
    /** Id of the file. */
    private static final String AUTOTILE = "autotile";
    /** Number of tiles of the tileset the file is read for. */
    private static final int TILE_COUNT = 16;

    @Override
    protected List<String> getIds()
    {
        return List.of(AUTOTILE);
    }

    @Override
    protected Schema getSchema(String id)
    {
        return AutoTileSchema.SCHEMA;
    }

    @Override
    protected String getValues(String id)
    {
        return "{\"version\": 2, \"terrains\": [{\"name\": \"text\", \"tiles\": [{\"first\": 0, \"last\": 1}]}],"
               + " \"variants\": [{\"tile\": 0, \"variants\": [1]}]}";
    }

    @Override
    protected void create(String id, Configuration parameters)
    {
        AutoTileRulesLoader.read(parameters, TILE_COUNT);
    }
}
