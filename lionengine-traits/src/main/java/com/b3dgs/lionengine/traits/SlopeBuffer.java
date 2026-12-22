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
import com.b3dgs.lionengine.physics.Slope;
import com.b3dgs.lionengine.physics.SlopeQuery;

/**
 * The slopes found by a {@link SlopeQuery} over an area, in a buffer that grows until they all fit, as {@link
 * com.b3dgs.lionengine.physics.BoxBuffer} for the boxes (REQ-STD-018, ADR-0463). Allocates only when it grows, to
 * {@code max(count, 2 * capacity)} slopes. Runtime thread only.
 */
final class SlopeBuffer
{
    /** The slopes, those of the last query first. */
    private Slope[] slopes = new Slope[0];

    /**
     * Creates an empty buffer.
     */
    SlopeBuffer()
    {
        super();
    }

    /**
     * Finds the slopes overlapping an area, in place of those of the last query.
     *
     * @param query The slopes, {@code null} for none.
     * @param area The area.
     * @return The number of slopes found, in the order of the query.
     */
    int query(SlopeQuery query, Box area)
    {
        int count = query == null ? 0 : query.query(area, slopes);
        if (count > slopes.length)
        {
            final int kept = slopes.length;
            slopes = Arrays.copyOf(slopes, Math.max(count, kept * 2));
            for (int i = kept; i < slopes.length; i++)
            {
                slopes[i] = new Slope();
            }
            count = query.query(area, slopes);
        }
        return count;
    }

    /**
     * Returns one of the slopes of the last query.
     *
     * @param index The index, under the count of the query.
     * @return The element, owned by the buffer and written again by the next query.
     */
    Slope get(int index)
    {
        return slopes[index];
    }
}
