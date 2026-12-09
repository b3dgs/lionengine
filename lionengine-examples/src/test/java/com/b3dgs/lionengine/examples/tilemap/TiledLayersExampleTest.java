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
package com.b3dgs.lionengine.examples.tilemap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.graphics.PngWriter;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.memory.MemoryProvider;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests of {@link TiledLayersExample}: the three tile layers of a Tiled map of two tilesets, their sheets, their
 * commands and the collision of the things alone (REQ-MAP-004, REQ-MAP-011, REQ-DOC-001, ADR-0291).
 */
final class TiledLayersExampleTest
{
    /** A map of 4 by 3 tiles of 16 pixels on three tile layers and two tilesets: grass, a tree, its top. */
    private static final String MAP = """
        {"type": "map", "version": "1.10", "orientation": "orthogonal", "renderorder": "right-down",
         "infinite": false, "width": 4, "height": 3, "tilewidth": 16, "tileheight": 16,
         "layers": [
          {"id": 1, "name": "ground", "type": "tilelayer", "width": 4, "height": 3,
           "data": [1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1]},
          {"id": 2, "name": "things", "type": "tilelayer", "width": 4, "height": 3,
           "data": [0, 0, 0, 0, 0, 0, 0, 0, 0, 2, 0, 0]},
          {"id": 3, "name": "tops", "type": "tilelayer", "width": 4, "height": 3,
           "data": [0, 0, 0, 0, 0, 3, 0, 0, 0, 0, 0, 0]}],
         "tilesets": [{"firstgid": 1, "source": "grove.tsj"}, {"firstgid": 2, "source": "trees.tsj"}]}""";
    /** Its ground tileset: grass. */
    private static final String GROVE = """
        {"name": "grove", "image": "grove.png", "imagewidth": 16, "imageheight": 16, "tilewidth": 16,
         "tileheight": 16, "columns": 1, "tilecount": 1}""";
    /** Its trees tileset, from the global id 2: a trunk (solid) and a tree top. */
    private static final String TREES = """
        {"name": "trees", "image": "trees.png", "imagewidth": 32, "imageheight": 16, "tilewidth": 16,
         "tileheight": 16, "columns": 2, "tilecount": 2,
         "tiles": [{"id": 0, "properties": [{"name": "collision", "value": "solid"}]}]}""";

    /**
     * Creates the test.
     */
    TiledLayersExampleTest()
    {
        super();
    }

    /**
     * Writes a resource.
     *
     * @param memory The provider.
     * @param key The key.
     * @param bytes The content.
     * @throws IOException If it cannot be written.
     */
    private static void write(MemoryProvider memory, ResourceKey key, byte[] bytes) throws IOException
    {
        try (OutputStream output = memory.openWrite(key))
        {
            output.write(bytes);
        }
    }

    /**
     * Three layers over two sheets, twelve grass tiles, a trunk and a top drawn, the trunk solid and the cell under the
     * top free.
     *
     * @throws IOException If a resource cannot be written.
     */
    @Test
    void testRun() throws IOException
    {
        final MemoryProvider memory = new MemoryProvider();
        write(memory, TiledLayersExample.MAP, MAP.getBytes(StandardCharsets.UTF_8));
        write(memory, new ResourceKey("levels/grove.tsj"), GROVE.getBytes(StandardCharsets.UTF_8));
        write(memory, new ResourceKey("levels/trees.tsj"), TREES.getBytes(StandardCharsets.UTF_8));
        write(memory, new ResourceKey("levels/grove.png"), PngWriter.rgba(16, 16, new int[16 * 16]).write());
        write(memory, new ResourceKey("levels/trees.png"), PngWriter.rgba(32, 16, new int[32 * 16]).write());

        final TiledLayersExample.Result result = TiledLayersExample.run(new Resources(memory),
                                                                        new RecordingBackend());

        assertEquals(3, result.layers());
        assertEquals(2, result.sheets());
        assertEquals(14, result.commands());
        assertTrue(result.trunkSolid());
        assertFalse(result.topSolid());
    }
}
