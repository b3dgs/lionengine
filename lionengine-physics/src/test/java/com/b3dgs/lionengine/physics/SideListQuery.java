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
package com.b3dgs.lionengine.physics;

/**
 * A {@link SideQuery} over a fixed list of sided boxes, compared one by one: the reference of the contract, for the
 * tests of the collision systems (ADR-0045, ADR-0424).
 *
 * <p>
 * Public in the {@code physics} test JAR. Finds the boxes of the list that overlap the area by
 * {@link SidedBox#overlaps(Box)}, in list order; allocates nothing per query.
 * </p>
 *
 * @since 11.0.0
 */
public final class SideListQuery implements SideQuery
{
    /** The sided boxes, copied. */
    private final SidedBox[] boxes;

    /**
     * Creates the query.
     *
     * @param boxes The sided boxes, copied.
     */
    public SideListQuery(SidedBox... boxes)
    {
        this.boxes = new SidedBox[boxes.length];
        for (int i = 0; i < boxes.length; i++)
        {
            this.boxes[i] = new SidedBox();
            this.boxes[i].set(boxes[i]);
        }
    }

    @Override
    public int query(Box area, SidedBox[] results)
    {
        if (area == null || results == null)
        {
            throw new IllegalArgumentException("Area or results are null");
        }
        int count = 0;
        for (final SidedBox box : boxes)
        {
            if (box.overlaps(area))
            {
                if (count < results.length)
                {
                    results[count].set(box);
                }
                count++;
            }
        }
        return count;
    }
}
