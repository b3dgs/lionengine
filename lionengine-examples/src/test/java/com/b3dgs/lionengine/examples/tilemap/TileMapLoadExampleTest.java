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

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.graphics.PngWriter;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.memory.MemoryProvider;
import com.b3dgs.lionengine.testsupport.RecordingBackend;
import com.b3dgs.lionengine.tilemap.TileMap;

/**
 * Runs {@link TileMapLoadExample} on Tiled files and an image written in memory (REQ-DOC-001, REQ-MAP-004).
 */
final class TileMapLoadExampleTest
{
    /** The level map, as in the example. */
    private static final String LEVEL = """
        {
          "type": "map", "orientation": "orthogonal", "infinite": false,
          "width": 10, "height": 4, "tilewidth": 16, "tileheight": 16,
          "layers": [{"type": "tilelayer", "name": "ground", "width": 10, "height": 4,
                      "data": [0, 0, 0, 0, 0, 0, 0, 0, 0, 0,
                               0, 0, 0, 2, 2, 2, 2, 0, 0, 0,
                               0, 0, 0, 0, 0, 0, 0, 0, 0, 0,
                               1, 1, 1, 1, 0, 1, 1, 1, 1, 1]}],
          "tilesets": [{"firstgid": 1, "source": "../tilesets/ground.tsj"}]
        }
        """;
    /** The tileset, as in the example. */
    private static final String TILESET = """
        {"type": "tileset", "image": "../images/ground.png", "imagewidth": 32, "imageheight": 16,
         "tilewidth": 16, "tileheight": 16, "columns": 2, "tilecount": 2}
        """;
    /** A map whose first tile has the hexagonal rotation flag (bit 28), outside the subset. */
    private static final String HEXAGONAL = LEVEL.replace("1, 1, 1, 1, 0", "268435457, 1, 1, 1, 0");

    /**
     * Creates the test.
     */
    TileMapLoadExampleTest()
    {
        super();
    }

    /**
     * Writes bytes into memory.
     *
     * @param memory The memory provider.
     * @param key The key.
     * @param bytes The bytes.
     * @throws IOException If the bytes cannot be written.
     */
    private static void write(MemoryProvider memory, ResourceKey key, byte[] bytes) throws IOException
    {
        try (OutputStream output = memory.openWrite(key))
        {
            output.write(bytes);
        }
    }

    /**
     * The level is read with its rows flipped, its tileset from the {@code .tsj} file, and renders its 13 tiles; the
     * hexagonal map is reported with its file, line, column and path.
     *
     * @throws IOException If a resource cannot be written.
     */
    @Test
    void testRun() throws IOException
    {
        final MemoryProvider memory = new MemoryProvider();
        write(memory, TileMapLoadExample.TILESET_IMAGE, PngWriter.rgba(32, 16, new int[32 * 16]).write());
        write(memory, TileMapLoadExample.TILESET, TILESET.getBytes(StandardCharsets.UTF_8));
        write(memory, TileMapLoadExample.LEVEL, LEVEL.getBytes(StandardCharsets.UTF_8));
        write(memory, TileMapLoadExample.HEXAGONAL, HEXAGONAL.getBytes(StandardCharsets.UTF_8));

        final TileMapLoadExample.Result result = TileMapLoadExample.run(new Resources(memory), new RecordingBackend());

        assertEquals(10, result.width());
        assertEquals(4, result.height());
        assertEquals(TileMapLoadExample.TILESET, result.tileset());
        assertEquals(0, result.ground());
        assertEquals(TileMap.EMPTY, result.hole());
        assertEquals(1, result.platform());
        assertEquals(9 + 4, result.commands());
        assertEquals("Hexagonal rotation flag is not supported: gid 268435457 at cell 30 (maps/hexagonal.tmj:8:24, "
                     + "$.layers[0].data[30], data)",
                     result.error().getMessage());
    }
}
