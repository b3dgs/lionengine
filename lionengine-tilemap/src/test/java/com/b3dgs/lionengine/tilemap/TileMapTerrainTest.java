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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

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
 * Tests of the auto-tiling of terrains of {@link TileMap#autoTile(int, int, int, int)}, {@link TileMap#autoTile()},
 * {@link TileMap#place(int, int, int)} and {@link TileMap#destroy(int, int)}: every shape of a terrain, two terrains
 * side by side with and without joins, the variants, seeded random layers against the reference of
 * {@link TerrainTiles}, the areas, the placement and its order (REQ-MAP-018, REQ-MAP-016, ADR-0318).
 */
final class TileMapTerrainTest
{
    /** Key of the tileset image: 16 by 8 pixels, 128 tiles of 1 pixel. */
    private static final ResourceKey IMAGE = new ResourceKey("tiles/marsh.png");
    /** Id of the tileset sheet. */
    private static final ResourceKey TILES = new ResourceKey("tiles/marsh.tsj");
    /** Number of seeded layers. */
    private static final int LAYERS = 100;
    /** Largest side of a random layer, in cells. */
    private static final int MAX_SIDE = 24;
    /** Full shape of the mud. */
    private static final int MUD_FULL = TerrainTiles.MUD_FIRST + TerrainTiles.FULL;
    /** Variant of the full shape of the mud. */
    private static final int MUD_VARIANT = TerrainTiles.MUD_FIRST + TerrainTiles.VARIANT;
    /** Message of a seed. */
    private static final String SEED = "Seed ";

    /** The scene's handle on the sheet group. */
    private SheetGroup group;
    /** The map of the test, closed after it. */
    private TileMap map;
    /** The notifications received, {@code tx,ty,old,new;} each. */
    private StringBuilder log;

    /**
     * Creates the test.
     */
    TileMapTerrainTest()
    {
        super();
    }

    /**
     * Prepares a group holding the tileset and an empty map of 3 by 3 cells with a listener that logs.
     */
    @BeforeEach
    void prepare()
    {
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        provider.put(IMAGE, PngWriter.rgba(16, 8, new int[TerrainTiles.TILE_COUNT]).write());
        group = new SheetGroup(new ImageCache(new Resources(provider), new RecordingBackend()));
        group.add(TILES, IMAGE, new SheetGrid(1, 1));
        log = new StringBuilder();
        map = new TileMap(group, TILES, 3, 3);
        map.setTileChangedListener(this::onChange);
    }

    /**
     * Closes the map and releases the group.
     */
    @AfterEach
    void close()
    {
        map.close();
        group.release();
    }

    /**
     * Replaces the map of the test by a map of a layer, the rules of the two terrains set, the log emptied.
     *
     * @param layer The layer, {@code layer[ty][tx]}.
     * @param mudJoinsWater {@code true} if the mud counts the water as its own.
     * @param waterJoinsMud {@code true} if the water counts the mud as its own.
     */
    private void load(int[][] layer, boolean mudJoinsWater, boolean waterJoinsMud)
    {
        map.close();
        map = new TileMap(group, TILES, layer[0].length, layer.length);
        map.setTileChangedListener(this::onChange);
        for (int ty = 0; ty < layer.length; ty++)
        {
            for (int tx = 0; tx < layer[0].length; tx++)
            {
                map.set(tx, ty, layer[ty][tx]);
            }
        }
        map.getTileset().setAutoTileRules(TerrainTiles.createRules(mudJoinsWater, waterJoinsMud));
        log.setLength(0);
    }

    /**
     * Records a notification.
     *
     * @param tx The horizontal tile coordinate.
     * @param ty The vertical tile coordinate.
     * @param oldTile The old tile.
     * @param newTile The new tile.
     */
    private void onChange(int tx, int ty, int oldTile, int newTile)
    {
        log.append(tx).append(',').append(ty).append(',').append(oldTile).append(',').append(newTile).append(';');
    }

    /**
     * Asserts that the map holds a layer.
     *
     * @param expected The layer, {@code expected[ty][tx]}.
     * @param seed The seed of the layer, for the message.
     */
    private void assertLayer(int[][] expected, long seed)
    {
        for (int ty = 0; ty < expected.length; ty++)
        {
            for (int tx = 0; tx < expected[0].length; tx++)
            {
                final int x = tx;
                final int y = ty;
                assertEquals(expected[ty][tx], map.get(tx, ty), () -> SEED + seed + ", cell " + x + ", " + y);
            }
        }
    }

    /**
     * Each of the 256 masks gives a cell of mud the tile of its shape: a neighbor of mud sets its bit, a neighbor of
     * water, of grass or empty does not; the 47 shapes are reached.
     */
    @Test
    void testEveryMask()
    {
        final int[] apart =
        {
            TerrainTiles.WATER_FIRST, TerrainTiles.GRASS, TileMap.EMPTY
        };
        final boolean[] reached = new boolean[BlobTiles.SHAPES];
        final int[][] layer = new int[3][3];
        load(layer, false, false);
        for (int mask = 0; mask <= AutoTileRules.ALL; mask++)
        {
            for (int bit = 0; bit < 8; bit++)
            {
                final int x = 1 + BlobTiles.DX[bit];
                final int y = 1 + BlobTiles.DY[bit];
                map.set(x, y, (mask & 1 << bit) == 0 ? apart[(mask + bit) % apart.length] : MUD_VARIANT);
            }
            map.set(1, 1, TerrainTiles.MUD_FIRST + mask % BlobTiles.SHAPES);

            map.autoTile(1, 1, 1, 1);

            final int shape = BlobTiles.tile(mask);
            assertEquals(TerrainTiles.MUD_FIRST + shape, map.get(1, 1), "Mask " + mask);
            reached[shape] = true;
        }
        for (int shape = 0; shape < BlobTiles.SHAPES; shape++)
        {
            assertTrue(reached[shape], "Shape " + shape);
        }
    }

    /**
     * Mud beside water: apart, each draws its border; when the mud joins the water, the mud is full up to the water
     * and only the water draws its border; both joined, neither draws a border between them.
     *
     * @param mudJoinsWater {@code true} if the mud counts the water as its own.
     * @param waterJoinsMud {@code true} if the water counts the mud as its own.
     * @param mudBorder The mask of the mud beside the water.
     * @param waterBorder The mask of the water beside the mud.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "false, false, 241, 31", "true, false, 255, 31", "false, true, 241, 255", "true, true, 255, 255"
    })
    void testSideBySide(boolean mudJoinsWater, boolean waterJoinsMud, int mudBorder, int waterBorder)
    {
        load(new int[][]
        {
            {
                MUD_FULL, MUD_FULL, TerrainTiles.WATER_FIRST, TerrainTiles.WATER_FIRST
            },
            {
                MUD_FULL, MUD_FULL, TerrainTiles.WATER_FIRST, TerrainTiles.WATER_FIRST
            }
        }, mudJoinsWater, waterJoinsMud);

        map.autoTile();

        for (int ty = 0; ty < 2; ty++)
        {
            assertEquals(MUD_FULL, map.get(0, ty));
            assertEquals(TerrainTiles.MUD_FIRST + BlobTiles.tile(mudBorder), map.get(1, ty));
            assertEquals(TerrainTiles.WATER_FIRST + BlobTiles.tile(waterBorder), map.get(2, ty));
            assertEquals(TerrainTiles.WATER_FIRST + TerrainTiles.FULL, map.get(3, ty));
        }
    }

    /**
     * A variant of the full shape stays where the full shape is due, with its orientation; any other tile where the
     * full shape is due takes the full shape; a variant where another shape is due takes that shape; a placed variant
     * where the full shape is due is kept.
     */
    @Test
    void testVariants()
    {
        load(new int[][]
        {
            {
                TerrainTiles.MUD_FIRST + 3, MUD_VARIANT, MUD_VARIANT
            },
            {
                MUD_VARIANT, MUD_VARIANT, MUD_VARIANT
            },
            {
                MUD_VARIANT, MUD_VARIANT, MUD_VARIANT
            }
        }, false, false);
        map.set(1, 1, MUD_VARIANT, TileOrientation.FLIP_HORIZONTAL);
        log.setLength(0);

        map.autoTile();

        assertEquals("0,0,3," + MUD_FULL + ";", log.toString());
        assertEquals(MUD_VARIANT, map.get(1, 1));
        assertEquals(TileOrientation.FLIP_HORIZONTAL, map.getOrientation(1, 1));

        log.setLength(0);
        map.place(2, 2, TerrainTiles.GRASS);

        final int corner = TerrainTiles.MUD_FIRST + BlobTiles.tile(AutoTileRules.ALL & ~AutoTileRules.NORTH_EAST);
        assertEquals(corner, map.get(1, 1));
        assertEquals(TileOrientation.NONE, map.getOrientation(1, 1));

        map.place(2, 2, MUD_VARIANT);

        assertEquals(MUD_VARIANT, map.get(2, 2));
        assertEquals(MUD_FULL, map.get(1, 1));
    }

    /**
     * A placed tile of a terrain takes its shape in one change, then the changed neighbors follow from north
     * clockwise; a placed tile of no terrain stays as given.
     */
    @Test
    void testPlaceOrder()
    {
        final int[][] layer = new int[3][3];
        for (final int[] row : layer)
        {
            Arrays.fill(row, MUD_FULL);
        }
        load(layer, true, false);

        map.place(1, 1, TerrainTiles.WATER_FIRST + TerrainTiles.FULL);

        assertEquals("1,1," + MUD_FULL + "," + (TerrainTiles.WATER_FIRST + BlobTiles.tile(0)) + ";", log.toString());

        log.setLength(0);
        map.place(1, 1, TerrainTiles.GRASS);

        final StringBuilder expected = new StringBuilder("1,1," + TerrainTiles.WATER_FIRST + "," + TerrainTiles.GRASS
                                                         + ";");
        for (int bit = 0; bit < 8; bit++)
        {
            final int x = 1 + BlobTiles.DX[bit];
            final int y = 1 + BlobTiles.DY[bit];
            final int opposite = 1 << (bit + 4) % 8;
            final int tile = TerrainTiles.MUD_FIRST + BlobTiles.tile(AutoTileRules.ALL & ~opposite);
            expected.append(x).append(',').append(y).append(',').append(MUD_FULL).append(',').append(tile).append(';');
        }
        assertEquals(expected.toString(), log.toString());
    }

    /**
     * On 100 seeded random layers of empty cells, grass, mud and water, the whole map takes the reference: the
     * notifications are the changed cells by rows from the bottom one; a second call changes nothing.
     *
     * @param mudJoinsWater {@code true} if the mud counts the water as its own.
     * @param waterJoinsMud {@code true} if the water counts the mud as its own.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "false, false", "true, false", "false, true", "true, true"
    })
    void testWholeMap(boolean mudJoinsWater, boolean waterJoinsMud)
    {
        for (long seed = 0; seed < LAYERS; seed++)
        {
            final RandomSource random = new RandomSource(seed);
            final int[][] layer = TerrainTiles.randomLayer(random,
                                                           1 + random.nextInt(MAX_SIDE),
                                                           1 + random.nextInt(MAX_SIDE));
            load(layer, mudJoinsWater, waterJoinsMud);
            final int[][] expected = TerrainTiles.reference(layer, mudJoinsWater, waterJoinsMud);

            map.autoTile();

            assertLayer(expected, seed);
            assertEquals(TileMapAutoTileTest.changes(layer, expected), log.toString(), SEED + seed);

            log.setLength(0);
            map.autoTile();
            assertEquals("", log.toString());
        }
    }

    /**
     * On 100 seeded random layers, auto-tiling the map by a grid of random cuts, then by random areas that overlap
     * and cross the edges, gives the result of the whole map.
     */
    @Test
    void testAreas()
    {
        for (long seed = 0; seed < LAYERS; seed++)
        {
            final RandomSource random = new RandomSource(seed);
            final int width = 1 + random.nextInt(MAX_SIDE);
            final int height = 1 + random.nextInt(MAX_SIDE);
            final int[][] layer = TerrainTiles.randomLayer(random, width, height);
            load(layer, true, false);
            final int[][] expected = TerrainTiles.reference(layer, true, false);

            final int cutX = random.nextInt(width);
            final int cutY = random.nextInt(height);
            autoTileArea(0, 0, Math.max(cutX, 1), Math.max(cutY, 1));
            autoTileArea(cutX, 0, width - cutX, Math.max(cutY, 1));
            autoTileArea(0, cutY, Math.max(cutX, 1), height - cutY);
            autoTileArea(cutX, cutY, width - cutX, height - cutY);

            assertLayer(expected, seed);
            assertEquals(TileMapAutoTileTest.changes(layer, expected),
                         TileMapAutoTileTest.sorted(log.toString(), width),
                         SEED + seed);

            load(layer, true, false);
            for (int a = 0; a < 40; a++)
            {
                final int tx = random.nextInt(width + 4) - 2;
                final int ty = random.nextInt(height + 4) - 2;
                if (tx < width && ty < height)
                {
                    map.autoTile(tx, ty, Math.max(1, 1 - tx) + random.nextInt(8), Math.max(1, 1 - ty) + random.nextInt(8));
                }
            }
            map.autoTile(-1, -1, width + 2, height + 2);

            assertLayer(expected, seed);
        }
    }

    /**
     * Auto-tiles an area of a positive size.
     *
     * @param tx The left cell.
     * @param ty The bottom cell.
     * @param width The width.
     * @param height The height.
     */
    private void autoTileArea(int tx, int ty, int width, int height)
    {
        if (width > 0 && height > 0)
        {
            map.autoTile(tx, ty, width, height);
        }
    }

    /**
     * On 100 seeded random layers auto-tiled first, random places of any tile and destroys keep the map equal to the
     * reference of its cells.
     */
    @Test
    void testPlaceAndDestroy()
    {
        for (long seed = 0; seed < LAYERS; seed++)
        {
            final RandomSource random = new RandomSource(seed);
            final int width = 1 + random.nextInt(MAX_SIDE);
            final int height = 1 + random.nextInt(MAX_SIDE);
            int[][] layer = TerrainTiles.randomLayer(random, width, height);
            load(layer, false, true);
            map.autoTile();
            layer = TerrainTiles.reference(layer, false, true);
            for (int step = 0; step < 20; step++)
            {
                final int tx = random.nextInt(width);
                final int ty = random.nextInt(height);
                final int tile = TerrainTiles.randomTile(random);
                layer[ty][tx] = tile;
                if (tile == TileMap.EMPTY)
                {
                    map.destroy(tx, ty);
                }
                else
                {
                    map.place(tx, ty, tile);
                }
                layer = TerrainTiles.reference(layer, false, true);
                assertLayer(layer, seed);
            }
        }
    }
}
