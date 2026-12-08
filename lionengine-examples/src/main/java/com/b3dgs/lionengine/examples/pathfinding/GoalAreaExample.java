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
import com.b3dgs.lionengine.pathfinding.GoalArea;
import com.b3dgs.lionengine.pathfinding.GoalReach;
import com.b3dgs.lionengine.pathfinding.GridMoves;
import com.b3dgs.lionengine.pathfinding.GridPath;
import com.b3dgs.lionengine.pathfinding.GridPathFinder;
import com.b3dgs.lionengine.pathfinding.SearchResult;

/**
 * Units sent to a building, to a tree in a forest and into a closed pen, each search spread over several steps by a
 * budget of cells a call (REQ-PATH-003, ADR-0272, ADR-0274).
 *
 * <p>
 * The map is {@value #WIDTH} by {@value #HEIGHT} cells of ground, written as text, the first line being row 0:
 * {@code .} is ground, {@code B} the footprint of a building, {@code f} a tree of a forest, {@code T} the tree to cut,
 * {@code #} the fence of a pen; only the ground is passable, every cell of it costing one, so the map implements
 * {@link CostGrid} without writing its cost. A unit does not walk into a building or a tree: it walks to a free cell
 * beside it, a {@link GoalArea} reached {@link GoalReach#BESIDE}; the cells inside the pen are a goal area reached
 * {@link GoalReach#INSIDE}. The search is started at one step and continued at the next ones, {@value #BUDGET} cells a
 * call, as a game shares the time of a step among many units; the path it gives is the path of the same search in one
 * call. The pen being closed, its search gives the reached cell nearest to it ({@link SearchResult#PARTIAL}), so that
 * the unit still walks up to the fence. Headless.
 * </p>
 *
 * @since 11.0.0
 */
public final class GoalAreaExample
{
    /** Width of the map, in cells. */
    public static final int WIDTH = 20;
    /** Height of the map, in cells. */
    public static final int HEIGHT = 12;
    /** The most cells a search closes in one step. */
    public static final int BUDGET = 50;
    /** Column of the start of the units. */
    public static final int START_X = 19;
    /** Row of the start of the units. */
    public static final int START_Y = 11;
    /** The building, reached beside: three by two cells. */
    public static final GoalArea BUILDING = new GoalArea(1, 1, 3, 2, GoalReach.BESIDE);
    /** The tree to cut, in a forest, reached beside. */
    public static final GoalArea TREE = new GoalArea(5, 9, 1, 1, GoalReach.BESIDE);
    /** The inside of the closed pen, reached inside. */
    public static final GoalArea PEN = new GoalArea(12, 3, 6, 2, GoalReach.INSIDE);
    /** The map, row 0 first. */
    private static final String[] MAP =
    {
        "................f...",
        ".BBB................",
        ".BBB.......########.",
        "...........#......#.",
        "..f........#......#.",
        "...........########.",
        "....................",
        "..ffff.fff..........",
        "..ffff.fff.......f..",
        "..fffT.fff...f......",
        "..ffff.ffff.........",
        "..ffffffff.........."
    };

    /**
     * Private constructor.
     */
    private GoalAreaExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Sends a unit from the start toward an area: the search is started, then continued once a step until it ends, the
     * closest reachable cell on, with eight moves.
     *
     * @param area The goal area.
     * @param budget The most cells closed in one step, at least {@code 1}, or {@link GridPathFinder#UNLIMITED}.
     * @param path The path receiving the cells from the start, of a capacity of at least {@code WIDTH * HEIGHT}.
     * @return The result of the search and the number of steps it took.
     */
    public static Trip run(GoalArea area, int budget, GridPath path)
    {
        final GridPathFinder finder = new GridPathFinder(WIDTH, HEIGHT, GridMoves.EIGHT);
        finder.setClosest(true);
        SearchResult result = finder.search(new TextMap(), START_X, START_Y, area, budget, path);
        int steps = 1;
        while (result == SearchResult.IN_PROGRESS)
        {
            result = finder.resume();
            steps++;
        }
        return new Trip(result, steps);
    }

    /**
     * Returns the character of a cell of the map.
     *
     * @param x The column.
     * @param y The row.
     * @return The character: {@code .}, {@code B}, {@code f}, {@code T} or {@code #}.
     */
    public static char getCell(int x, int y)
    {
        return MAP[y].charAt(x);
    }

    /**
     * The end of a search: its result and the number of steps it took.
     *
     * @param result The result: {@link SearchResult#FOUND} or {@link SearchResult#PARTIAL}.
     * @param steps The number of calls, one a step, at least {@code 1}.
     */
    public record Trip(SearchResult result, int steps)
    {
        // Plain value.
    }

    /**
     * The map as a grid: only the ground is passable, at a cost of one.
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
            return getCell(x, y) == '.';
        }
    }
}
