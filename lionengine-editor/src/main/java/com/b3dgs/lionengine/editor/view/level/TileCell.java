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

import com.b3dgs.lionengine.level.TileLayer;

/**
 * A cell of a level, by its column and its row (ADR-0480).
 *
 * @param tx The column, from {@code 0} at the left of the level; a cell outside the level may be given.
 * @param ty The row, from {@code 0} at the bottom of the level; a cell outside the level may be given.
 * @since 11.0.0
 */
public record TileCell(int tx, int ty)
{
    /**
     * Tells whether a tile layer holds the cell.
     *
     * @param tiles The layer (never {@code null}).
     * @return {@code true} if the cell is in the layer.
     */
    public boolean isIn(TileLayer tiles)
    {
        return tx >= 0 && ty >= 0 && tx < tiles.width() && ty < tiles.height();
    }
}
