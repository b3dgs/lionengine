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

import com.b3dgs.lionengine.tilemap.TilesetDefinition;

/**
 * Tells where an actor stands in the cells of a game. A game whose marks change the collision of a cell gives its own,
 * and answers {@link GroundSurface#of} for the cells without such a mark.
 *
 * @since 11.0.0
 */
@FunctionalInterface
public interface GroundSurfaces
{
    /**
     * Returns the surface of a cell.
     *
     * @param tileset The tileset.
     * @param tile The tile, the number of tiles of the tileset for none.
     * @param marks The marks of the cell, 0 for none.
     * @return The surface, {@code null} for none.
     * @since 11.0.0
     */
    GroundSurface get(TilesetDefinition tileset, int tile, int marks);
}
