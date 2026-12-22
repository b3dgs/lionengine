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
package com.b3dgs.lionengine.showcase.coast;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * Test {@link Sequence}: the same seed gives the same numbers, positive or zero, and under their bound.
 */
final class SequenceTest
{
    /** A seed. */
    private static final long SEED = 454L;
    /** Numbers drawn by a test. */
    private static final int DRAWS = 1000;
    /** A bound. */
    private static final int BOUND = 7;

    /**
     * Test that two sequences of the same seed give the same numbers, none negative, and not always the same one.
     */
    @Test
    void testSameSeedSameNumbers()
    {
        final Sequence first = new Sequence(SEED);
        final Sequence second = new Sequence(SEED);
        final int start = first.next();
        assertEquals(start, second.next());
        int different = 0;
        for (int i = 0; i < DRAWS; i++)
        {
            final int number = first.next();
            assertEquals(number, second.next());
            assertTrue(number >= 0);
            different += number == start ? 0 : 1;
        }
        assertTrue(different > DRAWS / 2);
    }

    /**
     * Test that a sequence started again gives its numbers again, and that another seed gives other numbers.
     */
    @Test
    void testRestart()
    {
        final Sequence sequence = new Sequence(SEED);
        final int first = sequence.next();
        final int second = sequence.next();

        sequence.restart(SEED);
        assertEquals(first, sequence.next());
        assertEquals(second, sequence.next());

        sequence.restart(SEED + 1);
        assertNotEquals(first, sequence.next());
    }

    /**
     * Test that a number under a bound is in {@code [0, bound)} and that every value comes.
     */
    @Test
    void testBound()
    {
        final Sequence sequence = new Sequence(SEED);
        final boolean[] seen = new boolean[BOUND];
        for (int i = 0; i < DRAWS; i++)
        {
            final int number = sequence.next(BOUND);
            assertTrue(number >= 0 && number < BOUND);
            seen[number] = true;
        }
        for (final boolean value : seen)
        {
            assertTrue(value);
        }
    }
}
