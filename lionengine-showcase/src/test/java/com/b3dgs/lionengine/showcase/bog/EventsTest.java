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

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/**
 * Tests of the events of a step (real-time-strategy.md, "World, steps and orders"): a reusable list that keeps every
 * event added, in order, growing beyond its first size, and is emptied at the start of the next step.
 */
final class EventsTest
{
    /** Events added, more than the first size of the list. */
    private static final int ADDED = 100;

    /**
     * The events are kept in the order they were added, beyond the first size, and cleared.
     */
    @Test
    void testAddAndClear()
    {
        final Events events = new Events();
        assertEquals(0, events.getCount());
        for (int i = 0; i < ADDED; i++)
        {
            events.add(Events.REFUSED, 1 + i % 2, i, -i);
        }
        assertEquals(ADDED, events.getCount());
        for (int i = 0; i < ADDED; i++)
        {
            assertEquals(Events.REFUSED, events.getKind(i));
            assertEquals(1 + i % 2, events.getSide(i));
            assertEquals(i, events.getX(i));
            assertEquals(-i, events.getY(i));
        }
        events.clear();
        assertEquals(0, events.getCount());
        events.add(Events.REFUSED, 2, 3.5, 4.5);
        assertEquals(1, events.getCount());
        assertEquals(2, events.getSide(0));
        assertEquals(3.5, events.getX(0));
        assertEquals(4.5, events.getY(0));
    }
}
