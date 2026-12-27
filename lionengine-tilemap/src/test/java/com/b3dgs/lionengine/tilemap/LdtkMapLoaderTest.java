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
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.PngWriter;
import com.b3dgs.lionengine.graphics.SheetFrame;
import com.b3dgs.lionengine.graphics.SheetFrames;
import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests of {@link LdtkMapLoader}: each accepted and refused feature of the LDtk subset with the JSON path of its error,
 * the layer order, the row turn, the flips, the stacked tiles, a level in its own file, the shared tilesets and the
 * sheets of the group, the collision of the enum tags, the slopes and their heights in the custom data of the tiles,
 * and a failed load leaving the group unchanged and the streams closed (REQ-MAP-015, ADR-0229, ADR-0264, ADR-0267).
 */
final class LdtkMapLoaderTest
{
    /** Key of the project. */
    private static final ResourceKey PROJECT = new ResourceKey("maps/world.ldtk");
    /** Key of the tileset image next to the project. */
    private static final ResourceKey IMAGE = new ResourceKey("maps/tiles.png");
    /** Key of a second tileset image next to the project. */
    private static final ResourceKey PROPS = new ResourceKey("maps/props.png");
    /** Size of a tile in pixels. */
    private static final int TILE = 16;
    /** Tileset of uid {@code 2}: 2 by 1 tiles of 16 pixels of the second image, without tags. */
    private static final String PROPS_TILESET = """
        {"__cWid": 2, "__cHei": 1, "identifier": "Props", "uid": 2, "relPath": "props.png", "embedAtlas": null,
         "pxWid": 32, "pxHei": 16, "tileGridSize": 16, "spacing": 0, "padding": 0, "tags": [],
         "tagsSourceEnumUid": null, "enumTags": [], "customData": [], "savedSelections": [],
         "cachedPixelData": null}""";
    /** Path of the tiles of the first layer of the level. */
    private static final String TILES = "$.levels[0].layerInstances[0].gridTiles[0]";
    /** Path of the first tileset. */
    private static final String TILESET = "$.defs.tilesets[0]";
    /** Name of the ground layer. */
    private static final String GROUND = "Ground";
    /** Type of a tiles layer. */
    private static final String TYPE_TILES = "Tiles";
    /** The tags of the tileset. */
    private static final String TAGS = """
        "enumTags": [{"enumValueId": "Solid", "tileIds": [0]},
         {"enumValueId": "One_way", "tileIds": [1]}, {"enumValueId": "Water", "tileIds": [2, 9]}]""";
    /** The custom data of the tileset. */
    private static final String CUSTOM_DATA = "\"customData\": []";
    /** The heights of a slope rising to the right. */
    private static final String RISING = "{\\\"slope-left\\\": 0, \\\"slope-right\\\": 1}";
    /** Start of the message of slope heights not valid. */
    private static final String HEIGHTS = "Slope heights of the tile 3 not valid: ";

    /** The provider of the resources. */
    private FakeResourceProvider provider;
    /** The image cache. */
    private ImageCache cache;
    /** The sheet group. */
    private SheetGroup group;
    /** The loader. */
    private LdtkMapLoader loader;

    /**
     * Creates the test.
     */
    LdtkMapLoaderTest()
    {
        super();
    }

    /**
     * Returns a PNG image.
     *
     * @param width The width in pixels.
     * @param height The height in pixels.
     * @return The bytes.
     */
    private static byte[] png(int width, int height)
    {
        return PngWriter.rgba(width, height, new int[width * height]).write();
    }

    /**
     * Returns a project of one level of one tiles layer with the ground tiles, its tileset changed.
     *
     * @param from The text of the tileset to change.
     * @param to The new text.
     * @return The project.
     */
    private static String withTileset(String from, String to)
    {
        assertTrue(LdtkJson.TILESET.contains(from), from);
        return LdtkJson.project(LdtkJson.TILESET.replace(from, to),
                                LdtkJson.level(LdtkJson.LEVEL, LdtkJson.layer(GROUND, TYPE_TILES, 1, LdtkJson.GROUND)));
    }

    /**
     * Returns a project of one level of one tiles layer with the ground tiles, the tags and the custom data of its
     * tileset changed.
     *
     * @param tags The tags, after the solid and one-way ones.
     * @param data The entries of the custom data, separated by commas.
     * @return The project.
     */
    private static String withSlopes(String tags, String data)
    {
        assertTrue(LdtkJson.TILESET.contains(TAGS));
        assertTrue(LdtkJson.TILESET.contains(CUSTOM_DATA));
        final String solid = "{\"enumValueId\": \"Solid\", \"tileIds\": [0]}, ";
        final String oneWay = "{\"enumValueId\": \"One_way\", \"tileIds\": [1]}, ";
        final String tileset = LdtkJson.TILESET.replace(TAGS, "\"enumTags\": [" + solid + oneWay + tags + "]")
                                               .replace(CUSTOM_DATA, "\"customData\": [" + data + "]");
        return LdtkJson.project(tileset,
                                LdtkJson.level(LdtkJson.LEVEL, LdtkJson.layer(GROUND, TYPE_TILES, 1, LdtkJson.GROUND)));
    }

    /**
     * Returns an entry of the custom data of a tileset.
     *
     * @param tile The tile.
     * @param data The text of the entry, escaped for JSON.
     * @return The entry.
     */
    private static String data(int tile, String data)
    {
        return "{\"tileId\": " + tile + ", \"data\": \"" + data + "\"}";
    }

    /**
     * Returns a project of one level of one tiles layer with one tile.
     *
     * @param tile The tile.
     * @return The project.
     */
    private static String withTile(String tile)
    {
        return LdtkJson.project(LdtkJson.layer(GROUND, TYPE_TILES, 1, tile));
    }

    /**
     * Prepares the resources with the tileset images next to the project, a cache owned by the test thread and a
     * group.
     */
    @BeforeEach
    void prepare()
    {
        provider = new FakeResourceProvider(false);
        provider.put(IMAGE, png(3 * TILE, 2 * TILE));
        provider.put(PROPS, png(2 * TILE, TILE));
        final Resources resources = new Resources(provider);
        cache = new ImageCache(resources, new RecordingBackend());
        group = new SheetGroup(cache);
        loader = new LdtkMapLoader(resources);
    }

    /**
     * Loads the level {@link LdtkJson#LEVEL} of a project text.
     *
     * @param json The project.
     * @return The level.
     */
    private LdtkLevel load(String json)
    {
        provider.put(PROJECT, LdtkJson.utf8(json));
        return loader.load(group, PROJECT, LdtkJson.LEVEL);
    }

    /**
     * Checks that a project text is refused with a definition exception whose message starts with a text, at a JSON
     * path, and that nothing is left: no sheet in the group, no image in the cache, no stream open.
     *
     * @param json The project.
     * @param message The start of the message.
     * @param path The JSON path of the error.
     * @return The exception.
     */
    private DefinitionException assertRefused(String json, String message, String path)
    {
        provider.put(PROJECT, LdtkJson.utf8(json));

        final DefinitionException exception = assertThrows(DefinitionException.class,
                                                           () -> loader.load(group, PROJECT, LdtkJson.LEVEL));

        assertTrue(exception.getMessage().startsWith(message), exception.getMessage());
        assertEquals(path, exception.getPath());
        assertEquals(0, group.size());
        assertEquals(0, cache.size());
        assertEquals(0, provider.getUnclosed());
        return exception;
    }

    /**
     * A level of one tiles layer is one map of the size of the layer, named by it, its rows turned so that the bottom
     * row of the editor is the bottom row of the map, the sheet entering the group under the key of its image with the
     * grid of the tileset, the collision of its enum tags; a level without entities layer has no entity.
     */
    @Test
    void testLoad()
    {
        final LdtkLevel level = load(LdtkJson.project());

        assertEquals(List.of(GROUND), level.layers().getNames());
        assertEquals(1, level.layers().getMaps().size());
        assertTrue(level.objects().isEmpty());
        final TileMap map = level.layers().getMap(GROUND);
        assertEquals(3, map.getWidth());
        assertEquals(2, map.getHeight());
        assertEquals(TILE, map.getTileWidth());
        assertEquals(TILE, map.getTileHeight());
        assertEquals(0, map.get(0, 1));
        assertEquals(1, map.get(1, 1));
        assertEquals(TileMap.EMPTY, map.get(2, 1));
        assertEquals(TileMap.EMPTY, map.get(0, 0));
        assertEquals(3, map.get(1, 0));
        assertEquals(5, map.get(2, 0));
        assertEquals(TileOrientation.NONE, map.getOrientation(1, 0));
        assertEquals(1, group.size());
        final SpriteSheet sheet = group.get(IMAGE);
        assertSame(sheet, map.getTileset().getSheet());
        assertEquals(6, sheet.getCellCount());
        assertEquals(TileCollision.SOLID, map.getTileset().getCollision(0));
        assertEquals(TileCollision.ONE_WAY, map.getTileset().getCollision(1));
        assertEquals(TileCollision.EMPTY, map.getTileset().getCollision(2));
        assertEquals(TileCollision.EMPTY, map.getTileset().getCollision(3));
        assertEquals(0, provider.getUnclosed());

        level.layers().close();

        assertTrue(map.isClosed());
    }

    /**
     * The maps are returned from the bottom layer, LDtk listing them from the top one: a tiles layer, an auto layer
     * and an integer grid with auto tiles are maps; an integer grid without tileset and an entities layer are ignored;
     * a layer with a tileset and no tile is an empty map.
     */
    @Test
    void testLayerOrder()
    {
        final String layers = String.join(", ",
                                          LdtkJson.layer("Things", "Entities", -1, ""),
                                          LdtkJson.layer("Top", TYPE_TILES, 1, LdtkJson.tile(0, 0, 2, 0)),
                                          LdtkJson.layer("Walls", "AutoLayer", 1, LdtkJson.tile(16, 0, 4, 0)),
                                          LdtkJson.layer("Values", "IntGrid", -1, ""),
                                          LdtkJson.layer("Cave", "IntGrid", 1, LdtkJson.tile(32, 16, 5, 0)),
                                          LdtkJson.layer("Empty", TYPE_TILES, 1, ""));

        final LdtkLevel level = load(LdtkJson.project(layers));

        assertEquals(List.of("Empty", "Cave", "Walls", "Top"), level.layers().getNames());
        assertTrue(level.layers().hasMap("Cave"));
        assertFalse(level.layers().hasMap("Values"));
        assertFalse(level.layers().hasMap("Things"));
        assertEquals(5, level.layers().getMap("Cave").get(2, 0));
        assertEquals(4, level.layers().getMap("Walls").get(1, 1));
        assertEquals(2, level.layers().getMap("Top").get(0, 1));
        final TileMap empty = level.layers().getMap("Empty");
        for (int ty = 0; ty < empty.getHeight(); ty++)
        {
            for (int tx = 0; tx < empty.getWidth(); tx++)
            {
                assertTrue(empty.isEmpty(tx, ty));
            }
        }
        assertEquals(1, group.size());
        level.layers().close();
    }

    /**
     * A level without a layer that has tiles gives no map.
     */
    @Test
    void testNoTileLayer()
    {
        final LdtkLevel level = load(LdtkJson.project(LdtkJson.layer("Things", "Entities", -1, "")));

        assertTrue(level.layers().getNames().isEmpty());
        assertTrue(level.layers().getMaps().isEmpty());
        assertEquals(0, group.size());
    }

    /**
     * The flip bits of a tile give its orientation: bit 0 the horizontal flip, bit 1 the vertical one.
     *
     * @param flips The flip bits.
     * @param orientation The expected orientation.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "0, 0", "1, 1", "2, 2", "3, 3"
    })
    void testFlips(int flips, int orientation)
    {
        final LdtkLevel level = load(withTile(LdtkJson.tile(32, 0, 4, flips)));

        final TileMap map = level.layers().getMap(GROUND);
        assertEquals(4, map.get(2, 1));
        assertEquals(orientation, map.getOrientation(2, 1));
        level.layers().close();
    }

    /**
     * Stacked tiles: the first tile of a cell in the order of the file stays in the map of its layer, the second goes
     * to a second map named with the suffix {@code #2}, the third to {@code #3}; the extra maps follow their layer and
     * come before the layer above it.
     */
    @Test
    void testStackedTiles()
    {
        final String stacked = String.join(", ",
                                           LdtkJson.tile(0, 16, 0, 0),
                                           LdtkJson.tile(0, 16, 1, 1),
                                           LdtkJson.tile(16, 16, 2, 0),
                                           LdtkJson.tile(0, 16, 3, 2),
                                           LdtkJson.tile(16, 16, 4, 0));
        final String layers = LdtkJson.layer("Over", TYPE_TILES, 1, LdtkJson.tile(32, 0, 5, 0)) + ", "
                              + LdtkJson.layer(GROUND, "AutoLayer", 1, stacked);

        final LdtkLevel level = load(LdtkJson.project(layers));

        assertEquals(List.of(GROUND, "Ground#2", "Ground#3", "Over"), level.layers().getNames());
        final TileMap first = level.layers().getMap(GROUND);
        final TileMap second = level.layers().getMap("Ground#2");
        final TileMap third = level.layers().getMap("Ground#3");
        assertEquals(0, first.get(0, 0));
        assertEquals(2, first.get(1, 0));
        assertEquals(1, second.get(0, 0));
        assertEquals(TileOrientation.FLIP_HORIZONTAL, second.getOrientation(0, 0));
        assertEquals(4, second.get(1, 0));
        assertEquals(3, third.get(0, 0));
        assertEquals(TileOrientation.FLIP_VERTICAL, third.getOrientation(0, 0));
        assertTrue(third.isEmpty(1, 0));
        assertEquals(TileCollision.SOLID, third.getTileset().getCollision(0));
        assertSame(first.getTileset().getSheet(), third.getTileset().getSheet());
        assertEquals(1, group.size());
        level.layers().close();
    }

    /**
     * A level saved in its own file is read from it, its path relative to the project file; the images of the
     * tilesets stay relative to the project file; an error in the level file names that file.
     */
    @Test
    void testExternalLevel()
    {
        final String reference = LdtkJson.level(LdtkJson.LEVEL, "")
                                         .replace("\"externalRelPath\": null",
                                                  "\"externalRelPath\": \"world/Level_0.ldtkl\"")
                                         .replace("\"layerInstances\": []", "\"layerInstances\": null");
        final String project = LdtkJson.project(LdtkJson.TILESET, reference)
                                       .replace("\"externalLevels\": false", "\"externalLevels\": true");
        final ResourceKey file = new ResourceKey("maps/world/Level_0.ldtkl");
        provider.put(file, LdtkJson.utf8(LdtkJson.level(LdtkJson.LEVEL, LdtkJson.layer(GROUND,
                                                                                       TYPE_TILES,
                                                                                       1,
                                                                                       LdtkJson.GROUND))));

        final LdtkLevel level = load(project);

        assertEquals(List.of(GROUND), level.layers().getNames());
        assertEquals(5, level.layers().getMap(GROUND).get(2, 0));
        assertTrue(group.has(IMAGE));
        level.layers().close();

        group.release();
        group = new SheetGroup(cache);
        provider.put(file, LdtkJson.utf8(LdtkJson.level(LdtkJson.LEVEL, LdtkJson.layer(GROUND,
                                                                                       TYPE_TILES,
                                                                                       1,
                                                                                       LdtkJson.tile(0, 0, 6, 0)))));
        final DefinitionException exception = assertRefused(project,
                                                            "Tile id outside the tileset: 6 (tiles: 6)",
                                                            "$.layerInstances[0].gridTiles[0].t");
        assertEquals(file.path(), exception.getSource());
    }

    /**
     * A missing level file raises its resource exception and leaves the group unchanged; an invalid path is refused.
     */
    @Test
    void testExternalLevelErrors()
    {
        final String reference = LdtkJson.level(LdtkJson.LEVEL, "")
                                         .replace("\"externalRelPath\": null", "\"externalRelPath\": \"PATH\"");
        provider.put(PROJECT, LdtkJson.utf8(LdtkJson.project(LdtkJson.TILESET, reference.replace("PATH", "x.ldtkl"))));

        final ResourceException exception = assertThrows(ResourceException.class,
                                                         () -> loader.load(group, PROJECT, LdtkJson.LEVEL));

        assertEquals(ResourceException.Reason.MISSING, exception.getReason());
        assertEquals(0, group.size());
        assertRefused(LdtkJson.project(LdtkJson.TILESET, reference.replace("PATH", "../../x.ldtkl")),
                      "Invalid path",
                      "$.levels[0].externalRelPath");
    }

    /**
     * The level is chosen by its identifier among several; an unknown one is refused, naming it.
     */
    @Test
    void testLevelChoice()
    {
        final String levels = LdtkJson.level("Intro", LdtkJson.layer("Sky", TYPE_TILES, 1, ""))
                              + ", "
                              + LdtkJson.level(LdtkJson.LEVEL, LdtkJson.layer(GROUND, TYPE_TILES, 1, ""));
        provider.put(PROJECT, LdtkJson.utf8(LdtkJson.project(LdtkJson.TILESET, levels)));

        final LdtkLevel intro = loader.load(group, PROJECT, "Intro");
        final LdtkLevel level = loader.load(group, PROJECT, LdtkJson.LEVEL);

        assertEquals(List.of("Sky"), intro.layers().getNames());
        assertEquals(List.of(GROUND), level.layers().getNames());
        assertEquals(1, group.size());
        intro.layers().close();
        level.layers().close();

        final DefinitionException exception = assertThrows(DefinitionException.class,
                                                           () -> loader.load(group, PROJECT, "Outro"));
        assertTrue(exception.getMessage().startsWith("Unknown level: Outro"), exception.getMessage());
        assertEquals("$.levels", exception.getPath());
    }

    /**
     * Two layers of one tileset share its sheet; a second tileset adds its own sheet; two tilesets of one image and
     * one grid share its sheet, each map with the collision of its own tileset.
     */
    @Test
    void testSharedTilesets()
    {
        final String twin = LdtkJson.TILESET.replace("\"uid\": 1", "\"uid\": 3")
                                            .replace("\"Terrain\"", "\"Twin\"")
                                            .replace("\"tagsSourceEnumUid\": 5", "\"tagsSourceEnumUid\": null");
        final String layers = String.join(", ",
                                          LdtkJson.layer("Twin", TYPE_TILES, 3, LdtkJson.tile(0, 0, 0, 0)),
                                          LdtkJson.layer("Props", TYPE_TILES, 2, LdtkJson.tile(16, 0, 1, 0)),
                                          LdtkJson.layer("Front", TYPE_TILES, 1, ""),
                                          LdtkJson.layer(GROUND, TYPE_TILES, 1, LdtkJson.GROUND));
        final String project = LdtkJson.project(String.join(", ", LdtkJson.TILESET, PROPS_TILESET, twin),
                                                LdtkJson.level(LdtkJson.LEVEL, layers));

        final LdtkLevel level = load(project);

        assertEquals(List.of(GROUND, "Front", "Props", "Twin"), level.layers().getNames());
        assertEquals(2, group.size());
        final SpriteSheet tiles = group.get(IMAGE);
        assertSame(tiles, level.layers().getMap(GROUND).getTileset().getSheet());
        assertSame(tiles, level.layers().getMap("Front").getTileset().getSheet());
        assertSame(tiles, level.layers().getMap("Twin").getTileset().getSheet());
        assertSame(group.get(PROPS), level.layers().getMap("Props").getTileset().getSheet());
        assertEquals(TileCollision.SOLID, level.layers().getMap(GROUND).getTileset().getCollision(0));
        assertEquals(TileCollision.EMPTY, level.layers().getMap("Twin").getTileset().getCollision(0));
        assertEquals(1, level.layers().getMap("Props").get(1, 1));
        level.layers().close();
    }

    /**
     * Two tilesets of one image with different grids are refused, at the second one.
     */
    @Test
    void testSameImageOtherGrid()
    {
        final String other = LdtkJson.TILESET.replace("\"uid\": 1", "\"uid\": 3")
                                             .replace("\"Terrain\"", "\"Other\"")
                                             .replace("\"padding\": 0", "\"padding\": 1");
        final String layers = LdtkJson.layer("Back", TYPE_TILES, 3, "") + ", "
                              + LdtkJson.layer(GROUND, TYPE_TILES, 1, "");

        assertRefused(LdtkJson.project(LdtkJson.TILESET + ", " + other, LdtkJson.level(LdtkJson.LEVEL, layers)),
                      "Tileset grid differs from Terrain of the same image: maps/tiles.png",
                      "$.defs.tilesets[1].relPath");
    }

    /**
     * A sheet already in the group under the key of the image is shared when its grid fits; one of another cell size,
     * too few cells or frames is refused, the group unchanged.
     */
    @Test
    void testSheetOfTheGroup()
    {
        final SpriteSheet sheet = group.add(IMAGE, IMAGE, new SheetGrid(TILE, TILE, 3, 2, 0, 0));

        final LdtkLevel level = load(LdtkJson.project());

        assertSame(sheet, level.layers().getMap(GROUND).getTileset().getSheet());
        assertEquals(1, group.size());
        level.layers().close();

        for (int i = 0; i < 3; i++)
        {
            group.release();
            group = new SheetGroup(cache);
            addOther(i);
            provider.put(PROJECT, LdtkJson.utf8(LdtkJson.project()));

            final DefinitionException exception = assertThrows(DefinitionException.class,
                                                               () -> loader.load(group, PROJECT, LdtkJson.LEVEL));

            assertTrue(exception.getMessage().startsWith("Tileset differs from the sheet of the group: maps/tiles.png"),
                       exception.getMessage());
            assertEquals(TILESET + ".relPath", exception.getPath());
            assertEquals(1, group.size());
        }
    }

    /**
     * Adds a sheet of the image that cannot serve as the tileset.
     *
     * @param kind {@code 0} for cells of another size, {@code 1} for too few cells, {@code 2} for frames.
     */
    private void addOther(int kind)
    {
        if (kind == 0)
        {
            group.add(IMAGE, IMAGE, new SheetGrid(TILE / 2, TILE / 2, 6, 4, 0, 0));
        }
        else if (kind == 1)
        {
            group.add(IMAGE, IMAGE, new SheetGrid(TILE, TILE, 3, 1, 0, 0));
        }
        else
        {
            group.add(IMAGE, IMAGE, new SheetFrames(TILE, TILE, List.of(new SheetFrame(0, 0, TILE, TILE, 0, 0))));
        }
    }

    /**
     * The enum tags give the collision, case ignored, {@code one-way} and {@code one_way} both one-way; other values
     * are ignored, their tiles not checked; without a tag source, the tags are ignored.
     */
    @Test
    void testTags()
    {
        final String tags = """
            "enumTags": [{"enumValueId": "SOLID", "tileIds": [0, 3]}, {"enumValueId": "one-way", "tileIds": [1]},
            {"enumValueId": "ONE_WAY", "tileIds": [4, 1]}, {"enumValueId": "Ladder", "tileIds": [99]},
            {"enumValueId": "solid", "tileIds": [3]}]""";
        final String tagged = withTileset("\"enumTags\": [{\"enumValueId\": \"Solid\", \"tileIds\": [0]},\n "
                                          + "{\"enumValueId\": \"One_way\", \"tileIds\": [1]}, "
                                          + "{\"enumValueId\": \"Water\", \"tileIds\": [2, 9]}]",
                                          tags);

        final LdtkLevel level = load(tagged);

        final Tileset tileset = level.layers().getMap(GROUND).getTileset();
        assertEquals(TileCollision.SOLID, tileset.getCollision(0));
        assertEquals(TileCollision.ONE_WAY, tileset.getCollision(1));
        assertEquals(TileCollision.EMPTY, tileset.getCollision(2));
        assertEquals(TileCollision.SOLID, tileset.getCollision(3));
        assertEquals(TileCollision.ONE_WAY, tileset.getCollision(4));
        assertEquals(TileCollision.EMPTY, tileset.getCollision(5));
        level.layers().close();

        final LdtkLevel untagged = load(withTileset("\"tagsSourceEnumUid\": 5", "\"tagsSourceEnumUid\": null"));
        assertEquals(TileCollision.EMPTY, untagged.layers().getMap(GROUND).getTileset().getCollision(0));
        untagged.layers().close();
    }

    /**
     * A tile of a tag outside the tileset, or tagged solid and one-way, is refused at the tile of the tag.
     */
    @Test
    void testTagsRefused()
    {
        final String from = "{\"enumValueId\": \"Solid\", \"tileIds\": [0]}";

        assertRefused(withTileset(from, "{\"enumValueId\": \"Solid\", \"tileIds\": [0, 6]}"),
                      "Tile id outside the tileset: 6 (tiles: 6)",
                      TILESET + ".enumTags[0].tileIds[1]");
        assertRefused(withTileset(from, "{\"enumValueId\": \"Solid\", \"tileIds\": [-1]}"),
                      "Tile id outside the tileset: -1",
                      TILESET + ".enumTags[0].tileIds[0]");
        assertRefused(withTileset(from, "{\"enumValueId\": \"Solid\", \"tileIds\": [0, 1]}"),
                      "Tile tagged solid and one-way: 1",
                      TILESET + ".enumTags[1].tileIds[0]");
        assertRefused(withTileset(from, "{\"enumValueId\": \"Solid\", \"tileIds\": [\"0\"]}"),
                      "Expected",
                      TILESET + ".enumTags[0].tileIds[0]");
    }

    /**
     * The tag {@code slope}, case ignored, makes a tile a slope with the heights of the first entry of its custom data,
     * other members ignored; the custom data of the other tiles is not read; without a slope tile the custom data is
     * not read.
     */
    @Test
    void testSlopes()
    {
        final String tags = "{\"enumValueId\": \"Slope\", \"tileIds\": [3]}, "
                            + "{\"enumValueId\": \"SLOPE\", \"tileIds\": [4]}";
        final String entries = String.join(", ",
                                           data(0, "not JSON"),
                                           data(3, RISING),
                                           data(4, "{\\\"slope-right\\\": 0, \\\"slope-left\\\": 0.5, "
                                                   + "\\\"spikes\\\": true}"),
                                           data(3, "not used"));

        final LdtkLevel level = load(withSlopes(tags, entries));

        final Tileset tileset = level.layers().getMap(GROUND).getTileset();
        assertEquals(TileCollision.SOLID, tileset.getCollision(0));
        assertEquals(TileCollision.ONE_WAY, tileset.getCollision(1));
        assertEquals(TileCollision.EMPTY, tileset.getCollision(2));
        assertEquals(TileCollision.SLOPE, tileset.getCollision(3));
        assertEquals(0.0, tileset.getSlopeLeft(3));
        assertEquals(1.0, tileset.getSlopeRight(3));
        assertEquals(TileCollision.SLOPE, tileset.getCollision(4));
        assertEquals(0.5, tileset.getSlopeLeft(4));
        assertEquals(0.0, tileset.getSlopeRight(4));
        assertEquals(TileCollision.EMPTY, tileset.getCollision(5));
        level.layers().close();

        final LdtkLevel flat = load(withSlopes("{\"enumValueId\": \"Water\", \"tileIds\": [2]}", "3"));
        assertEquals(TileCollision.EMPTY, flat.layers().getMap(GROUND).getTileset().getCollision(3));
        flat.layers().close();
    }

    /**
     * A slope tile without an entry in the custom data, or without custom data, an entry whose text is not a JSON
     * object with two heights in {@code [-1, 2]}, an entry without its tile, and a tile tagged slope and solid are
     * refused at their place.
     */
    @Test
    void testSlopesRefused()
    {
        final String slope = "{\"enumValueId\": \"Slope\", \"tileIds\": [3]}";
        final String entry = TILESET + ".customData[0].data";

        assertRefused(withSlopes(slope, data(4, RISING)),
                      "Slope tile without heights in its custom data: 3",
                      TILESET + ".customData");
        assertRefused(withSlopes(slope, "").replace("\"customData\": [], ", ""),
                      "Slope tile without heights in its custom data: 3",
                      TILESET);
        assertRefused(withSlopes(slope, data(3, "{")), HEIGHTS, entry);
        assertRefused(withSlopes(slope, data(3, "[0, 1]")), HEIGHTS, entry);
        assertRefused(withSlopes(slope, data(3, "{\\\"slope-left\\\": 0}")), HEIGHTS, entry);
        assertRefused(withSlopes(slope, data(3, "{\\\"slope-left\\\": 0, \\\"slope-right\\\": \\\"1\\\"}")),
                      HEIGHTS,
                      entry);
        final DefinitionException exception = assertRefused(withSlopes(slope,
                                                                       data(3,
                                                                            "{\\\"slope-left\\\": 2.5, "
                                                                               + "\\\"slope-right\\\": 1}")),
                                                             HEIGHTS,
                                                             entry);
        assertTrue(exception.getMessage().contains("Slope height not in [-1, 2]: 2.5"), exception.getMessage());
        assertRefused(withSlopes(slope, data(3, "{\\\"slope-left\\\": 0, \\\"slope-right\\\": -1.5}")),
                      HEIGHTS,
                      entry);
        assertRefused(withSlopes(slope, "{\"tileId\": \"3\", \"data\": \"\"}"),
                      "Expected",
                      TILESET + ".customData[0].tileId");
        assertRefused(withSlopes(slope, "{\"tileId\": 3}"), "Missing value", TILESET + ".customData[0]");
        assertRefused(withSlopes(slope, "3"), "Expected an object", TILESET + ".customData[0]");
        assertRefused(withSlopes("{\"enumValueId\": \"Slope\", \"tileIds\": [0]}", data(0, RISING)),
                      "Tile tagged solid and slope: 0",
                      TILESET + ".enumTags[2].tileIds[0]");
    }

    /**
     * The version must be of major version 1; a project of several worlds is refused.
     */
    @Test
    void testProjectRefused()
    {
        final String project = LdtkJson.project();

        assertRefused(project.replace("\"jsonVersion\": \"1.5.3\"", "\"jsonVersion\": \"2.0.0\""),
                      "Unsupported LDtk version: 2.0.0",
                      "$.jsonVersion");
        assertRefused(project.replace("\"jsonVersion\": \"1.5.3\"", "\"jsonVersion\": \"0\""),
                      "Unsupported LDtk version: 0",
                      "$.jsonVersion");
        assertRefused(project.replace("\"worlds\": []", "\"worlds\": [{\"identifier\": \"World\"}]"),
                      "Several worlds are not supported",
                      "$.worlds");
        assertRefused("[]", "Expected an object", "$");

        final LdtkLevel level = load(project.replace("\"jsonVersion\": \"1.5.3\"", "\"jsonVersion\": \"1\"")
                                            .replace("  \"worlds\": [],\n", ""));
        assertEquals(1, level.layers().getMaps().size());
        level.layers().close();
    }

    /**
     * A layer of an unknown type, tiles without a tileset, an unknown tileset, a grid that differs from the tileset
     * and sizes out of range are refused at their field.
     */
    @Test
    void testLayerRefused()
    {
        final String layer = LdtkJson.layer(GROUND, TYPE_TILES, 1, LdtkJson.GROUND);
        final String path = "$.levels[0].layerInstances[0].";

        assertRefused(LdtkJson.project(layer.replace("\"Tiles\"", "\"Terrain\"")),
                      "Unknown layer type: Terrain",
                      path + "__type");
        assertRefused(LdtkJson.project(LdtkJson.layer(GROUND, TYPE_TILES, -1, LdtkJson.GROUND)),
                      "Tiles without a tileset in the layer: Ground",
                      path + "gridTiles");
        assertRefused(LdtkJson.project(LdtkJson.layer(GROUND, "IntGrid", -1, LdtkJson.GROUND)),
                      "Tiles without a tileset in the layer: Ground",
                      path + "autoLayerTiles");
        assertRefused(LdtkJson.project(LdtkJson.layer(GROUND, TYPE_TILES, 9, "")),
                      "Unknown tileset: 9",
                      path + "__tilesetDefUid");
        assertRefused(LdtkJson.project(layer.replace("\"__gridSize\": 16", "\"__gridSize\": 8")),
                      "Grid differs from the tileset Terrain: 8 and 16",
                      path + "__gridSize");
        assertRefused(LdtkJson.project(layer.replace("\"__cWid\": 3", "\"__cWid\": 0")), "Not positive: 0", path
                                                                                                         + "__cWid");
        assertRefused(LdtkJson.project(layer.replace("\"__cWid\": 3", "\"__cWid\": 65536")
                                            .replace("\"__cHei\": 2", "\"__cHei\": 65536")),
                      "Too many cells: 65536x65536",
                      path + "__cWid");
        assertRefused(LdtkJson.project(layer.replace("\"__cWid\": 3", "\"__cWid\": 8193")
                                            .replace("\"__cHei\": 2", "\"__cHei\": 8192")),
                      "Too many cells: 8193x8192",
                      path + "__cWid");
    }

    /**
     * A tile off the grid, outside the layer, of a position that is not two integers, outside the tileset or with
     * other bits than the flips is refused at its field.
     */
    @Test
    void testTileRefused()
    {
        assertRefused(withTile(LdtkJson.tile(8, 0, 0, 0)), "Tile position not on the grid of 16: 8, 0", TILES + ".px");
        assertRefused(withTile(LdtkJson.tile(0, 24, 0, 0)), "Tile position not on the grid of 16: 0, 24", TILES + ".px");
        assertRefused(withTile(LdtkJson.tile(48, 0, 0, 0)), "Tile outside the layer: 48, 0", TILES + ".px");
        assertRefused(withTile(LdtkJson.tile(0, 32, 0, 0)), "Tile outside the layer: 0, 32", TILES + ".px");
        assertRefused(withTile(LdtkJson.tile(-16, 0, 0, 0)), "Tile outside the layer: -16, 0", TILES + ".px");
        assertRefused(withTile(LdtkJson.tile(0, -16, 0, 0)), "Tile outside the layer: 0, -16", TILES + ".px");
        assertRefused(withTile("{\"px\": [0], \"t\": 0}"), "Tile position not two integers", TILES + ".px");
        assertRefused(withTile("{\"px\": [0, 1.5], \"t\": 0}"), "Expected", TILES + ".px[1]");
        assertRefused(withTile(LdtkJson.tile(0, 0, 6, 0)), "Tile id outside the tileset: 6 (tiles: 6)", TILES + ".t");
        assertRefused(withTile(LdtkJson.tile(0, 0, -1, 0)), "Tile id outside the tileset: -1", TILES + ".t");
        assertRefused(withTile("{\"px\": [0, 0]}"), "Missing value", TILES);
        assertRefused(withTile(LdtkJson.tile(0, 0, 0, 4)), "Unsupported flip bits: 4", TILES + ".f");
        assertRefused(withTile(LdtkJson.tile(0, 0, 0, -1)), "Unsupported flip bits: -1", TILES + ".f");
        assertRefused(withTile("1"), "Expected an object", TILES);

        final LdtkLevel level = load(withTile("{\"px\": [16, 16], \"t\": 2}"));
        assertEquals(TileOrientation.NONE, level.layers().getMap(GROUND).getOrientation(1, 0));
        assertEquals(2, level.layers().getMap(GROUND).get(1, 0));
        level.layers().close();
    }

    /**
     * A tileset without image, of the embedded atlas, of an invalid path, of sizes out of range or of a negative
     * margin or spacing is refused at its field; a tileset no layer uses is not read.
     */
    @Test
    void testTilesetRefused()
    {
        assertRefused(withTileset("\"relPath\": \"tiles.png\"", "\"relPath\": null"),
                      "Tileset without image: Terrain",
                      TILESET + ".relPath");
        assertRefused(withTileset("\"relPath\": \"tiles.png\", ", ""), "Tileset without image: Terrain", TILESET);
        assertRefused(withTileset("\"embedAtlas\": null", "\"embedAtlas\": \"LdtkIcons\""),
                      "Embedded atlas not supported: Terrain",
                      TILESET + ".embedAtlas");
        assertRefused(withTileset("\"relPath\": \"tiles.png\"", "\"relPath\": \"../../tiles.png\""),
                      "Invalid path",
                      TILESET + ".relPath");
        assertRefused(withTileset("\"__cWid\": 3", "\"__cWid\": 0"), "Not positive: 0", TILESET + ".__cWid");
        assertRefused(withTileset("\"__cHei\": 2", "\"__cHei\": -2"), "Not positive: -2", TILESET + ".__cHei");
        assertRefused(withTileset("\"padding\": 0", "\"padding\": -1"), "Negative: -1", TILESET + ".padding");
        assertRefused(withTileset("\"spacing\": 0", "\"spacing\": -1"), "Negative: -1", TILESET + ".spacing");

        final LdtkLevel level = load(withTileset("\"padding\": 0, ", "").replace("\"spacing\": 0, ", ""));
        assertEquals(1, level.layers().getMaps().size());
        level.layers().close();
    }

    /**
     * A tileset that asks for more than 2^20 tiles is refused at its columns, before the memory of its tiles; with
     * 2^20 tiles, the mistake found is the next one, the size of a tile, read before the tiles are made.
     */
    @Test
    void testTooManyTiles()
    {
        final String size = "\"__cWid\": 3, \"__cHei\": 2";
        assertRefused(withTileset(size, "\"__cWid\": 17, \"__cHei\": 61681"),
                      "Too many tiles: 17x61681",
                      TILESET + ".__cWid");
        assertRefused(withTileset(size, "\"__cWid\": 16384, \"__cHei\": 16385"),
                      "Too many tiles: 16384x16385",
                      TILESET + ".__cWid");
        assertRefused(withTileset(size, "\"__cWid\": 1024, \"__cHei\": 1024").replace("\"tileGridSize\": 16",
                                                                                     "\"tileGridSize\": 0"),
                      "Not positive: 0",
                      TILESET + ".tileGridSize");
    }

    /**
     * A missing image raises its resource exception before any sheet enters the group: the sheet of the other
     * tileset, checked first, is not added.
     */
    @Test
    void testMissingImage()
    {
        final String props = PROPS_TILESET.replace("props.png", "missing.png");
        final String layers = LdtkJson.layer("Props", TYPE_TILES, 2, "") + ", "
                              + LdtkJson.layer(GROUND, TYPE_TILES, 1, LdtkJson.GROUND);
        provider.put(PROJECT,
                     LdtkJson.utf8(LdtkJson.project(LdtkJson.TILESET + ", " + props,
                                                    LdtkJson.level(LdtkJson.LEVEL, layers))));

        final ResourceException exception = assertThrows(ResourceException.class,
                                                         () -> loader.load(group, PROJECT, LdtkJson.LEVEL));

        assertEquals(ResourceException.Reason.MISSING, exception.getReason());
        assertEquals(new ResourceKey("maps/missing.png"), exception.getKey());
        assertEquals(0, group.size());
        assertEquals(0, cache.size());
        assertEquals(0, provider.getUnclosed());
    }

    /**
     * An image that exists but cannot be read, or whose grid does not fit: the sheet of the tileset before it does not
     * stay in the group, nor its image in the cache; no map is created and every stream is closed.
     */
    @Test
    void testImageFailureAfterAnotherSheet()
    {
        final String layers = LdtkJson.layer("Props", TYPE_TILES, 2, "") + ", "
                              + LdtkJson.layer(GROUND, TYPE_TILES, 1, LdtkJson.GROUND);
        final String project = LdtkJson.project(LdtkJson.TILESET + ", " + PROPS_TILESET,
                                                LdtkJson.level(LdtkJson.LEVEL, layers));
        provider.put(PROJECT, LdtkJson.utf8(project));
        provider.failOn(PROPS);

        final ResourceException exception = assertThrows(ResourceException.class,
                                                         () -> loader.load(group, PROJECT, LdtkJson.LEVEL));

        assertEquals(ResourceException.Reason.INACCESSIBLE, exception.getReason());
        assertEquals(0, group.size());
        assertEquals(0, cache.size());
        assertEquals(0, provider.getUnclosed());

        final FakeResourceProvider readable = new FakeResourceProvider(false);
        readable.put(IMAGE, png(3 * TILE, 2 * TILE));
        readable.put(PROPS, png(TILE, TILE));
        readable.put(PROJECT, LdtkJson.utf8(project));
        final Resources resources = new Resources(readable);
        final ImageCache other = new ImageCache(resources, new RecordingBackend());
        final SheetGroup sheets = new SheetGroup(other);
        final LdtkMapLoader reader = new LdtkMapLoader(resources);

        final DefinitionException small = assertThrows(DefinitionException.class,
                                                       () -> reader.load(sheets, PROJECT, LdtkJson.LEVEL));

        assertEquals("$.defs.tilesets[1].relPath", small.getPath());
        assertEquals(0, sheets.size());
        assertEquals(0, other.size());
        assertEquals(0, readable.getUnclosed());
    }

    /**
     * Each file is read whole up to the document limit of the JSON reader.
     */
    @Test
    void testDocumentLimit()
    {
        provider.put(PROJECT, LdtkJson.utf8(LdtkJson.project()));
        final LdtkMapLoader limited = new LdtkMapLoader(new Resources(provider), new JsonReader(64, 64, 64));

        assertThrows(DefinitionException.class, () -> limited.load(group, PROJECT, LdtkJson.LEVEL));

        assertEquals(0, group.size());
        assertEquals(0, cache.size());
        assertEquals(0, provider.getUnclosed());
    }

    /**
     * Arguments: {@code null} ones are refused before any read, a released group before any read.
     */
    @Test
    void testArguments()
    {
        final Resources resources = new Resources(provider);
        final JsonReader reader = new JsonReader();
        assertThrows(IllegalArgumentException.class, () -> new LdtkMapLoader(null));
        assertThrows(IllegalArgumentException.class, () -> new LdtkMapLoader(resources, null));
        assertThrows(IllegalArgumentException.class, () -> new LdtkMapLoader(null, reader));
        provider.put(PROJECT, LdtkJson.utf8(LdtkJson.project()));

        final IllegalArgumentException noGroup = assertThrows(IllegalArgumentException.class,
                                                              () -> loader.load(null, PROJECT, LdtkJson.LEVEL));
        final IllegalArgumentException noKey = assertThrows(IllegalArgumentException.class,
                                                            () -> loader.load(group, null, LdtkJson.LEVEL));
        final IllegalArgumentException noLevel = assertThrows(IllegalArgumentException.class,
                                                              () -> loader.load(group, PROJECT, null));

        assertEquals("Group must not be null", noGroup.getMessage());
        assertEquals("Key must not be null", noKey.getMessage());
        assertEquals("Level must not be null", noLevel.getMessage());
        group.release();
        assertThrows(IllegalStateException.class, () -> loader.load(group, PROJECT, LdtkJson.LEVEL));
        assertEquals(0, provider.getOpened());
    }

    /**
     * A missing project raises its resource exception.
     */
    @Test
    void testMissingProject()
    {
        final ResourceException exception = assertThrows(ResourceException.class,
                                                         () -> loader.load(group, PROJECT, LdtkJson.LEVEL));

        assertEquals(ResourceException.Reason.MISSING, exception.getReason());
        assertEquals(PROJECT, exception.getKey());
        assertEquals(0, group.size());
    }
}
