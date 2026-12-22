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
package com.b3dgs.lionengine.showcase.bog;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.tilemap.AutoTileRules;
import com.b3dgs.lionengine.tilemap.TileChangedListener;
import com.b3dgs.lionengine.tilemap.TileMap;

/**
 * Tests the shapes of the dirt of the ground (ADR-0314), given by the terrains of the rules of the tileset of the
 * ground and the auto-tiling of the engine (REQ-MAP-018, ADR-0318): a cell of mud or peat takes the shape of its
 * neighbours of dirt, the grass of the others at its edges; the full shape keeps a plain tile or a puddle; shaping
 * again changes nothing; the drawn and the random maps are shaped, their water over dirt. The masks are computed here,
 * independently of the engine.
 */
final class DirtTest
{
    /** The first tile of the shapes of the mud, the shape of rank {@code 0}. */
    static final int MUD_EDGE = 32;
    /** The first tile of the shapes of the peat. */
    static final int PEAT_EDGE = 80;
    /** The terrain of the mud in the rules of the ground, the first declared. */
    static final int MUD_TERRAIN = 0;
    /** The terrain of the peat in the rules of the ground. */
    static final int PEAT_TERRAIN = 1;
    /** The plain peat. */
    private static final int PEAT = 8;
    /** The rank of the full shape: every neighbour is dirt. */
    private static final int FULL = Level.SHAPES - 1;
    /** Size of the test layers, in cells. */
    private static final int SIZE = 12;
    /** A plain mud, not the first variant. */
    private static final int MUD = Level.MUD + 1;
    /** The seeds of random maps checked: 42 and seeds with lone cells of water. */
    private static final long[] SEEDS =
    {
        42L, 6L, 17L, 78L
    };
    /** Horizontal offset of each neighbour, by bit of the mask: north, then clockwise. */
    private static final int[] NEIGHBOUR_X =
    {
        0, 1, 1, 1, 0, -1, -1, -1
    };
    /** Vertical offset of each neighbour, by bit of the mask: north, then clockwise. */
    private static final int[] NEIGHBOUR_Y =
    {
        1, 1, 0, -1, -1, -1, 0, 1
    };

    /** The maps. */
    private Fixtures fixtures;
    /** The ground. */
    private TileMap ground;
    /** The rules of the dirt. */
    private AutoTileRules rules;

    /**
     * Creates a ground of grass over the tileset of the maps.
     */
    @BeforeEach
    void open()
    {
        fixtures = new Fixtures();
        final Level model = fixtures.getMaps().getCrossing();
        rules = model.getMap(Level.GROUND_LAYER).getTileset().getAutoTileRules();
        ground = new TileMap(fixtures.getGroup(), model.getMap(Level.GROUND_LAYER).getTileset().getId(), SIZE, SIZE);
        ground.getTileset().setAutoTileRules(rules);
        for (int y = 0; y < SIZE; y++)
        {
            for (int x = 0; x < SIZE; x++)
            {
                ground.set(x, y, Level.GRASS);
            }
        }
    }

    /**
     * Closes the layer and the maps.
     */
    @AfterEach
    void close()
    {
        ground.close();
        fixtures.close();
    }

    /**
     * Tells whether a tile of the ground is dirt: mud, a puddle or peat, plain or of a shape.
     *
     * @param tile The tile.
     * @return {@code true} if it is dirt.
     */
    private static boolean isDirt(int tile)
    {
        return tile >= Level.MUD && tile <= PEAT + 1 || tile == 14 || tile == 15 || isShape(tile);
    }

    /**
     * Tells whether a tile of the ground is a shape of the mud or of the peat.
     *
     * @param tile The tile.
     * @return {@code true} if it is a shape.
     */
    private static boolean isShape(int tile)
    {
        return tile >= MUD_EDGE && tile < MUD_EDGE + Level.SHAPES || tile >= PEAT_EDGE && tile < PEAT_EDGE + Level.SHAPES;
    }

    /**
     * Returns the mask of the dirt around a cell: a bit for each neighbour, north then clockwise, set when it is dirt
     * or outside the map.
     *
     * @param layer The layer of the ground.
     * @param x The column.
     * @param y The row.
     * @return The mask.
     */
    private static int getMask(TileMap layer, int x, int y)
    {
        int mask = 0;
        for (int bit = 0; bit < NEIGHBOUR_X.length; bit++)
        {
            final int nx = x + NEIGHBOUR_X[bit];
            final int ny = y + NEIGHBOUR_Y[bit];
            final boolean outside = nx < 0 || ny < 0 || nx >= layer.getWidth() || ny >= layer.getHeight();
            if (outside || isDirt(layer.get(nx, ny)))
            {
                mask |= 1 << bit;
            }
        }
        return mask;
    }

    /**
     * Fills a block of the ground.
     *
     * @param tile The tile.
     * @param left The first column.
     * @param bottom The first row.
     * @param width The columns.
     * @param height The rows.
     */
    private void fill(int tile, int left, int bottom, int width, int height)
    {
        for (int y = bottom; y < bottom + height; y++)
        {
            for (int x = left; x < left + width; x++)
            {
                ground.set(x, y, tile);
            }
        }
    }

    /**
     * The rules of the ground: two terrains, the mud with its puddles and the peat, each counting the other; the plain
     * tiles and the puddles variants of the first plain tile, which the full shape gives; the same shape of the peat
     * {@value #PEAT_EDGE} minus {@value #MUD_EDGE} tiles further; the other ground of no terrain.
     */
    @Test
    void testRules()
    {
        assertTrue(rules.hasTerrains());
        assertTrue(rules.joins(MUD_TERRAIN, PEAT_TERRAIN));
        assertTrue(rules.joins(PEAT_TERRAIN, MUD_TERRAIN));
        for (int tile = 0; tile < PEAT_EDGE + Level.SHAPES; tile++)
        {
            final int expected;
            if (!isDirt(tile))
            {
                expected = AutoTileRules.NO_TERRAIN;
            }
            else
            {
                expected = tile == PEAT || tile == PEAT + 1 || tile >= PEAT_EDGE ? PEAT_TERRAIN : MUD_TERRAIN;
            }
            assertEquals(expected, rules.getTerrain(tile), "Tile " + tile);
        }
        for (final int variant : new int[]
        {
            Level.MUD + 1, Level.MUD + 2, Level.MUD + 3, 14, 15
        })
        {
            assertEquals(Level.MUD, rules.getBaseTile(variant));
        }
        assertEquals(PEAT, rules.getBaseTile(PEAT + 1));
        assertEquals(MUD_EDGE + FULL, rules.getBaseTile(MUD_EDGE + FULL));
        for (int mask = 0; mask <= AutoTileRules.ALL; mask++)
        {
            final int mud = rules.match(MUD_TERRAIN, mask);
            final int peat = rules.match(PEAT_TERRAIN, mask);
            assertEquals(mud == Level.MUD, peat == PEAT);
            assertTrue(mud == Level.MUD || mud - MUD_EDGE == peat - PEAT_EDGE && mud - MUD_EDGE < FULL);
        }
        assertEquals(MUD_EDGE, rules.match(MUD_TERRAIN, 0));
        assertEquals(Level.MUD, rules.match(MUD_TERRAIN, AutoTileRules.ALL));
    }

    /**
     * A lone cell of mud is the shape of no neighbour, of peat the same shape of the peat.
     */
    @Test
    void testLone()
    {
        ground.set(2, 2, MUD);
        ground.set(8, 8, PEAT);
        ground.autoTile();
        assertEquals(MUD_EDGE, ground.get(2, 2));
        assertEquals(PEAT_EDGE, ground.get(8, 8));
        assertEquals(Level.GRASS, ground.get(3, 2));
    }

    /**
     * A block of mud keeps its tile inside and takes its edges and corners from the grass around: the 8 cells of its
     * border are 8 shapes, each the rule of the dirt around it; shaping again changes nothing.
     */
    @Test
    void testBlock()
    {
        fill(MUD, 4, 4, 3, 3);
        ground.autoTile();
        assertEquals(MUD, ground.get(5, 5));
        final Set<Integer> borders = new HashSet<>();
        for (int y = 4; y <= 6; y++)
        {
            for (int x = 4; x <= 6; x++)
            {
                if (x != 5 || y != 5)
                {
                    final int tile = ground.get(x, y);
                    assertTrue(isShape(tile));
                    assertEquals(rules.match(MUD_TERRAIN, getMask(ground, x, y)), tile);
                    assertNotEquals(MUD_EDGE + FULL, tile);
                    borders.add(Integer.valueOf(tile));
                }
            }
        }
        assertEquals(8, borders.size());
        final int north = AutoTileRules.EAST
                          | AutoTileRules.SOUTH_EAST
                          | AutoTileRules.SOUTH
                          | AutoTileRules.SOUTH_WEST
                          | AutoTileRules.WEST;
        assertEquals(north, getMask(ground, 5, 6));
        final int[] changes = new int[1];
        ground.addTileChangedListener((tx, ty, oldTile, newTile) -> changes[0]++);
        ground.autoTile();
        assertEquals(0, changes[0]);
    }

    /**
     * Peat takes the shapes of the peat; mud and peat side by side show no grass between them; a cell of the full
     * shape that held a shape takes the plain tile of its dirt.
     */
    @Test
    void testPeat()
    {
        fill(PEAT, 2, 2, 3, 3);
        fill(MUD, 5, 2, 1, 3);
        ground.autoTile();
        assertEquals(PEAT, ground.get(3, 3));
        assertEquals(PEAT, ground.get(4, 3));
        final int mask = getMask(ground, 4, 4);
        assertEquals(AutoTileRules.EAST, mask & AutoTileRules.EAST);
        assertEquals(rules.match(MUD_TERRAIN, mask) - MUD_EDGE + PEAT_EDGE, ground.get(4, 4));
        final int west = ground.get(2, 3);
        assertTrue(west >= PEAT_EDGE && west < PEAT_EDGE + Level.SHAPES);
        fill(MUD, 1, 1, 6, 1);
        fill(MUD, 1, 5, 6, 1);
        fill(MUD, 1, 2, 1, 3);
        fill(MUD, 6, 2, 1, 3);
        ground.autoTile();
        assertEquals(PEAT, ground.get(2, 3));
        assertEquals(PEAT, ground.get(2, 2));
        assertEquals(PEAT, ground.get(4, 4));
    }

    /**
     * The water lies over mud: a cell of mud under the water keeps its tile, a cell of mud on the shore shows the grass
     * on its side of the land only; the other ground is never changed.
     */
    @Test
    void testShore()
    {
        fill(MUD, 0, 0, SIZE / 2 + 1, SIZE);
        ground.set(SIZE - 1, 0, Level.MOSS);
        ground.autoTile();
        assertEquals(MUD, ground.get(2, 5));
        assertEquals(MUD, ground.get(SIZE / 2 - 1, 5));
        final int shore = ground.get(SIZE / 2, 5);
        assertTrue(isShape(shore));
        final int mask = getMask(ground, SIZE / 2, 5);
        assertEquals(0, mask & (AutoTileRules.EAST | AutoTileRules.NORTH_EAST | AutoTileRules.SOUTH_EAST));
        assertEquals(AutoTileRules.WEST, mask & AutoTileRules.WEST);
        assertEquals(Level.MOSS, ground.get(SIZE - 1, 0));
        assertEquals(Level.GRASS, ground.get(SIZE / 2 + 1, 5));
    }

    /**
     * The drawn maps and random maps are shaped: every cell of dirt holds the shape of its neighbours, some at the edge
     * of the grass, the full shape a plain tile or a puddle; the other ground is not touched; every cell of water lies
     * over dirt; shaping again changes nothing.
     */
    @Test
    void testMaps()
    {
        final Maps maps = fixtures.getMaps();
        final List<Level> levels = new ArrayList<>(List.of(maps.getCrossing(), maps.getBarrows()));
        for (final long seed : SEEDS)
        {
            levels.add(maps.createRandom(seed));
        }
        for (final Level level : levels)
        {
            final TileMap layer = level.getMap(Level.GROUND_LAYER);
            final TileMap water = level.getMap(Level.WATER_LAYER);
            int shaped = 0;
            for (int y = 0; y < Level.SIZE; y++)
            {
                for (int x = 0; x < Level.SIZE; x++)
                {
                    final int tile = layer.get(x, y);
                    if (isDirt(tile))
                    {
                        final int mask = getMask(layer, x, y);
                        final boolean full = rules.match(MUD_TERRAIN, mask) == Level.MUD;
                        assertEquals(!full, isShape(tile), x + " " + y);
                        assertEquals(rules.match(rules.getTerrain(tile), mask), rules.getBaseTile(tile), x + " " + y);
                        shaped += isShape(tile) ? 1 : 0;
                    }
                    else
                    {
                        assertTrue(tile < MUD_EDGE, x + " " + y);
                        assertTrue(water.isEmpty(x, y), x + " " + y);
                    }
                }
            }
            assertTrue(shaped > 0);
            final int[] changes = new int[1];
            final TileChangedListener counter = (tx, ty, oldTile, newTile) -> changes[0]++;
            layer.addTileChangedListener(counter);
            layer.autoTile();
            layer.removeTileChangedListener(counter);
            assertEquals(0, changes[0]);
        }
    }
}
