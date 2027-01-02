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
package com.b3dgs.lionengine.showcase.demos.world;

import com.b3dgs.lionengine.tilemap.AutoTileRules;

/**
 * The rules of the 47 shapes of an island, in the order of its image.
 *
 * @since 11.0.0
 */
final class IslandRules
{
    /** Number of shapes. */
    static final int SHAPES = 47;
    /** The shape with land all around. */
    static final int INSIDE = SHAPES - 1;

    /** The four sides. */
    private static final int SIDES = AutoTileRules.NORTH
                                     | AutoTileRules.EAST
                                     | AutoTileRules.SOUTH
                                     | AutoTileRules.WEST;
    /** Number of neighbours of a cell. */
    private static final int NEIGHBORS = 8;

    /**
     * Private.
     */
    private IslandRules()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Creates the rules, one by shape.
     *
     * @return The rules.
     */
    static AutoTileRules create()
    {
        final AutoTileRules.Builder builder = new AutoTileRules.Builder();
        int tile = 0;
        for (int mask = 0; mask <= AutoTileRules.ALL; mask++)
        {
            if (getShape(mask) == mask)
            {
                builder.add(mask, getShape(mask | ~SIDES & AutoTileRules.ALL) | SIDES, tile);
                tile++;
            }
        }
        return builder.build();
    }

    /**
     * Keeps the neighbours that change the look of a cell: a corner counts only between two sides of land.
     *
     * @param mask The neighbours of land.
     * @return The neighbours kept.
     */
    static int getShape(int mask)
    {
        int shape = mask & SIDES;
        for (int corner = 1; corner < NEIGHBORS; corner += 2)
        {
            final int sides = 1 << corner - 1 | 1 << (corner + 1) % NEIGHBORS;
            if ((mask & sides) == sides)
            {
                shape |= mask & 1 << corner;
            }
        }
        return shape;
    }
}
