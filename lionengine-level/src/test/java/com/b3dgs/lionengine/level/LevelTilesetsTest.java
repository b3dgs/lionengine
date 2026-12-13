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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.tilemap.TilesetLoader;

/**
 * Tests of a level read with the tileset files of its tile layers (ADR-0381, decision 11 of the level format,
 * REQ-EDIT-008, REQ-DEF-002): each tileset read once without its image, a tile outside its tileset and a diagonal flip
 * of tiles that are not square refused at their row, tilesets of different cell sizes refused at the tileset of the
 * layer, the errors of a tileset file located in that file.
 */
final class LevelTilesetsTest
{
    /** The key of the tileset of the levels of the tests. */
    static final ResourceKey TILESET = new ResourceKey("levels/tiles.json");
    /** The key of a second tileset. */
    static final ResourceKey OTHER = new ResourceKey("levels/other.json");
    /** The image of {@link #TILESET}. */
    static final ResourceKey IMAGE = new ResourceKey("levels/tiles.png");
    /** The image of {@link #OTHER}. */
    static final ResourceKey OTHER_IMAGE = new ResourceKey("levels/other.png");
    /** A level of two tile layers, the first over {@link #TILESET}, the second over {@link #OTHER}. */
    static final String TWO_TILESETS = """
        {
          "format": "lionengine.level",
          "version": 1,
          "width": 2,
          "height": 1,
          "layers": [
            {
              "name": "ground",
              "tileset": "levels/tiles.json",
              "rows": [
                "0 1"
              ]
            },
            {
              "name": "details",
              "tileset": "levels/other.json",
              "rows": [
                ". 0h"
              ]
            }
          ]
        }
        """;

    /**
     * Returns the bytes of a tileset file of one row of tiles.
     *
     * @param image The key of its image.
     * @param cellWidth The width of a tile, in pixels.
     * @param cellHeight The height of a tile, in pixels.
     * @param tiles The number of tiles.
     * @return The bytes of the file.
     */
    static byte[] tileset(ResourceKey image, int cellWidth, int cellHeight, int tiles)
    {
        return ("{\"format\": \"lionengine.tileset\", \"version\": 1, \"image\": \"" + image.path()
                + "\", \"cellWidth\": " + cellWidth + ", \"cellHeight\": " + cellHeight + ", \"columns\": " + tiles
                + ", \"rows\": 1, \"tiles\": [{\"tile\": 0, \"collision\": \"solid\"}]}")
                                                                                     .getBytes(StandardCharsets.UTF_8);
    }

    /**
     * Returns the bytes of a tileset file over {@link #IMAGE}, its tile {@code 0} solid.
     *
     * @param cellWidth The width of a tile, in pixels.
     * @param cellHeight The height of a tile, in pixels.
     * @param tiles The number of tiles.
     * @return The bytes of the file.
     */
    static byte[] tileset(int cellWidth, int cellHeight, int tiles)
    {
        return tileset(IMAGE, cellWidth, cellHeight, tiles);
    }

    /** The provider of the files. */
    private FakeResourceProvider provider;
    /** The loader of the tilesets. */
    private TilesetLoader loader;

    /**
     * Creates the test.
     */
    LevelTilesetsTest()
    {
        super();
    }

    /**
     * Prepares the provider and the loader.
     */
    @BeforeEach
    void prepare()
    {
        provider = new FakeResourceProvider(false);
        loader = new TilesetLoader(new Resources(provider));
    }

    /**
     * Reads the full level of the reader tests with its tilesets.
     *
     * @return The level.
     */
    private Level readFull()
    {
        return LevelReader.read(LevelReaderTest.json(LevelReaderTest.FULL),
                                LevelReaderPropertiesTest.TIME,
                                null,
                                loader);
    }

    /**
     * A level whose tiles are all in its tileset is the level read without tilesets; the tileset is read once.
     */
    @Test
    void testValid()
    {
        provider.put(TILESET, tileset(16, 16, 8));

        final Level level = readFull();

        assertEquals(LevelReader.read(LevelReaderTest.json(LevelReaderTest.FULL), LevelReaderPropertiesTest.TIME, null),
                     level);
        assertEquals(1, provider.getOpened());
        assertEquals(0, provider.getUnclosed());
    }

    /**
     * Two layers of one tileset read it once.
     */
    @Test
    void testSharedReadOnce()
    {
        provider.put(TILESET, tileset(16, 16, 2));
        final JsonValue root = LevelReaderTest.json(TWO_TILESETS.replace(OTHER.path(), TILESET.path()));

        final Level level = LevelReader.read(root, null, null, loader);

        assertEquals(2, level.layers().size());
        assertEquals(1, provider.getOpened());
    }

    /**
     * A tile outside its tileset is refused at its row, with the file, the line, the path, the column and the tileset;
     * read without tilesets, the level is accepted.
     */
    @Test
    void testTileOutside()
    {
        provider.put(TILESET, tileset(16, 16, 6));

        final DefinitionException error = assertThrows(DefinitionException.class, this::readFull);

        assertEquals(LevelReaderTest.SOURCE, error.getSource());
        assertEquals(14, error.getLine());
        assertEquals("$.layers[0].rows[2]", error.getPath());
        assertEquals("layers.rows", error.getParameter());
        assertTrue(error.getMessage().startsWith("Tile 7 at tx 2 outside the tileset levels/tiles.json of 6 tiles"),
                   error.getMessage());
        final JsonValue root = LevelReaderTest.json(LevelReaderTest.FULL);
        assertEquals(2, LevelReader.read(root, LevelReaderPropertiesTest.TIME, null).layers().size());
    }

    /**
     * A tile flipped on its diagonal is refused at its row when the tiles are not square.
     */
    @Test
    void testDiagonalNotSquare()
    {
        provider.put(TILESET, tileset(16, 8, 8));

        final DefinitionException error = assertThrows(DefinitionException.class, this::readFull);

        assertEquals("$.layers[0].rows[2]", error.getPath());
        assertTrue(error.getMessage()
                        .startsWith(LevelTilesets.ERROR_DIAGONAL
                                    + "2: tileset levels/tiles.json of cells of 16 x 8 pixels"),
                   error.getMessage());
    }

    /**
     * A tileset of another cell size than the tileset of a layer before it is refused at the tileset of its layer.
     */
    @Test
    void testCellSizes()
    {
        provider.put(TILESET, tileset(16, 16, 2));
        provider.put(OTHER, tileset(OTHER_IMAGE, 32, 16, 2));
        final JsonValue root = LevelReaderTest.json(TWO_TILESETS);

        final DefinitionException error = assertThrows(DefinitionException.class,
                                                       () -> LevelReader.read(root, null, null, loader));

        assertEquals(LevelReaderTest.SOURCE, error.getSource());
        assertEquals(16, error.getLine());
        assertEquals("$.layers[1].tileset", error.getPath());
        assertTrue(error.getMessage()
                        .startsWith(LevelTilesets.ERROR_CELL_SIZE
                                    + "32 x 16 pixels: tileset levels/other.json, another size than the cells of"
                                    + " 16 x 16 pixels of the tileset levels/tiles.json of the level"),
                   error.getMessage());
    }

    /**
     * A missing tileset file is a resource error of its key; a tileset file that is not valid is refused in that file.
     */
    @Test
    void testTilesetErrors()
    {
        final ResourceException missing = assertThrows(ResourceException.class, this::readFull);
        assertEquals(TILESET, missing.getKey());

        provider.put(TILESET, "{\"format\": \"lionengine.sheet\", \"version\": 1}".getBytes(StandardCharsets.UTF_8));
        final DefinitionException invalid = assertThrows(DefinitionException.class, this::readFull);
        assertEquals(TILESET.path(), invalid.getSource());
    }

    /**
     * A level loaded from its resources reads its tilesets.
     */
    @Test
    void testLoad()
    {
        final ResourceKey key = new ResourceKey(LevelReaderTest.SOURCE);
        provider.put(key, LevelReaderTest.FULL.getBytes(StandardCharsets.UTF_8));
        provider.put(TILESET, tileset(16, 16, 6));
        final Resources resources = new Resources(provider);

        final DefinitionException error = assertThrows(DefinitionException.class,
                                                       () -> LevelReader.load(resources,
                                                                              key,
                                                                              LevelReaderPropertiesTest.TIME,
                                                                              null));

        assertEquals("$.layers[0].rows[2]", error.getPath());
        assertEquals(0, provider.getUnclosed());
    }
}
