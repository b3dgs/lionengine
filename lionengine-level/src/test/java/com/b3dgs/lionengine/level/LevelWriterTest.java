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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.tilemap.TileOrientation;

/**
 * Tests of {@link LevelWriter}: a model written then read again gives an equal model, a file written by the writer read
 * then written gives the same bytes, and only the members that differ from their default are written (REQ-EDIT-008,
 * ADR-0332 decision 6, ADR-0380).
 */
final class LevelWriterTest
{
    /**
     * Builds a level with every kind of member.
     *
     * @return The level.
     */
    static Level model()
    {
        final int empty = TileMap.EMPTY;
        final TileLayer ground = new TileLayer("ground",
                                               new ResourceKey("levels/tiles.json"),
                                               3,
                                               2,
                                               new int[]
                                               {
                                                   0, empty, 2, 5, 6, empty
                                               },
                                               new int[]
                                               {
                                                   TileOrientation.NONE,
                                                   TileOrientation.NONE,
                                                   TileOrientation.ROTATE_90,
                                                   TileOrientation.FLIP_HORIZONTAL,
                                                   TileOrientation.ROTATE_180,
                                                   TileOrientation.NONE
                                               });
        final JsonObject values = LevelReaderTest.json("{\"game:health\": {\"points\": 5, \"rate\": 0.5,"
                                                       + " \"tags\": [\"a\", true, false, null, -0.0, {}, []]}}")
                                                 .asObject();
        final List<LevelObject> objects = List.of(new LevelObject(new ResourceKey("objects/crate.json"),
                                                                  null,
                                                                  "crate",
                                                                  0.5,
                                                                  1.0,
                                                                  values),
                                                  new LevelObject(null, "game:coin", null, 2.0, -1.5, null));
        final List<LevelShape> shapes = List.of(new LevelShape("start", LevelShape.Kind.POINT, List.of(0.5, 1.0)),
                                                new LevelShape("exit",
                                                               LevelShape.Kind.RECTANGLE,
                                                               List.of(2.0, 0.0, 1.0, 2.0)),
                                                new LevelShape("pond",
                                                               LevelShape.Kind.POLYGON,
                                                               List.of(0.0, 0.0, 1.0, 0.0, 0.5, 0.5)),
                                                new LevelShape("patrol",
                                                               LevelShape.Kind.POLYLINE,
                                                               List.of(0.0, 1.0, 3.0, 1.0)));
        final LevelReferences references = new LevelReferences(List.of(new LevelEmitter(new ResourceKey("p.json"),
                                                                                         1.0,
                                                                                         0.25)),
                                                                List.of(new ResourceKey("b1.json"),
                                                                        new ResourceKey("b2.json")),
                                                                new ResourceKey("music/theme.ogg"));
        return new Level(3,
                         2,
                         0.5,
                         List.of(ground,
                                 new ObjectLayer("things", objects, shapes),
                                 new ObjectLayer("empty", List.of(), List.of())),
                         LevelReaderTest.json("{\"timeLimit\": 300}").asObject(),
                         references);
    }

    /**
     * Reads a level written.
     *
     * @param bytes The level file.
     * @return The level.
     */
    private static Level read(byte[] bytes)
    {
        return LevelReader.read(LevelReaderTest.json(new String(bytes, StandardCharsets.UTF_8)),
                                LevelReaderPropertiesTest.TIME,
                                null);
    }

    /**
     * A model written then read again gives an equal model, written again to the same bytes.
     */
    @Test
    void testRoundTrip()
    {
        final Level level = model();

        final LevelWriter writer = new LevelWriter();
        final byte[] bytes = writer.write(level);
        final Level read = read(bytes);

        assertEquals(level, read);
        assertEquals(level.hashCode(), read.hashCode());
        assertArrayEquals(bytes, writer.write(read));
    }

    /**
     * A file written by the writer, read then written, gives the same bytes: the layout, the order of the members and
     * the rows of cells, one per line.
     */
    @Test
    void testSameBytes()
    {
        final Level level = read(LevelReaderTest.FULL.getBytes(StandardCharsets.UTF_8));

        assertEquals(LevelReaderTest.FULL, new String(new LevelWriter().write(level), StandardCharsets.UTF_8));
    }

    /**
     * Only the members that differ from their default are written; the objects of an object layer always are.
     */
    @Test
    void testDefaults()
    {
        final List<LevelLayer> layers = List.of(new ObjectLayer("things",
                                                                List.of(new LevelObject(null,
                                                                                        "game:coin",
                                                                                        null,
                                                                                        1.0,
                                                                                        2.0,
                                                                                        null)),
                                                                List.of()),
                                                new ObjectLayer("empty", List.of(), List.of()));
        final Level level = new Level(2, 1, TileMap.DEFAULT_TILE_SIZE, layers, null, null);

        assertEquals("""
            {
              "format": "lionengine.level",
              "version": 1,
              "width": 2,
              "height": 1,
              "layers": [
                {
                  "name": "things",
                  "objects": [
                    {
                      "id": "game:coin",
                      "x": 1.0,
                      "y": 2.0
                    }
                  ]
                },
                {
                  "name": "empty",
                  "objects": []
                }
              ]
            }
            """, new String(new LevelWriter().write(level), StandardCharsets.UTF_8));
        final String written = new String(new LevelWriter().write(level), StandardCharsets.UTF_8);
        assertEquals(level, LevelReader.read(LevelReaderTest.json(written), null, null));
    }

    /**
     * A level without layer is written with its header and its size only.
     */
    @Test
    void testEmpty()
    {
        final Level level = new Level(4, 5, TileMap.DEFAULT_TILE_SIZE, List.of(), null, LevelReferences.NONE);

        final LevelWriter writer = new LevelWriter();
        final String text = new String(writer.write(level), StandardCharsets.UTF_8);

        assertEquals("{\n  \"format\": \"lionengine.level\",\n  \"version\": 1,\n  \"width\": 4,\n  \"height\": 5\n}\n",
                     text);
        assertThrows(IllegalArgumentException.class, () -> writer.write(null));
    }

    /**
     * A writer kept writes each level whole: a file is not changed by the one before it, longer or shorter, and the
     * array returned is not the buffer of the writer.
     */
    @Test
    void testReused()
    {
        final LevelWriter writer = new LevelWriter();
        final Level empty = new Level(4, 5, TileMap.DEFAULT_TILE_SIZE, List.of(), null, LevelReferences.NONE);
        final byte[] expected = new LevelWriter().write(empty);

        final byte[] full = writer.write(model());
        final byte[] copy = full.clone();

        assertArrayEquals(expected, writer.write(empty));
        assertArrayEquals(copy, full);
        assertArrayEquals(copy, writer.write(model()));
    }
}
