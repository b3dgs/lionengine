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
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Tests of {@link TileAdjacency}: the counts of the values and of the pairs of a map, the learning additive, the pairs
 * read back in the order first seen, another tileset and the refusals (REQ-MAP-024, ADR-0434).
 */
final class TileAdjacencyTest
{
    /** The value of the rock. */
    private static final int ROCK = TileClasses.valueOf(LearntTiles.ROCK, TileOrientation.NONE);
    /** The value of the grass. */
    private static final int GRASS = TileClasses.valueOf(LearntTiles.GRASS, TileOrientation.NONE);
    /** The value of the grass flipped. */
    private static final int GRASS_FLIPPED = TileClasses.valueOf(LearntTiles.GRASS, TileOrientation.FLIP_HORIZONTAL);
    /** The empty value. */
    private static final int EMPTY = TileClasses.EMPTY_VALUE;

    /** The maps of the test. */
    private LearntTiles tiles;
    /** The adjacency. */
    private TileAdjacency adjacency;

    /**
     * Creates the test.
     */
    TileAdjacencyTest()
    {
        super();
    }

    /**
     * Creates an adjacency of the test tileset.
     */
    @BeforeEach
    void prepare()
    {
        tiles = new LearntTiles();
        adjacency = new TileAdjacency(new TileClasses(tiles.map(".").getTileset()));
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
     * A map counts its values and its pairs of rows (left, right) and of columns (lower, upper); a neighbor outside
     * counts nothing; the pairs are read back in the order first seen.
     */
    @Test
    void testLearn()
    {
        final TileMap map = tiles.map(". 1h",
                                      "0 0");
        adjacency.learn(map);

        assertEquals(2, adjacency.getSeen(ROCK));
        assertEquals(1, adjacency.getSeen(GRASS_FLIPPED));
        assertEquals(1, adjacency.getSeen(EMPTY));
        assertEquals(0, adjacency.getSeen(GRASS));
        assertEquals(1, adjacency.getCount(TileAdjacency.HORIZONTAL, ROCK, ROCK));
        assertEquals(1, adjacency.getCount(TileAdjacency.HORIZONTAL, EMPTY, GRASS_FLIPPED));
        assertEquals(0, adjacency.getCount(TileAdjacency.HORIZONTAL, GRASS_FLIPPED, EMPTY));
        assertEquals(1, adjacency.getCount(TileAdjacency.VERTICAL, ROCK, EMPTY));
        assertEquals(1, adjacency.getCount(TileAdjacency.VERTICAL, ROCK, GRASS_FLIPPED));
        assertEquals(0, adjacency.getCount(TileAdjacency.VERTICAL, EMPTY, ROCK));
        assertEquals(0, adjacency.getCount(TileAdjacency.VERTICAL, ROCK, GRASS));

        assertEquals(2, adjacency.getPairs(TileAdjacency.HORIZONTAL));
        assertEquals(ROCK, adjacency.getPairFirst(TileAdjacency.HORIZONTAL, 0));
        assertEquals(ROCK, adjacency.getPairSecond(TileAdjacency.HORIZONTAL, 0));
        assertEquals(EMPTY, adjacency.getPairFirst(TileAdjacency.HORIZONTAL, 1));
        assertEquals(GRASS_FLIPPED, adjacency.getPairSecond(TileAdjacency.HORIZONTAL, 1));
        assertEquals(1, adjacency.getPairCount(TileAdjacency.HORIZONTAL, 1));
        assertEquals(2, adjacency.getPairs(TileAdjacency.VERTICAL));
        assertEquals(EMPTY, adjacency.getPairSecond(TileAdjacency.VERTICAL, 0));
    }

    /**
     * A second map adds its counts; the pairs keep the order first seen, past the first capacity.
     */
    @Test
    void testAdditive()
    {
        final TileMap map = tiles.map("0 0 1");
        adjacency.learn(map);
        adjacency.learn(map);

        assertEquals(4, adjacency.getSeen(ROCK));
        assertEquals(2, adjacency.getCount(TileAdjacency.HORIZONTAL, ROCK, ROCK));
        assertEquals(2, adjacency.getCount(TileAdjacency.HORIZONTAL, ROCK, GRASS));
        assertEquals(2, adjacency.getPairCount(TileAdjacency.HORIZONTAL, 1));
        assertEquals(0, adjacency.getPairs(TileAdjacency.VERTICAL));

        final StringBuilder row = new StringBuilder();
        for (int tile = 0; tile < LearntTiles.COUNT; tile++)
        {
            for (int other = 0; other < LearntTiles.COUNT; other++)
            {
                row.append(tile).append(' ').append(other).append(' ');
            }
        }
        adjacency.learn(tiles.map(row.toString().trim()));

        assertEquals(LearntTiles.COUNT * LearntTiles.COUNT, adjacency.getPairs(TileAdjacency.HORIZONTAL));
        assertEquals(ROCK, adjacency.getPairFirst(TileAdjacency.HORIZONTAL, 0));
        assertEquals(4, adjacency.getCount(TileAdjacency.HORIZONTAL, ROCK, GRASS));
    }

    /**
     * A map of another tileset, a {@code null} or closed map are refused and count nothing; so are a value, a direction
     * or an index of pair out of range.
     */
    @Test
    void testRefusals()
    {
        final TileMap other = tiles.map(LearntTiles.OTHER, "0 0");
        final TileMap closed = tiles.map("0 0");
        closed.close();

        assertThrows(IllegalArgumentException.class, () -> adjacency.learn(other));
        assertThrows(IllegalArgumentException.class, () -> adjacency.learn(null));
        assertThrows(IllegalStateException.class, () -> adjacency.learn(closed));
        assertEquals(0, adjacency.getSeen(ROCK));
        assertEquals(0, adjacency.getPairs(TileAdjacency.HORIZONTAL));

        assertThrows(IllegalArgumentException.class, () -> adjacency.getSeen(-2));
        assertThrows(IllegalArgumentException.class, () -> adjacency.getCount(2, ROCK, ROCK));
        assertThrows(IllegalArgumentException.class, () -> adjacency.getCount(TileAdjacency.VERTICAL, ROCK, -3));
        assertThrows(IllegalArgumentException.class, () -> adjacency.getPairs(-1));
        assertThrows(IndexOutOfBoundsException.class, () -> adjacency.getPairFirst(TileAdjacency.VERTICAL, 0));
        assertThrows(IndexOutOfBoundsException.class, () -> adjacency.getPairSecond(TileAdjacency.VERTICAL, -1));
        assertThrows(IllegalArgumentException.class, () -> adjacency.getPairCount(2, 0));
        assertThrows(IllegalArgumentException.class, () -> new TileAdjacency(null));
        assertSame(adjacency.getClasses(), adjacency.getClasses());
    }

    /**
     * A count stops at the largest {@code int}.
     */
    @Test
    void testIncrement()
    {
        assertEquals(2, TileAdjacency.increment(1));
        assertEquals(Integer.MAX_VALUE, TileAdjacency.increment(Integer.MAX_VALUE));
    }
}
