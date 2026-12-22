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

/**
 * The three crafted mazes of the game; the random ones come from the {@link MazeGenerator}.
 *
 * <p>
 * Coral is open and readable, with long corridors and one tunnel. Wreck is a sunken ship: denser, with broken ribs and
 * two tunnels. Trench is deep and narrow: thin walls and many turns around the tunnel. Each one is symmetric, has the
 * house of the jellies at its center and a sea star near each corner. The level after the last one is the first again,
 * faster.
 * </p>
 *
 * @since 11.0.0
 */
public final class MazeLayouts
{
    /** Number of crafted layouts. */
    static final int COUNT = 3;
    /** Choice of random layouts ({@link MazeGenerator}), after the crafted ones. */
    public static final int RANDOM = COUNT;

    /** Keys of the texts of the names of the crafted layouts, then of the random ones. */
    private static final String[] KEYS =
    {
        "maze.coral", "maze.wreck", "maze.trench", "maze.random"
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

    /**
     * Returns the key of the text of the name of a layout.
     *
     * @param index The index of a crafted layout, or {@link #RANDOM}.
     * @return The key, such as {@code maze.coral}.
     */
    public static String getKey(int index)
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
        return new Maze(KEYS[index], grid);
    }

    /**
     * Private constructor.
     */
    private MazeLayouts()
    {
        throw new UnsupportedOperationException();
    }
}
