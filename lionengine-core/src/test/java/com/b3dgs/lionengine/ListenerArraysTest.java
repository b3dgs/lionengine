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
package com.b3dgs.lionengine;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

/**
 * Tests of {@link ListenerArrays}: a new array at each change, the order of the registrations and the refusals
 * (ADR-0463).
 */
final class ListenerArraysTest
{
    /** Name of the listeners in the messages. */
    private static final String NAME = "Test";

    /**
     * Creates the test.
     */
    ListenerArraysTest()
    {
        super();
    }

    /**
     * A listener is added at the end of a new array, and removed from another one, the arrays given being unchanged.
     */
    @Test
    void testAddRemove()
    {
        final Runnable first = () -> assertEquals(1, 1);
        final Runnable second = () -> assertEquals(2, 2);
        final Runnable third = () -> assertEquals(3, 3);
        final Runnable[] none = new Runnable[0];

        final Runnable[] one = ListenerArrays.add(none, first, NAME);
        final Runnable[] two = ListenerArrays.add(one, second, NAME);
        final Runnable[] three = ListenerArrays.add(two, third, NAME);
        final Runnable[] without = ListenerArrays.remove(three, second, NAME);

        assertEquals(0, none.length);
        assertNotSame(one, two);
        assertArrayEquals(new Runnable[]
        {
            first, second, third
        }, three);
        assertArrayEquals(new Runnable[]
        {
            first, third
        }, without);
        assertEquals(0, ListenerArrays.remove(one, first, NAME).length);
    }

    /**
     * A listener is found by identity: an equal one is another listener.
     */
    @Test
    void testIdentity()
    {
        final String listener = "listener";
        final String equal = new StringBuilder(listener).toString();
        final String[] listeners = ListenerArrays.add(new String[0], listener, NAME);

        assertEquals(2, ListenerArrays.add(listeners, equal, NAME).length);
        assertThrows(IllegalArgumentException.class, () -> ListenerArrays.remove(listeners, equal, NAME));
    }

    /**
     * A listener that is {@code null}, added twice or not registered is refused with the name of its kind.
     */
    @Test
    void testRefused()
    {
        final Runnable listener = () -> assertEquals(1, 1);
        final Runnable[] none = new Runnable[0];
        final Runnable[] one = ListenerArrays.add(none, listener, NAME);

        assertThrows(IllegalArgumentException.class, () -> ListenerArrays.add(none, null, NAME));
        final Exception twice = assertThrows(IllegalArgumentException.class,
                                             () -> ListenerArrays.add(one, listener, NAME));
        final Exception absent = assertThrows(IllegalArgumentException.class,
                                              () -> ListenerArrays.remove(none, listener, NAME));
        assertThrows(IllegalArgumentException.class, () -> ListenerArrays.remove(one, null, NAME));

        assertEquals("Test listener is null or already registered", twice.getMessage());
        assertEquals("Test listener not registered", absent.getMessage());
    }
}
