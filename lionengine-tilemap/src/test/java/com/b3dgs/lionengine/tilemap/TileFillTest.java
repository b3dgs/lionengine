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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.physics.TileSides;

/**
 * Tests of {@link TileFill}: a map learnt, a part of it erased then filled, every pair of neighbors of the cells filled
 * seen in the learning; the same seed giving the same map and report; the cells outside never changed; a class without
 * value seen and a shape where nothing fits reported; the listener told of each change in order; the refusals
 * (REQ-MAP-024, owner decision 1 A, ADR-0434).
 */
final class TileFillTest
{
    /** The source map, the top row first: a ground with a grass line, a slope, planks and a sky of two tiles. */
    private static final String[] SOURCE =
    {
        "2 2 3 2 2 2 2 3 2 2 2 2", "2 4 4 4 2 2 2 2 2 4 4 2", "2 2 2 2 2 5 1 1 2 2 2 2", "1 1 1 1 1 0 0 0 1 1 1 1",
        "0 0 0 0 0 0 0 0 0 0 0 0", "0 0 0 0 0 0 0 0 0 0 0 0"
    };
    /** The column of the hole. */
    private static final int HOLE_X = 2;
    /** The row of the hole. */
    private static final int HOLE_Y = 1;
    /** The width of the hole. */
    private static final int HOLE_WIDTH = 6;
    /** The height of the hole. */
    private static final int HOLE_HEIGHT = 4;

    /** The maps of the test. */
    private LearntTiles tiles;
    /** The classes of the test tileset. */
    private TileClasses classes;
    /** The adjacency learnt from the source. */
    private TileAdjacency adjacency;
    /** The fill of the adjacency. */
    private TileFill fill;

    /**
     * Creates the test.
     */
    TileFillTest()
    {
        super();
    }

    /**
     * Learns the source map.
     */
    @BeforeEach
    void prepare()
    {
        tiles = new LearntTiles();
        final TileMap source = tiles.map(SOURCE);
        classes = new TileClasses(source.getTileset());
        adjacency = new TileAdjacency(classes);
        adjacency.learn(source);
        fill = new TileFill(adjacency);
    }

    /**
     * Closes the maps.
     */
    @AfterEach
    void release()
    {
        tiles.close();
    }

    /**
     * The hole erased then filled with the classes of its cells: every pair of the cells filled, inside the hole and
     * on its border, was seen; each cell has its class; the cells outside are unchanged; nothing is reported.
     */
    @Test
    void testFill()
    {
        final TileMap map = tiles.map(SOURCE);
        final int[] types = classesOf(map, HOLE_X, HOLE_Y, HOLE_WIDTH, HOLE_HEIGHT);
        erase(map);
        final String before = LearntTiles.text(map);

        final TileFillResult result = fill.fill(map, HOLE_X, HOLE_Y, HOLE_WIDTH, HOLE_HEIGHT, types, 1L);

        assertEquals(HOLE_WIDTH * HOLE_HEIGHT, result.getCells());
        assertEquals(0, result.getReported());
        assertFalse(result.isRelaxed());
        assertAllSeen(map);
        for (int i = 0; i < types.length; i++)
        {
            final int x = HOLE_X + i % HOLE_WIDTH;
            final int y = HOLE_Y + i / HOLE_WIDTH;
            assertEquals(types[i], classes.classOf(TileClasses.valueAt(map, x, y)));
        }
        assertOutsideKept(before, LearntTiles.text(map));
    }

    /**
     * The same seed gives the same map and report; the cells of any class filled differ for some seeds.
     */
    @Test
    void testSeed()
    {
        final int[] any = new int[HOLE_WIDTH * 2];
        Arrays.fill(any, TileFill.ANY);
        final Set<String> results = new HashSet<>();
        for (long seed = 0L; seed < 20L; seed++)
        {
            final TileMap first = tiles.map(SOURCE);
            final TileMap second = tiles.map(SOURCE);
            final TileFillResult a = fill.fill(first, HOLE_X, 3, HOLE_WIDTH, 2, any, seed);
            final TileFillResult b = fill.fill(second, HOLE_X, 3, HOLE_WIDTH, 2, any, seed);

            assertEquals(LearntTiles.text(first), LearntTiles.text(second));
            assertEquals(a.getChanged(), b.getChanged());
            assertEquals(a.getReported(), b.getReported());
            assertEquals(a.getUndone(), b.getUndone());
            assertAllSeen(first);
            results.add(LearntTiles.text(first));
            first.close();
            second.close();
        }
        assertTrue(results.size() > 1, () -> "Results: " + results.size());
    }

    /**
     * Each real change is told to the listener, rows from the bottom, each from the left, as the result lists them; a
     * fill from the listener is refused, the map unchanged by it.
     */
    @Test
    void testListener()
    {
        final TileMap map = tiles.map(SOURCE);
        final int[] types = classesOf(map, HOLE_X, HOLE_Y, HOLE_WIDTH, HOLE_HEIGHT);
        erase(map);
        final List<int[]> changes = new ArrayList<>();
        map.addTileChangedListener((tx, ty, oldTile, newTile) -> changes.add(new int[]
        {
            tx, ty
        }));

        final TileFillResult result = fill.fill(map, HOLE_X, HOLE_Y, HOLE_WIDTH, HOLE_HEIGHT, types, 2L);

        assertEquals(result.getChanged(), changes.size());
        for (int i = 0; i < changes.size(); i++)
        {
            assertEquals(result.getChangedX(i), changes.get(i)[0]);
            assertEquals(result.getChangedY(i), changes.get(i)[1]);
            if (i > 0)
            {
                final int[] previous = changes.get(i - 1);
                final boolean ordered = previous[1] < changes.get(i)[1]
                                        || previous[1] == changes.get(i)[1] && previous[0] < changes.get(i)[0];
                assertTrue(ordered);
            }
        }

        final TileMap other = tiles.map(SOURCE);
        final int[] all = new int[1];
        Arrays.fill(all, TileFill.ANY);
        final List<RuntimeException> refused = new ArrayList<>();
        other.addTileChangedListener((tx, ty, oldTile, newTile) -> refused.add(assertThrows(IllegalStateException.class,
                                                                                            () -> fill.fill(other,
                                                                                                            0,
                                                                                                            5,
                                                                                                            1,
                                                                                                            1,
                                                                                                            all,
                                                                                                            1L))));
        other.set(0, 0, TileMap.EMPTY);

        assertEquals(1, refused.size());
        assertEquals(LearntTiles.SKY, other.get(0, 5));
    }

    /**
     * A cell of a class no value of which was seen is left unchanged and reported; kept cells are not filled.
     */
    @Test
    void testUnseenClass()
    {
        final TileMap map = tiles.map(SOURCE);
        final int wall = classes.classOf(TileClasses.valueOf(LearntTiles.WALL, TileOrientation.NONE));
        final int[] types =
        {
            TileFill.KEEP, wall, TileFill.KEEP
        };
        map.set(1, 4, LearntTiles.CLOUD);

        final TileFillResult result = fill.fill(map, 0, 4, 3, 1, types, 1L);

        assertEquals(1, result.getCells());
        assertEquals(0, result.getChanged());
        assertEquals(1, result.getReported());
        assertEquals(1, result.getReportedX(0));
        assertEquals(4, result.getReportedY(0));
        assertTrue(result.isUnfilled(0));
        assertEquals(LearntTiles.CLOUD, map.get(1, 4));
    }

    /**
     * Where nothing fits, each cell takes the value of its class with the fewest unseen pairs and is reported with
     * them; a cell whose pairs were seen is not reported.
     */
    @Test
    void testNothingFits()
    {
        final TileAdjacency rocks = new TileAdjacency(classes);
        rocks.learn(tiles.map("0 0 0"));
        final TileMap map = tiles.map("1 . . 0");
        final int solid = classes.classOf(TileClasses.valueOf(LearntTiles.ROCK, TileOrientation.NONE));

        final TileFillResult result = new TileFill(rocks).fill(map, 1, 0, 2, 1, new int[]
        {
            solid, solid
        }, 1L);

        assertTrue(result.isRelaxed());
        assertEquals("1 0 0 0\n", LearntTiles.text(map));
        assertEquals(1, result.getReported());
        assertEquals(1, result.getReportedX(0));
        assertEquals(TileSides.LEFT, result.getUnseenSides(0));
        assertFalse(result.isUnfilled(0));
        assertEquals(2, result.getChanged());
    }

    /**
     * Where nothing fits and several values have as few unseen pairs and the same count, the seeded draw chooses, the
     * same for the same seed.
     */
    @Test
    void testTies()
    {
        final TileAdjacency pair = new TileAdjacency(classes);
        pair.learn(tiles.map("0 1"));
        final int solid = classes.classOf(TileClasses.valueOf(LearntTiles.ROCK, TileOrientation.NONE));
        final Set<Integer> chosen = new HashSet<>();
        for (long seed = 0L; seed < 16L; seed++)
        {
            final TileMap map = tiles.map("2 . 2");
            final TileFillResult result = new TileFill(pair).fill(map, 1, 0, 1, 1, new int[]
            {
                solid
            }, seed);

            assertEquals(TileSides.LEFT | TileSides.RIGHT, result.getUnseenSides(0));
            final TileMap again = tiles.map("2 . 2");
            new TileFill(pair).fill(again, 1, 0, 1, 1, new int[]
            {
                solid
            }, seed);
            assertEquals(map.get(1, 0), again.get(1, 0));
            chosen.add(Integer.valueOf(map.get(1, 0)));
        }
        assertEquals(Set.of(Integer.valueOf(LearntTiles.ROCK), Integer.valueOf(LearntTiles.GRASS)), chosen);
    }

    /**
     * A {@code null}, closed or other map, a size not positive, a rectangle not inside the map, classes {@code null},
     * of another number or out of range are refused, nothing changed.
     */
    @Test
    void testRefusals()
    {
        final TileMap map = tiles.map(SOURCE);
        final TileMap other = tiles.map(LearntTiles.OTHER, SOURCE);
        final TileMap closed = tiles.map(SOURCE);
        closed.close();
        final int[] one =
        {
            TileFill.ANY
        };
        final int[] high =
        {
            classes.getCount()
        };
        final int[] low =
        {
            TileFill.KEEP - 1
        };
        final String before = LearntTiles.text(map);

        assertThrows(IllegalArgumentException.class, () -> fill.fill(null, 0, 0, 1, 1, one, 1L));
        assertThrows(IllegalArgumentException.class, () -> fill.fill(other, 0, 0, 1, 1, one, 1L));
        assertThrows(IllegalStateException.class, () -> fill.fill(closed, 0, 0, 1, 1, one, 1L));
        assertThrows(IllegalArgumentException.class, () -> fill.fill(map, 0, 0, 0, 1, one, 1L));
        assertThrows(IllegalArgumentException.class, () -> fill.fill(map, 0, 0, 1, -1, one, 1L));
        assertThrows(IndexOutOfBoundsException.class, () -> fill.fill(map, -1, 0, 1, 1, one, 1L));
        assertThrows(IndexOutOfBoundsException.class, () -> fill.fill(map, 12, 0, 1, 1, one, 1L));
        assertThrows(IndexOutOfBoundsException.class, () -> fill.fill(map, 0, 5, 1, 2, one, 1L));
        assertThrows(IndexOutOfBoundsException.class, () -> fill.fill(map, 0, -1, 1, 1, one, 1L));
        assertThrows(IllegalArgumentException.class, () -> fill.fill(map, 0, 0, 1, 1, null, 1L));
        assertThrows(IllegalArgumentException.class, () -> fill.fill(map, 0, 0, 2, 1, one, 1L));
        assertThrows(IllegalArgumentException.class, () -> fill.fill(map, 0, 0, 1, 1, high, 1L));
        assertThrows(IllegalArgumentException.class, () -> fill.fill(map, 0, 0, 1, 1, low, 1L));
        assertThrows(IllegalArgumentException.class, () -> new TileFill(null));
        assertEquals(before, LearntTiles.text(map));

        final TileFillResult result = fill.fill(map, 0, 0, 1, 1, one, 1L);
        assertThrows(IndexOutOfBoundsException.class, () -> result.getChangedX(0));
        assertThrows(IndexOutOfBoundsException.class, () -> result.getChangedY(-1));
        assertThrows(IndexOutOfBoundsException.class, () -> result.getReportedX(0));
        assertThrows(IndexOutOfBoundsException.class, () -> result.getReportedY(0));
        assertThrows(IndexOutOfBoundsException.class, () -> result.getUnseenSides(0));
        assertThrows(IndexOutOfBoundsException.class, () -> result.isUnfilled(0));
        assertEquals(0, result.getUndone());
    }

    /**
     * Asserts that every pair of neighbors of a map was seen in the learning.
     *
     * @param map The map.
     */
    private void assertAllSeen(TileMap map)
    {
        for (int ty = 0; ty < map.getHeight(); ty++)
        {
            for (int tx = 0; tx < map.getWidth(); tx++)
            {
                final int value = TileClasses.valueAt(map, tx, ty);
                if (tx + 1 < map.getWidth())
                {
                    final int right = TileClasses.valueAt(map, tx + 1, ty);
                    assertTrue(adjacency.getCount(TileAdjacency.HORIZONTAL, value, right) > 0, tx + ", " + ty);
                }
                if (ty + 1 < map.getHeight())
                {
                    final int upper = TileClasses.valueAt(map, tx, ty + 1);
                    assertTrue(adjacency.getCount(TileAdjacency.VERTICAL, value, upper) > 0, tx + ", " + ty);
                }
            }
        }
    }

    /**
     * Asserts that the cells outside the hole are the same in two texts of the map.
     *
     * @param before The text before the fill.
     * @param after The text after the fill.
     */
    private static void assertOutsideKept(String before, String after)
    {
        final String[] rowsBefore = before.split("\n");
        final String[] rowsAfter = after.split("\n");
        for (int i = 0; i < rowsBefore.length; i++)
        {
            final int ty = rowsBefore.length - 1 - i;
            final String[] cellsBefore = rowsBefore[i].split(" ");
            final String[] cellsAfter = rowsAfter[i].split(" ");
            for (int tx = 0; tx < cellsBefore.length; tx++)
            {
                final boolean inside = tx >= HOLE_X && tx < HOLE_X + HOLE_WIDTH && ty >= HOLE_Y
                                       && ty < HOLE_Y + HOLE_HEIGHT;
                if (!inside)
                {
                    assertEquals(cellsBefore[tx], cellsAfter[tx], tx + ", " + ty);
                }
            }
        }
    }

    /**
     * Returns the classes of the cells of a rectangle.
     *
     * @param map The map.
     * @param tx The column.
     * @param ty The row.
     * @param width The width.
     * @param height The height.
     * @return The classes, rows from the bottom.
     */
    private int[] classesOf(TileMap map, int tx, int ty, int width, int height)
    {
        final int[] types = new int[width * height];
        for (int i = 0; i < types.length; i++)
        {
            types[i] = classes.classOf(TileClasses.valueAt(map, tx + i % width, ty + i / width));
        }
        return types;
    }

    /**
     * Empties the hole.
     *
     * @param map The map.
     */
    private static void erase(TileMap map)
    {
        for (int i = 0; i < HOLE_WIDTH * HOLE_HEIGHT; i++)
        {
            map.clear(HOLE_X + i % HOLE_WIDTH, HOLE_Y + i / HOLE_WIDTH);
        }
    }
}
