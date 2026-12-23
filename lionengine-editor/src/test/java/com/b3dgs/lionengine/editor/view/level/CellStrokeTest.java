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
package com.b3dgs.lionengine.editor.view.level;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

/**
 * Test the cells of a gesture of the level tab (REQ-EDIT-015, ADR-0436): the line crossed by a drag, the rectangle of
 * an area, both kept inside the level.
 */
final class CellStrokeTest
{
    /** The width of the level. */
    private static final int WIDTH = 6;
    /** The height of the level. */
    private static final int HEIGHT = 4;

    /**
     * Test a stroke: the cells of the line between the positions of the pointer, each once, the cells outside the level
     * left out; no rectangle.
     */
    @Test
    void testLine()
    {
        final CellStroke stroke = new CellStroke();
        assertFalse(stroke.isActive());
        stroke.drag(1, 1);
        assertTrue(stroke.getCells().isEmpty());

        stroke.begin(WIDTH, HEIGHT, 0, 0, false);
        stroke.drag(3, 1);
        stroke.drag(3, 1);
        stroke.drag(3, -2);
        assertTrue(stroke.isActive());
        assertNull(stroke.getRectangle());
        assertEquals(List.of(new TileCell(0, 0), new TileCell(1, 0), new TileCell(2, 1), new TileCell(3, 1),
                             new TileCell(3, 0)),
                     stroke.getCells());

        stroke.cancel();
        assertFalse(stroke.isActive());
        assertTrue(stroke.getCells().isEmpty());
    }

    /**
     * Test an area: the rectangle of the start and the pointer in any direction, cut to the level; outside the level,
     * none.
     */
    @Test
    void testArea()
    {
        final CellStroke stroke = new CellStroke();
        stroke.begin(WIDTH, HEIGHT, 4, 3, true);
        stroke.drag(-1, 2);
        assertEquals(new TileArea(0, 2, 5, 2), stroke.getRectangle());
        assertEquals(10, stroke.getCells().size());
        assertEquals(new TileCell(0, 2), stroke.getCells().get(0));

        stroke.begin(WIDTH, HEIGHT, -3, -3, true);
        stroke.drag(-2, -2);
        assertNull(stroke.getRectangle());
        assertTrue(stroke.getCells().isEmpty());
    }
}
