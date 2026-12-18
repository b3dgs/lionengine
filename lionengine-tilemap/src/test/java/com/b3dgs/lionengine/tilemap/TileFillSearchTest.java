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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;

import org.junit.jupiter.api.Test;

/**
 * Tests of the search and of the fallback of {@link TileFill} on problems no map makes: a ring of three cells, each
 * beside the next on its right, where two neighbors must differ (ADR-0434). With two values the ring has no solution
 * though every value has a partner: the search undoes its choice and fails; the fallback decides every cell.
 */
final class TileFillSearchTest
{
    /** The cells of the ring. */
    private static final int CELLS = 3;

    /**
     * Creates the test.
     */
    TileFillSearchTest()
    {
        super();
    }

    /**
     * Two values: the search undoes its first choice, then fails; with a bound of {@code 0} it fails without undoing.
     */
    @Test
    void testRingOfTwo()
    {
        final int[] values = new int[CELLS];
        final TileFillSearch search = new TileFillSearch(ring(2, 1L), TileFill.BOUND * CELLS);

        assertFalse(search.solve(values));
        assertEquals(1, search.getUndone());

        final TileFillSearch bounded = new TileFillSearch(ring(2, 1L), 0);
        assertFalse(bounded.solve(values));
        assertEquals(0, bounded.getUndone());
    }

    /**
     * Three values: the search finds the three values, each cell differing from the next.
     */
    @Test
    void testRingOfThree()
    {
        final int[] values = new int[CELLS];
        final TileFillSearch search = new TileFillSearch(ring(3, 7L), TileFill.BOUND * CELLS);

        assertTrue(search.solve(values));
        for (int cell = 0; cell < CELLS; cell++)
        {
            assertNotEquals(values[cell], values[(cell + 1) % CELLS]);
        }
    }

    /**
     * The fallback decides every cell of the ring of two values, a value for each, two neighbors only being equal.
     */
    @Test
    void testFallback()
    {
        final int[] values =
        {
            -1, -1, -1
        };
        new TileFillGreedy(ring(2, 1L)).solve(values);

        int equal = 0;
        for (int cell = 0; cell < CELLS; cell++)
        {
            assertTrue(values[cell] == 0 || values[cell] == 1);
            if (values[cell] == values[(cell + 1) % CELLS])
            {
                equal++;
            }
        }
        assertEquals(1, equal);
    }

    /**
     * The next value of a set skips the empty words.
     */
    @Test
    void testNext()
    {
        final TileFillProblem problem = new TileFillProblem(1, new long[130], 1L);
        final long[] set = new long[problem.getWords()];
        set[2] = 1L;

        assertEquals(3, problem.getWords());
        assertEquals(128, problem.next(set, 0, 0));
        assertEquals(-1, problem.next(set, 0, 129));
        assertEquals(-1, problem.next(set, 0, 192));
    }

    /**
     * Creates a ring of three cells, each the right neighbor of the previous, the values of a pair seen when they
     * differ.
     *
     * @param size The number of values.
     * @param seed The seed.
     * @return The problem.
     */
    private static TileFillProblem ring(int size, long seed)
    {
        final long[] weights = new long[size];
        Arrays.fill(weights, 1L);
        final TileFillProblem problem = new TileFillProblem(CELLS, weights, seed);
        for (int cell = 0; cell < CELLS; cell++)
        {
            problem.setNeighbor(cell, TileFillProblem.RIGHT, (cell + 1) % CELLS, TileFillProblem.UNSEEN);
            problem.setNeighbor(cell, TileFillProblem.LEFT, (cell + CELLS - 1) % CELLS, TileFillProblem.UNSEEN);
            problem.setNeighbor(cell, TileFillProblem.UP, TileFillProblem.OUTSIDE, TileFillProblem.UNSEEN);
            problem.setNeighbor(cell, TileFillProblem.DOWN, TileFillProblem.OUTSIDE, TileFillProblem.UNSEEN);
            for (int value = 0; value < size; value++)
            {
                problem.addCandidate(cell, value);
            }
        }
        for (int first = 0; first < size; first++)
        {
            for (int second = 0; second < size; second++)
            {
                if (first != second)
                {
                    problem.addPair(TileFillProblem.RIGHT, first, second);
                }
            }
        }
        return problem;
    }
}
