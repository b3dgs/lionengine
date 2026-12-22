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
package com.b3dgs.lionengine.level;

import java.util.List;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.SchemaContract;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.tilemap.TilesetLoader;

/**
 * Binds the completeness suite of the schemas to the blocks file ({@link TileBlocksSchema}, REQ-MAP-025, REQ-EDIT-002,
 * ADR-0331 decision 6, ADR-0434): the reader reads every declared parameter, and only those. The written key holds a
 * tileset, and the block names its four sides and gives its marks.
 */
final class TileBlocksSchemaContractTest extends SchemaContract
{
    /** The loader of the tilesets, over resources holding the tileset of the written key. */
    private final TilesetLoader tilesets;

    /**
     * Creates the test.
     */
    TileBlocksSchemaContractTest()
    {
        super();

        final FakeResourceProvider provider = new FakeResourceProvider(false);
        provider.put(new ResourceKey(RESOURCE_KEY), LevelTilesetsTest.tileset(16, 16, 8));
        tilesets = new TilesetLoader(new Resources(provider));
    }

    @Override
    protected List<String> getIds()
    {
        return List.of("blocks");
    }

    @Override
    protected Schema getSchema(String id)
    {
        return TileBlocksSchema.SCHEMA;
    }

    @Override
    protected String getValues(String id)
    {
        return "{\"blocks\": [{\"name\": \"a\", \"rows\": [\"0 .\"], \"marks\": [\". 1\"], \"sides\": {\"left\": \"a\","
               + " \"right\": \"b\", \"top\": \"c\", \"bottom\": \"d\"}}]}";
    }

    @Override
    protected void create(String id, Configuration parameters)
    {
        TileBlocksReader.read(parameters, tilesets);
    }
}
