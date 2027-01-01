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

import java.util.Arrays;
import java.util.List;
import java.util.Random;

/**
 * Draws a skyline along the line of the hand: the tops of its columns stay as near the line as the joins that the maps
 * show allow. It starts and ends by itself, and joins what is at both sides.
 */
final class SkylineBrush
{
    /** What is wanted of a column that the hand did not cross: to stay as it is. */
    static final int SAME = -1;
    /** The columns at each side of the line that may change to join it. */
    private static final int BESIDE = 64;
    /** What a column changed there costs. */
    private static final double CHANGED = 1.0;
    /** What an empty column costs under the line. */
    private static final double EMPTY = 24.0;
    /** What a column costs where the line erases. */
    private static final double DRAWN = 200.0;
    /** What a column costs for each row away from the line. */
    private static final double AWAY = 1.5;
    /** What a join that the maps never show costs. */
    private static final double UNSEEN = 1000.0;
    /** What chance adds at most. */
    private static final double CHANCE = 1.5;

    /** The pairs seen. */
    private final GroundPairs pairs;
    /** The columns. */
    private final Skyline skyline;
    /** The map before the stroke. */
    private final GroundMap map;
    /** The lowest move of a column, rows up. */
    private final int lowest;
    /** The number of moves. */
    private final int moves;

    /**
     * Create a brush.
     * 
     * @param pairs The pairs seen.
     * @param skyline The columns.
     * @param map The map.
     */
    SkylineBrush(GroundPairs pairs, Skyline skyline, GroundMap map)
    {
        super();
        this.pairs = pairs;
        this.skyline = skyline;
        this.map = map;
        lowest = -skyline.getColumns().stream().mapToInt(SkylineColumn::top).max().orElse(0);
        moves = map.getHeight() - lowest + 1;
    }

    /**
     * Draw a line.
     * 
     * @param first The first column.
     * @param tops The height wanted for each column, rows; 0 for nothing.
     * @param seed The seed of the choice among columns as good.
     * @return The map with it.
     */
    GroundMap draw(int first, int[] tops, long seed)
    {
        final int left = Math.max(0, first - BESIDE);
        final int right = Math.min(map.getWidth(), first + tops.length + BESIDE);
        final int[] wanted = new int[right - left];
        Arrays.fill(wanted, SAME);
        for (int i = 0; i < tops.length; i++)
        {
            if (first + i >= left && first + i < right)
            {
                wanted[first + i - left] = tops[i];
            }
        }
        final List<SkylineColumn> columns = skyline.getColumns();
        final double[] chances = new double[columns.size()];
        final Random random = new Random(seed);
        for (int i = 0; i < chances.length; i++)
        {
            chances[i] = CHANCE * random.nextDouble();
        }
        final int[][] from = new int[wanted.length][];
        double[] costs = null;
        for (int i = 0; i < wanted.length; i++)
        {
            from[i] = new int[columns.size() * moves];
            costs = advance(costs, from[i], left + i, wanted[i], chances);
        }
        final GroundMap after = map.copy();
        int state = findLast(costs, right);
        for (int i = wanted.length - 1; i >= 0; i--)
        {
            write(after, left + i, state);
            state = from[i][state];
        }
        return after;
    }

    /**
     * Add a column to the lines.
     * 
     * @param last What the lines cost so far by their last state, {@code null} for none.
     * @param from The state before each one, set here.
     * @param x The column of the map.
     * @param wanted The height wanted.
     * @param chances What chance adds to each column.
     * @return What the lines cost by their last state.
     */
    private double[] advance(double[] last, int[] from, int x, int wanted, double[] chances)
    {
        final List<SkylineColumn> columns = skyline.getColumns();
        final double[] costs = new double[from.length];
        Arrays.fill(costs, Double.POSITIVE_INFINITY);
        for (int i = 0; i < columns.size(); i++)
        {
            final SkylineColumn column = columns.get(i);
            for (int move = 0; move < moves; move++)
            {
                if (isMovable(column, move + lowest))
                {
                    final int state = i * moves + move;
                    final double own = getCost(column, move + lowest, x, wanted);
                    costs[state] = own + chances[i] + (last == null ? join(x - 1, x, column, move + lowest)
                                                                    : find(last, from, state));
                }
            }
        }
        return costs;
    }

    /**
     * Tell whether a column may be drawn higher or lower.
     * 
     * @param column The column.
     * @param up The rows up.
     * @return {@code true} if it may.
     */
    private boolean isMovable(SkylineColumn column, int up)
    {
        return (up == 0 || !skyline.isFixed()) && column.isMovable(up, map.getHeight());
    }

    /**
     * Find the best state before one.
     * 
     * @param last What the lines cost by their last state.
     * @param from The state before each one, set here.
     * @param state The state.
     * @return What the line costs with the join.
     */
    private double find(double[] last, int[] from, int state)
    {
        final int column = state / moves;
        final int move = state % moves;
        final int[] before = skyline.getBefore(column);
        final float[] joins = skyline.getCosts(column);
        double best = Double.POSITIVE_INFINITY;
        for (int i = 0; i < before.length; i++)
        {
            final boolean free = column == 0 && before[i] != 0;
            final int fixed = before[i] == 0 ? -lowest : move;
            for (int other = free ? 0 : fixed; other < (free ? moves : fixed + 1); other++)
            {
                final int one = before[i] * moves + other;
                if (last[one] + joins[i] < best)
                {
                    best = last[one] + joins[i];
                    from[state] = one;
                }
            }
        }
        return best;
    }

    /**
     * Get what a column costs by itself.
     * 
     * @param column The column.
     * @param up The rows it is moved up.
     * @param x The column of the map.
     * @param wanted The height wanted.
     * @return The cost.
     */
    private double getCost(SkylineColumn column, int up, int x, int wanted)
    {
        final double cost;
        if (wanted == SAME)
        {
            cost = isThere(column, up, x) ? 0.0 : CHANGED;
        }
        else if (column.top() == 0)
        {
            cost = wanted == 0 ? 0.0 : EMPTY;
        }
        else
        {
            cost = wanted == 0 ? DRAWN : AWAY * Math.abs(column.top() + up - wanted);
        }
        return cost;
    }

    /**
     * Tell whether a column is already in the map.
     * 
     * @param column The column.
     * @param up The rows it is moved up.
     * @param x The column of the map.
     * @return {@code true} if it is.
     */
    private boolean isThere(SkylineColumn column, int up, int x)
    {
        boolean same = true;
        for (int y = 0; y < map.getHeight() && same; y++)
        {
            same = map.get(x, y) == column.getValue(y, up);
        }
        return same;
    }

    /**
     * Get what the join with a column of the map costs.
     * 
     * @param other The column of the map, out of the line.
     * @param x The one of the line beside it.
     * @param column What is drawn there.
     * @param up The rows it is moved up.
     * @return The cost.
     */
    private double join(int other, int x, SkylineColumn column, int up)
    {
        double cost = 0.0;
        for (int y = 0; y < map.getHeight() && map.isIn(other, y); y++)
        {
            final int value = column.getValue(y, up);
            final int beside = map.get(other, y);
            if ((other < x ? pairs.getBeside(beside, value) : pairs.getBeside(value, beside)) > 0.0)
            {
                cost += UNSEEN;
            }
        }
        return cost;
    }

    /**
     * Find the best last state.
     * 
     * @param costs What the lines cost by their last state.
     * @param x The column after them.
     * @return The state.
     */
    private int findLast(double[] costs, int x)
    {
        int best = -lowest;
        double least = Double.POSITIVE_INFINITY;
        for (int state = 0; state < costs.length; state++)
        {
            if (costs[state] < least)
            {
                final SkylineColumn column = skyline.getColumns().get(state / moves);
                final double cost = costs[state] + join(x, x - 1, column, state % moves + lowest);
                best = cost < least ? state : best;
                least = Math.min(least, cost);
            }
        }
        return best;
    }

    /**
     * Write a column.
     * 
     * @param after The map, updated.
     * @param x The column of the map.
     * @param state The state.
     */
    private void write(GroundMap after, int x, int state)
    {
        final SkylineColumn column = skyline.getColumns().get(state / moves);
        final int up = state % moves + lowest;
        for (int y = 0; y < after.getHeight(); y++)
        {
            final boolean own = y - up >= 0 && y - up < column.marks().length;
            after.set(x, y, column.getValue(y, up), own ? column.marks()[y - up] : 0);
        }
    }
}
