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
package com.b3dgs.lionengine.level;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Tests of {@link MarkRows}: a row of marks written and read back, the cells without mark, the largest masks, and the
 * refused tokens (REQ-MAP-023, ADR-0424).
 */
final class MarkRowsTest
{
    /**
     * Marks written in lower-case hexadecimal, {@code .} for none, and read back equal.
     */
    @Test
    void testRoundTrip()
    {
        final int[] marks =
        {
            0, 1, 0xa, 0x8000_0000, -1, 0x7fff_ffff, 0x10
        };

        final String row = MarkRows.encode(marks, 0, marks.length);
        final int[] read = new int[marks.length + 2];
        MarkRows.decode(row, marks.length, read, 2);

        assertEquals(". 1 a 80000000 ffffffff 7fffffff 10", row);
        assertArrayEquals(marks, Arrays.copyOfRange(read, 2, read.length));
        assertEquals(". .", MarkRows.encode(new int[2], 0, 2));
    }

    /**
     * A token that is not a mask is refused, naming its column and the token.
     *
     * @param token The refused token, in the middle of a row of three cells.
     */
    @ParameterizedTest
    @ValueSource(strings =
    {
        "0", "01", "A", "g", "x", "..", "-1", "0x1", "100000000", "1f.", "ff_"
    })
    void testRefused(String token)
    {
        final int[] marks = new int[3];
        final IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                                                            () -> MarkRows.decode(". " + token + " 1", 3, marks, 0));
        assertTrue(error.getMessage().startsWith(MarkRows.ERROR_MARKS + "1: " + token), error.getMessage());
    }

    /**
     * A row of another number of cells, or with an empty cell, is refused.
     */
    @Test
    void testCount()
    {
        final int[] marks = new int[3];
        assertThrows(IllegalArgumentException.class, () -> MarkRows.decode(". .", 3, marks, 0));
        assertThrows(IllegalArgumentException.class, () -> MarkRows.decode(". . . .", 3, marks, 0));
        assertThrows(IllegalArgumentException.class, () -> MarkRows.decode(".  .", 3, marks, 0));
    }
}
