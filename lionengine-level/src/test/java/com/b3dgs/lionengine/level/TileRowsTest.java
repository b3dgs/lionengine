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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.tilemap.TileOrientation;

/**
 * Tests of {@link TileRows}: every orientation written with its letters and read back, the packed cells, the number of
 * cells of a row (ADR-0380, level-format.md, "Rows of a tile layer").
 */
final class TileRowsTest
{
    /**
     * Each of the eight orientations is written with its letters in the order d, h, v and read back.
     */
    @Test
    void testOrientations()
    {
        final int[] cells = new int[TileOrientation.COUNT];
        for (int orientation = 0; orientation < TileOrientation.COUNT; orientation++)
        {
            cells[orientation] = TileRows.pack(orientation + 1, orientation);
        }

        final String row = TileRows.encode(cells, 0, cells.length);
        final int[] read = new int[cells.length];
        TileRows.decode(row, cells.length, read, 0);

        assertEquals("1 2h 3v 4hv 5d 6dh 7dv 8dhv", row);
        for (int orientation = 0; orientation < TileOrientation.COUNT; orientation++)
        {
            assertEquals(orientation + 1, TileRows.tileOf(read[orientation]));
            assertEquals(orientation, TileRows.orientationOf(read[orientation]));
        }
    }

    /**
     * An empty cell is packed as {@link TileMap#EMPTY} without orientation, the largest tile with every flip keeps
     * both.
     */
    @Test
    void testPack()
    {
        assertEquals(TileMap.EMPTY, TileRows.pack(TileMap.EMPTY, TileOrientation.NONE));
        assertEquals(TileMap.EMPTY, TileRows.tileOf(TileMap.EMPTY));
        assertEquals(TileOrientation.NONE, TileRows.orientationOf(TileMap.EMPTY));
        final int cell = TileRows.pack(TileMap.MAX_TILES - 1, TileOrientation.ROTATE_270 | TileOrientation.FLIP_VERTICAL);
        assertEquals(TileMap.MAX_TILES - 1, TileRows.tileOf(cell));
        assertEquals(TileOrientation.COUNT - 1, TileRows.orientationOf(cell));
    }

    /**
     * A row of another number of cells is refused before its cells are decoded.
     */
    @Test
    void testCount()
    {
        TileRows.checkCount(". . .", 3);
        TileRows.checkCount("x", 1);
        assertThrows(IllegalArgumentException.class, () -> TileRows.checkCount(". .", 3));
        assertThrows(IllegalArgumentException.class, () -> TileRows.checkCount("", 2));
        final int[] cells = new int[2];
        assertThrows(IllegalArgumentException.class, () -> TileRows.decode("0 0 0", 2, cells, 0));
    }
}
