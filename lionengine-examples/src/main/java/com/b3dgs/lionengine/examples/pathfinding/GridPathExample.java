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

import com.b3dgs.lionengine.pathfinding.CostGrid;
import com.b3dgs.lionengine.pathfinding.GridMoves;
import com.b3dgs.lionengine.pathfinding.GridPath;
import com.b3dgs.lionengine.pathfinding.GridPathFinder;

/**
 * The cheapest way across a map of roads, open ground, forest and water, with four or eight moves (REQ-PATH-002,
 * ADR-0230).
 *
 * <p>
 * The map is {@value #WIDTH} by {@value #HEIGHT} cells, written as text, the first line being row 0: {@code =} is a
 * road (cost {@value #ROAD}), {@code .} open ground (cost {@value #GROUND}), {@code f} a forest (cost
 * {@value #FOREST}) and {@code ~} water, impassable. The game adapts its own data to {@link CostGrid} with a few lines,
 * here the text; a tile map is adapted the same way, by answering from its tiles. The search is built once for the
 * size of the map and its moves, and fills a path the caller created once, so a game repeats it without allocation:
 * the path keeps to the road where it pays, and with eight moves cuts across where a diagonal is cheaper, never round
 * the corner of the water. Headless.
 * </p>
 *
 * @since 11.0.0
 */
public final class GridPathExample
{
    /** Width of the map, in cells. */
    public static final int WIDTH = 10;
    /** Height of the map, in cells. */
    public static final int HEIGHT = 6;
    /** Cost of a road. */
    public static final double ROAD = 1.0;
    /** Cost of open ground. */
    public static final double GROUND = 2.0;
    /** Cost of a forest. */
    public static final double FOREST = 4.0;
    /** Column of the start. */
    public static final int START_X = 0;
    /** Row of the start. */
    public static final int START_Y = 0;
    /** Column of the goal. */
    public static final int GOAL_X = 9;
    /** Row of the goal. */
    public static final int GOAL_Y = 5;
    /** The map, row 0 first. */
    private static final String[] MAP =
    {
        "====......", "...=..~~~.", "ff.=..~~~.", "ff.====...", "ff.~~~=...", "...~~~===="
    };

    /**
     * Private constructor.
     */
    private GridPathExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Finds the cheapest path from the start to the goal.
     *
     * @param moves The moves.
     * @return The path, from the start to the goal, with its cost.
     */
    public static GridPath run(GridMoves moves)
    {
        final GridPath path = new GridPath(WIDTH * HEIGHT);
        new GridPathFinder(WIDTH, HEIGHT, moves).find(new TextMap(), START_X, START_Y, GOAL_X, GOAL_Y, path);
        return path;
    }

    /**
     * Finds the cheapest path from the start to the cell a player chose, with four moves. A click on the water needs no
     * test before the search: it is a goal that cannot be reached, as is a cell no way leads to.
     *
     * @param goalX The column chosen, in the map.
     * @param goalY The row chosen, in the map.
     * @param path The path to fill, of at least {@value #WIDTH} times {@value #HEIGHT} cells; emptied when there is
     *            none.
     * @return {@code true} if a path was found, {@code false} if the unit stays where it is.
     */
    public static boolean moveTo(int goalX, int goalY, GridPath path)
    {
        final GridPathFinder finder = new GridPathFinder(WIDTH, HEIGHT, GridMoves.FOUR);
        return finder.find(new TextMap(), START_X, START_Y, goalX, goalY, path);
    }

    /**
     * Returns the character of a cell of the map.
     *
     * @param x The column.
     * @param y The row.
     * @return The character: {@code =}, {@code .}, {@code f} or {@code ~}.
     */
    public static char getCell(int x, int y)
    {
        return MAP[y].charAt(x);
    }

    /**
     * The map as a grid of costs: water is impassable, the other cells cost what their ground costs.
     */
    private static final class TextMap implements CostGrid
    {
        /**
         * Creates the grid.
         */
        TextMap()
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
            return getCell(x, y) != '~';
        }

        @Override
        public double getCost(int x, int y)
        {
            return switch (getCell(x, y))
            {
                case '=' -> ROAD;
                case 'f' -> FOREST;
                default -> GROUND;
            };
        }
    }
}
