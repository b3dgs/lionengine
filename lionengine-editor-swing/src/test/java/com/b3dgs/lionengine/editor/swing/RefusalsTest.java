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
package com.b3dgs.lionengine.editor.swing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * Test the refusals of the tabs: a reading that a refusal replaces keeps the refusal, and a refusal is described by
 * its message.
 */
final class RefusalsTest
{
    /**
     * Creates the test.
     */
    RefusalsTest()
    {
        super();
    }

    /**
     * Test a reading that succeeds gives its value, and a reading that is refused keeps the refusal.
     */
    @Test
    void testAttempt()
    {
        final Refusals.Attempt<String> read = Refusals.attempt(() -> "level");
        assertEquals("level", read.value());
        assertNull(read.refusal());
        assertFalse(read.isRefused());

        final IllegalArgumentException invalid = new IllegalArgumentException("Invalid");
        final Refusals.Attempt<String> refused = Refusals.attempt(() ->
        {
            throw invalid;
        });
        assertNull(refused.value());
        assertSame(invalid, refused.refusal());
        assertTrue(refused.isRefused());
    }

    /**
     * Test a refusal is described by its message, by the name of its class without one.
     */
    @Test
    void testDescribe()
    {
        assertEquals("Invalid", Refusals.describe(new IllegalArgumentException("Invalid")));
        assertEquals(IllegalArgumentException.class.getName(), Refusals.describe(new IllegalArgumentException()));
    }
}
