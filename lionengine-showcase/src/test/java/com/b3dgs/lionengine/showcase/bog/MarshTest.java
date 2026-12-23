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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.tilemap.TileChangedListener;
import com.b3dgs.lionengine.tilemap.TileMap;

/**
 * Tests of the random maps (real-time-strategy.md, "Maps", ADR-0283, ADR-0296): 200 seeds give maps fair by a half turn
 * that pass every check, their starts and mines where the rules put them, auto-tiled; the same seed gives the same map,
 * over the four tilesets of the drawn maps, showing the same pixels as over the one tileset before the split.
 */
final class MarshTest
{
    /** Seeds tried. */
    private static final int SEEDS = 200;
    /** The seed of the map whose pixels are compared. */
    private static final long SEED = 42L;
    /**
     * The pixels each layer of the map of {@link #SEED} shows, hashed by {@link LayerPixels}, by layer: the water and
     * the crags as over the one tileset before the split (ADR-0283 decision 4); the ground with the shapes of its dirt
     * and the forest of 9 pieces as ADR-0314 draws them.
     */
    private static final List<String> PIXELS = List.of("6d0db66ee4681217",
                                                       "47d02d807b43392b",
                                                       "e2fa008e85a2d0e7",
                                                       "b641a46893124711");

    /** The maps. */
    private final Fixtures fixtures = new Fixtures();

    /**
     * Releases the maps.
     */
    @AfterEach
    void close()
    {
        fixtures.close();
    }

    /**
     * Copies the tiles of the layers of a level.
     *
     * @param level The level.
     * @return The tiles, layer by layer, row by row from the bottom, {@code -1} for an empty cell.
     */
    private static int[] tiles(Level level)
    {
        final int[] tiles = new int[Level.NAMES.size() * Level.SIZE * Level.SIZE];
        int index = 0;
        for (int layer = 0; layer < Level.NAMES.size(); layer++)
        {
            final TileMap map = level.getMap(layer);
            for (int y = 0; y < Level.SIZE; y++)
            {
                for (int x = 0; x < Level.SIZE; x++)
                {
                    tiles[index] = map.isEmpty(x, y) ? -1 : map.get(x, y);
                    index++;
                }
            }
        }
        return tiles;
    }

    /**
     * Checks a random map: the mirror, the starts, the mines, the checks and the auto-tiling.
     *
     * @param level The map.
     * @param seed Its seed, for the messages.
     */
    private static void check(Level level, long seed)
    {
        for (int layer = Level.WATER_LAYER; layer <= Level.FOREST_LAYER; layer++)
        {
            final TileMap map = level.getMap(layer);
            for (int y = 0; y < Level.SIZE; y++)
            {
                for (int x = 0; x < Level.SIZE; x++)
                {
                    assertEquals(map.isEmpty(x, y), map.isEmpty(Level.SIZE - 1 - x, Level.SIZE - 1 - y));
                }
            }
        }
        final int x = level.getStartX(1);
        final int y = level.getStartY(1);
        assertTrue(x >= RandomMap.START_MIN && x <= RandomMap.START_MAX);
        assertTrue(y >= RandomMap.START_MIN && y <= RandomMap.START_MAX);
        assertEquals(Level.SIZE - Mine.SIZE - x, level.getStartX(2));
        assertEquals(Side.COUNT * 2, level.getMines().size());
        final MineSpot middle = level.getMines().get(2);
        assertTrue(Math.abs(middle.y() + Mine.SIZE / 2.0 - RandomMap.MIDDLE) <= RandomMap.MIDDLE_REACH,
                   () -> "seed " + seed);
        assertNull(Fixtures.check(level).findProblem(), () -> "seed " + seed);
        final int[] changes = new int[1];
        final TileChangedListener counter = (tx, ty, oldTile, newTile) -> changes[0]++;
        for (int layer = Level.WATER_LAYER; layer <= Level.FOREST_LAYER; layer++)
        {
            level.getMap(layer).addTileChangedListener(counter);
            level.getMap(layer).autoTile();
            level.getMap(layer).removeTileChangedListener(counter);
        }
        assertEquals(0, changes[0]);
    }

    /**
     * Two hundred seeds give maps that pass every check.
     */
    @Test
    void testSeeds()
    {
        for (long seed = 0L; seed < SEEDS; seed++)
        {
            final Level level = fixtures.getMaps().createRandom(seed);
            assertNotNull(level, () -> "no map");
            check(level, seed);
        }
    }

    /**
     * The same seed gives the same map; another seed another map.
     */
    @Test
    void testSameSeed()
    {
        final int[] first = tiles(fixtures.getMaps().createRandom(42L));
        final int[] other = tiles(fixtures.getMaps().createRandom(1042L));
        final int[] again = tiles(fixtures.getMaps().createRandom(42L));
        assertArrayEquals(first, again);
        assertFalse(Arrays.equals(first, other));
    }

    /**
     * A random map is written over the tileset of each layer of the drawn maps (ADR-0296) and shows the pixels
     * recorded (the ground and the forest as redrawn by ADR-0314).
     */
    @Test
    void testSamePixels()
    {
        final Level level = fixtures.getMaps().createRandom(SEED);
        for (int layer = 0; layer < Level.NAMES.size(); layer++)
        {
            assertEquals(fixtures.getMaps().getCrossing().getMap(layer).getTileset().getId(),
                         level.getMap(layer).getTileset().getId());
            assertEquals(PIXELS.get(layer), LayerPixels.hash(level.getMap(layer)), Level.NAMES.get(layer));
        }
    }
}
