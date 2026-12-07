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
 * A {@link SlopeQuery} over a fixed list of slopes, compared one by one: the reference of the contract, for the tests
 * of the collision systems (ADR-0045, ADR-0240).
 *
 * <p>
 * Public in the {@code physics} test JAR. Finds the slopes of the list whose box overlaps the area by
 * {@link Slope#overlaps(Box)}, in list order; allocates nothing per query.
 * </p>
 *
 * @since 11.0.0
 */
public final class SlopeListQuery implements SlopeQuery
{
    /** The slopes, copied. */
    private final Slope[] slopes;

    /**
     * Creates the query.
     *
     * @param slopes The slopes, copied.
     */
    public SlopeListQuery(Slope... slopes)
    {
        this.slopes = new Slope[slopes.length];
        for (int i = 0; i < slopes.length; i++)
        {
            this.slopes[i] = new Slope();
            this.slopes[i].set(slopes[i]);
        }
    }

    @Override
    public int query(Box area, Slope[] results)
    {
        if (area == null || results == null)
        {
            throw new IllegalArgumentException("Area or results are null");
        }
        int count = 0;
        for (final Slope slope : slopes)
        {
            if (slope.overlaps(area))
            {
                if (count < results.length)
                {
                    results[count].set(slope);
                }
                count++;
            }
        }
        return count;
    }
}
