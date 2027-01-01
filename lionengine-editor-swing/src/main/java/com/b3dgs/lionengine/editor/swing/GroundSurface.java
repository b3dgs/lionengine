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
package com.b3dgs.lionengine.editor.swing;

import com.b3dgs.lionengine.physics.TileSides;
import com.b3dgs.lionengine.tilemap.TileCollision;
import com.b3dgs.lionengine.tilemap.TilesetDefinition;

/**
 * The surface an actor stands on in a cell, in cells from the bottom of the cell. Its values are whole or half cells.
 *
 * @param left The height at the left side.
 * @param right The height at the right side.
 * @since 11.0.0
 */
public record GroundSurface(double left, double right)
{
    /** The top of a cell. */
    public static final GroundSurface FLOOR = new GroundSurface(1.0, 1.0);

    /**
     * Returns the surface that a tile has by itself: its slope, or its top when an actor can stand on it.
     *
     * @param tileset The tileset.
     * @param tile The tile, one the tileset has or not.
     * @return The surface, {@code null} for none.
     * @since 11.0.0
     */
    public static GroundSurface of(TilesetDefinition tileset, int tile)
    {
        final GroundSurface surface;
        if (tile < 0 || tile >= tileset.getTileCount())
        {
            surface = null;
        }
        else if (tileset.getCollision(tile) == TileCollision.SLOPE)
        {
            surface = new GroundSurface(tileset.getSlopeLeft(tile), tileset.getSlopeRight(tile));
        }
        else
        {
            final boolean top = tileset.getCollision(tile) != TileCollision.EMPTY
                                || (tileset.getSides(tile) & TileSides.TOP) != 0;
            surface = top ? FLOOR : null;
        }
        return surface;
    }

    /**
     * Returns whether the top of a tile is inside a ground: the tile is solid, and the one over it is solid or a slope.
     *
     * @param tileset The tileset.
     * @param tile The tile, one the tileset has or not.
     * @param over The tile of the cell over it, one the tileset has or not.
     * @return {@code true} if an actor cannot stand on it there.
     * @since 11.0.0
     */
    public static boolean isInside(TilesetDefinition tileset, int tile, int over)
    {
        final TileCollision above = getCollision(tileset, over);
        return getCollision(tileset, tile) == TileCollision.SOLID
               && (above == TileCollision.SOLID || above == TileCollision.SLOPE);
    }

    /**
     * Get the collision of a tile.
     *
     * @param tileset The tileset.
     * @param tile The tile, one the tileset has or not.
     * @return The collision, empty for a tile it has not.
     */
    private static TileCollision getCollision(TilesetDefinition tileset, int tile)
    {
        return tile < 0 || tile >= tileset.getTileCount() ? TileCollision.EMPTY : tileset.getCollision(tile);
    }
}
