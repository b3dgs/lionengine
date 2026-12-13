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
package com.b3dgs.lionengine.examples.editor.importer;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelObject;
import com.b3dgs.lionengine.level.ObjectLayer;
import com.b3dgs.lionengine.level.TileLayer;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.tilemap.TileMap;

/**
 * Test of {@link LevelImportExample} and {@link HillsGame}: the map of the hills imported into a copy of the resource
 * root of the examples, its start a runner at its place in meters, its tiles in a tileset file of the folder; a second
 * import writes nothing.
 */
final class LevelImportExampleTest
{
    /** The folder of the hills in the resources of the examples, from the folder of this module. */
    private static final Path HILLS = Path.of("src", "main", "resources", HillsGame.ROOT, "composition", "hills");

    /**
     * Test the import, then a second one.
     *
     * @param folder The folder holding the copy of the resource root.
     * @throws IOException If a file cannot be copied, read or written.
     */
    @Test
    void testImport(@TempDir Path folder) throws IOException
    {
        final Path root = folder.resolve(HillsGame.ROOT);
        final Path hills = root.resolve("composition/hills");
        Files.createDirectories(hills);
        for (final String file : List.of("hills.tmj", "hills.tsj", "tiles.png"))
        {
            Files.copy(HILLS.resolve(file), hills.resolve(file));
        }

        final LevelImportExample.Result result = LevelImportExample.run(root.toFile());

        final Path out = root.resolve(LevelImportExample.FOLDER);
        assertEquals(List.of(out.resolve("hills-tiles.json").toFile(), out.resolve("hills.json").toFile()),
                     result.report().written());
        assertEquals(List.of(), result.report().review());
        final Level level = result.level();
        assertEquals(48, level.width());
        assertEquals(12, level.height());
        assertEquals(TileMap.DEFAULT_TILE_SIZE, level.tileSize());
        final TileLayer ground = (TileLayer) level.layers().get(0);
        assertEquals("ground", ground.name());
        assertEquals(new ResourceKey(LevelImportExample.FOLDER + "/hills-tiles.json"), ground.tileset());
        assertEquals(List.of(new LevelObject(null,
                                             HillsGame.RUNNER,
                                             "start",
                                             3.0,
                                             2.0,
                                             new JsonReader().read("{}", "values").asObject())),
                     ((ObjectLayer) level.layers().get(1)).objects());
        final byte[] bytes = Files.readAllBytes(out.resolve("hills.json"));

        final LevelImportExample.Result again = LevelImportExample.run(root.toFile());

        assertEquals(List.<File> of(), again.report().written());
        assertFalse(again.report().hasReview());
        assertEquals(level, again.level());
        assertArrayEquals(bytes, Files.readAllBytes(out.resolve("hills.json")));
    }
}
