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
package com.b3dgs.lionengine.examples.level;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.level.LevelReader;
import com.b3dgs.lionengine.resources.ClassPathProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;
import com.b3dgs.lionengine.tilemap.TileCollision;
import com.b3dgs.lionengine.tilemap.TileOrientation;

/**
 * Runs {@link LevelFileExample} on the level file of the examples (REQ-DOC-001, REQ-EDIT-008).
 */
final class LevelFileExampleTest
{
    /**
     * Creates the test.
     */
    LevelFileExampleTest()
    {
        super();
    }

    /**
     * Returns the resources of the examples.
     *
     * @return The resources of the class path under the root of the examples.
     */
    private static Resources resources()
    {
        return new Resources(new ClassPathProvider(LevelFileExampleTest.class.getClassLoader(), LevelFileExample.ROOT));
    }

    /**
     * The level is read whole with its tileset, its model written back to the bytes of the file, a wrong cell refused
     * at its row.
     */
    @Test
    void testRun()
    {
        final Resources resources = resources();
        final LevelFileExample.Result result = LevelFileExample.run(resources,
                                                                    new ImageCache(resources, new RecordingBackend()));

        assertEquals(8, result.width());
        assertEquals(3, result.height());
        assertEquals(2, result.layers());
        assertEquals(5, result.tile());
        assertEquals(TileOrientation.FLIP_HORIZONTAL, result.orientation());
        assertEquals(3, result.objects());
        assertEquals(4, result.shapes());
        assertEquals(300, result.timeLimit());
        assertEquals(new ResourceKey("audio/sounds/music.ogg"), result.music());
        assertTrue(result.sameBytes());
        assertNotNull(result.error());
        assertEquals(LevelFileExample.LEVEL_PATH, result.error().getSource());
        assertEquals(12, result.error().getLine(), result.error().getMessage());
        assertEquals("$.layers[0].rows[1]", result.error().getPath());
    }

    /**
     * The tile map of the ground is created over the tileset of the examples, loaded once, named after its layer,
     * placed with the tile size of the level, given the collision of the tileset file, and drawn one command per tile;
     * every image is released after.
     */
    @Test
    void testDrawn()
    {
        final Resources resources = resources();
        final ImageCache cache = new ImageCache(resources, new RecordingBackend());

        final LevelFileExample.Drawn drawn = LevelFileExample.run(resources, cache).drawn();

        assertEquals(List.of(LevelFileExample.GROUND), drawn.names());
        assertEquals(1, drawn.sheets());
        assertEquals(8, drawn.commands());
        assertEquals(1.0, drawn.tileSize());
        assertEquals(TileCollision.SOLID, drawn.collision());
        assertEquals(TileOrientation.FLIP_HORIZONTAL, drawn.orientation());
        assertEquals(0, cache.size());
    }

    /**
     * The tileset and the references of the level name files of the examples.
     */
    @Test
    void testReferences()
    {
        final Resources resources = resources();

        assertTrue(resources.exists(new ResourceKey("tilemap/tileset/meadow.json")));
        assertTrue(resources.exists(new ResourceKey("editor/objects/crate.json")));
        assertTrue(resources.exists(new ResourceKey("editor/particles/dust.json")));
        assertTrue(resources.exists(new ResourceKey("graphics/background/valley.json")));
        assertTrue(resources.exists(new ResourceKey("audio/sounds/music.ogg")));
    }

    /**
     * The check of the game refuses a coin of no points and an unknown object kind where the level file writes them.
     */
    @Test
    void testCheck()
    {
        final Resources resources = resources();
        final String text = new String(resources.readBytes(LevelFileExample.LEVEL, JsonReader.DEFAULT_MAX_DOCUMENT_SIZE),
                                       StandardCharsets.UTF_8);
        final JsonValue noPoints = new JsonReader().read(text.replace("\"points\": 10", "\"points\": 0"),
                                                         LevelFileExample.LEVEL_PATH);
        final String coin = "\"examples:coin\",\n          \"name\"";
        final String bat = text.replace(coin, coin.replace("coin", "bat"));
        final JsonValue unknown = new JsonReader().read(bat, LevelFileExample.LEVEL_PATH);

        final DefinitionException points = assertThrows(DefinitionException.class,
                                                        () -> LevelReader.read(noPoints,
                                                                               LevelFileExample.PROPERTIES,
                                                                               LevelFileExample.CHECK));
        assertEquals("$.layers[1].objects[1].values.points", points.getPath(), points.getMessage());
        assertEquals(LevelFileExample.LEVEL_PATH, points.getSource());
        final DefinitionException kind = assertThrows(DefinitionException.class,
                                                      () -> LevelReader.read(unknown,
                                                                             LevelFileExample.PROPERTIES,
                                                                             LevelFileExample.CHECK));
        assertEquals("$.layers[1].objects[2].id", kind.getPath(), kind.getMessage());
    }
}
