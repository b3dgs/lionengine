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

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import com.b3dgs.lionengine.RandomSource;

/**
 * Generates the random mazes, always playable to the end.
 *
 * <p>
 * A random layout starts from a lattice of corridors, with the house of the jellies at its center as in the crafted
 * mazes ({@link MazeLayouts}), and walls off its corridors one by one in a random order, keeping a wall only if the
 * maze stays playable ({@link Maze#isPlayable(char[][])}): every corridor leads somewhere and every corridor can be
 * reached. The left half is drawn and mirrored. The same random sequence gives the same maze.
 * </p>
 */
final class MazeGenerator
{
    /** Column patterns of the lattice of a random layout, left half: the ring of the house needs 13 and 17. */
    private static final int[][] COLUMNS =
    {
        {
            1, 5, 9, 13, 17
        },
        {
            1, 4, 7, 10, 13, 17
        },
        {
            1, 3, 6, 9, 13, 17
        },
        {
            1, 4, 8, 13, 17
        }
    };
    /** Row patterns of the lattice of a random layout, from the top: the ring of the house needs 7, 10 and 13. */
    private static final int[][] ROWS =
    {
        {
            1, 4, 7, 10, 13, 16, 19
        },
        {
            1, 3, 5, 7, 10, 13, 15, 17, 19
        },
        {
            1, 4, 7, 10, 13, 15, 17, 19
        },
        {
            1, 3, 5, 7, 10, 13, 16, 19
        }
    };
    /** Column of the center of the maze and of its house. */
    private static final int CENTER = Maze.WIDTH / 2;
    /** Left column of the ring around the house. */
    private static final int RING = 13;
    /** Top row of the ring around the house. */
    private static final int RING_TOP = 7;
    /** Row of the tunnel, through the middle of the house. */
    private static final int TUNNEL = 10;
    /** Bottom row of the ring around the house. */
    private static final int RING_BOTTOM = 13;
    /** Top row of the house. */
    private static final int HOUSE_TOP = 8;
    /** Bottom row of the house. */
    private static final int HOUSE_BOTTOM = 12;
    /** Column of the spawn of player 1. */
    private static final int SPAWN = 15;
    /** Share of the lattice corridors tried to wall off, in percent. */
    private static final int WALLED = 45;
    /** Rows of the corners near which the sea stars go, from the top. */
    private static final int[] CORNERS =
    {
        0, Maze.HEIGHT - 1
    };

    /**
     * Creates a random maze, always playable.
     *
     * @param random The random source.
     * @return The maze.
     */
    static Maze generate(RandomSource random)
    {
        final int[] columns = COLUMNS[random.nextInt(COLUMNS.length)];
        final int[] rows = ROWS[random.nextInt(ROWS.length)];
        final List<Corridor> corridors = createLattice(columns, rows);
        final List<Corridor> order = new ArrayList<>(corridors);
        for (int i = order.size() - 1; i > 0; i--)
        {
            Collections.swap(order, i, random.nextInt(i + 1));
        }
        int left = order.size() * WALLED / 100;
        for (int i = 0; i < order.size() && left > 0; i++)
        {
            if (wallOff(corridors, order.get(i)))
            {
                left--;
            }
        }
        final char[][] grid = draw(corridors);
        placeStars(grid);
        return new Maze(MazeLayouts.getKey(MazeLayouts.RANDOM), grid);
    }

    /**
     * Lists the corridors of a lattice in the left half, without those that the house replaces.
     *
     * @param columns The columns of the lattice.
     * @param rows The rows of the lattice, from the top.
     * @return The corridors: the horizontal ones, then the vertical ones.
     */
    private static List<Corridor> createLattice(int[] columns, int[] rows)
    {
        final List<Corridor> corridors = new ArrayList<>();
        for (final int row : rows)
        {
            for (int i = 0; i + 1 < columns.length; i++)
            {
                corridors.add(new Corridor(columns[i], row, columns[i + 1], row));
            }
        }
        for (final int column : columns)
        {
            for (int i = 0; i + 1 < rows.length; i++)
            {
                corridors.add(new Corridor(column, rows[i], column, rows[i + 1]));
            }
        }
        corridors.removeIf(Corridor::isInHouse);
        return corridors;
    }

    /**
     * Walls off a corridor, unless it is in the ring around the house or the maze would not be playable without it.
     *
     * @param corridors The corridors left, without this one if it is walled off.
     * @param corridor The corridor.
     * @return {@code true} if it is walled off.
     */
    private static boolean wallOff(List<Corridor> corridors, Corridor corridor)
    {
        boolean walled = false;
        if (!corridor.isInRing())
        {
            corridors.remove(corridor);
            walled = Maze.isPlayable(draw(corridors));
            if (!walled)
            {
                corridors.add(corridor);
            }
        }
        return walled;
    }

    /**
     * Draws a layout from its corridors, the house, the spawns and the tunnel.
     *
     * @param corridors The corridors of the left half.
     * @return The layout, the top row first.
     */
    private static char[][] draw(List<Corridor> corridors)
    {
        final char[][] grid = new char[Maze.HEIGHT][Maze.WIDTH];
        for (final char[] row : grid)
        {
            Arrays.fill(row, Maze.WALL);
        }
        for (final Corridor corridor : corridors)
        {
            corridor.draw(grid);
        }
        drawHouse(grid);
        for (final char[] row : grid)
        {
            for (int x = 0; x < CENTER; x++)
            {
                row[Maze.WIDTH - 1 - x] = row[x];
            }
        }
        return grid;
    }

    /**
     * Draws the house, the empty ring around it, the spawn and the tunnel entrance in the left half.
     *
     * @param grid The layout, the top row first.
     */
    private static void drawHouse(char[][] grid)
    {
        for (int y = HOUSE_TOP; y <= HOUSE_BOTTOM; y++)
        {
            for (int x = RING + 1; x <= CENTER; x++)
            {
                final boolean wall = y == HOUSE_TOP || y == HOUSE_BOTTOM || x == RING + 1;
                grid[y][x] = wall ? Maze.WALL : Maze.HOUSE;
            }
            grid[y][RING] = Maze.FLOOR;
        }
        grid[HOUSE_TOP][CENTER] = Maze.DOOR;
        for (int x = RING; x <= CENTER; x++)
        {
            grid[RING_TOP][x] = Maze.FLOOR;
            grid[RING_BOTTOM][x] = Maze.FLOOR;
        }
        grid[RING_BOTTOM][SPAWN] = Maze.SPAWN;
        grid[TUNNEL][0] = Maze.FLOOR;
    }

    /**
     * Puts a sea star on the pearl nearest each corner, mirrored.
     *
     * @param grid The layout, the top row first.
     */
    private static void placeStars(char[][] grid)
    {
        for (final int corner : CORNERS)
        {
            int best = Maze.NONE;
            int bestDistance = Maze.FAR;
            for (int cell = 0; cell < Maze.SIZE; cell++)
            {
                final int x = cell % Maze.WIDTH;
                final int y = cell / Maze.WIDTH;
                final int distance = x + Math.abs(y - corner);
                if (x < CENTER && grid[y][x] == Maze.PEARL && distance < bestDistance)
                {
                    best = cell;
                    bestDistance = distance;
                }
            }
            grid[best / Maze.WIDTH][best % Maze.WIDTH] = Maze.STAR;
            grid[best / Maze.WIDTH][Maze.WIDTH - 1 - best % Maze.WIDTH] = Maze.STAR;
        }
    }

    /**
     * Private constructor.
     */
    private MazeGenerator()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * A straight corridor of the lattice, between two of its crossings; the rows are counted from the top.
     *
     * @param x1 The left column.
     * @param y1 The top row.
     * @param x2 The right column.
     * @param y2 The bottom row.
     */
    private record Corridor(int x1, int y1, int x2, int y2)
    {
        /**
         * Tells whether the house replaces it: it goes to the center, or along it, inside the ring.
         *
         * @return {@code true} if it is in the house.
         */
        boolean isInHouse()
        {
            final boolean crossing = x1 == CENTER || y1 == TUNNEL;
            return crossing && x2 == CENTER && y1 >= RING_TOP && y2 <= RING_BOTTOM;
        }

        /**
         * Tells whether it is a part of the ring around the house, which is never walled off.
         *
         * @return {@code true} for the ring.
         */
        boolean isInRing()
        {
            return x1 == RING && y1 >= RING_TOP && y2 <= RING_BOTTOM;
        }

        /**
         * Draws it, with pearls.
         *
         * @param grid The layout, the top row first.
         */
        void draw(char[][] grid)
        {
            for (int y = y1; y <= y2; y++)
            {
                Arrays.fill(grid[y], x1, x2 + 1, Maze.PEARL);
            }
        }
    }
}
