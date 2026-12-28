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
package com.b3dgs.lionengine.platform.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

/**
 * Test the numbers given to the WebGL objects (ADR-0545).
 */
final class NamesTest
{
    /**
     * A number is never zero, is freed with its object and used again.
     */
    @Test
    void testNames()
    {
        final Names<String> names = new Names<>();
        assertEquals(0, names.add(null));
        assertNull(names.get(0));
        assertEquals(1, names.add("a"));
        assertEquals(2, names.add("b"));
        assertEquals("a", names.remove(1));
        assertNull(names.remove(1));
        assertNull(names.get(1));
        assertNull(names.get(9));
        assertEquals(1, names.add("c"));
        assertEquals(3, names.add("d"));
        names.clear();
        assertNull(names.get(2));
        assertEquals(1, names.add("e"));
    }
}
