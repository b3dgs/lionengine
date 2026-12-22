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

import java.util.Arrays;

import com.b3dgs.lionengine.physics.Box;
import com.b3dgs.lionengine.physics.SideQuery;
import com.b3dgs.lionengine.physics.SidedBox;

/**
 * The cells found by a {@link SideQuery} over an area, in a buffer that grows until they all fit, as {@link
 * com.b3dgs.lionengine.physics.BoxBuffer} for the boxes (REQ-MAP-021, ADR-0463). Allocates only when it grows, to
 * {@code max(count, 2 * capacity)} cells. Runtime thread only.
 */
final class SideBuffer
{
    /** The cells, those of the last query first. */
    private SidedBox[] cells = new SidedBox[0];

    /**
     * Creates an empty buffer.
     */
    SideBuffer()
    {
        super();
    }

    /**
     * Finds the cells overlapping an area, in place of those of the last query.
     *
     * @param query The cells, {@code null} for none.
     * @param area The area.
     * @return The number of cells found, in the order of the query.
     */
    int query(SideQuery query, Box area)
    {
        int count = query == null ? 0 : query.query(area, cells);
        if (count > cells.length)
        {
            final int kept = cells.length;
            cells = Arrays.copyOf(cells, Math.max(count, kept * 2));
            for (int i = kept; i < cells.length; i++)
            {
                cells[i] = new SidedBox();
            }
            count = query.query(area, cells);
        }
        return count;
    }

    /**
     * Returns one of the cells of the last query.
     *
     * @param index The index, under the count of the query.
     * @return The element, owned by the buffer and written again by the next query.
     */
    SidedBox get(int index)
    {
        return cells[index];
    }
}
