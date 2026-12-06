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

import java.util.Arrays;

import com.b3dgs.lionengine.RandomSource;

/**
 * The mazes of the game: three crafted layouts, and random ones.
 *
 * <p>
 * Coral is open and readable, with long corridors and one tunnel. Wreck is a sunken ship: denser, with broken ribs and
 * two tunnels. Trench is deep and narrow: thin walls and many turns around the tunnel. Each one is symmetric, has the
 * house of the jellies at its center and a sea star near each corner. The level after the last one is the first again,
 * faster.
 * </p>
 *
 * <p>
 * A random layout ({@link #generate(RandomSource)}) starts from a lattice of corridors, the same house at its center,
 * and walls off its corridors one by one in a random order, keeping a wall only if the maze stays playable ({@link
 * Maze#isPlayable(char[][])}): every corridor leads somewhere and every corridor can be reached, so a random maze can
 * always be cleared. The left half is drawn and mirrored.
 * </p>
 */
final class MazeLayouts
{
    /** Number of crafted layouts. */
    static final int COUNT = 3;
    /** Name of a random layout. */
    static final String RANDOM = "RANDOM";

    /** Key of the text of the name of a random layout. */
    static final String RANDOM_KEY = "maze.random";

    /** Names of the crafted layouts. */
    private static final String[] NAMES =
    {
        "CORAL", "WRECK", "TRENCH"
    };
    /** Keys of the texts of the names of the crafted layouts. */
    private static final String[] KEYS =
    {
        "maze.coral", "maze.wreck", "maze.trench"
    };
    /** Layout of Coral, the top row first. */
    private static final String CORAL = """
        ###################################
        #.............#######.............#
        #o###.#######.#######.#######.###o#
        #.###.#######.#######.#######.###.#
        #.....###.................###.....#
        #.###.###.###.###.###.###.###.###.#
        #.###.###.###.###.###.###.###.###.#
        #.....###...._________....###.....#
        #####.#######_###=###_#######.#####
        #####.#######_#hhhhh#_#######.#####
        _____...._____#hhhhh#_____...._____
        #####.###.###_#hhhhh#_###.###.#####
        #####.###.###_#######_###.###.#####
        #.....###....__P___P__....###.....#
        #.###.###.###.###.###.###.###.###.#
        #.###.###.###.###.###.###.###.###.#
        #.###.....###.........###.....###.#
        #o#######.###.#######.###.#######o#
        #.#######.###.#######.###.#######.#
        #.................................#
        ###################################
        """;
    /** Layout of Wreck, the top row first. */
    private static final String WRECK = """
        ###################################
        ####...........................####
        ####o#####.##.#######.##.#####o####
        ####.#####.##.#######.##.#####.####
        ____.##.......#######.......##.____
        #.##.##.#####.#######.#####.##.##.#
        #.##.##.#####.#######.#####.##.##.#
        #.......##..._________...##.......#
        #.#####.##.##_###=###_##.##.#####.#
        #.#####.##.##_#hhhhh#_##.##.#####.#
        #.........____#hhhhh#____.........#
        ####.#####.##_#hhhhh#_##.#####.####
        ####.#####.##_#######_##.#####.####
        ####.##......__P___P__......##.####
        ####.##.#####.###.###.#####.##.####
        ####.##.#####.###.###.#####.##.####
        ____....##....###.###....##....____
        #.#####.##.##.###.###.##.##.#####.#
        #o#####.##.##.###.###.##.##.#####o#
        #.................................#
        ###################################
        """;
    /** Layout of Trench, the top row first. */
    private static final String TRENCH = """
        ###################################
        #.................................#
        #o####.######.#######.######.####o#
        #.#....##.....#######.....##....#.#
        #.#.##.##.###.#######.###.##.##.#.#
        #...##....###.........###....##...#
        #.#.#####.###.###.###.###.#####.#.#
        #............_________............#
        ######.######_###=###_######.######
        ######.######_#hhhhh#_######.######
        ___....##.____#hhhhh#____.##....___
        ######.##.###_#hhhhh#_###.##.######
        ######.##.###_#######_###.##.######
        #............__P___P__............#
        #.#.#####.###.###.###.###.#####.#.#
        #...##....###.........###....##...#
        #.#.##.##.#######.#######.##.##.#.#
        #.#....##.................##....#.#
        #o####.######.#######.######.####o#
        #.................................#
        ###################################
        """;
    /** Crafted layouts. */
    private static final String[] LAYOUTS =
    {
        CORAL, WRECK, TRENCH
    };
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
    /** Column of the center of the maze. */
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
    /** Values per segment: x1, y1, x2, y2. */
    private static final int SEGMENT = 4;
    /** Offset of the first row of a segment. */
    private static final int Y1 = 1;
    /** Offset of the second column of a segment. */
    private static final int X2 = 2;
    /** Offset of the second row of a segment. */
    private static final int Y2 = 3;
    /** Rows of the corners near which the sea stars go, from the top. */
    private static final int[] CORNERS =
    {
        0, Maze.HEIGHT - 1
    };

    /**
     * Returns the name of a crafted layout.
     *
     * @param index The index, in {@code [0, COUNT)}.
     * @return The name.
     */
    static String getName(int index)
    {
        return NAMES[index];
    }

    /**
     * Returns the key of the text of the name of a crafted layout.
     *
     * @param index The index, in {@code [0, COUNT)}.
     * @return The key, such as {@code maze.coral}.
     */
    static String getKey(int index)
    {
        return KEYS[index];
    }

    /**
     * Creates a crafted maze.
     *
     * @param index The index, in {@code [0, COUNT)}.
     * @return The maze.
     */
    static Maze create(int index)
    {
        final String[] rows = LAYOUTS[index].split("\n");
        final char[][] grid = new char[rows.length][];
        for (int row = 0; row < rows.length; row++)
        {
            grid[row] = rows[row].toCharArray();
        }
        return new Maze(NAMES[index], grid);
    }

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
        final int[] segments = segments(columns, rows);
        final int count = segments.length / SEGMENT;
        final boolean[] walled = new boolean[count];
        final int[] order = new int[count];
        for (int i = 0; i < count; i++)
        {
            order[i] = i;
        }
        for (int i = count - 1; i > 0; i--)
        {
            final int other = random.nextInt(i + 1);
            final int swap = order[i];
            order[i] = order[other];
            order[other] = swap;
        }
        int done = 0;
        for (int i = 0; i < count && done < count * WALLED / 100; i++)
        {
            final int segment = order[i];
            if (!isKept(segments, segment))
            {
                walled[segment] = true;
                if (Maze.isPlayable(draw(segments, walled)))
                {
                    done++;
                }
                else
                {
                    walled[segment] = false;
                }
            }
        }
        final char[][] grid = draw(segments, walled);
        placeStars(grid);
        return new Maze(RANDOM, grid);
    }

    /**
     * Lists the corridors of a lattice in the left half, without those that the house replaces.
     *
     * @param columns The columns of the lattice.
     * @param rows The rows of the lattice, from the top.
     * @return The segments, {@value #SEGMENT} values each: x1, y1, x2, y2, rows from the top.
     */
    private static int[] segments(int[] columns, int[] rows)
    {
        final int[] all = new int[(rows.length * columns.length * 2) * SEGMENT];
        int count = 0;
        for (final int row : rows)
        {
            for (int i = 0; i + 1 < columns.length; i++)
            {
                count = add(all, count, columns[i], row, columns[i + 1], row);
            }
        }
        for (final int column : columns)
        {
            for (int i = 0; i + 1 < rows.length; i++)
            {
                count = add(all, count, column, rows[i], column, rows[i + 1]);
            }
        }
        final int[] segments = new int[count];
        System.arraycopy(all, 0, segments, 0, count);
        return segments;
    }

    /**
     * Adds a segment to a list, unless the house replaces it.
     *
     * @param list The list.
     * @param count The number of values in the list.
     * @param x1 The first column.
     * @param y1 The first row, from the top.
     * @param x2 The second column.
     * @param y2 The second row, from the top.
     * @return The new number of values.
     */
    private static int add(int[] list, int count, int x1, int y1, int x2, int y2)
    {
        final boolean crossing = x1 == CENTER || y1 == TUNNEL;
        final boolean inHouse = x2 == CENTER && y1 >= RING_TOP && y2 <= RING_BOTTOM && crossing;
        int next = count;
        if (!inHouse)
        {
            list[count] = x1;
            list[count + Y1] = y1;
            list[count + X2] = x2;
            list[count + Y2] = y2;
            next += SEGMENT;
        }
        return next;
    }

    /**
     * Tells whether a segment is never walled off: the ring around the house.
     *
     * @param segments The segments.
     * @param segment The index of the segment.
     * @return {@code true} for the ring.
     */
    private static boolean isKept(int[] segments, int segment)
    {
        final int x1 = segments[segment * SEGMENT];
        final int y1 = segments[segment * SEGMENT + Y1];
        final int y2 = segments[segment * SEGMENT + Y2];
        final boolean ringRow = (y1 == RING_TOP || y1 == RING_BOTTOM) && y1 == y2 && x1 == RING;
        final boolean ringColumn = x1 == RING && y1 >= RING_TOP && y2 <= RING_BOTTOM;
        return ringRow || ringColumn && y1 != y2;
    }

    /**
     * Draws a layout from the corridors kept, the house, the spawns and the tunnel.
     *
     * @param segments The segments.
     * @param walled The segments walled off.
     * @return The layout, the top row first.
     */
    private static char[][] draw(int[] segments, boolean[] walled)
    {
        final char[][] grid = new char[Maze.HEIGHT][Maze.WIDTH];
        for (final char[] row : grid)
        {
            Arrays.fill(row, Maze.WALL);
        }
        for (int segment = 0; segment < walled.length; segment++)
        {
            if (!walled[segment])
            {
                drawSegment(grid, segments, segment * SEGMENT);
            }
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
     * Draws the corridor of a segment, with pearls.
     *
     * @param grid The layout, the top row first.
     * @param segments The segments.
     * @param base The index of the first value of the segment.
     */
    private static void drawSegment(char[][] grid, int[] segments, int base)
    {
        for (int y = segments[base + Y1]; y <= segments[base + Y2]; y++)
        {
            Arrays.fill(grid[y], segments[base], segments[base + X2] + 1, Maze.PEARL);
        }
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
    private MazeLayouts()
    {
        throw new UnsupportedOperationException();
    }
}
