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

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.PngWriter;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests of the wang sets read by {@link TiledMapLoader} through {@link TiledWangSet}: the first set of a tileset
 * without the property {@code autotile}, the set named by the property {@code autotile.wangset}, the rules file of the
 * property {@code autotile} that wins, and the refusals, located (REQ-MAP-019, REQ-MAP-018, ADR-0032, ADR-0318,
 * ADR-0319).
 */
final class TiledWangSetTest
{
    /** Key of the map. */
    private static final ResourceKey MAP = new ResourceKey("maps/level.tmj");
    /** Key of the hand-made tileset, next to the map. */
    private static final ResourceKey TILESET = new ResourceKey("maps/terrains.tsj");
    /** The hand-made tileset with wang sets, {@code wang/terrains.tsj} of the test resources. */
    private static final String TERRAINS = TiledWangRulesTest.resource("terrains.tsj");
    /** The map of 3 by 2 cells on the hand-made tileset: top row water, bottom row grass then water. */
    private static final String SHORE = TiledJson.map(TiledJson.LAYER.replace("DATA",
                                                                              "\"data\": [16, 16, 16, 1, 16, 16]"),
                                                      "{\"firstgid\": 1, \"source\": \"terrains.tsj\"}");
    /** The cells of {@link #SHORE} after the auto-tiling, {@code [ty][tx]}. */
    private static final int[][] SHAPED =
    {
        {
            0, 3, 15
        },
        {
            9, 11, 15
        }
    };
    /** The path of the wang set of the embedded tileset. */
    private static final String SET_PATH = "$.tilesets[0].wangsets[0]";
    /** Valid wang tiles of a corner set of two colors. */
    private static final String CORNER_TILES = "{\"tileid\": 0, \"wangid\": [0, 1, 0, 1, 0, 1, 0, 1]}, "
                                               + "{\"tileid\": 1, \"wangid\": [0, 2, 0, 1, 0, 1, 0, 1]}";
    /** Number of terrains. */
    private static final int TERRAINS_MAX = AutoTileRules.MAX_TERRAINS;
    /** Number of rules of the corner set of the hand-made tileset. */
    private static final int SHORE_RULES = 32;
    /** Number of rules of the edge set of the hand-made tileset. */
    private static final int PATHS_RULES = 16;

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
    TiledWangSetTest()
    {
        super();
    }

    /**
     * Returns a wang set.
     *
     * @param type The type of the set.
     * @param colors The names of its colors, comma separated, {@code _} for an empty name.
     * @param tiles Its wang tiles, comma separated.
     * @return The JSON text.
     */
    private static String wangSet(String type, String colors, String tiles)
    {
        final StringBuilder names = new StringBuilder();
        for (final String color : colors.split(","))
        {
            names.append(names.isEmpty() ? "" : ", ")
                 .append("{\"name\": \"")
                 .append("_".equals(color) ? "" : color)
                 .append("\", \"color\": \"#ff0000\", \"tile\": -1, \"probability\": 1}");
        }
        return "{\"name\": \"set\", \"class\": \"\", \"tile\": -1, \"type\": \""
               + type
               + "\", \"colors\": ["
               + names
               + "], \"wangtiles\": ["
               + tiles
               + "]}";
    }

    /**
     * Returns the default map whose embedded tileset has properties and wang sets.
     *
     * @param properties The properties, comma separated, empty for none.
     * @param sets The wang sets, comma separated.
     * @return The JSON text.
     */
    private static String withWangSets(String properties, String sets)
    {
        final String fields = properties.isEmpty() ? "" : "\"properties\": [" + properties + "], ";
        return TiledJson.mapWith("\"spacing\": 0,", "\"spacing\": 0, " + fields + "\"wangsets\": [" + sets + "],");
    }

    /**
     * Prepares the resources: the hand-made tileset and its image next to the map, the image of the embedded tileset,
     * a cache owned by the test thread and a group.
     */
    @BeforeEach
    void prepare()
    {
        provider = new FakeResourceProvider(false);
        provider.put(new ResourceKey("maps/tiles.png"), PngWriter.rgba(48, 32, new int[48 * 32]).write());
        provider.put(new ResourceKey("maps/terrains.png"), PngWriter.rgba(128, 80, new int[128 * 80]).write());
        provider.put(TILESET, TiledJson.utf8(TERRAINS));
        final Resources resources = new Resources(provider);
        cache = new ImageCache(resources, new RecordingBackend());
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
     * Checks that a map text is refused with a definition exception whose message starts with a text, located at a
     * path, and that nothing is left.
     *
     * @param json The map.
     * @param message The start of the message.
     * @param path The path of the value or field of the error.
     */
    private void assertRefused(String json, String message, String path)
    {
        provider.put(MAP, TiledJson.utf8(json));

        final DefinitionException exception = assertThrows(DefinitionException.class, () -> loader.load(group, MAP));

        assertTrue(exception.getMessage().startsWith(message), exception.getMessage());
        assertEquals(path, exception.getPath());
        assertEquals(0, group.size());
        assertEquals(0, cache.size());
        assertEquals(0, provider.getUnclosed());
    }

    /**
     * Without the property {@code autotile}, the rules of the tileset are those of its first wang set, the corner set
     * of grass and water, read from no rules file, and the auto-tiling shapes the water of the map.
     */
    @Test
    void testFirstSet()
    {
        final TileMap map = load(SHORE);
        final AutoTileRules rules = map.getTileset().getAutoTileRules();

        assertEquals(SHORE_RULES, rules.size());
        assertNull(map.getTileset().getAutoTileRulesKey());
        assertEquals(0, rules.getTerrain(0));
        assertEquals(1, rules.getTerrain(15));
        assertEquals(AutoTileRules.NO_TERRAIN, rules.getTerrain(20));

        map.autoTile();

        for (int ty = 0; ty < SHAPED.length; ty++)
        {
            for (int tx = 0; tx < SHAPED[0].length; tx++)
            {
                assertEquals(SHAPED[ty][tx], map.get(tx, ty), tx + "," + ty);
            }
        }
        assertEquals(0, provider.getUnclosed());
        map.close();
    }

    /**
     * The property {@code autotile.wangset}, of type {@code string} by default, names the set read: the edge set of
     * grass and path; the corner set is not read.
     */
    @Test
    void testNamedSet()
    {
        final String property = "{\"name\": \"autotile.wangset\", \"value\": \"paths\"}";
        provider.put(TILESET,
                     TiledJson.utf8(TERRAINS.replace("\"spacing\": 0,",
                                                     "\"spacing\": 0, \"properties\": [" + property + "],")));

        final TileMap map = load(SHORE);
        final AutoTileRules rules = map.getTileset().getAutoTileRules();

        assertEquals(PATHS_RULES, rules.size());
        assertEquals(0, rules.getTerrain(20));
        assertEquals(1, rules.getTerrain(35));
        assertEquals(AutoTileRules.NO_TERRAIN, rules.getTerrain(15));
        map.close();
    }

    /**
     * An edge set of grass and road in the embedded tileset of 6 tiles: grass (tile {@code 0}, its variant {@code 5})
     * joins the road (the vertical road {@code 1}, its variant {@code 4}, the horizontal road {@code 2}, the crossing
     * {@code 3}); the auto-tiling of a vertical road over grass changes only its top cell, a horizontal road, to the
     * vertical road, the variants kept. The values of the device test {@code TileMapTest.testTerrainAutoTile} of
     * {@code android/verification}.
     */
    @Test
    void testEdgeSetMap()
    {
        final String tiles = "{\"tileid\": 0, \"wangid\": [1, 0, 1, 0, 1, 0, 1, 0]}, "
                             + "{\"tileid\": 1, \"wangid\": [2, 0, 1, 0, 2, 0, 1, 0]}, "
                             + "{\"tileid\": 2, \"wangid\": [1, 0, 2, 0, 1, 0, 2, 0]}, "
                             + "{\"tileid\": 3, \"wangid\": [2, 0, 2, 0, 2, 0, 2, 0]}, "
                             + "{\"tileid\": 4, \"wangid\": [2, 0, 1, 0, 2, 0, 1, 0]}, "
                             + "{\"tileid\": 5, \"wangid\": [1, 0, 1, 0, 1, 0, 1, 0]}";
        final String json = withWangSets("", wangSet("edge", "grass,road", tiles));
        final TileMap map = load(json.replace(TiledJson.DATA, "\"data\": [6, 3, 1, 1, 5, 1]"));
        final AutoTileRules rules = map.getTileset().getAutoTileRules();
        final StringBuilder log = new StringBuilder();
        map.setTileChangedListener((tx, ty, oldTile, newTile) -> log.append(tx)
                                                                    .append(',')
                                                                    .append(ty)
                                                                    .append(',')
                                                                    .append(oldTile)
                                                                    .append(',')
                                                                    .append(newTile)
                                                                    .append(';'));

        assertEquals(4, rules.size());
        assertEquals(0, rules.match(0, AutoTileRules.ALL));
        assertEquals(1, rules.match(1, AutoTileRules.NORTH | AutoTileRules.SOUTH));
        assertEquals(2, rules.match(1, AutoTileRules.EAST | AutoTileRules.WEST));
        assertEquals(3, rules.match(1, AutoTileRules.ALL));
        assertEquals(AutoTileRules.NO_MATCH, rules.match(1, AutoTileRules.NORTH));
        assertEquals(1, rules.getBaseTile(4));
        assertEquals(0, rules.getBaseTile(5));
        assertEquals(0, rules.getTerrain(5));
        assertTrue(rules.joins(0, 1));

        map.autoTile();

        assertEquals("1,1,2,1;", log.toString());
        assertEquals(5, map.get(0, 1));
        assertEquals(4, map.get(1, 0));
        map.close();
    }

    /**
     * The rules file of the property {@code autotile} wins: the wang sets are not read, an invalid one included.
     */
    @Test
    void testRulesFileWins()
    {
        provider.put(new ResourceKey("maps/paths.autotile.json"),
                     TiledJson.utf8(TiledWangRulesTest.resource("paths.autotile.json")));
        provider.put(TILESET,
                     TiledJson.utf8(TERRAINS.replace("\"corner\"", "\"hexagon\"")
                                            .replace("\"spacing\": 0,",
                                                     "\"spacing\": 0, \"properties\": [{\"name\": \"autotile\", "
                                                                        + "\"type\": \"file\", "
                                                                        + "\"value\": \"paths.autotile.json\"}],")));

        final TileMap map = load(SHORE);
        final AutoTileRules rules = map.getTileset().getAutoTileRules();

        assertEquals(PATHS_RULES, rules.size());
        assertEquals(20, rules.getTile(0));
        assertEquals(AutoTileRules.NO_TERRAIN, rules.getTerrain(15));
        map.close();
    }

    /**
     * An empty array of wang sets gives no rules; a set without tiles gives empty rules.
     */
    @Test
    void testEmpty()
    {
        final TileMap none = load(withWangSets("", ""));

        assertSame(AutoTileRules.NONE, none.getTileset().getAutoTileRules());
        none.close();

        final TileMap empty = load(withWangSets("", wangSet("mixed", "grass", "")));

        assertEquals(0, empty.getTileset().getAutoTileRules().size());
        assertEquals(AutoTileRules.NO_TERRAIN, empty.getTileset().getAutoTileRules().getTerrain(0));
        empty.close();
    }

    /**
     * Returns the names of colors.
     *
     * @param count The number of colors.
     * @return The names, comma separated.
     */
    private static String colors(int count)
    {
        final StringBuilder names = new StringBuilder("c1");
        for (int color = 2; color <= count; color++)
        {
            names.append(",c").append(color);
        }
        return names.toString();
    }

    /**
     * A set of 32 colors, the most, is read.
     */
    @Test
    void testColors()
    {
        final TileMap map = load(withWangSets("", wangSet("corner", colors(TERRAINS_MAX), "")));

        assertEquals(0, map.getTileset().getAutoTileRules().size());
        map.close();
    }

    /**
     * A set of 33 colors is refused at its colors; nothing is left.
     */
    @Test
    void testTooManyColors()
    {
        assertRefused(withWangSets("", wangSet("corner", colors(TERRAINS_MAX + 1), "")),
                      "Too many wang colors: 33 (at most 32)",
                      SET_PATH + ".colors");
    }

    /**
     * A set of an unknown type, a wang tile outside the tileset or given twice, a wang id not of 8 colors, a color
     * outside the set or at a position the set does not use, a tile of more than two colors and a color that draws
     * its borders over two colors are refused, located at their field or value; nothing is left.
     *
     * @param type The type of the set.
     * @param colors The names of its colors, comma separated.
     * @param tiles Its wang tiles.
     * @param message The start of the message.
     * @param path The path of the error from the set.
     */
    @ParameterizedTest
    @CsvSource(delimiter = '|', value =
    {
        "hexagon|grass,water|CORNERS|Wang set type neither corner, edge nor mixed: hexagon|.type",
        "corner|grass,water|CORNERS, {\"tileid\": 6, \"wangid\": [0, 1, 0, 1, 0, 1, 0, 1]}"
        + "|Wang tile outside the tileset: 6 (tiles: 6)|.wangtiles[2].tileid",
        "corner|grass,water|{\"tileid\": -1, \"wangid\": [0, 1, 0, 1, 0, 1, 0, 1]}"
        + "|Wang tile outside the tileset: -1 (tiles: 6)|.wangtiles[0].tileid",
        "corner|grass,water|CORNERS, {\"tileid\": 1, \"wangid\": [0, 1, 0, 1, 0, 1, 0, 1]}"
        + "|Wang tile given twice: 1|.wangtiles[2].tileid",
        "corner|grass,water|{\"tileid\": 0, \"wangid\": [0, 1, 0, 1, 0, 1, 0]}|Wang id not of 8 colors: 7"
        + "|.wangtiles[0].wangid",
        "corner|grass,water|CORNERS, {\"tileid\": 2, \"wangid\": [0, 1, 0, 3, 0, 1, 0, 1]}"
        + "|Wang color outside the set: 3 (colors: 2)|.wangtiles[2].wangid[3]",
        "corner|grass,water|{\"tileid\": 0, \"wangid\": [0, -1, 0, 1, 0, 1, 0, 1]}"
        + "|Wang color outside the set: -1 (colors: 2)|.wangtiles[0].wangid[1]",
        "corner|grass,water|{\"tileid\": 0, \"wangid\": [0, 1, 0, 1, 0, 1, 0, \"1\"]}|Expected|.wangtiles[0].wangid[7]",
        "corner|grass,water|CORNERS, {\"tileid\": 2, \"wangid\": [1, 1, 0, 1, 0, 1, 0, 1]}"
        + "|Wang color on a position the corner set does not use: tile 2|.wangtiles[2].wangid[0]",
        "edge|grass,water|{\"tileid\": 0, \"wangid\": [1, 0, 1, 2, 1, 0, 1, 0]}"
        + "|Wang color on a position the edge set does not use: tile 0|.wangtiles[0].wangid[3]",
        "corner|grass,sand,water|CORNERS, {\"tileid\": 2, \"wangid\": [0, 1, 0, 2, 0, 3, 0, 1]}"
        + "|Wang tile of more than two colors: tile 2|.wangtiles[2].wangid",
        "mixed|grass,water|{\"tileid\": 3, \"wangid\": [1, 1, 2, 2, 0, 1, 1, 1]}"
        + "|Wang tile of more than two colors: tile 3|.wangtiles[0].wangid",
        "corner|grass,sand,water|CORNERS, {\"tileid\": 2, \"wangid\": [0, 3, 0, 3, 0, 1, 0, 1]}, "
        + "{\"tileid\": 3, \"wangid\": [0, 3, 0, 3, 0, 2, 0, 2]}"
        + "|Wang color water draws its borders over two colors: grass and sand (tile 3)|.wangtiles[3].wangid",
        "edge|_,_|{\"tileid\": 0, \"wangid\": [1, 0, 1, 0, 2, 0, 2, 0]}, "
        + "{\"tileid\": 1, \"wangid\": [2, 0, 2, 0, 0, 0, 0, 0]}"
        + "|Wang color color 2 draws its borders over two colors: color 1 and none (tile 1)|.wangtiles[1].wangid"
    })
    void testRefused(String type, String colors, String tiles, String message, String path)
    {
        assertRefused(withWangSets("", wangSet(type, colors, tiles.replace("CORNERS", CORNER_TILES))),
                      message,
                      SET_PATH + path);
    }

    /**
     * The property {@code autotile.wangset} of another type than {@code string}, naming no set, or given with the
     * property {@code autotile}, is refused at its field; nothing is left.
     *
     * @param properties The properties of the tileset.
     * @param message The start of the message.
     * @param path The path of the error from the tileset.
     */
    @ParameterizedTest
    @CsvSource(delimiter = '|', value =
    {
        "{\"name\": \"autotile.wangset\", \"type\": \"int\", \"value\": 1}"
        + "|Property autotile.wangset not a string: int|.properties[0].type",
        "{\"name\": \"autotile.wangset\", \"type\": \"string\", \"value\": \"shore\"}"
        + "|No wang set named: shore|.properties[0].value",
        "{\"name\": \"autotile.wangset\", \"value\": 3}|Expected|.properties[0].value",
        "{\"name\": \"autotile\", \"value\": \"rules.json\"}, {\"name\": \"autotile.wangset\", \"value\": \"set\"}"
        + "|Properties autotile and autotile.wangset both given|.properties[1].name"
    })
    void testPropertyRefused(String properties, String message, String path)
    {
        provider.put(new ResourceKey("maps/rules.json"),
                     TiledJson.utf8("{\"format\": \"lionengine.autotile\", \"version\": 1, \"rules\": []}"));

        assertRefused(withWangSets(properties, wangSet("corner", "grass,water", CORNER_TILES)),
                      message,
                      "$.tilesets[0]" + path);
    }
}
