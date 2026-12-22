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
package com.b3dgs.lionengine.showcase.reef;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.RandomSource;

/**
 * Test {@link Maze}, {@link MazeLayouts} and {@link MazeGenerator}: the crafted layouts and many random ones are
 * playable, symmetric and complete; the tunnels wrap; broken layouts are refused (ADR-0112).
 */
final class MazeTest
{
    /** Number of random layouts checked. */
    private static final int RANDOM_LAYOUTS = 200;
    /** Sea stars of a maze. */
    private static final int STARS = 4;

    /**
     * Checks that the distance of a tile to the exit is the one of a shortest way: one step more than a neighbour, and
     * never more than one step from any neighbour, through the door and the tunnels.
     *
     * @param maze The maze.
     * @param tile The tile.
     */
    private static void assertShortest(Maze maze, int tile)
    {
        final int distance = maze.getDistanceToExit(tile);
        if (maze.canEnter(tile, true) && distance != Maze.FAR && distance > 0)
        {
            boolean closer = false;
            for (final Direction direction : Direction.MOVES)
            {
                final int next = Maze.step(tile, direction);
                if (maze.canEnter(next, true))
                {
                    final int other = maze.getDistanceToExit(next);
                    assertTrue(other >= distance - 1, maze.getKey() + " " + tile);
                    closer |= other == distance - 1;
                }
            }
            assertTrue(closer, maze.getKey() + " " + tile);
        }
    }

    /**
     * Checks that a maze is complete: every corridor reaches the exit of the house and its center, the walls and the
     * items are symmetric, there are four sea stars and many pearls, and the spawns are on corridors.
     *
     * @param maze The maze.
     */
    private static void assertComplete(Maze maze)
    {
        int stars = 0;
        int pearls = 0;
        for (int tile = 0; tile < Maze.SIZE; tile++)
        {
            final int x = Maze.getX(tile);
            final int y = Maze.getY(tile);
            final int mirror = Maze.tile(Maze.WIDTH - 1 - x, y);
            assertEquals(maze.isWall(x, y), maze.isWall(Maze.WIDTH - 1 - x, y), maze.getKey() + " " + x + "," + y);
            assertEquals(maze.hasPearl(tile), maze.hasPearl(mirror));
            assertEquals(maze.hasStar(tile), maze.hasStar(mirror));
            assertShortest(maze, tile);
            if (maze.canEnter(tile, false))
            {
                assertTrue(maze.getDistanceToExit(tile) < Maze.FAR, maze.getKey() + " exit from " + x + "," + y);
                assertTrue(maze.getDistanceToHome(tile) < Maze.FAR);
            }
            stars += maze.hasStar(tile) ? 1 : 0;
            pearls += maze.hasPearl(tile) ? 1 : 0;
        }
        assertEquals(STARS, stars, maze.getKey());
        assertTrue(pearls > 150, maze.getKey() + " pearls " + pearls);
        assertTrue(maze.canEnter(maze.getSpawn(1, 0), false));
        assertTrue(maze.canEnter(maze.getSpawn(2, 0), false));
        assertTrue(maze.canEnter(maze.getSpawn(2, 1), false));
        assertEquals(0, maze.getDistanceToExit(maze.getExit()));
        assertEquals(0, maze.getDistanceToHome(maze.getHome()));
        assertTrue(maze.isDoor(maze.getExit() - Maze.WIDTH));
        assertTrue(maze.canEnter(maze.getHouse(0), true));
        assertFalse(maze.canEnter(maze.getHouse(0), false));
        assertEquals(maze.getHome(), maze.getHouse(0));
    }

    /**
     * The crafted layouts are complete, named, and the first one has its tunnel on the middle row.
     *
     * @param index The layout.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        0, 1, 2
    })
    void testCrafted(int index)
    {
        final Maze maze = MazeLayouts.create(index);

        assertEquals(MazeLayouts.getKey(index), maze.getKey());
        assertComplete(maze);
    }

    /**
     * Random layouts are always complete, so always playable to the end.
     */
    @Test
    void testRandom()
    {
        final RandomSource random = new RandomSource(1L);
        for (int i = 0; i < RANDOM_LAYOUTS; i++)
        {
            final Maze maze = MazeGenerator.generate(random);
            assertEquals(MazeLayouts.getKey(MazeLayouts.RANDOM), maze.getKey());
            assertComplete(maze);
        }
    }

    /**
     * The same seed gives the same random maze.
     */
    @Test
    void testRandomReproducible()
    {
        final Maze first = MazeGenerator.generate(new RandomSource(9L));
        final Maze second = MazeGenerator.generate(new RandomSource(9L));
        for (int tile = 0; tile < Maze.SIZE; tile++)
        {
            assertEquals(first.isWall(Maze.getX(tile), Maze.getY(tile)), second.isWall(Maze.getX(tile),
                                                                                       Maze.getY(tile)));
        }
    }

    /**
     * A step leaving a tunnel comes back on the other side; nothing is above the top row.
     */
    @Test
    void testStep()
    {
        final Maze maze = MazeLayouts.create(0);
        final int tunnel = Maze.tile(0, Maze.HEIGHT / 2);

        assertTrue(maze.canEnter(tunnel, false));
        assertEquals(Maze.tile(Maze.WIDTH - 1, Maze.HEIGHT / 2), Maze.step(tunnel, Direction.LEFT));
        assertEquals(tunnel, Maze.step(Maze.tile(Maze.WIDTH - 1, Maze.HEIGHT / 2), Direction.RIGHT));
        assertEquals(Maze.NONE, Maze.step(Maze.tile(3, Maze.HEIGHT - 1), Direction.UP));
        assertEquals(Maze.NONE, Maze.step(Maze.tile(3, 0), Direction.DOWN));
        assertEquals(tunnel, Maze.step(tunnel, Direction.NONE));
        assertFalse(maze.canEnter(Maze.NONE, true));
        assertTrue(maze.isWall(-1, 0));
        assertEquals(Maze.getX(tunnel) + 0.5, Maze.getCenterX(tunnel), 0.0);
    }

    /**
     * A layout with a dead end, a missing door or a wrong size is refused.
     */
    @Test
    void testRefused()
    {
        final char[][] deadEnd = grid(0);
        deadEnd[1][2] = Maze.WALL;
        final char[][] noDoor = grid(0);
        noDoor[8][17] = Maze.WALL;
        final char[][] small = new char[2][];
        small[0] = new char[Maze.WIDTH];
        small[1] = new char[Maze.WIDTH];

        assertFalse(Maze.isPlayable(deadEnd));
        assertFalse(Maze.isPlayable(small));
        assertThrows(IllegalArgumentException.class, () -> new Maze("dead", deadEnd));
        assertThrows(IllegalArgumentException.class, () -> new Maze("door", noDoor));
        assertTrue(Maze.isPlayable(grid(1)));
    }

    /**
     * Returns the grid of a crafted layout.
     *
     * @param index The layout.
     * @return The grid, the top row first.
     */
    private static char[][] grid(int index)
    {
        final char[][] grid = new char[Maze.HEIGHT][Maze.WIDTH];
        final Maze maze = MazeLayouts.create(index);
        for (int row = 0; row < Maze.HEIGHT; row++)
        {
            for (int x = 0; x < Maze.WIDTH; x++)
            {
                grid[row][x] = cell(maze, Maze.tile(x, Maze.HEIGHT - 1 - row));
            }
        }
        return grid;
    }

    /**
     * Returns the layout character of a tile.
     *
     * @param maze The maze.
     * @param tile The tile.
     * @return The character.
     */
    private static char cell(Maze maze, int tile)
    {
        final char cell;
        if (maze.isDoor(tile))
        {
            cell = Maze.DOOR;
        }
        else if (maze.canEnter(tile, false))
        {
            cell = maze.hasPearl(tile) ? Maze.PEARL : Maze.FLOOR;
        }
        else if (maze.canEnter(tile, true))
        {
            cell = Maze.HOUSE;
        }
        else
        {
            cell = Maze.WALL;
        }
        return cell;
    }
}
