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
package com.b3dgs.lionengine.tilemap;

/**
 * The fill of a {@link TileFill} once its search failed: each cell decided once, never undone, so that every cell
 * takes a value of its class (REQ-MAP-024, owner decision 1 A, ADR-0434).
 *
 * <p>
 * The candidates of each cell start as the values of its class seen beside each fixed neighbor; each decided cell keeps
 * in the candidates of its neighbors the values seen beside its value. The cell with the fewest candidates, at least
 * one, is decided next (ties: the first in the order of the visit), its value drawn among its candidates with a weight
 * of its count; once no cell has a candidate left, the cells without candidate are decided in the order of the visit,
 * each taking the value of its class with the fewest unseen pairs with its decided and fixed neighbors (ties: the
 * larger count, then a seeded draw among the ties).
 * </p>
 */
final class TileFillGreedy
{
    /** The problem. */
    private final TileFillProblem problem;
    /** The number of words of a set. */
    private final int words;
    /** The candidates of each cell, by {@code cell * words}. */
    private final long[] domains;
    /** The values of the class of a cell, of {@code words} words. */
    private final long[] own;
    /** Whether each cell is decided. */
    private final boolean[] decided;

    /**
     * Creates the fill of a problem.
     *
     * @param problem The problem.
     */
    TileFillGreedy(TileFillProblem problem)
    {
        super();

        this.problem = problem;
        words = problem.getWords();
        domains = new long[problem.getCount() * words];
        own = new long[words];
        decided = new boolean[problem.getCount()];
    }

    /**
     * Gives a value of its class to each cell.
     *
     * @param values The value of each cell, written.
     */
    void solve(int[] values)
    {
        final int count = problem.getCount();
        for (int cell = 0; cell < count; cell++)
        {
            problem.writeInitial(cell, domains, cell * words);
        }
        for (int step = 0; step < count; step++)
        {
            int cell = pick();
            final int value;
            if (cell >= 0)
            {
                value = problem.draw(domains, cell * words);
            }
            else
            {
                cell = firstUndecided();
                value = leastUnseen(cell, values);
            }
            values[cell] = value;
            decided[cell] = true;
            restrict(cell, value);
        }
    }

    /**
     * Returns the undecided cell with the fewest candidates, at least one; ties the first.
     *
     * @return The cell, {@code -1} if no undecided cell has a candidate.
     */
    private int pick()
    {
        int best = -1;
        int fewest = Integer.MAX_VALUE;
        for (int cell = 0; cell < decided.length; cell++)
        {
            if (!decided[cell])
            {
                final int candidates = problem.count(domains, cell * words);
                if (candidates > 0 && candidates < fewest)
                {
                    best = cell;
                    fewest = candidates;
                }
            }
        }
        return best;
    }

    /**
     * Returns the first undecided cell.
     *
     * @return The cell, {@code -1} if every cell is decided.
     */
    private int firstUndecided()
    {
        int cell = 0;
        while (cell < decided.length && decided[cell])
        {
            cell++;
        }
        return cell < decided.length ? cell : -1;
    }

    /**
     * Keeps in the candidates of the undecided neighbors of a cell the values seen beside its value.
     *
     * @param cell The decided cell.
     * @param value Its value.
     */
    private void restrict(int cell, int value)
    {
        for (int direction = 0; direction < TileFillProblem.DIRECTIONS; direction++)
        {
            final int neighbor = problem.getNeighbor(cell, direction);
            if (neighbor >= 0 && !decided[neighbor])
            {
                problem.and(domains, neighbor * words, direction, value);
            }
        }
    }

    /**
     * Returns the value of the class of a cell with the fewest unseen pairs with its decided and fixed neighbors; ties
     * the larger count, then a seeded draw among the ties.
     *
     * @param cell The cell, of a class with a value seen.
     * @param values The values of the decided cells.
     * @return The value.
     */
    private int leastUnseen(int cell, int[] values)
    {
        problem.writeClass(cell, own, 0);
        int best = -1;
        int fewest = Integer.MAX_VALUE;
        long weight = 0L;
        int ties = 0;
        for (int value = problem.next(own, 0, 0); value >= 0; value = problem.next(own, 0, value + 1))
        {
            final int unseen = unseen(cell, value, values);
            final long count = problem.getWeight(value);
            final boolean better = unseen < fewest || unseen == fewest && count > weight;
            if (better)
            {
                best = value;
                fewest = unseen;
                weight = count;
                ties = 1;
            }
            else if (unseen == fewest && count == weight)
            {
                ties++;
                if (problem.nextInt(ties) == 0)
                {
                    best = value;
                }
            }
        }
        return best;
    }

    /**
     * Returns the number of pairs of a value in a cell never seen with its decided and fixed neighbors.
     *
     * @param cell The cell.
     * @param value The value of the cell.
     * @param values The values of the decided cells.
     * @return The number of unseen pairs, in {@code [0, 4]}.
     */
    private int unseen(int cell, int value, int[] values)
    {
        int unseen = 0;
        for (int direction = 0; direction < TileFillProblem.DIRECTIONS; direction++)
        {
            final int neighbor = problem.getNeighbor(cell, direction);
            final boolean miss;
            if (neighbor == TileFillProblem.FIXED)
            {
                miss = !problem.isSeen(direction, value, problem.getFixed(cell, direction));
            }
            else
            {
                miss = neighbor >= 0 && decided[neighbor] && !problem.isSeen(direction, value, values[neighbor]);
            }
            if (miss)
            {
                unseen++;
            }
        }
        return unseen;
    }
}
