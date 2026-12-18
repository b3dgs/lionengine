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

import java.util.Arrays;

/**
 * The search of a {@link TileFill}: a constraint propagation over the candidates of the cells, with choices undone up
 * to a bound (REQ-MAP-024, ADR-0434).
 *
 * <p>
 * The candidates of each cell start as the values of its class seen beside each fixed neighbor; a candidate without a
 * seen partner among the candidates of a neighbor to fill is removed, until no candidate is removed. Then the cell with
 * the fewest candidates, more than one, is decided (ties: the first in the order of the visit), its value drawn among
 * its candidates with a weight of its count, and the removal goes on. A cell left without candidate undoes the last
 * choice, its value removed from the candidates of its cell; the search fails once the number of choices undone
 * reaches the bound, or a cell is left without candidate with no choice to undo. The changes of the candidates are
 * kept in a trail, so a choice is undone without copying the candidates.
 * </p>
 */
final class TileFillSearch
{
    /** The initial capacity of the trail. */
    private static final int CAPACITY = 64;

    /** The problem. */
    private final TileFillProblem problem;
    /** The number of words of a set. */
    private final int words;
    /** The number of choices undone before the search fails. */
    private final int bound;
    /** The candidates of each cell, by {@code cell * words}. */
    private final long[] domains;
    /** The values allowed by a cell, of {@code words} words. */
    private final long[] support;
    /** The cells whose candidates changed, to propagate. */
    private final int[] queue;
    /** Whether each cell is in the queue. */
    private final boolean[] queued;
    /** The cell of each choice. */
    private final int[] choiceCells;
    /** The value of each choice. */
    private final int[] choiceValues;
    /** The size of the trail at each choice. */
    private final int[] choiceMarks;
    /** The index of each word changed, in the order of the changes. */
    private int[] trailIndexes = new int[CAPACITY];
    /** The value each word changed had before. */
    private long[] trailWords = new long[CAPACITY];
    /** The number of changes in the trail. */
    private int trailSize;
    /** The number of choices made and not undone. */
    private int level;
    /** The first cell of the queue. */
    private int head;
    /** The number of cells in the queue. */
    private int queueSize;
    /** The number of choices undone. */
    private int undone;

    /**
     * Creates the search of a problem.
     *
     * @param problem The problem.
     * @param bound The number of choices undone before the search fails.
     */
    TileFillSearch(TileFillProblem problem, int bound)
    {
        super();

        this.problem = problem;
        this.bound = bound;
        words = problem.getWords();
        final int count = problem.getCount();
        domains = new long[count * words];
        support = new long[words];
        queue = new int[count];
        queued = new boolean[count];
        choiceCells = new int[count];
        choiceValues = new int[count];
        choiceMarks = new int[count];
    }

    /**
     * Searches a value for each cell, every pair with its neighbors seen.
     *
     * @param values The value of each cell, written on success.
     * @return {@code true} if every cell has a value, {@code false} if the search failed.
     */
    boolean solve(int[] values)
    {
        boolean solved = start();
        int cell = solved ? pick() : -1;
        while (cell >= 0)
        {
            choose(cell);
            boolean consistent = propagate();
            while (!consistent && backtrack())
            {
                consistent = propagate();
            }
            solved = consistent;
            cell = consistent ? pick() : -1;
        }
        if (solved)
        {
            for (int i = 0; i < values.length; i++)
            {
                values[i] = problem.next(domains, i * words, 0);
            }
        }
        return solved;
    }

    /**
     * Writes the first candidates of each cell, then removes those without a seen partner.
     *
     * @return {@code false} if a cell is left without candidate.
     */
    private boolean start()
    {
        final int count = problem.getCount();
        boolean empty = false;
        for (int cell = 0; cell < count; cell++)
        {
            problem.writeInitial(cell, domains, cell * words);
            empty = empty || problem.count(domains, cell * words) == 0;
            enqueue(cell);
        }
        return !empty && propagate();
    }

    /**
     * Returns the number of choices undone by the last search.
     *
     * @return The number of choices undone.
     */
    int getUndone()
    {
        return undone;
    }

    /**
     * Returns the cell to decide: the one with the fewest candidates, more than one; ties the first.
     *
     * @return The cell, {@code -1} if every cell has one candidate.
     */
    private int pick()
    {
        int best = -1;
        int fewest = Integer.MAX_VALUE;
        final int count = problem.getCount();
        for (int cell = 0; cell < count; cell++)
        {
            final int candidates = problem.count(domains, cell * words);
            if (candidates > 1 && candidates < fewest)
            {
                best = cell;
                fewest = candidates;
            }
        }
        return best;
    }

    /**
     * Decides a cell: draws its value among its candidates and keeps it alone.
     *
     * @param cell The cell, of more than one candidate.
     */
    private void choose(int cell)
    {
        final int offset = cell * words;
        final int value = problem.draw(domains, offset);
        choiceCells[level] = cell;
        choiceValues[level] = value;
        choiceMarks[level] = trailSize;
        level++;
        for (int i = 0; i < words; i++)
        {
            change(offset + i, i == TileFillProblem.word(value) ? TileFillProblem.bit(value) : 0L);
        }
        enqueue(cell);
    }

    /**
     * Undoes the last choice and removes its value from its cell, as many times as a cell is left without candidate.
     *
     * @return {@code true} if a choice was undone and its cell keeps a candidate, {@code false} if the search fails.
     */
    private boolean backtrack()
    {
        clearQueue();
        boolean undo = true;
        boolean kept = false;
        while (undo && !kept)
        {
            undo = level > 0 && undone < bound;
            if (undo)
            {
                undone++;
                level--;
                restore(choiceMarks[level]);
                final int cell = choiceCells[level];
                final int value = choiceValues[level];
                final int index = cell * words + TileFillProblem.word(value);
                change(index, domains[index] & ~TileFillProblem.bit(value));
                kept = problem.count(domains, cell * words) > 0;
                if (kept)
                {
                    enqueue(cell);
                }
            }
        }
        return kept;
    }

    /**
     * Removes the candidates without a seen partner among the candidates of a neighbor, from the cells of the queue on.
     *
     * @return {@code false} if a cell is left without candidate.
     */
    private boolean propagate()
    {
        boolean consistent = true;
        while (consistent && queueSize > 0)
        {
            final int cell = queue[head];
            queued[cell] = false;
            head = (head + 1) % queue.length;
            queueSize--;
            for (int direction = 0; direction < TileFillProblem.DIRECTIONS && consistent; direction++)
            {
                final int neighbor = problem.getNeighbor(cell, direction);
                if (neighbor >= 0)
                {
                    consistent = revise(cell, direction, neighbor);
                }
            }
        }
        if (!consistent)
        {
            clearQueue();
        }
        return consistent;
    }

    /**
     * Keeps in the candidates of a neighbor the values seen beside a candidate of a cell.
     *
     * @param cell The cell.
     * @param direction The direction from the cell to the neighbor.
     * @param neighbor The neighbor, a cell to fill.
     * @return {@code false} if the neighbor is left without candidate.
     */
    private boolean revise(int cell, int direction, int neighbor)
    {
        Arrays.fill(support, 0L);
        final int offset = cell * words;
        for (int value = problem.next(domains, offset, 0); value >= 0; value = problem.next(domains, offset, value + 1))
        {
            problem.or(support, direction, value);
        }
        final int target = neighbor * words;
        boolean changed = false;
        for (int i = 0; i < words; i++)
        {
            final long kept = domains[target + i] & support[i];
            if (kept != domains[target + i])
            {
                change(target + i, kept);
                changed = true;
            }
        }
        if (changed)
        {
            enqueue(neighbor);
        }
        return problem.count(domains, target) > 0;
    }

    /**
     * Changes a word of the candidates, keeping its value in the trail.
     *
     * @param index The index of the word.
     * @param word The new word.
     */
    private void change(int index, long word)
    {
        if (trailSize == trailIndexes.length)
        {
            trailIndexes = Arrays.copyOf(trailIndexes, trailSize * 2);
            trailWords = Arrays.copyOf(trailWords, trailSize * 2);
        }
        trailIndexes[trailSize] = index;
        trailWords[trailSize] = domains[index];
        trailSize++;
        domains[index] = word;
    }

    /**
     * Restores the candidates as they were when the trail had a size.
     *
     * @param mark The size of the trail to go back to.
     */
    private void restore(int mark)
    {
        while (trailSize > mark)
        {
            trailSize--;
            domains[trailIndexes[trailSize]] = trailWords[trailSize];
        }
    }

    /**
     * Adds a cell to the queue, unless it is in it.
     *
     * @param cell The cell.
     */
    private void enqueue(int cell)
    {
        if (!queued[cell])
        {
            queued[cell] = true;
            queue[(head + queueSize) % queue.length] = cell;
            queueSize++;
        }
    }

    /**
     * Empties the queue.
     */
    private void clearQueue()
    {
        while (queueSize > 0)
        {
            queued[queue[head]] = false;
            head = (head + 1) % queue.length;
            queueSize--;
        }
    }
}
