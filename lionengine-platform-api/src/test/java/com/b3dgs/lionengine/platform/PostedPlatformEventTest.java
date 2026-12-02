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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

/**
 * Test of {@link PostedPlatformEvent}.
 */
final class PostedPlatformEventTest
{
    /**
     * An event keeps its kind and surface size, and hands itself to its handler at each delivery.
     */
    @Test
    void testDeliver()
    {
        final List<PlatformEvent> delivered = new ArrayList<>();
        final PostedPlatformEvent event = new PostedPlatformEvent(delivered::add,
                                                                  PlatformEvent.Kind.SURFACE_RESIZED,
                                                                  640,
                                                                  360);

        assertEquals(PlatformEvent.Kind.SURFACE_RESIZED, event.getKind());
        assertEquals(640, event.getSurfaceWidth());
        assertEquals(360, event.getSurfaceHeight());
        assertEquals(0, delivered.size());

        event.deliver();

        assertEquals(1, delivered.size());
        assertSame(event, delivered.get(0));
    }

    /**
     * A missing handler or kind, or a negative size, is refused; an empty surface is not.
     */
    @Test
    void testArguments()
    {
        final PlatformEventHandler handler = event ->
        {
            // Nothing to apply.
        };
        final PlatformEvent.Kind kind = PlatformEvent.Kind.FOCUS_LOST;

        assertThrows(IllegalArgumentException.class, () -> new PostedPlatformEvent(null, kind, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> new PostedPlatformEvent(handler, null, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> new PostedPlatformEvent(handler, kind, -1, 1));
        assertThrows(IllegalArgumentException.class, () -> new PostedPlatformEvent(handler, kind, 1, -1));
        assertEquals(0, new PostedPlatformEvent(handler, kind, 0, 0).getSurfaceWidth());
    }
}
