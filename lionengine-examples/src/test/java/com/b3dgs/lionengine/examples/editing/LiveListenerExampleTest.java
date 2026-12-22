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
package com.b3dgs.lionengine.examples.editing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.resources.memory.MemoryProvider;

/**
 * Runs {@link LiveListenerExample}: a remote group applied and told as remote, a stale one refused, the group of the
 * game told as local, each after the reload of the file; the notice kept (REQ-DOC-001, REQ-EDIT-004, ADR-0401).
 */
final class LiveListenerExampleTest
{
    /**
     * The events of the example, in order.
     */
    @Test
    void testRun()
    {
        final List<String> events = LiveListenerExample.run(new MemoryProvider(), new Log());

        assertEquals(6, events.size(), events.toString());
        assertEquals("reloaded " + LiveListenerExample.REMOTE_RATE, events.get(0));
        assertEquals("remote particles/dust.json revision 0", events.get(1));
        assertTrue(events.get(2).startsWith("refused particles/dust.json: Group not applied: "), events.get(2));
        assertEquals("reloaded " + LiveListenerExample.LOCAL_RATE, events.get(3));
        assertEquals("local particles/dust.json revision 1", events.get(4));
        assertEquals("notice " + LiveListenerExample.NOTICE, events.get(5));
    }
}
