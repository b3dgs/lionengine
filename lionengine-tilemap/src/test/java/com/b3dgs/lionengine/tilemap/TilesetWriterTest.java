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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.physics.TileSides;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests of {@link TilesetWriter}: a definition written then read again is equal, in the one layout of the JSON writer,
 * with only the members that differ from their default, the same bytes at each write (REQ-MAP-020, REQ-EDIT-008,
 * ADR-0388).
 */
final class TilesetWriterTest
{
    /** Key of the written file. */
    private static final ResourceKey COPY = new ResourceKey("tiles/copy.json");

    /** The provider of the resources. */
    private FakeResourceProvider provider;
    /** The loader. */
    private TilesetLoader loader;
    /** The writer. */
    private TilesetWriter writer;
    /** The group of the caller. */
    private SheetGroup group;

    /**
     * Creates the test.
     */
    TilesetWriterTest()
    {
        super();
    }

    /**
     * Prepares the tileset file, its image, its rules file, the loader and the writer.
     */
    @BeforeEach
    void prepare()
    {
        provider = new FakeResourceProvider(false);
        provider.put(TilesetLoaderTest.IMAGE, TilesetLoaderTest.png(64, 32));
        provider.put(TilesetLoaderTest.RULES, TiledJson.utf8(TilesetLoaderTest.RULES_FILE));
        provider.put(TilesetLoaderTest.KEY, TiledJson.utf8(TilesetLoaderTest.FULL));
        final Resources resources = new Resources(provider);
        loader = new TilesetLoader(resources);
        writer = new TilesetWriter();
        group = new SheetGroup(new ImageCache(resources, new RecordingBackend()));
    }

    /**
     * Releases the group.
     */
    @AfterEach
    void release()
    {
        group.release();
    }

    /**
     * Reads written bytes again.
     *
     * @param bytes The bytes of a file.
     * @return The definition read.
     */
    private TilesetDefinition readBack(byte[] bytes)
    {
        provider.put(COPY, bytes);
        return loader.read(COPY);
    }

    /**
     * A full file written then read again gives an equal definition, and the same bytes at each write.
     */
    @Test
    void testRoundTrip()
    {
        final TilesetDefinition definition = loader.read(TilesetLoaderTest.KEY);

        final byte[] bytes = writer.write(definition);
        final TilesetDefinition read = readBack(bytes);

        assertEquals(definition, read);
        assertArrayEquals(bytes, writer.write(read));
        final String text = new String(bytes, StandardCharsets.UTF_8);
        assertFalse(text.contains("margin"), text);
        assertFalse(text.contains("spacing"), text);
        assertFalse(text.contains("comment"), text);
        assertFalse(text.contains("\"empty\""), text);
        assertEquals(1, text.split("frameDurations", -1).length - 1, text);
    }

    /**
     * The offset of the images is read, set on the tileset of a map, taken from it and written.
     */
    @Test
    void testImageOffset()
    {
        provider.put(COPY,
                     TiledJson.utf8(TilesetLoaderTest.MINIMAL.replace("\"version\": 1,",
                                                                      "\"version\": 1, \"imageOffsetX\": -3,"
                                                                                          + " \"imageOffsetY\": 5,")));
        final TilesetDefinition definition = loader.read(COPY);
        assertEquals(-3, definition.getImageOffsetX());
        assertEquals(5, definition.getImageOffsetY());
        assertNotEquals(loader.read(TilesetLoaderTest.KEY), definition);

        final TilesetDefinition read = readBack(writer.write(definition));

        assertEquals(definition, read);
        assertEquals(definition.hashCode(), read.hashCode());
        group.add(COPY, read.getImage(), read.getGrid());
        final TileMap map = new TileMap(group, COPY, 1, 1);
        read.apply(map.getTileset());
        assertEquals(-3, map.getTileset().getImageOffsetX());
        assertEquals(5, map.getTileset().getImageOffsetY());
        assertEquals(definition, TilesetDefinition.of(map.getTileset()));
        map.close();
    }

    /**
     * A file of the required members is written in the one layout of the JSON writer, its members in the order of
     * the schema.
     */
    @Test
    void testLayout()
    {
        provider.put(COPY, TiledJson.utf8(TilesetLoaderTest.MINIMAL));

        final String text = new String(writer.write(loader.read(COPY)), StandardCharsets.UTF_8);

        assertEquals("""
            {
              "format": "lionengine.tileset",
              "version": 1,
              "image": "tiles/meadow.png",
              "cellWidth": 16,
              "cellHeight": 16,
              "columns": 4,
              "rows": 2
            }
            """, text);
    }

    /**
     * The entries of the tiles are written in the order of the tiles, with their collision, the heights of a slope
     * and the animation, its durations only once when they are equal.
     */
    @Test
    void testTiles()
    {
        provider.put(COPY,
                     TiledJson.utf8(TilesetLoaderTest.MINIMAL.replace("}",
                                                                      ", \"margin\": 1, \"spacing\": 2, \"tiles\": ["
                                                                           + "{\"tile\": 5, \"collision\": \"slope\","
                                                                           + " \"slopeLeft\": 0.5, \"slopeRight\": 1},"
                                                                           + " {\"tile\": 1, \"animation\": {"
                                                                           + "\"frames\": [1, 2], \"frameDuration\": 1,"
                                                                           + " \"frameDurations\": [0.5, 0.5],"
                                                                           + " \"loop\": \"once\"}}]}")));

        final TilesetDefinition definition = loader.read(COPY);
        final byte[] bytes = writer.write(definition);
        final String text = new String(bytes, StandardCharsets.UTF_8);

        assertEquals(definition, readBack(bytes));
        assertTrue(text.contains("\"margin\": 1,\n  \"spacing\": 2,\n  \"tiles\": [\n    {\n      \"tile\": 1,"), text);
        assertTrue(text.contains("\"frameDuration\": 0.5,\n        \"loop\": \"once\""), text);
        assertTrue(text.contains("\"collision\": \"slope\",\n      \"slopeLeft\": 0.5,\n      \"slopeRight\": 1.0"),
                   text);
    }

    /**
     * The sides and the marks of a tile are written in their order (sides left, right, top, bottom; marks increasing),
     * a steep slope with its heights, and read again equal; a tile without sides or marks writes neither
     * (REQ-MAP-021 to REQ-MAP-023, ADR-0424).
     */
    @Test
    void testSidesAndMarks()
    {
        provider.put(COPY,
                     TiledJson.utf8(TilesetLoaderTest.MINIMAL.replace("}",
                                                                      ", \"tiles\": [{\"tile\": 1, \"sides\":"
                                                                           + " [\"bottom\", \"left\", \"top\"],"
                                                                           + " \"marks\": [31, 0, 4, 0]},"
                                                                           + " {\"tile\": 2, \"collision\":"
                                                                           + " \"slope\", \"slopeLeft\": -1,"
                                                                           + " \"slopeRight\": 2, \"sides\":"
                                                                           + " [\"right\"]}]}")));

        final TilesetDefinition definition = loader.read(COPY);
        final byte[] bytes = writer.write(definition);
        final String text = new String(bytes, StandardCharsets.UTF_8);

        assertEquals(definition, readBack(bytes));
        assertEquals(TileSides.LEFT | TileSides.TOP | TileSides.BOTTOM, definition.getSides(1));
        assertEquals(1 | 1 << 4 | 1 << 31, definition.getMarks(1));
        assertEquals(TileSides.RIGHT, definition.getSides(2));
        assertEquals(-1.0, definition.getSlopeLeft(2));
        assertEquals(2.0, definition.getSlopeRight(2));
        assertEquals(TileSides.NONE, definition.getSides(0));
        assertEquals(0, definition.getMarks(0));
        assertTrue(text.contains("\"sides\": [\n        \"left\",\n        \"top\",\n        \"bottom\"\n      ],"),
                   text);
        assertTrue(text.contains("\"marks\": [\n        0,\n        4,\n        31\n      ]"), text);
        assertTrue(text.contains("\"slopeLeft\": -1.0,\n      \"slopeRight\": 2.0,\n      \"sides\": [\n"), text);
        assertEquals(2, text.split("\"sides\"", -1).length - 1, text);
        assertEquals(1, text.split("\"marks\"", -1).length - 1, text);
    }

    /**
     * The sides and the marks of the tileset of a map are written and set again on another map.
     */
    @Test
    void testSidesAndMarksOfMap()
    {
        loader.load(group, TilesetLoaderTest.KEY);
        final TileMap map = new TileMap(group, TilesetLoaderTest.KEY, 2, 2);
        final Tileset tileset = map.getTileset();
        tileset.setSides(5, TileSides.ALL);
        tileset.setMarks(6, 1 << 3);

        final TilesetDefinition read = readBack(writer.write(TilesetDefinition.of(tileset)));
        final TileMap other = new TileMap(group, TilesetLoaderTest.KEY, 2, 2);
        read.apply(other.getTileset());

        assertEquals(TileSides.ALL, other.getTileset().getSides(5));
        assertEquals(1 << 3, other.getTileset().getMarks(6));
        assertEquals(TileSides.NONE, other.getTileset().getSides(6));
        map.close();
        other.close();
    }

    /**
     * The tileset of a map written and read again holds what the map has; rules set in code, without a file, are
     * not written.
     */
    @Test
    void testOfMap()
    {
        final TilesetDefinition definition = loader.load(group, TilesetLoaderTest.KEY);
        final TileMap map = new TileMap(group, TilesetLoaderTest.KEY, 2, 2);
        definition.apply(map.getTileset());
        map.getTileset().setCollision(7, TileCollision.SOLID);
        map.getTileset().setAutoTileRules(definition.getAutoTileRules());

        final TilesetDefinition of = TilesetDefinition.of(map.getTileset());
        final TilesetDefinition read = readBack(writer.write(of));

        assertEquals(of, read);
        assertEquals(TileCollision.SOLID, read.getCollision(7));
        assertNull(read.getAutoTileRulesKey());
        map.close();
    }

    /**
     * A {@code null} definition is refused.
     */
    @Test
    void testNull()
    {
        assertThrows(IllegalArgumentException.class, () -> writer.write(null));
    }
}
