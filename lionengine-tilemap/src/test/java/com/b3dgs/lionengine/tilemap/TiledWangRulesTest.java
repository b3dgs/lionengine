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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.PngWriter;
import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests of the terrain rules made from a Tiled wang set by {@link TiledWangRules}: the corner set and the edge set of
 * the hand-made tileset {@code wang/terrains.tsj} of the test resources, a mixed set of the 47 shapes in both orders
 * of its colors and an edge set of one color, against references computed apart from the translation; the edge set
 * against its equivalent rules file of version 2, {@code wang/paths.autotile.json} (REQ-MAP-019, REQ-MAP-018,
 * ADR-0318, ADR-0319).
 */
final class TiledWangRulesTest
{
    /** Number of tiles of the hand-made tileset. */
    private static final int TILE_COUNT = 40;
    /** Key of the image of the sheet of the maps: 8 by 5 pixels, 40 tiles of 1 pixel. */
    private static final ResourceKey IMAGE = new ResourceKey("wang/terrains.png");
    /** Id of the sheet of the maps. */
    private static final ResourceKey TILES = new ResourceKey("wang/terrains.tsj");
    /** Terrain of the grass, the first color. */
    private static final int GRASS = 0;
    /** Terrain of the water or of the path, the second color. */
    private static final int SECOND = 1;
    /** Tile of the corner set whose four corners are water. */
    private static final int FULL_WATER = 15;
    /** Variant of {@link #FULL_WATER}. */
    private static final int WAVES = 16;
    /** Variant of the tile of the corner set whose four corners are grass, tile {@code 0}. */
    private static final int FLOWERS = 17;
    /** A tile of no terrain. */
    private static final int STONE = 18;
    /** Tile of the edge set whose four edges are grass. */
    private static final int MEADOW = 20;
    /** Tile of the edge set whose four edges are path. */
    private static final int CROSSING = 35;
    /** Width of a random layer. */
    private static final int WIDTH = 12;
    /** Height of a random layer. */
    private static final int HEIGHT = 10;
    /** Number of seeded random layers. */
    private static final int LAYERS = 50;
    /** Number of corners of a cell. */
    private static final int CORNERS = 4;
    /** Number of neighbors around a corner. */
    private static final int AROUND = 3;
    /** Horizontal offsets of the neighbors around each corner: top-right, bottom-right, bottom-left, top-left. */
    private static final int[][] CORNER_X =
    {
        {
            0, 1, 1
        },
        {
            1, 1, 0
        },
        {
            0, -1, -1
        },
        {
            -1, -1, 0
        }
    };
    /** Vertical offsets of the neighbors around each corner, Y up. */
    private static final int[][] CORNER_Y =
    {
        {
            1, 1, 0
        },
        {
            0, -1, -1
        },
        {
            -1, -1, 0
        },
        {
            0, 1, 1
        }
    };
    /** Message of a seed. */
    private static final String SEED = "Seed ";

    /** The scene's handle on the sheet group. */
    private SheetGroup group;

    /**
     * Creates the test.
     */
    TiledWangRulesTest()
    {
        super();
    }

    /**
     * Reads a file of the test resources, next to this class in {@code wang}.
     *
     * @param name The name of the file.
     * @return The text.
     */
    static String resource(String name)
    {
        try (InputStream input = TiledWangRulesTest.class.getResourceAsStream("wang/" + name))
        {
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }
        catch (final IOException exception)
        {
            throw new UncheckedIOException(exception);
        }
    }

    /**
     * Returns a tileset text whose property {@code autotile.wangset} names a set.
     *
     * @param tileset The tileset text, with a {@code "spacing": 0,} field and no properties.
     * @param set The name of the set.
     * @return The text.
     */
    static String named(String tileset, String set)
    {
        return tileset.replace("\"spacing\": 0,",
                               "\"spacing\": 0, \"properties\": [{\"name\": \"autotile.wangset\", "
                                                + "\"type\": \"string\", \"value\": \""
                                                + set
                                                + "\"}],");
    }

    /**
     * Reads the rules of the wang set of a tileset text.
     *
     * @param tileset The tileset text.
     * @param tileCount The number of tiles of the tileset.
     * @return The rules.
     */
    private static AutoTileRules read(String tileset, int tileCount)
    {
        final Configuration configuration = new Configuration(new JsonReader().read(TiledJson.utf8(tileset),
                                                                                    TILES.path())
                                                                              .asObject());
        return TiledWangSet.read(configuration, false, tileCount);
    }

    /**
     * Returns a tileset text of one wang set.
     *
     * @param type The type of the set.
     * @param colors The names of its colors, from color {@code 1}.
     * @param wangIds The wang id of each tile, from tile {@code 0}.
     * @return The text.
     */
    private static String tileset(String type, String[] colors, int[][] wangIds)
    {
        final StringBuilder text = new StringBuilder("{\"name\": \"set\", \"wangsets\": [{\"name\": \"set\", ");
        text.append("\"type\": \"").append(type).append("\", \"colors\": [");
        for (int i = 0; i < colors.length; i++)
        {
            text.append(i > 0 ? ", " : "").append("{\"name\": \"").append(colors[i]).append("\"}");
        }
        text.append("], \"wangtiles\": [");
        for (int tile = 0; tile < wangIds.length; tile++)
        {
            text.append(tile > 0 ? ", " : "").append("{\"tileid\": ").append(tile).append(", \"wangid\": [");
            for (int position = 0; position < TiledWangSet.POSITIONS; position++)
            {
                text.append(position > 0 ? ", " : "").append(wangIds[tile][position]);
            }
            text.append("]}");
        }
        return text.append("]}]}").toString();
    }

    /**
     * Prepares a group holding the sheet of the maps.
     */
    @BeforeEach
    void prepare()
    {
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        provider.put(IMAGE, PngWriter.rgba(8, 5, new int[TILE_COUNT]).write());
        group = new SheetGroup(new ImageCache(new Resources(provider), new RecordingBackend()));
        group.add(TILES, IMAGE, new SheetGrid(1, 1));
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
     * Auto-tiles a layer whole.
     *
     * @param layer The layer, {@code layer[ty][tx]}.
     * @param rules The rules.
     * @return The cells after {@link TileMap#autoTile()}, {@code [ty][tx]}.
     */
    private int[][] autoTile(int[][] layer, AutoTileRules rules)
    {
        final TileMap map = new TileMap(group, TILES, WIDTH, HEIGHT);
        map.getTileset().setAutoTileRules(rules);
        for (int ty = 0; ty < HEIGHT; ty++)
        {
            for (int tx = 0; tx < WIDTH; tx++)
            {
                map.set(tx, ty, layer[ty][tx]);
            }
        }
        map.autoTile();
        final int[][] cells = new int[HEIGHT][WIDTH];
        for (int ty = 0; ty < HEIGHT; ty++)
        {
            for (int tx = 0; tx < WIDTH; tx++)
            {
                cells[ty][tx] = map.get(tx, ty);
            }
        }
        map.close();
        return cells;
    }

    /**
     * Tells whether a tile is water in the corner set: a tile with a corner of water.
     *
     * @param tile The tile, {@link TileMap#EMPTY} included.
     * @return {@code true} for the tiles {@code 1} to {@link #WAVES}.
     */
    private static boolean isWater(int tile)
    {
        return tile >= 1 && tile <= WAVES;
    }

    /**
     * Tells whether a corner of a cell of water of a layer of the corner set shows water: its three neighbors are
     * water or outside the layer.
     *
     * @param layer The layer.
     * @param tx The horizontal coordinate.
     * @param ty The vertical coordinate.
     * @param corner The corner: top-right, bottom-right, bottom-left, top-left.
     * @return {@code true} if the corner shows water.
     */
    private static boolean isWaterCorner(int[][] layer, int tx, int ty, int corner)
    {
        boolean water = true;
        for (int n = 0; n < AROUND; n++)
        {
            final int x = tx + CORNER_X[corner][n];
            final int y = ty + CORNER_Y[corner][n];
            final boolean outside = x < 0 || y < 0 || x >= WIDTH || y >= HEIGHT;
            water &= outside || isWater(layer[y][x]);
        }
        return water;
    }

    /**
     * Returns the reference tile of a cell of a layer of the corner set: a cell of water shows water at each corner
     * whose three neighbors are water or outside the layer, the tile of the corner set of those corners, its variant
     * kept, or keeps its tile without a corner of water; any other cell keeps its tile.
     *
     * @param layer The layer.
     * @param tx The horizontal coordinate.
     * @param ty The vertical coordinate.
     * @return The tile.
     */
    private static int cornerReference(int[][] layer, int tx, int ty)
    {
        final int tile = layer[ty][tx];
        int expected = tile;
        if (isWater(tile))
        {
            int corners = 0;
            for (int corner = 0; corner < CORNERS; corner++)
            {
                if (isWaterCorner(layer, tx, ty, corner))
                {
                    corners |= 1 << corner;
                }
            }
            final boolean variant = corners == FULL_WATER && tile == WAVES;
            if (corners != 0 && !variant)
            {
                expected = corners;
            }
        }
        return expected;
    }

    /**
     * Draws a random layer of the corner set: empty cells, stones, grass and its variant, water of any tile.
     *
     * @param random The random source.
     * @return The layer, {@code [ty][tx]}.
     */
    private static int[][] randomCorners(RandomSource random)
    {
        final int[] kinds =
        {
            TileMap.EMPTY, STONE, 0, FLOWERS
        };
        final int[][] layer = new int[HEIGHT][WIDTH];
        for (int ty = 0; ty < HEIGHT; ty++)
        {
            for (int tx = 0; tx < WIDTH; tx++)
            {
                final int draw = random.nextInt(kinds.length + 2);
                layer[ty][tx] = draw < kinds.length ? kinds[draw] : 1 + random.nextInt(WAVES);
            }
        }
        return layer;
    }

    /**
     * The corner set of the hand-made tileset, read first without the property {@code autotile.wangset}: grass and
     * water, the grass joining the water and the water drawing the border (the later color), every tile with water
     * of the water, the two full tiles with their variants, one rule of the grass and 31 of the water (the 47 shapes
     * but the 16 without a corner of water).
     */
    @Test
    void testCornerSet()
    {
        final AutoTileRules rules = read(resource("terrains.tsj"), TILE_COUNT);

        assertTrue(rules.hasTerrains());
        assertEquals(32, rules.size());
        assertEquals(GRASS, rules.getTerrain(0));
        assertEquals(GRASS, rules.getTerrain(FLOWERS));
        for (int tile = 1; tile <= WAVES; tile++)
        {
            assertEquals(SECOND, rules.getTerrain(tile));
        }
        assertEquals(AutoTileRules.NO_TERRAIN, rules.getTerrain(STONE));
        assertEquals(AutoTileRules.NO_TERRAIN, rules.getTerrain(MEADOW));
        assertTrue(rules.joins(GRASS, SECOND));
        assertFalse(rules.joins(SECOND, GRASS));
        assertEquals(0, rules.getBaseTile(FLOWERS));
        assertEquals(FULL_WATER, rules.getBaseTile(WAVES));
        assertEquals(0, rules.match(GRASS, AutoTileRules.ALL));
        assertEquals(AutoTileRules.NO_MATCH, rules.match(GRASS, AutoTileRules.ALL & ~AutoTileRules.SOUTH_WEST));
        assertEquals(FULL_WATER, rules.match(SECOND, AutoTileRules.ALL));
        assertEquals(AutoTileRules.NO_MATCH, rules.match(SECOND, AutoTileRules.NORTH | AutoTileRules.EAST));
        final int topRight = AutoTileRules.NORTH | AutoTileRules.NORTH_EAST | AutoTileRules.EAST;
        assertEquals(1, rules.match(SECOND, topRight | AutoTileRules.SOUTH_WEST));
    }

    /**
     * Every mask of a cell of water gives the tile whose corners are water where the two sides and the diagonal
     * neighbor of the corner are joined, no tile when no corner is.
     */
    @Test
    void testCornerMasks()
    {
        final AutoTileRules rules = read(resource("terrains.tsj"), TILE_COUNT);

        for (int mask = 0; mask <= AutoTileRules.ALL; mask++)
        {
            int corners = 0;
            for (int corner = 0; corner < CORNERS; corner++)
            {
                final int diagonal = 1 << 2 * corner + 1;
                final int sides = 1 << 2 * corner | 1 << (2 * corner + 2) % TiledWangSet.POSITIONS;
                final int around = diagonal | sides;
                corners |= (mask & around) == around ? 1 << corner : 0;
            }
            final int expected = corners == 0 ? AutoTileRules.NO_MATCH : corners;
            assertEquals(expected, rules.match(SECOND, mask), "Mask " + mask);
        }
    }

    /**
     * Seeded random layers of the corner set auto-tiled whole give the reference computed from the corners.
     */
    @Test
    void testCornerLayers()
    {
        final AutoTileRules rules = read(resource("terrains.tsj"), TILE_COUNT);

        for (int seed = 0; seed < LAYERS; seed++)
        {
            final int[][] layer = randomCorners(new RandomSource(seed));
            final int[][] cells = autoTile(layer, rules);
            for (int ty = 0; ty < HEIGHT; ty++)
            {
                for (int tx = 0; tx < WIDTH; tx++)
                {
                    assertEquals(cornerReference(layer, tx, ty), cells[ty][tx], SEED + seed + " " + tx + "," + ty);
                }
            }
        }
    }

    /**
     * The edge set of the hand-made tileset, named by the property {@code autotile.wangset}, gives the rules of its
     * equivalent file of version 2, written by hand: the same terrains, joins and rules in the same order, and the
     * same tiles on seeded random layers.
     */
    @Test
    void testEdgeSetAsFile()
    {
        final AutoTileRules rules = read(named(resource("terrains.tsj"), "paths"), TILE_COUNT);
        final ResourceKey key = new ResourceKey("wang/paths.autotile.json");
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        provider.put(key, TiledJson.utf8(resource("paths.autotile.json")));
        final AutoTileRules file = new AutoTileRulesLoader(new Resources(provider)).load(key, TILE_COUNT);

        assertEquals(file.size(), rules.size());
        for (int i = 0; i < file.size(); i++)
        {
            assertEquals(file.getRuleTerrain(i), rules.getRuleTerrain(i), "Rule " + i);
            assertEquals(file.getNeighbors(i), rules.getNeighbors(i), "Rule " + i);
            assertEquals(file.getCare(i), rules.getCare(i), "Rule " + i);
            assertEquals(file.getTile(i), rules.getTile(i), "Rule " + i);
        }
        for (int tile = 0; tile < TILE_COUNT; tile++)
        {
            assertEquals(file.getTerrain(tile), rules.getTerrain(tile), "Tile " + tile);
            assertEquals(file.getBaseTile(tile), rules.getBaseTile(tile), "Tile " + tile);
        }
        assertTrue(rules.joins(GRASS, SECOND));
        assertFalse(rules.joins(SECOND, GRASS));
        for (int seed = 0; seed < LAYERS; seed++)
        {
            final RandomSource random = new RandomSource(seed);
            final int[][] layer = new int[HEIGHT][WIDTH];
            for (final int[] row : layer)
            {
                for (int tx = 0; tx < WIDTH; tx++)
                {
                    final int draw = random.nextInt(CORNERS);
                    row[tx] = draw == 0 ? STONE : MEADOW + random.nextInt(CROSSING - MEADOW + 1);
                }
            }
            assertTrue(Arrays.deepEquals(autoTile(layer, file), autoTile(layer, rules)), SEED + seed);
        }
    }

    /**
     * The wang ids of the 47 shapes of a cell of water in a mixed set (each edge water where the side is joined, each
     * corner water where its two sides and its diagonal are), in both orders of the colors: the water draws the border
     * either way, the tiles of the pair telling which color can show them, and every mask gives the tile of its shape
     * as the rules of {@link BlobTiles} do, but the lone cell, whose wang id is all grass, the full grass.
     */
    @Test
    void testMixedSet()
    {
        final int[][] wangIds = new int[BlobTiles.SHAPES][TiledWangSet.POSITIONS];
        final AutoTileRules blob = BlobTiles.createRules();
        for (int mask = 0; mask <= AutoTileRules.ALL; mask++)
        {
            final int tile = blob.match(mask);
            for (int position = 0; position < TiledWangSet.POSITIONS; position++)
            {
                wangIds[tile][position] = (BlobTiles.shape(mask) & 1 << position) == 0 ? 1 : 2;
            }
        }
        final int[][] swapped = new int[BlobTiles.SHAPES][];
        for (int tile = 0; tile < BlobTiles.SHAPES; tile++)
        {
            swapped[tile] = new int[TiledWangSet.POSITIONS];
            for (int position = 0; position < TiledWangSet.POSITIONS; position++)
            {
                swapped[tile][position] = 3 - wangIds[tile][position];
            }
        }

        final AutoTileRules rules = read(tileset("mixed", new String[] {"grass", "water"}, wangIds), BlobTiles.SHAPES);
        final AutoTileRules other = read(tileset("mixed", new String[] {"water", "grass"}, swapped), BlobTiles.SHAPES);

        assertEquals(BlobTiles.SHAPES, rules.size());
        assertTrue(rules.joins(GRASS, SECOND));
        assertTrue(other.joins(SECOND, GRASS));
        assertFalse(other.joins(GRASS, SECOND));
        for (int mask = 0; mask <= AutoTileRules.ALL; mask++)
        {
            final int tile = blob.match(mask);
            final int expected = tile == 0 ? AutoTileRules.NO_MATCH : tile;
            assertEquals(expected, rules.match(SECOND, mask), "Mask " + mask);
            assertEquals(expected, other.match(GRASS, mask), "Mask " + mask);
        }
        assertEquals(0, rules.match(GRASS, AutoTileRules.ALL));
        assertEquals(0, other.match(SECOND, AutoTileRules.ALL));
    }

    /**
     * An edge set of one color, a road whose other edges have no color: the road draws over no color, one rule per set
     * of sides but the empty one, whose wang id has no color and no terrain.
     */
    @Test
    void testOneColor()
    {
        final int[][] wangIds = new int[CROSSING - MEADOW][TiledWangSet.POSITIONS];
        for (int sides = 1; sides <= CROSSING - MEADOW; sides++)
        {
            for (int side = 0; side < CORNERS; side++)
            {
                wangIds[sides - 1][2 * side] = (sides & 1 << side) == 0 ? TiledWangSet.NONE : 1;
            }
        }

        final AutoTileRules rules = read(tileset("edge", new String[] {"road"}, wangIds), wangIds.length);

        assertEquals(wangIds.length, rules.size());
        assertEquals(AutoTileRules.NO_MATCH, rules.match(GRASS, AutoTileRules.NORTH_EAST));
        assertEquals(0, rules.match(GRASS, AutoTileRules.NORTH | AutoTileRules.SOUTH_WEST));
        assertEquals(wangIds.length - 1, rules.match(GRASS, AutoTileRules.ALL));
        for (int rule = 0; rule < rules.size(); rule++)
        {
            assertEquals(TiledWangSet.EDGES, rules.getCare(rule));
        }
    }

    /**
     * A corner set of three colors whose tiles show two each, the later color drawing: a chain, the sand over the
     * grass and the water over the sand, gives the sand joining the water, not the water the sand, and the water its
     * border over the sand; the grass, without a tile of its own, joins nothing.
     */
    @Test
    void testThreeColors()
    {
        final int[][] chain =
        {
            {
                0, 1, 0, 1, 0, 1, 0, 2
            },
            {
                0, 2, 0, 2, 0, 2, 0, 3
            },
            {
                0, 3, 0, 3, 0, 3, 0, 3
            }
        };
        final String[] colors =
        {
            "grass", "sand", "water"
        };

        final AutoTileRules rules = read(tileset("corner", colors, chain), chain.length);

        assertEquals(1, rules.getTerrain(0));
        assertEquals(2, rules.getTerrain(1));
        assertTrue(rules.joins(1, 2));
        assertFalse(rules.joins(2, 1));
        assertFalse(rules.joins(0, 1));
        assertEquals(1, rules.match(2, AutoTileRules.NORTH | AutoTileRules.WEST | AutoTileRules.NORTH_WEST));
        assertEquals(2, rules.match(2, AutoTileRules.ALL));
    }
}
