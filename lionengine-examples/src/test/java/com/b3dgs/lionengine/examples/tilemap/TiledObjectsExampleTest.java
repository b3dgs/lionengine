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

/**
 * Tests of {@link TiledObjectsExample}: the start, the enemies and the goal of a Tiled level, in meters
 * (REQ-MAP-010, REQ-DOC-001).
 */
final class TiledObjectsExampleTest
{
    /** A level of 8 by 4 tiles of 16 pixels, a ground row and an object layer, as Tiled saves it. */
    private static final String LEVEL = """
        {"type": "map", "version": "1.10", "orientation": "orthogonal", "renderorder": "right-down",
         "infinite": false, "width": 8, "height": 4, "tilewidth": 16, "tileheight": 16,
         "layers": [
          {"id": 1, "name": "ground", "type": "tilelayer", "width": 8, "height": 4,
           "data": [0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1, 1, 1, 1, 1, 1, 1, 1]},
          {"id": 2, "name": "spawns", "type": "objectgroup", "objects": [
           {"id": 1, "name": "start", "type": "player", "x": 16, "y": 48, "point": true},
           {"id": 2, "type": "enemy", "gid": 2, "x": 48, "y": 48, "width": 16, "height": 16,
            "properties": [{"name": "kind", "type": "string", "value": "hedgehog"}]},
           {"id": 3, "type": "enemy", "gid": 2, "x": 80, "y": 48, "width": 16, "height": 16},
           {"id": 4, "type": "goal", "x": 96, "y": 16, "width": 32, "height": 32}]}],
         "tilesets": [{"firstgid": 1, "source": "forest.tsj"}]}""";
    /** Its tileset. */
    private static final String TILESET = """
        {"name": "forest", "image": "forest.png", "imagewidth": 32, "imageheight": 16, "tilewidth": 16,
         "tileheight": 16, "columns": 2, "tilecount": 2,
         "tiles": [{"id": 0, "properties": [{"name": "collision", "value": "solid"}]}]}""";

    /**
     * Creates the test.
     */
    TiledObjectsExampleTest()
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
     * The start at (0.5, 0.5) m, two enemies, the first a hedgehog, the goal centered at 3.5 m.
     *
     * @throws IOException If a resource cannot be written.
     */
    @Test
    void testRun() throws IOException
    {
        final MemoryProvider memory = new MemoryProvider();
        write(memory, TiledObjectsExample.LEVEL, LEVEL.getBytes(StandardCharsets.UTF_8));
        write(memory, new ResourceKey("levels/forest.tsj"), TILESET.getBytes(StandardCharsets.UTF_8));
        write(memory, new ResourceKey("levels/forest.png"), PngWriter.rgba(32, 16, new int[32 * 16]).write());

        final TiledObjectsExample.Result result = TiledObjectsExample.run(new Resources(memory),
                                                                          new RecordingBackend());

        assertEquals(0.5, result.startX());
        assertEquals(0.5, result.startY());
        assertEquals(2, result.enemies());
        assertEquals("hedgehog", result.firstKind());
        assertEquals(3.5, result.goalX());
    }
}
