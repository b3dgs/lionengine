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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.graphics.Animation;
import com.b3dgs.lionengine.graphics.AnimationLoop;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.PngWriter;
import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests of {@link TilesetLoader}: every member of the {@code lionengine.tileset} file and its default, every refusal at
 * its file, line and path, the rules file, and the sheet put in a group under the key of the file once, before which
 * every check is made (REQ-MAP-020, REQ-DEF-001, REQ-DEF-002, ADR-0028, ADR-0388).
 */
final class TilesetLoaderTest
{
    /** Key of the tileset file. */
    static final ResourceKey KEY = new ResourceKey("tiles/meadow.json");
    /** Key of the image: 64 by 32 pixels, 4 by 2 tiles of 16 pixels. */
    static final ResourceKey IMAGE = new ResourceKey("tiles/meadow.png");
    /** Key of the rules file. */
    static final ResourceKey RULES = new ResourceKey("tiles/meadow-rules.json");
    /** The rules file: one rule giving the tile 5. */
    static final String RULES_FILE = """
        {"format": "lionengine.autotile", "version": 1, "rules": [{"neighbors": 0, "care": 0, "tile": 5}]}""";
    /** A file of every member, on one line. */
    static final String FULL = "{\"format\": \"lionengine.tileset\", \"version\": 1, \"comment\": \"meadow\","
                               + " \"image\": \"tiles/meadow.png\", \"cellWidth\": 16, \"cellHeight\": 16,"
                               + " \"columns\": 4, \"rows\": 2, \"margin\": 0, \"spacing\": 0,"
                               + " \"autoTileRules\": \"tiles/meadow-rules.json\", \"tiles\": ["
                               + "{\"tile\": 0, \"collision\": \"solid\"},"
                               + " {\"tile\": 1, \"collision\": \"one-way\", \"comment\": \"plank\"},"
                               + " {\"tile\": 2, \"collision\": \"slope\", \"slopeLeft\": 0.0, \"slopeRight\": 0.5},"
                               + " {\"tile\": 3, \"collision\": \"empty\", \"animation\": {\"frames\": [3, 7],"
                               + " \"frameDuration\": 0.25, \"loop\": \"loop\"}},"
                               + " {\"tile\": 4, \"animation\": {\"frames\": [4, 5, 6], \"frameDuration\": 0.1,"
                               + " \"frameDurations\": [0.1, 0.2, 0.3], \"loop\": \"ping-pong\"}}]}";
    /** A file of the required members only. */
    static final String MINIMAL = "{\"format\": \"lionengine.tileset\", \"version\": 1,"
                                  + " \"image\": \"tiles/meadow.png\", \"cellWidth\": 16, \"cellHeight\": 16,"
                                  + " \"columns\": 4, \"rows\": 2}";

    /** The provider of the resources. */
    private FakeResourceProvider provider;
    /** The image cache. */
    private ImageCache cache;
    /** The group of the caller. */
    private SheetGroup group;
    /** The loader. */
    private TilesetLoader loader;

    /**
     * Creates the test.
     */
    TilesetLoaderTest()
    {
        super();
    }

    /**
     * Returns the bytes of a PNG image.
     *
     * @param width The width in pixels.
     * @param height The height in pixels.
     * @return The bytes.
     */
    static byte[] png(int width, int height)
    {
        return PngWriter.rgba(width, height, new int[width * height]).write();
    }

    /**
     * Prepares the image, the rules file, the group and the loader.
     */
    @BeforeEach
    void prepare()
    {
        provider = new FakeResourceProvider(false);
        provider.put(IMAGE, png(64, 32));
        provider.put(RULES, TiledJson.utf8(RULES_FILE));
        final Resources resources = new Resources(provider);
        cache = new ImageCache(resources, new RecordingBackend());
        group = new SheetGroup(cache);
        loader = new TilesetLoader(resources);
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
     * Reads a tileset text without its image.
     *
     * @param json The text.
     * @return The definition.
     */
    private TilesetDefinition read(String json)
    {
        provider.put(KEY, TiledJson.utf8(json));
        return loader.read(KEY);
    }

    /**
     * Checks that a tileset text is refused by the reader and the loader, located in the file, the group unchanged.
     *
     * @param json The text.
     * @param message The start of the message.
     * @return The error of the loader.
     */
    private DefinitionException assertRefused(String json, String message)
    {
        provider.put(KEY, TiledJson.utf8(json));

        final DefinitionException read = assertThrows(DefinitionException.class, () -> loader.read(KEY));
        final DefinitionException load = assertThrows(DefinitionException.class, () -> loader.load(group, KEY));

        assertTrue(read.getMessage().startsWith(message), read.getMessage());
        assertEquals(read.getMessage(), load.getMessage());
        assertFalse(group.has(KEY));
        assertEquals(0, group.size());
        assertEquals(0, provider.getUnclosed());
        return load;
    }

    /**
     * Every member of a full file is read: the image and its grid, the rules file and its rules, the collision of each
     * listed tile, the heights of a slope, the animations with one duration or one per frame; a tile not listed is
     * empty and still; a comment is allowed anywhere; the streams are closed.
     */
    @Test
    void testFull()
    {
        final TilesetDefinition definition = read(FULL);

        assertEquals(IMAGE, definition.getImage());
        assertEquals(new SheetGrid(16, 16, 4, 2, 0, 0), definition.getGrid());
        assertEquals(8, definition.getTileCount());
        assertEquals(RULES, definition.getAutoTileRulesKey());
        assertEquals(5, definition.getAutoTileRules().getTile(0));
        assertSame(TileCollision.SOLID, definition.getCollision(0));
        assertSame(TileCollision.ONE_WAY, definition.getCollision(1));
        assertSame(TileCollision.SLOPE, definition.getCollision(2));
        assertEquals(0.0, definition.getSlopeLeft(2));
        assertEquals(0.5, definition.getSlopeRight(2));
        assertEquals(0.0, definition.getSlopeRight(1));
        assertSame(TileCollision.EMPTY, definition.getCollision(3));
        assertEquals(new Animation(new int[]
        {
            3, 7
        }, 0.25, AnimationLoop.LOOP), definition.getAnimation(3));
        assertEquals(new Animation(new int[]
        {
            4, 5, 6
        }, new double[]
        {
            0.1, 0.2, 0.3
        }, AnimationLoop.PING_PONG), definition.getAnimation(4));
        assertSame(TileCollision.EMPTY, definition.getCollision(7));
        assertNull(definition.getAnimation(7));
        assertEquals(0, provider.getUnclosed());
    }

    /**
     * A file of the required members: no margin or spacing, no rules file, every tile empty and still.
     */
    @Test
    void testDefaults()
    {
        final TilesetDefinition definition = read(MINIMAL);

        assertEquals(new SheetGrid(16, 16, 4, 2, 0, 0), definition.getGrid());
        assertNull(definition.getAutoTileRulesKey());
        assertSame(AutoTileRules.NONE, definition.getAutoTileRules());
        for (int tile = 0; tile < definition.getTileCount(); tile++)
        {
            assertSame(TileCollision.EMPTY, definition.getCollision(tile));
            assertNull(definition.getAnimation(tile));
        }
    }

    /**
     * Each invalid value is refused with its message, at its file, line and path, before the sheet enters the group.
     *
     * @param from The text replaced in the full file.
     * @param to The text replacing it.
     * @param message The start of the message.
     */
    @ParameterizedTest
    @CsvSource(delimiter = '|', value =
    {
        "\"lionengine.tileset\"|\"lionengine.sheet\"|Unknown format",
        "\"version\": 1|\"version\": 2|Unsupported version 2",
        "\"image\": \"tiles/meadow.png\", |\"image\": \"../meadow.png\", |Invalid",
        "\"image\": \"tiles/meadow.png\", ||Missing value",
        "\"cellWidth\": 16|\"cellWidth\": 0|Below the minimum 1: 0",
        "\"columns\": 4, ||Missing value",
        "\"rows\": 2|\"rows\": 0|Below the minimum 1: 0",
        "\"rows\": 2|\"rows\": 2, \"pivotX\": 1.0|Unknown field",
        "\"margin\": 0|\"margin\": -1|Below the minimum 0: -1",
        "{\"tile\": 0, |{\"tile\": 8, |Tile outside the tileset: 8 (tiles: 8)",
        "{\"tile\": 0, |{\"tile\": -1, |Below the minimum 0: -1",
        "{\"tile\": 0, |{\"tile\": 1, |Tile given twice: 1",
        "\"collision\": \"solid\"|\"collision\": \"wall\"|Unknown value",
        "\"collision\": \"solid\"|\"collision\": \"solid\", \"slopeLeft\": 0.5|Slope height on a tile that is not",
        "\"collision\": \"solid\"|\"collision\": \"solid\", \"slopeRight\": 0.5|Slope height on a tile that is not",
        "\"slopeLeft\": 0.0, ||Slope tile without its height slopeLeft",
        "\"slopeRight\": 0.5|\"slopeRight\": 2.5|Above the maximum 2.0: 2.5",
        "\"slopeLeft\": 0.0|\"slopeLeft\": -1.5|Below the minimum -1.0: -1.5",
        "\"frames\": [3, 7]|\"frames\": [3, 8]|Tile outside the tileset: 8 (tiles: 8)",
        "\"frames\": [3, 7]|\"frames\": []|",
        "\"frameDuration\": 0.25|\"frameDuration\": 0.0|Below the minimum",
        "\"frameDurations\": [0.1, 0.2, 0.3]|\"frameDurations\": [0.1, 0.2]|",
        "\"loop\": \"loop\"|\"loop\": \"forever\"|Unknown value",
        "\"comment\": \"plank\"|\"plank\": true|Unknown field",
        "\"loop\": \"loop\"|\"loop\": \"loop\", \"speed\": 2|Unknown field",
        "\"version\": 1|\"version\": 1, \"version2\": 1|Unknown field",
        "\"collision\": \"solid\"}|\"collision\": \"solid\", \"sides\": [\"left\"]}|Sides of a solid or one-way",
        "\"plank\"}|\"plank\", \"sides\": [\"top\"]}|Sides of a solid or one-way tile are fixed: 1",
        "\"slopeRight\": 0.5}|\"slopeRight\": 0.5, \"sides\": [\"top\"]}|Top side on a slope tile: 2",
        "\"collision\": \"empty\",|\"sides\": [\"left\", \"left\"],|Side given twice: left",
        "\"collision\": \"empty\",|\"sides\": [\"front\"],|Unknown value",
        "\"collision\": \"empty\",|\"marks\": [32],|Above the maximum 31: 32",
        "\"collision\": \"empty\",|\"marks\": [-1],|Below the minimum 0: -1",
    })
    void testRefused(String from, String to, String message)
    {
        final String json = FULL.replace(from, to == null ? "" : to);
        assertNotEquals(FULL, json, from);

        final DefinitionException exception = assertRefused(json, message == null ? "" : message);

        assertEquals(KEY.path(), exception.getSource());
        assertTrue(exception.getLine() > 0, exception.getMessage());
        assertTrue(exception.getColumn() > 0, exception.getMessage());
    }

    /**
     * A refused value is named at its JSON path: a tile outside the tileset, a frame outside it, a slope height.
     *
     * @param from The text replaced in the full file.
     * @param to The text replacing it.
     * @param path The end of the path of the error.
     */
    @ParameterizedTest
    @CsvSource(delimiter = '|', value =
    {
        "{\"tile\": 2, |{\"tile\": 9, |tiles[2].tile",
        "\"frames\": [3, 7]|\"frames\": [3, 9]|tiles[3].animation.frames[1]",
        "\"slopeRight\": 0.5|\"slopeRight\": 3.0|tiles[2].slopeRight",
    })
    void testPath(String from, String to, String path)
    {
        final DefinitionException exception = assertRefused(FULL.replace(from, to), "");

        assertTrue(exception.getPath().endsWith(path), exception.getPath());
    }

    /**
     * A tileset file that asks for more than 2^20 tiles is refused at its rows, before the memory of its tiles.
     *
     * @param columns The columns.
     * @param rows The rows.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "17, 61681", "65536, 8192"
    })
    void testTooManyTiles(int columns, int rows)
    {
        final String json = MINIMAL.replace("\"columns\": 4", "\"columns\": " + columns)
                                   .replace("\"rows\": 2", "\"rows\": " + rows);

        final DefinitionException exception = assertRefused(json,
                                                            "More tiles than 1048576: " + columns + 'x' + rows);

        assertEquals("$.rows", exception.getPath());
    }

    /**
     * A rules file that is not valid for the tiles is refused at its own place, a missing one is the resource
     * exception of its key; nothing enters the group.
     */
    @Test
    void testRules()
    {
        provider.put(RULES, TiledJson.utf8(RULES_FILE.replace("\"tile\": 5", "\"tile\": 8")));

        final DefinitionException exception = assertRefused(FULL, "Tile outside the tileset: 8 (tiles: 8)");
        assertEquals(RULES.path(), exception.getSource());

        provider.put(KEY, TiledJson.utf8(FULL.replace("meadow-rules", "other")));
        final ResourceException missing = assertThrows(ResourceException.class, () -> loader.load(group, KEY));
        assertEquals(ResourceException.Reason.MISSING, missing.getReason());
        assertEquals(0, group.size());
    }

    /**
     * The sheet enters the group under the key of the file, with the grid of the file; a second load uses it.
     */
    @Test
    void testLoad()
    {
        provider.put(KEY, TiledJson.utf8(FULL));

        final TilesetDefinition definition = loader.load(group, KEY);
        final SpriteSheet sheet = group.get(KEY);

        assertEquals(1, group.size());
        assertEquals(IMAGE, sheet.getImage().getKey());
        assertEquals(16, sheet.getCellWidth());
        assertEquals(4, sheet.getColumns());
        assertEquals(2, sheet.getRows());
        assertEquals(8, sheet.getCellCount());
        assertEquals(definition, loader.load(group, KEY));
        assertSame(sheet, group.get(KEY));
        assertEquals(1, group.size());
        assertEquals(0, provider.getUnclosed());
    }

    /**
     * A sheet of the group under the key of the file that is not the one of the file is refused.
     */
    @Test
    void testOtherSheet()
    {
        provider.put(KEY, TiledJson.utf8(MINIMAL));
        group.add(KEY, IMAGE, new SheetGrid(32, 16, 2, 2, 0, 0));

        final DefinitionException exception = assertThrows(DefinitionException.class, () -> loader.load(group, KEY));

        assertTrue(exception.getMessage().startsWith("Tileset differs from the sheet of the group: tiles/meadow.json"),
                   exception.getMessage());
        assertEquals(1, group.size());
    }

    /**
     * The sheet of a definition read before is made without reading a file again; a sheet that differs is refused at
     * the place of the file the definition was read from, or by its key for the definition of a map (ADR-0462).
     */
    @Test
    void testLoadDefinition()
    {
        final TilesetDefinition definition = read(MINIMAL);
        final int opened = provider.getOpened();

        TilesetLoader.load(group, KEY, definition);

        assertEquals(opened + 1, provider.getOpened());
        assertEquals(IMAGE, group.get(KEY).getImage().getKey());
        TilesetLoader.load(group, KEY, definition);
        assertEquals(opened + 1, provider.getOpened());

        final ResourceKey other = new ResourceKey("tiles/other.json");
        group.add(other, IMAGE, new SheetGrid(32, 16, 2, 2, 0, 0));
        final DefinitionException located = assertThrows(DefinitionException.class,
                                                         () -> TilesetLoader.load(group, other, definition));
        assertEquals(KEY.path(), located.getSource());
        assertEquals("$.columns", located.getPath());

        final TileMap map = new TileMap(group, KEY, 1, 1);
        final TilesetDefinition own = TilesetDefinition.of(map.getTileset());
        assertEquals(definition, own);
        final DefinitionException named = assertThrows(DefinitionException.class,
                                                       () -> TilesetLoader.load(group, other, own));
        assertEquals(other.path(), named.getSource());
        assertEquals(DefinitionException.UNKNOWN, named.getLine());
        map.close();
        assertThrows(IllegalArgumentException.class, () -> TilesetLoader.load(null, KEY, definition));
        assertThrows(IllegalArgumentException.class, () -> TilesetLoader.load(group, null, definition));
        assertThrows(IllegalArgumentException.class, () -> TilesetLoader.load(group, KEY, null));
    }

    /**
     * A missing image is the resource exception of its key, and a grid that does not fit in the image an error at the
     * image; nothing enters the group.
     */
    @Test
    void testImage()
    {
        provider.put(KEY, TiledJson.utf8(MINIMAL.replace("\"rows\": 2", "\"rows\": 3")));

        final DefinitionException grid = assertThrows(DefinitionException.class, () -> loader.load(group, KEY));
        assertTrue(grid.getPath().endsWith("image"), grid.getPath());
        assertEquals(0, group.size());

        provider.put(KEY, TiledJson.utf8(MINIMAL.replace("meadow.png", "other.png")));
        final ResourceException missing = assertThrows(ResourceException.class, () -> loader.load(group, KEY));
        assertEquals(ResourceException.Reason.MISSING, missing.getReason());
        assertEquals(new ResourceKey("tiles/other.png"), missing.getKey());
        assertEquals(0, group.size());
    }

    /**
     * A missing file is the resource exception of its key; a file larger than the limit of the reader is refused with
     * the limit named.
     */
    @Test
    void testFile()
    {
        final ResourceException missing = assertThrows(ResourceException.class, () -> loader.read(KEY));
        assertEquals(ResourceException.Reason.MISSING, missing.getReason());

        provider.put(KEY, TiledJson.utf8(FULL));
        final TilesetLoader limited = new TilesetLoader(new Resources(provider),
                                                        new JsonReader(16,
                                                                       JsonReader.DEFAULT_MAX_DEPTH,
                                                                       JsonReader.DEFAULT_MAX_STRING_LENGTH));
        final DefinitionException large = assertThrows(DefinitionException.class, () -> limited.read(KEY));
        assertTrue(large.getMessage().startsWith("Document larger than the limit of 16 bytes"), large.getMessage());
    }

    /**
     * The arguments are checked, and a released group is refused before any file is read.
     */
    @Test
    void testArguments()
    {
        final Resources resources = new Resources(provider);

        assertThrows(IllegalArgumentException.class, () -> new TilesetLoader(null));
        assertThrows(IllegalArgumentException.class, () -> new TilesetLoader(resources, null));
        assertThrows(IllegalArgumentException.class, () -> loader.read(null));
        assertThrows(IllegalArgumentException.class, () -> loader.load(null, KEY));
        assertThrows(IllegalArgumentException.class, () -> loader.load(group, null));

        final SheetGroup released = new SheetGroup(cache);
        released.release();
        assertThrows(IllegalStateException.class, () -> loader.load(released, KEY));
    }
}
