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
import com.b3dgs.lionengine.edit.session.GameSession;
import com.b3dgs.lionengine.resources.memory.MemoryProvider;

/**
 * Runs {@link EditSessionExample}: the code shown, the editor attached, its group applied in the game at the next turn
 * (REQ-DOC-001, REQ-EDIT-005, ADR-0402).
 */
final class EditSessionExampleTest
{
    /**
     * The events of the example, in order.
     */
    @Test
    void testRun()
    {
        final List<String> events = EditSessionExample.run(new MemoryProvider(), new Log());

        assertEquals(5, events.size(), events.toString());
        assertTrue(events.get(0).matches("notice Attach: [0-9]{6} \\(port 19890\\)"), events.get(0));
        assertEquals("hello example:game [lionengine.particles]", events.get(1));
        assertEquals("reloaded " + EditSessionExample.RATE, events.get(2));
        assertEquals("applied 1 particles/dust.json revision 1", events.get(3));
        assertEquals("notice " + GameSession.NOTICE_ATTACHED + EditSessionExample.EDITOR, events.get(4));
    }
}
