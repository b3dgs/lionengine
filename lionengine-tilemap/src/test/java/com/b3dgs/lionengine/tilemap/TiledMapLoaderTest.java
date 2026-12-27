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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.Collections;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.graphics.Animation;
import com.b3dgs.lionengine.graphics.AnimationLoop;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.PngWriter;
import com.b3dgs.lionengine.graphics.SheetFrame;
import com.b3dgs.lionengine.graphics.SheetFrames;
import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.physics.Box;
import com.b3dgs.lionengine.physics.Slope;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests of {@link TiledMapLoader}: each accepted and refused feature of the Tiled subset, the row flip, the global
 * tile id conversion, the base64, zlib and gzip data, the external tileset and the relative keys, the tileset property
 * {@code autotile}, the flip flags, and the errors (REQ-MAP-004, REQ-MAP-006, REQ-MAP-012, REQ-DEF-001, ADR-0028,
 * ADR-0032, ADR-0088, ADR-0089, ADR-0229).
 */
final class TiledMapLoaderTest
{
    /** Key of the map. */
    private static final ResourceKey MAP = new ResourceKey("maps/level.tmj");
    /** Key of the tileset image next to the map. */
    private static final ResourceKey IMAGE = new ResourceKey("maps/tiles.png");
    /** Size of a tile in pixels. */
    private static final int TILE = 16;

    /** The provider of the resources. */
    private FakeResourceProvider provider;
    /** The image cache. */
    private ImageCache cache;
    /** The sheet group. */
    private SheetGroup group;
    /** The loader. */
    private TiledMapLoader loader;

    /**
     * Creates the test.
     */
    TiledMapLoaderTest()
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
     * Prepares the resources with the tileset image next to the map, a cache owned by the test thread and a group.
     */
    @BeforeEach
    void prepare()
    {
        provider = new FakeResourceProvider(false);
        provider.put(IMAGE, png(3 * TILE, 2 * TILE));
        final Resources resources = new Resources(provider);
        cache = new ImageCache(resources, new RecordingBackend());
        assertEquals(0, cache.size());
        group = new SheetGroup(cache);
        loader = new TiledMapLoader(resources);
    }

    /**
     * Loads a map text.
     *
     * @param json The map.
     * @return The map.
     */
    private TileMap load(String json)
    {
        provider.put(MAP, TiledJson.utf8(json));
        return loader.load(group, MAP);
    }

    /**
     * Checks that a map text is refused with a definition exception whose message starts with a text, and that
     * nothing is left.
     *
     * @param json The map.
     * @param message The start of the message.
     * @return The exception.
     */
    private DefinitionException assertRefused(String json, String message)
    {
        provider.put(MAP, TiledJson.utf8(json));

        final DefinitionException exception = assertThrows(DefinitionException.class, () -> loader.load(group, MAP));

        assertTrue(exception.getMessage().startsWith(message), exception.getMessage());
        assertEquals(0, group.size());
        assertEquals(0, cache.size());
        assertEquals(0, provider.getUnclosed());
        return exception;
    }

    /**
     * Returns a map with another size, of the map and of its layer.
     *
     * @param json The map, of 3 by 2 tiles.
     * @param width The width in tiles.
     * @param height The height in tiles.
     * @return The map of that size, its data unchanged.
     */
    private static String sized(String json, int width, int height)
    {
        return json.replace("\"width\": 3,", "\"width\": " + width + ',')
                   .replace("\"height\": 2,", "\"height\": " + height + ',');
    }

    /**
     * Checks the cells of {@link TiledJson#DATA}: Tiled's top row is the top row of the map, a global tile id of
     * {@code 0} is empty and any other is {@code gid - firstgid}.
     *
     * @param map The map.
     */
    private static void assertDefaultCells(TileMap map)
    {
        assertEquals(3, map.getWidth());
        assertEquals(2, map.getHeight());
        assertEquals(0, map.get(0, 1));
        assertEquals(1, map.get(1, 1));
        assertEquals(TileMap.EMPTY, map.get(2, 1));
        assertEquals(TileMap.EMPTY, map.get(0, 0));
        assertEquals(2, map.get(1, 0));
        assertEquals(5, map.get(2, 0));
    }

    /**
     * Data as a JSON array: the rows are flipped and the ids converted; the embedded tileset is the sheet of the map
     * key, its image next to the map; unknown fields and properties are ignored.
     */
    @Test
    void testArray()
    {
        final TileMap map = load(TiledJson.map());

        assertDefaultCells(map);
        assertEquals(TILE, map.getTileWidth());
        assertEquals(MAP, map.getTileset().getId());
        assertEquals(6, map.getTileset().getTileCount());
        assertEquals(3, map.getTileset().getSheet().getColumns());
        assertEquals(1, cache.size());
        map.close();
    }

    /**
     * The explicit {@code csv} encoding is the JSON array.
     */
    @Test
    void testCsvEncoding()
    {
        final TileMap map = load(TiledJson.withData("\"encoding\": \"csv\", " + TiledJson.DATA));

        assertDefaultCells(map);
        map.close();
    }

    /**
     * Base64 data, uncompressed (absent or empty compression), zlib and gzip, give the cells of the array.
     *
     * @param compression The compression, {@code none} for an absent field.
     */
    @ParameterizedTest
    @ValueSource(strings =
    {
        "none", "", "zlib", "gzip"
    })
    void testBase64(String compression)
    {
        final byte[] bytes = TiledJson.bytes(TiledJson.GIDS);
        final String data = switch (compression)
        {
            case "zlib" -> TiledJson.base64(TiledJson.zlib(bytes), compression);
            case "gzip" -> TiledJson.base64(TiledJson.gzip(bytes), compression);
            case "none" -> TiledJson.base64(bytes, null);
            default -> TiledJson.base64(bytes, compression);
        };

        final TileMap map = load(TiledJson.withData(data));

        assertDefaultCells(map);
        map.close();
    }

    /**
     * A large compressed layer, read in several buffers, gives every cell.
     */
    @Test
    void testLargeLayer()
    {
        final int width = 100;
        final int height = 30;
        final long[] gids = new long[width * height];
        for (int i = 0; i < gids.length; i++)
        {
            gids[i] = i % 7;
        }
        final String json = TiledJson.map(TiledJson.LAYER.replace("\"width\": 3, \"height\": 2",
                                                                  "\"width\": 100, \"height\": 30")
                                                         .replace("DATA",
                                                                  TiledJson.base64(TiledJson.zlib(TiledJson.bytes(gids)),
                                                                                   "zlib")),
                                          TiledJson.EMBEDDED)
                                     .replace("\"width\": 3,", "\"width\": 100,")
                                     .replace("\"height\": 2,", "\"height\": 30,");

        final TileMap map = load(json);

        for (int i = 0; i < gids.length; i++)
        {
            final int expected = (int) gids[i] - 1;
            assertEquals(expected, map.get(i % width, height - 1 - i / width), String.valueOf(i));
        }
        map.close();
    }

    /**
     * A first global tile id above 1 is subtracted from the ids.
     */
    @Test
    void testFirstGid()
    {
        final String json = TiledJson.map(TiledJson.LAYER.replace("DATA", "\"data\": [5, 6, 0, 0, 7, 10]"),
                                          TiledJson.EMBEDDED.replace("\"firstgid\": 1", "\"firstgid\": 5"));

        assertDefaultCells(load(json));
    }

    /**
     * An external tileset is read from its {@code .tsj} file, relative to the folder of the map, and its image
     * relative to the folder of the {@code .tsj}; the sheet id is the key of the {@code .tsj}.
     */
    @Test
    void testExternalTileset()
    {
        final ResourceKey tsj = new ResourceKey("tilesets/ground.tsj");
        provider.put(tsj,
                     TiledJson.utf8("{\"type\": \"tileset\", \"version\": \"1.10\", "
                                    + TiledJson.EMBEDDED.substring(TiledJson.EMBEDDED.indexOf("\"name\""))
                                                        .replace("\"tiles.png\"", "\"../images/./tiles.png\"")));
        provider.put(new ResourceKey("images/tiles.png"), png(3 * TILE, 2 * TILE));
        final String json = TiledJson.map(TiledJson.LAYER.replace("DATA", TiledJson.DATA),
                                          "{\"firstgid\": 1, \"source\": \"../tilesets/ground.tsj\"}");

        final TileMap map = load(json);

        assertDefaultCells(map);
        assertEquals(tsj, map.getTileset().getId());
        assertTrue(group.has(tsj));
        assertEquals(0, provider.getUnclosed());
        map.close();
    }

    /**
     * A missing {@code .tsj} file is the resource exception {@code MISSING} of its key; nothing is left.
     */
    @Test
    void testMissingTileset()
    {
        provider.put(MAP,
                     TiledJson.utf8(TiledJson.map(TiledJson.LAYER.replace("DATA", TiledJson.DATA),
                                                  "{\"firstgid\": 1, \"source\": \"ground.tsj\"}")));

        final ResourceException exception = assertThrows(ResourceException.class, () -> loader.load(group, MAP));

        assertEquals(new ResourceKey("maps/ground.tsj"), exception.getKey());
        assertEquals(ResourceException.Reason.MISSING, exception.getReason());
        assertEquals(0, group.size());
    }

    /**
     * Object, image and group layers are ignored, with a tile layer inside a group.
     */
    @Test
    void testIgnoredLayers()
    {
        final String layers = """
            {"id": 2, "name": "objects", "type": "objectgroup", "draworder": "topdown", "objects": []},
            LAYER,
            {"id": 3, "name": "sky", "type": "imagelayer", "image": "sky.png"},
            {"id": 4, "name": "group", "type": "group", "layers": [LAYER]}
            """.replace("LAYER", TiledJson.LAYER.replace("DATA", TiledJson.DATA));

        final TileMap map = load(TiledJson.map(layers, TiledJson.EMBEDDED));

        assertDefaultCells(map);
        map.close();
    }

    /**
     * The margin and the spacing of the tileset are the ones of the sheet.
     */
    @Test
    void testMarginAndSpacing()
    {
        provider.put(IMAGE, png(2 + 3 * TILE + 2 * 2, 2 + 2 * TILE + 2));
        final String json = TiledJson.map(TiledJson.LAYER.replace("DATA", TiledJson.DATA),
                                          TiledJson.EMBEDDED.replace("\"margin\": 0, \"spacing\": 0",
                                                                     "\"margin\": 1, \"spacing\": 2"));

        final TileMap map = load(json);

        final SpriteSheet sheet = map.getTileset().getSheet();
        assertEquals(1, sheet.getMargin());
        assertEquals(2, sheet.getSpacing());
        assertEquals(1 + TILE + 2, sheet.getCellX(1));
        map.close();
    }

    /**
     * A tile count that does not fill the last row of the grid: the map accepts the cells of the sheet (ADR-0086), the
     * loader refuses a global tile id beyond the tile count of the file.
     */
    @Test
    void testPartialLastRow()
    {
        final String tileset = TiledJson.EMBEDDED.replace("\"tilecount\": 6", "\"tilecount\": 5");

        final TileMap map = load(TiledJson.map(TiledJson.LAYER.replace("DATA", "\"data\": [1, 2, 0, 0, 3, 5]"),
                                               tileset));
        assertEquals(6, map.getTileset().getTileCount());
        map.close();
        group.release();
        group = new SheetGroup(cache);

        assertRefused(TiledJson.map(TiledJson.LAYER.replace("DATA", TiledJson.DATA), tileset),
                      "Tile outside the tileset: gid 6 at cell 5");
    }

    /**
     * A sheet already in the group under the tileset id is used as is; a sheet of another tile size is refused.
     */
    @Test
    void testSheetInGroup()
    {
        final SpriteSheet sheet = group.add(MAP, IMAGE, new SheetGrid(TILE, TILE));

        final TileMap map = load(TiledJson.map());

        assertSame(sheet, map.getTileset().getSheet());
        assertEquals(1, group.size());
        map.close();

        final SheetGroup other = new SheetGroup(cache);
        other.add(MAP, IMAGE, new SheetGrid(TILE / 2, TILE / 2));
        provider.put(MAP, TiledJson.utf8(TiledJson.map()));
        final DefinitionException exception = assertThrows(DefinitionException.class, () -> loader.load(other, MAP));
        assertTrue(exception.getMessage().startsWith("Tileset differs from the sheet of the group: maps/level.tmj"),
                   exception.getMessage());
        other.release();
    }

    /**
     * A frame sheet in the group under the tileset id, its cells of the size and the number of the tiles, is refused
     * with a located error: a tileset is a grid. Nothing else enters the group.
     */
    @Test
    void testFrameSheetInGroup()
    {
        final SheetFrame frame = new SheetFrame(0, 0, TILE, TILE);
        group.add(MAP, IMAGE, new SheetFrames(TILE, TILE, Collections.nCopies(6, frame)));
        provider.put(MAP, TiledJson.utf8(TiledJson.map()));

        final DefinitionException exception = assertThrows(DefinitionException.class, () -> loader.load(group, MAP));

        assertTrue(exception.getMessage().startsWith("Tileset differs from the sheet of the group: maps/level.tmj"),
                   exception.getMessage());
        assertEquals("$.tilesets[0].tilecount", exception.getPath());
        assertEquals(1, group.size());
    }

    /**
     * Other orientations are refused.
     *
     * @param orientation The orientation.
     */
    @ParameterizedTest
    @ValueSource(strings =
    {
        "isometric", "staggered", "hexagonal"
    })
    void testOrientation(String orientation)
    {
        assertRefused(TiledJson.mapWith("\"orthogonal\"", '"' + orientation + '"'),
                      "Unsupported orientation: " + orientation);
    }

    /**
     * Infinite maps are refused.
     */
    @Test
    void testInfinite()
    {
        assertRefused(TiledJson.mapWith("\"infinite\": false", "\"infinite\": true"),
                      "Infinite maps are not supported");
    }

    /**
     * Several tile layers are refused, at the second one; no tile layer is refused.
     */
    @Test
    void testTileLayerCount()
    {
        final String layer = TiledJson.LAYER.replace("DATA", TiledJson.DATA);

        final DefinitionException exception = assertRefused(TiledJson.map(layer + ", " + layer, TiledJson.EMBEDDED),
                                                            "Several tile layers are not supported");
        assertEquals("$.layers[1].type", exception.getPath());
        assertRefused(TiledJson.map("{\"type\": \"objectgroup\"}", TiledJson.EMBEDDED), "No tile layer");
        assertRefused(TiledJson.map("", TiledJson.EMBEDDED), "No tile layer");
    }

    /**
     * An unknown layer type is refused.
     */
    @Test
    void testUnknownLayer()
    {
        assertRefused(TiledJson.map(TiledJson.LAYER.replace("DATA", TiledJson.DATA) + ", {\"type\": \"terrain\"}",
                                    TiledJson.EMBEDDED),
                      "Unknown layer type: terrain");
    }

    /**
     * A map without tileset is refused; several tilesets are tested by {@link TiledTilesetsTest}.
     */
    @Test
    void testTilesetCount()
    {
        assertRefused(TiledJson.map(TiledJson.LAYER.replace("DATA", TiledJson.DATA), ""), "No tileset");
    }

    /**
     * The flip flags give the orientation of the cell, in a JSON array and in base64 data (REQ-MAP-012, ADR-0229): bit
     * 31 the horizontal flip, bit 30 the vertical one, bit 29 the diagonal one, in any combination; the tile is the id
     * without its flags.
     *
     * @param flags The flags, bits 31 to 29.
     * @param orientation The expected orientation.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "0, 0", "2147483648, 1", "1073741824, 2", "536870912, 4", "3221225472, 3", "1610612736, 6", "2684354560, 5",
        "3758096384, 7"
    })
    void testFlags(long flags, int orientation)
    {
        final long gid = flags | 2L;

        final TileMap array = load(TiledJson.withData("\"data\": [1, " + gid + ", 0, 0, 3, 6]"));

        assertEquals(1, array.get(1, 1));
        assertEquals(orientation, array.getOrientation(1, 1));
        assertEquals(TileOrientation.NONE, array.getOrientation(0, 1));
        assertEquals(TileOrientation.NONE, array.getOrientation(2, 1));
        array.close();

        final long[] gids = TiledJson.GIDS.clone();
        gids[4] = gid;
        final TileMap base64 = load(TiledJson.withData(TiledJson.base64(TiledJson.bytes(gids), null)));

        assertEquals(1, base64.get(1, 0));
        assertEquals(orientation, base64.getOrientation(1, 0));
        assertEquals(TileOrientation.NONE, base64.getOrientation(2, 0));
        base64.close();
    }

    /**
     * The hexagonal rotation flag (bit 28) stays refused, alone or with the flip flags, in a JSON array and in base64
     * data.
     *
     * @param flags The flags.
     */
    @ParameterizedTest
    @ValueSource(longs =
    {
        0x1000_0000L, 0xF000_0000L
    })
    void testHexagonalFlag(long flags)
    {
        final long gid = flags | 2L;

        assertRefused(TiledJson.withData("\"data\": [1, " + gid + ", 0, 0, 3, 6]"),
                      "Hexagonal rotation flag is not supported: gid " + gid + " at cell 1");
        final long[] gids = TiledJson.GIDS.clone();
        gids[4] = gid;
        assertRefused(TiledJson.withData(TiledJson.base64(TiledJson.bytes(gids), null)),
                      "Hexagonal rotation flag is not supported: gid " + gid + " at cell 4");
    }

    /**
     * On a map whose tiles are not square, the diagonal flag is refused, located at the value, and the other flags are
     * read.
     */
    @Test
    void testDiagonalFlagNotSquare()
    {
        final long diagonal = 0x2000_0000L | 2L;
        final String refused = TiledJson.map(TiledJson.LAYER.replace("DATA", "\"data\": [1, " + diagonal + ", 0, 0, 3, 6]"),
                                             TiledJson.EMBEDDED)
                                        .replace("\"tileheight\": 16", "\"tileheight\": 8");

        final DefinitionException exception = assertRefused(refused,
                                                            "Diagonal flip of tiles that are not square: gid "
                                                                     + diagonal
                                                                     + " at cell 1");
        assertEquals("$.layers[0].data[1]", exception.getPath());

        final long flips = 0xC000_0000L | 2L;
        final String accepted = TiledJson.map(TiledJson.LAYER.replace("DATA", "\"data\": [1, " + flips + ", 0, 0, 3, 6]"),
                                              TiledJson.EMBEDDED)
                                         .replace("\"tileheight\": 16", "\"tileheight\": 8");
        provider.put(MAP, TiledJson.utf8(accepted));
        final TileMap map = loader.load(group, MAP);

        assertEquals(TileOrientation.ROTATE_180, map.getOrientation(1, 1));
        assertEquals(8, map.getTileHeight());
        map.close();
    }

    /**
     * A flip flag on an empty cell (a global tile id of {@code 0} with flags) is refused.
     */
    @Test
    void testFlagOnEmptyCell()
    {
        assertRefused(TiledJson.withData("\"data\": [1, 2147483648, 0, 0, 3, 6]"),
                      "Flip flags on an empty cell: gid 2147483648 at cell 1");
    }

    /**
     * Each layer of {@link TiledMapLoader#loadLayers(SheetGroup, ResourceKey)} reads its flip flags.
     */
    @Test
    void testFlagsOfLayers()
    {
        final String first = TiledJson.LAYER.replace("DATA", "\"data\": [1, " + (0x8000_0000L | 2L) + ", 0, 0, 3, 6]");
        final String second = TiledJson.LAYER.replace("\"id\": 1", "\"id\": 2")
                                             .replace("ground", "decor")
                                             .replace("DATA", "\"data\": [0, 0, " + (0x6000_0000L | 4L) + ", 0, 0, 0]");
        provider.put(MAP, TiledJson.utf8(TiledJson.map(first + ", " + second, TiledJson.EMBEDDED)));

        final TiledLayers layers = loader.loadLayers(group, MAP);

        assertEquals(TileOrientation.FLIP_HORIZONTAL, layers.layers().getMaps().get(0).getOrientation(1, 1));
        assertEquals(3, layers.layers().getMaps().get(1).get(2, 1));
        assertEquals(TileOrientation.ROTATE_90, layers.layers().getMaps().get(1).getOrientation(2, 1));
        layers.layers().close();
    }

    /**
     * Global tile ids outside the tileset or outside 32 bits are refused, located at the value.
     *
     * @param gid The id.
     * @param message The start of the message.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "7, Tile outside the tileset: gid 7", "-1, Invalid tile id: -1", "4294967296, Invalid tile id: 4294967296",
        "2.5, Expected an integer"
    })
    void testInvalidGid(String gid, String message)
    {
        final DefinitionException exception = assertRefused(TiledJson.withData("\"data\": [1, 2, 0, 0, 3, " + gid + "]"),
                                                            message);

        assertEquals("$.layers[0].data[5]", exception.getPath());
    }

    /**
     * A non-zero global tile id below the first one of the tileset is refused.
     */
    @Test
    void testGidBelowFirst()
    {
        assertRefused(TiledJson.map(TiledJson.LAYER.replace("DATA", TiledJson.DATA),
                                    TiledJson.EMBEDDED.replace("\"firstgid\": 1", "\"firstgid\": 2")),
                      "Tile outside the tileset: gid 1 at cell 0");
    }

    /**
     * Unsupported compressions and encodings, and a compression without base64, are refused.
     *
     * @param data The data fields.
     * @param message The start of the message.
     */
    @ParameterizedTest
    @CsvSource(delimiter = '|', value =
    {
        "\"encoding\": \"base64\", \"compression\": \"zstd\", \"data\": \"AAAA\"|Unsupported compression: zstd",
        "\"encoding\": \"base64\", \"compression\": \"lz4\", \"data\": \"AAAA\"|Unsupported compression: lz4",
        "\"encoding\": \"xml\", \"data\": \"\"|Unsupported encoding: xml",
        "\"compression\": \"zlib\", \"data\": [1, 2, 0, 0, 3, 6]|Compression needs the base64 encoding: zlib",
        "\"encoding\": \"base64\", \"data\": [1, 2, 0, 0, 3, 6]|Expected a string",
        "\"data\": \"AQAAAA==\"|Expected an array"
    })
    void testEncoding(String data, String message)
    {
        assertRefused(TiledJson.withData(data), message);
    }

    /**
     * A number of cells other than {@code width * height} is refused, in a JSON array and in base64 data.
     */
    @Test
    void testCellCount()
    {
        assertRefused(TiledJson.withData("\"data\": [1, 2, 0, 0, 3]"), "Wrong number of cells: 5, expected 6");
        assertRefused(TiledJson.withData(TiledJson.base64(TiledJson.bytes(1L, 2L, 0L, 0L, 3L), null)),
                      "Layer data shorter than 6 cells");
        assertRefused(TiledJson.withData(TiledJson.base64(TiledJson.bytes(1L, 2L, 0L, 0L, 3L, 6L, 1L), null)),
                      "Layer data longer than 6 cells");
        assertRefused(TiledJson.withData(TiledJson.base64(Arrays.copyOf(TiledJson.bytes(TiledJson.GIDS), 23), null)),
                      "Layer data shorter than 6 cells");
        assertRefused(TiledJson.withData(TiledJson.base64(TiledJson.zlib(TiledJson.bytes(1L, 2L)), "zlib")),
                      "Layer data shorter than 6 cells");
        assertRefused(TiledJson.withData(TiledJson.base64(TiledJson.gzip(TiledJson.bytes(new long[7])), "gzip")),
                      "Layer data longer than 6 cells");
    }

    /**
     * Invalid base64 text is refused.
     *
     * @param text The text.
     * @param message The start of the message.
     */
    @ParameterizedTest
    @CsvSource(delimiter = '|', value =
    {
        "AAAAA|Invalid base64 data: length not a multiple of 4: 5", "AA*A|Invalid base64 data: invalid character at 2",
        "AAAA AAA|Invalid base64 data: invalid character at 4", "A===|Invalid base64 data: invalid character at 1"
    })
    void testInvalidBase64(String text, String message)
    {
        assertRefused(TiledJson.withData("\"encoding\": \"base64\", \"data\": \"" + text + "\""), message);
    }

    /**
     * Corrupt or truncated zlib and gzip data are refused.
     */
    @Test
    void testCorruptCompression()
    {
        final byte[] bytes = TiledJson.bytes(TiledJson.GIDS);
        final byte[] zlib = TiledJson.zlib(bytes);
        final byte[] gzip = TiledJson.gzip(bytes);
        final byte[] garbage =
        {
            1, 2, 3, 4, 5, 6, 7, 8
        };

        assertRefused(TiledJson.withData(TiledJson.base64(garbage, "zlib")), "Invalid zlib data: ");
        assertRefused(TiledJson.withData(TiledJson.base64(Arrays.copyOf(zlib, zlib.length - 6), "zlib")),
                      "Invalid zlib data: ");
        assertRefused(TiledJson.withData(TiledJson.base64(garbage, "gzip")), "Invalid gzip data: ");
        assertRefused(TiledJson.withData(TiledJson.base64(Arrays.copyOf(gzip, gzip.length - 4), "gzip")),
                      "Invalid gzip data: ");
        assertRefused(TiledJson.withData(TiledJson.base64(TiledJson.zlib(new byte[0]), "zlib")),
                      "Layer data shorter than 6 cells");
        final byte[] checksum = zlib.clone();
        checksum[checksum.length - 1] ^= 1;
        assertRefused(TiledJson.withData(TiledJson.base64(checksum, "zlib")), "Invalid zlib data: ");
    }

    /**
     * A layer of another size than the map is refused.
     */
    @Test
    void testLayerSize()
    {
        assertRefused(TiledJson.map(TiledJson.LAYER.replace("\"width\": 3", "\"width\": 4")
                                                   .replace("DATA", TiledJson.DATA),
                                    TiledJson.EMBEDDED),
                      "Layer size differs from the map: 4, map 3");
        assertRefused(TiledJson.map(TiledJson.LAYER.replace("\"height\": 2", "\"height\": 1")
                                                   .replace("DATA", TiledJson.DATA),
                                    TiledJson.EMBEDDED),
                      "Layer size differs from the map: 1, map 2");
    }

    /**
     * A layer without its size takes the one of the map.
     */
    @Test
    void testLayerWithoutSize()
    {
        final TileMap map = load(TiledJson.map(TiledJson.LAYER.replace("\"width\": 3, \"height\": 2, ", "")
                                                              .replace("DATA", TiledJson.DATA),
                                               TiledJson.EMBEDDED));

        assertDefaultCells(map);
        map.close();
    }

    /**
     * A tileset of another tile size than the map is refused.
     */
    @Test
    void testTileSize()
    {
        assertRefused(TiledJson.mapWith("\"tilewidth\": 16, \"tileheight\": 16, \"columns\"",
                                        "\"tilewidth\": 8, \"tileheight\": 16, \"columns\""),
                      "Tile size differs from the map: 8x16, map 16x16");
    }

    /**
     * A tileset without an image, an image collection, is refused.
     */
    @Test
    void testImageCollection()
    {
        assertRefused(TiledJson.mapWith("\"image\": \"tiles.png\", ", ""),
                      "Tileset without an image: image collections are not supported");
    }

    /**
     * Paths above the root of the resources, absolute or with an empty segment, are refused.
     *
     * @param path The image path.
     */
    @ParameterizedTest
    @ValueSource(strings =
    {
        "../../tiles.png", "/tiles.png", "images//tiles.png", "", ".", "images\\\\tiles.png"
    })
    void testInvalidPath(String path)
    {
        assertRefused(TiledJson.mapWith("\"tiles.png\"", '"' + path + '"'), "Invalid path: ");
    }

    /**
     * A map of more than {@link TileMap#MAX_CELLS} cells is refused before any allocation.
     *
     * @param width The width in tiles.
     * @param height The height in tiles.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "65536, 65536", "8192, 8193", "1, 67108865"
    })
    void testTooManyCells(int width, int height)
    {
        assertRefused(sized(TiledJson.map(), width, height), "Too many cells: " + width + 'x' + height);
    }

    /**
     * A tileset file that asks for more than 2^20 tiles is refused at its count, before the memory of its tiles.
     *
     * @param count The number of tiles.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        1_048_577, 268_435_457
    })
    void testTooManyTiles(int count)
    {
        final String json = TiledJson.mapWith("\"tilecount\": 6", "\"tilecount\": " + count);

        final DefinitionException exception = assertRefused(json, "Too many tiles: " + count);

        assertEquals("$.tilesets[0].tilecount", exception.getPath());
    }

    /**
     * A tileset file may ask for 2^20 tiles: the mistake found is the next one, the number of columns, read before
     * the tiles are made.
     */
    @Test
    void testMostTiles()
    {
        final String json = TiledJson.mapWith("\"columns\": 3, \"tilecount\": 6",
                                              "\"columns\": 0, \"tilecount\": 1048576");

        final DefinitionException exception = assertRefused(json, "Not positive: 0");

        assertEquals("$.tilesets[0].columns", exception.getPath());
    }

    /**
     * The number of cells of the data is compared with the size of the map before the cells are allocated: a small file
     * with a wrong size of {@link TileMap#MAX_CELLS} cells is refused without the memory of its cells.
     *
     * @param data The data fields.
     * @param message The start of the message.
     */
    @ParameterizedTest
    @CsvSource(delimiter = '|', value =
    {
        "\"data\": [1, 2, 0, 0, 3, 6]|Wrong number of cells: 6, expected 67108864",
        "\"encoding\": \"base64\", \"data\": \"AQAAAA==\"|Layer data shorter than 67108864 cells",
        "\"encoding\": \"base64\", \"compression\": \"zlib\", \"data\": \"eJxjZGBgAAAACAAC\"|Layer data shorter than 6"
    })
    void testWrongSizeAllocatesNoCells(String data, String message)
    {
        final int side = 8192;
        final String json = sized(TiledJson.withData(data), side, side);

        assertRefused(json, message);

        final long tolerance = 1L << 20;
        final long allocated = AllocationMeasure.steadyState(() -> assertThrows(DefinitionException.class,
                                                                                () -> loader.load(group, MAP)),
                                                             tolerance);
        assertTrue(allocated < tolerance, String.valueOf(allocated));
    }

    /**
     * Invalid sizes and values of the map and the tileset are refused.
     *
     * @param from The text replaced.
     * @param to The replacement.
     * @param message The start of the message.
     */
    @ParameterizedTest
    @CsvSource(delimiter = '|', value =
    {
        "\"width\": 3,\\n  \"height\"|\"width\": 0,\\n  \"height\"|Not positive: 0",
        "\"tilewidth\": 16,\\n|\"tilewidth\": -16,\\n|Not positive: -16", "\"columns\": 3|\"columns\": 0|Not positive: 0",
        "\"margin\": 0|\"margin\": -1|Negative: -1", "\"firstgid\": 1|\"firstgid\": 0|Not positive: 0",
        "\"orientation\": \"orthogonal\",|\"orientation\": 1,|Expected a string",
        "\"layers\": [|\"nolayers\": [|Missing value"
    })
    void testInvalidValues(String from, String to, String message)
    {
        assertRefused(TiledJson.mapWith(from.replace("\\n", "\n"), to.replace("\\n", "\n")), message);
    }

    /**
     * A grid that does not fit the image is refused.
     */
    @Test
    void testGridOutsideImage()
    {
        assertRefused(TiledJson.mapWith("\"columns\": 3, \"tilecount\": 6", "\"columns\": 4, \"tilecount\": 8"),
                      "Sheet grid outside its image: maps/level.tmj, 4 cells of 16 pixels in 48");
    }

    /**
     * Invalid JSON and a root that is not an object are refused, naming the file.
     */
    @Test
    void testInvalidJson()
    {
        assertEquals(MAP.path(), assertRefused("{\"orientation\": ", "").getSource());
        assertRefused("[1]", "Expected an object");
    }

    /**
     * A file above the document limit of the reader is refused.
     */
    @Test
    void testDocumentLimit()
    {
        loader = new TiledMapLoader(new Resources(provider), new JsonReader(64, 64, 64));

        assertRefused(TiledJson.map(), "");
    }

    /**
     * Null constructor arguments are refused.
     */
    @Test
    void testNullConstructorArguments()
    {
        final Resources resources = new Resources(provider);
        final JsonReader reader = new JsonReader();

        assertThrows(IllegalArgumentException.class, () -> new TiledMapLoader(null));
        assertThrows(IllegalArgumentException.class, () -> new TiledMapLoader(resources, null));
        assertThrows(IllegalArgumentException.class, () -> new TiledMapLoader(null, reader));
    }

    /**
     * Returns the default map whose embedded tileset has custom properties.
     *
     * @param properties The properties, comma separated.
     * @return The JSON text.
     */
    private static String withProperties(String properties)
    {
        return TiledJson.mapWith("\"spacing\": 0,", "\"spacing\": 0, \"properties\": [" + properties + "],");
    }

    /**
     * The tileset property {@code autotile}, of type {@code string} (also the default type) or {@code file}, names
     * the rules file relative to the map that holds the tileset; the rules are set on the tileset, which keeps the key
     * of their file; other properties are ignored.
     *
     * @param type The type field of the property.
     */
    @ParameterizedTest
    @ValueSource(strings =
    {
        "\"type\": \"string\", ", "\"type\": \"file\", ", ""
    })
    void testAutoTile(String type)
    {
        provider.put(new ResourceKey("maps/rules/ground.json"),
                     TiledJson.utf8("{\"format\": \"lionengine.autotile\", \"version\": 1, \"rules\": ["
                                    + "{\"neighbors\": 0, \"care\": 1, \"tile\": 4},"
                                    + "{\"neighbors\": 0, \"care\": 0, \"tile\": 5}]}"));

        final TileMap map = load(withProperties("{\"name\": \"music\", \"type\": \"int\", \"value\": 3},"
                                                + "{\"name\": \"autotile\", "
                                                + type
                                                + "\"value\": \"rules/ground.json\"}"));

        final AutoTileRules rules = map.getTileset().getAutoTileRules();
        assertEquals(2, rules.size());
        assertEquals(4, rules.getTile(0));
        assertEquals(5, rules.getTile(1));
        assertEquals(new ResourceKey("maps/rules/ground.json"), map.getTileset().getAutoTileRulesKey());
        assertEquals(0, provider.getUnclosed());
        map.close();
    }

    /**
     * Without the property {@code autotile}, the tileset has no rules and no key of a rules file.
     */
    @Test
    void testNoAutoTile()
    {
        final TileMap map = load(withProperties("{\"name\": \"other\", \"type\": \"string\", \"value\": \"x\"}"));

        assertSame(AutoTileRules.NONE, map.getTileset().getAutoTileRules());
        assertNull(map.getTileset().getAutoTileRulesKey());
        map.close();
    }

    /**
     * The property {@code autotile} of an external tileset is relative to the {@code .tsj} file.
     */
    @Test
    void testAutoTileExternal()
    {
        final ResourceKey tsj = new ResourceKey("tilesets/ground.tsj");
        final String tileset = TiledJson.EMBEDDED.substring(TiledJson.EMBEDDED.indexOf("\"name\""))
                                                 .replace("\"tiles.png\"", "\"../maps/tiles.png\"")
                                                 .replace("\"spacing\": 0,",
                                                          "\"spacing\": 0, \"properties\": [{\"name\": \"autotile\", "
                                                                        + "\"type\": \"file\", "
                                                                        + "\"value\": \"../rules/ground.json\"}],");
        provider.put(tsj, TiledJson.utf8("{\"type\": \"tileset\", \"version\": \"1.10\", " + tileset));
        provider.put(new ResourceKey("rules/ground.json"),
                     TiledJson.utf8("{\"format\": \"lionengine.autotile\", \"version\": 1, \"rules\": ["
                                    + "{\"neighbors\": 0, \"care\": 0, \"tile\": 3}]}"));

        final TileMap map = load(TiledJson.map(TiledJson.LAYER.replace("DATA", TiledJson.DATA),
                                               "{\"firstgid\": 1, \"source\": \"../tilesets/ground.tsj\"}"));

        assertEquals(3, map.getTileset().getAutoTileRules().getTile(0));
        assertEquals(new ResourceKey("rules/ground.json"), map.getTileset().getAutoTileRulesKey());
        map.close();
    }

    /**
     * A missing rules file is the resource exception {@code MISSING} of its key; nothing is left.
     */
    @Test
    void testAutoTileMissing()
    {
        provider.put(MAP,
                     TiledJson.utf8(withProperties("{\"name\": \"autotile\", \"type\": \"string\", "
                                                   + "\"value\": \"ground.json\"}")));

        final ResourceException exception = assertThrows(ResourceException.class, () -> loader.load(group, MAP));

        assertEquals(new ResourceKey("maps/ground.json"), exception.getKey());
        assertEquals(ResourceException.Reason.MISSING, exception.getReason());
        assertEquals(0, group.size());
        assertEquals(0, cache.size());
    }

    /**
     * An invalid rules file, a tile beyond the {@code tilecount} of the tileset, another property type, a path out of
     * the root, a value that is not a string and properties that are not objects are refused; nothing is left.
     *
     * @param property The property, {@code RULES} replaced by a valid property naming {@code maps/ground.json}.
     * @param rules The rules file.
     * @param message The start of the message.
     */
    @ParameterizedTest
    @CsvSource(delimiter = '|', value =
    {
        "RULES|{\"format\": \"lionengine.autotile\", \"version\": 3, \"rules\": []}|Unsupported version 3",
        "RULES|{\"format\": \"lionengine.autotile\", \"version\": 1, \"rules\": "
        + "[{\"neighbors\": 0, \"care\": 0, \"tile\": 6}]}|Tile outside the tileset: 6",
        "{\"name\": \"autotile\", \"type\": \"int\", \"value\": 3}|{}|Property autotile neither",
        "{\"name\": \"autotile\", \"value\": \"../../x.json\"}|{}|Invalid path",
        "{\"name\": \"autotile\", \"value\": 3}|{}|Expected",
        "{\"name\": 3, \"value\": \"x\"}|{}|Expected",
        "3|{}|Expected"
    })
    void testAutoTileRefused(String property, String rules, String message)
    {
        provider.put(new ResourceKey("maps/ground.json"), TiledJson.utf8(rules));

        assertRefused(withProperties(property.replace("RULES",
                                                      "{\"name\": \"autotile\", \"value\": \"ground.json\"}")),
                      message);
    }

    /**
     * Returns the default map with other per-tile data in its tileset.
     *
     * @param tiles The {@code tiles} field and its value, or an empty text for none.
     * @return The JSON text.
     */
    private static String withTiles(String tiles)
    {
        final String text = TiledJson.map();
        final int start = text.indexOf("\"tiles\": [");
        final int end = text.indexOf("]}]}", start) + "]}]".length();
        final String replaced = text.substring(0, start) + tiles + text.substring(end);
        return tiles.isEmpty() ? replaced.replace("\"spacing\": 0,\n", "\"spacing\": 0\n") : replaced;
    }

    /**
     * The tile property {@code collision} of {@link TiledJson#EMBEDDED} makes the tile {@code 0} solid and only it;
     * the shape query of the map finds the one cell holding it, in the top row after the row flip (REQ-MAP-008).
     */
    @Test
    void testCollision()
    {
        final TileMap map = load(TiledJson.map());
        final Tileset tileset = map.getTileset();

        assertSame(TileCollision.SOLID, tileset.getCollision(0));
        for (int tile = 1; tile < tileset.getTileCount(); tile++)
        {
            assertSame(TileCollision.EMPTY, tileset.getCollision(tile));
        }
        final Box[] results =
        {
            new Box(), new Box()
        };
        assertEquals(1, map.query(new Box(1.5, 1.0, 3.0, 2.0), results));
        assertEquals(0.5, results[0].getX());
        assertEquals(1.5, results[0].getY());
        map.close();
    }

    /**
     * The values {@code solid}, {@code one-way} and {@code empty}, with the type {@code string} or no type; other
     * properties and tile fields are ignored; for a property given twice the first is read; a tile without the
     * property, without properties, or absent from {@code tiles}, and a tileset without {@code tiles}, are empty
     * (REQ-MAP-008, REQ-MAP-009).
     *
     * @param tiles The {@code tiles} field.
     * @param solids The solid tiles, as a text of the tile digits.
     * @param platforms The one-way tiles, as a text of the tile digits.
     */
    @ParameterizedTest
    @CsvSource(delimiter = '|', value =
    {
        "\"tiles\": [{\"id\": 2, \"properties\": [{\"name\": \"collision\", \"value\": \"solid\"}]},"
        + "{\"id\": 0, \"properties\": [{\"name\": \"collision\", \"type\": \"string\", \"value\": \"empty\"}]}]|2|''",
        "\"tiles\": [{\"id\": 3, \"properties\": [{\"name\": \"collision\", \"value\": \"one-way\"}]},"
        + "{\"id\": 1, \"properties\": [{\"name\": \"collision\", \"value\": \"solid\"}]}]|1|3",
        "\"tiles\": [{\"id\": 5, \"type\": \"wall\", \"probability\": 0.5, \"animation\": [], \"properties\": ["
        + "{\"name\": \"sound\", \"type\": \"int\", \"value\": 3},"
        + "{\"name\": \"collision\", \"value\": \"solid\"},"
        + "{\"name\": \"collision\", \"value\": \"empty\"}]}]|5|''",
        "\"tiles\": [{\"id\": 1}, {\"id\": 3, \"properties\": []},"
        + "{\"id\": 4, \"properties\": [{\"name\": \"other\", \"value\": \"solid\"}]}]|''|''",
        "\"tiles\": []|''|''",
        "''|''|''"
    })
    void testCollisionValues(String tiles, String solids, String platforms)
    {
        final TileMap map = load(withTiles(tiles));
        final Tileset tileset = map.getTileset();

        for (int tile = 0; tile < tileset.getTileCount(); tile++)
        {
            final TileCollision expected;
            if (solids.indexOf('0' + tile) >= 0)
            {
                expected = TileCollision.SOLID;
            }
            else
            {
                expected = platforms.indexOf('0' + tile) >= 0 ? TileCollision.ONE_WAY : TileCollision.EMPTY;
            }
            assertSame(expected, tileset.getCollision(tile), "Tile " + tile);
        }
        map.close();
    }

    /**
     * A {@code tiles} field that is not an array of objects, an id missing, not an integer, outside {@code tilecount}
     * or given twice, properties that are not an array of objects, a property {@code collision} of another type, of
     * another value or not a string are refused; nothing is left.
     *
     * @param tiles The {@code tiles} field.
     * @param message The start of the message.
     */
    @ParameterizedTest
    @CsvSource(delimiter = '|', value =
    {
        "\"tiles\": 3|Expected",
        "\"tiles\": [3]|Expected",
        "\"tiles\": [{\"properties\": []}]|Missing value",
        "\"tiles\": [{\"id\": \"0\"}]|Expected",
        "\"tiles\": [{\"id\": -1}]|Tile id outside the tileset: -1 (tiles: 6)",
        "\"tiles\": [{\"id\": 6}]|Tile id outside the tileset: 6 (tiles: 6)",
        "\"tiles\": [{\"id\": 1}, {\"id\": 1}]|Tile id given twice: 1",
        "\"tiles\": [{\"id\": 1, \"properties\": 3}]|Expected",
        "\"tiles\": [{\"id\": 1, \"properties\": [3]}]|Expected",
        "\"tiles\": [{\"id\": 1, \"properties\": [{\"name\": \"collision\", \"type\": \"file\", "
        + "\"value\": \"solid\"}]}]|Property collision not a string: file",
        "\"tiles\": [{\"id\": 1, \"properties\": [{\"name\": \"collision\", \"value\": \"one_way\"}]}]"
        + "|Collision neither empty, solid, one-way nor slope: one_way",
        "\"tiles\": [{\"id\": 1, \"properties\": [{\"name\": \"collision\", \"value\": \"SOLID\"}]}]"
        + "|Collision neither empty, solid, one-way nor slope: SOLID",
        "\"tiles\": [{\"id\": 1, \"properties\": [{\"name\": \"collision\", \"value\": true}]}]|Expected",
        "\"tiles\": [{\"id\": 1, \"properties\": [{\"name\": \"collision\"}]}]|Missing value"
    })
    void testCollisionRefused(String tiles, String message)
    {
        assertRefused(withTiles(tiles), message);
    }

    /**
     * The array {@code animation} of a tile entry gives the frames of the tile, each {@code duration} in milliseconds
     * read as seconds, looping; the cells of the tile show the first frame until the map is updated; an empty array and
     * a tile without entry give no animation (REQ-MAP-013, ADR-0229, ADR-0236).
     */
    @Test
    void testAnimation()
    {
        final TileMap map = load(withTiles("\"tiles\": [{\"id\": 2, \"animation\": [{\"tileid\": 3, \"duration\": 100},"
                                           + "{\"tileid\": 5, \"duration\": 250}, {\"tileid\": 2, \"duration\": 1}]},"
                                           + "{\"id\": 4, \"type\": \"water\", \"animation\": []}]"));
        final Tileset tileset = map.getTileset();
        final Animation animation = tileset.getAnimation(2);

        assertEquals(3, animation.getFrameCount());
        assertEquals(3, animation.getFrame(0));
        assertEquals(5, animation.getFrame(1));
        assertEquals(2, animation.getFrame(2));
        assertEquals(0.1, animation.getFrameDuration(0));
        assertEquals(0.25, animation.getFrameDuration(1));
        assertEquals(0.001, animation.getFrameDuration(2));
        assertSame(AnimationLoop.LOOP, animation.getLoop());
        for (int tile = 0; tile < tileset.getTileCount(); tile++)
        {
            if (tile != 2)
            {
                assertNull(tileset.getAnimation(tile), "Tile " + tile);
            }
        }
        final SpriteSheet sheet = tileset.getSheet();
        final CommandBuffer commands = new CommandBuffer(TILE, TILE, 1);
        map.setRenderMargin(0);
        map.render(commands, TILE, 0, TILE, TILE);
        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        assertEquals(sheet.getCellX(3), command.getSourceX());
        map.update(0.1);
        commands.clear();
        map.render(commands, TILE, 0, TILE, TILE);
        commands.readEntry(0, command);
        assertEquals(sheet.getCellX(5), command.getSourceX());
        assertEquals(sheet.getCellY(5), command.getSourceY());
        assertEquals(2, map.get(1, 0));
        map.close();
    }

    /**
     * An {@code animation} field that is not an array of objects, a frame whose {@code tileid} or {@code duration} is
     * missing or not an integer, a {@code tileid} outside {@code tilecount} and a {@code duration} that is not positive
     * are refused at their place in the file, before the sheet enters the group (REQ-MAP-013, ADR-0236).
     *
     * @param animation The {@code animation} field of the tile {@code 1}, the only entry of {@code tiles}.
     * @param message The start of the message.
     * @param path The place of the error, after {@code $.tilesets[0].tiles[0].animation}.
     */
    @ParameterizedTest
    @CsvSource(delimiter = '|', value =
    {
        "3|Expected|''",
        "[3]|Expected|[0]",
        "[{\"duration\": 100}]|Missing value|[0]",
        "[{\"tileid\": 1}]|Missing value|[0]",
        "[{\"tileid\": \"1\", \"duration\": 100}]|Expected|[0].tileid",
        "[{\"tileid\": 0.5, \"duration\": 100}]|Expected|[0].tileid",
        "[{\"tileid\": 1, \"duration\": 100}, {\"tileid\": 6, \"duration\": 100}]"
        + "|Animation frame outside the tileset: 6 (tiles: 6)|[1].tileid",
        "[{\"tileid\": -1, \"duration\": 100}]|Animation frame outside the tileset: -1 (tiles: 6)|[0].tileid",
        "[{\"tileid\": 1, \"duration\": 100}, {\"tileid\": 2, \"duration\": 0}]"
        + "|Animation frame duration not positive: 0|[1].duration",
        "[{\"tileid\": 1, \"duration\": -20}]|Animation frame duration not positive: -20|[0].duration",
        "[{\"tileid\": 1, \"duration\": 100.5}]|Expected|[0].duration",
        "[{\"tileid\": 1, \"duration\": \"100\"}]|Expected|[0].duration",
        "[{\"tileid\": 1, \"duration\": 3000000000}]|Integer outside the int range|[0].duration"
    })
    void testAnimationRefused(String animation, String message, String path)
    {
        final String tiles = "\"tiles\": [{\"id\": 1, \"animation\": " + animation + "}]";

        final DefinitionException exception = assertRefused(withTiles(tiles), message);

        assertEquals("$.tilesets[0].tiles[0].animation" + path, exception.getPath());
    }

    /**
     * The collision {@code slope} with the heights {@code slope-left} and {@code slope-right}, of type {@code float}
     * or {@code int}, in any order, makes the tile a slope found by the slope query; on a tile that is not a slope the
     * heights are ignored (REQ-MAP-014, ADR-0229, ADR-0240).
     */
    @Test
    void testSlope()
    {
        final TileMap map = load(withTiles("\"tiles\": [{\"id\": 2, \"properties\": ["
                                           + "{\"name\": \"collision\", \"value\": \"slope\"},"
                                           + "{\"name\": \"slope-left\", \"type\": \"float\", \"value\": 0},"
                                           + "{\"name\": \"slope-right\", \"type\": \"float\", \"value\": 0.5}]},"
                                           + "{\"id\": 5, \"properties\": ["
                                           + "{\"name\": \"slope-right\", \"type\": \"int\", \"value\": 0},"
                                           + "{\"name\": \"collision\", \"type\": \"string\", \"value\": \"slope\"},"
                                           + "{\"name\": \"slope-left\", \"type\": \"int\", \"value\": 1}]},"
                                           + "{\"id\": 1, \"properties\": [{\"name\": \"collision\", \"value\": \"solid\"},"
                                           + "{\"name\": \"slope-left\", \"type\": \"float\", \"value\": 0.5}]},"
                                           + "{\"id\": 4, \"properties\": [{\"name\": \"slope-right\", \"value\": \"x\"}]}]"));
        final Tileset tileset = map.getTileset();
        final Slope[] results =
        {
            new Slope(), new Slope(), new Slope()
        };

        assertSame(TileCollision.SLOPE, tileset.getCollision(2));
        assertEquals(0.0, tileset.getSlopeLeft(2));
        assertEquals(0.5, tileset.getSlopeRight(2));
        assertSame(TileCollision.SLOPE, tileset.getCollision(5));
        assertEquals(1.0, tileset.getSlopeLeft(5));
        assertEquals(0.0, tileset.getSlopeRight(5));
        assertSame(TileCollision.SOLID, tileset.getCollision(1));
        assertEquals(0.0, tileset.getSlopeLeft(1));
        assertSame(TileCollision.EMPTY, tileset.getCollision(4));
        assertEquals(0.0, tileset.getSlopeRight(4));
        assertEquals(2, map.querySlopes(new Box(1.5, 1.0, 3.0, 2.0), results));
        assertEquals(1.5, results[0].getX());
        assertEquals(0.5, results[0].getY());
        assertEquals(0.5, results[0].getRight());
        assertEquals(2.5, results[1].getX());
        assertEquals(1.0, results[1].getLeft());
        assertEquals(1, map.query(new Box(1.5, 1.0, 3.0, 2.0), new Box[0]));
        map.close();
    }

    /**
     * A slope height missing, of another type than {@code float} or {@code int}, not a number or outside {@code [-1,
     * 2]} is refused at its place in the file, before the sheet enters the group (REQ-MAP-014, ADR-0240).
     *
     * @param heights The properties after the collision {@code slope} of the tile {@code 1}, the only entry of
     *            {@code tiles}.
     * @param message The start of the message.
     * @param path The place of the error, after {@code $.tilesets[0].tiles[0].properties}.
     */
    @ParameterizedTest
    @CsvSource(delimiter = '|', value =
    {
        "{\"name\": \"slope-right\", \"type\": \"float\", \"value\": 0.5}"
        + "|Slope tile without its property slope-left|''",
        "{\"name\": \"slope-left\", \"type\": \"float\", \"value\": 0.5}"
        + "|Slope tile without its property slope-right|''",
        "{\"name\": \"slope-left\", \"value\": 0.5}, {\"name\": \"slope-right\", \"type\": \"float\", \"value\": 0}"
        + "|Property slope-left neither a float nor an int: string|[1]",
        "{\"name\": \"slope-left\", \"type\": \"bool\", \"value\": true},"
        + "{\"name\": \"slope-right\", \"type\": \"float\", \"value\": 0}"
        + "|Property slope-left neither a float nor an int: bool|[1].type",
        "{\"name\": \"slope-left\", \"type\": \"float\", \"value\": \"0.5\"},"
        + "{\"name\": \"slope-right\", \"type\": \"float\", \"value\": 0}|Expected|[1].value",
        "{\"name\": \"slope-left\", \"type\": \"float\"}, {\"name\": \"slope-right\", \"type\": \"float\", \"value\": 0}"
        + "|Missing value|[1]",
        "{\"name\": \"slope-left\", \"type\": \"float\", \"value\": -1.5},"
        + "{\"name\": \"slope-right\", \"type\": \"float\", \"value\": 0}|Slope height not in [-1, 2]: -1.5|[1].value",
        "{\"name\": \"slope-left\", \"type\": \"float\", \"value\": 2.5},"
        + "{\"name\": \"slope-right\", \"type\": \"float\", \"value\": 0}|Slope height not in [-1, 2]: 2.5|[1].value",
        "{\"name\": \"slope-left\", \"type\": \"float\", \"value\": 0.5},"
        + "{\"name\": \"slope-right\", \"type\": \"int\", \"value\": 3}|Slope height not in [-1, 2]: 3.0|[2].value"
    })
    void testSlopeRefused(String heights, String message, String path)
    {
        final String tiles = "\"tiles\": [{\"id\": 1, \"properties\": [{\"name\": \"collision\", \"value\": \"slope\"}, "
                             + heights
                             + "]}]";

        final DefinitionException exception = assertRefused(withTiles(tiles), message);

        assertEquals("$.tilesets[0].tiles[0].properties" + path, exception.getPath());
    }
}
