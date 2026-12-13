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
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Binds the completeness suite of the schemas to the tileset file ({@link TilesetSchema}, REQ-MAP-020, REQ-EDIT-002,
 * ADR-0331 decision 6, ADR-0388): the reader reads every declared parameter, and only those. The heights of a slope
 * are read on a slope tile only, so the binding gives a slope tile with an animation; the rules file of the written
 * key exists.
 */
final class TilesetSchemaContractTest extends SchemaContract
{
    /** Id of the file. */
    private static final String TILESET = "tileset";

    /** The loader, over resources holding the rules file of the written key. */
    private final TilesetLoader loader;

    /**
     * Creates the test.
     */
    TilesetSchemaContractTest()
    {
        super();

        final FakeResourceProvider provider = new FakeResourceProvider(false);
        provider.put(new ResourceKey(RESOURCE_KEY),
                     TiledJson.utf8("{\"format\": \"lionengine.autotile\", \"version\": 1, \"rules\": []}"));
        loader = new TilesetLoader(new Resources(provider));
    }

    @Override
    protected List<String> getIds()
    {
        return List.of(TILESET);
    }

    @Override
    protected Schema getSchema(String id)
    {
        return TilesetSchema.SCHEMA;
    }

    @Override
    protected String getValues(String id)
    {
        return "{\"tiles\": [{\"tile\": 0, \"collision\": \"slope\", \"slopeLeft\": 0.0, \"slopeRight\": 1.0,"
               + " \"animation\": {\"frames\": [0], \"frameDuration\": 1.0, \"frameDurations\": [1.0],"
               + " \"loop\": \"once\"}}]}";
    }

    @Override
    protected void create(String id, Configuration parameters)
    {
        loader.readDefinition(parameters);
    }
}
