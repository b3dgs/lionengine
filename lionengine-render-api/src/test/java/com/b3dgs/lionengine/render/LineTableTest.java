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
package com.b3dgs.lionengine.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

/**
 * Tests of {@link LineTable}: a new table shows each line as it is, a line keeps the values set, and a table of no
 * line or a line outside it is refused (REQ-FLOOR-002, ADR-0256, ADR-0258).
 */
final class LineTableTest
{
    /**
     * A new table shows each line as it is: its own row, from the position 0, one source pixel per pixel.
     */
    @Test
    void testIdentity()
    {
        final LineTable table = new LineTable(5);

        assertEquals(5, table.getLineCount());
        assertEquals(4096, LineTable.ONE);
        for (int line = 0; line < 5; line++)
        {
            assertEquals(line, table.getSourceRow(line));
            assertEquals(0, table.getStart(line));
            assertEquals(LineTable.ONE, table.getStep(line));
        }
    }

    /**
     * A line keeps the row, the start and the step set, any value, and the other lines are left as they were.
     */
    @Test
    void testSet()
    {
        final LineTable table = new LineTable(3);

        table.set(1, -7, -3 * LineTable.ONE, LineTable.ONE / 2);
        table.set(2, Integer.MAX_VALUE, Integer.MIN_VALUE, -LineTable.ONE);

        assertEquals(0, table.getSourceRow(0));
        assertEquals(-7, table.getSourceRow(1));
        assertEquals(-3 * LineTable.ONE, table.getStart(1));
        assertEquals(LineTable.ONE / 2, table.getStep(1));
        assertEquals(Integer.MAX_VALUE, table.getSourceRow(2));
        assertEquals(Integer.MIN_VALUE, table.getStart(2));
        assertEquals(-LineTable.ONE, table.getStep(2));
    }

    /**
     * A table of no line is refused, and so is a line outside the table.
     */
    @Test
    void testRefusals()
    {
        final LineTable table = new LineTable(2);

        assertThrows(IllegalArgumentException.class, () -> new LineTable(0));
        assertThrows(IllegalArgumentException.class, () -> new LineTable(-1));
        assertThrows(IndexOutOfBoundsException.class, () -> table.set(2, 0, 0, 0));
        assertThrows(IndexOutOfBoundsException.class, () -> table.set(-1, 0, 0, 0));
        assertThrows(IndexOutOfBoundsException.class, () -> table.getSourceRow(2));
        assertThrows(IndexOutOfBoundsException.class, () -> table.getStart(-1));
        assertThrows(IndexOutOfBoundsException.class, () -> table.getStep(2));
    }
}
