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
package com.b3dgs.lionengine.platform.ios;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/**
 * Tests {@link FieldText} (REQ-PLATFORM-010, ADR-0550).
 */
final class FieldTextTest
{
    /**
     * Checks what a change gives.
     *
     * @param erased The number of characters erased.
     * @param typed The text typed.
     * @param value The text of the field.
     */
    private static void check(int erased, String typed, String value)
    {
        assertEquals(erased, FieldText.getErased(value));
        assertEquals(typed, FieldText.getTyped(value));
    }

    /**
     * What follows the kept text is typed, what misses in it is erased, and a text may replace its end.
     */
    @Test
    void testChanges()
    {
        final String half = FieldText.KEPT.substring(1);
        check(0, "", FieldText.KEPT);
        check(0, "h\u00e9", FieldText.KEPT + "h\u00e9");
        check(1, "", half);
        check(2, "", "");
        check(1, "a", half + "a");
        check(2, "ab", "ab");
    }
}
