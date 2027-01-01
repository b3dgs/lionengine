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
package com.b3dgs.lionengine.editor.swing.ground;

import java.util.Random;
import java.util.stream.IntStream;

import com.b3dgs.lionengine.editor.swing.ground.GroundColumn.Bottom;

/**
 * Chooses the columns of a line of ground: the chain that costs the least, found exactly along the line (dynamic
 * programming). The line follows the heights wanted, up to {@value #AWAY} half tiles away between its ends where the
 * columns of the maps ask for it.
 */
final class GroundSolver
{
    /** What a ground that does not end as wanted costs. */
    private static final double WRONG_BOTTOM = 40.0;
    /** What a ground cut at the bottom of its map costs where the map goes on. */
    private static final double OPEN = 41.0;
    /** What a change of a column that exists costs. */
    private static final double CHANGED = 1.0;
    /** The part of chance in the choice. */
    private static final double CHANCE = 0.12;
    /** What a column with something on it costs where the ground was there, as a join may need one. */
    private static final double KEPT = 2.0;
    /** What something that stands on a ground costs: only a ground never seen without it has it. */
    private static final double DECORATED = 60.0;

    /** The style. */
    private final GroundStyle style;
    /** The pairs seen. */
    private final GroundPairs pairs;
    /** The line. */
    private final GroundTarget target;
    /** The map, without the ground that the line replaces. */
    private final GroundMap map;
    /** What the map held before. */
    private final GroundMap before;
    /** What the columns chosen cost. */
    private double cost = Double.POSITIVE_INFINITY;

    /**
     * Create the solver.
     * 
     * @param style The style.
     * @param pairs The pairs seen.
     * @param target The line.
     * @param map The map, without the ground that the line replaces.
     * @param before What the map held before.
     */
    GroundSolver(GroundStyle style, GroundPairs pairs, GroundTarget target, GroundMap map, GroundMap before)
    {
        super();
        this.style = style;
        this.pairs = pairs;
        this.target = target;
        this.map = map;
        this.before = before;
    }

    /**
     * Choose the columns: each one starts and ends at the heights of the line, so that no other slope comes in.
     * 
     * @return The index of each column and the row of its surface, {@code null} if nothing fits.
     */
    Placed[] solve()
    {
        final Random random = new Random(target.seed());
        final int[][] from = new int[target.width()][];
        double[] costs = null;
        for (int column = 0; column < from.length; column++)
        {
            final double[] own = getOwn(column, random);
            final int[] back = new int[style.size()];
            costs = advance(column, costs, own, back);
            from[column] = back;
        }
        return trace(costs, from);
    }

    /**
     * Get what each column costs at a place, whatever its height.
     * 
     * @param column The place.
     * @param random The chance.
     * @return The costs.
     */
    private double[] getOwn(int column, Random random)
    {
        final double[] own = new double[style.size()];
        for (int i = 0; i < own.length; i++)
        {
            final GroundColumn one = style.get(i);
            own[i] = style.getCost(i) + random.nextDouble() * CHANCE;
            own[i] += getTop(one, target.tops()[column], target.isKept(column) ? KEPT : DECORATED);
            if (one.bottom() == Bottom.FILLED != target.filled()[column])
            {
                own[i] += WRONG_BOTTOM;
            }
        }
        return own;
    }

    /**
     * Get what the top of a column costs.
     * 
     * @param one The column.
     * @param top The top wanted.
     * @param decorated What something on a clean ground costs.
     * @return The cost, infinite for another cell than the one wanted.
     */
    private static double getTop(GroundColumn one, int top, double decorated)
    {
        final double cost;
        if (top >= 0)
        {
            cost = one.over() == top ? 0.0 : Double.POSITIVE_INFINITY;
        }
        else
        {
            cost = one.decorated() && top == GroundTarget.CLEAN ? decorated : 0.0;
        }
        return cost;
    }

    /**
     * Extend the chains by a column.
     * 
     * @param column The place of the column.
     * @param last The cost of each chain so far, by its last column, {@code null} for none.
     * @param own The cost of each column.
     * @param back The column before in the best chain, filled.
     * @return The cost of each chain with the column.
     */
    private double[] advance(int column, double[] last, double[] own, int[] back)
    {
        final double[] next = new double[own.length];
        final int height = target.heights()[column];
        final int slope = target.heights()[column + 1] - height;
        IntStream.range(0, next.length).parallel().forEach(i ->
        {
            final GroundColumn one = style.get(i);
            next[i] = Double.POSITIVE_INFINITY;
            if (one.slope() == slope && (height - one.left() & 1) == 0)
            {
                final double way = last == null ? 0.0 : join(last, i, back);
                if (way < Double.POSITIVE_INFINITY)
                {
                    next[i] = way + own[i] + place(column, one, (height - one.left()) / 2);
                }
            }
        });
        return next;
    }

    /**
     * Find the best chain a column continues.
     * 
     * @param last The cost of each chain, by its last column.
     * @param column The column.
     * @param back The last column of that chain, filled for this column.
     * @return Its cost with the join, infinite for none.
     */
    private double join(double[] last, int column, int[] back)
    {
        double best = Double.POSITIVE_INFINITY;
        for (int i = 0; i < last.length; i++)
        {
            if (last[i] < best)
            {
                final double joined = last[i] + style.getJoin(i, column);
                if (joined < best)
                {
                    best = joined;
                    back[column] = i;
                }
            }
        }
        return best;
    }

    /**
     * Get what a column costs at its place in the map: its bottom, the cells beside the ends of the line, and the
     * column it replaces.
     * 
     * @param column The place.
     * @param one The column.
     * @param row The row of its surface.
     * @return The cost.
     */
    private double place(int column, GroundColumn one, int row)
    {
        final int x = target.x() + column;
        final int base = row - GroundColumn.DOWN;
        double sum = 0.0;
        if (one.bottom() == Bottom.OPEN && base + getLowest(one) > 0)
        {
            sum += OPEN;
        }
        if (column == 0 && x > 0)
        {
            sum += touch(one, base, x, x - 1);
        }
        if (column == target.width() - 1 && x < map.getWidth() - 1)
        {
            sum += touch(one, base, x, x + 1);
        }
        if (target.isKept(column) && isChanging(one, base, x))
        {
            sum += CHANGED;
        }
        return sum;
    }

    /**
     * Get the lowest cell of a column.
     * 
     * @param one The column.
     * @return Its row, from the lowest one the column holds.
     */
    private int getLowest(GroundColumn one)
    {
        int lowest = 0;
        while (one.cells()[lowest] == pairs.getOutside())
        {
            lowest++;
        }
        return lowest;
    }

    /**
     * Get what a column costs beside a column of the map.
     * 
     * @param one The column.
     * @param base The row of its first cell.
     * @param x The column of the map it takes.
     * @param side The column of the map beside.
     * @return The cost.
     */
    private double touch(GroundColumn one, int base, int x, int side)
    {
        double sum = 0.0;
        for (int i = 0; i < GroundColumn.ROWS; i++)
        {
            final int y = base + i;
            if (map.isIn(x, y))
            {
                final int value = one.cells()[i] == pairs.getOutside() ? map.get(x, y) : one.cells()[i];
                final int beside = map.get(side, y);
                sum += side < x ? pairs.getBeside(beside, value) : pairs.getBeside(value, beside);
            }
        }
        return sum;
    }

    /**
     * Tell whether a column differs from what the map held.
     * 
     * @param one The column.
     * @param base The row of its first cell.
     * @param x The column of the map.
     * @return {@code true} if a cell of its ground does.
     */
    private boolean isChanging(GroundColumn one, int base, int x)
    {
        boolean changing = false;
        for (int i = 0; i <= GroundColumn.DOWN + 1; i++)
        {
            if (one.cells()[i] != pairs.getOutside() && before.isIn(x, base + i))
            {
                changing |= one.cells()[i] != before.get(x, base + i);
            }
        }
        return changing;
    }

    /**
     * Get what the columns chosen cost.
     * 
     * @return The cost, infinite before they are chosen or if nothing fits.
     */
    double getCost()
    {
        return cost;
    }

    /**
     * Get the columns of the best chain.
     * 
     * @param costs The cost of each chain.
     * @param from The column before each one in its best chain.
     * @return The columns, {@code null} if no chain is possible.
     */
    private Placed[] trace(double[] costs, int[][] from)
    {
        cost = Double.POSITIVE_INFINITY;
        int best = 0;
        for (int i = 0; i < costs.length; i++)
        {
            best = costs[i] < costs[best] ? i : best;
        }
        Placed[] placed = null;
        if (costs[best] < Double.POSITIVE_INFINITY)
        {
            cost = costs[best];
            placed = new Placed[target.width()];
            int column = best;
            for (int i = placed.length - 1; i >= 0; i--)
            {
                final GroundColumn one = style.get(column);
                placed[i] = new Placed(one, (target.heights()[i] - one.left()) / 2);
                column = from[i][column];
            }
        }
        return placed;
    }

    /**
     * A column chosen.
     * 
     * @param column The column.
     * @param row The row of its surface in the map.
     */
    record Placed(GroundColumn column, int row)
    {
        // Data only.
    }
}
