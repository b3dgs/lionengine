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
package com.b3dgs.lionengine.platform;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

/**
 * Test of {@link PlatformListeners}.
 */
final class PlatformListenersTest
{
    /**
     * Listener arrays are replaced at each change; removing an absent listener keeps the array.
     */
    @Test
    void testArrays()
    {
        final String[] none = new String[0];
        final String[] one = PlatformListeners.added(none, "a");
        final String[] two = PlatformListeners.added(one, "b");

        assertArrayEquals(new String[]
        {
            "a", "b"
        }, two);
        assertArrayEquals(new String[]
        {
            "b"
        }, PlatformListeners.removed(two, "a"));
        assertSame(two, PlatformListeners.removed(two, "c"));
        assertArrayEquals(new String[0], PlatformListeners.removed(one, "a"));
        assertEquals(0, none.length);
    }

    /**
     * Close listeners are asked in the order they were added, until the first veto; none accepts the close.
     */
    @Test
    void testClose()
    {
        final PlatformListeners listeners = new PlatformListeners();
        final List<String> calls = new ArrayList<>();
        final CloseListener accept = () -> calls.add("accept");
        final CloseListener veto = () -> !calls.add("veto");
        final CloseListener last = () -> calls.add("last");

        assertTrue(listeners.isCloseAccepted());

        listeners.addClose(accept);
        listeners.addClose(veto);
        listeners.addClose(last);

        assertFalse(listeners.isCloseAccepted());
        assertEquals(List.of("accept", "veto"), calls);

        calls.clear();
        listeners.removeClose(veto);
        listeners.removeClose(veto);

        assertTrue(listeners.isCloseAccepted());
        assertEquals(List.of("accept", "last"), calls);
        assertThrows(IllegalArgumentException.class, () -> listeners.addClose(null));
    }

    /**
     * Focus listeners are told in order; one removed during a delivery is still told by that delivery, and one added
     * during a delivery is told by the next one.
     */
    @Test
    void testFocus()
    {
        final PlatformListeners listeners = new PlatformListeners();
        final List<String> calls = new ArrayList<>();
        final FocusListener late = focused -> calls.add("late " + focused);
        final FocusListener second = focused -> calls.add("second " + focused);
        final FocusListener first = focused ->
        {
            calls.add("first " + focused);
            listeners.removeFocus(second);
            if (focused)
            {
                listeners.addFocus(late);
            }
        };

        listeners.focusChanged(true);
        assertTrue(calls.isEmpty());

        listeners.addFocus(first);
        listeners.addFocus(second);
        listeners.focusChanged(true);
        listeners.focusChanged(false);

        assertEquals(List.of("first true", "second true", "first false", "late false"), calls);
        assertThrows(IllegalArgumentException.class, () -> listeners.addFocus(null));
    }

    /**
     * Lifecycle listeners are told in order, and no longer once removed.
     */
    @Test
    void testLifecycle()
    {
        final PlatformListeners listeners = new PlatformListeners();
        final List<String> calls = new ArrayList<>();
        final LifecycleListener first = foreground -> calls.add("first " + foreground);
        final LifecycleListener second = foreground -> calls.add("second " + foreground);

        listeners.addLifecycle(first);
        listeners.addLifecycle(second);
        listeners.lifecycleChanged(false);
        listeners.removeLifecycle(first);
        listeners.lifecycleChanged(true);

        assertEquals(List.of("first false", "second false", "second true"), calls);
        assertThrows(IllegalArgumentException.class, () -> listeners.addLifecycle(null));
    }
}
