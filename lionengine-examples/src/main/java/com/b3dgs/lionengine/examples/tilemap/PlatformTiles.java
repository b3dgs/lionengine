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
package com.b3dgs.lionengine.examples.tilemap;

import com.b3dgs.lionengine.tilemap.AutoTileRules;

/**
 * The tiles of a platform tileset and their auto-tiling rules, for {@link TileMapDestroyExample} (REQ-MAP-006,
 * ADR-0032, ADR-0089).
 *
 * <p>
 * The tileset has three cells: the middle of a platform, its left end and its right end. The rules look only at the
 * east and west neighbors of a cell (their care mask), in order: a cell between two tiles is a middle tile, a cell
 * with a tile on its east side only a left end, one with a tile on its west side only a right end; a lone cell matches
 * no rule and keeps its tile.
 * </p>
 *
 * @since 11.0.0
 */
public final class PlatformTiles
{
    /** Tile of the middle of a platform: the first cell of the tileset. */
    public static final int MIDDLE = 0;
    /** Tile of the left end of a platform: the second cell of the tileset. */
    public static final int LEFT_END = 1;
    /** Tile of the right end of a platform: the third cell of the tileset. */
    public static final int RIGHT_END = 2;

    /**
     * Private constructor.
     */
    private PlatformTiles()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Returns the auto-tiling rules of the platform: only the east and west neighbors matter.
     *
     * @return The rules, in matching order.
     */
    public static AutoTileRules createRules()
    {
        final int sides = AutoTileRules.EAST | AutoTileRules.WEST;
        return new AutoTileRules.Builder().add(sides, sides, MIDDLE)
                                          .add(AutoTileRules.EAST, sides, LEFT_END)
                                          .add(AutoTileRules.WEST, sides, RIGHT_END)
                                          .build();
    }
}
