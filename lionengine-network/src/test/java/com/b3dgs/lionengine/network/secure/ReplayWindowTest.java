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
package com.b3dgs.lionengine.network.secure;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;
import java.util.SplittableRandom;

import org.junit.jupiter.api.Test;

/**
 * Test {@link ReplayWindow} (REQ-NET-022, ADR-0613).
 */
final class ReplayWindowTest
{
    /** The window. */
    private final ReplayWindow window = new ReplayWindow();

    /**
     * A number is accepted once, in any order, unless it is too old or negative.
     */
    @Test
    void testOnce()
    {
        assertTrue(window.isNew(0L));
        window.accept(5L);

        assertFalse(window.isNew(5L));
        assertTrue(window.isNew(0L));
        window.accept(0L);
        assertFalse(window.isNew(0L));
        assertFalse(window.isNew(-1L));

        window.accept(ReplayWindow.SIZE + 3L);

        assertFalse(window.isNew(3L));
        assertTrue(window.isNew(4L));
        assertFalse(window.isNew(5L));
        assertTrue(window.isNew(6L));

        window.accept(Long.MAX_VALUE);
        assertFalse(window.isNew(Long.MAX_VALUE));
        assertFalse(window.isNew(ReplayWindow.SIZE + 4L));
        assertTrue(window.isNew(Long.MAX_VALUE - 1L));
    }

    /**
     * On any order of numbers, the window tells what a list of all of them would.
     */
    @Test
    void testAgainstList()
    {
        final SplittableRandom random = new SplittableRandom(7L);
        final Set<Long> accepted = new HashSet<>();
        long highest = -1L;
        for (int i = 0; i < 50_000; i++)
        {
            final long number = Math.max(0L, highest + random.nextInt(1500) - 1200 + (i % 500 == 0 ? 3000 : 0));
            final boolean expected = number > highest - ReplayWindow.SIZE && !accepted.contains(number);

            assertEquals(expected, window.isNew(number), "Number " + number + " after " + highest);
            if (expected)
            {
                window.accept(number);
                accepted.add(number);
                highest = Math.max(highest, number);
            }
        }
    }
}
