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

import com.b3dgs.lionengine.ecs.TraitType;
import com.b3dgs.lionengine.pathfinding.GoalArea;
import com.b3dgs.lionengine.pathfinding.GoalReach;

/**
 * The trait of a gold mine, neutral (real-time-strategy.md, "Sides, units and buildings"): the gold left in it and the
 * bottom-left cell of its footprint of {@value #SIZE} by {@value #SIZE} cells, which blocks the paths, and the workers
 * inside (real-time-strategy.md, "Economy"): a mine with workers inside is drawn lit; a mine with no gold left has
 * caved in, drawn caved, and keeps its footprint.
 *
 * @since 11.0.0
 */
public final class Mine
{
    /** Type of the trait. */
    static final TraitType<Mine> TYPE = new TraitType<>()
    {
        @Override
        public Mine create()
        {
            return new Mine();
        }

        @Override
        public void reset(Mine trait)
        {
            trait.open(0, 0, 0);
        }
    };

    /** Side of the footprint, in cells. */
    public static final int SIZE = 3;
    /** Half of a size. */
    private static final double HALF = 0.5;

    /** The gold left. */
    private int gold;
    /** The column of the bottom-left cell of its footprint. */
    private int cellX;
    /** The row of the bottom-left cell of its footprint. */
    private int cellY;
    /** The workers inside. */
    private int inside;
    /** The cells beside the footprint. */
    private GoalArea area;

    /**
     * Creates a mine trait in its reset state.
     */
    public Mine()
    {
        super();
    }

    /**
     * Gives the mine its place and its gold.
     *
     * @param x The column of the bottom-left cell of its footprint.
     * @param y The row of the bottom-left cell of its footprint.
     * @param amount The gold in it.
     */
    public void open(int x, int y, int amount)
    {
        cellX = x;
        cellY = y;
        gold = amount;
        inside = 0;
        area = new GoalArea(x, y, SIZE, SIZE, GoalReach.BESIDE);
    }

    /**
     * Takes the state of a mine of the server, on the client world of a player (ADR-0288), the cells beside it made
     * again only when its footprint changes.
     *
     * @param x The column of its bottom-left cell.
     * @param y The row of its bottom-left cell.
     * @param amount The gold left.
     * @param workers The workers inside.
     */
    void mirror(int x, int y, int amount, int workers)
    {
        if (area == null || cellX != x || cellY != y)
        {
            area = new GoalArea(x, y, SIZE, SIZE, GoalReach.BESIDE);
        }
        cellX = x;
        cellY = y;
        gold = amount;
        inside = workers;
    }

    /**
     * Counts a worker going in.
     */
    public void enter()
    {
        enter(true);
    }

    /**
     * Counts a worker in or out.
     *
     * @param in {@code true} for a worker going in, {@code false} for one coming out.
     */
    void enter(boolean in)
    {
        inside += in ? 1 : -1;
    }

    /**
     * Takes gold out of the mine.
     *
     * @param most The most gold taken.
     * @return The gold taken, what was left when less.
     */
    public int take(int most)
    {
        final int taken = Math.min(most, gold);
        gold -= taken;
        return taken;
    }

    /**
     * Tells whether the mine caved in: no gold left.
     *
     * @return {@code true} if caved.
     */
    public boolean isCaved()
    {
        return gold == 0;
    }

    /**
     * Returns the number of workers inside.
     *
     * @return The count.
     */
    public int getInside()
    {
        return inside;
    }

    /**
     * Returns the cells beside the footprint.
     *
     * @return The goal area, reached beside.
     */
    GoalArea getArea()
    {
        return area;
    }

    /**
     * Returns the gold left.
     *
     * @return The gold.
     */
    public int getGold()
    {
        return gold;
    }

    /**
     * Returns the column of the bottom-left cell of its footprint.
     *
     * @return The column.
     */
    public int getCellX()
    {
        return cellX;
    }

    /**
     * Returns the row of the bottom-left cell of its footprint.
     *
     * @return The row.
     */
    public int getCellY()
    {
        return cellY;
    }

    /**
     * Returns the horizontal coordinate of the middle of its footprint.
     *
     * @return The coordinate, in meters.
     */
    double getMiddleX()
    {
        return cellX + SIZE * HALF;
    }

    /**
     * Returns the vertical coordinate of the middle of its footprint.
     *
     * @return The coordinate, in meters.
     */
    double getMiddleY()
    {
        return cellY + SIZE * HALF;
    }
}
