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
package com.b3dgs.lionengine.showcase.hollow;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;

/**
 * Tests of the options of the menu: the three ways to make one and the test of a key option (REQ-DOC-001,
 * ADR-0185).
 */
final class OptionTest
{
    /**
     * Creates the test.
     */
    OptionTest()
    {
        super();
    }

    /**
     * An option with a value shows and changes it, has no action and binds no key.
     */
    @Test
    void testValue()
    {
        final AtomicInteger steps = new AtomicInteger();
        final Option option = Option.value("Volume", game -> "7", (game, step) -> steps.addAndGet(step));

        assertEquals("Volume", option.label());
        assertEquals("7", option.value().apply(null));
        option.change().accept(null, -1);
        assertEquals(-1, steps.get());
        assertNull(option.action());
        assertTrue(option.slot() < 0);
        assertFalse(option.isKey());
    }

    /**
     * An option with an action has nothing to show nor to change, and binds no key.
     */
    @Test
    void testAction()
    {
        final AtomicInteger done = new AtomicInteger();
        final Option option = Option.action("Back", menu -> done.incrementAndGet());

        assertEquals("Back", option.label());
        assertNotNull(option.action());
        option.action().accept(null);
        assertEquals(1, done.get());
        assertNull(option.value());
        assertNull(option.change());
        assertFalse(option.isKey());
    }

    /**
     * An option that chooses a key binds its slot, even the first one, and has nothing else.
     */
    @Test
    void testKey()
    {
        final Option option = Option.key("Up", 0);

        assertEquals("Up", option.label());
        assertEquals(0, option.slot());
        assertNull(option.value());
        assertNull(option.change());
        assertNull(option.action());
        assertTrue(option.isKey());
        assertTrue(Option.key("Fire", 5).isKey());
    }
}
