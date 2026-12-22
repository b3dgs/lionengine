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
package com.b3dgs.lionengine.examples.pathfinding;

import com.b3dgs.lionengine.pathfinding.GridDistances;
import com.b3dgs.lionengine.pathfinding.PathGrid;

/**
 * The distance of every cell of a maze to a target, to chase or flee along the shortest way (REQ-PATH-001, ADR-0141).
 *
 * <p>
 * The maze is {@value #WIDTH} by {@value #HEIGHT} cells, written as text, the first line being row 0: {@code #} is a
 * wall, every other character a corridor. The left and right edges are joined by a tunnel on the middle row. The game
 * adapts its own data to {@link PathGrid} with a few lines, here the text; a tile map is adapted the same way, by
 * answering from its tiles. The search owns its queue and fills an array given by the caller in {@code y * width + x}
 * order, so a game repeats it every step without allocation: from the target the distance is {@code 0}, each step to a
 * neighbour adds one, and a cell that cannot be reached is {@link GridDistances#UNREACHABLE}. Headless.
 * </p>
 *
 * @since 11.0.0
 */
public final class PathExample
{
    /** Width of the maze, in cells. */
    public static final int WIDTH = 7;
    /** Height of the maze, in cells. */
    public static final int HEIGHT = 5;
    /** Column of the target. */
    public static final int TARGET_X = 1;
    /** Row of the target. */
    public static final int TARGET_Y = 0;
    /** First and last row: a corridor between walls. */
    private static final String END = "#.....#";
    /** Second and fourth row: two openings in the walls. */
    private static final String MIDDLE = "#.###.#";
    /** The maze, row 0 first. */
    private static final String[] MAZE =
    {
        END, MIDDLE, ".......", MIDDLE, END
    };

    /**
     * Private constructor.
     */
    private PathExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Computes the distances of the maze to the target.
     *
     * @return The distances, {@code WIDTH * HEIGHT} values in {@code y * WIDTH + x} order; a wall is
     *         {@link GridDistances#UNREACHABLE}.
     */
    public static int[] run()
    {
        final GridDistances search = new GridDistances(WIDTH, HEIGHT);
        search.setWrap(true, false);
        search.compute(new TextMaze(), TARGET_X, TARGET_Y);
        final int[] distances = new int[WIDTH * HEIGHT];
        for (int i = 0; i < distances.length; i++)
        {
            distances[i] = search.getDistance(i % WIDTH, i / WIDTH);
        }
        return distances;
    }

    /**
     * The maze as a grid: a cell is passable unless it is a wall.
     */
    private static final class TextMaze implements PathGrid
    {
        /**
         * Creates the grid.
         */
        TextMaze()
        {
            super();
        }

        @Override
        public int getWidth()
        {
            return WIDTH;
        }

        @Override
        public int getHeight()
        {
            return HEIGHT;
        }

        @Override
        public boolean isPassable(int x, int y)
        {
            return MAZE[y].charAt(x) != '#';
        }
    }
}
