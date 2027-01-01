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
package com.b3dgs.lionengine.render.awt;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;

import org.junit.jupiter.api.Test;

/**
 * Tests of {@link AwtHandles}: the slots given again, never the handles (ADR-0641).
 */
final class AwtHandlesTest
{
    /** Handles under test. */
    private final AwtHandles handles = new AwtHandles();

    /**
     * The first handles count from 1, each over its own slot, and the capacity follows their number.
     */
    @Test
    void testTake()
    {
        for (int i = 1; i <= 40; i++)
        {
            final int handle = handles.take();
            assertEquals(i, handle);
            assertEquals(i, handles.find(handle));
            assertTrue(handles.getCapacity() > i);
        }
        assertEquals(0, handles.find(41));
        assertEquals(0, handles.find(0));
        assertEquals(0, handles.find(-1));
        assertEquals(0, handles.find(Integer.MIN_VALUE));
        assertEquals(0, handles.find(Integer.MAX_VALUE));
    }

    /**
     * The slot of a released handle is given again under another handle, and the released one stays dead.
     */
    @Test
    void testRelease()
    {
        final int first = handles.take();
        final int second = handles.take();
        handles.release(first);
        assertEquals(0, handles.find(first));

        final int third = handles.take();

        assertEquals(1, handles.find(third));
        assertEquals(0, handles.find(first));
        assertEquals(2, handles.find(second));
        assertEquals(3, handles.take());
    }

    /**
     * Ten thousand resources made one after the other give ten thousand handles over a few slots: a slot is left out
     * only once its handles are all given.
     */
    @Test
    void testManyRounds()
    {
        final int rounds = 10_000;
        final Set<Integer> given = new HashSet<>();
        for (int i = 0; i < rounds; i++)
        {
            final int handle = handles.take();
            assertTrue(handle > 0 && given.add(Integer.valueOf(handle)), "Handle " + handle);
            handles.release(handle);
        }

        assertEquals(rounds, given.size());
        assertEquals(16, handles.getCapacity());
    }

    /**
     * Many resources released at once give all their slots again.
     */
    @Test
    void testManyAlive()
    {
        final int[] alive = new int[100];
        for (int round = 0; round < 3; round++)
        {
            final Set<Integer> slots = new HashSet<>();
            for (int i = 0; i < alive.length; i++)
            {
                alive[i] = handles.take();
                assertTrue(slots.add(Integer.valueOf(handles.find(alive[i]))));
            }
            for (final int handle : alive)
            {
                handles.release(handle);
            }
        }
        assertEquals(128, handles.getCapacity());
    }
}
