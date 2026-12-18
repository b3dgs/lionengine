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
package com.b3dgs.lionengine.traits;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * Tests of {@link HangLines}: the lines of a row of marks, its runs, its gaps, two kinds side by side and a cell of
 * both kinds (REQ-STD-024, ADR-0426).
 */
final class HangLinesTest
{
    /** The mark of the first kind. */
    private static final int ROPE = 1;
    /** The mark of the second kind. */
    private static final int EDGE = 2;
    /** The row. */
    private static final double ROW = 0.5;

    /**
     * Creates the row: a run of the first kind over the cells {@code 0} to {@code 2}, a gap, a run over {@code 4} and
     * {@code 5}, then the second kind over {@code 6} and {@code 7} side by side, and a cell {@code 8} of both.
     *
     * @return The marks.
     */
    private static MarkCells createRow()
    {
        return new MarkCells(10, 1).set(0, 0, 3, ROPE).set(4, 0, 2, ROPE).set(6, 0, 2, EDGE).set(8, 0, 1, ROPE | EDGE);
    }

    /**
     * A run spans from the left edge of its first cell to the right edge of its last cell, the edge of the grid
     * ending it.
     */
    @Test
    void testRun()
    {
        final MarkCells marks = createRow();

        assertEquals(0.0, HangLines.left(marks, ROPE, 1.5, ROW, 1.0));
        assertEquals(3.0, HangLines.right(marks, ROPE, 1.5, ROW, 1.0));
        assertEquals(0.0, HangLines.left(marks, ROPE, 0.5, ROW, 1.0));
        assertEquals(3.0, HangLines.right(marks, ROPE, 2.5, ROW, 1.0));
    }

    /**
     * A gap between two cells of a kind makes two lines.
     */
    @Test
    void testGap()
    {
        final MarkCells marks = createRow();

        assertEquals(4.0, HangLines.left(marks, ROPE, 4.5, ROW, 1.0));
        assertEquals(6.0, HangLines.right(marks, ROPE, 4.5, ROW, 1.0));
        assertFalse(HangLines.isOf(marks, ROPE, 3.5, ROW));
        assertTrue(HangLines.isOf(marks, ROPE, 4.5, ROW));
    }

    /**
     * Two kinds side by side are two lines, a cell of both kinds belonging to the line of each.
     */
    @Test
    void testKindsSideBySide()
    {
        final MarkCells marks = createRow();

        assertEquals(6.0, HangLines.left(marks, EDGE, 6.5, ROW, 1.0));
        assertEquals(9.0, HangLines.right(marks, EDGE, 6.5, ROW, 1.0));
        assertEquals(8.0, HangLines.left(marks, ROPE, 8.5, ROW, 1.0));
        assertEquals(9.0, HangLines.right(marks, ROPE, 8.5, ROW, 1.0));
        assertTrue(HangLines.isOf(marks, ROPE | EDGE, 6.5, ROW));
    }
}
