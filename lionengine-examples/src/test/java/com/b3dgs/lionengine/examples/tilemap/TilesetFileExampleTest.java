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

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.resources.ClassPathProvider;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;
import com.b3dgs.lionengine.tilemap.TileCollision;

/**
 * Tests of {@link TilesetFileExample}: the tileset file of the examples read, its sheet shared by two maps, its
 * properties on the tileset of each, and the tileset of a map written as the same text (REQ-MAP-020, ADR-0378).
 */
final class TilesetFileExampleTest
{
    /**
     * Creates the test.
     */
    TilesetFileExampleTest()
    {
        super();
    }

    /**
     * 32 tiles; one sheet after two loads; the plank one-way, the hill rising from 0 to 1, the flower of two frames;
     * the tileset of the ground written as the text of the file, line ends aside; every image released.
     */
    @Test
    void testRun()
    {
        final Resources resources = new Resources(new ClassPathProvider(TilesetFileExample.class.getClassLoader(),
                                                                        TilesetFileExample.ROOT));
        final ImageCache cache = new ImageCache(resources, new RecordingBackend());

        final TilesetFileExample.Result result = TilesetFileExample.run(resources, cache);

        assertEquals(32, result.tiles());
        assertEquals(1, result.sheets());
        assertEquals(TileCollision.ONE_WAY, result.plank());
        assertEquals(0.0, result.hillLeft());
        assertEquals(1.0, result.hillRight());
        assertEquals(2, result.flowerFrames());
        final String file = new String(resources.readBytes(TilesetFileExample.TILESET, Integer.MAX_VALUE),
                                       StandardCharsets.UTF_8);
        assertEquals(file.replace("\r\n", "\n"), result.written());
        assertEquals(0, cache.size());
    }
}
