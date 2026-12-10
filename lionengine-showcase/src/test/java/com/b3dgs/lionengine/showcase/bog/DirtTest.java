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

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.tilemap.AutoTileRules;
import com.b3dgs.lionengine.tilemap.TileMap;

/**
 * Tests the shapes of the dirt of the ground (ADR-0314): a cell of mud or peat takes the shape of its neighbours of
 * dirt or under the water, the grass of the others at its edges, by the rules of the tileset of the ground; the full
 * shape keeps its tile; shaping again changes nothing; the drawn and the random maps are shaped.
 */
final class DirtTest
{
    /** Size of the test layers, in cells. */
    private static final int SIZE = 12;
    /** A plain mud, not the first variant. */
    private static final int MUD = Level.MUD + 1;

    /** The maps. */
    private Fixtures fixtures;
    /** The ground. */
    private TileMap ground;
    /** The water. */
    private TileMap water;
    /** The rules of the dirt. */
    private AutoTileRules rules;

    /**
     * Creates a ground of grass and an empty water over the tilesets of the maps.
     */
    @BeforeEach
    void open()
    {
        fixtures = new Fixtures();
        final Level model = fixtures.getMaps().getCrossing();
        rules = model.getMap(Level.GROUND_LAYER).getTileset().getAutoTileRules();
        ground = new TileMap(fixtures.getGroup(), model.getMap(Level.GROUND_LAYER).getTileset().getId(), SIZE, SIZE);
        ground.getTileset().setAutoTileRules(rules);
        water = new TileMap(fixtures.getGroup(), model.getMap(Level.WATER_LAYER).getTileset().getId(), SIZE, SIZE);
        for (int y = 0; y < SIZE; y++)
        {
            for (int x = 0; x < SIZE; x++)
            {
                ground.set(x, y, Level.GRASS);
            }
        }
    }

    /**
     * Closes the layers and the maps.
     */
    @AfterEach
    void close()
    {
        ground.close();
        water.close();
        fixtures.close();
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
     * A lone cell of mud is the shape of no neighbour, of peat the same shape of the peat.
     */
    @Test
    void testLone()
    {
        ground.set(2, 2, MUD);
        ground.set(8, 8, Dirt.PEAT);
        Dirt.shape(ground, water);
        assertEquals(Dirt.MUD_EDGE, ground.get(2, 2));
        assertEquals(Dirt.PEAT_EDGE, ground.get(8, 8));
        assertEquals(Level.GRASS, ground.get(3, 2));
        assertEquals(Dirt.MUD_EDGE, rules.match(0));
    }

    /**
     * A block of mud keeps its tile inside and takes its edges and corners from the grass around: the 8 cells of its
     * border are 8 shapes, each the rule of the dirt around it; shaping again changes nothing.
     */
    @Test
    void testBlock()
    {
        fill(MUD, 4, 4, 3, 3);
        Dirt.shape(ground, water);
        assertEquals(MUD, ground.get(5, 5));
        final Set<Integer> borders = new HashSet<>();
        for (int y = 4; y <= 6; y++)
        {
            for (int x = 4; x <= 6; x++)
            {
                if (x != 5 || y != 5)
                {
                    final int tile = ground.get(x, y);
                    assertTrue(Dirt.isShape(tile));
                    assertEquals(rules.match(Dirt.getMask(ground, water, x, y)), tile);
                    assertNotEquals(Dirt.MUD_EDGE + Dirt.FULL, tile);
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
        assertEquals(north, Dirt.getMask(ground, water, 5, 6));
        final int[] changes = new int[1];
        ground.setTileChangedListener((tx, ty, oldTile, newTile) -> changes[0]++);
        Dirt.shape(ground, water);
        assertEquals(0, changes[0]);
    }

    /**
     * Peat takes the shapes of the peat; mud and peat side by side show no grass between them; a cell of the full
     * shape that held a shape takes the plain tile of its dirt.
     */
    @Test
    void testPeat()
    {
        fill(Dirt.PEAT, 2, 2, 3, 3);
        fill(MUD, 5, 2, 1, 3);
        Dirt.shape(ground, water);
        assertEquals(Dirt.PEAT, ground.get(3, 3));
        assertEquals(Dirt.PEAT, ground.get(4, 3));
        final int mask = Dirt.getMask(ground, water, 4, 4);
        assertEquals(AutoTileRules.EAST, mask & AutoTileRules.EAST);
        assertEquals(rules.match(mask) - Dirt.MUD_EDGE + Dirt.PEAT_EDGE, ground.get(4, 4));
        final int west = ground.get(2, 3);
        assertTrue(west >= Dirt.PEAT_EDGE && west < Dirt.PEAT_EDGE + Level.SHAPES);
        fill(MUD, 1, 1, 6, 1);
        fill(MUD, 1, 5, 6, 1);
        fill(MUD, 1, 2, 1, 3);
        fill(MUD, 6, 2, 1, 3);
        Dirt.shape(ground, water);
        assertEquals(Dirt.PEAT, ground.get(2, 3));
        assertEquals(Dirt.PEAT, ground.get(2, 2));
        assertEquals(Dirt.PEAT, ground.get(4, 4));
    }

    /**
     * The water counts as dirt: a cell of mud in the water keeps its tile, a cell of mud on the shore shows the grass
     * on its side of the land only.
     */
    @Test
    void testWater()
    {
        for (int y = 0; y < SIZE; y++)
        {
            for (int x = 0; x < SIZE / 2; x++)
            {
                water.set(x, y, Level.SHAPES - 1);
            }
        }
        fill(MUD, 0, 0, SIZE / 2 + 1, SIZE);
        Dirt.shape(ground, water);
        assertEquals(MUD, ground.get(2, 5));
        assertEquals(MUD, ground.get(SIZE / 2 - 1, 5));
        final int shore = ground.get(SIZE / 2, 5);
        assertTrue(Dirt.isShape(shore));
        final int mask = Dirt.getMask(ground, water, SIZE / 2, 5);
        assertEquals(0, mask & (AutoTileRules.EAST | AutoTileRules.NORTH_EAST | AutoTileRules.SOUTH_EAST));
        assertEquals(AutoTileRules.WEST, mask & AutoTileRules.WEST);
    }

    /**
     * The drawn maps and a random map are shaped: every cell of dirt holds the shape of its neighbours, some at the
     * edge of the grass; the other ground is not touched.
     */
    @Test
    void testMaps()
    {
        final Maps maps = fixtures.getMaps();
        for (final Level level : List.of(maps.getCrossing(), maps.getBarrows(), maps.createMarsh(42L)))
        {
            final TileMap layer = level.getMap(Level.GROUND_LAYER);
            final TileMap wet = level.getMap(Level.WATER_LAYER);
            int shaped = 0;
            for (int y = 0; y < Level.SIZE; y++)
            {
                for (int x = 0; x < Level.SIZE; x++)
                {
                    final int tile = layer.get(x, y);
                    if (Dirt.getFamily(tile) >= 0)
                    {
                        final int rank = rules.match(Dirt.getMask(layer, wet, x, y)) - Dirt.MUD_EDGE;
                        assertEquals(rank != Dirt.FULL, Dirt.isShape(tile), x + " " + y);
                        shaped += Dirt.isShape(tile) ? 1 : 0;
                    }
                    else
                    {
                        assertTrue(tile < Dirt.MUD_EDGE, x + " " + y);
                    }
                }
            }
            assertTrue(shaped > 0);
        }
    }
}
